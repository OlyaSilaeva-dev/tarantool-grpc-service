package com.vk.testtask;

import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.io.IOException;
import java.util.logging.Logger;

public class TarantoolGrpcServer {

    private static final Logger logger = Logger.getLogger(TarantoolGrpcServer.class.getName());
    private final int port;
    private final Server server;

    public TarantoolGrpcServer(int port) {
        this.port = port;
        this.server = ServerBuilder.forPort(port)
                .addService(new TarantoolServiceImpl())
                .build();
    }

    public void start() throws IOException {
        server.start();
        logger.info("gRPC server started on port " + port);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutting down gRPC server...");
            TarantoolGrpcServer.this.stop();
            logger.info("Server stopped");
        }));
    }

    public void stop() {
        if (server != null) {
            server.shutdown();
        }
    }

    public int getPort() {
        return server.getPort();
    }

    public void blockUntilShutdown() throws InterruptedException {
        if (server != null) {
            server.awaitTermination();
        }
    }
}