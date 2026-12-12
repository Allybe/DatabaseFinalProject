// Ally Airlines - flight search shared by the homepage and the Book a flight tab (jQuery)
// Usage: FlightSearch.loadAirports($('#from'), $('#to'))
//        FlightSearch.initDateRange($('#earliest'), $('#latest'))
//        FlightSearch.search(from, to, earliestDate, latestDate, $results, $message, onBook, sort)
//        sort is optional: 'price' = cheapest economy first, otherwise by departure time
//        decorate(flight, $card) is optional: adds extra buttons to each bookable card
//        onBook(flight, from, to) is optional: when given, upcoming flights get an "Add to cart" button that calls it

window.FlightSearch = (function () {

    /** Fills each <select> with every airport from GET /airports, e.g. "ORD - Chicago O'Hare ... (IL, USA)". */
    function loadAirports(...$selects) {
        $.getJSON('/airports').done(function (airports) {
            airports.sort((a, b) => a.iata_code.localeCompare(b.iata_code));
            $selects.forEach(function ($select) {
                $select.empty().append($('<option>', { value: '', text: 'Select an airport' }));
                airports.forEach(function (airport) {
                    const place = airport.state ? airport.state + ', ' + airport.country : airport.country;
                    $select.append($('<option>', {
                        value: airport.iata_code,
                        text: airport.iata_code + ' - ' + airport.display_name + ' (' + place + ')'
                    }));
                });
            });
        });
    }

    // ---------- Formatting helpers ----------

    const timeFormat = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' });
    const dateFormat = new Intl.DateTimeFormat(undefined, { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' });
    const money = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });

    function formatDuration(ms) {
        const minutes = Math.round(ms / 60000);
        return Math.floor(minutes / 60) + 'h ' + (minutes % 60) + 'm';
    }

    // Airplane pointing right (toward the destination). Static markup, no data in it.
    const PLANE_ICON =
        '<svg class="w-5 h-5 shrink-0" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">' +
        '<path d="M21 16v-2l-8-5V3.5a1.5 1.5 0 0 0-3 0V9l-8 5v2l8-2.5V19l-2 1.5V22l3.5-1 3.5 1v-1.5L13 19v-5.5z" ' +
        'transform="rotate(90 12 12)"/></svg>';

    /**
     * One flight card. Built with .text() so database values can't inject HTML.
     * options.showPrices (default true): false hides prices and seat counts (used by My flights).
     * options.decorate(flight, $card): optional, called with each bookable card to add more buttons.
     */
    function renderFlight(flight, from, to, onBook, options) {
        const showPrices = !options || options.showPrices !== false;
        const soldOut = flight.economy_class_seats_left <= 0 && flight.first_class_seats_left <= 0;
        const departs = new Date(flight.departure_time);
        const arrives = new Date(flight.arrival_time);
        const daysLater = Math.round((new Date(arrives).setHours(0, 0, 0, 0) - new Date(departs).setHours(0, 0, 0, 0)) / 86400000);
        // Where the flight is right now: 0 = not taken off yet, 1 = landed, in between = in the air
        const now = new Date();
        const progress = Math.min(1, Math.max(0, (now - departs) / (arrives - departs)));
        const status = progress === 0 ? 'Scheduled' : progress === 1 ? 'Landed' : 'In the air';

        const $airline = $('<div>', { class: 'min-w-40' }).append(
            $('<p>', { class: 'font-semibold text-blue-950' }).text(flight.airline_name),
            $('<p>', { class: 'text-sm text-slate-500' }).text(flight.airline_code + ' ' + flight.flight_number + ' \u00b7 ' + dateFormat.format(departs))
        );
        const statusStyle = {
            'Scheduled': 'bg-sky-50 text-sky-700',
            'In the air': 'bg-amber-50 text-amber-700',
            'Landed': 'bg-slate-100 text-slate-500'
        }[status];
        $airline.append($('<span>', { class: 'inline-block mt-1 text-xs font-semibold px-2 py-0.5 rounded ' + statusStyle }).text(status));

        const $times = $('<div>', { class: 'flex items-center gap-4' }).append(
            $('<div>', { class: 'text-right' }).append(
                $('<p>', { class: 'text-lg font-semibold' }).text(timeFormat.format(departs)),
                $('<p>', { class: 'text-sm text-slate-500' }).text(from)
            ),
            $('<div>', { class: 'text-center text-xs text-slate-400 min-w-24' }).append(
                $('<p>').text(formatDuration(arrives - departs)),
                // Flight path: solid for the part already flown, dashed for the rest, and the plane
                // sitting where the flight is now (start = not taken off, end = landed)
                $('<div>', { class: 'relative h-5 mt-1 text-sky-600' }).append(
                    $('<div>', { class: 'absolute inset-x-0 top-1/2 border-t-2 border-dashed border-slate-300' }),
                    $('<div>', { class: 'absolute left-0 top-1/2 -mt-px border-t-2 border-sky-600' }).css('width', (progress * 100) + '%'),
                    $(PLANE_ICON).addClass('absolute top-0').css({
                        left: (progress * 100) + '%',
                        transform: 'translateX(-' + (progress * 100) + '%)'   // keeps the plane inside the line at both ends
                    })
                )
            ),
            $('<div>').append(
                $('<p>', { class: 'text-lg font-semibold' }).text(timeFormat.format(arrives) + (daysLater > 0 ? ' +' + daysLater : '')),
                $('<p>', { class: 'text-sm text-slate-500' }).text(to)
            )
        );

        const $prices = $('<div>', { class: 'text-right' }).append(
            $('<p>', { class: 'text-sm' }).append(
                $('<span>', { class: 'text-slate-500' }).text('Economy '),
                $('<span>', { class: 'font-semibold' }).text(money.format(flight.economy_class_price))
            ),
            $('<p>', { class: 'text-sm' }).append(
                $('<span>', { class: 'text-slate-500' }).text('First '),
                $('<span>', { class: 'font-semibold' }).text(money.format(flight.first_class_price))
            ),
            $('<p>', { class: 'text-xs mt-1 ' + (soldOut ? 'text-red-600 font-semibold' : 'text-slate-400') }).text(soldOut
                ? 'Sold out'
                : flight.economy_class_seats_left + ' economy \u00b7 ' + flight.first_class_seats_left + ' first seats left')
        );

        const $card = $('<div>', { class: 'bg-white rounded-xl shadow-sm p-4 flex flex-wrap items-center justify-between gap-4' + (status === 'Landed' ? ' opacity-70' : '') })
            .append($airline, $times, showPrices ? $prices : null);

        // Only flights that haven't taken off yet and still have a seat can be booked
        if (onBook && status === 'Scheduled' && !soldOut) {
            $card.append(
                $('<button>', { type: 'button', class: 'bg-sky-600 hover:bg-sky-700 text-white font-semibold px-4 py-2 rounded-md' })
                    .text('Add to cart')
                    .on('click', function () { onBook(flight, from, to, $(this)); })
            );
            if (options && options.decorate) options.decorate(flight, $card);
        }
        return $card;
    }

    /** YYYY-MM-DD in the browser's time zone. */
    function isoDate(date) {
        return date.toLocaleDateString('en-CA'); // en-CA formats as YYYY-MM-DD
    }

    /** Defaults the date range to today through a week from today, and keeps latest >= earliest. */
    function initDateRange($earliest, $latest) {
        const today = new Date();
        const nextWeek = new Date();
        nextWeek.setDate(today.getDate() + 7);
        $earliest.val(isoDate(today));
        $latest.val(isoDate(nextWeek));

        $earliest.on('change', function () {
            $latest.attr('min', $earliest.val());
            if ($latest.val() && $latest.val() < $earliest.val()) {
                $latest.val($earliest.val());
            }
        });
        $latest.attr('min', $earliest.val());
    }

    const shortDate = new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric' });

    /** Calls GET /flights/search and shows each flight with its airline, date, times, prices and seats. */
    function search(from, to, earliest, latest, $results, $message, onBook, sort, decorate) {
        $results.empty();
        $message.removeClass('text-red-600');

        if (!from || !to) {
            $message.text('Pick a departure and arrival airport.').addClass('text-red-600');
            return;
        }
        if (from === to) {
            $message.text('Departure and arrival airports must be different.').addClass('text-red-600');
            return;
        }

        if (!earliest || !latest) {
            $message.text('Pick the earliest and latest dates you could fly.').addClass('text-red-600');
            return;
        }
        if (latest < earliest) {
            $message.text("The latest date can't be before the earliest date.").addClass('text-red-600');
            return;
        }

        // Dates are YYYY-MM-DD; noon avoids time zone shifts when formatting them
        const range = shortDate.format(new Date(earliest + 'T12:00:00')) + ' - ' + shortDate.format(new Date(latest + 'T12:00:00'));

        $message.text('Searching...');

        $.getJSON('/flights/search', Object.assign({ from: from, to: to, start: earliest, end: latest }, sort === 'price' ? { sort: 'price' } : {}))
            .done(function (flights) {
                if (flights.length === 0) {
                    $message.text('No flights from ' + from + ' to ' + to + ' between ' + range + '.');
                    return;
                }
                $message.text(flights.length + ' flight' + (flights.length === 1 ? '' : 's') + ' from ' + from + ' to ' + to + ', ' + range + ':');

                const $list = $('<div>', { class: 'grid gap-3' });
                flights.forEach(function (flight) {
                    $list.append(renderFlight(flight, from, to, onBook, { decorate: decorate }));
                });
                $results.append($list);
            })
            .fail(function (xhr) {
                const message = xhr.status === 400 && xhr.responseText
                    ? xhr.responseText
                    : 'Something went wrong. Please try again.';
                $message.text(message).addClass('text-red-600');
            });
    }

    return { loadAirports: loadAirports, initDateRange: initDateRange, search: search, renderFlight: renderFlight, formatDuration: formatDuration, money: money, timeFormat: timeFormat, dateFormat: dateFormat };
})();
