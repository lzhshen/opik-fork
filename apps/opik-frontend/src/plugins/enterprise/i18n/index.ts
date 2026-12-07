import { create } from "zustand";

import enLanguage from "./en/language";
import enLogin from "./en/login";
import enRoles from "./en/roles";
import enUserMenu from "./en/userMenu";
import zhLanguage from "./zh/language";
import zhLogin from "./zh/login";
import zhRoles from "./zh/roles";
import zhUserMenu from "./zh/userMenu";

const messages = {
  zh: {
    language: zhLanguage,
    login: zhLogin,
    roles: zhRoles,
    userMenu: zhUserMenu,
  },
  en: {
    language: enLanguage,
    login: enLogin,
    roles: enRoles,
    userMenu: enUserMenu,
  },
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

const storeLocale = (locale: Locale) => {
  try {
    window.localStorage.setItem(STORAGE_KEY, locale);
  } catch {
    // Storage can be blocked (e.g. privacy mode); the choice then lasts until the page reloads.
  }
};

type LocaleState = {
  locale: Locale;
  toggleLocale: () => void;
};

const useLocaleStore = create<LocaleState>((set) => ({
  locale: readStoredLocale(),
  toggleLocale: () =>
    set(({ locale }) => {
      const next: Locale = locale === "zh" ? "en" : "zh";
      storeLocale(next);
      return { locale: next };
    }),
}));

export const useLocale = () => useLocaleStore();

export const useMessages = (locale?: Locale) => {
  const current = useLocaleStore((state) => state.locale);
  return messages[locale ?? current];
};

/**
 * Display name of a workspace role (prototype `rl()`): built-in roles follow the language,
 * anything else is a custom role name typed by a platform admin and is shown as is (rule 8).
 */
export const formatRoleLabel = (
  role: string,
  locale: Locale = useLocaleStore.getState().locale,
): string => {
  const roles: Record<string, string> = messages[locale].roles;
  return Object.hasOwn(roles, role) ? roles[role] : role;
};
