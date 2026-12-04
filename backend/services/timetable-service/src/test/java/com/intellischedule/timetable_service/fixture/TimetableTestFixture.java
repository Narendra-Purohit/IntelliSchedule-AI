package com.intellischedule.timetable_service.fixture;

import com.intellischedule.timetable_service.entity.*;

public final class TimetableTestFixture {

    public static Faculty createFaculty(Long id, String name) {
        Faculty f = new Faculty();
        f.setId(id);
        f.setFacultyId("FAC-" + id);
        f.setName(name);
        f.setDepartment("CSE");
        f.setAvailableDays("Monday,Tuesday,Wednesday,Thursday,Friday");
        return f;
    }

    public static FacultyAllocation createFacultyAllocation(Faculty faculty) {
        FacultyAllocation fa = new FacultyAllocation();
        fa.setFaculty(faculty);
        return fa;
    }

    public static SubjectAllocation createSubjectAllocation(Section section) {
        SubjectAllocation sa = new SubjectAllocation();
        sa.setSection(section);
        return sa;
    }

    public static Room createRoom(Long id, String roomNum, int cap) {
        Room r = new Room();
        r.setId(id);
        r.setRoomNumber(roomNum);
        r.setRoomType("LECTURE");
        r.setCapacity(cap);
        return r;
    }

    public static TimeSlot createSlot(Long id, String day, String start, String end) {
        TimeSlot s = new TimeSlot();
        s.setId(id);
        s.setDayOfWeek(day);
        s.setStartTime(start);
        s.setEndTime(end);
        s.setPeriod(1);
        return s;
    }
}
