/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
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
