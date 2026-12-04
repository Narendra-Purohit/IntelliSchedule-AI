import { apiRequest, downloadAuthorizedFile } from './api.js';
import { escapeHtml, showToast } from './state.js';

export function renderReports(outlet) {
    outlet.innerHTML = `
        <div class="card">
            <div class="card-header">
                <h3>📥 Official Schedule Exports &amp; Audits</h3>
                <span class="badge">OpenPDF &amp; Apache POI</span>
            </div>
            <div class="kpi-grid">
                <div class="kpi-card">
                    <div class="kpi-label">Master Timetable</div>
                    <p class="hint-text" style="margin-top:6px;">Full institutional schedule formatted for print or spreadsheet review.</p>
                    <div style="display:flex; gap:8px; margin-top:10px;">
                        <button class="btn btn-primary btn-sm" data-dl="/reports/timetable/pdf" data-fn="master-timetable.pdf">PDF</button>
                        <button class="btn btn-outline btn-sm" data-dl="/reports/timetable/excel" data-fn="master-timetable.xlsx">Excel</button>
                    </div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Faculty Workload</div>
                    <p class="hint-text" style="margin-top:6px;">Per-faculty weekly teaching hours and slot distribution.</p>
                    <div style="display:flex; gap:8px; margin-top:10px;">
                        <button class="btn btn-primary btn-sm" data-dl="/reports/faculty/pdf" data-fn="faculty-workload.pdf">PDF</button>
                        <button class="btn btn-outline btn-sm" data-dl="/reports/faculty/excel" data-fn="faculty-workload.xlsx">Excel</button>
                    </div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Room Utilization</div>
                    <p class="hint-text" style="margin-top:6px;">Classroom and lab occupancy matrix across the week.</p>
                    <div style="display:flex; gap:8px; margin-top:10px;">
                        <button class="btn btn-primary btn-sm" data-dl="/reports/rooms/pdf" data-fn="room-utilization.pdf">PDF</button>
                        <button class="btn btn-outline btn-sm" data-dl="/reports/rooms/excel" data-fn="room-utilization.xlsx">Excel</button>
                    </div>
                </div>
            </div>
        </div>

        <div class="card">
            <div class="card-header">
                <h3>🔍 Conflict Audit Report</h3>
                <button id="runAuditBtn" class="btn btn-outline btn-sm">Run Audit</button>
            </div>
            <div id="auditResult" class="hint-text">Click "Run Audit" to inspect cross-service conflict metrics.</div>
        </div>
    `;

    outlet.querySelectorAll('button[data-dl]').forEach(btn => {
        btn.addEventListener('click', async () => {
            try {
                await downloadAuthorizedFile(btn.dataset.dl, btn.dataset.fn);
                showToast(`Downloaded ${btn.dataset.fn}`, 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    });

    document.getElementById('runAuditBtn').addEventListener('click', async () => {
        const box = document.getElementById('auditResult');
        try {
            const audit = await apiRequest('/reports/timetable/conflicts');
            box.innerHTML = `
                <p><strong>Total Entries:</strong> ${audit.totalEntries} · <strong>Conflicts:</strong> ${audit.conflictCount} · <strong>Conflict-Free:</strong> ${audit.conflictFree ? 'Yes' : 'No'}</p>
                ${(audit.conflicts || []).length ? `<ul>${audit.conflicts.map(c => `<li>${escapeHtml(c)}</li>`).join('')}</ul>` : ''}
            `;
        } catch (err) {
            box.textContent = `Audit error: ${err.message}`;
        }
    });
}
