/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo;

import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.service.WishlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "regalo.auth.dev.enabled=true"
})
@AutoConfigureMockMvc
class DevAuthConfigTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private WishlistService wishlistService;

    @Test
    void devLoginWorksWhenEnabledViaConfigProperty() throws Exception {
        assertTrue(authService.isDevAuthEnabled());

        MvcResult loginResult = mockMvc.perform(post("/dev-login")
                        .param("username", "Config Dev User")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        WishlistEntity created = wishlistService.createNewWishlist("Dev Session List");
        String wishlistId = created.getWishlistId().toString();

        try {
            mockMvc.perform(get("/api/v1/wishlist/" + wishlistId).session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Dev Session List"));
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }
}
