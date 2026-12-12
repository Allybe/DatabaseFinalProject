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
import tech.allydoes.database.DatabaseManager.BookedFlight;
import tech.allydoes.database.DatabaseManager.Booking;
import tech.allydoes.database.DatabaseManager.Customer;
import tech.allydoes.database.DatabaseManager.FlightResult;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * GET /bookings: the logged-in customer's booked flights, one entry per FLIGHT in departure order.
 * Several bookings on the same flight show up as several seats on that one entry:
 * [{flight: {id, airline_name, airline_code, flight_number, from, to, departure_time, arrival_time, ...},
 *   seats: [{booking_id, seat_class, flights_in_booking}]}]
 * flights_in_booking is how many flights cancelling that booking would cancel.
 */
public class BookingsHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(BookingsHandler.class);
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public BookingsHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    private record FlightSeats(BookedFlight flight, JsonArray seats) {
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return HttpServerHandler.sendContent("Please log in.", TEXT, HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }
        try {
            // Group every booked seat by flight
            Map<UUID, FlightSeats> byFlight = new LinkedHashMap<>();
            for (Booking booking : databaseManager.getBookings(customer.id())) {
                for (BookedFlight booked : booking.flights()) {
                    JsonObject seat = new JsonObject();
                    seat.addProperty("booking_id", booking.id().toString());
                    seat.addProperty("seat_class", booked.seatClass());
                    seat.addProperty("flights_in_booking", booking.flights().size());
                    byFlight.computeIfAbsent(booked.flight().id(), id -> new FlightSeats(booked, new JsonArray()))
                            .seats().add(seat);
                }
            }

            List<FlightSeats> flights = new ArrayList<>(byFlight.values());
            flights.sort(Comparator.comparing(f -> f.flight().flight().departureTime()));

            JsonArray body = new JsonArray();
            for (FlightSeats entry : flights) {
                FlightResult flight = entry.flight().flight();
                JsonObject json = new JsonObject();
                json.addProperty("id", flight.id().toString());
                json.addProperty("flight_number", flight.flightNumber());
                json.addProperty("flight_date", flight.flightDate().toString());
                json.addProperty("departure_time", flight.departureTime().toString());
                json.addProperty("arrival_time", flight.arrivalTime().toString());
                json.addProperty("first_class_price", flight.firstClassPrice());
                json.addProperty("economy_class_price", flight.economyClassPrice());
                json.addProperty("airline_code", flight.airlineCode());
                json.addProperty("airline_name", flight.airline() != null ? flight.airline().displayName() : flight.airlineCode());
                json.addProperty("from", entry.flight().from());
                json.addProperty("to", entry.flight().to());

                JsonObject item = new JsonObject();
                item.add("flight", json);
                item.add("seats", entry.seats());
                body.add(item);
            }
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (SQLException e) {
            logger.error("BookingsHandler failed", e);
            return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                    HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    @Override
    public String getRequestName() {
        return "/bookings";
    }

    @Override
    public String getRequestType() {
        return "GET";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[0];
    }
}
