package com.intellischedule.timetable_service.constraint;

import com.intellischedule.timetable_service.entity.Timetable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class ConsecutiveLabSlotConstraint implements TimetableConstraint {

    @Override
    public String getConstraintName() {
        return "ConsecutiveLabSlots";
    }

    @Override
    public boolean isHardConstraint() {
        return false;
    }

    @Override
    public List<String> validate(List<Timetable> schedule) {
        List<String> warnings = new ArrayList<>();
        Map<String, List<Integer>> labPeriodsByGroup = new HashMap<>();

        for (Timetable t : schedule) {
            var subject = t.getSubjectAllocation() != null ? t.getSubjectAllocation().getSubject() : null;
            var ts = t.getTimeSlot();
            if (subject == null || ts == null) continue;
            boolean isLab = "LAB".equalsIgnoreCase(subject.getType())
                    || (subject.getPracticalHoursPerWeek() != null && subject.getPracticalHoursPerWeek() > 0);
            if (!isLab) continue;

            String key = t.getSubjectAllocation().getId() + ":" + ts.getDayOfWeek();
            labPeriodsByGroup.computeIfAbsent(key, k -> new ArrayList<>()).add(ts.getPeriod());
        }

        for (Map.Entry<String, List<Integer>> entry : labPeriodsByGroup.entrySet()) {
            List<Integer> periods = entry.getValue();
            if (periods.size() >= 2) {
                periods.sort(Integer::compareTo);
                for (int i = 1; i < periods.size(); i++) {
                    if (periods.get(i) != periods.get(i - 1) + 1) {
                        warnings.add("Lab sessions for " + entry.getKey() + " are not in consecutive periods");
                        break;
                    }
                }
            }
        }
        return warnings;
    }
}
