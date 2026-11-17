package org.springframework.samples.petclinic.reception;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.AccessPolicy;

@Service
public class AdminOverviewService {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	public AdminOverviewService(JdbcTemplate jdbc, AccessPolicy access) {
		this.jdbc = jdbc;
		this.access = access;
	}

	public Map<String, Integer> counts(LocalDate day, Integer vet) {
		access.roles("ADMIN");
		Map<String, Integer> result = new LinkedHashMap<>();
		for (var state : org.springframework.samples.petclinic.appointment.AppointmentStatus.values())
			result.put(state.name(), 0);
		String sql = "select a.status,count(*) as total from appointments a join schedule_slots s on s.id=a.slot_id where s.starts_at>=? and s.starts_at<?";
		List<Object> args = new ArrayList<>(List.of(java.sql.Timestamp.valueOf(day.atStartOfDay()),
				java.sql.Timestamp.valueOf(day.plusDays(1).atStartOfDay())));
		if (vet != null) {
			sql += " and s.vet_id=?";
			args.add(vet);
		}
		jdbc.query(sql + " group by a.status", r -> {
			result.put(r.getString(1), r.getInt(2));
		}, args.toArray());
		return result;
	}

	public List<Map<String, Object>> previous(LocalDate day, Integer vet, int page) {
		access.roles("ADMIN");
		String sql = "select a.id,p.name as pet_name,v.first_name,v.last_name,s.starts_at,a.status from appointments a join pets p on p.id=a.pet_id join schedule_slots s on s.id=a.slot_id join vets v on v.id=s.vet_id where s.starts_at<? and a.status in ('CHECKED_IN','IN_PROGRESS')";
		List<Object> args = new ArrayList<>();
		args.add(java.sql.Timestamp.valueOf(day.atStartOfDay()));
		if (vet != null) {
			sql += " and s.vet_id=?";
			args.add(vet);
		}
		args.add(Math.max(0, page) * 20);
		return jdbc.queryForList(sql + " order by s.starts_at,a.id limit 20 offset ?", args.toArray());
	}

}
