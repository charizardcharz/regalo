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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemKey;
import net.arcatanium.regalo.repository.WishlistItemRepository;
import net.arcatanium.regalo.repository.WishlistRepository;
import net.arcatanium.regalo.util.RegaloUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class WishlistService {
    private final WishlistRepository wishlistRepository;
    private final WishlistItemRepository wishlistItemRepository;

    @Autowired
    public WishlistService(WishlistRepository wishlistRepository, WishlistItemRepository wishlistItemRepository) {
        this.wishlistRepository = wishlistRepository;
        this.wishlistItemRepository = wishlistItemRepository;
    }

    public List<Wishlist> getAllWishlists() {
        List<WishlistEntity> wishlistEntityList = wishlistRepository.findAll();

        return wishlistEntityList.stream()
                .map(Wishlist::convertFromEntity)
                .toList();
    }

    public Optional<Wishlist> getWishlistById(String id) {
        log.debug("Searching for wishlist with id {}", id);
        UUID wishlistId = RegaloUtils.isValidUUID(id) ? UUID.fromString(id) : null;

        if (wishlistId != null){
            return wishlistRepository.findByWishlistId(wishlistId).map(Wishlist::convertFromEntity);
        } else{
            return Optional.empty();
        }
    }

    public Optional<WishlistEntity> saveWishlist(Wishlist wishlist) {
        if (StringUtils.hasLength(wishlist.getId()) && RegaloUtils.isValidUUID(wishlist.getId())) {
            if(!wishlistRepository.existsById(UUID.fromString(wishlist.getId()))) {
                log.warn("Wishlist with ID {} does not yet exist. Generating new ID.", wishlist.getId());
                wishlist.setId(null);
            } else {
                log.debug("Updating wishlist with id {}", wishlist.getId());
            }
        } else {
            log.debug("Saving new wishlist");
        }

        return Optional.of(wishlistRepository.saveAndFlush(Wishlist.convertToEntity(wishlist)));
    }

    /** Delete wishlist by ID
     * @param id Wishlist UUID as String
     * @return true if wishlist existed, false if wishlist did not exist
     */
    public boolean deleteWishlistById(String id) {
        UUID wishlistId = RegaloUtils.isValidUUID(id) ? UUID.fromString(id) : null;

        if (wishlistId != null && wishlistRepository.existsById(wishlistId)) {
            log.debug("Deleting wishlist with id {}", id);
            wishlistRepository.deleteById(wishlistId);
            return true;
        } else {
            return false;
        }
    }

    public WishlistEntity createNewWishlist() {
        log.debug("Creating new empty wishlist");
        WishlistEntity wishlistEntity = WishlistEntity.builder()
                .name("New Wishlist")
                .build();
        return wishlistRepository.saveAndFlush(wishlistEntity);
    }

    public void createNewWishlistItem(String wishlistId) {
        log.debug("Creating new empty wishlist item");
        Optional<WishlistEntity> wishlistEntityOptional = RegaloUtils.isValidUUID(wishlistId) ?
                wishlistRepository.findByWishlistId(UUID.fromString(wishlistId)) : Optional.empty();
        if (wishlistEntityOptional.isPresent()){
            Wishlist wishlist = Wishlist.convertFromEntity(wishlistEntityOptional.get());

            if (CollectionUtils.isEmpty(wishlist.getWishlistItems())){
                wishlist.setWishlistItems(List.of(WishlistItem.builder()
                        .number(1)
                        .wishlistId(UUID.fromString(wishlist.getId()))
                        .build()));
            } else {
                wishlist.getWishlistItems().add(WishlistItem.builder()
                        .number(wishlist.getWishlistItems().size() + 1)
                        .wishlistId(UUID.fromString(wishlist.getId()))
                        .build());
            }

            wishlistRepository.saveAndFlush(Wishlist.convertToEntity(wishlist));
        }
    }

    public void deleteWishlistItemByKey(String wishlistId, Integer sequenceNumber) {
        Optional<WishlistEntity> wishlistEntityOptional = RegaloUtils.isValidUUID(wishlistId) ?
                wishlistRepository.findByWishlistId(UUID.fromString(wishlistId)) : Optional.empty();


        if (wishlistEntityOptional.isPresent()) {
            WishlistItemKey wishlistItemKey = new WishlistItemKey(sequenceNumber, wishlistEntityOptional.get());

            wishlistItemRepository.deleteById(wishlistItemKey);
        }
    }
}
