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
  shadedLegend: "浅紫色格子表示自定义角色与其基础角色不同的权限。",
};

export default customRoles;
