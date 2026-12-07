package com.opik.enterprise.identity.domain.user;

/** Who a live session belongs to right now. */
public record Principal(String account, String name, String department, PlatformRole platformRole) {

    public boolean platformAdmin() {
        return platformRole == PlatformRole.PLATFORM_ADMIN;
    }

    public boolean isPlatformAdmin() {
        return platformAdmin();
    }
}
