/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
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
