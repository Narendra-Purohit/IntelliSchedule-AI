package com.intellischedule.timetable_service.service.impl;

import com.intellischedule.timetable_service.dto.*;
import com.intellischedule.timetable_service.entity.IngestionAuditLog;
import com.intellischedule.timetable_service.repository.IngestionAuditLogRepository;
import com.intellischedule.timetable_service.service.DocumentIngestionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentIngestionServiceImpl implements DocumentIngestionService {

    private final SubjectIngestionHelper subjectHelper;
    private final FacultyIngestionHelper facultyHelper;
    private final AcademicStructureIngestionHelper structureHelper;
    private final IngestionAuditLogRepository auditRepository;

    public DocumentIngestionServiceImpl(
            SubjectIngestionHelper subjectHelper,
            FacultyIngestionHelper facultyHelper,
            AcademicStructureIngestionHelper structureHelper,
            IngestionAuditLogRepository auditRepository
    ) {
        this.subjectHelper = subjectHelper;
        this.facultyHelper = facultyHelper;
        this.structureHelper = structureHelper;
        this.auditRepository = auditRepository;
    }

    @Override
    @Transactional
    public IngestionResultDTO ingestAcademicDocument(AcademicDocumentIngestionDTO doc, String sourceFilename) {
        int subNew = 0, subUpd = 0;
        int facNew = 0, facUpd = 0;
        int[] structureCounts = new int[3]; // [programs, semesters, sections]
        int roomsNew = 0;
        int slotsNew = 0;
        List<String> warnings = new ArrayList<>();

        if (doc.subjects() != null) {
            for (ExtractedSubjectDTO s : doc.subjects()) {
                if (s.subjectCode() == null || s.subjectCode().isBlank()) {
                    warnings.add("Skipped subject with missing code: " + s.subjectName());
                    continue;
                }
                boolean inserted = subjectHelper.upsertSubject(s);
                if (inserted) subNew++; else subUpd++;
            }
        }

        if (doc.facultyList() != null) {
            for (ExtractedFacultyDTO f : doc.facultyList()) {
                if (f.facultyName() == null || f.facultyName().isBlank()) {
                    warnings.add("Skipped faculty with empty name");
                    continue;
                }
                boolean inserted = facultyHelper.upsertFaculty(f);
                if (inserted) facNew++; else facUpd++;
            }
        }

        List<com.intellischedule.timetable_service.entity.Section> ingestedSections = new ArrayList<>();
        if (doc.sections() != null && !doc.sections().isEmpty()) {
            for (ExtractedSectionDTO sec : doc.sections()) {
                if (sec.sectionName() == null || sec.sectionName().isBlank()) {
                    warnings.add("Skipped section with empty name");
                    continue;
                }
                ingestedSections.add(structureHelper.upsertSection(sec, structureCounts));
            }
        } else if (doc.program() != null && !doc.program().isBlank()) {
            var prog = structureHelper.ensureProgram(doc.program(), structureCounts);
            if (doc.semester() != null && !doc.semester().isBlank()) {
                String digits = doc.semester().replaceAll("\\D+", "");
                if (!digits.isEmpty()) {
                    structureHelper.ensureSemester(prog, Integer.parseInt(digits), structureCounts);
                }
            }
        }

        structureHelper.linkAllocations(ingestedSections, doc.subjects(), doc.facultyList(), doc.sectionRequirements());

        if (doc.rooms() != null) {
            for (ExtractedRoomDTO r : doc.rooms()) {
                if (r.roomNumber() == null || r.roomNumber().isBlank()) {
                    warnings.add("Skipped room with empty number");
                    continue;
                }
                if (structureHelper.upsertRoom(r)) roomsNew++;
            }
        }

        if (doc.timeSlots() != null) {
            for (ExtractedTimeSlotDTO ts : doc.timeSlots()) {
                if (ts.dayOfWeek() == null || ts.startTime() == null || ts.endTime() == null) {
                    warnings.add("Skipped incomplete time slot");
                    continue;
                }
                if (structureHelper.upsertTimeSlot(ts)) slotsNew++;
            }
        }

        auditRepository.save(new IngestionAuditLog(
                sourceFilename != null ? sourceFilename : "direct-api-payload",
                doc.program(),
                doc.semester(),
                subNew + subUpd,
                facNew + facUpd
        ));

        return new IngestionResultDTO(
                true,
                subNew,
                subUpd,
                facNew,
                facUpd,
                structureCounts[0],
                structureCounts[1],
                structureCounts[2],
                roomsNew,
                slotsNew,
                warnings
        );
    }
}
