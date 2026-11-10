package org.springframework.samples.petclinic.security;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class AccessPolicy {

	private final JdbcTemplate jdbc;

	public AccessPolicy(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public ClinicUser current() {
		var auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || !(auth.getPrincipal() instanceof ClinicUser user))
			throw new AccessDeniedException("Login required");
		return user;
	}

	public String role() {
		return current().role();
	}

	public void roles(String... roles) {
		if (!java.util.List.of(roles).contains(role()))
			throw new AccessDeniedException("Forbidden");
	}

	public Integer ownerScope() {
		return "OWNER".equals(role()) ? current().ownerId() : null;
	}

	public Integer vetScope() {
		return "VET".equals(role()) ? current().vetId() : null;
	}

	public void missing() {

		throw new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

	public void ownPet(Integer pet) {
		roles("OWNER");
		if (jdbc.queryForObject("select count(*) from pets where id=? and owner_id=?", Integer.class, pet,
				current().ownerId()) != 1)
			missing();
	}

	public void appointment(Integer id, String... allowed) {
		roles(allowed);
		Integer owner = ownerScope(), vet = vetScope();
		String sql = "select count(*) from appointments a join pets p on p.id=a.pet_id join schedule_slots s on s.id=a.slot_id where a.id=?";
		java.util.List<Object> args = new java.util.ArrayList<>();
		args.add(id);
		if (owner != null) {
			sql += " and p.owner_id=?";
			args.add(owner);
		}
		if (vet != null) {
			sql += " and s.vet_id=?";
			args.add(vet);
		}
		if (jdbc.queryForObject(sql, Integer.class, args.toArray()) != 1)
			missing();
	}

	public void pet(Integer pet) {
		roles("ADMIN", "OWNER", "VET");
		if ("ADMIN".equals(role()))
			return;
		if ("OWNER".equals(role())) {
			ownPet(pet);
			return;
		}
		if (jdbc.queryForObject(
				"select count(*) from appointments a join schedule_slots s on s.id=a.slot_id where a.pet_id=? and s.vet_id=?",
				Integer.class, pet, current().vetId()) == 0)
			missing();
	}

	public void record(Integer appointment, boolean draft) {
		appointment(appointment, "ADMIN", "OWNER", "VET");
		if (draft)
			roles("VET");
	}

	public void audit(Integer appointment, String action) {
		ClinicUser u = current();
		jdbc.update(
				"update appointment_events set actor_user_id=?,actor_role=? where id=(select max(id) from appointment_events where appointment_id=?)",
				u.id(), u.role(), appointment);
	}

}
