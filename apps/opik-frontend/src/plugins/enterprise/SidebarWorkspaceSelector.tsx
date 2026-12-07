import React, { useState } from "react";
import { useNavigate } from "@tanstack/react-router";
import { ChevronDown } from "lucide-react";

import { useActiveWorkspaceName } from "@/store/AppStore";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/ui/dropdown-menu";
import { Input } from "@/ui/input";
import { formatRoleLabel, useLocale, useMessages } from "./i18n";
import { useMyWorkspaces } from "./myWorkspaces";
import { groupWorkspaces } from "./workspaceSelector/model";

type SidebarWorkspaceSelectorProps = {
  expanded?: boolean;
};

const initialOf = (name: string) => name.charAt(0).toUpperCase();

/**
 * The workspace switcher at the top of Opik's workspace sidebar (CAP-OPIK-FE slot `SidebarWorkspaceSelector`,
 * prototype `wsSelector()`, US-NAV-03): lists only the workspaces the signed-in person can enter, labelled with the
 * role held in the current one; picking one opens its overview, where WorkspacePreloader makes it the active one.
 */
const SidebarWorkspaceSelector: React.FC<SidebarWorkspaceSelectorProps> = ({
  expanded = true,
}) => {
  const { workspaceSelector: text } = useMessages();
  const activeWorkspace = useActiveWorkspaceName();
  const { locale } = useLocale();
  const { workspaces } = useMyWorkspaces();
  const navigate = useNavigate();
  const [search, setSearch] = useState("");

  const sections = groupWorkspaces({
    workspaces: workspaces.map(({ name }) => name),
    pinned: [],
    recent: [],
    search,
  });

  const role = workspaces.find(({ name }) => name === activeWorkspace)?.role;
  const switchTo = (workspaceName: string) =>
    navigate({ to: "/$workspaceName/overview", params: { workspaceName } });

  return (
    <DropdownMenu onOpenChange={() => setSearch("")}>
      <DropdownMenuTrigger asChild>
        <button
          type="button"
          aria-label={text.switch}
          className="flex w-full items-center gap-1.5 rounded-md px-1 py-0.5 hover:bg-primary-foreground"
        >
          <span className="comet-body-xs-accented flex size-8 shrink-0 items-center justify-center rounded-md bg-muted text-muted-slate">
            {initialOf(activeWorkspace)}
          </span>
          {expanded && (
            <>
              <span className="flex min-w-0 flex-1 flex-col items-stretch text-left">
                <span className="comet-body-xs-accented text-light-slate">
                  {role
                    ? `${text.workspace} · ${formatRoleLabel(role, locale)}`
                    : text.workspace}
                </span>
                <span className="comet-body-s-accented truncate text-foreground">
                  {activeWorkspace}
                </span>
              </span>
              <ChevronDown className="size-3.5 shrink-0 text-light-slate" />
            </>
          )}
        </button>
      </DropdownMenuTrigger>
      <DropdownMenuContent className="w-[300px]" align="start">
        <Input
          className="mb-1"
          dimension="sm"
          value={search}
          placeholder={text.search}
          aria-label={text.search}
          onChange={(event) => setSearch(event.target.value)}
          // Keep the menu's type-ahead from taking the letters typed into the search box.
          onKeyDown={(event) => event.key !== "Escape" && event.stopPropagation()}
        />
        <div className="max-h-80 overflow-auto">
          {sections.length === 0 ? (
            <div className="comet-body-xs px-2 py-3 text-center text-light-slate">
              {text.noResults}
            </div>
          ) : (
            sections.map((section) =>
              section.workspaces.map((name) => (
                <DropdownMenuItem key={name} onSelect={() => switchTo(name)}>
                  {name}
                </DropdownMenuItem>
              )),
            )
          )}
        </div>
      </DropdownMenuContent>
    </DropdownMenu>
  );
};

export default SidebarWorkspaceSelector;
