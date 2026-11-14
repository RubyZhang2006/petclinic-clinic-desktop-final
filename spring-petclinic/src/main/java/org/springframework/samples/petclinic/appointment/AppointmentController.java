package org.springframework.samples.petclinic.appointment;

import java.time.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.samples.petclinic.scheduling.*;
import org.springframework.samples.petclinic.medicalrecord.*;
import org.springframework.samples.petclinic.owner.PetDirectory;
import org.springframework.samples.petclinic.vet.VetDirectory;

import org.springframework.samples.petclinic.reception.ConsultationService;

@Controller
public class AppointmentController {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final Clock clock;

	private final ScheduleQueryService availability;

	private final ScheduleService schedules;

	private final AppointmentService appointments;

	private final AppointmentQueryService queries;

	private final ConsultationService consultations;

	private final PetDirectory pets;

	private final VetDirectory vets;

	public AppointmentController(org.springframework.samples.petclinic.security.AccessPolicy access,
			ScheduleQueryService availability, Clock clock, ScheduleService schedules, AppointmentService appointments,
			AppointmentQueryService queries, ConsultationService consultations, PetDirectory pets, VetDirectory vets) {
		this.access = access;
		this.schedules = schedules;
		this.appointments = appointments;
		this.clock = clock;
		this.availability = availability;
		this.queries = queries;
		this.consultations = consultations;
		this.pets = pets;
		this.vets = vets;
	}

	@ModelAttribute
	public void common(Model m) {
		m.addAttribute("vets", access.vetScope() == null ? vets.list()
				: vets.list().stream().filter(v -> v.id().equals(access.vetScope())).toList());
		m.addAttribute("pets", pets.list());
		m.addAttribute("now", LocalDateTime.now(clock));
		m.addAttribute("statuses", AppointmentStatus.values());
		java.util.Map<String, String> labels = new java.util.LinkedHashMap<>();
		for (AppointmentStatus status : AppointmentStatus.values())
			labels.put(status.name(), AppointmentStatus.label(status.name()));
		m.addAttribute("statusLabels", labels);
	}

	@GetMapping("/appointments")
	public String list(@RequestParam(required = false) LocalDate date,
			@RequestParam(required = false) LocalDate endDate, @RequestParam(required = false) Integer vetId,
			@RequestParam(required = false) String status, @RequestParam(required = false) Integer petId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(required = false) Integer ownerFilter,
			@RequestParam(required = false) String keyword, jakarta.servlet.http.HttpServletRequest request, Model m) {
		if ("VET".equals(access.role()))
			return "redirect:/vet/appointments";
		if ("ADMIN".equals(access.role()))
			return "redirect:/admin/appointments";
		boolean reception = request.getRequestURI().endsWith("reception");
		if (reception)
			access.roles("ADMIN", "VET");
		if (access.vetScope() != null)
			vetId = access.vetScope();
		if (date == null)
			date = LocalDate.now(clock);
		if (reception)
			date = LocalDate.now(clock);
		m.addAttribute("date", date);
		m.addAttribute("vetId", vetId);
		m.addAttribute("status", status);
		m.addAttribute("petId", petId);
		m.addAttribute("page", Math.max(0, page));
		m.addAttribute("reception", reception);
		if (reception)
			endDate = date;
		if (endDate != null && endDate.isBefore(date))
			throw new org.springframework.samples.petclinic.system.BusinessException("结束日期不能早于开始日期");
		m.addAttribute("endDate", endDate);
		m.addAttribute("ownerFilter", ownerFilter);
		m.addAttribute("keyword", keyword);
		m.addAttribute("rows", queries.list(date, endDate, vetId, status, petId, page, ownerFilter, keyword));
		return "clinic/appointments";
	}

	@GetMapping("/appointments/new")
	public String form(@RequestParam(required = false) LocalDate date, @RequestParam(required = false) Integer vetId,
			@RequestParam(required = false) Integer ownerId, @RequestParam(required = false) Integer petId, Model m) {
		if (date == null)
			date = LocalDate.now(clock);
		m.addAttribute("date", date);
		m.addAttribute("vetId", vetId);
		ownerId = access.ownerScope();
		m.addAttribute("ownerId", ownerId);
		m.addAttribute("petId", petId);
		m.addAttribute("slots", availability.available(date, vetId, LocalDateTime.now(clock)));
		return "clinic/new";
	}

	@PostMapping("/appointments")
	public String book(@RequestParam(required = false) Integer ownerId, @RequestParam Integer petId,
			@RequestParam Integer slotId, @RequestParam(defaultValue = "") String reason) {
		return "redirect:/appointments/" + appointments.book(ownerId, petId, slotId, reason);
	}

	@GetMapping("/appointments/{id}")
	public String detail(@PathVariable Integer id, Model m) {
		m.addAttribute("a", queries.detail(id));
		m.addAttribute("events", queries.events(id));
		m.addAttribute("futureSlots",
				schedules.list()
					.stream()
					.filter(s -> BusinessHours.bookable(s.getStartsAt(), s.getEndsAt()) && s.getOpen()
							&& s.getStartsAt().isAfter(LocalDateTime.now(clock))
							&& !s.getStartsAt().toLocalDate().isAfter(LocalDate.now(clock).plusDays(7)))
					.toList());
		return "clinic/detail";
	}

	@PostMapping("/appointments/{id}/{action:cancel|reschedule|check-in|start|no-show}")
	public String action(@PathVariable Integer id, @PathVariable String action,
			@RequestParam(defaultValue = "") String reason, @RequestParam(required = false) Integer slotId,
			@RequestParam(defaultValue = "") String returnTo) {
		switch (action) {
			case "cancel" -> appointments.cancel(id, reason);
			case "reschedule" -> appointments.reschedule(id, slotId, reason);
			case "check-in" -> appointments.checkIn(id);
			case "start" -> {
				consultations.start(id);
				return "redirect:/consultations/" + id;
			}
			case "no-show" -> appointments.noShow(id, reason);
			default -> throw new IllegalArgumentException();
		}
		return "reception".equals(returnTo) ? "redirect:/reception" : "redirect:/appointments/" + id;
	}

}
