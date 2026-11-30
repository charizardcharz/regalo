/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.ui;

import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.RouterLink;
import net.arcatanium.regalo.views.WishlistDirectoryView;

public final class RegaloBrandComponent {

    private RegaloBrandComponent() {
    }

    public static RouterLink createBrandLink() {
        RouterLink link = new RouterLink();
        link.setRoute(WishlistDirectoryView.class);
        link.addClassName("regalo-brand");

        Span mark = new Span(VaadinIcon.HEART_O.create());
        mark.addClassName("regalo-brand-mark");
        mark.getElement().setAttribute("aria-hidden", "true");

        Span name = new Span("Regalo");
        name.addClassName("regalo-brand-name");

        link.add(mark, name);
        return link;
    }

    public static Span createBrandStatic() {
        Span brand = new Span();
        brand.addClassName("regalo-brand");

        Span mark = new Span(VaadinIcon.HEART_O.create());
        mark.addClassName("regalo-brand-mark");
        mark.getElement().setAttribute("aria-hidden", "true");

        Span name = new Span("Regalo");
        name.addClassName("regalo-brand-name");

        brand.add(mark, name);
        return brand;
    }
}
