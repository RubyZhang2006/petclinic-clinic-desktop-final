package org.springframework.samples.petclinic.portal;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.samples.petclinic.security.AccessPolicy;
import org.springframework.samples.petclinic.system.*;
import org.springframework.samples.petclinic.vet.VetDirectory;

@Controller
public class PortalController {

	private final PortalReadService read;

	private final AccessPolicy access;

	private final BookingWindow window;

	private final VetDirectory vets;

	public PortalController(PortalReadService read, AccessPolicy access, BookingWindow window, VetDirectory vets) {
		this.read = read;
		this.access = access;
		this.window = window;
		this.vets = vets;
	}

	@GetMapping({ "/admin/appointments", "/vet/appointments" })
	public String bookings(@RequestParam(required = false) LocalDate date,
			@RequestParam(required = false) Integer vetId, @RequestParam(defaultValue = "") String keyword,
			@RequestParam(defaultValue = "") String state, @RequestParam(defaultValue = "0") int page,
			jakarta.servlet.http.HttpServletRequest req, Model m) {
		boolean admin = req.getRequestURI().startsWith("/admin/");
		access.roles(admin ? "ADMIN" : "VET");
		if (date == null)
			date = window.today();
		window.require(date);
		state(state, List.of("WAIT", "IN_PROGRESS", "COMPLETED", "NO_SHOW"));
		common(m, date, vetId, keyword, state, page);
		m.addAttribute("mode", "bookings");
		m.addAttribute("days",
				java.util.stream.IntStream.rangeClosed(0, 7).mapToObj(i -> window.today().plusDays(i)).toList());
		m.addAttribute("rows", read.rows("bookings", date, date, vetId, keyword, state, page));
		return "portal/list";
	}

	@GetMapping("/admin/reception")
	public String daily(@RequestParam(required = false) Integer vetId, @RequestParam(defaultValue = "") String keyword,
			@RequestParam(defaultValue = "") String state, Model m) {
		access.roles("ADMIN");
		state(state, List.of("WAIT", "IN_PROGRESS", "COMPLETED"));
		common(m, window.today(), vetId, keyword, state, 0);
		m.addAttribute("mode", "daily");
		var rows = read.rows("daily", null, null, vetId, keyword, state, 0);
		m.addAttribute("rows", rows);
		Map<String, Long> counts = new LinkedHashMap<>();
		for (String status : List.of("WAIT", "IN_PROGRESS", "COMPLETED"))
			counts.put(status, rows.stream().filter(r -> status.equals(r.get("display_status"))).count());
		m.addAttribute("counts", counts);
		return "portal/list";
	}

	@GetMapping({ "/admin/history", "/vet/history", "/owner/records" })
	public String history(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
			@RequestParam(required = false) Integer vetId, @RequestParam(defaultValue = "") String keyword,
			@RequestParam(defaultValue = "") String state, @RequestParam(defaultValue = "0") int page,
			jakarta.servlet.http.HttpServletRequest req, Model m) {
		String path = req.getRequestURI();
		boolean admin = path.startsWith("/admin/");
		access.roles(admin ? "ADMIN" : path.startsWith("/vet/") ? "VET" : "OWNER");
		state(state, admin ? List.of("NO_SHOW", "COMPLETED") : List.of("COMPLETED"));
		common(m, window.today(), vetId, keyword, state, page);
		m.addAttribute("from", from);
		m.addAttribute("to", to);
		m.addAttribute("mode", "history");
		m.addAttribute("rows", read.rows(admin ? "history" : "records", from, to, vetId, keyword, state, page));
		return "portal/list";
	}

	private void state(String state, List<String> allowed) {
		if (!state.isEmpty() && !allowed.contains(state))
			throw new BusinessException("portal.badState");
	}

	private void common(Model m, LocalDate date, Integer vet, String keyword, String state, int page) {
		m.addAttribute("date", date);
		m.addAttribute("today", window.today());
		m.addAttribute("bookingLastDay", window.lastDay());
		m.addAttribute("vetId", vet);
		m.addAttribute("keyword", keyword);
		m.addAttribute("state", state);
		m.addAttribute("page", Math.max(0, page));
		m.addAttribute("vets", vets.list());
	}

}
