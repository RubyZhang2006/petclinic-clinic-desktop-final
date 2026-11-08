CREATE TABLE IF NOT EXISTS vets (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  first_name VARCHAR(30),
  last_name VARCHAR(30),
  INDEX(last_name)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS specialties (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(80),
  INDEX(name)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS vet_specialties (
  vet_id INT(4) UNSIGNED NOT NULL,
  specialty_id INT(4) UNSIGNED NOT NULL,
  FOREIGN KEY (vet_id) REFERENCES vets(id),
  FOREIGN KEY (specialty_id) REFERENCES specialties(id),
  UNIQUE (vet_id,specialty_id)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS types (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(80),
  INDEX(name)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS owners (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  first_name VARCHAR(30),
  last_name VARCHAR(30),
  address VARCHAR(255),
  city VARCHAR(80),
  telephone VARCHAR(20),
  INDEX(last_name)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS pets (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(30),
  birth_date DATE,
  type_id INT(4) UNSIGNED NOT NULL,
  owner_id INT(4) UNSIGNED,
  INDEX(name),
  FOREIGN KEY (owner_id) REFERENCES owners(id),
  FOREIGN KEY (type_id) REFERENCES types(id),
  UNIQUE (owner_id, name)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS visits (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  pet_id INT(4) UNSIGNED,
  visit_date DATE,
  description VARCHAR(255),
  FOREIGN KEY (pet_id) REFERENCES pets(id)
) engine=InnoDB;

CREATE TABLE IF NOT EXISTS schedule_slots (
 id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY, vet_id INT UNSIGNED NOT NULL,
 starts_at TIMESTAMP NOT NULL, ends_at TIMESTAMP NOT NULL, open BOOLEAN NOT NULL, version BIGINT,
 UNIQUE(vet_id, starts_at),
 FOREIGN KEY (vet_id) REFERENCES vets(id)
);

CREATE TABLE IF NOT EXISTS appointments (
 id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY, pet_id INT UNSIGNED NOT NULL, slot_id INT UNSIGNED NOT NULL,
 INDEX appointments_pet(pet_id), INDEX appointments_status(status),
 number VARCHAR(40) NOT NULL UNIQUE, status VARCHAR(30) NOT NULL, reason VARCHAR(500),
 checked_in_at TIMESTAMP NULL, started_at TIMESTAMP NULL, completed_at TIMESTAMP NULL, version BIGINT,
 FOREIGN KEY (pet_id) REFERENCES pets(id),
 FOREIGN KEY (slot_id) REFERENCES schedule_slots(id)
);

CREATE TABLE IF NOT EXISTS slot_reservations (
 appointment_id INT UNSIGNED PRIMARY KEY, slot_id INT UNSIGNED NOT NULL UNIQUE,
 pet_id INT UNSIGNED NOT NULL, starts_at TIMESTAMP NOT NULL, UNIQUE(pet_id,starts_at),
 FOREIGN KEY (appointment_id) REFERENCES appointments(id),
 FOREIGN KEY (slot_id) REFERENCES schedule_slots(id),
 FOREIGN KEY (pet_id) REFERENCES pets(id)
);

CREATE TABLE IF NOT EXISTS appointment_events (
 id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY, appointment_id INT UNSIGNED NOT NULL, event_type VARCHAR(40) NOT NULL,
 old_slot_id INT UNSIGNED, new_slot_id INT UNSIGNED, reason VARCHAR(500), occurred_at TIMESTAMP NOT NULL,
 FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);

CREATE TABLE IF NOT EXISTS medical_records (
 id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY, appointment_id INT UNSIGNED NOT NULL UNIQUE,
 pet_id INT UNSIGNED NOT NULL, vet_id INT UNSIGNED NOT NULL,
 INDEX records_pet(pet_id),
 symptoms VARCHAR(2000), diagnosis VARCHAR(2000), treatment VARCHAR(2000), notes VARCHAR(1000),
 status VARCHAR(20) NOT NULL, recorded_at TIMESTAMP NULL, version BIGINT,
 FOREIGN KEY (appointment_id) REFERENCES appointments(id),
 FOREIGN KEY (pet_id) REFERENCES pets(id),
 FOREIGN KEY (vet_id) REFERENCES vets(id)
);

CREATE TABLE IF NOT EXISTS vet_consultations (
 vet_id INT UNSIGNED PRIMARY KEY, appointment_id INT UNSIGNED NOT NULL UNIQUE,
 FOREIGN KEY (vet_id) REFERENCES vets(id),
 FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);
