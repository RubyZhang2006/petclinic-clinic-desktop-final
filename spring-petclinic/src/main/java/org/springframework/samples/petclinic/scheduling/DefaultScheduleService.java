package org.springframework.samples.petclinic.scheduling;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fill only missing future business slots; never overwrite an administrator's closure.
 */
@Component
@Order(300)
public class DefaultScheduleService implements ApplicationRunner {

	private final JdbcTemplate jdbc;

	private final Clock clock;

	private final TransactionTemplate transaction;

	private final boolean enabled;

	public DefaultScheduleService(JdbcTemplate jdbc, Clock clock, PlatformTransactionManager manager,
			@Value("${clinic.schedule.defaults.enabled:true}") boolean enabled) {
		this.jdbc = jdbc;
		this.clock = clock;
		this.transaction = new TransactionTemplate(manager);
		this.enabled = enabled;
	}

	public void run(ApplicationArguments args) {
		refresh();
	}

	@Scheduled(cron = "5 * * * * *", zone = "Asia/Shanghai")
	public void refresh() {
		if (enabled)
			ensure();
	}

	public void ensure() {
		transaction.executeWithoutResult(status -> {
			LocalDateTime now = LocalDateTime.now(clock);
			LocalDate today = now.toLocalDate();
			var vets = jdbc.queryForList("select id from vets", Integer.class);
			Set<String> existing = new HashSet<>(
					jdbc.query("select vet_id,starts_at from schedule_slots where starts_at>=? and starts_at<?",
							(r, n) -> r.getInt(1) + "/" + r.getTimestamp(2).toLocalDateTime(),
							java.sql.Timestamp.valueOf(today.atStartOfDay()),
							java.sql.Timestamp.valueOf(today.plusDays(8).atStartOfDay())));
			for (int day = 0; day <= 7; day++)
				for (int minute = 480; minute < 1020; minute += 30) {
					LocalDateTime start = today.plusDays(day).atStartOfDay().plusMinutes(minute),
							end = start.plusMinutes(30);
					if (!start.isAfter(now) || !BusinessHours.bookable(start, end))
						continue;
					for (Integer vet : vets)
						if (existing.add(vet + "/" + start))
							jdbc.update(
									"insert into schedule_slots(vet_id,starts_at,ends_at,open,version)values(?,?,?,true,0)",
									vet, java.sql.Timestamp.valueOf(start), java.sql.Timestamp.valueOf(end));
				}
		});
	}

}
