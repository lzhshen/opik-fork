import React, { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/ui/dialog";
import { useToast } from "@/ui/use-toast";
import { ServiceAccount, deleteServiceAccount } from "../api";
import { useMessages } from "../i18n";

type DeleteServiceAccountButtonProps = {
  serviceAccount: ServiceAccount;
  /** The service account list to refresh once it is deleted. */
  listQueryKey: readonly unknown[];
  /** Deleting from the admin console, where every workspace's service accounts are listed. */
  anyWorkspace?: boolean;
};

/**
 * "Delete" on a service account in effect (prototype `saTable()`, modal `delSa`, action `doDelSa`, US-SA-05): says
 * its keys stop working at once, then deletes it.
 */
const DeleteServiceAccountButton: React.FC<DeleteServiceAccountButtonProps> = ({
  serviceAccount,
  listQueryKey,
  anyWorkspace = false,
}) => {
  const { serviceAccounts: messages } = useMessages();
  const [open, setOpen] = useState(false);
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const deleting = useMutation({
    mutationFn: () => deleteServiceAccount(serviceAccount, anyWorkspace),
    onSuccess: async (deleted) => {
      setOpen(false);
      toast({
        description: deleted ? messages.deletedToast : messages.failed,
      });
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => {
      setOpen(false);
      toast({ description: messages.failed });
    },
  });

  const [before, after] = messages.deleteBody
    .replace("{count}", String(serviceAccount.keyCount))
    .split("{name}");

  return (
    <>
      <Button
        type="button"
        variant="ghost"
        size="sm"
        onClick={() => setOpen(true)}
      >
        {messages.delete}
      </Button>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{messages.deleteTitle}</DialogTitle>
          </DialogHeader>
          <DialogDescription>
            {before}
            <b>{serviceAccount.name}</b>
            {after}
          </DialogDescription>
          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              onClick={() => setOpen(false)}
            >
              {messages.cancel}
            </Button>
            <Button
              type="button"
              variant="destructive"
              disabled={deleting.isPending}
              onClick={() => deleting.mutate()}
            >
              {messages.deleteConfirm}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
};

export default DeleteServiceAccountButton;
