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
import { RoleSummary, deleteCustomRole } from "../api";
import { useMessages } from "../i18n";
import { ASSIGNABLE_ROLES_QUERY_KEY } from "./RoleOptions";

type DeleteCustomRoleDialogProps = {
  /** The custom role about to be deleted; null keeps the dialog closed. */
  role: RoleSummary | null;
  onClose: () => void;
  /** The roles list to refresh once it is deleted. */
  listQueryKey: readonly unknown[];
};

/**
 * Confirms deleting a custom role nobody holds (prototype modal `delRole`, action `doDelRole`). If someone was given
 * it meanwhile the service refuses, and the page says so as it does before opening this dialog (`askDelRole`).
 */
const DeleteCustomRoleDialog: React.FC<DeleteCustomRoleDialogProps> = ({
  role,
  onClose,
  listQueryKey,
}) => {
  const { customRoles: text } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const deleting = useMutation({
    mutationFn: (roleId: string) => deleteCustomRole(roleId),
    onSuccess: async (outcome) => {
      onClose();
      if ("inUse" in outcome) {
        toast({
          description: text.deleteInUse.replace("{n}", String(outcome.inUse)),
        });
        await queryClient.invalidateQueries({ queryKey: listQueryKey });
        return;
      }
      if ("failed" in outcome) {
        toast({ description: text.deleteFailed });
        return;
      }
      toast({ description: text.deleted });
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: listQueryKey }),
        queryClient.invalidateQueries({
          queryKey: ASSIGNABLE_ROLES_QUERY_KEY,
        }),
      ]);
    },
    onError: () => {
      onClose();
      toast({ description: text.deleteFailed });
    },
  });

  return (
    <Dialog open={role !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{text.deleteTitle}</DialogTitle>
        </DialogHeader>
        <DialogDescription>
          {text.deleteConfirm.replace("{name}", role?.name ?? "")}
        </DialogDescription>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {text.cancel}
          </Button>
          <Button
            type="button"
            variant="destructive"
            disabled={deleting.isPending}
            onClick={() => role && deleting.mutate(role.id)}
          >
            {text.delete}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default DeleteCustomRoleDialog;
