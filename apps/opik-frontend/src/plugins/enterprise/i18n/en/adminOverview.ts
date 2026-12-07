import type zh from "../zh/adminOverview";

const adminOverview: Record<keyof typeof zh, string> = {
  toDo: "To do",
  pendingTag: "Pending",
  pendingRequests: "{count} service account request(s) waiting",
  review: "Review",
};

export default adminOverview;
