package org.springframework.samples.petclinic.security;

import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ControllerAdvice
public class SecurityErrors {

	private final org.springframework.beans.factory.ObjectProvider<org.springframework.samples.petclinic.account.AccountService> accounts;

	public SecurityErrors(
			org.springframework.beans.factory.ObjectProvider<org.springframework.samples.petclinic.account.AccountService> accounts) {
		this.accounts = accounts;
	}

	@ExceptionHandler(ResponseStatusException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public String missing(ResponseStatusException exception, Model model) {
		if (exception.getStatusCode().value() != 404)
			throw exception;
		var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
		var service = accounts.getIfAvailable();
		if (service != null && auth != null && auth.getPrincipal() instanceof ClinicUser user)
			service.audit(user.id(), null, "RESOURCE_NOT_ACCESSIBLE", "DENIED");
		model.addAttribute("status", 404);
		model.addAttribute("message", "");
		return "error";
	}

}
