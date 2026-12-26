/* SmartMovieBooking virtual queue live updates.
   Polls /queue/api/status every 10 seconds and refreshes the queue widgets
   without reloading the page. */

(function () {
    function update() {
        fetch('/queue/api/status', { headers: { 'Accept': 'application/json' } })
            .then(r => (r.ok ? r.json() : null))
            .then(data => {
                if (!data) return;
                const serving = document.getElementById('servingNumber');
                if (serving) serving.textContent = data.serving == null ? '—' : data.serving;
                const waiting = document.getElementById('waitingCount');
                if (waiting) waiting.textContent = data.waiting;
                const position = document.getElementById('myPosition');
                if (position) position.textContent = data.myPosition;
                const eta = document.getElementById('myEta');
                if (eta) eta.textContent = data.myEta + ' minutes';
                const progress = document.getElementById('queueProgress');
                if (progress && typeof data.myPosition === 'number' && typeof data.waiting === 'number') {
                    const pct = data.myPosition === 0 ? 100
                            : Math.max(4, 100 - Math.round((data.myPosition * 100) / (data.waiting + 1)));
                    progress.style.width = pct + '%';
                }
            })
            .catch(() => { /* ignore transient network errors */ });
    }

    update();
    setInterval(update, 10000);
})();
