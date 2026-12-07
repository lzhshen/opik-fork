// Changing a member's role and removing them (US-MEM-03, prototype `pMembers()`, modal `remove`, `role`, `doRemove`).
const memberChanges = {
  roleOf: "{name} 的工作区角色",
  cannotChangeOwnRole: "不能修改自己的角色",
  roleChangedToast: "{name} 的角色已改为：{role}",
  remove: "移除",
  removeOf: "移除 {name}",
  cannotRemoveYourself: "不能移除自己",
  removeTitle: "移出工作区",
  removeBody:
    "确定把 {name}（{account}）移出 {workspace} 吗？对方将立即失去访问权限，其创建的数据会保留。",
  removeConfirm: "移除",
  cancel: "取消",
  removedToast: "已移除 {name}",
  lastManager: "工作区至少要保留一名管理者",
  changeFailed: "修改失败，请稍后重试。",
};

export default memberChanges;
