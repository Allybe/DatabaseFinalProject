package tech.allydoes.database;

public class Queries {
    public static final String ADD_USER = "INSERT INTO customers (first_name, last_name, email, password_hash) VALUES (?, ?, ?, ?)";
    public static final String GET_USER_BY_EMAIL = "SELECT id, first_name, last_name, password_hash FROM customers WHERE email = ?";

    public static final String ADD_ADDRESS = "INSERT INTO addresses (street_address, city, state, country, customer_id) VALUES (?, ?, ?, ?, ?)";
    public static final String GET_ADDRESSES = "SELECT id, street_address, city, state, country FROM addresses WHERE customer_id = ?";
    public static final String UPDATE_ADDRESS = "UPDATE addresses SET street_address = ?, city = ?, state = ?, country = ? WHERE id = ? AND customer_id = ?";
    public static final String DELETE_ADDRESS = "DELETE FROM addresses WHERE id = ? AND customer_id = ?";

    public static final String ADD_PAYMENT_METHOD = "INSERT INTO payment_methods (card_number, cvv, expiration_date, billing_address, customer_id) VALUES (?, ?, ?, ?, ?)";
    public static final String GET_USER_PAYMENT_METHOD = "SELECT id, card_number, expiration_date, billing_address FROM payment_methods WHERE customer_id = ?";
    public static final String UPDATE_PAYMENT_METHOD = "UPDATE payment_methods SET card_number = ?, cvv = ?, expiration_date = ?, billing_address = ? WHERE id = ? AND customer_id = ?";
    public static final String DELETE_PAYMENT_METHOD = "DELETE FROM payment_methods WHERE id = ? AND customer_id = ?";

    public static final String GET_ALL_AIRPORTS = "SELECT iata_code, display_name, country, state FROM airports";

    public static final String GET_FLIGHTS_FROM_TO = "SELECT id, flight_number, flight_date, first_class_capacity, economy_class_capacity, first_class_price, economy_class_price, departure_time, arrival_time, airline_code FROM flight WHERE departing_airport_iata_code = ? AND arrival_airport_iata_code = ? LIMIT 10";
    public static final String GET_FLIGHTS_FROM_TO_BEFORE_AFTER = "SELECT id, flight_number, flight_date, first_class_capacity, economy_class_capacity, first_class_price, economy_class_price, departure_time, arrival_time, airline_code FROM flight WHERE departing_airport_iata_code = ? AND arrival_airport_iata_code = ? AND flight_date >= ? AND flight_date < ?";
    public static final String GET_FLIGHTS_FROM_TO_BEFORE_AFTER_SORT_BY_PRICE = "SELECT id, flight_number, flight_date, first_class_capacity, economy_class_capacity, first_class_price, economy_class_price, departure_time, arrival_time, airline_code FROM flight WHERE departing_airport_iata_code = ? AND arrival_airport_iata_code = ? AND flight_date >= ? AND flight_date < ? ORDER BY economy_class_price, departure_time";
    public static final String GET_FLIGHT = "SELECT id, flight_number, flight_date, first_class_capacity, economy_class_capacity, first_class_price, economy_class_price, departure_time, arrival_time, airline_code, departing_airport_iata_code, arrival_airport_iata_code FROM flight WHERE id = ?";
    public static final String LOCK_FLIGHT = "SELECT id FROM flight WHERE id = ? FOR UPDATE";

    public static final String ADD_BOOKING = "INSERT INTO bookings (customer_id, payment_id) VALUES (?, ?)";
    public static final String ADD_BOOKING_FLIGHTS_FIRST_CLASS = "INSERT INTO booking_flights (booking_id, flight_id, class) SELECT ?, ?, 'FIRST' WHERE (SELECT COUNT(*) FROM booking_flights WHERE flight_id = ? AND class = 'FIRST') < (SELECT first_class_capacity FROM flight WHERE id = ?)";
    public static final String ADD_BOOKING_FLIGHTS_ECO_CLASS = "INSERT INTO booking_flights (booking_id, flight_id, class) SELECT ?, ?, 'ECONOMY' WHERE (SELECT COUNT(*) FROM booking_flights WHERE flight_id = ? AND class = 'ECONOMY') < (SELECT economy_class_capacity FROM flight WHERE id = ?)";

    public static final String GET_CUSTOMER_BOOKINGS = "SELECT id, customer_id, payment_id FROM bookings WHERE customer_id = ?";
    public static final String GET_BOOKINGS_FLIGHTS = "SELECT flight_id, class FROM booking_flights WHERE booking_id = ?";

    public static final String GET_SOLD_FIRST_CLASS_SEATS_COUNT = "SELECT count(*) FROM booking_flights WHERE flight_id = ? AND class = 'FIRST'";
    public static final String GET_SOLD_ECO_CLASS_SEATS_COUNT = "SELECT count(*) FROM booking_flights WHERE flight_id = ? AND class = 'ECONOMY'";

    public static final String CANCEL_BOOKING = "DELETE FROM bookings WHERE id = ? AND customer_id = ?";

    public static final String GET_AIRLINE = "SELECT code, display_name, country FROM airline WHERE code = ?";
}

