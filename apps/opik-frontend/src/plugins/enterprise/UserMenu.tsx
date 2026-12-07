import React, { useEffect, useState } from "react";

import { Tag } from "@/ui/tag";
import { Principal, fetchCurrentPrincipal } from "./api";
import { Locale, useMessages } from "./i18n";

type UserMenuProps = {
  locale?: Locale;
};

/**
 * Opik's top-bar `UserMenu` slot (prototype `userMenuBtn()`): the avatar opens a card with who is signed in and
 * their platform role. Sign-out and the rest of the menu belong to US-AUTH-01.
 */
const UserMenu: React.FC<UserMenuProps> = ({ locale }) => {
  const { userMenu } = useMessages(locale);
  const [principal, setPrincipal] = useState<Principal | null>(null);
  const [open, setOpen] = useState(false);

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
    <div className="relative">
      <button
        type="button"
        aria-label={principal.name}
        aria-expanded={open}
        onClick={() => setOpen((value) => !value)}
        className="flex size-8 items-center justify-center rounded-full bg-primary-100 text-primary-hover"
      >
        {principal.name.charAt(0).toUpperCase()}
      </button>
      {open && (
        <div className="absolute right-0 top-10 z-50 w-64 rounded-md border bg-background p-3 shadow-md">
          <div className="comet-body-s-accented">{principal.name}</div>
          <div className="comet-body-xs text-muted-slate">{details}</div>
          <Tag className="mt-2" variant={isPlatformAdmin ? "primary" : "gray"}>
            {isPlatformAdmin ? userMenu.platformAdmin : userMenu.member}
          </Tag>
        </div>
      )}
    </div>
  );
};

export default UserMenu;
