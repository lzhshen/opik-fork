import React, { useEffect, useState } from "react";
import { ArrowLeftRight } from "lucide-react";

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
import { Principal, fetchCurrentPrincipal } from "./api";
import { Locale, useLocale, useMessages } from "./i18n";

type UserMenuProps = {
  locale?: Locale;
};

/**
 * Avatar menu in Opik's top-bar `UserMenu` slot (CAP-OPIK-FE, prototype `userMenuBtn()`):
 * shows the signed-in person and their platform role (EN-02), the personal language switch (rule 8),
 * and the deployed version. Sign-out arrives with US-AUTH-01.
 */
const UserMenu: React.FC<UserMenuProps> = ({ locale }) => {
  const { language, userMenu } = useMessages(locale);
  const { toggleLocale } = useLocale();
  const [principal, setPrincipal] = useState<Principal | null>(null);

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
  const details = [principal.account, principal.department]
    .filter(Boolean)
    .join(" · ");

  return (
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
          <Tag className="mt-2" variant={isPlatformAdmin ? "primary" : "gray"}>
            {isPlatformAdmin ? userMenu.platformAdmin : userMenu.member}
          </Tag>
        </div>
        <DropdownMenuSeparator />
        <DropdownMenuItem className="cursor-pointer" onSelect={toggleLocale}>
          <span className="grow">{userMenu.language}</span>
          <span className="flex items-center gap-1 text-light-slate">
            {language.current}
            <ArrowLeftRight className="size-3" />
          </span>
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
  );
};

export default UserMenu;
