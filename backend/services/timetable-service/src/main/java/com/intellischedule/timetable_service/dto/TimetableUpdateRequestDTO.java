package com.intellischedule.timetable_service.dto;

import jakarta.validation.constraints.NotNull;

public record TimetableUpdateRequestDTO(
        @NotNull Long timeSlotId,
        @NotNull Long roomId,
        Long facultyAllocationId
) {}
