package com.codeinspector.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.codeinspector.entity.AppRole;
import com.codeinspector.entity.AppUser;

import java.util.Collection;
import java.util.List;

/**
 * Principal exposed to controllers and services. Wraps the AppUser entity so
 * authorization decisions always operate on the database identity.
 */
public record AppUserPrincipal(AppUser user) implements UserDetails {

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
	}

	@Override
	public String getPassword() {
		return user.getPasswordHash();
	}

	@Override
	public String getUsername() {
		return user.getEmail();
	}

	@Override
	public boolean isAccountNonExpired() {
		return true;
	}

	@Override
	public boolean isAccountNonLocked() {
		return true;
	}

	@Override
	public boolean isCredentialsNonExpired() {
		return true;
	}

	@Override
	public boolean isEnabled() {
		return user.isEnabled();
	}

	public Long getId() {
		return user.getId();
	}

	public AppRole getRole() {
		return user.getRole();
	}
}
