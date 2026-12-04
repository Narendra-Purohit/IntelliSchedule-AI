package com.intellischedule.report_service.cache;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ReportBinaryCache {

    private record CacheEntry(byte[] data, Instant expiresAt) {}

    private static final int MAX_ENTRIES = 100;
    private final Map<String, CacheEntry> store = new ConcurrentHashMap<>();
    private final long ttlSeconds;

    public ReportBinaryCache() {
        this(300);
    }

    @Autowired
    public ReportBinaryCache(@Value("${reports.cache.ttl-seconds:600}") long ttlSeconds) {
        this.ttlSeconds = ttlSeconds > 0 ? ttlSeconds : 300;
    }

    public void put(String key, byte[] data) {
        if (store.size() >= MAX_ENTRIES) {
            Instant now = Instant.now();
            store.entrySet().removeIf(e -> !now.isBefore(e.getValue().expiresAt()));
            if (store.size() >= MAX_ENTRIES) {
                store.clear();
            }
        }
        store.put(key, new CacheEntry(data, Instant.now().plusSeconds(ttlSeconds)));
    }

    public byte[] get(String key) {
        CacheEntry entry = store.get(key);
        if (entry != null && Instant.now().isBefore(entry.expiresAt())) {
            return entry.data();
        }
        store.remove(key);
        return null;
    }

    public void evict(String key) {
        store.remove(key);
    }

    public void clearAll() {
        store.clear();
    }
}
