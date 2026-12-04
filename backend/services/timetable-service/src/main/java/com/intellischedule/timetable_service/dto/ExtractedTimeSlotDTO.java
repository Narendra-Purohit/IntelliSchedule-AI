package com.intellischedule.timetable_service.dto;

public record ExtractedTimeSlotDTO(
    String dayOfWeek,
    String startTime,
    String endTime,
    Integer period
) {}
