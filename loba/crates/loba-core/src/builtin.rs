//! The built-in recap model: Qwen3 1.7B, 8-bit GGUF, run inside the app.
//!
//! Used when Ollama isn't running, so a recap never needs a server. The
//! files are downloaded once into the app's data folder and checked against
//! pinned SHA-256 hashes before they are used. Runs on the Mac's GPU through
//! Metal when it can, and on the CPU otherwise.

use candle_core::quantized::gguf_file;
use candle_core::{Device, Tensor};
use candle_transformers::generation::LogitsProcessor;
use candle_transformers::models::quantized_qwen3::ModelWeights;
use sha2::{Digest, Sha256};
use std::fs::File;
use std::io::Write;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use tokenizers::Tokenizer;

const MODEL: &str = "Qwen3-1.7B-Q8_0.gguf";
const MODEL_URL: &str =
    "https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q8_0.gguf";
const MODEL_SHA256: &str = "061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a";
const MODEL_BYTES: u64 = 1_834_426_016;

const TOKENIZER: &str = "Qwen3-1.7B-tokenizer.json";
const TOKENIZER_URL: &str = "https://huggingface.co/Qwen/Qwen3-1.7B/resolve/main/tokenizer.json";
const TOKENIZER_SHA256: &str = "aeb13307a71acd8fe81861d94ad54ab689df773318809eed3cbe794b4492dae4";

/// Qwen3's end-of-turn tokens.
const END_TOKENS: [&str; 2] = ["<|im_end|>", "<|endoftext|>"];

/// Low temperature: a recap should say what was said, not invent.
const TEMPERATURE: f64 = 0.4;
const TOP_P: f64 = 0.9;

struct Loaded {
    model: ModelWeights,
    tokenizer: Tokenizer,
    device: Device,
}

/// Loaded once and kept between recap parts; `unload` frees it.
static LOADED: Mutex<Option<Loaded>> = Mutex::new(None);

/// Both files are present, and the model is the size it should be.
/// (Hashes are checked when the file is downloaded, not on every start.)
pub fn installed(dir: &Path) -> bool {
    let model = dir.join(MODEL);
    let tokenizer = dir.join(TOKENIZER);
    std::fs::metadata(&model).is_ok_and(|m| m.len() == MODEL_BYTES) && tokenizer.is_file()
}

/// Download both files into `dir`, verify them, and keep them only if the
/// hashes match. `progress` gets (bytes so far, total bytes) for the model.
pub async fn download(dir: &Path, mut progress: impl FnMut(u64, u64)) -> Result<(), String> {
    std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    let client = reqwest::Client::builder()
        .user_agent("LOBA")
        .build()
        .map_err(|e| e.to_string())?;
    fetch(
        &client,
        TOKENIZER_URL,
        &dir.join(TOKENIZER),
        TOKENIZER_SHA256,
        0,
        |_, _| {},
    )
    .await?;
    fetch(
        &client,
        MODEL_URL,
        &dir.join(MODEL),
        MODEL_SHA256,
        MODEL_BYTES,
        &mut progress,
    )
    .await?;
    Ok(())
}

async fn fetch(
    client: &reqwest::Client,
    url: &str,
    to: &Path,
    sha256: &str,
    expected: u64,
    mut progress: impl FnMut(u64, u64),
) -> Result<(), String> {
    if to.is_file() && file_sha256(to)? == sha256 {
        return Ok(());
    }
    let part = to.with_extension("part");
    let mut res = client
        .get(url)
        .send()
        .await
        .and_then(|r| r.error_for_status())
        .map_err(|e| format!("Couldn't download the recap model: {e}"))?;
    let total = res.content_length().unwrap_or(expected);
    let mut out = File::create(&part).map_err(|e| e.to_string())?;
    let mut hash = Sha256::new();
    let mut done = 0u64;
    while let Some(chunk) = res
        .chunk()
        .await
        .map_err(|e| format!("The download stopped: {e}"))?
    {
        out.write_all(&chunk).map_err(|e| e.to_string())?;
        hash.update(&chunk);
        done += chunk.len() as u64;
        progress(done, total);
    }
    out.sync_all().map_err(|e| e.to_string())?;
    drop(out);
    if hex(&hash.finalize()) != sha256 {
        let _ = std::fs::remove_file(&part);
        return Err(
            "The recap model didn't match its checksum, so it was thrown away. Try again.".into(),
        );
    }
    std::fs::rename(&part, to).map_err(|e| e.to_string())
}

fn file_sha256(path: &Path) -> Result<String, String> {
    let mut f = File::open(path).map_err(|e| e.to_string())?;
    let mut hash = Sha256::new();
    std::io::copy(&mut f, &mut hash).map_err(|e| e.to_string())?;
    Ok(hex(&hash.finalize()))
}

fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

fn load(dir: &Path) -> Result<Loaded, String> {
    let device = best_device();
    let tokenizer = Tokenizer::from_file(dir.join(TOKENIZER)).map_err(|e| e.to_string())?;
    let path: PathBuf = dir.join(MODEL);
    let mut file = File::open(&path).map_err(|e| e.to_string())?;
    let content = gguf_file::Content::read(&mut file).map_err(|e| e.to_string())?;
    let model = ModelWeights::from_gguf(content, &mut file, &device).map_err(|e| e.to_string())?;
    Ok(Loaded {
        model,
        tokenizer,
        device,
    })
}

fn best_device() -> Device {
    #[cfg(target_os = "macos")]
    if let Ok(d) = Device::new_metal(0) {
        return d;
    }
    Device::Cpu
}

/// Write an answer to `system` + `user`, at most `max_tokens` long.
/// Loads the model the first time (a few seconds), then reuses it.
pub fn generate(dir: &Path, system: &str, user: &str, max_tokens: usize) -> Result<String, String> {
    let mut slot = LOADED.lock().unwrap_or_else(|p| p.into_inner());
    if slot.is_none() {
        *slot = Some(load(dir)?);
    }
    let loaded = slot.as_mut().expect("loaded just above");
    loaded.model.clear_kv_cache();

    // Qwen3's chat format. The empty think block turns its reasoning off:
    // a recap needs the answer, not the scratch work.
    let prompt = format!(
        "<|im_start|>system\n{system}<|im_end|>\n<|im_start|>user\n{user}<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"
    );
    let encoding = loaded
        .tokenizer
        .encode(prompt, false)
        .map_err(|e| e.to_string())?;
    let end: Vec<u32> = END_TOKENS
        .iter()
        .filter_map(|t| loaded.tokenizer.token_to_id(t))
        .collect();

    let mut sampler = LogitsProcessor::new(299_792_458, Some(TEMPERATURE), Some(TOP_P));
    let mut out: Vec<u32> = Vec::new();
    // The prompt goes in whole; after that, one token at a time. `pos` is how
    // many tokens the model has already seen, which is where the next ones go.
    let mut feed: Vec<u32> = encoding.get_ids().to_vec();
    let mut pos = 0usize;
    for _ in 0..max_tokens {
        let input = Tensor::new(feed.as_slice(), &loaded.device)
            .and_then(|t| t.unsqueeze(0))
            .map_err(|e| e.to_string())?;
        let logits = loaded
            .model
            .forward(&input, pos)
            .and_then(|l| l.squeeze(0))
            .and_then(|l| l.to_dtype(candle_core::DType::F32))
            .map_err(|e| e.to_string())?;
        pos += feed.len();
        let next = sampler.sample(&logits).map_err(|e| e.to_string())?;
        if end.contains(&next) {
            break;
        }
        out.push(next);
        feed = vec![next];
    }

    loaded
        .tokenizer
        .decode(&out, true)
        .map_err(|e| e.to_string())
}

/// Free the model's memory. The next recap loads it again.
pub fn unload() {
    *LOADED.lock().unwrap_or_else(|p| p.into_inner()) = None;
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Runs the real model. Needs the two files in the folder named by
    /// LOBA_MODEL_DIR; skipped otherwise: `cargo test builtin -- --ignored`.
    #[test]
    #[ignore]
    fn writes_a_short_answer() {
        let dir = PathBuf::from(std::env::var("LOBA_MODEL_DIR").expect("set LOBA_MODEL_DIR"));
        assert!(installed(&dir), "model files missing in {}", dir.display());
        let out = generate(
            &dir,
            "You write one short sentence.",
            "Summarise: the team agreed to ship the keyboard on Friday and fix the glide bug first.",
            80,
        )
        .expect("generate");
        println!("ANSWER: {out}");
        assert!(!out.trim().is_empty());
    }

    #[test]
    fn pinned_hashes_are_well_formed() {
        for h in [MODEL_SHA256, TOKENIZER_SHA256] {
            assert_eq!(h.len(), 64);
            assert!(h.bytes().all(|b| b.is_ascii_hexdigit()));
        }
    }
}
