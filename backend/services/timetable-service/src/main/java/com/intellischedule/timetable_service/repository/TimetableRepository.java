package com.intellischedule.timetable_service.repository;

import com.intellischedule.timetable_service.entity.Timetable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TimetableRepository extends JpaRepository<Timetable, Long> {

    String BASE_FETCH_JOIN = """
            SELECT t FROM Timetable t
            JOIN FETCH t.subjectAllocation sa
            JOIN FETCH sa.subject sub
            JOIN FETCH sa.section sec
            JOIN FETCH sec.semester sem
            JOIN FETCH t.facultyAllocation fa
            JOIN FETCH fa.faculty fac
            JOIN FETCH t.room rm
            JOIN FETCH t.timeSlot ts
            """;

    @Query(BASE_FETCH_JOIN + " ORDER BY ts.dayOfWeek, ts.period, sec.sectionName")
    List<Timetable> findAllDetailed();

    @Query(BASE_FETCH_JOIN + " WHERE t.id = :id")
    Optional<Timetable> findByIdDetailed(@Param("id") Long id);

    @Query(BASE_FETCH_JOIN + " WHERE sec.id = :sectionId ORDER BY ts.dayOfWeek, ts.period")
    List<Timetable> findBySubjectAllocationSectionIdDetailed(@Param("sectionId") Long sectionId);

    @Query(BASE_FETCH_JOIN + " WHERE fac.id = :facultyId ORDER BY ts.dayOfWeek, ts.period")
    List<Timetable> findByFacultyAllocationFacultyIdDetailed(@Param("facultyId") Long facultyId);

    @Query(BASE_FETCH_JOIN + " WHERE rm.id = :roomId ORDER BY ts.dayOfWeek, ts.period")
    List<Timetable> findByRoomIdDetailed(@Param("roomId") Long roomId);

    @Query(BASE_FETCH_JOIN + " WHERE ts.id = :timeSlotId ORDER BY sec.sectionName")
    List<Timetable> findByTimeSlotIdDetailed(@Param("timeSlotId") Long timeSlotId);

    List<Timetable> findBySubjectAllocationSectionId(Long sectionId);

    List<Timetable> findByFacultyAllocationFacultyId(Long facultyId);

    List<Timetable> findByRoomId(Long roomId);

    List<Timetable> findByTimeSlotId(Long timeSlotId);

    boolean existsByFacultyAllocationFacultyIdAndTimeSlotId(Long facultyId, Long timeSlotId);

    boolean existsByRoomIdAndTimeSlotId(Long roomId, Long timeSlotId);

    boolean existsBySubjectAllocationSectionIdAndTimeSlotId(Long sectionId, Long timeSlotId);

    boolean existsByFacultyAllocationFacultyIdAndTimeSlotIdAndIdNot(Long facultyId, Long timeSlotId, Long id);

    boolean existsByRoomIdAndTimeSlotIdAndIdNot(Long roomId, Long timeSlotId, Long id);

    boolean existsBySubjectAllocationSectionIdAndTimeSlotIdAndIdNot(Long sectionId, Long timeSlotId, Long id);
}
