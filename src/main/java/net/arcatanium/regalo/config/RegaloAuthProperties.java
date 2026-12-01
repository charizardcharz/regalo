/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.config;

import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "regalo.auth")
@Data
public class RegaloAuthProperties {

    /**
     * Master authentication toggle. Set to false only on trusted private networks.
     */
    private boolean enabled = true;

    private Dev dev = new Dev();

    private Local local = new Local();

    /**
     * Static API keys allowed to authenticate against /api/** via X-API-Key or Authorization: Bearer.
     */
    private List<String> apiKeys = new ArrayList<>();

    public List<String> getConfiguredApiKeys() {
        if (apiKeys == null) {
            return List.of();
        }
        return apiKeys.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .distinct()
                .toList();
    }

    @Data
    public static class Dev {
        private boolean enabled = false;
    }

    @Data
    public static class Local {
        private boolean enabled = true;
        private boolean registrationEnabled = true;
        private String bootstrapUsername;
        private String bootstrapPassword;
        private String bootstrapDisplayName = "Admin";
    }
}
