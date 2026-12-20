package com.gx.account.identity;

public record CustomerIdentity(String subjectId, String username, String email, String firstName, String lastName,
                               boolean customerRole, boolean adminRole, boolean enabled, boolean locked) {
    public CustomerIdentity(String subjectId, boolean customerRole, boolean enabled, boolean locked) {
        this(subjectId, null, null, null, null, customerRole, false, enabled, locked);
    }
}
