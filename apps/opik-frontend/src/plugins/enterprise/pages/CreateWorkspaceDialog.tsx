import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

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
  CreateWorkspaceRefusal,
  Employee,
  createWorkspace,
  searchAdmissibleEmployees,
} from "../api";
import { useMessages } from "../i18n";

/** Rule 2, checked before asking the management service, which checks it again. */
const NAME_RULE = /^[a-z0-9][a-z0-9-]{2,}$/;

type CreateWorkspaceDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** The list to refresh once a workspace is created. */
  listQueryKey: readonly unknown[];
};

const FirstManagerSearch: React.FC<{
  onPick: (employee: Employee) => void;
}> = ({ onPick }) => {
  const { workspaces } = useMessages();
  const [keyword, setKeyword] = useState("");
  const trimmed = keyword.trim();
  const { data } = useQuery({
    queryKey: ["enterprise", "admissible-employees", trimmed],
    queryFn: () => searchAdmissibleEmployees(trimmed),
    enabled: trimmed !== "",
  });

  return (
    <>
      <Input
        id="first-manager"
        value={keyword}
        placeholder={workspaces.searchEmployees}
        onChange={(event) => setKeyword(event.target.value)}
      />
      {trimmed === "" ? (
        <p className="comet-body-xs text-muted-slate">
          {workspaces.firstManagerHint}
        </p>
      ) : data === "unavailable" ? (
        <p role="alert" className="comet-body-xs text-destructive">
          {workspaces.directoryUnavailable}
        </p>
      ) : data?.length === 0 ? (
        <p className="comet-body-s px-2 py-3 text-center text-muted-slate">
          {workspaces.noEmployees}
        </p>
      ) : (
        <ul className="max-h-44 overflow-y-auto rounded border">
          {data?.slice(0, 6).map((employee) => (
            <li key={employee.account}>
              <button
                type="button"
                className="flex w-full flex-col px-3 py-2 text-left hover:bg-muted"
                onClick={() => onPick(employee)}
              >
                <span className="comet-body-s-accented">{employee.name}</span>
                <span className="comet-body-xs text-muted-slate">
                  {employee.account} · {employee.department}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </>
  );
};

/**
 * The admin console's "Create workspace" dialog (prototype modal `newWs`, action `doNewWs`): a name and, optionally,
 * the first manager picked from the employee directory, platform admins left out.
 */
const CreateWorkspaceDialog: React.FC<CreateWorkspaceDialogProps> = ({
  open,
  onOpenChange,
  listQueryKey,
}) => {
  const { workspaces } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [name, setName] = useState("");
  const [firstManager, setFirstManager] = useState<Employee | null>(null);
  const [refusal, setRefusal] = useState<CreateWorkspaceRefusal | null>(null);

  const refusalNotice: Record<CreateWorkspaceRefusal, string> = {
    "invalid-name": workspaces.invalidName,
    "name-taken": workspaces.nameTaken,
    "first-manager-not-admissible": workspaces.firstManagerNotAdmissible,
    "directory-unavailable": workspaces.directoryUnavailable,
    failed: workspaces.createFailed,
  };

  const close = () => {
    setName("");
    setFirstManager(null);
    setRefusal(null);
    onOpenChange(false);
  };

  const creation = useMutation({
    mutationFn: () => createWorkspace(name.trim(), firstManager?.account),
    onSuccess: async (outcome) => {
      if ("refused" in outcome) {
        setRefusal(outcome.refused);
        return;
      }
      toast({ description: workspaces.createdToast });
      close();
      await queryClient.invalidateQueries({ queryKey: listQueryKey });
    },
    onError: () => setRefusal("failed"),
  });

  const submit = () => {
    if (!NAME_RULE.test(name.trim())) {
      setRefusal("invalid-name");
      return;
    }
    setRefusal(null);
    creation.mutate();
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => (next ? onOpenChange(true) : close())}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{workspaces.create}</DialogTitle>
        </DialogHeader>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="workspace-name">{workspaces.name}</Label>
          <Input
            id="workspace-name"
            value={name}
            placeholder={workspaces.namePlaceholder}
            onChange={(event) => setName(event.target.value)}
          />
          <p className="comet-body-xs text-muted-slate">
            {workspaces.nameHelp}
          </p>
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="first-manager">{workspaces.firstManager}</Label>
          {firstManager ? (
            <div className="flex items-center gap-2 rounded border px-3 py-2">
              <span className="grow">
                <span className="comet-body-s-accented">
                  {firstManager.name}
                </span>{" "}
                <span className="comet-body-xs text-muted-slate">
                  {firstManager.account} · {firstManager.department}
                </span>
              </span>
              <Button
                type="button"
                variant="ghost"
                size="sm"
                onClick={() => setFirstManager(null)}
              >
                {workspaces.change}
              </Button>
            </div>
          ) : (
            <FirstManagerSearch onPick={setFirstManager} />
          )}
        </div>
        {refusal && (
          <p role="alert" className="comet-body-s text-destructive">
            {refusalNotice[refusal]}
          </p>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={close}>
            {workspaces.cancel}
          </Button>
          <Button type="button" onClick={submit} disabled={creation.isPending}>
            {workspaces.submit}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default CreateWorkspaceDialog;
