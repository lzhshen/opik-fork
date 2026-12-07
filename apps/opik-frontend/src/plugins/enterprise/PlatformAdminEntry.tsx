import React, { useState } from "react";
import { useNavigate, useRouterState } from "@tanstack/react-router";
import { ChevronDown } from "lucide-react";

import { Button } from "@/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/ui/dropdown-menu";
import { Input } from "@/ui/input";
import { useMessages } from "./i18n";
import { ADMIN_OVERVIEW_PATH } from "./landing";
import { useMyWorkspaces } from "./myWorkspaces";

const isAdminConsole = (pathname: string) =>
  pathname === "/admin" || pathname.startsWith("/admin/");

/**
 * In the admin console, a searchable list of the workspaces not archived (prototype `enterWs`); picking one opens its
 * overview, where the platform admin acts as Manage without being a member (US-WS-05).
 */
const GoToWorkspace: React.FC = () => {
  const { platformAdmin: text, workspaceSelector } = useMessages();
  const { workspaces, refresh } = useMyWorkspaces();
  const navigate = useNavigate();
  const [search, setSearch] = useState("");

  const needle = search.trim().toLowerCase();
  const matches = workspaces
    .map(({ name }) => name)
    .filter((name) => name.toLowerCase().includes(needle));

  const onOpenChange = (open: boolean) => {
    setSearch("");
    // Workspaces are created and archived while one works: offer the latest list.
    if (open) void refresh();
  };

  return (
    <DropdownMenu onOpenChange={onOpenChange}>
      <DropdownMenuTrigger asChild>
        <Button variant="outline" size="sm">
          {text.goToWorkspace}
          <ChevronDown className="ml-1 size-3.5" />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent className="w-[300px]" align="end">
        <Input
          className="mb-1"
          dimension="sm"
          value={search}
          placeholder={workspaceSelector.search}
          aria-label={workspaceSelector.search}
          onChange={(event) => setSearch(event.target.value)}
          // Keep the menu's type-ahead from taking the letters typed into the search box.
          onKeyDown={(event) =>
            event.key !== "Escape" && event.stopPropagation()
          }
        />
        <div className="max-h-80 overflow-auto">
          {matches.length === 0 ? (
            <div className="comet-body-xs px-2 py-3 text-center text-light-slate">
              {workspaceSelector.noResults}
            </div>
          ) : (
            matches.map((workspaceName) => (
              <DropdownMenuItem
                key={workspaceName}
                onSelect={() =>
                  navigate({
                    to: "/$workspaceName/overview",
                    params: { workspaceName },
                  })
                }
              >
                <span className="truncate">{workspaceName}</span>
              </DropdownMenuItem>
            ))
          )}
        </div>
      </DropdownMenuContent>
    </DropdownMenu>
  );
};

/** Anywhere else, the way back to the admin console (prototype `goAdmin`). */
const BackToAdminConsole: React.FC = () => {
  const { platformAdmin: text } = useMessages();
  const navigate = useNavigate();

  return (
    <Button
      variant="outline"
      size="sm"
      onClick={() => navigate({ to: ADMIN_OVERVIEW_PATH })}
    >
      {text.adminConsole}
    </Button>
  );
};

/**
 * A platform admin's way across, left of the avatar menu (prototype `userMenuBtn()`): from the admin console into
 * any workspace, and from anywhere else back to the admin console. Rendered for platform admins only, under the router.
 */
const PlatformAdminEntry: React.FC = () => {
  const pathname = useRouterState({
    select: (state) => (state.resolvedLocation ?? state.location).pathname,
  });

  return isAdminConsole(pathname) ? <GoToWorkspace /> : <BackToAdminConsole />;
};

export default PlatformAdminEntry;
