package tech.allydoes.web.GET;

import com.google.gson.JsonObject;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import tech.allydoes.auth.SessionManager;
import tech.allydoes.database.DatabaseManager.Customer;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.util.List;
import java.util.Map;

/**
 * GET /session: who is logged in?
 * 200 + {"id", "first_name", "last_name"} with a valid session cookie, otherwise 401.
 */
public class SessionHandler implements RequestHandler {
    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        Customer customer = SessionManager.getCustomer(request);
        if (customer == null) {
            return HttpServerHandler.sendContent("Not logged in.", "text/plain; charset=utf-8",
                    HttpResponseStatus.UNAUTHORIZED, request, channelHandlerContext);
        }
        return HttpServerHandler.sendContent(toJson(customer), request, channelHandlerContext);
    }

    /** Customer as JSON. Gson escapes the values, so names with quotes etc. can't break it. */
    public static String toJson(Customer customer) {
        JsonObject body = new JsonObject();
        body.addProperty("id", customer.id().toString());
        body.addProperty("first_name", customer.firstName());
        body.addProperty("last_name", customer.lastName());
        return body.toString();
    }

    @Override
    public String getRequestName() {
        return "/session";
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
