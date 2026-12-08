// The admin console's settings page (US-SET-01, prototype `aSettings()`).
const adminSettings = {
  auditLog: "审计日志",
  retention: "保留期",
  retentionDays: "{days} 天",
  retentionUnavailable: "暂时无法读取审计日志保留期，请稍后再试。",
  retentionChangeFailed: "保留期修改失败，请稍后再试。",
  interfaceLanguage: "界面语言",
  defaultLanguage: "默认语言",
  defaultLanguageValue: "中文",
  languageSwitchHint: "用户可在头像菜单里切换为 English",
  identitySource: "身份源",
  activeAdapter: "当前适配器",
  oidcDescription: "标准 OpenID Connect（开发 / 测试环境）",
  stubDescription: "测试替身（仅限本地开发与自动化测试）",
  availableAdapters: "可用适配器",
  notImplementedAdapter: "{name} — 企业内部署时实现",
  builtInAdmin: "内置管理员账号",
  enabled: "已启用",
  disabled: "已关闭",
  readOnlyNote: "部署时配置，此处只读展示。",
  settingsUnavailable: "暂时无法读取身份源设置，请稍后再试。",
};

export default adminSettings;
