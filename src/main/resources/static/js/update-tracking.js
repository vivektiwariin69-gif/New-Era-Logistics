/**
 * New Era Logistics - Update Tracking Page
 */
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await NELAuth.requireAdminAuth();
    } catch (_) {
        return;
    }

    const shipmentSelect = document.getElementById('shipmentSelect');
    const workspaceEl = document.getElementById('trackingUpdateWorkspace');
    const emptyPromptEl = document.getElementById('selectShipmentPrompt');
    const form = document.getElementById('updateTrackingForm');
    const statusSelect = document.getElementById('newStatusSelect');
    const locationInput = document.getElementById('newLocationInput');
    const descriptionInput = document.getElementById('updateDescriptionInput');
    const submitBtn = document.getElementById('submitTrackingUpdateBtn');
    const formErrorEl = document.getElementById('updateTrackingError');
    const terminalNoticeEl = document.getElementById('terminalStatusNotice');
    const delayedInfoEl = document.getElementById('delayedResumeInfo');
    const viewDetailsLink = document.getElementById('updateViewDetailsLink');

    let activeShipment = null;
    const initialId = NELApi.getQueryParam('id');

    await loadShipmentOptions();

    if (initialId) {
        shipmentSelect.value = initialId;
        await loadShipmentDetail(initialId);
    }

    shipmentSelect?.addEventListener('change', async () => {
        const id = shipmentSelect.value;
        if (!id) {
            workspaceEl?.classList.add('d-none');
            emptyPromptEl?.classList.remove('d-none');
            activeShipment = null;
            return;
        }
        window.history.replaceState({}, '', `/update-tracking.html?id=${encodeURIComponent(id)}`);
        await loadShipmentDetail(id);
    });

    let isSubmitting = false;

    form?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (isSubmitting || !activeShipment) return;

        NELApi.clearFieldErrors(form);
        formErrorEl?.classList.add('d-none');

        const payload = {
            location: locationInput.value.trim(),
            status: statusSelect.value,
            description: descriptionInput.value.trim()
        };

        if (!payload.status) {
            showFormError('Please select the next shipment status.');
            return;
        }

        isSubmitting = true;
        NELApi.setButtonLoading(submitBtn, true, 'Saving Update...');

        try {
            const updated = await NELApi.patch(
                `/api/admin/shipments/${encodeURIComponent(activeShipment.id)}/tracking`,
                payload
            );
            activeShipment = updated;
            renderShipmentContext(updated);
            descriptionInput.value = '';
            NELApi.showToast('Tracking status and location updated.', 'success');
        } catch (err) {
            NELApi.applyFieldErrors(form, err.fieldErrors);
            showFormError(err.message || 'Unable to update tracking.');
        } finally {
            NELApi.setButtonLoading(submitBtn, false);
            isSubmitting = false;
        }
    });

    async function loadShipmentOptions() {
        try {
            const data = await NELApi.get('/api/admin/shipments?page=0&size=100&sortBy=createdAt&sortDir=desc');
            const items = data.content || [];
            if (!items.length) {
                shipmentSelect.innerHTML = `<option value="">No shipments available</option>`;
                return;
            }
            const escape = NELApi.escapeHtml;
            shipmentSelect.innerHTML = [
                `<option value="">— Select a shipment —</option>`,
                ...items.map((s) =>
                    `<option value="${escape(s.id)}">${escape(s.trackingId)} · ${escape(s.customerName)} (${escape(s.statusDisplayName)})</option>`
                )
            ].join('');
        } catch (err) {
            if (shipmentSelect) {
                shipmentSelect.innerHTML = `<option value="">Unable to load shipments</option>`;
            }
            if (err.status !== 401) {
                NELApi.showToast(err.message || 'Failed to load shipments list.', 'error');
            }
        }
    }

    async function loadShipmentDetail(id) {
        formErrorEl?.classList.add('d-none');
        try {
            const shipment = await NELApi.get(`/api/admin/shipments/${encodeURIComponent(id)}`);
            activeShipment = shipment;
            emptyPromptEl?.classList.add('d-none');
            workspaceEl?.classList.remove('d-none');
            renderShipmentContext(shipment);
        } catch (err) {
            workspaceEl?.classList.add('d-none');
            emptyPromptEl?.classList.remove('d-none');
            NELApi.showToast(err.message || 'Unable to load shipment details.', 'error');
        }
    }

    function renderShipmentContext(s) {
        const escape = NELApi.escapeHtml;
        setText('ctxTrackingId', s.trackingId);
        setText('ctxCustomerName', s.customerName);
        setText('ctxRoute', `${s.source} → ${s.destination}`);
        setText('ctxCurrentLocation', s.currentLocation);
        const statusBadgeEl = document.getElementById('ctxCurrentStatus');
        if (statusBadgeEl) statusBadgeEl.innerHTML = NELApi.renderStatusBadge(s.status, s.statusDisplayName);
        if (viewDetailsLink) viewDetailsLink.href = `/shipment-details.html?id=${encodeURIComponent(s.id)}`;

        // Populate location with current location as convenient starting point
        if (locationInput) locationInput.value = s.currentLocation || '';

        // Populate ONLY valid next statuses from backend transition engine
        const allowed = s.allowedNextStatuses || [];
        if (s.terminal || allowed.length === 0) {
            statusSelect.innerHTML = `<option value="">No further updates allowed</option>`;
            statusSelect.disabled = true;
            locationInput.disabled = true;
            descriptionInput.disabled = true;
            submitBtn.disabled = true;
            terminalNoticeEl.textContent = `This shipment is in terminal status (${s.statusDisplayName}) and cannot be updated further.`;
            terminalNoticeEl.classList.remove('d-none');
            delayedInfoEl.classList.add('d-none');
        } else {
            statusSelect.disabled = false;
            locationInput.disabled = false;
            descriptionInput.disabled = false;
            submitBtn.disabled = false;
            terminalNoticeEl.classList.add('d-none');

            statusSelect.innerHTML = allowed.map((opt) =>
                `<option value="${escape(opt.value)}">${escape(opt.displayName)}${opt.value === s.status ? ' (Keep current)' : ''}</option>`
            ).join('');

            if (s.status === 'DELAYED' && s.lastNonDelayedStatus) {
                delayedInfoEl.textContent = `Delay active: previous progress (${NELApi.formatStatusLabel(s.lastNonDelayedStatus)}) is preserved so you can resume cleanly.`;
                delayedInfoEl.classList.remove('d-none');
            } else {
                delayedInfoEl.classList.add('d-none');
            }
        }

        // Update dropdown label to reflect latest status
        const selectedOption = shipmentSelect?.querySelector(`option[value="${s.id}"]`);
        if (selectedOption) {
            selectedOption.textContent = `${s.trackingId} · ${s.customerName} (${s.statusDisplayName})`;
        }

        // Render previous tracking history
        const historyEl = document.getElementById('updateHistoryPreview');
        const history = [...(s.history || [])].reverse();
        if (historyEl) {
            historyEl.innerHTML = history.length
                ? `
                    <ul class="nel-timeline">
                        ${history.map((h, i) => `
                            <li class="nel-timeline-item ${i === 0 ? 'latest' : ''}">
                                <span class="nel-timeline-marker"></span>
                                <div class="nel-timeline-card">
                                    <div class="d-flex flex-wrap justify-content-between gap-2 mb-1">
                                        ${NELApi.renderStatusBadge(h.status, h.statusDisplayName)}
                                        <span class="small text-muted">${escape(NELApi.formatDateTime(h.updatedAt))}</span>
                                    </div>
                                    <div class="fw-semibold small text-dark">${escape(h.location)}</div>
                                    <div class="small text-secondary">${escape(h.description)}</div>
                                </div>
                            </li>
                        `).join('')}
                    </ul>
                `
                : `<p class="text-muted small mb-0">No history entries yet.</p>`;
        }

        NELApi.refreshIcons();
    }

    function setText(id, value) {
        const el = document.getElementById(id);
        if (el) el.textContent = value ?? '—';
    }

    function showFormError(message) {
        if (!formErrorEl) return;
        formErrorEl.textContent = message;
        formErrorEl.classList.remove('d-none');
    }
});
