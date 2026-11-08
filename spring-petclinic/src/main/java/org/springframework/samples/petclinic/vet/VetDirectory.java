package org.springframework.samples.petclinic.vet;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
public class VetDirectory {

	private final JdbcTemplate jdbc;

	public VetDirectory(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public record VetOption(Integer id, String name) {
	}

	public List<VetOption> list() {
		return jdbc.query("select id,first_name,last_name from vets order by id",
				(r, n) -> new VetOption(r.getInt(1), r.getString(2) + " " + r.getString(3)));
	}

	public void require(Integer id) {
		if (id == null || jdbc.queryForObject("select count(*) from vets where id=?", Integer.class, id) != 1)
			throw new BusinessException("clinic.validation.21");
	}

}
