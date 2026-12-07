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
import { useToast } from "@/ui/use-toast";
import { ReviewDecision, ServiceAccount, reviewServiceAccount } from "../api";
import { formatRoleLabel, useLocale, useMessages } from "../i18n";

type ReviewServiceAccountDialogProps = {
  /** The request being reviewed; the dialog is closed while null. */
  serviceAccount: ServiceAccount | null;
  onClose: () => void;
  /** The list to refresh once the request is reviewed or found gone. */
  listQueryKey: readonly unknown[];
};

/**
 * The admin console's review of a service account request (prototype modal `review`, actions `doApprove`,
 * `doReject`, US-SA-02): what is needed to judge it, an optional comment, and approve or reject. A request withdrawn
 * meanwhile is reported as gone and the list refreshed.
 */
const ReviewServiceAccountDialog: React.FC<ReviewServiceAccountDialogProps> = ({
  serviceAccount,
  onClose,
  listQueryKey,
}) => {
  const { locale } = useLocale();
  const { adminServiceAccounts: messages, serviceAccounts } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [comment, setComment] = useState("");

  const close = () => {
    setComment("");
    onClose();
  };

  const review = useMutation({
    mutationFn: (decision: ReviewDecision) =>
      reviewServiceAccount(serviceAccount!.id, decision, comment),
    onSuccess: async (outcome, decision) => {
      if (outcome === "failed") {
        toast({ description: serviceAccounts.failed });
        return;
      }
      toast({
        description:
          outcome === "gone"
            ? messages.goneToast
            : decision === "approve"
              ? messages.approvedToast.replace("{name}", serviceAccount!.name)
              : messages.rejectedToast,
      });
      close();
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => toast({ description: serviceAccounts.failed }),
  });

  const details: [string, React.ReactNode][] = serviceAccount
    ? [
        [messages.serviceAccount, <b key="name">{serviceAccount.name}</b>],
        [messages.workspace, serviceAccount.workspaceName],
        [
          messages.requestedBy,
          `${serviceAccount.requestedByName}（${serviceAccount.requestedByAccount}）`,
        ],
        [messages.role, formatRoleLabel(serviceAccount.roleName, locale)],
        [messages.purpose, serviceAccount.purpose || "—"],
      ]
    : [];

  return (
    <Dialog
      open={serviceAccount !== null}
      onOpenChange={(open) => !open && close()}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{messages.dialogTitle}</DialogTitle>
        </DialogHeader>
        <table className="comet-body-s w-full rounded-md border">
          <tbody>
            {details.map(([label, value]) => (
              <tr key={label} className="border-b last:border-0">
                <th
                  scope="row"
                  className="w-32 px-4 py-2 text-left font-normal text-muted-slate"
                >
                  {label}
                </th>
                <td className="px-4 py-2">{value}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <p className="comet-body-xs text-muted-slate">{messages.reviewHint}</p>
        <label className="comet-body-s flex flex-col gap-1">
          {messages.comment}
          <Input
            value={comment}
            onChange={(event) => setComment(event.target.value)}
          />
        </label>
        <DialogFooter>
          <Button
            type="button"
            variant="ghost"
            disabled={review.isPending}
            onClick={() => review.mutate("reject")}
          >
            {messages.reject}
          </Button>
          <Button
            type="button"
            disabled={review.isPending}
            onClick={() => review.mutate("approve")}
          >
            {messages.approve}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default ReviewServiceAccountDialog;
