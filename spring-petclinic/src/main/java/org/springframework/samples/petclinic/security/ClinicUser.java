package org.springframework.samples.petclinic.security;

import java.util.*;
import org.springframework.security.core.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record ClinicUser(Integer id, String username, String password, String role, Integer ownerId, Integer vetId,
		boolean enabled, boolean mustChange, long authVersion) implements UserDetails {
	public String getUsername() {
		return username;
	}

	public String getPassword() {
		return password;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + role));
	}

	@Override
	public String toString() {
		return "ClinicUser[id=" + id + ", username=" + username + ", role=" + role + "]";
	}
}
