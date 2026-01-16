package org.example.user;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class UserRepository {

    UserEntity getById(Long id) {
        slowDown();
        UserEntity user = new UserEntity(id, UUID.randomUUID().toString());
        user.setId(id);
        return user;
    }

    UserEntity save(UserEntity user) {
        slowDown();
        return user;
    }

    void delete(UserEntity user) {
        slowDown();
    }

    UserEntity update(UserEntity user) {
        slowDown();
        return user;
    }

    private static void slowDown() {
        // Simulate a slow database call
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

}
