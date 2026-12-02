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

package net.arcatanium.regalo.service;

import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.config.RegaloAuthProperties;
import net.arcatanium.regalo.mapper.UserMapper;
import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.model.jpa.UserEntity;
import net.arcatanium.regalo.repository.UserRepository;
import net.arcatanium.regalo.security.RegaloUserPrincipal;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@Slf4j
public class LocalUserService implements UserDetailsService, ApplicationRunner {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RegaloAuthProperties authProperties;
    private final UserMapper userMapper;

    public LocalUserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            RegaloAuthProperties authProperties,
            UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authProperties = authProperties;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmailOrUsername(String identifier) {
        return findEntityByEmailOrUsername(identifier).map(userMapper::entityToProfile);
    }

    private Optional<UserEntity> findEntityByEmailOrUsername(String identifier) {
        if (StringUtils.isBlank(identifier)) {
            return Optional.empty();
        }
        String normalized = identifier.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmailIgnoreCase(normalized)
                .or(() -> userRepository.findByUsernameIgnoreCase(normalized));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        if (!authProperties.getLocal().isEnabled()) {
            throw new UsernameNotFoundException("Local authentication is disabled");
        }
        if (StringUtils.isBlank(identifier)) {
            throw new UsernameNotFoundException("Email or username is required");
        }

        UserEntity user = findEntityByEmailOrUsername(identifier)
                .filter(entity -> StringUtils.isNotBlank(entity.getPasswordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));

        return new RegaloUserPrincipal(user);
    }

    @Transactional
    public User registerUser(
            String firstName,
            String lastName,
            String preferredName,
            String email,
            String rawPassword) {
        if (!authProperties.getLocal().isEnabled() || !authProperties.getLocal().isRegistrationEnabled()) {
            throw new IllegalStateException("Local user registration is disabled");
        }
        return createLocalUser(firstName, lastName, preferredName, email, rawPassword, "USER");
    }

    @Transactional
    public User createLocalUser(
            String firstName,
            String lastName,
            String preferredName,
            String email,
            String rawPassword,
            String role) {
        if (StringUtils.isBlank(firstName)) {
            throw new IllegalArgumentException("First name is required");
        }
        if (StringUtils.isBlank(lastName)) {
            throw new IllegalArgumentException("Last name is required");
        }
        if (StringUtils.isBlank(email)) {
            throw new IllegalArgumentException("Email address is required");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.length() > 255 || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address");
        }
        if (StringUtils.isBlank(rawPassword) || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                || userRepository.existsByUsernameIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("An account with that email address already exists");
        }

        String trimmedFirst = firstName.trim();
        String trimmedLast = lastName.trim();
        String resolvedPreferred = StringUtils.isNotBlank(preferredName) ? preferredName.trim() : trimmedFirst;

        UserEntity entity = UserEntity.builder()
                .email(normalizedEmail)
                .username(normalizedEmail)
                .firstName(trimmedFirst)
                .lastName(trimmedLast)
                .preferredName(resolvedPreferred)
                .displayName(resolvedPreferred)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(StringUtils.isNotBlank(role) ? role.trim().toUpperCase(Locale.ROOT) : "USER")
                .enabled(true)
                .build();

        return userMapper.entityToProfile(userRepository.saveAndFlush(entity));
    }

    /**
     * Ties OAuth2/OIDC sign-in to the user's verified email address. If the user already exists
     * (whether created locally or via another OAuth provider), their existing preferred name
     * is preserved; if signing up for the first time via OAuth, their First Name is used as
     * their Preferred Name.
     */
    @Transactional
    public User findOrCreateOAuthUser(String email, boolean emailVerified, String firstName, String lastName) {
        String normalizedEmail = StringUtils.isNotBlank(email) ? email.trim().toLowerCase(Locale.ROOT) : null;
        if (normalizedEmail != null && !emailVerified) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("unverified_email", "Email address from OAuth provider is not verified", null));
        }

        String resolvedFirst = StringUtils.isNotBlank(firstName)
                ? firstName.trim()
                : deriveFirstNameFromEmail(normalizedEmail);
        String resolvedLast = StringUtils.isNotBlank(lastName) ? lastName.trim() : "";

        Optional<UserEntity> existingOpt = normalizedEmail != null
                ? userRepository.findByEmailIgnoreCase(normalizedEmail)
                        .or(() -> userRepository.findByUsernameIgnoreCase(normalizedEmail))
                : Optional.empty();

        if (existingOpt.isPresent()) {
            UserEntity existing = existingOpt.get();
            if (Boolean.FALSE.equals(existing.getEnabled())) {
                throw new OAuth2AuthenticationException(
                        new OAuth2Error("account_disabled", "This account has been disabled", null));
            }
            boolean changed = false;
            if (StringUtils.isBlank(existing.getEmail()) && normalizedEmail != null) {
                existing.setEmail(normalizedEmail);
                changed = true;
            }
            if (StringUtils.isBlank(existing.getFirstName()) && StringUtils.isNotBlank(resolvedFirst)) {
                existing.setFirstName(resolvedFirst);
                changed = true;
            }
            if (StringUtils.isBlank(existing.getLastName()) && StringUtils.isNotBlank(resolvedLast)) {
                existing.setLastName(resolvedLast);
                changed = true;
            }
            if (StringUtils.isBlank(existing.getPreferredName()) && StringUtils.isNotBlank(resolvedFirst)) {
                existing.setPreferredName(resolvedFirst);
                existing.setDisplayName(resolvedFirst);
                changed = true;
            }
            UserEntity saved = changed ? userRepository.saveAndFlush(existing) : existing;
            return userMapper.entityToProfile(saved);
        }

        UserEntity created = UserEntity.builder()
                .email(normalizedEmail)
                .username(normalizedEmail)
                .firstName(resolvedFirst)
                .lastName(resolvedLast)
                .preferredName(resolvedFirst)
                .displayName(resolvedFirst)
                .role("USER")
                .enabled(true)
                .build();

        return userMapper.entityToProfile(userRepository.saveAndFlush(created));
    }

    @Transactional(readOnly = true)
    public boolean hasLocalUsers() {
        return userRepository.countByUsernameIsNotNullAndPasswordHashIsNotNull() > 0;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        bootstrapAdminIfConfigured();
    }

    @Transactional
    public void bootstrapAdminIfConfigured() {
        RegaloAuthProperties.Local local = authProperties.getLocal();
        if (!local.isEnabled()) {
            return;
        }
        if (StringUtils.isBlank(local.getBootstrapUsername()) || StringUtils.isBlank(local.getBootstrapPassword())) {
            return;
        }

        String normalized = local.getBootstrapUsername().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalized)
                || userRepository.existsByUsernameIgnoreCase(normalized)) {
            log.debug("Bootstrap local user '{}' already exists; skipping creation", normalized);
            return;
        }

        String displayName = StringUtils.isNotBlank(local.getBootstrapDisplayName())
                ? local.getBootstrapDisplayName().trim()
                : normalized;

        UserEntity admin = UserEntity.builder()
                .email(normalized.contains("@") ? normalized : null)
                .username(normalized)
                .firstName(displayName)
                .lastName("")
                .preferredName(displayName)
                .displayName(displayName)
                .passwordHash(passwordEncoder.encode(local.getBootstrapPassword()))
                .role("ADMIN")
                .enabled(true)
                .build();

        userRepository.saveAndFlush(admin);
        log.info("Bootstrapped initial local admin account '{}'", normalized);
    }

    private String deriveFirstNameFromEmail(String email) {
        if (StringUtils.isBlank(email)) {
            return "Friend";
        }
        int atIdx = email.indexOf('@');
        return atIdx > 0 ? email.substring(0, atIdx) : email;
    }
}
