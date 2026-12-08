// Adding members (US-MEM-02, prototype modal `add`, `roleDesc()`, action `doAdd`).
const addMembers = {
  open: "添加成员",
  title: "添加成员到 {workspace}",
  searchPlaceholder: "按姓名、账号或部门搜索员工",
  noEmployees: "没有找到员工",
  directoryUnavailable: "员工目录暂时不可用，请稍后重试。",
  alreadyMember: "已是成员 · {role}",
  platformAdmin: "平台管理员",
  neverSignedIn: "从未登录",
  role: "工作区角色",
  describeManage: "完全权限。可管理成员、设置和全部资源。",
  describeWrite: "可创建项目、上报 trace、运行实验。",
  describeAnnotate: "可查看数据并添加标注与反馈。",
  customRolesGroup: "自定义角色",
  describeRead: "可查看数据，不能修改。",
  submitNone: "添加成员",
  submitOne: "添加 1 名成员",
  submitMany: "添加 {count} 名成员",
  cancel: "取消",
  addedToast: "已添加 {count} 名成员，角色：{role}",
  refusedAlreadyMember: "所选人员中有人已是本工作区成员，未添加任何人。",
  refusedNotAdmissible:
    "平台管理员和员工目录以外的人不能被添加，未添加任何人。",
  addFailed: "添加失败，请稍后重试。",
};

export default addMembers;
