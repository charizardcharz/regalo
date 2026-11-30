/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.views;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Section;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import jakarta.annotation.security.PermitAll;
import jakarta.persistence.OptimisticLockException;
import net.arcatanium.regalo.layouts.MainLayout;
import net.arcatanium.regalo.model.MoveDirection;
import net.arcatanium.regalo.model.Wishlist;
import net.arcatanium.regalo.model.WishlistItem;
import net.arcatanium.regalo.service.WishlistService;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

@Route(value = "wishlist", layout = MainLayout.class)
@PageTitle("Regalo · Wishlist")
@PermitAll
public class WishlistView extends Div implements HasUrlParameter<String> {

    private final WishlistService wishlistService;
    private Wishlist wishlist;

    public WishlistView(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
        addClassName("regalo-workspace");
    }

    @Override
    public void setParameter(BeforeEvent event, String parameter) {
        showWishlist(parameter);
    }

    private void showWishlist(String wishlistId) {
        removeAll();
        Optional<Wishlist> wishlistOpt = wishlistService.getWishlistById(wishlistId);

        if (wishlistOpt.isEmpty()) {
            getUI().ifPresent(ui -> ui.getPage().setTitle("Regalo · Wishlist Not Found"));
            add(buildNotFoundState());
            return;
        }

        wishlist = wishlistOpt.get();
        getUI().ifPresent(ui -> ui.getPage().setTitle("Regalo · " + wishlist.getName()));
        MainLayout mainLayout = findAncestor(MainLayout.class);
        if (mainLayout != null) {
            mainLayout.refreshNavSummary();
        }

        List<WishlistItem> items = wishlist.getWishlistItems() != null ? wishlist.getWishlistItems() : List.of();
        int count = items.size();

        // Back link
        RouterLink backLink = new RouterLink("← Back to My wishlists", WishlistDirectoryView.class);
        backLink.addClassName("regalo-back-link");
        add(backLink);

        // Header with inline rename + top actions
        Header topbar = new Header();
        topbar.addClassName("regalo-topbar");

        Div headingBlock = buildHeadingBlock(count);

        Button addItemBtn = new Button("Add Item", VaadinIcon.PLUS.create(), e -> openAddItemDialog());
        addItemBtn.addClassName("regalo-primary-btn");

        Button deleteWishlistBtn = new Button("Delete Wishlist", VaadinIcon.TRASH.create(), e -> openDeleteWishlistDialog());
        deleteWishlistBtn.addClassName("regalo-danger-soft-btn");

        Div topbarActions = new Div(addItemBtn, deleteWishlistBtn);
        topbarActions.addClassName("regalo-topbar-actions");

        topbar.add(headingBlock, topbarActions);
        add(topbar);

        if (items.isEmpty()) {
            add(buildEmptyItemsState());
        } else {
            add(buildItemsGridSection(items));
        }
    }

    private Div buildHeadingBlock(int count) {
        Div block = new Div();

        H1 title = new H1(StringUtils.hasText(wishlist.getName()) ? wishlist.getName() : "Untitled Wishlist");
        title.addClassName("regalo-section-title");

        Button renameToggleBtn = new Button("Rename", VaadinIcon.PENCIL.create());
        renameToggleBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
        renameToggleBtn.addClassName("regalo-outline-btn");

        Span countBadge = new Span(count == 1 ? "1 wish" : count + " wishes");
        countBadge.addClassName("regalo-pill-badge");
        countBadge.addClassName("is-accent");

        Div titleRow = new Div(title, renameToggleBtn, countBadge);
        titleRow.addClassName("regalo-title-row");

        // Inline Rename Form
        TextField renameInput = new TextField();
        renameInput.setAriaLabel("Wishlist name");
        renameInput.setMaxLength(255);
        renameInput.setValue(wishlist.getName() != null ? wishlist.getName() : "");
        renameInput.setWidth("280px");

        Div inlineRenameRow = new Div();
        inlineRenameRow.addClassName("regalo-inline-rename");
        inlineRenameRow.setVisible(false);

        Button saveRenameBtn = new Button("Save", e -> {
            if (!StringUtils.hasText(renameInput.getValue())) {
                renameInput.setInvalid(true);
                renameInput.setErrorMessage("Name is required");
                return;
            }
            executeWithConflictHandling(() -> {
                wishlistService.renameWishlist(wishlist.getId(), renameInput.getValue(), wishlist.getVersion());
                refreshView();
            });
        });
        saveRenameBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
        saveRenameBtn.addClassName("regalo-primary-btn");

        Button cancelRenameBtn = new Button("Cancel", e -> {
            renameInput.setValue(wishlist.getName() != null ? wishlist.getName() : "");
            renameInput.setInvalid(false);
            inlineRenameRow.setVisible(false);
            titleRow.setVisible(true);
        });
        cancelRenameBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
        cancelRenameBtn.addClassName("regalo-outline-btn");

        renameInput.addKeyDownListener(Key.ENTER, e -> saveRenameBtn.click());
        renameInput.addKeyDownListener(Key.ESCAPE, e -> cancelRenameBtn.click());

        inlineRenameRow.add(renameInput, saveRenameBtn, cancelRenameBtn);

        renameToggleBtn.addClickListener(e -> {
            titleRow.setVisible(false);
            inlineRenameRow.setVisible(true);
            renameInput.setValue(wishlist.getName() != null ? wishlist.getName() : "");
            renameInput.focus();
        });

        Paragraph subtitle = new Paragraph(
                "Star your Most Wanted items, reorder priorities, or add and edit wishes right here.");
        subtitle.addClassName("regalo-section-subtitle");

        block.add(titleRow, inlineRenameRow, subtitle);
        return block;
    }

    private Section buildItemsGridSection(List<WishlistItem> items) {
        Section panel = new Section();
        panel.addClassName("regalo-surface-panel");

        Grid<WishlistItem> grid = new Grid<>();
        grid.addClassName("regalo-grid");
        grid.setAllRowsVisible(true);

        // Star (Most Wanted, persisted in browser localStorage)
        grid.addComponentColumn(item -> createStarButton(wishlist.getId() + ":" + item.getNumber()))
                .setHeader("Star")
                .setWidth("76px")
                .setFlexGrow(0);

        grid.addColumn(WishlistItem::getNumber)
                .setHeader("#")
                .setWidth("68px")
                .setFlexGrow(0);

        grid.addComponentColumn(item -> {
            Span name = new Span(StringUtils.hasText(item.getName()) ? item.getName() : "—");
            name.getStyle().set("font-weight", "600");
            return name;
        }).setHeader("Name").setAutoWidth(true).setFlexGrow(1);

        grid.addComponentColumn(item -> {
            Span desc = new Span(StringUtils.hasText(item.getDescription()) ? item.getDescription() : "");
            desc.getStyle().set("color", "var(--regalo-text-muted)");
            desc.getStyle().set("white-space", "normal");
            return desc;
        }).setHeader("Description").setFlexGrow(2);

        grid.addComponentColumn(item -> {
            String url = item.getUrl();
            if (StringUtils.hasText(url) && (url.startsWith("http://") || url.startsWith("https://"))) {
                Anchor link = new Anchor(url, url + " ↗");
                link.setTarget("_blank");
                link.getElement().setAttribute("rel", "noopener noreferrer");
                link.addClassName("regalo-external-link");
                return link;
            }
            return new Span(StringUtils.hasText(url) ? url : "");
        }).setHeader("Location").setFlexGrow(1);

        int itemCount = CollectionUtils.size(items);
        grid.addComponentColumn(item -> {
            Button moveUpBtn = new Button(VaadinIcon.ARROW_UP.create(), e -> executeWithConflictHandling(() -> {
                wishlistService.moveWishlistItem(wishlist.getId(), item.getNumber(), MoveDirection.UP);
                refreshView();
            }));
            moveUpBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            moveUpBtn.setEnabled(item.getNumber() != null && item.getNumber() > 1);
            moveUpBtn.getElement().setAttribute("aria-label", "Move item up");
            moveUpBtn.getElement().setAttribute("title", "Move up");

            Button moveDownBtn = new Button(VaadinIcon.ARROW_DOWN.create(), e -> executeWithConflictHandling(() -> {
                wishlistService.moveWishlistItem(wishlist.getId(), item.getNumber(), MoveDirection.DOWN);
                refreshView();
            }));
            moveDownBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            moveDownBtn.setEnabled(item.getNumber() != null && item.getNumber() < itemCount);
            moveDownBtn.getElement().setAttribute("aria-label", "Move item down");
            moveDownBtn.getElement().setAttribute("title", "Move down");

            Button editBtn = new Button("Edit", VaadinIcon.PENCIL.create(), e -> openEditItemDialog(item));
            editBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
            editBtn.addClassName("regalo-teal-soft-btn");

            Button deleteBtn = new Button(VaadinIcon.TRASH.create(), e -> openDeleteItemDialog(item));
            deleteBtn.addThemeVariants(ButtonVariant.LUMO_SMALL);
            deleteBtn.addClassName("regalo-danger-soft-btn");
            deleteBtn.getElement().setAttribute("aria-label", "Delete item");
            deleteBtn.getElement().setAttribute("title", "Delete item");

            HorizontalLayout actions = new HorizontalLayout(moveUpBtn, moveDownBtn, editBtn, deleteBtn);
            actions.setSpacing(false);
            actions.setPadding(false);
            actions.getStyle().set("gap", "0.35rem");
            return actions;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);

        grid.setItems(items);
        panel.add(grid);
        return panel;
    }

    private Button createStarButton(String starKey) {
        Button starBtn = new Button(VaadinIcon.STAR_O.create());
        starBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        starBtn.addClassName("regalo-star-btn");
        starBtn.getElement().setAttribute("aria-label", "Toggle Most Wanted star");
        starBtn.getElement().setAttribute("title", "Mark as Most Wanted");

        starBtn.addAttachListener(attachEvent -> {
            UI ui = attachEvent.getUI();
            if (ui != null) {
                ui.getPage().executeJs("""
                        try {
                            var raw = localStorage.getItem('regalo.starredItems');
                            var map = raw ? JSON.parse(raw) : {};
                            return Boolean(map[$0]);
                        } catch (e) { return false; }
                        """, starKey).then(Boolean.class, starred -> applyStarVisual(starBtn, Boolean.TRUE.equals(starred)));
            }
        });

        starBtn.addClickListener(e -> {
            UI ui = e.getSource().getUI().orElse(UI.getCurrent());
            if (ui == null) {
                return;
            }
            ui.getPage().executeJs("""
                    try {
                        var raw = localStorage.getItem('regalo.starredItems');
                        var map = raw ? JSON.parse(raw) : {};
                        var next = !Boolean(map[$0]);
                        if (next) { map[$0] = true; } else { delete map[$0]; }
                        localStorage.setItem('regalo.starredItems', JSON.stringify(map));
                        return next;
                    } catch (e) { return false; }
                    """, starKey).then(Boolean.class, starred -> applyStarVisual(starBtn, Boolean.TRUE.equals(starred)));
        });

        return starBtn;
    }

    private void applyStarVisual(Button starBtn, boolean starred) {
        starBtn.setIcon(starred ? VaadinIcon.STAR.create() : VaadinIcon.STAR_O.create());
        starBtn.setClassName("is-starred", starred);
        starBtn.getElement().setAttribute("aria-pressed", String.valueOf(starred));
    }

    private Div buildEmptyItemsState() {
        Div empty = new Div();
        empty.addClassName("regalo-empty-state");

        Div icon = new Div(VaadinIcon.STAR_O.create());
        icon.addClassName("regalo-empty-icon");

        H3 heading = new H3("This wishlist is empty");
        heading.getStyle().set("margin", "0");

        Paragraph text = new Paragraph("Add your first gift idea with notes and a store link.");
        text.getStyle().set("margin", "0 0 0.75rem");
        text.getStyle().set("color", "var(--regalo-text-muted)");

        Button addBtn = new Button("Add First Item", VaadinIcon.PLUS.create(), e -> openAddItemDialog());
        addBtn.addClassName("regalo-primary-btn");

        empty.add(icon, heading, text, addBtn);
        return empty;
    }

    private Div buildNotFoundState() {
        Div empty = new Div();
        empty.addClassName("regalo-empty-state");

        H3 heading = new H3("Wishlist not found");
        heading.getStyle().set("margin", "0");

        Paragraph text = new Paragraph("This wishlist may have been deleted or the link is invalid.");
        text.getStyle().set("margin", "0 0 0.75rem");
        text.getStyle().set("color", "var(--regalo-text-muted)");

        Button backBtn = new Button("Back to My wishlists", e ->
                getUI().ifPresent(ui -> ui.navigate(WishlistDirectoryView.class)));
        backBtn.addClassName("regalo-primary-btn");

        empty.add(heading, text, backBtn);
        return empty;
    }

    private void openAddItemDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Add a new item");
        dialog.setWidth("460px");
        dialog.setMaxWidth("92vw");

        VerticalLayout form = new VerticalLayout();
        form.setPadding(false);
        form.setSpacing(false);
        form.getStyle().set("gap", "0.75rem");
        form.setWidthFull();

        TextField nameField = new TextField("Item Name");
        nameField.setWidthFull();
        nameField.setMaxLength(255);
        nameField.setRequiredIndicatorVisible(true);
        nameField.setPlaceholder("e.g. Ceramic Lamp");

        TextArea descField = new TextArea("Description");
        descField.setWidthFull();
        descField.setMaxLength(2048);
        descField.setPlaceholder("Notes, size, color, preference...");

        TextField urlField = new TextField("Location / URL");
        urlField.setWidthFull();
        urlField.setMaxLength(2048);
        urlField.setPlaceholder("https://... or store name");

        form.add(nameField, descField, urlField);
        dialog.add(form);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button saveBtn = new Button("Add Item", e -> {
            if (!StringUtils.hasText(nameField.getValue())) {
                nameField.setInvalid(true);
                nameField.setErrorMessage("Item name is required");
                return;
            }
            WishlistItem newItem = WishlistItem.builder()
                    .name(nameField.getValue().trim())
                    .description(normalizeOptional(descField.getValue()))
                    .url(normalizeOptional(urlField.getValue()))
                    .build();
            executeWithConflictHandling(() -> {
                wishlistService.addWishlistItem(wishlist.getId(), newItem);
                dialog.close();
                refreshView();
            });
        });
        saveBtn.addClassName("regalo-primary-btn");

        dialog.getFooter().add(cancelBtn, saveBtn);
        dialog.open();
        nameField.focus();
    }

    private void openEditItemDialog(WishlistItem item) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Edit item");
        dialog.setWidth("460px");
        dialog.setMaxWidth("92vw");

        VerticalLayout form = new VerticalLayout();
        form.setPadding(false);
        form.setSpacing(false);
        form.getStyle().set("gap", "0.75rem");
        form.setWidthFull();

        TextField nameField = new TextField("Item Name");
        nameField.setWidthFull();
        nameField.setMaxLength(255);
        nameField.setRequiredIndicatorVisible(true);
        nameField.setValue(item.getName() != null ? item.getName() : "");

        TextArea descField = new TextArea("Description");
        descField.setWidthFull();
        descField.setMaxLength(2048);
        descField.setValue(item.getDescription() != null ? item.getDescription() : "");

        TextField urlField = new TextField("Location / URL");
        urlField.setWidthFull();
        urlField.setMaxLength(2048);
        urlField.setValue(item.getUrl() != null ? item.getUrl() : "");

        form.add(nameField, descField, urlField);
        dialog.add(form);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button saveBtn = new Button("Save Changes", e -> {
            if (!StringUtils.hasText(nameField.getValue())) {
                nameField.setInvalid(true);
                nameField.setErrorMessage("Item name is required");
                return;
            }
            WishlistItem updated = WishlistItem.builder()
                    .number(item.getNumber())
                    .name(nameField.getValue().trim())
                    .description(normalizeOptional(descField.getValue()))
                    .url(normalizeOptional(urlField.getValue()))
                    .build();
            executeWithConflictHandling(() -> {
                wishlistService.updateWishlistItem(wishlist.getId(), item.getNumber(), updated);
                dialog.close();
                refreshView();
            });
        });
        saveBtn.addClassName("regalo-primary-btn");

        dialog.getFooter().add(cancelBtn, saveBtn);
        dialog.open();
        nameField.focus();
    }

    private void openDeleteItemDialog(WishlistItem item) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Delete item");
        dialog.setWidth("400px");
        dialog.setMaxWidth("92vw");

        Paragraph body = new Paragraph();
        body.getStyle().set("margin", "0");
        body.add(new Span("Are you sure you want to remove "));
        Span itemName = new Span(StringUtils.hasText(item.getName()) ? item.getName() : "this item");
        itemName.getStyle().set("font-weight", "700");
        body.add(itemName);
        body.add(new Span(" from your wishlist?"));
        dialog.add(body);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button confirmBtn = new Button("Delete Item", e -> executeWithConflictHandling(() -> {
            wishlistService.deleteWishlistItemByKey(wishlist.getId(), item.getNumber());
            dialog.close();
            refreshView();
        }));
        confirmBtn.addClassName("regalo-danger-btn");

        dialog.getFooter().add(cancelBtn, confirmBtn);
        dialog.open();
    }

    private void openDeleteWishlistDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Delete wishlist");
        dialog.setWidth("420px");
        dialog.setMaxWidth("92vw");

        Paragraph body = new Paragraph();
        body.getStyle().set("margin", "0");
        body.add(new Span("Are you sure you want to delete "));
        Span nameStrong = new Span(StringUtils.hasText(wishlist.getName()) ? wishlist.getName() : "this wishlist");
        nameStrong.getStyle().set("font-weight", "700");
        body.add(nameStrong);
        body.add(new Span("? All saved wishes in it will be removed. This action cannot be undone."));
        dialog.add(body);

        Button cancelBtn = new Button("No, keep it", e -> dialog.close());
        cancelBtn.addClassName("regalo-outline-btn");

        Button confirmBtn = new Button("Yes, delete", e -> {
            wishlistService.deleteWishlistById(wishlist.getId());
            dialog.close();
            MainLayout mainLayout = findAncestor(MainLayout.class);
        if (mainLayout != null) {
            mainLayout.refreshNavSummary();
        }
            getUI().ifPresent(ui -> ui.navigate(WishlistDirectoryView.class));
        });
        confirmBtn.addClassName("regalo-danger-btn");

        dialog.getFooter().add(cancelBtn, confirmBtn);
        dialog.open();
    }

    private void executeWithConflictHandling(Runnable action) {
        try {
            action.run();
        } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
            Notification notification = Notification.show(
                    "This wishlist was modified by another session. Reloading the latest version.",
                    5000,
                    Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
            refreshView();
        }
    }

    private void refreshView() {
        showWishlist(wishlist.getId());
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
