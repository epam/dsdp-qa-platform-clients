package platform.qa.database;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Db;
import platform.qa.entities.User;

public class DataSourceInitializerTest {

  private Db mockDb;
  private User mockUser;

  @BeforeEach
  void setUp() {
    mockDb = mock(Db.class);
    mockUser = mock(User.class);
  }

  @Test
  void testConstructor_throwsException() {
    var exception =
        assertThrows(
            Exception.class,
            () -> {
              var constructor = DataSourceInitializer.class.getDeclaredConstructor();
              constructor.setAccessible(true);
              constructor.newInstance();
            });

    // The IllegalStateException is wrapped in InvocationTargetException
    assertTrue(
        exception instanceof java.lang.reflect.InvocationTargetException
            || exception instanceof IllegalStateException);
  }

  @Test
  void testGetSource_withDbAndSchema() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "testschema");

    assertNotNull(result);
    verify(mockDb, times(1)).getUrl();
    verify(mockDb, times(1)).getUser();
    verify(mockDb, times(1)).getPassword();
  }

  @Test
  void testGetSource_withDbAndSchema_multipleSchemas() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result1 = DataSourceInitializer.getSource(mockDb, "schema1");
    DataSource result2 = DataSourceInitializer.getSource(mockDb, "schema2");

    assertNotNull(result1);
    assertNotNull(result2);
  }

  @Test
  void testGetSource_withUserAndSchema() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockUser.getLogin()).thenReturn("userlogin");
    when(mockUser.getPassword()).thenReturn("userpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, mockUser, "testschema");

    assertNotNull(result);
    verify(mockDb, times(1)).getUrl();
    verify(mockUser, times(1)).getLogin();
    verify(mockUser, times(1)).getPassword();
  }

  @Test
  void testGetSource_withUserAndSchema_multipleUsers() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");

    User user1 = mock(User.class);
    when(user1.getLogin()).thenReturn("user1");
    when(user1.getPassword()).thenReturn("pass1");

    User user2 = mock(User.class);
    when(user2.getLogin()).thenReturn("user2");
    when(user2.getPassword()).thenReturn("pass2");

    DataSource result1 = DataSourceInitializer.getSource(mockDb, user1, "schema1");
    DataSource result2 = DataSourceInitializer.getSource(mockDb, user2, "schema2");

    assertNotNull(result1);
    assertNotNull(result2);
  }

  @Test
  void testGetSource_withEmptySchema() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withDifferentDatabaseUrls() {
    Db db1 = mock(Db.class);
    when(db1.getUrl()).thenReturn("jdbc:postgresql://server1:5432/db1");
    when(db1.getUser()).thenReturn("user1");
    when(db1.getPassword()).thenReturn("pass1");

    Db db2 = mock(Db.class);
    when(db2.getUrl()).thenReturn("jdbc:postgresql://server2:5432/db2");
    when(db2.getUser()).thenReturn("user2");
    when(db2.getPassword()).thenReturn("pass2");

    DataSource result1 = DataSourceInitializer.getSource(db1, "schema1");
    DataSource result2 = DataSourceInitializer.getSource(db2, "schema2");

    assertNotNull(result1);
    assertNotNull(result2);
  }

  @Test
  void testGetSource_withSpecialCharactersInCredentials() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("user@domain");
    when(mockDb.getPassword()).thenReturn("p@$$w0rd!");

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withLongSchemaName() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    String longSchema = "very_long_schema_name_with_many_characters_" + "a".repeat(100);
    DataSource result = DataSourceInitializer.getSource(mockDb, longSchema);

    assertNotNull(result);
  }

  @Test
  void testGetSource_withSchemaWithSpecialChars() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema_with_underscore");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withNullPassword() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn(null);

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withEmptyPassword() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("");

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withUserHavingSpecialChars() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockUser.getLogin()).thenReturn("user-with-dash");
    when(mockUser.getPassword()).thenReturn("password");

    DataSource result = DataSourceInitializer.getSource(mockDb, mockUser, "schema");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withDifferentPorts() {
    Db db1 = mock(Db.class);
    when(db1.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(db1.getUser()).thenReturn("user");
    when(db1.getPassword()).thenReturn("pass");

    Db db2 = mock(Db.class);
    when(db2.getUrl()).thenReturn("jdbc:postgresql://localhost:5433/");
    when(db2.getUser()).thenReturn("user");
    when(db2.getPassword()).thenReturn("pass");

    DataSource result1 = DataSourceInitializer.getSource(db1, "schema");
    DataSource result2 = DataSourceInitializer.getSource(db2, "schema");

    assertNotNull(result1);
    assertNotNull(result2);
  }

  @Test
  void testGetSource_cacheableAnnotation() throws Exception {
    // Verify @Cacheable annotation exists
    var method = DataSourceInitializer.class.getMethod("getSource", Db.class, String.class);
    assertNotNull(method.getAnnotation(com.jcabi.aspects.Cacheable.class));
  }

  @Test
  void testGetSource_withUserCacheableAnnotation() throws Exception {
    // Verify @Cacheable annotation exists on second method
    var method =
        DataSourceInitializer.class.getMethod("getSource", Db.class, User.class, String.class);
    assertNotNull(method.getAnnotation(com.jcabi.aspects.Cacheable.class));
  }

  @Test
  void testGetSource_consecutiveCalls() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    for (int i = 0; i < 10; i++) {
      DataSource result = DataSourceInitializer.getSource(mockDb, "schema" + i);
      assertNotNull(result);
    }
  }

  @Test
  void testGetSource_withUserConsecutiveCalls() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockUser.getLogin()).thenReturn("user");
    when(mockUser.getPassword()).thenReturn("pass");

    for (int i = 0; i < 10; i++) {
      DataSource result = DataSourceInitializer.getSource(mockDb, mockUser, "schema" + i);
      assertNotNull(result);
    }
  }

  @Test
  void testGetSource_withNumericSchema() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "12345");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withMixedCaseUsername() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://localhost:5432/");
    when(mockDb.getUser()).thenReturn("TestUser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withIPv4Address() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://192.168.1.100:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema");

    assertNotNull(result);
  }

  @Test
  void testGetSource_withDomainName() {
    when(mockDb.getUrl()).thenReturn("jdbc:postgresql://db.example.com:5432/");
    when(mockDb.getUser()).thenReturn("testuser");
    when(mockDb.getPassword()).thenReturn("testpass");

    DataSource result = DataSourceInitializer.getSource(mockDb, "schema");

    assertNotNull(result);
  }
}
