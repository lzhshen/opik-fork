/*
 * Copyright 2024-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.agentscope.examples.chat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ChatApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChatApplication.class, args);
    }

    // 改动（相对上游）：追踪导出。未配置 OTLP 地址时不导出，也不挂追踪中间件。
    @Bean(destroyMethod = "close")
    Telemetry telemetry(
            @Value("${chat.opik.otlp-endpoint}") String endpoint,
            @Value("${chat.opik.api-key}") String apiKey,
            @Value("${chat.opik.workspace}") String workspace,
            @Value("${chat.opik.project-name}") String projectName,
            @Value("${chat.otel.service-name}") String serviceName) {
        return Telemetry.create(endpoint, apiKey, workspace, projectName, serviceName);
    }

    // 改动（相对上游）：只保留离线演示模型，不访问任何外部模型服务。
    @Bean(destroyMethod = "close")
    ChatSessions sessions(@Value("${chat.workspace}") String workspace, Telemetry telemetry)
            throws IOException {
        return new ChatSessions(
                Files.createDirectories(Path.of(workspace)),
                new DemoChatModel(),
                telemetry.middlewares());
    }
}
