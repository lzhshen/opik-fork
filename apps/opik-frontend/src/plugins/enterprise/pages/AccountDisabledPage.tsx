import React from "react";

import { useMessages } from "../i18n";
import StandalonePage from "./StandalonePage";

/**
 * "Your account is deactivated" (prototype `blocked` view, US-USR-03): where a deactivated person lands on signing in
 * or on their next request. Shown without a session and outside any workspace, so nothing is asked of Opik.
 */
const AccountDisabledPage: React.FC = () => {
  const { accountDisabled } = useMessages();

  return (
    <StandalonePage>
      <div className="flex grow items-center justify-center">
        <div className="max-w-md text-center">
          <h1 className="comet-title-l mb-2">{accountDisabled.title}</h1>
          <p className="comet-body-s text-muted-slate">
            {accountDisabled.hint}
          </p>
        </div>
      </div>
    </StandalonePage>
  );
};

export default AccountDisabledPage;
