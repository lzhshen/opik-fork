import { renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

// Each dynamic import after vi.resetModules() evaluates the i18n module afresh,
// which is what a page refresh does in the browser.
const openFreshPage = async () => {
  vi.resetModules();
  return import("./index");
};

describe("enterprise locale", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it("defaults to Chinese in a browser that never opened the product", async () => {
    const { useLocale, useMessages } = await openFreshPage();

    expect(renderHook(() => useLocale()).result.current.locale).toBe("zh");
    expect(
      renderHook(() => useMessages()).result.current.login
        .signInWithCompanyAccount,
    ).toBe("使用企业账号登录");
  });
});
