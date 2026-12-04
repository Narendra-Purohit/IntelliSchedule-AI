package com.intellischedule.timetable_service.dto;

public record ExtractedRoomDTO(
    String roomNumber,
    String roomType,
    Integer capacity
) {}
