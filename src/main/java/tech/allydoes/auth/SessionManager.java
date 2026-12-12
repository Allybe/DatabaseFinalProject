package tech.allydoes.auth;

import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.cookie.Cookie;
import io.netty.handler.codec.http.cookie.DefaultCookie;
import io.netty.handler.codec.http.cookie.ServerCookieDecoder;
import io.netty.handler.codec.http.cookie.ServerCookieEncoder;
import tech.allydoes.database.DatabaseManager.Customer;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps track of logged-in customers.
 * On login the server makes a random token, remembers token -> customer, and sends the token
 * to the browser as an HttpOnly cookie (page JavaScript can't read it, the browser just sends it back).
 * Any handler can then call getCustomer(request) to find out who is making the request.
 *
 * Sessions are kept in memory, so restarting the server logs everyone out.
 */
public final class SessionManager {
    public static final String COOKIE_NAME = "session";
    private static final Duration LIFETIME = Duration.ofHours(8);
    private static final SecureRandom RANDOM = new SecureRandom();

    private record Session(Customer customer, Instant expiresAt) {
    }

    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private SessionManager() {
    }

    /** Starts a session for the customer and returns the Set-Cookie header value to send back. */
    public static String startSession(Customer customer) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(customer, Instant.now().plus(LIFETIME)));
        return cookie(token, LIFETIME.toSeconds());
    }

    /** Returns the logged-in customer for this request, or null if there is no valid session. */
    public static Customer getCustomer(FullHttpRequest request) {
        String token = readToken(request);
        if (token == null) {
            return null;
        }
        Session session = sessions.get(token);
        if (session == null) {
            return null;
        }
        if (Instant.now().isAfter(session.expiresAt())) {
            sessions.remove(token);
            return null;
        }
        return session.customer();
    }

    /** Ends the request's session (if any) and returns a Set-Cookie header value that clears the cookie. */
    public static String endSession(FullHttpRequest request) {
        String token = readToken(request);
        if (token != null) {
            sessions.remove(token);
        }
        return cookie("", 0);
    }

    private static String readToken(FullHttpRequest request) {
        String header = request.headers().get(HttpHeaderNames.COOKIE);
        if (header == null) {
            return null;
        }
        for (Cookie cookie : ServerCookieDecoder.STRICT.decode(header)) {
            if (cookie.name().equals(COOKIE_NAME)) {
                return cookie.value();
            }
        }
        return null;
    }

    private static String cookie(String value, long maxAgeSeconds) {
        DefaultCookie cookie = new DefaultCookie(COOKIE_NAME, value);
        cookie.setHttpOnly(true);               // not readable from JavaScript
        cookie.setSameSite(io.netty.handler.codec.http.cookie.CookieHeaderNames.SameSite.Strict);
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);
        // TODO: cookie.setSecure(true) once the site runs on HTTPS
        return ServerCookieEncoder.STRICT.encode(cookie);
    }
}
