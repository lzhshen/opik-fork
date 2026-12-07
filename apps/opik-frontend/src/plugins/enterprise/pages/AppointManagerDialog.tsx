import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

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
import {
  AssignManagerRefusal,
  Employee,
  assignManager,
  fetchWorkspaceMembers,
} from "../api";
import { formatRoleLabel, useMessages } from "../i18n";
import EmployeeSearch from "./EmployeeSearch";

const MANAGE = "manage";

type AppointManagerDialogProps = {
  /** The workspace to appoint a manager of; the dialog is closed while null. */
  workspace: string | null;
  onClose: () => void;
  /** The list to refresh once a manager is appointed. */
  listQueryKey: readonly unknown[];
};

/**
 * The admin console's "Appoint manager" dialog (prototype modal `setMgr`, actions `pickMgr`, `clearMgr`, `doSetMgr`,
 * US-WS-02): pick an employee, platform admins and the workspace's current managers left out. Someone who is not a
 * member yet joins as Manage; a member holding another role is changed to Manage.
 */
const AppointManagerDialog: React.FC<AppointManagerDialogProps> = ({
  workspace,
  onClose,
  listQueryKey,
}) => {
  const { workspaces } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [picked, setPicked] = useState<Employee | null>(null);
  const [refusal, setRefusal] = useState<AssignManagerRefusal | null>(null);
  const { data: members } = useQuery({
    queryKey: ["enterprise", "workspace-members", workspace],
    queryFn: () => fetchWorkspaceMembers(workspace!),
    enabled: workspace !== null,
  });
  const memberOf = (account: string) =>
    members?.find((member) => member.account === account);

  const refusalNotice: Record<AssignManagerRefusal, string> = {
    "not-admissible": workspaces.managerNotAdmissible,
    "already-manager": workspaces.alreadyManager,
    "workspace-archived": workspaces.workspaceArchived,
    "directory-unavailable": workspaces.directoryUnavailable,
    failed: workspaces.appointFailed,
  };

  const close = () => {
    setPicked(null);
    setRefusal(null);
    onClose();
  };

  const appointment = useMutation({
    mutationFn: (person: Employee) => assignManager(workspace!, person.account),
    onSuccess: async (outcome, person) => {
      if ("refused" in outcome) {
        setRefusal(outcome.refused);
        return;
      }
      toast({
        description: workspaces.appointedToast
          .replace("{name}", person.name)
          .replace("{workspace}", workspace!),
      });
      close();
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => setRefusal("failed"),
  });

  const pickedMember = picked && memberOf(picked.account);

  return (
    <Dialog open={workspace !== null} onOpenChange={(next) => !next && close()}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>
            {workspaces.appointManagerTitle.replace(
              "{workspace}",
              workspace ?? "",
            )}
          </DialogTitle>
          <DialogDescription>
            {workspaces.appointManagerIntro}
          </DialogDescription>
        </DialogHeader>
        {picked ? (
          <div className="flex flex-col gap-1.5">
            <div className="flex items-center gap-2 rounded border px-3 py-2">
              <span className="grow">
                <span className="comet-body-s-accented">{picked.name}</span>{" "}
                <span className="comet-body-xs text-muted-slate">
                  {picked.account} · {picked.department}
                </span>
              </span>
              <Button
                type="button"
                variant="ghost"
                size="sm"
                onClick={() => {
                  setPicked(null);
                  setRefusal(null);
                }}
              >
                {workspaces.change}
              </Button>
            </div>
            <p className="comet-body-xs text-muted-slate">
              {pickedMember
                ? workspaces.appointRoleChanges.replace(
                    "{role}",
                    formatRoleLabel(pickedMember.roleName),
                  )
                : workspaces.appointWillJoin}
            </p>
          </div>
        ) : (
          <EmployeeSearch
            id="appoint-manager"
            onPick={setPicked}
            excluded={({ account }) => memberOf(account)?.roleId === MANAGE}
            tagOf={({ account }) => {
              const member = memberOf(account);
              return member && formatRoleLabel(member.roleName);
            }}
          />
        )}
        {refusal && (
          <p role="alert" className="comet-body-s text-destructive">
            {refusalNotice[refusal]}
          </p>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={close}>
            {workspaces.cancel}
          </Button>
          <Button
            type="button"
            disabled={!picked || appointment.isPending}
            onClick={() => picked && appointment.mutate(picked)}
          >
            {workspaces.confirm}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default AppointManagerDialog;
