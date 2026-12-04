import { API_BASE } from './api.js';
import { initAuth } from './auth.js';
import { initAssistant } from './assistant.js';
import { renderDashboard } from './dashboard.js';
import { renderTimetable } from './timetable.js';
import { renderAcademics } from './academics.js';
import { renderDocuments } from './documents.js';
import { renderReports } from './reports.js';
import { closeModal, isAdmin } from './state.js';

async function checkGatewayHealth() {
    const textEl = document.getElementById('gatewayStatusText');
    const dotEl = document.getElementById('gatewayStatusDot');
    if (!textEl || !dotEl) return;
    try {
        const healthUrl = API_BASE.replace(/\/api\/v1\/?$/, '/actuator/health');
        const res = await fetch(healthUrl, { cache: 'no-store' });
        if (res.ok) {
            textEl.textContent = 'Gateway Connected';
            dotEl.style.background = '#16a34a';
        } else {
            textEl.textContent = `Gateway Error (${res.status})`;
            dotEl.style.background = '#dc2626';
        }
    } catch {
        textEl.textContent = 'Gateway Offline';
        dotEl.style.background = '#dc2626';
    }
}

const ROUTES = {
    dashboard: { title: 'Dashboard', render: renderDashboard },
    timetable: { title: 'Master Timetable', render: renderTimetable },
    academics: { title: 'Academic Setup', render: renderAcademics, adminOnly: true },
    documents: { title: 'Document Intelligence', render: renderDocuments, adminOnly: true },
    reports: { title: 'Reports & Exports', render: renderReports }
};

function navigate() {
    const hash = (window.location.hash || '#dashboard').replace('#', '');
    let route = ROUTES[hash] || ROUTES.dashboard;
    if (route.adminOnly && !isAdmin()) {
        route = ROUTES.dashboard;
        window.location.hash = '#dashboard';
    }

    const activeKey = Object.keys(ROUTES).find(k => ROUTES[k] === route) || 'dashboard';
    document.getElementById('pageTitle').textContent = route.title;
    document.querySelectorAll('.nav-item').forEach(a => {
        a.classList.toggle('active', a.dataset.route === activeKey);
    });

    const outlet = document.getElementById('viewOutlet');
    route.render(outlet);
}

document.getElementById('modalCloseBtn').addEventListener('click', closeModal);
window.addEventListener('hashchange', navigate);

initAssistant();
checkGatewayHealth();
setInterval(checkGatewayHealth, 30000);
initAuth(() => {
    navigate();
});
