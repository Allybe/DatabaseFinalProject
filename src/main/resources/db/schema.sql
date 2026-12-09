-- Ally Airlines schema (Phase II, Group 7)
-- Run automatically by DatabaseManager.initializeDatabase() when the tables don't exist yet.
-- The database itself is created separately by DatabaseManager, because CREATE DATABASE
-- can't run inside the same transaction as these statements.

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS citext;

CREATE TABLE airports (
    iata_code CHAR(3) PRIMARY KEY,
    display_name TEXT NOT NULL,
    country VARCHAR(3) NOT NULL, --ISO 3166-1 alpha-3
    state VARCHAR(2),

    CONSTRAINT needs_state
        CHECK (
            (country IN ('USA', 'CAN') AND state IS NOT NULL)
            OR
            (country NOT IN ('USA', 'CAN') AND state IS NULL)
        )
);

CREATE TABLE customers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    first_name TEXT NOT NULL,
    last_name TEXT NOT NULL,
    email CITEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,

    home_airport CHAR(3) REFERENCES airports(iata_code)
);

CREATE TABLE addresses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    street_address TEXT NOT NULL,
    city TEXT NOT NULL,
    state VARCHAR(2),
    country VARCHAR(3) NOT NULL, --ISO 3166-1 alpha-3

    customer_id UUID REFERENCES customers(id) NOT NULL,

    CONSTRAINT needs_state
        CHECK (
            (country IN ('USA', 'CAN') AND state IS NOT NULL)
            OR
            (country NOT IN ('USA', 'CAN') AND state IS NULL)
        ),
    CONSTRAINT address_customer_unique UNIQUE (id, customer_id)
);

CREATE TABLE airline (
    code CHAR(2) PRIMARY KEY,
    display_name TEXT NOT NULL,
    country VARCHAR(3) NOT NULL --ISO 3166-1 alpha-3
);

CREATE TABLE flight (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    flight_number INT NOT NULL,
    flight_date DATE NOT NULL,

    first_class_capacity INT NOT NULL CHECK (first_class_capacity >= 0),
    economy_class_capacity INT NOT NULL CHECK (economy_class_capacity >= 0),

    first_class_price INT NOT NULL CHECK (first_class_price > 0),
    economy_class_price INT NOT NULL CHECK (economy_class_price > 0),
    departure_time TIMESTAMPTZ NOT NULL,
    arrival_time TIMESTAMPTZ NOT NULL,

    airline_code CHAR(2) REFERENCES airline(code) NOT NULL,
    departing_airport_iata_code CHAR(3) REFERENCES airports(iata_code) NOT NULL,
    arrival_airport_iata_code CHAR(3) REFERENCES airports(iata_code) NOT NULL,
    CONSTRAINT flight_identity_unique UNIQUE (airline_code, flight_number, flight_date),
    CONSTRAINT first_class_costs_more CHECK (first_class_price > economy_class_price),
    CONSTRAINT arrives_after_departure CHECK (arrival_time > departure_time),
    CONSTRAINT different_airports CHECK (departing_airport_iata_code <> arrival_airport_iata_code)
);

-- In a real world scenario we would likely not store credit cards, instead handling payment
-- through a 3rd party. This is only for this assignment.
CREATE TABLE payment_methods (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    card_number VARCHAR(16) NOT NULL,
    cvv VARCHAR(3) NOT NULL,
    expiration_date DATE NOT NULL,
    billing_address UUID NOT NULL,
    customer_id UUID REFERENCES customers(id) NOT NULL,

    CONSTRAINT billing_address_owned_by_customer
        FOREIGN KEY (billing_address, customer_id) REFERENCES addresses(id, customer_id),
    CONSTRAINT payment_customer_unique UNIQUE (id, customer_id)
);

CREATE TABLE bookings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID REFERENCES customers(id) NOT NULL,
    payment_id UUID NOT NULL,

    CONSTRAINT payment_owned_by_customer
        FOREIGN KEY (payment_id, customer_id) REFERENCES payment_methods(id, customer_id)
);

CREATE TABLE booking_flights (
    booking_id UUID REFERENCES bookings(id) ON DELETE CASCADE NOT NULL,
    flight_id UUID REFERENCES flight(id) NOT NULL,
    class TEXT CHECK (class IN ('FIRST', 'ECONOMY')) NOT NULL, -- TEXT type because we might want to add more classes at some point

    PRIMARY KEY (booking_id, flight_id)
);

CREATE INDEX index_flight_search ON flight (departing_airport_iata_code, arrival_airport_iata_code, departure_time);
CREATE INDEX index_flight_date ON flight (flight_date);
CREATE INDEX index_addresses_customer ON addresses (customer_id);
CREATE INDEX index_payment_methods_customer ON payment_methods (customer_id);
CREATE INDEX index_bookings_customer ON bookings (customer_id);
CREATE INDEX index_bookings_payment ON bookings (payment_id);
CREATE INDEX index_booking_flights_flight ON booking_flights (flight_id, class);
