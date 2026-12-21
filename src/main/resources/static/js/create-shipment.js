/**
 * New Era Logistics - Create Shipment Page
 */
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await NELAuth.requireAdminAuth();
    } catch (_) {
        return;
    }

    const form = document.getElementById('createShipmentForm');
    const errorAlert = document.getElementById('createShipmentError');
    const successBox = document.getElementById('createdShipmentSuccess');
    const submitBtn = document.getElementById('createShipmentBtn');
    const trackingIdDisplay = document.getElementById('generatedTrackingId');
    const copyBtn = document.getElementById('copyGeneratedTrackingBtn');
    const viewDetailsLink = document.getElementById('createdViewDetailsLink');
    const publicTrackLink = document.getElementById('createdPublicTrackLink');
    const bookAnotherBtn = document.getElementById('bookAnotherBtn');

    let isSubmitting = false;

    if (copyBtn) {
        copyBtn.addEventListener('click', () => {
            const value = trackingIdDisplay?.textContent?.trim();
            if (!value) return;
            navigator.clipboard?.writeText(value)
                .then(() => NELApi.showToast('Tracking ID copied to clipboard.', 'success'))
                .catch(() => NELApi.showToast('Copy failed. Please copy manually.', 'warning'));
        });
    }

    if (bookAnotherBtn) {
        bookAnotherBtn.addEventListener('click', () => {
            successBox?.classList.add('d-none');
            form?.reset();
            form?.classList.remove('d-none');
            form?.customerName?.focus();
        });
    }

    form?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (isSubmitting) return;

        NELApi.clearFieldErrors(form);
        errorAlert?.classList.add('d-none');

        const payload = {
            customerName: form.customerName.value.trim(),
            phoneNumber: form.phoneNumber.value.trim(),
            source: form.source.value.trim(),
            destination: form.destination.value.trim(),
            material: form.material.value.trim(),
            weight: Number(form.weight.value),
            initialLocation: form.initialLocation.value.trim() || null,
            bookingNote: form.bookingNote.value.trim() || null
        };

        if (!payload.weight || Number.isNaN(payload.weight) || payload.weight <= 0) {
            showError('Please enter a valid positive weight.');
            return;
        }

        isSubmitting = true;
        NELApi.setButtonLoading(submitBtn, true, 'Creating Shipment...');

        try {
            const created = await NELApi.post('/api/admin/shipments', payload);
            if (trackingIdDisplay) trackingIdDisplay.textContent = created.trackingId;
            if (viewDetailsLink) viewDetailsLink.href = `/shipment-details.html?id=${encodeURIComponent(created.id)}`;
            if (publicTrackLink) publicTrackLink.href = `/tracking.html?trackingId=${encodeURIComponent(created.trackingId)}`;
            successBox?.classList.remove('d-none');
            form.reset();
            NELApi.showToast(`Shipment created! Tracking ID: ${created.trackingId}`, 'success');
            successBox?.scrollIntoView({ behavior: 'smooth', block: 'center' });
            NELApi.refreshIcons();
        } catch (err) {
            NELApi.applyFieldErrors(form, err.fieldErrors);
            showError(err.message || 'Unable to create shipment.');
        } finally {
            NELApi.setButtonLoading(submitBtn, false);
            isSubmitting = false;
        }
    });

    function showError(message) {
        if (!errorAlert) return;
        errorAlert.textContent = message;
        errorAlert.classList.remove('d-none');
    }
});
