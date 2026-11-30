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

package net.arcatanium.regalo.controller;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.exception.ResourceNotFoundException;
import net.arcatanium.regalo.model.MoveDirection;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.WishlistService;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping(value = "/api/v1")
@Slf4j
public class RegaloAPIController {
    private final WishlistService wishlistService;

    @Autowired
    public RegaloAPIController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping(value = "/wishlists", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Wishlist>> getAllWishlist() {
        List<Wishlist> wishlistList = wishlistService.getAllWishlists();

        if (CollectionUtils.isEmpty(wishlistList)) {
            throw new ResourceNotFoundException("No wishlists in database");
        } else {
            return new ResponseEntity<>(wishlistList, HttpStatus.OK);
        }
    }

    @GetMapping(value = "/wishlist/{wishlistId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Wishlist> getWishlist(@PathVariable String wishlistId) {
        Optional<Wishlist> wishlistOptional = wishlistService.getWishlistById(wishlistId);

        if (wishlistOptional.isEmpty()) {
            throw new ResourceNotFoundException("Unable to find wishlist with id " + wishlistId);
        } else {
            return new ResponseEntity<>(wishlistOptional.get(), HttpStatus.OK);
        }
    }

    @GetMapping(value = "/wishlist/{wishlistId}/delete", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> deleteWishlist(@PathVariable String wishlistId) {
        boolean result = wishlistService.deleteWishlistById(wishlistId);

        if (!result) {
            return new ResponseEntity<>("Unable to find wishlist with id " + wishlistId, HttpStatus.NOT_FOUND);
        } else {
            return new ResponseEntity<>("Successfully deleted wishlist with id " + wishlistId, HttpStatus.OK);
        }
    }

    @DeleteMapping(value = "/wishlist/{wishlistId}")
    public ResponseEntity<Void> deleteWishlistStandard(@PathVariable String wishlistId) {
        boolean result = wishlistService.deleteWishlistById(wishlistId);

        if (!result) {
            throw new ResourceNotFoundException("Unable to find wishlist with id " + wishlistId);
        } else {
            return ResponseEntity.noContent().build();
        }
    }

    @PostMapping(value = "/wishlist/save")
    public ResponseEntity<WishlistEntity> saveWishlist(@Valid @RequestBody Wishlist wishlist){
        Optional<WishlistEntity> wishlistEntityOptional = wishlistService.saveWishlist(wishlist);

        if (wishlistEntityOptional.isEmpty()){
            return ResponseEntity.internalServerError().build();
        }

        return new ResponseEntity<>(wishlistEntityOptional.get(), HttpStatus.OK);
    }

    @PutMapping(value = "/wishlist/{wishlistId}/update")
    public ResponseEntity<WishlistEntity> updateWishlist(@PathVariable String wishlistId, @Valid @RequestBody Wishlist wishlist){
        wishlist.setId(wishlistId);
        Optional<WishlistEntity> wishlistEntityOptional = wishlistService.saveWishlist(wishlist);

        if (wishlistEntityOptional.isEmpty()){
            return ResponseEntity.internalServerError().build();
        }

        return new ResponseEntity<>(wishlistEntityOptional.get(), HttpStatus.OK);
    }

    @PostMapping(value = "/wishlist/{wishlistId}/item", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WishlistItem> addWishlistItem(@PathVariable String wishlistId, @Valid @RequestBody(required = false) WishlistItem wishlistItem) {
        return wishlistService.addWishlistItem(wishlistId, wishlistItem)
                .map(created -> new ResponseEntity<>(created, HttpStatus.CREATED))
                .orElseThrow(() -> new ResourceNotFoundException("Unable to find wishlist with id " + wishlistId));
    }

    @PutMapping(value = "/wishlist/{wishlistId}/item/{sequenceNumber}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WishlistItem> updateWishlistItem(@PathVariable String wishlistId,
                                                           @PathVariable Integer sequenceNumber,
                                                           @Valid @RequestBody WishlistItem wishlistItem) {
        return wishlistService.updateWishlistItem(wishlistId, sequenceNumber, wishlistItem)
                .map(updated -> new ResponseEntity<>(updated, HttpStatus.OK))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Unable to find item " + sequenceNumber + " in wishlist with id " + wishlistId));
    }

    @DeleteMapping(value = "/wishlist/{wishlistId}/item/{sequenceNumber}")
    public ResponseEntity<Void> deleteWishlistItem(@PathVariable String wishlistId, @PathVariable Integer sequenceNumber) {
        if (!wishlistService.deleteWishlistItemByKey(wishlistId, sequenceNumber)) {
            throw new ResourceNotFoundException(
                    "Unable to find item " + sequenceNumber + " in wishlist with id " + wishlistId);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/wishlist/{wishlistId}/item/{sequenceNumber}/move", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Wishlist> moveWishlistItem(@PathVariable String wishlistId,
                                                     @PathVariable Integer sequenceNumber,
                                                     @RequestParam MoveDirection direction) {
        if (!wishlistService.moveWishlistItem(wishlistId, sequenceNumber, direction)) {
            throw new ResourceNotFoundException(
                    "Unable to find item " + sequenceNumber + " in wishlist with id " + wishlistId);
        }

        return wishlistService.getWishlistById(wishlistId)
                .map(updated -> new ResponseEntity<>(updated, HttpStatus.OK))
                .orElseThrow(() -> new ResourceNotFoundException("Unable to find wishlist with id " + wishlistId));
    }
}
