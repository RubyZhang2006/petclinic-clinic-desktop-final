package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
class VisitController {

	private final PetDirectory pets;

	VisitController(PetDirectory pets) {
		this.pets = pets;
	}

	@RequestMapping(value = "/owners/{ownerId}/pets/{petId}/visits/new",
			method = { RequestMethod.GET, RequestMethod.POST })
	String redirect(@PathVariable Integer ownerId, @PathVariable Integer petId) {
		pets.requireOwnedPet(ownerId, petId);
		return "redirect:/appointments/new?ownerId=" + ownerId + "&petId=" + petId;
	}

}
