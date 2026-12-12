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

    const startTab = { '#book': 'book', '#checkout': 'book', '#account': 'account' }[window.location.hash];
    showTab(startTab || 'myFlights');

    // ---------- Book a flight ----------

    FlightSearch.loadAirports($('#bookFrom'), $('#bookTo'));
    FlightSearch.initDateRange($('#bookDepart'), $('#bookReturn'));

    $('#bookSearchForm').on('submit', function (e) {
        e.preventDefault();

        FlightSearch.search($('#bookFrom').val(), $('#bookTo').val(), $('#bookDepart').val(), $('#bookReturn').val(),
            $('#bookResults'), $('#bookSearchMsg'), addToCart);
    });

    // ---------- Cart ----------

    Cart.bindCount('.cart-count');

    function addToCart(flight, from, to, $button) {
        const added = Cart.add(flight, from, to);
        $button.text(added ? 'Added \u2713' : 'In cart').prop('disabled', true).addClass('opacity-60');
    }

    $('#openCart').on('click', openCheckout);

    // Homepage cart button sends logged-in customers to /flights#checkout
    if (window.location.hash === '#checkout') {
        openCheckout();
    }

    // ---------- Checkout ----------

    const $overlay = $('#bookingOverlay');
    const $bookingMsg = $('#bookingMsg');
    const $cardMsg = $('#cardMsg');
    const $addressMsg = $('#addressMsg');

    function setMessage($el, text, isError) {
        $el.text(text).toggleClass('text-red-600', !!isError).toggleClass('text-green-700', !isError);
    }

    function openCheckout() {
        renderCart();
        loadCards();
        loadAddresses();
        $bookingMsg.text('');
        $overlay.removeClass('hidden').addClass('flex').attr('aria-hidden', 'false');
    }

    function closeCheckout() {
        $overlay.removeClass('flex').addClass('hidden').attr('aria-hidden', 'true');
        if (window.location.hash === '#checkout') history.replaceState(null, '', '#book');
    }

    $('#closeBooking').on('click', closeCheckout);
    $overlay.on('click', function (e) { if (e.target === this) closeCheckout(); });
    $(document).on('keydown', function (e) { if (e.key === 'Escape') closeCheckout(); });

    /** One row per cart flight with its class picker, price and a remove link. */
    function renderCart() {
        const items = Cart.get();
        const $items = $('#cartItems').empty();
        $('#checkoutPayment, #confirmBooking').toggleClass('hidden', items.length === 0);

        if (items.length === 0) {
            $items.append($('<p>', { class: 'text-slate-500' }).text('Your cart is empty. Search for a flight and press "Add to cart".'));
            $('#bookingTotal').text(FlightSearch.money.format(0));
            return;
        }

        items.forEach(function (item) {
            const departs = new Date(item.departure_time);
            const arrives = new Date(item.arrival_time);
            const $class = $('<select>', { class: 'border border-slate-300 rounded-md px-2 py-1 text-sm' }).append(
                $('<option>', { value: 'ECONOMY', text: 'Economy ' + FlightSearch.money.format(item.economy_class_price) }),
                $('<option>', { value: 'FIRST', text: 'First ' + FlightSearch.money.format(item.first_class_price) })
            ).val(item.seat_class).on('change', function () {
                Cart.setClass(item.id, $(this).val());
                renderCart();
            });

            $items.append(
                $('<div>', { class: 'bg-slate-50 rounded-lg p-3' }).append(
                    $('<div>', { class: 'flex items-start justify-between gap-3' }).append(
                        $('<div>').append(
                            $('<p>', { class: 'font-semibold text-blue-950' })
                                .text(item.airline_name + ' \u00b7 ' + item.airline_code + ' ' + item.flight_number),
                            $('<p>', { class: 'text-sm text-slate-600' })
                                .text(item.from + ' \u2192 ' + item.to + ' \u00b7 ' + FlightSearch.dateFormat.format(departs)),
                            $('<p>', { class: 'text-sm text-slate-500' })
                                .text(FlightSearch.timeFormat.format(departs) + ' - ' + FlightSearch.timeFormat.format(arrives)
                                    + ' (' + FlightSearch.formatDuration(arrives - departs) + ')')
                        ),
                        $('<div>', { class: 'text-right' }).append(
                            $('<p>', { class: 'font-semibold' }).text(FlightSearch.money.format(Cart.price(item))),
                            $('<a>', { href: '#', class: 'text-xs text-red-600 hover:underline' }).text('Remove')
                                .on('click', function (e) {
                                    e.preventDefault();
                                    Cart.remove(item.id);
                                    renderCart();
                                })
                        )
                    ),
                    $('<div>', { class: 'mt-2' }).append($class)
                )
            );
        });

        $('#bookingTotal').text(FlightSearch.money.format(Cart.total()));
    }

    /** Fills the "Pay with" dropdown from GET /payment-methods; selectId picks a card after adding it. */
    function loadCards(selectId) {
        $.getJSON('/payment-methods').done(function (cards) {
            const $select = $('#bookingCard').empty();
            if (cards.length === 0) {
                $select.append($('<option>', { value: '', text: 'No saved cards yet - add one below' }));
                $('#newCardForm').removeClass('hidden');
                return;
            }
            cards.forEach(function (card) {
                $select.append($('<option>', { value: card.id, text: 'Card ending in ' + card.last_four }));
            });
            if (selectId) $select.val(selectId);
        });
    }

    /** Fills the billing address dropdown from GET /addresses. */
    function loadAddresses(selectId) {
        $.getJSON('/addresses').done(function (addresses) {
            const $select = $('#newCardAddress').empty();
            if (addresses.length === 0) {
                $select.append($('<option>', { value: '', text: 'No saved addresses yet - add one below' }));
                $('#newAddressForm').removeClass('hidden');
                return;
            }
            addresses.forEach(function (a) {
                const place = [a.city, a.state, a.country].filter(Boolean).join(', ');
                $select.append($('<option>', { value: a.id, text: a.street_address + ', ' + place }));
            });
            if (selectId) $select.val(selectId);
        });
    }

    // Expiration dropdowns: MM and the next 12 years
    (function fillExpiration() {
        const $month = $('#newCardExpMonth').append($('<option>', { value: '', text: 'MM' }));
        const $year = $('#newCardExpYear').append($('<option>', { value: '', text: 'YYYY' }));
        for (let m = 1; m <= 12; m++) {
            const mm = String(m).padStart(2, '0');
            $month.append($('<option>', { value: mm, text: mm }));
        }
        const thisYear = new Date().getFullYear();
        for (let y = thisYear; y <= thisYear + 12; y++) {
            $year.append($('<option>', { value: y, text: y }));
        }
    })();

    $('#toggleNewCard').on('click', function (e) {
        e.preventDefault();
        $('#newCardForm').toggleClass('hidden');
    });

    $('#toggleNewAddress').on('click', function (e) {
        e.preventDefault();
        $('#newAddressForm').toggleClass('hidden');
    });

    function errorText(xhr) {
        return xhr.status === 400 && xhr.responseText ? xhr.responseText : 'Something went wrong. Please try again.';
    }

    $('#saveAddress').on('click', function () {
        const data = {
            street_address: $('#newStreet').val().trim(),
            city: $('#newCity').val().trim(),
            country: $('#newCountry').val().trim().toUpperCase()
        };
        const state = $('#newState').val().trim().toUpperCase();
        if (state) data.state = state;   // leave it out entirely for non-US/Canada (the server rejects empty fields)

        if (!data.street_address || !data.city || !data.country) {
            setMessage($addressMsg, 'Fill in the street, city and country.', true);
            return;
        }

        $.post('/addresses/add', data)
            .done(function (result) {
                setMessage($addressMsg, 'Address saved.', false);
                $('#newStreet, #newCity, #newState, #newCountry').val('');
                $('#newAddressForm').addClass('hidden');
                loadAddresses(result.id);
            })
            .fail(function (xhr) { setMessage($addressMsg, errorText(xhr), true); });
    });

    $('#saveCard').on('click', function () {
        const data = {
            card_number: $('#newCardNumber').val().replace(/[\s-]/g, ''),
            cvv: $('#newCardCvv').val().trim(),
            expiration: $('#newCardExpYear').val() && $('#newCardExpMonth').val()
                ? $('#newCardExpYear').val() + '-' + $('#newCardExpMonth').val()   // YYYY-MM
                : '',
            billing_address: $('#newCardAddress').val()
        };

        if (!/^\d{13,16}$/.test(data.card_number)) { setMessage($cardMsg, 'Card number must be 13 to 16 digits.', true); return; }
        if (!/^\d{3}$/.test(data.cvv)) { setMessage($cardMsg, 'CVV must be 3 digits.', true); return; }
        if (!data.expiration) { setMessage($cardMsg, 'Pick the expiration month and year.', true); return; }
        if (!data.billing_address) { setMessage($cardMsg, 'Add a billing address first.', true); return; }

        $.post('/payment-methods/add', data)
            .done(function (result) {
                setMessage($cardMsg, 'Card ending in ' + result.last_four + ' saved.', false);
                $('#newCardNumber, #newCardCvv, #newCardExpMonth, #newCardExpYear').val('');
                $('#newCardForm').addClass('hidden');
                loadCards(result.id);
            })
            .fail(function (xhr) { setMessage($cardMsg, errorText(xhr), true); });
    });

    /** Books everything in the cart as ONE booking via POST /bookings/add, paid with the chosen card. */
    $('#confirmBooking').on('click', function () {
        const items = Cart.get();
        const paymentId = $('#bookingCard').val();
        if (items.length === 0) { setMessage($bookingMsg, 'Your cart is empty.', true); return; }
        if (!paymentId) { setMessage($bookingMsg, 'Add a card to pay with first.', true); return; }

        const $button = $(this).prop('disabled', true).text('Booking...');
        $.post('/bookings/add', {
            payment_id: paymentId,
            flights: JSON.stringify(items.map(item => ({ flight_id: item.id, class: item.seat_class })))
        }).done(function () {
            Cart.clear();
            closeCheckout();
            showTab('myFlights');
            loadMyFlights('Booked! Your flights are below.');
        }).fail(function (xhr) {
            setMessage($bookingMsg, xhr.status >= 400 && xhr.status < 500 && xhr.responseText
                ? xhr.responseText : 'Something went wrong. Please try again.', true);
        }).always(function () {
            $button.prop('disabled', false).text('Confirm booking');
        });
    });

    // ---------- My flights ----------

    /**
     * Lists every booked flight from GET /bookings, soonest first. The server groups by flight, so
     * two bookings on the same flight show as one flight with two seats.
     */
    function loadMyFlights(message) {
        const $list = $('#flightsList');
        $.getJSON('/bookings').done(function (entries) {
            $list.empty().removeClass('bg-white shadow-sm p-6 text-slate-500 rounded-xl').addClass('grid gap-4');
            if (message) {
                $list.append($('<p>', { class: 'text-sm text-green-700' }).text(message));
            }
            if (entries.length === 0) {
                $list.append($('<div>', { class: 'bg-white rounded-xl shadow-sm p-6 text-slate-500' })
                    .text('No flights booked yet. Use "Book a flight" to find one.'));
                return;
            }
            entries.forEach(function (entry) {
                const flight = entry.flight;
                const upcoming = new Date(flight.departure_time) > new Date();
                const $card = FlightSearch.renderFlight(flight, flight.from, flight.to, null, { showPrices: false });

                const $seats = $('<div>', { class: 'basis-full border-t border-slate-100 pt-3' }).append(
                    $('<p>', { class: 'text-xs font-semibold uppercase text-slate-500 mb-2' })
                        .text(entry.seats.length + (entry.seats.length === 1 ? ' seat' : ' seats'))
                );
                entry.seats.forEach(function (seat, i) {
                    const $row = $('<div>', { class: 'flex items-center justify-between text-sm py-1' }).append(
                        $('<span>').text('Seat ' + (i + 1) + ' \u00b7 ' + (seat.seat_class === 'FIRST' ? 'First class' : 'Economy')
                            + ' \u00b7 Booking ' + seat.booking_id.slice(0, 8).toUpperCase())
                    );
                    if (upcoming) {
                        $row.append(cancelButton(seat));
                    }
                    $seats.append($row);
                });
                $list.append($card.append($seats));
            });
        }).fail(function () {
            $list.text('Could not load your flights.');
        });
    }

    /** Cancel needs two clicks so a stray click can't cancel a trip. Cancelling removes the whole booking. */
    function cancelButton(seat) {
        const label = seat.flights_in_booking > 1
            ? 'Cancel booking (' + seat.flights_in_booking + ' flights)'
            : 'Cancel booking';
        let armed = false;
        const $button = $('<button>', { type: 'button', class: 'text-red-600 hover:underline' }).text(label);
        return $button.on('click', function () {
            if (!armed) {
                armed = true;
                $button.text('Click again to cancel').addClass('font-semibold');
                setTimeout(function () { armed = false; $button.text(label).removeClass('font-semibold'); }, 4000);
                return;
            }
            $.post('/bookings/cancel', { id: seat.booking_id })
                .done(function () { loadMyFlights('Booking cancelled.'); })
                .fail(function (xhr) {
                    $button.text(xhr.status >= 400 && xhr.status < 500 && xhr.responseText ? xhr.responseText : 'Could not cancel.');
                });
        });
    }

    loadMyFlights();
});
