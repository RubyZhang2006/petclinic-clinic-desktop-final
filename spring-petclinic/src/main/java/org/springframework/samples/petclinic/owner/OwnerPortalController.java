package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import java.time.LocalDate;

@Controller
public class OwnerPortalController {

	private final OwnerPortalService owners;

	private final PetLifecycleService lifecycle;

	public OwnerPortalController(OwnerPortalService owners, PetLifecycleService lifecycle) {
		this.owners = owners;
		this.lifecycle = lifecycle;
	}

	@GetMapping("/owner/home")
	public String home(Model m) {
		m.addAttribute("profile", owners.profile());
		m.addAttribute("pets", owners.pets());
		return "account/owner";
	}

	@GetMapping("/owner/pets/{id}/edit")
	public String edit(@PathVariable Integer id, Model m) {
		m.addAttribute("pet", lifecycle.active(id));
		m.addAttribute("types", owners.types());
		return "account/pet";
	}

	@PostMapping("/owner/pets/{id}/edit")
	public String save(@PathVariable Integer id, @RequestParam String name, @RequestParam LocalDate birthDate,
			@RequestParam(required = false) Integer typeId, @RequestParam(required = false) String sex,
			@RequestParam(defaultValue = "") String healthStatus) {
		lifecycle.update(id, name, birthDate, healthStatus, typeId, sex);
		return "redirect:/owner/home";
	}

	@PostMapping("/owner/profile")
	public String profile(@RequestParam String firstName, @RequestParam String lastName, @RequestParam String telephone,
			@RequestParam String address, @RequestParam String city) {
		owners.editProfile(firstName, lastName, telephone, address, city);
		return "redirect:/owner/home";
	}

	@GetMapping("/owner/pets/new")
	public String newPet(Model m) {
		m.addAttribute("types", owners.types());
		m.addAttribute("pet", java.util.Map.of("name", "", "health_status", "", "sex", "UNKNOWN"));
		m.addAttribute("creating", true);
		return "account/pet";
	}

	@PostMapping("/owner/pets/new")
	public String create(@RequestParam String name, @RequestParam LocalDate birthDate, @RequestParam Integer typeId,
			@RequestParam String sex, @RequestParam(defaultValue = "") String healthStatus) {
		lifecycle.create(name, birthDate, typeId, sex, healthStatus);
		return "redirect:/owner/home";
	}

	@PostMapping("/owner/pets/{id}/retire")
	public String retire(@PathVariable Integer id) {
		lifecycle.retire(id);
		return "redirect:/owner/home";
	}

}
