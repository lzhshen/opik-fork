/**
 * Local dev server for the enterprise build: wraps upstream apps/opik-frontend/vite.config.ts (never edited)
 * with mergeConfig and adds the same-origin /enterprise-api/ proxy to the management service (ADR-0001).
 *
 * Start it with enterprise/deploy/dev-frontend.sh, which runs from apps/opik-frontend:
 *   NODE_PATH=node_modules VITE_FE_PLUGINS=enterprise npx vite --config ../../enterprise/deploy/vite.enterprise.config.ts
 * VITE_MANAGEMENT_SERVICE_PORT selects the management service port (default 8090); the upstream variables
 * (VITE_DEV_PORT, VITE_BACKEND_PORT, ...) keep working.
 */
import { type ConfigEnv, type UserConfig, defineConfig, loadEnv, mergeConfig } from "vite";

import upstreamConfig from "../../apps/opik-frontend/vite.config";

export default defineConfig(async (configEnv: ConfigEnv) => {
  const upstream =
    typeof upstreamConfig === "function" ? await upstreamConfig(configEnv) : await upstreamConfig;
  const env = loadEnv(configEnv.mode, process.cwd(), "");
  const managementServicePort = parseInt(env.VITE_MANAGEMENT_SERVICE_PORT || "8090", 10);

  return mergeConfig(upstream as UserConfig, {
    server: {
      proxy: {
        // No rewrite: the management service serves its browser-facing API under /enterprise-api/.
        "/enterprise-api": {
          target: `http://localhost:${managementServicePort}`,
          changeOrigin: true,
        },
      },
    },
  } satisfies UserConfig);
});
