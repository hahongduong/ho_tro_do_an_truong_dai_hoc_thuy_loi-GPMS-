package com.example.tlu_gpms_system.features.registration.repository;

import com.example.tlu_gpms_system.features.account.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface StudentRegistrationRepository extends JpaRepository<Student, Long> {
    @Query("SELECT s FROM Student s JOIN FETCH s.account a WHERE a.id = :accountId")
    Optional<Student> findByAccountId(@Param("accountId") Long accountId);
}
