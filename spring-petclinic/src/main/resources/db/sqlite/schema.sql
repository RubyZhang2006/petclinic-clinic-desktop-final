CREATE TABLE IF NOT EXISTS vets (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  first_name TEXT,
  last_name  TEXT COLLATE NOCASE
);
CREATE INDEX IF NOT EXISTS idx_vets_last_name ON vets (last_name);

CREATE TABLE IF NOT EXISTS specialties (
  id   INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT
);
CREATE INDEX IF NOT EXISTS idx_specialties_name ON specialties (name);

CREATE TABLE IF NOT EXISTS vet_specialties (
  vet_id       INT NOT NULL REFERENCES vets (id),
  specialty_id INT NOT NULL REFERENCES specialties (id),
  UNIQUE (vet_id, specialty_id)
);

CREATE TABLE IF NOT EXISTS types (
  id   INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT
);
CREATE INDEX IF NOT EXISTS idx_types_name ON types (name);

CREATE TABLE IF NOT EXISTS owners (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  first_name TEXT,
  last_name  TEXT COLLATE NOCASE,
  address    TEXT,
  city       TEXT,
  telephone  TEXT
);
CREATE INDEX IF NOT EXISTS idx_owners_last_name ON owners (last_name);

CREATE TABLE IF NOT EXISTS pets (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  name       TEXT COLLATE NOCASE,
  birth_date DATE,
  type_id    INT NOT NULL REFERENCES types (id),
  owner_id   INT REFERENCES owners (id)
);
CREATE INDEX IF NOT EXISTS idx_pets_name ON pets (name);
CREATE INDEX IF NOT EXISTS idx_pets_owner_id ON pets (owner_id);
CREATE UNIQUE INDEX IF NOT EXISTS unique_owner_pet_name ON pets (owner_id, LOWER(name));

CREATE TABLE IF NOT EXISTS visits (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  pet_id      INT REFERENCES pets (id),
  visit_date  DATE,
  description TEXT
);
CREATE INDEX IF NOT EXISTS idx_visits_pet_id ON visits (pet_id);

CREATE TABLE IF NOT EXISTS schedule_slots (
 id INTEGER PRIMARY KEY AUTOINCREMENT, vet_id INTEGER NOT NULL REFERENCES vets(id),
 starts_at TIMESTAMP NOT NULL, ends_at TIMESTAMP NOT NULL, open BOOLEAN NOT NULL, version BIGINT,
 UNIQUE(vet_id, starts_at)
);
CREATE TABLE IF NOT EXISTS appointments (
 id INTEGER PRIMARY KEY AUTOINCREMENT, pet_id INTEGER NOT NULL REFERENCES pets(id), slot_id INTEGER NOT NULL REFERENCES schedule_slots(id),
 number VARCHAR(40) NOT NULL UNIQUE, status VARCHAR(30) NOT NULL, reason VARCHAR(500),
 checked_in_at TIMESTAMP NULL, started_at TIMESTAMP NULL, completed_at TIMESTAMP NULL, version BIGINT
);
CREATE TABLE IF NOT EXISTS slot_reservations (
 appointment_id INTEGER PRIMARY KEY REFERENCES appointments(id), slot_id INTEGER NOT NULL UNIQUE REFERENCES schedule_slots(id),
 pet_id INTEGER NOT NULL REFERENCES pets(id), starts_at TIMESTAMP NOT NULL, UNIQUE(pet_id,starts_at)
);
CREATE TABLE IF NOT EXISTS appointment_events (
 id INTEGER PRIMARY KEY AUTOINCREMENT, appointment_id INTEGER NOT NULL REFERENCES appointments(id), event_type VARCHAR(40) NOT NULL,
 old_slot_id INTEGER, new_slot_id INTEGER, reason VARCHAR(500), occurred_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS medical_records (
 id INTEGER PRIMARY KEY AUTOINCREMENT, appointment_id INTEGER NOT NULL UNIQUE REFERENCES appointments(id),
 pet_id INTEGER NOT NULL REFERENCES pets(id), vet_id INTEGER NOT NULL REFERENCES vets(id),
 symptoms VARCHAR(2000), diagnosis VARCHAR(2000), treatment VARCHAR(2000), notes VARCHAR(1000),
 status VARCHAR(20) NOT NULL, recorded_at TIMESTAMP NULL, version BIGINT
);
CREATE TABLE IF NOT EXISTS vet_consultations (
 vet_id INTEGER PRIMARY KEY REFERENCES vets(id), appointment_id INTEGER NOT NULL UNIQUE REFERENCES appointments(id)
);

CREATE INDEX IF NOT EXISTS appointments_pet ON appointments(pet_id);
CREATE INDEX IF NOT EXISTS appointments_status ON appointments(status);
CREATE INDEX IF NOT EXISTS records_pet ON medical_records(pet_id);
CREATE INDEX IF NOT EXISTS slots_date ON schedule_slots(starts_at);
