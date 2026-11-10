package org.springframework.samples.petclinic.account;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.*;
import org.springframework.samples.petclinic.security.ClinicUser;

@Service
public class AccountStore implements UserDetailsService {

	private final JdbcTemplate jdbc;

	public AccountStore(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public ClinicUser loadUserByUsername(String name) {
		return jdbc
			.query("select * from users where username=?",
					(r, n) -> new ClinicUser(r.getInt("id"), r.getString("username"), r.getString("password_hash"),
							r.getString("role"), (Integer) r.getObject("owner_id"), (Integer) r.getObject("vet_id"),
							r.getBoolean("enabled"), r.getBoolean("must_change_password"), r.getLong("auth_version")),
					name.toLowerCase(java.util.Locale.ROOT))
			.stream()
			.findFirst()
			.orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
	}

}
