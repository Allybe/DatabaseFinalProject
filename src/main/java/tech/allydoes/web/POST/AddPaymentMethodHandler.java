package tech.allydoes.web.POST;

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

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * POST /payment-methods/add with card_number (13-16 digits), cvv (3 digits), expiration (YYYY-MM)
 * and billing_address (id of one of the customer's addresses). 200 + {"id", "last_four"} on success, 400 on bad input.
 * Stored expiration_date is the last day of that month.
 * 401 if not logged in: the customer always comes from the session cookie, never from the request.
 */
public class AddPaymentMethodHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(AddPaymentMethodHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public AddPaymentMethodHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return HttpServerHandler.sendContent("Please log in.", TEXT, HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }
        CardInput card;
        try {
            card = CardInput.from(parameters);
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage(), request, channelHandlerContext);
        }

        try {
            UUID id = databaseManager.addPaymentMethod(customer.id(), card.cardNumber(), card.cvv(),
                    card.expirationDate(), card.billingAddress());
            JsonObject body = new JsonObject();
            body.addProperty("id", id.toString());
            body.addProperty("last_four", card.lastFour());
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (SQLException e) {
            // 23503 = foreign key violation: the billing address isn't one of this customer's addresses
            if ("23503".equals(e.getSQLState())) {
                return badRequest("Pick one of your saved addresses as the billing address.", request, channelHandlerContext);
            }
            return serverError(e, request, channelHandlerContext);
        }
    }

    /**
     * The checked card fields from a request, shared with POST /payment-methods/update.
     * from() throws IllegalArgumentException with a message for the user if anything is wrong.
     */
    public record CardInput(String cardNumber, String cvv, LocalDate expirationDate, UUID billingAddress) {
        public static CardInput from(Map<String, List<String>> parameters) {
            String cardNumber = parameters.get("card_number").getFirst().replaceAll("[\\s-]", "");
            String cvv = parameters.get("cvv").getFirst().trim();
            if (!cardNumber.matches("^\\d{13,16}$")) {
                throw new IllegalArgumentException("Card number must be 13 to 16 digits.");
            }
            if (!cvv.matches("^\\d{3}$")) {
                throw new IllegalArgumentException("CVV must be 3 digits.");
            }

            LocalDate expirationDate;
            UUID billingAddress;
            try {
                expirationDate = parseExpiration(parameters.get("expiration").getFirst().trim()).atEndOfMonth();
                billingAddress = UUID.fromString(parameters.get("billing_address").getFirst().trim());
            } catch (java.time.DateTimeException | IllegalArgumentException e) {
                throw new IllegalArgumentException("Check the expiration date and billing address.");
            }
            if (expirationDate.isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("That card has expired.");
            }
            return new CardInput(cardNumber, cvv, expirationDate, billingAddress);
        }

        public String lastFour() {
            return cardNumber.substring(cardNumber.length() - 4);
        }
    }

    /** Accepts 2028-05, 05/28 or 05/2028. */
    private static YearMonth parseExpiration(String value) {
        java.util.regex.Matcher slash = java.util.regex.Pattern.compile("^(\\d{1,2})\\s*/\\s*(\\d{2}|\\d{4})$").matcher(value);
        if (slash.matches()) {
            int year = Integer.parseInt(slash.group(2));
            return YearMonth.of(year < 100 ? 2000 + year : year, Integer.parseInt(slash.group(1)));
        }
        return YearMonth.parse(value);
    }

    private ChannelFuture badRequest(String message, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        logger.info("Rejected {}: {}", request.uri(), message);
        return HttpServerHandler.sendContent(message, TEXT, HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
    }

    private ChannelFuture serverError(SQLException e, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        logger.error("AddPaymentMethodHandler failed", e);
        return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/payment-methods/add";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"card_number", "cvv", "expiration", "billing_address"};
    }
}
