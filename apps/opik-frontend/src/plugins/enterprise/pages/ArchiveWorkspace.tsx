import React, { useState } from "react";
import { useMutation } from "@tanstack/react-query";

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
import { ArchiveRefusal, archiveWorkspace, restoreWorkspace } from "../api";
import { useMessages } from "../i18n";

type ArchiveWorkspaceDialogProps = {
  /** The workspace to archive; the dialog is closed while null. */
  workspace: string | null;
  onClose: () => void;
  /** Called once it is archived, to refresh what the page shows. */
  onArchived: () => Promise<unknown> | void;
};

/**
 * The admin console's "Archive workspace" dialog (prototype modal `archiveWs`, action `doArchiveWs`, US-WS-04): says
 * what archiving does before doing it. Members can no longer enter, its keys stop working, its data is kept.
 */
export const ArchiveWorkspaceDialog: React.FC<ArchiveWorkspaceDialogProps> = ({
  workspace,
  onClose,
  onArchived,
}) => {
  const { archiveWorkspace: messages } = useMessages();
  const { toast } = useToast();
  const [refusal, setRefusal] = useState<ArchiveRefusal | null>(null);
  const [before, after] = messages.warning.split("{name}");

  const close = () => {
    setRefusal(null);
    onClose();
  };

  const archiving = useMutation({
    mutationFn: (name: string) => archiveWorkspace(name),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        setRefusal(outcome.refused);
        return;
      }
      toast({ description: messages.archivedToast });
      close();
      await onArchived();
    },
    onError: () => setRefusal("failed"),
  });

  const refusalNotice: Record<ArchiveRefusal, string> = {
    "last-active-workspace": messages.lastActiveWorkspace,
    failed: messages.archiveFailed,
  };

  return (
    <Dialog open={workspace !== null} onOpenChange={(next) => !next && close()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{messages.title}</DialogTitle>
          <DialogDescription className="rounded bg-warning-box-bg px-3 py-2 text-warning-box-text">
            {before}
            <b>{workspace}</b>
            {after}
          </DialogDescription>
        </DialogHeader>
        <p className="comet-body-s text-muted-slate">{messages.keptNote}</p>
        {refusal && (
          <p role="alert" className="comet-body-s text-destructive">
            {refusalNotice[refusal]}
          </p>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={close}>
            {messages.cancel}
          </Button>
          <Button
            type="button"
            disabled={archiving.isPending}
            onClick={() => workspace && archiving.mutate(workspace)}
          >
            {messages.confirm}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

/** Restores an archived workspace at once (prototype action `restoreWs`, US-WS-04): no confirmation needed. */
export const RestoreWorkspaceButton: React.FC<{
  workspace: string;
  label: string;
  variant?: "default" | "outline";
  onRestored: () => Promise<unknown> | void;
}> = ({ workspace, label, variant = "outline", onRestored }) => {
  const { archiveWorkspace: messages } = useMessages();
  const { toast } = useToast();
  const restoring = useMutation({
    mutationFn: () => restoreWorkspace(workspace),
    onSuccess: async (restored) => {
      if (restored === null) {
        toast({ variant: "destructive", description: messages.restoreFailed });
        return;
      }
      toast({ description: messages.restoredToast });
      await onRestored();
    },
    onError: () =>
      toast({ variant: "destructive", description: messages.restoreFailed }),
  });
  return (
    <Button
      variant={variant}
      size="sm"
      disabled={restoring.isPending}
      onClick={() => restoring.mutate()}
    >
      {label}
    </Button>
  );
};
