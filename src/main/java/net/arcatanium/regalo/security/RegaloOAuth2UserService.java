/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import net.arcatanium.regalo.model.jpa.UserEntity;
import net.arcatanium.regalo.service.LocalUserService;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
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
        OAuthAttributeExtractor.OAuthProfile profile = OAuthAttributeExtractor.extract(oauth2User.getAttributes());
        UserEntity user = localUserService.findOrCreateOAuthUser(
                profile.email(),
                profile.firstName(),
                profile.lastName());
        return new RegaloOAuth2User(oauth2User, user);
    }
}
