import { invoke } from "@tauri-apps/api/core";

// Hand-typed mirror of src-tauri/src/loba/commands.rs. The specta export in
// bindings.ts regenerates these on the next debug run; this file keeps the
// L.O.B.A surface readable in one place.

export interface LobaConfig {
  cleanup_enabled: boolean;
  ollama_url: string;
  model: string;
  timeout_ms: number;
  command_timeout_ms: number;
  /** light trims fillers; polished rewrites for clarity. */
  edit_level: "light" | "polished";
  /** Used instead of timeout_ms when edit_level is polished. */
  polished_timeout_ms: number;
  /** Press play/pause around a dictation when media is playing. */
  pause_media: boolean;
  /** Languages the user speaks. Empty: trust the speech model's guess. */
  languages: string[];
  /** The language to type in. Null: the words come out as spoken. */
  translate_to?: string | null;
  /** Meetings keep audio, or audio and video of a picked window. */
  meeting_capture: "audio" | "video";
  /** The app the last meeting's call was in; null for the whole Mac. */
  meeting_app: string | null;
  keep_alive: string;
}

export interface DictionaryEntry {
  term: string;
  sounds_like: string[];
}

export interface Dictionary {
  entries: DictionaryEntry[];
}

export interface Style {
  tone: string;
  /** false = literal: dictionary only, no LLM. */
  rewrite: boolean;
}

export interface Styles {
  default: string;
  styles: Record<string, Style>;
  apps: Record<string, string>;
  window_titles: Record<string, string>;
}

export interface AppContext {
  name: string | null;
  bundle_id: string | null;
  window_title: string | null;
}

export interface Probe {
  app: AppContext;
  style: { id: string; style: Style; matched_by: string | null };
}

export interface HistoryRow {
  id: number;
  timestamp: number;
  raw: string;
  cleaned: string | null;
  app: string | null;
  style: string | null;
  outcome: "cleaned" | "timed_out" | "fallback" | "skipped" | null;
  detail: string | null;
  elapsed_ms: number | null;
}

export interface StatsView {
  dictations: number;
  words: number;
  days: number;
  streak: number;
  minutes_saved: number;
}

export type Speaker = "you" | "others";

export interface Segment {
  start_ms: number;
  speaker: Speaker;
  text: string;
  /** Which voice on the call, when voices were told apart. */
  voice?: number | null;
}

export interface Meeting {
  id: string;
  /** Unix seconds. */
  started_at: number;
  duration_ms: number;
  segments: Segment[];
  /** Markdown. */
  recap: string | null;
  recap_error: string | null;
  /** False when only the microphone was recorded. */
  system_audio: boolean;
  /** Names given to voices, keyed by voice number. */
  names: Record<string, string>;
  /** The recording kept with the meeting, if any. */
  media: { kind: "audio" | "video"; file: string } | null;
}

export interface MeetingApp {
  bundle_id: string;
  name: string;
  /** Making sound right now. */
  playing: boolean;
}

export interface MeetingSetup {
  apps: MeetingApp[];
  /** macOS lets L.O.B.A record other apps' sound. */
  system_audio_allowed: boolean;
  last_app: string | null;
}

export interface VoiceModelStatus {
  installed: boolean;
  downloading: boolean;
  size_bytes: number;
}

export interface MeetingSummary {
  id: string;
  started_at: number;
  duration_ms: number;
  segments: number;
  has_recap: boolean;
  preview: string;
}

export interface MeetingStatus {
  phase: "idle" | "recording" | "summarizing";
  id: string | null;
  elapsed_ms: number;
  segments: number;
  system_audio: boolean;
}

export interface SponsorPack {
  id: string;
  house: boolean;
  brand: string;
  headline: string;
  body: string;
  cta: string;
  /** https or mailto. */
  link: string;
  media_kind: "none" | "image" | "video";
  seconds: number;
}

export interface SponsorAd {
  pack: SponsorPack;
  /** Local copy, already checked against the signed hash. */
  media_path: string | null;
}

export interface SponsorStatus {
  free_days_left: number;
  shown_today: boolean;
}

export const loba = {
  getConfig: () => invoke<LobaConfig>("loba_get_config"),
  setConfig: (config: LobaConfig) =>
    invoke<LobaConfig>("loba_set_config", { config }),
  /** Rejects when Ollama is not reachable. */
  listModels: () => invoke<string[]>("loba_list_models"),
  dataDir: () => invoke<string>("loba_data_dir"),
  getDictionary: () => invoke<Dictionary>("loba_get_dictionary"),
  /** Normalises (trims, dedupes) and returns what was actually saved. */
  setDictionary: (dictionary: Dictionary) =>
    invoke<Dictionary>("loba_set_dictionary", { dictionary }),
  getStyles: () => invoke<Styles>("loba_get_styles"),
  setStyles: (styles: Styles) => invoke<Styles>("loba_set_styles", { styles }),
  probeFrontmost: (delayMs: number) =>
    invoke<Probe>("loba_probe_frontmost", { delayMs }),
  history: (limit = 50) => invoke<HistoryRow[]>("loba_history", { limit }),
  copy: (text: string) => invoke<void>("loba_copy", { text }),
  /** Transcribe a past dictation again in `language`; returns the new text,
   *  already on the clipboard. */
  redoDictation: (id: number, language: string) =>
    invoke<string>("loba_redo_dictation", { id, language }),
  stats: () => invoke<StatsView>("loba_get_stats"),
  /** In video mode this opens the window picker first; rejects with
   *  "cancelled" when it's closed without a choice. */
  /** `callApp`: bundle id of the app the call is in, or null for the whole Mac. */
  meetingStart: (callApp: string | null) =>
    invoke<MeetingStatus>("loba_meeting_start", { callApp }),
  meetingSetup: () => invoke<MeetingSetup>("loba_meeting_setup"),
  /** Full path of the meeting's recording, or null. */
  meetingMedia: (id: string) =>
    invoke<string | null>("loba_meeting_media", { id }),
  /** Resolves with the id; the recap arrives later (loba:meetings-changed). */
  meetingStop: () => invoke<string>("loba_meeting_stop"),
  meetingStatus: () => invoke<MeetingStatus>("loba_meeting_status"),
  meetings: () => invoke<MeetingSummary[]>("loba_meetings"),
  meeting: (id: string) => invoke<Meeting>("loba_meeting", { id }),
  meetingDelete: (id: string) => invoke<void>("loba_meeting_delete", { id }),
  meetingRecap: (id: string) => invoke<void>("loba_meeting_recap", { id }),
  meetingMarkdown: (id: string, title: string) =>
    invoke<string>("loba_meeting_markdown", { id, title }),
  voiceModelStatus: () => invoke<VoiceModelStatus>("loba_voice_model_status"),
  /** Progress: loba:voice-model-progress; done: loba:voice-model. */
  voiceModelDownload: () => invoke<void>("loba_voice_model_download"),
  renameVoice: (id: string, voice: number, name: string) =>
    invoke<Meeting>("loba_meeting_rename_voice", { id, voice, name }),
  openScreenRecordingSettings: () =>
    invoke<void>("loba_open_screen_recording_settings"),
  /** Today's sponsor when one is due, else null. */
  sponsorDue: () => invoke<SponsorAd | null>("loba_sponsor_due"),
  /** Today's sponsor whatever the schedule (Settings, to try it). */
  sponsorPreview: () => invoke<SponsorAd>("loba_sponsor_preview"),
  sponsorShown: () => invoke<void>("loba_sponsor_shown"),
  /** The built-in recap model, used when Ollama isn't running. */
  builtinInstalled: () => invoke<boolean>("loba_builtin_installed"),
  /** Progress: loba:builtin-progress, (bytes so far, total bytes). */
  builtinDownload: () => invoke<void>("loba_builtin_download"),
  sponsorStatus: () => invoke<SponsorStatus>("loba_sponsor_status"),
};
