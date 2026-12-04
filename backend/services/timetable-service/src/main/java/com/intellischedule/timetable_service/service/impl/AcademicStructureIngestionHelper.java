package com.intellischedule.timetable_service.service.impl;

import com.intellischedule.timetable_service.dto.ExtractedFacultyDTO;
import com.intellischedule.timetable_service.dto.ExtractedRoomDTO;
import com.intellischedule.timetable_service.dto.ExtractedSectionDTO;
import com.intellischedule.timetable_service.dto.ExtractedSubjectDTO;
import com.intellischedule.timetable_service.dto.ExtractedTimeSlotDTO;
import com.intellischedule.timetable_service.dto.SectionRequirementDTO;
import com.intellischedule.timetable_service.entity.Faculty;
import com.intellischedule.timetable_service.entity.FacultyAllocation;
import com.intellischedule.timetable_service.entity.Program;
import com.intellischedule.timetable_service.entity.Room;
import com.intellischedule.timetable_service.entity.Section;
import com.intellischedule.timetable_service.entity.Semester;
import com.intellischedule.timetable_service.entity.Subject;
import com.intellischedule.timetable_service.entity.SubjectAllocation;
import com.intellischedule.timetable_service.entity.TimeSlot;
import com.intellischedule.timetable_service.repository.FacultyAllocationRepository;
import com.intellischedule.timetable_service.repository.FacultyRepository;
import com.intellischedule.timetable_service.repository.ProgramRepository;
import com.intellischedule.timetable_service.repository.RoomRepository;
import com.intellischedule.timetable_service.repository.SectionRepository;
import com.intellischedule.timetable_service.repository.SemesterRepository;
import com.intellischedule.timetable_service.repository.SubjectAllocationRepository;
import com.intellischedule.timetable_service.repository.SubjectRepository;
import com.intellischedule.timetable_service.repository.TimeSlotRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Helper for idempotent upsert of Programs, Semesters, Sections, Rooms, TimeSlots, and Allocations during document ingestion.
 */
@Component
public class AcademicStructureIngestionHelper {

    private final ProgramRepository programRepository;
    private final SemesterRepository semesterRepository;
    private final SectionRepository sectionRepository;
    private final RoomRepository roomRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final SubjectRepository subjectRepository;
    private final FacultyRepository facultyRepository;
    private final SubjectAllocationRepository subjectAllocationRepository;
    private final FacultyAllocationRepository facultyAllocationRepository;

    public AcademicStructureIngestionHelper(
            ProgramRepository programRepository,
            SemesterRepository semesterRepository,
            SectionRepository sectionRepository,
            RoomRepository roomRepository,
            TimeSlotRepository timeSlotRepository,
            SubjectRepository subjectRepository,
            FacultyRepository facultyRepository,
            SubjectAllocationRepository subjectAllocationRepository,
            FacultyAllocationRepository facultyAllocationRepository
    ) {
        this.programRepository = programRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.roomRepository = roomRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.subjectRepository = subjectRepository;
        this.facultyRepository = facultyRepository;
        this.subjectAllocationRepository = subjectAllocationRepository;
        this.facultyAllocationRepository = facultyAllocationRepository;
    }

    public Program ensureProgram(String courseOrName, int[] counts) {
        String raw = courseOrName.trim();
        String code = raw.toUpperCase().replaceAll("\\s+", "");
        Optional<Program> existing = programRepository.findByCode(code);
        if (existing.isPresent()) {
            return existing.get();
        }
        Program p = new Program();
        p.setCode(code);
        p.setName(raw);
        p.setDurationYears(code.startsWith("B") ? 3 : 2);
        counts[0]++;
        return programRepository.save(p);
    }

    public Semester ensureSemester(Program program, int semesterNumber, int[] counts) {
        Optional<Semester> existing = semesterRepository.findByProgramIdAndSemesterNumber(program.getId(), semesterNumber);
        if (existing.isPresent()) {
            return existing.get();
        }
        Semester sem = new Semester();
        sem.setProgram(program);
        sem.setSemesterNumber(semesterNumber);
        sem.setName("Semester " + semesterNumber);
        counts[1]++;
        return semesterRepository.save(sem);
    }

    public Section upsertSection(ExtractedSectionDTO dto, int[] counts) {
        String course = dto.course() != null && !dto.course().isBlank() ? dto.course() : "GENERAL";
        int semNum = dto.semesterNumber() != null && dto.semesterNumber() > 0 ? dto.semesterNumber() : 1;
        Program program = ensureProgram(course, counts);
        Semester semester = ensureSemester(program, semNum, counts);

        String secName = dto.sectionName().trim();
        Optional<Section> existing = sectionRepository.findBySemesterIdAndSectionName(semester.getId(), secName);
        if (existing.isPresent()) {
            return existing.get();
        }
        Section section = new Section();
        section.setSemester(semester);
        section.setSectionName(secName);
        section.setStudentCount(dto.studentCount() != null && dto.studentCount() > 0 ? dto.studentCount() : 60);
        counts[2]++;
        return sectionRepository.save(section);
    }

    public void linkAllocations(
            List<Section> sections,
            List<ExtractedSubjectDTO> subjects,
            List<ExtractedFacultyDTO> fallbackFacultyList,
            List<SectionRequirementDTO> sectionRequirements
    ) {
        if (sections == null || sections.isEmpty() || subjects == null || subjects.isEmpty()) {
            return;
        }
        java.util.Map<String, java.util.Set<String>> allowedBySection = new java.util.HashMap<>();
        if (sectionRequirements != null) {
            for (SectionRequirementDTO req : sectionRequirements) {
                if (req.sectionName() == null || req.subjectCode() == null) continue;
                String secKey = req.sectionName().trim().toUpperCase();
                allowedBySection.computeIfAbsent(secKey, k -> new java.util.HashSet<>())
                        .add(req.subjectCode().trim().toUpperCase());
            }
        }

        int fallbackIdx = 0;
        for (Section section : sections) {
            String secKey = section.getSectionName().trim().toUpperCase();
            java.util.Set<String> allowedCodes = allowedBySection.get(secKey);

            for (ExtractedSubjectDTO sDto : subjects) {
                if (sDto.subjectCode() == null || sDto.subjectCode().isBlank()) continue;
                String subCode = sDto.subjectCode().trim();
                if (allowedCodes != null && !allowedCodes.contains(subCode.toUpperCase())) {
                    continue;
                }
                Optional<Subject> subOpt = subjectRepository.findByCode(subCode);
                if (subOpt.isEmpty()) continue;

                Subject subject = subOpt.get();
                SubjectAllocation subAlloc = subjectAllocationRepository
                        .findBySectionIdAndSubjectId(section.getId(), subject.getId())
                        .orElseGet(() -> {
                            SubjectAllocation sa = new SubjectAllocation();
                            sa.setSection(section);
                            sa.setSubject(subject);
                            return subjectAllocationRepository.save(sa);
                        });

                String targetFaculty = sDto.facultyName();
                if ((targetFaculty == null || targetFaculty.isBlank()) && fallbackFacultyList != null && !fallbackFacultyList.isEmpty()) {
                    targetFaculty = fallbackFacultyList.get(fallbackIdx % fallbackFacultyList.size()).facultyName();
                    fallbackIdx++;
                }
                if (targetFaculty == null || targetFaculty.isBlank()) continue;

                Optional<Faculty> facOpt = facultyRepository.findByNameIgnoreCase(targetFaculty.trim());
                if (facOpt.isEmpty()) continue;

                Faculty faculty = facOpt.get();
                if (!facultyAllocationRepository.existsByFacultyIdAndSubjectAllocationId(faculty.getId(), subAlloc.getId())) {
                    FacultyAllocation fa = new FacultyAllocation();
                    fa.setFaculty(faculty);
                    fa.setSubjectAllocation(subAlloc);
                    facultyAllocationRepository.save(fa);
                }
            }
        }
    }

    public boolean upsertRoom(ExtractedRoomDTO dto) {
        String roomNum = dto.roomNumber().trim();
        if (roomRepository.findByRoomNumber(roomNum).isPresent()) {
            return false;
        }
        Room room = new Room();
        room.setRoomNumber(roomNum);
        String rawType = dto.roomType() != null ? dto.roomType().trim().toUpperCase() : "CLASSROOM";
        room.setRoomType(rawType.contains("LAB") ? "LAB" : "CLASSROOM");
        room.setCapacity(dto.capacity() != null && dto.capacity() > 0 ? dto.capacity() : 60);
        roomRepository.save(room);
        return true;
    }

    public boolean upsertTimeSlot(ExtractedTimeSlotDTO dto) {
        String day = dto.dayOfWeek().trim();
        String start = normalizeTo24h(dto.startTime());
        String end = normalizeTo24h(dto.endTime());
        if (timeSlotRepository.existsByDayOfWeekAndStartTimeAndEndTime(day, start, end)) {
            return false;
        }
        TimeSlot ts = new TimeSlot();
        ts.setDayOfWeek(day);
        ts.setStartTime(start);
        ts.setEndTime(end);
        ts.setPeriod(dto.period() != null && dto.period() > 0 ? dto.period() : 1);
        timeSlotRepository.save(ts);
        return true;
    }

    private String normalizeTo24h(String raw) {
        if (raw == null || raw.isBlank()) return "09:00";
        String[] parts = raw.trim().split(":");
        try {
            int h = Integer.parseInt(parts[0].replaceAll("\\D+", ""));
            int m = parts.length > 1 ? Integer.parseInt(parts[1].replaceAll("\\D+", "")) : 0;
            if (h >= 1 && h <= 7) h += 12;
            return String.format("%02d:%02d", h, m);
        } catch (NumberFormatException e) {
            return raw.trim();
        }
    }
}
