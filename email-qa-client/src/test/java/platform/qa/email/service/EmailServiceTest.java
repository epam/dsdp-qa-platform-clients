package platform.qa.email.service;

import static org.junit.jupiter.api.Assertions.*;

import io.restassured.response.ValidatableResponse;
import java.time.Instant;
import java.util.List;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.email.entities.response.UserMail;
import platform.qa.entities.Service;
import platform.qa.entities.User;

class EmailServiceTest {

  private Service emailService;
  private EmailService emailServiceClient;
  private MockWebServer mockWebServer;

  @BeforeEach
  void setUp() throws Exception {
    // Start MockWebServer
    mockWebServer = new MockWebServer();
    mockWebServer.start();

    // Create service pointing to mock server
    emailService = new Service();
    emailService.setUrl(mockWebServer.url("/").toString());
    emailService.setUser(new User("testuser", "testpass"));

    emailServiceClient = new EmailService(emailService);
  }

  @AfterEach
  void tearDown() throws Exception {
    if (mockWebServer != null) {
      mockWebServer.shutdown();
    }
  }

  // ========== Constructor coverage tests ==========

  @Test
  void testEmailServiceCreation() {
    assertNotNull(emailServiceClient);
  }

  @Test
  void testEmailServiceWithNullService() {
    // This should not throw an exception during construction
    assertDoesNotThrow(() -> new EmailService(null));
  }

  // ========== Tests for actual HTTP method execution to cover return statements ==========

  @Test
  void testGetAllUserMails_coversReturnStatement() {
    // Enqueue response from mock server
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("[{\"id\":\"1\",\"subject\":\"Test\"}]"));

    // Call the method - covers return statement
    ValidatableResponse response = emailServiceClient.getAllUserMails("testuser");

    // Verify response exists
    assertNotNull(response);
    response.statusCode(200);
  }

  @Test
  void testGetUserMailById_coversReturnStatement() {
    // Enqueue response from mock server
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody("{\"id\":\"mail-123\",\"subject\":\"Test Mail\"}"));

    // Call the method - covers return statement
    ValidatableResponse response = emailServiceClient.getUserMailById("testuser", "mail-123");

    // Verify response exists
    assertNotNull(response);
    response.statusCode(200);
  }

  @Test
  void testDeleteAllUserMails_coversReturnStatement() {
    // Enqueue response from mock server
    mockWebServer.enqueue(new MockResponse().setResponseCode(204));

    // Call the method - covers return statement
    ValidatableResponse response = emailServiceClient.deleteAllUserMails("testuser");

    // Verify response exists
    assertNotNull(response);
    response.statusCode(204);
  }

  @Test
  void testDeleteUserMailById_coversReturnStatement() {
    // Enqueue response from mock server
    mockWebServer.enqueue(new MockResponse().setResponseCode(204));

    // Call the method - covers return statement
    ValidatableResponse response = emailServiceClient.deleteUserMailById("testuser", "mail-456");

    // Verify response exists
    assertNotNull(response);
    response.statusCode(204);
  }

  @Test
  void testGetAllUserMails_withDifferentUsernames() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("[]"));

    ValidatableResponse response = emailServiceClient.getAllUserMails("admin");

    assertNotNull(response);
    response.statusCode(200);
  }

  @Test
  void testGetUserMailById_withDifferentMailIds() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"id\":\"xyz\"}"));

    ValidatableResponse response = emailServiceClient.getUserMailById("user1", "xyz");

    assertNotNull(response);
    response.statusCode(200);
  }

  @Test
  void testDeleteAllUserMails_withDifferentUsernames() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    ValidatableResponse response = emailServiceClient.deleteAllUserMails("john.doe");

    assertNotNull(response);
    response.statusCode(200);
  }

  @Test
  void testGetUserMailsSince_filtersOutOlderMails() {
    Instant checkpoint = Instant.ofEpochMilli(2000);
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody(
                "["
                    + "{\"id\":\"old\",\"posix-millis\":1000},"
                    + "{\"id\":\"new\",\"posix-millis\":3000}"
                    + "]"));

    List<UserMail> mails = emailServiceClient.getUserMailsSince("testuser", checkpoint);

    assertEquals(1, mails.size());
    assertEquals("new", mails.get(0).getId());
  }

  @Test
  void testGetUserMailsSince_emptyWhenNothingNew() {
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody("[{\"id\":\"old\",\"posix-millis\":1000}]"));

    List<UserMail> mails =
        emailServiceClient.getUserMailsSince("testuser", Instant.ofEpochMilli(5000));

    assertTrue(mails.isEmpty());
  }

  @Test
  void testDeleteUserMailById_withUUIDMailId() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    ValidatableResponse response =
        emailServiceClient.deleteUserMailById("testuser", "550e8400-e29b-41d4-a716-446655440000");

    assertNotNull(response);
    response.statusCode(200);
  }
}
