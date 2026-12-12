package tech.allydoes.web.POST;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.auth.SessionManager;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.database.DatabaseManager.Booking;
import tech.allydoes.database.DatabaseManager.Customer;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * POST /bookings/cancel with id. Cancels the whole booking (every flight in it) and frees the seats.
 * 200 on success, 404 if it isn't one of the logged-in customer's bookings,
 * 409 if any flight in it has already departed.
 */
public class CancelBookingHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(CancelBookingHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public CancelBookingHandler(DatabaseManager databaseManager) {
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
            return send("That booking doesn't exist.", HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }

        try {
            Optional<Booking> booking = databaseManager.getBookings(customer.id()).stream()
                    .filter(b -> b.id().equals(id)).findFirst();
            if (booking.isEmpty()) {
                return send("That booking doesn't exist.", HttpResponseStatus.NOT_FOUND, request, channelHandlerContext);
            }
            boolean departed = booking.get().flights().stream()
                    .anyMatch(f -> !f.flight().departureTime().isAfter(OffsetDateTime.now()));
            if (departed) {
                return send("A flight in this booking has already departed, so it can't be cancelled.",
                        HttpResponseStatus.CONFLICT, request, channelHandlerContext);
            }
            if (!databaseManager.cancelBooking(customer.id(), id)) {
                return send("That booking doesn't exist.", HttpResponseStatus.NOT_FOUND, request, channelHandlerContext);
            }
            return send("Booking cancelled.", HttpResponseStatus.OK, request, channelHandlerContext);
        } catch (SQLException e) {
            logger.error("CancelBookingHandler failed", e);
            return send("Something went wrong. Please try again.", HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    private ChannelFuture send(String message, HttpResponseStatus status, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return HttpServerHandler.sendContent(message, TEXT, status, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/bookings/cancel";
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
