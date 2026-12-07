import type { Locale } from "./index";

/** Counts as ui.md writes them: 万 from ten thousand on in Chinese, thousands separators otherwise. */
export const formatCount = (value: number, locale: Locale) => {
  if (locale === "zh" && value >= 10_000) {
    return `${(value / 10_000).toLocaleString("en-US", { maximumFractionDigits: 1 })} 万`;
  }
  return value.toLocaleString("en-US");
};
