import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { toast } from "@/ui/use-toast";
import { useLocale } from "./i18n";
import {
  LI_NA,
  RD_MEMBERS,
  RD_SERVICE_ACCOUNTS,
  WANG_LEI,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import { fakeOpikBackend, openInBrowser } from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const SERVICE_ACCOUNTS = `/enterprise-api/workspaces/${RD}/service-accounts`;

let restoreOpik: () => void;

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
  toast({}).dismiss();
  switchTo("zh");
  restoreOpik();
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

type Reply = { status: number; body?: unknown };

/**
 * 李娜 managing rd-agent-platform; the management service keeps its service accounts in `accounts` and answers
 * applying and withdrawing as it would, or with `applyReply` when given.
 */
const liNaManagesRd = (
  accounts = RD_SERVICE_ACCOUNTS.map((account) => ({ ...account })),
  applyReply?: Reply,
) => {
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${RD}/members`]: {
      status: 200,
      body: RD_MEMBERS,
    },
    [SERVICE_ACCOUNTS]: (init?: RequestInit) => {
      if (init?.method !== "POST") return { status: 200, body: accounts };
      if (applyReply) return applyReply;
      const asked = JSON.parse(String(init.body));
      const applied = {
        id: `sa-${asked.name}`,
        name: asked.name,
        workspaceName: RD,
        roleId: asked.role.toLowerCase(),
        roleName: asked.role,
        purpose: asked.purpose,
        keyCount: 0,
        lastUsedAt: null,
        status: "PENDING_APPROVAL",
        requestedByAccount: "li.na",
        requestedByName: "李娜",
      };
      accounts.push(applied);
      return { status: 201, body: applied };
    },
    ...Object.fromEntries(
      accounts.map((account) => [
        `${SERVICE_ACCOUNTS}/${account.id}`,
        (init?: RequestInit): Reply => {
          if (init?.method !== "DELETE") return { status: 404 };
          accounts.splice(accounts.indexOf(account), 1);
          return { status: 204 };
        },
      ]),
    ),
  });
  return { fetchSpy, accounts };
};

const openServiceAccounts = async (tab = "服务账号 (3)") => {
  await openInBrowser(`/${RD}/access`);
  fireEvent.click(await screen.findByRole("tab", { name: tab }));
};

const serviceAccountRows = () => screen.getAllByRole("row").slice(1);

describe("US-SA-01 AC-1: the service accounts tab explains approval and lists them", () => {
  it("李娜 sees the approval notice and every column of her three service accounts", async () => {
    liNaManagesRd();
    await openServiceAccounts();

    expect(screen.getByRole("tab", { name: "服务账号 (3)" })).toHaveAttribute(
      "aria-selected",
      "true",
    );
    expect(
      screen.getByText("新建服务账号需要平台管理员审批，通过后才能生成 Key。"),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/服务账号是应用和流水线调用 Opik 时使用的身份/),
    ).toBeInTheDocument();
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(3));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "名称",
      "角色",
      "用途",
      "Key",
      "最近使用",
      "状态",
      "申请人",
      "",
    ]);

    const [support, ci, rag] = serviceAccountRows();
    expect(within(support).getByText("support-agent-prod")).toBeInTheDocument();
    expect(within(support).getByText("只读")).toBeInTheDocument();
    expect(
      within(support).getByText("客服 Agent 线上服务运行时读取提示词"),
    ).toBeInTheDocument();
    expect(within(support).getByText("1")).toBeInTheDocument();
    expect(
      within(support).getByText(/^2026-12-02 \d\d:\d\d$/),
    ).toBeInTheDocument();
    expect(within(support).getByText("已生效")).toBeInTheDocument();
    expect(within(support).getByText("李娜")).toBeInTheDocument();
    expect(within(ci).getByText("ci-regression-eval")).toBeInTheDocument();
    expect(within(ci).getByText("读写")).toBeInTheDocument();
    expect(within(ci).getByText("2")).toBeInTheDocument();
    expect(within(rag).getByText("rag-search-prompts")).toBeInTheDocument();
    expect(within(rag).getByText("0")).toBeInTheDocument();
    expect(within(rag).getByText("—")).toBeInTheDocument();
    expect(within(rag).getByText("待审批")).toBeInTheDocument();
  });

  it("an empty workspace says 还没有服务账号", async () => {
    liNaManagesRd([]);
    await openServiceAccounts("服务账号 (0)");

    await waitFor(() =>
      expect(serviceAccountRows().map((row) => row.textContent)).toEqual([
        "还没有服务账号",
      ]),
    );
  });
});

const openRequestDialog = async () => {
  await waitFor(() => expect(serviceAccountRows().length).toBeGreaterThan(0));
  fireEvent.click(screen.getByRole("button", { name: "申请服务账号" }));
  return screen.findByRole("dialog");
};

describe("US-SA-01 AC-4: the role is Read or Write only", () => {
  it("the dialog fixes the workspace and offers 读写 and 只读, 只读 by default", async () => {
    liNaManagesRd();
    await openServiceAccounts();

    const dialog = await openRequestDialog();

    expect(
      within(dialog).getByRole("heading", { name: "申请服务账号" }),
    ).toBeInTheDocument();
    const workspace = within(dialog).getByLabelText("工作区");
    expect(workspace).toHaveValue(RD);
    expect(workspace).toBeDisabled();
    const role = within(dialog).getByLabelText("角色");
    expect(
      within(role)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["读写", "只读"]);
    expect(role).toHaveDisplayValue("只读");
    expect(
      within(dialog).getByText(
        "只读：应用只从 Opik 读取，例如拉取提示词。读写：应用还要写入，例如链路数据、评测结果、反馈分数。",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        "提交后由平台管理员审批。通过后你可以在这里生成 Key。",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByPlaceholderText("例如 support-agent-prod"),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByPlaceholderText("例如：客服机器人运行时读取提示词"),
    ).toBeInTheDocument();
  });
});

/** Fills in the request dialog the way 李娜 does and submits it. */
const submitRequest = (
  dialog: HTMLElement,
  { name, role, purpose }: { name: string; role?: string; purpose: string },
) => {
  fireEvent.change(within(dialog).getByLabelText("名称"), {
    target: { value: name },
  });
  if (role)
    fireEvent.change(within(dialog).getByLabelText("角色"), {
      target: { value: role },
    });
  fireEvent.change(within(dialog).getByLabelText("用途说明"), {
    target: { value: purpose },
  });
  fireEvent.click(within(dialog).getByRole("button", { name: "提交申请" }));
};

describe("US-SA-01 AC-2: a submitted request waits for approval", () => {
  it("search-eval-ci is listed pending with no key, by 李娜, and can only be withdrawn", async () => {
    const { fetchSpy } = liNaManagesRd();
    await openServiceAccounts();

    submitRequest(await openRequestDialog(), {
      name: "search-eval-ci",
      role: "Write",
      purpose: "搜索组流水线写入评测结果",
    });

    expect(
      await screen.findByText("申请已提交，等待平台管理员审批"),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(4));
    expect(
      screen.getByRole("tab", { name: "服务账号 (4)" }),
    ).toBeInTheDocument();
    const added = serviceAccountRows()[3];
    expect(within(added).getByText("search-eval-ci")).toBeInTheDocument();
    expect(within(added).getByText("读写")).toBeInTheDocument();
    expect(within(added).getByText("待审批")).toBeInTheDocument();
    expect(within(added).getByText("0")).toBeInTheDocument();
    expect(within(added).getByText("李娜")).toBeInTheDocument();
    expect(
      within(added)
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["撤回申请"]);
    expect(within(added).queryByText("管理 Key")).not.toBeInTheDocument();

    const [, init] = fetchSpy.mock.calls.find(
      ([input, init]) =>
        String(input).endsWith(SERVICE_ACCOUNTS) && init?.method === "POST",
    )!;
    expect(JSON.parse(String(init?.body))).toEqual({
      name: "search-eval-ci",
      role: "Write",
      purpose: "搜索组流水线写入评测结果",
    });
  });
});

describe("US-SA-01 AC-3: a request without name or purpose, or with a taken name, is not submitted", () => {
  it.each([
    [
      "名称为空",
      { name: "  ", purpose: "搜索组流水线写入评测结果" },
      "请输入名称",
    ],
    [
      "用途说明为空",
      { name: "search-eval-ci", purpose: " " },
      "请填写用途说明",
    ],
  ])(
    "%s: the dialog says so and nothing is sent",
    async (_, filled, notice) => {
      const { fetchSpy, accounts } = liNaManagesRd();
      await openServiceAccounts();

      const dialog = await openRequestDialog();
      submitRequest(dialog, filled);

      expect(await within(dialog).findByText(notice)).toBeInTheDocument();
      expect(
        fetchSpy.mock.calls.some(([, init]) => init?.method === "POST"),
      ).toBe(false);
      expect(accounts).toHaveLength(3);
    },
  );

  it.each([
    ["SERVICE_ACCOUNT_NAME_REQUIRED", 400, "请输入名称"],
    ["SERVICE_ACCOUNT_PURPOSE_REQUIRED", 400, "请填写用途说明"],
    ["SERVICE_ACCOUNT_NAME_TAKEN", 409, "已存在同名服务账号"],
  ])(
    "the service refusing with %s (%i) is told in the dialog and the list gains nothing",
    async (code, status, notice) => {
      liNaManagesRd(
        RD_SERVICE_ACCOUNTS.map((account) => ({ ...account })),
        { status, body: { code, message: "refused" } },
      );
      await openServiceAccounts();

      const dialog = await openRequestDialog();
      submitRequest(dialog, {
        name: "support-agent-prod",
        purpose: "搜索组流水线写入评测结果",
      });

      expect(await within(dialog).findByText(notice)).toBeInTheDocument();
      // The open dialog hides the page behind it from the accessibility tree.
      expect(screen.getAllByRole("row", { hidden: true })).toHaveLength(4);
      expect(
        screen.queryByText("申请已提交，等待平台管理员审批"),
      ).not.toBeInTheDocument();
    },
  );
});

describe("US-SA-01 AC-5: withdrawing a pending request", () => {
  it("rag-search-prompts is withdrawn with 「申请已撤回」 and leaves the list", async () => {
    const { fetchSpy } = liNaManagesRd();
    await openServiceAccounts();
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(3));

    const rag = serviceAccountRows()[2];
    fireEvent.click(within(rag).getByRole("button", { name: "撤回申请" }));

    expect(await screen.findByText("申请已撤回")).toBeInTheDocument();
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(2));
    expect(screen.queryByText("rag-search-prompts")).not.toBeInTheDocument();
    expect(
      screen.getByRole("tab", { name: "服务账号 (2)" }),
    ).toBeInTheDocument();
    expect(
      fetchSpy.mock.calls.some(
        ([input, init]) =>
          String(input).endsWith(`${SERVICE_ACCOUNTS}/sa-rag-search-prompts`) &&
          init?.method === "DELETE",
      ),
    ).toBe(true);
  });

  it("service accounts in effect offer no withdraw", async () => {
    liNaManagesRd();
    await openServiceAccounts();
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(3));

    const [support, ci] = serviceAccountRows();
    for (const row of [support, ci]) {
      expect(
        within(row).queryByRole("button", { name: "撤回申请" }),
      ).not.toBeInTheDocument();
      // US-SA-02 AC-3: in effect, the requester is offered 管理 Key instead.
      expect(
        within(row).getByRole("button", { name: "管理 Key" }),
      ).toBeInTheDocument();
    }
  });
});

describe("US-SA-01 AC-7: non-managers neither see nor reach service accounts", () => {
  const wangLeiInRd = () =>
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: WANG_LEI },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Write"),
      [`/enterprise-api/workspaces/${RD}/members`]: { status: 403 },
      [SERVICE_ACCOUNTS]: { status: 403 },
    });

  it("王磊 (Write) has no 访问管理 in the left menu", async () => {
    const fetchSpy = wangLeiInRd();
    await openInBrowser(`/${RD}/overview`);

    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(
        fetchSpy.mock.calls.some(([input]) =>
          String(input).endsWith(`/${RD}/my-permissions`),
        ),
      ).toBe(true),
    );
    expect(
      screen.queryByRole("link", { name: "访问管理" }),
    ).not.toBeInTheDocument();
  });

  it("王磊 typing the address is redirected to overview and shown no service account", async () => {
    const fetchSpy = wangLeiInRd();
    await openInBrowser(`/${RD}/access`);

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("tab")).not.toBeInTheDocument();
    expect(screen.queryByText("rag-search-prompts")).not.toBeInTheDocument();
    expect(
      fetchSpy.mock.calls.some(([input]) =>
        String(input).endsWith(SERVICE_ACCOUNTS),
      ),
    ).toBe(false);
  });

  it("shows the no-access notice and no table if the service answers 403", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Manage"),
      [`/enterprise-api/workspaces/${RD}/members`]: {
        status: 200,
        body: RD_MEMBERS,
      },
      [SERVICE_ACCOUNTS]: { status: 403 },
    });
    await openServiceAccounts("服务账号 (0)");

    expect(
      await screen.findByText("你没有管理本工作区服务账号的权限。"),
    ).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "申请服务账号" }),
    ).not.toBeInTheDocument();
  });
});

describe("US-SA-01: service accounts in English (rule 8)", () => {
  it("shows the tab, notices, table, dialog, roles, statuses and toasts in English", async () => {
    switchTo("en");
    liNaManagesRd();
    await openInBrowser(`/${RD}/access`);
    fireEvent.click(
      await screen.findByRole("tab", { name: "Service accounts (3)" }),
    );

    expect(
      screen.getByText(
        "New service accounts need approval from a platform admin before keys can be created.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/A service account is the identity an application/),
    ).toBeInTheDocument();
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(3));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "Name",
      "Role",
      "Purpose",
      "Key",
      "Last used",
      "Status",
      "Requested by",
      "",
    ]);
    const [support, ci, rag] = serviceAccountRows();
    expect(within(support).getByText("Read")).toBeInTheDocument();
    expect(within(support).getByText("Active")).toBeInTheDocument();
    expect(within(ci).getByText("Write")).toBeInTheDocument();
    expect(within(rag).getByText("Pending approval")).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole("button", { name: "Request service account" }),
    );
    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByRole("heading", { name: "Request service account" }),
    ).toBeInTheDocument();
    expect(within(dialog).getByLabelText("Workspace")).toHaveValue(RD);
    const role = within(dialog).getByLabelText("Role");
    expect(
      within(role)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["Write", "Read"]);
    expect(role).toHaveDisplayValue("Read");
    expect(
      within(dialog).getByPlaceholderText("e.g. support-agent-prod"),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByPlaceholderText(
        "e.g. the support bot reads prompts at runtime",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        "A platform admin reviews the request. After approval you can create keys here.",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "Cancel" }),
    ).toBeInTheDocument();

    fireEvent.click(
      within(dialog).getByRole("button", { name: "Submit request" }),
    );
    expect(await within(dialog).findByText("Enter a name")).toBeInTheDocument();
    fireEvent.change(within(dialog).getByLabelText("Name"), {
      target: { value: "search-eval-ci" },
    });
    fireEvent.click(
      within(dialog).getByRole("button", { name: "Submit request" }),
    );
    expect(
      await within(dialog).findByText("Enter a purpose"),
    ).toBeInTheDocument();
    fireEvent.change(within(dialog).getByLabelText("Purpose"), {
      target: { value: "搜索组流水线写入评测结果" },
    });
    fireEvent.click(
      within(dialog).getByRole("button", { name: "Submit request" }),
    );
    expect(
      await screen.findByText("Request submitted for approval"),
    ).toBeInTheDocument();
    await waitFor(() => expect(serviceAccountRows()).toHaveLength(4));

    fireEvent.click(
      within(serviceAccountRows()[2]).getByRole("button", { name: "Withdraw" }),
    );
    expect(await screen.findByText("Request withdrawn")).toBeInTheDocument();
  });
});
