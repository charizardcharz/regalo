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

    @Query("SELECT COALESCE(MAX(w.sequenceNumber), 0) FROM WishlistItemEntity w WHERE w.wishlistEntity.wishlistId = :wishlistId")
    int findMaxSequenceNumberByWishlistId(@Param("wishlistId") UUID wishlistId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM WishlistItemEntity w WHERE w.wishlistEntity.wishlistId = :wishlistId AND w.sequenceNumber = :sequenceNumber")
    int deleteByWishlistIdAndSequenceNumber(@Param("wishlistId") UUID wishlistId, @Param("sequenceNumber") Integer sequenceNumber);

    /**
     * Two-pass negation avoids SQLite composite PK collisions when row physical order differs
     * from sequence order (e.g. after reordering items) during a bulk sequence decrement.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE WishlistItemEntity w SET w.sequenceNumber = -(w.sequenceNumber - 1) WHERE w.wishlistEntity.wishlistId = :wishlistId AND w.sequenceNumber > :sequenceNumber")
    void negateAndDecrementSequencesAfter(@Param("wishlistId") UUID wishlistId, @Param("sequenceNumber") Integer sequenceNumber);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE WishlistItemEntity w SET w.sequenceNumber = -w.sequenceNumber WHERE w.wishlistEntity.wishlistId = :wishlistId AND w.sequenceNumber < 0")
    void restoreNegatedSequences(@Param("wishlistId") UUID wishlistId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE WishlistItemEntity w SET w.sequenceNumber = :newSequence WHERE w.wishlistEntity.wishlistId = :wishlistId AND w.sequenceNumber = :oldSequence")
    int updateSequenceNumber(@Param("wishlistId") UUID wishlistId, @Param("oldSequence") Integer oldSequence, @Param("newSequence") Integer newSequence);
}