package com.opik.enterprise.workspace.north.remote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.workspace.north.local.AccessAppService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Puts the entry check in front of every management-service entry point, whichever module it is in. */
@Configuration(proxyBeanMethods = false)
class OperationAuthorizationConfiguration implements WebMvcConfigurer {

    private final AccessAppService access;
    private final ObjectMapper json;

    OperationAuthorizationConfiguration(AccessAppService access, ObjectMapper json) {
        this.access = access;
        this.json = json;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new OperationAuthorizationInterceptor(access, json));
    }
}
