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

package net.arcatanium.regalo;

import net.arcatanium.regalo.model.jpa.WishlistEntity;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.service.WishlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "regalo.auth.api-keys=secret-key-1,secret-key-2"
        })
class SecurityAndApiKeyTests {

    @LocalServerPort
    private int port;

    @Autowired
    private WishlistService wishlistService;

    @Autowired
    private AuthService authService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    @Test
    void unauthenticatedApiRequestReturns401NotRedirect() throws Exception {
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/wishlists")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.statusCode());
    }

    @Test
    void invalidApiKeyReturns401() throws Exception {
        HttpResponse<String> headerResp = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/wishlists"))
                        .header("X-API-Key", "wrong-key")
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(HttpStatus.UNAUTHORIZED.value(), headerResp.statusCode());

        HttpResponse<String> bearerResp = httpClient.send(
                HttpRequest.newBuilder(uri("/api/v1/wishlists"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-key")
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(HttpStatus.UNAUTHORIZED.value(), bearerResp.statusCode());
    }

    @Test
    void validApiKeyViaHeaderAndBearerAuthenticatesApiRequests() throws Exception {
        WishlistEntity created = wishlistService.createNewWishlist("API Key Test List");
        String wishlistId = created.getWishlistId().toString();

        try {
            HttpResponse<String> headerResp = httpClient.send(
                    HttpRequest.newBuilder(uri("/api/v1/wishlist/" + wishlistId))
                            .header("X-API-Key", "secret-key-1")
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(HttpStatus.OK.value(), headerResp.statusCode());
            assertTrue(headerResp.body().contains("API Key Test List"));

            HttpResponse<String> bearerResp = httpClient.send(
                    HttpRequest.newBuilder(uri("/api/v1/wishlist/" + wishlistId))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer secret-key-2")
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(HttpStatus.OK.value(), bearerResp.statusCode());
            assertTrue(bearerResp.body().contains("API Key Test List"));
        } finally {
            wishlistService.deleteWishlistById(wishlistId);
        }
    }

    @Test
    void unauthenticatedWebRequestRedirectsToLogin() throws Exception {
        for (String path : new String[]{"/", "/wishlists", "/wishlist/test-id", "/wishlist/display?id=test"}) {
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(uri(path)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(HttpStatus.FOUND.value(), response.statusCode(),
                    "Expected 302 redirect for unauthenticated path: " + path);
            String location = response.headers().firstValue(HttpHeaders.LOCATION).orElse("");
            assertTrue(location.endsWith("/login"),
                    "Expected redirect to /login for path " + path + ", got: " + location);
        }
    }

    @Test
    void devLoginEndpointIsNotEnabledByDefault() throws Exception {
        assertFalse(authService.isDevAuthEnabled());
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(uri("/dev-login"))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertTrue(response.statusCode() == HttpStatus.FORBIDDEN.value()
                || response.statusCode() == HttpStatus.FOUND.value(),
                "Expected 403 or 302 when dev-login is disabled, got: " + response.statusCode());
    }

    @Test
    void defaultOAuthProvidersReportUnconfiguredAndDoNotRedirectExternally() throws Exception {
        assertTrue(authService.isAuthEnabled());
        assertFalse(authService.isGoogleConfigured());
        assertFalse(authService.isAppleConfigured());
        assertFalse(authService.isFacebookConfigured());

        for (String provider : new String[]{"google", "apple", "facebook"}) {
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(uri("/oauth2/authorization/" + provider)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            String location = response.headers().firstValue(HttpHeaders.LOCATION).orElse("");
            assertFalse(location.contains("not-configured"),
                    "Unconfigured provider " + provider + " should not redirect with placeholder client_id, got: " + location);
            assertFalse(location.startsWith("https://"),
                    "Unconfigured provider " + provider + " should not redirect externally, got: " + location);
        }
    }
}
