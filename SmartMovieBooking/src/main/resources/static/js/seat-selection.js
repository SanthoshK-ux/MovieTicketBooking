/* SmartMovieBooking seat selection.
   The seat grid is rendered server-side; this script tracks the selected seats,
   keeps a hidden input in sync with the booking form, and updates the total. */

(function () {
    const selected = new Map(); // seatId -> {number, price}
    const input = document.getElementById('seatIdsInput');
    const listEl = document.getElementById('selectedSeatsList');
    const totalEl = document.getElementById('totalPrice');
    const errorEl = document.getElementById('seatError');

    function render() {
        const ids = [...selected.keys()];
        input.value = ids.join(',');
        listEl.textContent = ids.length
            ? [...selected.values()].map(s => s.number).join(', ')
            : 'None';
        const total = [...selected.values()].reduce((sum, s) => sum + s.price, 0);
        totalEl.textContent = '₹' + total.toFixed(2);
    }

    document.querySelectorAll('.seat').forEach(seat => {
        seat.addEventListener('click', function () {
            if (this.classList.contains('booked')) return;
            const id = this.dataset.seatId;
            if (selected.has(id)) {
                selected.delete(id);
                this.classList.remove('selected');
            } else {
                selected.set(id, {
                    number: this.dataset.number,
                    price: parseFloat(this.dataset.price || '0')
                });
                this.classList.add('selected');
            }
            render();
        });
    });

    window.validateSeatSelection = function (event) {
        if (selected.size === 0) {
            event.preventDefault();
            errorEl.classList.remove('d-none');
            return false;
        }
        return true;
    };

    render();
})();
