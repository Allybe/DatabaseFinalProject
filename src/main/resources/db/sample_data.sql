-- Sample data, loaded by DatabaseManager.initializeDatabase() on every startup.
-- Every insert uses ON CONFLICT DO NOTHING so re-running it never duplicates rows.
-- Note: the loader splits statements on ";" and strips "--" comments, so don't put
-- either of those inside a quoted value.

-- Airports: country is ISO 3166-1 alpha-3. USA and CAN airports need a state/province,
-- all others must leave it NULL (see the needs_state constraint).
INSERT INTO airports (iata_code, display_name, country, state) VALUES
    -- United States
    ('ORD', 'Chicago O''Hare International Airport',               'USA', 'IL'),
    ('MDW', 'Chicago Midway International Airport',                'USA', 'IL'),
    ('ATL', 'Hartsfield-Jackson Atlanta International Airport',    'USA', 'GA'),
    ('LAX', 'Los Angeles International Airport',                   'USA', 'CA'),
    ('SFO', 'San Francisco International Airport',                 'USA', 'CA'),
    ('JFK', 'John F. Kennedy International Airport',               'USA', 'NY'),
    ('LGA', 'LaGuardia Airport',                                   'USA', 'NY'),
    ('DFW', 'Dallas/Fort Worth International Airport',             'USA', 'TX'),
    ('IAH', 'George Bush Intercontinental Airport',                'USA', 'TX'),
    ('DEN', 'Denver International Airport',                        'USA', 'CO'),
    ('SEA', 'Seattle-Tacoma International Airport',                'USA', 'WA'),
    ('MIA', 'Miami International Airport',                         'USA', 'FL'),
    ('BOS', 'Boston Logan International Airport',                  'USA', 'MA'),
    ('MSP', 'Minneapolis-Saint Paul International Airport',        'USA', 'MN'),
    ('PHX', 'Phoenix Sky Harbor International Airport',            'USA', 'AZ'),
    -- Canada
    ('YYZ', 'Toronto Pearson International Airport',               'CAN', 'ON'),
    ('YVR', 'Vancouver International Airport',                     'CAN', 'BC'),
    ('YUL', 'Montreal-Trudeau International Airport',              'CAN', 'QC'),
    -- International (no state)
    ('MEX', 'Mexico City International Airport',                   'MEX', NULL),
    ('LHR', 'London Heathrow Airport',                             'GBR', NULL),
    ('CDG', 'Paris Charles de Gaulle Airport',                     'FRA', NULL),
    ('FRA', 'Frankfurt Airport',                                   'DEU', NULL),
    ('NRT', 'Tokyo Narita International Airport',                  'JPN', NULL),
    ('DXB', 'Dubai International Airport',                         'ARE', NULL)
ON CONFLICT (iata_code) DO NOTHING;

-- Airlines: code is the 2-character IATA airline code, country is ISO 3166-1 alpha-3.
INSERT INTO airline (code, display_name, country) VALUES
    -- United States
    ('FU', 'American Airlines',  'USA'),
    ('UA', 'United Airlines',    'USA'),
    ('DL', 'Delta Air Lines',    'USA'),
    ('WN', 'Southwest Airlines', 'USA'),
    ('AS', 'Alaska Airlines',    'USA'),
    ('B6', 'JetBlue Airways',    'USA'),
    -- Canada
    ('AC', 'Air Canada',         'CAN'),
    ('WS', 'WestJet',            'CAN'),
    -- International
    ('AM', 'Aeromexico',         'MEX'),
    ('BA', 'British Airways',    'GBR'),
    ('AF', 'Air France',         'FRA'),
    ('LH', 'Lufthansa',          'DEU'),
    ('JL', 'Japan Airlines',     'JPN'),
    ('EK', 'Emirates',           'ARE'),
    ('AA', 'Ally Airlines',           'ARE')
ON CONFLICT (code) DO NOTHING;

-- Flights: every airline flies from its hub to every other airport and back, once a day each way,
-- from 2026-11-01 through 2027-01-31. Everything before today has already landed, so there are
-- past flights (for history and status) as well as upcoming ones to book.
--   * Flight numbers are fixed per route (outbound even, return odd), so re-running skips existing
--     flights through the flight_identity_unique constraint (airline, number, date).
--   * Flight time comes from the great-circle distance between the airports (about 800 km/h + 30 min).
--   * Economy price grows with distance and first class costs 3x. Long flights (over 4000 km) get a bigger plane.
--   * Times are stored in UTC.
INSERT INTO flight (
    flight_number, flight_date,
    first_class_capacity, economy_class_capacity,
    first_class_price, economy_class_price,
    departure_time, arrival_time,
    airline_code, departing_airport_iata_code, arrival_airport_iata_code
)
WITH coords (iata_code, lat, lon) AS (
    VALUES
        ('ORD', 41.97, -87.91), ('MDW', 41.79, -87.75), ('ATL', 33.64, -84.43),
        ('LAX', 33.94, -118.41), ('SFO', 37.62, -122.38), ('JFK', 40.64, -73.78),
        ('LGA', 40.78, -73.87), ('DFW', 32.90, -97.04), ('IAH', 29.98, -95.34),
        ('DEN', 39.86, -104.67), ('SEA', 47.45, -122.31), ('MIA', 25.80, -80.29),
        ('BOS', 42.37, -71.01), ('MSP', 44.88, -93.22), ('PHX', 33.43, -112.01),
        ('YYZ', 43.68, -79.63), ('YVR', 49.19, -123.18), ('YUL', 45.47, -73.74),
        ('MEX', 19.44, -99.07), ('LHR', 51.47, -0.45), ('CDG', 49.01, 2.55),
        ('FRA', 50.04, 8.56), ('NRT', 35.77, 140.39), ('DXB', 25.25, 55.36)
),
hubs (airline_code, hub) AS (
    VALUES
        ('AA', 'ORD'), ('FU', 'DFW'), ('UA', 'ORD'), ('DL', 'ATL'), ('WN', 'MDW'),
        ('AS', 'SEA'), ('B6', 'JFK'), ('AC', 'YYZ'), ('WS', 'YVR'), ('AM', 'MEX'),
        ('BA', 'LHR'), ('AF', 'CDG'), ('LH', 'FRA'), ('JL', 'NRT'), ('EK', 'DXB')
),
-- One row per airline and destination, with its route number (1, 2, 3, ...) and distance in km
routes AS (
    SELECT
        a.code AS airline_code,
        h.hub,
        dest.iata_code AS destination,
        ROW_NUMBER() OVER (PARTITION BY a.code ORDER BY dest.iata_code) AS route_no,
        6371 * 2 * ASIN(SQRT(
            POWER(SIN(RADIANS(cd.lat - ch.lat) / 2), 2)
            + COS(RADIANS(ch.lat)) * COS(RADIANS(cd.lat)) * POWER(SIN(RADIANS(cd.lon - ch.lon) / 2), 2)
        )) AS km
    FROM airline a
    JOIN hubs h ON h.airline_code = a.code
    JOIN airports hub_airport ON hub_airport.iata_code = h.hub
    JOIN coords ch ON ch.iata_code = h.hub
    JOIN airports dest ON dest.iata_code <> h.hub
    JOIN coords cd ON cd.iata_code = dest.iata_code
),
-- Each route in both directions
legs AS (
    SELECT airline_code, hub AS from_airport, destination AS to_airport,
           100 + route_no * 2 AS flight_number, km, route_no, 0 AS is_return
    FROM routes
    UNION ALL
    SELECT airline_code, destination, hub,
           101 + route_no * 2, km, route_no, 1
    FROM routes
),
days AS (
    SELECT d::date AS flight_date
    FROM generate_series(DATE '2026-11-01', DATE '2027-01-31', INTERVAL '1 day') AS d
),
-- Departure time: spread between 06:00 and 19:55 UTC so routes don't all leave at once
scheduled AS (
    SELECT l.*, dy.flight_date,
           (dy.flight_date + make_interval(
                hours => (6 + ((l.route_no * 5 + l.is_return * 7) % 14))::int,
                mins  => (((l.route_no * 25) % 12) * 5)::int
           )) AT TIME ZONE 'UTC' AS departs,
           make_interval(mins => (30 + l.km / 800 * 60)::int) AS duration,
           (60 + l.km * 0.11)::int AS economy_price
    FROM legs l
    CROSS JOIN days dy
)
SELECT
    flight_number,
    flight_date,
    CASE WHEN km > 4000 THEN 32 ELSE 16 END,
    CASE WHEN km > 4000 THEN 280 ELSE 150 END,
    economy_price * 3,
    economy_price,
    departs,
    departs + duration,
    airline_code,
    from_airport,
    to_airport
FROM scheduled
ON CONFLICT ON CONSTRAINT flight_identity_unique DO NOTHING;
