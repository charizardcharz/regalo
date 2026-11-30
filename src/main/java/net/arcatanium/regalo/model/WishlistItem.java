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

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemEntity;

import java.util.UUID;

@Data
@Builder
public class WishlistItem {
    private Integer number;

    @JsonIgnore
    private UUID wishlistId;

    @Size(max=255)
    private String name;

    @Size(max=2048)
    private String description;

    @Size(max=2048)
    private String url;

    public static WishlistItem convertFromEntity(WishlistItemEntity wishlistItemEntity) {
        return WishlistItem.builder()
                .number(wishlistItemEntity.getSequenceNumber())
                .wishlistId(wishlistItemEntity.getWishlistEntity().getWishlistId())
                .name(wishlistItemEntity.getName())
                .description(wishlistItemEntity.getDescription())
                .url(wishlistItemEntity.getUrl())
                .build();
    }

    public static WishlistItemEntity convertToEntity(WishlistItem wishlistItem, WishlistEntity wishlistEntity) {
        return WishlistItemEntity.builder()
                .sequenceNumber(wishlistItem.getNumber())
                .wishlistEntity(wishlistEntity)
                .name(wishlistItem.getName())
                .description(wishlistItem.getDescription())
                .url(wishlistItem.getUrl())
                .build();
    }
}
