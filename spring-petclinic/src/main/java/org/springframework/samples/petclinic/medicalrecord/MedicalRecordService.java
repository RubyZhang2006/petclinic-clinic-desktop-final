package org.springframework.samples.petclinic.medicalrecord;

import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
@Transactional
public class MedicalRecordService {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final MedicalRecordRepository records;

	private final Clock clock;

	public MedicalRecordService(org.springframework.samples.petclinic.security.AccessPolicy access,
			MedicalRecordRepository records, Clock clock) {
		this.access = access;
		this.records = records;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public java.util.Optional<MedicalRecord> findByAppointmentId(Integer id) {
		access.appointment(id, "ADMIN", "OWNER", "VET");
		var result = records.findByAppointmentId(id);
		if (result.isPresent())
			access.record(id, "DRAFT".equals(result.get().getStatus()));
		return result;
	}

	@Transactional(readOnly = true)
	public java.util.List<MedicalRecord> findByPetIdOrderByRecordedAtDesc(Integer id) {
		access.pet(id);
		return records.findByPetIdOrderByRecordedAtDesc(id)
			.stream()
			.filter(r -> "FINAL".equals(r.getStatus())
					|| ("VET".equals(access.role()) && r.getVetId().equals(access.vetScope())))
			.toList();
	}

	public MedicalRecord draft(Integer appointmentId, Integer petId, Integer vetId) {
		access.appointment(appointmentId, "VET");
		return records.findByAppointmentId(appointmentId).orElseGet(() -> {
			MedicalRecord r = new MedicalRecord();
			r.setAppointmentId(appointmentId);
			r.setPetId(petId);
			r.setVetId(vetId);
			r.setStatus("DRAFT");
			return records.saveAndFlush(r);
		});
	}

	public MedicalRecord save(Integer appointmentId, String symptoms, String diagnosis, String treatment, String notes,
			Long version, boolean finish) {
		access.appointment(appointmentId, "VET");
		MedicalRecord r = records.findByAppointmentId(appointmentId)
			.orElseThrow(() -> new BusinessException("clinic.validation.8"));
		if (!"DRAFT".equals(r.getStatus()))
			throw new BusinessException("clinic.validation.9");
		if (version == null || !version.equals(r.getVersion()))
			throw new BusinessException("clinic.validation.10");
		validate(symptoms, 2000, finish);
		validate(diagnosis, 2000, finish);
		validate(treatment, 2000, finish);
		validate(notes, 1000, false);
		r.setSymptoms(symptoms);
		r.setDiagnosis(diagnosis);
		r.setTreatment(treatment);
		r.setNotes(notes);
		if (finish) {
			r.setStatus("FINAL");
			r.setRecordedAt(LocalDateTime.now(clock));
		}
		return records.saveAndFlush(r);
	}

	private void validate(String s, int max, boolean required) {
		if ((required && (s == null || s.isBlank())) || (s != null && s.length() > max))
			throw new BusinessException("clinic.validation.11");
	}

}
