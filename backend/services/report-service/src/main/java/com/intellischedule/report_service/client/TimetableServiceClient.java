package com.intellischedule.report_service.client;

import com.intellischedule.report_service.dto.TimetableApiEntryDTO;
import com.intellischedule.report_service.dto.TimetableDTO;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Collections;
import java.util.List;

@Component
public class TimetableServiceClient {

    private final WebClient timetableWebClient;

    public TimetableServiceClient(WebClient timetableWebClient) {
        this.timetableWebClient = timetableWebClient;
    }

    public List<TimetableDTO> fetchTimetableEntries() {
        List<TimetableApiEntryDTO> entries = timetableWebClient.get()
                .uri("/api/v1/timetables")
                .retrieve()
                .bodyToFlux(TimetableApiEntryDTO.class)
                .collectList()
                .block();

        if (entries == null) {
            return Collections.emptyList();
        }
        return entries.stream().map(TimetableApiEntryDTO::toFlatDto).toList();
    }
}
