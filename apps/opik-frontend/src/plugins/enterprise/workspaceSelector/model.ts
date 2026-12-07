// What the workspace switcher lists (US-NAV-03, prototype `wsSelector()`).

export type SectionId = "matches" | "pinned" | "recent" | "others";

export type Section = {
  id: SectionId;
  /** Workspace names, in the order they are listed. */
  workspaces: string[];
};

export type GroupInput = {
  /** The workspaces one can enter now, oldest first: anything else in `pinned` or `recent` is left out. */
  workspaces: string[];
  pinned: string[];
  /** Most recently visited first. */
  recent: string[];
  search: string;
};

/** Pins a workspace that is not pinned, unpins one that is (prototype `pin`). */
export const togglePin = (pinned: string[], name: string) =>
  pinned.includes(name)
    ? pinned.filter((pinnedName) => pinnedName !== name)
    : [...pinned, name];

/**
 * With a search term: one flat `matches` section of the names containing it, ignoring case, or nothing at all when
 * none does. Without one: 已置顶 (pinned), then the rest under 其他工作区, each in the order of the workspace list;
 * empty sections are left out.
 */
export const groupWorkspaces = ({
  workspaces,
  pinned,
  search,
}: GroupInput): Section[] => {
  const term = search.trim().toLowerCase();
  if (term) {
    const matches = workspaces.filter((name) =>
      name.toLowerCase().includes(term),
    );
    return matches.length ? [{ id: "matches", workspaces: matches }] : [];
  }
  const sections: Section[] = [
    { id: "pinned", workspaces: workspaces.filter((name) => pinned.includes(name)) },
    { id: "others", workspaces: workspaces.filter((name) => !pinned.includes(name)) },
  ];
  return sections.filter((section) => section.workspaces.length > 0);
};
