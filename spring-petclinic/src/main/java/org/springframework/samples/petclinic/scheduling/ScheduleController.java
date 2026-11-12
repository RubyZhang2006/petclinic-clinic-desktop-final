package org.springframework.samples.petclinic.scheduling;

import java.time.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.samples.petclinic.vet.VetDirectory;

@Controller
public class ScheduleController {

	private final Clock clock;

	private final ScheduleQueryService availability;

	private final ScheduleService schedules;

	private final VetDirectory vets;

	public ScheduleController(ScheduleQueryService availability, Clock clock, ScheduleService schedules,
			VetDirectory vets) {
		this.schedules = schedules;
		this.clock = clock;
		this.availability = availability;

		this.vets = vets;
	}

	@ModelAttribute
	public void common(Model m) {
		m.addAttribute("vets", vets.list());

		m.addAttribute("now", LocalDateTime.now(clock));

	}

	@GetMapping("/schedules")
	public String schedules(@RequestParam(required = false) LocalDate date,
			@RequestParam(required = false) Integer vetId, Model m) {
		if (date == null)
			date = LocalDate.now(clock);
		m.addAttribute("date", date);
		m.addAttribute("vetId", vetId);
		var slots = availability.slots(date, vetId);
		m.addAttribute("slots", slots);
		var doctors = vets.list().stream().filter(v -> vetId == null || v.id().equals(vetId)).toList();
		java.util.Map<String, java.util.Map<String, Object>> cells = new java.util.HashMap<>();
		for (var slot : slots) {
			Object raw = slot.get("starts_at");
			LocalDateTime stamp = raw instanceof java.sql.Timestamp t ? t.toLocalDateTime()
					: LocalDateTime.parse(raw.toString().replace(' ', 'T'));
			cells.put(slot.get("vet_id") + "/" + stamp.toLocalTime(), slot);
		}
		java.util.List<java.util.Map<String, Object>> times = new java.util.ArrayList<>();
		for (int i = 16; i < 34; i++) {
			var time = LocalTime.MIDNIGHT.plusMinutes(i * 30);
			var row = new java.util.HashMap<String, Object>();
			row.put("time", time.toString());
			row.put("end", time.plusMinutes(30).toString());
			row.put("lunch", !BusinessHours.bookable(date.atTime(time), date.atTime(time).plusMinutes(30)));
			row.put("editable",
					BusinessHours.bookable(date.atTime(time), date.atTime(time).plusMinutes(30))
							&& date.atTime(time).isAfter(LocalDateTime.now(clock))
							&& !date.isAfter(LocalDate.now(clock).plusDays(7)) && !date.isBefore(LocalDate.now(clock)));
			times.add(row);
		}
		m.addAttribute("doctors", doctors);
		m.addAttribute("times", times);
		m.addAttribute("cells", cells);
		return "clinic/schedules";
	}

	@PostMapping("/schedules/cell")
	public String cell(@RequestParam Integer vetId, @RequestParam LocalDate date, @RequestParam LocalTime start,
			@RequestParam(defaultValue = "true") boolean open) {
		schedules.create(vetId, date, start, start.plusMinutes(30));
		if (!open) {
			var slot = schedules.list()
				.stream()
				.filter(s -> s.getVetId().equals(vetId) && s.getStartsAt().equals(date.atTime(start)))
				.findFirst()
				.orElseThrow();
			schedules.change(slot.getId(), false);
		}
		return "redirect:/schedules?date=" + date;
	}

	@PostMapping("/schedules")
	public String create(@RequestParam Integer vetId, @RequestParam LocalDate date, @RequestParam LocalTime start,
			@RequestParam LocalTime end, RedirectAttributes r) {
		schedules.create(vetId, date, start, end);
		r.addFlashAttribute("message", "clinic.scheduleCreated");
		return "redirect:/schedules?date=" + date;
	}

	@PostMapping("/schedules/{id}/{action:open|close}")
	public String change(@PathVariable Integer id, @PathVariable String action,
			@RequestParam(required = false) LocalDate date) {
		schedules.change(id, "open".equals(action));
		return "redirect:/schedules" + (date == null ? "" : "?date=" + date);
	}

}
