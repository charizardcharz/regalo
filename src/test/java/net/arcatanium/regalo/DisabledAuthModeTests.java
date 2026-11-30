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
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "regalo.auth.enabled=false"
})
@AutoConfigureMockMvc
class DisabledAuthModeTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private WishlistService wishlistService;

    @Test
    void apiWorksWithoutCredentialsWhenAuthDisabled() throws Exception {
        assertFalse(authService.isAuthEnabled());

        WishlistEntity created = wishlistService.createNewWishlist("Open LAN List");
        String wishlistId = created.getWishlistId().toString();

        try {
            mockMvc.perform(get("/api/v1/wishlist/" + wishlistId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Open LAN List"));
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }
}
