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