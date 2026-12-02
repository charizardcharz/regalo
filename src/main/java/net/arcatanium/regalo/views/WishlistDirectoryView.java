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

package net.arcatanium.regalo.views;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Section;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.PermitAll;
import jakarta.persistence.OptimisticLockException;
import net.arcatanium.regalo.layouts.MainLayout;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.service.WishlistService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Route(value = "", layout = MainLayout.class)
@RouteAlias(value = "wishlists", layout = MainLayout.class)
@PageTitle("Regalo · My wishlists")
@PermitAll
public class WishlistDirectoryView extends Div implements BeforeEnterObserver {

    private static final String SORT_RECENT = "Recently updated";
    private static final String SORT_NAME_ASC = "Name (A–Z)";
    private static final String SORT_MOST_WISHES = "Most wishes";

    private final WishlistService wishlistService;
    private final AuthService authService;

    private List<Wishlist> allWishlists = List.of();
    private boolean tableMode = false;

    private final TextField searchField;
    private final Select<String> sortSelect;
    private final Button cardModeButton;
    private final Button tableModeButton;
    private final Span heroWishlistCount = new Span("0");
    private final Span heroWishCount = new Span("0");
    private final H2 sectionTitle = new H2("My wishlists");
    private final Paragraph sectionSubtitle = new Paragraph("Your wishes, organized for every mood and moment.");
    private final Section heroSection;
    private final Div contentContainer = new Div();

    public WishlistDirectoryView(WishlistService wishlistService, AuthService authService) {
        this.wishlistService = wishlistService;
        this.authService = authService;

        addClassName("regalo-workspace");

        // Top Bar
        Header topbar = new Header();
        topbar.addClassName("regalo-topbar");

        Paragraph greeting = new Paragraph();
        greeting.addClassName("regalo-topbar-greeting");
        String currentUser = authService.getCurrentUserName();
        greeting.add(new Span("Your happy little corner"));
        if (StringUtils.isNotBlank(currentUser)) {
            greeting.add(new Span(", "));
            Span userStrong = new Span(currentUser);
            userStrong.getStyle().set("font-weight", "700");
            userStrong.getStyle().set("color", "var(--regalo-text)");
            greeting.add(userStrong);
        }
        greeting.add(new Span("."));

        searchField = new TextField();
        searchField.addClassName("regalo-search-field");
        searchField.setPlaceholder("Search your wishlists");
        searchField.setPrefixComponent(VaadinIcon.SEARCH.create());
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.EAGER);
        searchField.addValueChangeListener(e -> renderWishlists());

        Button newWishlistBtn = new Button("New wishlist", VaadinIcon.PLUS.create(), e -> openCreateWishlistDialog());
        newWishlistBtn.addClassName("regalo-primary-btn");

        Div topbarActions = new Div(searchField, newWishlistBtn);
        topbarActions.addClassName("regalo-topbar-actions");
        topbar.add(greeting, topbarActions);

        // Welcome Hero
        heroSection = buildHeroSection();

        // Section Header & Toolbar
        Section sectionHeader = new Section();
        sectionHeader.addClassName("regalo-section-header");

        sectionTitle.addClassName("regalo-section-title");
        sectionSubtitle.addClassName("regalo-section-subtitle");
        Div titleGroup = new Div(sectionTitle, sectionSubtitle);

        sortSelect = new Select<>();
        sortSelect.setItems(SORT_RECENT, SORT_NAME_ASC, SORT_MOST_WISHES);
        sortSelect.setValue(SORT_RECENT);
        sortSelect.setAriaLabel("Sort wishlists");
        sortSelect.addValueChangeListener(e -> renderWishlists());

        cardModeButton = new Button(VaadinIcon.GRID_SMALL.create(), e -> {
            tableMode = false;
            getUI().ifPresent(ui -> ui.navigate(""));
            updateModeControls();
            renderWishlists();
        });
        cardModeButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        cardModeButton.addClassName("regalo-view-btn");
        cardModeButton.getElement().setAttribute("aria-label", "Card Grid View");
        cardModeButton.getElement().setAttribute("title", "Card Grid View");

        tableModeButton = new Button(VaadinIcon.LINES_LIST.create(), e -> {
            tableMode = true;
            getUI().ifPresent(ui -> ui.navigate("wishlists"));
            updateModeControls();
            renderWishlists();
        });
        tableModeButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        tableModeButton.addClassName("regalo-view-btn");
        tableModeButton.getElement().setAttribute("aria-label", "Table View");
        tableModeButton.getElement().setAttribute("title", "Table View");

        Div viewToggle = new Div(cardModeButton, tableModeButton);
        viewToggle.addClassName("regalo-view-toggle");

        Div toolbar = new Div(sortSelect, viewToggle);
        toolbar.addClassName("regalo-toolbar");

        sectionHeader.add(titleGroup, toolbar);

        contentContainer.setWidthFull();
        add(topbar, heroSection, sectionHeader, contentContainer);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        tableMode = "wishlists".equals(event.getLocation().getPath());
        getUI().ifPresent(ui -> ui.getPage().setTitle(
                tableMode ? "Regalo · All Wishlists" : "Regalo · My wishlists"));
        updateModeControls();
        reloadData();
    }

    private Section buildHeroSection() {
        Section hero = new Section();
        hero.addClassName("regalo-hero");

        Div left = new Div();
        Div eyebrow = new Div(VaadinIcon.STAR.create(), new Span("LESS SCROLLING. MORE DREAMING."));
        eyebrow.addClassName("regalo-hero-eyebrow");

        H1 heroTitle = new H1("A wishlist for every little dream.");
        heroTitle.addClassName("regalo-hero-title");

        Paragraph heroSub = new Paragraph("Organize your wishes into lists. Keep them to yourself, or share the joy.");
        heroSub.addClassName("regalo-hero-subtitle");
        left.add(eyebrow, heroTitle, heroSub);

        Div summaryCard = new Div();
        summaryCard.addClassName("regalo-summary-card");

        Div summaryHeading = new Div(new Span("A little wishful thinking"));
        summaryHeading.addClassName("regalo-summary-heading");

        heroWishlistCount.addClassName("regalo-summary-num");
        heroWishlistCount.addClassName("is-primary");
        Span listLabel = new Span("wishlists");
        listLabel.addClassName("regalo-summary-label");
        Div stat1 = new Div(heroWishlistCount, listLabel);
        stat1.addClassName("regalo-summary-stat");

        Div divider = new Div();
        divider.addClassName("regalo-summary-divider");

        heroWishCount.addClassName("regalo-summary-num");
        heroWishCount.addClassName("is-secondary");
        Span wishLabel = new Span("wishes saved");
        wishLabel.addClassName("regalo-summary-label");
        Div stat2 = new Div(heroWishCount, wishLabel);
        stat2.addClassName("regalo-summary-stat");

        Div statsRow = new Div(stat1, divider, stat2);
        statsRow.addClassName("regalo-summary-stats");

        summaryCard.add(summaryHeading, statsRow);
        hero.add(left, summaryCard);
        return hero;
    }

    private void updateModeControls() {
        cardModeButton.setClassName("is-active", !tableMode);
        tableModeButton.setClassName("is-active", tableMode);
        heroSection.setVisible(!tableMode);
        if (tableMode) {
            sectionTitle.setText("All Wishlists");
            sectionSubtitle.setText("Browse and jump straight into any wishlist in table view.");
        } else {
            sectionTitle.setText("My wishlists");
            sectionSubtitle.setText("Your wishes, organized for every mood and moment.");
        }
    }

    private void reloadData() {
        allWishlists = wishlistService.getAllWishlists();
        int totalWishes = allWishlists.stream()
                .mapToInt(this::itemCount)
                .sum();
        heroWishlistCount.setText(String.valueOf(allWishlists.size()));
        heroWishCount.setText(String.valueOf(totalWishes));

        MainLayout mainLayout = findAncestor(MainLayout.class);
        if (mainLayout != null) {
            mainLayout.refreshNavSummary();
        }
        renderWishlists();
    }

    private void renderWishlists() {
        contentContainer.removeAll();

        if (allWishlists.isEmpty()) {
            contentContainer.add(buildEmptyState());
            return;
        }

        List<Wishlist> filtered = filterAndSort(allWishlists);
        if (filtered.isEmpty()) {
            contentContainer.add(buildNoSearchMatchesState());
            return;
        }

        if (tableMode) {
            contentContainer.add(buildTablePanel(filtered));
        } else {
            contentContainer.add(buildCardGrid(filtered));
        }
    }

    private List<Wishlist> filterAndSort(List<Wishlist> source) {
        String query = searchField.getValue() != null
                ? searchField.getValue().trim().toLowerCase(Locale.ROOT)
                : "";

        List<Wishlist> result = new ArrayList<>();
        for (Wishlist wishlist : source) {
            if (query.isEmpty() || matchesQuery(wishlist, query)) {
                result.add(wishlist);
            }
        }

        String sortMode = sortSelect.getValue();
        if (SORT_NAME_ASC.equals(sortMode)) {
            result.sort(Comparator.comparing(
                    w -> w.getName() != null ? w.getName().toLowerCase(Locale.ROOT) : ""));
        } else if (SORT_MOST_WISHES.equals(sortMode)) {
            result.sort(Comparator.comparingInt(this::itemCount).reversed());
        }
        return result;
    }

    private boolean matchesQuery(Wishlist wishlist, String query) {
        if (wishlist.getName() != null && wishlist.getName().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (wishlist.getWishlistItems() != null) {
            for (WishlistItem item : wishlist.getWishlistItems()) {
                if ((item.getName() != null && item.getName().toLowerCase(Locale.ROOT).contains(query))
                        || (item.getDescription() != null && item.getDescription().toLowerCase(Locale.ROOT).contains(query))) {
                    return true;
                }
            }
        }
        return false;
    }

    private Div buildCardGrid(List<Wishlist> wishlists) {
        Div grid = new Div();
        grid.addClassName("regalo-wishlist-grid");

        for (int i = 0; i < wishlists.size(); i++) {
            grid.add(buildWishlistCard(wishlists.get(i), i));
        }
        return grid;
    }

    private Div buildWishlistCard(Wishlist wishlist, int index) {
        List<WishlistItem> items = wishlist.getWishlistItems() != null ? wishlist.getWishlistItems() : List.of();
        int count = items.size();
        int toneIdx = index % 3;

        Div card = new Div();
        card.addClassName("regalo-wishlist-card");

        // 2-Tile Preview Mosaic
        String firstLabel = count >= 1 && StringUtils.isNotBlank(items.get(0).getName())
                ? items.get(0).getName()
                : "First wish";
        String secondLabel = count >= 2 && StringUtils.isNotBlank(items.get(1).getName())
                ? items.get(1).getName()
                : (count == 1 ? "Add another wish" : "Room to dream");

        String tile1Tone = toneIdx == 0 ? "tone-coral" : (toneIdx == 1 ? "tone-marigold" : "tone-teal");
        String tile2Tone = toneIdx == 0 ? "tone-marigold" : (toneIdx == 1 ? "tone-teal" : "tone-coral");

        Div tile1 = createMosaicTile(VaadinIcon.GIFT, firstLabel, tile1Tone);
        Div tile2 = createMosaicTile(VaadinIcon.STAR_O, secondLabel, tile2Tone);

        Div mosaic = new Div(tile1, tile2);
        mosaic.addClassName("regalo-card-mosaic");
        mosaic.addClickListener(e -> openWishlist(wishlist.getId()));

        // Card Body
        Div body = new Div();
        body.addClassName("regalo-card-body");

        Div metaRow = new Div();
        metaRow.addClassName("regalo-card-meta-row");
        metaRow.add(createStatusBadge(count));

        H3 cardTitle = new H3(StringUtils.isNotBlank(wishlist.getName()) ? wishlist.getName() : "Untitled Wishlist");
        cardTitle.addClassName("regalo-card-title");
        cardTitle.addClickListener(e -> openWishlist(wishlist.getId()));

        String previewDesc = count >= 1 && StringUtils.isNotBlank(items.get(0).getDescription())
                ? items.get(0).getDescription()
                : "Curated gift ideas ready whenever the occasion arrives.";
        Paragraph desc = new Paragraph(previewDesc);
        desc.addClassName("regalo-card-desc");

        // Card Footer
        Div footer = new Div();
        footer.addClassName("regalo-card-footer");

        Span countSpan = new Span(count == 1 ? "1 wish" : count + " wishes");
        countSpan.addClassName("regalo-card-count");

        Button renameBtn = new Button("Rename", e -> openRenameWishlistDialog(wishlist));
        renameBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
        renameBtn.addClassName("regalo-teal-soft-btn");

        Button deleteBtn = new Button(VaadinIcon.TRASH.create(), e -> openDeleteWishlistDialog(wishlist));
        deleteBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
        deleteBtn.addClassName("regalo-danger-soft-btn");
        deleteBtn.getElement().setAttribute("aria-label", "Delete wishlist");
        deleteBtn.getElement().setAttribute("title", "Delete wishlist");

        Button openBtn = new Button("Open →", e -> openWishlist(wishlist.getId()));
        openBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
        openBtn.addClassName("regalo-primary-btn");

        Div actions = new Div(renameBtn, deleteBtn, openBtn);
        actions.addClassName("regalo-card-actions");

        footer.add(countSpan, actions);
        body.add(metaRow, cardTitle, desc, footer);

        card.add(mosaic, body);
        return card;
    }

    private Div createMosaicTile(VaadinIcon icon, String labelText, String toneClass) {
        Span label = new Span(labelText);
        label.addClassName("regalo-mosaic-label");
        Div tile = new Div(icon.create(), label);
        tile.addClassName("regalo-mosaic-tile");
        tile.addClassName(toneClass);
        return tile;
    }

    private Span createStatusBadge(int count) {
        Span badge;
        if (count >= 2) {
            badge = new Span(VaadinIcon.STAR.create(), new Span("Most Wanted"));
            badge.addClassName("is-accent");
        } else if (count == 1) {
            badge = new Span("Active");
            badge.addClassName("is-teal");
        } else {
            badge = new Span("New List");
            badge.addClassName("is-coral");
        }
        badge.addClassName("regalo-pill-badge");
        return badge;
    }

    private Section buildTablePanel(List<Wishlist> wishlists) {
        Section panel = new Section();
        panel.addClassName("regalo-surface-panel");

        Grid<Wishlist> grid = new Grid<>();
        grid.addClassName("regalo-grid");
        grid.setAllRowsVisible(true);

        grid.addComponentColumn(wishlist -> {
            Span link = new Span(StringUtils.isNotBlank(wishlist.getName()) ? wishlist.getName() : "Untitled Wishlist");
            link.getStyle().set("font-weight", "600");
            link.getStyle().set("cursor", "pointer");
            link.addClickListener(e -> openWishlist(wishlist.getId()));
            return link;
        }).setHeader("Name").setAutoWidth(true).setFlexGrow(1);

        grid.addComponentColumn(wishlist -> {
            int count = itemCount(wishlist);
            Span badge = new Span(count == 1 ? "1 wish" : count + " wishes");
            badge.addClassName("regalo-pill-badge");
            badge.addClassName(count >= 2 ? "is-accent" : (count == 1 ? "is-teal" : "is-coral"));
            return badge;
        }).setHeader("Wishes").setAutoWidth(true);

        grid.addComponentColumn(wishlist -> {
            Span idSpan = new Span(wishlist.getId());
            idSpan.getStyle().set("font-family", "monospace");
            idSpan.getStyle().set("font-size", "0.82rem");
            idSpan.getStyle().set("color", "var(--regalo-text-muted)");
            return idSpan;
        }).setHeader("ID").setAutoWidth(true);

        grid.addComponentColumn(wishlist -> {
            Button openBtn = new Button("Open", e -> openWishlist(wishlist.getId()));
            openBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
            openBtn.addClassName("regalo-primary-btn");

            Button renameBtn = new Button("Rename", e -> openRenameWishlistDialog(wishlist));
            renameBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
            renameBtn.addClassName("regalo-teal-soft-btn");

            Button deleteBtn = new Button("Delete", e -> openDeleteWishlistDialog(wishlist));
            deleteBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
            deleteBtn.addClassName("regalo-danger-soft-btn");

            HorizontalLayout actions = new HorizontalLayout(openBtn, renameBtn, deleteBtn);
            actions.setSpacing(true);
            actions.setPadding(false);
            return actions;
        }).setHeader("Actions").setAutoWidth(true);

        grid.setItems(wishlists);
        panel.add(grid);
        return panel;
    }

    private Div buildEmptyState() {
        Div empty = new Div();
        empty.addClassName("regalo-empty-state");

        Div icon = new Div(VaadinIcon.GIFT.create());
        icon.addClassName("regalo-empty-icon");

        H3 heading = new H3("No wishlists yet");
        heading.getStyle().set("margin", "0");

        Paragraph text = new Paragraph("Create your first wishlist to start saving gift ideas.");
        text.getStyle().set("margin", "0 0 0.75rem");
        text.getStyle().set("color", "var(--regalo-text-muted)");

        Button createBtn = new Button("Create Wishlist", VaadinIcon.PLUS.create(), e -> openCreateWishlistDialog());
        createBtn.addClassName("regalo-primary-btn");

        empty.add(icon, heading, text, createBtn);
        return empty;
    }

    private Div buildNoSearchMatchesState() {
        Div empty = new Div();
        empty.addClassName("regalo-empty-state");

        H3 heading = new H3("No matching wishlists");
        heading.getStyle().set("margin", "0");

        Paragraph text = new Paragraph("Try a different search term or create a fresh list above.");
        text.getStyle().set("margin", "0");
        text.getStyle().set("color", "var(--regalo-text-muted)");

        empty.add(heading, text);
        return empty;
    }

    private void openCreateWishlistDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Create a new wishlist");
        dialog.setWidth("440px");
        dialog.setMaxWidth("92vw");

        Paragraph helper = new Paragraph("Give your wishlist a name first, then start adding wishes.");
        helper.getStyle().set("margin", "0 0 0.75rem");
        helper.getStyle().set("color", "var(--regalo-text-muted)");
        helper.getStyle().set("font-size", "0.88rem");

        TextField nameField = new TextField("Wishlist Name");
        nameField.setWidthFull();
        nameField.setMaxLength(255);
        nameField.setRequiredIndicatorVisible(true);
        nameField.setPlaceholder("e.g. Birthday Ideas, A happier home");

        dialog.add(helper, nameField);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button createBtn = new Button("Create Wishlist", e -> {
            if (StringUtils.isBlank(nameField.getValue())) {
                nameField.setInvalid(true);
                nameField.setErrorMessage("Please enter a wishlist name");
                return;
            }
            WishlistEntity created = wishlistService.createNewWishlist(nameField.getValue());
            dialog.close();
            MainLayout mainLayout = findAncestor(MainLayout.class);
            if (mainLayout != null) {
                mainLayout.refreshNavSummary();
            }
            openWishlist(created.getWishlistId().toString());
        });
        createBtn.addClassName("regalo-primary-btn");
        createBtn.addClickShortcut(Key.ENTER);

        dialog.getFooter().add(cancelBtn, createBtn);
        dialog.open();
        nameField.focus();
    }

    private void openRenameWishlistDialog(Wishlist wishlist) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Rename wishlist");
        dialog.setWidth("420px");
        dialog.setMaxWidth("92vw");

        TextField nameField = new TextField("New Wishlist Name");
        nameField.setWidthFull();
        nameField.setMaxLength(255);
        nameField.setRequiredIndicatorVisible(true);
        nameField.setValue(wishlist.getName() != null ? wishlist.getName() : "");

        dialog.add(nameField);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button saveBtn = new Button("Save Name", e -> {
            if (StringUtils.isBlank(nameField.getValue())) {
                nameField.setInvalid(true);
                nameField.setErrorMessage("Please enter a wishlist name");
                return;
            }
            try {
                wishlistService.renameWishlist(wishlist.getId(), nameField.getValue(), wishlist.getVersion());
                dialog.close();
                reloadData();
            } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
                dialog.close();
                Notification n = Notification.show(
                        "This wishlist was modified in another session. Reloading the latest version.",
                        5000,
                        Notification.Position.MIDDLE);
                n.addThemeVariants(NotificationVariant.LUMO_ERROR);
                reloadData();
            }
        });
        saveBtn.addClassName("regalo-primary-btn");
        saveBtn.addClickShortcut(Key.ENTER);

        dialog.getFooter().add(cancelBtn, saveBtn);
        dialog.open();
        nameField.focus();
    }

    private void openDeleteWishlistDialog(Wishlist wishlist) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Delete wishlist");
        dialog.setWidth("420px");
        dialog.setMaxWidth("92vw");

        Paragraph body = new Paragraph();
        body.getStyle().set("margin", "0");
        body.add(new Span("Are you sure you want to delete "));
        Span nameStrong = new Span(StringUtils.isNotBlank(wishlist.getName()) ? wishlist.getName() : "this wishlist");
        nameStrong.getStyle().set("font-weight", "700");
        body.add(nameStrong);
        body.add(new Span("? All saved wishes in it will be removed. This action cannot be undone."));

        dialog.add(body);

        Button cancelBtn = new Button("No, keep it", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button confirmBtn = new Button("Yes, delete", e -> {
            wishlistService.deleteWishlistById(wishlist.getId());
            dialog.close();
            reloadData();
        });
        confirmBtn.addClassName("regalo-danger-btn");

        dialog.getFooter().add(cancelBtn, confirmBtn);
        dialog.open();
    }

    private void openWishlist(String wishlistId) {
        getUI().ifPresent(ui -> ui.navigate(WishlistView.class, wishlistId));
    }

    private int itemCount(Wishlist wishlist) {
        return wishlist.getWishlistItems() != null ? wishlist.getWishlistItems().size() : 0;
    }
}
