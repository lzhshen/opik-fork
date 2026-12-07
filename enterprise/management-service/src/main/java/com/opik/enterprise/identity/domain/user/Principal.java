package com.opik.enterprise.identity.domain.user;

/** Who a live session belongs to. */
public record Principal(String account, String name, String department, PlatformRole platformRole) {

    public boolean isPlatformAdmin() {
        return platformRole == PlatformRole.PLATFORM_ADMIN;
    }
}
