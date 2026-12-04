package com.intellischedule.timetable_service.service.impl;

import com.intellischedule.timetable_service.dto.ExtractedFacultyDTO;
import com.intellischedule.timetable_service.entity.Faculty;
import com.intellischedule.timetable_service.repository.FacultyRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class FacultyIngestionHelper {

    private final FacultyRepository facultyRepository;

    public FacultyIngestionHelper(FacultyRepository facultyRepository) {
        this.facultyRepository = facultyRepository;
    }

    public boolean upsertFaculty(ExtractedFacultyDTO dto) {
        Optional<Faculty> existing = facultyRepository.findByNameIgnoreCase(dto.facultyName());
        if (existing.isPresent()) {
            Faculty f = existing.get();
            f.setDepartment(dto.department() != null ? dto.department() : "General");
            facultyRepository.save(f);
            return false;
        } else {
            Faculty f = new Faculty();
            f.setFacultyId("FAC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            f.setName(dto.facultyName());
            f.setDepartment(dto.department() != null ? dto.department() : "General");
            f.setAvailableDays("Monday,Tuesday,Wednesday,Thursday,Friday,Saturday");
            facultyRepository.save(f);
            return true;
        }
    }
}
