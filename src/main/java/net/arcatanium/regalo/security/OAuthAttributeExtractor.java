/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import org.springframework.util.StringUtils;

import java.util.Map;

final class OAuthAttributeExtractor {

    record OAuthProfile(String email, String firstName, String lastName) {
    }

    private OAuthAttributeExtractor() {
    }

    static OAuthProfile extract(Map<String, Object> attributes) {
        String email = firstString(attributes, "email");
        String firstName = firstString(attributes, "given_name", "first_name");
        String lastName = firstString(attributes, "family_name", "last_name");

        if (!StringUtils.hasText(firstName)) {
            String fullName = firstString(attributes, "name");
            if (StringUtils.hasText(fullName)) {
                String[] parts = fullName.trim().split("\\s+", 2);
                firstName = parts[0];
                if (!StringUtils.hasText(lastName) && parts.length > 1) {
                    lastName = parts[1];
                }
            }
        }

        return new OAuthProfile(email, firstName, lastName);
    }

    private static String firstString(Map<String, Object> attributes, String... keys) {
        if (attributes == null) {
            return null;
        }
        for (String key : keys) {
            Object value = attributes.get(key);
            if (value instanceof String str && StringUtils.hasText(str)) {
                return str.trim();
            }
        }
        return null;
    }
}
