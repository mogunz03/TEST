//! Meeting mode: the microphone is "You", the Mac's output is the call.
//! Both are transcribed in chunks while the meeting runs; when it ends the
//! local model writes a recap. Logic that doesn't need Tauri lives in
//! `loba_core::meeting`, `loba_core::voices` and `loba_core::system_audio`.
//!
//! Who said what:
//! - Mic audio that is just the call coming out of the speakers is dropped,
//!   so "You" is only you (`voices::is_echo`).
//! - With the voice model installed, the call is split at pauses, each piece
//!   fingerprinted, and the pieces grouped into Speaker A, B, C. Grouping
//!   reruns as the meeting goes, and once more at the end over everything.

use super::state;
use super::voices::VoiceModel;
use crate::audio_toolkit::{list_input_devices, AudioRecorder, VadPolicy};
use crate::managers::transcription::TranscriptionManager;
use loba_core::config::MeetingCapture;
use loba_core::meeting::{
    self, cut_point, has_speech, Meeting, MeetingMedia, MeetingStore, MeetingSummary, Segment,
    Speaker, SAMPLE_RATE,
};
use loba_core::recording::{AudioFile, Mixer};
use loba_core::screen_recording::{self, Picked, VideoRecording};
use loba_core::system_audio::{SystemAudio, NOT_ALLOWED, NOT_RUNNING};
use loba_core::voices::{self, Utterance, HOP, LAG_FRAMES, LEAD_FRAMES, SAME_SPEAKER};
use once_cell::sync::Lazy;
use serde::Serialize;
use specta::Type;
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::thread::JoinHandle;
use std::time::{Duration, Instant};
use tauri::{AppHandle, Emitter, Manager, WebviewUrl, WebviewWindowBuilder};

const PILL: &str = "meeting_pill";
const PILL_W: f64 = 248.0;
const PILL_H: f64 = 48.0;
/// The recorder keeps its own copy of everything until stopped; restarting
/// it this often keeps an hour-long meeting from holding hundreds of MB.
const RECORDER_ROTATE: Duration = Duration::from_secs(60);

#[derive(Clone, Serialize, Type, PartialEq)]
#[serde(rename_all = "snake_case")]
pub enum Phase {
    Idle,
    Recording,
    Summarizing,
}

#[derive(Clone, Serialize, Type)]
pub struct MeetingStatus {
    pub phase: Phase,
    pub id: Option<String>,
    pub elapsed_ms: u64,
    pub segments: u32,
    /// False when macOS refused system audio: only "You" is being heard.
    pub system_audio: bool,
}

/// Loudness of a track per 10 ms, on the meeting clock, kept for the whole
/// meeting (1.4 MB an hour). The mic's echo check reads the call's.
#[derive(Default)]
struct Loudness {
    /// Meeting frame of `frames[0]`.
    first: usize,
    frames: Vec<f32>,
    /// Samples not yet making up a whole frame.
    rest: Vec<f32>,
}

impl Loudness {
    fn push(&mut self, samples: &[f32]) {
        self.rest.extend_from_slice(samples);
        let whole = self.rest.len() / HOP * HOP;
        self.frames.extend(voices::loudness(&self.rest[..whole]));
        self.rest.drain(..whole);
    }

    /// Frames `from..to` on the meeting clock, or `None` when this track
    /// wasn't recording yet. Past what has arrived is padded with silence.
    fn window(&self, from: usize, to: usize) -> Option<Vec<f32>> {
        if from < self.first || self.frames.is_empty() {
            return None;
        }
        Some(
            (from..to)
                .map(|f| self.frames.get(f - self.first).copied().unwrap_or(0.0))
                .collect(),
        )
    }
}

struct Track {
    speaker: Speaker,
    buf: Mutex<Vec<f32>>,
    /// Meeting time of the first sample in `buf`, in samples.
    at: AtomicU64,
    started: AtomicBool,
    loudness: Mutex<Loudness>,
    /// Meeting time of this track's first sample, and how many since.
    origin: AtomicU64,
    pushed: AtomicU64,
    /// The audio recording's mix, in audio mode.
    mix: Option<Arc<Mutex<Mixer>>>,
}

impl Track {
    fn new(speaker: Speaker, mix: Option<Arc<Mutex<Mixer>>>) -> Self {
        Self {
            speaker,
            buf: Mutex::new(Vec::new()),
            at: AtomicU64::new(0),
            started: AtomicBool::new(false),
            loudness: Mutex::new(Loudness::default()),
            origin: AtomicU64::new(0),
            pushed: AtomicU64::new(0),
            mix,
        }
    }

    fn push(&self, frames: &[f32], meeting_start: Instant) {
        if !self.started.swap(true, Ordering::SeqCst) {
            // Tracks start at slightly different moments; anchor each to
            // the wall clock so "You" and "Others" line up.
            let offset = meeting_start.elapsed().as_millis() as u64 * SAMPLE_RATE as u64 / 1000;
            self.at.store(offset, Ordering::SeqCst);
            self.origin.store(offset, Ordering::SeqCst);
            self.loudness.lock().unwrap().first = offset as usize / HOP;
        }
        self.buf.lock().unwrap().extend_from_slice(frames);
        self.loudness.lock().unwrap().push(frames);
        if let Some(mix) = &self.mix {
            let at = self.origin.load(Ordering::SeqCst)
                + self.pushed.fetch_add(frames.len() as u64, Ordering::SeqCst);
            mix.lock().unwrap().add(at, frames);
        }
    }

    /// Take a chunk if one is ready (or everything, when flushing).
    fn take(&self, flush: bool) -> Option<(u64, Vec<f32>)> {
        let mut buf = self.buf.lock().unwrap();
        let cut = if flush {
            (!buf.is_empty()).then_some(buf.len())
        } else {
            cut_point(&buf)
        }?;
        let chunk: Vec<f32> = buf.drain(..cut).collect();
        let start = self.at.fetch_add(cut as u64, Ordering::SeqCst);
        Some((start * 1000 / SAMPLE_RATE as u64, chunk))
    }
}

/// Voice fingerprints of the call so far, and which segment each belongs to.
#[derive(Default)]
struct VoiceBook {
    prints: Vec<Vec<f32>>,
    /// Current speaker of each print, from the last grouping.
    labels: Vec<u32>,
    /// (segment start, prints in it), for relabelling segments.
    segments: Vec<(u64, Vec<usize>)>,
    /// The last voice heard, for pieces too short to fingerprint.
    last: Option<u32>,
}

impl VoiceBook {
    /// Add a print and regroup. Regrouping everything each time keeps early
    /// guesses from sticking; past 200 prints it runs every tenth, which is
    /// still under a second's work.
    fn add(&mut self, print: Vec<f32>) -> usize {
        self.prints.push(print);
        let n = self.prints.len();
        if n <= 200 || n.is_multiple_of(10) {
            self.regroup();
        } else {
            // Until the next regroup, join the closest voice heard so far.
            let label = self.nearest(n - 1);
            self.labels.push(label);
        }
        n - 1
    }

    fn regroup(&mut self) {
        self.labels = voices::cluster(&self.prints, SAME_SPEAKER);
    }

    fn nearest(&self, i: usize) -> u32 {
        let dot = |a: &[f32], b: &[f32]| -> f32 {
            let n = |v: &[f32]| v.iter().map(|x| x * x).sum::<f32>().sqrt().max(1e-9);
            a.iter().zip(b).map(|(x, y)| x * y).sum::<f32>() / (n(a) * n(b))
        };
        let next = self.labels.iter().max().map_or(0, |m| m + 1);
        self.labels
            .iter()
            .enumerate()
            .map(|(j, &l)| (dot(&self.prints[i], &self.prints[j]), l))
            .filter(|(s, _)| *s >= SAME_SPEAKER)
            .max_by(|a, b| a.0.total_cmp(&b.0))
            .map_or(next, |(_, l)| l)
    }

    /// The speaker most of these prints belong to.
    fn majority(&self, prints: &[usize]) -> Option<u32> {
        let mut counts = std::collections::BTreeMap::new();
        for &p in prints {
            if let Some(&l) = self.labels.get(p) {
                *counts.entry(l).or_insert(0) += 1;
            }
        }
        counts.into_iter().max_by_key(|&(_, c)| c).map(|(l, _)| l)
    }

    /// Bring every call segment's voice in line with the latest grouping.
    fn relabel(&self, meeting: &mut Meeting) {
        for (at, prints) in &self.segments {
            let Some(voice) = self.majority(prints) else {
                continue;
            };
            if let Some(seg) = meeting
                .segments
                .iter_mut()
                .find(|s| s.speaker == Speaker::Others && s.start_ms == *at)
            {
                seg.voice = Some(voice);
            }
        }
    }
}

struct Session {
    started: Instant,
    meeting: Mutex<Meeting>,
    tracks: [Arc<Track>; 2],
    /// Loaded at the start, or later in the meeting once its first-time
    /// download lands.
    voices: Mutex<Option<VoiceModel>>,
    book: Mutex<VoiceBook>,
    /// Audio mode: the mix and the .m4a it goes into.
    mixer: Option<Arc<Mutex<Mixer>>>,
    audio_file: Mutex<Option<AudioFile>>,
    /// Video mode: the window being filmed.
    video: Mutex<Option<VideoRecording>>,
    stop: AtomicBool,
    mic: Mutex<Option<AudioRecorder>>,
    system: Mutex<Option<SystemAudio>>,
    worker: Mutex<Option<JoinHandle<()>>>,
}

static SESSION: Lazy<Mutex<Option<Arc<Session>>>> = Lazy::new(|| Mutex::new(None));
static SUMMARIZING: Lazy<Mutex<Option<String>>> = Lazy::new(|| Mutex::new(None));

fn store(app: &AppHandle) -> Option<MeetingStore> {
    state(app).map(|s| MeetingStore::new(s.dir().join("meetings")))
}

pub fn status() -> MeetingStatus {
    if let Some(s) = SESSION.lock().unwrap().as_ref() {
        let m = s.meeting.lock().unwrap();
        return MeetingStatus {
            phase: Phase::Recording,
            id: Some(m.id.clone()),
            elapsed_ms: s.started.elapsed().as_millis() as u64,
            segments: m.segments.len() as u32,
            system_audio: m.system_audio,
        };
    }
    let summarizing = SUMMARIZING.lock().unwrap().clone();
    MeetingStatus {
        phase: if summarizing.is_some() {
            Phase::Summarizing
        } else {
            Phase::Idle
        },
        id: summarizing,
        elapsed_ms: 0,
        segments: 0,
        system_audio: false,
    }
}

fn announce(app: &AppHandle) {
    let _ = app.emit("loba:meeting", status());
}

fn open_mic(app: &AppHandle, track: Arc<Track>, start: Instant) -> Result<AudioRecorder, String> {
    let settings = crate::settings::get_settings(app);
    let device = settings.selected_microphone.as_ref().and_then(|name| {
        list_input_devices()
            .ok()?
            .into_iter()
            .find(|d| &d.name == name)
            .map(|d| d.device)
    });
    let mut rec = AudioRecorder::new()
        .map_err(|e| e.to_string())?
        .with_audio_callback(move |frames| track.push(frames, start));
    rec.open(device).map_err(|e| e.to_string())?;
    rec.start(VadPolicy::Disabled).map_err(|e| e.to_string())?;
    Ok(rec)
}

/// Show macOS's window picker and wait for the choice. `Err(CANCELLED)`
/// when the user closes it without picking.
pub async fn pick_window(app: &AppHandle) -> Result<Picked, String> {
    let (tx, rx) = std::sync::mpsc::channel();
    app.run_on_main_thread(move || {
        screen_recording::pick(Box::new(move |r| {
            let _ = tx.send(r);
        }))
    })
    .map_err(|e| e.to_string())?;
    tauri::async_runtime::spawn_blocking(move || {
        rx.recv_timeout(Duration::from_secs(300))
            .unwrap_or_else(|_| Err(screen_recording::CANCELLED.into()))
    })
    .await
    .map_err(|e| e.to_string())?
}

/// Start a meeting. With `picked`, the chosen window is filmed (video
/// mode); without, the audio is recorded.
/// Start a meeting. `call_app` is the app the call is in (its sound is the
/// other people); None records the whole Mac. With `picked`, that window is
/// also filmed (video mode).
pub fn start(
    app: &AppHandle,
    call_app: Option<String>,
    picked: Option<Picked>,
) -> Result<MeetingStatus, String> {
    let mut slot = SESSION.lock().unwrap();
    if slot.is_some() {
        return Ok(drop_and(slot, status));
    }
    let now = chrono::Local::now();
    let started = Instant::now();
    let id = now.format("%Y%m%d-%H%M%S").to_string();
    let st = store(app).ok_or("L.O.B.A isn't initialised")?;
    let media_path = |kind| {
        let path = st.media_path(&id, kind)?;
        if let Some(dir) = path.parent() {
            let _ = std::fs::create_dir_all(dir);
        }
        Some(path)
    };

    // The recording first: if the video can't start, nothing else does.
    let (video, audio_file, mixer, media) = match picked {
        Some(picked) => {
            let path = media_path(MeetingCapture::Video).ok_or("bad meeting id")?;
            let rec = VideoRecording::start(picked, &path)
                .map_err(|e| format!("Couldn't start the video: {e}"))?;
            (Some(rec), None, None, Some(MeetingCapture::Video))
        }
        None => match media_path(MeetingCapture::Audio).map(|p| AudioFile::create(&p)) {
            Some(Ok(file)) => (
                None,
                Some(file),
                Some(Arc::new(Mutex::new(Mixer::default()))),
                Some(MeetingCapture::Audio),
            ),
            Some(Err(e)) => {
                log::warn!("Meeting audio won't be saved: {e}");
                (None, None, None, None)
            }
            None => (None, None, None, None),
        },
    };

    let tracks = [
        Arc::new(Track::new(Speaker::You, mixer.clone())),
        Arc::new(Track::new(Speaker::Others, mixer.clone())),
    ];

    let mic = match open_mic(app, Arc::clone(&tracks[0]), started) {
        Ok(m) => m,
        Err(e) => {
            if let Some(v) = video {
                let _ = v.stop();
            }
            if let Some(f) = audio_file {
                f.close();
            }
            for kind in [MeetingCapture::Audio, MeetingCapture::Video] {
                if let Some(p) = st.media_path(&id, kind) {
                    let _ = std::fs::remove_file(p);
                }
            }
            return Err(format!("Couldn't open the microphone: {e}"));
        }
    };

    let others = Arc::clone(&tracks[1]);
    let sink: loba_core::system_audio::Sink = Arc::new(move |f: &[f32]| others.push(f, started));
    let system = match SystemAudio::start(Arc::clone(&sink), call_app.as_deref()) {
        Ok(s) => Some(s),
        // The app closed since the list was shown: the whole Mac beats nothing.
        Err(e) if e == NOT_RUNNING => {
            log::warn!("Meeting: {call_app:?} isn't running; recording the whole Mac");
            SystemAudio::start(sink, None).ok()
        }
        Err(e) => {
            if e != NOT_ALLOWED {
                log::warn!("Meeting: system audio failed: {e}");
            }
            None
        }
    };
    // Offer the same app first next time.
    if let Some(s) = state(app) {
        let mut cfg = s.config();
        if cfg.meeting_app != call_app {
            cfg.meeting_app = call_app.clone();
            let _ = s.set_config(cfg);
        }
    }

    let meeting = Meeting {
        id: id.clone(),
        started_at: now.timestamp(),
        system_audio: system.is_some(),
        media: media.map(|kind| MeetingMedia {
            kind,
            file: st
                .media_path(&id, kind)
                .and_then(|p| p.file_name().map(|n| n.to_string_lossy().into_owned()))
                .unwrap_or_default(),
        }),
        ..Default::default()
    };
    log::info!(
        "Meeting {} started ({})",
        meeting.id,
        if system.is_some() {
            "mic + system audio"
        } else {
            "mic only"
        }
    );

    app.state::<Arc<TranscriptionManager>>()
        .initiate_model_load();
    if let Some(s) = state(app) {
        super::prewarm(&s);
    }

    // Speaker A, B, C need the voice model. The first meeting fetches it
    // (26 MB, once); it's picked up mid-meeting as soon as it lands.
    let voices = system.as_ref().and_then(|_| VoiceModel::load(app));
    if system.is_some() && voices.is_none() && !super::voices::status(app).installed {
        let app = app.clone();
        tauri::async_runtime::spawn(async move {
            if let Err(e) = super::voices::download(&app).await {
                log::warn!("Voice model download failed: {e}");
            }
        });
    }
    log::info!(
        "Meeting voices: {}",
        if voices.is_some() {
            "telling the call's speakers apart"
        } else {
            "fetching the voice model; speakers are told apart once it lands"
        }
    );

    let session = Arc::new(Session {
        started,
        meeting: Mutex::new(meeting),
        tracks,
        voices: Mutex::new(voices),
        book: Mutex::new(VoiceBook::default()),
        mixer,
        audio_file: Mutex::new(audio_file),
        video: Mutex::new(video),
        stop: AtomicBool::new(false),
        mic: Mutex::new(Some(mic)),
        system: Mutex::new(system),
        worker: Mutex::new(None),
    });
    let worker = {
        let app = app.clone();
        let session = Arc::clone(&session);
        std::thread::spawn(move || run(app, session))
    };
    *session.worker.lock().unwrap() = Some(worker);
    *slot = Some(session);
    drop(slot);

    show_pill(app);
    announce(app);
    Ok(status())
}

fn drop_and<T, R>(guard: T, f: impl FnOnce() -> R) -> R {
    drop(guard);
    f()
}

/// Cut, transcribe, repeat, until asked to stop; then flush what's left.
fn run(app: AppHandle, session: Arc<Session>) {
    let tm = Arc::clone(&app.state::<Arc<TranscriptionManager>>());
    let mut last_rotate = Instant::now();
    loop {
        let stopping = session.stop.load(Ordering::SeqCst);
        let mut worked = false;
        for track in &session.tracks {
            while let Some((start_ms, chunk)) = track.take(stopping) {
                worked = true;
                transcribe(&app, &tm, &session, track.speaker, start_ms, chunk);
                if stopping {
                    break;
                }
            }
        }
        write_audio(&session, stopping);
        if stopping {
            if let Some(file) = session.audio_file.lock().unwrap().take() {
                file.close();
            }
            return;
        }
        if last_rotate.elapsed() >= RECORDER_ROTATE {
            if let Some(rec) = session.mic.lock().unwrap().as_ref() {
                let _ = rec.stop();
                let _ = rec.start(VadPolicy::Disabled);
            }
            last_rotate = Instant::now();
        }
        if !worked {
            std::thread::sleep(Duration::from_millis(400));
        }
    }
}

/// Audio mode: move what's ready from the mix into the .m4a (everything,
/// at the end). A write error stops the recording, not the meeting.
fn write_audio(session: &Session, all: bool) {
    let Some(mixer) = &session.mixer else { return };
    let samples = {
        let mut m = mixer.lock().unwrap();
        if all {
            m.take_all()
        } else {
            m.take_ready()
        }
    };
    let mut file = session.audio_file.lock().unwrap();
    if let Some(f) = file.as_mut() {
        if let Err(e) = f.write(&samples) {
            log::warn!("Meeting audio stopped saving: {e}");
            if let Some(f) = file.take() {
                f.close();
            }
        }
    }
}

/// A stretch of a chunk to transcribe as one segment.
struct Run {
    from: usize,
    to: usize,
    voice: Option<u32>,
    prints: Vec<usize>,
}

fn transcribe(
    app: &AppHandle,
    tm: &TranscriptionManager,
    session: &Session,
    speaker: Speaker,
    start_ms: u64,
    chunk: Vec<f32>,
) {
    if !has_speech(&chunk) {
        return;
    }
    let pieces = voices::utterances(&chunk);
    let runs = match speaker {
        Speaker::You => your_runs(session, start_ms, &chunk, &pieces),
        Speaker::Others => call_runs(app, session, &chunk, &pieces),
    };
    for run in runs {
        transcribe_run(app, tm, session, speaker, start_ms, &chunk, run);
    }
}

/// Your mic, minus the stretches that are only the call coming out of the
/// speakers. Consecutive kept pieces become one run.
fn your_runs(session: &Session, start_ms: u64, chunk: &[f32], pieces: &[Utterance]) -> Vec<Run> {
    if pieces.is_empty() {
        return vec![Run {
            from: 0,
            to: chunk.len(),
            voice: None,
            prints: vec![],
        }];
    }
    let call = session.tracks[1].loudness.lock().unwrap();
    let base = start_ms as usize / 10; // meeting frame of chunk[0]
    let mut runs: Vec<Run> = Vec::new();
    let mut joined = false;
    for u in pieces {
        let (a, b) = (base + u.start / HOP, base + u.end / HOP);
        let echo = a >= LEAD_FRAMES
            && call
                .window(a - LEAD_FRAMES, b + LAG_FRAMES)
                .is_some_and(|c| {
                    let mic = voices::loudness(&chunk[u.start..u.end]);
                    let score = voices::echo_score(&mic, &c);
                    log::debug!("Meeting mic at {} ms: echo score {score:.2}", a * 10);
                    voices::is_echo(&mic, &c)
                });
        if echo {
            joined = false;
            continue;
        }
        match runs.last_mut() {
            Some(r) if joined => r.to = u.end,
            _ => runs.push(Run {
                from: u.start,
                to: u.end,
                voice: None,
                prints: vec![],
            }),
        }
        joined = true;
    }
    let dropped = pieces.len() - runs.len();
    if runs.is_empty() || dropped > 0 {
        log::info!(
            "Meeting mic at {start_ms} ms: kept {} of {} pieces, the rest was the call's echo",
            runs.len(),
            pieces.len()
        );
    }
    runs
}

/// The call, split by voice when the voice model is there.
fn call_runs(app: &AppHandle, session: &Session, chunk: &[f32], pieces: &[Utterance]) -> Vec<Run> {
    let whole = || {
        vec![Run {
            from: 0,
            to: chunk.len(),
            voice: None,
            prints: vec![],
        }]
    };
    let mut voices = session.voices.lock().unwrap();
    if voices.is_none() && super::voices::status(app).installed {
        *voices = VoiceModel::load(app);
        if voices.is_some() {
            log::info!("Meeting voices: model arrived, telling the call's speakers apart");
        }
    }
    let Some(model) = voices.as_ref() else {
        return whole();
    };
    if pieces.is_empty() {
        return whole();
    }
    let mut book = session.book.lock().unwrap();
    // Fingerprint what can be; short pieces borrow a neighbour's voice.
    let mut tagged: Vec<(Utterance, Option<usize>)> = pieces
        .iter()
        .map(|u| {
            let print = u
                .can_fingerprint()
                .then(|| model.fingerprint(&chunk[u.start..u.end]))
                .flatten()
                .map(|p| book.add(p));
            (*u, print)
        })
        .collect();
    let mut voices: Vec<Option<u32>> = tagged
        .iter()
        .map(|(_, p)| p.and_then(|p| book.labels.get(p).copied()))
        .collect();
    for i in 0..voices.len() {
        if voices[i].is_none() {
            voices[i] = voices[..i]
                .iter()
                .rev()
                .flatten()
                .next()
                .or_else(|| voices[i + 1..].iter().flatten().next())
                .copied()
                .or(book.last);
        }
    }
    if let Some(v) = voices.iter().rev().flatten().next() {
        book.last = Some(*v);
    }

    let mut runs: Vec<Run> = Vec::new();
    for ((u, print), voice) in tagged.drain(..).zip(voices) {
        match runs.last_mut() {
            Some(r) if r.voice == voice => {
                r.to = u.end;
                r.prints.extend(print);
            }
            _ => runs.push(Run {
                from: u.start,
                to: u.end,
                voice,
                prints: print.into_iter().collect(),
            }),
        }
    }
    runs
}

/// Whisper on less than this tends to invent a word or two.
const MIN_RUN: usize = SAMPLE_RATE / 2;

fn transcribe_run(
    app: &AppHandle,
    tm: &TranscriptionManager,
    session: &Session,
    speaker: Speaker,
    chunk_ms: u64,
    chunk: &[f32],
    run: Run,
) {
    let audio = &chunk[run.from..run.to];
    if audio.len() < MIN_RUN || !has_speech(audio) {
        return;
    }
    let start_ms = chunk_ms + (run.from as u64 * 1000 / SAMPLE_RATE as u64);
    let text = match tm.transcribe(audio.to_vec()) {
        Ok(t) => t.trim().to_string(),
        Err(e) => {
            log::warn!("Meeting chunk at {start_ms} ms failed: {e}");
            return;
        }
    };
    if text.is_empty() {
        return;
    }
    let text = state(app)
        .map(|s| s.dictionary().apply(&text))
        .unwrap_or(text);
    let segment = Segment {
        start_ms,
        speaker,
        text,
        voice: run.voice,
    };
    {
        let mut m = session.meeting.lock().unwrap();
        let at = m.segments.partition_point(|s| s.start_ms <= start_ms);
        m.segments.insert(at, segment.clone());
        if !run.prints.is_empty() {
            let mut book = session.book.lock().unwrap();
            book.segments.push((start_ms, run.prints));
            book.relabel(&mut m);
        }
    }
    let _ = app.emit("loba:meeting-segment", segment);
    announce(app);
}

/// Stop recording, finish transcribing, save, then write the recap in the
/// background. Returns the meeting id right away.
pub fn stop(app: &AppHandle) -> Result<String, String> {
    let session = SESSION
        .lock()
        .unwrap()
        .take()
        .ok_or("No meeting is being recorded")?;
    session.stop.store(true, Ordering::SeqCst);
    if let Some(mut rec) = session.mic.lock().unwrap().take() {
        let _ = rec.stop();
        let _ = rec.close();
    }
    if let Some(sys) = session.system.lock().unwrap().take() {
        sys.stop();
    }
    hide_pill(app);
    let id = session.meeting.lock().unwrap().id.clone();
    *SUMMARIZING.lock().unwrap() = Some(id.clone());
    announce(app);

    let app = app.clone();
    std::thread::spawn(move || {
        if let Some(w) = session.worker.lock().unwrap().take() {
            let _ = w.join();
        }
        if let Some(video) = session.video.lock().unwrap().take() {
            if let Err(e) = video.stop() {
                log::warn!("Meeting video didn't finish cleanly: {e}");
            }
        }
        let mut meeting = session.meeting.lock().unwrap().clone();
        meeting.duration_ms = session.started.elapsed().as_millis() as u64;
        // Keep the recording only if it actually made it to disk.
        if store(&app).and_then(|st| st.media_file(&meeting)).is_none() {
            meeting.media = None;
        }
        {
            // One last grouping over the whole call, now that every voice
            // has been heard more than once.
            let mut book = session.book.lock().unwrap();
            if !book.prints.is_empty() {
                book.regroup();
                book.relabel(&mut meeting);
                log::info!(
                    "Meeting {}: {} voices on the call",
                    meeting.id,
                    book.labels.iter().max().map_or(0, |m| m + 1)
                );
            }
        }
        if let Some(st) = store(&app) {
            if let Err(e) = st.save(&meeting) {
                log::error!("Couldn't save meeting {}: {e}", meeting.id);
            }
        }
        let _ = app.emit("loba:meetings-changed", ());
        tauri::async_runtime::block_on(write_recap(&app, meeting));
        *SUMMARIZING.lock().unwrap() = None;
        announce(&app);
    });
    Ok(id)
}

/// The built-in model's files live beside the other L.O.B.A data.
pub fn builtin_dir(s: &super::LobaState) -> std::path::PathBuf {
    s.dir().join("models")
}

async fn write_recap(app: &AppHandle, meeting: Meeting) {
    let Some(s) = state(app) else { return };
    let cfg = s.config();
    let client = s.client();
    let dir = builtin_dir(&s);
    // Ollama when it's running; otherwise the model that ships with the app.
    let result = if client.list_models().await.is_ok() {
        let engine = meeting::Engine::Ollama {
            client: &client,
            model: &cfg.model,
            keep_alive: &cfg.keep_alive,
        };
        meeting::recap(&engine, &meeting).await
    } else if loba_core::builtin::installed(&dir) {
        let engine = meeting::Engine::Builtin { dir: &dir };
        let r = meeting::recap(&engine, &meeting).await;
        loba_core::builtin::unload();
        r
    } else {
        Err("Ollama isn't running, and the built-in model isn't downloaded. Download it in Settings, or start Ollama.".into())
    };
    // Speakers may have been renamed while the recap was being written:
    // start from what is saved now, and bring the recap in line with it.
    let mut meeting = store(app)
        .and_then(|st| st.load(&meeting.id).ok())
        .unwrap_or(meeting);
    match result {
        Ok(r) => meeting.set_recap(r),
        Err(e) => {
            log::warn!("Recap of {} failed: {e}", meeting.id);
            meeting.recap_error = Some(e);
        }
    }
    if let Some(st) = store(app) {
        if let Err(e) = st.save(&meeting) {
            log::error!("Couldn't save recap for {}: {e}", meeting.id);
        }
    }
    let _ = app.emit("loba:meetings-changed", ());
}

/// Write the recap again (after fixing Ollama, or with another model).
pub fn redo_recap(app: &AppHandle, id: &str) -> Result<(), String> {
    let st = store(app).ok_or("L.O.B.A isn't initialised")?;
    let meeting = st.load(id)?;
    *SUMMARIZING.lock().unwrap() = Some(id.to_string());
    announce(app);
    let app = app.clone();
    tauri::async_runtime::spawn(async move {
        write_recap(&app, meeting).await;
        *SUMMARIZING.lock().unwrap() = None;
        announce(&app);
    });
    Ok(())
}

pub fn list(app: &AppHandle) -> Vec<MeetingSummary> {
    store(app).map(|s| s.list()).unwrap_or_default()
}

pub fn get(app: &AppHandle, id: &str) -> Result<Meeting, String> {
    store(app).ok_or("L.O.B.A isn't initialised")?.load(id)
}

/// What the meeting chooser shows: where the call might be, whether macOS
/// lets L.O.B.A hear it, and the app chosen last time.
#[derive(Clone, Serialize, Type)]
pub struct MeetingSetup {
    pub apps: Vec<loba_core::meeting_apps::MeetingApp>,
    pub system_audio_allowed: bool,
    pub last_app: Option<String>,
}

pub fn setup(app: &AppHandle) -> MeetingSetup {
    MeetingSetup {
        apps: loba_core::meeting_apps::current(),
        system_audio_allowed: SystemAudio::allowed(),
        last_app: state(app).and_then(|s| s.config().meeting_app),
    }
}

/// Full path of a meeting's recording, for the player.
pub fn media_file(app: &AppHandle, id: &str) -> Option<String> {
    let st = store(app)?;
    let m = st.load(id).ok()?;
    st.media_file(&m).map(|p| p.display().to_string())
}

/// Name one of the call's voices, in this meeting.
pub fn rename_voice(app: &AppHandle, id: &str, voice: u32, name: &str) -> Result<Meeting, String> {
    let st = store(app).ok_or("L.O.B.A isn't initialised")?;
    let mut meeting = st.load(id)?;
    meeting.rename_voice(voice, name);
    st.save(&meeting)?;
    let _ = app.emit("loba:meetings-changed", ());
    Ok(meeting)
}

pub fn delete(app: &AppHandle, id: &str) -> Result<(), String> {
    store(app).ok_or("L.O.B.A isn't initialised")?.delete(id)?;
    let _ = app.emit("loba:meetings-changed", ());
    Ok(())
}

// --- the floating pill ------------------------------------------------------

fn show_pill(app: &AppHandle) {
    if let Some(w) = app.get_webview_window(PILL) {
        let _ = w.show();
        return;
    }
    // Top-right corner of the main display, clear of the menu bar.
    let (x, y) = app
        .primary_monitor()
        .ok()
        .flatten()
        .map(|m| {
            let scale = m.scale_factor();
            let w = m.size().width as f64 / scale;
            let px = m.position().x as f64 / scale;
            let py = m.position().y as f64 / scale;
            (px + w - PILL_W - 16.0, py + 44.0)
        })
        .unwrap_or((40.0, 44.0));
    let mut builder =
        WebviewWindowBuilder::new(app, PILL, WebviewUrl::App("src/meeting/index.html".into()))
            .title("Meeting")
            .inner_size(PILL_W, PILL_H)
            .position(x, y)
            .resizable(false)
            .maximizable(false)
            .minimizable(false)
            .closable(false)
            .decorations(false)
            .transparent(true)
            .shadow(false)
            .always_on_top(true)
            .visible_on_all_workspaces(true)
            .skip_taskbar(true)
            .accept_first_mouse(true)
            .focused(false);
    if let Some(data_dir) = crate::portable::data_dir() {
        builder = builder.data_directory(data_dir.join("webview"));
    }
    if let Err(e) = builder.build() {
        log::warn!("Couldn't open the meeting pill: {e}");
    }
}

fn hide_pill(app: &AppHandle) {
    if let Some(w) = app.get_webview_window(PILL) {
        let _ = w.close();
    }
}

/// System Settings → Privacy & Security → Screen & System Audio Recording.
pub fn open_privacy_settings() {
    #[cfg(target_os = "macos")]
    {
        let _ = std::process::Command::new("open")
            .arg("x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture")
            .spawn();
    }
}
