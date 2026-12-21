package com.gx.account.identity;

import java.time.Instant;

public record CustomerIdentity(String subjectId, String username, String email, String firstName, String lastName,
                               boolean customerRole, boolean adminRole, boolean enabled, boolean locked,
                               Instant registrationTime) {
    public CustomerIdentity(String subjectId, boolean customerRole, boolean enabled, boolean locked) {
        this(subjectId, null, null, null, null, customerRole, false, enabled, locked, null);
    }

    public CustomerIdentity(String subjectId, String username, String email, String firstName, String lastName,
                            boolean customerRole, boolean adminRole, boolean enabled, boolean locked) {
        this(subjectId, username, email, firstName, lastName, customerRole, adminRole, enabled, locked, null);
    }
}
