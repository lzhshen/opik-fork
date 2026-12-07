// The switcher's personal browser preferences (design §2.1 scenario 5): kept per account so people sharing a browser
// do not see each other's, and left in place on signing out like the language.

const pinnedKey = (account: string) =>
  `opik.enterprise.pinnedWorkspaces.${account}`;

const readNames = (key: string): string[] => {
  try {
    const stored: unknown = JSON.parse(
      window.localStorage.getItem(key) ?? "[]",
    );
    return Array.isArray(stored)
      ? stored.filter((name): name is string => typeof name === "string")
      : [];
  } catch {
    return [];
  }
};

const saveNames = (key: string, names: string[]) => {
  try {
    window.localStorage.setItem(key, JSON.stringify(names));
  } catch {
    // Storage can be blocked (e.g. privacy mode); the choice then lasts until the page reloads.
  }
};

/** Nothing is pinned until the person pins it (unlike the prototype's demo data). */
export const readPinned = (account: string) => readNames(pinnedKey(account));

export const savePinned = (account: string, pinned: string[]) =>
  saveNames(pinnedKey(account), pinned);
