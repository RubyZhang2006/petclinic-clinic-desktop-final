package org.springframework.samples.petclinic.security;

import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;

@ControllerAdvice
public class SecurityView {

	@ModelAttribute
	public void identity(Model model, java.security.Principal principal) {
		var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
		String role = "";
		if (auth != null && auth.getPrincipal() instanceof ClinicUser user) {
			role = user.role();
			model.addAttribute("loginName", user.username());
		}
		model.addAttribute("currentRole", role);
		var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));
		model.addAttribute("today", today);
		model.addAttribute("bookingLastDay", today.plusDays(7));
	}

}
