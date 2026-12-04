package com.intellischedule.timetable_service.constraint;

import com.intellischedule.timetable_service.entity.Timetable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class RoomCapacityConstraint implements TimetableConstraint {

    @Override
    public String getConstraintName() {
        return "RoomCapacity";
    }

    @Override
    public boolean isHardConstraint() {
        return false;
    }

    @Override
    public List<String> validate(List<Timetable> schedule) {
        List<String> warnings = new ArrayList<>();
        for (Timetable t : schedule) {
            var room = t.getRoom();
            var section = t.getSubjectAllocation() != null ? t.getSubjectAllocation().getSection() : null;
            if (room != null && section != null && room.getCapacity() != null && section.getStudentCount() != null) {
                if (room.getCapacity() < section.getStudentCount()) {
                    warnings.add(String.format("Room '%s' capacity (%d) is below section '%s' size (%d)",
                            room.getRoomNumber(), room.getCapacity(), section.getSectionName(), section.getStudentCount()));
                }
            }
        }
        return warnings;
    }
}
