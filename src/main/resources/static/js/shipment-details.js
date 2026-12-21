/**
 * New Era Logistics - Admin Shipment Details Page
 */
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await NELAuth.requireAdminAuth();
    } catch (_) {
        return;
    }

    const shipmentId = NELApi.getQueryParam('id');
    const loadingEl = document.getElementById('detailsLoadingState');
    const errorEl = document.getElementById('detailsErrorAlert');
    const contentEl = document.getElementById('detailsContent');

    const cancelModalEl = document.getElementById('cancelShipmentModal');
    const cancelModal = cancelModalEl ? new bootstrap.Modal(cancelModalEl) : null;
    const cancelForm = document.getElementById('cancelShipmentForm');
    const cancelConfirmBtn = document.getElementById('confirmCancelBtn');

    if (!shipmentId) {
        loadingEl?.classList.add('d-none');
        showError('Missing shipment ID. Please choose a shipment from the Shipments page.');
        return;
    }

    let currentShipment = null;

    cancelForm?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentShipment) return;
        NELApi.setButtonLoading(cancelConfirmBtn, true, 'Cancelling...');
        try {
            const updated = await NELApi.patch(
                `/api/admin/shipments/${encodeURIComponent(currentShipment.id)}/cancel`,
                {
                    location: cancelForm.location.value.trim() || null,
                    reason: cancelForm.reason.value.trim() || null
                }
            );
            currentShipment = updated;
            renderDetails(updated);
            cancelModal?.hide();
            NELApi.showToast('Shipment cancelled successfully.', 'success');
        } catch (err) {
            NELApi.showToast(err.message || 'Unable to cancel shipment.', 'error');
        } finally {
            NELApi.setButtonLoading(cancelConfirmBtn, false);
        }
    });

    await loadDetails();

    async function loadDetails() {
        try {
            const data = await NELApi.get(`/api/admin/shipments/${encodeURIComponent(shipmentId)}`);
            currentShipment = data;
            renderDetails(data);
            loadingEl?.classList.add('d-none');
            contentEl?.classList.remove('d-none');
        } catch (err) {
            loadingEl?.classList.add('d-none');
            showError(err.message || 'Unable to load shipment details.');
        }
    }

    function renderDetails(s) {
        const escape = NELApi.escapeHtml;
        setText('detailTrackingId', s.trackingId);
        setText('detailCustomerName', s.customerName);
        setText('detailPhone', s.phoneNumber);
        setText('detailSource', s.source);
        setText('detailDestination', s.destination);
        setText('detailMaterial', s.material);
        setText('detailWeight', NELApi.formatWeight(s.weight));
        setText('detailCurrentLocation', s.currentLocation);
        setText('detailCreatedAt', NELApi.formatDateTime(s.createdAt));
        setText('detailUpdatedAt', NELApi.formatDateTime(s.updatedAt));
        setText('detailHistoryCount', `${(s.history || []).length} Updates`);

        const badgeEl = document.getElementById('detailStatusBadge');
        if (badgeEl) badgeEl.innerHTML = NELApi.renderStatusBadge(s.status, s.statusDisplayName);

        const editBtn = document.getElementById('detailEditBtn');
        if (editBtn) editBtn.href = `/edit-shipment.html?id=${encodeURIComponent(s.id)}`;

        const trackBtn = document.getElementById('detailUpdateTrackingBtn');
        if (trackBtn) {
            trackBtn.href = `/update-tracking.html?id=${encodeURIComponent(s.id)}`;
            trackBtn.classList.toggle('disabled', Boolean(s.terminal));
            if (s.terminal) {
                trackBtn.setAttribute('aria-disabled', 'true');
            } else {
                trackBtn.removeAttribute('aria-disabled');
            }
        }

        const publicLink = document.getElementById('detailPublicTrackLink');
        if (publicLink) publicLink.href = `/tracking.html?trackingId=${encodeURIComponent(s.trackingId)}`;

        const cancelBtn = document.getElementById('detailCancelBtn');
        if (cancelBtn) {
            cancelBtn.disabled = !s.canCancel;
            cancelBtn.onclick = () => {
                if (cancelForm) {
                    cancelForm.location.value = s.currentLocation || '';
                    cancelForm.reason.value = '';
                }
                setText('cancelModalTrackingId', s.trackingId);
                cancelModal?.show();
            };
        }

        const copyBtn = document.getElementById('detailCopyTrackingBtn');
        if (copyBtn) {
            copyBtn.onclick = () => {
                navigator.clipboard?.writeText(s.trackingId)
                    .then(() => NELApi.showToast('Tracking ID copied.', 'success'))
                    .catch(() => NELApi.showToast('Copy failed.', 'warning'));
            };
        }

        const delayedNotice = document.getElementById('detailDelayedNotice');
        if (delayedNotice) {
            if (s.status === 'DELAYED' && s.lastNonDelayedStatus) {
                delayedNotice.textContent = `Shipment is currently delayed. Last progress status preserved: ${NELApi.formatStatusLabel(s.lastNonDelayedStatus)}.`;
                delayedNotice.classList.remove('d-none');
            } else {
                delayedNotice.classList.add('d-none');
            }
        }

        const timelineEl = document.getElementById('detailHistoryTimeline');
        const history = [...(s.history || [])].reverse();
        if (timelineEl) {
            if (!history.length) {
                timelineEl.innerHTML = `<p class="text-muted mb-0">No history entries recorded.</p>`;
            } else {
                timelineEl.innerHTML = `
                    <ul class="nel-timeline">
                        ${history.map((item, idx) => `
                            <li class="nel-timeline-item ${idx === 0 ? 'latest' : ''}">
                                <span class="nel-timeline-marker"></span>
                                <div class="nel-timeline-card">
                                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                                        ${NELApi.renderStatusBadge(item.status, item.statusDisplayName)}
                                        <span class="small text-muted">${escape(NELApi.formatDateTime(item.updatedAt))}</span>
                                    </div>
                                    <div class="fw-semibold text-dark d-flex align-items-center gap-1 mb-1">
                                        <i data-lucide="map-pin" style="width:15px;height:15px;color:#E86A17;"></i>
                                        ${escape(item.location)}
                                    </div>
                                    <div class="small text-secondary">${escape(item.description)}</div>
                                </div>
                            </li>
                        `).join('')}
                    </ul>
                `;
            }
        }

        NELApi.refreshIcons();
    }

    function setText(id, val) {
        const el = document.getElementById(id);
        if (el) el.textContent = val ?? '—';
    }

    function showError(msg) {
        if (!errorEl) return;
        errorEl.textContent = msg;
        errorEl.classList.remove('d-none');
    }
});
