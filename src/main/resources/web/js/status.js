// Skyward Airlines - flight status page (jQuery)

$(function () {
    const $msg = $('#statusMsg');

    // Default the date to today (flight numbers repeat every day, so the date picks which one)
    $('#flightDate').val(new Date().toLocaleDateString('en-CA')); // en-CA gives YYYY-MM-DD

    $('#statusForm').on('submit', function (e) {
        e.preventDefault();

        // "aa 123" / "AA123" -> airline "AA", number 123 (matches flight.airline_code + flight.flight_number)
        const match = $('#flightNumber').val().trim().toUpperCase().match(/^([A-Z0-9]{2})\s*(\d{1,4})$/);
        if (!match) {
            $msg.text('Enter a flight number like AA 123.').addClass('text-red-600');
            return;
        }
        $msg.text('').removeClass('text-red-600');

        const query = {
            airline_code: match[1],
            flight_number: parseInt(match[2], 10),
            flight_date: $('#flightDate').val()
        };

        // TODO: look up the flight once the query/endpoint exists, e.g.
        // $.getJSON('/flight-status', query).done(function (flight) {
        //     render departure/arrival airports and times into #statusResult
        // }).fail(function (xhr) { if (xhr.status === 404) ... 'No flight found' });
        $msg.text('Flight status is not connected to the server yet (' + query.airline_code + ' ' + query.flight_number + ').');
    });
});
