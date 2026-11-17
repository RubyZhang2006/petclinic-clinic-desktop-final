package org.springframework.samples.petclinic.reception;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.samples.petclinic.appointment.*;
import org.springframework.samples.petclinic.medicalrecord.*;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
@Transactional
public class ConsultationService {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final AppointmentService appointments;

	private final MedicalRecordService records;

	public ConsultationService(org.springframework.samples.petclinic.security.AccessPolicy access,
			AppointmentService appointments, MedicalRecordService records) {
		this.access = access;
		this.appointments = appointments;
		this.records = records;
	}

	public void start(Integer id) {
		access.appointment(id, "VET");
		Appointment existing = appointments.lock(id);
		if ("BOOKED".equals(existing.getStatus()))
			appointments.checkIn(id);
		Appointment a = appointments.start(id);
		records.draft(id, a.getPetId(), appointments.vetId(a));
	}

	public void save(Integer id, String symptoms, String diagnosis, String treatment, String notes, Long version,
			boolean finish) {
		access.appointment(id, "VET");
		Appointment a = appointments.lock(id);
		if (finish && "COMPLETED".equals(a.getStatus()))
			return;
		if (!"IN_PROGRESS".equals(a.getStatus()))
			throw new BusinessException("clinic.validation.13");
		records.save(id, symptoms, diagnosis, treatment, notes, version, finish);
		if (finish)
			appointments.complete(a);
	}

}
