package org.springframework.samples.petclinic.owner;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.samples.petclinic.security.AccessPolicy;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
public class PetLifecycleService {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	private final Clock clock;

	public PetLifecycleService(JdbcTemplate jdbc, AccessPolicy access, Clock clock) {
		this.jdbc = jdbc;
		this.access = access;
		this.clock = clock;
	}

	private void validate(String name, LocalDate date, String health) {
		if (name == null || name.isBlank() || name.strip().length() > 30 || date == null
				|| date.isAfter(LocalDate.now(clock)) || health == null || health.length() > 1000)
			throw new BusinessException("petx.invalid");
	}

	public Map<String, Object> active(Integer id) {
		access.ownPet(id);
		var p = jdbc.queryForMap(
				"select p.*,coalesce(d.sex,'UNKNOWN') as sex,coalesce(d.health_status,'') as health_status from pets p left join pet_details d on d.pet_id=p.id where p.id=? and coalesce(d.retired,false)=false",
				id);
		return p;
	}

	private void unique(String name, Integer except) {
		if (jdbc.queryForObject("select count(*) from pets where owner_id=? and lower(name)=lower(?) and id<>?",
				Integer.class, access.ownerScope(), name.strip(), except) > 0)
			throw new BusinessException("petx.duplicate");
	}

	@Transactional
	public Integer create(String name, LocalDate date, Integer type, String sex, String health) {
		access.roles("OWNER");
		validate(name, date, health);
		if (type == null || jdbc.queryForObject("select count(*) from types where id=?", Integer.class, type) != 1
				|| sex == null || !List.of("MALE", "FEMALE", "UNKNOWN").contains(sex))
			throw new BusinessException("petx.invalid");
		unique(name, -1);
		var key = new GeneratedKeyHolder();
		jdbc.update(c -> {
			var p = c.prepareStatement("insert into pets(name,birth_date,type_id,owner_id)values(?,?,?,?)",
					java.sql.Statement.RETURN_GENERATED_KEYS);
			p.setString(1, name.strip());
			p.setDate(2, java.sql.Date.valueOf(date));
			p.setInt(3, type);
			p.setInt(4, access.ownerScope());
			return p;
		}, key);
		Integer id = key.getKey().intValue();
		jdbc.update("insert into pet_details(pet_id,sex,health_status,retired)values(?,?,?,false)", id, sex,
				health.strip());
		return id;
	}

	@Transactional
	public void update(Integer id, String name, LocalDate date, String health, Integer submittedType,
			String submittedSex) {
		var p = active(id);
		validate(name, date, health);
		if ((submittedType != null && submittedType.intValue() != ((Number) p.get("type_id")).intValue())
				|| (submittedSex != null && !submittedSex.equals(p.get("sex"))))
			throw new BusinessException("petx.immutable");
		unique(name, id);
		jdbc.update("update pets set name=?,birth_date=? where id=?", name.strip(), java.sql.Date.valueOf(date), id);
		if (jdbc.update("update pet_details set health_status=? where pet_id=?", health.strip(), id) == 0)
			jdbc.update("insert into pet_details(pet_id,health_status)values(?,?)", id, health.strip());
	}

	@Transactional
	public void retire(Integer id) {
		active(id);
		if (jdbc.queryForObject(
				"select count(*) from appointments where pet_id=? and status in ('BOOKED','CHECKED_IN','IN_PROGRESS')",
				Integer.class, id) > 0)
			throw new BusinessException("petx.pending");
		if (jdbc.update("update pet_details set retired=true where pet_id=?", id) == 0)
			jdbc.update("insert into pet_details(pet_id,retired)values(?,true)", id);
	}

}
