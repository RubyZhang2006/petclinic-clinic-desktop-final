package org.springframework.samples.petclinic.portal;

import org.springframework.stereotype.Component;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;

@Component
@Order(-90)
public class PortalSchema implements ApplicationRunner {

	private final JdbcTemplate jdbc;

	public PortalSchema(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public void run(ApplicationArguments args) {
		jdbc.execute(
				"create table if not exists pet_details(pet_id integer primary key references pets(id),sex varchar(10) not null default 'UNKNOWN',health_status varchar(1000) not null default '',retired boolean not null default false)");
		jdbc.execute(
				"create table if not exists pet_avatars(pet_id integer primary key references pets(id),content blob not null)");
	}

}
