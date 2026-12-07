import React from "react";

import { Button } from "@/ui/button";
import { useMessages } from "../i18n";

/**
 * "Keys" on a service account in effect (prototype `saTable()`): approval makes it appear for the requester
 * (US-SA-02 AC-3). Creating and managing keys arrives with US-SA-03, which gives it its dialog; until then it is
 * shown but cannot be used.
 */
const ManageKeysButton: React.FC = () => {
  const { serviceAccounts } = useMessages();
  return (
    <Button type="button" variant="outline" size="sm" disabled>
      {serviceAccounts.manageKeys}
    </Button>
  );
};

export default ManageKeysButton;
