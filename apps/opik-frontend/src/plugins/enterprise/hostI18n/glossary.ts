/**
 * Chinese for the words on Opik's own pages (EN-06), keyed by Opik's English exactly as it renders it.
 * Translations follow the prototype's `tc('中文','English')` (projNav(), pProjects(), pDash(), pConfig(), CORE).
 * A whole piece of text is translated only when it equals a key; anything not listed stays in English.
 */
const glossary: Record<string, string> = {
  // Menu and page titles
  Home: "首页",
  Projects: "项目",
  Logs: "日志",
  Dashboards: "仪表盘",
  Configuration: "配置",
  "Prompt library": "提示词库",
  "Agent playground": "Agent 调试台",
  Playground: "调试台",
  "Optimization runs": "优化任务",
  "Test suites": "测试集",
  Datasets: "数据集",
  Experiments: "实验",
  "Annotation queues": "标注队列",
  "Online evaluation": "在线评测",
  Alerts: "告警",

  // Projects page
  "Create project": "新建项目",
  "Search by name": "按名称搜索",
  Columns: "列",
  "There are no projects yet": "还没有项目",
  Name: "名称",
  "Last updated": "最近更新",
  "Trace count (30d)": "Trace 数（30 天）",
  "Avg duration (30d)": "平均耗时（30 天）",
  "Total cost (30d)": "总成本（30 天）",
  "Errors (30d)": "错误数（30 天）",
  "Avg total tokens (30d)": "平均 token 数（30 天）",
  "Avg feedback scores (30d)": "平均反馈分数（30 天）",
  Description: "描述",
  Created: "创建时间",
  "Created by": "创建人",

  // Buttons on the other core pages
  "Create prompt": "创建提示词",
  "Create dataset": "创建数据集",
  "Create test suite": "创建测试集",
  "Create experiment": "创建实验",
  "Create queue": "创建队列",
  Annotate: "开始标注",
  "Create dashboard": "新建仪表盘",
  "Create alert": "创建告警",
  "Create feedback definition": "创建反馈定义",
  "Create environment": "创建环境",
  "Add configuration": "添加配置",
  Edit: "编辑",

  // Configuration tabs
  "Feedback definitions": "反馈定义",
  Environments: "环境",
  "AI Providers": "AI 供应商",
  "Workspace preferences": "工作区偏好",

  // Logs page (Traces and Spans stay in English)
  Threads: "会话",
  "Start time": "开始时间",
  Input: "输入",
  Output: "输出",
  Errors: "错误",
  Duration: "耗时",
  "Total tokens": "总 token 数",
  "Estimated cost": "预估成本",
  Tags: "标签",
  Environment: "环境",
  Comments: "评论",
};

export default glossary;
