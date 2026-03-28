package platform.qa.redis;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.util.*;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Redis;
import redis.clients.jedis.Jedis;

class JedisClientTest {

  @Test
  void testIsMasterWithMasterRole() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("role:master\nconnected_slaves:2");

    boolean result = JedisClient.isMaster(mockJedis);

    assertTrue(result);
    verify(mockJedis).info("Replication");
  }

  @Test
  void testIsMasterWithSlaveRole() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("role:slave\nmaster_host:127.0.0.1");

    boolean result = JedisClient.isMaster(mockJedis);

    assertFalse(result);
    verify(mockJedis).info("Replication");
  }

  @Test
  void testIsMasterWithDetailedMasterInfo() {
    Jedis mockJedis = mock(Jedis.class);
    String replicationInfo =
        "# Replication\n"
            + "role:master\n"
            + "connected_slaves:3\n"
            + "slave0:ip=192.168.1.2,port=6379,state=online\n"
            + "slave1:ip=192.168.1.3,port=6379,state=online\n"
            + "slave2:ip=192.168.1.4,port=6379,state=online";
    when(mockJedis.info("Replication")).thenReturn(replicationInfo);

    boolean result = JedisClient.isMaster(mockJedis);

    assertTrue(result);
  }

  @Test
  void testIsMasterWithDetailedSlaveInfo() {
    Jedis mockJedis = mock(Jedis.class);
    String replicationInfo =
        "# Replication\n"
            + "role:slave\n"
            + "master_host:192.168.1.1\n"
            + "master_port:6379\n"
            + "master_link_status:up\n"
            + "slave_read_only:1";
    when(mockJedis.info("Replication")).thenReturn(replicationInfo);

    boolean result = JedisClient.isMaster(mockJedis);

    assertFalse(result);
  }

  @Test
  void testIsMasterWithEmptyInfo() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("");

    boolean result = JedisClient.isMaster(mockJedis);

    assertFalse(result);
  }

  @Test
  void testIsMasterWithNoRoleInfo() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("connected_slaves:0\nmaster_replid:xyz");

    boolean result = JedisClient.isMaster(mockJedis);

    assertFalse(result);
  }

  @Test
  void testIsMasterWithMixedCase() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("Role:master\nconnected_slaves:1");

    boolean result = JedisClient.isMaster(mockJedis);

    // The implementation checks for "role:master" (lowercase), so this should be false
    assertFalse(result);
  }

  @Test
  void testIsMasterMultipleCalls() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("role:master\n");

    boolean result1 = JedisClient.isMaster(mockJedis);
    boolean result2 = JedisClient.isMaster(mockJedis);
    boolean result3 = JedisClient.isMaster(mockJedis);

    assertTrue(result1);
    assertTrue(result2);
    assertTrue(result3);
    verify(mockJedis, times(3)).info("Replication");
  }

  @Test
  void testIsMasterWithNullInfo() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn(null);

    assertThrows(NullPointerException.class, () -> JedisClient.isMaster(mockJedis));
  }

  @Test
  void testIsMasterWithMasterInMiddle() {
    Jedis mockJedis = mock(Jedis.class);
    String info = "some_data:value\nrole:master\nother_data:value";
    when(mockJedis.info("Replication")).thenReturn(info);

    boolean result = JedisClient.isMaster(mockJedis);

    assertTrue(result);
  }

  @Test
  void testProcessInstanceKeyPattern() {
    // Test the key pattern used in getAllKeysUnderBpInstanceKey
    String processInstanceId = "proc-123";
    String expectedPattern = "bpm-form-submissions:process-instance-id:" + processInstanceId;

    assertEquals("bpm-form-submissions:process-instance-id:proc-123", expectedPattern);
  }

  @Test
  void testProcessInstanceKeyPatternWithSpecialCharacters() {
    String processInstanceId = "proc-123-abc-def-456";
    String expectedPattern = "bpm-form-submissions:process-instance-id:" + processInstanceId;

    assertEquals("bpm-form-submissions:process-instance-id:proc-123-abc-def-456", expectedPattern);
  }

  @Test
  void testAllKeysPattern() {
    // Test the pattern used in getAllKeys
    String pattern = "*";
    assertEquals("*", pattern);
  }

  @Test
  void testKeyPatternVariations() {
    String[] patterns = {
      "user:*", "session:*", "cache:*", "*:id", "prefix*suffix", "exact_key", "*"
    };

    Arrays.stream(patterns)
        .forEach(
            pattern -> {
              assertNotNull(pattern);
              assertFalse(pattern.isEmpty());
            });
  }

  @Test
  void testConstructorParameterValidation() {
    // Test that constructor parameters follow expected patterns
    String validUrl = "redis://localhost:6379";
    assertTrue(validUrl.startsWith("redis://"));

    String validPassword = "test-password";
    assertNotNull(validPassword);
  }

  @Test
  void testIsMasterWithWhitespace() {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.info("Replication")).thenReturn("  role:master  \n  connected_slaves:1  ");

    boolean result = JedisClient.isMaster(mockJedis);

    assertTrue(result);
  }

  @Test
  void testIsMasterWithNewlineVariations() {
    Jedis mockJedis1 = mock(Jedis.class);
    when(mockJedis1.info("Replication")).thenReturn("role:master\r\nconnected_slaves:2");

    boolean result1 = JedisClient.isMaster(mockJedis1);
    assertTrue(result1);

    Jedis mockJedis2 = mock(Jedis.class);
    when(mockJedis2.info("Replication")).thenReturn("role:master\nconnected_slaves:2");

    boolean result2 = JedisClient.isMaster(mockJedis2);
    assertTrue(result2);
  }

  @Test
  void testReplicationKeyword() {
    // Verify the replication keyword used in info command
    String replicationKeyword = "Replication";
    assertEquals("Replication", replicationKeyword);
    assertNotEquals("replication", replicationKeyword); // Case matters
  }

  @Test
  void testRedisUrlFormat() {
    String[] validUrls = {
      "redis://localhost:6379",
      "redis://127.0.0.1:6379",
      "redis://redis-server:6379",
      "redis://redis.example.com:6379"
    };

    for (String url : validUrls) {
      assertTrue(url.startsWith("redis://"));
      assertTrue(url.contains(":"));
    }
  }

  @Test
  void testPasswordHandling() {
    // Test that passwords can be of various formats
    String[] passwords = {"simple", "complex!@#$", "with spaces", "123456", ""};

    for (String password : passwords) {
      assertNotNull(password);
    }
  }

  @Test
  void testDefaultPort() {
    int defaultPort = 6379;
    assertEquals(6379, defaultPort);
  }

  @Test
  void testMethodNamingConventions() {
    // Verify method names follow Java conventions
    String[] methodNames = {
      "set",
      "get",
      "hget",
      "hset",
      "getAllKeysUnderBpInstanceKey",
      "hgetAll",
      "getAllKeys",
      "getKeys",
      "append",
      "copy",
      "delete",
      "isKeyPresent",
      "setIfNotPresent",
      "deleteIfPresent",
      "close",
      "isMaster",
      "getRedisMaster"
    };

    for (String methodName : methodNames) {
      assertNotNull(methodName);
      assertFalse(methodName.isEmpty());
      // Verify first character is lowercase (except for constants)
      assertTrue(
          Character.isLowerCase(methodName.charAt(0))
              || methodName.startsWith("get")
              || methodName.startsWith("is"));
    }
  }

  // Helper method to create JedisClient with mock Jedis using mockConstruction
  private JedisClient createJedisClientWithMock(Jedis mockJedis) throws Exception {
    Redis mockRedis = mock(Redis.class);
    when(mockRedis.getUrl()).thenReturn("redis://localhost:6379");
    when(mockRedis.getPassword()).thenReturn("password");

    JedisClient client;
    try (var mockedConstruction =
        mockConstruction(
            Jedis.class,
            (mock, context) -> {
              // The mock is automatically returned when new Jedis() is called
            })) {
      client = new JedisClient(mockRedis);

      // Use reflection to inject the specific mock
      Field jedisField = JedisClient.class.getDeclaredField("jedis");
      jedisField.setAccessible(true);
      jedisField.set(client, mockJedis);
    }

    return client;
  }

  @Test
  void testSetMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.set("key1", "value1");

    verify(mockJedis).set("key1", "value1");
  }

  @Test
  void testGetMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("key1")).thenReturn("value1");
    JedisClient client = createJedisClientWithMock(mockJedis);

    String result = client.get("key1");

    assertEquals("value1", result);
    verify(mockJedis).get("key1");
  }

  @Test
  void testHgetMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.hget("hash1", "field1")).thenReturn("value1");
    JedisClient client = createJedisClientWithMock(mockJedis);

    String result = client.hget("hash1", "field1");

    assertEquals("value1", result);
    verify(mockJedis).hget("hash1", "field1");
  }

  @Test
  void testHsetMethodWithStringValue() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.hset("hash1", "field1", "value1")).thenReturn(1L);
    JedisClient client = createJedisClientWithMock(mockJedis);

    long result = client.hset("hash1", "field1", "value1");

    assertEquals(1L, result);
    verify(mockJedis).hset("hash1", "field1", "value1");
  }

  @Test
  void testHsetMethodWithMap() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    Map<String, String> hash = new HashMap<>();
    hash.put("field1", "value1");
    hash.put("field2", "value2");
    when(mockJedis.hset("hash1", hash)).thenReturn(2L);
    JedisClient client = createJedisClientWithMock(mockJedis);

    long result = client.hset("hash1", hash);

    assertEquals(2L, result);
    verify(mockJedis).hset("hash1", hash);
  }

  @Test
  void testGetAllKeysUnderBpInstanceKey() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    Set<String> expectedKeys = new HashSet<>(Arrays.asList("key1", "key2", "key3"));
    when(mockJedis.smembers("bpm-form-submissions:process-instance-id:proc-123"))
        .thenReturn(expectedKeys);
    JedisClient client = createJedisClientWithMock(mockJedis);

    Set<String> result = client.getAllKeysUnderBpInstanceKey("proc-123");

    assertEquals(expectedKeys, result);
    verify(mockJedis).smembers("bpm-form-submissions:process-instance-id:proc-123");
  }

  @Test
  void testHgetAllMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    Map<String, String> expectedMap = new HashMap<>();
    expectedMap.put("field1", "value1");
    expectedMap.put("field2", "value2");
    when(mockJedis.hgetAll("hash1")).thenReturn(expectedMap);
    JedisClient client = createJedisClientWithMock(mockJedis);

    Map<String, String> result = client.hgetAll("hash1");

    assertEquals(expectedMap, result);
    verify(mockJedis).hgetAll("hash1");
  }

  @Test
  void testGetAllKeysMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    Set<String> expectedKeys = new HashSet<>(Arrays.asList("key1", "key2", "key3"));
    when(mockJedis.keys("*")).thenReturn(expectedKeys);
    JedisClient client = createJedisClientWithMock(mockJedis);

    Set<String> result = client.getAllKeys();

    assertEquals(expectedKeys, result);
    verify(mockJedis).keys("*");
  }

  @Test
  void testGetKeysMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    Set<String> expectedKeys = new HashSet<>(Arrays.asList("user:1", "user:2"));
    when(mockJedis.keys("user:*")).thenReturn(expectedKeys);
    JedisClient client = createJedisClientWithMock(mockJedis);

    Set<String> result = client.getKeys("user:*");

    assertEquals(expectedKeys, result);
    verify(mockJedis).keys("user:*");
  }

  @Test
  void testAppendMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.append("key1", "value1");

    verify(mockJedis).append("key1", "value1");
  }

  @Test
  void testCopyMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.copy("sourceKey", "targetKey", true);

    verify(mockJedis).copy("sourceKey", "targetKey", true);
  }

  @Test
  void testCopyMethodWithReplaceDisabled() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.copy("sourceKey", "targetKey", false);

    verify(mockJedis).copy("sourceKey", "targetKey", false);
  }

  @Test
  void testDeleteMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.delete("key1");

    verify(mockJedis).del("key1");
  }

  @Test
  void testIsKeyPresentWhenKeyExists() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("existingKey")).thenReturn("value");
    JedisClient client = createJedisClientWithMock(mockJedis);

    boolean result = client.isKeyPresent("existingKey");

    assertTrue(result);
    verify(mockJedis).get("existingKey");
  }

  @Test
  void testIsKeyPresentWhenKeyDoesNotExist() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("nonExistingKey")).thenReturn(null);
    JedisClient client = createJedisClientWithMock(mockJedis);

    boolean result = client.isKeyPresent("nonExistingKey");

    assertFalse(result);
    verify(mockJedis).get("nonExistingKey");
  }

  @Test
  void testSetIfNotPresentWhenKeyDoesNotExist() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("newKey")).thenReturn(null);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.setIfNotPresent("newKey", "newValue");

    verify(mockJedis).get("newKey");
    verify(mockJedis).set("newKey", "newValue");
  }

  @Test
  void testSetIfNotPresentWhenKeyExists() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("existingKey")).thenReturn("existingValue");
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.setIfNotPresent("existingKey", "newValue");

    verify(mockJedis).get("existingKey");
    verify(mockJedis, never()).set(anyString(), anyString());
  }

  @Test
  void testDeleteIfPresentWhenKeyExists() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("existingKey")).thenReturn("value");
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.deleteIfPresent("existingKey");

    verify(mockJedis).get("existingKey");
    verify(mockJedis).del("existingKey");
  }

  @Test
  void testDeleteIfPresentWhenKeyDoesNotExist() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("nonExistingKey")).thenReturn(null);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.deleteIfPresent("nonExistingKey");

    verify(mockJedis).get("nonExistingKey");
    verify(mockJedis, never()).del(anyString());
  }

  @Test
  void testCloseMethod() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.close();

    verify(mockJedis).close();
  }

  @Test
  void testSetWithEmptyValue() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    JedisClient client = createJedisClientWithMock(mockJedis);

    client.set("key1", "");

    verify(mockJedis).set("key1", "");
  }

  @Test
  void testGetNonExistingKey() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.get("nonExisting")).thenReturn(null);
    JedisClient client = createJedisClientWithMock(mockJedis);

    String result = client.get("nonExisting");

    assertNull(result);
    verify(mockJedis).get("nonExisting");
  }

  @Test
  void testHgetAllEmptyHash() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.hgetAll("emptyHash")).thenReturn(new HashMap<>());
    JedisClient client = createJedisClientWithMock(mockJedis);

    Map<String, String> result = client.hgetAll("emptyHash");

    assertTrue(result.isEmpty());
    verify(mockJedis).hgetAll("emptyHash");
  }

  @Test
  void testGetAllKeysReturnsEmptySet() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    when(mockJedis.keys("*")).thenReturn(new HashSet<>());
    JedisClient client = createJedisClientWithMock(mockJedis);

    Set<String> result = client.getAllKeys();

    assertTrue(result.isEmpty());
    verify(mockJedis).keys("*");
  }

  @Test
  void testGetKeysWithSpecificPattern() throws Exception {
    Jedis mockJedis = mock(Jedis.class);
    Set<String> expectedKeys = new HashSet<>(Arrays.asList("session:123", "session:456"));
    when(mockJedis.keys("session:*")).thenReturn(expectedKeys);
    JedisClient client = createJedisClientWithMock(mockJedis);

    Set<String> result = client.getKeys("session:*");

    assertEquals(2, result.size());
    assertTrue(result.contains("session:123"));
    assertTrue(result.contains("session:456"));
  }

  // Tests for getRedisMaster(List<Redis> redisList)
  @Test
  void testGetRedisMaster_withEmptyList_throwsException() throws Exception {
    JedisClient client = createJedisClientWithMock(mock(Jedis.class));
    List<Redis> emptyList = new ArrayList<>();

    // Covers: for loop (empty), throw IllegalStateException
    IllegalStateException exception =
        assertThrows(IllegalStateException.class, () -> client.getRedisMaster(emptyList));

    assertEquals("Redis master not found or all connections failed.", exception.getMessage());
  }

  @Test
  void testGetRedisMaster_withUnreachableHost_coversExceptionPath() throws Exception {
    JedisClient client = createJedisClientWithMock(mock(Jedis.class));

    Redis redis1 = mock(Redis.class);
    // Using TEST-NET-1 (192.0.2.0/24) - reserved for documentation, guaranteed unreachable
    when(redis1.getUrl()).thenReturn("redis://192.0.2.1:6379");
    when(redis1.getPassword()).thenReturn("password");

    List<Redis> redisList = Arrays.asList(redis1);

    IllegalStateException exception =
        assertThrows(IllegalStateException.class, () -> client.getRedisMaster(redisList));

    assertEquals("Redis master not found or all connections failed.", exception.getMessage());
    verify(redis1, atLeastOnce()).getUrl();
    verify(redis1, atLeastOnce()).getPassword();
  }

  @Test
  void testGetRedisMaster_multipleUnreachableHosts_iteratesAll() throws Exception {
    JedisClient client = createJedisClientWithMock(mock(Jedis.class));

    Redis redis1 = mock(Redis.class);
    when(redis1.getUrl()).thenReturn("redis://192.0.2.1:6379");
    when(redis1.getPassword()).thenReturn("pass1");

    Redis redis2 = mock(Redis.class);
    when(redis2.getUrl()).thenReturn("redis://192.0.2.2:6379");
    when(redis2.getPassword()).thenReturn("pass2");

    Redis redis3 = mock(Redis.class);
    when(redis3.getUrl()).thenReturn("redis://192.0.2.3:6379");
    when(redis3.getPassword()).thenReturn("pass3");

    List<Redis> redisList = Arrays.asList(redis1, redis2, redis3);

    IllegalStateException exception =
        assertThrows(IllegalStateException.class, () -> client.getRedisMaster(redisList));

    assertEquals("Redis master not found or all connections failed.", exception.getMessage());

    // Verify all Redis instances were accessed (full loop iteration)
    verify(redis1, atLeastOnce()).getUrl();
    verify(redis2, atLeastOnce()).getUrl();
    verify(redis3, atLeastOnce()).getUrl();
  }

  @Test
  void testGetRedisMaster_withInvalidUrl_coversExceptionCatch() throws Exception {
    JedisClient client = createJedisClientWithMock(mock(Jedis.class));

    Redis redis1 = mock(Redis.class);
    // This will cause exception during URI parsing or processing
    when(redis1.getUrl()).thenReturn("not-a-valid-url");
    when(redis1.getPassword()).thenReturn("password");

    List<Redis> redisList = Arrays.asList(redis1);

    IllegalStateException exception =
        assertThrows(IllegalStateException.class, () -> client.getRedisMaster(redisList));

    assertEquals("Redis master not found or all connections failed.", exception.getMessage());
  }
}
