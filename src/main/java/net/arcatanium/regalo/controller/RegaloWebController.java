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

import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.model.jpa.WishlistItemEntity;
import net.arcatanium.regalo.service.WishlistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@Controller
@Slf4j
public class RegaloWebController {
    private static final String WISHLIST_ATTRIBUTE_NAME = "wishlist";

    WishlistService wishlistService;

    @Autowired
    public RegaloWebController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping("/wishlists")
    public String getAllWishlists (Model model) {
        List<Wishlist> wishlists = wishlistService.getAllWishlists();
        model.addAttribute("wishlists", wishlists);
        return "all-wishlists";
    }

    @GetMapping("/wishlist/display")
    public String getWishlistsById (@RequestParam(name="id") String wishlistId, Model model) {
        Optional<Wishlist> wishlistOptional = wishlistService.getWishlistById(wishlistId);
        wishlistOptional.ifPresent(wishlist -> model.addAttribute(WISHLIST_ATTRIBUTE_NAME, wishlist));
        return "display-wishlist";
    }

    @GetMapping("/wishlist/edit")
    public String editWishlistByIdForm(@RequestParam(name="id") String wishlistId, Model model) {
        Optional<Wishlist> wishlistOptional = wishlistService.getWishlistById(wishlistId);
        wishlistOptional.ifPresent(wishlist -> model.addAttribute(WISHLIST_ATTRIBUTE_NAME, wishlist));
        return "edit-wishlist";
    }

    @GetMapping("/wishlist/new")
    public String addNewWishlist() {
        WishlistEntity wishlistEntity = wishlistService.createNewWishlist();
        return "redirect:display?id=" + wishlistEntity.getWishlistId().toString();
    }

    @GetMapping("/wishlist/new-item")
    public String addNewWishlistItem(@RequestParam String wishlistId, @RequestHeader(value = HttpHeaders.REFERER, required = false) final String referrer) {wishlistService.createNewWishlistItem(wishlistId);
        return "redirect:" + referrer;
    }

    @GetMapping("/wishlist/delete-item")
    public String deleteWishlistItem (@RequestParam String wishlistId, @RequestParam Integer sequenceNumber, @RequestHeader(value = HttpHeaders.REFERER, required = false) final String referrer) {
        wishlistService.deleteWishlistItemByKey(wishlistId, sequenceNumber);
        return "redirect:" + referrer;
    }

    @PostMapping("/wishlist/save")
    public String editWishlistByIdSubmit(@ModelAttribute Wishlist wishlist, Model model , @RequestHeader(value = HttpHeaders.REFERER, required = false) final String referrer) {
        wishlistService.saveWishlist(wishlist);
        return "redirect:" + referrer;
    }

    @GetMapping("/wishlist/delete")
    public String deleteWishlist (@RequestParam(name="id") String wishlistId, Model model) {
        wishlistService.deleteWishlistById(wishlistId);
        return "redirect:/wishlists";
    }
}
