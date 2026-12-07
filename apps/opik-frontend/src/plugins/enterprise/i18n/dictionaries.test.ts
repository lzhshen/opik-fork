import { describe, expect, it } from "vitest";

type Dictionary = Record<string, string>;

const load = (modules: Record<string, { default: Dictionary }>) =>
  Object.fromEntries(
    Object.entries(modules).map(([path, module]) => [
      path.replace(/^.*\//, ""),
      module.default,
    ]),
  );

const zh = load(import.meta.glob("./zh/*.ts", { eager: true }));
const en = load(import.meta.glob("./en/*.ts", { eager: true }));

describe("enterprise dictionaries", () => {
  it("has the same domain files in Chinese and English", () => {
    expect(Object.keys(en).sort()).toEqual(Object.keys(zh).sort());
  });

  it.each(Object.keys(zh))(
    "has matching, non-empty entries in both languages (%s)",
    (domain) => {
      expect(Object.keys(en[domain]).sort()).toEqual(
        Object.keys(zh[domain]).sort(),
      );
      [...Object.values(zh[domain]), ...Object.values(en[domain])].forEach(
        (text) => expect(text.trim()).not.toBe(""),
      );
    },
  );
});
