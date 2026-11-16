package org.springframework.samples.petclinic.medicalrecord;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Integer> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from MedicalRecord e where e.id = :id")
	Optional<MedicalRecord> lockById(Integer id);

	Optional<MedicalRecord> findByAppointmentId(Integer appointmentId);

	java.util.List<MedicalRecord> findByPetIdOrderByRecordedAtDesc(Integer petId);

}
