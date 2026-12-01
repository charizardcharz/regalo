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

package net.arcatanium.regalo.model.jpa;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@Entity
@Data
@Table(name = WishlistItemEntity.WISHLIST_ITEM_TABLE_NAME)
@IdClass(WishlistItemKey.class)
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WishlistItemEntity extends BaseEntity{
    public static final String WISHLIST_ITEM_TABLE_NAME = "WISHLIST_ITEM";

    @Id
    @Column(name = "SEQUENCE_NUM")
    @EqualsAndHashCode.Include
    private Integer sequenceNumber;

    @Id
    @ManyToOne
    @JoinColumn(name = "WISHLIST_ID")
    @JsonIgnore
    @EqualsAndHashCode.Include
    @ToString.Exclude
    private WishlistEntity wishlistEntity;

    private String name;

    @Column(name = "DESCRIPTION", length = 2048)
    private String description;

    @Column(name = "URL", length = 2048)
    private String url;

    @Column(name = "STARRED")
    private Boolean starred;


}
