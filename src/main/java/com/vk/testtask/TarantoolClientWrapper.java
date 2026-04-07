package com.vk.testtask;

import io.tarantool.client.box.TarantoolBoxClient;
import io.tarantool.client.factory.TarantoolFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TarantoolClientWrapper {

    private final TarantoolBoxClient client;

    public TarantoolClientWrapper() {
        try {
            client = TarantoolFactory.box().build();
            client.eval("return _TARANTOOL").join();
            client.eval("return box.schema.create_space('KV'):create_index('pk')").join();

            client.eval("box.space.KV:format({" +
                    "{name = 'key', type = 'string'}," +
                    "{name = 'value', type = 'varbinary', is_nullable = true}" +
                    "})").join();
        } catch (Exception e) {
            throw new RuntimeException("Failed to connect to Tarantool: " + e.getMessage());
        }
    }

    public void put(String key, byte[] value) {
        String lua;
        if (value == null) {
            lua = String.format("box.space.KV:insert({'%s', nil})", key);
        } else {
            String escapedValue = escapeLuaString(new String(value));
            lua = String.format("box.space.KV:insert({'%s', '%s'})", key, escapedValue);
        }
        client.eval(lua).join();
    }

    public void put(String key, String value) {
        byte[] bytes = value != null ? value.getBytes() : null;
        put(key, bytes);
    }

    public void put(KeyValue kv) {
        put(kv.getKey(), kv.getValue());
    }

    @SuppressWarnings("unchecked")
    public Optional<byte[]> get(String key) {
        String lua = String.format(
                "local t = box.space.KV:select('%s')[1] return t and t[2] or nil",
                escapeLuaString(key)
        );
        List<?> result = (List<?>) client.eval(lua).join();

        if (result != null && !result.isEmpty() && result.get(0) != null) {
            return Optional.of((byte[]) result.get(0));
        }
        return Optional.empty();
    }

    public Optional<KeyValue> getKeyValue(String key) {
        return get(key).map(value -> new KeyValue(key, value));
    }

    public Optional<String> getString(String key) {
        return get(key).map(bytes -> new String(bytes));
    }

    public boolean delete(String key) {
        String lua = String.format(
                "return box.space.KV:delete('%s') ~= nil",
                escapeLuaString(key)
        );
        List<?> result = (List<?>) client.eval(lua).join();
        return result != null && !result.isEmpty() && Boolean.TRUE.equals(result.get(0));
    }

    @SuppressWarnings("unchecked")
    public List<KeyValue> range(String keySince, String keyTo) {
        String lua =
                "local result = {} " +
                        "local start = '" + escapeLuaString(keySince) + "' " +
                        "local finish = '" + escapeLuaString(keyTo) + "' " +
                        "for _, tuple in box.space.KV:pairs(start, {iterator = 'GE'}) do " +
                        "    if tuple[1] > finish then break end " +
                        "    table.insert(result, {tuple[1], tuple[2]}) " +
                        "end " +
                        "return result";

        List<List<Object>> result = (List<List<Object>>) client.eval(lua).join();
        List<KeyValue> keyValues = new ArrayList<>();

        if (result != null) {
            for (List<Object> tuple : result) {
                if (tuple.size() >= 2) {
                    String key = tuple.get(0).toString();
                    byte[] value = tuple.get(1) instanceof byte[] ? (byte[]) tuple.get(1) : null;
                    keyValues.add(new KeyValue(key, value));
                }
            }
        }
        return keyValues;
    }

    public long count() {
        List<?> result = (List<?>) client.eval("return box.space.KV:len()").join();
        if (result != null && !result.isEmpty() && result.get(0) instanceof Number) {
            return ((Number) result.get(0)).longValue();
        }
        return 0;
    }

    public boolean exists(String key) {
        return get(key).isPresent();
    }

    @SuppressWarnings("unchecked")
    public List<KeyValue> getAll() {
        List<List<Object>> result = (List<List<Object>>) client.eval("return box.space.KV:select()").join();
        List<KeyValue> keyValues = new ArrayList<>();

        if (result != null) {
            for (List<Object> tuple : result) {
                if (tuple.size() >= 2) {
                    String key = tuple.get(0).toString();
                    byte[] value = tuple.get(1) instanceof byte[] ? (byte[]) tuple.get(1) : null;
                    keyValues.add(new KeyValue(key, value));
                }
            }
        }
        return keyValues;
    }

    public void clear() {
        client.eval("box.space.KV:truncate()").join();
    }

    public void close() throws Exception {
        if (client != null) {
            client.close();
        }
    }

    private String escapeLuaString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\0", "\\0");
    }
}
