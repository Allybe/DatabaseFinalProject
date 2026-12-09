// Skyward Airlines - page scripts (jQuery)

$(function () {
    const $overlay = $('#loginOverlay');
    const $loginMsg = $('#loginMsg');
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

    // ---------- Login modal ----------

    function openLogin(e) {
        if (e) e.preventDefault();
        $overlay.removeClass('hidden').addClass('flex').attr('aria-hidden', 'false');
        $('#email').trigger('focus');
    }

    function closeLogin() {
        $overlay.removeClass('flex').addClass('hidden').attr('aria-hidden', 'true');
        $loginMsg.text('');
    }

    $('#openLogin').on('click', openLogin);
    $('#closeLogin').on('click', closeLogin);

    // Close when clicking the dark background (not the card itself)
    $overlay.on('click', function (e) {
        if (e.target === this) closeLogin();
    });

    // Close on Escape
    $(document).on('keydown', function (e) {
        if (e.key === 'Escape') closeLogin();
    });

    $('#loginForm').on('submit', function (e) {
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

        // TODO: send credentials to the backend once it exists, e.g.
        // $.post('/login', { email, password }).done(...).fail(...);
        showMessage($loginMsg, 'Login is not connected to the server yet.', false);
    });

    // ---------- Flight search ----------

    // Hide the return date for one-way trips
    $('input[name="trip"]').on('change', function () {
        $('#returnField').toggleClass('invisible', $(this).val() === 'oneway');
    });

    $('#searchForm').on('submit', function (e) {
        e.preventDefault();

        // TODO: query the backend for flights once it exists, e.g.
        // $.getJSON('/flights', { from, to, depart }).done(...);
        $searchMsg.text('Flight search is not connected to the server yet.');
    });
});
