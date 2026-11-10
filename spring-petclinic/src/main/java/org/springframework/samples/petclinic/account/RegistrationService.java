package org.springframework.samples.petclinic.account;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.samples.petclinic.owner.*;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
public class RegistrationService {

	private final JdbcTemplate jdbc;

	private final PasswordEncoder encoder;

	private final OwnerRepository owners;

	private final AccountService accounts;

	public RegistrationService(JdbcTemplate jdbc, PasswordEncoder encoder, OwnerRepository owners,
			AccountService accounts) {
		this.jdbc = jdbc;
		this.encoder = encoder;
		this.owners = owners;
		this.accounts = accounts;
	}

	@Transactional
	public void register(String username, String password, String confirmation, String first, String last,
			String telephone, String address, String city) {
		String normalized = username == null ? "" : username.strip().toLowerCase(java.util.Locale.ROOT);
		if (!normalized.matches("[a-z0-9._-]{3,40}") || !valid(first, 30) || !valid(last, 30) || !valid(address, 255)
				|| !valid(city, 80) || telephone == null || !telephone.matches("[0-9]{11}"))
			throw new BusinessException("auth.registrationInvalid");
		if (password == null || password.length() < 10
				|| password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
			throw new BusinessException("auth.passwordLength");
		if (!java.util.Objects.equals(password, confirmation))
			throw new BusinessException("auth.passwordMismatch");
		if (jdbc.queryForObject("select count(*) from users where username=?", Integer.class, normalized) > 0)
			throw new BusinessException("auth.registrationConflict");
		Owner owner = new Owner();
		owner.setFirstName(first.strip());
		owner.setLastName(last.strip());
		owner.setTelephone(telephone);
		owner.setAddress(address.strip());
		owner.setCity(city.strip());
		owners.saveAndFlush(owner);
		jdbc.update(
				"insert into users(username,password_hash,role,owner_id,enabled,must_change_password,auth_version) values(?,?,'OWNER',?,true,false,0)",
				normalized, encoder.encode(password), owner.getId());
		Integer id = jdbc.queryForObject("select id from users where username=?", Integer.class, normalized);
		accounts.audit(id, id, "SELF_REGISTER", "SUCCESS");
	}

	private boolean valid(String value, int max) {
		return value != null && !value.isBlank() && value.length() <= max;
	}

}
