//! The daily sponsor: one short, hand-approved ad, at most once a day.
//!
//! The server (Supabase function `loba-sponsor`) signs each ad with an
//! Ed25519 key. This file carries the public half, and nothing plays unless
//! its signature checks out, so an ad can only come from the approved list.
//! No account, no device id and no tracking go with the request.
//!
//! The schedule: nothing in the first week, then one ad a day.

use base64::{engine::general_purpose::STANDARD, Engine};
use ring::signature::{UnparsedPublicKey, ED25519};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

pub const ENDPOINT: &str = "https://koqowugflyfxuyzbffty.supabase.co/functions/v1/loba-sponsor";

/// Public half of the signing key (raw 32 bytes, base64).
const PUBLIC_KEY: &str = "dTK2WiA253NxnjUIAlc1sniXg1WykE3GRh7TT9EwPEg=";

/// Days of use before the first ad.
pub const FREE_DAYS: i64 = 7;

/// What the server returns: the ad as a JSON string and its signature.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Signed {
    pub pack: String,
    pub sig: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, specta::Type)]
pub struct Pack {
    pub v: u32,
    pub id: String,
    /// L.O.B.A's own "sponsor us" ad, shown while no one has booked the day.
    pub house: bool,
    pub brand: String,
    pub headline: String,
    pub body: String,
    pub cta: String,
    pub link: String,
    pub media_url: Option<String>,
    /// "none", "image" or "video".
    pub media_kind: String,
    pub media_sha256: Option<String>,
    pub seconds: u32,
    /// The day it was signed for, and the last day it may be shown.
    pub day: String,
    pub expires: String,
}

/// Check the signature, then the contents. `today` is YYYY-MM-DD.
pub fn verify(signed: &Signed, today: &str) -> Result<Pack, String> {
    let key = STANDARD.decode(PUBLIC_KEY).map_err(|e| e.to_string())?;
    let sig = STANDARD
        .decode(signed.sig.trim())
        .map_err(|_| "bad signature encoding".to_string())?;
    UnparsedPublicKey::new(&ED25519, key)
        .verify(signed.pack.as_bytes(), &sig)
        .map_err(|_| "signature does not match".to_string())?;
    let p: Pack = serde_json::from_str(&signed.pack).map_err(|e| e.to_string())?;
    if p.v != 1 {
        return Err(format!("unknown ad version {}", p.v));
    }
    if p.expires.as_str() < today {
        return Err("ad has expired".into());
    }
    if !(p.link.starts_with("https://") || p.link.starts_with("mailto:")) {
        return Err("ad link must be https or mailto".into());
    }
    match p.media_kind.as_str() {
        "none" => {}
        "image" | "video" => {
            let ok_url = p
                .media_url
                .as_deref()
                .is_some_and(|u| u.starts_with("https://"));
            let ok_hash = p
                .media_sha256
                .as_deref()
                .is_some_and(|h| h.len() == 64 && h.bytes().all(|b| b.is_ascii_hexdigit()));
            if !ok_url || !ok_hash {
                return Err("ad media is incomplete".into());
            }
        }
        other => return Err(format!("unknown media kind {other}")),
    }
    if !(5..=15).contains(&p.seconds) {
        return Err("ad must run 5 to 15 seconds".into());
    }
    Ok(p)
}

/// Lowercase hex SHA-256, for checking downloaded media against the pack.
pub fn sha256_hex(bytes: &[u8]) -> String {
    Sha256::digest(bytes)
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect()
}

/// What's remembered between launches.
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
pub struct Schedule {
    /// The first day L.O.B.A was used (YYYY-MM-DD).
    pub first_day: String,
    /// The last day an ad was shown.
    #[serde(default)]
    pub last_shown: Option<String>,
    /// The last verified ad, so an offline day can still use it.
    #[serde(default)]
    pub cached: Option<Signed>,
}

impl Schedule {
    pub fn new(first_day: &str) -> Self {
        Schedule {
            first_day: first_day.into(),
            ..Default::default()
        }
    }

    /// Days left before ads start (0 once they have).
    pub fn free_days_left(&self, today: &str) -> i64 {
        match (day_number(&self.first_day), day_number(today)) {
            (Some(a), Some(b)) => (FREE_DAYS - (b - a)).max(0),
            _ => FREE_DAYS,
        }
    }

    /// True when today's ad hasn't been shown and the free week is over.
    pub fn due(&self, today: &str) -> bool {
        self.free_days_left(today) == 0 && self.last_shown.as_deref() != Some(today)
    }
}

/// Days since 1970-01-01 for a YYYY-MM-DD date.
pub fn day_number(date: &str) -> Option<i64> {
    let mut it = date.splitn(3, '-').map(|p| p.parse::<i64>().ok());
    let (y, m, d) = (it.next()??, it.next()??, it.next()??);
    if !(1..=12).contains(&m) || !(1..=31).contains(&d) {
        return None;
    }
    // Howard Hinnant's days_from_civil.
    let y = if m <= 2 { y - 1 } else { y };
    let era = y.div_euclid(400);
    let yoe = y - era * 400;
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    Some(era * 146097 + doe - 719468)
}

#[cfg(test)]
mod tests {
    use super::*;

    // A real reply from the server (the house ad), captured 2026-12-06.
    fn real() -> Signed {
        Signed {
            pack: r#"{"v":1,"id":"3024285d-b5e7-4433-9266-d4cb0b5d07be","house":true,"brand":"L.O.B.A","headline":"Your brand here, for 15 seconds","body":"L.O.B.A is free because a few sponsors pay for it. One ad a day, no tracking, every ad approved by hand.","cta":"Sponsor L.O.B.A","link":"mailto:reach@asmbly.tech?subject=Sponsoring%20L.O.B.A","media_url":null,"media_kind":"none","media_sha256":null,"seconds":15,"day":"2026-12-06","expires":"2026-12-08"}"#.into(),
            sig: "PxCYNSGsFQcO3JmY6R3GyKgqY+NErGKX+GPYt5zp7Jb3e2m+yn733oo7ST1zehvv7xevd+xfmeVB5b0vNLilBQ==".into(),
        }
    }

    #[test]
    fn accepts_a_signed_ad() {
        let p = verify(&real(), "2026-12-06").unwrap();
        assert!(p.house);
        assert_eq!(p.seconds, 15);
    }

    #[test]
    fn rejects_a_changed_ad() {
        let mut s = real();
        s.pack = s.pack.replace("15 seconds", "16 seconds");
        assert!(verify(&s, "2026-12-06").is_err());
    }

    #[test]
    fn rejects_an_expired_ad() {
        assert!(verify(&real(), "2026-12-09").is_err());
    }

    #[test]
    fn first_week_is_free_then_once_a_day() {
        let mut s = Schedule::new("2026-12-01");
        assert_eq!(s.free_days_left("2026-12-01"), 7);
        assert!(!s.due("2026-12-07"));
        assert!(s.due("2026-12-08"));
        s.last_shown = Some("2026-12-08".into());
        assert!(!s.due("2026-12-08"));
        assert!(s.due("2026-12-09"));
    }

    #[test]
    fn day_numbers() {
        assert_eq!(day_number("1970-01-01"), Some(0));
        assert_eq!(day_number("2026-12-06"), Some(20793));
        assert_eq!(
            day_number("2024-03-01").unwrap() - day_number("2024-02-28").unwrap(),
            2
        );
        assert_eq!(day_number("nope"), None);
    }

    #[test]
    fn hashes() {
        assert_eq!(
            sha256_hex(b"abc"),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }
}
