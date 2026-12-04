package com.intellischedule.timetable_service.dto;

import com.intellischedule.timetable_service.entity.Timetable;

public record TimetableResponseDTO(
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

    public static TimetableResponseDTO from(Timetable t) {
        var ts = t.getTimeSlot();
        var sa = t.getSubjectAllocation();
        var sub = sa.getSubject();
        var sec = sa.getSection();
        var sem = sec.getSemester();
        var fac = t.getFacultyAllocation().getFaculty();
        var rm = t.getRoom();

        return new TimetableResponseDTO(
                t.getId(),
                ts.getDayOfWeek(),
                new TimeSlotSummary(ts.getId(), ts.getDayOfWeek(), ts.getStartTime(), ts.getEndTime(), ts.getPeriod()),
                new SubjectSummary(sub.getId(), sub.getCode(), sub.getName(), sub.getType(), sub.getCredits()),
                new FacultySummary(fac.getId(), fac.getFacultyId(), fac.getName(), fac.getDepartment()),
                new RoomSummary(rm.getId(), rm.getRoomNumber(), rm.getRoomType(), rm.getCapacity()),
                new SectionSummary(sec.getId(), sec.getSectionName(), sec.getStudentCount(), sem != null ? sem.getName() : null)
        );
    }
}
