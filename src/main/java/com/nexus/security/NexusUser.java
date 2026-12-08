package com.nexus.security;

import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

/**
 * The logged-in manager, stored in that browser's own server-side session (ADR-004).
 * Replaces the old global SessionManager, where the last login became the manager for everyone.
 *
 * Roles:
 *   ROLE_GLOBAL_MANAGER  - M00 (section "All"): sees every branch, contacts suppliers
 *   ROLE_BRANCH_MANAGER  - M01..M03: sees and requests restock only for their own branch
 */
public class NexusUser extends User {

    public static final String ROLE_GLOBAL = "GLOBAL_MANAGER";
    public static final String ROLE_BRANCH = "BRANCH_MANAGER";

    private static final long serialVersionUID = 1L;

    private final String displayName;
    private final String section;

    public NexusUser(String id, String passwordHash, String displayName, String section) {
        super(id, passwordHash, List.of(new SimpleGrantedAuthority("ROLE_" + roleFor(section))));
        this.displayName = displayName;
        this.section = section == null ? "" : section;
    }

    public static String roleFor(String section) {
        return "All".equalsIgnoreCase(section) ? ROLE_GLOBAL : ROLE_BRANCH;
    }

    public String getId() {
        return getUsername();
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getSection() {
        return section;
    }

    public String getRole() {
        return roleFor(section);
    }

    public boolean isGlobalManager() {
        return ROLE_GLOBAL.equals(getRole());
    }

    /** True if this manager may act for the given branch. */
    public boolean canActForBranch(String branch) {
        return isGlobalManager() || (branch != null && section.equalsIgnoreCase(branch.trim()));
    }
}
