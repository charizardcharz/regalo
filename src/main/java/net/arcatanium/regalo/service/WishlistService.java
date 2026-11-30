/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.mapper.WishlistItemMapper;
import net.arcatanium.regalo.mapper.WishlistMapper;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemKey;
import net.arcatanium.regalo.repository.WishlistItemRepository;
import net.arcatanium.regalo.repository.WishlistRepository;
import net.arcatanium.regalo.util.RegaloUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class WishlistService {
    private final WishlistRepository wishlistRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final WishlistMapper wishlistMapper;
    private final WishlistItemMapper wishlistItemMapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    public WishlistService(WishlistRepository wishlistRepository,
                           WishlistItemRepository wishlistItemRepository,
                           WishlistMapper wishlistMapper,
                           WishlistItemMapper wishlistItemMapper) {
        this.wishlistRepository = wishlistRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.wishlistMapper = wishlistMapper;
        this.wishlistItemMapper = wishlistItemMapper;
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
            UUID wishlistId = UUID.fromString(wishlist.getId());
            Optional<WishlistEntity> existingOpt = wishlistRepository.findByWishlistId(wishlistId);

            if (existingOpt.isEmpty()) {
                log.warn("Wishlist with ID {} does not yet exist. Generating new ID.", wishlist.getId());
                wishlist.setId(null);
                wishlist.setVersion(null);
                return Optional.of(wishlistRepository.saveAndFlush(wishlistMapper.modelToEntity(wishlist)));
            }

            WishlistEntity existing = existingOpt.get();
            // Enforce optimistic locking when caller supplies a version; null remains allowed for v1 compatibility
            if (wishlist.getVersion() != null && !Objects.equals(existing.getVersion(), wishlist.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(WishlistEntity.class, wishlistId);
            }

            log.debug("Updating wishlist with id {}", wishlist.getId());
            boolean nameChanged = !Objects.equals(existing.getName(), wishlist.getName());
            if (nameChanged) {
                existing.setName(wishlist.getName());
            }

            // Preserve existing items when omitted (null); reconcile in-place when provided (including [])
            boolean itemsChanged = wishlist.getWishlistItems() != null
                    && reconcileItems(existing, wishlist.getWishlistItems());

            // Bump parent version when only child items changed so concurrent editors detect conflicts
            if (!nameChanged && itemsChanged) {
                entityManager.lock(existing, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            }

            return Optional.of(wishlistRepository.saveAndFlush(existing));
        }

        log.debug("Saving new wishlist");
        wishlist.setId(null);
        wishlist.setVersion(null);
        return Optional.of(wishlistRepository.saveAndFlush(wishlistMapper.modelToEntity(wishlist)));
    }

    /**
     * Reconciles the managed item collection in-place rather than replacing the list reference,
     * preserving Hibernate persistent bag tracking (orphanRemoval) and existing timestamps while
     * avoiding INSERT-before-DELETE primary key collisions.
     */
    private boolean reconcileItems(WishlistEntity existing, List<WishlistItem> incomingItems) {
        List<WishlistItemEntity> existingList = existing.getWishlistItemEntityList();
        if (existingList == null) {
            existingList = new ArrayList<>();
            existing.setWishlistItemEntityList(existingList);
        }

        Set<Integer> incomingSeqs = incomingItems.stream()
                .map(WishlistItem::getNumber)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        boolean changed = existingList.removeIf(item -> !incomingSeqs.contains(item.getSequenceNumber()));

        Map<Integer, WishlistItemEntity> existingBySeq = existingList.stream()
                .collect(Collectors.toMap(WishlistItemEntity::getSequenceNumber, Function.identity()));

        int nextSeq = Math.max(
                existingList.stream().mapToInt(WishlistItemEntity::getSequenceNumber).max().orElse(0),
                incomingSeqs.stream().mapToInt(Integer::intValue).max().orElse(0)) + 1;

        for (WishlistItem incoming : incomingItems) {
            Integer seq = incoming.getNumber();
            if (seq == null) {
                seq = nextSeq++;
            }

            WishlistItemEntity target = existingBySeq.get(seq);
            if (target != null) {
                if (!Objects.equals(target.getName(), incoming.getName())
                        || !Objects.equals(target.getDescription(), incoming.getDescription())
                        || !Objects.equals(target.getUrl(), incoming.getUrl())) {
                    target.setName(incoming.getName());
                    target.setDescription(incoming.getDescription());
                    target.setUrl(incoming.getUrl());
                    changed = true;
                }
            } else {
                WishlistItemEntity newItem = wishlistItemMapper.modelToEntity(incoming, existing);
                newItem.setSequenceNumber(seq);
                existingList.add(newItem);
                existingBySeq.put(seq, newItem);
                changed = true;
            }
        }

        return changed;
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
