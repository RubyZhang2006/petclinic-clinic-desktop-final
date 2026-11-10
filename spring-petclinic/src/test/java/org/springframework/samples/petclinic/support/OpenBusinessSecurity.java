package org.springframework.samples.petclinic.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

@TestConfiguration(proxyBeanMethods = false)
public class OpenBusinessSecurity {

	@Bean
	@Order(-100)
	SecurityFilterChain businessOnly(HttpSecurity http) throws Exception {
		return http.securityMatcher("/**")
			.csrf(c -> c.disable())
			.authorizeHttpRequests(a -> a.anyRequest().permitAll())
			.build();
	}

}
