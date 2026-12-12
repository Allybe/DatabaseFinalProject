package tech.allydoes.web.GET;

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
 * GET /addresses: the logged-in customer's addresses as [{id, street_address, city, state, country}].
 * 401 if not logged in: the customer always comes from the session cookie, never from the request.
 */
public class AddressesHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(AddressesHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public AddressesHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return HttpServerHandler.sendContent("Please log in.", TEXT, HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }
        try {
            JsonArray body = new JsonArray();
            for (DatabaseManager.Address address : databaseManager.getAddresses(customer.id())) {
                JsonObject json = new JsonObject();
                json.addProperty("id", address.id().toString());
                json.addProperty("street_address", address.streetAddress());
                json.addProperty("city", address.city());
                json.addProperty("state", address.state());
                json.addProperty("country", address.country());
                body.add(json);
            }
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (SQLException e) {
            return serverError(e, request, channelHandlerContext);
        }
    }

    private ChannelFuture badRequest(String message, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
    }

    private ChannelFuture serverError(SQLException e, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        logger.error("AddressesHandler failed", e);
        return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/addresses";
    }

    @Override
    public String getRequestType() {
        return "GET";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {};
    }
}
