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

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.mapper.WishlistItemMapper;
import net.arcatanium.regalo.mapper.WishlistMapper;
import net.arcatanium.regalo.model.MoveDirection;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemKey;
import net.arcatanium.regalo.repository.WishlistItemRepository;
import net.arcatanium.regalo.repository.WishlistRepository;
import net.arcatanium.regalo.util.RegaloUtils;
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
                boolean starredChanged = incoming.getStarred() != null
                        && !Objects.equals(Boolean.TRUE.equals(target.getStarred()), Boolean.TRUE.equals(incoming.getStarred()));
                if (!Objects.equals(target.getName(), incoming.getName())
                        || !Objects.equals(target.getDescription(), incoming.getDescription())
                        || !Objects.equals(target.getUrl(), incoming.getUrl())
                        || starredChanged) {
                    target.setName(incoming.getName());
                    target.setDescription(incoming.getDescription());
                    target.setUrl(incoming.getUrl());
                    if (incoming.getStarred() != null) {
                        target.setStarred(incoming.getStarred());
                    }
                    changed = true;
                }
            } else {
                WishlistItemEntity newItem = wishlistItemMapper.modelToEntity(incoming, existing);
                newItem.setSequenceNumber(seq);
                if (newItem.getStarred() == null) {
                    newItem.setStarred(false);
                }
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
        return createNewWishlist("New Wishlist");
    }

    @Transactional
    public WishlistEntity createNewWishlist(String name) {
        String normalizedName = StringUtils.isNotBlank(name) ? name.trim() : "New Wishlist";
        log.debug("Creating new wishlist with name {}", normalizedName);
        WishlistEntity wishlistEntity = WishlistEntity.builder()
                .name(normalizedName)
                .build();
        return wishlistRepository.saveAndFlush(wishlistEntity);
    }

    @Transactional
    public boolean renameWishlist(String wishlistId, String name) {
        return renameWishlist(wishlistId, name, null);
    }

    @Transactional
    public boolean renameWishlist(String wishlistId, String name, Integer expectedVersion) {
        if (StringUtils.isBlank(name) || !RegaloUtils.isValidUUID(wishlistId)) {
            return false;
        }

        UUID uuid = UUID.fromString(wishlistId);
        Optional<WishlistEntity> wishlistEntityOptional = wishlistRepository.findByWishlistId(uuid);
        if (wishlistEntityOptional.isEmpty()) {
            return false;
        }

        WishlistEntity wishlistEntity = wishlistEntityOptional.get();
        if (expectedVersion != null && !Objects.equals(wishlistEntity.getVersion(), expectedVersion)) {
            throw new ObjectOptimisticLockingFailureException(WishlistEntity.class, uuid);
        }

        wishlistEntity.setName(name.trim());
        wishlistRepository.saveAndFlush(wishlistEntity);
        return true;
    }

    @Transactional
    public void createNewWishlistItem(String wishlistId) {
        addWishlistItem(wishlistId, null);
    }

    @Transactional
    public Optional<WishlistItem> addWishlistItem(String wishlistId, WishlistItem item) {
        log.debug("Adding wishlist item to wishlist {}", wishlistId);
        if (!RegaloUtils.isValidUUID(wishlistId)) {
            return Optional.empty();
        }

        UUID uuid = UUID.fromString(wishlistId);
        Optional<WishlistEntity> wishlistEntityOptional = wishlistRepository.findByWishlistId(uuid);
        if (wishlistEntityOptional.isEmpty()) {
            return Optional.empty();
        }

        WishlistEntity wishlistEntity = wishlistEntityOptional.get();
        int nextSequence = wishlistItemRepository.findMaxSequenceNumberByWishlistId(uuid) + 1;

        WishlistItemEntity newItem = WishlistItemEntity.builder()
                .sequenceNumber(nextSequence)
                .wishlistEntity(wishlistEntity)
                .name(item != null ? item.getName() : null)
                .description(item != null ? item.getDescription() : null)
                .url(item != null ? item.getUrl() : null)
                .starred(item != null && Boolean.TRUE.equals(item.getStarred()))
                .build();

        if (wishlistEntity.getWishlistItemEntityList() == null) {
            wishlistEntity.setWishlistItemEntityList(new ArrayList<>());
        }
        wishlistEntity.getWishlistItemEntityList().add(newItem);

        // Bump parent wishlist version so concurrent editors detect item additions
        entityManager.lock(wishlistEntity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        wishlistRepository.saveAndFlush(wishlistEntity);

        return Optional.of(wishlistItemMapper.entityToModel(newItem));
    }

    @Transactional
    public Optional<WishlistItem> updateWishlistItem(String wishlistId, Integer sequenceNumber, WishlistItem updatedItem) {
        if (sequenceNumber == null || updatedItem == null || !RegaloUtils.isValidUUID(wishlistId)) {
            return Optional.empty();
        }

        UUID uuid = UUID.fromString(wishlistId);
        Optional<WishlistEntity> wishlistEntityOptional = wishlistRepository.findByWishlistId(uuid);
        if (wishlistEntityOptional.isEmpty()) {
            return Optional.empty();
        }

        WishlistEntity wishlistEntity = wishlistEntityOptional.get();
        Optional<WishlistItemEntity> itemOpt = wishlistItemRepository.findById(new WishlistItemKey(sequenceNumber, wishlistEntity));
        if (itemOpt.isEmpty()) {
            return Optional.empty();
        }

        WishlistItemEntity itemEntity = itemOpt.get();
        itemEntity.setName(updatedItem.getName());
        itemEntity.setDescription(updatedItem.getDescription());
        itemEntity.setUrl(updatedItem.getUrl());
        if (updatedItem.getStarred() != null) {
            itemEntity.setStarred(updatedItem.getStarred());
        }

        entityManager.lock(wishlistEntity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        wishlistItemRepository.saveAndFlush(itemEntity);

        return Optional.of(wishlistItemMapper.entityToModel(itemEntity));
    }

    @Transactional
    public Optional<WishlistItem> toggleWishlistItemStar(String wishlistId, Integer sequenceNumber) {
        if (sequenceNumber == null || !RegaloUtils.isValidUUID(wishlistId)) {
            return Optional.empty();
        }

        UUID uuid = UUID.fromString(wishlistId);
        Optional<WishlistEntity> wishlistEntityOptional = wishlistRepository.findByWishlistId(uuid);
        if (wishlistEntityOptional.isEmpty()) {
            return Optional.empty();
        }

        WishlistEntity wishlistEntity = wishlistEntityOptional.get();
        Optional<WishlistItemEntity> itemOpt = wishlistItemRepository.findById(new WishlistItemKey(sequenceNumber, wishlistEntity));
        if (itemOpt.isEmpty()) {
            return Optional.empty();
        }

        WishlistItemEntity itemEntity = itemOpt.get();
        itemEntity.setStarred(!Boolean.TRUE.equals(itemEntity.getStarred()));

        entityManager.lock(wishlistEntity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        wishlistItemRepository.saveAndFlush(itemEntity);

        return Optional.of(wishlistItemMapper.entityToModel(itemEntity));
    }

    @Transactional
    public boolean deleteWishlistItemByKey(String wishlistId, Integer sequenceNumber) {
        if (sequenceNumber == null || !RegaloUtils.isValidUUID(wishlistId)) {
            return false;
        }

        UUID uuid = UUID.fromString(wishlistId);
        if (!wishlistRepository.existsById(uuid)) {
            return false;
        }

        int deleted = wishlistItemRepository.deleteByWishlistIdAndSequenceNumber(uuid, sequenceNumber);
        if (deleted == 0) {
            return false;
        }

        wishlistItemRepository.negateAndDecrementSequencesAfter(uuid, sequenceNumber);
        wishlistItemRepository.restoreNegatedSequences(uuid);

        // Re-fetch after clearAutomatically=true so the lock binds to a managed entity
        WishlistEntity freshEntity = wishlistRepository.findByWishlistId(uuid).orElseThrow();
        entityManager.lock(freshEntity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);

        return true;
    }

    @Transactional
    public boolean moveWishlistItem(String wishlistId, Integer sequenceNumber, MoveDirection direction) {
        if (sequenceNumber == null || direction == null || !RegaloUtils.isValidUUID(wishlistId)) {
            return false;
        }

        UUID uuid = UUID.fromString(wishlistId);
        Optional<WishlistEntity> wishlistEntityOptional = wishlistRepository.findByWishlistId(uuid);
        if (wishlistEntityOptional.isEmpty()) {
            return false;
        }

        WishlistEntity wishlistEntity = wishlistEntityOptional.get();
        if (!wishlistItemRepository.existsById(new WishlistItemKey(sequenceNumber, wishlistEntity))) {
            return false;
        }

        int targetSequence = direction == MoveDirection.UP ? sequenceNumber - 1 : sequenceNumber + 1;
        if (targetSequence < 1
                || !wishlistItemRepository.existsById(new WishlistItemKey(targetSequence, wishlistEntity))) {
            // Already at boundary: idempotent no-op without modifying DB or bumping version
            return true;
        }

        // Swap via sentinel 0 (valid sequences are >= 1) to avoid composite PK collisions in SQLite
        wishlistItemRepository.updateSequenceNumber(uuid, targetSequence, 0);
        wishlistItemRepository.updateSequenceNumber(uuid, sequenceNumber, targetSequence);
        wishlistItemRepository.updateSequenceNumber(uuid, 0, sequenceNumber);

        // Re-fetch after clearAutomatically=true so the lock binds to a managed entity
        WishlistEntity freshEntity = wishlistRepository.findByWishlistId(uuid).orElseThrow();
        entityManager.lock(freshEntity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);

        return true;
    }
}
