package com.gx.account.identity;

import java.util.List;
import java.util.Optional;

public interface CustomerIdentityClient {
    Optional<CustomerIdentity> findBySubjectId(String subjectId);
    List<CustomerIdentity> findPendingUsers();
    Optional<CustomerIdentity> findPendingUserBySubjectId(String subjectId);
    List<CustomerIdentity> findCustomerUsers();
    Optional<CustomerIdentity> findCustomerUserBySubjectId(String subjectId);
    void assignRole(String subjectId, String role);
}
