// Skyward Airlines - Account tab on the flights screen (jQuery): view, add, edit and remove addresses and cards.
// The server always takes the customer from the session cookie, so we only ever send address ids.

$(function () {
    const $list = $('#accountAddresses');
    const $form = $('#accountAddressForm');
    const $msg = $('#accountMsg');
    const $formMsg = $('#accountFormMsg');

    $.getJSON('/session').done(function (customer) {
        $('#accountName').text(customer.first_name + ' ' + customer.last_name);
    });

    function setMessage($el, text, isError) {
        $el.text(text).toggleClass('text-red-600', isError).toggleClass('text-green-700', !isError);
    }

    function errorText(xhr) {
        return xhr.responseText && xhr.status >= 400 && xhr.status < 500
            ? xhr.responseText : 'Something went wrong. Please try again.';
    }

    /** Lists the customer's addresses from GET /addresses, each with Edit and Remove buttons. */
    let savedAddresses = [];

    function describeAddress(a) {
        return a.street_address + ', ' + [a.city, a.state, a.country].filter(Boolean).join(', ');
    }

    function loadAddresses() {
        $.getJSON('/addresses').done(function (addresses) {
            savedAddresses = addresses;
            fillBillingAddresses();
            loadCards();   // card rows show their billing address
            $list.empty();
            if (addresses.length === 0) {
                $list.append($('<li>', { class: 'text-sm text-slate-500', text: 'No saved addresses yet.' }));
                return;
            }
            addresses.forEach(function (a) {
                const place = [a.city, a.state, a.country].filter(Boolean).join(', ');
                const $item = $('<li>', { class: 'flex items-center justify-between border border-slate-200 rounded-lg px-4 py-3' }).append(
                    $('<div>').append(
                        $('<p>', { class: 'font-medium', text: a.street_address }),
                        $('<p>', { class: 'text-sm text-slate-500', text: place })
                    ),
                    $('<div>', { class: 'flex gap-3 text-sm' }).append(
                        $('<button>', { type: 'button', class: 'text-sky-600 hover:underline', text: 'Edit' })
                            .on('click', function () { openForm(a); }),
                        $('<button>', { type: 'button', class: 'text-red-600 hover:underline', text: 'Remove' })
                            .on('click', function () { removeAddress(a); })
                    )
                );
                $list.append($item);
            });
        }).fail(function () {
            setMessage($msg, 'Could not load your addresses.', true);
        });
    }

    /** Opens the form empty (add) or filled with an address (edit). */
    function openForm(address) {
        $('#accountFormTitle').text(address ? 'Edit address' : 'New address');
        $('#accountAddressId').val(address ? address.id : '');
        $('#accountStreet').val(address ? address.street_address : '');
        $('#accountCity').val(address ? address.city : '');
        $('#accountState').val(address && address.state ? address.state : '');
        $('#accountCountry').val(address ? address.country : '');
        setMessage($formMsg, '', false);
        $form.removeClass('hidden');
        $('#accountStreet').trigger('focus');
    }

    function closeForm() {
        $form.addClass('hidden');
    }

    function removeAddress(address) {
        setMessage($msg, '', false);
        $.post('/addresses/delete', { id: address.id })
            .done(function () {
                setMessage($msg, 'Removed ' + address.street_address + '.', false);
                if ($('#accountAddressId').val() === address.id) closeForm();
                loadAddresses();
            })
            .fail(function (xhr) { setMessage($msg, errorText(xhr), true); });
    }

    $('#accountAddAddress').on('click', function () { openForm(null); });
    $('#accountCancel').on('click', closeForm);

    $form.on('submit', function (e) {
        e.preventDefault();
        const id = $('#accountAddressId').val();
        const data = {
            street_address: $('#accountStreet').val().trim(),
            city: $('#accountCity').val().trim(),
            country: $('#accountCountry').val().trim().toUpperCase()
        };
        const state = $('#accountState').val().trim().toUpperCase();
        if (state) data.state = state;   // left out for non-US/Canada (the server rejects empty fields)
        if (id) data.id = id;

        if (!data.street_address || !data.city || !data.country) {
            setMessage($formMsg, 'Fill in the street, city and country.', true);
            return;
        }

        $.post(id ? '/addresses/update' : '/addresses/add', data)
            .done(function () {
                closeForm();
                setMessage($msg, id ? 'Address updated.' : 'Address saved.', false);
                loadAddresses();
            })
            .fail(function (xhr) { setMessage($formMsg, errorText(xhr), true); });
    });

    // ---------- Cards ----------

    const $cards = $('#accountCards');
    const $cardForm = $('#accountCardForm');
    const $cardsMsg = $('#cardsMsg');
    const $cardFormMsg = $('#cardFormMsg');

    // Expiration dropdowns: MM and the next 12 years
    (function fillExpiration() {
        const $month = $('#accountCardExpMonth').append($('<option>', { value: '', text: 'MM' }));
        const $year = $('#accountCardExpYear').append($('<option>', { value: '', text: 'YYYY' }));
        for (let m = 1; m <= 12; m++) {
            const mm = String(m).padStart(2, '0');
            $month.append($('<option>', { value: mm, text: mm }));
        }
        const thisYear = new Date().getFullYear();
        for (let y = thisYear; y <= thisYear + 12; y++) {
            $year.append($('<option>', { value: String(y), text: y }));
        }
    })();

    function fillBillingAddresses() {
        const $select = $('#accountCardAddress');
        const current = $select.val();
        $select.empty();
        if (savedAddresses.length === 0) {
            $select.append($('<option>', { value: '', text: 'Add an address above first' }));
            return;
        }
        savedAddresses.forEach(function (a) {
            $select.append($('<option>', { value: a.id, text: describeAddress(a) }));
        });
        if (current) $select.val(current);
    }

    /** Lists the customer's cards from GET /payment-methods (only the last 4 digits ever come back). */
    function loadCards() {
        $.getJSON('/payment-methods').done(function (cards) {
            $cards.empty();
            if (cards.length === 0) {
                $cards.append($('<li>', { class: 'text-sm text-slate-500', text: 'No saved cards yet.' }));
                return;
            }
            cards.forEach(function (c) {
                const billing = savedAddresses.find(function (a) { return a.id === c.billing_address; });
                const [year, month] = c.expiration.split('-');
                $cards.append($('<li>', { class: 'flex items-center justify-between border border-slate-200 rounded-lg px-4 py-3' }).append(
                    $('<div>').append(
                        $('<p>', { class: 'font-medium', text: 'Card ending in ' + c.last_four }),
                        $('<p>', { class: 'text-sm text-slate-500', text: 'Expires ' + month + '/' + year +
                            (billing ? ' · Billing: ' + describeAddress(billing) : '') })
                    ),
                    $('<div>', { class: 'flex gap-3 text-sm' }).append(
                        $('<button>', { type: 'button', class: 'text-sky-600 hover:underline', text: 'Edit' })
                            .on('click', function () { openCardForm(c); }),
                        $('<button>', { type: 'button', class: 'text-red-600 hover:underline', text: 'Remove' })
                            .on('click', function () { removeCard(c); })
                    )
                ));
            });
        }).fail(function () {
            setMessage($cardsMsg, 'Could not load your cards.', true);
        });
    }

    /** Opens the card form empty (add) or for a card (edit: expiration and billing address filled in). */
    function openCardForm(card) {
        $('#cardFormTitle').text(card ? 'Edit card ending in ' + card.last_four : 'New card');
        $('#cardFormHint').toggleClass('hidden', !card);
        $('#accountCardId').val(card ? card.id : '');
        $('#accountCardNumber, #accountCardCvv').val('');
        const [year, month] = card ? card.expiration.split('-') : ['', ''];
        $('#accountCardExpYear').val(year);
        $('#accountCardExpMonth').val(month);
        fillBillingAddresses();
        if (card) $('#accountCardAddress').val(card.billing_address);
        setMessage($cardFormMsg, '', false);
        $cardForm.removeClass('hidden');
        $('#accountCardNumber').trigger('focus');
    }

    function closeCardForm() {
        $cardForm.addClass('hidden');
    }

    function removeCard(card) {
        setMessage($cardsMsg, '', false);
        $.post('/payment-methods/delete', { id: card.id })
            .done(function () {
                setMessage($cardsMsg, 'Removed the card ending in ' + card.last_four + '.', false);
                if ($('#accountCardId').val() === card.id) closeCardForm();
                loadCards();
            })
            .fail(function (xhr) { setMessage($cardsMsg, errorText(xhr), true); });
    }

    $('#accountAddCard').on('click', function () { openCardForm(null); });
    $('#accountCardCancel').on('click', closeCardForm);

    $cardForm.on('submit', function (e) {
        e.preventDefault();
        const id = $('#accountCardId').val();
        const data = {
            card_number: $('#accountCardNumber').val().replace(/[\s-]/g, ''),
            cvv: $('#accountCardCvv').val().trim(),
            expiration: $('#accountCardExpYear').val() && $('#accountCardExpMonth').val()
                ? $('#accountCardExpYear').val() + '-' + $('#accountCardExpMonth').val()   // YYYY-MM
                : '',
            billing_address: $('#accountCardAddress').val()
        };
        if (id) data.id = id;

        if (!/^\d{13,16}$/.test(data.card_number)) { setMessage($cardFormMsg, 'Card number must be 13 to 16 digits.', true); return; }
        if (!/^\d{3}$/.test(data.cvv)) { setMessage($cardFormMsg, 'CVV must be 3 digits.', true); return; }
        if (!data.expiration) { setMessage($cardFormMsg, 'Pick the expiration month and year.', true); return; }
        if (!data.billing_address) { setMessage($cardFormMsg, 'Add a billing address first.', true); return; }

        $.post(id ? '/payment-methods/update' : '/payment-methods/add', data)
            .done(function () {
                closeCardForm();
                setMessage($cardsMsg, id ? 'Card updated.' : 'Card saved.', false);
                loadCards();
            })
            .fail(function (xhr) { setMessage($cardFormMsg, errorText(xhr), true); });
    });

    loadAddresses();
});
