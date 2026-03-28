package platform.qa.git;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ResponseBody;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import platform.qa.entities.Service;
import platform.qa.entities.User;
import platform.qa.entities.WaitConfiguration;
import platform.qa.git.entity.Status;

class GerritClientTest {

  @TempDir Path tempDir;
  private GerritClient gerritClient;
  private Service mockService;

  @BeforeEach
  void setUp() {
    // Mock service with all required methods
    mockService = mock(Service.class);
    when(mockService.getUrl()).thenReturn("http://localhost:8080");
    when(mockService.getLogin()).thenReturn("testuser");
    when(mockService.getPassword()).thenReturn("testpass");

    User mockUser = mock(User.class);
    when(mockUser.getLogin()).thenReturn("testuser");
    when(mockUser.getPassword()).thenReturn("testpass");
    when(mockService.getUser()).thenReturn(mockUser);

    // Create GerritClient instance
    gerritClient = new GerritClient(mockService);
  }

  @Test
  void testConstructor() {
    assertNotNull(gerritClient);
    verifyServiceMethodsCalled();
  }

  @Test
  void testSetRepositoryName() {
    GerritClient result = gerritClient.setRepositoryName("custom-repo");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetRepositoryName_withDefaultValue() {
    // Default value should be "registry-regulations"
    // We can test by changing it and changing it back
    gerritClient.setRepositoryName("temp");
    GerritClient result = gerritClient.setRepositoryName("registry-regulations");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetRepositoryName_withNullValue() {
    GerritClient result = gerritClient.setRepositoryName(null);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetRepositoryName_withEmptyString() {
    GerritClient result = gerritClient.setRepositoryName("");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName() {
    GerritClient result = gerritClient.setFolderName("custom-folder");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_withNullValue() {
    GerritClient result = gerritClient.setFolderName(null);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_withEmptyString() {
    GerritClient result = gerritClient.setFolderName("");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetWaitConfiguration() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(10)
            .setWaitTimeUnit(TimeUnit.SECONDS)
            .setPoolIntervalTimeout(1000)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testSetWaitConfiguration_withDefaultValues() {
    WaitConfiguration config = WaitConfiguration.newBuilder().build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testSetWaitConfiguration_withCustomTimeouts() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(30)
            .setWaitTimeUnit(TimeUnit.SECONDS)
            .setPoolIntervalTimeout(2000)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testConstants() {
    // Test public constants
    assertEquals("Build Successful", GerritClient.BUILD_SUCCESSFUL);
    assertEquals("Build Failed", GerritClient.BUILD_FAILED);
  }

  @Test
  void testConstructorWithDifferentServiceUrl() {
    Service customService = mock(Service.class);
    when(customService.getUrl()).thenReturn("https://gerrit.example.com");
    when(customService.getLogin()).thenReturn("admin");
    when(customService.getPassword()).thenReturn("admin123");

    User customUser = mock(User.class);
    when(customUser.getLogin()).thenReturn("admin");
    when(customUser.getPassword()).thenReturn("admin123");
    when(customService.getUser()).thenReturn(customUser);

    GerritClient customClient = new GerritClient(customService);

    assertNotNull(customClient);
    verify(customService, atLeastOnce()).getUrl();
    verify(customService, atLeastOnce()).getLogin();
    verify(customService, atLeastOnce()).getPassword();
  }

  @Test
  void testConstructorWithSpecialCharactersInPassword() {
    Service customService = mock(Service.class);
    when(customService.getUrl()).thenReturn("http://localhost:8080");
    when(customService.getLogin()).thenReturn("user");
    when(customService.getPassword()).thenReturn("p@ssw0rd!#$%");

    User customUser = mock(User.class);
    when(customUser.getLogin()).thenReturn("user");
    when(customUser.getPassword()).thenReturn("p@ssw0rd!#$%");
    when(customService.getUser()).thenReturn(customUser);

    GerritClient customClient = new GerritClient(customService);

    assertNotNull(customClient);
  }

  @Test
  void testMethodChaining() {
    // Test that methods can be chained
    GerritClient result = gerritClient.setRepositoryName("test-repo").setFolderName("test-folder");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testMethodChaining_multipleRepositoryChanges() {
    GerritClient result =
        gerritClient
            .setRepositoryName("repo1")
            .setRepositoryName("repo2")
            .setRepositoryName("repo3");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testMethodChaining_multipleFolderChanges() {
    GerritClient result =
        gerritClient.setFolderName("folder1").setFolderName("folder2").setFolderName("folder3");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testMultipleWaitConfigurationUpdates() {
    WaitConfiguration config1 =
        WaitConfiguration.newBuilder().setWaitTimeout(5).setWaitTimeUnit(TimeUnit.SECONDS).build();

    WaitConfiguration config2 =
        WaitConfiguration.newBuilder().setWaitTimeout(10).setWaitTimeUnit(TimeUnit.SECONDS).build();

    assertDoesNotThrow(
        () -> {
          gerritClient.setWaitConfiguration(config1);
          gerritClient.setWaitConfiguration(config2);
        });
  }

  @Test
  void testConstructorInitializesWaitConfiguration() {
    // The constructor should initialize waitConfiguration with default values
    // We test this indirectly by verifying no exception is thrown when using the client
    assertNotNull(gerritClient);

    // Setting a new configuration should work
    WaitConfiguration config = WaitConfiguration.newBuilder().build();
    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testConstants_buildSuccessful() {
    assertEquals("Build Successful", GerritClient.BUILD_SUCCESSFUL);
  }

  @Test
  void testConstants_buildFailed() {
    assertEquals("Build Failed", GerritClient.BUILD_FAILED);
  }

  @Test
  void testSetRepositoryName_returnsSameInstance() {
    GerritClient result1 = gerritClient.setRepositoryName("repo1");
    GerritClient result2 = result1.setRepositoryName("repo2");

    assertSame(gerritClient, result1);
    assertSame(gerritClient, result2);
    assertSame(result1, result2);
  }

  @Test
  void testSetFolderName_returnsSameInstance() {
    GerritClient result1 = gerritClient.setFolderName("folder1");
    GerritClient result2 = result1.setFolderName("folder2");

    assertSame(gerritClient, result1);
    assertSame(gerritClient, result2);
    assertSame(result1, result2);
  }

  @Test
  void testSetRepositoryName_withVeryLongName() {
    String longName = "a".repeat(1000);
    GerritClient result = gerritClient.setRepositoryName(longName);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_withVeryLongName() {
    String longName = "folder/" + "a".repeat(1000);
    GerritClient result = gerritClient.setFolderName(longName);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetRepositoryName_withSpecialCharacters() {
    String specialName = "repo-name_with.special@chars#123";
    GerritClient result = gerritClient.setRepositoryName(specialName);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_withPathSeparators() {
    String folderPath = "path/to/folder";
    GerritClient result = gerritClient.setFolderName(folderPath);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetWaitConfiguration_withMinimumTimeout() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(1)
            .setWaitTimeUnit(TimeUnit.MILLISECONDS)
            .setPoolIntervalTimeout(1)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testSetWaitConfiguration_withMaximumTimeout() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(Integer.MAX_VALUE)
            .setWaitTimeUnit(TimeUnit.SECONDS)
            .setPoolIntervalTimeout(Integer.MAX_VALUE)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testSetWaitConfiguration_withDifferentTimeUnits() {
    WaitConfiguration config1 =
        WaitConfiguration.newBuilder().setWaitTimeout(10).setWaitTimeUnit(TimeUnit.MINUTES).build();

    WaitConfiguration config2 =
        WaitConfiguration.newBuilder().setWaitTimeout(10).setWaitTimeUnit(TimeUnit.HOURS).build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config1));
    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config2));
  }

  @Test
  void testMethodChaining_complexChain() {
    GerritClient result =
        gerritClient
            .setRepositoryName("repo1")
            .setFolderName("folder1")
            .setRepositoryName("repo2")
            .setFolderName("folder2")
            .setRepositoryName("final-repo")
            .setFolderName("final-folder");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testConstructorWithServiceWithEmptyCredentials() {
    Service emptyService = mock(Service.class);
    when(emptyService.getUrl()).thenReturn("");
    when(emptyService.getLogin()).thenReturn("");
    when(emptyService.getPassword()).thenReturn("");

    User emptyUser = mock(User.class);
    when(emptyUser.getLogin()).thenReturn("");
    when(emptyUser.getPassword()).thenReturn("");
    when(emptyService.getUser()).thenReturn(emptyUser);

    assertDoesNotThrow(() -> new GerritClient(emptyService));
  }

  @Test
  void testSetRepositoryName_idempotent() {
    String repoName = "test-repo";

    GerritClient result1 = gerritClient.setRepositoryName(repoName);
    GerritClient result2 = gerritClient.setRepositoryName(repoName);
    GerritClient result3 = gerritClient.setRepositoryName(repoName);

    assertSame(result1, result2);
    assertSame(result2, result3);
  }

  @Test
  void testSetFolderName_idempotent() {
    String folderName = "test-folder";

    GerritClient result1 = gerritClient.setFolderName(folderName);
    GerritClient result2 = gerritClient.setFolderName(folderName);
    GerritClient result3 = gerritClient.setFolderName(folderName);

    assertSame(result1, result2);
    assertSame(result2, result3);
  }

  @Test
  void testSetWaitConfiguration_multipleTimes() {
    for (int i = 1; i <= 10; i++) {
      WaitConfiguration config =
          WaitConfiguration.newBuilder()
              .setWaitTimeout(i)
              .setWaitTimeUnit(TimeUnit.SECONDS)
              .build();

      assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
    }
  }

  @Test
  void testConstructorWithDifferentUrls() {
    String[] urls = {
      "http://localhost:8080",
      "https://gerrit.example.com",
      "http://192.168.1.1:9090",
      "https://gerrit.company.com:8443"
    };

    for (String url : urls) {
      Service service = mock(Service.class);
      when(service.getUrl()).thenReturn(url);
      when(service.getLogin()).thenReturn("user");
      when(service.getPassword()).thenReturn("pass");

      User user = mock(User.class);
      when(user.getLogin()).thenReturn("user");
      when(user.getPassword()).thenReturn("pass");
      when(service.getUser()).thenReturn(user);

      assertDoesNotThrow(() -> new GerritClient(service));
    }
  }

  @Test
  void testSetRepositoryName_afterMultipleFolderChanges() {
    gerritClient.setFolderName("folder1");
    gerritClient.setFolderName("folder2");
    gerritClient.setFolderName("folder3");

    GerritClient result = gerritClient.setRepositoryName("new-repo");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_afterMultipleRepositoryChanges() {
    gerritClient.setRepositoryName("repo1");
    gerritClient.setRepositoryName("repo2");
    gerritClient.setRepositoryName("repo3");

    GerritClient result = gerritClient.setFolderName("new-folder");

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetWaitConfiguration_afterMethodChaining() {
    gerritClient.setRepositoryName("test-repo").setFolderName("test-folder");

    WaitConfiguration config = WaitConfiguration.newBuilder().build();
    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testConstructorVerifiesAllServiceMethodsCalled() {
    Service verifyService = mock(Service.class);
    when(verifyService.getUrl()).thenReturn("http://test.com");
    when(verifyService.getLogin()).thenReturn("testuser");
    when(verifyService.getPassword()).thenReturn("testpass");

    User verifyUser = mock(User.class);
    when(verifyUser.getLogin()).thenReturn("testuser");
    when(verifyUser.getPassword()).thenReturn("testpass");
    when(verifyService.getUser()).thenReturn(verifyUser);

    new GerritClient(verifyService);

    verify(verifyService, atLeastOnce()).getUrl();
    verify(verifyService, atLeastOnce()).getLogin();
    verify(verifyService, atLeastOnce()).getPassword();
  }

  @Test
  void testSetRepositoryName_withUnicodeCharacters() {
    String unicodeName = "repo-тест-测试-テスト";
    GerritClient result = gerritClient.setRepositoryName(unicodeName);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_withUnicodeCharacters() {
    String unicodeFolder = "папка/文件夹/フォルダ";
    GerritClient result = gerritClient.setFolderName(unicodeFolder);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetWaitConfiguration_nullCheck() {
    WaitConfiguration config = WaitConfiguration.newBuilder().build();
    gerritClient.setWaitConfiguration(config);

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testAddFileToChange_withValidFile() throws IOException {
    Path targetDir = tempDir.resolve("target");
    Files.createDirectories(targetDir);

    String fileName = "test-file.txt";
    Path testFile = targetDir.resolve(fileName);
    Files.writeString(testFile, "test content");

    gerritClient.setWaitConfiguration(
        WaitConfiguration.newBuilder()
            .setWaitTimeout(1)
            .setWaitTimeUnit(TimeUnit.MILLISECONDS)
            .setPoolIntervalTimeout(1)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build());

    String changeId = "test-change-id";
    String folder = "test-folder";

    try {
      System.setProperty("user.dir", tempDir.toString());
      assertThrows(Exception.class, () -> gerritClient.addFileToChange(changeId, fileName, folder));
    } finally {
      System.clearProperty("user.dir");
    }
  }

  @Test
  void testMethodChaining_setRepositoryNameMultipleTimes() {
    GerritClient result =
        gerritClient
            .setRepositoryName("repo-1")
            .setRepositoryName("repo-2")
            .setRepositoryName("repo-3")
            .setRepositoryName("repo-4")
            .setRepositoryName("repo-5");

    assertSame(gerritClient, result);
  }

  @Test
  void testMethodChaining_setFolderNameMultipleTimes() {
    GerritClient result =
        gerritClient
            .setFolderName("folder-1")
            .setFolderName("folder-2")
            .setFolderName("folder-3")
            .setFolderName("folder-4")
            .setFolderName("folder-5");

    assertSame(gerritClient, result);
  }

  @Test
  void testSetWaitConfiguration_withZeroTimeout() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(0)
            .setWaitTimeUnit(TimeUnit.SECONDS)
            .setPoolIntervalTimeout(0)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
  }

  @Test
  void testConstructorWithServiceMultipleTimes() {
    for (int i = 0; i < 5; i++) {
      Service service = mock(Service.class);
      when(service.getUrl()).thenReturn("http://test" + i + ".com");
      when(service.getLogin()).thenReturn("user" + i);
      when(service.getPassword()).thenReturn("pass" + i);

      User user = mock(User.class);
      when(user.getLogin()).thenReturn("user" + i);
      when(user.getPassword()).thenReturn("pass" + i);
      when(service.getUser()).thenReturn(user);

      GerritClient client = new GerritClient(service);
      assertNotNull(client);
    }
  }

  @Test
  void testSetWaitConfiguration_builderWithAllOptions() {
    WaitConfiguration config =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(100)
            .setWaitTimeUnit(TimeUnit.SECONDS)
            .setPoolIntervalTimeout(100)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build();

    gerritClient.setWaitConfiguration(config);

    WaitConfiguration config2 =
        WaitConfiguration.newBuilder()
            .setWaitTimeout(200)
            .setWaitTimeUnit(TimeUnit.MINUTES)
            .setPoolIntervalTimeout(200)
            .setPoolIntervalTimeUnit(TimeUnit.SECONDS)
            .build();

    assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config2));
  }

  @Test
  void testChainedOperations_complex() {
    GerritClient result =
        gerritClient
            .setRepositoryName("initial")
            .setFolderName("folder1")
            .setRepositoryName("updated")
            .setFolderName("folder2")
            .setRepositoryName("final");

    assertNotNull(result);
    assertSame(gerritClient, result);

    WaitConfiguration config = WaitConfiguration.newBuilder().build();
    assertDoesNotThrow(() -> result.setWaitConfiguration(config));
  }

  @Test
  void testConstants_verifyValues() {
    assertEquals("Build Successful", GerritClient.BUILD_SUCCESSFUL);
    assertEquals("Build Failed", GerritClient.BUILD_FAILED);

    assertNotNull(GerritClient.BUILD_SUCCESSFUL);
    assertNotNull(GerritClient.BUILD_FAILED);

    assertFalse(GerritClient.BUILD_SUCCESSFUL.isEmpty());
    assertFalse(GerritClient.BUILD_FAILED.isEmpty());
  }

  @Test
  void testSetRepositoryName_withSlashes() {
    String repoWithSlashes = "org/project/repo";
    GerritClient result = gerritClient.setRepositoryName(repoWithSlashes);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testSetFolderName_withBackslashes() {
    String folderWithBackslashes = "folder\\subfolder";
    GerritClient result = gerritClient.setFolderName(folderWithBackslashes);

    assertNotNull(result);
    assertSame(gerritClient, result);
  }

  @Test
  void testMultipleWaitConfigurationChanges() {
    for (int timeout = 1; timeout <= 5; timeout++) {
      WaitConfiguration config =
          WaitConfiguration.newBuilder()
              .setWaitTimeout(timeout)
              .setWaitTimeUnit(TimeUnit.SECONDS)
              .setPoolIntervalTimeout(timeout * 100)
              .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
              .build();

      assertDoesNotThrow(() -> gerritClient.setWaitConfiguration(config));
    }
  }

  @Test
  void testServiceUrlVariations() {
    String[] urlVariations = {
      "http://gerrit",
      "https://gerrit:8080",
      "http://10.0.0.1",
      "https://gerrit.domain.com:443/path"
    };

    for (String url : urlVariations) {
      Service service = mock(Service.class);
      when(service.getUrl()).thenReturn(url);
      when(service.getLogin()).thenReturn("user");
      when(service.getPassword()).thenReturn("pass");

      User user = mock(User.class);
      when(user.getLogin()).thenReturn("user");
      when(user.getPassword()).thenReturn("pass");
      when(service.getUser()).thenReturn(user);

      GerritClient client = new GerritClient(service);
      assertNotNull(client);
    }
  }

  @Test
  void testCreateChange_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_CREATED)).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockBody.asString())
          .thenReturn(
              "{\"id\":\"test~master~I1234567890\",\"project\":\"test\",\"branch\":\"master\",\"change_id\":\"I1234567890\"}");

      String changeId = gerritClient.createChange();

      assertNotNull(changeId);
      assertEquals("I1234567890", changeId);
    }
  }

  @Test
  void testPublishChangeEdit_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_NO_CONTENT)).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.publishChangeEdit("test-change-id"));
    }
  }

  @Test
  void testGetChangesDetailById_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String jsonResponse =
        ")]}'{"
            + "\"id\":\"test~master~I123\","
            + "\"project\":\"test\","
            + "\"branch\":\"master\","
            + "\"change_id\":\"I123\","
            + "\"subject\":\"Test\","
            + "\"status\":\"NEW\","
            + "\"created\":\"2023-01-01 00:00:00.000000000\","
            + "\"updated\":\"2023-01-01 00:00:00.000000000\","
            + "\"insertions\":1,"
            + "\"deletions\":0"
            + "}";

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);
      when(mockValidatable.contentType(ContentType.JSON)).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(jsonResponse);

      assertDoesNotThrow(() -> gerritClient.getChangesDetailById("test-change-id"));
    }
  }

  @Test
  void testMarkChangeAsReviewed_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.markChangeAsReviewed("test-change-id", 1));
    }
  }

  @Test
  void testSubmitChange_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.body(anyString())).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.submitChange("test-change-id", 1));
    }
  }

  @Test
  void testGetChangeInfo_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithQuery = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String jsonResponse =
        ")]}'[{\"id\":\"test~master~I123\",\"project\":\"test\",\"branch\":\"master\",\"change_id\":\"I123\"}]";

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.queryParam(eq("q"), anyString())).thenReturn(mockWithQuery);
      when(mockWithQuery.queryParam(eq("n"), anyInt())).thenReturn(mockWithQuery);
      when(mockWithQuery.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(jsonResponse);

      List<Map<String, Object>> result = gerritClient.getChangeInfo(Status.OPEN, 10);

      assertNotNull(result);
    }
  }

  @Test
  void testGetRepository_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String jsonResponse =
        ")]}'{"
            + "\"id\":\"test\","
            + "\"name\":\"test\","
            + "\"parent\":\"All-Projects\","
            + "\"state\":\"ACTIVE\""
            + "}";

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(jsonResponse);

      Map<String, Object> result = gerritClient.getRepository("test-repo");

      assertNotNull(result);
    }
  }

  @Test
  void testMarkChangeAsVerified_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.markChangeAsVerified("test-change-id", 1, 1));
    }
  }

  @Test
  void testGetChangesDetailByIdAsString_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String jsonResponse = ")]}'{}";

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);
      when(mockValidatable.contentType(ContentType.JSON)).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(jsonResponse);

      String result = gerritClient.getChangesDetailByIdAsString("test-change-id");

      assertNotNull(result);
      assertEquals("{}", result);
    }
  }

  @Test
  void testDeleteChange_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.body(anyString())).thenReturn(mockWithBody);
      when(mockWithBody.delete(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_NO_CONTENT)).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.deleteChange("test-change-id"));
    }
  }

  @Test
  void testFetchFileContentFromGerrit_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String base64Content = java.util.Base64.getEncoder().encodeToString("test content".getBytes());

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(base64Content);

      String result =
          gerritClient.fetchFileContentFromGerrit("test-project", "master", "path/to/file.txt");

      assertNotNull(result);
      assertEquals("test content", result);
    }
  }

  @Test
  void testReviewRevisionOneAndSubmit_withMockedRestAssured() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath1 = mock(RequestSpecification.class);
    RequestSpecification mockWithPath2 = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec, mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(eq("changeId"), any())).thenReturn(mockWithPath1);
      when(mockWithPath1.pathParam(eq("revision"), any())).thenReturn(mockWithPath2);
      when(mockWithPath2.when()).thenReturn(mockWithPath2);
      when(mockWithPath2.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithPath2.body(anyString())).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(anyInt())).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.reviewRevisionOneAndSubmit("test-change-id"));
    }
  }

  @Test
  void testEncodeFileToString_fileNotExists() throws IOException {
    Path targetDir = tempDir.resolve("target");
    Files.createDirectories(targetDir);

    gerritClient.setWaitConfiguration(
        WaitConfiguration.newBuilder()
            .setWaitTimeout(1)
            .setWaitTimeUnit(TimeUnit.MILLISECONDS)
            .setPoolIntervalTimeout(1)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build());

    String changeId = "test-change-id";
    String fileName = "non-existent-file.txt";
    String folder = "test-folder";

    try {
      System.setProperty("user.dir", tempDir.toString());
      assertThrows(Exception.class, () -> gerritClient.addFileToChange(changeId, fileName, folder));
    } finally {
      System.clearProperty("user.dir");
    }
  }


  @Test
  void testDeployChange_singleFile() throws IOException {
    Path targetDir = tempDir.resolve("target");
    Files.createDirectories(targetDir);

    String fileName = "deploy-file.txt";
    Path testFile = targetDir.resolve(fileName);
    Files.writeString(testFile, "deployment content");

    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    gerritClient.setFolderName("deployment-folder");
    gerritClient.setWaitConfiguration(
        WaitConfiguration.newBuilder()
            .setWaitTimeout(10)
            .setWaitTimeUnit(TimeUnit.MILLISECONDS)
            .setPoolIntervalTimeout(5)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build());

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      System.setProperty("user.dir", tempDir.toString());

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockWithPath.post(anyString())).thenReturn(mockResponse);
      when(mockWithPath.put(anyString())).thenReturn(mockResponse);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockWithBody.put(anyString())).thenReturn(mockResponse);
      when(mockWithBody.when()).thenReturn(mockWithBody);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockResponse.asString())
          .thenReturn(
              "{\"change_id\":\"I123\"}",
              "{\"messages\":[{\"message\":\"Build Successful http://jenkins.example.com/job/123\"}]}");
      when(mockValidatable.statusCode(anyInt())).thenReturn(mockValidatable);
      when(mockValidatable.contentType(any(ContentType.class))).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockValidatable.extract().response()).thenReturn(mockResponse);
      when(mockBody.asString())
          .thenReturn(
              "{\"change_id\":\"I123\"}",
              "{\"messages\":[{\"message\":\"Build Successful http://jenkins.example.com/job/123\"}]}");

      assertThrows(Exception.class, () -> gerritClient.deployChange(fileName));

      System.clearProperty("user.dir");
    }
  }

  @Test
  void testDeployChange_multipleFiles() throws IOException {
    Path targetDir = tempDir.resolve("target");
    Files.createDirectories(targetDir);

    String fileName1 = "file1.txt";
    String fileName2 = "file2.txt";
    Path testFile1 = targetDir.resolve(fileName1);
    Path testFile2 = targetDir.resolve(fileName2);
    Files.writeString(testFile1, "content1");
    Files.writeString(testFile2, "content2");

    List<String> files = List.of(fileName1, fileName2);

    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    gerritClient.setFolderName("multi-folder");
    gerritClient.setWaitConfiguration(
        WaitConfiguration.newBuilder()
            .setWaitTimeout(10)
            .setWaitTimeUnit(TimeUnit.MILLISECONDS)
            .setPoolIntervalTimeout(5)
            .setPoolIntervalTimeUnit(TimeUnit.MILLISECONDS)
            .build());

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      System.setProperty("user.dir", tempDir.toString());

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockWithPath.post(anyString())).thenReturn(mockResponse);
      when(mockWithPath.put(anyString())).thenReturn(mockResponse);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockWithBody.put(anyString())).thenReturn(mockResponse);
      when(mockWithBody.when()).thenReturn(mockWithBody);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockResponse.asString())
          .thenReturn("{\"change_id\":\"I456\"}");
      when(mockValidatable.statusCode(anyInt())).thenReturn(mockValidatable);
      when(mockValidatable.contentType(any(ContentType.class))).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockValidatable.extract().response()).thenReturn(mockResponse);
      when(mockBody.asString()).thenReturn("{\"change_id\":\"I456\"}");

      assertThrows(Exception.class, () -> gerritClient.deployChange(files));

      System.clearProperty("user.dir");
    }
  }

  @Test
  void testGetRepository_notFound() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String jsonResponse = ")]}'Not found: test-repo\n";

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(jsonResponse);

      Map<String, Object> result = gerritClient.getRepository("test-repo");

      assertNotNull(result);
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testMarkChangeAsVerified_withDifferentValues() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    RequestSpecification mockWithBody = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.when()).thenReturn(mockWithPath);
      when(mockWithPath.body(any(Map.class))).thenReturn(mockWithBody);
      when(mockWithBody.post(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);

      assertDoesNotThrow(() -> gerritClient.markChangeAsVerified("test-change-id", 2, -1));
      assertDoesNotThrow(() -> gerritClient.markChangeAsVerified("test-change-id", 3, 0));
      assertDoesNotThrow(() -> gerritClient.markChangeAsVerified("test-change-id", 1, "verified"));
    }
  }

  @Test
  void testFetchFileContentFromGerrit_withComplexPath() {
    RequestSpecification mockRequestSpec = mock(RequestSpecification.class);
    RequestSpecification mockWithPath = mock(RequestSpecification.class);
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatable = mock(ValidatableResponse.class);
    ResponseBody mockBody = mock(ResponseBody.class);

    String content = "complex file content with special chars: #@$%";
    String base64Content = java.util.Base64.getEncoder().encodeToString(content.getBytes());

    try (MockedStatic<io.restassured.RestAssured> mockedStatic =
        mockStatic(io.restassured.RestAssured.class)) {

      mockedStatic.when(() -> given()).thenReturn(mockRequestSpec);
      when(mockRequestSpec.spec(any())).thenReturn(mockRequestSpec);
      when(mockRequestSpec.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.pathParam(anyString(), any())).thenReturn(mockWithPath);
      when(mockWithPath.get(anyString())).thenReturn(mockResponse);
      when(mockResponse.then()).thenReturn(mockValidatable);
      when(mockValidatable.statusCode(HttpStatus.SC_OK)).thenReturn(mockValidatable);
      when(mockValidatable.extract())
          .thenReturn(mock(io.restassured.response.ExtractableResponse.class));
      when(mockValidatable.extract().body()).thenReturn(mockBody);
      when(mockBody.asString()).thenReturn(base64Content);

      String result =
          gerritClient.fetchFileContentFromGerrit(
              "complex-project", "develop", "path/to/complex/file.yaml");

      assertNotNull(result);
      assertEquals(content, result);
    }
  }

  private void verifyServiceMethodsCalled() {
    verify(mockService, atLeastOnce()).getUrl();
    verify(mockService, atLeastOnce()).getLogin();
    verify(mockService, atLeastOnce()).getPassword();
  }
}
