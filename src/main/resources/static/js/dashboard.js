/**
 * New Era Logistics - Admin Dashboard
 */
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await NELAuth.requireAdminAuth();
    } catch (_) {
        return;
    }

    NELApi.refreshIcons();

    const recentBody = document.getElementById('recentShipmentsBody');
    const searchForm = document.getElementById('dashboardSearchForm');
    const searchInput = document.getElementById('dashboardSearchInput');
    const statusFilter = document.getElementById('dashboardStatusFilter');
    const refreshBtn = document.getElementById('dashboardRefreshBtn');

    if (searchForm) {
        searchForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const params = new URLSearchParams();
            if (searchInput.value.trim()) params.set('search', searchInput.value.trim());
            if (statusFilter.value) params.set('status', statusFilter.value);
            window.location.href = `/shipments.html${params.toString() ? '?' + params.toString() : ''}`;
        });
    }

    if (refreshBtn) {
        refreshBtn.addEventListener('click', loadDashboard);
    }

    await loadDashboard();

    async function loadDashboard() {
        if (recentBody) {
            recentBody.innerHTML = `
                <tr>
                    <td colspan="7" class="text-center py-4 text-muted">
                        <span class="nel-spinner me-2"></span>Loading dashboard data...
                    </td>
                </tr>
            `;
        }
        try {
            const data = await NELApi.get('/api/admin/dashboard');
            setStat('statTotal', data.totalShipments);
            setStat('statBooked', data.bookedShipments);
            setStat('statInTransit', (data.inTransitShipments || 0) + (data.arrivedAtHubShipments || 0) + (data.outForDeliveryShipments || 0));
            setStat('statDelivered', data.deliveredShipments);
            setStat('statDelayed', data.delayedShipments);

            renderRecentShipments(data.recentShipments || []);
        } catch (err) {
            if (err.status !== 401) {
                NELApi.showToast(err.message || 'Failed to load dashboard data.', 'error');
                if (recentBody) {
                    recentBody.innerHTML = `
                        <tr>
                            <td colspan="7" class="text-center py-4 text-danger">${NELApi.escapeHtml(err.message || 'Error loading data')}</td>
                        </tr>
                    `;
                }
            }
        }
    }

    function setStat(id, value) {
        const el = document.getElementById(id);
        if (el) el.textContent = Number(value || 0).toLocaleString();
    }

    function renderRecentShipments(shipments) {
        if (!recentBody) return;
        const escape = NELApi.escapeHtml;

        if (!shipments.length) {
            recentBody.innerHTML = `
                <tr>
                    <td colspan="7" class="text-center py-5 text-muted">
                        <div class="mb-2">No shipments booked yet.</div>
                        <a href="/create-shipment.html" class="btn btn-sm btn-nel-primary">
                            <i data-lucide="plus" style="width:15px;height:15px;"></i> Create First Shipment
                        </a>
                    </td>
                </tr>
            `;
            NELApi.refreshIcons();
            return;
        }

        recentBody.innerHTML = shipments.map((s) => `
            <tr>
                <td>
                    <a href="/shipment-details.html?id=${encodeURIComponent(s.id)}" class="nel-tracking-id text-decoration-none">
                        ${escape(s.trackingId)}
                    </a>
                </td>
                <td class="fw-medium">${escape(s.customerName)}</td>
                <td class="text-secondary small">${escape(s.source)} → ${escape(s.destination)}</td>
                <td class="small">${escape(s.currentLocation)}</td>
                <td>${NELApi.renderStatusBadge(s.status, s.statusDisplayName)}</td>
                <td class="text-muted small">${escape(NELApi.formatDate(s.createdAt))}</td>
                <td class="text-end text-nowrap">
                    <a href="/shipment-details.html?id=${encodeURIComponent(s.id)}" class="table-action-btn" title="View details">
                        <i data-lucide="eye" style="width:15px;height:15px;"></i>
                    </a>
                    <a href="/update-tracking.html?id=${encodeURIComponent(s.id)}" class="table-action-btn ms-1" title="Update tracking">
                        <i data-lucide="navigation" style="width:15px;height:15px;"></i>
                    </a>
                </td>
            </tr>
        `).join('');

        NELApi.refreshIcons();
    }
});
