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

describe("user-entered content", () => {
  beforeEach(() => {
    window.localStorage.setItem("opik.enterprise.locale", "en");
  });

  it.each(["评测员", "constructor"])(
    "keeps the custom role name %s as typed in both languages",
    async (customRole) => {
      const { formatRoleLabel } = await openFreshPage();

      expect(formatRoleLabel(customRole, "en")).toBe(customRole);
      expect(formatRoleLabel(customRole, "zh")).toBe(customRole);
      expect(formatRoleLabel(customRole)).toBe(customRole);
    },
  );

  it("leaves support-agent-prod's purpose untranslated in the English UI", async () => {
    const { useMessages } = await openFreshPage();
    const purpose = "客服 Agent 线上服务运行时读取提示词";
    const ServiceAccountRow = () => {
      const { userMenu } = useMessages();
      return (
        <div>
          <span>{userMenu.language}</span>
          <span>support-agent-prod</span>
          <span>{purpose}</span>
        </div>
      );
    };

    render(<ServiceAccountRow />);

    expect(screen.getByText("Language")).toBeInTheDocument();
    expect(screen.getByText("support-agent-prod")).toBeInTheDocument();
    expect(screen.getByText(purpose)).toBeInTheDocument();
  });
});
