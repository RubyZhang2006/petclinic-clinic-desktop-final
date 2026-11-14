package org.springframework.samples.petclinic.appointment;

import jakarta.persistence.*;
import org.springframework.samples.petclinic.model.BaseEntity;

@Entity
@Table(name = "appointments")
public class Appointment extends BaseEntity {

	@Version
	private Long version;

	private Integer petId;

	public Integer getPetId() {
		return petId;
	}

	public void setPetId(Integer value) {
		this.petId = value;
	}

	private Integer slotId;

	public Integer getSlotId() {
		return slotId;
	}

	public void setSlotId(Integer value) {
		this.slotId = value;
	}

	private String number;

	public String getNumber() {
		return number;
	}

	public void setNumber(String value) {
		this.number = value;
	}

	private String status;

	public String getStatus() {
		return status;
	}

	public void transitionTo(AppointmentStatus next) {
		if (status == null) {
			if (next != AppointmentStatus.BOOKED)
				throw new org.springframework.samples.petclinic.system.BusinessException("clinic.stateInitial");
		}
		else {
			AppointmentStatus current = AppointmentStatus.valueOf(status);
			boolean allowed = switch (current) {
				case BOOKED -> next == AppointmentStatus.CANCELLED || next == AppointmentStatus.NO_SHOW
						|| next == AppointmentStatus.CHECKED_IN;
				case CHECKED_IN -> next == AppointmentStatus.IN_PROGRESS;
				case IN_PROGRESS -> next == AppointmentStatus.COMPLETED;
				default -> false;
			};
			if (!allowed)
				throw new org.springframework.samples.petclinic.system.BusinessException("clinic.stateInvalid");
		}
		this.status = next.name();
	}

	private String reason;

	public String getReason() {
		return reason;
	}

	public void setReason(String value) {
		this.reason = value;
	}

	private java.time.LocalDateTime checkedInAt;

	public java.time.LocalDateTime getCheckedInAt() {
		return checkedInAt;
	}

	public void setCheckedInAt(java.time.LocalDateTime value) {
		this.checkedInAt = value;
	}

	private java.time.LocalDateTime startedAt;

	public java.time.LocalDateTime getStartedAt() {
		return startedAt;
	}

	public void setStartedAt(java.time.LocalDateTime value) {
		this.startedAt = value;
	}

	private java.time.LocalDateTime completedAt;

	public java.time.LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(java.time.LocalDateTime value) {
		this.completedAt = value;
	}

	public Long getVersion() {
		return version;
	}

}
