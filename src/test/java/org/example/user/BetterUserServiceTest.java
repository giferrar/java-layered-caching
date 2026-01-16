package org.example.user;

import org.example.config.PrimaryTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

@SpringBootTest(classes = {PrimaryTestConfiguration.class})
public class BetterUserServiceTest {

    @Autowired
    private UserService userService;

    @Test
    void given_user_in_cache_when_get_user_by_id_then_user_is_returned_from_cache() {
        // Given

        // When

        // Then

    }

    @Test
    void given_user_in_cache_when_update_user_then_cache_is_updated() {
        // Given

        // When

        // Then

    }

    @Test
    void given_user_in_cache_when_delete_user_then_cached_user_is_evicted() {
        // Given

        // When

        // Then

    }

    @Test
    void given_user_in_cache_when_cache_expires_then_cached_user_is_evicted() {
        // Given

        // When

        // Force cache maintenance

        // Then

    }


    private static UserEntity getUserEntity() {
        return new UserEntity(1L, UUID.randomUUID().toString());
    }

}
