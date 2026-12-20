package com.gx.account.identity;

import java.util.Optional;

public interface CustomerIdentityClient {
    Optional<CustomerIdentity> findBySubjectId(String subjectId);
}
