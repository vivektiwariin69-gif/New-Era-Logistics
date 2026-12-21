/**
 * New Era Logistics - Admin Shipments List, Search, Filter, Pagination & Cancel
 */
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await NELAuth.requireAdminAuth();
    } catch (_) {
        return;
    }

    const tbody = document.getElementById('shipmentsTableBody');
    const summaryEl = document.getElementById('paginationSummary');
    const controlsEl = document.getElementById('paginationControls');
    const searchForm = document.getElementById('shipmentsFilterForm');
    const searchInput = document.getElementById('searchInput');
    const statusFilter = document.getElementById('statusFilter');
    const sortDirSelect = document.getElementById('sortDirSelect');
    const resetBtn = document.getElementById('resetFiltersBtn');

    // Cancel modal elements
    const cancelModalEl = document.getElementById('cancelShipmentModal');
    const cancelModal = cancelModalEl ? new bootstrap.Modal(cancelModalEl) : null;
    const cancelForm = document.getElementById('cancelShipmentForm');
    const cancelTrackingLabel = document.getElementById('cancelModalTrackingId');
    const cancelConfirmBtn = document.getElementById('confirmCancelBtn');
    let pendingCancelId = null;

    const state = {
        page: 0,
        size: 10,
        search: NELApi.getQueryParam('search') || '',
        status: NELApi.getQueryParam('status') || '',
        sortBy: 'createdAt',
        sortDir: 'desc'
    };

    if (searchInput) searchInput.value = state.search;
    if (statusFilter) statusFilter.value = state.status;

    if (searchForm) {
        searchForm.addEventListener('submit', (e) => {
            e.preventDefault();
            state.search = searchInput.value.trim();
            state.status = statusFilter.value;
            state.sortDir = sortDirSelect.value || 'desc';
            state.page = 0;
            loadShipments();
        });
    }

    if (statusFilter) {
        statusFilter.addEventListener('change', () => {
            state.status = statusFilter.value;
            state.page = 0;
            loadShipments();
        });
    }

    if (sortDirSelect) {
        sortDirSelect.addEventListener('change', () => {
            state.sortDir = sortDirSelect.value;
            state.page = 0;
            loadShipments();
        });
    }

    if (resetBtn) {
        resetBtn.addEventListener('click', () => {
            state.search = '';
            state.status = '';
            state.sortDir = 'desc';
            state.page = 0;
            searchInput.value = '';
            statusFilter.value = '';
            sortDirSelect.value = 'desc';
            window.history.replaceState({}, '', window.location.pathname);
            loadShipments();
        });
    }

    if (cancelForm) {
        cancelForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!pendingCancelId) return;
            NELApi.setButtonLoading(cancelConfirmBtn, true, 'Cancelling...');
            try {
                await NELApi.patch(`/api/admin/shipments/${encodeURIComponent(pendingCancelId)}/cancel`, {
                    location: cancelForm.location.value.trim() || null,
                    reason: cancelForm.reason.value.trim() || null
                });
                NELApi.showToast('Shipment cancelled and recorded in tracking history.', 'success');
                cancelModal?.hide();
                cancelForm.reset();
                pendingCancelId = null;
                await loadShipments();
            } catch (err) {
                NELApi.showToast(err.message || 'Failed to cancel shipment.', 'error');
            } finally {
                NELApi.setButtonLoading(cancelConfirmBtn, false);
            }
        });
    }

    await loadShipments();

    async function loadShipments() {
        tbody.innerHTML = `
            <tr>
                <td colspan="8" class="text-center py-4 text-muted">
                    <span class="nel-spinner me-2"></span>Loading shipments...
                </td>
            </tr>
        `;

        const params = new URLSearchParams({
            page: String(state.page),
            size: String(state.size),
            sortBy: state.sortBy,
            sortDir: state.sortDir
        });
        if (state.search) params.set('search', state.search);
        if (state.status) params.set('status', state.status);

        try {
            const pageData = await NELApi.get(`/api/admin/shipments?${params.toString()}`);
            renderTable(pageData.content || []);
            renderPagination(pageData);
        } catch (err) {
            if (err.status !== 401) {
                tbody.innerHTML = `
                    <tr>
                        <td colspan="8" class="text-center py-4 text-danger">${NELApi.escapeHtml(err.message || 'Failed to load shipments.')}</td>
                    </tr>
                `;
                NELApi.showToast(err.message || 'Failed to load shipments.', 'error');
            }
        }
    }

    function renderTable(shipments) {
        const escape = NELApi.escapeHtml;
        if (!shipments.length) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" class="text-center py-5 text-muted">
                        No shipments match your current search or filter.
                    </td>
                </tr>
            `;
            NELApi.refreshIcons();
            return;
        }

        tbody.innerHTML = shipments.map((s) => `
            <tr>
                <td>
                    <a href="/shipment-details.html?id=${encodeURIComponent(s.id)}" class="nel-tracking-id text-decoration-none">
                        ${escape(s.trackingId)}
                    </a>
                </td>
                <td>
                    <div class="fw-medium">${escape(s.customerName)}</div>
                    <div class="small text-muted">${escape(s.phoneNumber)}</div>
                </td>
                <td class="small text-secondary">${escape(s.source)} → ${escape(s.destination)}</td>
                <td class="small">
                    <div>${escape(s.material)}</div>
                    <div class="text-muted">${escape(NELApi.formatWeight(s.weight))}</div>
                </td>
                <td class="small">${escape(s.currentLocation)}</td>
                <td>${NELApi.renderStatusBadge(s.status, s.statusDisplayName)}</td>
                <td class="small text-muted">${escape(NELApi.formatDate(s.createdAt))}</td>
                <td class="text-end text-nowrap">
                    <a href="/shipment-details.html?id=${encodeURIComponent(s.id)}" class="table-action-btn" title="View details">
                        <i data-lucide="eye" style="width:15px;height:15px;"></i>
                    </a>
                    <a href="/edit-shipment.html?id=${encodeURIComponent(s.id)}" class="table-action-btn ms-1" title="Edit shipment">
                        <i data-lucide="pencil" style="width:15px;height:15px;"></i>
                    </a>
                    <a href="/update-tracking.html?id=${encodeURIComponent(s.id)}" class="table-action-btn ms-1" title="Update tracking">
                        <i data-lucide="navigation" style="width:15px;height:15px;"></i>
                    </a>
                    <button
                        type="button"
                        class="table-action-btn danger ms-1"
                        title="${s.canCancel ? 'Cancel shipment' : 'Cannot cancel shipment'}"
                        data-cancel-id="${escape(s.id)}"
                        data-cancel-tracking="${escape(s.trackingId)}"
                        data-cancel-location="${escape(s.currentLocation)}"
                        ${s.canCancel ? '' : 'disabled'}
                    >
                        <i data-lucide="x-circle" style="width:15px;height:15px;"></i>
                    </button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('[data-cancel-id]').forEach((btn) => {
            btn.addEventListener('click', () => {
                pendingCancelId = btn.dataset.cancelId;
                if (cancelTrackingLabel) cancelTrackingLabel.textContent = btn.dataset.cancelTracking;
                if (cancelForm) {
                    cancelForm.location.value = btn.dataset.cancelLocation || '';
                    cancelForm.reason.value = '';
                }
                cancelModal?.show();
            });
        });

        NELApi.refreshIcons();
    }

    function renderPagination(pageData) {
        const total = pageData.totalElements || 0;
        const start = total === 0 ? 0 : pageData.page * pageData.size + 1;
        const end = Math.min((pageData.page + 1) * pageData.size, total);
        if (summaryEl) {
            summaryEl.textContent = `Showing ${start}–${end} of ${total} shipment${total === 1 ? '' : 's'}`;
        }

        if (!controlsEl) return;
        const totalPages = pageData.totalPages || 0;
        if (totalPages <= 1) {
            controlsEl.innerHTML = '';
            return;
        }

        const items = [];
        items.push(`
            <li class="page-item ${pageData.first ? 'disabled' : ''}">
                <button class="page-link" type="button" data-page="${pageData.page - 1}">Previous</button>
            </li>
        `);

        const windowStart = Math.max(0, pageData.page - 2);
        const windowEnd = Math.min(totalPages - 1, pageData.page + 2);
        for (let p = windowStart; p <= windowEnd; p++) {
            items.push(`
                <li class="page-item ${p === pageData.page ? 'active' : ''}">
                    <button class="page-link" type="button" data-page="${p}">${p + 1}</button>
                </li>
            `);
        }

        items.push(`
            <li class="page-item ${pageData.last ? 'disabled' : ''}">
                <button class="page-link" type="button" data-page="${pageData.page + 1}">Next</button>
            </li>
        `);

        controlsEl.innerHTML = items.join('');
        controlsEl.querySelectorAll('[data-page]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const targetPage = Number(btn.dataset.page);
                if (targetPage >= 0 && targetPage < totalPages && targetPage !== state.page) {
                    state.page = targetPage;
                    loadShipments();
                }
            });
        });
    }
});
