/**
 * New Era Logistics - Public Home Page
 */
document.addEventListener('DOMContentLoaded', () => {
    NELApi.refreshIcons();

    const yearEl = document.getElementById('footerYear');
    if (yearEl) yearEl.textContent = new Date().getFullYear();

    const form = document.getElementById('homeTrackForm');
    const input = document.getElementById('homeTrackingIdInput');
    const errorEl = document.getElementById('homeTrackError');
    const submitBtn = document.getElementById('homeTrackBtn');

    if (!form || !input) return;

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        if (errorEl) errorEl.classList.add('d-none');

        const trackingId = input.value.trim().toUpperCase();
        if (!trackingId) {
            showError('Please enter your shipment tracking ID.');
            input.focus();
            return;
        }

        NELApi.setButtonLoading(submitBtn, true, 'Checking...');

        try {
            await NELApi.get(
                `/api/public/shipments/track/${encodeURIComponent(trackingId)}`,
                { redirectOn401: false }
            );
            window.location.href = `/tracking.html?trackingId=${encodeURIComponent(trackingId)}`;
        } catch (err) {
            NELApi.setButtonLoading(submitBtn, false);
            showError(err.message || 'Unable to find that tracking ID.');
        }
    });

    function showError(message) {
        if (!errorEl) return;
        errorEl.textContent = message;
        errorEl.classList.remove('d-none');
    }
});
