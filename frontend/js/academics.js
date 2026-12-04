import { apiRequest } from './api.js';
import { escapeHtml, showToast } from './state.js';

const TABS = [
    { id: 'programs', label: 'Programs', endpoint: '/programs' },
    { id: 'semesters', label: 'Semesters', endpoint: '/semesters' },
    { id: 'sections', label: 'Sections', endpoint: '/sections' },
    { id: 'subjects', label: 'Subjects', endpoint: '/subjects' },
    { id: 'faculty', label: 'Faculty', endpoint: '/faculty' },
    { id: 'rooms', label: 'Rooms', endpoint: '/rooms' },
    { id: 'timeSlots', label: 'Time Slots', endpoint: '/time-slots' },
    { id: 'subjectAllocations', label: 'Subject Allocations', endpoint: '/subject-allocations' },
    { id: 'facultyAllocations', label: 'Faculty Allocations', endpoint: '/faculty-allocations' }
];

let activeTab = 'programs';

export async function renderAcademics(outlet) {
    outlet.innerHTML = `
        <div class="card">
            <div class="tab-bar">
                ${TABS.map(t => `<button class="tab-btn ${t.id === activeTab ? 'active' : ''}" data-tab="${t.id}">${t.label}</button>`).join('')}
            </div>
            <div id="academicsBody">Loading...</div>
        </div>
    `;

    outlet.querySelectorAll('.tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            activeTab = btn.dataset.tab;
            renderAcademics(outlet);
        });
    });

    await loadTabContent(outlet);
}

async function loadTabContent(outlet) {
    const body = document.getElementById('academicsBody');
    const tab = TABS.find(t => t.id === activeTab);
    try {
        const rows = await apiRequest(tab.endpoint);
        const extraData = activeTab === 'semesters'
            ? { programs: await apiRequest('/programs') }
            : activeTab === 'sections'
                ? { semesters: await apiRequest('/semesters') }
                : activeTab === 'subjectAllocations'
                    ? { sections: await apiRequest('/sections'), subjects: await apiRequest('/subjects') }
                    : activeTab === 'facultyAllocations'
                        ? { faculty: await apiRequest('/faculty'), subjectAllocations: await apiRequest('/subject-allocations') }
                        : {};

        body.innerHTML = `
            <form id="acadCreateForm" class="form-grid" style="margin-bottom:16px;">
                ${renderFormFields(activeTab, extraData)}
                <div class="form-group" style="justify-content:flex-end;">
                    <button type="submit" class="btn btn-primary">+ Add ${escapeHtml(tab.label.slice(0, -1) || tab.label)}</button>
                </div>
            </form>
            <div class="table-wrap">
                <table>
                    <thead><tr>${renderHeaders(activeTab)}<th>Action</th></tr></thead>
                    <tbody id="acadRows"></tbody>
                </table>
            </div>
        `;

        document.getElementById('acadCreateForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await submitCreate(activeTab, e.target);
                showToast(`${tab.label} record created`, 'success');
                await loadTabContent(outlet);
            } catch (err) {
                showToast(err.message, 'error');
            }
        });

        const tbody = document.getElementById('acadRows');
        for (const row of rows || []) {
            const tr = document.createElement('tr');
            tr.innerHTML = `${renderRowCells(activeTab, row)}<td><button class="btn btn-danger btn-sm">Delete</button></td>`;
            tr.querySelector('button').addEventListener('click', async () => {
                try {
                    await apiRequest(`${tab.endpoint}/${row.id}`, { method: 'DELETE' });
                    showToast('Deleted successfully', 'success');
                    await loadTabContent(outlet);
                } catch (err) {
                    showToast(err.message, 'error');
                }
            });
            tbody.appendChild(tr);
        }
    } catch (err) {
        body.innerHTML = `<p>Error loading ${escapeHtml(tab.label)}: ${escapeHtml(err.message)}</p>`;
    }
}

function renderFormFields(tabId, extra) {
    switch (tabId) {
        case 'programs':
            return `
                <div class="form-group"><label>Code</label><input name="code" required placeholder="BTECH-CS"></div>
                <div class="form-group"><label>Name</label><input name="name" required placeholder="B.Tech Computer Science"></div>
                <div class="form-group"><label>Duration (Years)</label><input name="durationYears" type="number" min="1" value="4" required></div>
            `;
        case 'semesters':
            return `
                <div class="form-group"><label>Program</label><select name="programId" required>${(extra.programs || []).map(p => `<option value="${p.id}">${escapeHtml(p.code)} - ${escapeHtml(p.name)}</option>`).join('')}</select></div>
                <div class="form-group"><label>Semester #</label><input name="semesterNumber" type="number" min="1" required></div>
                <div class="form-group"><label>Name</label><input name="name" required placeholder="Semester 3"></div>
            `;
        case 'sections':
            return `
                <div class="form-group"><label>Semester</label><select name="semesterId" required>${(extra.semesters || []).map(s => `<option value="${s.id}">${escapeHtml(s.name)}</option>`).join('')}</select></div>
                <div class="form-group"><label>Section Name</label><input name="sectionName" required placeholder="Batch-A"></div>
                <div class="form-group"><label>Student Count</label><input name="studentCount" type="number" min="1" value="60" required></div>
            `;
        case 'subjects':
            return `
                <div class="form-group"><label>Code</label><input name="code" required placeholder="CS301"></div>
                <div class="form-group"><label>Name</label><input name="name" required placeholder="Algorithms"></div>
                <div class="form-group"><label>Type</label><select name="type"><option value="THEORY">THEORY</option><option value="LAB">LAB</option></select></div>
                <div class="form-group"><label>Credits</label><input name="credits" type="number" min="1" value="4" required></div>
                <div class="form-group"><label>Lecture Hrs/Wk</label><input name="lectureHoursPerWeek" type="number" min="0" value="3" required></div>
                <div class="form-group"><label>Practical Hrs/Wk</label><input name="practicalHoursPerWeek" type="number" min="0" value="0"></div>
            `;
        case 'faculty':
            return `
                <div class="form-group"><label>Faculty ID</label><input name="facultyId" required placeholder="FAC-101"></div>
                <div class="form-group"><label>Name</label><input name="name" required placeholder="Dr. Ada Lovelace"></div>
                <div class="form-group"><label>Department</label><input name="department" required placeholder="CSE"></div>
                <div class="form-group"><label>Available Days</label><input name="availableDays" required value="Monday,Tuesday,Wednesday,Thursday,Friday,Saturday"></div>
            `;
        case 'rooms':
            return `
                <div class="form-group"><label>Room Number</label><input name="roomNumber" required placeholder="LH-101"></div>
                <div class="form-group"><label>Type</label><select name="roomType"><option value="LECTURE">LECTURE</option><option value="LAB">LAB</option></select></div>
                <div class="form-group"><label>Capacity</label><input name="capacity" type="number" min="1" value="60" required></div>
            `;
        case 'timeSlots':
            return `
                <div class="form-group"><label>Day</label><select name="dayOfWeek"><option>Monday</option><option>Tuesday</option><option>Wednesday</option><option>Thursday</option><option>Friday</option><option>Saturday</option></select></div>
                <div class="form-group"><label>Period #</label><input name="period" type="number" min="1" value="1" required></div>
                <div class="form-group"><label>Start Time</label><input name="startTime" required value="09:00"></div>
                <div class="form-group"><label>End Time</label><input name="endTime" required value="10:00"></div>
            `;
        case 'subjectAllocations':
            return `
                <div class="form-group"><label>Section</label><select name="sectionId" required>${(extra.sections || []).map(s => `<option value="${s.id}">${escapeHtml(s.sectionName)} (${escapeHtml(s.semester?.name || '')})</option>`).join('')}</select></div>
                <div class="form-group"><label>Subject</label><select name="subjectId" required>${(extra.subjects || []).map(sub => `<option value="${sub.id}">${escapeHtml(sub.code)} - ${escapeHtml(sub.name)}</option>`).join('')}</select></div>
            `;
        case 'facultyAllocations':
            return `
                <div class="form-group"><label>Faculty</label><select name="facultyId" required>${(extra.faculty || []).map(f => `<option value="${f.id}">${escapeHtml(f.name)} (${escapeHtml(f.department)})</option>`).join('')}</select></div>
                <div class="form-group"><label>Subject Allocation</label><select name="subjectAllocationId" required>${(extra.subjectAllocations || []).map(sa => `<option value="${sa.id}">${escapeHtml(sa.section?.sectionName || '')} — ${escapeHtml(sa.subject?.code || '')} ${escapeHtml(sa.subject?.name || '')}</option>`).join('')}</select></div>
            `;
        default:
            return '';
    }
}

async function submitCreate(tabId, form) {
    const fd = new FormData(form);
    const data = Object.fromEntries(fd.entries());
    if (tabId === 'programs') {
        await apiRequest('/programs', { method: 'POST', body: JSON.stringify({ ...data, durationYears: Number(data.durationYears) }) });
    } else if (tabId === 'semesters') {
        await apiRequest(`/programs/${data.programId}/semesters`, { method: 'POST', body: JSON.stringify({ semesterNumber: Number(data.semesterNumber), name: data.name }) });
    } else if (tabId === 'sections') {
        await apiRequest(`/semesters/${data.semesterId}/sections`, { method: 'POST', body: JSON.stringify({ sectionName: data.sectionName, studentCount: Number(data.studentCount) }) });
    } else if (tabId === 'subjects') {
        await apiRequest('/subjects', { method: 'POST', body: JSON.stringify({ ...data, credits: Number(data.credits), lectureHoursPerWeek: Number(data.lectureHoursPerWeek), practicalHoursPerWeek: Number(data.practicalHoursPerWeek || 0), tutorialHoursPerWeek: 0 }) });
    } else if (tabId === 'faculty') {
        await apiRequest('/faculty', { method: 'POST', body: JSON.stringify(data) });
    } else if (tabId === 'rooms') {
        await apiRequest('/rooms', { method: 'POST', body: JSON.stringify({ ...data, capacity: Number(data.capacity) }) });
    } else if (tabId === 'timeSlots') {
        await apiRequest('/time-slots', { method: 'POST', body: JSON.stringify({ ...data, period: Number(data.period) }) });
    } else if (tabId === 'subjectAllocations') {
        await apiRequest(`/sections/${data.sectionId}/subjects/${data.subjectId}`, { method: 'POST' });
    } else if (tabId === 'facultyAllocations') {
        await apiRequest(`/faculty/${data.facultyId}/subject-allocations/${data.subjectAllocationId}`, { method: 'POST' });
    }
}

function renderHeaders(tabId) {
    switch (tabId) {
        case 'programs': return '<th>Code</th><th>Name</th><th>Duration</th>';
        case 'semesters': return '<th>#</th><th>Name</th>';
        case 'sections': return '<th>Section</th><th>Students</th>';
        case 'subjects': return '<th>Code</th><th>Name</th><th>Type</th><th>Credits</th>';
        case 'faculty': return '<th>ID</th><th>Name</th><th>Department</th><th>Days</th>';
        case 'rooms': return '<th>Room</th><th>Type</th><th>Capacity</th>';
        case 'timeSlots': return '<th>Day</th><th>Period</th><th>Window</th>';
        case 'subjectAllocations': return '<th>Section</th><th>Subject</th>';
        case 'facultyAllocations': return '<th>Faculty</th><th>Section</th><th>Subject</th>';
        default: return '';
    }
}

function renderRowCells(tabId, r) {
    switch (tabId) {
        case 'programs': return `<td>${escapeHtml(r.code)}</td><td>${escapeHtml(r.name)}</td><td>${r.durationYears} yrs</td>`;
        case 'semesters': return `<td>${r.semesterNumber}</td><td>${escapeHtml(r.name)}</td>`;
        case 'sections': return `<td>${escapeHtml(r.sectionName)}</td><td>${r.studentCount}</td>`;
        case 'subjects': return `<td>${escapeHtml(r.code)}</td><td>${escapeHtml(r.name)}</td><td>${escapeHtml(r.type)}</td><td>${r.credits}</td>`;
        case 'faculty': return `<td>${escapeHtml(r.facultyId)}</td><td>${escapeHtml(r.name)}</td><td>${escapeHtml(r.department)}</td><td>${escapeHtml(r.availableDays)}</td>`;
        case 'rooms': return `<td>${escapeHtml(r.roomNumber)}</td><td>${escapeHtml(r.roomType)}</td><td>${r.capacity}</td>`;
        case 'timeSlots': return `<td>${escapeHtml(r.dayOfWeek)}</td><td>P${r.period}</td><td>${escapeHtml(r.startTime)} - ${escapeHtml(r.endTime)}</td>`;
        case 'subjectAllocations': return `<td>${escapeHtml(r.section?.sectionName)}</td><td>${escapeHtml(r.subject?.code)} — ${escapeHtml(r.subject?.name)}</td>`;
        case 'facultyAllocations': return `<td>${escapeHtml(r.faculty?.name)}</td><td>${escapeHtml(r.subjectAllocation?.section?.sectionName)}</td><td>${escapeHtml(r.subjectAllocation?.subject?.code)} — ${escapeHtml(r.subjectAllocation?.subject?.name)}</td>`;
        default: return '';
    }
}
