package org.example.user;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.google.common.testing.FakeTicker;
import org.example.config.PrimaryTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.caffeine.CaffeineCache;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(classes = {PrimaryTestConfiguration.class})
public class BetterUserServiceTest {

    @Autowired
    FakeTicker fakeTicker;

    @Autowired
    CaffeineCache caffeineUserCache;

    @Autowired
    private UserService userService;

    private CacheStats statsSnapshot;

    @BeforeEach
    void clearCache() {
        caffeineUserCache.clear();
        statsSnapshot = caffeineUserCache.getNativeCache().stats();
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
