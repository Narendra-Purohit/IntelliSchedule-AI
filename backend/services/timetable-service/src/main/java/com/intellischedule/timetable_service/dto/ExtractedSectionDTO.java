package com.intellischedule.timetable_service.dto;

public record ExtractedSectionDTO(
    String course,
    Integer semesterNumber,
    String sectionName,
    Integer studentCount
) {}
