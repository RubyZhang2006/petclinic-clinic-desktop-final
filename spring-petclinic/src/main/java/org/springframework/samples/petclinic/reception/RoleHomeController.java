package org.springframework.samples.petclinic.reception;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.samples.petclinic.security.AccessPolicy;
import java.time.*;

@Controller
public class RoleHomeController {

	private final AccessPolicy access;

	private final AdminOverviewService overview;

	private final org.springframework.samples.petclinic.appointment.AppointmentQueryService appointments;

	private final org.springframework.samples.petclinic.vet.VetDirectory vets;

	private final Clock clock;

	private final org.springframework.samples.petclinic.scheduling.ScheduleQueryService schedules;

	public RoleHomeController(AccessPolicy access, AdminOverviewService overview,
			org.springframework.samples.petclinic.appointment.AppointmentQueryService appointments,
			org.springframework.samples.petclinic.vet.VetDirectory vets,
			org.springframework.samples.petclinic.scheduling.ScheduleQueryService schedules, Clock clock) {
		this.access = access;
		this.overview = overview;
		this.appointments = appointments;
		this.vets = vets;
		this.clock = clock;
		this.schedules = schedules;
	}

	@GetMapping("/admin/appointments/{id}")
	public String detail(@PathVariable Integer id) {
		access.appointment(id, "ADMIN");
		return "redirect:/appointments/" + id;
	}

	@GetMapping("/vet/reception")
	public String vet() {
		access.roles("VET");
		return "redirect:/reception";
	}

	@GetMapping("/vet/schedules")
	public String schedule(@RequestParam(required = false) LocalDate date, Model m) {
		access.roles("VET");
		if (date == null)
			date = LocalDate.now(clock);
		m.addAttribute("date", date);
		m.addAttribute("slots", schedules.slots(date, access.vetScope()));
		return "account/vetSchedule";
	}

}
