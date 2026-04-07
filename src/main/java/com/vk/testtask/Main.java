package com.vk.testtask;

import java.io.IOException;

public class Main {

    public static void main(String[] args) throws IOException, InterruptedException {
        TarantoolGrpcServer server = new TarantoolGrpcServer(8080);
        server.start();
        server.blockUntilShutdown();
    }
}