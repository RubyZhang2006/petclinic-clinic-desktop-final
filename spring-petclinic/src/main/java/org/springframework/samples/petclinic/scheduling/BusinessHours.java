package org.springframework.samples.petclinic.scheduling;

import java.time.*;
import org.springframework.samples.petclinic.system.BusinessException;

/** Shared policy for booking, default shifts and calendar cells. */
public final class BusinessHours {

	private BusinessHours() {
	}

	public static boolean displayed(LocalDateTime start, LocalDateTime end) {
		return start != null && end != null && start.toLocalDate().equals(end.toLocalDate())
				&& !start.toLocalTime().isBefore(LocalTime.of(8, 0)) && !end.toLocalTime().isAfter(LocalTime.of(17, 0))
				&& start.isBefore(end);
	}

	public static boolean bookable(LocalDateTime start, LocalDateTime end) {
		return displayed(start, end) && start.getMinute() % 30 == 0 && end.getMinute() % 30 == 0
				&& start.getSecond() == 0 && end.getSecond() == 0 && start.getNano() == 0 && end.getNano() == 0
				&& (!start.toLocalTime().isBefore(LocalTime.of(13, 30)) || !end.toLocalTime().isAfter(LocalTime.NOON));
	}

	public static void require(LocalDateTime start, LocalDateTime end) {
		if (!bookable(start, end))
			throw new BusinessException("hours.invalid");
	}

}
