import { describe, expect, it } from "vitest";

import { groupWorkspaces, togglePin } from "./model";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";

describe("groupWorkspaces: searching (US-NAV-03 AC-3)", () => {
  it.each([
    ["cs", [CS]],
    ["CS", [CS]],
    ["-", [RD, CS]],
    ["  agent ", [RD]],
  ])("keeps the workspaces whose name contains %j, ignoring case", (search, expected) => {
    expect(
      groupWorkspaces({ workspaces: [RD, CS], pinned: [CS], recent: [RD], search }),
    ).toEqual([{ id: "matches", workspaces: expected }]);
  });

  it("finds nothing for xyz", () => {
    expect(
      groupWorkspaces({ workspaces: [RD, CS], pinned: [], recent: [], search: "xyz" }),
    ).toEqual([]);
  });
});

describe("pinning (US-NAV-03 AC-4)", () => {
  it("lists pinned workspaces under 已置顶, in the order of the workspace list, before the others", () => {
    expect(
      groupWorkspaces({ workspaces: [RD, CS], pinned: [CS], recent: [], search: "" }),
    ).toEqual([
      { id: "pinned", workspaces: [CS] },
      { id: "others", workspaces: [RD] },
    ]);
  });

  it("leaves out empty sections", () => {
    expect(
      groupWorkspaces({ workspaces: [RD, CS], pinned: [CS, RD], recent: [], search: "" }),
    ).toEqual([{ id: "pinned", workspaces: [RD, CS] }]);
  });

  it("togglePin pins an unpinned workspace and unpins a pinned one", () => {
    expect(togglePin([], CS)).toEqual([CS]);
    expect(togglePin([RD], CS)).toEqual([RD, CS]);
    expect(togglePin([RD, CS], RD)).toEqual([CS]);
  });
});
