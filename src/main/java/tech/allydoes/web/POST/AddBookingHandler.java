package tech.allydoes.web.POST;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.auth.SessionManager;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.database.DatabaseManager.BookingException;
import tech.allydoes.database.DatabaseManager.BookingItem;
import tech.allydoes.database.DatabaseManager.Customer;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * POST /bookings/add with payment_id (one of the customer's cards) and
 * flights = JSON array [{"flight_id": "...", "class": "ECONOMY" | "FIRST"}].
 * The whole cart becomes ONE booking, saved in one transaction (see DatabaseManager.createBooking).
 * 200 + {"id"} on success, 400 on bad input, 409 if a flight is full or already departed (nothing saved).
 */
public class AddBookingHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(AddBookingHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public AddBookingHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return send("Please log in.", HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }

        UUID paymentId;
        List<BookingItem> items = new ArrayList<>();
        try {
            paymentId = UUID.fromString(parameters.get("payment_id").getFirst().trim());
            JsonArray flights = JsonParser.parseString(parameters.get("flights").getFirst()).getAsJsonArray();
            Set<UUID> seen = new HashSet<>();
            for (JsonElement element : flights) {
                JsonObject flight = element.getAsJsonObject();
                UUID flightId = UUID.fromString(flight.get("flight_id").getAsString());
                String seatClass = flight.get("class").getAsString().toUpperCase();
                if (!seatClass.equals("FIRST") && !seatClass.equals("ECONOMY")) {
                    return send("Class must be FIRST or ECONOMY.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
                }
                // booking_flights' primary key is (booking_id, flight_id): one seat per flight per booking
                if (!seen.add(flightId)) {
                    return send("The same flight is in your cart twice.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
                }
                items.add(new BookingItem(flightId, seatClass));
            }
        } catch (RuntimeException e) {   // bad UUID, bad JSON, missing field
            return send("Something is wrong with your cart. Try removing the flights and adding them again.",
                    HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }
        if (items.isEmpty()) {
            return send("Your cart is empty.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }

        try {
            UUID bookingId = databaseManager.createBooking(customer.id(), paymentId, items);
            JsonObject body = new JsonObject();
            body.addProperty("id", bookingId.toString());
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (BookingException e) {
            return send(e.getMessage() + " Nothing was booked.", HttpResponseStatus.CONFLICT, request, channelHandlerContext);
        } catch (SQLException e) {
            // 23503 = foreign key violation: the card isn't this customer's (payment_owned_by_customer)
            if ("23503".equals(e.getSQLState())) {
                return send("Pick one of your saved cards.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
            }
            logger.error("AddBookingHandler failed", e);
            return send("Something went wrong. Please try again.", HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    private ChannelFuture send(String message, HttpResponseStatus status, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, status, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/bookings/add";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"payment_id", "flights"};
    }
}
