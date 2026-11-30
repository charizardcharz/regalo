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

package net.arcatanium.regalo.model;

import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Data
@Builder
public class Wishlist {
    @Size(max=36)
    private String id;

    @Size(max=255)
    private String name;

    private List<WishlistItem> wishlistItems;

    public static Wishlist convertFromEntity(WishlistEntity wishlistEntity) {
        return Wishlist.builder()
                .id(wishlistEntity.getWishlistId().toString())
                .name(wishlistEntity.getName())
                .wishlistItems(wishlistEntity.getWishlistItemEntityList() != null ?
                        wishlistEntity.getWishlistItemEntityList().stream()
                                .map(WishlistItem::convertFromEntity)
                                .collect(Collectors.toList()) :
                        List.of())
                .build();
    }

    public static WishlistEntity convertToEntity(Wishlist wishlist) {
        WishlistEntity wishlistEntity = WishlistEntity.builder()
                .wishlistId(wishlist.getId() != null ?  UUID.fromString(wishlist.getId()) : null)
                .name(wishlist.getName())
                .build();

        if (CollectionUtils.isEmpty(wishlist.getWishlistItems())) {
            wishlistEntity.setWishlistItemEntityList(List.of());
        } else {
            wishlistEntity.setWishlistItemEntityList(wishlist.getWishlistItems().stream()
                    .map(wishlistItem -> WishlistItem.convertToEntity(wishlistItem, wishlistEntity))
                    .toList());
        }

        return wishlistEntity;
    }
}
