/**
 * New Era Logistics - Edit Shipment Page
 */
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await NELAuth.requireAdminAuth();
    } catch (_) {
        return;
    }

    const shipmentId = NELApi.getQueryParam('id');
    const loadingEl = document.getElementById('editLoadingState');
    const errorEl = document.getElementById('editErrorAlert');
    const form = document.getElementById('editShipmentForm');
    const saveBtn = document.getElementById('saveShipmentBtn');
    const trackingIdInput = document.getElementById('editTrackingId');
    const backToDetailsLink = document.getElementById('backToDetailsLink');

    if (!shipmentId) {
        loadingEl?.classList.add('d-none');
        showError('No shipment ID provided. Please select a shipment from the Shipments list.');
        return;
    }

    if (backToDetailsLink) {
        backToDetailsLink.href = `/shipment-details.html?id=${encodeURIComponent(shipmentId)}`;
    }

    try {
        const shipment = await NELApi.get(`/api/admin/shipments/${encodeURIComponent(shipmentId)}`);
        trackingIdInput.value = shipment.trackingId;
        form.customerName.value = shipment.customerName;
        form.phoneNumber.value = shipment.phoneNumber;
        form.source.value = shipment.source;
        form.destination.value = shipment.destination;
        form.material.value = shipment.material;
        form.weight.value = shipment.weight;
        const statusContainer = document.getElementById('editCurrentStatus');
        if (statusContainer) {
            statusContainer.innerHTML = NELApi.renderStatusBadge(shipment.status, shipment.statusDisplayName);
        }
        loadingEl?.classList.add('d-none');
        form.classList.remove('d-none');
        NELApi.refreshIcons();
    } catch (err) {
        loadingEl?.classList.add('d-none');
        showError(err.message || 'Unable to load shipment.');
        return;
    }

    let isSubmitting = false;

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (isSubmitting) return;

        NELApi.clearFieldErrors(form);
        errorEl?.classList.add('d-none');

        const payload = {
            customerName: form.customerName.value.trim(),
            phoneNumber: form.phoneNumber.value.trim(),
            source: form.source.value.trim(),
            destination: form.destination.value.trim(),
            material: form.material.value.trim(),
            weight: Number(form.weight.value)
        };

        isSubmitting = true;
        NELApi.setButtonLoading(saveBtn, true, 'Saving Changes...');

        try {
            await NELApi.put(`/api/admin/shipments/${encodeURIComponent(shipmentId)}`, payload);
            NELApi.showToast('Shipment details updated successfully.', 'success');
            window.setTimeout(() => {
                window.location.href = `/shipment-details.html?id=${encodeURIComponent(shipmentId)}`;
            }, 650);
        } catch (err) {
            NELApi.applyFieldErrors(form, err.fieldErrors);
            showError(err.message || 'Unable to update shipment.');
            NELApi.setButtonLoading(saveBtn, false);
            isSubmitting = false;
        }
    });

    function showError(message) {
        if (!errorEl) return;
        errorEl.textContent = message;
        errorEl.classList.remove('d-none');
    }
});
