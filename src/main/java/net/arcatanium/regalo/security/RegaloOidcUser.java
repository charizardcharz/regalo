/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.security;

import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.util.RegaloUtils;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RegaloOidcUser implements OidcUser, RegaloAuthenticatedPrincipal {

    private final OidcUser delegate;
    private final UUID userId;
    private final String email;
    private final String preferredName;
    private final List<GrantedAuthority> authorities;

    public RegaloOidcUser(OidcUser delegate, User user) {
        this.delegate = delegate;
        this.userId = RegaloUtils.isValidUUID(user.getUserId()) ? UUID.fromString(user.getUserId()) : null;
        this.email = user.getEmail();
        this.preferredName = RegaloUserPrincipal.resolvePreferredName(user);
        this.authorities = RegaloUserPrincipal.resolveAuthorities(user.getRole());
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
    public Map<String, Object> getClaims() {
        return delegate.getClaims();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return delegate.getUserInfo();
    }

    @Override
    public OidcIdToken getIdToken() {
        return delegate.getIdToken();
    }

    @Override
    public Map<String, Object> getAttributes() {
        return delegate.getAttributes();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getName() {
        return email != null ? email : delegate.getName();
    }
}
