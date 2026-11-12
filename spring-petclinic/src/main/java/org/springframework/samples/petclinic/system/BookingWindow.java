package org.springframework.samples.petclinic.system;

import java.time.*;
import org.springframework.stereotype.Component;

@Component
public class BookingWindow {

	private final Clock clock;

	public BookingWindow(Clock clock) {
		this.clock = clock;
	}

	public LocalDate today() {
		return LocalDate.now(clock);
	}

	public LocalDate lastDay() {
		return today().plusDays(7);
	}

	public void require(LocalDate date) {
		if (date == null || date.isBefore(today()) || date.isAfter(lastDay()))
			throw new BusinessException("portal.bookingWindow");
	}

}
