//! Which app the call is in.
//!
//! A meeting records the other people from the Mac's sound. Recording the
//! whole Mac picks up music, notifications and other tabs; recording only
//! the call's app keeps "the others" to the people on the call. So a meeting
//! starts by choosing that app: the list is the call and browser apps that
//! are running, plus anything making sound right now.
//!
//! Browsers play sound from helper processes, so a choice covers its
//! helpers: Chrome is com.google.Chrome plus com.google.Chrome.helper…, and
//! Safari's sound comes from WebKit's processes.

use serde::{Deserialize, Serialize};
use specta::Type;

/// Apps people take calls in, in the order they're offered.
pub const CALL_APPS: &[(&str, &str)] = &[
    ("us.zoom.xos", "Zoom"),
    ("com.microsoft.teams2", "Microsoft Teams"),
    ("com.microsoft.teams", "Microsoft Teams"),
    ("com.google.Chrome", "Google Chrome"),
    ("com.apple.Safari", "Safari"),
    ("company.thebrowser.Browser", "Arc"),
    ("com.microsoft.edgemac", "Microsoft Edge"),
    ("com.brave.Browser", "Brave"),
    ("org.mozilla.firefox", "Firefox"),
    ("com.apple.FaceTime", "FaceTime"),
    ("com.tinyspeck.slackmacgap", "Slack"),
    ("com.hnc.Discord", "Discord"),
    ("com.tencent.xinWeChat", "WeChat"),
    ("com.bytedance.feishu", "Feishu"),
    ("com.electron.lark", "Lark"),
    ("com.cisco.webexmeetingsapp", "Webex"),
    ("Cisco-Systems.Spark", "Webex"),
    ("net.whatsapp.WhatsApp", "WhatsApp"),
    ("ru.keepcoder.Telegram", "Telegram"),
];

const OWN: &str = "app.loba.desktop";

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Type)]
pub struct MeetingApp {
    pub bundle_id: String,
    pub name: String,
    /// Making sound right now: very likely where the call is.
    pub playing: bool,
}

/// The app a sound-making process belongs to.
pub fn owner(bundle: &str) -> String {
    if bundle.starts_with("com.apple.WebKit") {
        return "com.apple.Safari".into();
    }
    let lower = bundle.to_ascii_lowercase();
    match lower.find(".helper") {
        Some(i) if i > 0 => bundle[..i].to_string(),
        _ => bundle.to_string(),
    }
}

fn known_name(bundle: &str) -> Option<&'static str> {
    CALL_APPS
        .iter()
        .find(|(b, _)| *b == bundle)
        .map(|(_, n)| *n)
}

/// What to offer. `running` is (bundle id, name) of running apps; `playing`
/// is the bundle ids of processes making sound. Apps making sound come
/// first, then the call apps that are open, in CALL_APPS order.
pub fn offer(running: &[(String, String)], playing: &[String]) -> Vec<MeetingApp> {
    let name_of = |bundle: &str| -> String {
        known_name(bundle)
            .map(str::to_string)
            .or_else(|| {
                running
                    .iter()
                    .find(|(b, _)| b == bundle)
                    .map(|(_, n)| n.clone())
            })
            .unwrap_or_else(|| bundle.to_string())
    };
    let playing_owners: Vec<String> = playing.iter().map(|b| owner(b)).collect();
    let mut out: Vec<MeetingApp> = Vec::new();
    let mut push = |bundle: String, playing: bool| {
        if bundle == OWN || out.iter().any(|a| a.bundle_id == bundle) {
            return;
        }
        out.push(MeetingApp {
            name: name_of(&bundle),
            bundle_id: bundle,
            playing,
        });
    };
    for b in &playing_owners {
        push(b.clone(), true);
    }
    for (b, _) in CALL_APPS {
        if running.iter().any(|(r, _)| r == b) {
            push(b.to_string(), false);
        }
    }
    out
}

/// Of the apps ScreenCaptureKit lists, the ones whose sound counts as
/// `app`'s: the app itself and its helpers.
pub fn belongs_to(app: &str, candidate: &str) -> bool {
    owner(candidate) == app
}

/// Running apps as (bundle id, name). Empty off macOS.
pub fn running() -> Vec<(String, String)> {
    imp::running()
}

/// What to offer right now, from the live system.
pub fn current() -> Vec<MeetingApp> {
    let playing = crate::media::playing_bundle_ids().unwrap_or_default();
    offer(&running(), &playing)
}

#[cfg(target_os = "macos")]
mod imp {
    use objc2_app_kit::NSWorkspace;

    pub fn running() -> Vec<(String, String)> {
        let apps = NSWorkspace::sharedWorkspace().runningApplications();
        apps.iter()
            .filter_map(|a| {
                let bundle = a.bundleIdentifier()?.to_string();
                let name = a
                    .localizedName()
                    .map(|n| n.to_string())
                    .unwrap_or_else(|| bundle.clone());
                Some((bundle, name))
            })
            .collect()
    }
}

#[cfg(not(target_os = "macos"))]
mod imp {
    pub fn running() -> Vec<(String, String)> {
        Vec::new()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn r(xs: &[(&str, &str)]) -> Vec<(String, String)> {
        xs.iter()
            .map(|(a, b)| (a.to_string(), b.to_string()))
            .collect()
    }
    fn s(xs: &[&str]) -> Vec<String> {
        xs.iter().map(|x| x.to_string()).collect()
    }

    #[test]
    fn helpers_belong_to_their_browser() {
        assert_eq!(owner("com.google.Chrome.helper"), "com.google.Chrome");
        assert_eq!(
            owner("com.google.Chrome.helper.Renderer"),
            "com.google.Chrome"
        );
        assert_eq!(
            owner("com.microsoft.edgemac.helper"),
            "com.microsoft.edgemac"
        );
        assert_eq!(owner("com.apple.WebKit.GPU"), "com.apple.Safari");
        assert_eq!(owner("us.zoom.xos"), "us.zoom.xos");
        assert!(belongs_to("com.google.Chrome", "com.google.Chrome.helper"));
        assert!(!belongs_to("com.google.Chrome", "com.google.ChromeCanary"));
    }

    #[test]
    fn the_app_making_sound_comes_first_then_open_call_apps() {
        let running = r(&[
            ("com.apple.finder", "Finder"),
            ("us.zoom.xos", "zoom.us"),
            ("com.google.Chrome", "Google Chrome"),
            ("app.loba.desktop", "L.O.B.A"),
        ]);
        let apps = offer(
            &running,
            &s(&["com.google.Chrome.helper", "app.loba.desktop"]),
        );
        let ids: Vec<&str> = apps.iter().map(|a| a.bundle_id.as_str()).collect();
        assert_eq!(ids, ["com.google.Chrome", "us.zoom.xos"]);
        assert!(apps[0].playing && !apps[1].playing);
        assert_eq!(apps[1].name, "Zoom");
    }

    #[test]
    fn an_unknown_app_making_sound_is_offered_by_its_own_name() {
        let running = r(&[("com.example.Meet", "Meetly")]);
        let apps = offer(&running, &s(&["com.example.Meet"]));
        assert_eq!(apps.len(), 1);
        assert_eq!(apps[0].name, "Meetly");
        assert!(apps[0].playing);
    }

    #[test]
    fn nothing_open_means_nothing_offered() {
        assert!(offer(&[], &[]).is_empty());
    }
}
