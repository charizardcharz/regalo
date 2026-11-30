/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo;

import net.arcatanium.regalo.model.jpa.UserEntity;
import net.arcatanium.regalo.repository.UserRepository;
import net.arcatanium.regalo.security.RegaloUserPrincipal;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.service.AuthService.LocalAccountLookupStatus;
import net.arcatanium.regalo.service.LocalUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
    private AuthService authService;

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

        assertEquals(LocalAccountLookupStatus.NOT_FOUND, authService.lookupAccount(emailWithPref));

        UserEntity userWithPref = localUserService.registerUser(
                "Alexander", "Smith", "Alex", emailWithPref, "ValidPass123!");
        UserEntity userNoPref = localUserService.registerUser(
                "Jordan", "Lee", "   ", emailNoPref, "ValidPass123!");

        try {
            // Preferred name used when provided
            assertEquals(emailWithPref, userWithPref.getEmail());
            assertEquals("Alexander", userWithPref.getFirstName());
            assertEquals("Smith", userWithPref.getLastName());
            assertEquals("Alex", userWithPref.getPreferredName());
            assertEquals("Alex", new RegaloUserPrincipal(userWithPref).getPreferredName());
            assertEquals(LocalAccountLookupStatus.LOCAL_PASSWORD_ACCOUNT, authService.lookupAccount(emailWithPref));

            // First name used when preferred name is blank
            assertEquals("Jordan", userNoPref.getPreferredName());
            assertEquals("Jordan", userNoPref.getDisplayName());
            assertEquals("Jordan", new RegaloUserPrincipal(userNoPref).getPreferredName());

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
            userRepository.deleteById(userWithPref.getUserId());
            userRepository.deleteById(userNoPref.getUserId());
        }
    }

    @Test
    void oauthUserUsesFirstNameAndLinksToExistingAccountByEmail() {
        String oauthOnlyEmail = "oauth." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String linkedEmail = "linked." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";

        UserEntity oauthCreated = localUserService.findOrCreateOAuthUser(oauthOnlyEmail, "Gabrielle", "Ybanez");
        UserEntity localCreated = localUserService.registerUser(
                "Gabrielle", "Ybanez", "Gabby", linkedEmail, "ValidPass123!");

        try {
            // New OAuth sign-up uses First Name as Preferred Name
            assertEquals(oauthOnlyEmail, oauthCreated.getEmail());
            assertEquals("Gabrielle", oauthCreated.getPreferredName());
            assertEquals(LocalAccountLookupStatus.OAUTH_ONLY_ACCOUNT, authService.lookupAccount(oauthOnlyEmail));

            // OAuth sign-in with an existing local user's email links to the same account and keeps Preferred Name
            UserEntity linkedViaOAuth = localUserService.findOrCreateOAuthUser(linkedEmail, "Gabrielle", "Ybanez");
            assertEquals(localCreated.getUserId(), linkedViaOAuth.getUserId());
            assertEquals("Gabby", linkedViaOAuth.getPreferredName());
        } finally {
            userRepository.deleteById(oauthCreated.getUserId());
            userRepository.deleteById(localCreated.getUserId());
        }
    }
}
