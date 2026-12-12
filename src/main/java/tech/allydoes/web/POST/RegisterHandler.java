package tech.allydoes.web.POST;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.auth.PasswordHasher;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * POST /register with form fields first_name, last_name, email, password.
 * "password" is the SHA-256 hash the browser makes (64 hex characters), never the plain password.
 * The server hashes it again with PBKDF2 before storing it, so a leaked table can't be used to log in.
 * 200 + {"id": "..."} when the customer was created.
 * 400 when a field is invalid, 409 when the email is already registered, 500 on any other database error.
 */
public class RegisterHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(RegisterHandler.class);
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern CLIENT_HASH = Pattern.compile("^[0-9a-f]{64}$");
    private static final String UNIQUE_VIOLATION = "23505";

    private final DatabaseManager databaseManager;

    public RegisterHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        String firstName = parameters.get("first_name").getFirst().trim();
        String lastName = parameters.get("last_name").getFirst().trim();
        String email = parameters.get("email").getFirst().trim();
        String password = parameters.get("password").getFirst();

        if (firstName.isEmpty() || lastName.isEmpty()) {
            return badRequest("First and last name are required.", request, channelHandlerContext);
        }
        if (!EMAIL.matcher(email).matches()) {
            return badRequest("Please enter a valid email address.", request, channelHandlerContext);
        }
        if (!CLIENT_HASH.matcher(password).matches()) {
            // The 8-character minimum is checked in the browser, before hashing.
            return badRequest("Password was not sent in the expected hashed format.", request, channelHandlerContext);
        }

        try {
            UUID id = databaseManager.addUser(firstName, lastName, email, PasswordHasher.hash(password));
            return HttpServerHandler.sendContent("{\"id\":\"" + id + "\"}", request, channelHandlerContext);
        } catch (SQLException e) {
            if (UNIQUE_VIOLATION.equals(e.getSQLState())) {
                return HttpServerHandler.sendContent("An account with that email already exists.", "text/plain; charset=utf-8",
                        HttpResponseStatus.CONFLICT, request, channelHandlerContext);
            }
            logger.error("Registering customer failed", e);
            return HttpServerHandler.sendContent("Something went wrong. Please try again.", "text/plain; charset=utf-8",
                    HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    private ChannelFuture badRequest(String message, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, "text/plain; charset=utf-8", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/register";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"first_name", "last_name", "email", "password"};
    }
}
