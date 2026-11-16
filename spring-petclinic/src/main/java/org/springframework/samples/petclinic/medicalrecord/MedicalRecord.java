package org.springframework.samples.petclinic.medicalrecord;

import jakarta.persistence.*;
import org.springframework.samples.petclinic.model.BaseEntity;

@Entity
@Table(name = "medical_records")
public class MedicalRecord extends BaseEntity {

	@Version
	private Long version;

	private Integer appointmentId;

	public Integer getAppointmentId() {
		return appointmentId;
	}

	public void setAppointmentId(Integer value) {
		this.appointmentId = value;
	}

	private Integer petId;

	public Integer getPetId() {
		return petId;
	}

	public void setPetId(Integer value) {
		this.petId = value;
	}

	private Integer vetId;

	public Integer getVetId() {
		return vetId;
	}

	public void setVetId(Integer value) {
		this.vetId = value;
	}

	private String symptoms;

	public String getSymptoms() {
		return symptoms;
	}

	public void setSymptoms(String value) {
		this.symptoms = value;
	}

	private String diagnosis;

	public String getDiagnosis() {
		return diagnosis;
	}

	public void setDiagnosis(String value) {
		this.diagnosis = value;
	}

	private String treatment;

	public String getTreatment() {
		return treatment;
	}

	public void setTreatment(String value) {
		this.treatment = value;
	}

	private String notes;

	public String getNotes() {
		return notes;
	}

	public void setNotes(String value) {
		this.notes = value;
	}

	private String status;

	public String getStatus() {
		return status;
	}

	public void setStatus(String value) {
		this.status = value;
	}

	private java.time.LocalDateTime recordedAt;

	public java.time.LocalDateTime getRecordedAt() {
		return recordedAt;
	}

	public void setRecordedAt(java.time.LocalDateTime value) {
		this.recordedAt = value;
	}

	public Long getVersion() {
		return version;
	}

}
