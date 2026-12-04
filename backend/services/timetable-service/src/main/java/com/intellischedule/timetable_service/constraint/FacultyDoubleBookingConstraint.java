package com.intellischedule.timetable_service.constraint;

import com.intellischedule.timetable_service.entity.Timetable;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class FacultyDoubleBookingConstraint implements TimetableConstraint {

    @Override
    public String getConstraintName() {
        return "FacultyDoubleBooking";
    }

    @Override
    public boolean isHardConstraint() {
        return true;
    }

    @Override
    public List<String> validate(List<Timetable> schedule) {
        List<String> violations = new ArrayList<>();
        Map<String, Timetable> seen = new HashMap<>();

        for (Timetable t : schedule) {
            var faculty = t.getFacultyAllocation() != null ? t.getFacultyAllocation().getFaculty() : null;
            var ts = t.getTimeSlot();
            if (faculty == null || ts == null) continue;
            String key = ts.getDayOfWeek() + ":" + ts.getId() + ":" + faculty.getId();
            if (seen.containsKey(key)) {
                violations.add(String.format("Faculty '%s' double-booked on %s at slot %s",
                        faculty.getName(), ts.getDayOfWeek(), ts.getStartTime()));
            } else {
                seen.put(key, t);
            }
        }
        return violations;
    }
}
