import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import en from "../i18n/en/login";
import zh from "../i18n/zh/login";
import LoginPage from "./LoginPage";

const visibleTexts = (root: HTMLElement): string[] => {
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  const texts: string[] = [];
  while (walker.nextNode()) {
    const text = walker.currentNode.textContent?.trim();
    if (text) texts.push(text);
  }
  return texts;
};

describe("enterprise login page shell", () => {
  it("shows the Chinese copy by default", () => {
    render(<LoginPage />);

    expect(screen.getByRole("heading", { name: zh.title })).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: zh.signInWithCompanyAccount }),
    ).toBeInTheDocument();
  });

  it("renders no text outside the Chinese dictionary", () => {
    const { container } = render(<LoginPage />);

    const dictionary = Object.values(zh);
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  it("has an English entry for every Chinese entry and vice versa", () => {
    expect(Object.keys(en).sort()).toEqual(Object.keys(zh).sort());
    Object.values(en).forEach((text) => expect(text.trim()).not.toBe(""));
    Object.values(zh).forEach((text) => expect(text.trim()).not.toBe(""));
  });
});
