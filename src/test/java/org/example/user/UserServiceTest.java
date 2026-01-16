package org.example.user;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.ThrowingSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserServiceTest {

    @Autowired
    private UserService userService;

    /**
     * Starting from second repetition, the user has to be returned from cache
     * Only one execution should go in timeout
     */
    @Timeout(value = 1000, unit = MILLISECONDS)
    @RepeatedTest(value = 3, failureThreshold = 2)
    void given_user_in_cache_when_get_user_by_id_then_user_is_returned_from_cache() {
        // When
        ThrowingSupplier<UserEntity> supplier = () -> userService.getUserById(1L);

        // Then
        UserEntity user = assertDoesNotThrow(supplier);
        assertNotNull(user);
    }

    /**
     * When the user is saved, it should land in the cache and be returned by the get method.
     * The execution time should be less than 2 seconds
     */
    @Timeout(value = 2000, unit = MILLISECONDS)
    @Test
    void given_user_in_cache_when_get_user_then_user_is_returned_from_cache() {
        // Given
        UserEntity user = saveUserInCache(2L);

        // When
        UserEntity userById = userService.getUserById(2L);

        //Then
        assertNotNull(userById);
        assertEquals(user.getId(), userById.getId());
        assertEquals(user.getName(), userById.getName());
    }

    /**
     * When user is saved in cache, after updating it, the cache is also updated
     * Execution time should be therefore less than 3 seconds
     */
    @Test
    @Timeout(value = 3000, unit = MILLISECONDS)
    void given_user_in_cache_when_update_user_then_cache_is_updated() {
        // Given
        UserEntity user = saveUserInCache(3L);
        user.setName("TEST");

        // When
        userService.updateUser(user);

        // Then
        UserEntity userEntity = userService.getUserById(3L);
        assertNotNull(userEntity);
        assertEquals(user.getId(), userEntity.getId());
        assertEquals(user.getName(), userEntity.getName());
    }

    /**
     * When the user is in cache, after deleting it, the user has been evicted from the cache.
     * Therefore, the second get user method will run against the repository
     */
    @Test
    void given_user_in_cache_when_delete_user_then_cached_user_is_evicted() {
        // Given
        UserEntity user = userService.getUserById(4L);

        // When
        userService.deleteUser(user);

        // Then
        LocalDateTime start = LocalDateTime.now();
        assertNotNull(userService.getUserById(4L));
        LocalDateTime stop = LocalDateTime.now();
        assertTrue(ChronoUnit.MILLIS.between(start, stop) > 1000);
    }

    private UserEntity saveUserInCache(long id) {
        UserEntity user = new UserEntity(id, UUID.randomUUID().toString());
        return userService.saveUser(user);
    }

}