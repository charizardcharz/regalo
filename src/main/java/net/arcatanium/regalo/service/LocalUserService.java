/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.service;

import lombok.extern.slf4j.Slf4j;
import net.arcatanium.regalo.config.RegaloAuthProperties;
import net.arcatanium.regalo.model.jpa.UserEntity;
import net.arcatanium.regalo.repository.UserRepository;
import net.arcatanium.regalo.security.RegaloUserPrincipal;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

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

    public LocalUserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            RegaloAuthProperties authProperties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authProperties = authProperties;
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> findByEmailOrUsername(String identifier) {
        if (!StringUtils.hasText(identifier)) {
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
        if (!StringUtils.hasText(identifier)) {
            throw new UsernameNotFoundException("Email or username is required");
        }

        UserEntity user = findByEmailOrUsername(identifier)
                .filter(entity -> StringUtils.hasText(entity.getPasswordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));

        return new RegaloUserPrincipal(user);
    }

    @Transactional
    public UserEntity registerUser(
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
    public UserEntity createLocalUser(
            String firstName,
            String lastName,
            String preferredName,
            String email,
            String rawPassword,
            String role) {
        if (!StringUtils.hasText(firstName)) {
            throw new IllegalArgumentException("First name is required");
        }
        if (!StringUtils.hasText(lastName)) {
            throw new IllegalArgumentException("Last name is required");
        }
        if (!StringUtils.hasText(email)) {
            throw new IllegalArgumentException("Email address is required");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.length() > 255 || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address");
        }
        if (!StringUtils.hasText(rawPassword) || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                || userRepository.existsByUsernameIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("An account with that email address already exists");
        }

        String trimmedFirst = firstName.trim();
        String trimmedLast = lastName.trim();
        String resolvedPreferred = StringUtils.hasText(preferredName) ? preferredName.trim() : trimmedFirst;

        UserEntity entity = UserEntity.builder()
                .email(normalizedEmail)
                .username(normalizedEmail)
                .firstName(trimmedFirst)
                .lastName(trimmedLast)
                .preferredName(resolvedPreferred)
                .displayName(resolvedPreferred)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(StringUtils.hasText(role) ? role.trim().toUpperCase(Locale.ROOT) : "USER")
                .enabled(true)
                .build();

        return userRepository.saveAndFlush(entity);
    }

    /**
     * Ties OAuth2/OIDC sign-in to the user's email address. If the user already exists
     * (whether created locally or via another OAuth provider), their existing preferred name
     * is preserved; if signing up for the first time via OAuth, their First Name is used as
     * their Preferred Name.
     */
    @Transactional
    public UserEntity findOrCreateOAuthUser(String email, String firstName, String lastName) {
        String normalizedEmail = StringUtils.hasText(email) ? email.trim().toLowerCase(Locale.ROOT) : null;
        String resolvedFirst = StringUtils.hasText(firstName)
                ? firstName.trim()
                : deriveFirstNameFromEmail(normalizedEmail);
        String resolvedLast = StringUtils.hasText(lastName) ? lastName.trim() : "";

        Optional<UserEntity> existingOpt = normalizedEmail != null
                ? userRepository.findByEmailIgnoreCase(normalizedEmail)
                        .or(() -> userRepository.findByUsernameIgnoreCase(normalizedEmail))
                : Optional.empty();

        if (existingOpt.isPresent()) {
            UserEntity existing = existingOpt.get();
            boolean changed = false;
            if (!StringUtils.hasText(existing.getEmail()) && normalizedEmail != null) {
                existing.setEmail(normalizedEmail);
                changed = true;
            }
            if (!StringUtils.hasText(existing.getFirstName()) && StringUtils.hasText(resolvedFirst)) {
                existing.setFirstName(resolvedFirst);
                changed = true;
            }
            if (!StringUtils.hasText(existing.getLastName()) && StringUtils.hasText(resolvedLast)) {
                existing.setLastName(resolvedLast);
                changed = true;
            }
            if (!StringUtils.hasText(existing.getPreferredName()) && StringUtils.hasText(resolvedFirst)) {
                existing.setPreferredName(resolvedFirst);
                existing.setDisplayName(resolvedFirst);
                changed = true;
            }
            return changed ? userRepository.saveAndFlush(existing) : existing;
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

        return userRepository.saveAndFlush(created);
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
        if (!StringUtils.hasText(local.getBootstrapUsername()) || !StringUtils.hasText(local.getBootstrapPassword())) {
            return;
        }

        String normalized = local.getBootstrapUsername().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalized)
                || userRepository.existsByUsernameIgnoreCase(normalized)) {
            log.debug("Bootstrap local user '{}' already exists; skipping creation", normalized);
            return;
        }

        String displayName = StringUtils.hasText(local.getBootstrapDisplayName())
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
        if (!StringUtils.hasText(email)) {
            return "Friend";
        }
        int atIdx = email.indexOf('@');
        return atIdx > 0 ? email.substring(0, atIdx) : email;
    }
}
