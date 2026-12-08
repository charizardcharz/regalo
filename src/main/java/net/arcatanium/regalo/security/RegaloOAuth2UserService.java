/*
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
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
