package com.vk.testtask;

import com.vk.testtask.grpc.TarantoolServiceGrpc;
import com.vk.testtask.grpc.TarantoolServiceOuterClass;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.io.IOException;
import java.util.Iterator;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws IOException, InterruptedException {
        // Запускаем сервер в отдельном потоке
        TarantoolGrpcServer server = new TarantoolGrpcServer(8080);
        server.start();

        System.out.println("Server started on port 8080");

        // Даем серверу время запуститься
        Thread.sleep(2000);

        // Создаем канал и stub
        ManagedChannel channel = ManagedChannelBuilder.forAddress("localhost", 8080)
                .usePlaintext()
                .build();

        var stub = TarantoolServiceGrpc.newBlockingStub(channel);

        Scanner scanner = new Scanner(System.in);

        System.out.println("=== Tarantool gRPC Client ===");
        System.out.println("Commands:");
        System.out.println("  put <key> <value>     - Store value");
        System.out.println("  get <key>             - Get value");
        System.out.println("  del <key>             - Delete key");
        System.out.println("  range <from> <to>     - Get range of keys");
        System.out.println("  count                 - Get total count");
        System.out.println("  exit                  - Exit");
        System.out.println();

        while (true) {
            System.out.print("> ");
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) continue;

            String[] parts = line.split("\\s+");
            String command = parts[0].toLowerCase();

            try {
                switch (command) {
                    case "put":
                        if (parts.length < 3) {
                            System.out.println("Usage: put <key> <value>");
                            break;
                        }
                        var putResponse = stub.put(
                                TarantoolServiceOuterClass.PutRequest.newBuilder()
                                        .setKey(parts[1])
                                        .setValue(com.google.protobuf.ByteString.copyFromUtf8(parts[2]))
                                        .build()
                        );
                        System.out.println("Result: " + putResponse.getSuccess());
                        break;

                    case "get":
                        if (parts.length < 2) {
                            System.out.println("Usage: get <key>");
                            break;
                        }
                        var getResponse = stub.get(
                                TarantoolServiceOuterClass.GetRequest.newBuilder()
                                        .setKey(parts[1])
                                        .build()
                        );
                        if (getResponse.getFound()) {
                            System.out.println("Value: " + getResponse.getValue().toStringUtf8());
                        } else {
                            System.out.println("Key not found");
                        }
                        break;

                    case "del":
                    case "delete":
                        if (parts.length < 2) {
                            System.out.println("Usage: del <key>");
                            break;
                        }
                        var delResponse = stub.delete(
                                TarantoolServiceOuterClass.DeleteRequest.newBuilder()
                                        .setKey(parts[1])
                                        .build()
                        );
                        System.out.println("Deleted: " + delResponse.getSuccess());
                        break;

                    case "range":
                        if (parts.length < 3) {
                            System.out.println("Usage: range <from> <to>");
                            break;
                        }
                        Iterator<TarantoolServiceOuterClass.KeyValue> iterator = stub.range(
                                TarantoolServiceOuterClass.RangeRequest.newBuilder()
                                        .setKeySince(parts[1])
                                        .setKeyTo(parts[2])
                                        .build()
                        );
                        while (iterator.hasNext()) {
                            TarantoolServiceOuterClass.KeyValue kv = iterator.next();
                            System.out.println("  " + kv.getKey() + " = " + kv.getValue());
                        }
                        break;

                    case "count":
                        var countResponse = stub.count(TarantoolServiceOuterClass.Empty.newBuilder().build());
                        System.out.println("Total keys: " + countResponse.getCount());
                        break;

                    case "exit":
                    case "quit":
                        channel.shutdown();
                        scanner.close();
                        return;

                    default:
                        System.out.println("Unknown command: " + command);
                        break;
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
            System.out.println();
        }
    }
}