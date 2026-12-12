// Skyward Airlines - flights screen (jQuery)

$(function () {
    // Ask the server who is logged in (it reads the HttpOnly session cookie set by POST /login).
    // Not logged in, or the session expired: send them to the homepage to log in.
    $.getJSON('/session')
        .done(function (customer) {
            // .text() (not .html()) so a name can't inject HTML into the page
            $('#customerName').text(customer.first_name);
            $('#customerFullName').text(customer.first_name + ' ' + customer.last_name);
        })
        .fail(function () {
            // Back to the homepage with the login popup open
            window.location.replace('/#login');
        });

    $('#logout').on('click', function () {
        $.post('/logout').always(function () {
            window.location.href = '/';
        });
    });

    // ---------- Tabs ----------

    function showTab(name) {
        $('.tab-panel').addClass('hidden');
        $('#tab-' + name).removeClass('hidden');

        $('.tab-button')
            .removeClass('border-sky-600 text-sky-700')
            .addClass('border-transparent text-slate-500 hover:text-slate-700');
        $('.tab-button[data-tab="' + name + '"]')
            .removeClass('border-transparent text-slate-500 hover:text-slate-700')
            .addClass('border-sky-600 text-sky-700');

        // Keep the tab in the URL (#book) so a refresh stays on it
        history.replaceState(null, '', name === 'myFlights' ? '/flights' : '#' + name);
    }

    $('.tab-button').on('click', function () {
        showTab($(this).data('tab'));
    });

    showTab(window.location.hash === '#book' ? 'book' : 'myFlights');

    // ---------- Book a flight ----------

    // Hide the return date for one-way trips
    $('input[name="bookTrip"]').on('change', function () {
        $('#bookReturnField').toggleClass('invisible', $(this).val() === 'oneway');
    });

    $('#bookSearchForm').on('submit', function (e) {
        e.preventDefault();

        // TODO: search flights once the query/endpoint exists, e.g.
        // $.getJSON('/flights/search', { from, to, depart, class }).done(function (flights) {
        //     render them into #bookResults with a "Book" button each
        // });
        $('#bookSearchMsg').text('Flight search is not connected to the server yet.');
    });

    // ---------- My flights ----------

    // TODO: load the flights here once the query/endpoint exists, e.g.
    // $.getJSON('/flights/list').done(function (flights) { ... });
    // No need to send the customer id: the endpoint gets the customer from the session cookie
    // with SessionManager.getCustomer(request), so nobody can ask for someone else's flights.
});
