import { describe, expect, it } from "vitest";

import { ROLE_PERMISSIONS } from "../testing/fakeEnterpriseApi";
import {
  deniedPageRedirect,
  projectMenu,
  roleBadge,
  workspaceMenu,
} from "./index";

const labels = (items: { label: string }[]) => items.map(({ label }) => label);
const split = (menu: string) => menu.split("、");

describe("US-NAV-01 AC-1: the workspace menu follows the role", () => {
  it.each([
    ["李娜", "Manage", "概览、项目、仪表盘、配置、访问管理"],
    ["王磊", "Write", "概览、项目、仪表盘"],
    ["刘洋", "Read", "概览、项目、仪表盘"],
    ["陈静", "Annotate", "概览、项目"],
  ] as const)("%s (%s) sees %s", (_, role, menu) => {
    expect(labels(workspaceMenu(ROLE_PERMISSIONS[role], "zh"))).toEqual(
      split(menu),
    );
  });

  it("is in English when the language is English", () => {
    expect(labels(workspaceMenu(ROLE_PERMISSIONS.Manage, "en"))).toEqual([
      "Overview",
      "Projects",
      "Dashboards",
      "Configuration",
      "Access management",
    ]);
  });

  it("links every item to its workspace page", () => {
    expect(
      workspaceMenu(ROLE_PERMISSIONS.Manage, "zh").map(({ path }) => path),
    ).toEqual([
      "/$workspaceName/overview",
      "/$workspaceName/projects",
      "/$workspaceName/dashboards",
      "/$workspaceName/configuration",
      "/$workspaceName/access",
    ]);
  });
});

describe("US-NAV-01 AC-2: the project menu follows the role", () => {
  it.each([
    [
      "王磊",
      "Write",
      "首页、日志、仪表盘、提示词库、Agent 调试台、提示词调试台、优化任务、测试集、数据集、实验、标注队列、在线评测、告警",
    ],
    [
      "刘洋",
      "Read",
      "首页、日志、仪表盘、提示词库、优化任务、测试集、数据集、实验、标注队列、在线评测、告警",
    ],
    ["陈静", "Annotate", "首页、日志、标注队列"],
  ] as const)("%s (%s) sees %s", (_, role, menu) => {
    const items = projectMenu(ROLE_PERMISSIONS[role], "zh").flatMap(
      (group) => group.items,
    );
    expect(labels(items)).toEqual(split(menu));
  });
});

describe("US-NAV-01 AC-3: the project menu keeps Opik's groups", () => {
  const groupLabels = (role: keyof typeof ROLE_PERMISSIONS) =>
    projectMenu(ROLE_PERMISSIONS[role], "zh").map((group) => group.label);

  it("王磊 sees Home on its own, then the four groups in Opik's order", () => {
    expect(groupLabels("Write")).toEqual([
      undefined,
      "可观测",
      "开发",
      "评测",
      "生产",
    ]);
  });

  it("a group with nothing visible in it is left out, title and all", () => {
    expect(groupLabels("Annotate")).toEqual([undefined, "可观测", "评测"]);
  });

  it("group titles are in English when the language is English", () => {
    expect(
      projectMenu(ROLE_PERMISSIONS.Write, "en").map((group) => group.label),
    ).toEqual([
      undefined,
      "Observability",
      "Development",
      "Evaluation",
      "Production",
    ]);
  });
});

describe("US-NAV-01 AC-4: the role shown above the workspace name", () => {
  it.each([
    ["Read", false, "zh", "工作区 · 只读"],
    ["Read", false, "en", "Workspace · Read"],
    ["Annotate", false, "zh", "工作区 · 标注"],
    ["Manage", true, "zh", "工作区 · 平台管理员"],
    ["Manage", true, "en", "Workspace · Platform admin"],
  ] as const)(
    "%s (platform admin: %s) in %s reads %s",
    (role, admin, locale, badge) => {
      expect(roleBadge(role, admin, locale)).toBe(badge);
    },
  );
});

describe("US-NAV-01 AC-5: an address missing from the menu goes back to the overview", () => {
  it.each([
    "/cs-chatbot/access",
    "/cs-chatbot/dashboards",
    "/cs-chatbot/dashboards/some-dashboard",
    "/cs-chatbot/configuration",
    "/cs-chatbot/projects/p-1/prompts",
    "/cs-chatbot/projects/p-1/playground",
    "/cs-chatbot/projects/p-1/datasets/d-1/items",
    "/cs-chatbot/projects/p-1/alerts",
  ])("陈静 opening %s is sent to /cs-chatbot/overview", (pathname) => {
    expect(deniedPageRedirect(pathname, ROLE_PERMISSIONS.Annotate)).toBe(
      "/cs-chatbot/overview",
    );
  });

  it.each([
    "/cs-chatbot/overview",
    "/cs-chatbot/projects",
    "/cs-chatbot/projects/p-1/home",
    "/cs-chatbot/projects/p-1/logs",
    "/cs-chatbot/projects/p-1/annotation-queues/q-1",
  ])("陈静 opening %s stays there", (pathname) => {
    expect(deniedPageRedirect(pathname, ROLE_PERMISSIONS.Annotate)).toBeNull();
  });

  it("李娜 opening rd-agent-platform's access management stays there", () => {
    expect(
      deniedPageRedirect("/rd-agent-platform/access", ROLE_PERMISSIONS.Manage),
    ).toBeNull();
  });

  it("王磊 opening rd-agent-platform's configuration is sent to its overview", () => {
    expect(
      deniedPageRedirect(
        "/rd-agent-platform/configuration",
        ROLE_PERMISSIONS.Write,
      ),
    ).toBe("/rd-agent-platform/overview");
  });
});
