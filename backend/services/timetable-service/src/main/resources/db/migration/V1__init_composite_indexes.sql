-- Composite indexes for fast collision detection and lookups
-- Schema: intelligent_timetable

CREATE INDEX idx_tt_slot_room ON timetables (time_slot_id, room_id);
CREATE INDEX idx_tt_slot_subject_alloc ON timetables (time_slot_id, subject_allocation_id);
CREATE INDEX idx_tt_slot_faculty_alloc ON timetables (time_slot_id, faculty_allocation_id);
CREATE INDEX idx_sub_code ON subjects (code);
CREATE INDEX idx_fac_name ON faculty (name);
