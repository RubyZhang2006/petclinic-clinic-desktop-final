package org.springframework.samples.petclinic.system;

public class BusinessException extends RuntimeException {

	private final Object[] arguments;

	public Object[] getArguments() {
		return arguments.clone();
	}

	public BusinessException(String message, Object... arguments) {
		super(message);
		this.arguments = arguments.clone();
	}

}
