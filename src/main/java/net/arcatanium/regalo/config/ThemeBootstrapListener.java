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

package net.arcatanium.regalo.config;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.DataNode;
import org.springframework.stereotype.Component;

/**
 * Injects a tiny synchronous theme initializer into the HTML head so light/dark
 * mode is applied before first paint with zero theme flash.
 */
@Component
public class ThemeBootstrapListener implements VaadinServiceInitListener {

    private static final String THEME_INIT_SCRIPT = """
            (function () {
                try {
                    var stored = localStorage.getItem('regalo.theme');
                    var prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
                    var theme = (stored === 'dark' || stored === 'light') ? stored : (prefersDark ? 'dark' : 'light');
                    document.documentElement.setAttribute('data-theme', theme);
                    if (theme === 'dark') {
                        document.documentElement.setAttribute('theme', 'dark');
                    } else {
                        document.documentElement.removeAttribute('theme');
                    }
                } catch (e) {
                    // Fallback to default light theme if storage is unavailable
                }
            })();
            """;

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addIndexHtmlRequestListener(response ->
                response.getDocument().head()
                        .appendElement("script")
                        .appendChild(new DataNode(THEME_INIT_SCRIPT)));
    }
}
