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
