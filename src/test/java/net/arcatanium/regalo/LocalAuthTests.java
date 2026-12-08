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

package net.arcatanium.regalo;

import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.model.jpa.UserEntity;
import net.arcatanium.regalo.repository.UserRepository;
import net.arcatanium.regalo.security.RegaloUserPrincipal;
import net.arcatanium.regalo.service.LocalUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "regalo.auth.local.enabled=true",
        "regalo.auth.local.registration-enabled=true",
        "regalo.auth.local.bootstrap-username=bootstrap_admin_test",
        "regalo.auth.local.bootstrap-password=SuperSecretPassword123!",
        "regalo.auth.local.bootstrap-display-name=Bootstrap Admin"
})
@AutoConfigureMockMvc
class LocalAuthTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LocalUserService localUserService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void bootstrapAdminCanSignInViaFormLogin() throws Exception {
        UserEntity admin = userRepository.findByUsernameIgnoreCase("bootstrap_admin_test").orElseThrow();
        try {
            assertEquals("Bootstrap Admin", admin.getPreferredName());
            assertNotEquals("SuperSecretPassword123!", admin.getPasswordHash());
            assertTrue(localUserService.hasLocalUsers());

            mockMvc.perform(post("/login")
                            .param("username", "bootstrap_admin_test")
                            .param("password", "SuperSecretPassword123!")
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/"));

            mockMvc.perform(post("/login")
                            .param("username", "bootstrap_admin_test")
                            .param("password", "wrong-password")
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login?error"));
        } finally {
            userRepository.deleteById(admin.getUserId());
        }
    }

    @Test
    void localRegistrationTiesAccountToEmailAndUsesPreferredNameOrFirstName() throws Exception {
        String emailWithPref = "alex." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String emailNoPref = "jordan." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";

        assertTrue(localUserService.findByEmailOrUsername(emailWithPref).isEmpty());

        User userWithPref = localUserService.registerUser(
                "Alexander", "Smith", "Alex", emailWithPref, "ValidPass123!");
        User userNoPref = localUserService.registerUser(
                "Jordan", "Lee", "   ", emailNoPref, "ValidPass123!");

        try {
            // Preferred name used when provided
            assertEquals(emailWithPref, userWithPref.getEmail());
            assertEquals("Alexander", userWithPref.getFirstName());
            assertEquals("Smith", userWithPref.getLastName());
            assertEquals("Alex", userWithPref.getPreferredName());
            assertEquals("Alex", RegaloUserPrincipal.resolvePreferredName(userWithPref));
            assertTrue(localUserService.findByEmailOrUsername(emailWithPref).isPresent());

            // First name used when preferred name is blank
            assertEquals("Jordan", userNoPref.getPreferredName());
            assertEquals("Jordan", userNoPref.getDisplayName());
            assertEquals("Jordan", RegaloUserPrincipal.resolvePreferredName(userNoPref));

            // Form login works by email
            mockMvc.perform(post("/login")
                            .param("username", emailWithPref)
                            .param("password", "ValidPass123!")
                            .with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/"));

            // Duplicate email rejected
            assertThrows(IllegalArgumentException.class,
                    () -> localUserService.registerUser("Other", "User", null, emailWithPref, "ValidPass123!"));

            // Validation checks
            assertThrows(IllegalArgumentException.class,
                    () -> localUserService.registerUser("", "User", null, "a@b.com", "ValidPass123!"));
            assertThrows(IllegalArgumentException.class,
                    () -> localUserService.registerUser("First", "", null, "a@b.com", "ValidPass123!"));
            assertThrows(IllegalArgumentException.class,
                    () -> localUserService.registerUser("First", "Last", null, "not-an-email", "ValidPass123!"));
            assertThrows(IllegalArgumentException.class,
                    () -> localUserService.registerUser("First", "Last", null, "short@example.com", "12345"));
        } finally {
            userRepository.deleteById(UUID.fromString(userWithPref.getUserId()));
            userRepository.deleteById(UUID.fromString(userNoPref.getUserId()));
        }
    }

    @Test
    void oauthUserRequiresVerifiedEmailLinksWhenVerifiedAndRejectsDisabledAccounts() {
        String oauthOnlyEmail = "oauth." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String linkedEmail = "linked." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String unverifiedEmail = "unverified." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";

        User oauthCreated = localUserService.findOrCreateOAuthUser(oauthOnlyEmail, true, "Gabrielle", "Ybanez");
        User localCreated = localUserService.registerUser(
                "Gabrielle", "Ybanez", "Gabby", linkedEmail, "ValidPass123!");

        try {
            // New OAuth sign-up uses First Name as Preferred Name
            assertEquals(oauthOnlyEmail, oauthCreated.getEmail());
            assertEquals("Gabrielle", oauthCreated.getPreferredName());
            assertEquals("USER", oauthCreated.getRole());

            // Unverified OAuth email is rejected for both existing accounts and new sign-ups
            OAuth2AuthenticationException linkRejected = assertThrows(
                    OAuth2AuthenticationException.class,
                    () -> localUserService.findOrCreateOAuthUser(linkedEmail, false, "Attacker", "Name"));
            assertEquals("unverified_email", linkRejected.getError().getErrorCode());

            OAuth2AuthenticationException newRejected = assertThrows(
                    OAuth2AuthenticationException.class,
                    () -> localUserService.findOrCreateOAuthUser(unverifiedEmail, false, "Unverified", "User"));
            assertEquals("unverified_email", newRejected.getError().getErrorCode());
            assertTrue(localUserService.findByEmailOrUsername(unverifiedEmail).isEmpty());

            // Verified OAuth sign-in with an existing local user's email links to the same account and keeps Preferred Name
            User linkedViaOAuth = localUserService.findOrCreateOAuthUser(linkedEmail, true, "Gabrielle", "Ybanez");
            assertEquals(localCreated.getUserId(), linkedViaOAuth.getUserId());
            assertEquals("Gabby", linkedViaOAuth.getPreferredName());

            // Disabled account cannot sign in via OAuth
            UserEntity disabledEntity = userRepository.findById(UUID.fromString(localCreated.getUserId())).orElseThrow();
            disabledEntity.setEnabled(false);
            userRepository.saveAndFlush(disabledEntity);

            OAuth2AuthenticationException disabledRejected = assertThrows(
                    OAuth2AuthenticationException.class,
                    () -> localUserService.findOrCreateOAuthUser(linkedEmail, true, "Gabrielle", "Ybanez"));
            assertEquals("account_disabled", disabledRejected.getError().getErrorCode());
        } finally {
            userRepository.deleteById(UUID.fromString(oauthCreated.getUserId()));
            userRepository.deleteById(UUID.fromString(localCreated.getUserId()));
        }
    }
}
