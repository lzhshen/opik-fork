import React, { useState } from "react";
import dayjs from "dayjs";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import { Button } from "@/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/ui/dialog";
import { useToast } from "@/ui/use-toast";
import { fetchApiKeys, issueApiKey, revokeApiKey } from "../api";
import { useMessages } from "../i18n";

/** The service account whose keys are managed. */
export type KeyHolder = { id: string; name: string; workspaceName: string };

type ManageKeysDialogProps = {
  /** Whose keys; the dialog is closed when null. */
  serviceAccount: KeyHolder | null;
  /** A key just issued elsewhere (a platform admin's new service account), shown in full until closed. */
  initialSecret?: string | null;
  onClose: () => void;
  /** The service account list to refresh, since it shows how many keys each has. */
  listQueryKey: readonly unknown[];
};

const keysQueryKey = (holder: KeyHolder) => [
  "enterprise",
  "api-keys",
  holder.workspaceName,
  holder.id,
];

/**
 * A service account's keys (prototype modal `keys`): each by its prefix and creation time; a key just added is shown
 * in full, once, with the configuration to use it, and disappears when the dialog closes or a key is deleted.
 */
const ManageKeysDialog: React.FC<ManageKeysDialogProps> = ({
  serviceAccount,
  initialSecret = null,
  onClose,
  listQueryKey,
}) => (
  <Dialog
    open={serviceAccount !== null}
    onOpenChange={(next) => !next && onClose()}
  >
    {serviceAccount && (
      <KeysContent
        // A new holder, or a new initial key, starts afresh.
        key={`${serviceAccount.id}:${initialSecret ?? ""}`}
        holder={serviceAccount}
        initialSecret={initialSecret}
        onClose={onClose}
        listQueryKey={listQueryKey}
      />
    )}
  </Dialog>
);

const KeysContent: React.FC<{
  holder: KeyHolder;
  initialSecret: string | null;
  onClose: () => void;
  listQueryKey: readonly unknown[];
}> = ({ holder, initialSecret, onClose, listQueryKey }) => {
  const { apiKeys: messages } = useMessages();
  const [fresh, setFresh] = useState<string | null>(initialSecret);
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const { data: keys, isPending } = useQuery({
    queryKey: keysQueryKey(holder),
    queryFn: () => fetchApiKeys(holder.workspaceName, holder.id),
  });

  const refresh = () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: keysQueryKey(holder) }),
      queryClient.invalidateQueries({ queryKey: listQueryKey }),
    ]);

  const issuing = useMutation({
    mutationFn: () => issueApiKey(holder.workspaceName, holder.id),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        toast({
          description:
            outcome.refused === "not-active"
              ? messages.notActive
              : messages.failed,
        });
        return;
      }
      setFresh(outcome.issued.secret);
      await refresh();
    },
    onError: () => toast({ description: messages.failed }),
  });

  const revoking = useMutation({
    mutationFn: (keyId: string) =>
      revokeApiKey(holder.workspaceName, holder.id, keyId),
    onSuccess: async (revoked) => {
      if (!revoked) {
        toast({ description: messages.failed });
        return;
      }
      setFresh(null);
      toast({ description: messages.deletedToast });
      await refresh();
    },
    onError: () => toast({ description: messages.failed }),
  });

  const copy = async (secret: string) => {
    try {
      await navigator.clipboard.writeText(secret);
      toast({ description: messages.copiedToast });
    } catch {
      toast({ description: messages.copyFailed });
    }
  };

  return (
    <DialogContent className="max-w-xl">
      <DialogHeader>
        <DialogTitle>
          {messages.title.replace("{name}", holder.name)}
        </DialogTitle>
      </DialogHeader>
      {fresh && (
        <div className="comet-body-s flex flex-col gap-2 rounded-md bg-[var(--tag-yellow-bg)] px-4 py-3 text-[var(--tag-yellow-text)]">
          <p className="font-medium">{messages.oneTimeNotice}</p>
          <div className="flex items-center gap-2">
            <code className="grow break-all rounded border bg-background px-2 py-1 font-mono text-foreground">
              {fresh}
            </code>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => copy(fresh)}
            >
              {messages.copy}
            </Button>
          </div>
          <pre className="overflow-x-auto rounded border bg-background px-2 py-1 font-mono text-foreground">
            {[
              `export OPIK_URL_OVERRIDE=${window.location.origin}/api`,
              `export OPIK_API_KEY=<${messages.thisKey}>`,
              `export OPIK_WORKSPACE=${holder.workspaceName}`,
            ].join("\n")}
          </pre>
        </div>
      )}
      <table className="comet-body-s w-full rounded-md border bg-background">
        <thead>
          <tr className="border-b text-left text-muted-slate">
            <th className="px-4 py-2 font-medium">{messages.columnKey}</th>
            <th className="px-4 py-2 font-medium">{messages.columnCreated}</th>
            <th className="px-4 py-2" />
          </tr>
        </thead>
        <tbody>
          {(keys ?? []).map((held) => (
            <tr key={held.id} className="border-b last:border-0">
              <td className="px-4 py-2 font-mono">{`${held.prefix}••••••••`}</td>
              <td className="whitespace-nowrap px-4 py-2 text-muted-slate">
                {dayjs(held.createdAt).format("YYYY-MM-DD HH:mm")}
              </td>
              <td className="px-4 py-2 text-right">
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  disabled={revoking.isPending}
                  onClick={() => revoking.mutate(held.id)}
                >
                  {messages.delete}
                </Button>
              </td>
            </tr>
          ))}
          {!isPending && (keys ?? []).length === 0 && (
            <tr>
              <td
                colSpan={3}
                className="px-4 py-6 text-center text-muted-slate"
              >
                {messages.empty}
              </td>
            </tr>
          )}
        </tbody>
      </table>
      <DialogFooter>
        <Button
          type="button"
          variant="outline"
          disabled={issuing.isPending}
          onClick={() => issuing.mutate()}
        >
          {messages.add}
        </Button>
        <Button type="button" onClick={onClose}>
          {messages.done}
        </Button>
      </DialogFooter>
    </DialogContent>
  );
};

export default ManageKeysDialog;
