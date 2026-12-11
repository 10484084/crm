package com.anfu.crm.security;

public record AuthPrincipal(Long id, String phone, String name, String role, int tokenVersion) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
