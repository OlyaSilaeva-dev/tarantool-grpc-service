package com.vk.testtask;

import org.tarantool.TarantoolClient;
import org.tarantool.TarantoolClientImpl;
import org.tarantool.TarantoolClientConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TarantoolClientWrapper {

    private final TarantoolClient client;

    public TarantoolClientWrapper() {
        try {
            TarantoolClientConfig config = new TarantoolClientConfig();
            config.username = "guest";
            config.password = null;

            client = new TarantoolClientImpl("127.0.0.1:3301", config);

            List<?> version = client.syncOps().eval("return _TARANTOOL");
            System.out.println("Connected to Tarantool: " + version);

            initializeSchema();
        } catch (Exception e) {
            throw new RuntimeException("Failed to connect to Tarantool: " + e.getMessage(), e);
        }
    }

    private void initializeSchema() {
        try {
            List<?> exists = client.syncOps().eval("return box.space.KV ~= nil");
            boolean spaceExists = !exists.isEmpty() && Boolean.TRUE.equals(exists.get(0));

            if (!spaceExists) {
                System.out.println("Creating space KV with string index...");
                client.syncOps().eval("box.schema.space.create('KV', {if_not_exists=true})");
                client.syncOps().eval("box.space.KV:create_index('primary', {type='tree', parts={1, 'string'}, if_not_exists=true})");
                System.out.println("Space KV created successfully");
            } else {
                System.out.println("Space KV already exists, reusing existing data");
            }
        } catch (Exception e) {
            System.err.println("Warning: Could not initialize schema: " + e.getMessage());
        }
    }

    public void put(String key, byte[] value) {
        try {
            String escapedKey = escapeLuaString(key);
            if (value == null) {
                client.syncOps().eval(String.format("box.space.KV:replace({'%s', nil})", escapedKey));
            } else {
                String valueStr = new String(value);
                String escapedValue = escapeLuaString(valueStr);
                client.syncOps().eval(String.format("box.space.KV:replace({'%s', '%s'})", escapedKey, escapedValue));
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to put value for key: " + key, e);
        }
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
        try {
            List<?> result = client.syncOps().eval(String.format(
                    "local t = box.space.KV:select('%s')[1] return t and t[2] or nil",
                    escapeLuaString(key)));

            if (result != null && !result.isEmpty() && result.get(0) != null) {
                Object value = result.get(0);
                if (value instanceof String) {
                    return Optional.of(((String) value).getBytes());
                } else if (value instanceof byte[]) {
                    return Optional.of((byte[]) value);
                }
            }
            return Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public Optional<KeyValue> getKeyValue(String key) {
        return get(key).map(value -> new KeyValue(key, value));
    }

    public Optional<String> getString(String key) {
        return get(key).map(String::new);
    }

    public boolean delete(String key) {
        try {
            List<?> result = client.syncOps().eval(String.format(
                    "return box.space.KV:delete('%s') ~= nil",
                    escapeLuaString(key)));
            return result != null && !result.isEmpty() && Boolean.TRUE.equals(result.get(0));
        } catch (Exception e) {
            return false;
        }
    }

    public long count() {
        try {
            List<?> result = client.syncOps().eval("return box.space.KV:len()");
            if (result != null && !result.isEmpty() && result.get(0) instanceof Number) {
                return ((Number) result.get(0)).longValue();
            }
            return 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public boolean exists(String key) {
        return get(key).isPresent();
    }

    @SuppressWarnings("unchecked")
    public List<KeyValue> getAll() {
        try {

            Object rawResult = client.syncOps().eval("return box.space.KV:select()");

            List<KeyValue> keyValues = new ArrayList<>();

            if (rawResult instanceof List) {
                List<?> outerList = (List<?>) rawResult;

                for (Object item : outerList) {
                    if (item instanceof List) {
                        List<?> innerList = (List<?>) item;

                        if (!innerList.isEmpty() && innerList.get(0) instanceof List) {
                            for (Object subItem : innerList) {
                                if (subItem instanceof List) {
                                    List<?> tuple = (List<?>) subItem;
                                    if (tuple.size() >= 2) {
                                        String key = tuple.get(0).toString();
                                        Object valObj = tuple.get(1);
                                        byte[] value = null;
                                        if (valObj instanceof String) {
                                            value = ((String) valObj).getBytes();
                                        }
                                        keyValues.add(new KeyValue(key, value));
                                    }
                                }
                            }
                        } else if (innerList.size() >= 2) {
                            String key = innerList.get(0).toString();
                            Object valObj = innerList.get(1);
                            byte[] value = null;
                            if (valObj instanceof String) {
                                value = ((String) valObj).getBytes();
                            }
                            keyValues.add(new KeyValue(key, value));
                        }
                    }
                }
            }

            return keyValues;
        } catch (Exception e) {
            System.err.println("getAll error: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public void clear() {
        try {
            client.syncOps().eval("box.space.KV:truncate()");
        } catch (Exception e) {
            throw new RuntimeException("Failed to clear space", e);
        }
    }

    public void close() {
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