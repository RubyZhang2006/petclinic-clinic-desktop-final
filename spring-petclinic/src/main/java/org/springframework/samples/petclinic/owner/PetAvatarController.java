package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class PetAvatarController {

	private final PetAvatarService avatars;

	public PetAvatarController(PetAvatarService avatars) {
		this.avatars = avatars;
	}

	@PostMapping("/owner/pets/{id}/avatar")
	public String upload(@PathVariable Integer id, @RequestParam MultipartFile avatar) {
		avatars.upload(id, avatar);
		return "redirect:/owner/home";
	}

	@GetMapping("/pets/{id}/avatar")
	public ResponseEntity<byte[]> image(@PathVariable Integer id) {
		byte[] bytes = avatars.read(id);
		if (bytes != null)
			return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.contentType(MediaType.IMAGE_PNG)
				.body(bytes);
		String svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 160 160'><rect width='160' height='160' rx='80' fill='#f0f1f2'/><ellipse cx='80' cy='100' rx='34' ry='25' fill='#c4c8cc'/><g fill='#c4c8cc'><circle cx='44' cy='67' r='13'/><circle cx='68' cy='48' r='13'/><circle cx='96' cy='48' r='13'/><circle cx='118' cy='70' r='13'/></g></svg>";
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.contentType(MediaType.valueOf("image/svg+xml"))
			.body(svg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

}
