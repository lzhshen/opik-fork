const workspaces = {
  create: "创建工作区",
  intro:
    "工作区是数据隔离和成员授权的单位，通常对应一个项目组。平台管理员负责创建工作区并指定管理者，日常的成员管理由工作区管理者负责。不再使用的工作区可以归档：成员无法再进入，数据保留，可随时恢复。",
  name: "名称",
  managers: "管理者",
  members: "成员数",
  projects: "项目数",
  serviceAccounts: "服务账号",
  created: "创建时间",
  noManager: "无管理者",
  archived: "已归档",
  listUnavailable: "工作区列表暂时无法加载，请稍后再试",
  namePlaceholder: "例如 rd-search-team",
  nameHelp:
    "小写字母、数字和短横线。会出现在网址和 SDK 配置里，创建后不可修改。",
  firstManager: "首位管理者（可选）",
  searchEmployees: "按姓名、账号或部门搜索员工",
  firstManagerHint: "不指定也可以，稍后在工作区的成员页添加。",
  noEmployees: "没有找到员工",
  directoryUnavailable: "员工目录暂时不可用",
  change: "更换",
  cancel: "取消",
  submit: "创建",
  invalidName: "名称至少 3 位，只能用小写字母、数字和短横线",
  nameTaken: "已存在同名工作区",
  firstManagerNotAdmissible: "首位管理者必须是员工，且不能是平台管理员",
  createFailed: "工作区创建失败，请稍后再试",
  createdToast: "工作区已创建",
};

export default workspaces;
