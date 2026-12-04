import { apiRequest, getToken, setToken, setUnauthorizedHandler } from './api.js';
import { state, showToast, isAdmin } from './state.js';

export function initAuth(onAuthenticated) {
    const authView = document.getElementById('authView');
    const appShell = document.getElementById('appShell');
    const loginForm = document.getElementById('loginForm');
    const registerForm = document.getElementById('registerForm');
    const forgotForm = document.getElementById('forgotForm');
    const resetFields = document.getElementById('resetFields');
    const forgotSubmitBtn = document.getElementById('forgotSubmitBtn');
    let resetRequested = false;

    setUnauthorizedHandler(() => {
        setToken(null);
        state.user = null;
        appShell.classList.add('hidden');
        authView.classList.remove('hidden');
    });

    document.querySelectorAll('.auth-tab').forEach(tab => {
        tab.addEventListener('click', () => {
            document.querySelectorAll('.auth-tab').forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            const isLogin = tab.dataset.authTab === 'login';
            loginForm.classList.toggle('hidden', !isLogin);
            registerForm.classList.toggle('hidden', isLogin);
            forgotForm.classList.add('hidden');
        });
    });

    document.getElementById('forgotPasswordLink').addEventListener('click', () => {
        resetRequested = false;
        resetFields.classList.add('hidden');
        forgotSubmitBtn.textContent = 'Get Reset Code';
        loginForm.classList.add('hidden');
        registerForm.classList.add('hidden');
        forgotForm.classList.remove('hidden');
    });

    document.getElementById('backToLoginBtn').addEventListener('click', () => {
        forgotForm.classList.add('hidden');
        document.querySelector('.auth-tab[data-auth-tab="login"]').click();
    });

    forgotForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const email = document.getElementById('forgotEmail').value.trim();
        if (!resetRequested) {
            try {
                const res = await apiRequest('/auth/forgot-password', {
                    method: 'POST',
                    body: JSON.stringify({ email })
                });
                resetRequested = true;
                resetFields.classList.remove('hidden');
                document.getElementById('resetTokenInput').value = res.resetToken || '';
                forgotSubmitBtn.textContent = 'Reset Password';
                showToast(
                    res.resetToken ? `Reset code (dev): ${res.resetToken}` : (res.message || 'Reset code sent to your email.'),
                    'success'
                );
            } catch (err) {
                showToast(err.message, 'error');
            }
            return;
        }
        const token = document.getElementById('resetTokenInput').value.trim();
        const newPassword = document.getElementById('resetNewPassword').value;
        try {
            const res = await apiRequest('/auth/reset-password', {
                method: 'POST',
                body: JSON.stringify({ token, newPassword })
            });
            showToast(res.message || 'Password reset! Please sign in.', 'success');
            document.getElementById('backToLoginBtn').click();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    initGoogleSignIn(onAuthenticated);

    loginForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const username = document.getElementById('loginUsername').value.trim();
        const password = document.getElementById('loginPassword').value;
        try {
            const res = await apiRequest('/auth/login', {
                method: 'POST',
                body: JSON.stringify({ username, password })
            });
            setToken(res.token);
            await hydrateUser(onAuthenticated);
            showToast('Signed in successfully', 'success');
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    registerForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const username = document.getElementById('regUsername').value.trim();
        const email = document.getElementById('regEmail').value.trim();
        const password = document.getElementById('regPassword').value;
        try {
            await apiRequest('/auth/register', {
                method: 'POST',
                body: JSON.stringify({ username, email, password })
            });
            showToast('Account created! Please sign in.', 'success');
            document.querySelector('.auth-tab[data-auth-tab="login"]').click();
            document.getElementById('loginUsername').value = username;
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('logoutBtn').addEventListener('click', () => {
        setToken(null);
        state.user = null;
        appShell.classList.add('hidden');
        authView.classList.remove('hidden');
        showToast('Signed out', 'info');
    });

    if (getToken()) {
        hydrateUser(onAuthenticated).catch(() => {
            setToken(null);
            authView.classList.remove('hidden');
        });
    } else {
        authView.classList.remove('hidden');
    }
}

async function hydrateUser(onAuthenticated) {
    const user = await apiRequest('/auth/me');
    state.user = user;
    document.getElementById('userDisplayName').textContent = user.username;
    document.getElementById('userRoleBadge').textContent = user.role;
    document.getElementById('userAvatar').textContent = (user.username || 'U')[0].toUpperCase();

    document.querySelectorAll('.admin-only').forEach(el => {
        el.classList.toggle('hidden', !isAdmin());
    });

    document.getElementById('authView').classList.add('hidden');
    document.getElementById('appShell').classList.remove('hidden');
    onAuthenticated();
}

async function initGoogleSignIn(onAuthenticated) {
    const fallbackBtn = document.getElementById('googleFallbackBtn');
    const container = document.getElementById('googleBtnContainer');
    let cfg = { enabled: false, clientId: '' };
    try {
        cfg = await apiRequest('/auth/google-config');
    } catch {
        // Ignore if auth-service is unavailable
    }

    if (!cfg.enabled || !cfg.clientId) {
        fallbackBtn.addEventListener('click', () => {
            showToast('Google Sign-In is not configured. Set GOOGLE_CLIENT_ID in .env and restart auth-service.', 'info');
        });
        return;
    }

    fallbackBtn.classList.add('hidden');
    const script = document.createElement('script');
    script.src = 'https://accounts.google.com/gsi/client';
    script.async = true;
    script.defer = true;
    script.onload = () => {
        if (!window.google?.accounts?.id) return;
        window.google.accounts.id.initialize({
            client_id: cfg.clientId,
            callback: async (response) => {
                try {
                    const res = await apiRequest('/auth/google', {
                        method: 'POST',
                        body: JSON.stringify({ idToken: response.credential })
                    });
                    setToken(res.token);
                    await hydrateUser(onAuthenticated);
                    showToast('Signed in with Google', 'success');
                } catch (err) {
                    showToast(err.message, 'error');
                }
            }
        });
        window.google.accounts.id.renderButton(container, { theme: 'outline', size: 'large', width: 320 });
    };
    document.head.appendChild(script);
}
