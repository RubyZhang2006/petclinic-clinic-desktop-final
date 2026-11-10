package org.springframework.samples.petclinic.owner;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(VisitController.class)
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc(addFilters = false)
class VisitControllerTests {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	PetDirectory pets;

	@Test
	void legacyEndpointsRedirectWithoutCreatingVisits() throws Exception {
		Owner owner = new Owner();
		Pet pet = new Pet();
		pet.setId(1);
		owner.addPet(pet);

		mvc.perform(get("/owners/1/pets/1/visits/new"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/appointments/new?ownerId=1&petId=1"));
		mvc.perform(post("/owners/1/pets/1/visits/new")).andExpect(status().is3xxRedirection());
		org.assertj.core.api.Assertions.assertThat(pet.getVisits()).isEmpty();
	}

}
