/**
 * New Era Logistics - Public Shipment Tracking Page
 */
document.addEventListener('DOMContentLoaded', () => {
    NELApi.refreshIcons();

    const yearEl = document.getElementById('footerYear');
    if (yearEl) yearEl.textContent = new Date().getFullYear();

    const form = document.getElementById('trackingSearchForm');
    const input = document.getElementById('trackingIdInput');
    const searchBtn = document.getElementById('trackingSearchBtn');
    const stateIdle = document.getElementById('trackingIdleState');
    const stateLoading = document.getElementById('trackingLoadingState');
    const stateError = document.getElementById('trackingErrorState');
    const errorMessageEl = document.getElementById('trackingErrorMessage');
    const resultContainer = document.getElementById('trackingResultContainer');

    const PROGRESS_STEPS = [
        { key: 'BOOKED', label: 'Booked' },
        { key: 'PICKED_UP', label: 'Picked Up' },
        { key: 'IN_TRANSIT', label: 'In Transit' },
        { key: 'OUT_FOR_DELIVERY', label: 'Out for Delivery' },
        { key: 'DELIVERED', label: 'Delivered' }
    ];

    const STEP_INDEX_MAP = {
        BOOKED: 0,
        PICKED_UP: 1,
        IN_TRANSIT: 2,
        ARRIVED_AT_HUB: 2,
        DELAYED: 2,
        OUT_FOR_DELIVERY: 3,
        FAILED_DELIVERY: 3,
        DELIVERED: 4,
        CANCELLED: -1,
        RETURNED: -1
    };

    const initialTrackingId = NELApi.getQueryParam('trackingId');
    if (initialTrackingId) {
        input.value = initialTrackingId.trim();
        lookupShipment(initialTrackingId.trim());
    }

    if (form) {
        form.addEventListener('submit', (event) => {
            event.preventDefault();
            const value = input.value.trim().toUpperCase();
            if (!value) {
                showError('Please enter a valid tracking ID.');
                input.focus();
                return;
            }
            const newUrl = `${window.location.pathname}?trackingId=${encodeURIComponent(value)}`;
            window.history.replaceState({}, '', newUrl);
            lookupShipment(value);
        });
    }

    async function lookupShipment(trackingId) {
        toggleState('loading');
        NELApi.setButtonLoading(searchBtn, true, 'Tracking...');

        try {
            const data = await NELApi.get(
                `/api/public/shipments/track/${encodeURIComponent(trackingId)}`,
                { redirectOn401: false }
            );
            renderResult(data);
            toggleState('result');
        } catch (err) {
            showError(err.message || `No shipment found with tracking ID "${trackingId}".`);
        } finally {
            NELApi.setButtonLoading(searchBtn, false);
        }
    }

    function showError(message) {
        if (errorMessageEl) errorMessageEl.textContent = message;
        toggleState('error');
    }

    function toggleState(state) {
        stateIdle.classList.toggle('d-none', state !== 'idle');
        stateLoading.classList.toggle('d-none', state !== 'loading');
        stateError.classList.toggle('d-none', state !== 'error');
        resultContainer.classList.toggle('d-none', state !== 'result');
        NELApi.refreshIcons();
    }

    function renderResult(shipment) {
        const escape = NELApi.escapeHtml;
        const events = Array.isArray(shipment.trackingHistory) ? shipment.trackingHistory : [];
        const latestFirst = [...events].reverse();

        // Compute progress step index (if DELAYED, fall back to last non-delayed milestone)
        let progressStatus = shipment.status;
        if (progressStatus === 'DELAYED') {
            for (let i = events.length - 1; i >= 0; i--) {
                if (events[i].status !== 'DELAYED') {
                    progressStatus = events[i].status;
                    break;
                }
            }
        }
        const activeIdx = STEP_INDEX_MAP[progressStatus] ?? -1;

        const isException = ['CANCELLED', 'RETURNED', 'DELAYED', 'FAILED_DELIVERY'].includes(shipment.status);
        const exceptionBanner = isException
            ? `
                <div class="alert alert-warning d-flex align-items-center gap-2 mb-0 mt-3" role="alert">
                    <i data-lucide="alert-triangle" style="width:18px;height:18px;flex-shrink:0;"></i>
                    <div>Current status: <strong>${escape(shipment.statusDisplayName)}</strong>. See the tracking timeline below for the latest details.</div>
                </div>
            `
            : '';

        const progressHtml = (activeIdx >= 0)
            ? `
                <div class="nel-progress-steps">
                    ${PROGRESS_STEPS.map((step, index) => {
                        const cls = index < activeIdx ? 'done' : (index === activeIdx ? 'active' : '');
                        const icon = index < activeIdx
                            ? '<i data-lucide="check" style="width:14px;height:14px;"></i>'
                            : `${index + 1}`;
                        return `
                            <div class="nel-progress-step ${cls}">
                                <div class="nel-progress-dot">${icon}</div>
                                <div class="nel-progress-label">${escape(step.label)}</div>
                            </div>
                        `;
                    }).join('')}
                </div>
            `
            : '';

        const timelineHtml = latestFirst.length === 0
            ? `<p class="text-muted mb-0">No tracking updates recorded yet.</p>`
            : `
                <ul class="nel-timeline">
                    ${latestFirst.map((ev, index) => `
                        <li class="nel-timeline-item ${index === 0 ? 'latest' : ''}">
                            <span class="nel-timeline-marker"></span>
                            <div class="nel-timeline-card">
                                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                                    ${NELApi.renderStatusBadge(ev.status, ev.statusDisplayName)}
                                    <span class="text-muted small">${escape(NELApi.formatDateTime(ev.updatedAt))}</span>
                                </div>
                                <div class="fw-semibold text-dark d-flex align-items-center gap-1 mb-1">
                                    <i data-lucide="map-pin" style="width:15px;height:15px;color:#E86A17;"></i>
                                    ${escape(ev.location)}
                                </div>
                                <div class="text-secondary small mb-0">${escape(ev.description)}</div>
                            </div>
                        </li>
                    `).join('')}
                </ul>
            `;

        resultContainer.innerHTML = `
            <div class="nel-card mb-4">
                <div class="d-flex flex-wrap justify-content-between align-items-start gap-3 pb-3 border-bottom">
                    <div>
                        <div class="text-muted small fw-semibold text-uppercase mb-1">Tracking ID</div>
                        <div class="d-flex align-items-center gap-2 flex-wrap">
                            <h2 class="h4 fw-bold nel-tracking-id mb-0">${escape(shipment.trackingId)}</h2>
                            <button type="button" class="btn btn-sm btn-nel-outline" id="copyPublicTrackingBtn">
                                <i data-lucide="copy" style="width:14px;height:14px;"></i> Copy
                            </button>
                        </div>
                    </div>
                    <div class="text-md-end">
                        <div class="text-muted small fw-semibold text-uppercase mb-1">Current Status</div>
                        ${NELApi.renderStatusBadge(shipment.status, shipment.statusDisplayName)}
                    </div>
                </div>

                ${progressHtml}
                ${exceptionBanner}

                <div class="row g-3 mt-3 pt-3 border-top">
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Customer Name</div>
                        <div class="detail-value">${escape(shipment.customerName)}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Current Location</div>
                        <div class="detail-value text-break">${escape(shipment.currentLocation)}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Origin (Source)</div>
                        <div class="detail-value">${escape(shipment.source)}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Destination</div>
                        <div class="detail-value">${escape(shipment.destination)}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Material</div>
                        <div class="detail-value">${escape(shipment.material)}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Weight</div>
                        <div class="detail-value">${escape(NELApi.formatWeight(shipment.weight))}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Booking Date</div>
                        <div class="detail-value">${escape(NELApi.formatDateTime(shipment.bookingDate))}</div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="detail-label">Last Updated</div>
                        <div class="detail-value">${escape(NELApi.formatDateTime(shipment.lastUpdated))}</div>
                    </div>
                </div>
            </div>

            <div class="nel-card">
                <div class="d-flex justify-content-between align-items-center mb-3 pb-2 border-bottom">
                    <h3 class="h5 fw-bold mb-0" style="color:var(--nel-navy);">Tracking History</h3>
                    <span class="badge bg-light text-dark border">${events.length} ${events.length === 1 ? 'Update' : 'Updates'}</span>
                </div>
                ${timelineHtml}
            </div>
        `;

        const copyBtn = document.getElementById('copyPublicTrackingBtn');
        if (copyBtn) {
            copyBtn.addEventListener('click', () => {
                navigator.clipboard?.writeText(shipment.trackingId)
                    .then(() => NELApi.showToast('Tracking ID copied to clipboard.', 'success'))
                    .catch(() => NELApi.showToast('Unable to copy automatically.', 'warning'));
            });
        }
        NELApi.refreshIcons();
    }
});
