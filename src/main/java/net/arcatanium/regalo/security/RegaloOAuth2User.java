/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import net.arcatanium.regalo.model.jpa.UserEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public class RegaloOAuth2User implements OAuth2User, RegaloAuthenticatedPrincipal {

    private final OAuth2User delegate;
    private final UUID userId;
    private final String email;
    private final String preferredName;

    public RegaloOAuth2User(OAuth2User delegate, UserEntity user) {
        this.delegate = delegate;
        this.userId = user.getUserId();
        this.email = user.getEmail();
        this.preferredName = RegaloUserPrincipal.resolvePreferredName(user);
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

    @Override
    public Map<String, Object> getAttributes() {
        return delegate.getAttributes();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return delegate.getAuthorities();
    }

    @Override
    public String getName() {
        return email != null ? email : delegate.getName();
    }
}
