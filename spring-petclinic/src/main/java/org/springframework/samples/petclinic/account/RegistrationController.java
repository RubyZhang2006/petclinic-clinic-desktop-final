package org.springframework.samples.petclinic.account;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.samples.petclinic.system.BusinessException;

@Controller
public class RegistrationController {

	private final RegistrationService accounts;

	public RegistrationController(RegistrationService accounts) {
		this.accounts = accounts;
	}

	public record Registration(String username, String password, String confirmation, String firstName, String lastName,
			String telephone, String address, String city) {
	}

	@GetMapping("/register")
	public String form(Model model) {
		model.addAttribute("form", java.util.Map.of());
		return "account/register";
	}

	@PostMapping("/register")
	public String submit(@ModelAttribute Registration registration, Model model) {
		try {
			accounts.register(registration.username(), registration.password(), registration.confirmation(),
					registration.firstName(), registration.lastName(), registration.telephone(), registration.address(),
					registration.city());
			return "redirect:/login?registered";
		}
		catch (BusinessException ex) {
			model.addAttribute("registrationError", ex.getMessage());
		}
		catch (org.springframework.dao.DataIntegrityViolationException ex) {
			model.addAttribute("registrationError", "auth.registrationConflict");
		}
		java.util.Map<String, String> safe = new java.util.HashMap<>();
		safe.put("username", clean(registration.username()));
		safe.put("firstName", clean(registration.firstName()));
		safe.put("lastName", clean(registration.lastName()));
		safe.put("telephone", clean(registration.telephone()));
		safe.put("address", clean(registration.address()));
		safe.put("city", clean(registration.city()));
		model.addAttribute("form", safe);
		return "account/register";
	}

	private String clean(String value) {
		return value == null ? "" : value;
	}

}
