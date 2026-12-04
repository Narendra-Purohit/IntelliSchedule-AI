package com.intellischedule.timetable_service.dto;

public record ExtractedSubjectDTO(
    String subjectCode,
    String subjectName,
    Integer theoryHoursPerWeek,
    Integer practicalHoursPerWeek,
    Integer credits,
    String preferredRoomType,
    String facultyName
) {
    public ExtractedSubjectDTO(
        String subjectCode,
        String subjectName,
        Integer theoryHoursPerWeek,
        Integer practicalHoursPerWeek,
        Integer credits,
        String preferredRoomType
    ) {
        this(subjectCode, subjectName, theoryHoursPerWeek, practicalHoursPerWeek, credits, preferredRoomType, null);
    }
}
