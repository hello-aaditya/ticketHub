const ticketPrice = window.seatConfig.ticketPrice;
const existingBookings = window.seatConfig.existingBookings;
const MAX_SEATS = 6;

(function buildSeatMatrix() {
    const container = document.getElementById('seatContainer');
    if (!container) return;
    const buttons = Array.from(container.querySelectorAll('.seat-btn'));
    if (buttons.length === 0) return;

    const rows = {}, order = [];
    buttons.forEach(btn => {
        const row = btn.getAttribute('data-row') || '?';
        if (!rows[row]) { rows[row] = []; order.push(row); }
        rows[row].push(btn);
    });

    container.innerHTML = '';
    order.forEach(rowKey => {
        const rowDiv = document.createElement('div');
        rowDiv.className = 'seat-row';
        const label = document.createElement('span');
        label.className = 'row-label';
        label.textContent = rowKey;
        rowDiv.appendChild(label);
        rows[rowKey].forEach(btn => rowDiv.appendChild(btn));
        container.appendChild(rowDiv);
    });

    const screenDiv = document.createElement('div');
    screenDiv.className = 'screen-bar-inside';
    screenDiv.textContent = 'S C R E E N';
    container.insertBefore(screenDiv, container.firstChild);
})();

let serverLockedCount = document.querySelectorAll('.seat-btn.locked-by-me').length;
let clientSelected = 0;

function totalUsed() {
    return existingBookings + serverLockedCount + clientSelected;
}

function remaining() {
    return Math.max(0, MAX_SEATS - existingBookings - serverLockedCount - clientSelected);
}

function toggleSeat(btn) {
    if (btn.classList.contains('selected')) {
        btn.classList.remove('selected');
        btn.title = btn.title.replace(' — click to deselect', ' — click to select');
        clientSelected--;
        return;
    }
    if (totalUsed() >= MAX_SEATS) {
        showMaxToast();
        return;
    }
    const url = btn.getAttribute('data-lock-url');
    if (!url) return;
    const form = document.getElementById('lockForm');
    form.action = url;
    btn.disabled = true;
    btn.textContent = '⏳';
    btn.style.opacity = '.6';
    form.submit();
}

function unlockSeat(btn) {
    const url = btn.getAttribute('data-unlock-url');
    if (!url) return;
    const form = document.getElementById('unlockForm');
    form.action = url;
    btn.disabled = true;
    btn.textContent = '⏳';
    btn.style.opacity = '.6';
    form.submit();
}

function showMaxToast() {
    const toast = document.getElementById('maxSeatsToast');
    const msgSpan = document.getElementById('maxSeatsMsg');
    
    if (existingBookings > 0 && serverLockedCount > 0) {
        msgSpan.innerHTML = `<strong>Limit reached!</strong> You already have ${existingBookings} booked seat(s) and ${serverLockedCount} locked seat(s) for this show. Maximum is <strong>${MAX_SEATS} seats</strong> per user.`;
    } else if (existingBookings > 0) {
        msgSpan.innerHTML = `<strong>Limit reached!</strong> You already have ${existingBookings} booked seat(s) for this show. Maximum is <strong>${MAX_SEATS} seats</strong> per user.`;
    } else {
        msgSpan.innerHTML = `<strong>Limit reached!</strong> You can select a maximum of <strong>${MAX_SEATS} seats</strong> per booking.`;
    }
    
    toast.classList.remove('d-none');
    setTimeout(() => toast.classList.add('d-none'), 5000);
}

window.toggleSeat = toggleSeat;
window.unlockSeat = unlockSeat;
