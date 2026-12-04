package com.intellischedule.timetable_service.repository;

import com.intellischedule.timetable_service.entity.SubjectAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubjectAllocationRepository
        extends JpaRepository<SubjectAllocation, Long> {

    List<SubjectAllocation> findBySectionId(Long sectionId);

    Optional<SubjectAllocation> findBySectionIdAndSubjectId(Long sectionId, Long subjectId);

    boolean existsBySectionIdAndSubjectId(
            Long sectionId,
            Long subjectId
    );
}