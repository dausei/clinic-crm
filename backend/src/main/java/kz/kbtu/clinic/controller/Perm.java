package kz.kbtu.clinic.controller;

/** Role rules in one place, used in @PreAuthorize. Doctors get narrower access inside the services. */
final class Perm {
    private Perm() {}
    static final String OWNER = "hasRole('OWNER')";
    static final String MANAGER = "hasAnyRole('OWNER','ADMIN')";
}
