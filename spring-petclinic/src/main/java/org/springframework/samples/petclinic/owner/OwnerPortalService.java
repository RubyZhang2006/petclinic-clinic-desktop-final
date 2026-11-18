package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.AccessPolicy;
import org.springframework.samples.petclinic.system.BusinessException;
import java.time.LocalDate;

@Service
public class OwnerPortalService {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	public OwnerPortalService(JdbcTemplate jdbc, AccessPolicy access) {
		this.jdbc = jdbc;
		this.access = access;
	}

	public java.util.Map<String, Object> profile() {
		access.roles("OWNER");
		return jdbc.queryForMap("select id,first_name,last_name,address,city,telephone from owners where id=?",
				access.ownerScope());
	}

	public java.util.List<java.util.Map<String, Object>> pets() {
		access.roles("OWNER");
		return jdbc.queryForList(
				"select p.id,p.name,p.birth_date,p.type_id,t.name as type_name,coalesce(d.sex,'UNKNOWN') as sex,coalesce(d.health_status,'') as health_status from pets p join types t on t.id=p.type_id left join pet_details d on d.pet_id=p.id where p.owner_id=? and coalesce(d.retired,false)=false order by p.name",
				access.ownerScope());
	}

	public java.util.Map<String, Object> pet(Integer id) {
		access.ownPet(id);
		return jdbc.queryForMap("select id,name,birth_date,type_id from pets where id=? and owner_id=?", id,
				access.ownerScope());
	}

	public java.util.List<java.util.Map<String, Object>> types() {
		access.roles("OWNER");
		return jdbc.queryForList("select id,name from types order by name");
	}

	@Transactional
	public void editProfile(String first, String last, String telephone, String address, String city) {
		access.roles("OWNER");
		if (first == null || first.isBlank() || first.length() > 30 || last == null || last.isBlank()
				|| last.length() > 30 || telephone == null || !telephone.matches("[0-9]{11}") || address == null
				|| address.isBlank() || address.length() > 255 || city == null || city.isBlank() || city.length() > 80)
			throw new BusinessException("portal.profileInput");
		jdbc.update("update owners set first_name=?,last_name=?,telephone=?,address=?,city=? where id=?", first.strip(),
				last.strip(), telephone, address.strip(), city.strip(), access.ownerScope());
	}

}
