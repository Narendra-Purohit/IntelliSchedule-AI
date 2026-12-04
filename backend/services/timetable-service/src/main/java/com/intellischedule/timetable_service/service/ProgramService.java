package com.intellischedule.timetable_service.service;

import com.intellischedule.timetable_service.entity.Program;
import com.intellischedule.timetable_service.entity.Section;
import com.intellischedule.timetable_service.entity.Semester;
import com.intellischedule.timetable_service.repository.FacultyAllocationRepository;
import com.intellischedule.timetable_service.repository.ProgramRepository;
import com.intellischedule.timetable_service.repository.SectionRepository;
import com.intellischedule.timetable_service.repository.SemesterRepository;
import com.intellischedule.timetable_service.repository.SubjectAllocationRepository;
import com.intellischedule.timetable_service.repository.TimetableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProgramService {

    private final ProgramRepository programRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final SubjectAllocationRepository subjectAllocationRepository;
    private final FacultyAllocationRepository facultyAllocationRepository;
    private final TimetableRepository timetableRepository;

    public ProgramService(
            ProgramRepository programRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            SubjectAllocationRepository subjectAllocationRepository,
            FacultyAllocationRepository facultyAllocationRepository,
            TimetableRepository timetableRepository
    ) {
        this.programRepository = programRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectAllocationRepository = subjectAllocationRepository;
        this.facultyAllocationRepository = facultyAllocationRepository;
        this.timetableRepository = timetableRepository;
    }

    // CREATE
    public Program createProgram(Program program) {

        validateProgram(program);

        if (programRepository.existsByCode(program.getCode())) {
            throw new IllegalArgumentException(
                    "Program code already exists: " + program.getCode()
            );
        }

        return programRepository.save(program);
    }

    // GET ALL
    public List<Program> getAllPrograms() {
        return programRepository.findAll();
    }

    // GET BY ID
    public Program getProgramById(Long id) {

        return programRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Program not found: " + id)
                );
    }

    // UPDATE
    public Program updateProgram(Long id, Program updatedProgram) {

        Program program = getProgramById(id);

        validateProgram(updatedProgram);

        if (!program.getCode().equals(updatedProgram.getCode())
                && programRepository.existsByCode(updatedProgram.getCode())) {

            throw new IllegalArgumentException(
                    "Program code already exists: "
                            + updatedProgram.getCode()
            );
        }

        program.setCode(updatedProgram.getCode());
        program.setName(updatedProgram.getName());
        program.setDurationYears(updatedProgram.getDurationYears());

        return programRepository.save(program);
    }

    // DELETE (cascades timetables, allocations, sections, and semesters under this program)
    @Transactional
    public void deleteProgram(Long id) {

        Program program = getProgramById(id);

        List<Semester> semesters = semesterRepository.findByProgramId(id);
        for (Semester semester : semesters) {
            List<Section> sections = sectionRepository.findBySemesterId(semester.getId());
            for (Section section : sections) {
                Long sectionId = section.getId();
                timetableRepository.deleteAll(timetableRepository.findBySubjectAllocationSectionId(sectionId));
                facultyAllocationRepository.deleteAll(facultyAllocationRepository.findBySubjectAllocationSectionId(sectionId));
                subjectAllocationRepository.deleteAll(subjectAllocationRepository.findBySectionId(sectionId));
            }
            sectionRepository.deleteAll(sections);
        }
        semesterRepository.deleteAll(semesters);

        programRepository.delete(program);
    }

    // VALIDATION
    private void validateProgram(Program program) {

        if (program.getCode() == null
                || program.getCode().isBlank()) {

            throw new IllegalArgumentException(
                    "Program code is required"
            );
        }

        if (program.getName() == null
                || program.getName().isBlank()) {

            throw new IllegalArgumentException(
                    "Program name is required"
            );
        }

        if (program.getDurationYears() == null
                || program.getDurationYears() <= 0) {

            throw new IllegalArgumentException(
                    "Duration must be greater than 0"
            );
        }
    }
}