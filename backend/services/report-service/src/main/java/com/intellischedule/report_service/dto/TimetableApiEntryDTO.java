package com.intellischedule.report_service.dto;

public record TimetableApiEntryDTO(
        Long id,
        String dayOfWeek,
        TimeSlotSummary timeSlot,
        SubjectSummary subject,
        FacultySummary faculty,
        RoomSummary room,
        SectionSummary section
) {
    public record TimeSlotSummary(Long id, String dayOfWeek, String startTime, String endTime, Integer period) {}
    public record SubjectSummary(Long id, String code, String name, String type, Integer credits) {}
    public record FacultySummary(Long id, String facultyId, String name, String department) {}
    public record RoomSummary(Long id, String roomNumber, String roomType, Integer capacity) {}
    public record SectionSummary(Long id, String name, Integer studentCount, String semesterName) {}

    public TimetableDTO toFlatDto() {
        String slotStr = (timeSlot != null && timeSlot.startTime() != null && timeSlot.endTime() != null)
                ? timeSlot.startTime() + " - " + timeSlot.endTime()
                : "-";
        return new TimetableDTO(
                id,
                dayOfWeek != null ? dayOfWeek : (timeSlot != null ? timeSlot.dayOfWeek() : "-"),
                slotStr,
                subject != null ? subject.name() : "-",
                subject != null ? subject.code() : "-",
                faculty != null ? faculty.name() : "-",
                room != null ? room.roomNumber() : "-",
                section != null ? section.name() : "-",
                section != null && section.semesterName() != null ? section.semesterName() : "-"
        );
    }
}
