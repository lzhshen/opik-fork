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

/**
 * With a search term: one flat `matches` section of the names containing it, ignoring case, or nothing at all when
 * none does. Without one: the workspaces as they are.
 */
export const groupWorkspaces = ({
  workspaces,
  search,
}: GroupInput): Section[] => {
  const term = search.trim().toLowerCase();
  if (term) {
    const matches = workspaces.filter((name) =>
      name.toLowerCase().includes(term),
    );
    return matches.length ? [{ id: "matches", workspaces: matches }] : [];
  }
  return [{ id: "others", workspaces }];
};
