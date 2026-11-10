package org.springframework.samples.petclinic.account;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AccountController {

	private final AccountService accounts;

	private final AccessPolicy access;

	private final JdbcTemplate jdbc;

	public AccountController(AccountService accounts, AccessPolicy access, JdbcTemplate jdbc) {
		this.accounts = accounts;
		this.access = access;
		this.jdbc = jdbc;
	}

	@GetMapping("/login")
	public String login() {
		return "account/login";
	}

	@GetMapping("/account/password")
	public String password() {
		return "account/password";
	}

	@PostMapping("/account/password")
	public String change(@RequestParam String oldPassword, @RequestParam String newPassword,
			jakarta.servlet.http.HttpServletRequest req) {
		accounts.change(oldPassword, newPassword);
		req.getSession().invalidate();
		org.springframework.security.core.context.SecurityContextHolder.clearContext();
		return "redirect:/login?changed";
	}

	@GetMapping("/admin/accounts")
	public String list(@RequestParam(defaultValue = "") String keyword,
			@RequestParam(defaultValue = "") String roleFilter, @RequestParam(defaultValue = "") String enabledFilter,
			Model m) {
		m.addAttribute("keyword", keyword);
		m.addAttribute("roleFilter", roleFilter);
		m.addAttribute("enabledFilter", enabledFilter);
		m.addAttribute("accounts",
				accounts.list()
					.stream()
					.filter(u -> u.get("username")
						.toString()
						.toLowerCase(java.util.Locale.ROOT)
						.contains(keyword.strip().toLowerCase(java.util.Locale.ROOT)))
					.filter(u -> roleFilter.isEmpty() || roleFilter.equals(u.get("role")))
					.filter(u -> enabledFilter.isEmpty() || enabledFilter.equals(u.get("enabled").toString()))
					.toList());
		m.addAttribute("ownerBindings", jdbc.queryForList(
				"select o.id,o.first_name,o.last_name from owners o where not exists(select 1 from users u where u.owner_id=o.id) order by o.id"));
		m.addAttribute("vetBindings", jdbc.queryForList(
				"select v.id,v.first_name,v.last_name from vets v where not exists(select 1 from users u where u.vet_id=v.id) order by v.id"));
		return "account/accounts";
	}

	@PostMapping("/admin/accounts")
	public String create(@RequestParam String username, @RequestParam String password, @RequestParam String role,
			@RequestParam(required = false) Integer binding, RedirectAttributes r) {
		accounts.create(username, password, role, binding);
		r.addFlashAttribute("accountSuccess", true);
		return "redirect:/admin/accounts";
	}

	@PostMapping("/admin/accounts/{id}/enabled")
	public String enabled(@PathVariable Integer id, @RequestParam boolean enabled) {
		accounts.enabled(id, enabled);
		return "redirect:/admin/accounts";
	}

	@PostMapping("/admin/accounts/{id}/password")
	public String reset(@PathVariable Integer id, @RequestParam String password) {
		accounts.reset(id, password);
		return "redirect:/admin/accounts";
	}

}
