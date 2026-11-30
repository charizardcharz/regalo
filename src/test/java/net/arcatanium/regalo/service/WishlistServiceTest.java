/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.service;

import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class WishlistServiceTest {

    @Autowired
    private WishlistService wishlistService;

    @Test
    void testCreateWishlistAndItemsWithRenumbering() {
        // Create wishlist
        WishlistEntity entity = wishlistService.createNewWishlist();
        assertNotNull(entity.getWishlistId());
        String wishlistId = entity.getWishlistId().toString();

        // Add 3 items
        wishlistService.createNewWishlistItem(wishlistId);
        wishlistService.createNewWishlistItem(wishlistId);
        wishlistService.createNewWishlistItem(wishlistId);

        Optional<Wishlist> wishlistOpt = wishlistService.getWishlistById(wishlistId);
        assertTrue(wishlistOpt.isPresent());
        List<WishlistItem> items = wishlistOpt.get().getWishlistItems();
        assertEquals(3, items.size());
        assertEquals(1, items.get(0).getNumber());
        assertEquals(2, items.get(1).getNumber());
        assertEquals(3, items.get(2).getNumber());

        // Delete middle item (sequence 2)
        wishlistService.deleteWishlistItemByKey(wishlistId, 2);

        // Verify remaining items are renumbered contiguously: [1, 2]
        Optional<Wishlist> updatedWishlistOpt = wishlistService.getWishlistById(wishlistId);
        assertTrue(updatedWishlistOpt.isPresent());
        List<WishlistItem> updatedItems = updatedWishlistOpt.get().getWishlistItems();
        assertEquals(2, updatedItems.size());
        assertEquals(1, updatedItems.get(0).getNumber());
        assertEquals(2, updatedItems.get(1).getNumber());

        // Add another item and ensure no collision occurs (next should be sequence 3)
        wishlistService.createNewWishlistItem(wishlistId);
        Optional<Wishlist> finalWishlistOpt = wishlistService.getWishlistById(wishlistId);
        assertTrue(finalWishlistOpt.isPresent());
        List<WishlistItem> finalItems = finalWishlistOpt.get().getWishlistItems();
        assertEquals(3, finalItems.size());
        assertEquals(1, finalItems.get(0).getNumber());
        assertEquals(2, finalItems.get(1).getNumber());
        assertEquals(3, finalItems.get(2).getNumber());

        // Cleanup
        boolean deleted = wishlistService.deleteWishlistById(wishlistId);
        assertTrue(deleted);
    }

    @Test
    void testDeleteNonExistentWishlistReturnsFalse() {
        assertFalse(wishlistService.deleteWishlistById("invalid-uuid"));
        assertFalse(wishlistService.deleteWishlistById(null));
    }
}
