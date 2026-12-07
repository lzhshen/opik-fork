import { describe, expect, it } from "vitest";

import { groupWorkspaces } from "./model";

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
