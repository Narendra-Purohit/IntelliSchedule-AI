package com.intellischedule.timetable_service.controller;

import com.intellischedule.timetable_service.dto.AcademicDocumentIngestionDTO;
import com.intellischedule.timetable_service.dto.IngestionResultDTO;
import com.intellischedule.timetable_service.service.DocumentIngestionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
public class DocumentWebhookController {

    private final DocumentIngestionService ingestionService;

    public DocumentWebhookController(DocumentIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/document-intelligence")
    public ResponseEntity<IngestionResultDTO> handleExtractionWebhook(
            @RequestBody AcademicDocumentIngestionDTO payload,
            @RequestParam(required = false, defaultValue = "webhook-upload.pdf") String filename
    ) {
        IngestionResultDTO result = ingestionService.ingestAcademicDocument(payload, filename);
        return ResponseEntity.ok(result);
    }
}
