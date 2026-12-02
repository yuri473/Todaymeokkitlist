package com.todaymeokkit.account;

import com.todaymeokkit.domain.AppUser;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** 로그인한 계정. 세션에는 비밀번호 해시를 남기지 않도록 eraseCredentials를 지원한다. */
public class AccountPrincipal implements UserDetails, org.springframework.security.core.CredentialsContainer {
    private final Long id;
    private final String username;
    private final String displayName;
    private String passwordHash;

    public AccountPrincipal(AppUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.displayName = user.getDisplayName();
        this.passwordHash = user.getPasswordHash();
    }

    public Long getId() { return id; }
    public String getDisplayName() { return displayName; }

    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return passwordHash; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_USER")); }
    @Override public void eraseCredentials() { this.passwordHash = null; }
}
