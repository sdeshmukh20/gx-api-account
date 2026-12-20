package com.gx.account.controller;

import com.gx.account.api.UserProfilesApi;
import com.gx.account.identity.CustomerIdentity;
import com.gx.account.model.MyProfile;
import com.gx.account.service.UserIdentityService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserProfilesController implements UserProfilesApi {
    private final UserIdentityService identityService;

    public UserProfilesController(UserIdentityService identityService) {
        this.identityService = identityService;
    }

    @Override
    public ResponseEntity<MyProfile> getMyProfile() {
        CustomerIdentity identity = identityService.getMyProfile(
                SecurityContextHolder.getContext().getAuthentication());
        MyProfile profile = new MyProfile(identity.subjectId(),
                identity.adminRole() ? MyProfile.RoleEnum.ADMIN : MyProfile.RoleEnum.CUSTOMER,
                MyProfile.StatusEnum.ACTIVE);
        profile.setUsername(identity.username());
        profile.setEmail(identity.email());
        profile.setFirstName(identity.firstName());
        profile.setLastName(identity.lastName());
        return ResponseEntity.ok(profile);
    }
}
