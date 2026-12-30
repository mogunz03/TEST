import React from "react";
import { useTranslation } from "react-i18next";
import { Group } from "./controls";
import { useLoba } from "./useOllama";
import { LANGUAGES, nameOf } from "./languages";

/** Speak in one language, type in another. Off means the words come out as spoken. */
export const TranslateGroup: React.FC = () => {
  const { t } = useTranslation("loba");
  const { config, save } = useLoba();
  const target = config?.translate_to ?? null;

  const choose = (code: string | null) => save({ translate_to: code });

  const note = target
    ? t("translate.on", { lang: nameOf(target) })
    : t("translate.off");

  const chip = (code: string | null, name: string) => {
    const on = target === code;
    return (
      <button
        key={code ?? "off"}
        type="button"
        aria-pressed={on}
        onClick={() => choose(code)}
        className={`h-[28px] ps-2.5 pe-3 inline-flex items-center gap-2 rounded-full border text-[12.5px] transition-[color,background-color,border-color] duration-150 cursor-pointer ${
          on
            ? "bg-raised border-line-strong text-ink"
            : "border-line text-soft hover:text-ink hover:border-line-strong"
        }`}
      >
        <span
          className={`h-[6px] w-[6px] rounded-full transition-colors duration-150 ${
            on ? "bg-steel" : "bg-line-strong"
          }`}
        />
        {name}
      </button>
    );
  };

  return (
    <Group label={t("translate.group")}>
      <div className="py-4">
        <div className="text-[13.5px] font-medium text-ink">
          {t("translate.label")}
        </div>
        <p className="mt-1 text-[12.5px] leading-[18px] text-soft max-w-[460px]">
          {note}
        </p>
        <div
          role="group"
          aria-label={t("translate.label")}
          className="mt-3.5 flex flex-wrap gap-1.5"
        >
          {chip(null, t("translate.offChip"))}
          {LANGUAGES.map(({ code, name }) => chip(code, name))}
        </div>
      </div>
    </Group>
  );
};
