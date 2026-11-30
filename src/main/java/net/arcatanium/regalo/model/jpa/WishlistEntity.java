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

import java.util.List;
import java.util.UUID;

@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@Entity
@Data
@Table(name = WishlistEntity.WISHLIST_TABLE_NAME)
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WishlistEntity extends BaseEntity {
    public static final String WISHLIST_TABLE_NAME = "WISHLIST";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "WISHLIST_ID")
    @EqualsAndHashCode.Include
    private UUID wishlistId;

    @Column(name = "NAME")
    private String name;

    @OneToMany(mappedBy = "wishlistEntity", cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    @OrderBy("sequenceNumber ASC")
    @ToString.Exclude
    private List<WishlistItemEntity> wishlistItemEntityList;

    @ManyToOne
    @JoinColumn(name = "USER_ID")
    @ToString.Exclude
    @JsonIgnore
    private UserEntity userEntity;

    @Version
    @Column(name = "VERSION", nullable = false, columnDefinition = "INTEGER DEFAULT 0")
    private Integer version;

}
