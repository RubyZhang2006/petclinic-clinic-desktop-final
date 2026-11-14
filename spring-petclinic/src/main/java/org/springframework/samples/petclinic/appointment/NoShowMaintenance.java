package org.springframework.samples.petclinic.appointment;

import java.time.*;
import org.springframework.stereotype.Component;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.scheduling.annotation.*;

@Component
@EnableScheduling
@Order(200)
public class NoShowMaintenance implements ApplicationRunner {

	private final JdbcTemplate jdbc;

	private final Clock clock;

	private final TransactionTemplate transaction;

	public NoShowMaintenance(JdbcTemplate jdbc, Clock clock, PlatformTransactionManager manager) {
		this.jdbc = jdbc;
		this.clock = clock;
		this.transaction = new TransactionTemplate(manager);
	}

	public void run(ApplicationArguments args) {
		expire();
	}

	@Scheduled(cron = "0 * * * * *", zone = "Asia/Shanghai")
	public void expire() {
		transaction.executeWithoutResult(status -> {
			var ids = jdbc.queryForList(
					"select a.id from appointments a join schedule_slots s on s.id=a.slot_id where a.status='BOOKED' and s.starts_at<?",
					Integer.class, java.sql.Timestamp.valueOf(LocalDate.now(clock).atStartOfDay()));
			for (Integer id : ids) {
				if (jdbc.update(
						"update appointments set status='NO_SHOW',version=version+1 where id=? and status='BOOKED'",
						id) == 1) {
					jdbc.update("delete from slot_reservations where appointment_id=?", id);
					jdbc.update(
							"insert into appointment_events(appointment_id,event_type,reason,occurred_at) values(?,?,?,?)",
							id, "AUTO_NO_SHOW", "Appointment day passed without arrival",
							java.sql.Timestamp.valueOf(LocalDateTime.now(clock)));
				}
			}
		});
	}

}
