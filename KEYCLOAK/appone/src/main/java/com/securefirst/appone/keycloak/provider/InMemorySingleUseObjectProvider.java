package com.securefirst.appone.keycloak.provider;

import org.keycloak.models.SingleUseObjectProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory, single-node implementation of {@link SingleUseObjectProvider}.
 * Used by Keycloak to store one-time authorization codes (PKCE code flow),
 * action tokens, and other single-use tokens.
 *
 * The store is static so entries survive across per-request KeycloakSession instances.
 */
public class InMemorySingleUseObjectProvider implements SingleUseObjectProvider {

    private static final Map<String, Map<String, String>> store = new ConcurrentHashMap<>();
    private static final Map<String, Long> expiry = new ConcurrentHashMap<>();

    @Override
    public void put(String key, long lifespanSeconds, Map<String, String> notes) {
        cleanExpired();
        store.put(key, new HashMap<>(notes != null ? notes : Map.of()));
        expiry.put(key, System.currentTimeMillis() + (lifespanSeconds * 1000L));
    }

    @Override
    public boolean putIfAbsent(String key, long lifespanSeconds) {
        cleanExpired();
        if (store.containsKey(key)) return false;
        store.put(key, new HashMap<>());
        expiry.put(key, System.currentTimeMillis() + (lifespanSeconds * 1000L));
        return true;
    }

    @Override
    public Map<String, String> get(String key) {
        cleanExpired();
        return store.get(key);
    }

    @Override
    public Map<String, String> remove(String key) {
        expiry.remove(key);
        return store.remove(key);
    }

    @Override
    public boolean replace(String key, Map<String, String> task) {
        if (!store.containsKey(key)) return false;
        store.put(key, new HashMap<>(task != null ? task : Map.of()));
        return true;
    }

    @Override
    public boolean contains(String key) {
        cleanExpired();
        return store.containsKey(key);
    }

    @Override
    public void close() {
        // Do NOT clear static store — entries must survive across requests.
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        expiry.entrySet().removeIf(e -> {
            if (e.getValue() < now) {
                store.remove(e.getKey());
                return true;
            }
            return false;
        });
    }
}
