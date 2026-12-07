import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import enLanguage from "../i18n/en/language";
import en from "../i18n/en/login";
import zhLanguage from "../i18n/zh/language";
import zh from "../i18n/zh/login";

const visibleTexts = (root: HTMLElement): string[] => {
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  const texts: string[] = [];
  while (walker.nextNode()) {
    const text = walker.currentNode.textContent?.trim();
    if (text) texts.push(text);
  }
  return texts;
};

// Re-evaluating the plugin modules is what opening the page in the browser does.
const openLoginPage = async () => {
  vi.resetModules();
  const { default: LoginPage } = await import("./LoginPage");
  return render(<LoginPage />);
};

const switchToEnglish = () =>
  fireEvent.click(screen.getByRole("button", { name: "English" }));

describe("enterprise login page", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it("defaults to Chinese with an English switch in a fresh browser", async () => {
    await openLoginPage();

    expect(
      screen.getByRole("button", { name: "使用企业账号登录" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "English" })).toBeInTheDocument();
  });

  it("switches to English from the top-right link and offers 中文 back", async () => {
    await openLoginPage();

    switchToEnglish();

    expect(
      screen.getByRole("button", { name: "Sign in with company account" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "中文" })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "中文" }));

    expect(
      screen.getByRole("button", { name: "使用企业账号登录" }),
    ).toBeInTheDocument();
  });

  it("shows the English heading and only English dictionary text after switching", async () => {
    const { container } = await openLoginPage();

    switchToEnglish();

    expect(screen.getByRole("heading", { name: en.title })).toBeInTheDocument();
    const dictionary = [...Object.values(en), ...Object.values(enLanguage)];
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  it("renders no text outside the Chinese dictionary", async () => {
    const { container } = await openLoginPage();

    expect(screen.getByRole("heading", { name: zh.title })).toBeInTheDocument();
    const dictionary = [...Object.values(zh), ...Object.values(zhLanguage)];
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  it.each([
    ["zh", zh.signInWithCompanyAccount, false],
    ["en", en.signInWithCompanyAccount, true],
  ] as const)(
    "keeps sign-in disabled until real login exists (%s)",
    async (_locale, buttonText, english) => {
      await openLoginPage();
      if (english) switchToEnglish();

      expect(screen.getByRole("button", { name: buttonText })).toBeDisabled();
    },
  );

  it.each([
    ["login", zh, en],
    ["language", zhLanguage, enLanguage],
  ] as const)(
    "has matching, non-empty Chinese and English entries (%s)",
    (_domain, zhDictionary, enDictionary) => {
      expect(Object.keys(enDictionary).sort()).toEqual(
        Object.keys(zhDictionary).sort(),
      );
      [...Object.values(enDictionary), ...Object.values(zhDictionary)].forEach(
        (text) => expect(text.trim()).not.toBe(""),
      );
    },
  );
});
