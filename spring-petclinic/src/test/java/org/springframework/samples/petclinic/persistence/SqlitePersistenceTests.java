package org.springframework.samples.petclinic.persistence;

import java.nio.file.Path;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.PetClinicApplication;
import org.springframework.samples.petclinic.scheduling.*;
import org.springframework.samples.petclinic.appointment.*;
import org.springframework.samples.petclinic.reception.ConsultationService;
import org.springframework.samples.petclinic.medicalrecord.MedicalRecordRepository;
import static org.assertj.core.api.Assertions.*;

class SqlitePersistenceTests {

	@TempDir
	Path directory;

	private ConfigurableApplicationContext open() {
		return new SpringApplicationBuilder(PetClinicApplication.class, PersistenceAuthorization.class).run(
				"--spring.profiles.active=sqlite", "--spring.main.web-application-type=none",
				"--clinic.demo.enabled=false",
				"--spring.datasource.url=jdbc:sqlite:" + directory.resolve("clinic.sqlite").toAbsolutePath()
						+ "?foreign_keys=on&busy_timeout=10000&date_class=TEXT&date_string_format=yyyy-MM-dd HH:mm:ss.SSS");
	}

	@Test
	void dataAndMedicalRecordSurviveApplicationRestart() {
		int id;
		LocalDate day = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1);
		try (var context = open()) {
			var jdbc = context.getBean(JdbcTemplate.class);
			context.getBean(ScheduleService.class).create(1, day, LocalTime.of(9, 0), LocalTime.of(10, 0));
			assertThat(context.getBean(org.springframework.samples.petclinic.owner.OwnerRepository.class)
				.findById(1)
				.orElseThrow()
				.getPets()).isNotEmpty();
			int slot = jdbc.queryForObject("select min(id) from schedule_slots", Integer.class);
			assertThat(context.getBean(ScheduleQueryService.class).slots(day, 1).get(0).get("open")).isEqualTo(true);
			assertThat(context.getBean(ScheduleQueryService.class).available(day, 1, day.atStartOfDay())).hasSize(2);
			id = context.getBean(AppointmentService.class).book(1, 1, slot, "SQLite persistence check");
			assertThat(context.getBean(AppointmentQueryService.class).list(day, null, 1, null, null, 0)).hasSize(1);
			// Imported historical fixture allows testing today's consultation
			// independently of test execution time.
			jdbc.update("update schedule_slots set starts_at=?,ends_at=? where id=?",
					java.sql.Timestamp.valueOf(day.minusDays(1).atTime(9, 0)),
					java.sql.Timestamp.valueOf(day.minusDays(1).atTime(9, 30)), slot);
			context.getBean(AppointmentService.class).checkIn(id);
			context.getBean(ConsultationService.class).start(id);
			var record = context.getBean(MedicalRecordRepository.class).findByAppointmentId(id).orElseThrow();
			context.getBean(ConsultationService.class)
				.save(id, "symptoms", "diagnosis", "treatment", "notes", record.getVersion(), true);
			jdbc.update("update owners set address=? where id=1", "Persistent address");
		}
		try (var context = open()) {
			var jdbc = context.getBean(JdbcTemplate.class);
			assertThat(jdbc.queryForObject("select address from owners where id=1", String.class))
				.isEqualTo("Persistent address");
			assertThat(jdbc.queryForObject("select count(*) from owners", Integer.class)).isEqualTo(10);
			assertThat(jdbc.queryForObject("select status from appointments where id=?", String.class, id))
				.isEqualTo("COMPLETED");
			assertThat(
					context.getBean(MedicalRecordRepository.class).findByAppointmentId(id).orElseThrow().getDiagnosis())
				.isEqualTo("diagnosis");
			assertThat(jdbc.queryForObject("pragma foreign_keys", Integer.class)).isEqualTo(1);
			assertThat(jdbc.queryForObject("select count(*) from vet_specialties", Integer.class)).isEqualTo(5);
		}
	}

	@org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
	static class PersistenceAuthorization {

		@org.springframework.context.annotation.Bean
		@org.springframework.context.annotation.Primary
		org.springframework.samples.petclinic.security.AccessPolicy persistenceAccess() {
			var access = org.mockito.Mockito.mock(org.springframework.samples.petclinic.security.AccessPolicy.class);
			org.mockito.Mockito.when(access.ownerScope()).thenReturn(null);
			org.mockito.Mockito.when(access.vetScope()).thenReturn(null);
			return access;
		}

	}

}
