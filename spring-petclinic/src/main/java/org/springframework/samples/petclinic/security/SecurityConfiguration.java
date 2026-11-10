package org.springframework.samples.petclinic.security;

import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.samples.petclinic.account.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

	@Bean
	public PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	@org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication(
			type = org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type.SERVLET)
	public SecurityFilterChain clinicSecurity(HttpSecurity http, AccountStore accounts, AccountService service)
			throws Exception {
		http.authorizeHttpRequests(a -> a.dispatcherTypeMatchers(DispatcherType.ERROR)
			.permitAll()
			.requestMatchers("/login", "/register", "/resources/**", "/webjars/**", "/favicon.ico")
			.permitAll()
			.requestMatchers("/actuator/**", "/oups")
			.denyAll()
			.requestMatchers("/admin/**", "/owners/**")
			.hasRole("ADMIN")
			.requestMatchers("/owner/**")
			.hasRole("OWNER")
			.requestMatchers("/vet/**")
			.hasRole("VET")
			.requestMatchers("/appointments/new")
			.hasRole("OWNER")
			.requestMatchers(org.springframework.http.HttpMethod.POST, "/appointments")
			.hasRole("OWNER")
			.requestMatchers("/schedules/**")
			.hasRole("ADMIN")
			.requestMatchers("/", "/appointments/**", "/reception", "/consultations/**", "/pets/*/records",
					"/pets/*/avatar", "/vets", "/vets.html", "/account/password", "/logout", "/error")
			.authenticated()
			.anyRequest()
			.denyAll());
		http.formLogin(f -> f.loginPage("/login").successHandler((req, res, auth) -> {
			ClinicUser u = (ClinicUser) auth.getPrincipal();
			service.audit(u.id(), u.id(), "LOGIN", "SUCCESS");
			res.sendRedirect(u.mustChange() ? "/account/password" : "/");
		}).failureHandler((req, res, ex) -> {
			service.audit(null, null, "LOGIN", "FAILURE");
			res.sendRedirect("/login?error");
		}));
		http.logout(l -> l.logoutSuccessUrl("/login?logout"));
		http.exceptionHandling(e -> e.accessDeniedHandler((req, res, ex) -> {
			var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
			Integer actor = auth != null && auth.getPrincipal() instanceof ClinicUser user ? user.id() : null;
			service.audit(actor, null, "ACCESS_DENIED", "DENIED");
			res.sendError(403);
		}));
		http.addFilterAfter(new org.springframework.web.filter.OncePerRequestFilter() {
			protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
					throws java.io.IOException, ServletException {
				var auth = org.springframework.security.core.context.SecurityContextHolder.getContext()
					.getAuthentication();
				if (auth != null && auth.getPrincipal() instanceof ClinicUser user) {
					ClinicUser fresh;
					try {
						fresh = accounts.loadUserByUsername(user.username());
					}
					catch (Exception ex) {
						fresh = null;
					}
					if (fresh == null || !fresh.enabled() || fresh.authVersion() != user.authVersion()
							|| !fresh.role().equals(user.role())
							|| !java.util.Objects.equals(fresh.ownerId(), user.ownerId())
							|| !java.util.Objects.equals(fresh.vetId(), user.vetId())) {
						req.getSession().invalidate();
						org.springframework.security.core.context.SecurityContextHolder.clearContext();
						res.sendRedirect("/login?expired");
						return;
					}
					if (fresh.mustChange()
							&& !java.util.List.of("/account/password", "/logout", "/login")
								.contains(req.getRequestURI())
							&& !req.getRequestURI().startsWith("/resources/")
							&& !req.getRequestURI().startsWith("/webjars/")) {
						res.sendRedirect("/account/password");
						return;
					}
				}
				chain.doFilter(req, res);
			}
		}, UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

}
