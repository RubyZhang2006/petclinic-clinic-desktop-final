package org.springframework.samples.petclinic.account;

import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.samples.petclinic.security.*;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
@Transactional
public class AccountService {

	private final JdbcTemplate jdbc;

	private final PasswordEncoder encoder;

	private final AccessPolicy access;

	public AccountService(JdbcTemplate jdbc, PasswordEncoder encoder, AccessPolicy access) {
		this.jdbc = jdbc;
		this.encoder = encoder;
		this.access = access;
	}

	public void audit(Integer actor, Integer target, String action, String outcome) {
		jdbc.update(
				"insert into security_audit(actor_user_id,target_user_id,action,outcome,occurred_at) values(?,?,?,?,?)",
				actor, target, action, outcome,
				java.sql.Timestamp.valueOf(LocalDateTime.now(ZoneId.of("Asia/Shanghai"))));
	}

	public void create(String username, String password, String role, Integer binding) {
		access.roles("ADMIN");
		String normalized = username.strip().toLowerCase(java.util.Locale.ROOT);
		if (!normalized.matches("[a-z0-9._-]{3,40}") || !java.util.List.of("OWNER", "VET", "ADMIN").contains(role))
			throw new BusinessException("auth.invalidAccount");
		password(password);
		Integer owner = null, vet = null;
		if (!role.equals("ADMIN")) {
			String table = role.equals("OWNER") ? "owners" : "vets";
			if (binding == null || jdbc.queryForObject("select count(*) from " + table + " where id=?", Integer.class,
					binding) != 1)
				throw new BusinessException("auth.invalidBinding");
			String column = role.equals("OWNER") ? "owner_id" : "vet_id";
			if (jdbc.queryForObject("select count(*) from users where " + column + "=?", Integer.class, binding) > 0)
				throw new BusinessException("auth.invalidBinding");
			if (role.equals("OWNER"))
				owner = binding;
			else
				vet = binding;
		}
		jdbc.update(
				"insert into users(username,password_hash,role,owner_id,vet_id,enabled,must_change_password,auth_version) values(?,?,?,?,?,true,true,0)",
				normalized, encoder.encode(password), role, owner, vet);
		Integer id = jdbc.queryForObject("select id from users where username=?", Integer.class, normalized);
		audit(access.current().id(), id, "CREATE_ACCOUNT", "SUCCESS");
	}

	public void enabled(Integer id, boolean enabled) {
		access.roles("ADMIN");
		if (!enabled) {
			if (id.equals(access.current().id()))
				throw new BusinessException("auth.selfDisable");
			var rows = jdbc.queryForList("select * from users where id=?", id);
			if (rows.isEmpty())
				access.missing();
			var u = rows.get(0);
			if ("ADMIN".equals(u.get("role")) && jdbc
				.queryForObject("select count(*) from users where role='ADMIN' and enabled=true", Integer.class) <= 1)
				throw new BusinessException("auth.lastAdmin");
			if ("VET".equals(u.get("role"))
					&& jdbc.queryForObject("select count(*) from vet_consultations where vet_id=?", Integer.class,
							u.get("vet_id")) > 0)
				throw new BusinessException("auth.activeConsultation");
		}
		if (jdbc.update("update users set enabled=?,auth_version=auth_version+1 where id=?", enabled, id) != 1)
			access.missing();
		audit(access.current().id(), id, enabled ? "ENABLE" : "DISABLE", "SUCCESS");
	}

	public void reset(Integer id, String password) {
		access.roles("ADMIN");
		password(password);
		if (jdbc.update(
				"update users set password_hash=?,must_change_password=true,auth_version=auth_version+1 where id=?",
				encoder.encode(password), id) != 1)
			access.missing();
		audit(access.current().id(), id, "RESET_PASSWORD", "SUCCESS");
	}

	public void change(String old, String password) {
		ClinicUser user = access.current();
		String hash = jdbc.queryForObject("select password_hash from users where id=?", String.class, user.id());
		if (!encoder.matches(old, hash))
			throw new BusinessException("auth.oldPasswordIncorrect");
		password(password);
		jdbc.update(
				"update users set password_hash=?,must_change_password=false,auth_version=auth_version+1 where id=?",
				encoder.encode(password), user.id());
		audit(user.id(), user.id(), "CHANGE_PASSWORD", "SUCCESS");
	}

	private void password(String password) {
		if (password == null || password.length() < 10
				|| password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
			throw new BusinessException("auth.passwordLength");
	}

	public java.util.List<java.util.Map<String, Object>> list() {
		access.roles("ADMIN");
		var rows = jdbc.queryForList(
				"select id,username,role,owner_id,vet_id,enabled,must_change_password from users order by id");
		for (var row : rows) {
			Object value = row.get("enabled");
			if (value instanceof Number n)
				row.put("enabled", n.intValue() != 0);
		}
		return rows;
	}

}
