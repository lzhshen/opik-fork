import enLogin from "./en/login";
import zhLogin from "./zh/login";

// Chinese is the default. Switching and remembering the language belongs to EN-04.
const messages = {
  zh: { login: zhLogin },
  en: { login: enLogin },
};

export const useMessages = () => messages.zh;
