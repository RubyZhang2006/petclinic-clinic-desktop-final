package org.springframework.samples.petclinic.portal;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.AccessPolicy;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
public class PortalReadService {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	private final Clock clock;

	public PortalReadService(JdbcTemplate jdbc, AccessPolicy access, Clock clock) {
		this.jdbc = jdbc;
		this.access = access;
		this.clock = clock;
	}

	public List<Map<String, Object>> rows(String mode, LocalDate from, LocalDate to, Integer vet, String keyword,
			String state, int page) {
		access.roles("OWNER", "VET", "ADMIN");
		if (keyword != null && keyword.length() > 100)
			throw new BusinessException("portal.searchTooLong");
		if (from != null && to != null && from.isAfter(to))
			throw new BusinessException("portal.dateRange");
		String sql = "select a.*,s.starts_at,s.ends_at,s.vet_id,p.name as pet_name,o.first_name,o.last_name,o.telephone,v.first_name as vet_first,v.last_name as vet_last from appointments a join schedule_slots s on s.id=a.slot_id join pets p on p.id=a.pet_id join owners o on o.id=p.owner_id join vets v on v.id=s.vet_id where 1=1";
		List<Object> args = new ArrayList<>();
		Integer owner = access.ownerScope(), doctor = access.vetScope();
		if (owner != null) {
			sql += " and p.owner_id=?";
			args.add(owner);
		}
		if (doctor != null) {
			sql += " and s.vet_id=?";
			args.add(doctor);
		}
		else if (vet != null) {
			sql += " and s.vet_id=?";
			args.add(vet);
		}
		LocalDate today = LocalDate.now(clock);
		if (mode.equals("bookings"))
			sql += " and a.status<>'NO_SHOW'";
		if (mode.equals("daily")) {
			sql += " and s.starts_at<? and (s.starts_at>=? or a.status in ('CHECKED_IN','IN_PROGRESS') or (a.status='COMPLETED' and a.completed_at>=?)) and a.status in ('BOOKED','CHECKED_IN','IN_PROGRESS','COMPLETED')";
			args.add(stamp(today.plusDays(1)));
			args.add(stamp(today));
			args.add(stamp(today));
		}
		else {
			String date = mode.equals("records") || mode.equals("history")
					? "(case when a.status='COMPLETED' then coalesce(a.completed_at,s.starts_at) else s.starts_at end)"
					: "s.starts_at";
			if (from != null) {
				sql += " and " + date + ">=?";
				args.add(stamp(from));
			}
			if (to != null) {
				sql += " and " + date + "<?";
				args.add(stamp(to.plusDays(1)));
			}
			if (mode.equals("records")) {
				sql += " and a.status='COMPLETED'";
			}
			if (mode.equals("history")) {
				sql += " and (a.status='COMPLETED' or (a.status='NO_SHOW' and s.starts_at<?) or (a.status='BOOKED' and s.starts_at<?))";
				args.add(stamp(today));
				args.add(stamp(today));
			}
		}
		if (state != null && !state.isBlank())
			switch (state) {
				case "WAIT" -> {
					sql += " and a.status in ('BOOKED','CHECKED_IN')";
				}
				case "NO_SHOW" -> {
					sql += " and (a.status='NO_SHOW' or (a.status='BOOKED' and s.starts_at<?))";
					args.add(stamp(today));
				}
				case "IN_PROGRESS", "COMPLETED", "CANCELLED" -> {
					sql += " and a.status=?";
					args.add(state);
				}
				default -> throw new BusinessException("portal.badState");
			}
		if (keyword != null && !keyword.isBlank())
			for (String token : keyword.strip().toLowerCase(Locale.ROOT).split("\\s+", 10)) {
				sql += " and (lower(o.first_name) like ? or lower(o.last_name) like ? or lower(p.name) like ? or lower(concat(o.first_name,o.last_name)) like ? or lower(concat(o.last_name,o.first_name)) like ?)";
				args.add("%" + token + "%");
				args.add("%" + token + "%");
				args.add("%" + token + "%");
				args.add("%" + token + "%");
				args.add("%" + token + "%");
			}
		sql += " order by s.starts_at,a.id";
		if (!mode.equals("daily")) {
			sql += " limit 30 offset ?";
			args.add(Math.max(0, page) * 30);
		}
		return jdbc.query(sql, (r, n) -> {
			Map<String, Object> row = new LinkedHashMap<>();
			var metadata = r.getMetaData();
			for (int i = 1; i <= metadata.getColumnCount(); i++)
				row.put(metadata.getColumnLabel(i).toLowerCase(Locale.ROOT), r.getObject(i));
			LocalDateTime start = r.getTimestamp("starts_at").toLocalDateTime();
			row.put("starts_at", start);
			row.put("slot_time", start.toLocalTime().toString());
			String raw = r.getString("status");
			row.put("display_status", raw.equals("BOOKED") && start.toLocalDate().isBefore(today) ? "NO_SHOW"
					: List.of("BOOKED", "CHECKED_IN").contains(raw) ? "WAIT" : raw);
			return row;
		}, args.toArray());
	}

	private java.sql.Timestamp stamp(LocalDate date) {
		return java.sql.Timestamp.valueOf(date.atStartOfDay());
	}

}
