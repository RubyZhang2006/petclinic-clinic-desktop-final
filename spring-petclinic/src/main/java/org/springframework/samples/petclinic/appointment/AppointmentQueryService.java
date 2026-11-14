package org.springframework.samples.petclinic.appointment;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;

@Service
public class AppointmentQueryService {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final JdbcTemplate jdbc;

	public AppointmentQueryService(org.springframework.samples.petclinic.security.AccessPolicy access,
			JdbcTemplate jdbc) {
		this.access = access;
		this.jdbc = jdbc;
	}

	public List<Map<String, Object>> list(LocalDate date, LocalDate endDate, Integer vetId, String status,
			Integer petId, int page) {
		return list(date, endDate, vetId, status, petId, page, null, null);
	}

	public List<Map<String, Object>> list(LocalDate date, LocalDate endDate, Integer vetId, String status,
			Integer petId, int page, Integer ownerFilter, String keyword) {
		String sql = "select a.*,p.name as pet_name,p.owner_id,o.first_name as owner_first,o.last_name as owner_last,o.telephone,v.first_name as vet_first,v.last_name as vet_last,s.starts_at,s.ends_at from appointments a join pets p on p.id=a.pet_id join owners o on o.id=p.owner_id join schedule_slots s on s.id=a.slot_id join vets v on v.id=s.vet_id where 1=1";
		access.roles("ADMIN", "OWNER", "VET");
		List<Object> args = new ArrayList<>();
		Integer scopeOwner = access.ownerScope(), scopeVet = access.vetScope();
		if (scopeOwner != null) {
			sql += " and p.owner_id=?";
			args.add(scopeOwner);
		}
		if (scopeVet != null) {
			sql += " and s.vet_id=?";
			args.add(scopeVet);
		}

		if (date != null) {
			sql += " and s.starts_at>=? and s.starts_at<?";
			args.add(java.sql.Timestamp.valueOf(date.atStartOfDay()));
			args.add(java.sql.Timestamp.valueOf((endDate == null ? date : endDate).plusDays(1).atStartOfDay()));
		}
		if (vetId != null) {
			sql += " and s.vet_id=?";
			args.add(vetId);
		}
		if (status != null && !status.isBlank()) {
			sql += " and a.status=?";
			args.add(status);
		}
		if (petId != null) {
			sql += " and a.pet_id=?";
			args.add(petId);
		}
		if ("ADMIN".equals(access.role()) && ownerFilter != null) {
			sql += " and p.owner_id=?";
			args.add(ownerFilter);
		}
		if ("ADMIN".equals(access.role()) && keyword != null && !keyword.isBlank()) {
			sql += " and (lower(o.first_name) like ? or lower(o.last_name) like ? or lower(p.name) like ?)";
			String value = "%" + keyword.strip().toLowerCase(java.util.Locale.ROOT) + "%";
			args.add(value);
			args.add(value);
			args.add(value);
		}
		sql += " order by s.starts_at,a.checked_in_at,a.id limit 20 offset ?";
		args.add(Math.max(0, page) * 20);
		return jdbc.queryForList(sql, args.toArray());
	}

	public Map<String, Object> detail(Integer id) {
		access.appointment(id, "ADMIN", "OWNER", "VET");
		return jdbc.queryForMap(
				"select a.*,p.name as pet_name,p.owner_id,p.birth_date,t.name as pet_type,o.first_name as owner_first,o.last_name as owner_last,o.telephone,s.starts_at,s.ends_at,v.first_name as vet_first,v.last_name as vet_last from appointments a join pets p on p.id=a.pet_id join types t on t.id=p.type_id join owners o on o.id=p.owner_id join schedule_slots s on s.id=a.slot_id join vets v on v.id=s.vet_id where a.id=?",
				id);
	}

	public List<Map<String, Object>> events(Integer id) {
		access.appointment(id, "ADMIN", "OWNER", "VET");
		return jdbc.queryForList("select * from appointment_events where appointment_id=? order by occurred_at,id", id);
	}

	public List<Map<String, Object>> legacy(Integer petId) {
		access.pet(petId);
		return jdbc.queryForList("select * from visits where pet_id=? order by visit_date desc", petId);
	}

}
