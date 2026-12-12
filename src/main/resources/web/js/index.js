// Skyward Airlines - page scripts (jQuery)

$(function () {
    const $loginMsg = $('#loginMsg');
    const $registerMsg = $('#registerMsg');
    const $searchMsg = $('#searchMsg');

    // ---------- Helpers ----------

    function showMessage($el, text, isError) {
        $el.text(text)
           .toggleClass('text-red-600', isError)
           .toggleClass('text-green-700', !isError);
    }

    function isValidEmail(email) {
        return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
    }

    /**
     * Hashes the password in the browser so the plain password is never sent to the server.
     * SHA-256 of "<lowercase email>:<password>" as 64 hex characters. Including the email means two
     * customers with the same password still send different hashes. Login must hash the same way.
     * Note: crypto.subtle only exists on https:// pages and on localhost.
     */
    async function hashPassword(email, password) {
        if (!window.crypto || !window.crypto.subtle) {
            throw new Error('Secure hashing needs https or localhost.');
        }
        const bytes = new TextEncoder().encode(email.toLowerCase() + ':' + password);
        const digest = await window.crypto.subtle.digest('SHA-256', bytes);
        return Array.from(new Uint8Array(digest))
            .map(b => b.toString(16).padStart(2, '0'))
            .join('');
    }

    // ---------- Modals (login + register) ----------

    function openModal($overlay) {
        closeModals();
        $overlay.removeClass('hidden').addClass('flex').attr('aria-hidden', 'false');
        $overlay.find('input').first().trigger('focus');
    }

    function closeModals() {
        $('.modal-overlay').removeClass('flex').addClass('hidden').attr('aria-hidden', 'true');
        $loginMsg.text('');
        $registerMsg.text('');
    }

    $('#openLogin, #switchToLogin').on('click', function (e) {
        e.preventDefault();
        openModal($('#loginOverlay'));
    });

    $('#openRegister').on('click', function (e) {
        e.preventDefault();
        openModal($('#registerOverlay'));
    });

    $('.modal-close').on('click', closeModals);

    // Close when clicking the dark background (not the card itself)
    $('.modal-overlay').on('click', function (e) {
        if (e.target === this) closeModals();
    });

    // Close on Escape
    $(document).on('keydown', function (e) {
        if (e.key === 'Escape') closeModals();
    });

    // ---------- Already logged in? ----------

    let loggedIn = false;

    // If the session cookie is still valid, turn "Log in" into a link to the flights screen
    $.getJSON('/session').done(function (customer) {
        loggedIn = true;
        $('#features').addClass('hidden'); // the info boxes are only for logged-out visitors
        $('#openLogin')
            .off('click')
            .text('My flights (' + customer.first_name + ')')
            .on('click', function () {
                window.location.href = '/flights';
            });
    });

    // My Trips: go to the flights screen if logged in, otherwise ask them to log in first
    // (after logging in, the login form sends them to /flights anyway)
    $('#myTrips').on('click', function (e) {
        if (!loggedIn) {
            e.preventDefault();
            openModal($('#loginOverlay'));
        }
    });

    // Other pages send logged-out visitors to /#login: open the login popup for them
    if (window.location.hash === '#login') {
        history.replaceState(null, '', '/');
        openModal($('#loginOverlay'));
    }

    // ---------- Login ----------

    $('#loginForm').on('submit', async function (e) {
        e.preventDefault();

        const email = $('#email').val().trim();
        const password = $('#password').val();

        if (!email || !password) {
            showMessage($loginMsg, 'Please enter your email and password.', true);
            return;
        }
        if (!isValidEmail(email)) {
            showMessage($loginMsg, 'Please enter a valid email address.', true);
            return;
        }

        const $submit = $('#loginSubmit').prop('disabled', true);

        let passwordHash;
        try {
            passwordHash = await hashPassword(email, password);
        } catch (err) {
            showMessage($loginMsg, err.message, true);
            $submit.prop('disabled', false);
            return;
        }

        $.post('/login', { email: email, password: passwordHash })
            .done(function () {
                // The server set the session cookie, so just go to the flights screen
                window.location.href = '/flights';
            })
            .fail(function (xhr) {
                const message = (xhr.status === 400 || xhr.status === 401) && xhr.responseText
                    ? xhr.responseText
                    : 'Something went wrong. Please try again.';
                showMessage($loginMsg, message, true);
                $submit.prop('disabled', false);
            });
    });

    // ---------- Register ----------

    $('#registerForm').on('submit', async function (e) {
        e.preventDefault();

        const data = {
            first_name: $('#regFirstName').val().trim(),
            last_name: $('#regLastName').val().trim(),
            email: $('#regEmail').val().trim(),
            password: $('#regPassword').val()
        };
        const confirm = $('#regConfirm').val();

        if (!data.first_name || !data.last_name || !data.email || !data.password) {
            showMessage($registerMsg, 'Please fill in every field.', true);
            return;
        }
        if (!isValidEmail(data.email)) {
            showMessage($registerMsg, 'Please enter a valid email address.', true);
            return;
        }
        if (data.password.length < 8) {
            showMessage($registerMsg, 'Password must be at least 8 characters.', true);
            return;
        }
        if (data.password !== confirm) {
            showMessage($registerMsg, 'Passwords do not match.', true);
            return;
        }

        const $submit = $('#registerSubmit').prop('disabled', true);

        try {
            data.password = await hashPassword(data.email, data.password);
        } catch (err) {
            showMessage($registerMsg, err.message, true);
            $submit.prop('disabled', false);
            return;
        }

        $.post('/register', data)
            .done(function () {
                // Account created: clear the form and send them to log in with their email filled in
                $('#registerForm')[0].reset();
                openModal($('#loginOverlay'));
                $('#email').val(data.email);
                $('#password').trigger('focus');
                showMessage($loginMsg, 'Account created! You can log in now.', false);
            })
            .fail(function (xhr) {
                // The server sends a readable message for 400 (bad input) and 409 (email taken)
                const message = (xhr.status === 400 || xhr.status === 409) && xhr.responseText
                    ? xhr.responseText
                    : 'Something went wrong. Please try again.';
                showMessage($registerMsg, message, true);
            })
            .always(function () {
                $submit.prop('disabled', false);
            });
    });

    // ---------- Flight search ----------


    // ---------- Cart ----------

    Cart.bindCount('.cart-count');

    // Checkout lives on the flights screen, which needs a login
    $('#openCart').on('click', function () {
        if (loggedIn) {
            window.location.href = '/flights#checkout';
        } else {
            openModal($('#loginOverlay'));
            showMessage($loginMsg, 'Log in to check out.', false);
        }
    });

    FlightSearch.loadAirports($('#from'), $('#to'));
    FlightSearch.initDateRange($('#depart'), $('#return'));

    $('#searchForm').on('submit', function (e) {
        e.preventDefault();

        FlightSearch.search($('#from').val(), $('#to').val(), $('#depart').val(), $('#return').val(),
            $('#searchResults'), $searchMsg, function (flight, from, to, $button) {
                // Anyone can fill the cart; checking out needs a login
                const added = Cart.add(flight, from, to);
                $button.text(added ? 'Added \u2713' : 'In cart').prop('disabled', true).addClass('opacity-60');
            });
    });
});
