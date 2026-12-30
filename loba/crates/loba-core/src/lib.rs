//! L.O.B.A — the layer between transcription and paste.
//!
//! raw transcript ─▶ dictionary ─▶ cleanup (local Ollama, hard budget)
//!                ─▶ dictionary ─▶ paste
//!
//! The raw transcript is always the floor: every stage may improve the text,
//! none may withhold it.

pub mod builtin;
pub mod cleanup;
pub mod command;
pub mod config;
pub mod dictionary;
pub mod frontmost;
pub mod languages;
pub mod media;
pub mod meeting;
pub mod meeting_apps;
pub mod modifiers;
pub mod ollama;
pub mod pipeline;
pub mod prompt;
pub mod recording;
pub mod screen_recording;
pub mod sponsor;
pub mod stats;
pub mod styles;
pub mod system_audio;
pub mod translate;
pub mod voices;

pub use cleanup::{clean, Cleaned, CleanupJob, Outcome};
pub use config::LobaConfig;
pub use dictionary::Dictionary;
pub use ollama::OllamaClient;
pub use styles::{AppContext, Styles};
