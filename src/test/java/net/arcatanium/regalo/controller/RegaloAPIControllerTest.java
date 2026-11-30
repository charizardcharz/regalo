/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.WishlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RegaloAPIControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WishlistService wishlistService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testV1WishlistLifecycle() throws Exception {
        // 1. Create a wishlist via POST /api/v1/wishlist/save
        Wishlist createPayload = Wishlist.builder()
                .name("Holiday Wishlist")
                .build();

        String responseContent = mockMvc.perform(post("/api/v1/wishlist/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Holiday Wishlist"))
                .andExpect(jsonPath("$.wishlistId").exists())
                .andReturn().getResponse().getContentAsString();

        WishlistEntity createdEntity = objectMapper.readValue(responseContent, WishlistEntity.class);
        String wishlistId = createdEntity.getWishlistId().toString();

        // 2. Fetch via GET /api/v1/wishlist/{wishlistId}
        mockMvc.perform(get("/api/v1/wishlist/" + wishlistId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(wishlistId))
                .andExpect(jsonPath("$.name").value("Holiday Wishlist"));

        // 3. Update via PUT /api/v1/wishlist/{wishlistId}/update
        Wishlist updatePayload = Wishlist.builder()
                .name("Updated Holiday Wishlist")
                .build();

        mockMvc.perform(put("/api/v1/wishlist/" + wishlistId + "/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wishlistId").value(wishlistId))
                .andExpect(jsonPath("$.name").value("Updated Holiday Wishlist"));

        // 4. Verify in GET all wishlists
        mockMvc.perform(get("/api/v1/wishlists"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Updated Holiday Wishlist")));

        // 5. Test standard DELETE /api/v1/wishlist/{wishlistId}
        mockMvc.perform(delete("/api/v1/wishlist/" + wishlistId))
                .andExpect(status().isNoContent());

        // 6. Verify 404 after deletion
        mockMvc.perform(get("/api/v1/wishlist/" + wishlistId))
                .andExpect(status().isNotFound());
    }

    @Test
    void testV1LegacyDeleteEndpoint() throws Exception {
        WishlistEntity entity = wishlistService.createNewWishlist();
        String wishlistId = entity.getWishlistId().toString();

        // Test GET /api/v1/wishlist/{wishlistId}/delete backward compatibility
        mockMvc.perform(get("/api/v1/wishlist/" + wishlistId + "/delete"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Successfully deleted wishlist")));

        // Deleting again should return 404
        mockMvc.perform(get("/api/v1/wishlist/" + wishlistId + "/delete"))
                .andExpect(status().isNotFound());
    }
}
