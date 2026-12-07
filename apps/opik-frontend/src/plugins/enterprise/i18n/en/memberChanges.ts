import type zh from "../zh/memberChanges";

const memberChanges: Record<keyof typeof zh, string> = {
  roleOf: "{name}'s workspace role",
  cannotChangeOwnRole: "You cannot change your own role",
  roleChangedToast: "{name} is now {role}",
  remove: "Remove",
  removeOf: "Remove {name}",
  cannotRemoveYourself: "You cannot remove yourself",
  removeTitle: "Remove from workspace",
  removeBody:
    "Remove {name} ({account}) from {workspace}? They lose access immediately. Data they created is kept.",
  removeConfirm: "Remove",
  cancel: "Cancel",
  removedToast: "Removed {name}",
  lastManager: "A workspace must keep at least one manager",
  changeFailed: "Something went wrong. Please try again later.",
};

export default memberChanges;
