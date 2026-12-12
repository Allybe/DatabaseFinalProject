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
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * GET /payment-methods: the logged-in customer's cards as [{id, last_four}]. Full numbers are never sent.
 * 401 if not logged in: the customer always comes from the session cookie, never from the request.
 */
public class PaymentMethodsHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(PaymentMethodsHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public PaymentMethodsHandler(DatabaseManager databaseManager) {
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
            for (DatabaseManager.PaymentMethod card : databaseManager.getPaymentMethods(customer.id())) {
                JsonObject json = new JsonObject();
                json.addProperty("id", card.id().toString());
                json.addProperty("last_four", card.lastFour());
                json.addProperty("expiration", YearMonth.from(card.expirationDate()).toString());   // YYYY-MM
                json.addProperty("billing_address", card.billingAddress().toString());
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
        logger.error("PaymentMethodsHandler failed", e);
        return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/payment-methods";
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
