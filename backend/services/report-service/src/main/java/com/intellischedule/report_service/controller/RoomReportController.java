package com.intellischedule.report_service.controller;

import com.intellischedule.report_service.client.TimetableServiceClient;
import com.intellischedule.report_service.dto.RoomUtilizationDTO;
import com.intellischedule.report_service.dto.TimetableDTO;
import com.intellischedule.report_service.excel.RoomUtilizationExcelGenerator;
import com.intellischedule.report_service.pdf.RoomMatrixPdfGenerator;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping({"/api/v1/reports/room", "/api/v1/reports/rooms"})
public class RoomReportController {

    private static final double WEEKLY_SLOTS_BASELINE = 30.0;

    private final TimetableServiceClient timetableClient;
    private final RoomMatrixPdfGenerator roomMatrixPdfGenerator;
    private final RoomUtilizationExcelGenerator roomExcelGenerator;

    public RoomReportController(
            TimetableServiceClient timetableClient,
            RoomMatrixPdfGenerator roomMatrixPdfGenerator,
            RoomUtilizationExcelGenerator roomExcelGenerator
    ) {
        this.timetableClient = timetableClient;
        this.roomMatrixPdfGenerator = roomMatrixPdfGenerator;
        this.roomExcelGenerator = roomExcelGenerator;
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> downloadAllRoomsPdf() {
        List<TimetableDTO> all = timetableClient.fetchTimetableEntries();
        byte[] pdf = roomMatrixPdfGenerator.generateRoomMatrix("All Rooms", all);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=room-utilization.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> downloadAllRoomsExcel() {
        List<TimetableDTO> all = timetableClient.fetchTimetableEntries();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (TimetableDTO t : all) {
            String rm = t.roomNumber() != null ? t.roomNumber() : "Unassigned";
            counts.merge(rm, 1, Integer::sum);
        }
        AtomicLong idx = new AtomicLong(1);
        List<RoomUtilizationDTO> summary = counts.entrySet().stream()
                .map(e -> new RoomUtilizationDTO(
                        idx.getAndIncrement(),
                        e.getKey(),
                        "-",
                        0,
                        e.getValue(),
                        Math.min(100.0, (e.getValue() / WEEKLY_SLOTS_BASELINE) * 100.0)
                ))
                .toList();

        byte[] excel = roomExcelGenerator.generateRoomUtilizationReport(summary);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=room-utilization.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }

    @GetMapping("/{roomNumber}/pdf")
    public ResponseEntity<byte[]> downloadRoomMatrix(@PathVariable String roomNumber) {
        List<TimetableDTO> all = timetableClient.fetchTimetableEntries();
        List<TimetableDTO> filtered = all.stream()
                .filter(t -> roomNumber.equalsIgnoreCase(t.roomNumber()))
                .toList();

        byte[] pdf = roomMatrixPdfGenerator.generateRoomMatrix(roomNumber, filtered);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=room_" + roomNumber + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
