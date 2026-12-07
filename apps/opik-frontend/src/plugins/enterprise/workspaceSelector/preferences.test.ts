import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import {
  readPinned,
  readRecent,
  rememberVisit,
  savePinned,
} from "./preferences";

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
    window.localStorage.setItem(
      "opik.enterprise.pinnedWorkspaces.li.na",
      "{oops",
    );
    expect(readPinned("li.na")).toEqual([]);
    window.localStorage.setItem(
      "opik.enterprise.pinnedWorkspaces.li.na",
      '[1,"cs-chatbot"]',
    );
    expect(readPinned("li.na")).toEqual(["cs-chatbot"]);
  });

  it("does not break when storage is blocked (privacy mode)", () => {
    vi.spyOn(window, "localStorage", "get").mockImplementation(() => {
      throw new DOMException("blocked", "SecurityError");
    });

    expect(() => savePinned("li.na", ["cs-chatbot"])).not.toThrow();
    expect(() => rememberVisit("li.na", "cs-chatbot")).not.toThrow();
    expect(readPinned("li.na")).toEqual([]);
    expect(readRecent("li.na")).toEqual([]);
  });
});

describe("recently visited in this browser (US-NAV-03 AC-5)", () => {
  it("remembers each account's visits, most recent first", () => {
    rememberVisit("li.na", "rd-agent-platform");
    rememberVisit("li.na", "cs-chatbot");

    expect(readRecent("li.na")).toEqual(["cs-chatbot", "rd-agent-platform"]);
    expect(readRecent("wang.lei")).toEqual([]);
  });
});
