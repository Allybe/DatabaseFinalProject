package tech.allydoes.web.GET;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import tech.allydoes.web.HttpServerHandler;
import tech.allydoes.web.RequestHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class IndexHandler implements RequestHandler {
    private final String page;

    public IndexHandler() {
        try (InputStream in = IndexHandler.class.getResourceAsStream("/web/index.html")) {
            if (in == null) {
                throw new IllegalStateException("web/index.html not found on classpath");
            }
            page = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        return HttpServerHandler.sendContent(page, "text/html; charset=utf-8", request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return "/";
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
