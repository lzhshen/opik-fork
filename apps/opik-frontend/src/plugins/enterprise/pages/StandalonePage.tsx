import React from "react";

import UserMenu from "../UserMenu";

type StandalonePageProps = {
  /** Shown after "Opik" in the top bar, e.g. the admin console. */
  section?: string;
  children: React.ReactNode;
};

/**
 * A page outside any workspace (prototype `vSimple()`): "Opik" and the avatar menu on top, no Opik layout, so opening
 * it asks nothing of Opik's backend (ADR-0003).
 */
const StandalonePage: React.FC<StandalonePageProps> = ({
  section,
  children,
}) => (
  <div className="flex h-screen flex-col">
    <header className="flex items-center justify-between border-b px-6 py-3">
      <div className="flex items-center gap-2">
        <span className="comet-title-s text-foreground-secondary">Opik</span>
        {section && (
          <span className="comet-body-s text-muted-slate">{section}</span>
        )}
      </div>
      <UserMenu />
    </header>
    <main className="flex grow flex-col">{children}</main>
  </div>
);

export default StandalonePage;
