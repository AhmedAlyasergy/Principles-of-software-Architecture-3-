package com.nexus.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.google.cloud.firestore.DocumentSnapshot;
import com.nexus.persistence.FirestoreGateway;

/**
 * Credential source (ADR-004): manager accounts live in the Firestore "managers" collection,
 * each with a BCrypt "passwordHash" (seeded from managers.csv). Reads go through the
 * FirestoreGateway, so a database outage still ends as HTTP 503 (ADR-003).
 */
@Service
public class FirestoreUserDetailsService implements UserDetailsService {

    @Override
    public UserDetails loadUserByUsername(String managerId) {
        String id = managerId == null ? "" : managerId.trim().toUpperCase();
        if (id.isEmpty()) {
            throw new UsernameNotFoundException("Empty manager id");
        }

        DocumentSnapshot doc = FirestoreGateway.getInstance()
                .call("load manager " + id, db -> db.collection("managers").document(id).get());

        if (!doc.exists()) {
            throw new UsernameNotFoundException("Unknown manager " + id);
        }
        String hash = doc.getString("passwordHash");
        if (hash == null || hash.isBlank()) {
            throw new UsernameNotFoundException("Manager " + id + " has no password set");
        }
        return new NexusUser(id, hash, firstNonBlank(doc, "name", "Name"), firstNonBlank(doc, "section", "Section"));
    }

    private static String firstNonBlank(DocumentSnapshot doc, String field, String altField) {
        String value = doc.getString(field);
        if (value == null || value.isBlank()) {
            value = doc.getString(altField);
        }
        return value == null ? "" : value;
    }
}
