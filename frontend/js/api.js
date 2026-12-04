const META_API_BASE = document.querySelector('meta[name="api-base"]')?.getAttribute('content')?.trim();
const DEFAULT_BASE =
    window.__API_BASE__ ||
    (META_API_BASE || null) ||
    (window.location.port === '5500' && window.location.hostname === 'localhost'
        ? 'http://localhost:8080/api/v1'
        : window.location.port === '5500' && window.location.hostname === '127.0.0.1'
            ? 'http://127.0.0.1:8080/api/v1'
            : '/api/v1');

export const API_BASE = localStorage.getItem('apiBase') || DEFAULT_BASE;

let onUnauthorizedHandler = null;
export function setUnauthorizedHandler(fn) {
    onUnauthorizedHandler = fn;
}

export function getToken() {
    return localStorage.getItem('authToken');
}

export function setToken(token) {
    if (token) {
        localStorage.setItem('authToken', token);
    } else {
        localStorage.removeItem('authToken');
    }
}

async function parseError(res) {
    try {
        const data = await res.json();
        return data.message || data.detail || data.error || `Request failed (${res.status})`;
    } catch {
        return `Request failed (${res.status})`;
    }
}

export async function apiRequest(path, options = {}) {
    const headers = new Headers(options.headers || {});
    const token = getToken();
    if (token) {
        headers.set('Authorization', `Bearer ${token}`);
    }
    if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
    }

    const res = await fetch(`${API_BASE}${path}`, {
        ...options,
        headers
    });

    if (res.status === 401 && onUnauthorizedHandler) {
        onUnauthorizedHandler();
        throw new Error('Session expired. Please sign in again.');
    }

    if (!res.ok) {
        throw new Error(await parseError(res));
    }

    if (res.status === 204) {
        return null;
    }

    const contentType = res.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
        return res.json();
    }
    return res.text();
}

export async function downloadAuthorizedFile(path, filename) {
    const headers = new Headers();
    const token = getToken();
    if (token) {
        headers.set('Authorization', `Bearer ${token}`);
    }
    const res = await fetch(`${API_BASE}${path}`, { headers });
    if (res.status === 401 && onUnauthorizedHandler) {
        onUnauthorizedHandler();
        throw new Error('Session expired. Please sign in again.');
    }
    if (!res.ok) {
        throw new Error(await parseError(res));
    }
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
}
