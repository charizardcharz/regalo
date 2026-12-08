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

import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import jakarta.servlet.http.HttpServletRequest;
import net.arcatanium.regalo.security.ApiKeyAuthenticationFilter;
import net.arcatanium.regalo.security.DisabledAuthFilter;
import net.arcatanium.regalo.security.PostLoginRedirectSupport;
import net.arcatanium.regalo.security.RegaloOAuth2UserService;
import net.arcatanium.regalo.security.RegaloOidcUserService;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.views.LoginView;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(RegaloAuthProperties.class)
public class SecurityConfig {

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            RegaloAuthProperties authProperties) throws Exception {

        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable());

        if (!authProperties.isEnabled()) {
            http.addFilterBefore(new DisabledAuthFilter(), AnonymousAuthenticationFilter.class)
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.addFilterBefore(
                        new ApiKeyAuthenticationFilter(authProperties),
                        UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain vaadinSecurityFilterChain(
            HttpSecurity http,
            RegaloAuthProperties authProperties,
            ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider,
            RegaloOAuth2UserService regaloOAuth2UserService,
            RegaloOidcUserService regaloOidcUserService) throws Exception {

        if (!authProperties.isEnabled()) {
            http.addFilterBefore(new DisabledAuthFilter(), AnonymousAuthenticationFilter.class)
                    .authorizeHttpRequests(auth -> auth.requestMatchers(
                            "/login",
                            "/login/**",
                            "/error",
                            "/favicon.ico",
                            "/images/**",
                            "/icons/**",
                            "/actuator/health"
                    ).permitAll())
                    .with(VaadinSecurityConfigurer.vaadin(), configurer -> {});
            return http.build();
        }

        http.authorizeHttpRequests(auth -> {
            auth.requestMatchers(
                    "/login",
                    "/login/**",
                    "/oauth2/**",
                    "/error",
                    "/favicon.ico",
                    "/images/**",
                    "/icons/**",
                    "/actuator/health"
            ).permitAll();

            if (authProperties.getDev().isEnabled()) {
                auth.requestMatchers(HttpMethod.POST, "/dev-login").permitAll();
            }
        });

        http.with(VaadinSecurityConfigurer.vaadin(), configurer -> {
            configurer.loginView(LoginView.class);
        });

        ClientRegistrationRepository clientRegistrationRepository =
                clientRegistrationRepositoryProvider.getIfAvailable();
        if (hasAnyConfiguredOAuthProvider(clientRegistrationRepository)) {
            http.oauth2Login(oauth2 -> oauth2
                    .loginPage("/login")
                    .successHandler((request, response, authentication) -> {
                        String target = PostLoginRedirectSupport.resolveAndConsumeTarget(request, response);
                        response.sendRedirect(target);
                    })
                    .failureUrl("/login?error")
                    .userInfoEndpoint(userInfo -> userInfo
                            .userService(regaloOAuth2UserService)
                            .oidcUserService(regaloOidcUserService))
                    .authorizationEndpoint(authz -> authz
                            .authorizationRequestResolver(
                                    configuredAppleAwareAuthorizationRequestResolver(clientRegistrationRepository))));
        }

        http.logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID"))
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/login/oauth2/code/apple"));

        return http.build();
    }

    private boolean hasAnyConfiguredOAuthProvider(ClientRegistrationRepository repository) {
        if (repository == null) {
            return false;
        }
        if (repository instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item instanceof ClientRegistration registration
                        && AuthService.isClientRegistrationConfigured(registration)) {
                    return true;
                }
            }
            return false;
        }
        for (String registrationId : new String[]{"google", "apple", "facebook"}) {
            if (AuthService.isClientRegistrationConfigured(repository.findByRegistrationId(registrationId))) {
                return true;
            }
        }
        return false;
    }

    private OAuth2AuthorizationRequestResolver configuredAppleAwareAuthorizationRequestResolver(
            ClientRegistrationRepository clientRegistrationRepository) {
        DefaultOAuth2AuthorizationRequestResolver delegate =
                new DefaultOAuth2AuthorizationRequestResolver(
                        clientRegistrationRepository,
                        OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);

        delegate.setAuthorizationRequestCustomizer(builder -> {
            if ("apple".equals(builder.build().getAttribute(OAuth2ParameterNames.REGISTRATION_ID))) {
                builder.additionalParameters(params -> params.put("response_mode", "form_post"));
            }
        });

        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                OAuth2AuthorizationRequest resolved = delegate.resolve(request);
                return filterConfigured(resolved);
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
                if (!AuthService.isClientRegistrationConfigured(
                        clientRegistrationRepository.findByRegistrationId(clientRegistrationId))) {
                    return null;
                }
                return filterConfigured(delegate.resolve(request, clientRegistrationId));
            }

            private OAuth2AuthorizationRequest filterConfigured(OAuth2AuthorizationRequest authRequest) {
                if (authRequest == null) {
                    return null;
                }
                String registrationId = authRequest.getAttribute(OAuth2ParameterNames.REGISTRATION_ID);
                if (registrationId != null && !AuthService.isClientRegistrationConfigured(
                        clientRegistrationRepository.findByRegistrationId(registrationId))) {
                    return null;
                }
                return authRequest;
            }
        };
    }
}
