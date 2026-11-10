package org.springframework.samples.petclinic.security;

import java.time.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.samples.petclinic.account.AccountStore;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import org.springframework.samples.petclinic.scheduling.ScheduleService;
import org.springframework.samples.petclinic.appointment.AppointmentService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@SpringBootTest(properties = "clinic.demo.enabled=false")
@AutoConfigureMockMvc
class SecurityTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwords;

	@Autowired
	AccountStore accounts;

	@Autowired
	AppointmentService appointments;

	@Autowired
	ScheduleService schedules;

	@BeforeEach
	void seed() {
		jdbc.update("delete from pet_details");
		for (String table : java.util.List.of("vet_consultations", "medical_records", "appointment_events",
				"slot_reservations", "appointments", "schedule_slots", "security_audit"))
			jdbc.update("delete from " + table);
		jdbc.update("delete from users where username<>'admin'");
		add("owner-a", "OWNER", 1, null);
		add("owner-b", "OWNER", 2, null);
		add("vet-a", "VET", null, 1);
		add("vet-b", "VET", null, 2);
	}

	@AfterEach
	void clear() {
		SecurityContextHolder.clearContext();
	}

	private void add(String name, String role, Integer owner, Integer vet) {
		jdbc.update(
				"insert into users(username,password_hash,role,owner_id,vet_id,enabled,must_change_password,auth_version)values(?,?,?,?,?,true,false,0)",
				name, passwords.encode("TestPassword!123"), role, owner, vet);
	}

	private ClinicUser admin() {
		jdbc.update("update users set must_change_password=false where username='admin'");
		return accounts.loadUserByUsername("admin");
	}

	private void as(String name) {
		ClinicUser u = name.equals("admin") ? admin() : accounts.loadUserByUsername(name);
		SecurityContextHolder.getContext()
			.setAuthentication(
					UsernamePasswordAuthenticationToken.authenticated(u, u.getPassword(), u.getAuthorities()));
	}

	private int appointment() {
		as("admin");
		schedules.create(1, LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1), LocalTime.of(9, 0),
				LocalTime.of(10, 0));
		int slot = jdbc.queryForObject("select min(id) from schedule_slots", Integer.class);
		as("owner-a");
		int id = appointments.book(1, 1, slot, "test");
		SecurityContextHolder.clearContext();
		return id;
	}

	@Test
	void loginCsrfAndFirstPassword() throws Exception {
		mvc.perform(get("/appointments")).andExpect(status().is3xxRedirection());
		mvc.perform(post("/login").param("username", "owner-a").param("password", "TestPassword!123"))
			.andExpect(status().isForbidden());
		mvc.perform(post("/login").with(csrf()).param("username", "owner-a").param("password", "TestPassword!123"))
			.andExpect(status().is3xxRedirection())
			.andExpect(authenticated());
		jdbc.update("update users set must_change_password=true where username='owner-a'");
		mvc.perform(get("/owner/home").with(user(accounts.loadUserByUsername("owner-a"))))
			.andExpect(redirectedUrl("/account/password"));
	}

	@Test
	void ownerCannotReadOrWriteOthersOrAdminFunctions() throws Exception {
		ClinicUser owner = accounts.loadUserByUsername("owner-a");
		mvc.perform(get("/owner/home").with(user(owner)))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Leo")))
			.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Basil"))));
		mvc.perform(get("/owner/pets/2/edit").with(user(owner))).andExpect(status().isNotFound());
		mvc.perform(post("/owner/pets/2/edit").with(user(owner))
			.with(csrf())
			.param("name", "hacked")
			.param("birthDate", "2020-01-01")
			.param("typeId", "1")).andExpect(status().isNotFound());
		mvc.perform(get("/owners/find").with(user(owner))).andExpect(status().isForbidden());
		mvc.perform(get("/admin/reception").with(user(owner))).andExpect(status().isForbidden());
		mvc.perform(post("/schedules").with(user(owner)).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(post("/owner/pets/1/edit").with(user(owner))
			.with(csrf())
			.param("name", "Leo updated")
			.param("birthDate", "2020-01-01")
			.param("typeId", "1")
			.param("ownerId", "2")).andExpect(status().is3xxRedirection());
		assertThat(jdbc.queryForObject("select owner_id from pets where id=1", Integer.class)).isEqualTo(1);
		jdbc.update("update pets set name='Leo' where id=1");
	}

	@Test
	void appointmentOwnershipAndRoleActions() throws Exception {
		int id = appointment();
		int slot = jdbc.queryForObject("select slot_id from appointments where id=?", Integer.class, id);
		mvc.perform(post("/appointments").with(user(accounts.loadUserByUsername("owner-a")))
			.with(csrf())
			.param("petId", "1")
			.param("slotId", String.valueOf(slot))).andExpect(status().isConflict());
		assertThat(jdbc.queryForObject("select count(*) from appointments", Integer.class)).isEqualTo(1);
		mvc.perform(get("/appointments/" + id).with(user(accounts.loadUserByUsername("owner-b"))))
			.andExpect(status().isNotFound());
		mvc.perform(get("/appointments/" + id).with(user(accounts.loadUserByUsername("vet-b"))))
			.andExpect(status().isNotFound());
		mvc.perform(post("/appointments/" + id + "/cancel").with(user(admin()))
			.with(csrf())
			.param("reason", "admin cancel")).andExpect(status().isForbidden());
		mvc.perform(post("/appointments/" + id + "/check-in").with(user(accounts.loadUserByUsername("owner-a")))
			.with(csrf())).andExpect(status().isForbidden());
		mvc.perform(get("/admin/reception").with(user(admin()))).andExpect(status().isOk());
		mvc.perform(get("/admin/accounts").with(user(admin()))).andExpect(status().isOk());
		mvc.perform(get("/appointments/" + id).with(user(admin())))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers
				.not(org.hamcrest.Matchers.containsString("action=\"/appointments/" + id + "/cancel\""))));
	}

	@Test
	void vetDraftAndFinalRecordIsolation() throws Exception {
		int id = appointment();
		int slot = jdbc.queryForObject("select slot_id from appointments where id=?", Integer.class, id);
		LocalDate day = LocalDate.now(ZoneId.of("Asia/Shanghai"));
		jdbc.update("update schedule_slots set starts_at=?,ends_at=? where id=?",
				java.sql.Timestamp.valueOf(day.atTime(9, 0)), java.sql.Timestamp.valueOf(day.atTime(9, 30)), slot);
		ClinicUser vet = accounts.loadUserByUsername("vet-a");
		mvc.perform(post("/appointments/" + id + "/check-in").with(user(vet)).with(csrf()))
			.andExpect(status().is3xxRedirection());
		mvc.perform(post("/appointments/" + id + "/start").with(user(vet)).with(csrf()))
			.andExpect(status().is3xxRedirection());
		mvc.perform(get("/consultations/" + id).with(user(accounts.loadUserByUsername("owner-a"))))
			.andExpect(status().isForbidden());
		mvc.perform(get("/consultations/" + id).with(user(admin()))).andExpect(status().isForbidden());
		mvc.perform(get("/consultations/" + id).with(user(vet))).andExpect(status().isOk());
		mvc.perform(get("/reception").with(user(vet)))
			.andExpect(status().isOk())
			.andExpect(view().name("clinic/reception"))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("/consultations/" + id)));
		mvc.perform(get("/reception").with(user(accounts.loadUserByUsername("vet-b"))))
			.andExpect(status().isOk())
			.andExpect(content()
				.string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/consultations/" + id))));

		long version = jdbc.queryForObject("select version from medical_records where appointment_id=?", Long.class,
				id);
		mvc.perform(post("/consultations/" + id).with(user(vet))
			.with(csrf())
			.param("symptoms", "s")
			.param("diagnosis", "d")
			.param("treatment", "t")
			.param("version", String.valueOf(version))
			.param("finish", "true")).andExpect(status().is3xxRedirection());
		mvc.perform(get("/consultations/" + id).with(user(accounts.loadUserByUsername("owner-a"))))
			.andExpect(status().isOk());
		mvc.perform(get("/vet/history").with(user(vet)).param("from", day.toString()).param("to", day.toString()))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(1)));
		mvc.perform(get("/vet/history").with(user(accounts.loadUserByUsername("vet-b"))))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
		mvc.perform(get("/owner/records").with(user(accounts.loadUserByUsername("owner-a"))))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(1)));
		mvc.perform(get("/owner/records").with(user(accounts.loadUserByUsername("owner-b"))))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
	}

	@Test
	void revocationAndAccountBinding() throws Exception {
		ClinicUser owner = accounts.loadUserByUsername("owner-a");
		jdbc.update("update users set auth_version=auth_version+1 where username='owner-a'");
		mvc.perform(get("/owner/home").with(user(owner))).andExpect(redirectedUrl("/login?expired"));
		mvc.perform(post("/admin/accounts").with(user(admin()))
			.with(csrf())
			.param("username", "another-owner")
			.param("password", "AnotherPassword123")
			.param("role", "OWNER")
			.param("binding", "1")).andExpect(status().isConflict());
		ClinicUser a = admin();
		mvc.perform(post("/admin/accounts/" + a.id() + "/enabled").with(user(a)).with(csrf()).param("enabled", "false"))
			.andExpect(status().isConflict());
		assertThat(jdbc.queryForObject("select password_hash from users where username='owner-a'", String.class))
			.doesNotContain("TestPassword!123");
	}

	@Test
	void adminCreatesBoundAccountAndFirstPasswordChangesInvalidateOldIdentity() throws Exception {
		ClinicUser a = admin();
		mvc.perform(post("/admin/accounts").with(user(a))
			.with(csrf())
			.param("username", "NewOwner")
			.param("password", "InitialPassword123")
			.param("role", "OWNER")
			.param("binding", "3")).andExpect(status().is3xxRedirection());
		ClinicUser created = accounts.loadUserByUsername("newowner");
		assertThat(created.ownerId()).isEqualTo(3);
		assertThat(created.mustChange()).isTrue();
		mvc.perform(post("/account/password").with(user(created))
			.with(csrf())
			.param("oldPassword", "InitialPassword123")
			.param("newPassword", "ChangedPassword123")).andExpect(redirectedUrl("/login?changed"));
		ClinicUser changed = accounts.loadUserByUsername("newowner");
		assertThat(changed.mustChange()).isFalse();
		assertThat(passwords.matches("ChangedPassword123", changed.password())).isTrue();
		mvc.perform(get("/owner/home").with(user(created))).andExpect(redirectedUrl("/login?expired"));
		mvc.perform(get("/owner/home").with(user(changed))).andExpect(status().isOk());
		mvc.perform(post("/admin/accounts/" + changed.id() + "/enabled").with(user(a))
			.with(csrf())
			.param("enabled", "false")).andExpect(status().is3xxRedirection());
		mvc.perform(get("/owner/home").with(user(changed))).andExpect(redirectedUrl("/login?expired"));
	}

	@Test
	void listScopesAndAdminFiltersAreAppliedInDatabase() throws Exception {
		int id = appointment();
		String date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1).toString();
		mvc.perform(get("/appointments").with(user(accounts.loadUserByUsername("owner-b"))).param("date", date))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
		mvc.perform(get("/vet/appointments").with(user(accounts.loadUserByUsername("vet-b")))
			.param("date", date)
			.param("vetId", "1"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
		mvc.perform(get("/admin/appointments").with(user(admin()))
			.param("date", date)
			.param("ownerFilter", "1")
			.param("keyword", "Leo"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(1)));
		mvc.perform(get("/vet/schedules").with(user(accounts.loadUserByUsername("vet-a"))).param("date", date))
			.andExpect(status().isOk());
		mvc.perform(get("/pets/2/records").with(user(accounts.loadUserByUsername("vet-a"))))
			.andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("select count(*) from security_audit where action='RESOURCE_NOT_ACCESSIBLE'",
				Integer.class))
			.isPositive();
	}

	@Test
	void ownProfilePhoneAndAvatarAreValidatedAndIsolated() throws Exception {
		ClinicUser owner = accounts.loadUserByUsername("owner-a");
		String otherPhone = jdbc.queryForObject("select telephone from owners where id=2", String.class);
		mvc.perform(post("/owner/profile").with(user(owner))
			.with(csrf())
			.param("firstName", "George")
			.param("lastName", "Franklin")
			.param("telephone", "13800138000")
			.param("address", "Test address")
			.param("city", "Test city")
			.param("ownerId", "2")).andExpect(redirectedUrl("/owner/home"));
		assertThat(jdbc.queryForObject("select telephone from owners where id=1", String.class))
			.isEqualTo("13800138000");
		assertThat(jdbc.queryForObject("select telephone from owners where id=2", String.class)).isEqualTo(otherPhone);
		mvc.perform(post("/owner/profile").with(user(owner))
			.with(csrf())
			.param("firstName", "George")
			.param("lastName", "Franklin")
			.param("telephone", "1380013800")
			.param("address", "Address")
			.param("city", "City")).andExpect(status().isConflict());
		jdbc.update("delete from pet_avatars where pet_id=1");
		mvc.perform(get("/pets/1/avatar").with(user(owner)))
			.andExpect(status().isOk())
			.andExpect(content().contentType("image/svg+xml"));
		var bytes = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB),
				"png", bytes);
		var file = new org.springframework.mock.web.MockMultipartFile("avatar", "pet.png", "image/png",
				bytes.toByteArray());
		mvc.perform(multipart("/owner/pets/1/avatar").file(file).with(user(owner)).with(csrf()))
			.andExpect(redirectedUrl("/owner/home"));
		mvc.perform(get("/pets/1/avatar").with(user(owner)))
			.andExpect(status().isOk())
			.andExpect(content().contentType("image/png"));
		mvc.perform(multipart("/owner/pets/1/avatar").file(file)
			.with(user(accounts.loadUserByUsername("owner-b")))
			.with(csrf())).andExpect(status().isNotFound());
		mvc.perform(get("/pets/1/avatar").with(user(accounts.loadUserByUsername("owner-b"))))
			.andExpect(status().isNotFound());
		mvc.perform(multipart("/owner/pets/1/avatar")
			.file(new org.springframework.mock.web.MockMultipartFile("avatar", "fake.png", "image/png",
					"not an image".getBytes()))
			.with(user(owner))
			.with(csrf())).andExpect(status().isConflict());
	}

	@Test
	void bookingHorizonAndCalendarAreEnforcedAtServer() throws Exception {
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
		as("admin");
		schedules.create(1, today.plusDays(7), LocalTime.of(9, 0), LocalTime.of(9, 30));
		assertThatThrownBy(() -> schedules.create(1, today.plusDays(8), LocalTime.of(9, 0), LocalTime.of(9, 30)))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		int slot = jdbc.queryForObject("select min(id) from schedule_slots", Integer.class);
		jdbc.update("update schedule_slots set starts_at=?,ends_at=? where id=?",
				java.sql.Timestamp.valueOf(today.plusDays(8).atTime(9, 0)),
				java.sql.Timestamp.valueOf(today.plusDays(8).atTime(9, 30)), slot);
		as("owner-a");
		assertThatThrownBy(() -> appointments.book(1, 1, slot, "outside window"))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		mvc.perform(get("/admin/appointments").with(user(admin())))
			.andExpect(status().isOk())
			.andExpect(model().attribute("days", org.hamcrest.Matchers.hasSize(8)));
		mvc.perform(get("/admin/appointments").with(user(admin())).param("date", today.plusDays(8).toString()))
			.andExpect(status().isConflict());
	}

	@Test
	void noShowRequiresPassedDayAndRolePortalsRemainScoped() throws Exception {
		int id = appointment();
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
		int slot = jdbc.queryForObject("select slot_id from appointments where id=?", Integer.class, id);
		jdbc.update("update schedule_slots set starts_at=?,ends_at=? where id=?",
				java.sql.Timestamp.valueOf(today.atTime(0, 0)), java.sql.Timestamp.valueOf(today.atTime(0, 30)), slot);
		mvc.perform(
				get("/reception").with(user(accounts.loadUserByUsername("vet-a"))).param("keyword", "George Franklin"))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("/appointments/" + id + "/start")));
		mvc.perform(get("/admin/reception").with(user(admin())).param("state", "WAIT"))
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(1)));
		mvc.perform(get("/owner/records").with(user(accounts.loadUserByUsername("owner-a"))))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
		mvc.perform(get("/vet/history").with(user(accounts.loadUserByUsername("vet-a"))))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
		as("vet-a");
		assertThatThrownBy(() -> appointments.noShow(id, "not yet"))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		noShows.expire();
		assertThat(jdbc.queryForObject("select status from appointments where id=?", String.class, id))
			.isEqualTo("BOOKED");
		jdbc.update("update schedule_slots set starts_at=?,ends_at=? where id=?",
				java.sql.Timestamp.valueOf(today.minusDays(1).atTime(9, 0)),
				java.sql.Timestamp.valueOf(today.minusDays(1).atTime(9, 30)), slot);
		noShows.expire();
		assertThat(jdbc.queryForObject("select status from appointments where id=?", String.class, id))
			.isEqualTo("NO_SHOW");
		assertThat(
				jdbc.queryForObject("select count(*) from slot_reservations where appointment_id=?", Integer.class, id))
			.isZero();
		mvc.perform(
				get("/admin/history").with(user(admin())).param("state", "NO_SHOW").param("keyword", "George Franklin"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(1)));
		mvc.perform(get("/admin/reception").with(user(admin())))
			.andExpect(model().attribute("rows", org.hamcrest.Matchers.hasSize(0)));
	}

	@Autowired
	org.springframework.samples.petclinic.appointment.NoShowMaintenance noShows;

	@Test
	void ownerCanCreateEditAndDeregisterOnlyOwnPets() throws Exception {
		var owner = accounts.loadUserByUsername("owner-a");
		mvc.perform(get("/owner/pets/new").with(user(owner))).andExpect(status().isOk());
		mvc.perform(post("/owner/pets/new").with(user(owner))
			.with(csrf())
			.param("name", "Portal new pet")
			.param("birthDate", "2020-01-01")
			.param("typeId", "1")
			.param("sex", "FEMALE")
			.param("healthStatus", "Healthy")
			.param("ownerId", "2")).andExpect(redirectedUrl("/owner/home"));
		int id = jdbc.queryForObject("select id from pets where name='Portal new pet'", Integer.class);
		assertThat(jdbc.queryForObject("select owner_id from pets where id=?", Integer.class, id)).isEqualTo(1);
		mvc.perform(post("/owner/pets/" + id + "/edit").with(user(owner))
			.with(csrf())
			.param("name", "Portal changed pet")
			.param("birthDate", "2021-01-01")
			.param("typeId", "2")
			.param("healthStatus", "Changed")).andExpect(status().isConflict());
		mvc.perform(post("/owner/pets/" + id + "/edit").with(user(owner))
			.with(csrf())
			.param("name", "Portal changed pet")
			.param("birthDate", "2021-01-01")
			.param("sex", "MALE")
			.param("healthStatus", "Changed")).andExpect(status().isConflict());
		mvc.perform(post("/owner/pets/" + id + "/edit").with(user(owner))
			.with(csrf())
			.param("name", "Portal changed pet")
			.param("birthDate", "2021-01-01")
			.param("healthStatus", "Recovering")).andExpect(redirectedUrl("/owner/home"));
		assertThat(jdbc.queryForObject("select sex from pet_details where pet_id=?", String.class, id))
			.isEqualTo("FEMALE");
		assertThat(jdbc.queryForObject("select health_status from pet_details where pet_id=?", String.class, id))
			.isEqualTo("Recovering");
		mvc.perform(
				post("/owner/pets/" + id + "/retire").with(user(accounts.loadUserByUsername("owner-b"))).with(csrf()))
			.andExpect(status().isNotFound());
		mvc.perform(post("/owner/pets/" + id + "/retire").with(user(owner)).with(csrf()))
			.andExpect(redirectedUrl("/owner/home"));
		assertThat(jdbc.queryForObject("select count(*) from pets where id=?", Integer.class, id)).isEqualTo(1);
		mvc.perform(get("/owner/pets/" + id + "/edit").with(user(owner))).andExpect(status().isNotFound());
		jdbc.update("delete from pet_details where pet_id=?", id);
		jdbc.update("delete from pets where id=?", id);
	}

	@Test
	void pendingAppointmentsPreventPetDeregistration() throws Exception {
		int id = appointment();
		var owner = accounts.loadUserByUsername("owner-a");
		mvc.perform(post("/owner/pets/1/retire").with(user(owner)).with(csrf())).andExpect(status().isConflict());
		as("owner-a");
		appointments.cancel(id, "test");
		mvc.perform(post("/owner/pets/1/retire").with(user(owner)).with(csrf()))
			.andExpect(redirectedUrl("/owner/home"));
		int slot = jdbc.queryForObject("select slot_id from appointments where id=?", Integer.class, id);
		as("owner-a");
		assertThatThrownBy(() -> appointments.book(1, 1, slot, "retired"))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		assertThat(jdbc.queryForObject("select count(*) from appointments where id=?", Integer.class, id)).isEqualTo(1);
	}

	@Test
	void scheduleCellsOwnerDirectoryAndAccountFiltersRender() throws Exception {
		var admin = admin();
		String date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1).toString();
		mvc.perform(post("/schedules/cell").with(user(admin))
			.with(csrf())
			.param("vetId", "1")
			.param("date", date)
			.param("start", "16:30")).andExpect(redirectedUrl("/schedules?date=" + date));
		mvc.perform(post("/schedules/cell").with(user(admin))
			.with(csrf())
			.param("vetId", "1")
			.param("date", date)
			.param("start", "16:30")).andExpect(status().isConflict());
		mvc.perform(get("/schedules").with(user(admin)).param("date", date))
			.andExpect(status().isOk())
			.andExpect(model().attribute("times", org.hamcrest.Matchers.hasSize(18)))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("schedule-grid")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("/schedules/"
					+ jdbc.queryForObject("select min(id) from schedule_slots", Integer.class) + "/close")));
		mvc.perform(get("/admin/owners").with(user(admin)).param("keyword", "George Franklin"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("owners", org.hamcrest.Matchers.hasSize(1)))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("<details>")));
		jdbc.update("update owners set first_name='小明',last_name='张' where id=1");
		try {
			mvc.perform(get("/admin/owners").with(user(admin)).param("keyword", "张小明"))
				.andExpect(status().isOk())
				.andExpect(model().attribute("owners", org.hamcrest.Matchers.hasSize(1)));
		}
		finally {
			jdbc.update("update owners set first_name='George',last_name='Franklin' where id=1");
		}
		mvc.perform(get("/admin/accounts").with(user(admin)).param("roleFilter", "VET").param("keyword", "vet-a"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("accounts", org.hamcrest.Matchers.hasSize(1)));
		mvc.perform(get("/admin/owners").with(user(accounts.loadUserByUsername("owner-a"))))
			.andExpect(status().isForbidden());
	}

	@Test
	void businessHoursDefaultsClosuresAndCancellationRelease() throws Exception {
		var day = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1);
		as("admin");
		assertThatThrownBy(() -> schedules.create(1, day, LocalTime.of(12, 0), LocalTime.of(12, 30)))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		assertThatThrownBy(() -> schedules.create(1, day, LocalTime.of(17, 0), LocalTime.of(17, 30)))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		defaults.ensure();
		int slot = jdbc.queryForObject("select id from schedule_slots where vet_id=1 and starts_at=?", Integer.class,
				java.sql.Timestamp.valueOf(day.atTime(8, 0)));
		schedules.change(slot, false);
		defaults.ensure();
		assertThat(jdbc.queryForObject("select open from schedule_slots where id=?", Boolean.class, slot)).isFalse();
		schedules.change(slot, true);
		as("owner-a");
		int id = appointments.book(1, 1, slot, "hours test");
		as("admin");
		assertThatThrownBy(() -> schedules.change(slot, false))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		assertThatThrownBy(() -> schedules.change(slot, true))
			.isInstanceOf(org.springframework.samples.petclinic.system.BusinessException.class);
		as("owner-a");
		appointments.cancel(id, "cancel");
		assertThat(jdbc.queryForObject("select count(*) from slot_reservations where slot_id=?", Integer.class, slot))
			.isZero();
		assertThat(jdbc.queryForObject("select open from schedule_slots where id=?", Boolean.class, slot)).isTrue();
		assertThat(jdbc.queryForObject(
				"select count(*) from schedule_slots where vet_id=1 and starts_at>=? and starts_at<?", Integer.class,
				java.sql.Timestamp.valueOf(day.atStartOfDay()),
				java.sql.Timestamp.valueOf(day.plusDays(1).atStartOfDay())))
			.isEqualTo(15);
	}

	@Autowired
	org.springframework.samples.petclinic.scheduling.DefaultScheduleService defaults;

	@Test
	void publicRegistrationCreatesOnlyNewOwnerAndLoginWorks() throws Exception {
		mvc.perform(get("/register"))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("action=\"/register\"")));
		mvc.perform(post("/register").with(csrf())
			.param("username", "public-owner")
			.param("password", "PublicPassword123")
			.param("confirmation", "PublicPassword123")
			.param("firstName", "Public")
			.param("lastName", "Owner")
			.param("telephone", "12345678900")
			.param("address", "Test address")
			.param("city", "Test city")
			.param("role", "ADMIN")
			.param("ownerId", "1")
			.param("vetId", "1")).andExpect(redirectedUrl("/login?registered"));
		ClinicUser registered = accounts.loadUserByUsername("public-owner");
		assertThat(registered.role()).isEqualTo("OWNER");
		assertThat(registered.ownerId()).isNotEqualTo(1);
		assertThat(registered.vetId()).isNull();
		assertThat(registered.mustChange()).isFalse();
		assertThat(passwords.matches("PublicPassword123", registered.password())).isTrue();
		mvc.perform(
				post("/login").with(csrf()).param("username", "public-owner").param("password", "PublicPassword123"))
			.andExpect(authenticated());
		mvc.perform(get("/owners/find").with(user(registered))).andExpect(status().isForbidden());
	}

	@Test
	void registrationErrorsDoNotLeaveOwnerProfilesOrExposePasswords() throws Exception {
		int before = jdbc.queryForObject("select count(*) from owners", Integer.class);
		mvc.perform(post("/register").with(csrf())
			.param("username", "owner-a")
			.param("password", "PublicPassword123")
			.param("confirmation", "PublicPassword123")
			.param("firstName", "Test")
			.param("lastName", "Owner")
			.param("telephone", "12345678900")
			.param("address", "Address")
			.param("city", "City"))
			.andExpect(status().isOk())
			.andExpect(view().name("account/register"))
			.andExpect(content()
				.string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("PublicPassword123"))));
		assertThat(jdbc.queryForObject("select count(*) from owners", Integer.class)).isEqualTo(before);
		mvc.perform(post("/register").param("username", "no-csrf")).andExpect(status().isForbidden());
	}

}
