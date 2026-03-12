/* ── events.js — Event Listing Filter & Search ─── */
function filterEvents() {
    const q = document.getElementById('searchInput').value.toLowerCase().trim();
    const cat = document.getElementById('categoryFilter').value.toUpperCase();
    const date = document.getElementById('dateFilter').value; // yyyy-MM-dd

    const cards = document.querySelectorAll('.event-card-wrap');
    let visible = 0;

    cards.forEach(card => {
        const name = (card.getAttribute('data-name') || '').toLowerCase();
        const venue = (card.getAttribute('data-venue') || '').toLowerCase();
        const cardCat = (card.getAttribute('data-category') || '').toUpperCase();
        const cardDate = (card.getAttribute('data-date') || '');  // yyyy-MM-dd

        const matchQ = !q || name.includes(q) || venue.includes(q);
        const matchCat = !cat || cardCat === cat;
        const matchDate = !date || cardDate.startsWith(date);

        if (matchQ && matchCat && matchDate) {
            card.style.display = '';
            visible++;
        } else {
            card.style.display = 'none';
        }
    });

    document.getElementById('countLabel').textContent =
        visible + ' event' + (visible !== 1 ? 's' : '') + ' shown';
    document.getElementById('noResults').style.display = visible === 0 ? '' : 'none';
}

function clearFilters() {
    document.getElementById('searchInput').value = '';
    document.getElementById('categoryFilter').value = '';
    document.getElementById('dateFilter').value = '';
    filterEvents();
}

// Initial count on page load
filterEvents();
