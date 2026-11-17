package org.springframework.samples.petclinic.reception;

import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.samples.petclinic.system.BusinessException;
import org.springframework.dao.*;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@ControllerAdvice(assignableTypes = { org.springframework.samples.petclinic.scheduling.ScheduleController.class,
		org.springframework.samples.petclinic.appointment.AppointmentController.class,
		org.springframework.samples.petclinic.medicalrecord.MedicalRecordController.class,
		org.springframework.samples.petclinic.account.AccountController.class,
		org.springframework.samples.petclinic.owner.OwnerPortalController.class,
		org.springframework.samples.petclinic.owner.AdminOwnerDirectoryController.class,
		org.springframework.samples.petclinic.owner.PetAvatarController.class,
		org.springframework.samples.petclinic.portal.PortalController.class,
		org.springframework.samples.petclinic.reception.VetReceptionController.class })
public class ClinicErrors {

	private final org.springframework.context.MessageSource messages;

	public ClinicErrors(org.springframework.context.MessageSource messages) {
		this.messages = messages;
	}

	private String localize(String key) {
		return messages.getMessage(key, null, key, org.springframework.context.i18n.LocaleContextHolder.getLocale());
	}

	@ExceptionHandler({ BusinessException.class, DataIntegrityViolationException.class,
			CannotAcquireLockException.class, ObjectOptimisticLockingFailureException.class })
	@ResponseStatus(HttpStatus.CONFLICT)
	public String conflict(Exception ex, Model model, jakarta.servlet.http.HttpServletRequest request) {
		model.addAttribute("error",
				ex instanceof BusinessException
						? messages.getMessage(ex.getMessage(), ((BusinessException) ex).getArguments(), ex.getMessage(),
								org.springframework.context.i18n.LocaleContextHolder.getLocale())
						: localize(request.getRequestURI().startsWith("/admin/accounts") ? "auth.accountConflict"
								: "clinic.conflict"));
		return "clinic/error";
	}

	@ExceptionHandler({ EmptyResultDataAccessException.class, java.util.NoSuchElementException.class })
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public String missing(Exception ex, Model model) {
		model.addAttribute("error", localize("clinic.missing"));
		return "clinic/error";
	}

}
