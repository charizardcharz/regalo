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

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Creates light/dark mode toggle buttons synchronized with localStorage ('regalo.theme')
 * and both Vaadin Lumo's theme="dark" and data-theme="dark" attributes.
 */
public final class ThemeToggleSupport {

    private ThemeToggleSupport() {
    }

    public static Button createToggleButton(boolean compact) {
        Button button = new Button();
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        button.addClassName("regalo-theme-toggle");
        if (compact) {
            button.addClassName("regalo-theme-toggle-compact");
            button.getElement().setAttribute("aria-label", "Toggle dark mode");
            button.getElement().setAttribute("title", "Toggle dark mode");
        }

        updateButtonAppearance(button, false, compact);

        button.addAttachListener(event -> syncFromBrowser(event.getUI(), button, compact));

        button.addClickListener(event -> {
            UI ui = event.getSource().getUI().orElse(UI.getCurrent());
            if (ui == null) {
                return;
            }
            ui.getPage().executeJs("""
                    var current = document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
                    var next = current === 'dark' ? 'light' : 'dark';
                    try { localStorage.setItem('regalo.theme', next); } catch (e) {}
                    document.documentElement.setAttribute('data-theme', next);
                    if (next === 'dark') {
                        document.documentElement.setAttribute('theme', 'dark');
                    } else {
                        document.documentElement.removeAttribute('theme');
                    }
                    return next === 'dark';
                    """).then(Boolean.class, isDark -> updateButtonAppearance(button, Boolean.TRUE.equals(isDark), compact));
        });

        return button;
    }

    private static void syncFromBrowser(UI ui, Button button, boolean compact) {
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs("return document.documentElement.getAttribute('data-theme') === 'dark';")
                .then(Boolean.class, isDark -> updateButtonAppearance(button, Boolean.TRUE.equals(isDark), compact));
    }

    private static void updateButtonAppearance(Button button, boolean isDark, boolean compact) {
        button.setIcon(isDark ? VaadinIcon.SUN_O.create() : VaadinIcon.MOON_O.create());
        if (!compact) {
            button.setText(isDark ? "Light mode" : "Dark mode");
        }
        button.getElement().setAttribute("aria-label", isDark ? "Switch to light mode" : "Switch to dark mode");
        button.getElement().setAttribute("aria-pressed", String.valueOf(isDark));
    }
}
