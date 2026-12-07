import type zh from "../zh/apiKeys";

const apiKeys: Record<keyof typeof zh, string> = {
  title: "API Key · {name}",
  oneTimeNotice: "Copy this key now. It will not be shown again.",
  copy: "Copy",
  copiedToast: "Copied to clipboard",
  copyFailed: "Could not copy. Select the key and copy it by hand.",
  thisKey: "this key",
  columnKey: "Key",
  columnCreated: "Created",
  delete: "Delete",
  empty: "No keys",
  deletedToast: "Key deleted",
  add: "Add key",
  done: "Done",
  notActive: "Keys can only be created after the request is approved",
  failed: "Something went wrong. Try again later.",
};

export default apiKeys;
