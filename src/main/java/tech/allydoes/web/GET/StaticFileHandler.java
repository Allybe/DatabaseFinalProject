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

/**
 * Serves a single file from src/main/resources (e.g. a .js or .css file) at a fixed URL path.
 */
public class StaticFileHandler implements RequestHandler {
    private final String urlPath;
    private final String contentType;
    private final String content;

    public StaticFileHandler(String urlPath, String resourcePath, String contentType) {
        this.urlPath = urlPath;
        this.contentType = contentType;
        try (InputStream in = StaticFileHandler.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException(resourcePath + " not found on classpath");
            }
            content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public ChannelFuture processRequest(ChannelHandlerContext channelHandlerContext, FullHttpRequest request, Map<String, List<String>> parameters) {
        return HttpServerHandler.sendContent(content, contentType, request, channelHandlerContext);
    }

    @Override
    public String getRequestName() {
        return urlPath;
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
