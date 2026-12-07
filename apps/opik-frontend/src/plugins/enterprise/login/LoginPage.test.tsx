import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import enLanguage from "../i18n/en/language";
import en from "../i18n/en/login";
import zhLanguage from "../i18n/zh/language";
import zh from "../i18n/zh/login";
import { ADMIN, fakeEnterpriseApi } from "../testing/fakeEnterpriseApi";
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

const builtInAdmin = (enabled: boolean) => ({
  "/enterprise-api/auth/sign-in-options": {
    status: 200,
    body: { builtInAdminEnabled: enabled },
  },
});

// Re-evaluating the plugin modules is what opening the page in the browser does.
const openLoginPage = async () => {
  vi.resetModules();
  const { default: FreshLoginPage } = await import("./LoginPage");
  return render(<FreshLoginPage />);
};

const switchToEnglish = () =>
  fireEvent.click(screen.getByRole("button", { name: "English" }));

describe("enterprise login page", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("defaults to Chinese with an English switch in a fresh browser", async () => {
    fakeEnterpriseApi(builtInAdmin(false));
    await openLoginPage();

    expect(
      screen.getByRole("button", { name: "使用企业账号登录" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "English" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: zh.title })).toBeInTheDocument();
    expect(screen.getByText(zh.redirectHint)).toBeInTheDocument();
  });

  it("switches to English from the top-right link and offers 中文 back", async () => {
    fakeEnterpriseApi(builtInAdmin(false));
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

  it("sends 'Sign in with company account' to the identity-source entry (AC-1)", async () => {
    fakeEnterpriseApi(builtInAdmin(false));
    render(<LoginPage />);

    const button = screen.getByRole("button", {
      name: zh.signInWithCompanyAccount,
    });
    expect(button).toBeEnabled();
    const form = button.closest("form");
    expect(form?.getAttribute("action")).toBe("/enterprise-api/auth/sign-in");
    expect(form?.getAttribute("method")).toBe("get");
  });

  it("offers the built-in admin sign-in when the deployment enables it, and signs admin in (AC-3)", async () => {
    const fetchSpy = fakeEnterpriseApi({
      ...builtInAdmin(true),
      "/enterprise-api/auth/local-login": { status: 200, body: ADMIN },
    });
    const onSignedIn = vi.fn();
    render(<LoginPage onSignedIn={onSignedIn} />);

    fireEvent.click(await screen.findByText(zh.builtInAdminSignIn));
    fireEvent.change(screen.getByLabelText(zh.username), {
      target: { value: "admin" },
    });
    fireEvent.change(screen.getByLabelText(zh.password), {
      target: { value: "the-password" },
    });
    fireEvent.click(screen.getByRole("button", { name: zh.signIn }));

    await vi.waitFor(() => expect(onSignedIn).toHaveBeenCalled());
    const [url, init] = fetchSpy.mock.calls.find(([input]) =>
      String(input).endsWith("/local-login"),
    )!;
    expect(url).toBe("/enterprise-api/auth/local-login");
    expect(init?.method).toBe("POST");
    expect(JSON.parse(String(init?.body))).toEqual({
      username: "admin",
      password: "the-password",
    });
  });

  it("tells the admin when the username or password is wrong and stays on the page", async () => {
    fakeEnterpriseApi({
      ...builtInAdmin(true),
      "/enterprise-api/auth/local-login": {
        status: 401,
        body: { code: "BAD_CREDENTIALS" },
      },
    });
    const onSignedIn = vi.fn();
    render(<LoginPage onSignedIn={onSignedIn} />);

    fireEvent.click(await screen.findByText(zh.builtInAdminSignIn));
    fireEvent.change(screen.getByLabelText(zh.username), {
      target: { value: "admin" },
    });
    fireEvent.change(screen.getByLabelText(zh.password), {
      target: { value: "wrong" },
    });
    fireEvent.click(screen.getByRole("button", { name: zh.signIn }));

    expect(await screen.findByText(zh.badCredentials)).toBeInTheDocument();
    expect(onSignedIn).not.toHaveBeenCalled();
  });

  it("has no built-in admin sign-in when the deployment switches it off (AC-4)", async () => {
    const fetchSpy = fakeEnterpriseApi(builtInAdmin(false));
    render(<LoginPage />);

    await vi.waitFor(() => expect(fetchSpy).toHaveBeenCalled());
    await Promise.resolve();
    expect(screen.queryByText(zh.builtInAdminSignIn)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(zh.password)).not.toBeInTheDocument();
  });

  it("shows the English heading and only English dictionary text after switching", async () => {
    fakeEnterpriseApi(builtInAdmin(true));
    const { container } = await openLoginPage();

    switchToEnglish();

    fireEvent.click(await screen.findByText(en.builtInAdminSignIn));
    expect(screen.getByRole("heading", { name: en.title })).toBeInTheDocument();
    const dictionary = [...Object.values(en), ...Object.values(enLanguage)];
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  it("shows the English copy under the English locale, built-in admin included", async () => {
    fakeEnterpriseApi(builtInAdmin(true));
    const { container } = render(<LoginPage locale="en" />);

    fireEvent.click(await screen.findByText(en.builtInAdminSignIn));
    expect(screen.getByRole("heading", { name: en.title })).toBeInTheDocument();
    const dictionary = [...Object.values(en), ...Object.values(enLanguage)];
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  it("renders no text outside the Chinese dictionary", async () => {
    fakeEnterpriseApi(builtInAdmin(true));
    const { container } = await openLoginPage();

    fireEvent.click(await screen.findByText(zh.builtInAdminSignIn));
    expect(screen.getByRole("heading", { name: zh.title })).toBeInTheDocument();
    const dictionary = [...Object.values(zh), ...Object.values(zhLanguage)];
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  describe("US-AUTH-01 AC-4: coming back from a refused sign-in", () => {
    afterEach(() => {
      window.history.replaceState(null, "", "/");
    });

    it.each([
      ["rejected", "zh", zh.signInRejected],
      ["timed_out", "zh", zh.signInTimedOut],
      ["state", "zh", zh.signInFailed],
      ["disabled", "zh", zh.signInFailed],
      ["rejected", "en", en.signInRejected],
      ["timed_out", "en", en.signInTimedOut],
      ["something_else", "en", en.signInFailed],
    ] as const)(
      "?signInError=%s shows a sign-in failure notice (%s)",
      async (code, locale, notice) => {
        window.history.replaceState(null, "", `/login?signInError=${code}`);
        fakeEnterpriseApi(builtInAdmin(false));
        render(<LoginPage locale={locale} />);

        expect(screen.getByRole("alert")).toHaveTextContent(notice);
        expect(
          screen.getByRole("button", {
            name: (locale === "zh" ? zh : en).signInWithCompanyAccount,
          }),
        ).toBeInTheDocument();
      },
    );

    it("shows no failure notice on a plain visit", () => {
      window.history.replaceState(null, "", "/login");
      fakeEnterpriseApi(builtInAdmin(false));
      render(<LoginPage />);

      expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });
  });

  it("has an English entry for every Chinese entry and vice versa", () => {
    expect(Object.keys(en).sort()).toEqual(Object.keys(zh).sort());
    Object.values(en).forEach((text) => expect(text.trim()).not.toBe(""));
    Object.values(zh).forEach((text) => expect(text.trim()).not.toBe(""));
  });
});
