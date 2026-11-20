package org.springframework.samples.petclinic.demo;

import java.time.*;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.samples.petclinic.scheduling.*;
import org.springframework.samples.petclinic.appointment.*;
import org.springframework.samples.petclinic.medicalrecord.*;

/** Demo fixtures are imported independently of live booking validation. */
@Component
@ConditionalOnExpression("('${database:h2}' == 'h2' || '${database:h2}' == 'sqlite') && '${clinic.demo.enabled:true}' == 'true'")
public class DemoDataInitializer implements ApplicationRunner {

	private final JdbcTemplate jdbc;

	private final ScheduleSlotRepository slots;

	private final AppointmentRepository appointments;

	private final MedicalRecordRepository records;

	private final Clock clock;

	public DemoDataInitializer(JdbcTemplate jdbc, ScheduleSlotRepository slots, AppointmentRepository appointments,
			MedicalRecordRepository records, Clock clock) {
		this.jdbc = jdbc;
		this.slots = slots;
		this.appointments = appointments;
		this.records = records;
		this.clock = clock;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		LocalDate today = LocalDate.now(clock);
		List<Integer> pets = jdbc.queryForList("select id from pets order by id", Integer.class);
		List<Integer> vets = jdbc.queryForList("select id from vets order by id", Integer.class);
		if (pets.size() < 6 || vets.size() < 3)
			return;
		String[] states = { "BOOKED", "CHECKED_IN", "IN_PROGRESS", "COMPLETED", "CANCELLED", "NO_SHOW" };
		for (int i = 0; i < states.length; i++)
			seed(states[i].equals("NO_SHOW") ? today.minusDays(1) : today, 9 + i / 2, (i % 2) * 30, vets.get(i % 3),
					pets.get(i), states[i], i);
		for (int i = 0; i < 3; i++)
			seed(today.plusDays(1), 9 + i, 0, vets.get(i), pets.get(i), "BOOKED", 10 + i);
		// Future free slots for manual booking, including the remainder of today.
		LocalDateTime now = LocalDateTime.now(clock);
		for (int day = 0; day < 3; day++)
			for (Integer vet : vets)
				for (int hour = 9; hour < 18; hour++)
					for (int minute : new int[] { 0, 30 }) {
						LocalDateTime start = today.plusDays(day).atTime(hour, minute);
						if (start.isAfter(now) && org.springframework.samples.petclinic.scheduling.BusinessHours
							.bookable(start, start.plusMinutes(30)))
							slot(vet, start);
					}
	}

	private ScheduleSlot slot(Integer vet, LocalDateTime start) {
		List<Integer> existing = jdbc.queryForList("select id from schedule_slots where vet_id=? and starts_at=?",
				Integer.class, vet, java.sql.Timestamp.valueOf(start));
		if (!existing.isEmpty())
			return slots.findById(existing.get(0)).orElseThrow();
		ScheduleSlot s = new ScheduleSlot();
		s.setVetId(vet);
		s.setStartsAt(start);
		s.setEndsAt(start.plusMinutes(30));
		s.setOpen(true);
		return slots.saveAndFlush(s);
	}

	private void seed(LocalDate date, int hour, int minute, Integer vet, Integer pet, String state, int index) {
		String number = "DEMO-" + date + "-" + index;
		if (jdbc.queryForObject("select count(*) from appointments where number=?", Integer.class, number) > 0)
			return;
		ScheduleSlot s = slot(vet, date.atTime(hour, minute));
		if (jdbc.queryForObject("select count(*) from slot_reservations where slot_id=? or (pet_id=? and starts_at=?)",
				Integer.class, s.getId(), pet, java.sql.Timestamp.valueOf(s.getStartsAt())) > 0)
			return;
		if (state.equals("IN_PROGRESS")
				&& jdbc.queryForObject("select count(*) from vet_consultations where vet_id=?", Integer.class, vet) > 0)
			return;
		Appointment a = new Appointment();
		a.setNumber(number);
		a.setPetId(pet);
		a.setSlotId(s.getId());
		a.setReason("演示数据：" + AppointmentStatus.label(state));
		a.transitionTo(AppointmentStatus.BOOKED);
		if (state.equals("CANCELLED") || state.equals("NO_SHOW"))
			a.transitionTo(AppointmentStatus.valueOf(state));
		if (List.of("CHECKED_IN", "IN_PROGRESS", "COMPLETED").contains(state)) {
			a.transitionTo(AppointmentStatus.CHECKED_IN);
			a.setCheckedInAt(s.getStartsAt().minusMinutes(10));
		}
		if (List.of("IN_PROGRESS", "COMPLETED").contains(state)) {
			a.transitionTo(AppointmentStatus.IN_PROGRESS);
			a.setStartedAt(s.getStartsAt());
		}
		if (state.equals("COMPLETED")) {
			a.transitionTo(AppointmentStatus.COMPLETED);
			a.setCompletedAt(s.getEndsAt());
		}
		appointments.saveAndFlush(a);
		if (List.of("BOOKED", "CHECKED_IN", "IN_PROGRESS").contains(state))
			jdbc.update("insert into slot_reservations(appointment_id,slot_id,pet_id,starts_at) values (?,?,?,?)",
					a.getId(), s.getId(), pet, java.sql.Timestamp.valueOf(s.getStartsAt()));
		if (state.equals("IN_PROGRESS"))
			jdbc.update("insert into vet_consultations(vet_id,appointment_id) values (?,?)", vet, a.getId());
		if (List.of("IN_PROGRESS", "COMPLETED").contains(state)) {
			MedicalRecord r = new MedicalRecord();
			r.setAppointmentId(a.getId());
			r.setPetId(pet);
			r.setVetId(vet);
			r.setSymptoms("演示症状：食欲下降");
			r.setDiagnosis("演示诊断记录");
			r.setTreatment("演示治疗建议");
			r.setNotes("仅用于课程演示，不构成诊疗建议");
			r.setStatus(state.equals("COMPLETED") ? "FINAL" : "DRAFT");
			if (state.equals("COMPLETED"))
				r.setRecordedAt(s.getEndsAt());
			records.saveAndFlush(r);
		}
		jdbc.update(
				"insert into appointment_events(appointment_id,event_type,new_slot_id,reason,occurred_at) values (?,?,?,?,?)",
				a.getId(), "DEMO_IMPORT", s.getId(), "演示初始状态：" + state,
				java.sql.Timestamp.valueOf(s.getStartsAt().minusMinutes(30)));
	}

}
