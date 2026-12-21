/**
 * New Era Logistics - Authentication & Session Management
 */
(function (global) {
    'use strict';

    async function requireAdminAuth() {
        try {
            const user = await NELApi.get('/api/auth/me', { redirectOn401: true });
            const usernameEls = document.querySelectorAll('[data-admin-username]');
            usernameEls.forEach((el) => {
                el.textContent = user.username || 'Admin';
            });
            const avatarEls = document.querySelectorAll('[data-admin-initial]');
            avatarEls.forEach((el) => {
                el.textContent = (user.username || 'A').charAt(0).toUpperCase();
            });
            await NELApi.ensureCsrfToken();
            bindLogoutButtons();
            NELApi.initAdminSidebar();
            return user;
        } catch (err) {
            if (err.status !== 401) {
                NELApi.showToast('Unable to verify session. Please log in again.', 'error');
            }
            throw err;
        }
    }

    function bindLogoutButtons() {
        document.querySelectorAll('[data-logout-btn]').forEach((btn) => {
            if (btn.dataset.logoutBound === 'true') return;
            btn.dataset.logoutBound = 'true';
            btn.addEventListener('click', async (e) => {
                e.preventDefault();
                NELApi.setButtonLoading(btn, true, 'Signing out...');
                try {
                    await NELApi.post('/api/auth/logout', {}, { redirectOn401: false });
                    window.location.href = '/login.html?loggedOut=true';
                } catch (err) {
                    NELApi.setButtonLoading(btn, false);
                    NELApi.showToast(err.message || 'Logout failed.', 'error');
                }
            });
        });
    }

    async function initLoginPage() {
        const form = document.getElementById('loginForm');
        if (!form) return;

        const errorAlert = document.getElementById('loginErrorAlert');
        const infoAlert = document.getElementById('loginInfoAlert');
        const submitBtn = document.getElementById('loginSubmitBtn');

        // Pre-warm CSRF cookie
        await NELApi.ensureCsrfToken();

        // Check if already logged in
        try {
            const me = await NELApi.get('/api/auth/me', { redirectOn401: false });
            if (me && me.authenticated) {
                window.location.replace('/dashboard.html');
                return;
            }
        } catch (_) {
            // Expected when unauthenticated
        }

        if (NELApi.getQueryParam('loggedOut') === 'true' && infoAlert) {
            infoAlert.textContent = 'You have been signed out securely.';
            infoAlert.classList.remove('d-none');
        }

        let isSubmitting = false;

        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (isSubmitting) return;

            NELApi.clearFieldErrors(form);
            if (errorAlert) errorAlert.classList.add('d-none');
            if (infoAlert) infoAlert.classList.add('d-none');

            const username = form.username.value.trim();
            const password = form.password.value;

            if (!username || !password) {
                showLoginError('Please enter both username and password.');
                return;
            }

            isSubmitting = true;
            NELApi.setButtonLoading(submitBtn, true, 'Signing in...');

            try {
                await NELApi.post(
                    '/api/auth/login',
                    { username, password },
                    { redirectOn401: false }
                );
                const nextParam = NELApi.getQueryParam('next');
                const safeNext = (nextParam && nextParam.startsWith('/') && !nextParam.startsWith('//'))
                    ? nextParam
                    : '/dashboard.html';
                window.location.href = safeNext;
            } catch (err) {
                NELApi.applyFieldErrors(form, err.fieldErrors);
                showLoginError(err.message || 'Invalid username or password.');
                NELApi.setButtonLoading(submitBtn, false);
                isSubmitting = false;
            }
        });

        function showLoginError(message) {
            if (!errorAlert) return;
            errorAlert.textContent = message;
            errorAlert.classList.remove('d-none');
        }
    }

    global.NELAuth = {
        requireAdminAuth,
        initLoginPage
    };
})(window);
