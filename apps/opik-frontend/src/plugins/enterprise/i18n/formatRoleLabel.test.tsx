import { act, render, renderHook, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

const openFreshPage = async () => {
  vi.resetModules();
  return import("./index");
};

describe("built-in role names", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it.each([
    ["Manage", "管理", "Manage"],
    ["Write", "读写", "Write"],
    ["Annotate", "标注", "Annotate"],
    ["Read", "只读", "Read"],
  ])("shows %s as %s in Chinese and %s in English", async (role, zh, en) => {
    const { formatRoleLabel } = await openFreshPage();

    expect(formatRoleLabel(role, "zh")).toBe(zh);
    expect(formatRoleLabel(role, "en")).toBe(en);
  });

  it("shows 王磊's Write role as Write after the member switched to English", async () => {
    const { formatRoleLabel, useLocale } = await openFreshPage();
    const MemberRole = ({ role }: { role: string }) => (
      <span>{formatRoleLabel(role, useLocale().locale)}</span>
    );
    render(<MemberRole role="Write" />);
    expect(screen.getByText("读写")).toBeInTheDocument();

    const { result } = renderHook(() => useLocale());
    act(() => result.current.toggleLocale());

    expect(screen.getByText("Write")).toBeInTheDocument();
  });
});
