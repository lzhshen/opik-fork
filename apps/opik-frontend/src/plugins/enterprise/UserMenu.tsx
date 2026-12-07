import React, { useEffect, useState } from "react";
import { useRouter } from "@tanstack/react-router";
import { ArrowLeftRight, LogOut } from "lucide-react";

import { APP_VERSION } from "@/constants/app";
import { Button } from "@/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/ui/dropdown-menu";
import { Tag } from "@/ui/tag";
import { Principal, fetchCurrentPrincipal, signOut } from "./api";
import { Locale, useLocale, useMessages } from "./i18n";
import { ADMIN_OVERVIEW_PATH } from "./landing";
import PlatformAdminEntry from "./PlatformAdminEntry";

type UserMenuProps = {
  locale?: Locale;
  /** Where to go once signed out: the login page, loaded afresh so nothing of the session stays in memory. */
  onSignedOut?: () => void;
};

const goToLoginPage = () => window.location.assign("/login");

/**
 * Avatar menu in Opik's top-bar `UserMenu` slot (CAP-OPIK-FE, prototype `userMenuBtn()`):
 * shows the signed-in person and their platform role (EN-02), the personal language switch (rule 8),
 * the deployed version, and signing out (US-AUTH-01). Beside it, a platform admin's ways across between the admin
 * console and the workspaces (US-WS-05).
 */
const UserMenu: React.FC<UserMenuProps> = ({
  locale,
  onSignedOut = goToLoginPage,
}) => {
  const { language, platformAdmin, userMenu } = useMessages(locale);
  const { toggleLocale } = useLocale();
  const [principal, setPrincipal] = useState<Principal | null>(null);
  // Outside a router (the menu on its own) there is nowhere to go, so the platform admin's ways across are left out.
  const router = useRouter({ warn: false });

  useEffect(() => {
    let active = true;
    fetchCurrentPrincipal()
      .then((current) => active && setPrincipal(current))
      .catch(() => active && setPrincipal(null));
    return () => {
      active = false;
    };
  }, []);

  if (!principal) return null;

  const isPlatformAdmin = principal.platformRole === "PLATFORM_ADMIN";
  const signOutAndLeave = () => {
    signOut()
      .catch(() => undefined)
      .finally(onSignedOut);
  };

  const details = [principal.account, principal.department]
    .filter(Boolean)
    .join(" · ");

  return (
    <div className="flex items-center gap-2">
      {isPlatformAdmin && router && <PlatformAdminEntry />}
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button
            variant="outline"
            size="icon-sm"
            className="rounded-full bg-primary-100 text-primary-hover"
            aria-label={userMenu.open}
          >
            {principal.name.charAt(0).toUpperCase()}
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent className="w-64" align="end">
          <div className="px-2 py-1.5">
            <div className="comet-body-s-accented">{principal.name}</div>
            {details && (
              <div className="comet-body-xs text-muted-slate">{details}</div>
            )}
            <Tag
              className="mt-2"
              variant={isPlatformAdmin ? "primary" : "gray"}
            >
              {isPlatformAdmin ? userMenu.platformAdmin : userMenu.member}
            </Tag>
          </div>
          <DropdownMenuSeparator />
          {isPlatformAdmin && router && (
            <DropdownMenuItem
              className="cursor-pointer"
              onSelect={() => router.navigate({ to: ADMIN_OVERVIEW_PATH })}
            >
              {platformAdmin.adminConsole}
            </DropdownMenuItem>
          )}
          <DropdownMenuItem className="cursor-pointer" onSelect={toggleLocale}>
            <span className="grow">{userMenu.language}</span>
            <span className="flex items-center gap-1 text-light-slate">
              {language.current}
              <ArrowLeftRight className="size-3" />
            </span>
          </DropdownMenuItem>
          <DropdownMenuSeparator />
          <DropdownMenuItem
            className="cursor-pointer"
            onSelect={signOutAndLeave}
          >
            <LogOut className="mr-2 size-4" />
            <span>{userMenu.signOut}</span>
          </DropdownMenuItem>
          {APP_VERSION && (
            <>
              <DropdownMenuSeparator />
              <DropdownMenuLabel className="comet-body-xs text-light-slate">
                {userMenu.product} {APP_VERSION}
              </DropdownMenuLabel>
            </>
          )}
        </DropdownMenuContent>
      </DropdownMenu>
    </div>
  );
};

export default UserMenu;
