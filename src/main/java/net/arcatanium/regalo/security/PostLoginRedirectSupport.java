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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

import java.net.URI;

/**
 * Resolves and sanitizes the user's originally requested URL so authentication
 * (local login, sign-up, dev login, or OAuth2) returns them to their intended page.
 */
public final class PostLoginRedirectSupport {

    public static final String SESSION_REDIRECT_ATTR = "REGALO_POST_LOGIN_REDIRECT";
    private static final String DEFAULT_TARGET = "/";

    private static final RequestCache REQUEST_CACHE = new HttpSessionRequestCache();

    private PostLoginRedirectSupport() {
    }

    public static void rememberTarget(HttpServletRequest request, String rawTarget) {
        if (request == null) {
            return;
        }
        String safe = sanitizeRelativeTarget(rawTarget);
        if (safe != null) {
            request.getSession(true).setAttribute(SESSION_REDIRECT_ATTR, safe);
        }
    }

    public static String resolveAndConsumeTarget(HttpServletRequest request, HttpServletResponse response) {
        if (request == null) {
            return DEFAULT_TARGET;
        }

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object savedAttr = session.getAttribute(SESSION_REDIRECT_ATTR);
            if (savedAttr instanceof String str) {
                session.removeAttribute(SESSION_REDIRECT_ATTR);
                String safe = sanitizeRelativeTarget(str);
                if (safe != null) {
                    if (response != null) {
                        REQUEST_CACHE.removeRequest(request, response);
                    }
                    return safe;
                }
            }
        }

        if (response != null) {
            SavedRequest savedRequest = REQUEST_CACHE.getRequest(request, response);
            if (savedRequest != null) {
                REQUEST_CACHE.removeRequest(request, response);
                String safe = sanitizeSavedUrl(savedRequest.getRedirectUrl());
                if (safe != null) {
                    return safe;
                }
            }
        }

        return DEFAULT_TARGET;
    }

    public static String sanitizeSavedUrl(String redirectUrl) {
        if (StringUtils.isBlank(redirectUrl)) {
            return null;
        }
        try {
            URI uri = URI.create(redirectUrl.trim());
            String path = uri.getRawPath();
            if (StringUtils.isBlank(path)) {
                return null;
            }
            String cleanedQuery = stripContinueParam(uri.getRawQuery());
            String relative = StringUtils.isNotBlank(cleanedQuery)
                    ? path + "?" + cleanedQuery
                    : path;
            return sanitizeRelativeTarget(relative);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String stripContinueParam(String rawQuery) {
        if (StringUtils.isBlank(rawQuery)) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String part : rawQuery.split("&")) {
            if (part.isEmpty() || "continue".equals(part) || part.startsWith("continue=")) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append('&');
            }
            sb.append(part);
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    public static String sanitizeRelativeTarget(String target) {
        if (StringUtils.isBlank(target)) {
            return null;
        }
        String trimmed = target.trim();
        if (!trimmed.startsWith("/") || trimmed.startsWith("//")
                || trimmed.contains("\r") || trimmed.contains("\n")) {
            return null;
        }

        String pathOnly = trimmed;
        int queryIdx = trimmed.indexOf('?');
        String query = "";
        if (queryIdx >= 0) {
            pathOnly = trimmed.substring(0, queryIdx);
            query = trimmed.substring(queryIdx + 1);
        }

        if (pathOnly.equals("/login")
                || pathOnly.startsWith("/login/")
                || pathOnly.equals("/logout")
                || pathOnly.equals("/dev-login")
                || pathOnly.equals("/error")
                || pathOnly.equals("/favicon.ico")
                || pathOnly.startsWith("/oauth2/")
                || pathOnly.startsWith("/VAADIN/")
                || pathOnly.startsWith("/sw.js")
                || pathOnly.startsWith("/sw-runtime-resources")
                || query.contains("v-r=")) {
            return null;
        }

        return trimmed;
    }
}
