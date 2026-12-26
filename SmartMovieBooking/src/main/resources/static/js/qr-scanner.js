/* SmartMovieBooking admin ticket scanner.
   Uses html5-qrcode (loaded via CDN on the scanner page) for camera scanning and
   always offers a manual token fallback. Validation happens on the backend. */

(function () {
    const resultBox = document.getElementById('scanResult');
    const manualInput = document.getElementById('manualToken');
    const manualButton = document.getElementById('manualValidate');
    const statusBox = document.getElementById('qr-reader-status');

    function csrfHeaders() {
        const token = document.querySelector('meta[name="_csrf"]');
        const header = document.querySelector('meta[name="_csrf_header"]');
        const headers = { 'Content-Type': 'application/x-www-form-urlencoded' };
        if (token && header && token.content) {
            headers[header.content] = token.content;
        }
        return headers;
    }

    function render(data) {
        const outcome = data.result === 'VALID' ? 'valid'
                : data.result === 'ALREADY USED' ? 'used' : 'invalid';
        resultBox.className = 'scan-result mt-4 ' + outcome;
        let html = '<div class="fs-4 fw-bold">' + data.result + '</div>'
                + '<div>' + (data.message || '') + '</div>';
        if (data.result === 'VALID') {
            html += '<hr><div><strong>Movie:</strong> ' + data.movie + '</div>'
                    + '<div><strong>Customer:</strong> ' + data.customer + '</div>'
                    + '<div><strong>Show:</strong> ' + data.showDate + ' ' + data.showTime + '</div>'
                    + '<div><strong>Theatre:</strong> ' + data.theatre + ' · ' + data.screen + '</div>'
                    + '<div><strong>Seats:</strong> ' + data.seats.join(', ') + '</div>'
                    + '<div><strong>Amount:</strong> ₹' + data.amount + '</div>';
        }
        resultBox.innerHTML = html;
    }

    function validate(token) {
        fetch('/qr/validate', {
            method: 'POST',
            headers: csrfHeaders(),
            body: 'token=' + encodeURIComponent(token.trim())
        })
            .then(r => r.json())
            .then(render)
            .catch(() => {
                resultBox.className = 'scan-result mt-4 invalid';
                resultBox.innerHTML = '<div class="fs-4 fw-bold">ERROR</div><div>Could not reach the server.</div>';
            });
    }

    manualButton.addEventListener('click', () => {
        if (manualInput.value.trim()) validate(manualInput.value);
    });
    manualInput.addEventListener('keydown', e => {
        if (e.key === 'Enter' && manualInput.value.trim()) validate(manualInput.value);
    });

    function startCamera() {
        if (typeof Html5Qrcode === 'undefined') {
            statusBox.textContent = 'Camera library unavailable offline. Use manual token entry below.';
            return;
        }
        const scanner = new Html5Qrcode('qr-reader');
        scanner.start({ facingMode: 'environment' }, { fps: 10, qrbox: 220 },
            decodedText => {
                scanner.pause(true);
                statusBox.textContent = 'Code captured — validating…';
                validate(decodedText);
                setTimeout(() => scanner.resume(), 2500);
            },
            () => { /* per-frame misses are normal */ })
            .catch(() => { statusBox.textContent = 'Camera permission denied. Use manual token entry.'; });
    }

    startCamera();
})();
