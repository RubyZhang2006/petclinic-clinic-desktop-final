package org.springframework.samples.petclinic.system;

import org.springframework.context.annotation.*;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.SQLExceptionSubclassTranslator;
import org.springframework.dao.*;

@Configuration(proxyBeanMethods = false)
@Profile("sqlite")
public class SqliteJdbcConfiguration {

	@Bean
	static BeanPostProcessor sqliteExceptionTranslator() {
		return new BeanPostProcessor() {
			@Override
			public Object postProcessAfterInitialization(Object bean, String name) {
				if (bean instanceof JdbcTemplate template) {
					var fallback = new SQLExceptionSubclassTranslator();
					template.setExceptionTranslator((task, sql, error) -> {
						int code = error.getErrorCode() & 255;
						if (code == 19)
							return new DataIntegrityViolationException("SQLite data constraint conflict", error);
						if (code == 5 || code == 6)
							return new CannotAcquireLockException("SQLite is busy; retry after the current operation",
									error);
						return fallback.translate(task, sql, error);
					});
				}
				return bean;
			}
		};
	}

}
