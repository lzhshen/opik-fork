import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// Each dynamic import after vi.resetModules() evaluates the i18n module afresh,
// which is what a page refresh does in the browser.
const openFreshPage = async () => {
  vi.resetModules();
  return import("./index");
};

const currentLocale = async () => {
  const { useLocale } = await openFreshPage();
  return renderHook(() => useLocale()).result.current.locale;
};

const chooseEnglish = async () => {
  const { useLocale } = await openFreshPage();
  const { result } = renderHook(() => useLocale());
  act(() => result.current.toggleLocale());
  return result;
};

describe("enterprise locale", () => {
  beforeEach(() => {
    window.localStorage.clear();
    window.sessionStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("defaults to Chinese in a browser that never opened the product", async () => {
    const { useLocale, useMessages } = await openFreshPage();

    expect(renderHook(() => useLocale()).result.current.locale).toBe("zh");
    expect(
      renderHook(() => useMessages()).result.current.login
        .signInWithCompanyAccount,
    ).toBe("使用企业账号登录");
  });

  it("remembers English after the page is refreshed", async () => {
    await chooseEnglish();

    expect(await currentLocale()).toBe("en");
  });

  it("keeps English after signing out clears the session state", async () => {
    window.localStorage.setItem("some-session-flag", "1");
    window.sessionStorage.setItem("some-session-flag", "1");
    await chooseEnglish();

    window.localStorage.removeItem("some-session-flag");
    window.sessionStorage.clear();

    expect(await currentLocale()).toBe("en");
  });

  it("falls back to Chinese when the stored language is unknown", async () => {
    await chooseEnglish();
    const [storedKey] = Object.keys(window.localStorage);
    expect(storedKey).toBeDefined();
    window.localStorage.setItem(storedKey, "fr");

    expect(await currentLocale()).toBe("zh");
  });

  it("still switches language when the browser blocks storage", async () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("storage disabled");
    });
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("storage disabled");
    });

    expect(await currentLocale()).toBe("zh");
    const result = await chooseEnglish();
    expect(result.current.locale).toBe("en");
  });
});
