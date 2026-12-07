import { create } from "zustand";

import enLanguage from "./en/language";
import enLogin from "./en/login";
import zhLanguage from "./zh/language";
import zhLogin from "./zh/login";

const messages = {
  zh: { language: zhLanguage, login: zhLogin },
  en: { language: enLanguage, login: enLogin },
};

export type Locale = keyof typeof messages;

// A personal browser preference (rule 8): it lives outside the session so that signing out keeps it.
const STORAGE_KEY = "opik.enterprise.locale";
const DEFAULT_LOCALE: Locale = "zh";

const isLocale = (value: unknown): value is Locale =>
  typeof value === "string" && Object.hasOwn(messages, value);

const readStoredLocale = (): Locale => {
  try {
    const stored = window.localStorage.getItem(STORAGE_KEY);
    return isLocale(stored) ? stored : DEFAULT_LOCALE;
  } catch {
    return DEFAULT_LOCALE;
  }
};

type LocaleState = {
  locale: Locale;
  toggleLocale: () => void;
};

const useLocaleStore = create<LocaleState>((set) => ({
  locale: readStoredLocale(),
  toggleLocale: () =>
    set(({ locale }) => ({ locale: locale === "zh" ? "en" : "zh" })),
}));

export const useLocale = () => useLocaleStore();

export const useMessages = (locale?: Locale) => {
  const current = useLocaleStore((state) => state.locale);
  return messages[locale ?? current];
};
