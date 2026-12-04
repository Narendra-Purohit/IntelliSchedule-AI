import { apiRequest } from './api.js';
import { canEditTimetable, closeModal, escapeHtml, isAdmin, openModal, showToast, state } from './state.js';

const DAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
let viewMode = 'matrix';
let dayFilter = 'ALL';
let sectionFilter = 'ALL';
let draggedId = null;

export async function renderTimetable(outlet) {
    outlet.innerHTML = `<div class="card">Loading master timetable...</div>`;
    try {
        const [schedules, rooms, timeSlots] = await Promise.all([
            apiRequest('/timetables'),
            apiRequest('/rooms').catch(() => []),
            apiRequest('/time-slots').catch(() => [])
        ]);
        state.schedules = schedules || [];

        const sections = [...new Set(state.schedules.map(s => s.section?.name).filter(Boolean))];

        outlet.innerHTML = `
            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>🗓️ Master Weekly Timetable</h3>
                        <p class="hint-text">${canEditTimetable() ? 'Drag and drop any class onto another to atomically swap slots in MySQL.' : 'Read-only view for your role.'}</p>
                    </div>
                    <div style="display:flex; gap:8px; flex-wrap:wrap;">
                        <button id="toggleViewBtn" class="btn btn-outline btn-sm">${viewMode === 'matrix' ? '📋 List View' : '🔲 Matrix View'}</button>
                        ${isAdmin() ? '<button id="runGeneratorBtn" class="btn btn-primary btn-sm">⚡ Generate Timetable</button>' : ''}
                    </div>
                </div>

                <div class="form-grid" style="margin-bottom:14px;">
                    <div class="form-group">
                        <label for="ttDayFilter">Filter by Day</label>
                        <select id="ttDayFilter" class="form-control">
                            <option value="ALL">All Days</option>
                            ${DAYS.map(d => `<option value="${d}" ${dayFilter === d ? 'selected' : ''}>${d}</option>`).join('')}
                        </select>
                    </div>
                    <div class="form-group">
                        <label for="ttSectionFilter">Filter by Section</label>
                        <select id="ttSectionFilter" class="form-control">
                            <option value="ALL">All Sections</option>
                            ${sections.map(sec => `<option value="${escapeHtml(sec)}" ${sectionFilter === sec ? 'selected' : ''}>${escapeHtml(sec)}</option>`).join('')}
                        </select>
                    </div>
                </div>

                <div id="timetableContent"></div>
            </div>
        `;

        document.getElementById('toggleViewBtn').addEventListener('click', () => {
            viewMode = viewMode === 'matrix' ? 'list' : 'matrix';
            renderTimetable(outlet);
        });

        document.getElementById('ttDayFilter').addEventListener('change', (e) => {
            dayFilter = e.target.value;
            drawScheduleBody(outlet, rooms, timeSlots);
        });

        document.getElementById('ttSectionFilter').addEventListener('change', (e) => {
            sectionFilter = e.target.value;
            drawScheduleBody(outlet, rooms, timeSlots);
        });

        const genBtn = document.getElementById('runGeneratorBtn');
        if (genBtn) {
            genBtn.addEventListener('click', async () => {
                genBtn.disabled = true;
                genBtn.textContent = '⏳ Generating...';
                try {
                    const created = await apiRequest('/timetables/generate', { method: 'POST' });
                    if (!created || created.length === 0) {
                        if (state.schedules && state.schedules.length > 0) {
                            showToast(`All allocated classes are already scheduled (${state.schedules.length} total).`, 'info');
                        } else {
                            showToast('Generated 0 allocations. Please add Subject Allocations and Faculty Allocations in Academic Setup first.', 'error');
                        }
                    } else {
                        const audit = await apiRequest('/timetables/conflicts').catch(() => null);
                        const score = audit ? ` · Fitness ${audit.fitnessScore.toFixed(1)}%` : '';
                        showToast(`Generated ${created.length} timetable allocations${score}`, 'success');
                    }
                    await renderTimetable(outlet);
                } catch (err) {
                    showToast(err.message, 'error');
                } finally {
                    genBtn.disabled = false;
                    genBtn.textContent = '⚡ Generate Timetable';
                }
            });
        }

        drawScheduleBody(outlet, rooms, timeSlots);
    } catch (err) {
        outlet.innerHTML = `<div class="card">Failed to load timetable: ${escapeHtml(err.message)}</div>`;
    }
}

function getFilteredSchedules() {
    return state.schedules.filter(item => {
        const dayOk = dayFilter === 'ALL' || (item.dayOfWeek || '').toLowerCase() === dayFilter.toLowerCase();
        const secOk = sectionFilter === 'ALL' || item.section?.name === sectionFilter;
        return dayOk && secOk;
    });
}

function drawScheduleBody(outlet, rooms, timeSlots) {
    const container = document.getElementById('timetableContent');
    const items = getFilteredSchedules();

    if (items.length === 0) {
        container.innerHTML = '<p class="hint-text">No scheduled classes match the selected filters.</p>';
        return;
    }

    if (viewMode === 'matrix') {
        const to24hMinutes = (label) => {
            const start = String(label || '').split('-')[0].trim();
            const [hStr, mStr] = start.split(':');
            let h = parseInt(hStr, 10);
            const m = parseInt(mStr || '0', 10) || 0;
            if (Number.isNaN(h)) return 9999;
            if (h >= 1 && h <= 7) h += 12;
            return h * 60 + m;
        };

        const periods = [...new Set(items.map(i => `${i.timeSlot?.startTime || '?'}-${i.timeSlot?.endTime || '?'}`))]
            .filter(p => {
                const mins = to24hMinutes(p);
                return !(mins >= 13 * 60 && mins < 14 * 60);
            })
            .sort((a, b) => to24hMinutes(a) - to24hMinutes(b));

        // Insert 1:00-2:00 Lunch Break row in chronological position
        const rows = [];
        let breakAdded = false;
        for (const p of periods) {
            if (!breakAdded && to24hMinutes(p) >= 14 * 60) {
                rows.push({ label: '1:00–2:00', isBreak: true });
                breakAdded = true;
            }
            rows.push({ label: p, isBreak: false });
        }
        if (!breakAdded && rows.length > 0) {
            rows.push({ label: '1:00–2:00', isBreak: true });
        }

        const activeDays = dayFilter === 'ALL' ? DAYS : [dayFilter];

        const grid = document.createElement('div');
        grid.className = 'matrix-grid';
        grid.style.gridTemplateColumns = `105px repeat(${activeDays.length}, minmax(135px, 1fr))`;

        grid.innerHTML = `
            <div class="matrix-cell matrix-header">Time Window</div>
            ${activeDays.map(d => `<div class="matrix-cell matrix-header">${d}</div>`).join('')}
        `;

        for (const row of rows) {
            const labelCell = document.createElement('div');
            labelCell.className = 'matrix-cell matrix-header';
            labelCell.textContent = row.label;
            grid.appendChild(labelCell);

            if (row.isBreak) {
                for (const day of activeDays) {
                    const breakCell = document.createElement('div');
                    breakCell.className = 'matrix-cell';
                    breakCell.style.background = '#fef3c7';
                    breakCell.style.color = '#92400e';
                    breakCell.style.fontWeight = '600';
                    breakCell.style.display = 'flex';
                    breakCell.style.alignItems = 'center';
                    breakCell.style.justifyContent = 'center';
                    breakCell.textContent = '🍽️ Lunch Break';
                    grid.appendChild(breakCell);
                }
                continue;
            }

            const period = row.label;
            for (const day of activeDays) {
                const cell = document.createElement('div');
                cell.className = 'matrix-cell';
                const matches = items.filter(i =>
                    (i.dayOfWeek || '').toLowerCase() === day.toLowerCase() &&
                    `${i.timeSlot?.startTime || '?'}-${i.timeSlot?.endTime || '?'}` === period
                );

                for (const item of matches) {
                    const chip = document.createElement('div');
                    chip.className = 'slot-chip';
                    chip.draggable = canEditTimetable();
                    chip.innerHTML = `
                        <strong>${escapeHtml(item.subject?.code || '')} ${escapeHtml(item.subject?.name || '-')}</strong>
                        <div>${escapeHtml(item.faculty?.name || '-')}</div>
                        <div>${escapeHtml(item.room?.roomNumber || '-')} · ${escapeHtml(item.section?.name || '-')}</div>
                    `;
                    attachDragEvents(chip, item.id, outlet);
                    if (canEditTimetable()) {
                        chip.addEventListener('dblclick', () => openEditAllocationModal(item, rooms, timeSlots, outlet));
                    }
                    cell.appendChild(chip);
                }
                grid.appendChild(cell);
            }
        }
        container.innerHTML = '';
        container.appendChild(grid);
        return;
    }

    container.innerHTML = `
        <div class="table-wrap">
            <table>
                <thead>
                    <tr>
                        <th>Day</th>
                        <th>Time</th>
                        <th>Subject</th>
                        <th>Faculty</th>
                        <th>Room</th>
                        <th>Section</th>
                        ${canEditTimetable() ? '<th>Actions</th>' : ''}
                    </tr>
                </thead>
                <tbody id="ttListBody"></tbody>
            </table>
        </div>
    `;

    const tbody = document.getElementById('ttListBody');
    for (const item of items) {
        const tr = document.createElement('tr');
        tr.className = 'draggable-row';
        tr.draggable = canEditTimetable();
        tr.innerHTML = `
            <td><strong>${escapeHtml(item.dayOfWeek)}</strong></td>
            <td>${escapeHtml(item.timeSlot?.startTime)} - ${escapeHtml(item.timeSlot?.endTime)}</td>
            <td><strong>${escapeHtml(item.subject?.name)}</strong> <span class="badge">${escapeHtml(item.subject?.code)}</span></td>
            <td>${escapeHtml(item.faculty?.name)}</td>
            <td>${escapeHtml(item.room?.roomNumber)}</td>
            <td>${escapeHtml(item.section?.name)}</td>
            ${canEditTimetable() ? `
                <td>
                    <button class="btn btn-outline btn-sm edit-row-btn">Edit</button>
                    ${isAdmin() ? '<button class="btn btn-danger btn-sm del-row-btn">Delete</button>' : ''}
                </td>` : ''}
        `;
        attachDragEvents(tr, item.id, outlet);
        if (canEditTimetable()) {
            tr.querySelector('.edit-row-btn').addEventListener('click', () => openEditAllocationModal(item, rooms, timeSlots, outlet));
            const delBtn = tr.querySelector('.del-row-btn');
            if (delBtn) {
                delBtn.addEventListener('click', async () => {
                    try {
                        await apiRequest(`/timetables/${item.id}`, { method: 'DELETE' });
                        showToast('Allocation removed', 'success');
                        await renderTimetable(outlet);
                    } catch (err) {
                        showToast(err.message, 'error');
                    }
                });
            }
        }
        tbody.appendChild(tr);
    }
}

function attachDragEvents(el, id, outlet) {
    if (!canEditTimetable()) return;
    el.addEventListener('dragstart', (e) => {
        draggedId = id;
        e.dataTransfer.effectAllowed = 'move';
    });
    el.addEventListener('dragover', (e) => {
        e.preventDefault();
        el.classList.add('drag-over');
    });
    el.addEventListener('dragleave', () => el.classList.remove('drag-over'));
    el.addEventListener('drop', async (e) => {
        e.preventDefault();
        el.classList.remove('drag-over');
        if (!draggedId || draggedId === id) return;
        try {
            await apiRequest('/timetables/swap', {
                method: 'POST',
                body: JSON.stringify({ firstTimetableId: draggedId, secondTimetableId: id })
            });
            showToast('Slots swapped and persisted to database', 'success');
            await renderTimetable(outlet);
        } catch (err) {
            showToast(err.message, 'error');
        } finally {
            draggedId = null;
        }
    });
}

function openEditAllocationModal(item, rooms, timeSlots, outlet) {
    openModal({
        title: `Edit ${item.subject?.code || ''} — ${item.subject?.name || ''}`,
        bodyHtml: `
            <div class="form-group">
                <label for="editSlotSelect">Time Slot</label>
                <select id="editSlotSelect" class="form-control">
                    ${timeSlots.map(ts => `
                        <option value="${ts.id}" ${ts.id === item.timeSlot?.id ? 'selected' : ''}>
                            ${escapeHtml(ts.dayOfWeek)} · P${ts.period} (${escapeHtml(ts.startTime)} - ${escapeHtml(ts.endTime)})
                        </option>
                    `).join('')}
                </select>
            </div>
            <div class="form-group">
                <label for="editRoomSelect">Room</label>
                <select id="editRoomSelect" class="form-control">
                    ${rooms.map(r => `
                        <option value="${r.id}" ${r.id === item.room?.id ? 'selected' : ''}>
                            ${escapeHtml(r.roomNumber)} (${escapeHtml(r.roomType)}, Cap: ${r.capacity})
                        </option>
                    `).join('')}
                </select>
            </div>
        `,
        footerHtml: `
            <button id="cancelEditBtn" type="button" class="btn btn-outline">Cancel</button>
            <button id="saveEditBtn" type="button" class="btn btn-primary">Save Changes</button>
        `
    });

    document.getElementById('cancelEditBtn').addEventListener('click', closeModal);
    document.getElementById('saveEditBtn').addEventListener('click', async () => {
        const timeSlotId = Number(document.getElementById('editSlotSelect').value);
        const roomId = Number(document.getElementById('editRoomSelect').value);
        try {
            await apiRequest(`/timetables/${item.id}`, {
                method: 'PUT',
                body: JSON.stringify({ timeSlotId, roomId })
            });
            closeModal();
            showToast('Timetable entry updated', 'success');
            await renderTimetable(outlet);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });
}
