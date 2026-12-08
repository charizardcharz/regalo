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
