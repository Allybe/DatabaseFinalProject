package tech.allydoes;

public class Constants {
    public static final boolean PRODUCTION = false;

    public static final int PROD_PORT = 8080;
    public static final int TEST_PORT = 8081;

    // Database (PostgreSQL)
    public static final String PROD_DB_URL = "jdbc:postgresql://localhost:5432/prod_db";
    public static final String PROD_DB_USER = "prod_user";
    public static final String PROD_DB_PASSWORD = "prod_password";

    public static final String TEST_DB_URL = "jdbc:postgresql://localhost:5432/postgres";
    public static final String TEST_DB_USER = "airline";
    public static final String TEST_DB_PASSWORD = "password";
}
