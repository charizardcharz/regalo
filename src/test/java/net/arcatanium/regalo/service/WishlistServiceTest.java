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

package net.arcatanium.regalo.service;

import net.arcatanium.regalo.model.MoveDirection;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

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

    @Test
    void testOptimisticLockingAndNullItemsPreservation() {
        WishlistEntity entity = wishlistService.createNewWishlist();
        String wishlistId = entity.getWishlistId().toString();
        assertEquals(0, entity.getVersion());

        try {
            // Add item increments version: 0 -> 1
            Optional<WishlistItem> added = wishlistService.addWishlistItem(wishlistId, WishlistItem.builder()
                    .name("Item One")
                    .description("Desc One")
                    .url("https://example.com/1")
                    .build());
            assertTrue(added.isPresent());
            assertEquals(1, wishlistService.getWishlistById(wishlistId).orElseThrow().getVersion());

            // Update item increments version: 1 -> 2
            Optional<WishlistItem> updatedItem = wishlistService.updateWishlistItem(wishlistId, 1, WishlistItem.builder()
                    .name("Item One Updated")
                    .description("Desc Updated")
                    .url("https://example.com/1u")
                    .build());
            assertTrue(updatedItem.isPresent());
            assertEquals("Item One Updated", updatedItem.get().getName());
            assertEquals(2, wishlistService.getWishlistById(wishlistId).orElseThrow().getVersion());

            // Save with matching version & null wishlistItems preserves items and bumps version: 2 -> 3
            Wishlist partialUpdate = Wishlist.builder()
                    .id(wishlistId)
                    .name("Renamed Wishlist")
                    .version(2)
                    .wishlistItems(null)
                    .build();
            WishlistEntity saved = wishlistService.saveWishlist(partialUpdate).orElseThrow();
            assertEquals(3, saved.getVersion());

            Wishlist fetched = wishlistService.getWishlistById(wishlistId).orElseThrow();
            assertEquals("Renamed Wishlist", fetched.getName());
            assertEquals(1, fetched.getWishlistItems().size());
            assertEquals("Item One Updated", fetched.getWishlistItems().getFirst().getName());

            // Stale version fails with ObjectOptimisticLockingFailureException
            Wishlist staleUpdate = Wishlist.builder()
                    .id(wishlistId)
                    .name("Stale Write")
                    .version(1)
                    .build();
            assertThrows(ObjectOptimisticLockingFailureException.class,
                    () -> wishlistService.saveWishlist(staleUpdate));

            // Null version succeeds for legacy v1 compatibility and preserves/clears items properly
            Wishlist legacyUpdate = Wishlist.builder()
                    .id(wishlistId)
                    .name("Legacy v1 Write")
                    .version(null)
                    .wishlistItems(List.of())
                    .build();
            WishlistEntity legacySaved = wishlistService.saveWishlist(legacyUpdate).orElseThrow();
            assertEquals(4, legacySaved.getVersion());
            assertTrue(wishlistService.getWishlistById(wishlistId).orElseThrow().getWishlistItems().isEmpty());
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }

    @Test
    void testReorderingAndDeleteAfterReorder() {
        WishlistEntity entity = wishlistService.createNewWishlist();
        String wishlistId = entity.getWishlistId().toString();

        try {
            wishlistService.addWishlistItem(wishlistId, WishlistItem.builder()
                    .name("A").description("Desc A").url("https://example.com/a").build());
            wishlistService.addWishlistItem(wishlistId, WishlistItem.builder()
                    .name("B").description("Desc B").url("https://example.com/b").build());
            wishlistService.addWishlistItem(wishlistId, WishlistItem.builder()
                    .name("C").description("Desc C").url("https://example.com/c").build());

            Integer versionBeforeMove = wishlistService.getWishlistById(wishlistId).orElseThrow().getVersion();

            // Move item 3 UP -> [A(1), C(2), B(3)]
            assertTrue(wishlistService.moveWishlistItem(wishlistId, 3, MoveDirection.UP));
            Wishlist afterMove = wishlistService.getWishlistById(wishlistId).orElseThrow();
            assertEquals(versionBeforeMove + 1, afterMove.getVersion());
            List<WishlistItem> movedItems = afterMove.getWishlistItems();
            assertEquals(List.of("A", "C", "B"), movedItems.stream().map(WishlistItem::getName).toList());
            assertEquals(List.of(1, 2, 3), movedItems.stream().map(WishlistItem::getNumber).toList());
            assertEquals("Desc C", movedItems.get(1).getDescription());
            assertEquals("https://example.com/c", movedItems.get(1).getUrl());

            // Boundary moves are safe no-ops without bumping version
            Integer versionAtBoundary = afterMove.getVersion();
            assertTrue(wishlistService.moveWishlistItem(wishlistId, 1, MoveDirection.UP));
            assertTrue(wishlistService.moveWishlistItem(wishlistId, 3, MoveDirection.DOWN));
            Wishlist afterBoundary = wishlistService.getWishlistById(wishlistId).orElseThrow();
            assertEquals(versionAtBoundary, afterBoundary.getVersion());
            assertEquals(List.of("A", "C", "B"),
                    afterBoundary.getWishlistItems().stream().map(WishlistItem::getName).toList());

            // Delete item 1 AFTER reordering -> SQLite two-pass negation shifts cleanly to [C(1), B(2)]
            assertTrue(wishlistService.deleteWishlistItemByKey(wishlistId, 1));
            Wishlist afterDelete = wishlistService.getWishlistById(wishlistId).orElseThrow();
            assertEquals(versionAtBoundary + 1, afterDelete.getVersion());
            List<WishlistItem> remainingItems = afterDelete.getWishlistItems();
            assertEquals(2, remainingItems.size());
            assertEquals(1, remainingItems.get(0).getNumber());
            assertEquals("C", remainingItems.get(0).getName());
            assertEquals(2, remainingItems.get(1).getNumber());
            assertEquals("B", remainingItems.get(1).getName());
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }

    @Test
    void testCreateNamedWishlistAndRenameWithOptimisticLocking() {
        WishlistEntity entity = wishlistService.createNewWishlist("  Birthday Ideas  ");
        String wishlistId = entity.getWishlistId().toString();

        try {
            Wishlist created = wishlistService.getWishlistById(wishlistId).orElseThrow();
            assertEquals("Birthday Ideas", created.getName());
            Integer initialVersion = created.getVersion();

            assertTrue(wishlistService.renameWishlist(wishlistId, "  Updated Birthday  ", initialVersion));
            Wishlist renamed = wishlistService.getWishlistById(wishlistId).orElseThrow();
            assertEquals("Updated Birthday", renamed.getName());
            assertEquals(initialVersion + 1, renamed.getVersion());

            // Stale version should fail with optimistic locking conflict
            assertThrows(ObjectOptimisticLockingFailureException.class,
                    () -> wishlistService.renameWishlist(wishlistId, "Stale Rename", initialVersion));

            // Blank name returns false without changing anything
            assertFalse(wishlistService.renameWishlist(wishlistId, "   ", renamed.getVersion()));
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }

    @Test
    void testStarredItemPersistsAcrossMoveUpdateAndDelete() {
        WishlistEntity entity = wishlistService.createNewWishlist("Star Test");
        String wishlistId = entity.getWishlistId().toString();

        try {
            wishlistService.addWishlistItem(wishlistId, WishlistItem.builder().name("A").build());
            wishlistService.addWishlistItem(wishlistId, WishlistItem.builder().name("B").build());
            wishlistService.addWishlistItem(wishlistId, WishlistItem.builder().name("C").build());

            Integer versionBeforeStar = wishlistService.getWishlistById(wishlistId).orElseThrow().getVersion();

            // Star item 3 (C)
            WishlistItem starred = wishlistService.toggleWishlistItemStar(wishlistId, 3).orElseThrow();
            assertTrue(Boolean.TRUE.equals(starred.getStarred()));
            assertEquals(versionBeforeStar + 1,
                    wishlistService.getWishlistById(wishlistId).orElseThrow().getVersion());

            // Move C up to position 2 -> star follows C to position 2
            assertTrue(wishlistService.moveWishlistItem(wishlistId, 3, MoveDirection.UP));
            List<WishlistItem> afterMove = wishlistService.getWishlistById(wishlistId).orElseThrow().getWishlistItems();
            assertEquals(List.of("A", "C", "B"), afterMove.stream().map(WishlistItem::getName).toList());
            assertFalse(Boolean.TRUE.equals(afterMove.get(0).getStarred()));
            assertTrue(Boolean.TRUE.equals(afterMove.get(1).getStarred()));
            assertFalse(Boolean.TRUE.equals(afterMove.get(2).getStarred()));

            // Updating item C without specifying starred preserves the star
            wishlistService.updateWishlistItem(wishlistId, 2, WishlistItem.builder()
                    .name("C Updated")
                    .description("Still starred")
                    .build());
            WishlistItem updatedC = wishlistService.getWishlistById(wishlistId).orElseThrow().getWishlistItems().get(1);
            assertEquals("C Updated", updatedC.getName());
            assertTrue(Boolean.TRUE.equals(updatedC.getStarred()));

            // Deleting item 1 (A) shifts C to position 1 while keeping its star
            assertTrue(wishlistService.deleteWishlistItemByKey(wishlistId, 1));
            List<WishlistItem> afterDelete = wishlistService.getWishlistById(wishlistId).orElseThrow().getWishlistItems();
            assertEquals(2, afterDelete.size());
            assertEquals("C Updated", afterDelete.get(0).getName());
            assertTrue(Boolean.TRUE.equals(afterDelete.get(0).getStarred()));
            assertEquals("B", afterDelete.get(1).getName());
            assertFalse(Boolean.TRUE.equals(afterDelete.get(1).getStarred()));

            // Toggling star off persists false
            WishlistItem unstarred = wishlistService.toggleWishlistItemStar(wishlistId, 1).orElseThrow();
            assertFalse(Boolean.TRUE.equals(unstarred.getStarred()));
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }
}
