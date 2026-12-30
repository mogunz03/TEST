//! Speak in one language, type in another.
//!
//! Whisper translates speech into English when it can. Every other target
//! goes through the local model after transcription: the same model that
//! writes recaps, so nothing leaves the Mac.

use crate::languages::OFFERED;
use crate::meeting::{ask, Engine};

/// The English name the model reads, for a Whisper code.
pub fn language_name(code: &str) -> Option<&'static str> {
    Some(match code {
        "en" => "English",
        "fr" => "French",
        "zh" => "Simplified Chinese",
        "es" => "Spanish",
        "de" => "German",
        "it" => "Italian",
        "pt" => "Portuguese",
        "ja" => "Japanese",
        "ko" => "Korean",
        "sw" => "Swahili",
        _ => return None,
    })
}

/// The instruction for one target. An unknown code is an error, not a guess.
pub fn rules(target: &str) -> Result<String, String> {
    let name = language_name(target).ok_or_else(|| format!("no translation into '{target}'"))?;
    Ok(format!(
        "You translate the user's text into {name}. The text may be in any language. \
         Reply with only the {name} translation: no quotes, no notes, no label. \
         If the text is already in {name}, return it unchanged. Keep names, numbers \
         and the speaker's meaning."
    ))
}

/// Take the translation out of whatever the model wrapped it in.
pub fn clean(answer: &str) -> String {
    let mut s = answer.trim().to_string();
    for label in ["Translation:", "Translated text:", "Translation -"] {
        if let Some(rest) = s.strip_prefix(label) {
            s = rest.trim().to_string();
            break;
        }
    }
    const QUOTES: &[(char, char)] = &[
        ('"', '"'),
        ('\u{201c}', '\u{201d}'),
        ('\u{300c}', '\u{300d}'),
        ('\u{00ab}', '\u{00bb}'),
    ];
    for (open, close) in QUOTES {
        if s.chars().count() >= 2 && s.starts_with(*open) && s.ends_with(*close) {
            s = s
                .trim_start_matches(*open)
                .trim_end_matches(*close)
                .trim()
                .to_string();
            break;
        }
    }
    s
}

/// Translate `text` into `target`. Errors when the model fails or answers nothing.
pub async fn translate(engine: &Engine<'_>, target: &str, text: &str) -> Result<String, String> {
    let rules = rules(target)?;
    let answer = ask(engine, &rules, text.to_string()).await?;
    let out = clean(&answer);
    if out.is_empty() {
        Err("the model gave an empty translation".into())
    } else {
        Ok(out)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_offered_language_has_a_name() {
        for code in OFFERED {
            assert!(language_name(code).is_some(), "no name for {code}");
        }
    }

    #[test]
    fn an_unknown_code_is_an_error() {
        assert!(rules("xx").is_err());
    }

    #[test]
    fn the_rules_name_the_target() {
        assert!(rules("fr").unwrap().contains("French"));
    }

    #[test]
    fn clean_keeps_only_the_translation() {
        assert_eq!(clean("Translation: \"Bonjour\""), "Bonjour");
        assert_eq!(clean("\u{201c}Hello\u{201d}"), "Hello");
        assert_eq!(clean("  Hello there.  "), "Hello there.");
    }
}
