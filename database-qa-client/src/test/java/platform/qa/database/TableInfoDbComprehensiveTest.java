package platform.qa.database;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.WaitConfiguration;

public class TableInfoDbComprehensiveTest {

  private DataSource mockDataSource;
  private Connection mockConnection;
  private Statement mockStatement;
  private PreparedStatement mockPreparedStatement;
  private ResultSet mockResultSet;
  private DatabaseMetaData mockMetaData;
  private TableInfoDb tableInfoDb;

  @BeforeEach
  void setUp() throws SQLException {
    mockDataSource = mock(DataSource.class);
    mockConnection = mock(Connection.class);
    mockStatement = mock(Statement.class);
    mockPreparedStatement = mock(PreparedStatement.class);
    mockResultSet = mock(ResultSet.class);
    mockMetaData = mock(DatabaseMetaData.class);

    when(mockDataSource.getConnection()).thenReturn(mockConnection);
    when(mockConnection.createStatement()).thenReturn(mockStatement);
    when(mockConnection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockConnection.getMetaData()).thenReturn(mockMetaData);
    when(mockMetaData.getDatabaseProductName()).thenReturn("PostgreSQL");
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockPreparedStatement.execute()).thenReturn(true);
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockStatement.execute(anyString())).thenReturn(true);

    tableInfoDb = new TableInfoDb(mockDataSource);
  }

  @Test
  void testGetAllTablesFromRegistryScheme_multipleTables() throws SQLException {
    when(mockResultSet.next()).thenReturn(true, true, true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("table1", "table2", "table3", "table4", "table5");

    List<String> result = tableInfoDb.getAllTablesFromRegistryScheme();

    assertNotNull(result);
    assertEquals(5, result.size());
  }

  @Test
  void testGetAllTablesNamesFromPublicScheme_multipleTables() throws SQLException {
    when(mockResultSet.next()).thenReturn(true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("users", "posts", "comments");

    List<String> result = tableInfoDb.getAllTablesNamesFromPublicScheme();

    assertNotNull(result);
    assertEquals(3, result.size());
    assertTrue(result.contains("users"));
    assertTrue(result.contains("posts"));
    assertTrue(result.contains("comments"));
  }

  @Test
  void testCreateCustomTable_withDifferentTableNames() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(
        () -> {
          tableInfoDb.createCustomTable("users_table");
          tableInfoDb.createCustomTable("posts_table");
          tableInfoDb.createCustomTable("comments_table");
        });
  }

  @Test
  void testDropCustomTable_multipleTables() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(
        () -> {
          tableInfoDb.dropCustomTable("temp_table1");
          tableInfoDb.dropCustomTable("temp_table2");
          tableInfoDb.dropCustomTable("temp_table3");
        });
  }

  @Test
  void testCreateRoleWithPermission_multipleRoles() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(
        () -> {
          tableInfoDb.createRoleWithPermission("role1");
          tableInfoDb.createRoleWithPermission("role2");
          tableInfoDb.createRoleWithPermission("role3");
        });
  }

  @Test
  void testGetAllColumnsForSpecificTables_variousDataTypes() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, true, true, true, false);
    when(mockResultSet.getString(1))
        .thenReturn("id", "name", "created_at", "is_active", "count", "price");
    when(mockResultSet.getString(2))
        .thenReturn("serial", "varchar", "timestamp", "boolean", "bigint", "numeric");

    List<String> tableNames = List.of("products");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals(6, result.get("products").size());
  }

  @Test
  void testGetAllColumnsForSpecificTables_multipleTablesWithColumns() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next())
        .thenReturn(true, true, false)
        .thenReturn(true, false)
        .thenReturn(true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("id", "name", "email", "id", "title", "body");
    when(mockResultSet.getString(2))
        .thenReturn("integer", "varchar", "varchar", "integer", "varchar", "text");

    List<String> tableNames = List.of("users", "posts", "comments");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(3, result.size());
  }

  @Test
  void testGetAllConstraintsForSpecificTables_multipleConstraints() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, true, false);
    when(mockResultSet.getString(1))
        .thenReturn(
            "CHECK (age > 0)",
            "CHECK (age < 150)",
            "CHECK (email ~* '^.+@.+\\..+$')",
            "CHECK (status IN ('active', 'inactive', 'pending'))");

    List<String> tableNames = List.of("users");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals(4, result.get("users").size());
  }

  @Test
  void testGetAllConstraintsForSpecificTables_multipleTablesWithConstraints() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next())
        .thenReturn(true, false)
        .thenReturn(true, true, false)
        .thenReturn(false);
    when(mockResultSet.getString(1))
        .thenReturn("CHECK (id > 0)", "CHECK (price > 0)", "CHECK (quantity >= 0)");

    List<String> tableNames = List.of("users", "products", "orders");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(3, result.size());
  }

  @Test
  void testGetPrimaryKeys_multipleTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("pd_users", "pd_posts", "pd_comments", "pd_likes");
    when(mockResultSet.getString(2)).thenReturn("user_id", "post_id", "comment_id", "like_id");

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    assertEquals(4, result.size());
    assertEquals("user_id", result.get("pd_users"));
    assertEquals("post_id", result.get("pd_posts"));
  }

  @Test
  void testGetPrimaryKeys_singleTableCompositePrimaryKey() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("pd_user_roles", "pd_user_roles");
    when(mockResultSet.getString(2)).thenReturn("user_id", "role_id");

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    assertEquals(1, result.size());
  }

  @Test
  void testConstructor_withCustomWaitConfiguration() {
    WaitConfiguration customConfig =
        WaitConfiguration.newBuilder().setPoolIntervalTimeout(5).setWaitTimeout(10).build();

    TableInfoDb db = new TableInfoDb(mockDataSource);
    db.setWaitConfiguration(customConfig);

    assertNotNull(db);
  }

  @Test
  void testMultipleOperations_consecutively() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("table1");
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(
        () -> {
          tableInfoDb.getAllTablesFromRegistryScheme();
          tableInfoDb.getAllTablesNamesFromPublicScheme();
          tableInfoDb.createCustomTable("test");
          tableInfoDb.dropCustomTable("test");
          tableInfoDb.createRoleWithPermission("test_role");
        });
  }

  @Test
  void testGetAllColumnsForSpecificTables_tenTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("id");
    when(mockResultSet.getString(2)).thenReturn("integer");

    List<String> tableNames =
        List.of(
            "table1", "table2", "table3", "table4", "table5", "table6", "table7", "table8",
            "table9", "table10");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(10, result.size());
  }

  @Test
  void testGetAllConstraintsForSpecificTables_tenTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("CHECK (id > 0)");

    List<String> tableNames =
        List.of(
            "table1", "table2", "table3", "table4", "table5", "table6", "table7", "table8",
            "table9", "table10");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(10, result.size());
  }

  @Test
  void testCreateCustomTable_withLongTableName() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    String longName = "very_long_table_name_with_many_characters_" + "a".repeat(50);
    assertDoesNotThrow(() -> tableInfoDb.createCustomTable(longName));
  }

  @Test
  void testDropCustomTable_withLongTableName() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    String longName = "very_long_table_name_with_many_characters_" + "a".repeat(50);
    assertDoesNotThrow(() -> tableInfoDb.dropCustomTable(longName));
  }

  @Test
  void testCreateRoleWithPermission_withLongRoleName() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    String longRole = "very_long_role_name_" + "b".repeat(100);
    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission(longRole));
  }

  @Test
  void testGetAllTablesFromRegistryScheme_withNumericTableNames() throws SQLException {
    when(mockResultSet.next()).thenReturn(true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("table_001", "table_002", "table_003");

    List<String> result = tableInfoDb.getAllTablesFromRegistryScheme();

    assertNotNull(result);
    assertEquals(3, result.size());
  }

  @Test
  void testGetAllTablesNamesFromPublicScheme_withMixedCaseNames() throws SQLException {
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("UserTable", "PostTable");

    List<String> result = tableInfoDb.getAllTablesNamesFromPublicScheme();

    assertNotNull(result);
    assertEquals(2, result.size());
  }

  @Test
  void testGetPrimaryKeys_noPdTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(false);

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetAllColumnsForSpecificTables_withVeryLongColumnNames() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    String longColumnName = "very_long_column_name_with_many_characters_" + "c".repeat(100);
    when(mockResultSet.getString(1)).thenReturn(longColumnName);
    when(mockResultSet.getString(2)).thenReturn("text");

    List<String> tableNames = List.of("test_table");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertTrue(result.get("test_table").containsKey(longColumnName));
  }

  @Test
  void testGetAllConstraintsForSpecificTables_withComplexRegexConstraints() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1))
        .thenReturn("CHECK (email ~* '^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$')");

    List<String> tableNames = List.of("users");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.get("users").size());
  }

  @Test
  void testWaitConfiguration_veryShortTimeout() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder().setPoolIntervalTimeout(1).setWaitTimeout(1).build();

    tableInfoDb.setWaitConfiguration(config);

    assertNotNull(tableInfoDb);
  }

  @Test
  void testWaitConfiguration_veryLongTimeout() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder().setPoolIntervalTimeout(10).setWaitTimeout(60).build();

    tableInfoDb.setWaitConfiguration(config);

    assertNotNull(tableInfoDb);
  }
}
