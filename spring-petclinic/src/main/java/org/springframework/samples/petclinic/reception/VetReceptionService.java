package org.springframework.samples.petclinic.reception;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.AccessPolicy;

@Service
public class VetReceptionService {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	public VetReceptionService(JdbcTemplate jdbc, AccessPolicy access) {
		this.jdbc = jdbc;
		this.access = access;
	}

	public record Queue(String state, int page, int total, List<Map<String, Object>> rows) {
	}

	public Queue queue(String state, int page, LocalDate day) {
		access.roles("VET");
		if (!List.of("BOOKED", "CHECKED_IN", "IN_PROGRESS").contains(state))
			throw new IllegalArgumentException();
		int selected = Math.max(0, page);
		String where = " from appointments a join schedule_slots s on s.id=a.slot_id join pets p on p.id=a.pet_id join owners o on o.id=p.owner_id where s.vet_id=? and a.status=? and s.starts_at<?";
		List<Object> args = new ArrayList<>(java.util.Arrays.asList(access.vetScope(), state,
				java.sql.Timestamp.valueOf(day.plusDays(1).atStartOfDay())));
		if (state.equals("BOOKED")) {
			where += " and s.starts_at>=?";
			args.add(java.sql.Timestamp.valueOf(day.atStartOfDay()));
		}
		int total = jdbc.queryForObject("select count(*)" + where, Integer.class, args.toArray());
		selected = total == 0 ? 0 : Math.min(selected, (total - 1) / 20);
		args.add(selected * 20);
		return new Queue(state, selected, total,
				jdbc.queryForList(
						"select a.id,a.reason,a.checked_in_at,s.starts_at,p.name as pet_name,o.first_name,o.last_name"
								+ where + " order by s.starts_at,a.checked_in_at,a.id limit 20 offset ?",
						args.toArray()));
	}

}
