import { apiRequest } from './api.js';
import { escapeHtml, showToast, state } from './state.js';

export function renderDocuments(outlet) {
    outlet.innerHTML = `
        <div class="card">
            <div class="card-header">
                <div>
                    <h3>📄 Syllabus Document Intelligence</h3>
                    <p class="hint-text">Upload a syllabus PDF (max 50 pages) to extract subjects and faculty via Gemini AI, then save to MySQL.</p>
                </div>
                <span class="badge">PyMuPDF + Gemini 2.5</span>
            </div>

            <div style="display:flex; gap:12px; align-items:center; flex-wrap:wrap;">
                <input id="pdfFileInput" type="file" accept="application/pdf">
                <button id="extractPdfBtn" class="btn btn-primary">⚡ Extract Curriculum</button>
            </div>
            <div id="docPreview" style="margin-top:20px;"></div>
        </div>
    `;

    document.getElementById('extractPdfBtn').addEventListener('click', async () => {
        const input = document.getElementById('pdfFileInput');
        if (!input.files.length) {
            showToast('Please select a PDF file first', 'error');
            return;
        }
        const file = input.files[0];
        const fd = new FormData();
        fd.append('file', file);

        const btn = document.getElementById('extractPdfBtn');
        btn.disabled = true;
        btn.textContent = '⏳ Extracting...';
        try {
            const result = await apiRequest('/documents/upload', { method: 'POST', body: fd });
            state.lastExtractedDoc = { filename: file.name, data: result.data };
            renderPreview(result);
            showToast(`Extracted ${result.data?.subjects?.length || 0} subjects`, 'success');
        } catch (err) {
            showToast(err.message, 'error');
        } finally {
            btn.disabled = false;
            btn.textContent = '⚡ Extract Curriculum';
        }
    });
}

function renderPreview(result) {
    const preview = document.getElementById('docPreview');
    const doc = result.data || {};
    const subjects = doc.subjects || [];
    const faculty = doc.faculty || doc.faculty_list || doc.facultyList || [];
    const sections = doc.sections || [];
    const rooms = doc.rooms || [];
    const rawSlots = doc.time_slots || doc.timeSlots || [];

    preview.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:12px;">
            <strong>Extracted from ${escapeHtml(result.filename)} (${result.page_count} pages via ${escapeHtml(result.extraction_method)})</strong>
            <button id="ingestConfirmBtn" class="btn btn-primary btn-sm">💾 Confirm & Save to Database</button>
        </div>
        <p class="hint-text">Subjects: ${subjects.length} · Faculty: ${faculty.length} · Sections: ${sections.length} · Rooms: ${rooms.length} · Time Slots: ${rawSlots.length}</p>
        <div class="table-wrap">
            <table>
                <thead><tr><th>Code</th><th>Subject Name</th><th>Type</th><th>Credits</th><th>Periods/Wk</th></tr></thead>
                <tbody>
                    ${subjects.map(s => `
                        <tr>
                            <td>${escapeHtml(s.code || s.subject_code || s.subjectCode || '-')}</td>
                            <td>${escapeHtml(s.name || s.subject_name || s.subjectName || '-')}</td>
                            <td>${escapeHtml(s.type || s.subject_type || 'THEORY')}</td>
                            <td>${s.credits ?? '-'}</td>
                            <td>${s.periods_per_week ?? s.periodsPerWeek ?? '-'}</td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>
        </div>
    `;

    document.getElementById('ingestConfirmBtn').addEventListener('click', async () => {
        const defaultDays = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];

        const timeSlots = [];
        rawSlots.forEach((ts, idx) => {
            if (ts.dayOfWeek && ts.startTime && ts.endTime) {
                timeSlots.push(ts);
                return;
            }
            const parts = String(ts.time || '').split('-').map(p => p.trim());
            if (parts.length !== 2 || !parts[0] || !parts[1]) return;
            const fmt = (t) => {
                const [hStr, mStr] = t.split(':');
                let h = parseInt(hStr, 10);
                const m = parseInt(mStr || '0', 10) || 0;
                if (!Number.isNaN(h) && h >= 1 && h <= 7) h += 12;
                return Number.isNaN(h) ? t : `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
            };
            const days = ts.day ? [ts.day] : defaultDays;
            days.forEach(day => {
                timeSlots.push({
                    dayOfWeek: day,
                    startTime: fmt(parts[0]),
                    endTime: fmt(parts[1]),
                    period: ts.period ?? (idx + 1)
                });
            });
        });

        const payload = {
            institutionName: doc.institution?.name || doc.institution_name || null,
            academicYear: doc.academic?.academic_year || doc.academic_year || null,
            semester: doc.academic?.semester || doc.semester || null,
            program: doc.academic?.program || doc.program || null,
            subjects: subjects.map(s => {
                const isLab = String(s.type || s.subject_type || '').toUpperCase().includes('LAB');
                const periods = s.periods_per_week ?? s.periodsPerWeek ?? 3;
                return {
                    subjectCode: s.code || s.subject_code || s.subjectCode,
                    subjectName: s.name || s.subject_name || s.subjectName,
                    credits: s.credits ?? 3,
                    theoryHoursPerWeek: isLab ? 0 : periods,
                    practicalHoursPerWeek: isLab ? periods : 0,
                    facultyName: s.faculty || s.facultyName || null
                };
            }),
            facultyList: faculty.map(f => ({
                facultyName: f.name || f.facultyName,
                department: f.department || 'General',
                email: null,
                maxHoursPerWeek: 16
            })),
            sections: sections.map(sec => ({
                course: sec.course || doc.academic?.program || 'GENERAL',
                semesterNumber: parseInt(String(sec.semester || '1').replace(/\D+/g, ''), 10) || 1,
                sectionName: sec.section || sec.sectionName || `${sec.course}-${sec.semester}`,
                studentCount: sec.students ?? sec.studentCount ?? 60
            })),
            rooms: rooms.map(r => ({
                roomNumber: r.name || r.roomNumber || r.room_id,
                roomType: r.type || r.roomType || 'CLASSROOM',
                capacity: r.capacity ?? 60
            })),
            timeSlots,
            sectionRequirements: (doc.section_requirements || []).map(req => ({
                sectionName: req.section,
                subjectCode: req.subject
            }))
        };

        try {
            const res = await apiRequest(`/academic/ingest-document?filename=${encodeURIComponent(result.filename)}`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
            let genCount = 0;
            try {
                const generated = await apiRequest('/timetables/generate', { method: 'POST' });
                genCount = Array.isArray(generated) ? generated.length : 0;
            } catch {
                // Keep save success even if generation cannot run yet
            }
            showToast(
                `Saved: +${res.subjectsImported} subjects, +${res.facultyImported} faculty, +${res.programsImported} programs, +${res.sectionsImported} sections, +${res.roomsImported} rooms, +${res.timeSlotsImported} slots · Generated ${genCount} classes`,
                'success'
            );
        } catch (err) {
            showToast(err.message, 'error');
        }
    });
}
