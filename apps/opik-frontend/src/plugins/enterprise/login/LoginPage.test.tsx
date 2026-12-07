import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import en from "../i18n/en/login";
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

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("enterprise login page", () => {
  it("shows the Chinese copy by default", async () => {
    fakeEnterpriseApi(builtInAdmin(false));
    render(<LoginPage />);

    expect(screen.getByRole("heading", { name: zh.title })).toBeInTheDocument();
    expect(screen.getByText(zh.redirectHint)).toBeInTheDocument();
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

  it("shows the English copy under the English locale, built-in admin included", async () => {
    fakeEnterpriseApi(builtInAdmin(true));
    const { container } = render(<LoginPage locale="en" />);

    fireEvent.click(await screen.findByText(en.builtInAdminSignIn));
    expect(screen.getByRole("heading", { name: en.title })).toBeInTheDocument();
    const dictionary = Object.values(en);
    visibleTexts(container).forEach((text) =>
      expect(dictionary).toContain(text),
    );
  });

  it("renders no text outside the Chinese dictionary", async () => {
    fakeEnterpriseApi(builtInAdmin(true));
    const { container } = render(<LoginPage />);

    fireEvent.click(await screen.findByText(zh.builtInAdminSignIn));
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
