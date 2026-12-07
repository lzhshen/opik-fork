import type zh from "../zh/archiveWorkspace";

const archiveWorkspace: Record<keyof typeof zh, string> = {
  archive: "Archive",
  restore: "Restore",
  restoreWorkspace: "Restore workspace",
  title: "Archive workspace",
  warning:
    "After archiving, members can no longer enter {name} and its service account keys stop working immediately.",
  keptNote:
    "Projects, traces, datasets and experiments are kept, not deleted. A platform admin can restore the workspace at any time.",
  cancel: "Cancel",
  confirm: "Archive workspace",
  archivedToast: "Workspace archived",
  restoredToast: "Workspace restored",
  archivedNotice:
    "Archived on {date}. Members cannot enter, service account keys are disabled, and the data is kept.",
  lastActiveWorkspace: "At least one workspace must stay unarchived",
  archiveFailed: "The workspace could not be archived. Try again later.",
  restoreFailed: "The workspace could not be restored. Try again later.",
  workspaceArchivedStatus: "Workspace archived",
};

export default archiveWorkspace;
