/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PostLoginRedirectSupportTest {

    @Test
    void resolvesRememberedSessionTargetAndConsumesIt() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        PostLoginRedirectSupport.rememberTarget(request, "/wishlist/abc-123");

        assertEquals("/wishlist/abc-123", PostLoginRedirectSupport.resolveAndConsumeTarget(request, response));
        assertEquals("/", PostLoginRedirectSupport.resolveAndConsumeTarget(request, response));
    }

    @Test
    void resolvesSavedSpringSecurityRequestCacheTarget() {
        MockHttpServletRequest initialRequest = new MockHttpServletRequest("GET", "/wishlist/xyz-789");
        initialRequest.setServerName("localhost");
        initialRequest.setServerPort(6969);
        MockHttpServletResponse initialResponse = new MockHttpServletResponse();

        new HttpSessionRequestCache().saveRequest(initialRequest, initialResponse);

        MockHttpServletRequest loginRequest = new MockHttpServletRequest("POST", "/login");
        loginRequest.setSession(initialRequest.getSession(false));
        MockHttpServletResponse loginResponse = new MockHttpServletResponse();

        assertEquals("/wishlist/xyz-789", PostLoginRedirectSupport.resolveAndConsumeTarget(loginRequest, loginResponse));
        assertEquals("/", PostLoginRedirectSupport.resolveAndConsumeTarget(loginRequest, loginResponse));
    }

    @Test
    void rejectsUnsafeOrInternalRedirectTargets() {
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("https://evil.example/steal"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("//evil.example/steal"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("/login"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("/login?error"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("/logout"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("/error"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("/VAADIN/static/foo.js"));
        assertNull(PostLoginRedirectSupport.sanitizeRelativeTarget("/?v-r=uidl&v-uiId=0"));
        assertEquals("/wishlists", PostLoginRedirectSupport.sanitizeRelativeTarget("/wishlists"));
        assertEquals("/wishlist/123?tab=items", PostLoginRedirectSupport.sanitizeRelativeTarget("/wishlist/123?tab=items"));
    }
}
