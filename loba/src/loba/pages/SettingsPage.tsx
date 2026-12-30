import React, { useEffect, useState, type ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { getVersion } from "@tauri-apps/api/app";
import { listen } from "@tauri-apps/api/event";
import { openUrl } from "@tauri-apps/plugin-opener";
import { useSettings } from "@/hooks/useSettings";
import { Group, PageTitle, Row, Segmented, Switch } from "../controls";
import { ShortcutField } from "../ShortcutDialog";
import { useLoba } from "../useOllama";
import { commands } from "@/bindings";
import { Cleanup } from "./Cleanup";
import { LanguagesGroup } from "../LanguagesGroup";
import { TranslateGroup } from "../TranslateGroup";
import { loba, type SponsorAd, type SponsorStatus } from "../api";
import { toast } from "sonner";
import { SponsorCard } from "../Sponsor";

export type SettingsTab = "general" | "cleanup" | "engine";
const TABS: SettingsTab[] = ["general", "cleanup", "engine"];

export const SettingsPage: React.FC<{
  tab: SettingsTab;
  onTab: (tab: SettingsTab) => void;
  engine: ReactNode;
}> = ({ tab, onTab, engine }) => {
  const { t } = useTranslation("loba");
  return (
    <div className="h-full flex flex-col">
      <div className="w-full max-w-[680px] mx-auto px-10 pt-9 shrink-0">
        <h1 className="loba-title text-[24px] text-ink">
          {t("settings.title")}
        </h1>
        {/* Underline tabs: the page stays one surface, not a stack of pills. */}
        <div role="tablist" className="mt-5 flex gap-6 border-b border-line">
          {TABS.map((id) => (
            <button
              key={id}
              type="button"
              role="tab"
              aria-selected={tab === id}
              onClick={() => onTab(id)}
              className={`relative pb-2.5 text-[13px] cursor-pointer transition-colors ${
                tab === id ? "text-ink" : "text-soft hover:text-ink"
              }`}
            >
              {t(`settings.tabs.${id}`)}
              <span
                className={`absolute inset-x-0 -bottom-px h-[2px] rounded-full transition-colors ${
                  tab === id ? "bg-ink" : "bg-transparent"
                }`}
              />
            </button>
          ))}
        </div>
      </div>
      {tab === "engine" ? (
        <div key="engine" className="loba-page flex-1 min-h-0 mt-1">
          {engine}
        </div>
      ) : (
        <div className="loba-scroll flex-1 overflow-y-auto">
          <div
            key={tab}
            className="loba-page max-w-[680px] mx-auto px-10 pt-7 pb-14"
          >
            {tab === "general" ? <General /> : <Cleanup />}
          </div>
        </div>
      )}
    </div>
  );
};

const General: React.FC = () => {
  const { t } = useTranslation("loba");
  const { getSetting, updateSetting } = useSettings();
  const activation = getSetting("shortcut_activation") ?? "push_to_talk";
  const { config, save } = useLoba();
  // Mute is Handy's setting, pause is L.O.B.A's; the UI keeps them exclusive.
  const media: "leave" | "mute" | "pause" = config?.pause_media
    ? "pause"
    : getSetting("mute_while_recording")
      ? "mute"
      : "leave";
  const setMedia = (next: typeof media) => {
    updateSetting("mute_while_recording", next === "mute");
    if (config) save({ pause_media: next === "pause" });
  };
  const soundsOn = getSetting("audio_feedback") ?? true;
  const volume = getSetting("audio_feedback_volume") ?? 1;

  return (
    <>
      <Group label={t("settings.shortcuts")}>
        <Row
          label={t("shortcuts.transcribe.name")}
          note={t("shortcuts.transcribe.note")}
        >
          <ShortcutField id="transcribe" />
        </Row>
        <Row
          label={t("shortcuts.loba_command.name")}
          note={t("shortcuts.loba_command.note")}
        >
          <ShortcutField id="loba_command" />
        </Row>
        <Row
          label={t("shortcuts.mode.label")}
          note={t(`shortcuts.mode.${activation}Note`)}
        >
          <Segmented
            label={t("shortcuts.mode.label")}
            value={activation}
            onChange={(m) => updateSetting("shortcut_activation", m)}
            options={(
              ["push_to_talk", "toggle", "hold_or_toggle"] as const
            ).map((id) => ({ id, label: t(`shortcuts.mode.${id}`) }))}
          />
        </Row>
      </Group>

      <LanguagesGroup />
      <TranslateGroup />

      <Group label={t("settings.app")}>
        <Row label={t("settings.sound.label")} note={t("settings.sound.note")}>
          <Switch
            label={t("settings.sound.label")}
            checked={getSetting("audio_feedback") ?? true}
            onChange={(v) => updateSetting("audio_feedback", v)}
          />
        </Row>
        {soundsOn && (
          <Row
            label={t("settings.volume.label")}
            note={t("settings.volume.note")}
          >
            <div className="flex items-center gap-3">
              <input
                type="range"
                min={0.05}
                max={1}
                step={0.05}
                value={volume}
                onChange={(e) =>
                  updateSetting("audio_feedback_volume", Number(e.target.value))
                }
                onMouseUp={() => commands.playTestSound("start")}
                onKeyUp={() => commands.playTestSound("start")}
                className="w-28 accent-[var(--loba-ink)] cursor-pointer"
                aria-label={t("settings.volume.label")}
              />
              <span className="w-10 text-end text-[13px] tabular-nums">
                {Math.round(volume * 100)}%
              </span>
            </div>
          </Row>
        )}
        <Row
          label={t("settings.media.label")}
          note={t(`settings.media.${media}Note`)}
        >
          <Segmented
            label={t("settings.media.label")}
            value={media}
            onChange={setMedia}
            options={(["leave", "mute", "pause"] as const).map((id) => ({
              id,
              label: t(`settings.media.${id}`),
            }))}
          />
        </Row>
        <Row label={t("settings.login.label")} note={t("settings.login.note")}>
          <Switch
            label={t("settings.login.label")}
            checked={getSetting("autostart_enabled") ?? false}
            onChange={(v) => updateSetting("autostart_enabled", v)}
          />
        </Row>
      </Group>

      <Recaps />
      <Sponsors />
      <About />
    </>
  );
};

/** The recap model that ships with L.O.B.A, for when Ollama isn't running. */
const Recaps: React.FC = () => {
  const { t } = useTranslation("loba");
  const [installed, setInstalled] = useState<boolean | null>(null);
  const [progress, setProgress] = useState<number | null>(null);

  useEffect(() => {
    loba
      .builtinInstalled()
      .then(setInstalled)
      .catch(() => setInstalled(false));
    const off = listen<[number, number]>("loba:builtin-progress", (e) => {
      const [done, total] = e.payload;
      setProgress(total > 0 ? Math.min(1, done / total) : null);
    });
    return () => {
      off.then((f) => f());
    };
  }, []);

  const download = async () => {
    setProgress(0);
    try {
      await loba.builtinDownload();
      setInstalled(true);
      toast.success(t("settings.recaps.ready"));
    } catch (e) {
      toast.error(t("settings.recaps.failed"), { description: String(e) });
    } finally {
      setProgress(null);
    }
  };

  return (
    <Group label={t("settings.recaps.label")}>
      <Row label={t("settings.recaps.title")} note={t("settings.recaps.note")}>
        {installed === true ? (
          <span className="text-[13px] text-ok">
            {t("settings.recaps.installedMark")}
          </span>
        ) : progress !== null ? (
          <span className="text-[13px] text-soft tabular-nums">
            {t("settings.recaps.downloading", {
              percent: Math.round(progress * 100),
            })}
          </span>
        ) : (
          <button
            type="button"
            className="loba-btn loba-btn-ghost"
            disabled={installed === null}
            onClick={download}
          >
            {t("settings.recaps.download")}
          </button>
        )}
      </Row>
    </Group>
  );
};

/** How the free app is paid for, and a way to see today's ad on demand. */
const Sponsors: React.FC = () => {
  const { t } = useTranslation("loba");
  const [status, setStatus] = useState<SponsorStatus | null>(null);
  const [ad, setAd] = useState<SponsorAd | null>(null);
  const [loading, setLoading] = useState(false);
  const [failed, setFailed] = useState<string | null>(null);

  useEffect(() => {
    loba
      .sponsorStatus()
      .then(setStatus)
      .catch(() => {});
  }, []);

  const preview = async () => {
    setLoading(true);
    setFailed(null);
    try {
      setAd(await loba.sponsorPreview());
    } catch (e) {
      setFailed(String(e));
    } finally {
      setLoading(false);
    }
  };

  return (
    <>
      <Group label={t("settings.sponsor.label")}>
        <Row
          label={t("settings.sponsor.how.label")}
          note={t("settings.sponsor.how.note")}
        >
          {null}
        </Row>
        {status && (
          <Row label={t("settings.sponsor.status.label")}>
            <span className="text-[13px] text-soft">
              {status.free_days_left > 0
                ? t("settings.sponsor.status.freeDays", {
                    count: status.free_days_left,
                  })
                : status.shown_today
                  ? t("settings.sponsor.status.shown")
                  : t("settings.sponsor.status.waiting")}
            </span>
          </Row>
        )}
        <Row
          label={t("settings.sponsor.preview.label")}
          note={
            failed
              ? `${t("settings.sponsor.preview.failed")}: ${failed}`
              : t("settings.sponsor.preview.note")
          }
        >
          <button
            type="button"
            className="loba-btn loba-btn-ghost"
            disabled={loading || ad !== null}
            onClick={preview}
          >
            {t("settings.sponsor.preview.action")}
          </button>
        </Row>
      </Group>
      {ad && (
        <SponsorCard
          ad={ad}
          preview
          className="mt-3"
          onDone={() => setAd(null)}
        />
      )}
    </>
  );
};

/** Where "Share L.O.B.A" goes: the free download page, to pass on. */
const SUPPORT_URL = "https://asmbly.store/loba";

/** Version and the credit Handy's MIT license asks for. The license text
 *  itself ships in the app bundle (Resources/LICENSE-Handy.txt). */
const About: React.FC = () => {
  const { t } = useTranslation("loba");
  const [version, setVersion] = useState("");
  useEffect(() => {
    getVersion()
      .then(setVersion)
      .catch(() => {});
  }, []);

  return (
    <Group label={t("settings.about.label")}>
      <Row
        label={t("settings.about.name.label")}
        note={t("settings.about.name.note")}
      >
        {null}
      </Row>
      <Row label={t("settings.about.version")}>
        <span className="text-[13px] text-soft tabular-nums select-text">
          {version}
        </span>
      </Row>
      <Row
        label={t("settings.about.support.label")}
        note={t("settings.about.support.note")}
      >
        <button
          type="button"
          className="loba-btn loba-btn-ghost"
          onClick={() => openUrl(SUPPORT_URL).catch(() => {})}
        >
          {t("settings.about.support.action")}
        </button>
      </Row>
      <Row
        label={t("settings.about.handy.label")}
        note={t("settings.about.handy.note")}
      >
        <button
          type="button"
          className="loba-btn loba-btn-ghost"
          onClick={() =>
            openUrl("https://github.com/cjpais/Handy").catch(() => {})
          }
        >
          {t("settings.about.handy.source")}
        </button>
      </Row>
    </Group>
  );
};
