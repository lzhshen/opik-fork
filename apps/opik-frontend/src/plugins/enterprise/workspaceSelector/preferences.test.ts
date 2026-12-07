import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { readPinned, savePinned } from "./preferences";

beforeEach(() => window.localStorage.clear());
afterEach(() => vi.restoreAllMocks());

describe("switcher preferences in this browser (US-NAV-03 AC-4)", () => {
  it("starts with nothing pinned", () => {
    expect(readPinned("li.na")).toEqual([]);
  });

  it("keeps each account's pins apart", () => {
    savePinned("li.na", ["cs-chatbot"]);

    expect(readPinned("li.na")).toEqual(["cs-chatbot"]);
    expect(readPinned("wang.lei")).toEqual([]);
  });

  it("ignores what is not a list of names", () => {
    window.localStorage.setItem("opik.enterprise.pinnedWorkspaces.li.na", "{oops");
    expect(readPinned("li.na")).toEqual([]);
    window.localStorage.setItem("opik.enterprise.pinnedWorkspaces.li.na", '[1,"cs-chatbot"]');
    expect(readPinned("li.na")).toEqual(["cs-chatbot"]);
  });

  it("does not break when storage is blocked (privacy mode)", () => {
    vi.spyOn(window, "localStorage", "get").mockImplementation(() => {
      throw new DOMException("blocked", "SecurityError");
    });

    expect(() => savePinned("li.na", ["cs-chatbot"])).not.toThrow();
    expect(readPinned("li.na")).toEqual([]);
  });
});
