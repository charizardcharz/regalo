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

import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.model.jpa.UserEntity;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class RegaloUserPrincipal implements UserDetails, RegaloAuthenticatedPrincipal {

    private final UUID userId;
    private final String email;
    private final String username;
    private final String preferredName;
    private final String passwordHash;
    private final boolean enabled;
    private final List<GrantedAuthority> authorities;

    public RegaloUserPrincipal(UserEntity entity) {
        this.userId = entity.getUserId();
        this.email = entity.getEmail();
        this.username = StringUtils.isNotBlank(entity.getUsername()) ? entity.getUsername() : entity.getEmail();
        this.preferredName = resolvePreferredName(entity);
        this.passwordHash = entity.getPasswordHash();
        this.enabled = !Boolean.FALSE.equals(entity.getEnabled());
        this.authorities = resolveAuthorities(entity.getRole());
    }

    public static List<GrantedAuthority> resolveAuthorities(String role) {
        String normalizedRole = StringUtils.isNotBlank(role)
                ? role.trim().toUpperCase(Locale.ROOT)
                : "USER";
        if (!normalizedRole.startsWith("ROLE_")) {
            normalizedRole = "ROLE_" + normalizedRole;
        }
        return "ROLE_ADMIN".equals(normalizedRole)
                ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))
                : List.of(new SimpleGrantedAuthority(normalizedRole));
    }

    public static String resolvePreferredName(UserEntity entity) {
        return resolvePreferredName(
                entity.getPreferredName(),
                entity.getFirstName(),
                entity.getDisplayName(),
                entity.getEmail(),
                entity.getUsername());
    }

    public static String resolvePreferredName(User user) {
        return resolvePreferredName(
                user.getPreferredName(),
                user.getFirstName(),
                user.getDisplayName(),
                user.getEmail(),
                user.getUsername());
    }

    private static String resolvePreferredName(
            String preferredName,
            String firstName,
            String displayName,
            String email,
            String username) {
        if (StringUtils.isNotBlank(preferredName)) {
            return preferredName.trim();
        }
        if (StringUtils.isNotBlank(firstName)) {
            return firstName.trim();
        }
        if (StringUtils.isNotBlank(displayName)) {
            return displayName.trim();
        }
        if (StringUtils.isNotBlank(email)) {
            return email.trim();
        }
        return username;
    }

    @Override
    public UUID getUserId() {
        return userId;
    }

    @Override
    public String getEmail() {
        return email;
    }

    @Override
    public String getPreferredName() {
        return preferredName;
    }

    public String getDisplayName() {
        return preferredName;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
