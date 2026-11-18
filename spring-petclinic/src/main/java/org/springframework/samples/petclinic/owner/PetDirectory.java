package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;
import org.springframework.samples.petclinic.system.BusinessException;

@Service
public class PetDirectory {

	private final org.springframework.samples.petclinic.security.AccessPolicy access;

	private final JdbcTemplate jdbc;

	public PetDirectory(org.springframework.samples.petclinic.security.AccessPolicy access, JdbcTemplate jdbc) {
		this.access = access;
		this.jdbc = jdbc;
	}

	public record PetOption(Integer id, Integer ownerId, String name, String ownerName) {
	}

	public List<PetOption> list() {
		access.roles("ADMIN", "OWNER", "VET");
		Integer owner = access.ownerScope(), vet = access.vetScope();
		String sql = "select p.id,p.owner_id,p.name,o.first_name,o.last_name from pets p join owners o on o.id=p.owner_id where not exists(select 1 from pet_details d where d.pet_id=p.id and d.retired=true)";
		java.util.List<Object> args = new java.util.ArrayList<>();
		if (owner != null) {
			sql += " and p.owner_id=?";
			args.add(owner);
		}
		if (vet != null) {
			sql += " and exists(select 1 from appointments a join schedule_slots s on s.id=a.slot_id where a.pet_id=p.id and s.vet_id=?)";
			args.add(vet);
		}
		return jdbc.query(sql + " order by o.last_name,p.name", (r, n) -> new PetOption(r.getInt(1), r.getInt(2),
				r.getString(3), r.getString(4) + " " + r.getString(5)), args.toArray());
	}

	public void requireOwnedPet(Integer ownerId, Integer petId) {
		if (ownerId == null || petId == null || jdbc.queryForObject(
				"select count(*) from pets p where id=? and owner_id=? and not exists(select 1 from pet_details d where d.pet_id=p.id and d.retired=true)",
				Integer.class, petId, ownerId) != 1)
			throw new BusinessException("clinic.validation.12");
	}

}
