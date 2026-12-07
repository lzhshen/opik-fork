import { mkdtempSync, readFileSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";

import { expect, test } from "@playwright/test";

import { APP_DIR, README, answers, appLog, freePort, readmeCommand, runReadmeCommand } from "../lib/agent-chat";

// US-ING-01 AC-5 · 启停和配置有说明：照着 README 构建、启动、停止范例应用，不需要容器。
test.describe.configure({ mode: "serial" });

test.describe("US-ING-01 AC-5 the README's build, start and stop all work, and it documents the settings", () => {
  test("building, starting and stopping as the README says all succeed", async () => {
    test.setTimeout(600_000);
    const port = await freePort();
    const env = { CHAT_PORT: String(port), CHAT_RUN_DIR: mkdtempSync(path.join(tmpdir(), "agent-chat-run-")) };

    runReadmeCommand(readmeCommand("build"));
    try {
      runReadmeCommand(readmeCommand("start"), env);
      const page = await fetch(`http://127.0.0.1:${port}/`);
      expect(page.status, appLog(env.CHAT_RUN_DIR)).toBe(200);
      expect(await page.text()).toContain("退货政策是什么？");
      const sessions = await fetch(`http://127.0.0.1:${port}/api/sessions`);
      expect(sessions.status).toBe(200);
      expect(appLog(env.CHAT_RUN_DIR)).toContain("未配置 Opik 的 OTLP 接收地址，不上报链路数据");
    } finally {
      runReadmeCommand(readmeCommand("stop"), env);
    }

    expect(await answers(port), "the app still answers after stop").toBe(false);
  });

  test("the README lists the endpoint, key, workspace and project settings and the changes from upstream", () => {
    const readme = readFileSync(README, "utf8");

    for (const setting of ["OPIK_OTLP_ENDPOINT", "OPIK_API_KEY", "OPIK_WORKSPACE", "OPIK_PROJECT_NAME"])
      expect(readme, `README.md documents ${setting}`).toContain(setting);
    expect(readme).toContain("/api/v1/private/otel/v1/traces");
    expect(readme).toContain("相对上游的改动");
    expect(readme).toContain("agentscope-ai/agentscope-java");
    expect(readme).toContain("Langfuse-PaaS/simulator/agent-chat");
    expect(readme).not.toMatch(/opik_sa_[A-Za-z0-9]{8,}/);
  });

  test("the upstream Apache-2.0 license is kept in full", () => {
    const license = readFileSync(path.join(APP_DIR, "LICENSE"), "utf8");
    expect(license).toContain("Apache License");
    expect(license).toContain("Version 2.0, January 2004");
    expect(license).toContain("END OF TERMS AND CONDITIONS");
  });
});
