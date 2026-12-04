export const state = {
    user: null,
    schedules: [],
    lastExtractedDoc: null
};

export function escapeHtml(value) {
    return String(value ?? '')
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#39;');
}

export function showToast(message, type = 'info') {
    const container = document.getElementById('toastContainer');
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => toast.remove(), 4500);
}

export function openModal({ title, bodyHtml, footerHtml }) {
    document.getElementById('modalTitle').textContent = title;
    document.getElementById('modalBody').innerHTML = bodyHtml;
    document.getElementById('modalFooter').innerHTML = footerHtml || '';
    document.getElementById('modalOverlay').classList.remove('hidden');
}

export function closeModal() {
    document.getElementById('modalOverlay').classList.add('hidden');
}

export function isAdmin() {
    return (state.user?.role || '').toUpperCase() === 'ADMIN';
}

export function canEditTimetable() {
    const role = (state.user?.role || '').toUpperCase();
    return role === 'ADMIN' || role === 'FACULTY';
}
