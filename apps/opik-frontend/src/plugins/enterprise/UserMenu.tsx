import React from "react";
import { ArrowLeftRight, User } from "lucide-react";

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
import { useLocale, useMessages } from "./i18n";

/**
 * Avatar menu in Opik's "UserMenu" slot (CAP-OPIK-FE). The signed-in person and "Log out" arrive with
 * US-AUTH-01; until then the menu carries the language switch (rule 8) and the deployed version.
 */
const UserMenu: React.FC = () => {
  const { language, userMenu } = useMessages();
  const { toggleLocale } = useLocale();

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          variant="outline"
          size="icon-sm"
          className="rounded-full"
          aria-label={userMenu.open}
        >
          <User className="size-4" />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent className="w-64" align="end">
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
