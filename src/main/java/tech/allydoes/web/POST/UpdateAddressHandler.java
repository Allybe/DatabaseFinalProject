package tech.allydoes.web.POST;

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
import java.util.UUID;

/**
 * POST /addresses/update with id, street_address, city, country and state (only for USA/CAN).
 * 200 on success, 400 on bad input, 404 if the id isn't one of the logged-in customer's addresses.
 */
public class UpdateAddressHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(UpdateAddressHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public UpdateAddressHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return send("Please log in.", HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }

        UUID id;
        try {
            id = UUID.fromString(parameters.get("id").getFirst().trim());
        } catch (IllegalArgumentException e) {
            return send("That address doesn't exist.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }
        String street = parameters.get("street_address").getFirst().trim();
        String city = parameters.get("city").getFirst().trim();
        String country = parameters.get("country").getFirst().trim().toUpperCase();
        String state = parameters.containsKey("state") ? parameters.get("state").getFirst().trim().toUpperCase() : null;

        String problem = AddAddressHandler.checkAddress(country, state);
        if (problem != null) {
            return send(problem, HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }

        try {
            if (!databaseManager.updateAddress(customer.id(), id, street, city, state, country)) {
                return send("That address doesn't exist.", HttpResponseStatus.NOT_FOUND, request, channelHandlerContext);
            }
            return send("Address updated.", HttpResponseStatus.OK, request, channelHandlerContext);
        } catch (SQLException e) {
            logger.error("UpdateAddressHandler failed", e);
            return send("Something went wrong. Please try again.", HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    private ChannelFuture send(String message, HttpResponseStatus status, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, status, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/addresses/update";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"id", "street_address", "city", "country"};
    }
}
