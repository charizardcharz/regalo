/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.service;

import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.mapper.WishlistMapper;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemKey;
import net.arcatanium.regalo.repository.WishlistItemRepository;
import net.arcatanium.regalo.repository.WishlistRepository;
import net.arcatanium.regalo.util.RegaloUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class WishlistService {
    private final WishlistRepository wishlistRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final WishlistMapper wishlistMapper;

    @Autowired
    public WishlistService(WishlistRepository wishlistRepository, WishlistItemRepository wishlistItemRepository, WishlistMapper wishlistMapper) {
        this.wishlistRepository = wishlistRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.wishlistMapper = wishlistMapper;
    }

    @Transactional(readOnly = true)
    public List<Wishlist> getAllWishlists() {
        List<WishlistEntity> wishlistEntityList = wishlistRepository.findAll();

        return wishlistEntityList.stream()
                .map(wishlistMapper::entityToModel)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<Wishlist> getWishlistById(String id) {
        log.debug("Searching for wishlist with id {}", id);
        UUID wishlistId = RegaloUtils.isValidUUID(id) ? UUID.fromString(id) : null;

        if (wishlistId != null){
            return wishlistRepository.findByWishlistId(wishlistId).map(wishlistMapper::entityToModel);
        } else{
            return Optional.empty();
        }
    }

    @Transactional
    public Optional<WishlistEntity> saveWishlist(Wishlist wishlist) {
        if (StringUtils.isNotBlank(wishlist.getId()) && RegaloUtils.isValidUUID(wishlist.getId())) {
            if(!wishlistRepository.existsById(UUID.fromString(wishlist.getId()))) {
                log.warn("Wishlist with ID {} does not yet exist. Generating new ID.", wishlist.getId());
                wishlist.setId(null);
            } else {
                log.debug("Updating wishlist with id {}", wishlist.getId());
            }
        } else {
            log.debug("Saving new wishlist");
        }

        return Optional.of(wishlistRepository.saveAndFlush(wishlistMapper.modelToEntity(wishlist)));
    }

    /** Delete wishlist by ID
     * @param id Wishlist UUID as String
     * @return true if wishlist existed, false if wishlist did not exist
     */
    @Transactional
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

    @Transactional
    public WishlistEntity createNewWishlist() {
        log.debug("Creating new empty wishlist");
        WishlistEntity wishlistEntity = WishlistEntity.builder()
                .name("New Wishlist")
                .build();
        return wishlistRepository.saveAndFlush(wishlistEntity);
    }

    @Transactional
    public void createNewWishlistItem(String wishlistId) {
        log.debug("Creating new empty wishlist item");
        Optional<WishlistEntity> wishlistEntityOptional = RegaloUtils.isValidUUID(wishlistId) ?
                wishlistRepository.findByWishlistId(UUID.fromString(wishlistId)) : Optional.empty();
        if (wishlistEntityOptional.isPresent()){
            Wishlist wishlist = wishlistMapper.entityToModel(wishlistEntityOptional.get());

            if (CollectionUtils.isEmpty(wishlist.getWishlistItems())){
                wishlist.setWishlistItems(new ArrayList<>(List.of(WishlistItem.builder()
                        .number(1)
                        .wishlistId(UUID.fromString(wishlist.getId()))
                        .build())));
            } else {
                int nextSequenceNumber = wishlist.getWishlistItems().stream()
                        .mapToInt(WishlistItem::getNumber)
                        .max()
                        .orElse(0) + 1;
                wishlist.getWishlistItems().add(WishlistItem.builder()
                        .number(nextSequenceNumber)
                        .wishlistId(UUID.fromString(wishlist.getId()))
                        .build());
            }

            wishlistRepository.saveAndFlush(wishlistMapper.modelToEntity(wishlist));
        }
    }

    @Transactional
    public void deleteWishlistItemByKey(String wishlistId, Integer sequenceNumber) {
        Optional<WishlistEntity> wishlistEntityOptional = RegaloUtils.isValidUUID(wishlistId) ?
                wishlistRepository.findByWishlistId(UUID.fromString(wishlistId)) : Optional.empty();

        if (wishlistEntityOptional.isPresent()) {
            WishlistEntity wishlistEntity = wishlistEntityOptional.get();
            WishlistItemKey wishlistItemKey = new WishlistItemKey(sequenceNumber, wishlistEntity);

            if (wishlistItemRepository.existsById(wishlistItemKey)) {
                wishlistItemRepository.deleteById(wishlistItemKey);
                wishlistItemRepository.flush();
                wishlistItemRepository.decrementSequencesAfter(wishlistEntity.getWishlistId(), sequenceNumber);
            }
        }
    }
}
