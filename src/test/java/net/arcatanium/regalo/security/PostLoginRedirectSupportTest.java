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
