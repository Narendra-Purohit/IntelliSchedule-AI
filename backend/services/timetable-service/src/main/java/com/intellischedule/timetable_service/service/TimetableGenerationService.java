package com.intellischedule.timetable_service.service;

import com.intellischedule.timetable_service.dto.ConstraintEvaluationResult;
import com.intellischedule.timetable_service.entity.FacultyAllocation;
import com.intellischedule.timetable_service.entity.Room;
import com.intellischedule.timetable_service.entity.SubjectAllocation;
import com.intellischedule.timetable_service.entity.TimeSlot;
import com.intellischedule.timetable_service.entity.Timetable;
import com.intellischedule.timetable_service.repository.FacultyAllocationRepository;
import com.intellischedule.timetable_service.repository.RoomRepository;
import com.intellischedule.timetable_service.repository.SubjectAllocationRepository;
import com.intellischedule.timetable_service.repository.TimeSlotRepository;
import com.intellischedule.timetable_service.repository.TimetableRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class TimetableGenerationService {

    private static final Logger log = LoggerFactory.getLogger(TimetableGenerationService.class);

    private final SubjectAllocationRepository subjectAllocationRepository;
    private final FacultyAllocationRepository facultyAllocationRepository;
    private final RoomRepository roomRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final TimetableRepository timetableRepository;
    private final ScheduleQualityScorer qualityScorer;

    public TimetableGenerationService(
            SubjectAllocationRepository subjectAllocationRepository,
            FacultyAllocationRepository facultyAllocationRepository,
            RoomRepository roomRepository,
            TimeSlotRepository timeSlotRepository,
            TimetableRepository timetableRepository,
            ScheduleQualityScorer qualityScorer
    ) {
        this.subjectAllocationRepository = subjectAllocationRepository;
        this.facultyAllocationRepository = facultyAllocationRepository;
        this.roomRepository = roomRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.timetableRepository = timetableRepository;
        this.qualityScorer = qualityScorer;
    }

    @Transactional
    public List<Timetable> generateTimetable() {
        List<SubjectAllocation> subjectAllocations = subjectAllocationRepository.findAll();
        return generateForAllocations(subjectAllocations);
    }

    @Transactional
    public List<Timetable> generateTimetableForCohort(Long programId, Long semesterId) {
        List<SubjectAllocation> cohortAllocations = subjectAllocationRepository.findAll().stream()
                .filter(sa -> sa.getSection() != null
                        && sa.getSection().getSemester() != null
                        && semesterId.equals(sa.getSection().getSemester().getId())
                        && sa.getSection().getSemester().getProgram() != null
                        && programId.equals(sa.getSection().getSemester().getProgram().getId()))
                .toList();

        if (cohortAllocations.isEmpty()) {
            return generateTimetable();
        }
        return generateForAllocations(cohortAllocations);
    }

    private List<Timetable> generateForAllocations(List<SubjectAllocation> subjectAllocations) {
        List<FacultyAllocation> facultyAllocations = facultyAllocationRepository.findAll();
        List<Room> rooms = roomRepository.findAll().stream()
                .sorted(Comparator.comparingInt(Room::getCapacity))
                .toList();
        List<TimeSlot> timeSlots = timeSlotRepository.findAll().stream()
                .filter(ts -> !isBreakSlot(ts))
                .sorted(Comparator.comparingInt((TimeSlot ts) -> dayOrder(ts.getDayOfWeek()))
                        .thenComparingInt(ts -> toMinutes24h(ts.getStartTime()))
                        .thenComparing(TimeSlot::getPeriod))
                .toList();

        // Preload existing schedule into in-memory occupancy sets to eliminate N+1 DB queries
        List<Timetable> existing = timetableRepository.findAllDetailed();
        Set<String> facultyBusy = new HashSet<>();
        Set<String> sectionBusy = new HashSet<>();
        Set<String> roomBusy = new HashSet<>();
        Set<String> subjectSlotBooked = new HashSet<>();
        Map<String, Integer> facultyDailyHours = new HashMap<>();
        Map<String, Integer> sectionDailyHours = new HashMap<>();
        Map<String, Integer> subjectDailyHours = new HashMap<>();
        Map<Long, Integer> existingSubjectHours = new HashMap<>();

        for (Timetable t : existing) {
            Long tsId = t.getTimeSlot().getId();
            String day = normalizeDay(t.getTimeSlot().getDayOfWeek());
            Long facId = t.getFacultyAllocation().getFaculty().getId();
            Long secId = t.getSubjectAllocation().getSection().getId();
            Long saId = t.getSubjectAllocation().getId();
            facultyBusy.add(facId + ":" + tsId);
            sectionBusy.add(secId + ":" + tsId);
            roomBusy.add(t.getRoom().getId() + ":" + tsId);
            subjectSlotBooked.add(saId + ":" + tsId);
            facultyDailyHours.merge(facId + ":" + day, 1, Integer::sum);
            sectionDailyHours.merge(secId + ":" + day, 1, Integer::sum);
            subjectDailyHours.merge(saId + ":" + day, 1, Integer::sum);
            existingSubjectHours.merge(saId, 1, Integer::sum);
        }

        List<Timetable> toSave = new ArrayList<>();

        for (SubjectAllocation subjectAllocation : subjectAllocations) {
            FacultyAllocation facultyAllocation = findFacultyAllocation(subjectAllocation, facultyAllocations);
            if (facultyAllocation == null) {
                continue;
            }

            int requiredHours = getRequiredHours(subjectAllocation);
            Long facultyId = facultyAllocation.getFaculty().getId();
            Long sectionId = subjectAllocation.getSection().getId();
            Long saId = subjectAllocation.getId();
            int generatedHours = existingSubjectHours.getOrDefault(saId, 0);
            boolean isLabSubject = isLabSubject(subjectAllocation);

            // Schedule 2-hour consecutive lab blocks first when a lab needs >= 2 hours
            if (isLabSubject && (requiredHours - generatedHours) >= 2) {
                generatedHours += scheduleConsecutiveLabBlocks(
                        subjectAllocation, facultyAllocation, requiredHours - generatedHours,
                        timeSlots, rooms, facultyBusy, sectionBusy, roomBusy, subjectSlotBooked,
                        facultyDailyHours, sectionDailyHours, subjectDailyHours, toSave
                );
            }

            // Spread remaining hours across different days, respecting max 4 classes/day per faculty
            while (generatedHours < requiredHours) {
                List<TimeSlot> orderedSlots = timeSlots.stream()
                        .sorted(Comparator
                                .comparingInt((TimeSlot ts) -> facultyDailyHours.getOrDefault(facultyId + ":" + normalizeDay(ts.getDayOfWeek()), 0) >= 4 ? 1 : 0)
                                .thenComparingInt(ts -> subjectDailyHours.getOrDefault(saId + ":" + normalizeDay(ts.getDayOfWeek()), 0))
                                .thenComparingInt(ts -> sectionDailyHours.getOrDefault(sectionId + ":" + normalizeDay(ts.getDayOfWeek()), 0))
                                .thenComparingInt(ts -> facultyDailyHours.getOrDefault(facultyId + ":" + normalizeDay(ts.getDayOfWeek()), 0))
                                .thenComparingInt(ts -> dayOrder(ts.getDayOfWeek()))
                                .thenComparing(TimeSlot::getPeriod))
                        .toList();

                boolean placed = false;
                for (TimeSlot timeSlot : orderedSlots) {
                    Long tsId = timeSlot.getId();
                    String day = normalizeDay(timeSlot.getDayOfWeek());

                    if (subjectSlotBooked.contains(saId + ":" + tsId)) continue;
                    if (facultyBusy.contains(facultyId + ":" + tsId)) continue;
                    if (sectionBusy.contains(sectionId + ":" + tsId)) continue;
                    if (!isFacultyAvailable(facultyAllocation, timeSlot)) continue;

                    Room room = findBestAvailableRoom(subjectAllocation, tsId, rooms, roomBusy);
                    if (room == null) continue;

                    Timetable entry = new Timetable();
                    entry.setSubjectAllocation(subjectAllocation);
                    entry.setFacultyAllocation(facultyAllocation);
                    entry.setRoom(room);
                    entry.setTimeSlot(timeSlot);
                    toSave.add(entry);

                    facultyBusy.add(facultyId + ":" + tsId);
                    sectionBusy.add(sectionId + ":" + tsId);
                    roomBusy.add(room.getId() + ":" + tsId);
                    subjectSlotBooked.add(saId + ":" + tsId);
                    facultyDailyHours.merge(facultyId + ":" + day, 1, Integer::sum);
                    sectionDailyHours.merge(sectionId + ":" + day, 1, Integer::sum);
                    subjectDailyHours.merge(saId + ":" + day, 1, Integer::sum);
                    generatedHours++;
                    placed = true;
                    break;
                }
                if (!placed) {
                    break;
                }
            }
        }

        List<Timetable> saved = timetableRepository.saveAll(toSave);

        List<Timetable> fullSchedule = new ArrayList<>(existing);
        fullSchedule.addAll(saved);
        ConstraintEvaluationResult audit = qualityScorer.evaluate(fullSchedule);
        log.info("Generated {} new timetable entries. Fitness={}, hardViolations={}, softWarnings={}",
                saved.size(), audit.fitnessScore(), audit.hardViolations(), audit.softWarnings());

        return saved;
    }

    private int getRequiredHours(SubjectAllocation subjectAllocation) {
        if (subjectAllocation == null || subjectAllocation.getSubject() == null) {
            return 1;
        }
        int total = 0;
        Integer lec = subjectAllocation.getSubject().getLectureHoursPerWeek();
        Integer prac = subjectAllocation.getSubject().getPracticalHoursPerWeek();
        Integer tut = subjectAllocation.getSubject().getTutorialHoursPerWeek();
        if (lec != null && lec > 0) total += lec;
        if (prac != null && prac > 0) total += prac;
        if (tut != null && tut > 0) total += tut;
        return total > 0 ? total : 1;
    }

    private FacultyAllocation findFacultyAllocation(
            SubjectAllocation subjectAllocation,
            List<FacultyAllocation> facultyAllocations
    ) {
        if (subjectAllocation == null || subjectAllocation.getId() == null || facultyAllocations == null) {
            return null;
        }
        for (FacultyAllocation allocation : facultyAllocations) {
            if (allocation != null && allocation.getSubjectAllocation() != null
                    && subjectAllocation.getId().equals(allocation.getSubjectAllocation().getId())) {
                return allocation;
            }
        }
        return null;
    }

    private Room findBestAvailableRoom(
            SubjectAllocation subjectAllocation,
            Long timeSlotId,
            List<Room> sortedRooms,
            Set<String> roomBusy
    ) {
        Integer studentCount = subjectAllocation.getSection() != null
                ? subjectAllocation.getSection().getStudentCount() : null;
        String subjectType = subjectAllocation.getSubject() != null
                ? subjectAllocation.getSubject().getType() : null;
        for (Room room : sortedRooms) {
            if (room == null) continue;
            if (studentCount != null && room.getCapacity() < studentCount) continue;
            if (!isRoomTypeCompatible(subjectType, room.getRoomType())) continue;
            if (roomBusy.contains(room.getId() + ":" + timeSlotId)) continue;
            return room;
        }
        return null;
    }

    private boolean isRoomTypeCompatible(String subjectType, String roomType) {
        if (subjectType == null || roomType == null) return true;
        String sub = subjectType.trim().toUpperCase();
        String rm = roomType.trim().toUpperCase();
        return switch (sub) {
            case "LAB", "PRACTICAL" -> rm.equals("LAB") || rm.equals("PRACTICAL");
            case "THEORY", "LECTURE", "TUTORIAL" -> rm.equals("CLASSROOM") || rm.equals("LECTURE") || rm.equals("THEORY");
            default -> true;
        };
    }

    private boolean isFacultyAvailable(FacultyAllocation facultyAllocation, TimeSlot timeSlot) {
        String availableDays = facultyAllocation.getFaculty().getAvailableDays();
        if (availableDays != null && !availableDays.isBlank() && !isDayAvailable(availableDays, timeSlot.getDayOfWeek())) {
            return false;
        }
        String unavailableSlots = facultyAllocation.getFaculty().getUnavailableSlots();
        if (unavailableSlots != null && !unavailableSlots.isBlank() && isUnavailableSlot(unavailableSlots, timeSlot)) {
            return false;
        }
        return true;
    }

    private boolean isDayAvailable(String availableDays, String dayOfWeek) {
        if (availableDays == null || dayOfWeek == null) return false;
        String target = normalizeDay(dayOfWeek);
        for (String day : availableDays.split(",")) {
            if (normalizeDay(day).equals(target)) return true;
        }
        return false;
    }

    private boolean isUnavailableSlot(String unavailableSlots, TimeSlot timeSlot) {
        if (timeSlot.getDayOfWeek() == null) return false;
        String targetDay = normalizeDay(timeSlot.getDayOfWeek());
        String start = timeSlot.getStartTime() != null ? timeSlot.getStartTime().toLowerCase() : "";
        String end = timeSlot.getEndTime() != null ? timeSlot.getEndTime().toLowerCase() : "";

        for (String entry : unavailableSlots.split(",")) {
            String lower = entry.trim().toLowerCase();
            if (!lower.startsWith(targetDay.substring(0, Math.min(3, targetDay.length())))) continue;
            if ((!start.isEmpty() && lower.contains(start)) || (!end.isEmpty() && lower.contains(end))) {
                return true;
            }
        }
        return false;
    }

    private boolean isLabSubject(SubjectAllocation sa) {
        if (sa.getSubject() == null) return false;
        String t = sa.getSubject().getType();
        return t != null && (t.trim().equalsIgnoreCase("LAB") || t.trim().equalsIgnoreCase("PRACTICAL"));
    }

    private int scheduleConsecutiveLabBlocks(
            SubjectAllocation subjectAllocation,
            FacultyAllocation facultyAllocation,
            int remainingHours,
            List<TimeSlot> timeSlots,
            List<Room> rooms,
            Set<String> facultyBusy,
            Set<String> sectionBusy,
            Set<String> roomBusy,
            Set<String> subjectSlotBooked,
            Map<String, Integer> facultyDailyHours,
            Map<String, Integer> sectionDailyHours,
            Map<String, Integer> subjectDailyHours,
            List<Timetable> toSave
    ) {
        int added = 0;
        Long facultyId = facultyAllocation.getFaculty().getId();
        Long sectionId = subjectAllocation.getSection().getId();
        Long saId = subjectAllocation.getId();

        while (remainingHours - added >= 2) {
            boolean placedPair = false;
            for (int i = 0; i < timeSlots.size() - 1; i++) {
                TimeSlot first = timeSlots.get(i);
                TimeSlot second = timeSlots.get(i + 1);
                String day = normalizeDay(first.getDayOfWeek());
                if (!day.equals(normalizeDay(second.getDayOfWeek()))) continue;
                if (second.getPeriod() != first.getPeriod() + 1) continue;
                if (subjectDailyHours.getOrDefault(saId + ":" + day, 0) > 0) continue;
                if (facultyDailyHours.getOrDefault(facultyId + ":" + day, 0) + 2 > 4) continue;
                if (!isFacultyAvailable(facultyAllocation, first) || !isFacultyAvailable(facultyAllocation, second)) continue;

                Long ts1 = first.getId(), ts2 = second.getId();
                if (facultyBusy.contains(facultyId + ":" + ts1) || facultyBusy.contains(facultyId + ":" + ts2)) continue;
                if (sectionBusy.contains(sectionId + ":" + ts1) || sectionBusy.contains(sectionId + ":" + ts2)) continue;
                if (subjectSlotBooked.contains(saId + ":" + ts1) || subjectSlotBooked.contains(saId + ":" + ts2)) continue;

                Room chosenRoom = null;
                Integer studentCount = subjectAllocation.getSection() != null ? subjectAllocation.getSection().getStudentCount() : null;
                String subjectType = subjectAllocation.getSubject() != null ? subjectAllocation.getSubject().getType() : null;
                for (Room r : rooms) {
                    if (r == null) continue;
                    if (studentCount != null && r.getCapacity() < studentCount) continue;
                    if (!isRoomTypeCompatible(subjectType, r.getRoomType())) continue;
                    if (roomBusy.contains(r.getId() + ":" + ts1) || roomBusy.contains(r.getId() + ":" + ts2)) continue;
                    chosenRoom = r;
                    break;
                }
                if (chosenRoom == null) continue;

                for (TimeSlot ts : List.of(first, second)) {
                    Timetable entry = new Timetable();
                    entry.setSubjectAllocation(subjectAllocation);
                    entry.setFacultyAllocation(facultyAllocation);
                    entry.setRoom(chosenRoom);
                    entry.setTimeSlot(ts);
                    toSave.add(entry);
                    facultyBusy.add(facultyId + ":" + ts.getId());
                    sectionBusy.add(sectionId + ":" + ts.getId());
                    roomBusy.add(chosenRoom.getId() + ":" + ts.getId());
                    subjectSlotBooked.add(saId + ":" + ts.getId());
                    facultyDailyHours.merge(facultyId + ":" + day, 1, Integer::sum);
                    sectionDailyHours.merge(sectionId + ":" + day, 1, Integer::sum);
                    subjectDailyHours.merge(saId + ":" + day, 1, Integer::sum);
                }
                added += 2;
                placedPair = true;
                break;
            }
            if (!placedPair) break;
        }
        return added;
    }

    private boolean isBreakSlot(TimeSlot ts) {
        if (ts == null || ts.getStartTime() == null) return false;
        int startMins = toMinutes24h(ts.getStartTime());
        return startMins >= 13 * 60 && startMins < 14 * 60;
    }

    private int toMinutes24h(String timeStr) {
        if (timeStr == null || timeStr.isBlank()) return 0;
        String[] parts = timeStr.trim().split(":");
        try {
            int h = Integer.parseInt(parts[0].replaceAll("\\D+", ""));
            int m = parts.length > 1 ? Integer.parseInt(parts[1].replaceAll("\\D+", "")) : 0;
            // Academic schedule hours 1..7 represent afternoon 13:00..19:00
            if (h >= 1 && h <= 7) h += 12;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int dayOrder(String day) {
        return switch (normalizeDay(day)) {
            case "monday" -> 1;
            case "tuesday" -> 2;
            case "wednesday" -> 3;
            case "thursday" -> 4;
            case "friday" -> 5;
            case "saturday" -> 6;
            case "sunday" -> 7;
            default -> 99;
        };
    }

    private String normalizeDay(String day) {
        if (day == null) return "";
        return switch (day.trim().toLowerCase()) {
            case "mon", "monday" -> "monday";
            case "tue", "tues", "tuesday" -> "tuesday";
            case "wed", "wednesday" -> "wednesday";
            case "thu", "thur", "thurs", "thursday" -> "thursday";
            case "fri", "friday" -> "friday";
            case "sat", "saturday" -> "saturday";
            case "sun", "sunday" -> "sunday";
            default -> day.trim().toLowerCase();
        };
    }
}
