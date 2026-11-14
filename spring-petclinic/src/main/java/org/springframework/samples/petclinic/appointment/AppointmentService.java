package org.springframework.samples.petclinic.appointment;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.owner.PetDirectory;
import org.springframework.samples.petclinic.scheduling.*;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
@Transactional
public class AppointmentService {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final AppointmentRepository appointments;

	private final ScheduleService schedules;

	private final PetDirectory pets;

	private final JdbcTemplate jdbc;

	private final Clock clock;

	public AppointmentService(org.springframework.samples.petclinic.security.AccessPolicy access,
			AppointmentRepository appointments, ScheduleService schedules, PetDirectory pets, JdbcTemplate jdbc,
			Clock clock) {
		this.access = access;
		this.appointments = appointments;
		this.schedules = schedules;
		this.pets = pets;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	public Appointment lock(Integer id) {
		access.appointment(id, "ADMIN", "OWNER", "VET");
		return appointments.lockById(id).orElseThrow(() -> new BusinessException("clinic.validation.1"));
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	private void require(Appointment a, String state) {
		if (!state.equals(a.getStatus()))
			throw new BusinessException("clinic.validation.2");
	}

	private void text(String value, int max, boolean required) {
		if ((required && (value == null || value.isBlank())) || (value != null && value.length() > max))
			throw new BusinessException("clinic.invalidText", max);
	}

	private void reserve(Appointment a, ScheduleSlot slot) {
		jdbc.update("insert into slot_reservations(appointment_id,slot_id,pet_id,starts_at) values (?,?,?,?)",
				a.getId(), slot.getId(), a.getPetId(), java.sql.Timestamp.valueOf(slot.getStartsAt()));
	}

	private void event(Appointment a, String type, Integer oldSlot, String reason) {
		jdbc.update(
				"insert into appointment_events(appointment_id,event_type,old_slot_id,new_slot_id,reason,occurred_at) values (?,?,?,?,?,?)",
				a.getId(), type, oldSlot, a.getSlotId(), reason, java.sql.Timestamp.valueOf(now()));
		access.audit(a.getId(), type);
	}

	private void release(Appointment a) {
		jdbc.update("delete from slot_reservations where appointment_id=?", a.getId());
		var slot = schedules.lock(a.getSlotId());
		if (slot.getStartsAt().isAfter(now()) && BusinessHours.bookable(slot.getStartsAt(), slot.getEndsAt()))
			slot.setOpen(true);
	}

	public Integer book(Integer ownerId, Integer petId, Integer slotId, String reason) {
		access.roles("OWNER");
		Integer scopeOwner = access.ownerScope();
		if (scopeOwner != null)
			ownerId = scopeOwner;
		pets.requireOwnedPet(ownerId, petId);
		text(reason, 500, false);
		ScheduleSlot slot = schedules.lock(slotId);
		schedules.requireAvailable(slot);
		Appointment a = new Appointment();
		a.setNumber(UUID.randomUUID().toString());
		a.setPetId(petId);
		a.setSlotId(slotId);
		a.setReason(reason);
		a.transitionTo(AppointmentStatus.BOOKED);
		appointments.saveAndFlush(a);
		reserve(a, slot);
		event(a, "BOOKED", null, reason);
		return a.getId();
	}

	public void cancel(Integer id, String reason) {
		access.appointment(id, "OWNER");
		text(reason, 255, true);
		Appointment a = lock(id);
		require(a, "BOOKED");
		ScheduleSlot s = schedules.lock(a.getSlotId());
		if (!s.getStartsAt().isAfter(now()))
			throw new BusinessException("clinic.validation.3");
		a.transitionTo(AppointmentStatus.CANCELLED);
		release(a);
		event(a, "CANCELLED", a.getSlotId(), reason);
	}

	public void reschedule(Integer id, Integer target, String reason) {
		access.appointment(id, "OWNER");
		text(reason, 255, true);
		if (target == null)
			throw new BusinessException("clinic.validation.4");
		Appointment a = lock(id);
		require(a, "BOOKED");
		Integer old = a.getSlotId();
		for (Integer key : new TreeSet<>(List.of(old, target)))
			schedules.lock(key);
		ScheduleSlot original = schedules.lock(old);
		if (!original.getStartsAt().isAfter(now()))
			throw new BusinessException("clinic.validation.5");
		if (old.equals(target))
			return;
		ScheduleSlot next = schedules.lock(target);
		schedules.requireAvailable(next);
		release(a);
		a.setSlotId(target);
		reserve(a, next);
		event(a, "RESCHEDULED", old, reason);
	}

	public void checkIn(Integer id) {
		access.appointment(id, "VET");
		Appointment a = lock(id);
		require(a, "BOOKED");
		ScheduleSlot s = schedules.lock(a.getSlotId());
		if (!s.getStartsAt().toLocalDate().equals(LocalDate.now(clock)))
			throw new BusinessException("clinic.validation.6");
		a.transitionTo(AppointmentStatus.CHECKED_IN);
		a.setCheckedInAt(now());
		event(a, "CHECKED_IN", null, null);
	}

	public Appointment start(Integer id) {
		access.appointment(id, "VET");
		Appointment a = lock(id);
		require(a, "CHECKED_IN");
		ScheduleSlot slot = schedules.lock(a.getSlotId());
		jdbc.update("insert into vet_consultations(vet_id,appointment_id) values (?,?)", slot.getVetId(), id);
		a.transitionTo(AppointmentStatus.IN_PROGRESS);
		a.setStartedAt(now());
		event(a, "IN_PROGRESS", null, null);
		return a;
	}

	public void complete(Appointment a) {
		access.appointment(a.getId(), "VET");
		require(a, "IN_PROGRESS");
		a.transitionTo(AppointmentStatus.COMPLETED);
		a.setCompletedAt(now());
		release(a);
		jdbc.update("delete from vet_consultations where appointment_id=?", a.getId());
		event(a, "COMPLETED", null, null);
	}

	public void noShow(Integer id, String reason) {
		access.appointment(id, "VET");
		text(reason, 255, true);
		Appointment a = lock(id);
		require(a, "BOOKED");
		ScheduleSlot s = schedules.lock(a.getSlotId());
		if (!s.getStartsAt().toLocalDate().isBefore(LocalDate.now(clock)))
			throw new BusinessException("clinic.validation.7");
		a.transitionTo(AppointmentStatus.NO_SHOW);
		release(a);
		event(a, "NO_SHOW", null, reason);
	}

	public Integer vetId(Appointment a) {
		return schedules.lock(a.getSlotId()).getVetId();
	}

}
