package tech.allydoes.database;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.Constants;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseManager {
    private static final Logger logger = LogManager.getLogger(DatabaseManager.class);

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
}
