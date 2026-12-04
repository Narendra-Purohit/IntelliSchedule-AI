package com.intellischedule.timetable_service.dto;

import jakarta.validation.constraints.NotNull;

public record TimetableSwapRequestDTO(
        @NotNull Long firstTimetableId,
        @NotNull Long secondTimetableId
) {}
