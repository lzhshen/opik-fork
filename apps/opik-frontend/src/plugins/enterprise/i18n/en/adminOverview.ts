import type zh from "../zh/adminOverview";

const adminOverview: Record<keyof typeof zh, string> = {
  toDo: "To do",
  nothingToDo: "Nothing needs attention",
  pendingTag: "Pending",
  pendingRequests: "{count} service account request(s) waiting",
  attentionTag: "Attention",
  workspacesWithoutManager: "{count} workspace(s) without a manager: {names}",
  nameSeparator: ", ",
  review: "Review",
};

export default adminOverview;
