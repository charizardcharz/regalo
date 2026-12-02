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
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OAuthSecurityTests {

    @Test
    void extractorValidatesEmailVerifiedAcrossProviders() {
        OAuthAttributeExtractor.OAuthProfile googleVerified = OAuthAttributeExtractor.extract(
                Map.of("email", "user@example.com", "email_verified", true, "given_name", "Alex"),
                "google");
        assertTrue(googleVerified.emailVerified());
        assertEquals("Alex", googleVerified.firstName());

        OAuthAttributeExtractor.OAuthProfile googleUnverified = OAuthAttributeExtractor.extract(
                Map.of("email", "user@example.com", "email_verified", false, "given_name", "Alex"),
                "google");
        assertFalse(googleUnverified.emailVerified());

        OAuthAttributeExtractor.OAuthProfile appleStringVerified = OAuthAttributeExtractor.extract(
                Map.of("email", "user@example.com", "email_verified", "true", "name", "Alex Smith"),
                "apple");
        assertTrue(appleStringVerified.emailVerified());
        assertEquals("Alex", appleStringVerified.firstName());
        assertEquals("Smith", appleStringVerified.lastName());

        OAuthAttributeExtractor.OAuthProfile appleMissingVerified = OAuthAttributeExtractor.extract(
                Map.of("email", "user@example.com"),
                "apple");
        assertFalse(appleMissingVerified.emailVerified());

        OAuthAttributeExtractor.OAuthProfile facebookWithEmail = OAuthAttributeExtractor.extract(
                Map.of("email", "fb@example.com", "first_name", "Sam", "last_name", "Lee"),
                "facebook");
        assertTrue(facebookWithEmail.emailVerified());

        OAuthAttributeExtractor.OAuthProfile facebookWithoutEmail = OAuthAttributeExtractor.extract(
                Map.of("first_name", "Sam"),
                "facebook");
        assertFalse(facebookWithoutEmail.emailVerified());

        OAuthAttributeExtractor.OAuthProfile unknownProviderWithoutClaim = OAuthAttributeExtractor.extract(
                Map.of("email", "other@example.com"),
                "custom-oauth");
        assertFalse(unknownProviderWithoutClaim.emailVerified());
    }

    @Test
    void oauthAndOidcPrincipalsMapApplicationRolesInsteadOfProviderAuthorities() {
        User adminUser = User.builder()
                .userId(UUID.randomUUID().toString())
                .email("admin@example.com")
                .preferredName("Admin")
                .role("ADMIN")
                .enabled(true)
                .build();

        User regularUser = User.builder()
                .userId(UUID.randomUUID().toString())
                .email("member@example.com")
                .preferredName("Member")
                .role("USER")
                .enabled(true)
                .build();

        DefaultOAuth2User oauthDelegate = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("OAUTH2_USER")),
                Map.of("email", "admin@example.com"),
                "email");
        RegaloOAuth2User oauthAdmin = new RegaloOAuth2User(oauthDelegate, adminUser);
        Set<String> oauthAdminRoles = oauthAdmin.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        assertEquals(Set.of("ROLE_ADMIN", "ROLE_USER"), oauthAdminRoles);

        OidcIdToken idToken = new OidcIdToken(
                "token",
                Instant.now(),
                Instant.now().plusSeconds(60),
                Map.of("sub", "12345", "email", "member@example.com"));
        DefaultOidcUser oidcDelegate = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")),
                idToken);
        RegaloOidcUser oidcMember = new RegaloOidcUser(oidcDelegate, regularUser);
        Set<String> oidcMemberRoles = oidcMember.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        assertEquals(Set.of("ROLE_USER"), oidcMemberRoles);
    }
}
