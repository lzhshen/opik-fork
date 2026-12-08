// The admin console's roles and permission matrix (US-ROLE-01, prototype `aRoles()`).
const adminRoles = {
  intro:
    "四个默认角色由系统内置，不可修改或删除。自定义角色以某个默认角色为基础增减权限，创建后各工作区的管理者都可以把它分配给成员。权限直接沿用 Opik 的权限名，共 41 项。",
  rolesTable: "角色",
  role: "角色",
  type: "类型",
  description: "说明",
  basedOn: "基于",
  members: "使用人数",
  workspaces: "工作区数",
  actions: "操作",
  builtIn: "默认",
  custom: "自定义",
  edit: "编辑",
  duplicate: "复制",
  listUnavailable: "角色列表暂时无法加载，请稍后再试。",
  // Descriptions of the built-in roles, keyed by their English names.
  Manage: "完全权限。可管理成员、设置和全部资源。",
  Write: "可创建项目、上报 trace、运行实验。",
  Annotate: "可查看数据并添加标注与反馈。",
  Read: "可查看数据，不能修改。",
  matrix: "权限对照表",
  permission: "权限",
  count: "项数",
  note: "带 * 的权限名是管理服务自己补的，Opik 后端没有。读取 trace、span、会话没有单独的权限，是工作区成员就能读。「查看在线评测规则」「查看告警」只决定页面显不显示。",
  // The permission groups, keyed as the management service names them.
  OBSERVABILITY: "可观测",
  DEVELOPMENT: "开发",
  EVALUATION: "评测",
  PRODUCTION: "生产",
  WORKSPACE_MANAGEMENT: "工作区管理",
};

export default adminRoles;
