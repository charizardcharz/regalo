/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.service;

import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServletRequest;
import com.vaadin.flow.server.VaadinServletResponse;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import net.arcatanium.regalo.config.RegaloAuthProperties;
import net.arcatanium.regalo.model.jpa.UserEntity;
import net.arcatanium.regalo.security.PostLoginRedirectSupport;
import net.arcatanium.regalo.security.RegaloAuthenticatedPrincipal;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

@Service
public class AuthService {

    private static final String UNCONFIGURED_PLACEHOLDER = "not-configured";

    public enum LocalAccountLookupStatus {
        NOT_FOUND,
        LOCAL_PASSWORD_ACCOUNT,
        OAUTH_ONLY_ACCOUNT
    }

    private final RegaloAuthProperties authProperties;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider;
    private final LocalUserService localUserService;
    private final AuthenticationManager authenticationManager;
    private final ObjectProvider<AuthenticationContext> authenticationContextProvider;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public AuthService(
            RegaloAuthProperties authProperties,
            ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider,
            LocalUserService localUserService,
            AuthenticationManager authenticationManager,
            ObjectProvider<AuthenticationContext> authenticationContextProvider) {
        this.authProperties = authProperties;
        this.clientRegistrationRepositoryProvider = clientRegistrationRepositoryProvider;
        this.localUserService = localUserService;
        this.authenticationManager = authenticationManager;
        this.authenticationContextProvider = authenticationContextProvider;
    }

    public boolean isAuthEnabled() {
        return authProperties.isEnabled();
    }

    public boolean isDevAuthEnabled() {
        return authProperties.isEnabled() && authProperties.getDev().isEnabled();
    }

    public boolean isLocalAuthEnabled() {
        return authProperties.isEnabled() && authProperties.getLocal().isEnabled();
    }

    public boolean isLocalRegistrationEnabled() {
        return isLocalAuthEnabled() && authProperties.getLocal().isRegistrationEnabled();
    }

    public boolean hasLocalUsers() {
        return localUserService.hasLocalUsers();
    }

    public boolean isGoogleConfigured() {
        return isProviderConfigured("google");
    }

    public boolean isAppleConfigured() {
        return isProviderConfigured("apple");
    }

    public boolean isFacebookConfigured() {
        return isProviderConfigured("facebook");
    }

    public boolean isProviderConfigured(String registrationId) {
        ClientRegistrationRepository repository = clientRegistrationRepositoryProvider.getIfAvailable();
        if (repository == null) {
            return false;
        }
        ClientRegistration registration = repository.findByRegistrationId(registrationId);
        return registration != null
                && StringUtils.hasText(registration.getClientId())
                && !UNCONFIGURED_PLACEHOLDER.equals(registration.getClientId());
    }

    public LocalAccountLookupStatus lookupAccount(String identifier) {
        Optional<UserEntity> existing = localUserService.findByEmailOrUsername(identifier);
        if (existing.isEmpty()) {
            return LocalAccountLookupStatus.NOT_FOUND;
        }
        return StringUtils.hasText(existing.get().getPasswordHash())
                ? LocalAccountLookupStatus.LOCAL_PASSWORD_ACCOUNT
                : LocalAccountLookupStatus.OAUTH_ONLY_ACCOUNT;
    }

    public boolean isAuthenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    public String getCurrentUserName() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof RegaloAuthenticatedPrincipal regaloPrincipal
                && StringUtils.hasText(regaloPrincipal.getPreferredName())) {
            return regaloPrincipal.getPreferredName();
        }
        if (principal instanceof OAuth2User oauth2User) {
            for (String attr : new String[]{"given_name", "first_name", "name", "email"}) {
                Object value = oauth2User.getAttribute(attr);
                if (value instanceof String str && StringUtils.hasText(str)) {
                    return str;
                }
            }
        }
        return authentication.getName();
    }

    public void rememberPostLoginRedirect(String relativePath) {
        VaadinServletRequest servletRequest = VaadinServletRequest.getCurrent();
        if (servletRequest != null) {
            PostLoginRedirectSupport.rememberTarget(servletRequest.getHttpServletRequest(), relativePath);
        }
    }

    public String authenticateLocal(String identifier, String password) {
        if (!isLocalAuthEnabled()) {
            throw new IllegalStateException("Local authentication is disabled");
        }
        Authentication authenticated = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(identifier != null ? identifier.trim() : "", password));
        return persistAuthenticationAndResolveRedirect(authenticated);
    }

    public String authenticateDev(String username) {
        if (!isDevAuthEnabled()) {
            throw new IllegalStateException("Dev authentication is disabled");
        }
        String displayName = StringUtils.hasText(username) ? username.trim() : "Dev User";
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                displayName,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        return persistAuthenticationAndResolveRedirect(authentication);
    }

    public String registerAndAuthenticateLocal(
            String firstName,
            String lastName,
            String preferredName,
            String email,
            String password) {
        localUserService.registerUser(firstName, lastName, preferredName, email, password);
        return authenticateLocal(email, password);
    }

    public void logout() {
        AuthenticationContext authenticationContext = authenticationContextProvider.getIfAvailable();
        if (authenticationContext != null) {
            authenticationContext.logout();
            return;
        }
        SecurityContextHolder.clearContext();
    }

    private String persistAuthenticationAndResolveRedirect(Authentication authentication) {
        VaadinServletRequest servletRequest = VaadinServletRequest.getCurrent();
        VaadinServletResponse servletResponse = VaadinServletResponse.getCurrent();

        String redirectTarget = "/";
        if (servletRequest != null) {
            redirectTarget = PostLoginRedirectSupport.resolveAndConsumeTarget(
                    servletRequest.getHttpServletRequest(),
                    servletResponse != null ? servletResponse.getHttpServletResponse() : null);
        }

        VaadinRequest vaadinRequest = VaadinRequest.getCurrent();
        if (vaadinRequest != null) {
            VaadinService.reinitializeSession(vaadinRequest);
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        if (servletRequest != null && servletResponse != null) {
            HttpServletRequest httpRequest = servletRequest.getHttpServletRequest();
            HttpServletResponse httpResponse = servletResponse.getHttpServletResponse();
            securityContextRepository.saveContext(context, httpRequest, httpResponse);
        }

        return redirectTarget;
    }
}
