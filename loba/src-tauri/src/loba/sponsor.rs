//! The daily sponsor, Tauri side: fetch, verify, cache, and the schedule
//! file. The rules themselves live in `loba_core::sponsor`.

use super::LobaState;
use loba_core::sponsor::{self, Pack, Schedule, Signed};
use serde::Serialize;
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::Duration;
use tauri::State;

/// Media larger than this is refused (a 15 s clip fits well under it).
const MAX_MEDIA: usize = 20 * 1024 * 1024;

static FILE: Mutex<()> = Mutex::new(());

#[derive(Debug, Clone, Serialize, specta::Type)]
pub struct SponsorAd {
    pub pack: Pack,
    /// Local copy of the image or video, checked against the pack's hash.
    pub media_path: Option<String>,
}

#[derive(Debug, Clone, Serialize, specta::Type)]
pub struct SponsorStatus {
    /// Days before the first ad (0 once they've started).
    pub free_days_left: i64,
    pub shown_today: bool,
}

fn today() -> String {
    chrono::Local::now().format("%Y-%m-%d").to_string()
}

/// For people who used L.O.B.A before ads existed, the free week counts
/// from when their settings were first written, not from this update.
fn first_day(dir: &Path) -> String {
    std::fs::metadata(dir.join("config.json"))
        .and_then(|m| m.created().or_else(|_| m.modified()))
        .map(|t| {
            chrono::DateTime::<chrono::Local>::from(t)
                .format("%Y-%m-%d")
                .to_string()
        })
        .unwrap_or_else(|_| today())
}

fn load(dir: &Path) -> Schedule {
    let _g = FILE.lock().unwrap_or_else(|p| p.into_inner());
    let path = dir.join("sponsor.json");
    if let Some(s) = std::fs::read(&path)
        .ok()
        .and_then(|b| serde_json::from_slice::<Schedule>(&b).ok())
    {
        return s;
    }
    let s = Schedule::new(&first_day(dir));
    write(dir, &s);
    s
}

fn save(dir: &Path, update: impl FnOnce(&mut Schedule)) {
    let mut s = load(dir);
    update(&mut s);
    let _g = FILE.lock().unwrap_or_else(|p| p.into_inner());
    write(dir, &s);
}

fn write(dir: &Path, s: &Schedule) {
    let tmp = dir.join("sponsor.json.tmp");
    let ok = serde_json::to_vec_pretty(s)
        .map_err(|e| e.to_string())
        .and_then(|b| std::fs::write(&tmp, b).map_err(|e| e.to_string()))
        .and_then(|_| std::fs::rename(&tmp, dir.join("sponsor.json")).map_err(|e| e.to_string()));
    if let Err(e) = ok {
        log::warn!("Could not save sponsor schedule: {e}");
    }
}

fn client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .timeout(Duration::from_secs(10))
        .user_agent("LOBA")
        .build()
        .map_err(|e| e.to_string())
}

async fn fetch() -> Result<Signed, String> {
    let r = client()?
        .get(sponsor::ENDPOINT)
        .send()
        .await
        .map_err(|e| e.to_string())?;
    if r.status() == reqwest::StatusCode::NO_CONTENT {
        return Err("no sponsor today".into());
    }
    if !r.status().is_success() {
        return Err(format!("sponsor server said {}", r.status()));
    }
    r.json::<Signed>().await.map_err(|e| e.to_string())
}

/// Today's verified ad: the cached one if it was signed for today,
/// otherwise a fresh one, otherwise (offline) any cached one not yet expired.
async fn current(dir: &Path) -> Option<Pack> {
    let today = today();
    let cached = load(dir).cached;
    let valid = |s: &Signed| sponsor::verify(s, &today).ok();
    if let Some(p) = cached.as_ref().and_then(valid).filter(|p| p.day == today) {
        return Some(p);
    }
    match fetch().await {
        Ok(signed) => match sponsor::verify(&signed, &today) {
            Ok(p) => {
                save(dir, |s| s.cached = Some(signed));
                Some(p)
            }
            Err(e) => {
                log::warn!("Sponsor ad refused: {e}");
                cached.as_ref().and_then(valid)
            }
        },
        Err(e) => {
            log::info!("No fresh sponsor ad: {e}");
            cached.as_ref().and_then(valid)
        }
    }
}

/// Download the ad's media once and keep it only if its hash matches.
async fn media(dir: &Path, p: &Pack) -> Result<Option<PathBuf>, String> {
    let (Some(url), Some(sha)) = (p.media_url.as_deref(), p.media_sha256.as_deref()) else {
        return Ok(None);
    };
    let ext = if p.media_kind == "video" {
        "mp4".to_string()
    } else {
        let tail = url.rsplit('.').next().unwrap_or("").to_ascii_lowercase();
        match tail.as_str() {
            "png" | "jpg" | "jpeg" | "webp" | "gif" => tail,
            _ => "img".into(),
        }
    };
    let folder = dir.join("sponsor");
    let file = folder.join(format!("{sha}.{ext}"));
    if std::fs::read(&file).is_ok_and(|b| sponsor::sha256_hex(&b) == sha) {
        return Ok(Some(file));
    }
    let bytes = client()?
        .get(url)
        .send()
        .await
        .map_err(|e| e.to_string())?
        .bytes()
        .await
        .map_err(|e| e.to_string())?;
    if bytes.len() > MAX_MEDIA {
        return Err("sponsor media is too large".into());
    }
    if sponsor::sha256_hex(&bytes) != sha {
        return Err("sponsor media does not match its signature".into());
    }
    std::fs::create_dir_all(&folder).map_err(|e| e.to_string())?;
    // Keep only the current ad's file.
    if let Ok(rd) = std::fs::read_dir(&folder) {
        for e in rd.flatten() {
            let _ = std::fs::remove_file(e.path());
        }
    }
    std::fs::write(&file, &bytes).map_err(|e| e.to_string())?;
    Ok(Some(file))
}

async fn ad(dir: &Path) -> Option<SponsorAd> {
    let pack = current(dir).await?;
    let media_path = match media(dir, &pack).await {
        Ok(m) => m.map(|p| p.display().to_string()),
        Err(e) => {
            // Without its picture the ad still reads fine as text.
            log::warn!("Sponsor media skipped: {e}");
            None
        }
    };
    Some(SponsorAd { pack, media_path })
}

/// Today's ad if one is due (free week over, none shown today).
#[tauri::command]
#[specta::specta]
pub async fn loba_sponsor_due(
    state: State<'_, Arc<LobaState>>,
) -> Result<Option<SponsorAd>, String> {
    let dir = state.dir().clone();
    if !load(&dir).due(&today()) {
        return Ok(None);
    }
    Ok(ad(&dir).await)
}

/// Today's ad regardless of the schedule, for trying it out in Settings.
#[tauri::command]
#[specta::specta]
pub async fn loba_sponsor_preview(state: State<'_, Arc<LobaState>>) -> Result<SponsorAd, String> {
    let dir = state.dir().clone();
    ad(&dir).await.ok_or_else(|| {
        "Couldn't reach the sponsor server. Check the connection and try again.".into()
    })
}

/// The ad was put on screen: no more today.
#[tauri::command]
#[specta::specta]
pub fn loba_sponsor_shown(state: State<'_, Arc<LobaState>>) {
    let t = today();
    save(state.dir(), |s| s.last_shown = Some(t));
}

#[tauri::command]
#[specta::specta]
pub fn loba_sponsor_status(state: State<'_, Arc<LobaState>>) -> SponsorStatus {
    let s = load(state.dir());
    let t = today();
    SponsorStatus {
        free_days_left: s.free_days_left(&t),
        shown_today: s.last_shown.as_deref() == Some(t.as_str()),
    }
}
