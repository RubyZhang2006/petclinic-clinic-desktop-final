package org.springframework.samples.petclinic.scheduling;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.vet.VetDirectory;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
public class ScheduleService {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final ScheduleSlotRepository slots;

	private final VetDirectory vets;

	private final Clock clock;

	private final JdbcTemplate jdbc;

	public ScheduleService(org.springframework.samples.petclinic.security.AccessPolicy access,
			ScheduleSlotRepository slots, VetDirectory vets, Clock clock, JdbcTemplate jdbc) {
		this.access = access;
		this.slots = slots;
		this.vets = vets;
		this.clock = clock;
		this.jdbc = jdbc;
	}

	public List<ScheduleSlot> list() {
		return slots.findAll().stream().sorted(Comparator.comparing(ScheduleSlot::getStartsAt)).toList();
	}

	@Transactional
	public void create(Integer vetId, LocalDate date, LocalTime start, LocalTime end) {
		access.roles("ADMIN");
		vets.require(vetId);
		new org.springframework.samples.petclinic.system.BookingWindow(clock).require(date);
		if (date == null || start == null || end == null || (!start.isBefore(end) && !end.equals(LocalTime.MIDNIGHT))
				|| start.getMinute() % 30 != 0 || end.getMinute() % 30 != 0 || start.getSecond() != 0
				|| end.getSecond() != 0)
			throw new BusinessException("clinic.validation.14");
		LocalDateTime from = date.atTime(start),
				to = end.equals(LocalTime.MIDNIGHT) ? date.plusDays(1).atStartOfDay() : date.atTime(end);
		BusinessHours.require(from, to);
		if (!from.isAfter(LocalDateTime.now(clock)))
			throw new BusinessException("clinic.validation.15");
		if (jdbc.queryForObject("select count(*) from schedule_slots where vet_id=? and starts_at<? and ends_at>?",
				Integer.class, vetId, java.sql.Timestamp.valueOf(to), java.sql.Timestamp.valueOf(from)) > 0)
			throw new BusinessException("petx.slotExists");
		for (LocalDateTime t = from; t.isBefore(to); t = t.plusMinutes(30)) {
			ScheduleSlot slot = new ScheduleSlot();
			slot.setVetId(vetId);
			slot.setStartsAt(t);
			slot.setEndsAt(t.plusMinutes(30));
			slot.setOpen(true);
			slots.saveAndFlush(slot);
		}
	}

	@Transactional
	public ScheduleSlot lock(Integer id) {
		if (id == null)
			throw new BusinessException("clinic.validation.16");
		return slots.lockById(id).orElseThrow(() -> new BusinessException("clinic.validation.17"));
	}

	public void requireAvailable(ScheduleSlot slot) {
		BusinessHours.require(slot.getStartsAt(), slot.getEndsAt());
		new org.springframework.samples.petclinic.system.BookingWindow(clock).require(slot.getStartsAt().toLocalDate());
		if (!slot.getOpen() || !slot.getStartsAt().isAfter(LocalDateTime.now(clock)))
			throw new BusinessException("clinic.validation.18");
	}

	@Transactional
	public void change(Integer id, boolean open) {
		access.roles("ADMIN");
		ScheduleSlot slot = lock(id);
		BusinessHours.require(slot.getStartsAt(), slot.getEndsAt());
		new org.springframework.samples.petclinic.system.BookingWindow(clock).require(slot.getStartsAt().toLocalDate());
		if (!slot.getStartsAt().isAfter(LocalDateTime.now(clock)))
			throw new BusinessException("clinic.validation.19");
		if (jdbc.queryForObject("select count(*) from slot_reservations where slot_id=?", Integer.class, id) > 0)
			throw new BusinessException("clinic.validation.20");
		slot.setOpen(open);
	}

}
