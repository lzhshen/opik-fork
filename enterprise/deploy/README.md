# 本地联调（EN-01）

只需容器运行环境（Docker / Docker Compose v2.24+）。上游 `deployment/` 下的文件一律不改，企业版通过叠加文件生效。

| 命令 | 作用 |
|---|---|
| `enterprise/deploy/up.sh` | 一条命令起全套：Opik 前端（构建时启用 `enterprise` 插件）、Opik 后端（打开认证、回调指向管理服务、Key 鉴权缓存为 0）、管理服务；等待全部健康后打印访问地址 |
| `enterprise/deploy/up.sh --open-source` | 对照组：不启用插件、不打开认证开关，从本仓库构建开源版前端 |
| `enterprise/deploy/url.sh [--open-source]` | 打印前端地址（默认随机空闲端口，可用 `NGINX_PORT` 指定） |
| `enterprise/deploy/compose.sh [--open-source] <args>` | 对同一套栈执行任意 `docker compose` 命令，如 `ps`、`logs management-service` |
| `enterprise/deploy/down.sh [--open-source]` | 停止并删除容器与数据卷 |
| `enterprise/deploy/dev-frontend.sh` | 前端开发服务器：用 `vite.enterprise.config.ts`（`mergeConfig` 包装上游配置）追加 `/enterprise-api/` 代理 |

文件：

- `docker-compose.enterprise.yaml`：新增 `management-service`；为 `backend` 注入 `AUTH_ENABLED=true`、`REACT_SERVICE_URL=http://management-service:8080`、`AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC=0`；`frontend` 以 `BUILD_PLUGINS=enterprise` 构建并挂载企业版 nginx 配置。
- `docker-compose.open-source.yaml`：开源对照组，只把本地构建的前端镜像换个名字，避免覆盖上游镜像标签。
- `nginx/nginx_enterprise_local.conf`：与上游 `nginx_default_local.conf` 相同，另加 `/enterprise-api/` → 管理服务。升级 Opik 时与上游同步。
- 环境变量：`OPIK_VERSION`（默认 `2.4.0`，后端镜像版本）、`OPIK_ENTERPRISE_PROJECT`（compose 项目名，默认 `opik-enterprise`）、`NGINX_PORT`、`OPIK_UP_TIMEOUT`。

端到端验收见 `enterprise/e2e/run.sh`。

EN-01 阶段的占位说明：管理服务对 Opik 的鉴权回调一律拒绝（未登录、无权限计算），对「再问一次工作区标识」一律答 400；登录页只是空壳，按钮不可用。真实登录见 US-AUTH-01 / EN-02，权限计算见 EN-03。

## 身份源与员工目录（EN-02）

本地栈默认使用身份认证替身（`stub`）与本地目录表（种子为 `directory/sample-employees.csv`，何芳不在种子里，首次登录后自动入表），并启用内置管理员账号 `admin`（口令默认 `local-dev-admin`，可用 `ENTERPRISE_BUILT_IN_ADMIN_PASSWORD` 覆盖，`ENTERPRISE_BUILT_IN_ADMIN_ENABLED=false` 关闭）。

- 替身模式下可在登录页地址后加 `?account=li.na` 选择以哪位示例人物登录（缺省为 `zhang.wei`，`wu.qiang` 会被身份源拒绝）。
- 改用标准 OIDC：`ENTERPRISE_IDENTITY_PROVIDER=oidc`，并设置 `ENTERPRISE_OIDC_{AUTHORIZATION_URI,TOKEN_URI,USERINFO_URI,CLIENT_ID,CLIENT_SECRET,REDIRECT_URI}`。
- `ENTERPRISE_IDENTITY_PROVIDER=uass` 时管理服务启动即失败（UASS 适配器尚未实现，Q1）。
