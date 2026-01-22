package org.example.user;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Cacheable(value = "usersCache")
    public UserEntity getUserById(Long id) {
        return userRepository.getById(id);
    }

    @Cacheable(value = "usersCache", key = "#user.id")
    public UserEntity saveUser(UserEntity user) {
        return userRepository.save(user);
    }

    @CacheEvict(value = "usersCache", key = "#user.id")
    public void deleteUser(UserEntity user) {
        userRepository.delete(user);
    }

    @CachePut(value = "usersCache", key = "#user.id")
    public UserEntity updateUser(UserEntity user) {
        return userRepository.update(user);
    }

}
