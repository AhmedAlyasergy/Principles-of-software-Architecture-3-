package com.nexus.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("NexusUser: roles and branch rule (ADR-004)")
class NexusUserTest {

    @Test
    @DisplayName("Section 'All' is the global manager (M00)")
    void globalManager() {
        NexusUser m00 = new NexusUser("M00", "x", "Global Manager", "All");
        assertTrue(m00.isGlobalManager());
        assertEquals("GLOBAL_MANAGER", m00.getRole());
        assertTrue(m00.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_GLOBAL_MANAGER")));
        assertTrue(m00.canActForBranch("Cairo"));
    }

    @Test
    @DisplayName("Branch manager may act only for their own branch")
    void branchManager() {
        NexusUser m01 = new NexusUser("M01", "x", "Nour Maatouk", "Cairo");
        assertFalse(m01.isGlobalManager());
        assertEquals("BRANCH_MANAGER", m01.getRole());
        assertTrue(m01.canActForBranch("cairo "));
        assertFalse(m01.canActForBranch("Alexandria"));
        assertFalse(m01.canActForBranch(null));
    }
}
