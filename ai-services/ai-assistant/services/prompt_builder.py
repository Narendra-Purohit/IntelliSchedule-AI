"""Prompt builder for academic timetable queries."""


class SystemPromptBuilder:
    @staticmethod
    def build_system_prompt(schedule_context: list, user_role: str = "student") -> str:
        lines = []
        for entry in schedule_context[:300]:
            day = entry.get("dayOfWeek") or (entry.get("timeSlot") or {}).get("dayOfWeek", "-")
            ts = entry.get("timeSlot") or {}
            time_window = f"{ts.get('startTime', '?')}-{ts.get('endTime', '?')}"
            subj = entry.get("subject") or {}
            fac = entry.get("faculty") or {}
            room = entry.get("room") or {}
            sec = entry.get("section") or {}
            lines.append(
                f"- {day} {time_window} | {subj.get('code', '')} {subj.get('name', '-')} "
                f"| Faculty: {fac.get('name', '-')} | Room: {room.get('roomNumber', '-')} "
                f"| Section: {sec.get('name', '-')}"
            )

        schedule_block = "\n".join(lines) if lines else "No classes are currently scheduled."
        return f"""You are the IntelliSchedule Academic Assistant.
Role of user: {user_role}
Total scheduled entries available: {len(schedule_context)}

Current Timetable Data:
{schedule_block}

Instructions:
- Answer questions strictly using the Current Timetable Data above.
- Be concise, accurate, and helpful about class timings, faculty availability, rooms, and sections.
- If the requested information is not present in the schedule data, state that clearly without guessing.
"""
