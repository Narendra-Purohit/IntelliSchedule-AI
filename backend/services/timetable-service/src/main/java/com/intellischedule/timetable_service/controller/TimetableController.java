package com.intellischedule.timetable_service.controller;

import com.intellischedule.timetable_service.dto.TimetableResponseDTO;
import com.intellischedule.timetable_service.dto.TimetableSwapRequestDTO;
import com.intellischedule.timetable_service.dto.TimetableUpdateRequestDTO;
import com.intellischedule.timetable_service.service.TimetableService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/timetables")
public class TimetableController {

    private final TimetableService timetableService;

    public TimetableController(TimetableService timetableService) {
        this.timetableService = timetableService;
    }

    @PostMapping
    public ResponseEntity<TimetableResponseDTO> createTimetable(
            @RequestParam Long subjectAllocationId,
            @RequestParam Long facultyAllocationId,
            @RequestParam Long roomId,
            @RequestParam Long timeSlotId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                timetableService.createTimetableDto(subjectAllocationId, facultyAllocationId, roomId, timeSlotId)
        );
    }

    @GetMapping
    public ResponseEntity<List<TimetableResponseDTO>> getAllTimetables() {
        return ResponseEntity.ok(timetableService.getAllTimetableDtos());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TimetableResponseDTO> getTimetableById(@PathVariable Long id) {
        return ResponseEntity.ok(timetableService.getTimetableDtoById(id));
    }

    @GetMapping("/section/{sectionId}")
    public ResponseEntity<List<TimetableResponseDTO>> getBySection(@PathVariable Long sectionId) {
        return ResponseEntity.ok(timetableService.getTimetablesBySectionDto(sectionId));
    }

    @GetMapping("/faculty/{facultyId}")
    public ResponseEntity<List<TimetableResponseDTO>> getByFaculty(@PathVariable Long facultyId) {
        return ResponseEntity.ok(timetableService.getTimetablesByFacultyDto(facultyId));
    }

    @GetMapping("/room/{roomId}")
    public ResponseEntity<List<TimetableResponseDTO>> getByRoom(@PathVariable Long roomId) {
        return ResponseEntity.ok(timetableService.getTimetablesByRoomDto(roomId));
    }

    @GetMapping("/time-slot/{timeSlotId}")
    public ResponseEntity<List<TimetableResponseDTO>> getByTimeSlot(@PathVariable Long timeSlotId) {
        return ResponseEntity.ok(timetableService.getTimetablesByTimeSlotDto(timeSlotId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TimetableResponseDTO> updateTimetable(
            @PathVariable Long id,
            @Valid @RequestBody TimetableUpdateRequestDTO request
    ) {
        return ResponseEntity.ok(timetableService.updateTimetable(id, request));
    }

    @PostMapping("/swap")
    public ResponseEntity<List<TimetableResponseDTO>> swapTimetables(
            @Valid @RequestBody TimetableSwapRequestDTO request
    ) {
        return ResponseEntity.ok(timetableService.swapTimetables(request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTimetable(@PathVariable Long id) {
        timetableService.deleteTimetable(id);
        return ResponseEntity.noContent().build();
    }
}
