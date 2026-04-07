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
                            .setSuccess(String.valueOf(true))
                            .build();
            responseObserver.onNext(response);
        } catch (Exception e) {
            TarantoolServiceOuterClass.PutResponse response =
                    TarantoolServiceOuterClass.PutResponse.newBuilder()
                            .setSuccess(String.valueOf(false))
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

        String keySince = request.getKeySince();
        String keyTo = request.getKeyTo();

        List<KeyValue> range = tarantoolClient.range(keySince, keyTo);

        for (KeyValue kv : range) {
            TarantoolServiceOuterClass.KeyValue.Builder kvBuilder =
                    TarantoolServiceOuterClass.KeyValue.newBuilder()
                            .setKey(kv.getKey());

            if (kv.getValue() != null) {
                kvBuilder.setValue(String.valueOf(ByteString.copyFrom(kv.getValue())));
            }

            responseObserver.onNext(kvBuilder.build());
        }

        responseObserver.onCompleted();
    }
}