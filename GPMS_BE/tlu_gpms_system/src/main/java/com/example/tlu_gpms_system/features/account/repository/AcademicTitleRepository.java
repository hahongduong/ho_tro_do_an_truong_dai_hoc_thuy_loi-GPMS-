package com.example.tlu_gpms_system.features.account.repository;

import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademicTitleRepository extends JpaRepository<AcademicTitle, Long> {

    Optional<AcademicTitle> findByCode(String code);

    Optional<AcademicTitle> findByAbbreviation(String abbreviation);

    Optional<AcademicTitle> findByName(String name);

    List<AcademicTitle> findAllByOrderBySortOrderAsc();

    @Query("""
        SELECT a FROM AcademicTitle a
        WHERE LOWER(a.abbreviation) = LOWER(:text)
           OR LOWER(a.name) = LOWER(:text)
           OR LOWER(a.code) = LOWER(:text)
    """)
    Optional<AcademicTitle> findByText(@Param("text") String text);
}

