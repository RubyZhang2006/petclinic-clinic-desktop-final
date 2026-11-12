package org.springframework.samples.petclinic.system;

import java.time.*;
import org.springframework.context.annotation.*;

@Configuration(proxyBeanMethods = false)
public class ClinicTime {

	@Bean
	public Clock clinicClock() {
		return Clock.system(ZoneId.of("Asia/Shanghai"));
	}

}
