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

package net.arcatanium.regalo.security;

import org.apache.commons.lang3.StringUtils;

import java.util.Map;

final class OAuthAttributeExtractor {

    record OAuthProfile(String email, boolean emailVerified, String firstName, String lastName) {
    }

    private OAuthAttributeExtractor() {
    }

    static OAuthProfile extract(Map<String, Object> attributes, String registrationId) {
        String email = firstString(attributes, "email");
        boolean emailVerified = isEmailVerified(attributes, registrationId, email);
        String firstName = firstString(attributes, "given_name", "first_name");
        String lastName = firstString(attributes, "family_name", "last_name");

        if (StringUtils.isBlank(firstName)) {
            String fullName = firstString(attributes, "name");
            if (StringUtils.isNotBlank(fullName)) {
                String[] parts = fullName.trim().split("\\s+", 2);
                firstName = parts[0];
                if (StringUtils.isBlank(lastName) && parts.length > 1) {
                    lastName = parts[1];
                }
            }
        }

        return new OAuthProfile(email, emailVerified, firstName, lastName);
    }

    private static boolean isEmailVerified(Map<String, Object> attributes, String registrationId, String email) {
        if (StringUtils.isBlank(email)) {
            return false;
        }
        if (attributes != null && attributes.containsKey("email_verified")) {
            Object value = attributes.get("email_verified");
            if (value instanceof Boolean bool) {
                return bool;
            }
            if (value instanceof String str) {
                return Boolean.parseBoolean(str.trim());
            }
            return false;
        }
        // Facebook Graph API (/me) omits email_verified and only returns verified emails
        return "facebook".equalsIgnoreCase(registrationId);
    }

    private static String firstString(Map<String, Object> attributes, String... keys) {
        if (attributes == null) {
            return null;
        }
        for (String key : keys) {
            Object value = attributes.get(key);
            if (value instanceof String str && StringUtils.isNotBlank(str)) {
                return str.trim();
            }
        }
        return null;
    }
}
