package org.springframework.samples.petclinic.scheduling;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;

@Service
public class ScheduleQueryService {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final JdbcTemplate jdbc;

	private final Clock clock;

	public ScheduleQueryService(org.springframework.samples.petclinic.security.AccessPolicy access, JdbcTemplate jdbc,
			Clock clock) {
		this.access = access;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	public List<Map<String, Object>> slots(LocalDate date, Integer vetId) {
		access.roles("ADMIN", "VET");
		if (access.vetScope() != null)
			vetId = access.vetScope();
		String sql = "select s.*,v.first_name,v.last_name,r.appointment_id from schedule_slots s join vets v on v.id=s.vet_id left join slot_reservations r on r.slot_id=s.id where s.starts_at>=? and s.starts_at<?";
		List<Object> args = new ArrayList<>(List.of(java.sql.Timestamp.valueOf(date.atStartOfDay()),
				java.sql.Timestamp.valueOf(date.plusDays(1).atStartOfDay())));
		if (vetId != null) {
			sql += " and s.vet_id=?";
			args.add(vetId);
		}
		var rows = jdbc.query(sql + " order by s.starts_at,s.vet_id", (r, n) -> {
			Map<String, Object> row = new java.util.LinkedHashMap<>();
			var meta = r.getMetaData();
			for (int i = 1; i <= meta.getColumnCount(); i++)
				row.put(meta.getColumnLabel(i).toLowerCase(java.util.Locale.ROOT), r.getObject(i));
			row.put("starts_at", r.getTimestamp("starts_at").toLocalDateTime());
			row.put("ends_at", r.getTimestamp("ends_at").toLocalDateTime());
			return row;
		}, args.toArray());
		rows.removeIf(row -> !BusinessHours.displayed((LocalDateTime) row.get("starts_at"),
				(LocalDateTime) row.get("ends_at")));
		for (var row : rows) {
			Object open = row.get("open");
			if (open instanceof Number number)
				row.put("open", number.intValue() != 0);
			if (!BusinessHours.bookable((LocalDateTime) row.get("starts_at"), (LocalDateTime) row.get("ends_at"))
					|| !((LocalDateTime) row.get("starts_at")).isAfter(LocalDateTime.now(clock)))
				row.put("open", false);
		}
		return rows;
	}

	public record AvailableSlot(Integer id, String label) {
	}

	public List<AvailableSlot> available(LocalDate date, Integer vetId, LocalDateTime now) {
		if (date.isBefore(now.toLocalDate()) || date.isAfter(now.toLocalDate().plusDays(7)))
			return List.of();
		String sql = "select s.id,s.starts_at,s.ends_at,v.first_name,v.last_name from schedule_slots s join vets v on v.id=s.vet_id where s.open=true and s.starts_at>=? and s.starts_at<? and s.starts_at>? and not exists (select 1 from slot_reservations r where r.slot_id=s.id)";
		List<Object> args = new ArrayList<>(List.of(java.sql.Timestamp.valueOf(date.atStartOfDay()),
				java.sql.Timestamp.valueOf(date.plusDays(1).atStartOfDay()), java.sql.Timestamp.valueOf(now)));
		if (vetId != null) {
			sql += " and s.vet_id=?";
			args.add(vetId);
		}
		return jdbc.query(sql + " order by s.starts_at,s.vet_id",
				(r, n) -> !BusinessHours.bookable(r.getTimestamp("starts_at").toLocalDateTime(),
						r.getTimestamp("ends_at").toLocalDateTime())
								? null
								: new AvailableSlot(r.getInt("id"),
										r.getString("first_name") + " " + r.getString("last_name") + " / "
												+ r.getTimestamp("starts_at").toLocalDateTime().toLocalTime() + "–"
												+ r.getTimestamp("ends_at").toLocalDateTime().toLocalTime()),
				args.toArray())
			.stream()
			.filter(java.util.Objects::nonNull)
			.toList();
	}

}
