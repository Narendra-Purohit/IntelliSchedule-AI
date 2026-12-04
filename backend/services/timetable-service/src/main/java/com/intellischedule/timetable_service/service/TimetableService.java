package com.intellischedule.timetable_service.service;

import com.intellischedule.timetable_service.dto.TimetableResponseDTO;
import com.intellischedule.timetable_service.dto.TimetableSwapRequestDTO;
import com.intellischedule.timetable_service.dto.TimetableUpdateRequestDTO;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TimetableService {

    private final TimetableRepository timetableRepository;
    private final SubjectAllocationRepository subjectAllocationRepository;
    private final FacultyAllocationRepository facultyAllocationRepository;
    private final RoomRepository roomRepository;
    private final TimeSlotRepository timeSlotRepository;

    public TimetableService(
            TimetableRepository timetableRepository,
            SubjectAllocationRepository subjectAllocationRepository,
            FacultyAllocationRepository facultyAllocationRepository,
            RoomRepository roomRepository,
            TimeSlotRepository timeSlotRepository
    ) {
        this.timetableRepository = timetableRepository;
        this.subjectAllocationRepository = subjectAllocationRepository;
        this.facultyAllocationRepository = facultyAllocationRepository;
        this.roomRepository = roomRepository;
        this.timeSlotRepository = timeSlotRepository;
    }

    // CREATE
    public Timetable createTimetable(
            Long subjectAllocationId,
            Long facultyAllocationId,
            Long roomId,
            Long timeSlotId
    ) {

        SubjectAllocation subjectAllocation =
                subjectAllocationRepository.findById(subjectAllocationId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Subject allocation not found: "
                                                + subjectAllocationId
                                )
                        );

        FacultyAllocation facultyAllocation =
                facultyAllocationRepository.findById(facultyAllocationId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Faculty allocation not found: "
                                                + facultyAllocationId
                                )
                        );

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Room not found: " + roomId
                        )
                );

        TimeSlot timeSlot = timeSlotRepository.findById(timeSlotId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Time slot not found: " + timeSlotId
                        )
                );

        // Make sure faculty allocation belongs to the same subject allocation
        if (!facultyAllocation.getSubjectAllocation()
                .getId()
                .equals(subjectAllocationId)) {

            throw new IllegalArgumentException(
                    "Faculty allocation does not belong to the subject allocation"
            );
        }

        Long facultyId =
                facultyAllocation.getFaculty().getId();

        Long sectionId =
                subjectAllocation.getSection().getId();

        // Faculty clash
        if (timetableRepository
                .existsByFacultyAllocationFacultyIdAndTimeSlotId(
                        facultyId,
                        timeSlotId
                )) {

            throw new IllegalArgumentException(
                    "Faculty already has a timetable entry in this time slot"
            );
        }

        // Room clash
        if (timetableRepository
                .existsByRoomIdAndTimeSlotId(
                        roomId,
                        timeSlotId
                )) {

            throw new IllegalArgumentException(
                    "Room already has a timetable entry in this time slot"
            );
        }

        // Section clash
        if (timetableRepository
                .existsBySubjectAllocationSectionIdAndTimeSlotId(
                        sectionId,
                        timeSlotId
                )) {

            throw new IllegalArgumentException(
                    "Section already has a timetable entry in this time slot"
            );
        }

        // Room capacity check
        Integer studentCount =
                subjectAllocation
                        .getSection()
                        .getStudentCount();

        if (studentCount != null
                && room.getCapacity() < studentCount) {

            throw new IllegalArgumentException(
                    "Room capacity is not enough for the section"
            );
        }

        // Faculty availability check
        String availableDays =
                facultyAllocation
                        .getFaculty()
                        .getAvailableDays();

        if (availableDays != null
                && !availableDays.isBlank()
                && !isDayAvailable(
                        availableDays,
                        timeSlot.getDayOfWeek()
                )) {

            throw new IllegalArgumentException(
                    "Faculty is not available on "
                            + timeSlot.getDayOfWeek()
            );
        }

        // Faculty unavailable slot check
        String unavailableSlots =
                facultyAllocation
                        .getFaculty()
                        .getUnavailableSlots();

        if (unavailableSlots != null
                && !unavailableSlots.isBlank()
                && isUnavailableSlot(
                        unavailableSlots,
                        timeSlot
                )) {

            throw new IllegalArgumentException(
                    "Faculty is unavailable during this time slot"
            );
        }

        Timetable timetable = new Timetable();

        timetable.setSubjectAllocation(subjectAllocation);
        timetable.setFacultyAllocation(facultyAllocation);
        timetable.setRoom(room);
        timetable.setTimeSlot(timeSlot);

        return timetableRepository.save(timetable);
    }

    // CREATE DTO
    @Transactional
    public TimetableResponseDTO createTimetableDto(
            Long subjectAllocationId,
            Long facultyAllocationId,
            Long roomId,
            Long timeSlotId
    ) {
        Timetable saved = createTimetable(subjectAllocationId, facultyAllocationId, roomId, timeSlotId);
        return getTimetableDtoById(saved.getId());
    }

    // GET ALL
    public List<Timetable> getAllTimetables() {
        return timetableRepository.findAllDetailed();
    }

    @Transactional(readOnly = true)
    public List<TimetableResponseDTO> getAllTimetableDtos() {
        return timetableRepository.findAllDetailed().stream()
                .map(TimetableResponseDTO::from)
                .toList();
    }

    // GET BY ID
    public Timetable getTimetableById(Long id) {
        return timetableRepository.findByIdDetailed(id)
                .orElseThrow(() -> new RuntimeException("Timetable not found: " + id));
    }

    @Transactional(readOnly = true)
    public TimetableResponseDTO getTimetableDtoById(Long id) {
        return TimetableResponseDTO.from(getTimetableById(id));
    }

    // GET BY SECTION
    public List<Timetable> getTimetablesBySection(Long sectionId) {
        return timetableRepository.findBySubjectAllocationSectionIdDetailed(sectionId);
    }

    @Transactional(readOnly = true)
    public List<TimetableResponseDTO> getTimetablesBySectionDto(Long sectionId) {
        return timetableRepository.findBySubjectAllocationSectionIdDetailed(sectionId).stream()
                .map(TimetableResponseDTO::from)
                .toList();
    }

    // GET BY FACULTY
    public List<Timetable> getTimetablesByFaculty(Long facultyId) {
        return timetableRepository.findByFacultyAllocationFacultyIdDetailed(facultyId);
    }

    @Transactional(readOnly = true)
    public List<TimetableResponseDTO> getTimetablesByFacultyDto(Long facultyId) {
        return timetableRepository.findByFacultyAllocationFacultyIdDetailed(facultyId).stream()
                .map(TimetableResponseDTO::from)
                .toList();
    }

    // GET BY ROOM
    public List<Timetable> getTimetablesByRoom(Long roomId) {
        return timetableRepository.findByRoomIdDetailed(roomId);
    }

    @Transactional(readOnly = true)
    public List<TimetableResponseDTO> getTimetablesByRoomDto(Long roomId) {
        return timetableRepository.findByRoomIdDetailed(roomId).stream()
                .map(TimetableResponseDTO::from)
                .toList();
    }

    // GET BY TIME SLOT
    public List<Timetable> getTimetablesByTimeSlot(Long timeSlotId) {
        return timetableRepository.findByTimeSlotIdDetailed(timeSlotId);
    }

    @Transactional(readOnly = true)
    public List<TimetableResponseDTO> getTimetablesByTimeSlotDto(Long timeSlotId) {
        return timetableRepository.findByTimeSlotIdDetailed(timeSlotId).stream()
                .map(TimetableResponseDTO::from)
                .toList();
    }

    // UPDATE
    @Transactional
    public TimetableResponseDTO updateTimetable(Long id, TimetableUpdateRequestDTO req) {
        Timetable existing = getTimetableById(id);

        TimeSlot newSlot = timeSlotRepository.findById(req.timeSlotId())
                .orElseThrow(() -> new RuntimeException("Time slot not found: " + req.timeSlotId()));
        Room newRoom = roomRepository.findById(req.roomId())
                .orElseThrow(() -> new RuntimeException("Room not found: " + req.roomId()));
        FacultyAllocation newFacAlloc = req.facultyAllocationId() != null
                ? facultyAllocationRepository.findById(req.facultyAllocationId())
                        .orElseThrow(() -> new RuntimeException("Faculty allocation not found: " + req.facultyAllocationId()))
                : existing.getFacultyAllocation();

        Long facultyId = newFacAlloc.getFaculty().getId();
        Long sectionId = existing.getSubjectAllocation().getSection().getId();

        if (timetableRepository.existsByFacultyAllocationFacultyIdAndTimeSlotIdAndIdNot(facultyId, newSlot.getId(), id)) {
            throw new IllegalStateException("Faculty conflict: already scheduled in this time slot");
        }
        if (timetableRepository.existsByRoomIdAndTimeSlotIdAndIdNot(newRoom.getId(), newSlot.getId(), id)) {
            throw new IllegalStateException("Room conflict: " + newRoom.getRoomNumber() + " is already occupied in this time slot");
        }
        if (timetableRepository.existsBySubjectAllocationSectionIdAndTimeSlotIdAndIdNot(sectionId, newSlot.getId(), id)) {
            throw new IllegalStateException("Section conflict: section already has a class in this time slot");
        }

        Integer studentCount = existing.getSubjectAllocation().getSection().getStudentCount();
        if (studentCount != null && newRoom.getCapacity() < studentCount) {
            throw new IllegalArgumentException("Room capacity (" + newRoom.getCapacity() + ") is less than section size (" + studentCount + ")");
        }

        validateFacultyAvailability(newFacAlloc, newSlot);

        existing.setTimeSlot(newSlot);
        existing.setRoom(newRoom);
        existing.setFacultyAllocation(newFacAlloc);
        timetableRepository.save(existing);

        return getTimetableDtoById(id);
    }

    // ATOMIC SWAP
    @Transactional
    public List<TimetableResponseDTO> swapTimetables(TimetableSwapRequestDTO req) {
        if (req.firstTimetableId().equals(req.secondTimetableId())) {
            throw new IllegalArgumentException("Cannot swap a timetable entry with itself");
        }

        Timetable first = getTimetableById(req.firstTimetableId());
        Timetable second = getTimetableById(req.secondTimetableId());

        TimeSlot slotA = first.getTimeSlot();
        TimeSlot slotB = second.getTimeSlot();
        Room roomA = first.getRoom();
        Room roomB = second.getRoom();

        validateFacultyAvailability(first.getFacultyAllocation(), slotB);
        validateFacultyAvailability(second.getFacultyAllocation(), slotA);

        Integer countA = first.getSubjectAllocation().getSection().getStudentCount();
        Integer countB = second.getSubjectAllocation().getSection().getStudentCount();
        if (countA != null && roomB.getCapacity() < countA) {
            throw new IllegalArgumentException("Target room " + roomB.getRoomNumber() + " is too small for " + first.getSubjectAllocation().getSection().getSectionName());
        }
        if (countB != null && roomA.getCapacity() < countB) {
            throw new IllegalArgumentException("Target room " + roomA.getRoomNumber() + " is too small for " + second.getSubjectAllocation().getSection().getSectionName());
        }

        Long facA = first.getFacultyAllocation().getFaculty().getId();
        Long facB = second.getFacultyAllocation().getFaculty().getId();
        Long secA = first.getSubjectAllocation().getSection().getId();
        Long secB = second.getSubjectAllocation().getSection().getId();

        // Check conflicts against all entries OTHER than the two being swapped
        if (!facA.equals(facB)) {
            if (timetableRepository.existsByFacultyAllocationFacultyIdAndTimeSlotIdAndIdNot(facA, slotB.getId(), second.getId())) {
                throw new IllegalStateException("Faculty conflict for " + first.getFacultyAllocation().getFaculty().getName() + " at target slot");
            }
            if (timetableRepository.existsByFacultyAllocationFacultyIdAndTimeSlotIdAndIdNot(facB, slotA.getId(), first.getId())) {
                throw new IllegalStateException("Faculty conflict for " + second.getFacultyAllocation().getFaculty().getName() + " at target slot");
            }
        }
        if (!secA.equals(secB)) {
            if (timetableRepository.existsBySubjectAllocationSectionIdAndTimeSlotIdAndIdNot(secA, slotB.getId(), second.getId())) {
                throw new IllegalStateException("Section conflict for " + first.getSubjectAllocation().getSection().getSectionName() + " at target slot");
            }
            if (timetableRepository.existsBySubjectAllocationSectionIdAndTimeSlotIdAndIdNot(secB, slotA.getId(), first.getId())) {
                throw new IllegalStateException("Section conflict for " + second.getSubjectAllocation().getSection().getSectionName() + " at target slot");
            }
        }

        // If both entries are for the same subjectAllocation, their (subjectAllocation, timeSlot) pairs
        // are already identical after swapping timeSlots — swapping rooms only avoids uk_timetable_subject_time
        if (first.getSubjectAllocation().getId().equals(second.getSubjectAllocation().getId())) {
            first.setRoom(roomB);
            second.setRoom(roomA);
        } else {
            first.setTimeSlot(slotB);
            first.setRoom(roomB);
            second.setTimeSlot(slotA);
            second.setRoom(roomA);
        }

        timetableRepository.saveAndFlush(first);
        timetableRepository.saveAndFlush(second);

        return List.of(getTimetableDtoById(first.getId()), getTimetableDtoById(second.getId()));
    }

    private void validateFacultyAvailability(FacultyAllocation facultyAllocation, TimeSlot timeSlot) {
        String availableDays = facultyAllocation.getFaculty().getAvailableDays();
        if (availableDays != null && !availableDays.isBlank() && !isDayAvailable(availableDays, timeSlot.getDayOfWeek())) {
            throw new IllegalArgumentException(facultyAllocation.getFaculty().getName() + " is not available on " + timeSlot.getDayOfWeek());
        }
        String unavailableSlots = facultyAllocation.getFaculty().getUnavailableSlots();
        if (unavailableSlots != null && !unavailableSlots.isBlank() && isUnavailableSlot(unavailableSlots, timeSlot)) {
            throw new IllegalArgumentException(facultyAllocation.getFaculty().getName() + " is unavailable during this time slot");
        }
    }

    // DELETE
    public void deleteTimetable(Long id) {

        Timetable timetable = getTimetableById(id);

        timetableRepository.delete(timetable);
    }

    private boolean isDayAvailable(
        String availableDays,
        String dayOfWeek
) {

    if (availableDays == null || dayOfWeek == null) {
        return false;
    }

    String targetDay = normalizeDay(dayOfWeek);

    String[] days = availableDays.split(",");

    for (String day : days) {

        if (normalizeDay(day).equals(targetDay)) {
            return true;
        }
    }

    return false;
}

private String normalizeDay(String day) {

    if (day == null) {
        return "";
    }

    String value = day.trim().toLowerCase();

    return switch (value) {
        case "mon", "monday" -> "monday";
        case "tue", "tues", "tuesday" -> "tuesday";
        case "wed", "wednesday" -> "wednesday";
        case "thu", "thur", "thurs", "thursday" -> "thursday";
        case "fri", "friday" -> "friday";
        case "sat", "saturday" -> "saturday";
        case "sun", "sunday" -> "sunday";
        default -> value;
    };
}

    private boolean isUnavailableSlot(
            String unavailableSlots,
            TimeSlot timeSlot
    ) {

        if (timeSlot.getDayOfWeek() == null) {
            return false;
        }

        String targetDay =
                timeSlot.getDayOfWeek()
                        .trim()
                        .toLowerCase();

        String targetStart =
                timeSlot.getStartTime();

        String targetEnd =
                timeSlot.getEndTime();

        String[] entries =
                unavailableSlots.split(",");

        for (String entry : entries) {

            String value = entry.trim();

            String lowerValue =
                    value.toLowerCase();

            if (!lowerValue.startsWith(targetDay)) {
                continue;
            }

            if (targetStart != null
                    && lowerValue.contains(
                            targetStart.toLowerCase()
                    )) {

                return true;
            }

            if (targetEnd != null
                    && lowerValue.contains(
                            targetEnd.toLowerCase()
                    )) {

                return true;
            }
        }

        return false;
    }
}