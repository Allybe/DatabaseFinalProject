package tech.allydoes.database;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.Constants;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Array;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DatabaseManager {
    private static final Logger logger = LogManager.getLogger(DatabaseManager.class);

    /** SQL file (in src/main/resources) that creates every table. */
    private static final String SCHEMA_RESOURCE = "/db/schema.sql";

    /** Every table schema.sql creates. If all of these exist, the database is ready. */
    private static final List<String> REQUIRED_TABLES = List.of(
            "airports",
            "customers",
            "addresses",
            "airline",
            "flight",
            "payment_methods",
            "bookings",
            "booking_flights"
    );

    private String url;
    private String user;
    private String password;

    public DatabaseManager() {
        init();
    }

    public void init() {
        if (Constants.PRODUCTION) {
            url = Constants.PROD_DB_URL;
            user = Constants.PROD_DB_USER;
            password = Constants.PROD_DB_PASSWORD;
        } else {
            url = Constants.TEST_DB_URL;
            user = Constants.TEST_DB_USER;
            password = Constants.TEST_DB_PASSWORD;
        }
        logger.info("Database initialized ({})", url);
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Makes sure the database exists and has all of its tables.
     * Creates the database if it's missing, then runs schema.sql if none of the tables exist yet.
     * Safe to call on every startup: it does nothing when everything is already set up.
     */
    public void initializeDatabase() throws SQLException {
        createDatabaseIfMissing();
        createTablesIfMissing();
    }

    /**
     * Postgres can't create a database while connected to it, so this connects to the
     * built-in "postgres" database on the same server and creates ours from there.
     */
    private void createDatabaseIfMissing() throws SQLException {
        int slash = url.lastIndexOf('/');
        String databaseName = url.substring(slash + 1);
        int query = databaseName.indexOf('?');
        if (query >= 0) {
            databaseName = databaseName.substring(0, query);
        }
        String maintenanceUrl = url.substring(0, slash + 1) + "postgres";

        try (Connection connection = DriverManager.getConnection(maintenanceUrl, user, password)) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT 1 FROM pg_database WHERE datname = ?")) {
                statement.setString(1, databaseName);
                try (ResultSet result = statement.executeQuery()) {
                    if (result.next()) {
                        logger.info("Database '{}' already exists", databaseName);
                        return;
                    }
                }
            }

            logger.info("Database '{}' not found, creating it", databaseName);
            try (Statement statement = connection.createStatement()) {
                // Identifiers can't be bound as parameters, so quote the name ourselves.
                statement.execute("CREATE DATABASE \"" + databaseName.replace("\"", "\"\"") + "\"");
            }
        }
    }

    /**
     * Checks which of the required tables exist.
     * - All of them: nothing to do.
     * - None of them: runs schema.sql in one transaction, so it either fully works or changes nothing.
     * - Only some: stops with an error instead of guessing, since the database is in a half-built state.
     */
    private void createTablesIfMissing() throws SQLException {
        try (Connection connection = getConnection()) {
            Set<String> existingTables = findExistingTables(connection);

            if (existingTables.containsAll(REQUIRED_TABLES)) {
                logger.info("All {} tables are present, database is ready", REQUIRED_TABLES.size());
                return;
            }

            if (!existingTables.isEmpty()) {
                List<String> missing = new ArrayList<>(REQUIRED_TABLES);
                missing.removeAll(existingTables);
                throw new SQLException("Database is only partly set up. Missing tables: " + missing
                        + ". Drop the existing tables or fix them by hand, then restart.");
            }

            logger.info("No tables found, running {}", SCHEMA_RESOURCE);
            List<String> statements = loadSchemaStatements();

            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
            logger.info("Created schema ({} statements)", statements.size());
        }
    }

    private Set<String> findExistingTables(Connection connection) throws SQLException {
        Set<String> existingTables = new HashSet<>();
        String sql = "SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = current_schema() AND table_name = ANY (?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Array tableNames = connection.createArrayOf("text", REQUIRED_TABLES.toArray());
            statement.setArray(1, tableNames);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    existingTables.add(result.getString("table_name"));
                }
            }
        }
        return existingTables;
    }

    /** Reads schema.sql, drops "--" comments, and splits it into separate statements on ";". */
    private List<String> loadSchemaStatements() {
        String script;
        try (InputStream in = DatabaseManager.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(SCHEMA_RESOURCE + " not found on classpath");
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + SCHEMA_RESOURCE, e);
        }

        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\n")) {
            int comment = line.indexOf("--");
            withoutComments.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
        }

        List<String> statements = new ArrayList<>();
        for (String sql : withoutComments.toString().split(";")) {
            if (!sql.isBlank()) {
                statements.add(sql.trim());
            }
        }
        return statements;
    }
}
