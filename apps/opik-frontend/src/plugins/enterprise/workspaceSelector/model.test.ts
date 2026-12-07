import { describe, expect, it } from "vitest";

import { groupWorkspaces, recordVisit, togglePin } from "./model";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";

describe("groupWorkspaces: searching (US-NAV-03 AC-3)", () => {
  it.each([
    ["cs", [CS]],
    ["CS", [CS]],
    ["-", [RD, CS]],
    ["  agent ", [RD]],
  ])(
    "keeps the workspaces whose name contains %j, ignoring case",
    (search, expected) => {
      expect(
        groupWorkspaces({
          workspaces: [RD, CS],
          pinned: [CS],
          recent: [RD],
          search,
        }),
      ).toEqual([{ id: "matches", workspaces: expected }]);
    },
  );

  it("finds nothing for xyz", () => {
    expect(
      groupWorkspaces({
        workspaces: [RD, CS],
        pinned: [],
        recent: [],
        search: "xyz",
      }),
    ).toEqual([]);
  });
});

describe("pinning (US-NAV-03 AC-4)", () => {
  it("lists pinned workspaces under 已置顶, in the order of the workspace list, before the others", () => {
    expect(
      groupWorkspaces({
        workspaces: [RD, CS],
        pinned: [CS],
        recent: [],
        search: "",
      }),
    ).toEqual([
      { id: "pinned", workspaces: [CS] },
      { id: "others", workspaces: [RD] },
    ]);
  });

  it("leaves out empty sections", () => {
    expect(
      groupWorkspaces({
        workspaces: [RD, CS],
        pinned: [CS, RD],
        recent: [],
        search: "",
      }),
    ).toEqual([{ id: "pinned", workspaces: [RD, CS] }]);
  });

  it("togglePin pins an unpinned workspace and unpins a pinned one", () => {
    expect(togglePin([], CS)).toEqual([CS]);
    expect(togglePin([RD], CS)).toEqual([RD, CS]);
    expect(togglePin([RD, CS], RD)).toEqual([CS]);
  });
});

describe("recently visited (US-NAV-03 AC-5)", () => {
  const W = ["w1", "w2", "w3", "w4", "w5", "w6", "w7"];

  it("recordVisit puts the workspace first, once, and keeps at most 5", () => {
    expect(recordVisit([], RD)).toEqual([RD]);
    expect(recordVisit([RD], CS)).toEqual([CS, RD]);
    expect(recordVisit([CS, RD], RD)).toEqual([RD, CS]);
    expect(recordVisit(["w5", "w4", "w3", "w2", "w1"], "w6")).toEqual([
      "w6",
      "w5",
      "w4",
      "w3",
      "w2",
    ]);
  });

  it("lists 最近访问 most recent first, between 已置顶 and 其他工作区", () => {
    expect(
      groupWorkspaces({
        workspaces: [RD, CS],
        pinned: [],
        recent: [CS, RD],
        search: "",
      }),
    ).toEqual([{ id: "recent", workspaces: [CS, RD] }]);
    expect(
      groupWorkspaces({
        workspaces: W,
        pinned: ["w7"],
        recent: ["w2", "w7", "w1"],
        search: "",
      }),
    ).toEqual([
      { id: "pinned", workspaces: ["w7"] },
      { id: "recent", workspaces: ["w2", "w1"] },
      { id: "others", workspaces: ["w3", "w4", "w5", "w6"] },
    ]);
  });

  it("shows at most 5 under 最近访问 and the rest under 其他工作区", () => {
    expect(
      groupWorkspaces({
        workspaces: W,
        pinned: [],
        recent: ["w6", "w5", "w4", "w3", "w2", "w1"],
        search: "",
      }),
    ).toEqual([
      { id: "recent", workspaces: ["w6", "w5", "w4", "w3", "w2"] },
      { id: "others", workspaces: ["w1", "w7"] },
    ]);
  });
});

describe("a workspace one can no longer enter (US-NAV-03 AC-6)", () => {
  it("is left out of 已置顶, 最近访问 and the search", () => {
    expect(
      groupWorkspaces({
        workspaces: [RD],
        pinned: [CS],
        recent: [CS, RD],
        search: "",
      }),
    ).toEqual([{ id: "recent", workspaces: [RD] }]);
    expect(
      groupWorkspaces({
        workspaces: [RD],
        pinned: [CS],
        recent: [CS],
        search: "cs",
      }),
    ).toEqual([]);
  });
});
