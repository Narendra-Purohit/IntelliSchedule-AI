import { apiRequest } from './api.js';
import { escapeHtml, state } from './state.js';

export async function renderDashboard(outlet) {
    outlet.innerHTML = `<div class="card">Loading live scheduling telemetry...</div>`;

    try {
        const [schedules, conflicts] = await Promise.all([
            apiRequest('/timetables'),
            apiRequest('/timetables/conflicts').catch(() => null)
        ]);
        state.schedules = schedules || [];

        const uniqueFaculty = new Set(state.schedules.map(s => s.faculty?.name).filter(Boolean)).size;
        const uniqueRooms = new Set(state.schedules.map(s => s.room?.roomNumber).filter(Boolean)).size;
        const uniqueSections = new Set(state.schedules.map(s => s.section?.name).filter(Boolean)).size;
        const fitness = conflicts ? `${conflicts.fitnessScore.toFixed(1)}%` : 'N/A';

        const hardList = conflicts?.hardViolationDetails || [];
        const softList = conflicts?.softWarningDetails || [];

        outlet.innerHTML = `
            <div class="kpi-grid">
                <div class="kpi-card">
                    <div class="kpi-label">Scheduled Classes</div>
                    <div class="kpi-value">${state.schedules.length}</div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Active Faculty</div>
                    <div class="kpi-value">${uniqueFaculty}</div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Rooms Utilized</div>
                    <div class="kpi-value">${uniqueRooms}</div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Sections Covered</div>
                    <div class="kpi-value">${uniqueSections}</div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Schedule Fitness Score</div>
                    <div class="kpi-value">${escapeHtml(fitness)}</div>
                </div>
            </div>

            <div class="card">
                <div class="card-header">
                    <h3>🛡️ Real-Time Constraint Audit</h3>
                    <span class="badge">${conflicts?.isFeasible ? 'Feasible (0 Hard Violations)' : `${conflicts?.hardViolations ?? 0} Hard Violations`}</span>
                </div>
                ${hardList.length === 0 && softList.length === 0
                    ? '<p class="hint-text">All hard and soft scheduling constraints are currently satisfied.</p>'
                    : `
                        ${hardList.length ? `<p><strong>Hard Violations:</strong></p><ul>${hardList.map(v => `<li>${escapeHtml(v)}</li>`).join('')}</ul>` : ''}
                        ${softList.length ? `<p style="margin-top:10px;"><strong>Soft Warnings:</strong></p><ul>${softList.map(w => `<li>${escapeHtml(w)}</li>`).join('')}</ul>` : ''}
                    `
                }
            </div>
        `;
    } catch (err) {
        outlet.innerHTML = `<div class="card">Unable to load dashboard: ${escapeHtml(err.message)}</div>`;
    }
}
