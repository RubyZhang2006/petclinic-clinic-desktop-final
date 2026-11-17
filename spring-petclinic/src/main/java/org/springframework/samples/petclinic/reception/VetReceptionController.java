package org.springframework.samples.petclinic.reception;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.samples.petclinic.security.AccessPolicy;
import org.springframework.samples.petclinic.portal.PortalReadService;

@Controller
public class VetReceptionController {

	private final PortalReadService read;

	private final AccessPolicy access;

	private final Clock clock;

	public VetReceptionController(PortalReadService read, AccessPolicy access, Clock clock) {
		this.read = read;
		this.access = access;
		this.clock = clock;
	}

	@GetMapping("/reception")
	public String page(@RequestParam(defaultValue = "") String keyword, Model model) {
		if ("ADMIN".equals(access.role()))
			return "redirect:/admin/reception";
		access.roles("VET");
		LocalDate day = LocalDate.now(clock);
		var rows = read.rows("daily", null, null, null, keyword, "", 0);
		List<Map<String, Object>> lanes = new ArrayList<>();
		for (String state : List.of("WAIT", "IN_PROGRESS", "COMPLETED")) {
			var selected = rows.stream().filter(r -> state.equals(r.get("display_status"))).toList();
			Map<String, Object> lane = new HashMap<>();
			lane.put("state", state);
			lane.put("rows", selected);
			lane.put("total", selected.size());
			lanes.add(lane);
		}
		model.addAttribute("date", day);
		model.addAttribute("keyword", keyword);
		model.addAttribute("lanes", lanes);
		return "clinic/reception";
	}

}
