package org.springframework.samples.petclinic.security;

@org.springframework.test.context.ActiveProfiles("sqlite")
class SqliteSecurityTests extends SecurityTests {

	private static final String FILE = java.nio.file.Path
		.of("target", "security-" + java.util.UUID.randomUUID() + ".sqlite")
		.toAbsolutePath()
		.toString();

	@org.springframework.test.context.DynamicPropertySource
	static void database(org.springframework.test.context.DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + FILE
				+ "?foreign_keys=on&busy_timeout=10000&journal_mode=WAL&date_class=TEXT&date_string_format=yyyy-MM-dd HH:mm:ss.SSS");
	}

}
