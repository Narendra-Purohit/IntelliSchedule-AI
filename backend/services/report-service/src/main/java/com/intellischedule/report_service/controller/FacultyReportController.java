package com.intellischedule.report_service.controller;

import com.intellischedule.report_service.client.TimetableServiceClient;
import com.intellischedule.report_service.dto.FacultyDTO;
import com.intellischedule.report_service.dto.TimetableDTO;
import com.intellischedule.report_service.excel.FacultyWorkloadExcelGenerator;
import com.intellischedule.report_service.pdf.FacultySchedulePdfGenerator;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/v1/reports/faculty")
public class FacultyReportController {

    private final TimetableServiceClient timetableClient;
    private final FacultySchedulePdfGenerator facultyPdfGenerator;
    private final FacultyWorkloadExcelGenerator facultyExcelGenerator;

    public FacultyReportController(
            TimetableServiceClient timetableClient,
            FacultySchedulePdfGenerator facultyPdfGenerator,
            FacultyWorkloadExcelGenerator facultyExcelGenerator
    ) {
        this.timetableClient = timetableClient;
        this.facultyPdfGenerator = facultyPdfGenerator;
        this.facultyExcelGenerator = facultyExcelGenerator;
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> downloadAllFacultyPdf() {
        List<TimetableDTO> all = timetableClient.fetchTimetableEntries();
        byte[] pdf = facultyPdfGenerator.generateFacultyPdf("All Faculty", all);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=faculty-workload.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> downloadAllFacultyExcel() {
        List<TimetableDTO> all = timetableClient.fetchTimetableEntries();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (TimetableDTO t : all) {
            String name = t.facultyName() != null ? t.facultyName() : "Unassigned";
            counts.merge(name, 1, Integer::sum);
        }
        AtomicLong idx = new AtomicLong(1);
        List<FacultyDTO> summary = counts.entrySet().stream()
                .map(e -> new FacultyDTO(idx.getAndIncrement(), e.getKey(), "-", "-", 20, e.getValue()))
                .toList();

        byte[] excel = facultyExcelGenerator.generateWorkloadReport(summary);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=faculty-workload.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }

    @GetMapping("/{facultyName}/pdf")
    public ResponseEntity<byte[]> downloadFacultySchedule(@PathVariable String facultyName) {
        List<TimetableDTO> all = timetableClient.fetchTimetableEntries();
        List<TimetableDTO> filtered = all.stream()
                .filter(t -> facultyName.equalsIgnoreCase(t.facultyName()))
                .toList();

        byte[] pdf = facultyPdfGenerator.generateFacultyPdf(facultyName, filtered);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=schedule_" + facultyName + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
