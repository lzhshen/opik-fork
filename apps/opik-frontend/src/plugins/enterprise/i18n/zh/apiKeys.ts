// A service account's keys (US-SA-03, prototype modal `keys`, actions `addKey` / `delKey` / `copy`).
const apiKeys = {
  title: "API Key · {name}",
  oneTimeNotice: "请立即复制这把 Key。关闭后将无法再次查看。",
  copy: "复制",
  copiedToast: "已复制到剪贴板",
  copyFailed: "复制失败，请手动选中复制",
  thisKey: "这把 Key",
  columnKey: "Key",
  columnCreated: "创建时间",
  delete: "删除",
  empty: "没有 Key",
  deletedToast: "Key 已删除",
  add: "新增 Key",
  done: "完成",
  notActive: "审批通过后才能生成 Key",
  failed: "操作失败，请稍后重试",
};

export default apiKeys;
