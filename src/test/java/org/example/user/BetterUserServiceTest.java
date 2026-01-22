package org.example.user;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.google.common.testing.FakeTicker;
import org.example.config.PrimaryTestConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.caffeine.CaffeineCache;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import redis.clients.jedis.Jedis;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = {PrimaryTestConfiguration.class})
public class BetterUserServiceTest {

    private static final String REDIS_IMAGE_NAME = "redis:6.2.6";
    private static final int REDIS_PORT = 6379;

    @Autowired
    FakeTicker fakeTicker;

    @Autowired
    CaffeineCache caffeineUserCache;

    @Autowired
    private UserService userService;

    private static Jedis jedis;

    private CacheStats statsSnapshot;

    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE_NAME))
                    .withExposedPorts(REDIS_PORT);

    static {
        REDIS.start();
        // Override Redis system properties with the actual testcontainer infos for Spring to pick up
        System.setProperty("spring.data.redis.host", REDIS.getHost());
        System.setProperty("spring.data.redis.port", REDIS.getMappedPort(REDIS_PORT).toString());
    }

    @BeforeAll
    static void beforeAll() {
        System.out.println("Redis host: " + REDIS.getHost());
        System.out.println("Redis port: " + REDIS.getMappedPort(REDIS_PORT));

        // Initialize Jedis Client with the container's host and port
        jedis = new Jedis(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT));
        System.out.println("Ping response: " + jedis.ping());
    }

    @BeforeEach
    void clearCache() {
        jedis.del("usersCache::1");
        caffeineUserCache.clear();
        statsSnapshot = caffeineUserCache.getNativeCache().stats();
    }

    @AfterAll
    static void afterAll() {
        if (jedis != null) {
            jedis.close();
        }
        REDIS.stop();
    }

    @Test
    void given_user_in_cache_when_get_user_by_id_then_user_is_returned_from_cache() {
        // Given
        userService.saveUser(getUserEntity());

        // When
        userService.getUserById(1L);

        // Then
        assertEquals(1, getStats().missCount(), "Number of misses from cache");
        assertEquals(1, getStats().hitCount(), "Number of hits from cache");
        assertEquals(1, caffeineUserCache.getNativeCache().estimatedSize());
        assertNotNull(caffeineUserCache.getNativeCache().getIfPresent(1L));
        // jedis.keys("*");
        assertNotNull(jedis.get("usersCache::1"));
    }

    @Test
    void given_user_in_cache_when_update_user_then_cache_is_updated() {
        // Given
        UserEntity user = getUserEntity();
        userService.saveUser(user);
        user.setName("Updated Name");

        // When
        userService.updateUser(user);

        // Then
        assertEquals(1, getStats().missCount(), "Number of misses from cache");
        assertEquals(0, getStats().evictionCount(), "Number of loading from cache"); // CachePut does not trigger eviction!
        assertEquals(1, caffeineUserCache.getNativeCache().estimatedSize());
        assertEquals("Updated Name", ((UserEntity) Objects.requireNonNull(caffeineUserCache.getNativeCache().getIfPresent(1L))).getName());
        assertNotNull(jedis.get("usersCache::1"));
        assertEquals("{\"id\":1,\"name\":\"Updated Name\"}", jedis.get("usersCache::1"));
    }

    @Test
    void given_user_in_cache_when_delete_user_then_cached_user_is_evicted() {
        // Given
        UserEntity user = getUserEntity();
        userService.saveUser(user);

        // When
        userService.deleteUser(user);

        // Then
        assertEquals(1, getStats().missCount(), "Number of misses from cache");
        assertEquals(0, getStats().evictionCount(), "Number of evictions from cache"); // Also delete does not trigger eviction
        assertEquals(0, caffeineUserCache.getNativeCache().estimatedSize());
        assertNull(jedis.get("usersCache::1"));
    }

    @Test
    void given_user_in_cache_when_cache_expires_then_cached_user_is_evicted() {
        // Given
        userService.saveUser(getUserEntity());

        // When
        fakeTicker.advance(20, TimeUnit.MINUTES);

        // Force cache maintenance
        caffeineUserCache.getNativeCache().cleanUp();

        // Then
        assertEquals(1, getStats().missCount(), "Number of misses from cache");
        assertEquals(1, getStats().evictionCount(), "Number of evictions from cache");
        assertEquals(0, caffeineUserCache.getNativeCache().estimatedSize());
    }


    private static UserEntity getUserEntity() {
        return new UserEntity(1L, UUID.randomUUID().toString());
    }

    /**
     * This method solves the problem that, clearing the cache before each test, does not clear also the cache statistics.
     * Therefore, we take a snapshot of the stats before each test and subtract it to the statistics used in the assertions.
     *
     * @return the updated cache stats
     */
    public CacheStats getStats() {
        return caffeineUserCache.getNativeCache().stats().minus(statsSnapshot);
    }

}
