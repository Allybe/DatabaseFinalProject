// Ally Airlines - cart (jQuery)
// Flights the customer wants to book together. Checkout turns the whole cart into ONE booking
// (bookings row) with one booking_flights row per flight, paid with one card.
// The cart lives in the browser (localStorage) so it survives page changes; nothing is held
// in the database until checkout.

window.Cart = (function () {
    const KEY = 'cart';

    function get() {
        return JSON.parse(localStorage.getItem(KEY) || '[]');
    }

    function save(items) {
        localStorage.setItem(KEY, JSON.stringify(items));
        $(document).trigger('cart:changed', [items]);
    }

    /** Adds a flight (from a search result). Returns false if it's already in the cart. */
    function add(flight, from, to) {
        const items = get();
        if (items.some(item => item.id === flight.id)) {
            return false;
        }
        items.push({
            id: flight.id,
            airline_name: flight.airline_name,
            airline_code: flight.airline_code,
            flight_number: flight.flight_number,
            departure_time: flight.departure_time,
            arrival_time: flight.arrival_time,
            economy_class_price: flight.economy_class_price,
            first_class_price: flight.first_class_price,
            economy_class_seats_left: flight.economy_class_seats_left,
            first_class_seats_left: flight.first_class_seats_left,
            from: from,
            to: to,
            seat_class: flight.economy_class_seats_left > 0 ? 'ECONOMY' : 'FIRST'   // matches booking_flights.class
        });
        save(items);
        return true;
    }

    function remove(flightId) {
        save(get().filter(item => item.id !== flightId));
    }

    function setClass(flightId, seatClass) {
        save(get().map(item => item.id === flightId ? Object.assign(item, { seat_class: seatClass }) : item));
    }

    function clear() {
        save([]);
    }

    function price(item) {
        return item.seat_class === 'FIRST' ? item.first_class_price : item.economy_class_price;
    }

    function total() {
        return get().reduce((sum, item) => sum + price(item), 0);
    }

    /** Keeps every element matching selector showing the number of flights in the cart. */
    function bindCount(selector) {
        const update = () => $(selector).text(get().length);
        $(document).on('cart:changed', update);
        // Another tab changed the cart
        $(window).on('storage', function (e) {
            if (e.originalEvent.key === KEY) update();
        });
        update();
    }

    return { get, add, remove, setClass, clear, price, total, bindCount };
})();
