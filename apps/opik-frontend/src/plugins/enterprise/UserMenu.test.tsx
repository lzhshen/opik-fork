import { fireEvent, render, screen, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import enLanguage from "./i18n/en/language";
import enUserMenu from "./i18n/en/userMenu";
import zhLanguage from "./i18n/zh/language";
import zhUserMenu from "./i18n/zh/userMenu";
import {
  ADMIN,
  GAO_PENG,
  LI_NA,
  fakeEnterpriseApi,
} from "./testing/fakeEnterpriseApi";
import UserMenu from "./UserMenu";

// Re-evaluating the plugin modules is what refreshing the page (or signing in again) does.
const openPage = async () => {
  vi.resetModules();
  const [{ default: FreshUserMenu }, { default: LoginPage }] =
    await Promise.all([import("./UserMenu"), import("./login/LoginPage")]);
  return { UserMenu: FreshUserMenu, LoginPage };
};

const openMenu = async () =>
  fireEvent.keyDown(
    await screen.findByRole("button", { name: /用户菜单|user menu/i }),
    {
      key: "Enter",
    },
  );

describe("enterprise user menu", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("shows the built-in admin as platform admin (AC-3)", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ADMIN },
    });
    render(<UserMenu />);

    await openMenu();

    expect(screen.getByText(zhUserMenu.platformAdmin)).toBeInTheDocument();
  });

  it("uses the English label under the English locale", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ADMIN },
    });
    render(<UserMenu locale="en" />);

    await openMenu();

    expect(screen.getByText("Platform Admin")).toBeInTheDocument();
  });

  it("shows an employee's name, account, department and member role", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    });
    render(<UserMenu />);

    await openMenu();

    expect(screen.getAllByText("李娜").length).toBeGreaterThan(0);
    expect(screen.getByText("li.na · 研发 · Agent 组")).toBeInTheDocument();
    expect(screen.getByText(zhUserMenu.member)).toBeInTheDocument();
    expect(
      screen.queryByText(zhUserMenu.platformAdmin),
    ).not.toBeInTheDocument();
  });

  it.each([
    ["AC-2", LI_NA, "李娜", "li.na · 研发 · Agent 组", "普通成员"],
    ["AC-3", GAO_PENG, "高鹏", "gao.peng · 研发 · Agent 组", "普通成员"],
    ["AC-3 (en)", GAO_PENG, "高鹏", "gao.peng · 研发 · Agent 组", "Member"],
  ] as const)(
    "US-AUTH-01 %s: the avatar menu shows who signed in",
    async (scenario, principal, name, details, role) => {
      fakeEnterpriseApi({
        "/enterprise-api/auth/me": { status: 200, body: principal },
      });
      render(<UserMenu locale={scenario.endsWith("(en)") ? "en" : "zh"} />);

      await openMenu();

      const menu = await screen.findByRole("menu");
      expect(within(menu).getByText(name)).toBeInTheDocument();
      expect(within(menu).getByText(details)).toBeInTheDocument();
      expect(within(menu).getByText(role)).toBeInTheDocument();
    },
  );

  it.each([
    ["zh", "退出登录", 204],
    ["en", "Log out", 204],
    ["zh", "退出登录", 401],
  ] as const)(
    "US-AUTH-01 AC-5: %s menu item %s signs out and goes back to the login page (server answers %i)",
    async (locale, label, status) => {
      const fetchSpy = fakeEnterpriseApi({
        "/enterprise-api/auth/me": { status: 200, body: LI_NA },
        "/enterprise-api/auth/sign-out": { status },
      });
      const onSignedOut = vi.fn();
      render(<UserMenu locale={locale} onSignedOut={onSignedOut} />);

      await openMenu();
      fireEvent.click(await screen.findByRole("menuitem", { name: label }));

      await vi.waitFor(() => expect(onSignedOut).toHaveBeenCalledTimes(1));
      const signOut = fetchSpy.mock.calls.find(([input]) =>
        String(input).endsWith("/sign-out"),
      );
      expect(signOut?.[0]).toBe("/enterprise-api/auth/sign-out");
      expect(signOut?.[1]?.method).toBe("POST");
    },
  );

  it("renders nothing without a session", async () => {
    const fetchSpy = fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 401 },
    });
    const { container } = render(<UserMenu />);

    await vi.waitFor(() => expect(fetchSpy).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });

  it("offers 语言 in Chinese and switches the whole plugin UI to English", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
    const { UserMenu: FreshUserMenu, LoginPage } = await openPage();
    render(
      <>
        <FreshUserMenu />
        <LoginPage />
      </>,
    );

    await openMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    expect(
      screen.getByRole("button", { name: "Sign in with company account" }),
    ).toBeInTheDocument();
    await openMenu();
    expect(
      await screen.findByRole("menuitem", { name: /Language/ }),
    ).toHaveTextContent("English");
  });

  it("is still English after refreshing the page and signing in again", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    });
    const first = await openPage();
    const { unmount } = render(<first.UserMenu />);
    await openMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));
    unmount();

    const { UserMenu: ReloadedUserMenu } = await openPage();
    render(<ReloadedUserMenu />);
    await openMenu();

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
      fakeEnterpriseApi({
        "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      });
      const { UserMenu: FreshUserMenu } = await openPage();
      render(<FreshUserMenu />);
      await openMenu();

      const menu = await screen.findByRole("menu");
      // The signed-in person's name and account/department are directory data (rule 8), not UI copy.
      const allowed = [
        ...dictionaries.flatMap((d) => Object.values(d)),
        LI_NA.name,
        `${LI_NA.account} · ${LI_NA.department}`,
      ];
      menu.querySelectorAll("span, div").forEach((element) => {
        const ownText = [...element.childNodes]
          .filter((node) => node.nodeType === Node.TEXT_NODE)
          .map((node) => node.textContent?.trim())
          .join(" ")
          .trim();
        if (ownText) expect(allowed).toContain(ownText);
      });
    },
  );

  it("has an English entry for every Chinese entry and vice versa", () => {
    expect(Object.keys(enUserMenu).sort()).toEqual(
      Object.keys(zhUserMenu).sort(),
    );
  });
});
