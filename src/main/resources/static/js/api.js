/**
 * New Era Logistics - Centralized API & UI Utility Module
 * Handles session-based fetch requests, CSRF tokens, HTTP error parsing,
 * notifications, formatting, and safe HTML escaping.
 */
(function (global) {
    'use strict';

    let csrfCache = null;

    function getCookie(name) {
        const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
        const match = document.cookie.match(new RegExp('(?:^|;\\s*)' + escaped + '=([^;]*)'));
        return match ? decodeURIComponent(match[1]) : null;
    }

    async function ensureCsrfToken(forceRefresh = false) {
        const cookieToken = getCookie('XSRF-TOKEN');
        if (cookieToken && !forceRefresh) {
            csrfCache = { headerName: 'X-XSRF-TOKEN', token: cookieToken };
            return csrfCache;
        }
        try {
            const response = await fetch('/api/auth/csrf', {
                method: 'GET',
                credentials: 'same-origin',
                headers: { Accept: 'application/json' }
            });
            if (response.ok) {
                const data = await response.json();
                const latestCookie = getCookie('XSRF-TOKEN');
                csrfCache = {
                    headerName: data.headerName || 'X-XSRF-TOKEN',
                    token: latestCookie || data.token
                };
                return csrfCache;
            }
        } catch (err) {
            console.error('Failed to fetch CSRF token:', err);
        }
        return csrfCache;
    }

    async function request(url, options = {}) {
        const method = (options.method || 'GET').toUpperCase();
        const isMutating = !['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method);

        const headers = {
            Accept: 'application/json',
            ...(options.headers || {})
        };

        if (options.body !== undefined && options.body !== null && !headers['Content-Type']) {
            headers['Content-Type'] = 'application/json';
        }

        if (isMutating) {
            const csrf = await ensureCsrfToken();
            if (csrf && csrf.token) {
                headers[csrf.headerName || 'X-XSRF-TOKEN'] = csrf.token;
            }
        }

        const fetchOptions = {
            method,
            credentials: 'same-origin',
            headers
        };

        if (options.body !== undefined && options.body !== null) {
            fetchOptions.body = typeof options.body === 'string'
                ? options.body
                : JSON.stringify(options.body);
        }

        let response = await fetch(url, fetchOptions);

        // Retry once if CSRF token expired/missing after session change
        if (isMutating && response.status === 403 && !options._retriedCsrf) {
            const clonedText = await response.clone().text();
            if (clonedText.toLowerCase().includes('csrf') || !getCookie('XSRF-TOKEN')) {
                await ensureCsrfToken(true);
                return request(url, { ...options, _retriedCsrf: true });
            }
        }

        if (response.status === 401 && options.redirectOn401 !== false) {
            if (!window.location.pathname.endsWith('/login.html')) {
                const next = encodeURIComponent(window.location.pathname + window.location.search);
                window.location.href = `/login.html?next=${next}`;
            }
        }

        const contentType = response.headers.get('content-type') || '';
        const isJson = contentType.includes('application/json');
        const payload = response.status === 204
            ? null
            : (isJson ? await response.json().catch(() => null) : await response.text().catch(() => ''));

        if (!response.ok) {
            const message = (payload && typeof payload === 'object' && payload.message)
                ? payload.message
                : getDefaultErrorMessage(response.status);
            const error = new Error(message);
            error.status = response.status;
            error.fieldErrors = (payload && typeof payload === 'object' && payload.fieldErrors) || null;
            error.payload = payload;
            throw error;
        }

        return payload;
    }

    function getDefaultErrorMessage(status) {
        switch (status) {
            case 400: return 'Please check your input and try again.';
            case 401: return 'Authentication required. Please log in.';
            case 403: return 'You do not have permission to perform this action.';
            case 404: return 'The requested record was not found.';
            case 409: return 'A conflict occurred with existing data.';
            default: return 'An unexpected error occurred. Please try again.';
        }
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatDateTime(isoString) {
        if (!isoString) return '—';
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) return '—';
        return new Intl.DateTimeFormat(undefined, {
            year: 'numeric',
            month: 'short',
            day: '2-digit',
            hour: '2-digit',
            minute: '2-digit'
        }).format(date);
    }

    function formatDate(isoString) {
        if (!isoString) return '—';
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) return '—';
        return new Intl.DateTimeFormat(undefined, {
            year: 'numeric',
            month: 'short',
            day: '2-digit'
        }).format(date);
    }

    function formatWeight(weight) {
        if (weight === null || weight === undefined || weight === '') return '—';
        const num = Number(weight);
        if (Number.isNaN(num)) return escapeHtml(weight);
        return `${num.toFixed(2)} kg`;
    }

    function renderStatusBadge(status, displayName) {
        const safeStatus = escapeHtml(status || 'BOOKED');
        const label = escapeHtml(displayName || formatStatusLabel(status));
        return `<span class="status-badge status-${safeStatus}">${label}</span>`;
    }

    function formatStatusLabel(status) {
        if (!status) return 'Unknown';
        return String(status)
            .toLowerCase()
            .replace(/_/g, ' ')
            .replace(/\b\w/g, (ch) => ch.toUpperCase());
    }

    function getToastContainer() {
        let container = document.getElementById('nelToastContainer');
        if (!container) {
            container = document.createElement('div');
            container.id = 'nelToastContainer';
            container.className = 'nel-toast-container';
            document.body.appendChild(container);
        }
        return container;
    }

    function showToast(message, type = 'info', durationMs = 4200) {
        const container = getToastContainer();
        const toast = document.createElement('div');
        toast.className = `nel-toast ${type}`;
        toast.setAttribute('role', 'status');
        const iconName = type === 'success'
            ? 'check-circle-2'
            : (type === 'error' ? 'alert-circle' : (type === 'warning' ? 'alert-triangle' : 'info'));
        const iconColor = type === 'success'
            ? '#059669'
            : (type === 'error' ? '#DC2626' : (type === 'warning' ? '#D97706' : '#0B2545'));

        toast.innerHTML = `
            <i data-lucide="${iconName}" style="width:18px;height:18px;color:${iconColor};flex-shrink:0;margin-top:2px;"></i>
            <div style="flex:1;line-height:1.4;">${escapeHtml(message)}</div>
            <button type="button" aria-label="Dismiss" style="border:none;background:none;color:#64748B;cursor:pointer;padding:0;line-height:1;">
                <i data-lucide="x" style="width:16px;height:16px;"></i>
            </button>
        `;
        const closeBtn = toast.querySelector('button');
        closeBtn.addEventListener('click', () => toast.remove());
        container.appendChild(toast);
        refreshIcons();

        window.setTimeout(() => {
            if (toast.parentNode) toast.remove();
        }, durationMs);
    }

    function setButtonLoading(button, isLoading, loadingText = 'Processing...') {
        if (!button) return;
        if (isLoading) {
            if (!button.dataset.originalHtml) {
                button.dataset.originalHtml = button.innerHTML;
            }
            button.disabled = true;
            button.innerHTML = `<span class="nel-spinner" aria-hidden="true"></span><span>${escapeHtml(loadingText)}</span>`;
        } else {
            button.disabled = false;
            if (button.dataset.originalHtml) {
                button.innerHTML = button.dataset.originalHtml;
                delete button.dataset.originalHtml;
            }
            refreshIcons();
        }
    }

    function clearFieldErrors(form) {
        if (!form) return;
        form.querySelectorAll('.is-invalid').forEach((el) => el.classList.remove('is-invalid'));
        form.querySelectorAll('.invalid-feedback[data-dynamic="true"]').forEach((el) => el.remove());
    }

    function applyFieldErrors(form, fieldErrors) {
        if (!form || !fieldErrors) return;
        Object.entries(fieldErrors).forEach(([field, msg]) => {
            const input = form.querySelector(`[name="${field}"]`);
            if (!input) return;
            input.classList.add('is-invalid');
            const feedback = document.createElement('div');
            feedback.className = 'invalid-feedback';
            feedback.dataset.dynamic = 'true';
            feedback.textContent = msg;
            input.insertAdjacentElement('afterend', feedback);
        });
    }

    function getQueryParam(name) {
        return new URLSearchParams(window.location.search).get(name);
    }

    function refreshIcons() {
        if (global.lucide && typeof global.lucide.createIcons === 'function') {
            global.lucide.createIcons();
        }
    }

    function initAdminSidebar() {
        const toggleBtn = document.getElementById('sidebarToggleBtn');
        const sidebar = document.getElementById('adminSidebar');
        const backdrop = document.getElementById('adminBackdrop');
        if (!toggleBtn || !sidebar) return;

        const close = () => {
            sidebar.classList.remove('open');
            if (backdrop) backdrop.classList.remove('show');
        };

        toggleBtn.addEventListener('click', () => {
            sidebar.classList.toggle('open');
            if (backdrop) backdrop.classList.toggle('show', sidebar.classList.contains('open'));
        });

        if (backdrop) backdrop.addEventListener('click', close);
    }

    global.NELApi = {
        request,
        ensureCsrfToken,
        get: (url, opts) => request(url, { ...opts, method: 'GET' }),
        post: (url, body, opts) => request(url, { ...opts, method: 'POST', body }),
        put: (url, body, opts) => request(url, { ...opts, method: 'PUT', body }),
        patch: (url, body, opts) => request(url, { ...opts, method: 'PATCH', body }),
        escapeHtml,
        formatDateTime,
        formatDate,
        formatWeight,
        renderStatusBadge,
        formatStatusLabel,
        showToast,
        setButtonLoading,
        clearFieldErrors,
        applyFieldErrors,
        getQueryParam,
        refreshIcons,
        initAdminSidebar
    };
})(window);
