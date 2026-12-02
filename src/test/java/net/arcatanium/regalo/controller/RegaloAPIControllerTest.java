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

package net.arcatanium.regalo.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.WishlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "api-tester", roles = {"USER", "API"})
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

    @Test
    void testOptimisticLockConflictAndPartialUpdatePreservesItems() throws Exception {
        WishlistEntity entity = wishlistService.createNewWishlist();
        String wishlistId = entity.getWishlistId().toString();

        try {
            mockMvc.perform(post("/api/v1/wishlist/" + wishlistId + "/item")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(WishlistItem.builder()
                                    .name("Kept Item")
                                    .build())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.number").value(1));

            // Stale version 0 (DB is now at version 1) -> 409 Conflict
            Wishlist stalePayload = Wishlist.builder()
                    .name("Conflicting Name")
                    .version(0)
                    .build();

            mockMvc.perform(put("/api/v1/wishlist/" + wishlistId + "/update")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(stalePayload)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value(409));

            // Update omitting wishlistItems (null) preserves existing items
            Wishlist nullItemsUpdate = Wishlist.builder()
                    .name("Renamed Only")
                    .version(1)
                    .build();

            mockMvc.perform(put("/api/v1/wishlist/" + wishlistId + "/update")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(nullItemsUpdate)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(2))
                    .andExpect(jsonPath("$.wishlistItemEntityList", hasSize(1)));

            // Update with explicit empty array [] clears items
            Wishlist clearItemsUpdate = Wishlist.builder()
                    .name("Cleared Items")
                    .version(2)
                    .wishlistItems(List.of())
                    .build();

            mockMvc.perform(put("/api/v1/wishlist/" + wishlistId + "/update")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(clearItemsUpdate)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(3))
                    .andExpect(jsonPath("$.wishlistItemEntityList", hasSize(0)));
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }

    @Test
    void testGranularItemRestLifecycleAndNotFoundHandling() throws Exception {
        WishlistEntity entity = wishlistService.createNewWishlist();
        String wishlistId = entity.getWishlistId().toString();
        String missingId = UUID.randomUUID().toString();

        try {
            // Add two items via POST /item
            mockMvc.perform(post("/api/v1/wishlist/" + wishlistId + "/item")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(WishlistItem.builder()
                                    .name("First Gift")
                                    .description("Original desc")
                                    .url("https://example.com/1")
                                    .build())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.number").value(1))
                    .andExpect(jsonPath("$.name").value("First Gift"));

            mockMvc.perform(post("/api/v1/wishlist/" + wishlistId + "/item")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(WishlistItem.builder()
                                    .name("Second Gift")
                                    .build())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.number").value(2));

            // Update item 1 via PUT /item/1
            mockMvc.perform(put("/api/v1/wishlist/" + wishlistId + "/item/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(WishlistItem.builder()
                                    .name("Updated First Gift")
                                    .description("New desc")
                                    .url("https://example.com/1-new")
                                    .build())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.number").value(1))
                    .andExpect(jsonPath("$.name").value("Updated First Gift"))
                    .andExpect(jsonPath("$.description").value("New desc"));

            // Move item 2 UP -> Second Gift becomes #1, Updated First Gift becomes #2; version bumps 3 -> 4
            mockMvc.perform(post("/api/v1/wishlist/" + wishlistId + "/item/2/move")
                            .param("direction", "UP"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(4))
                    .andExpect(jsonPath("$.wishlistItems", hasSize(2)))
                    .andExpect(jsonPath("$.wishlistItems[0].number").value(1))
                    .andExpect(jsonPath("$.wishlistItems[0].name").value("Second Gift"))
                    .andExpect(jsonPath("$.wishlistItems[1].number").value(2))
                    .andExpect(jsonPath("$.wishlistItems[1].name").value("Updated First Gift"));

            // Delete item 1 via DELETE /item/1 -> Updated First Gift renumbers to #1
            mockMvc.perform(delete("/api/v1/wishlist/" + wishlistId + "/item/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/v1/wishlist/" + wishlistId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(5))
                    .andExpect(jsonPath("$.wishlistItems", hasSize(1)))
                    .andExpect(jsonPath("$.wishlistItems[0].number").value(1))
                    .andExpect(jsonPath("$.wishlistItems[0].name").value("Updated First Gift"));

            // 404 cases for missing wishlists or items
            mockMvc.perform(post("/api/v1/wishlist/" + missingId + "/item")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(WishlistItem.builder().name("X").build())))
                    .andExpect(status().isNotFound());

            mockMvc.perform(put("/api/v1/wishlist/" + wishlistId + "/item/99")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(WishlistItem.builder().name("X").build())))
                    .andExpect(status().isNotFound());

            mockMvc.perform(post("/api/v1/wishlist/" + wishlistId + "/item/99/move")
                            .param("direction", "UP"))
                    .andExpect(status().isNotFound());

            mockMvc.perform(delete("/api/v1/wishlist/" + wishlistId + "/item/99"))
                    .andExpect(status().isNotFound());
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }
}
