package com.intellischedule.timetable_service.repository;

import com.intellischedule.timetable_service.entity.Section;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {

    List<Section> findBySemesterId(Long semesterId);

    Optional<Section> findBySemesterIdAndSectionName(Long semesterId, String sectionName);

    boolean existsBySemesterIdAndSectionName(
            Long semesterId,
            String sectionName
    );
}