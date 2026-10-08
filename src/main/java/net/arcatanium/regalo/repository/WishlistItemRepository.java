/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.repository;

import net.arcatanium.regalo.model.jpa.WishlistItemEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface WishlistItemRepository extends JpaRepository<WishlistItemEntity, WishlistItemKey> {
    @Query(value = "SELECT * FROM " + WishlistItemEntity.WISHLIST_ITEM_TABLE_NAME + " WHERE WISHLIST_ID = :wishlistId", nativeQuery = true)
    List<WishlistItemEntity> findByWishlistId(UUID wishlistId);

    @Modifying
    @Query("UPDATE WishlistItemEntity w SET w.sequenceNumber = w.sequenceNumber - 1 WHERE w.wishlistEntity.wishlistId = :wishlistId AND w.sequenceNumber > :sequenceNumber")
    void decrementSequencesAfter(@Param("wishlistId") UUID wishlistId, @Param("sequenceNumber") Integer sequenceNumber);
}