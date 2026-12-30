//! Tauri wiring for the L.O.B.A pipeline (logic lives in `loba-core`).
//!
//! Seam: `actions::process_transcription_output` calls [`process`] between
//! transcription and paste. Hotkey, capture and injection code is untouched.

pub mod command;
pub mod commands;
pub mod meeting;
pub mod sponsor;
pub mod voices;
mod watched;

use loba_core::cleanup::{Cleaned, Outcome};
use loba_core::meeting::Engine;
use loba_core::pipeline::{self, Pipeline};
use loba_core::stats::Stats;
use loba_core::styles::Resolved;
use loba_core::translate;
use loba_core::{AppContext, Dictionary, LobaConfig, OllamaClient, Styles};
use once_cell::sync::Lazy;
use std::path::PathBuf;
use std::sync::{Arc, Mutex, RwLock};
use tauri::{AppHandle, Emitter, Manager};
use watched::Watched;

pub struct LobaState {
    dir: PathBuf,
    config: Watched<LobaConfig>,
    dictionary: Watched<Dictionary>,
    styles: Watched<Styles>,
    stats: Watched<Stats>,
    client: Mutex<OllamaClient>,
    /// Where the user was when they pressed the hotkey. Taken by the next
    /// pipeline run, so it can never leak into a later dictation.
    target: Mutex<Option<AppContext>>,
}

impl LobaState {
    pub fn config(&self) -> LobaConfig {
        let c = self.config.get();
        publish_languages(&c);
        c
    }

    pub fn set_config(&self, next: LobaConfig) -> Result<LobaConfig, String> {
        let c = self.config.set(next)?;
        publish_languages(&c);
        Ok(c)
    }

    pub fn dictionary(&self) -> Dictionary {
        let d = self.dictionary.get();
        publish_whisper_prompt(&d);
        d
    }

    pub fn set_dictionary(&self, next: Dictionary) -> Result<Dictionary, String> {
        let d = self.dictionary.set(next)?;
        publish_whisper_prompt(&d);
        Ok(d)
    }

    pub fn styles(&self) -> Styles {
        self.styles.get()
    }

    pub fn set_styles(&self, next: Styles) -> Result<Styles, String> {
        self.styles.set(next)
    }

    pub fn stats(&self) -> Stats {
        self.stats.get()
    }

    fn count(&self, text: &str) {
        let mut s = self.stats.get();
        s.record(text, &chrono::Local::now().format("%Y-%m-%d").to_string());
        if let Err(e) = self.stats.set(s) {
            log::warn!("Could not save stats: {e}");
        }
    }

    /// A history redo runs for the app the dictation was first made in, so
    /// it gets that app's style rather than L.O.B.A's own.
    pub fn set_target(&self, ctx: AppContext) {
        *self.target.lock().unwrap_or_else(|p| p.into_inner()) = Some(ctx);
    }

    fn take_target(&self) -> Option<AppContext> {
        self.target.lock().unwrap_or_else(|p| p.into_inner()).take()
    }

    /// Client for the configured URL; rebuilt only when the URL changes.
    pub fn client(&self) -> OllamaClient {
        let url = self.config().ollama_url;
        let mut c = self.client.lock().unwrap_or_else(|p| p.into_inner());
        if c.base_url() != url {
            *c = OllamaClient::new(&url);
        }
        c.clone()
    }

    pub fn dir(&self) -> &PathBuf {
        &self.dir
    }
}

/// Load (or seed) `<app data>/loba/*.json` and register the state.
pub fn init(app: &AppHandle) {
    let dir = match crate::portable::app_data_dir(app) {
        Ok(d) => d.join("loba"),
        Err(e) => {
            log::error!("L.O.B.A disabled: no app data dir ({e})");
            return;
        }
    };
    let config = Watched::open(dir.join("config.json"), LobaConfig::default, |c| {
        c.sanitized()
    });
    let dictionary = Watched::open(dir.join("dictionary.json"), Dictionary::seed, |d| {
        d.normalized()
    });
    let styles = Watched::open(dir.join("styles.json"), Styles::seed, |s| s.normalized());
    let stats = Watched::open(dir.join("stats.json"), Stats::default, |s| s);
    let cfg = config.get();
    log::info!(
        "L.O.B.A cleanup {} ({:?}, model {}, budget {} ms, data {})",
        if cfg.cleanup_enabled { "on" } else { "off" },
        cfg.edit_level,
        cfg.model,
        cfg.cleanup_timeout_ms(),
        dir.display()
    );
    let state = Arc::new(LobaState {
        dir,
        client: Mutex::new(OllamaClient::new(&cfg.ollama_url)),
        config,
        dictionary,
        styles,
        stats,
        target: Mutex::new(None),
    });
    publish_whisper_prompt(&state.dictionary.get());
    publish_languages(&cfg);
    prewarm(&state);
    app.manage(state);
}

fn state(app: &AppHandle) -> Option<Arc<LobaState>> {
    app.try_state::<Arc<LobaState>>().map(|s| Arc::clone(&s))
}

// The transcription manager reads the prompt synchronously on its own thread;
// a plain global keeps it free of any dependency on Tauri state.
static WHISPER_PROMPT: Lazy<RwLock<Option<String>>> = Lazy::new(|| RwLock::new(None));

fn publish_whisper_prompt(d: &Dictionary) {
    if let Ok(mut p) = WHISPER_PROMPT.write() {
        *p = d.whisper_prompt();
    }
}

static SPOKEN: Lazy<RwLock<Vec<String>>> = Lazy::new(|| RwLock::new(Vec::new()));

fn publish_languages(c: &LobaConfig) {
    if let Ok(mut l) = SPOKEN.write() {
        *l = c.languages.clone();
    }
}

/// The languages the user said they speak (empty: any).
pub fn spoken_languages() -> Vec<String> {
    SPOKEN.read().map(|l| l.clone()).unwrap_or_default()
}

/// Initial prompt for whisper-family models: Handy's custom words (if any)
/// followed by the L.O.B.A dictionary terms.
pub fn whisper_initial_prompt(custom_words: &[String]) -> Option<String> {
    let loba = WHISPER_PROMPT.read().ok().and_then(|p| p.clone());
    let handy = (!custom_words.is_empty()).then(|| custom_words.join(", "));
    match (handy, loba) {
        (Some(h), Some(l)) => Some(format!("{h}, {l}")),
        (h, l) => h.or(l),
    }
}

/// True when dictations will go through the cleanup pass (drives the
/// "processing" overlay state and whether Handy's own post-processing runs).
pub fn cleanup_active(app: &AppHandle) -> bool {
    state(app).is_some_and(|s| s.config().cleanup_enabled)
}

/// Hotkey went down. Two things happen off the hotkey thread:
/// - note the frontmost app now, while the user is still looking at it;
/// - start loading the cleanup model, so its weights are resident by the
///   time speech ends (a cold 8B load alone would eat the budget).
pub fn on_record_start(app: &AppHandle) {
    let Some(s) = state(app) else { return };
    let for_capture = Arc::clone(&s);
    std::thread::spawn(move || {
        let ctx = loba_core::frontmost::frontmost();
        log::debug!("L.O.B.A target: {:?}", ctx.name);
        *for_capture.target.lock().unwrap_or_else(|p| p.into_inner()) = Some(ctx);
    });
    prewarm(&s);
}

fn prewarm(s: &LobaState) {
    let cfg = s.config();
    if !cfg.cleanup_enabled {
        return;
    }
    let client = s.client();
    tauri::async_runtime::spawn(async move {
        if let Err(e) = client.preload(&cfg.model, &cfg.keep_alive).await {
            log::debug!("L.O.B.A prewarm skipped: {e}");
        }
    });
}

#[derive(Debug, Clone)]
pub struct LobaResult {
    pub text: String,
    pub outcome: Outcome,
    pub elapsed_ms: u64,
    pub app: AppContext,
    pub style: Resolved,
}

/// Run the pipeline on a raw transcript. `None` only if L.O.B.A failed to
/// initialise, in which case Handy's own path runs untouched.
pub async fn process(app: &AppHandle, raw: &str) -> Option<LobaResult> {
    let s = state(app)?;
    let config = s.config();
    let dictionary = s.dictionary();
    let client = s.client();
    // Normally captured at hotkey-down; a history retry has none, and then
    // the frontmost app is L.O.B.A itself, which resolves to the default.
    let app_ctx = s
        .take_target()
        .unwrap_or_else(loba_core::frontmost::frontmost);
    let style = s.styles().resolve(&app_ctx);
    let cleaned = pipeline::run(
        Pipeline {
            client: &client,
            config: &config,
            dictionary: &dictionary,
            style: &style,
        },
        raw,
    )
    .await;
    let out = match config.translate_to.as_deref() {
        Some(code) => translated(&s, &client, &config, code, cleaned).await,
        None => cleaned,
    };
    log::info!(
        "L.O.B.A pass: {:?} in {} ms (app {:?}, style {})",
        out.outcome,
        out.elapsed_ms,
        app_ctx.name,
        style.id
    );
    let result = LobaResult {
        text: out.text,
        outcome: out.outcome,
        elapsed_ms: out.elapsed_ms,
        app: app_ctx,
        style,
    };
    announce(app, &result);
    Some(result)
}

/// Longest a translation may take, including a cold model load.
const TRANSLATE_BUDGET: std::time::Duration = std::time::Duration::from_secs(15);

/// Put the text into the language the user types in. If the model is missing,
/// slow or fails, the text stays as it was and the outcome says why.
async fn translated(
    s: &LobaState,
    client: &OllamaClient,
    cfg: &LobaConfig,
    code: &str,
    mut out: Cleaned,
) -> Cleaned {
    let started = std::time::Instant::now();
    let dir = meeting::builtin_dir(s);
    let work = async {
        if client.list_models().await.is_ok() {
            let engine = Engine::Ollama {
                client,
                model: &cfg.model,
                keep_alive: &cfg.keep_alive,
            };
            translate::translate(&engine, code, &out.text).await
        } else if loba_core::builtin::installed(&dir) {
            let engine = Engine::Builtin { dir: &dir };
            translate::translate(&engine, code, &out.text).await
        } else {
            Err("no model installed to translate with".to_string())
        }
    };
    let result = tokio::time::timeout(TRANSLATE_BUDGET, work)
        .await
        .unwrap_or_else(|_| Err("took too long".to_string()));
    match result {
        Ok(text) => out.text = text,
        Err(why) => out.outcome = Outcome::Fallback(format!("translation: {why}")),
    }
    out.elapsed_ms += started.elapsed().as_millis() as u64;
    out
}

#[derive(Clone, serde::Serialize)]
struct RanEvent<'a> {
    outcome: &'a Outcome,
    elapsed_ms: u64,
    app: Option<&'a str>,
    style: &'a str,
}

/// Tell the window how the last dictation went, so a silent fallback is
/// never invisible.
fn announce(app: &AppHandle, result: &LobaResult) {
    let _ = app.emit(
        "loba:ran",
        RanEvent {
            outcome: &result.outcome,
            elapsed_ms: result.elapsed_ms,
            app: result.app.name.as_deref(),
            style: &result.style.id,
        },
    );
}

/// Persist what the pipeline did for this history entry, then nudge the
/// history panel (after the write, so it never renders a row without it).
pub fn record_history(
    app: &AppHandle,
    hm: &crate::managers::history::HistoryManager,
    history_id: i64,
    result: &LobaResult,
) {
    let (outcome, detail) = match &result.outcome {
        Outcome::Cleaned => ("cleaned", None),
        Outcome::TimedOut => ("timed_out", None),
        Outcome::Skipped(d) => ("skipped", Some(d.as_str())),
        Outcome::Fallback(d) => ("fallback", Some(d.as_str())),
    };
    if let Err(e) = hm.save_loba_meta(
        history_id,
        result.app.name.as_deref(),
        &result.style.id,
        outcome,
        detail,
        result.elapsed_ms,
    ) {
        log::error!("Failed to save L.O.B.A history metadata: {e}");
    }
    let _ = app.emit("loba:history-changed", history_id);
}

/// Recording is live: pause media if the user asked for that. Runs on the
/// recording-readiness thread, before the start chime.
pub fn pause_media(app: &AppHandle) {
    if state(app).is_some_and(|s| s.config().pause_media) {
        loba_core::media::pause();
    }
}

/// Whether another app is making sound right now (for muting early).
pub fn other_sound_playing() -> bool {
    loba_core::media::other_sound_playing()
}

/// Recording stopped or was cancelled: resume what `pause_media` paused.
/// Checks the flag, not the setting, so turning the option off mid-dictation
/// still resumes.
pub fn resume_media() {
    loba_core::media::resume();
}

/// Shorter than this and a press was a chord passing through (⌥⌘I while
/// the dictation hotkey is ⌘⌥), not speech: nothing is transcribed or pasted.
pub const MIN_DICTATION_MS: u32 = 300;

pub fn too_short(samples: &[f32]) -> bool {
    let min = crate::audio_toolkit::constants::WHISPER_SAMPLE_RATE * MIN_DICTATION_MS / 1000;
    samples.len() < min as usize
}

/// A dictation was pasted: add it to Home's totals. Command-mode answers
/// aren't dictations and don't count.
pub fn count_dictation(app: &AppHandle, text: &str) {
    if let Some(s) = state(app) {
        s.count(text);
        let _ = app.emit("loba:stats-changed", ());
    }
}

/// Text landed: settle the menu bar glyph and play the settle sound on the
/// frame where the full stop drops in, so eye and ear get one event.
pub fn on_pasted(app: &AppHandle) {
    crate::tray::play_settle(app);
    // play_settle's frames: 40 ms lead-in, then 120 ms per frame; the full
    // stop appears on the third. With Reduce Motion there is no animation to
    // sync to, so the sound plays straight away.
    let delay = if loba_core::frontmost::reduce_motion() {
        0
    } else {
        40 + 2 * 120
    };
    let app = app.clone();
    std::thread::spawn(move || {
        std::thread::sleep(std::time::Duration::from_millis(delay));
        crate::audio_feedback::play_feedback_sound(&app, crate::audio_feedback::SoundType::Settle);
    });
}
