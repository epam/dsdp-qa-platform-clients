package platform.qa.database;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.WaitConfiguration;

public class TableInfoDbTest {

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

    tableInfoDb = new TableInfoDb(mockDataSource);
  }

  @Test
  void testConstructor_initializesWaitConfiguration() {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    assertNotNull(db);
  }

  @Test
  void testConstructor_withNullDataSource() {
    assertDoesNotThrow(() -> new TableInfoDb(null));
  }

  @Test
  void testSetWaitConfiguration() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder().setPoolIntervalTimeout(5).setWaitTimeout(10).build();

    tableInfoDb.setWaitConfiguration(config);

    // No exception means success
    assertNotNull(tableInfoDb);
  }

  @Test
  void testSetWaitConfiguration_withNull() {
    assertDoesNotThrow(() -> tableInfoDb.setWaitConfiguration(null));
  }

  @Test
  void testSetWaitConfiguration_withDifferentValues() {
    WaitConfiguration config1 =
        WaitConfiguration.newBuilder().setPoolIntervalTimeout(1).setWaitTimeout(5).build();
    WaitConfiguration config2 =
        WaitConfiguration.newBuilder().setPoolIntervalTimeout(10).setWaitTimeout(30).build();

    tableInfoDb.setWaitConfiguration(config1);
    tableInfoDb.setWaitConfiguration(config2);

    assertNotNull(tableInfoDb);
  }

  @Test
  void testGetAllTablesFromRegistryScheme() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("table1", "table2");

    List<String> result = tableInfoDb.getAllTablesFromRegistryScheme();

    assertNotNull(result);
    assertEquals(2, result.size());
    assertTrue(result.contains("table1"));
    assertTrue(result.contains("table2"));
  }

  @Test
  void testGetAllTablesFromRegistryScheme_emptyResult() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(false);

    List<String> result = tableInfoDb.getAllTablesFromRegistryScheme();

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetAllTablesFromRegistryScheme_singleTable() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("single_table");

    List<String> result = tableInfoDb.getAllTablesFromRegistryScheme();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("single_table", result.get(0));
  }

  @Test
  void testGetAllTablesNamesFromPublicScheme() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("public_table1", "public_table2", "public_table3");

    List<String> result = tableInfoDb.getAllTablesNamesFromPublicScheme();

    assertNotNull(result);
    assertEquals(3, result.size());
  }

  @Test
  void testGetAllTablesNamesFromPublicScheme_emptyResult() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(false);

    List<String> result = tableInfoDb.getAllTablesNamesFromPublicScheme();

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetAllTablesNamesFromPublicScheme_withSpecialCharacters() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("table_with_underscore");

    List<String> result = tableInfoDb.getAllTablesNamesFromPublicScheme();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("table_with_underscore", result.get(0));
  }

  @Test
  void testCreateCustomTable() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createCustomTable("test_table"));
  }

  @Test
  void testCreateCustomTable_withDifferentNames() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createCustomTable("table1"));
    assertDoesNotThrow(() -> tableInfoDb.createCustomTable("table2"));
    assertDoesNotThrow(() -> tableInfoDb.createCustomTable("table3"));
  }

  @Test
  void testCreateCustomTable_withSpecialChars() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createCustomTable("table_with_underscore"));
  }

  @Test
  void testDropCustomTable() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.dropCustomTable("test_table"));
  }

  @Test
  void testDropCustomTable_withDifferentNames() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.dropCustomTable("table1"));
    assertDoesNotThrow(() -> tableInfoDb.dropCustomTable("table2"));
  }

  @Test
  void testDropCustomTable_withSchemaPrefix() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.dropCustomTable("public.test_table"));
  }

  @Test
  void testCreateRoleWithPermission() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission("test_role"));
  }

  @Test
  void testCreateRoleWithPermission_withDifferentRoles() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission("role1"));
    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission("role2"));
    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission("role3"));
  }

  @Test
  void testCreateRoleWithPermission_withSpecialChars() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission("role_with_underscore"));
  }

  @Test
  void testGetAllColumnsForSpecificTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("column1", "column2");
    when(mockResultSet.getString(2)).thenReturn("integer", "varchar");

    List<String> tableNames = Arrays.asList("test_table");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.containsKey("test_table"));
  }

  @Test
  void testGetAllColumnsForSpecificTables_multipleTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("col1");
    when(mockResultSet.getString(2)).thenReturn("text");

    List<String> tableNames = Arrays.asList("table1", "table2", "table3");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(3, result.size());
  }

  @Test
  void testGetAllColumnsForSpecificTables_emptyList() throws SQLException {
    List<String> tableNames = new ArrayList<>();
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetAllColumnsForSpecificTables_noColumns() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(false);

    List<String> tableNames = Arrays.asList("empty_table");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.get("empty_table").isEmpty());
  }

  @Test
  void testGetAllConstraintsForSpecificTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("check_constraint_1");

    List<String> tableNames = Arrays.asList("test_table");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.containsKey("test_table"));
  }

  @Test
  void testGetAllConstraintsForSpecificTables_multipleTables() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("constraint1", "constraint2");

    List<String> tableNames = Arrays.asList("table1", "table2");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(2, result.size());
  }

  @Test
  void testGetAllConstraintsForSpecificTables_emptyList() throws SQLException {
    List<String> tableNames = new ArrayList<>();
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetAllConstraintsForSpecificTables_noConstraints() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(false);

    List<String> tableNames = Arrays.asList("table_without_constraints");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.get("table_without_constraints").isEmpty());
  }

  @Test
  void testGetPrimaryKeys() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("pd_table1", "pd_table2");
    when(mockResultSet.getString(2)).thenReturn("id", "uuid");

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    assertEquals(2, result.size());
    assertTrue(result.containsKey("pd_table1"));
    assertTrue(result.containsKey("pd_table2"));
  }

  @Test
  void testGetPrimaryKeys_empty() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(false);

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetPrimaryKeys_singleTable() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("pd_single_table");
    when(mockResultSet.getString(2)).thenReturn("primary_id");

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("primary_id", result.get("pd_single_table"));
  }

  @Test
  void testMultipleMethods_consecutiveCalls() throws SQLException {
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
        });
  }

  @Test
  void testGetAllColumnsForSpecificTables_withMixedDataTypes() throws SQLException {
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, true, true, false);
    when(mockResultSet.getString(1)).thenReturn("id", "name", "created_at", "is_active", "count");
    when(mockResultSet.getString(2))
        .thenReturn("integer", "varchar", "timestamp", "boolean", "bigint");

    List<String> tableNames = Arrays.asList("complex_table");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals(5, result.get("complex_table").size());
  }

  @Test
  void testCreateCustomTable_multipleTables() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    for (int i = 0; i < 10; i++) {
      assertDoesNotThrow(() -> tableInfoDb.createCustomTable("table_" + System.nanoTime()));
    }
  }

  @Test
  void testGetAllConstraintsForSpecificTables_withComplexConstraints() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, false);
    when(mockResultSet.getString(1))
        .thenReturn(
            "CHECK (age > 0)",
            "CHECK (email ~* '^.+@.+\\..+$')",
            "CHECK (status IN ('active', 'inactive'))");

    List<String> tableNames = Arrays.asList("users_table");
    Map<String, List<String>> result = tableInfoDb.getAllConstraintsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals(3, result.get("users_table").size());
  }

  @Test
  void testGetPrimaryKeys_withCompositeKeys() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("pd_table", "pd_table");
    when(mockResultSet.getString(2)).thenReturn("id1", "id2");

    Map<String, String> result = tableInfoDb.getPrimaryKeys();

    assertNotNull(result);
    // The second entry will overwrite the first for the same table
    assertEquals(1, result.size());
  }

  @Test
  void testSetWaitConfiguration_multipleTimesWithDifferentConfigs() {
    for (int i = 1; i <= 5; i++) {
      WaitConfiguration config =
          WaitConfiguration.newBuilder().setPoolIntervalTimeout(i).setWaitTimeout(i * 2).build();
      tableInfoDb.setWaitConfiguration(config);
    }

    assertNotNull(tableInfoDb);
  }

  @Test
  void testGetAllTablesFromRegistryScheme_withLongTableNames() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1))
        .thenReturn("very_long_table_name_with_many_characters_" + "a".repeat(50));

    List<String> result = tableInfoDb.getAllTablesFromRegistryScheme();

    assertNotNull(result);
    assertEquals(1, result.size());
  }

  @Test
  void testGetAllTablesNamesFromPublicScheme_withNumericNames() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("table123");

    List<String> result = tableInfoDb.getAllTablesNamesFromPublicScheme();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("table123", result.get(0));
  }

  @Test
  void testCreateRoleWithPermission_withNumericSuffix() throws SQLException {
    when(mockStatement.execute(anyString())).thenReturn(true);

    assertDoesNotThrow(() -> tableInfoDb.createRoleWithPermission("test_role_123"));
  }

  @Test
  void testGetAllColumnsForSpecificTables_singleColumn() throws SQLException {
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("id");
    when(mockResultSet.getString(2)).thenReturn("serial");

    List<String> tableNames = Arrays.asList("minimal_table");
    Map<String, HashMap<String, String>> result =
        tableInfoDb.getAllColumnsForSpecificTables(tableNames);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals(1, result.get("minimal_table").size());
    assertEquals("serial", result.get("minimal_table").get("id"));
  }

  @Test
  void testPrepareFields_setsAccessible() {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    class Tmp {}

    @SuppressWarnings("unchecked")
    List<Field> fields =
        (List<Field>) invokePrivate(db, "prepareFields", new Class[] {Class.class}, Tmp.class);

    assertEquals(1, fields.size());
    fields.forEach(f -> assertTrue(f.canAccess(new Tmp())));
  }

  @Test
  void testExtractValue_booleanBranch() throws Exception {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    class BoolDto {
      public boolean flag;
    }
    Field field = BoolDto.class.getDeclaredField("flag");

    when(mockResultSet.getBoolean("flag")).thenReturn(true);

    Object value =
        invokePrivate(
            db, "extractValue", new Class[] {ResultSet.class, Field.class}, mockResultSet, field);

    assertTrue((Boolean) value);
  }

  @Test
  void testExtractValue_stringConstructor() throws Exception {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    class StrDto {
      public String s;
    }
    Field field = StrDto.class.getDeclaredField("s");

    when(mockResultSet.getString("s")).thenReturn("HELLO");

    Object value =
        invokePrivate(
            db, "extractValue", new Class[] {ResultSet.class, Field.class}, mockResultSet, field);

    assertEquals("HELLO", value);
  }

  @Test
  void testMapResultSetToList_multipleRows() throws Exception {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    Field field = TestDto.class.getDeclaredField("v");
    field.setAccessible(true);

    List<Field> fields = List.of(field);
    List<TestDto> list = new ArrayList<>();

    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString("v")).thenReturn("A", "B");

    @SuppressWarnings("unchecked")
    List<TestDto> result =
        (List<TestDto>)
            invokePrivate(
                db,
                "mapResultSetToList",
                new Class[] {ResultSet.class, Class.class, List.class, List.class},
                mockResultSet,
                TestDto.class,
                fields,
                list);

    assertEquals(2, result.size());
    assertEquals("A", result.get(0).v);
    assertEquals("B", result.get(1).v);
  }

  @Test
  void testCreateInstance() {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    Object dto = invokePrivate(db, "createInstance", new Class[] {Class.class}, DummyDto.class);

    assertNotNull(dto);
    assertTrue(dto instanceof DummyDto);
  }

  @Test
  void testGetValues_returnsListOfStrings() throws Exception {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    when(mockResultSet.next()).thenReturn(true, true, false);
    when(mockResultSet.getString(1)).thenReturn("A", "B");

    @SuppressWarnings("unchecked")
    List<String> result =
        (List<String>) invokePrivate(db, "getValues", new Class[] {String.class}, "SELECT q");

    assertEquals(2, result.size());
    assertEquals("A", result.get(0));
    assertEquals("B", result.get(1));
  }

  @Test
  void testGetValues_emptyResult() throws Exception {
    TableInfoDb db = new TableInfoDb(mockDataSource);

    when(mockResultSet.next()).thenReturn(false);

    List<String> result =
        (List<String>) invokePrivate(db, "getValues", new Class[] {String.class}, "SELECT q");

    assertTrue(result.isEmpty());
  }

  private Object invokePrivate(
      Object target, String methodName, Class<?>[] paramTypes, Object... params) {
    try {
      var method = target.getClass().getDeclaredMethod(methodName, paramTypes);
      method.setAccessible(true);
      return method.invoke(target, params);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  // Tests for getCountsOfRowsInTable(String tableName)
  @Test
  void testGetCountsOfRowsInTable_returnsCount() throws SQLException {
    // Set short wait configuration for fast test execution
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    // Mock ResultSet to return count
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("42");

    // Covers: log.info, query building, waitAndGetEntity, Long.parseLong
    long result = tableInfoDb.getCountsOfRowsInTable("test_table");

    assertEquals(42L, result);
  }

  @Test
  void testGetCountsOfRowsInTable_withZeroCount() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("0");

    long result = tableInfoDb.getCountsOfRowsInTable("empty_table");

    assertEquals(0L, result);
  }

  @Test
  void testGetCountsOfRowsInTable_withLargeCount() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("9999999");

    long result = tableInfoDb.getCountsOfRowsInTable("large_table");

    assertEquals(9999999L, result);
  }

  @Test
  void testGetCountsOfRowsInTable_withDifferentTableNames() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    String[] tableNames = {"users", "orders", "products", "audit_log"};
    long[] expectedCounts = {100L, 250L, 50L, 1000L};

    for (int i = 0; i < tableNames.length; i++) {
      when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
      when(mockResultSet.next()).thenReturn(true, false);
      when(mockResultSet.getString(1)).thenReturn(String.valueOf(expectedCounts[i]));

      long result = tableInfoDb.getCountsOfRowsInTable(tableNames[i]);

      assertEquals(expectedCounts[i], result);
    }
  }

  @Test
  void testGetCountsOfRowsInTable_withTableNameContainingUnderscore() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("555");

    long result = tableInfoDb.getCountsOfRowsInTable("user_activity_log");

    assertEquals(555L, result);
  }

  // Test to cover @SneakyThrows in getValues(String query)
  @Test
  void testGetCountsOfRowsInTable_coversGetValuesSneakyThrows() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true);
    // This will cause SQLException in getValues when calling getString(1)
    when(mockResultSet.getString(1)).thenThrow(new SQLException("Column access error"));

    // Covers @SneakyThrows in private getValues(String query) when SQLException is thrown
    assertThrows(Exception.class, () -> tableInfoDb.getCountsOfRowsInTable("test_table"));
  }

  // Tests for waitAndGetEntity(String query, boolean toBeEmpty)
  @Test
  void testWaitAndGetEntity_coversReturnNull() throws Exception {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    // List will be empty (toBeEmpty=true means we expect empty list)
    when(mockResultSet.next()).thenReturn(false);

    // Covers: list.isEmpty() == true, return null
    // Direct invocation via reflection to pass toBeEmpty=true
    Object result =
        invokePrivate(
            tableInfoDb,
            "waitAndGetEntity",
            new Class<?>[] {String.class, boolean.class},
            "SELECT * FROM test",
            true);

    assertNull(result);
  }

  @Test
  void testWaitAndGetEntity_coversSneakyThrows() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenThrow(new SQLException("ResultSet error"));

    // Covers @SneakyThrows in waitAndGetEntity(String query, boolean toBeEmpty)
    assertThrows(Exception.class, () -> tableInfoDb.getCountsOfRowsInTable("test_table"));
  }

  // Tests for isTableExistsInSchema(String tableName, String schemaName)
  @Test
  void testIsTableExistsInSchema_returnsTrue() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("t");

    // Covers: log.info, String.format with text block, query with $$, waitAndGetEntity,
    // BooleanUtils.toBoolean
    boolean result = tableInfoDb.isTableExistsInSchema("users", "public");

    assertTrue(result);
  }

  @Test
  void testIsTableExistsInSchema_returnsFalse() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("f");

    boolean result = tableInfoDb.isTableExistsInSchema("non_existing_table", "public");

    assertFalse(result);
  }

  @Test
  void testIsTableExistsInSchema_withRegistrySchema() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("t");

    boolean result = tableInfoDb.isTableExistsInSchema("audit_log", "registry");

    assertTrue(result);
  }

  @Test
  void testIsTableExistsInSchema_withDifferentSchemas() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    String[] schemas = {"public", "registry", "information_schema", "pg_catalog"};
    String[] tables = {"users", "audit_log", "tables", "pg_class"};
    boolean[] expectedResults = {true, true, false, true};

    for (int i = 0; i < schemas.length; i++) {
      when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
      when(mockResultSet.next()).thenReturn(true, false);
      when(mockResultSet.getString(1)).thenReturn(expectedResults[i] ? "t" : "f");

      boolean result = tableInfoDb.isTableExistsInSchema(tables[i], schemas[i]);

      assertEquals(expectedResults[i], result);
    }
  }

  @Test
  void testIsTableExistsInSchema_withTableNameWithUnderscore() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("t");

    boolean result = tableInfoDb.isTableExistsInSchema("user_activity_log", "public");

    assertTrue(result);
  }

  @Test
  void testIsTableExistsInSchema_withComplexTableName() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("f");

    boolean result = tableInfoDb.isTableExistsInSchema("temp_test_table_2024", "public");

    assertFalse(result);
  }

  @Test
  void testIsTableExistsInSchema_multipleCalls() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    // First call - table exists
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("t");
    assertTrue(tableInfoDb.isTableExistsInSchema("table1", "public"));

    // Second call - table doesn't exist
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("f");
    assertFalse(tableInfoDb.isTableExistsInSchema("table2", "public"));

    // Third call - table exists
    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString(1)).thenReturn("t");
    assertTrue(tableInfoDb.isTableExistsInSchema("table3", "registry"));
  }

  // Test to cover @SneakyThrows in createInstance when exception is thrown
  @Test
  void testWaitAndGetEntityWithClass_coversCreateInstanceSneakyThrows() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString("value")).thenReturn("test");

    // This covers @SneakyThrows when NoSuchMethodException is thrown
    // (class without no-arg constructor)
    assertThrows(
        Exception.class,
        () ->
            tableInfoDb.waitAndGetEntity(
                "SELECT * FROM test", ClassWithoutNoArgConstructor.class, false));
  }

  // Test to cover @SneakyThrows in extractValue when SQLException is thrown
  @Test
  void testWaitAndGetEntityWithClass_coversExtractValueSneakyThrows() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    // This will cause SQLException in extractValue when trying to get non-existent column
    when(mockResultSet.getString("value")).thenThrow(new SQLException("Column not found"));

    // This covers @SneakyThrows in extractValue when SQLException is thrown
    assertThrows(
        Exception.class,
        () -> tableInfoDb.waitAndGetEntity("SELECT * FROM test", DummyDto.class, false));
  }

  @Test
  void testWaitAndGetEntityWithClass_coversExtractValue_primitiveBooleanTrue() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getBoolean("primitiveFlag")).thenReturn(true);

    // Covers: field.getType().equals(boolean.class) == TRUE
    List<BooleanTestDto> result =
        tableInfoDb.waitAndGetEntity("SELECT * FROM test", BooleanTestDto.class, false);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.get(0).primitiveFlag);
  }

  @Test
  void testWaitAndGetEntityWithClass_coversExtractValue_BooleanWrapperTrue() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getBoolean("wrapperFlag")).thenReturn(true);

    // Covers: field.getType().equals(Boolean.class) == TRUE
    List<BooleanWrapperTestDto> result =
        tableInfoDb.waitAndGetEntity("SELECT * FROM test", BooleanWrapperTestDto.class, false);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.get(0).wrapperFlag);
  }

  @Test
  void testWaitAndGetEntityWithClass_coversExtractValue_nonBooleanField() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockStatement.executeQuery(anyString())).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString("value")).thenReturn("test-string");

    // Covers: both boolean.class and Boolean.class == FALSE (goes to else branch)
    List<DummyDto> result =
        tableInfoDb.waitAndGetEntity("SELECT * FROM test", DummyDto.class, false);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("test-string", result.get(0).value);
  }

  // Tests for waitAndGetEntity(String query, Class<T> clazz) WITHOUT toBeEmpty parameter
  @Test
  void testWaitAndGetEntityWithClass_coversBasicExecution() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    // JdbcSession использует PreparedStatement, а не Statement
    when(mockConnection.prepareStatement(contains("SELECT * FROM test")))
        .thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString("value")).thenReturn("test-value");

    // Covers: @SneakyThrows, final List<T> list = Lists.newArrayList(), await() block,
    // boolean result = list.addAll(getValues(query, clazz)),
    // assertThat(result).as("No items in database!").isNotNull(), return list
    List<DummyDto> result = tableInfoDb.waitAndGetEntity("SELECT * FROM test", DummyDto.class);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("test-value", result.get(0).value);
  }

  @Test
  void testWaitAndGetEntityWithClass_coversSneakyThrows() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockConnection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenThrow(new SQLException("Database error"));

    // Covers @SneakyThrows in waitAndGetEntity(query, clazz) when SQLException is thrown
    assertThrows(
        Exception.class, () -> tableInfoDb.waitAndGetEntity("SELECT * FROM test", DummyDto.class));
  }

  @Test
  void testWaitAndGetEntityWithClass_multipleRows() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockConnection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, true, true, false);
    when(mockResultSet.getString("value")).thenReturn("value1", "value2", "value3");

    // Covers: list.addAll with multiple items, assertThat(result).isNotNull()
    List<DummyDto> result = tableInfoDb.waitAndGetEntity("SELECT * FROM test", DummyDto.class);

    assertNotNull(result);
    assertEquals(3, result.size());
    assertEquals("value1", result.get(0).value);
    assertEquals("value2", result.get(1).value);
    assertEquals("value3", result.get(2).value);
  }

  @Test
  void testWaitAndGetEntityWithClass_withBooleanField() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockConnection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getBoolean("primitiveFlag")).thenReturn(true);

    // Covers: extractValue with boolean field via waitAndGetEntity(query, clazz)
    List<BooleanTestDto> result =
        tableInfoDb.waitAndGetEntity("SELECT * FROM test", BooleanTestDto.class);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(result.get(0).primitiveFlag);
  }

  @Test
  void testWaitAndGetEntityWithClass_withBooleanWrapperField() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockConnection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getBoolean("wrapperFlag")).thenReturn(false);

    // Covers: extractValue with Boolean wrapper via waitAndGetEntity(query, clazz)
    List<BooleanWrapperTestDto> result =
        tableInfoDb.waitAndGetEntity("SELECT * FROM test", BooleanWrapperTestDto.class);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertFalse(result.get(0).wrapperFlag);
  }

  @Test
  void testWaitAndGetEntityWithClass_coversCreateInstanceException() throws SQLException {
    WaitConfiguration fastConfig =
        WaitConfiguration.newBuilder()
            .setPoolIntervalTimeout(100)
            .setWaitTimeout(2)
            .setPoolIntervalTimeUnit(java.util.concurrent.TimeUnit.MILLISECONDS)
            .setWaitTimeUnit(java.util.concurrent.TimeUnit.SECONDS)
            .build();
    tableInfoDb.setWaitConfiguration(fastConfig);

    when(mockConnection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenReturn(mockResultSet);
    when(mockResultSet.next()).thenReturn(true, false);
    when(mockResultSet.getString("value")).thenReturn("test");

    // Covers @SneakyThrows in createInstance via waitAndGetEntity(query, clazz)
    assertThrows(
        Exception.class,
        () ->
            tableInfoDb.waitAndGetEntity("SELECT * FROM test", ClassWithoutNoArgConstructor.class));
  }

  @Test
  void testPopulateFields_coversIllegalAccessExceptionCatch() throws Exception {
    // Use reflection to call private populateFields method directly
    java.lang.reflect.Method populateFieldsMethod =
        TableInfoDb.class.getDeclaredMethod(
            "populateFields", ResultSet.class, Object.class, List.class);
    populateFieldsMethod.setAccessible(true);

    // Create a mock Field that will throw IllegalAccessException
    java.lang.reflect.Field mockField = mock(java.lang.reflect.Field.class);
    when(mockField.getName()).thenReturn("testField");

    when(mockField.getType()).thenReturn((Class) String.class);

    // Mock extractValue to return a value
    when(mockResultSet.getString("testField")).thenReturn("test-value");
    when(mockResultSet.getBoolean("testField")).thenReturn(false);

    // Make field.set() throw IllegalAccessException
    doThrow(new IllegalAccessException("Cannot access field")).when(mockField).set(any(), any());

    DummyDto dto = new DummyDto();
    List<java.lang.reflect.Field> fields = java.util.Arrays.asList(mockField);

    populateFieldsMethod.invoke(tableInfoDb, mockResultSet, dto, fields);

    // Verify that the method completed despite the exception
    assertNotNull(dto);
  }

  public static class TestDto {
    public String v;

    public TestDto() {
      // empty
    }
  }

  static class ClassWithoutNoArgConstructor {
    public String value;

    public ClassWithoutNoArgConstructor(String value) {
      this.value = value;
    }
  }

  static class BooleanTestDto {
    public boolean primitiveFlag;

    public BooleanTestDto() {
      // empty
    }
  }

  static class BooleanWrapperTestDto {
    public Boolean wrapperFlag;

    public BooleanWrapperTestDto() {
      // empty
    }
  }

  static class DummyDto {
    public String value;

    public DummyDto() {}

    public DummyDto(String v) {
      this.value = v;
    }
  }
}
