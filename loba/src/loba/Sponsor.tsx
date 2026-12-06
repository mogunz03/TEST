import { convertFileSrc } from "@tauri-apps/api/core";
import { openUrl } from "@tauri-apps/plugin-opener";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { loba, type SponsorAd } from "./api";

/** Seconds before Skip appears. */
const SKIP_AFTER = 5;

/**
 * One sponsor, inline: never a pop-up, never over what you were doing.
 * A hairline fills over the ad's length (15 s at most); Skip appears after
 * five. When the line is full the card folds away on its own.
 */
export const SponsorCard: React.FC<{
  ad: SponsorAd;
  /** From Settings: don't count it as today's ad. */
  preview?: boolean;
  className?: string;
  onDone: () => void;
}> = ({ ad, preview = false, className = "mt-6", onDone }) => {
  const { t } = useTranslation("loba");
  const { pack } = ad;
  const [left, setLeft] = useState(SKIP_AFTER);
  const [closing, setClosing] = useState(false);

  useEffect(() => {
    if (!preview) loba.sponsorShown().catch(() => {});
  }, [preview]);

  useEffect(() => {
    if (left <= 0) return;
    const id = setTimeout(() => setLeft((n) => n - 1), 1000);
    return () => clearTimeout(id);
  }, [left]);

  const close = () => setClosing(true);
  const media = ad.media_path ? convertFileSrc(ad.media_path) : null;

  return (
    <section
      className={`loba-sponsor loba-card ${className}`}
      data-closing={closing}
      onAnimationEnd={(e) => {
        if (e.animationName === "loba-sponsor-fold") onDone();
      }}
      aria-label={t("sponsor.label")}
    >
      <div className="flex items-stretch gap-5 px-6 py-5">
        {media && pack.media_kind === "image" && (
          <img
            src={media}
            alt=""
            className="w-[88px] h-[88px] shrink-0 rounded-[12px] object-cover bg-void"
          />
        )}
        {media && pack.media_kind === "video" && (
          <video
            src={media}
            className="w-[156px] h-[88px] shrink-0 rounded-[12px] object-cover bg-void"
            autoPlay
            muted
            playsInline
          />
        )}
        <div className="min-w-0 flex-1 flex flex-col">
          <div className="flex items-center gap-2 text-[11px] text-faint">
            <span className="loba-label !text-[10.5px]">
              {t("sponsor.label")}
            </span>
            <span>·</span>
            <span className="truncate">{pack.brand}</span>
            <span className="flex-1" />
            <button
              type="button"
              className="text-faint hover:text-soft disabled:hover:text-faint tabular-nums"
              disabled={left > 0}
              onClick={close}
            >
              {left > 0
                ? t("sponsor.skipIn", { count: left })
                : t("sponsor.skip")}
            </button>
          </div>
          <div className="mt-2 text-[15px] font-medium text-ink leading-snug">
            {pack.headline}
          </div>
          {pack.body && (
            <p className="mt-1 text-[12.5px] leading-[18px] text-soft">
              {pack.body}
            </p>
          )}
          <div className="mt-3">
            <button
              type="button"
              className="loba-btn loba-btn-ghost"
              onClick={() => openUrl(pack.link).catch(() => {})}
            >
              {pack.cta}
            </button>
          </div>
        </div>
      </div>
      <div className="loba-sponsor-track">
        <div
          className="loba-sponsor-fill"
          style={{ animationDuration: `${pack.seconds}s` }}
          onAnimationEnd={(e) => {
            e.stopPropagation();
            close();
          }}
        />
      </div>
    </section>
  );
};

/** Today's sponsor, if one is due. Asks once per mount. */
export const useDailySponsor = (enabled = true) => {
  const [ad, setAd] = useState<SponsorAd | null>(null);
  useEffect(() => {
    if (!enabled) return;
    let live = true;
    loba
      .sponsorDue()
      .then((a) => live && setAd(a))
      .catch(() => {});
    return () => {
      live = false;
    };
  }, [enabled]);
  return { ad, dismiss: () => setAd(null) };
};
