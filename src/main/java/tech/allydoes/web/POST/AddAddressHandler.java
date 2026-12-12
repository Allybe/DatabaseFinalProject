package tech.allydoes.web.POST;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.auth.SessionManager;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.database.DatabaseManager.Customer;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * POST /addresses/add with street_address, city, country (3-letter ISO code, e.g. USA) and state
 * (2 letters, only for USA/CAN; leave it out otherwise). 200 + {"id"} on success, 400 on bad input.
 * 401 if not logged in: the customer always comes from the session cookie, never from the request.
 */
public class AddAddressHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(AddAddressHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public AddAddressHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return HttpServerHandler.sendContent("Please log in.", TEXT, HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }
        String street = parameters.get("street_address").getFirst().trim();
        String city = parameters.get("city").getFirst().trim();
        String country = parameters.get("country").getFirst().trim().toUpperCase();
        String state = parameters.containsKey("state") ? parameters.get("state").getFirst().trim().toUpperCase() : null;

        String problem = checkAddress(country, state);
        if (problem != null) {
            return badRequest(problem, request, channelHandlerContext);
        }

        try {
            JsonObject body = new JsonObject();
            body.addProperty("id", databaseManager.addAddress(customer.id(), street, city, state, country).toString());
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (SQLException e) {
            return serverError(e, request, channelHandlerContext);
        }
    }

    /**
     * Country/state rules shared with POST /addresses/update. Returns a message for the user, or null if fine.
     * Same rule as the needs_state constraint in schema.sql, checked here for a friendlier message.
     */
    public static String checkAddress(String country, String state) {
        boolean needsState = country.equals("USA") || country.equals("CAN");
        if (!country.matches("^[A-Z]{3}$")) {
            return "Country must be a 3-letter code like USA.";
        }
        if (needsState && (state == null || !state.matches("^[A-Z]{2}$"))) {
            return "US and Canadian addresses need a 2-letter state or province.";
        }
        if (!needsState && state != null) {
            return "Only US and Canadian addresses have a state.";
        }
        return null;
    }

    private ChannelFuture badRequest(String message, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
    }

    private ChannelFuture serverError(SQLException e, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        logger.error("AddAddressHandler failed", e);
        return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/addresses/add";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"street_address", "city", "country"};
    }
}
