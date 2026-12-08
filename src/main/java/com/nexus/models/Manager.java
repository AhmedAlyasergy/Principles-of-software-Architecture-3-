package com.nexus.models;

import com.fasterxml.jackson.annotation.JsonIgnore;

public class Manager {
    private String id;
    private String name;
    private String section;
    // ADR-004: BCrypt hash of the manager's password (never the plain password).
    // Stored in Firestore, never sent to the browser.
    private String passwordHash;

    public Manager() {
        // Required for Firebase and JSON deserialization
    }

    public Manager(String id, String name, String section) {
        this.id = id;
        this.name = name;
        this.section = section;
    }

    public Manager(String id, String name, String section, String passwordHash) {
        this(id, name, section);
        this.passwordHash = passwordHash;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    @JsonIgnore
    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}
