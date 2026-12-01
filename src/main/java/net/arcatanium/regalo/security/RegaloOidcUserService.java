/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.service.LocalUserService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class RegaloOidcUserService extends OidcUserService {

    private final LocalUserService localUserService;

    public RegaloOidcUserService(LocalUserService localUserService) {
        this.localUserService = localUserService;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        OAuthAttributeExtractor.OAuthProfile profile =
                OAuthAttributeExtractor.extract(oidcUser.getAttributes(), registrationId);
        User user = localUserService.findOrCreateOAuthUser(
                profile.email(),
                profile.emailVerified(),
                profile.firstName(),
                profile.lastName());
        if (Boolean.FALSE.equals(user.getEnabled())) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("account_disabled", "This account has been disabled", null));
        }
        return new RegaloOidcUser(oidcUser, user);
    }
}
