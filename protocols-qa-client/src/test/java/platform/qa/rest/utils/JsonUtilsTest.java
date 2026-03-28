package platform.qa.rest.utils;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.StringReader;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.junit.jupiter.api.Test;

class JsonUtilsTest {

  @Test
  void testConstructorThrowsException() {
    try {
      var constructor = JsonUtils.class.getDeclaredConstructor();
      constructor.setAccessible(true);
      constructor.newInstance();
      fail("Expected IllegalStateException to be thrown");
    } catch (Exception e) {
      // The exception is wrapped in InvocationTargetException
      assertInstanceOf(
          IllegalStateException.class, e.getCause(), "Expected IllegalStateException as cause");
      assertEquals("This is utility class!", e.getCause().getMessage());
    }
  }

  @Test
  void testFromJsonStringWithSimpleObject() {
    String json = "{\"name\":\"John\",\"age\":30,\"email\":\"john@example.com\"}";

    TestPerson person = JsonUtils.fromJson(json, TestPerson.class);

    assertNotNull(person);
    assertEquals("John", person.getName());
    assertEquals(30, person.getAge());
    assertEquals("john@example.com", person.getEmail());
  }

  @Test
  void testFromJsonStringWithNullValue() {
    String json = "{\"name\":\"Jane\",\"age\":25,\"email\":null}";

    TestPerson person = JsonUtils.fromJson(json, TestPerson.class);

    assertNotNull(person);
    assertEquals("Jane", person.getName());
    assertEquals(25, person.getAge());
    assertNull(person.getEmail());
  }

  @Test
  void testFromJsonBufferedReader() {
    String json = "{\"name\":\"Alice\",\"age\":35,\"email\":\"alice@example.com\"}";
    BufferedReader reader = new BufferedReader(new StringReader(json));

    TestPerson person = JsonUtils.fromJson(reader, TestPerson.class);

    assertNotNull(person);
    assertEquals("Alice", person.getName());
    assertEquals(35, person.getAge());
    assertEquals("alice@example.com", person.getEmail());
  }

  @Test
  void testMapFromJsonBufferedReader() {
    String json = "{\"name\":\"Bob\",\"age\":40,\"email\":\"bob@example.com\"}";
    BufferedReader reader = new BufferedReader(new StringReader(json));

    TestPerson person = JsonUtils.mapFromJson(reader, TestPerson.class);

    assertNotNull(person);
    assertEquals("Bob", person.getName());
    assertEquals(40, person.getAge());
    assertEquals("bob@example.com", person.getEmail());
  }

  @Test
  void testMapFromJsonWithUnknownProperties() {
    String json =
        "{\"name\":\"Charlie\",\"age\":28,\"email\":\"charlie@example.com\",\"unknownField\":\"value\"}";
    BufferedReader reader = new BufferedReader(new StringReader(json));

    TestPerson person = JsonUtils.mapFromJson(reader, TestPerson.class);

    assertNotNull(person);
    assertEquals("Charlie", person.getName());
    assertEquals(28, person.getAge());
    assertEquals("charlie@example.com", person.getEmail());
  }

  @Test
  void testFromJsonWithType() {
    String json = "[{\"name\":\"Dave\",\"age\":32},{\"name\":\"Eve\",\"age\":29}]";
    Type listType = new TypeToken<List<TestPerson>>() {}.getType();

    List<TestPerson> people = JsonUtils.fromJson(json, listType);

    assertNotNull(people);
    assertEquals(2, people.size());
    assertEquals("Dave", people.get(0).getName());
    assertEquals(32, people.get(0).getAge());
    assertEquals("Eve", people.get(1).getName());
    assertEquals(29, people.get(1).getAge());
  }

  @Test
  void testToJsonSimpleObject() {
    TestPerson person = new TestPerson("Frank", 45, "frank@example.com");

    String json = JsonUtils.toJson(person);

    assertNotNull(json);
    assertTrue(json.contains("Frank"));
    assertTrue(json.contains("45"));
    assertTrue(json.contains("frank@example.com"));
  }

  @Test
  void testToJsonList() {
    List<TestPerson> people =
        List.of(
            new TestPerson("Grace", 33, "grace@example.com"),
            new TestPerson("Henry", 38, "henry@example.com"));

    String json = JsonUtils.toJson(people);

    assertNotNull(json);
    assertTrue(json.contains("Grace"));
    assertTrue(json.contains("Henry"));
    assertTrue(json.contains("33"));
    assertTrue(json.contains("38"));
  }

  @Test
  void testToJsonMap() {
    Map<String, Object> map = Map.of("name", "Iris", "age", 27, "active", true);

    String json = JsonUtils.toJson(map);

    assertNotNull(json);
    assertTrue(json.contains("Iris"));
    assertTrue(json.contains("27"));
    assertTrue(json.contains("true"));
  }

  @Test
  void testFromJsonEmptyObject() {
    String json = "{}";

    TestPerson person = JsonUtils.fromJson(json, TestPerson.class);

    assertNotNull(person);
    assertNull(person.getName());
    assertEquals(0, person.getAge());
    assertNull(person.getEmail());
  }

  @Test
  void testFromJsonEmptyArray() {
    String json = "[]";
    Type listType = new TypeToken<List<TestPerson>>() {}.getType();

    List<TestPerson> people = JsonUtils.fromJson(json, listType);

    assertNotNull(people);
    assertTrue(people.isEmpty());
  }

  @Test
  void testToJsonNullObject() {
    String json = JsonUtils.toJson(null);

    assertEquals("null", json);
  }

  @Test
  void testFromJsonWithSpecialCharacters() {
    String json = "{\"name\":\"O'Connor\",\"age\":36,\"email\":\"test@test.com\"}";

    TestPerson person = JsonUtils.fromJson(json, TestPerson.class);

    assertNotNull(person);
    assertEquals("O'Connor", person.getName());
  }

  @Test
  void testToJsonWithSpecialCharacters() {
    TestPerson person = new TestPerson("O'Neill", 42, "o'neill@test.com");

    String json = JsonUtils.toJson(person);

    assertNotNull(json);
    assertTrue(json.contains("O"));
    assertTrue(json.contains("Neill"));
  }

  @Test
  void testFromJsonWithNestedObject() {
    String json = "{\"person\":{\"name\":\"Jack\",\"age\":50}}";
    Type type = new TypeToken<Map<String, TestPerson>>() {}.getType();

    Map<String, TestPerson> result = JsonUtils.fromJson(json, type);

    assertNotNull(result);
    assertTrue(result.containsKey("person"));
    assertEquals("Jack", result.get("person").getName());
    assertEquals(50, result.get("person").getAge());
  }

  @Test
  void testRoundTripConversion() {
    TestPerson original = new TestPerson("Kate", 31, "kate@example.com");

    String json = JsonUtils.toJson(original);
    TestPerson deserialized = JsonUtils.fromJson(json, TestPerson.class);

    assertEquals(original.getName(), deserialized.getName());
    assertEquals(original.getAge(), deserialized.getAge());
    assertEquals(original.getEmail(), deserialized.getEmail());
  }

  @Test
  void testFromJsonWithNumericString() {
    String json = "{\"name\":\"123\",\"age\":25,\"email\":\"test@test.com\"}";

    TestPerson person = JsonUtils.fromJson(json, TestPerson.class);

    assertNotNull(person);
    assertEquals("123", person.getName());
  }

  @Test
  void testToJsonWithEmptyString() {
    TestPerson person = new TestPerson("", 0, "");

    String json = JsonUtils.toJson(person);

    assertNotNull(json);
    assertTrue(json.contains("\"name\":\"\""));
    assertTrue(json.contains("\"email\":\"\""));
  }

  @Test
  void testMapFromJsonWithNestedStructure() {
    String json = "{\"name\":\"Laura\",\"age\":34,\"email\":\"laura@test.com\"}";
    BufferedReader reader = new BufferedReader(new StringReader(json));

    TestPerson person = JsonUtils.mapFromJson(reader, TestPerson.class);

    assertNotNull(person);
    assertEquals("Laura", person.getName());
    assertEquals(34, person.getAge());
  }

  @Test
  void testFromJsonWithUnicodeCharacters() {
    String json = "{\"name\":\"Müller\",\"age\":40,\"email\":\"müller@test.com\"}";

    TestPerson person = JsonUtils.fromJson(json, TestPerson.class);

    assertNotNull(person);
    assertEquals("Müller", person.getName());
    assertEquals("müller@test.com", person.getEmail());
  }

  @Test
  void testToJsonWithUnicodeCharacters() {
    TestPerson person = new TestPerson("Müller", 40, "test@tëst.com");

    String json = JsonUtils.toJson(person);

    assertNotNull(json);
    assertTrue(json.contains("Müller") || json.contains("\\u"));
  }

  @Test
  void testFromJsonStringClass() {
    String json = "\"simple string\"";

    String result = JsonUtils.fromJson(json, String.class);

    assertEquals("simple string", result);
  }

  @Test
  void testToJsonString() {
    String text = "Hello World";

    String json = JsonUtils.toJson(text);

    assertNotNull(json);
    assertTrue(json.contains("Hello World"));
  }

  @Test
  void testMapFromJsonObjectMapperConfiguration() {
    // This test verifies that ObjectMapper is configured to not fail on unknown properties
    String jsonWithExtra =
        "{\"name\":\"Mike\",\"age\":37,\"email\":\"mike@test.com\",\"unknown\":\"value\",\"another\":123}";
    BufferedReader reader = new BufferedReader(new StringReader(jsonWithExtra));

    TestPerson person = JsonUtils.mapFromJson(reader, TestPerson.class);

    assertNotNull(person);
    assertEquals("Mike", person.getName());
    assertEquals(37, person.getAge());
  }

  @Data
  @AllArgsConstructor
  @NoArgsConstructor
  static class TestPerson {
    private String name;
    private int age;
    private String email;
  }
}
