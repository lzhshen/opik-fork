import React, { useState } from "react";

import { Button } from "@/ui/button";
import { useMessages } from "../i18n";
import ManageKeysDialog, { KeyHolder } from "./ManageKeysDialog";

type ManageKeysButtonProps = {
  serviceAccount: KeyHolder;
  /** The service account list to refresh once keys are added or deleted. */
  listQueryKey: readonly unknown[];
};

/** "Keys" on a service account in effect (prototype `saTable()`): opens its key management (US-SA-03). */
const ManageKeysButton: React.FC<ManageKeysButtonProps> = ({
  serviceAccount,
  listQueryKey,
}) => {
  const { serviceAccounts } = useMessages();
  const [open, setOpen] = useState(false);
  return (
    <>
      <Button
        type="button"
        variant="outline"
        size="sm"
        onClick={() => setOpen(true)}
      >
        {serviceAccounts.manageKeys}
      </Button>
      <ManageKeysDialog
        serviceAccount={open ? serviceAccount : null}
        onClose={() => setOpen(false)}
        listQueryKey={listQueryKey}
      />
    </>
  );
};

export default ManageKeysButton;
