package org.springframework.samples.petclinic.appointment;

public enum AppointmentStatus {

	BOOKED, CHECKED_IN, IN_PROGRESS, COMPLETED, CANCELLED, NO_SHOW;

	public static String label(String status) {
		return switch (valueOf(status)) {
			case BOOKED -> "待到诊";
			case CHECKED_IN -> "已到诊";
			case IN_PROGRESS -> "接诊中";
			case COMPLETED -> "已完成";
			case CANCELLED -> "已取消";
			case NO_SHOW -> "未到诊";
		};
	}

}
