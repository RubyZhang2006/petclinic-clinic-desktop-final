package org.springframework.samples.petclinic.scheduling;

import jakarta.persistence.*;
import org.springframework.samples.petclinic.model.BaseEntity;

@Entity
@Table(name = "schedule_slots")
public class ScheduleSlot extends BaseEntity {

	@Version
	private Long version;

	private Integer vetId;

	public Integer getVetId() {
		return vetId;
	}

	public void setVetId(Integer value) {
		this.vetId = value;
	}

	private java.time.LocalDateTime startsAt;

	public java.time.LocalDateTime getStartsAt() {
		return startsAt;
	}

	public void setStartsAt(java.time.LocalDateTime value) {
		this.startsAt = value;
	}

	private java.time.LocalDateTime endsAt;

	public java.time.LocalDateTime getEndsAt() {
		return endsAt;
	}

	public void setEndsAt(java.time.LocalDateTime value) {
		this.endsAt = value;
	}

	private boolean open;

	public boolean getOpen() {
		return open;
	}

	public void setOpen(boolean value) {
		this.open = value;
	}

	public Long getVersion() {
		return version;
	}

}
