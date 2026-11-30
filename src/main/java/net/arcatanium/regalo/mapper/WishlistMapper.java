package net.arcatanium.regalo.mapper;

import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.beans.factory.annotation.Autowired;
import org.apache.commons.collections4.CollectionUtils;

import java.util.ArrayList;
import java.util.UUID;
import java.util.stream.Collectors;

@Mapper(uses = WishlistItemMapper.class, componentModel = "spring")
public abstract class WishlistMapper {
    @Autowired
    protected WishlistItemMapper wishlistItemMapper;

    @Mapping(target = "id", source = "wishlistId")
    @Mapping(target = "wishlistItems", source = "wishlistItemEntityList")
    public abstract Wishlist entityToModel (WishlistEntity wishlistEntity);

    public WishlistEntity modelToEntity (Wishlist wishlist) {
        WishlistEntity wishlistEntity = WishlistEntity.builder()
                .wishlistId(wishlist.getId() != null ?  UUID.fromString(wishlist.getId()) : null)
                .name(wishlist.getName())
                .version(wishlist.getVersion())
                .build();

        if (CollectionUtils.isEmpty(wishlist.getWishlistItems())) {
            wishlistEntity.setWishlistItemEntityList(new ArrayList<>());
        } else {
            wishlistEntity.setWishlistItemEntityList(wishlist.getWishlistItems().stream()
                    .map(wishlistItem -> wishlistItemMapper.modelToEntity(wishlistItem, wishlistEntity))
                    .collect(Collectors.toCollection(ArrayList::new)));
        }

        return wishlistEntity;
    }

}
