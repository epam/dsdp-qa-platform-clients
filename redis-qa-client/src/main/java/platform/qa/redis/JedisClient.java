/*
 * Copyright 2022 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package platform.qa.redis;

import lombok.extern.log4j.Log4j2;
import platform.qa.entities.Redis;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisConnectionException;

import java.net.Socket;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;

@Log4j2
public class JedisClient {
    private final Jedis jedis;

    public JedisClient(Redis redis) {
        jedis = new Jedis(URI.create(redis.getUrl()), 10000);
        jedis.auth(redis.getPassword());
    }

    public JedisClient(List<Redis> redisList) {
        jedis = getRedisMaster(redisList);
    }

    public void set(String key, String value) {
        jedis.set(key, value);
    }

    public String get(String key) {
        return jedis.get(key);
    }

    public String hget(String key, String field) {
        return jedis.hget(key, field);
    }

    public long hset(String key, String field, String value) {
        return jedis.hset(key, field, value);
    }

    public long hset(String key, Map<String, String> hash) {
        return jedis.hset(key, hash);
    }

    public Set<String> getAllKeysUnderBpInstanceKey(String processInstanceId) {
        return jedis.smembers("bpm-form-submissions:process-instance-id:" + processInstanceId);
    }

    public Map<String, String> hgetAll(String key) {
        return jedis.hgetAll(key);
    }

    public Set<String> getAllKeys() {
        return jedis.keys("*");
    }

    public Set<String> getKeys(String pattern) {
        return jedis.keys(pattern);
    }

    public void append(String key, String value) {
        jedis.append(key, value);
    }

    public void copy(String sourceKey, String targetKey, boolean isReplaceNeeded) {
        jedis.copy(sourceKey, targetKey, isReplaceNeeded);
    }

    public void delete(String key) {
        jedis.del(key);
    }

    public boolean isKeyPresent(String key) {
        return jedis.get(key) != null;
    }

    public void setIfNotPresent(String key, String value) {
        if (!isKeyPresent(key)) {
            set(key, value);
        }
    }

    public void deleteIfPresent(String key) {
        if (isKeyPresent(key)) {
            delete(key);
        }
    }

    public void close() {
        jedis.close();
    }

    public static boolean isMaster(Jedis jedis) {
        String info = jedis.info("Replication");
        return info.contains("role:master");
    }

    public Jedis getRedisMaster(List<Redis> redisList) {
        for (Redis redis : redisList) {
            String redisUrl = redis.getUrl();
            log.info("Attempting connection to Redis: {}", redisUrl);

            try {
                URI uri = URI.create(redisUrl);
                String host = uri.getHost();
                int port = uri.getPort();
                String password = redis.getPassword();

                log.debug("Connecting to {}:{}...", host, port);

                Awaitility.await("Wait for Redis port " + port)
                        .atMost(10, TimeUnit.SECONDS)
                        .pollInterval(1, TimeUnit.SECONDS)
                        .ignoreExceptions()
                        .until(() -> {
                            try (Socket socket = new Socket(host, port)) {
                                return socket.isConnected();
                            }
                        });

                Jedis jedis = new Jedis(host, port, 30000);
                jedis.auth(password);

                if (isMaster(jedis)) {
                    log.info("✅ Found Redis master at {}:{}", host, port);
                    return jedis;
                } else {
                    log.info("Redis {}:{} is not a master, closing connection.", host, port);
                    jedis.close();
                }

            } catch (JedisConnectionException e) {
                log.warn("Failed to connect to Redis {}: {}", redisUrl, e.getMessage());
            } catch (Exception e) {
                log.error("Unexpected error while checking Redis {}: {}", redisUrl, e.getMessage(), e);
            }
        }

        throw new IllegalStateException("Redis master not found or all connections failed.");
    }
}
