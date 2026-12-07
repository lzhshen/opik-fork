import type zh from "../zh/language";

const language: Record<keyof typeof zh, string> = {
  current: "English",
  switchTo: "中文",
};

export default language;
