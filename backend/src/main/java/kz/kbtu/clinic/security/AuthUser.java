package kz.kbtu.clinic.security;

import kz.kbtu.clinic.entity.Role;

/** The authenticated caller. Every service method receives it and scopes data by {@link #clinicId()}. */
public record AuthUser(Long id, Long clinicId, Role role, String email, String fullName) {
    public boolean isDoctor() { return role == Role.DOCTOR; }
    public boolean isOwner() { return role == Role.OWNER; }
    public boolean canManageClinic() { return role == Role.OWNER || role == Role.ADMIN; }
}
