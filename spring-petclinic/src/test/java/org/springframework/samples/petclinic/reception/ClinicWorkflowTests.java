package org.springframework.samples.petclinic.reception;

import java.time.*;
import java.util.concurrent.*;
import java.util.List;
import org.junit.jupiter.api.*;
import static org.assertj.core.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.appointment.*;
import org.springframework.samples.petclinic.scheduling.*;
import org.springframework.samples.petclinic.medicalrecord.*;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.context.annotation.Import(org.springframework.samples.petclinic.support.OpenBusinessSecurity.class)
class ClinicWorkflowTests {

	@org.springframework.test.context.bean.override.mockito.MockitoBean
	org.springframework.samples.petclinic.security.AccessPolicy accessPolicy;

	@Autowired
	ScheduleService schedules;

	@Autowired
	AppointmentService appointments;

	@Autowired
	ConsultationService consultations;

	@Autowired
	MedicalRecordRepository records;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MockMvc mvc;

	@Autowired
	Clock clock;

	@BeforeEach
	void clean() {
		org.mockito.Mockito.lenient().when(accessPolicy.ownerScope()).thenReturn(null);
		org.mockito.Mockito.lenient().when(accessPolicy.vetScope()).thenReturn(null);

		for (String t : List.of("vet_consultations", "medical_records", "appointment_events", "slot_reservations",
				"appointments", "schedule_slots"))
			jdbc.update("delete from " + t);
	}

	private int slot(int vet, LocalDate date, int hour) {
		schedules.create(vet, date, LocalTime.of(hour, 0), LocalTime.of(hour, 30));
		return jdbc.queryForObject("select max(id) from schedule_slots", Integer.class);
	}

	@Test
	void completeWorkflowAndRenderPages() throws Exception {
		LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
		int slot = slot(1, tomorrow, 9);
		int id = appointments.book(1, 1, slot, "checkup");
		slot(2, tomorrow, 10);
		// Shift the fixture to today without relying on wall-clock working hours.
		jdbc.update("update schedule_slots set starts_at=?,ends_at=? where id=?", LocalDate.now(clock).atTime(9, 0),
				LocalDate.now(clock).atTime(9, 30), slot);
		appointments.checkIn(id);
		consultations.start(id);
		var r = records.findByAppointmentId(id).orElseThrow();
		assertThatThrownBy(() -> consultations.save(id, "", "", "", "", r.getVersion(), true))
			.isInstanceOf(RuntimeException.class);
		assertThat(jdbc.queryForObject("select status from appointments where id=?", String.class, id))
			.isEqualTo("IN_PROGRESS");
		mvc.perform(post("/consultations/" + id).param("symptoms", "cough")
			.param("diagnosis", "diagnosis")
			.param("treatment", "rest")
			.param("version", r.getVersion().toString())
			.param("finish", "false"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("saveResult", "clinic.draftSaved"));
		var saved = records.findByAppointmentId(id).orElseThrow();
		mvc.perform(get("/consultations/" + id))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"finish\"")));
		mvc.perform(post("/consultations/" + id).param("symptoms", "cough")
			.param("diagnosis", "diagnosis")
			.param("treatment", "rest")
			.param("version", saved.getVersion().toString())
			.param("finish", "true"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("saveResult", "clinic.finalSaved"));
		mvc.perform(get("/consultations/" + id))
			.andExpect(content()
				.string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"finish\""))));
		assertThat(records.findByAppointmentId(id).orElseThrow().getStatus()).isEqualTo("FINAL");
		assertThat(jdbc.queryForObject("select count(*) from slot_reservations", Integer.class)).isZero();
		consultations.save(id, "", "", "", "", r.getVersion(), true);
		for (String url : List.of("/schedules", "/appointments", "/reception", "/appointments/new?date=" + tomorrow,
				"/appointments/" + id, "/consultations/" + id, "/pets/1/records"))
			mvc.perform(get(url)).andExpect(status().isOk());
	}

	@Test
	void conflictAndFailedReschedulePreserveOriginal() {
		LocalDate d = LocalDate.now(clock).plusDays(1);
		int first = slot(1, d, 9), second = slot(2, d, 10);
		int a = appointments.book(1, 1, first, "");
		appointments.book(3, 3, second, "");
		assertThatThrownBy(() -> appointments.reschedule(a, second, "change")).isInstanceOf(RuntimeException.class);
		assertThat(jdbc.queryForObject("select slot_id from appointments where id=?", Integer.class, a))
			.isEqualTo(first);
		assertThat(
				jdbc.queryForObject("select slot_id from slot_reservations where appointment_id=?", Integer.class, a))
			.isEqualTo(first);
		appointments.cancel(a, "cancel");
		assertThatCode(() -> appointments.book(1, 1, first, "")).doesNotThrowAnyException();
	}

	@Test
	void concurrentBookingsHaveOneWinner() throws Exception {
		int s = slot(1, LocalDate.now(clock).plusDays(1), 9);
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(2);
		try {
			Callable<Boolean> task = () -> {
				start.await();
				try {
					appointments.book(1, 1, s, "");
					return true;
				}
				catch (RuntimeException ex) {
					return false;
				}
			};
			var a = pool.submit(task);
			var b = pool.submit(task);
			start.countDown();
			assertThat((a.get(10, TimeUnit.SECONDS) ? 1 : 0) + (b.get(10, TimeUnit.SECONDS) ? 1 : 0)).isEqualTo(1);
			assertThat(jdbc.queryForObject("select count(*) from appointments", Integer.class)).isEqualTo(1);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void closedSlotAndWrongOwnerAreRejected() {
		int s = slot(1, LocalDate.now(clock).plusDays(1), 9);
		schedules.change(s, false);
		assertThatThrownBy(() -> appointments.book(1, 1, s, "")).isInstanceOf(RuntimeException.class);
		schedules.change(s, true);
		assertThatThrownBy(() -> appointments.book(2, 1, s, "")).isInstanceOf(RuntimeException.class);
	}

	@Test
	void samePetCannotBookDifferentDoctorsAtSameTime() {
		LocalDate d = LocalDate.now(clock).plusDays(1);
		int first = slot(1, d, 9), second = slot(2, d, 9);
		appointments.book(1, 1, first, "");
		assertThatThrownBy(() -> appointments.book(1, 1, second, "")).isInstanceOf(RuntimeException.class);
		assertThat(jdbc.queryForObject("select count(*) from appointments", Integer.class)).isEqualTo(1);
	}

	@Test
	void occupiedScheduleAndIllegalTransitionAreRejected() {
		int s = slot(1, LocalDate.now(clock).plusDays(1), 9);
		int a = appointments.book(1, 1, s, "");
		assertThatThrownBy(() -> schedules.change(s, false)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> consultations.start(a)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> appointments.checkIn(a)).isInstanceOf(RuntimeException.class);
	}

	@Test
	void doctorCannotStartTwoCasesAndStaleDraftIsRejected() {
		LocalDate d = LocalDate.now(clock).plusDays(1);
		int x = slot(1, d, 9), y = slot(1, d, 10);
		int a = appointments.book(1, 1, x, ""), b = appointments.book(3, 3, y, "");
		jdbc.update(
				"update schedule_slots set starts_at=DATEADD('DAY',-1,starts_at),ends_at=DATEADD('DAY',-1,ends_at)");
		appointments.checkIn(a);
		appointments.checkIn(b);
		consultations.start(a);
		assertThatThrownBy(() -> consultations.start(b)).isInstanceOf(RuntimeException.class);
		assertThat(jdbc.queryForObject("select status from appointments where id=?", String.class, b))
			.isEqualTo("CHECKED_IN");
		var r = records.findByAppointmentId(a).orElseThrow();
		consultations.save(a, "symptom", "", "", "", r.getVersion(), false);
		assertThatThrownBy(() -> consultations.save(a, "stale", "", "", "", r.getVersion(), false))
			.isInstanceOf(RuntimeException.class);
	}

	@Test
	void postEndpointsAndConflictPageRender() throws Exception {
		int s = slot(1, LocalDate.now(clock).plusDays(1), 9);
		mvc.perform(post("/appointments").param("ownerId", "1").param("petId", "1").param("slotId", String.valueOf(s)))
			.andExpect(status().is3xxRedirection());
		mvc.perform(post("/appointments").param("ownerId", "1").param("petId", "1").param("slotId", String.valueOf(s)))
			.andExpect(status().isConflict())
			.andExpect(view().name("clinic/error"));
	}

	@Test
	void availableOptionsFollowDateDoctorAndOccupation() throws Exception {
		LocalDate day = LocalDate.now(clock).plusDays(1);
		int open = slot(1, day, 9);
		int occupied = slot(2, day, 10);
		appointments.book(1, 1, occupied, "");
		int closed = slot(3, day, 11);
		schedules.change(closed, false);
		mvc.perform(get("/appointments/new").param("date", day.toString()).param("vetId", "1"))
			.andExpect(status().isOk())
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
				.string(org.hamcrest.Matchers.containsString("09:00–09:30")))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
				.string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("10:00–10:30"))));
		mvc.perform(get("/appointments/new").param("date", day.toString()).param("vetId", "2"))
			.andExpect(status().isOk())
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
				.string(org.hamcrest.Matchers.containsString("暂无可预约时段")));
	}

	@Test
	void chineseEnglishSwitchIsRemembered() throws Exception {
		var session = new org.springframework.mock.web.MockHttpSession();
		mvc.perform(get("/appointments").session(session).param("lang", "en"))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Appointments")));
		mvc.perform(get("/owners/1/pets/new").session(session))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Add pet")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"cat\"")));
		mvc.perform(get("/owners/1/pets/new").session(session).param("lang", "zh"))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("新增宠物")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString(">猫</option>")));
		mvc.perform(post("/appointments").session(session)
			.param("ownerId", "2")
			.param("petId", "1")
			.param("slotId", "99999"))
			.andExpect(status().isConflict())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("请选择属于该主人的宠物")));
	}

}
