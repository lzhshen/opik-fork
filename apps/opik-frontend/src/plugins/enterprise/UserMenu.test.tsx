import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import enLanguage from "./i18n/en/language";
import enUserMenu from "./i18n/en/userMenu";
import zhLanguage from "./i18n/zh/language";
import zhUserMenu from "./i18n/zh/userMenu";

// Re-evaluating the plugin modules is what refreshing the page (or signing in again) does.
const openPage = async () => {
  vi.resetModules();
  const [{ default: UserMenu }, { default: LoginPage }] = await Promise.all([
    import("./UserMenu"),
    import("./login/LoginPage"),
  ]);
  return { UserMenu, LoginPage };
};

const openMenu = () =>
  fireEvent.keyDown(
    screen.getByRole("button", { name: /用户菜单|user menu/i }),
    {
      key: "Enter",
    },
  );

describe("enterprise user menu", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it("offers 语言 in Chinese and switches the whole plugin UI to English", async () => {
    const { UserMenu, LoginPage } = await openPage();
    render(
      <>
        <UserMenu />
        <LoginPage />
      </>,
    );

    openMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    expect(
      screen.getByRole("button", { name: "Sign in with company account" }),
    ).toBeInTheDocument();
    openMenu();
    expect(
      await screen.findByRole("menuitem", { name: /Language/ }),
    ).toHaveTextContent("English");
  });

  it("is still English after refreshing the page and signing in again", async () => {
    const first = await openPage();
    const { unmount } = render(<first.UserMenu />);
    openMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));
    unmount();

    const { UserMenu } = await openPage();
    render(<UserMenu />);
    openMenu();

    expect(
      await screen.findByRole("menuitem", { name: /Language/ }),
    ).toHaveTextContent("English");
  });

  it.each([
    ["zh", [zhLanguage, zhUserMenu], false],
    ["en", [enLanguage, enUserMenu], true],
  ] as const)(
    "shows only dictionary text in the open menu (%s)",
    async (_locale, dictionaries, english) => {
      if (english) window.localStorage.setItem("opik.enterprise.locale", "en");
      const { UserMenu } = await openPage();
      render(<UserMenu />);
      openMenu();

      const menu = await screen.findByRole("menu");
      const dictionary = dictionaries.flatMap((d) => Object.values(d));
      menu.querySelectorAll("span, div").forEach((element) => {
        const ownText = [...element.childNodes]
          .filter((node) => node.nodeType === Node.TEXT_NODE)
          .map((node) => node.textContent?.trim())
          .join(" ")
          .trim();
        if (ownText) expect(dictionary).toContain(ownText);
      });
    },
  );
});
