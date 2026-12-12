package tech.allydoes.web.GET;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.database.DatabaseManager.FlightResult;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * GET /flights/search?from=ORD&to=LHR                          (any date, up to 10 flights)
 * GET /flights/search?from=ORD&to=LHR&start=2026-12-12&end=2026-12-19   (departing on those dates, end included)
 * Add &sort=price to get the cheapest economy fares first (dates required).
 * 200 + [{id, flight_number, flight_date, departure_time, arrival_time, first_class_price, economy_class_price,
 *         first_class_capacity, economy_class_capacity, airline_code, airline_name}] (empty array if nothing matches).
 * Times are ISO-8601 with offset (e.g. 2026-12-15T18:05Z) so the browser can show them in local time.
 * 400 if from/to aren't 3-letter airport codes, are the same airport, or the dates are invalid.
 */
public class FlightSearchHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(FlightSearchHandler.class);
    private static final Pattern IATA_CODE = Pattern.compile("^[A-Z]{3}$");
    private static final String TEXT = "text/plain; charset=utf-8";

    private final DatabaseManager databaseManager;

    public FlightSearchHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        String from = parameters.get("from").getFirst().trim().toUpperCase();
        String to = parameters.get("to").getFirst().trim().toUpperCase();

        if (!IATA_CODE.matcher(from).matches() || !IATA_CODE.matcher(to).matches()) {
            return HttpServerHandler.sendContent("Pick a departure and arrival airport.", TEXT,
                    HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }
        if (from.equals(to)) {
            return HttpServerHandler.sendContent("Departure and arrival airports must be different.", TEXT,
                    HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }

        // Optional date range: both or neither
        // Optional sort=price: cheapest economy fare first. Anything else (or none): by departure time.
        boolean sortByPrice = parameters.containsKey("sort") && parameters.get("sort").getFirst().trim().equalsIgnoreCase("price");
        LocalDate start = null;
        LocalDate end = null;
        boolean hasStart = parameters.containsKey("start");
        boolean hasEnd = parameters.containsKey("end");
        if (hasStart != hasEnd) {
            return HttpServerHandler.sendContent("Pick both dates.", TEXT,
                    HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
        }
        if (hasStart) {
            try {
                start = LocalDate.parse(parameters.get("start").getFirst().trim());
                end = LocalDate.parse(parameters.get("end").getFirst().trim());
            } catch (DateTimeParseException e) {
                return HttpServerHandler.sendContent("Dates must look like 2026-12-31.", TEXT,
                        HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
            }
            if (end.isBefore(start)) {
                return HttpServerHandler.sendContent("The latest date can't be before the earliest date.", TEXT,
                        HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
            }
        }

        try {
            // The query's end date is exclusive (flight_date < ?), so add a day to include the last date
            List<FlightResult> flights = start == null
                    ? databaseManager.searchFlights(from, to)
                    : databaseManager.searchFlights(from, to, start, end.plusDays(1), sortByPrice);

            JsonArray body = new JsonArray();
            for (FlightResult flight : flights) {
                JsonObject json = new JsonObject();
                json.addProperty("id", flight.id().toString());
                json.addProperty("flight_number", flight.flightNumber());
                json.addProperty("flight_date", flight.flightDate().toString());
                json.addProperty("departure_time", flight.departureTime().toString());
                json.addProperty("arrival_time", flight.arrivalTime().toString());
                json.addProperty("first_class_price", flight.firstClassPrice());
                json.addProperty("economy_class_price", flight.economyClassPrice());
                json.addProperty("first_class_capacity", flight.firstClassCapacity());
                json.addProperty("economy_class_capacity", flight.economyClassCapacity());
                json.addProperty("first_class_seats_left", flight.firstClassSeatsLeft());
                json.addProperty("economy_class_seats_left", flight.economyClassSeatsLeft());
                json.addProperty("airline_code", flight.airlineCode());
                json.addProperty("airline_name", flight.airline() != null ? flight.airline().displayName() : flight.airlineCode());
                body.add(json);
            }
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (SQLException e) {
            logger.error("Flight search failed", e);
            return HttpServerHandler.sendContent("Something went wrong. Please try again.", TEXT,
                    HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    @Override
    public String getRequestName() {
        return "/flights/search";
    }

    @Override
    public String getRequestType() {
        return "GET";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[] {"from", "to"};
    }
}
