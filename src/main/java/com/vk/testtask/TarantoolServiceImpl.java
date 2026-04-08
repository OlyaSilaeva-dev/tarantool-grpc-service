package com.vk.testtask;

import com.vk.testtask.grpc.TarantoolServiceGrpc;
import com.vk.testtask.grpc.TarantoolServiceOuterClass;
import io.grpc.stub.StreamObserver;
import com.google.protobuf.ByteString;

import java.util.List;
import java.util.Optional;

public class TarantoolServiceImpl extends TarantoolServiceGrpc.TarantoolServiceImplBase {

    private final TarantoolClientWrapper tarantoolClient;

    public TarantoolServiceImpl() {
        this.tarantoolClient = new TarantoolClientWrapper();
    }

    @Override
    public void get(TarantoolServiceOuterClass.GetRequest request,
                    StreamObserver<TarantoolServiceOuterClass.GetResponse> responseObserver) {

        String key = request.getKey();
        Optional<byte[]> valueOpt = tarantoolClient.get(key);

        TarantoolServiceOuterClass.GetResponse.Builder responseBuilder =
                TarantoolServiceOuterClass.GetResponse.newBuilder();

        if (valueOpt.isPresent()) {
            byte[] value = valueOpt.get();
            if (value != null) {
                responseBuilder.setValue(ByteString.copyFrom(value));
            }
            responseBuilder.setFound(true);
        } else {
            responseBuilder.setFound(false);
        }

        responseObserver.onNext(responseBuilder.build());
        responseObserver.onCompleted();
    }

    @Override
    public void put(TarantoolServiceOuterClass.PutRequest request,
                    StreamObserver<TarantoolServiceOuterClass.PutResponse> responseObserver) {

        String key = request.getKey();
        ByteString valueBytes = request.getValue();

        byte[] value = valueBytes != null && !valueBytes.isEmpty() ? valueBytes.toByteArray() : null;

        try {
            tarantoolClient.put(key, value);
            TarantoolServiceOuterClass.PutResponse response =
                    TarantoolServiceOuterClass.PutResponse.newBuilder()
                            .setSuccess("true")
                            .build();
            responseObserver.onNext(response);
        } catch (Exception e) {
            TarantoolServiceOuterClass.PutResponse response =
                    TarantoolServiceOuterClass.PutResponse.newBuilder()
                            .setSuccess("false")
                            .build();
            responseObserver.onNext(response);
        }

        responseObserver.onCompleted();
    }

    @Override
    public void delete(TarantoolServiceOuterClass.DeleteRequest request,
                       StreamObserver<TarantoolServiceOuterClass.DeleteResponse> responseObserver) {

        String key = request.getKey();
        boolean deleted = tarantoolClient.delete(key);

        TarantoolServiceOuterClass.DeleteResponse response =
                TarantoolServiceOuterClass.DeleteResponse.newBuilder()
                        .setSuccess(deleted)
                        .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void count(TarantoolServiceOuterClass.Empty request,
                      StreamObserver<TarantoolServiceOuterClass.CountResponse> responseObserver) {

        long count = tarantoolClient.count();

        TarantoolServiceOuterClass.CountResponse response =
                TarantoolServiceOuterClass.CountResponse.newBuilder()
                        .setCount(count)
                        .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void range(TarantoolServiceOuterClass.RangeRequest request,
                      StreamObserver<TarantoolServiceOuterClass.KeyValue> responseObserver) {
        try {
            String keySince = request.getKeySince();
            String keyTo = request.getKeyTo();

            List<KeyValue> all = tarantoolClient.getAll();

            for (KeyValue kv : all) {
                String key = kv.getKey();
                if (key.compareTo(keySince) >= 0 && key.compareTo(keyTo) <= 0) {
                    String valueStr = kv.getValue() != null ? new String(kv.getValue()) : "";

                    TarantoolServiceOuterClass.KeyValue response =
                            TarantoolServiceOuterClass.KeyValue.newBuilder()
                                    .setKey(key)
                                    .setValue(valueStr)
                                    .build();
                    responseObserver.onNext(response);
                }
            }

            responseObserver.onCompleted();

        } catch (Exception e) {
            System.err.println("RANGE error: " + e.getMessage());
            e.printStackTrace();
            responseObserver.onError(e);
        }
    }
}