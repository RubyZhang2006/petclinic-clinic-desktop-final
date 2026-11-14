package org.springframework.samples.petclinic.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Integer> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Appointment e where e.id = :id")
	Optional<Appointment> lockById(Integer id);

}
