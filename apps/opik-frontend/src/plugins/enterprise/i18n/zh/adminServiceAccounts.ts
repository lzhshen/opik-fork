// The admin console's service accounts and review dialog (US-SA-02, prototype `aSa()` / modal `review`).
const adminServiceAccounts = {
  intro:
    "全平台的服务账号总览，待审批的排在最前。新建请到对应工作区的 访问管理 → 服务账号。",
  columnWorkspace: "工作区",
  review: "审批",
  listUnavailable: "服务账号列表暂时无法加载，请稍后重试。",
  dialogTitle: "审批服务账号申请",
  serviceAccount: "服务账号",
  workspace: "工作区",
  requestedBy: "申请人",
  role: "角色",
  purpose: "用途",
  reviewHint:
    "审批时请确认：用途是否明确，角色是否与用途相符（只读够用就不给读写）。",
  comment: "审批意见（可选）",
  reject: "驳回",
  approve: "通过",
  approvedToast: "已通过：{name}。申请人现在可以生成 Key",
  rejectedToast: "已驳回",
  goneToast: "该申请已不存在",
};

export default adminServiceAccounts;
