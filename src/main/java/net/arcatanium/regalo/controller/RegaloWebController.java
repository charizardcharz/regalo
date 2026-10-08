/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.controller;

import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.WishlistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@Slf4j
public class RegaloWebController {
    private final WishlistService wishlistService;

    @Autowired
    public RegaloWebController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping("/wishlists")
    public String getAllWishlists () {
        return "redirect:/";
    }

    @GetMapping("/wishlist/display")
    public String getWishlistsById (@RequestParam(name="id") String wishlistId) {
        return "redirect:/wishlist/" + wishlistId;
    }

    @GetMapping("/wishlist/edit")
    public String editWishlistByIdForm(@RequestParam(name="id") String wishlistId) {
        return "redirect:/wishlist/" + wishlistId;
    }

    @GetMapping("/wishlist/new")
    public String addNewWishlist() {
        WishlistEntity wishlistEntity = wishlistService.createNewWishlist();
        return "redirect:/wishlist/" + wishlistEntity.getWishlistId().toString();
    }

    @GetMapping("/wishlist/new-item")
    public String addNewWishlistItem(@RequestParam String wishlistId, @RequestHeader(value = HttpHeaders.REFERER, required = false) final String referrer) {
        wishlistService.createNewWishlistItem(wishlistId);
        return "redirect:" + (referrer != null ? referrer : "/wishlist/" + wishlistId);
    }

    @GetMapping("/wishlist/delete-item")
    public String deleteWishlistItem (@RequestParam String wishlistId, @RequestParam Integer sequenceNumber, @RequestHeader(value = HttpHeaders.REFERER, required = false) final String referrer) {
        wishlistService.deleteWishlistItemByKey(wishlistId, sequenceNumber);
        return "redirect:" + (referrer != null ? referrer : "/wishlist/" + wishlistId);
    }

    @PostMapping("/wishlist/save")
    public String editWishlistByIdSubmit(@ModelAttribute Wishlist wishlist, @RequestHeader(value = HttpHeaders.REFERER, required = false) final String referrer) {
        wishlistService.saveWishlist(wishlist);
        return "redirect:" + (referrer != null ? referrer : "/wishlist/" + wishlist.getId());
    }

    @GetMapping("/wishlist/delete")
    public String deleteWishlist (@RequestParam(name="id") String wishlistId) {
        wishlistService.deleteWishlistById(wishlistId);
        return "redirect:/";
    }
}
