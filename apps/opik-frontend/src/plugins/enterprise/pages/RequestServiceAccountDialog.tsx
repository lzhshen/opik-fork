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
import {
  AddedServiceAccount,
  ApplyServiceAccountRefusal,
  applyServiceAccount,
} from "../api";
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
  /** A platform admin creates it in effect, with no approval (prototype `doNewSa`). */
  creates?: boolean;
  /** Told of a service account created in effect, with its first key. */
  onCreated?: (created: AddedServiceAccount) => void;
};

/**
 * The workspace manager's "Request service account" dialog (prototype modal `newSa`, action `doNewSa`): a name, the
 * current workspace (not changeable), Read or Write, and what the application uses it for. For a platform admin it
 * is "Create service account", in effect at once.
 */
const RequestServiceAccountDialog: React.FC<
  RequestServiceAccountDialogProps
> = ({
  open,
  onOpenChange,
  workspaceName,
  listQueryKey,
  creates = false,
  onCreated,
}) => {
  const { locale } = useLocale();
  const { serviceAccounts: messages } = useMessages();
  const [name, setName] = useState("");
  const [role, setRole] = useState<ServiceAccountRole>("Read");
  const [purpose, setPurpose] = useState("");
  const [refusal, setRefusal] = useState<ApplyServiceAccountRefusal | null>(
    null,
  );
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const close = () => {
    setName("");
    setRole("Read");
    setPurpose("");
    setRefusal(null);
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
        setRefusal(outcome.refused);
        return;
      }
      close();
      if (outcome.applied.initialKey) {
        onCreated?.(outcome.applied);
      } else {
        toast({ description: messages.submittedToast });
      }
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => setRefusal("failed"),
  });

  const refusalNotice: Record<ApplyServiceAccountRefusal, string> = {
    "name-required": messages.nameRequired,
    "purpose-required": messages.purposeRequired,
    "name-taken": messages.nameTaken,
    "role-not-allowed": messages.roleNotAllowed,
    failed: messages.failed,
  };

  /** Rules.md §4, checked before asking the management service, which checks them again. */
  const submit = () => {
    if (name.trim() === "") {
      setRefusal("name-required");
      return;
    }
    if (purpose.trim() === "") {
      setRefusal("purpose-required");
      return;
    }
    setRefusal(null);
    application.mutate();
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => (next ? onOpenChange(true) : close())}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>
            {creates ? messages.create : messages.dialogTitle}
          </DialogTitle>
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
        {!creates && (
          <div className="comet-body-s rounded-md bg-[var(--tag-yellow-bg)] px-4 py-3 text-[var(--tag-yellow-text)]">
            {messages.reviewNotice}
          </div>
        )}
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
            onClick={submit}
            disabled={application.isPending}
          >
            {creates ? messages.createSubmit : messages.submit}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default RequestServiceAccountDialog;
