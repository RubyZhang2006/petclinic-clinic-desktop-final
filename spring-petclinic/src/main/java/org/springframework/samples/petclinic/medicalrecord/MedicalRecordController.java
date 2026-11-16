package org.springframework.samples.petclinic.medicalrecord;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.*;

import org.springframework.samples.petclinic.appointment.*;

import org.springframework.samples.petclinic.reception.ConsultationService;

@Controller
public class MedicalRecordController {

	private final AppointmentQueryService queries;

	private final ConsultationService consultations;

	private final MedicalRecordService records;

	public MedicalRecordController(AppointmentQueryService queries, ConsultationService consultations,
			MedicalRecordService records) {
		this.queries = queries;
		this.consultations = consultations;
		this.records = records;
	}

	@GetMapping("/consultations/{id}")
	public String consultation(@PathVariable Integer id, Model m) {
		var a = queries.detail(id);
		m.addAttribute("a", a);
		m.addAttribute("record", records.findByAppointmentId(id).orElseThrow());
		m.addAttribute("history", records.findByPetIdOrderByRecordedAtDesc(((Number) a.get("pet_id")).intValue()));
		m.addAttribute("legacy", queries.legacy(((Number) a.get("pet_id")).intValue()));
		return "clinic/consultation";
	}

	@PostMapping("/consultations/{id}")
	public String save(@PathVariable Integer id, @RequestParam(defaultValue = "") String symptoms,
			@RequestParam(defaultValue = "") String diagnosis, @RequestParam(defaultValue = "") String treatment,
			@RequestParam(defaultValue = "") String notes, @RequestParam Long version,
			@RequestParam(defaultValue = "false") boolean finish, RedirectAttributes redirect) {
		consultations.save(id, symptoms, diagnosis, treatment, notes, version, finish);
		redirect.addFlashAttribute("saveResult", finish ? "clinic.finalSaved" : "clinic.draftSaved");
		return "redirect:/consultations/" + id;
	}

	@GetMapping("/pets/{id}/records")
	public String history(@PathVariable Integer id, Model m) {
		m.addAttribute("history", records.findByPetIdOrderByRecordedAtDesc(id));
		m.addAttribute("legacy", queries.legacy(id));
		return "clinic/history";
	}

}
