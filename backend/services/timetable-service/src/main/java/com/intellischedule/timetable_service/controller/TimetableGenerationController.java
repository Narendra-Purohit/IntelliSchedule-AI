package com.intellischedule.timetable_service.controller;

import com.intellischedule.timetable_service.dto.TimetableResponseDTO;
import com.intellischedule.timetable_service.entity.Timetable;
import com.intellischedule.timetable_service.service.TimetableGenerationService;
import com.intellischedule.timetable_service.service.TimetableService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/timetables")
public class TimetableGenerationController {

    private final TimetableGenerationService timetableGenerationService;
    private final TimetableService timetableService;

    public TimetableGenerationController(
            TimetableGenerationService timetableGenerationService,
            TimetableService timetableService
    ) {
        this.timetableGenerationService = timetableGenerationService;
        this.timetableService = timetableService;
    }

    @PostMapping("/generate")
    public ResponseEntity<List<TimetableResponseDTO>> generateTimetable(
            @RequestParam(required = false) Long programId,
            @RequestParam(required = false) Long semesterId
    ) {
        List<Timetable> generated = (programId != null && semesterId != null)
                ? timetableGenerationService.generateTimetableForCohort(programId, semesterId)
                : timetableGenerationService.generateTimetable();

        return ResponseEntity.ok(
                generated.stream()
                        .map(t -> timetableService.getTimetableDtoById(t.getId()))
                        .toList()
        );
    }
}
