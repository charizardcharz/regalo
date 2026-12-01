/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.service.LocalUserService;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service
public class RegaloOAuth2UserService extends DefaultOAuth2UserService {

    private final LocalUserService localUserService;

    public RegaloOAuth2UserService(LocalUserService localUserService) {
        this.localUserService = localUserService;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oauth2User = super.loadUser(userRequest);
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        OAuthAttributeExtractor.OAuthProfile profile =
                OAuthAttributeExtractor.extract(oauth2User.getAttributes(), registrationId);
        User user = localUserService.findOrCreateOAuthUser(
                profile.email(),
                profile.emailVerified(),
                profile.firstName(),
                profile.lastName());
        if (Boolean.FALSE.equals(user.getEnabled())) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("account_disabled", "This account has been disabled", null));
        }
        return new RegaloOAuth2User(oauth2User, user);
    }
}
