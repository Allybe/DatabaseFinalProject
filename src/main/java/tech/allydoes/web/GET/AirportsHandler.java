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
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** GET /airports: every airport as [{iata_code, display_name, country, state}], for the From/To dropdowns. */
public class AirportsHandler implements RequestHandler {
    private static final Logger logger = LogManager.getLogger(AirportsHandler.class);
    private final DatabaseManager databaseManager;

    public AirportsHandler(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        try {
            JsonArray body = new JsonArray();
            for (DatabaseManager.Airport airport : databaseManager.getAllAirports()) {
                JsonObject json = new JsonObject();
                json.addProperty("iata_code", airport.iataCode());
                json.addProperty("display_name", airport.displayName());
                json.addProperty("country", airport.country());
                json.addProperty("state", airport.state());
                body.add(json);
            }
            return HttpServerHandler.sendContent(body.toString(), request, channelHandlerContext);
        } catch (SQLException e) {
            logger.error("Loading airports failed", e);
            return HttpServerHandler.sendContent("Something went wrong. Please try again.", "text/plain; charset=utf-8",
                    HttpResponseStatus.INTERNAL_SERVER_ERROR, request, channelHandlerContext);
        }
    }

    @Override
    public String getRequestName() {
        return "/airports";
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
