package com.intellischedule.timetable_service.dto;

import java.util.List;

public record AcademicDocumentIngestionDTO(
    String institutionName,
    String academicYear,
    String semester,
    String program,
    List<ExtractedSubjectDTO> subjects,
    List<ExtractedFacultyDTO> facultyList,
    List<ExtractedSectionDTO> sections,
    List<ExtractedRoomDTO> rooms,
    List<ExtractedTimeSlotDTO> timeSlots,
    List<SectionRequirementDTO> sectionRequirements
) {
    public AcademicDocumentIngestionDTO(
        String institutionName,
        String academicYear,
        String semester,
        String program,
        List<ExtractedSubjectDTO> subjects,
        List<ExtractedFacultyDTO> facultyList,
        List<ExtractedSectionDTO> sections,
        List<ExtractedRoomDTO> rooms,
        List<ExtractedTimeSlotDTO> timeSlots
    ) {
        this(institutionName, academicYear, semester, program, subjects, facultyList, sections, rooms, timeSlots, null);
    }
}
