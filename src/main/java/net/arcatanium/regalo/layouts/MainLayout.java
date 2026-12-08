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

package net.arcatanium.regalo.layouts;

import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.Layout;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.service.WishlistService;
import net.arcatanium.regalo.ui.RegaloBrandComponent;
import net.arcatanium.regalo.ui.ThemeToggleSupport;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

@Layout
public class MainLayout extends AppLayout implements AfterNavigationObserver {

    private final WishlistService wishlistService;
    private final AuthService authService;

    private final Div myWishlistsLink;
    private final Div allWishesLink;
    private final Span wishlistCountBadge;
    private final Span totalWishesBadge;

    public MainLayout(WishlistService wishlistService, AuthService authService) {
        this.wishlistService = wishlistService;
        this.authService = authService;

        setPrimarySection(Section.DRAWER);

        // Mobile navbar (hidden on desktop >= 920px via styles.css)
        DrawerToggle drawerToggle = new DrawerToggle();
        drawerToggle.getElement().setAttribute("aria-label", "Toggle navigation");

        Div mobileLeft = new Div(drawerToggle, RegaloBrandComponent.createBrandLink());
        mobileLeft.addClassName("regalo-mobile-left");

        Div mobileNavbar = new Div(mobileLeft, ThemeToggleSupport.createToggleButton(true));
        mobileNavbar.addClassName("regalo-mobile-navbar");
        addToNavbar(mobileNavbar);

        // Left Sidebar Drawer
        Div sidebar = new Div();
        sidebar.addClassName("regalo-sidebar");

        Paragraph tagline = new Paragraph("A little space for your wants.");
        tagline.addClassName("regalo-brand-tagline");

        wishlistCountBadge = new Span("0");
        wishlistCountBadge.addClassName("regalo-nav-count");

        totalWishesBadge = new Span("0");
        totalWishesBadge.addClassName("regalo-nav-count");

        myWishlistsLink = createNavItem(VaadinIcon.HEART_O, "My wishlists", wishlistCountBadge, false, "");
        allWishesLink = createNavItem(VaadinIcon.GRID_SMALL_O, "All wishes", totalWishesBadge, true, "wishlists");

        Nav nav = new Nav(myWishlistsLink, allWishesLink);
        nav.addClassName("regalo-nav");
        nav.getElement().setAttribute("aria-label", "Primary");

        Div spacer = new Div();
        spacer.addClassName("regalo-sidebar-spacer");

        Div footer = buildSidebarFooter();

        sidebar.add(RegaloBrandComponent.createBrandLink(), tagline, nav, spacer, footer);
        addToDrawer(sidebar);
    }

    private Div createNavItem(
            VaadinIcon iconType,
            String labelText,
            Span badge,
            boolean secondaryAccent,
            String targetRoute) {
        Div item = new Div(iconType.create(), new Span(labelText), badge);
        item.addClassName("regalo-nav-link");
        if (secondaryAccent) {
            item.addClassName("is-secondary");
        }
        item.addClickListener(e -> getUI().ifPresent(ui -> {
            ui.navigate(targetRoute);
            if (isOverlay()) {
                setDrawerOpened(false);
            }
        }));
        return item;
    }

    private Div buildSidebarFooter() {
        Div footer = new Div();
        footer.addClassName("regalo-sidebar-footer");

        String currentUser = authService.getCurrentUserName();
        if (StringUtils.isNotBlank(currentUser)) {
            Span avatar = new Span(currentUser.substring(0, 1).toUpperCase());
            avatar.addClassName("regalo-user-avatar");

            Span userName = new Span(currentUser);
            userName.addClassName("regalo-user-name");

            Div userPill = new Div(avatar, userName);
            userPill.addClassName("regalo-user-pill");
            footer.add(userPill);
        }

        footer.add(ThemeToggleSupport.createToggleButton(false));

        if (authService.isAuthEnabled()) {
            Button signOutButton = new Button("Sign Out", VaadinIcon.SIGN_OUT.create(), e -> authService.logout());
            signOutButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            signOutButton.addClassName("regalo-signout-btn");
            footer.add(signOutButton);
        }

        return footer;
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        String path = event.getLocation().getPath();
        boolean isTableRoute = "wishlists".equals(path);

        myWishlistsLink.setClassName("is-active", !isTableRoute);
        allWishesLink.setClassName("is-active", isTableRoute);

        refreshNavSummary();
    }

    public void refreshNavSummary() {
        List<Wishlist> wishlists = wishlistService.getAllWishlists();
        int listCount = wishlists.size();
        int totalWishes = wishlists.stream()
                .mapToInt(w -> w.getWishlistItems() != null ? w.getWishlistItems().size() : 0)
                .sum();
        wishlistCountBadge.setText(String.valueOf(listCount));
        totalWishesBadge.setText(String.valueOf(totalWishes));
    }
}
