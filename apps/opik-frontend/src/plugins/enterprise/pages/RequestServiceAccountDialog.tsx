import React, { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/ui/dialog";
import { Input } from "@/ui/input";
import { Label } from "@/ui/label";
import { useToast } from "@/ui/use-toast";
import { applyServiceAccount } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";

/** The two roles a service account may hold, as the prototype lists them (rules.md §4); Read is the default. */
const ROLES = ["Write", "Read"] as const;
type ServiceAccountRole = (typeof ROLES)[number];

type RequestServiceAccountDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  workspaceName: string;
  /** The list to refresh once the request is submitted. */
  listQueryKey: readonly unknown[];
};

/**
 * The workspace manager's "Request service account" dialog (prototype modal `newSa`, action `doNewSa`): a name, the
 * current workspace (not changeable), Read or Write, and what the application uses it for.
 */
const RequestServiceAccountDialog: React.FC<
  RequestServiceAccountDialogProps
> = ({ open, onOpenChange, workspaceName, listQueryKey }) => {
  const { locale } = useLocale();
  const { serviceAccounts: messages } = useMessages();
  const [name, setName] = useState("");
  const [role, setRole] = useState<ServiceAccountRole>("Read");
  const [purpose, setPurpose] = useState("");
  const [failed, setFailed] = useState(false);
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const close = () => {
    setName("");
    setRole("Read");
    setPurpose("");
    setFailed(false);
    onOpenChange(false);
  };

  const application = useMutation({
    mutationFn: () =>
      applyServiceAccount(workspaceName, {
        name: name.trim(),
        role,
        purpose: purpose.trim(),
      }),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        setFailed(true);
        return;
      }
      toast({ description: messages.submittedToast });
      close();
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => setFailed(true),
  });

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => (next ? onOpenChange(true) : close())}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{messages.dialogTitle}</DialogTitle>
        </DialogHeader>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="service-account-name">{messages.name}</Label>
          <Input
            id="service-account-name"
            value={name}
            placeholder={messages.namePlaceholder}
            onChange={(event) => setName(event.target.value)}
          />
        </div>
        <div className="flex gap-3">
          <div className="flex grow flex-col gap-1.5">
            <Label htmlFor="service-account-workspace">
              {messages.workspace}
            </Label>
            <Input
              id="service-account-workspace"
              value={workspaceName}
              disabled
              readOnly
            />
          </div>
          <div className="flex grow flex-col gap-1.5">
            <Label htmlFor="service-account-role">{messages.role}</Label>
            <select
              id="service-account-role"
              className="comet-body-s h-10 rounded-md border border-input bg-background px-3"
              value={role}
              onChange={(event) =>
                setRole(event.target.value as ServiceAccountRole)
              }
            >
              {ROLES.map((option) => (
                <option key={option} value={option}>
                  {formatRoleLabel(option, locale)}
                </option>
              ))}
            </select>
          </div>
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="service-account-purpose">{messages.purpose}</Label>
          <Input
            id="service-account-purpose"
            value={purpose}
            placeholder={messages.purposePlaceholder}
            onChange={(event) => setPurpose(event.target.value)}
          />
          <p className="comet-body-xs text-muted-slate">{messages.roleHelp}</p>
        </div>
        <div className="comet-body-s rounded-md bg-[var(--tag-yellow-bg)] px-4 py-3 text-[var(--tag-yellow-text)]">
          {messages.reviewNotice}
        </div>
        {failed && (
          <p role="alert" className="comet-body-s text-destructive">
            {messages.failed}
          </p>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={close}>
            {messages.cancel}
          </Button>
          <Button
            type="button"
            onClick={() => application.mutate()}
            disabled={application.isPending}
          >
            {messages.submit}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default RequestServiceAccountDialog;
