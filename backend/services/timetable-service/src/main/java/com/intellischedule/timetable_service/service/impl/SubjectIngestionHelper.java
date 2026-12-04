package com.intellischedule.timetable_service.service.impl;

import com.intellischedule.timetable_service.dto.ExtractedSubjectDTO;
import com.intellischedule.timetable_service.entity.Subject;
import com.intellischedule.timetable_service.repository.SubjectRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SubjectIngestionHelper {

    private final SubjectRepository subjectRepository;

    public SubjectIngestionHelper(SubjectRepository subjectRepository) {
        this.subjectRepository = subjectRepository;
    }

    public boolean upsertSubject(ExtractedSubjectDTO dto) {
        Optional<Subject> existing = subjectRepository.findByCode(dto.subjectCode());
        int lectures = dto.theoryHoursPerWeek() != null ? dto.theoryHoursPerWeek() : 3;
        int labs = dto.practicalHoursPerWeek() != null ? dto.practicalHoursPerWeek() : 0;
        if (lectures <= 0 && labs <= 0) {
            lectures = 3;
        }

        if (existing.isPresent()) {
            Subject s = existing.get();
            s.setName(dto.subjectName());
            if (dto.credits() != null) {
                s.setCredits(dto.credits());
            }
            s.setLectureHoursPerWeek(lectures);
            s.setPracticalHoursPerWeek(labs);
            subjectRepository.save(s);
            return false;
        } else {
            Subject s = new Subject();
            s.setCode(dto.subjectCode());
            s.setName(dto.subjectName());
            s.setType(labs > 0 && lectures == 0 ? "LAB" : "THEORY");
            s.setCredits(dto.credits() != null ? dto.credits() : 3);
            s.setLectureHoursPerWeek(lectures);
            s.setPracticalHoursPerWeek(labs);
            s.setTutorialHoursPerWeek(0);
            subjectRepository.save(s);
            return true;
        }
    }
}
