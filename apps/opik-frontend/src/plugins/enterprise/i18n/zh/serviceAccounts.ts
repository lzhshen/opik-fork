// Access management's service accounts (US-SA-01, prototype `pSa()` / `saTable()` / modal `newSa`).
const serviceAccounts = {
  tab: "服务账号 ({count})",
  intro:
    "服务账号是应用和流水线调用 Opik 时使用的身份，例如应用上报链路数据、线上服务读取提示词、流水线写入评测结果、业务系统回写反馈分数。开发调试和线上运行请分别申请。它的 Key 只在本工作区有效，能做什么由角色决定，不绑定任何员工。",
  approvalNotice: "新建服务账号需要平台管理员审批，通过后才能生成 Key。",
  request: "申请服务账号",
  columnName: "名称",
  columnRole: "角色",
  columnPurpose: "用途",
  columnKeys: "Key",
  columnLastUsed: "最近使用",
  columnStatus: "状态",
  columnRequestedBy: "申请人",
  empty: "还没有服务账号",
  pending: "待审批",
  active: "已生效",
  withdraw: "撤回申请",
  dialogTitle: "申请服务账号",
  name: "名称",
  namePlaceholder: "例如 support-agent-prod",
  workspace: "工作区",
  role: "角色",
  purpose: "用途说明",
  purposePlaceholder: "例如：客服机器人运行时读取提示词",
  roleHelp:
    "只读：应用只从 Opik 读取，例如拉取提示词。读写：应用还要写入，例如链路数据、评测结果、反馈分数。",
  reviewNotice: "提交后由平台管理员审批。通过后你可以在这里生成 Key。",
  cancel: "取消",
  submit: "提交申请",
  submittedToast: "申请已提交，等待平台管理员审批",
  failed: "操作失败，请稍后重试",
  noAccess: "你没有管理本工作区服务账号的权限。",
};

export default serviceAccounts;
