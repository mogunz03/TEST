import React, { useCallback, useEffect, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { convertFileSrc } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { revealItemInDir } from "@tauri-apps/plugin-opener";
import { toast } from "sonner";
import { ArrowLeft, Copy, FolderOpen, RotateCw, Trash2 } from "lucide-react";
import {
  loba,
  type Meeting,
  type MeetingSetup,
  type MeetingSummary,
  type Segment,
  type VoiceModelStatus,
} from "../api";
import { Empty, PageTitle, Segmented } from "../controls";
import { useLoba } from "../useOllama";
import { Markdown } from "../Markdown";
import { SponsorCard, useDailySponsor } from "../Sponsor";
import { clock, useMeetingStatus } from "../meetingStatus";

export const MeetingsPage: React.FC = () => {
  const { t } = useTranslation("loba");
  const { status, elapsed } = useMeetingStatus();
  const [list, setList] = useState<MeetingSummary[]>([]);
  const [open, setOpen] = useState<string | null>(null);
  const [live, setLive] = useState<Segment[]>([]);
  const [busy, setBusy] = useState(false);

  const refresh = useCallback(() => {
    loba.meetings().then(setList);
  }, []);

  useEffect(() => {
    refresh();
    const a = listen("loba:meetings-changed", refresh);
    const b = listen<Segment>("loba:meeting-segment", (e) =>
      setLive((s) => [...s, e.payload].slice(-8)),
    );
    return () => {
      a.then((f) => f());
      b.then((f) => f());
    };
  }, [refresh]);

  const recording = status?.phase === "recording";
  const { config, save } = useLoba();
  const capture = config?.meeting_capture ?? "audio";

  const [choosing, setChoosing] = useState(false);

  const start = async (callApp: string | null) => {
    setChoosing(false);
    setBusy(true);
    setLive([]);
    try {
      await loba.meetingStart(callApp);
    } catch (e) {
      // Closing the window picker is a change of mind, not a failure.
      if (String(e) !== "cancelled") {
        toast.error(t("meetings.startFailed"), { description: String(e) });
      }
    } finally {
      setBusy(false);
    }
  };

  const stop = async () => {
    setBusy(true);
    try {
      const id = await loba.meetingStop();
      setOpen(id);
    } finally {
      setBusy(false);
    }
  };

  if (open) {
    return (
      <Detail
        id={open}
        summarizing={status?.phase === "summarizing" && status.id === open}
        onBack={() => setOpen(null)}
      />
    );
  }

  return (
    <div>
      <PageTitle title={t("meetings.title")} lede={t("meetings.lede")}>
        {recording ? (
          <button
            type="button"
            className="loba-btn loba-btn-primary"
            onClick={stop}
            disabled={busy}
          >
            {t("meetings.stop")}
          </button>
        ) : (
          <div className="flex items-center gap-2">
            <Segmented
              label={t("meetings.capture.label")}
              value={capture}
              onChange={(c) => save({ meeting_capture: c })}
              options={(["audio", "video"] as const).map((id) => ({
                id,
                label: t(`meetings.capture.${id}`),
              }))}
            />
            <button
              type="button"
              className="loba-btn loba-btn-primary"
              onClick={() => setChoosing(true)}
              disabled={busy || choosing}
            >
              {t("meetings.start")}
            </button>
          </div>
        )}
      </PageTitle>
      {!recording && (
        <p className="-mt-4 mb-7 text-[12px] text-faint text-end">
          {t(`meetings.capture.${capture}Note`)}
        </p>
      )}

      {choosing && !recording && (
        <CallChooser
          video={capture === "video"}
          onStart={start}
          onCancel={() => setChoosing(false)}
        />
      )}

      {recording && status && (
        <section className="loba-card px-5 py-4 mb-7">
          <div className="flex items-center gap-3 text-[13px]">
            <span className="loba-dot text-[#e5484d]" data-live="true" />
            <span className="text-ink font-medium">
              {t("meetings.recording")}
            </span>
            <span className="text-soft tabular-nums">{clock(elapsed)}</span>
            <span className="flex-1" />
            <span className="text-faint text-[12px]">
              {status.system_audio
                ? t("meetings.hearingBoth")
                : t("meetings.hearingYou")}
            </span>
          </div>
          {!status.system_audio && (
            <div className="mt-3 rounded-[9px] bg-void border border-line px-3.5 py-3 text-[12.5px] leading-[18px] text-soft flex items-start gap-3">
              <span className="flex-1">{t("meetings.noSystemAudio")}</span>
              <button
                type="button"
                className="loba-btn loba-btn-ghost h-[26px] shrink-0"
                onClick={() => loba.openScreenRecordingSettings()}
              >
                {t("meetings.openSettings")}
              </button>
            </div>
          )}
          <div className="mt-3 pt-3 border-t border-line flex flex-col gap-2">
            {live.length === 0 ? (
              <p className="text-[12.5px] text-faint">
                {t("meetings.listening")}
              </p>
            ) : (
              live.map((s, i) => <SegmentRow key={i} s={s} names={{}} />)
            )}
          </div>
        </section>
      )}

      <VoiceModelCard />

      {list.length === 0 && !recording && <Empty>{t("meetings.empty")}</Empty>}
      {list.length > 0 && (
        <ul className="loba-card divide-y divide-line">
          {list.map((m) => (
            <li key={m.id}>
              <button
                type="button"
                onClick={() => setOpen(m.id)}
                className="w-full text-start px-5 py-3.5 hover:bg-raised/60 transition-colors cursor-pointer first:rounded-t-[14px] last:rounded-b-[14px]"
              >
                <div className="flex items-baseline gap-3">
                  <span className="text-[13.5px] font-medium text-ink">
                    <When ts={m.started_at} />
                  </span>
                  <span className="text-[12px] text-faint tabular-nums">
                    {t("meetings.minutes", {
                      count: Math.max(1, Math.round(m.duration_ms / 60000)),
                    })}
                  </span>
                  <span className="flex-1" />
                  {status?.phase === "summarizing" && status.id === m.id ? (
                    <span className="text-[11.5px] text-soft">
                      {t("meetings.writing")}
                    </span>
                  ) : (
                    !m.has_recap && (
                      <span className="text-[11.5px] text-faint">
                        {t("meetings.noRecap")}
                      </span>
                    )
                  )}
                </div>
                {m.preview && (
                  <p className="mt-1 text-[12.5px] leading-[18px] text-soft line-clamp-2">
                    {m.preview}
                  </p>
                )}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
};

const When: React.FC<{ ts: number }> = ({ ts }) => {
  const { i18n } = useTranslation();
  return (
    <>
      {new Date(ts * 1000).toLocaleString(i18n.language, {
        weekday: "short",
        day: "numeric",
        month: "short",
        hour: "2-digit",
        minute: "2-digit",
        hour12: false,
      })}
    </>
  );
};

const letter = (v: number) =>
  v < 26 ? String.fromCharCode(65 + v) : String(v + 1);

/** "You", a name the user gave, "Speaker A", or "Others" for calls recorded
 *  before voices were told apart. */
function useSpeakerName() {
  const { t } = useTranslation("loba");
  return (s: Segment, names: Record<string, string>) =>
    s.speaker === "you"
      ? t("meetings.speaker.you")
      : s.voice != null
        ? (names[s.voice] ??
          t("meetings.speaker.voice", { letter: letter(s.voice) }))
        : t("meetings.speaker.others");
}

const SegmentRow: React.FC<{
  s: Segment;
  names: Record<string, string>;
  onRename?: (voice: number, name: string) => void;
  /** With a recording, the time jumps the player there. */
  onSeek?: (ms: number) => void;
}> = ({ s, names, onRename, onSeek }) => {
  const { t } = useTranslation("loba");
  const name = useSpeakerName()(s, names);
  return (
    <div className="grid grid-cols-[3.5rem_6.5rem_1fr] gap-x-3 text-[13px] leading-5">
      {onSeek ? (
        <button
          type="button"
          onClick={() => onSeek(s.start_ms)}
          title={t("meetings.playFrom")}
          className="text-start text-faint tabular-nums hover:text-steel cursor-pointer transition-colors"
        >
          {clock(s.start_ms)}
        </button>
      ) : (
        <span className="text-faint tabular-nums">{clock(s.start_ms)}</span>
      )}
      {onRename && s.voice != null ? (
        <VoiceName name={name} onSave={(n) => onRename(s.voice as number, n)} />
      ) : (
        <span
          className={`truncate ${s.speaker === "you" ? "text-ink font-medium" : "text-soft"}`}
        >
          {name}
        </span>
      )}
      <span className="text-ink select-text">{s.text}</span>
    </div>
  );
};

/** A speaker's name that turns into a text field on click. Enter or
 *  clicking away saves; Escape puts it back. Empty goes back to "Speaker A". */
const VoiceName: React.FC<{
  name: string;
  onSave: (name: string) => void;
  chip?: boolean;
}> = ({ name, onSave, chip }) => {
  const { t } = useTranslation("loba");
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(name);
  const base = chip
    ? "h-[26px] px-2.5 rounded-full border text-[12.5px]"
    : "text-[13px] -mx-1 px-1 rounded-[5px]";

  if (editing) {
    const done = (save: boolean) => {
      setEditing(false);
      if (save && draft.trim() !== name) onSave(draft);
    };
    return (
      <input
        autoFocus
        value={draft}
        maxLength={40}
        aria-label={t("meetings.rename")}
        onChange={(e) => setDraft(e.target.value)}
        onFocus={(e) => e.currentTarget.select()}
        onBlur={() => done(true)}
        onKeyDown={(e) => {
          if (e.key === "Enter") done(true);
          if (e.key === "Escape") done(false);
        }}
        className={`${base} min-w-0 bg-void border border-line-strong text-ink outline-none focus:border-steel ${chip ? "w-36" : "w-full"}`}
      />
    );
  }
  return (
    <button
      type="button"
      title={t("meetings.rename")}
      onClick={() => {
        setDraft(name);
        setEditing(true);
      }}
      className={`${base} truncate text-start text-soft hover:text-ink cursor-text transition-colors ${
        chip
          ? "border-line hover:border-line-strong"
          : "hover:bg-raised decoration-line-strong underline-offset-4 hover:underline decoration-dotted"
      }`}
    >
      {name}
    </button>
  );
};

/** Where is the call? Its app's sound becomes the other people; the mic
 *  stays "You". Apps making sound come first, and last time's choice is
 *  picked again. The list refreshes while open, since a call often starts
 *  making sound only after this is opened. */
const CallChooser: React.FC<{
  video: boolean;
  onStart: (callApp: string | null) => void;
  onCancel: () => void;
}> = ({ video, onStart, onCancel }) => {
  const { t } = useTranslation("loba");
  const [setup, setSetup] = useState<MeetingSetup | null>(null);
  // undefined: not chosen yet; null: the whole Mac.
  const [choice, setChoice] = useState<string | null | undefined>(undefined);

  useEffect(() => {
    let alive = true;
    const load = () =>
      loba.meetingSetup().then((s) => {
        if (alive) setSetup(s);
      });
    load();
    const timer = window.setInterval(load, 3000);
    return () => {
      alive = false;
      window.clearInterval(timer);
    };
  }, []);

  if (!setup) return null;
  const apps = setup.apps;
  const fallback =
    apps.find((a) => a.bundle_id === setup.last_app)?.bundle_id ??
    apps.find((a) => a.playing)?.bundle_id ??
    apps[0]?.bundle_id ??
    null;
  const picked = choice === undefined ? fallback : choice;

  const option = (id: string | null, name: string, playing: boolean) => {
    const on = picked === id;
    return (
      <button
        key={id ?? "whole"}
        type="button"
        role="radio"
        aria-checked={on}
        onClick={() => setChoice(id)}
        className={`w-full flex items-center gap-3 px-3.5 h-[40px] rounded-[9px] border text-start text-[13px] transition-colors cursor-pointer ${
          on
            ? "bg-raised border-line-strong text-ink"
            : "border-transparent text-soft hover:text-ink hover:bg-raised/60"
        }`}
      >
        <span
          className={`h-[14px] w-[14px] rounded-full border flex items-center justify-center ${
            on ? "border-ink" : "border-line-strong"
          }`}
        >
          {on && <span className="h-[6px] w-[6px] rounded-full bg-ink" />}
        </span>
        <span className="flex-1 truncate">{name}</span>
        {playing && (
          <span className="flex items-center gap-1.5 text-[11.5px] text-steel">
            <span className="loba-dot text-steel" data-live="true" />
            {t("meetings.chooser.playing")}
          </span>
        )}
      </button>
    );
  };

  return (
    <section className="loba-card px-5 py-4 mb-7">
      <div className="text-[13.5px] font-medium text-ink">
        {t("meetings.chooser.title")}
      </div>
      <p className="mt-1 text-[12.5px] leading-[18px] text-soft max-w-[460px]">
        {t("meetings.chooser.note")}
      </p>

      {!setup.system_audio_allowed && (
        <div className="mt-3 rounded-[9px] bg-void border border-line px-3.5 py-3 text-[12.5px] leading-[18px] text-soft flex items-start gap-3">
          <span className="flex-1">{t("meetings.chooser.notAllowed")}</span>
          <button
            type="button"
            className="loba-btn loba-btn-ghost h-[26px] shrink-0"
            onClick={() => loba.openScreenRecordingSettings()}
          >
            {t("meetings.openSettings")}
          </button>
        </div>
      )}

      <div
        role="radiogroup"
        aria-label={t("meetings.chooser.title")}
        className="mt-3 flex flex-col gap-1"
      >
        {apps.map((a) => option(a.bundle_id, a.name, a.playing))}
        {apps.length === 0 && (
          <p className="px-1 py-2 text-[12.5px] text-faint">
            {t("meetings.chooser.none")}
          </p>
        )}
        {option(null, t("meetings.chooser.whole"), false)}
      </div>

      <div className="mt-4 flex items-center justify-end gap-2">
        <button
          type="button"
          className="loba-btn loba-btn-quiet"
          onClick={onCancel}
        >
          {t("meetings.chooser.cancel")}
        </button>
        <button
          type="button"
          className="loba-btn loba-btn-primary"
          onClick={() => onStart(picked)}
        >
          {video ? t("meetings.startVideo") : t("meetings.chooser.start")}
        </button>
      </div>
    </section>
  );
};

/** Offer the voice model until it's installed. It also downloads by itself
 *  the first time a meeting records a call. */
const VoiceModelCard: React.FC = () => {
  const { t } = useTranslation("loba");
  const [status, setStatus] = useState<VoiceModelStatus | null>(null);
  const [pct, setPct] = useState<number | null>(null);

  useEffect(() => {
    loba.voiceModelStatus().then(setStatus);
    const a = listen<VoiceModelStatus>("loba:voice-model", (e) => {
      setStatus(e.payload);
      setPct(null);
    });
    const b = listen<{ downloaded: number; total: number }>(
      "loba:voice-model-progress",
      (e) => setPct(Math.round((e.payload.downloaded / e.payload.total) * 100)),
    );
    return () => {
      a.then((f) => f());
      b.then((f) => f());
    };
  }, []);

  if (!status || status.installed) return null;
  const busy = status.downloading || pct !== null;
  const download = async () => {
    setPct(0);
    try {
      await loba.voiceModelDownload();
      toast.success(t("meetings.voices.ready"));
    } catch (e) {
      setPct(null);
      toast.error(t("meetings.voices.failed"), { description: String(e) });
    }
  };

  return (
    <section className="loba-card px-5 py-4 mb-7 flex items-start gap-6">
      <div className="flex-1 min-w-0">
        <div className="text-[13.5px] font-medium text-ink">
          {t("meetings.voices.title")}
        </div>
        <p className="mt-1 text-[12.5px] leading-[18px] text-soft max-w-[420px]">
          {t("meetings.voices.note", {
            mb: Math.round(status.size_bytes / 1_000_000),
          })}
        </p>
      </div>
      <button
        type="button"
        className="loba-btn loba-btn-primary shrink-0 tabular-nums"
        onClick={download}
        disabled={busy}
      >
        {busy
          ? t("meetings.voices.downloading", { pct: pct ?? 0 })
          : t("meetings.voices.download")}
      </button>
    </section>
  );
};

const Detail: React.FC<{
  id: string;
  summarizing: boolean;
  onBack: () => void;
}> = ({ id, summarizing, onBack }) => {
  const sponsor = useDailySponsor(summarizing);
  const { t, i18n } = useTranslation("loba");
  const [m, setM] = useState<Meeting | null>(null);
  const [confirm, setConfirm] = useState(false);
  const speakerName = useSpeakerName();
  const [mediaPath, setMediaPath] = useState<string | null>(null);
  const player = useRef<HTMLMediaElement | null>(null);

  useEffect(() => {
    loba
      .meetingMedia(id)
      .then(setMediaPath)
      .catch(() => setMediaPath(null));
  }, [id]);

  const seek = (ms: number) => {
    const p = player.current;
    if (!p) return;
    p.currentTime = ms / 1000;
    p.play().catch(() => {});
  };

  const load = useCallback(() => {
    loba
      .meeting(id)
      .then(setM)
      .catch(() => setM(null));
  }, [id]);

  useEffect(() => {
    load();
    const un = listen("loba:meetings-changed", load);
    return () => {
      un.then((f) => f());
    };
  }, [load]);

  if (!m) {
    return (
      <div>
        <Back onBack={onBack} />
        <Empty>{t("meetings.saving")}</Empty>
      </div>
    );
  }

  const title = t("meetings.docTitle", {
    when: new Date(m.started_at * 1000).toLocaleString(i18n.language, {
      dateStyle: "medium",
      timeStyle: "short",
    }),
  });

  const rename = async (voice: number, name: string) => {
    try {
      setM(await loba.renameVoice(m.id, voice, name));
    } catch (e) {
      toast.error(t("meetings.renameFailed"), { description: String(e) });
    }
  };

  // Each voice once, in the order they first spoke.
  const voices = [
    ...new Set(
      m.segments.flatMap((s) =>
        s.speaker === "others" && s.voice != null ? [s.voice] : [],
      ),
    ),
  ];

  const copy = async (what: "recap" | "all") => {
    const text =
      what === "recap" && m.recap
        ? m.recap
        : await loba.meetingMarkdown(m.id, title);
    await loba.copy(text);
    toast.success(
      t(what === "recap" ? "meetings.copiedRecap" : "meetings.copiedAll"),
    );
  };

  return (
    <div>
      <Back onBack={onBack} />
      <header className="mb-6 flex items-end justify-between gap-6">
        <div>
          <h1 className="loba-title text-[22px] text-ink">
            <When ts={m.started_at} />
          </h1>
          <p className="mt-1 text-[13px] text-soft">
            {t("meetings.minutes", {
              count: Math.max(1, Math.round(m.duration_ms / 60000)),
            })}
            {" · "}
            {m.system_audio
              ? t("meetings.hearingBoth")
              : t("meetings.hearingYou")}
          </p>
        </div>
        <div className="flex items-center gap-1.5">
          {m.recap && (
            <button
              type="button"
              className="loba-btn loba-btn-ghost"
              onClick={() => copy("recap")}
            >
              <Copy size={13} />
              {t("meetings.copyRecap")}
            </button>
          )}
          <button
            type="button"
            className="loba-btn loba-btn-quiet"
            onClick={() => copy("all")}
          >
            {t("meetings.copyAll")}
          </button>
        </div>
      </header>

      {mediaPath && m.media && (
        <section className="mb-6">
          {m.media.kind === "video" ? (
            <video
              ref={(el) => {
                player.current = el;
              }}
              src={convertFileSrc(mediaPath)}
              controls
              preload="metadata"
              className="w-full max-h-[380px] rounded-[12px] border border-line bg-black"
            />
          ) : (
            <audio
              ref={(el) => {
                player.current = el;
              }}
              src={convertFileSrc(mediaPath)}
              controls
              preload="metadata"
              className="w-full [color-scheme:dark]"
            />
          )}
          <div className="mt-2 flex items-center gap-3 text-[11.5px] text-faint">
            <span>{t("meetings.playHint")}</span>
            <span className="flex-1" />
            <button
              type="button"
              className="loba-btn loba-btn-quiet h-[24px] -me-2"
              onClick={() => revealItemInDir(mediaPath).catch(() => {})}
            >
              <FolderOpen size={12} />
              {t("meetings.showFile")}
            </button>
          </div>
        </section>
      )}

      {/* The recap takes a while: the day's sponsor, if due, fills the wait. */}
      {sponsor.ad && (
        <SponsorCard
          ad={sponsor.ad}
          className="mb-3"
          onDone={sponsor.dismiss}
        />
      )}

      <section className="loba-card px-6 py-5">
        {summarizing ? (
          <p className="text-[13px] text-soft flex items-center gap-2.5">
            <span className="loba-dot text-steel" data-live="true" />
            {t("meetings.writing")}
          </p>
        ) : m.recap ? (
          <Markdown text={m.recap} />
        ) : (
          <div className="flex items-center gap-4">
            <p className="flex-1 text-[13px] text-soft">
              {m.recap_error
                ? t("meetings.recapFailed", { reason: m.recap_error })
                : t("meetings.noRecapYet")}
            </p>
          </div>
        )}
        {!summarizing && (
          <div className="mt-4 pt-3 border-t border-line flex items-center gap-1.5 -ms-2">
            <button
              type="button"
              className="loba-btn loba-btn-quiet"
              onClick={() => loba.meetingRecap(m.id)}
            >
              <RotateCw size={13} />
              {m.recap ? t("meetings.redoRecap") : t("meetings.writeRecap")}
            </button>
            <span className="flex-1" />
            <button
              type="button"
              className={`loba-btn ${confirm ? "loba-btn-ghost text-warn" : "loba-btn-quiet"}`}
              onClick={async () => {
                if (!confirm) {
                  setConfirm(true);
                  setTimeout(() => setConfirm(false), 3000);
                  return;
                }
                await loba.meetingDelete(m.id);
                onBack();
              }}
            >
              <Trash2 size={13} />
              {confirm ? t("meetings.confirmDelete") : t("meetings.delete")}
            </button>
          </div>
        )}
      </section>

      {voices.length > 0 && (
        <div className="mt-8 flex flex-wrap items-center gap-1.5">
          <span className="loba-label ps-1 me-2">
            {t("meetings.onTheCall")}
          </span>
          {voices.map((v) => (
            <VoiceName
              key={v}
              chip
              name={speakerName(
                { start_ms: 0, speaker: "others", text: "", voice: v },
                m.names,
              )}
              onSave={(n) => rename(v, n)}
            />
          ))}
          <span className="ms-2 text-[11.5px] text-faint">
            {t("meetings.renameHint")}
          </span>
        </div>
      )}

      <h2 className="loba-label mt-8 mb-2 ps-1">{t("meetings.transcript")}</h2>
      {m.segments.length === 0 ? (
        <Empty>{t("meetings.nothingHeard")}</Empty>
      ) : (
        <div className="loba-card px-5 py-4 flex flex-col gap-2.5">
          {m.segments.map((s, i) => (
            <SegmentRow
              key={i}
              s={s}
              names={m.names}
              onRename={rename}
              onSeek={mediaPath ? seek : undefined}
            />
          ))}
        </div>
      )}
    </div>
  );
};

const Back: React.FC<{ onBack: () => void }> = ({ onBack }) => {
  const { t } = useTranslation("loba");
  return (
    <button
      type="button"
      onClick={onBack}
      className="mb-5 -ms-2 loba-btn loba-btn-quiet"
    >
      <ArrowLeft size={13} />
      {t("meetings.back")}
    </button>
  );
};
