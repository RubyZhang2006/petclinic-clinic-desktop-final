package org.springframework.samples.petclinic.scheduling;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface ScheduleSlotRepository extends JpaRepository<ScheduleSlot, Integer> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from ScheduleSlot e where e.id = :id")
	Optional<ScheduleSlot> lockById(Integer id);

}
