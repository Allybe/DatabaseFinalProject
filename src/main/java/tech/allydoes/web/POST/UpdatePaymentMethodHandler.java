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
import tech.allydoes.web.POST.AddPaymentMethodHandler.CardInput;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * POST /payment-methods/update with id plus the same fields as /payment-methods/add (card_number, cvv,
 * expiration, billing_address). The whole card is replaced, so the number and CVV must be sent again.
 * 200 on success, 400 on bad input, 404 if the id isn't one of the logged-in customer's cards.
 */
public class UpdatePaymentMethodHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(UpdatePaymentMethodHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public UpdatePaymentMethodHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return send("Please log in.", HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }

        UUID id;
        CardInput card;
        try {
            id = UUID.fromString(parameters.get("id").getFirst().trim());
        } catch (IllegalArgumentException e) {
            return send("That card doesn't exist.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }
        try {
            card = CardInput.from(parameters);
        } catch (IllegalArgumentException e) {
            return send(e.getMessage(), HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }

        try {
            if (!databaseManager.updatePaymentMethod(customer.id(), id, card.cardNumber(), card.cvv(),
                    card.expirationDate(), card.billingAddress())) {
                return send("That card doesn't exist.", HttpResponseStatus.NOT_FOUND, request, channelHandlerContext);
            }
            return send("Card updated.", HttpResponseStatus.OK, request, channelHandlerContext);
        } catch (SQLException e) {
            // 23503 = foreign key violation: the billing address isn't one of this customer's addresses
            if ("23503".equals(e.getSQLState())) {
                return send("Pick one of your saved addresses as the billing address.", HttpResponseStatus.BAD_REQUEST,
                        request, channelHandlerContext);
            }
            logger.error("UpdatePaymentMethodHandler failed", e);
            return send("Something went wrong. Please try again.", HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    private ChannelFuture send(String message, HttpResponseStatus status, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, status, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/payment-methods/update";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"id", "card_number", "cvv", "expiration", "billing_address"};
    }
}
