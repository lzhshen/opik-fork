import React from "react";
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
import { WorkspaceMember, removeMember } from "../api";
import { useMessages } from "../i18n";

type RemoveMemberDialogProps = {
  workspaceName: string;
  /** Who is about to be removed; null keeps the dialog closed. */
  member: WorkspaceMember | null;
  onClose: () => void;
  /** The member list to refresh once they are removed. */
  membersQueryKey: readonly unknown[];
};

/**
 * Confirms taking a member out of the workspace (prototype modal `remove`, action `doRemove`): they lose access at
 * once and what they created is kept.
 */
const RemoveMemberDialog: React.FC<RemoveMemberDialogProps> = ({
  workspaceName,
  member,
  onClose,
  membersQueryKey,
}) => {
  const { memberChanges: text } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const name = member ? (member.name ?? member.account) : "";

  const removing = useMutation({
    mutationFn: (account: string) => removeMember(workspaceName, account),
    onSuccess: async (outcome) => {
      onClose();
      if ("refused" in outcome) {
        toast({
          description:
            outcome.refused === "last-manager"
              ? text.lastManager
              : text.changeFailed,
        });
        return;
      }
      toast({ description: text.removedToast.replace("{name}", name) });
      await queryClient.invalidateQueries({ queryKey: membersQueryKey });
    },
    onError: () => {
      onClose();
      toast({ description: text.changeFailed });
    },
  });

  return (
    <Dialog open={member !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{text.removeTitle}</DialogTitle>
        </DialogHeader>
        <DialogDescription>
          {text.removeBody
            .replace("{name}", name)
            .replace("{account}", member?.account ?? "")
            .replace("{workspace}", workspaceName)}
        </DialogDescription>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {text.cancel}
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={removing.isPending}
            onClick={() => member && removing.mutate(member.account)}
          >
            {text.removeConfirm}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default RemoveMemberDialog;
