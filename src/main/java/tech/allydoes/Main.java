package tech.allydoes;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpRequestDecoder;
import io.netty.handler.codec.http.HttpResponseEncoder;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tech.allydoes.database.DatabaseManager;
import tech.allydoes.web.HttpServerHandler;

import java.sql.SQLException;

public class Main {
    static Logger logger = LogManager.getLogger(Main.class);
    public final int port;
    private final DatabaseManager databaseManager;

    public Main(int port, DatabaseManager databaseManager) {
        this.port = port;
        this.databaseManager = databaseManager;
    }

    public static void main(String[] args) throws InterruptedException, SQLException {
        // Create the database and its tables on first run, before accepting any requests.
        DatabaseManager databaseManager = new DatabaseManager();
        databaseManager.initializeDatabase();

        int port = Constants.PRODUCTION ? Constants.PROD_PORT : Constants.TEST_PORT;
        new Main(port, databaseManager).start();
    }

    public void start() {
        EventLoopGroup bossGroup = new NioEventLoopGroup(1);
        EventLoopGroup workerGroup = new NioEventLoopGroup();
        try {
            ServerBootstrap serverBootstrap = new ServerBootstrap();
            serverBootstrap.option(ChannelOption.SO_BACKLOG, 1024);
            serverBootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .handler(new LoggingHandler(LogLevel.DEBUG))
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel socketChannel) {
                            ChannelPipeline channelPipeline = socketChannel.pipeline();
                            channelPipeline.addLast(new HttpResponseEncoder());
                            channelPipeline.addLast(new HttpRequestDecoder());
                            channelPipeline.addLast(new HttpObjectAggregator(1048576));
                            channelPipeline.addLast(new HttpServerHandler(databaseManager));
                        }
                    });
            Channel ch = serverBootstrap.bind(this.port).sync().channel();
            ch.closeFuture().sync();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        } finally {
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
        }
    }
}
