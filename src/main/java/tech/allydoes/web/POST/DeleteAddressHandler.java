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
 * POST /addresses/delete with id. 200 on success, 404 if it isn't one of the logged-in customer's addresses,
 * 409 if a saved card still uses it as its billing address.
 */
public class DeleteAddressHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(DeleteAddressHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    private final DatabaseManager databaseManager;

    public DeleteAddressHandler(DatabaseManager databaseManager) {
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

        try {
            if (!databaseManager.deleteAddress(customer.id(), id)) {
                return send("That address doesn't exist.", HttpResponseStatus.NOT_FOUND, request, channelHandlerContext);
            }
            return send("Address removed.", HttpResponseStatus.OK, request, channelHandlerContext);
        } catch (SQLException e) {
            if (FOREIGN_KEY_VIOLATION.equals(e.getSQLState())) {
                return send("A saved card uses this as its billing address. Remove that card or change its billing address first.",
                        HttpResponseStatus.CONFLICT, request, channelHandlerContext);
            }
            logger.error("DeleteAddressHandler failed", e);
            return send("Something went wrong. Please try again.", HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    private ChannelFuture send(String message, HttpResponseStatus status, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, status, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/addresses/delete";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"id"};
    }
}
