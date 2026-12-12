package tech.allydoes.web.POST;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.auth.SessionManager;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.web.GET.SessionHandler;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * POST /login with form fields email, password.
 * "password" is the browser's SHA-256 hash (64 hex characters), the same as for /register.
 * 200 + {"id", "first_name", "last_name"} when the login is correct, plus an HttpOnly "session" cookie
 * (see SessionManager) that the browser sends with every later request.
 * 401 when the email or password is wrong (same message for both, so it doesn't reveal which emails exist).
 */
public class LoginHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(LoginHandler.class);
    private static final Pattern CLIENT_HASH = Pattern.compile("^[0-9a-f]{64}$");
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public LoginHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        String email = parameters.get("email").getFirst().trim();
        String password = parameters.get("password").getFirst();

        if (!CLIENT_HASH.matcher(password).matches()) {
            return HttpServerHandler.sendContent("Password was not sent in the expected hashed format.", TEXT,
                    HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }

        try {
            DatabaseManager.Customer customer = databaseManager.loginUser(email, password);
            if (customer == null) {
                return HttpServerHandler.sendContent("Invalid email or password.", TEXT,
                        HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
            }

            DefaultHttpHeaders headers = new DefaultHttpHeaders();
            headers.set(HttpHeaderNames.SET_COOKIE, SessionManager.startSession(customer));
            return HttpServerHandler.sendContent(SessionHandler.toJson(customer), "application/json; charset=utf-8",
                    HttpResponseStatus.OK, headers, request, channelHandlerContext);
        } catch (SQLException e) {
            logger.error("Login failed", e);
            return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                    HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    @Override
    public String getRequestName() {
        return "/login";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"email", "password"};
    }
}
