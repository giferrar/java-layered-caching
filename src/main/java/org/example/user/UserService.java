package org.example.user;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Caching(cacheable = {
            @Cacheable(value = "usersCache"),
            @Cacheable(value = "usersCache", cacheManager = "redisCacheManager")
    })
    public UserEntity getUserById(Long id) {
        return userRepository.getById(id);
    }

    @Caching(cacheable = {
            @Cacheable(value = "usersCache", key = "#user.id"),
            @Cacheable(value = "usersCache", key = "#user.id", cacheManager = "redisCacheManager")
    })
    public UserEntity saveUser(UserEntity user) {
        return userRepository.save(user);
    }

    @Caching(evict = {
            @CacheEvict(value = "usersCache", key = "#user.id"),
            @CacheEvict(value = "usersCache", key = "#user.id", cacheManager = "redisCacheManager")
    })
    public void deleteUser(UserEntity user) {
        userRepository.delete(user);
    }

    @Caching(put = {
            @CachePut(value = "usersCache", key = "#user.id"),
            @CachePut(value = "usersCache", key = "#user.id", cacheManager = "redisCacheManager")
    })
    public UserEntity updateUser(UserEntity user) {
        return userRepository.update(user);
    }

}
