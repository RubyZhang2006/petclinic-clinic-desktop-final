package org.springframework.samples.petclinic.owner;

import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.AccessPolicy;

@Controller
public class AdminOwnerDirectoryController {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	public AdminOwnerDirectoryController(JdbcTemplate jdbc, AccessPolicy access) {
		this.jdbc = jdbc;
		this.access = access;
	}

	@GetMapping("/admin/owners")
	public String list(@RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "0") int page,
			Model m) {
		access.roles("ADMIN");
		if (keyword.length() > 100)
			throw new org.springframework.samples.petclinic.system.BusinessException("portal.searchTooLong");
		String sql = "select o.*,(select count(*) from pets p where p.owner_id=o.id and not exists(select 1 from pet_details d where d.pet_id=p.id and d.retired=true)) as pet_count from owners o where 1=1";
		List<Object> args = new ArrayList<>();
		for (String token : keyword.strip().toLowerCase(Locale.ROOT).split("\\s+")) {
			if (token.isEmpty())
				continue;
			sql += " and (lower(o.first_name) like ? or lower(o.last_name) like ? or o.telephone like ? or lower(concat(o.first_name,o.last_name)) like ? or lower(concat(o.last_name,o.first_name)) like ?)";
			args.add("%" + token + "%");
			args.add("%" + token + "%");
			args.add("%" + token + "%");
			args.add("%" + token + "%");
			args.add("%" + token + "%");
		}
		args.add(Math.max(0, page) * 30);
		var owners = jdbc.queryForList(sql + " order by o.id limit 30 offset ?", args.toArray());
		Map<Integer, List<Map<String, Object>>> pets = new HashMap<>();
		if (!owners.isEmpty()) {
			List<Object> ids = new ArrayList<>();
			for (var o : owners)
				ids.add(o.get("id"));
			String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
			var rows = jdbc.queryForList(
					"select p.*,t.name as type_name,coalesce(d.sex,'UNKNOWN') as sex,coalesce(d.health_status,'') as health_status,coalesce(d.retired,false) as retired from pets p join types t on t.id=p.type_id left join pet_details d on d.pet_id=p.id where p.owner_id in ("
							+ placeholders + ") order by p.name",
					ids.toArray());
			for (var p : rows)
				pets.computeIfAbsent(((Number) p.get("owner_id")).intValue(), k -> new ArrayList<>()).add(p);
		}
		m.addAttribute("owners", owners);
		m.addAttribute("petsByOwner", pets);
		m.addAttribute("keyword", keyword);
		m.addAttribute("page", Math.max(0, page));
		return "account/owner-directory";
	}

}
