# Layered Caching with Caffeine and Redis

## 📖 Introduction
In this workshop we will learn what a cache is, it's pros and cons, how to configure it in Spring Boot applications and how to develop a Two Layers Caching System using Caffeine and Redis.

## 🤔 Why using a Cache
Caching is a technique that improves the data storage layer by creating a high-speed storage location to hold frequently accessed data.
This allows to reduce the latency of requests by avoiding a call to the primary data storage location (like database).
In caching exists the so called 80 20 rule, stating that 20% of the objects are used 80% of the time.

This mechanism is particularly useful to avoid bottlenecks related to the persistency layer, increase scalability or improve user experience.

```plantuml
@startuml First Level Cache

' Define styles
skinparam monochrome true
skinparam shadowing false
skinparam defaultFontName Arial

' Define participants
participant "Client" as client
participant "Application" as app
participant "First Level Cache" as cache
participant "Database" as db

' Initial state
note over client,db: Initial State
client -> app: Request Data(ID=123)
app -> cache: Check if data exists in cache
cache --> app: Cache Miss
app -> db: Query Database for ID=123
db --> app: Return Data
app -> cache: Store Data in Cache
app --> client: Return Data

' Cached state
note over client,db: Subsequent Request - Cache Hit
client -> app: Request Data(ID=123) again
app -> cache: Check if data exists in cache
cache --> app: Cache Hit - Return Cached Data
app --> client: Return Cached Data

' Update scenario
client -> app: Update Data(ID=123)
app -> db: Update Data in Database
db --> app: Acknowledge Update
app -> cache: Invalidate/Update Cache
app --> client: Confirm Update

@enduml
```

The first drawback of using a cache, as we can see from the diagram above, is an increased complexity in both design and implementation of the application. 
It must be clear when something has to be put in a cache and why, as well as to define a clear invalidation policy. 
The two operations need to be well-balanced to avoid excessive cache operations and guarantee data freshness.

Other less obvious drawbacks are related to the reduction of performances: the increase in memory usage, increased latency when there is a cache miss.

Stale data and inconsistency in distributed systems are also issues to take into account.

## First Level Cache with Caffeine

Caffeine cache is an in-memory caching library for Java applications. 
This means it is specific to a single application instance, therefore is very fast, but does not share data across multiple application instances.

It offers various features like:
- High performance (thanks to asynchronous operations)
- Automatic loading of entries from db
- Configurable eviction policies based on size, time or reference
- Notification and statistics mechanism

Let us configure Caffeine in our project.
First, let's add the required dependencies to the `pom.xml`:

```xml
<dependency>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-cache</artifactId>
</dependency>
 
<dependency>
   <groupId>com.github.ben-manes.caffeine</groupId>
   <artifactId>caffeine</artifactId>
</dependency>
```

Secondly, we will activate caching in our project by adding to our SpringBootApplication the annotation:

    @EnableCaching

This annotation can be added to every configuration class, so another possibility is to add it to the configuration class used for the cache. 

After that, we will create the configuration for our cache in `CacheConfig`, including two `@Bean` definitions, one for a `CaffeineCache` and one for its `CacheManager`:

```java
@Bean
public CaffeineCache caffeineSomeCache() {
    return new CaffeineCache("cacheName", Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(5))
            .initialCapacity(1)
            .maximumSize(100)
            .build());
}

@Bean
public CacheManager cacheManager(CaffeineCache caffeineCache) {
    SimpleCacheManager manager = new SimpleCacheManager();
    manager.setCaches(Collections.singletonList(caffeineCache));
    return manager;
}
```

As you see, the caches in Spring are managed by the `CacheManager`. Caches have to be defined as Beans with their own needed configuration and then added to the manager.

To insert objects in our cache, we will add the `@Cacheable` annotation at method level in our service class, referencing the name of the cache to be used as value and the key to save the entry in cache.
If key is omitted it will be used the parameter of the annotated methods. Otherwise, it is possible to use SpEL to customize cache keys. 
Using `@Cacheable` the execution will be skipped if the element is already in cache.
It is possible to set the parameter `condition` to define which elements have to be inserted in the cache, in case we do not want to cache everything.
In case we want to set a complex key for the cache, we can set a custom key generator with the parameter `keyGenerator` that takes as value the name of a bean.

In case you need to update an element in the cache, use the `@CachePut` annotation. It allows the same parameters as `@Cacheable`.

If you need to remove an element from the cache, use the annotation `@CacheEvict`. If you set the attribute `allEntries` to `true`, all the cache will be emptied.
It is possible therefore to create a service method to clear the entirety of a cache programmatically (or through scheduling for instance):

```java
@CacheEvict(value = "cacheName", allEntries = true)
public void clearUsersCache() {}
```

All these annotations allow to configure a condition SpEL argument to perform the operation on the cache only in some defined cases.

----
#### ✍️ Exercise 1
1) Configure the Project to use Caffeine as cache for the users
2) Add caching annotations to the `UserService`, so that the Unit Tests in `UserServiceTest` become green
3) The tests in `UserServiceTest` are similar to many you find in examples in internet. Take some time to understand how they work.
   1) Are these good ways to test a caching mechanism?
   2) Which problems do you identify?
----
### How to test a first level cache using cache statistics

A better way to test a cache is to create a test bean for the cache that activates the Caffeine cache statistics. 

We will use those statistics in the unit tests to read information like:
- The cache hit rate
- The cache miss rate
- The load count
- The eviction count

It is also possible to set a `FakeTicker` from Google Guava to the test bean to simulate the passing of time in our unit tests.

Add the Guava Dependency:
```xml
<dependency>
   <groupId>com.google.guava</groupId>
   <artifactId>guava-testlib</artifactId>
   <version>33.5.0-jre</version>
   <scope>test</scope>
</dependency>
```

Create a Test Bean and use `CacheStats` to read statistics about hit/miss rate and load/eviction count:
```java
    @Bean
    public FakeTicker fakeTicker() {
        return new FakeTicker();
    }

    @Bean
    @Primary
    public CaffeineCache caffeineUserCache(FakeTicker fakeTicker) {
        return new CaffeineCache("cacheName", Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(5))
                .initialCapacity(1)
                .maximumSize(100)
                .recordStats()              // We record statistics for the cache 
                .ticker(fakeTicker::read)   // We use a fake ticker for the passing of time
                .build());
    }
```

When writing unit tests we will have to clear the cache before every test. This unfortunately does not reset the cache statistics.
This means, we will need to subtract the values of the statistics before each test when we calculate our assertions.

```java
    @BeforeEach
    void clearCache() {
        caffeineUserCache.clear();
        statsSnapshot = caffeineUserCache.getNativeCache().stats();
    }
    
    // ...

    public CacheStats getStats() {
        return caffeineUserCache.getNativeCache().stats().minus(statsSnapshot);
    }
```
----
#### ✍️ Exercise 2
1) Configure the test suite to use a cache with statistics and a fake ticker
2) Complete the Unit Tests in the class `BetterUserServiceTest` and include assertions about:
   1) Cache Hit, Miss and Evictions
   2) Cache estimated size
----
## Second Level Cache

A second level cache is a distributed caching system stored in a server that is reachable from multiple instances of our application.

Even though network latency is a factor to take into account, such cache is normally still one or two orders of magnitudes
faster than a database call.

Here is a diagram illustrating how it works:

```plantuml
@startuml Second Level Cache Flow

title Second Level Cache Access Flow

start

:Receive Request for Data;
:Check First Level Cache (L1);

if (Data in L1 Cache?) then (yes)
    :Return Data from L1;
    stop
else (no)
    :Check Second Level Cache (L2);

    if (Data in L2 Cache?) then (yes)
        :Return Data from L2;
        stop
    else (no)
        :Load Data from Database;
        : Update L1 and L2 Cache;
        :Return Data from DB;
    endif
endif

stop

@enduml
```

Firstly, let's add to our Project the dependency for Redis and the Client we will use to communicate with the Cache, Jedis:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
<dependency>
    <groupId>redis.clients</groupId>
    <artifactId>jedis</artifactId>
    <version>7.0.0</version>
</dependency>
```

Then we will create the bean definition for our Redis cache:

```java

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;
   
    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Bean
    public RedisCacheConfiguration redisCacheConfiguration() {
        // We need a serializer for our Entity, otherwise the format is incompatible for deserialization
        var serializer = new JacksonJsonRedisSerializer<>(UserEntity.class);
        return RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(5))   // Time to live of the entries
            .serializeKeysWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new StringRedisSerializer()))  // Serialize Keys as String
            .serializeValuesWith(RedisSerializationContext.SerializationPair
                .fromSerializer(serializer))
            .disableCachingNullValues();
    } 

    @Bean
    public JedisConnectionFactory jedisConnectionFactory() {
        // These values executing our tests will come from the Redis test container
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(redisHost, redisPort);
        return new JedisConnectionFactory(config);
    }

    @Bean
    public CacheManager redisCacheManager(RedisCacheConfiguration redisCacheConfiguration, JedisConnectionFactory jedisConnectionFactory) {
        return RedisCacheManager.builder(jedisConnectionFactory)
              .withCacheConfiguration("usersCache", redisCacheConfiguration)
              .build();
    }
```

For Caffeine, we will use the Cache Manager we already defined, but to avoid conflicts in bean definitions, we will need to mark it with the `@Primary` annotation:
```java
    @Bean
    @Primary
    public CacheManager caffeineCacheManager(CaffeineCache caffeineCache) {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(Collections.singletonList(caffeineCache));
        return manager;
    }
```

Now our application will use as default the `caffeineCacheManager` in all cache related annotations, until we specify otherwise.

Next we can modify our service to include the configuration for the second layer cache. We will achieve this by using the `@Caching` annotation.
This is an annotation used to group together on a single method different `cacheable`, `put` and `evict` operations.
This means on the same method we could, for example, insert an element on a cache while evicting another one from a different cache.
----
#### ✍️ Exercise 3
1) Modify the project pom and `CacheConfig` as shown above, to implement the multilayer caching.
2) Configure the `UserService` with the `@Caching` annotation to use both the Caffeine and Redis cache (Specify the Cache Manager for Redis!).
3) Your Tests are now broken, but do not worry!
----
To be able to test the Redis cache, we will start a test container in our Test class. 
We will use then the Jedis client, to communicate with the distributed cache and write test assertions.

Add the Testcontainer dependency to the `pom.xml`:
```xml
<dependency>
   <groupId>org.testcontainers</groupId>
   <artifactId>testcontainers</artifactId>
   <version>1.20.4</version>
   <scope>test</scope>
</dependency>
```

Now we will configure the test container in the class `BetterUserServiceTest`:
```java
    private static final String REDIS_IMAGE_NAME = "redis:6.2.6";
    private static final int REDIS_PORT = 6379;

    private static Jedis jedis;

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

    @AfterAll
    static void afterAll() {
        if (jedis != null) {
            jedis.close();
        }
        REDIS.stop();
    }
```
----
#### ✍️ Exercise 4
1) update the unit tests with Jedis: 
   1) Use the method `get` to write assertions (use `keys` to know how to write a correct reference to the information saved in cache)
   2) Use the method `del` to clear the cache before every test
----
## 🛬 Conclusion

In this workshop we learned:
- how caching in Spring Boot works
- how to configure Caffeine as a first level cache
- how to configure Redis as a second level cache
- how to test both L1 and L2 caches

## 📚 Resources

- [Caffeine Cache: A high performance caching library for Java](https://blog.nashtechglobal.com/caffeine-cache-a-high-performance-caching-library-for-java/)
- [Implement Two-Level Cache With Spring](https://www.javacodegeeks.com/implement-two-level-cache-with-spring.html)
- [A Guide to @RepeatedTest in JUnit 5](https://www.baeldung.com/junit-5-repeated-test)
- [Integration Testing for Redis using Testcontainers in Spring Boot](https://medium.com/@gourav2824/integration-testing-for-redis-using-testcontainers-in-spring-boot-3ea2ceb5cad7)
