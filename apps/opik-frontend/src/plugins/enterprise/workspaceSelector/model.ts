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

/** How many workspaces 最近访问 keeps. */
export const RECENT_LIMIT = 5;

/** Puts the workspace just entered first in the recently visited, once, keeping at most 5 (prototype `visit()`). */
export const recordVisit = (recent: string[], name: string) =>
  [name, ...recent.filter((visited) => visited !== name)].slice(
    0,
    RECENT_LIMIT,
  );

/** Pins a workspace that is not pinned, unpins one that is (prototype `pin`). */
export const togglePin = (pinned: string[], name: string) =>
  pinned.includes(name)
    ? pinned.filter((pinnedName) => pinnedName !== name)
    : [...pinned, name];

/**
 * With a search term: one flat `matches` section of the names containing it, ignoring case, or nothing at all when
 * none does. Without one: 已置顶 (pinned, in the order of the workspace list), then 最近访问 (the unpinned ones most
 * recently visited first, at most 5), then the rest under 其他工作区 in the order of the workspace list; empty sections
 * are left out, and so is any pinned or visited workspace one can no longer enter.
 */
export const groupWorkspaces = ({
  workspaces,
  pinned,
  recent,
  search,
}: GroupInput): Section[] => {
  const term = search.trim().toLowerCase();
  if (term) {
    const matches = workspaces.filter((name) =>
      name.toLowerCase().includes(term),
    );
    return matches.length ? [{ id: "matches", workspaces: matches }] : [];
  }
  const pinnedNow = workspaces.filter((name) => pinned.includes(name));
  const recentNow = recent
    .filter((name) => workspaces.includes(name) && !pinned.includes(name))
    .slice(0, RECENT_LIMIT);
  const sections: Section[] = [
    { id: "pinned", workspaces: pinnedNow },
    { id: "recent", workspaces: recentNow },
    {
      id: "others",
      workspaces: workspaces.filter(
        (name) => !pinnedNow.includes(name) && !recentNow.includes(name),
      ),
    },
  ];
  return sections.filter((section) => section.workspaces.length > 0);
};
