package tech.allydoes.database;

public class Queries {
    public static final String ADD_USER = "INSERT INTO customers (first_name, last_name, email, password_hash) VALUES (?, ?, ?, ?)";
    public static final String GET_USER_BY_EMAIL = "SELECT id, first_name, last_name, password_hash FROM customers WHERE email = ?";
}

