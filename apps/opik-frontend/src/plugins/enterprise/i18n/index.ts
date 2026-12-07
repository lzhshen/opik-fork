import enLogin from "./en/login";
import enUserMenu from "./en/userMenu";
import zhLogin from "./zh/login";
import zhUserMenu from "./zh/userMenu";

// Chinese is the default. Switching and remembering the language belongs to EN-04.
const messages = {
  zh: { login: zhLogin, userMenu: zhUserMenu },
  en: { login: enLogin, userMenu: enUserMenu },
};

export type Locale = keyof typeof messages;

export const useMessages = (locale: Locale = "zh") => messages[locale];
