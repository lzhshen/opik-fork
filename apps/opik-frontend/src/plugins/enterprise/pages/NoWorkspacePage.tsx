import React from "react";

import { useMessages } from "../i18n";
import { usePrincipal } from "../principal";
import StandalonePage from "./StandalonePage";

/** "You don't have a workspace yet" (prototype `vNoWs()`, rule 3): who to ask, and who is signed in. */
const NoWorkspacePage: React.FC = () => {
  const { noWorkspace } = useMessages();
  const principal = usePrincipal();

  return (
    <StandalonePage>
      <div className="flex grow items-center justify-center">
        <div className="max-w-md text-center">
          <h1 className="comet-title-l mb-2">{noWorkspace.title}</h1>
          <p className="comet-body-s text-muted-slate">{noWorkspace.hint}</p>
          {principal && (
            <p className="comet-body-s mt-6 text-muted-slate">
              {noWorkspace.signedInAs}{" "}
              <b>{`${principal.name}（${principal.account}）`}</b>
            </p>
          )}
        </div>
      </div>
    </StandalonePage>
  );
};

export default NoWorkspacePage;
