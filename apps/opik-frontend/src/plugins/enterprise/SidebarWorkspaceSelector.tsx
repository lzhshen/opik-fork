import React, { useState } from "react";
import { useNavigate } from "@tanstack/react-router";
import { ChevronDown, Star } from "lucide-react";

import { cn } from "@/lib/utils";
import { useActiveWorkspaceName } from "@/store/AppStore";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/ui/dropdown-menu";
import { Input } from "@/ui/input";
import { useLocale, useMessages } from "./i18n";
import { ADMIN_WORKSPACES_PATH } from "./landing";
import { useMyWorkspaces } from "./myWorkspaces";
import { roleBadge } from "./navigation";
import { useWorkspaceAccess } from "./navigation/WorkspaceAccessGate";
import { usePrincipal } from "./principal";
import {
  SectionId,
  groupWorkspaces,
  togglePin,
} from "./workspaceSelector/model";
import {
  readPinned,
  readRecent,
  savePinned,
} from "./workspaceSelector/preferences";

type SidebarWorkspaceSelectorProps = {
  expanded?: boolean;
};

const initialOf = (name: string) => name.charAt(0).toUpperCase();

const Thumb: React.FC<{ name: string; className?: string }> = ({
  name,
  className,
}) => (
  // The initial is drawn, not written: the row reads as the workspace name alone.
  <span
    aria-hidden
    data-initial={initialOf(name)}
    className={cn(
      "comet-body-xs-accented flex shrink-0 items-center justify-center rounded-md bg-muted text-muted-slate before:content-[attr(data-initial)]",
      className,
    )}
  />
);

/**
 * The workspace switcher at the top of Opik's workspace sidebar (CAP-OPIK-FE slot `SidebarWorkspaceSelector`,
 * prototype `wsSelector()`, US-NAV-03): lists only the workspaces the signed-in person can enter, labelled with the
 * role held in the current one; picking one opens its overview, where WorkspacePreloader makes it the active one.
 * Pins and recent visits are this person's preferences in this browser. A platform admin also finds the way to manage
 * all workspaces in the admin console at the bottom (US-WS-05).
 */
const SidebarWorkspaceSelector: React.FC<SidebarWorkspaceSelectorProps> = ({
  expanded = true,
}) => {
  const { workspaceSelector: text, platformAdmin } = useMessages();
  const { locale } = useLocale();
  const activeWorkspace = useActiveWorkspaceName();
  const principal = usePrincipal();
  const account = principal?.account ?? "";
  const { workspaces, refresh } = useMyWorkspaces();
  const { role: accessRole } = useWorkspaceAccess();
  const navigate = useNavigate();
  const [search, setSearch] = useState("");
  const [pinned, setPinned] = useState<string[]>(() => readPinned(account));
  const [recent, setRecent] = useState<string[]>(() => readRecent(account));

  const sectionTitles: Record<SectionId, string | null> = {
    matches: null,
    pinned: text.pinned,
    recent: text.recent,
    others: text.others,
  };
  const sections = groupWorkspaces({
    workspaces: workspaces.map(({ name }) => name),
    pinned,
    recent,
    search,
  });

  const role =
    workspaces.find(({ name }) => name === activeWorkspace)?.role || accessRole;
  const isPlatformAdmin = principal?.platformRole === "PLATFORM_ADMIN";
  const badge =
    role || isPlatformAdmin
      ? roleBadge(role, isPlatformAdmin, locale)
      : text.workspace;
  const switchTo = (workspaceName: string) =>
    navigate({ to: "/$workspaceName/overview", params: { workspaceName } });
  const pin = (name: string) => {
    const next = togglePin(pinned, name);
    savePinned(account, next);
    setPinned(next);
  };
  const onOpenChange = (open: boolean) => {
    setSearch("");
    if (!open) return;
    // Memberships can change while one works: a workspace one was removed from must not be offered (AC-6).
    void refresh();
    setPinned(readPinned(account));
    setRecent(readRecent(account));
  };

  return (
    <DropdownMenu onOpenChange={onOpenChange}>
      <DropdownMenuTrigger asChild>
        <button
          type="button"
          aria-label={text.switch}
          title={badge}
          className="flex w-full items-center gap-1.5 rounded-md px-1 py-0.5 hover:bg-primary-foreground"
        >
          <Thumb name={activeWorkspace} className="size-8" />
          {expanded && (
            <>
              <span className="flex min-w-0 flex-1 flex-col items-stretch text-left">
                <span className="comet-body-xs-accented text-light-slate">
                  {badge}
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
          onKeyDown={(event) =>
            event.key !== "Escape" && event.stopPropagation()
          }
        />
        <div className="max-h-80 overflow-auto">
          {sections.length === 0 ? (
            <div className="comet-body-xs px-2 py-3 text-center text-light-slate">
              {text.noResults}
            </div>
          ) : (
            sections.map((section) => {
              const title = sectionTitles[section.id];
              const titleId = `enterprise-workspace-selector-${section.id}`;
              return (
                <DropdownMenuGroup
                  key={section.id}
                  aria-labelledby={title ? titleId : undefined}
                >
                  {title && (
                    <DropdownMenuLabel
                      id={titleId}
                      className="comet-body-xs-accented text-light-slate"
                    >
                      {title}
                    </DropdownMenuLabel>
                  )}
                  {section.workspaces.map((name) => {
                    const isPinned = pinned.includes(name);
                    return (
                      <DropdownMenuItem
                        key={name}
                        className={cn(
                          "gap-2",
                          name === activeWorkspace && "bg-primary-foreground",
                        )}
                        onSelect={() => switchTo(name)}
                      >
                        <Thumb name={name} className="size-6" />
                        <span className="grow truncate">{name}</span>
                        <button
                          type="button"
                          aria-label={isPinned ? text.unpin : text.pin}
                          title={isPinned ? text.unpin : text.pin}
                          className={cn(
                            "rounded p-0.5 hover:bg-muted",
                            isPinned ? "text-warning" : "text-light-slate",
                          )}
                          // Pinning is not switching: keep the click from selecting the row.
                          onClick={(event) => {
                            event.preventDefault();
                            event.stopPropagation();
                            pin(name);
                          }}
                        >
                          <Star
                            className={cn(
                              "size-3.5",
                              isPinned && "fill-current",
                            )}
                          />
                        </button>
                      </DropdownMenuItem>
                    );
                  })}
                </DropdownMenuGroup>
              );
            })
          )}
        </div>
        {isPlatformAdmin && (
          <>
            <DropdownMenuSeparator />
            <DropdownMenuItem
              onSelect={() => navigate({ to: ADMIN_WORKSPACES_PATH })}
            >
              {platformAdmin.manageWorkspaces}
            </DropdownMenuItem>
          </>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  );
};

export default SidebarWorkspaceSelector;
