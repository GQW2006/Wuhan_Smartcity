package com.wuhan.smartcity.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Redis 缓存服务：
 * 1. get 未命中返回 null，调用方回源数据库；
 * 2. put 写入时带 TTL，防止脏数据长期驻留；
 * 3. evict 按 key 前缀用 SCAN 清理，写操作后调用。
 * Redis 不可用时只记录日志并降级为直接查库，不影响接口可用性。
 */
@Service
public class CacheService {

    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    /** 空结果标记：命中的是“数据库查不到”时返回该对象，调用方返回空数据 */
    public static final Object EMPTY = new Object();
    private static final String EMPTY_MARKER = "__CACHE_EMPTY__";
    private static final String LOCK_PREFIX = "wuhan:lock:";
    /** 只有持有锁的线程才能删除锁，避免误删其他线程重新获取的锁 */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Duration ttl;
    private final Duration emptyTtl;
    private final long lockTtlMillis;
    private final long lockWaitMillis;

    public CacheService(StringRedisTemplate redis,
                        ObjectMapper objectMapper,
                        @Value("${app.cache.ttl-seconds:120}") long ttlSeconds,
                        @Value("${app.cache.empty-ttl-seconds:60}") long emptyTtlSeconds,
                        @Value("${app.cache.lock-ttl-millis:5000}") long lockTtlMillis,
                        @Value("${app.cache.lock-wait-millis:500}") long lockWaitMillis) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.ttl = Duration.ofSeconds(ttlSeconds);
        this.emptyTtl = Duration.ofSeconds(emptyTtlSeconds);
        this.lockTtlMillis = lockTtlMillis;
        this.lockWaitMillis = lockWaitMillis;
    }

    /** 读取缓存；未命中、解析失败或 Redis 异常时返回 null；空结果命中返回 {@link #EMPTY} */
    public Object get(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            if (EMPTY_MARKER.equals(json)) {
                return EMPTY;
            }
            try {
                return objectMapper.readValue(json, Object.class);
            } catch (Exception e) {
                log.warn("缓存内容解析失败，按未命中处理 key={}", key, e);
                redis.delete(key);
                return null;
            }
        } catch (Exception e) {
            log.warn("Redis 读取失败，回退数据库 key={}", key, e);
            return null;
        }
    }

    /** 写入缓存并设置过期时间 */
    public void put(String key, Object value) {
        try {
            setValue(key, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("Redis 写入失败 key={}", key, e);
        }
    }

    /**
     * 缓存“查不到”的空结果，使用更短的过期时间（默认 60 秒），
     * 防止随机 id / 无结果查询反复打到数据库（缓存穿透）。
     */
    public void putEmpty(String key) {
        try {
            setValue(key, EMPTY_MARKER, emptyTtl);
        } catch (Exception e) {
            log.warn("Redis 写入空值失败 key={}", key, e);
        }
    }

    private void setValue(String key, String json, Duration duration) {
        redis.opsForValue().set(key, json, duration);
    }

    /**
     * 缓存未命中时用互斥锁回源，避免缓存击穿：
     * 只允许一个线程查库并重建缓存，其他线程短暂等待缓存结果；
     * 等待超时则直接回源，保证接口可用性。
     * 加锁基于 Redis SET NX，多实例部署同样有效。
     */
    public Object getOrLoad(String key, Supplier<Object> loader) {
        Object cached = get(key);
        if (cached != null) {
            return cached;
        }

        String lockKey = LOCK_PREFIX + key;
        String token = UUID.randomUUID().toString();
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(lockKey, token, Duration.ofMillis(lockTtlMillis));
        } catch (Exception e) {
            // Redis 不可用时直接查库，不阻塞请求
            log.warn("获取缓存重建锁失败，直接回源 key={}", key, e);
            return loader.get();
        }

        if (Boolean.TRUE.equals(acquired)) {
            try {
                // 双重检查：等锁期间可能已被其他线程重建
                cached = get(key);
                if (cached != null) {
                    return cached;
                }
                log.info("缓存未命中，回源重建 key={}", key);
                Object value = loader.get();
                if (value == EMPTY) {
                    putEmpty(key);
                } else {
                    put(key, value);
                }
                return value;
            } finally {
                releaseLock(lockKey, token);
            }
        }

        // 未抢到锁：短暂轮询等待对方重建缓存
        long deadline = System.currentTimeMillis() + lockWaitMillis;
        while (System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            cached = get(key);
            if (cached != null) {
                return cached;
            }
        }
        log.warn("等待缓存重建超时({}ms)，直接回源 key={}", lockWaitMillis, key);
        return loader.get();
    }

    private void releaseLock(String lockKey, String token) {
        try {
            redis.execute(UNLOCK_SCRIPT, Collections.singletonList(lockKey), token);
        } catch (Exception e) {
            log.warn("释放缓存重建锁失败 key={}", lockKey, e);
        }
    }

    /** 按前缀清理缓存（SCAN 分批遍历，避免 KEYS 阻塞） */
    public void evict(String... patterns) {
        for (String pattern : patterns) {
            try {
                Set<String> keys = new HashSet<>();
                redis.execute((RedisCallback<Void>) connection -> {
                    scan(connection, pattern, keys);
                    return null;
                });
                if (!keys.isEmpty()) {
                    redis.delete(keys);
                }
            } catch (Exception e) {
                log.warn("Redis 缓存清理失败 pattern={}", pattern, e);
            }
        }
    }

    private void scan(RedisConnection connection, String pattern, Set<String> keys) {
        try (Cursor<byte[]> cursor = connection.scan(
                ScanOptions.scanOptions().match(pattern).count(500).build())) {
            cursor.forEachRemaining(key -> keys.add(new String(key, StandardCharsets.UTF_8)));
        }
    }
}
