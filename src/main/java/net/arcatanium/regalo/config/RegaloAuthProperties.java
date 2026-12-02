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
