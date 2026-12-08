// Creating and duplicating custom roles (US-ROLE-02, prototype modal `role`, action `doSaveRole`).
const customRoles = {
  create: "创建自定义角色",
  name: "角色名称",
  namePlaceholder: "例如：评测员",
  baseRole: "基础角色",
  description: "说明",
  permission: "权限",
  allow: "允许",
  managementOnly: '仅"管理"角色',
  added: "新增",
  removed: "移除",
  cancel: "取消",
  save: "保存",
  saved: "角色已保存",
  nameRequired: "请输入角色名称",
  nameTaken: "已存在同名角色",
  nameTooLong: "角色名称不能超过 64 个字符",
  saveFailed: "角色保存失败，请稍后再试。",
  copySuffix: " 副本",
  // Editing and deleting custom roles (US-ROLE-03, prototype modals `role` with an id and `delRole`).
  edit: "编辑自定义角色",
  inUse: "有 {n} 名成员正在使用这个角色，保存后他们的权限立即变化。",
  deleteTitle: "删除自定义角色",
  deleteConfirm: "确定删除角色 {name} 吗？",
  delete: "删除",
  deleted: "角色已删除",
  deleteInUse: "有 {n} 名成员正在使用这个角色，请先为他们更换角色",
  deleteFailed: "角色删除失败，请稍后再试。",
  shadedLegend: "浅紫色格子表示自定义角色与其基础角色不同的权限。",
};

export default customRoles;
