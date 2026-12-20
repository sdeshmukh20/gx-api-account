package com.gx.account.identity;

public record CustomerIdentity(String subjectId, boolean customerRole, boolean enabled, boolean locked) {
}
