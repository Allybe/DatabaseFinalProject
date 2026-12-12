package tech.allydoes.web.POST;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import tech.allydoes.auth.SessionManager;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.util.List;
import java.util.Map;

/** POST /logout: ends the session and clears the cookie. Always 200. */
public class LogoutHandler implements RequestHandler {
    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        DefaultHttpHeaders headers = new DefaultHttpHeaders();
        headers.set(HttpHeaderNames.SET_COOKIE, SessionManager.endSession(request));
        return HttpServerHandler.sendContent("{}", "application/json; charset=utf-8", HttpResponseStatus.OK, headers, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/logout";
    }

    @Override
    public String getRequestType() {
        return "POST";
    }

    @Override
    public String[] getRequiredParameters() {
        return new String[0];
    }
}
