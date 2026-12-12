package tech.allydoes.web;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;
import io.netty.util.CharsetUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.web.GET.AddressesHandler;
import tech.allydoes.web.GET.BookingsHandler;
import tech.allydoes.web.GET.AirportsHandler;
import tech.allydoes.web.GET.PaymentMethodsHandler;
import tech.allydoes.web.POST.AddAddressHandler;
import tech.allydoes.web.POST.AddBookingHandler;
import tech.allydoes.web.POST.CancelBookingHandler;
import tech.allydoes.web.POST.DeleteAddressHandler;
import tech.allydoes.web.POST.DeletePaymentMethodHandler;
import tech.allydoes.web.POST.UpdatePaymentMethodHandler;
import tech.allydoes.web.POST.UpdateAddressHandler;
import tech.allydoes.web.POST.AddPaymentMethodHandler;
import tech.allydoes.web.GET.FlightSearchHandler;
import tech.allydoes.web.GET.IndexHandler;
import tech.allydoes.web.GET.SessionHandler;
import tech.allydoes.web.GET.StaticFileHandler;
import tech.allydoes.web.POST.LoginHandler;
import tech.allydoes.web.POST.LogoutHandler;
import tech.allydoes.web.POST.RegisterHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.netty.handler.codec.http.HttpHeaderNames.*;
import static io.netty.handler.codec.http.HttpHeaderValues.CLOSE;

public class HttpServerHandler extends SimpleChannelInboundHandler<FullHttpRequest> {
    private static final Logger LOGGER = LogManager.getLogger(HttpServerHandler.class);
    private final HashMap<String, RequestHandler> requestHandlers = new HashMap<>();

    public HttpServerHandler(DatabaseManager databaseManager) {
        RequestHandler[] handlers = {
                new IndexHandler(),
                new StaticFileHandler("/js/index.js", "/web/js/index.js", "application/javascript; charset=utf-8"),
                new RegisterHandler(databaseManager),
                new LoginHandler(databaseManager),
                new LogoutHandler(),
                new SessionHandler(),
                new AirportsHandler(databaseManager),
                new FlightSearchHandler(databaseManager),
                new AddressesHandler(databaseManager),
                new AddAddressHandler(databaseManager),
                new UpdateAddressHandler(databaseManager),
                new DeleteAddressHandler(databaseManager),
                new PaymentMethodsHandler(databaseManager),
                new AddPaymentMethodHandler(databaseManager),
                new UpdatePaymentMethodHandler(databaseManager),
                new DeletePaymentMethodHandler(databaseManager),
                new BookingsHandler(databaseManager),
                new AddBookingHandler(databaseManager),
                new CancelBookingHandler(databaseManager),
                new StaticFileHandler("/js/search.js", "/web/js/search.js", "application/javascript; charset=utf-8"),
                new StaticFileHandler("/js/cart.js", "/web/js/cart.js", "application/javascript; charset=utf-8"),
                new StaticFileHandler("/flights", "/web/flights.html", "text/html; charset=utf-8"),
                new StaticFileHandler("/js/flights.js", "/web/js/flights.js", "application/javascript; charset=utf-8"),
                new StaticFileHandler("/js/account.js", "/web/js/account.js", "application/javascript; charset=utf-8"),
                new StaticFileHandler("/status", "/web/status.html", "text/html; charset=utf-8"),
                new StaticFileHandler("/js/status.js", "/web/js/status.js", "application/javascript; charset=utf-8"),
        };
        for (RequestHandler handler : handlers) {
            requestHandlers.put(handler.getRequestName().toLowerCase(), handler);
        }
    }

    public static ChannelFuture sendContent(String content, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return sendContent(content, "application/json; charset=utf-8", request, channelHandlerContext);
    }

    public static ChannelFuture sendContent(String content, String contentType, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return sendContent(content, contentType, HttpResponseStatus.OK, request, channelHandlerContext);
    }

    public static ChannelFuture sendContent(String content, String contentType, HttpResponseStatus status, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        return sendContent(content, contentType, status, EmptyHttpHeaders.INSTANCE, request, channelHandlerContext);
    }

    /** Same as above, plus extra response headers (e.g. Set-Cookie). */
    public static ChannelFuture sendContent(String content, String contentType, HttpResponseStatus status, HttpHeaders extraHeaders, FullHttpRequest request, ChannelHandlerContext channelHandlerContext) {
        ByteBuf byteBuf = Unpooled.copiedBuffer(content, CharsetUtil.UTF_8);
        DefaultFullHttpResponse httpResponse = new DefaultFullHttpResponse(request.protocolVersion(), status, byteBuf);
        httpResponse.headers().add(extraHeaders);
        httpResponse.headers().set(CONTENT_TYPE, contentType);
        httpResponse.headers().set(CONTENT_LENGTH, byteBuf.readableBytes());
        return channelHandlerContext.writeAndFlush(httpResponse);
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext channelHandlerContext) {
        channelHandlerContext.flush();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext channelHandlerContext, FullHttpRequest request) {
        ChannelFuture future = processRequest(channelHandlerContext, request);

        request.headers().set(CONNECTION, CLOSE);
        future.addListener(ChannelFutureListener.CLOSE);
    }

    private ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request) {
        String path = request.uri().split("\\?", 15)[0].toLowerCase();
        RequestHandler requestHandler = requestHandlers.get(path);
        QueryStringDecoder queryStringDecoder = new QueryStringDecoder(request.uri());
        Map<String, List<String>> params = new HashMap<>(queryStringDecoder.parameters());

        // Form posts (e.g. jQuery's $.post) send their fields in the body, not the URL.
        String contentType = request.headers().get(CONTENT_TYPE, "");
        if (contentType.startsWith("application/x-www-form-urlencoded") && request.content().isReadable()) {
            String body = request.content().toString(CharsetUtil.UTF_8);
            params.putAll(new QueryStringDecoder(body, false).parameters());
        }

        if (requestHandler != null && requestHandler.getRequestType().equalsIgnoreCase(request.method().name())) {
            if (!hasRequiredParameters(params, requestHandler.getRequiredParameters())) {
                LOGGER.info("Rejected {}: missing or empty field (got {})", path, params.keySet());
                return sendContent("Please fill in every field.", "text/plain; charset=utf-8",
                        HttpResponseStatus.BAD_REQUEST, request, channelHandlerContext);
            }

            return requestHandler.processRequest(channelHandlerContext, request, params);
        } else {
            return channelHandlerContext.writeAndFlush(new DefaultFullHttpResponse(request.protocolVersion(), HttpResponseStatus.NOT_FOUND));
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext channelHandlerContext, Throwable cause) {
        LOGGER.info("Unhandled exception in pipeline", cause);
        System.out.println(cause);

        channelHandlerContext.writeAndFlush(new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, HttpResponseStatus.INTERNAL_SERVER_ERROR));
        channelHandlerContext.close();
    }

    private boolean hasRequiredParameters(Map<String, List<String>> parameters, String[] requiredParameters) {
        for (String requiredParameter : requiredParameters) {
            if (!parameters.containsKey(requiredParameter)) {
                return false;
            }
        }

        for (List<String> parameterArray: parameters.values()) {
            String parameter = parameterArray.getFirst();
            if (parameter.isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
