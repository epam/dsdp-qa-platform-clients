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

package platform.qa.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.response.ResponseBody;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import platform.qa.entities.IEntity;
import platform.qa.entities.Service;
import platform.qa.entities.User;

class RestApiClientTest {

  private static final String TEST_URL = "http://test.url";
  private static final String TEST_TOKEN = "test-token";
  private static final String TEST_SIGNATURE = "test-signature";
  @Mock private Service mockService;
  @Mock private User mockUser;
  @Mock private RequestSpecification mockRequestSpec;
  private AutoCloseable closeable;

  @BeforeEach
  void setUp() {
    closeable = MockitoAnnotations.openMocks(this);
    when(mockService.getUrl()).thenReturn(TEST_URL);
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getToken()).thenReturn(TEST_TOKEN);
  }

  @AfterEach
  void tearDown() throws Exception {
    if (closeable != null) {
      closeable.close();
    }
  }

  // ========== Constructor tests ==========

  @Test
  void testConstructorWithService() {
    RestApiClient client = new RestApiClient(mockService);
    assertNotNull(client);
    assertNotNull(client.getHeaders());
  }

  @Test
  void testConstructorWithServiceAndCustomHeaders() {
    Map<String, String> customHeaders = new HashMap<>();
    customHeaders.put("Custom-Header", "custom-value");

    RestApiClient client = new RestApiClient(mockService, customHeaders);

    assertNotNull(client);
    assertTrue(client.getHeaders().containsKey("Custom-Header"));
  }

  @Test
  void testConstructorWithUrlAndSignature() {
    RestApiClient client = new RestApiClient(TEST_URL, TEST_SIGNATURE);

    assertNotNull(client);
    assertEquals(TEST_SIGNATURE, client.getHeaders().get("X-Digital-Signature"));
    assertEquals(TEST_SIGNATURE, client.getHeaders().get("X-Digital-Signature-Derived"));
  }

  @Test
  void testConstructorWithServiceSignatureAndAdditionalHeaders_withNullHeaders() {
    RestApiClient client =
        new RestApiClient(mockService, TEST_SIGNATURE, (Map<String, String>) null);

    assertNotNull(client);
    assertEquals(TEST_SIGNATURE, client.getHeaders().get("X-Digital-Signature"));
  }

  @Test
  void testConstructorWithServiceSignatureAndAdditionalHeaders_withEmptyHeaders() {
    Map<String, String> emptyHeaders = new HashMap<>();
    RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE, emptyHeaders);

    assertNotNull(client);
    assertEquals(TEST_SIGNATURE, client.getHeaders().get("X-Digital-Signature"));
  }

  @Test
  void testConstructorWithServiceSignatureAndAdditionalHeaders_withNonEmptyHeaders() {
    Map<String, String> additionalHeaders = new HashMap<>();
    additionalHeaders.put("Additional-Header", "additional-value");

    RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE, additionalHeaders);

    assertTrue(client.getHeaders().containsKey("Additional-Header"));
  }

  @Test
  void testConstructorWithServiceAndSignature() {
    RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE);

    assertNotNull(client);
    assertTrue(client.getHeaders().containsKey("X-Digital-Signature"));
  }

  @Test
  void testConstructorWithServiceSignatureAndBusinessProcessId() {
    String businessProcessId = "test-bp-id";

    RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE, businessProcessId);

    assertEquals(
        businessProcessId, client.getHeaders().get("X-Source-Business-Process-Instance-Id"));
    assertEquals(
        businessProcessId, client.getHeaders().get("X-Source-Root-Business-Process-Instance-Id"));
  }

  @Test
  void testConstructorWithUrlAndHeaders() {
    Map<String, String> headers = new HashMap<>();
    headers.put("Test-Header", "test-value");

    RestApiClient client = new RestApiClient(TEST_URL, headers);

    assertTrue(client.getHeaders().containsKey("Test-Header"));
  }

  @Test
  void testConstructorWithUrlTokenAndBusinessProcessId() {
    String businessProcessId = "test-bp-id";

    RestApiClient client = new RestApiClient(TEST_URL, TEST_TOKEN, businessProcessId);

    assertEquals(
        businessProcessId, client.getHeaders().get("X-Source-Business-Process-Instance-Id"));
  }

  @Test
  void testConstructorWithUrlOnly() {
    RestApiClient client = new RestApiClient(TEST_URL);
    assertNotNull(client);
  }

  // ========== Setter methods tests ==========

  @Test
  void testAddBusinessProcessId() throws Exception {
    RestApiClient client = new RestApiClient(TEST_URL);

    Field rsField = RestApiClient.class.getDeclaredField("rs");
    rsField.setAccessible(true);
    rsField.set(client, mockRequestSpec);

    when(mockRequestSpec.header(anyString(), anyString())).thenReturn(mockRequestSpec);

    RestApiClient result = client.addBusinessProcessId("test-process-id");

    assertSame(client, result);
    verify(mockRequestSpec).header("X-Source-Business-Process-Instance-Id", "test-process-id");
  }

  @Test
  void testSetToken() throws Exception {
    RestApiClient client = new RestApiClient(TEST_URL);

    Field rsField = RestApiClient.class.getDeclaredField("rs");
    rsField.setAccessible(true);
    rsField.set(client, mockRequestSpec);

    when(mockRequestSpec.header(anyString(), anyString())).thenReturn(mockRequestSpec);

    RestApiClient result = client.setToken("new-token");

    assertSame(client, result);
    verify(mockRequestSpec).header("X-Access-Token", "new-token");
  }

  @Test
  void testSetDigitalSignature() throws Exception {
    RestApiClient client = new RestApiClient(TEST_URL);

    Field rsField = RestApiClient.class.getDeclaredField("rs");
    rsField.setAccessible(true);
    rsField.set(client, mockRequestSpec);

    when(mockRequestSpec.header(anyString(), anyString())).thenReturn(mockRequestSpec);

    RestApiClient result = client.setDigitalSignature("new-signature");

    assertSame(client, result);
    verify(mockRequestSpec).header("X-Digital-Signature", "new-signature");
  }

  @Test
  void testSetDigitalSignatureDerived() throws Exception {
    RestApiClient client = new RestApiClient(TEST_URL);

    Field rsField = RestApiClient.class.getDeclaredField("rs");
    rsField.setAccessible(true);
    rsField.set(client, mockRequestSpec);

    when(mockRequestSpec.header(anyString(), anyString())).thenReturn(mockRequestSpec);

    RestApiClient result = client.setDigitalSignatureDerived("derived-signature");

    assertSame(client, result);
    verify(mockRequestSpec).header("X-Digital-Signature-Derived", "derived-signature");
  }

  @Test
  void testSetMandatoryHeaders() throws Exception {
    RestApiClient client = new RestApiClient(TEST_URL);

    Field rsField = RestApiClient.class.getDeclaredField("rs");
    rsField.setAccessible(true);
    rsField.set(client, mockRequestSpec);

    when(mockRequestSpec.headers(any(Map.class))).thenReturn(mockRequestSpec);

    RestApiClient result = client.setMandatoryHeaders();

    assertSame(client, result);
    verify(mockRequestSpec).headers(any(Map.class));
  }

  @Test
  void testSetNonMandatoryHeaders() throws Exception {
    RestApiClient client = new RestApiClient(TEST_URL);

    Field rsField = RestApiClient.class.getDeclaredField("rs");
    rsField.setAccessible(true);
    rsField.set(client, mockRequestSpec);

    when(mockRequestSpec.headers(any(Map.class))).thenReturn(mockRequestSpec);

    RestApiClient result = client.setNonMandatoryHeaders();

    assertSame(client, result);
    verify(mockRequestSpec).headers(any(Map.class));
  }

  // ========== Test for postAndReturnHeaders ==========

  @Test
  void testPostAndReturnHeaders() {
    // Use constructor with Service to initialize headers
    RestApiClient client = new RestApiClient(mockService);
    RestApiClient spyClient = spy(client);

    // Mock the post() method to avoid real HTTP calls
    Response mockResponse = mock(Response.class);
    doReturn(mockResponse).when(spyClient).post(any(IEntity.class), anyString());

    // Mock payload
    IEntity mockPayload = mock(IEntity.class);

    // Call the method - covers log.info, post(), and Map.copyOf(headers)
    Map<String, String> returnedHeaders = spyClient.postAndReturnHeaders(mockPayload, "/test-url");

    // Verify that post was called
    verify(spyClient).post(mockPayload, "/test-url");

    // Verify that headers are returned (should be a copy)
    assertNotNull(returnedHeaders);
    assertFalse(returnedHeaders.isEmpty());

    // Verify it's a copy (immutable - Map.copyOf returns unmodifiable map)
    assertThrows(
        UnsupportedOperationException.class, () -> returnedHeaders.put("new-key", "value"));
  }

  // ========== Tests for setDigitalSignatureValue method coverage ==========

  @Test
  void testSetDigitalSignatureValue_withCAIsolationTrue() throws Exception {
    // Set system property CA_ISOLATION to true
    System.setProperty("CA_ISOLATION", "true");

    try {
      // Use constructor that calls setDigitalSignatureValue
      RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE);

      // Access mandatoryHeaders via reflection to verify the value
      Field mandatoryHeadersField = RestApiClient.class.getDeclaredField("mandatoryHeaders");
      mandatoryHeadersField.setAccessible(true);
      @SuppressWarnings("unchecked")
      Map<String, String> mandatoryHeaders =
          (Map<String, String>) mandatoryHeadersField.get(client);

      // When CA_ISOLATION is true, should set "Key-6.dat" instead of the provided signature
      assertEquals("Key-6.dat", mandatoryHeaders.get("X-Digital-Signature"));
      assertEquals(TEST_SIGNATURE, mandatoryHeaders.get("X-Digital-Signature-Derived"));

    } finally {
      // Clean up system property
      System.clearProperty("CA_ISOLATION");
    }
  }

  @Test
  void testSetDigitalSignatureValue_withCAIsolationFalse() throws Exception {
    // Set system property CA_ISOLATION to false
    System.setProperty("CA_ISOLATION", "false");

    try {
      // Use constructor that calls setDigitalSignatureValue
      RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE);

      // Access mandatoryHeaders via reflection to verify the value
      Field mandatoryHeadersField = RestApiClient.class.getDeclaredField("mandatoryHeaders");
      mandatoryHeadersField.setAccessible(true);
      @SuppressWarnings("unchecked")
      Map<String, String> mandatoryHeaders =
          (Map<String, String>) mandatoryHeadersField.get(client);

      // When CA_ISOLATION is false, should use the provided signature
      assertEquals(TEST_SIGNATURE, mandatoryHeaders.get("X-Digital-Signature"));
      assertEquals(TEST_SIGNATURE, mandatoryHeaders.get("X-Digital-Signature-Derived"));

    } finally {
      // Clean up system property
      System.clearProperty("CA_ISOLATION");
    }
  }

  @Test
  void testSetDigitalSignatureValue_withCAIsolationNotSet() throws Exception {
    // Ensure CA_ISOLATION system property is not set
    System.clearProperty("CA_ISOLATION");

    // Use constructor that calls setDigitalSignatureValue
    RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE);

    // Access mandatoryHeaders via reflection to verify the value
    Field mandatoryHeadersField = RestApiClient.class.getDeclaredField("mandatoryHeaders");
    mandatoryHeadersField.setAccessible(true);
    @SuppressWarnings("unchecked")
    Map<String, String> mandatoryHeaders = (Map<String, String>) mandatoryHeadersField.get(client);

    // When CA_ISOLATION is not set, Boolean.parseBoolean returns false, should use provided
    // signature
    assertEquals(TEST_SIGNATURE, mandatoryHeaders.get("X-Digital-Signature"));
    assertEquals(TEST_SIGNATURE, mandatoryHeaders.get("X-Digital-Signature-Derived"));
  }

  @Test
  void testSetDigitalSignatureValue_withCAIsolationTrueAndBusinessProcessId() throws Exception {
    // Set system property CA_ISOLATION to true
    System.setProperty("CA_ISOLATION", "true");

    try {
      String businessProcessId = "test-bp-id";
      // Use constructor that calls setDigitalSignatureValue with business process ID
      RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE, businessProcessId);

      // Access mandatoryHeaders via reflection to verify the value
      Field mandatoryHeadersField = RestApiClient.class.getDeclaredField("mandatoryHeaders");
      mandatoryHeadersField.setAccessible(true);
      @SuppressWarnings("unchecked")
      Map<String, String> mandatoryHeaders =
          (Map<String, String>) mandatoryHeadersField.get(client);

      // When CA_ISOLATION is true, should set "Key-6.dat" instead of the provided signature
      assertEquals("Key-6.dat", mandatoryHeaders.get("X-Digital-Signature"));
      assertEquals(TEST_SIGNATURE, mandatoryHeaders.get("X-Digital-Signature-Derived"));

      // Verify business process ID is also set correctly
      assertEquals(
          businessProcessId, client.getHeaders().get("X-Source-Business-Process-Instance-Id"));
      assertEquals(
          businessProcessId, client.getHeaders().get("X-Source-Root-Business-Process-Instance-Id"));

    } finally {
      // Clean up system property
      System.clearProperty("CA_ISOLATION");
    }
  }

  @Test
  void testSetDigitalSignatureValue_withCAIsolationStringValues() throws Exception {
    // Test various string values that should be parsed as true/false
    String[] trueValues = {"true", "TRUE", "True", "tRuE"};
    String[] falseValues = {"false", "FALSE", "False", "fAlSe", "invalid", "0", "1", ""};

    // Test true values
    for (String trueValue : trueValues) {
      System.setProperty("CA_ISOLATION", trueValue);
      try {
        RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE);

        Field mandatoryHeadersField = RestApiClient.class.getDeclaredField("mandatoryHeaders");
        mandatoryHeadersField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, String> mandatoryHeaders =
            (Map<String, String>) mandatoryHeadersField.get(client);

        assertEquals(
            "Key-6.dat",
            mandatoryHeaders.get("X-Digital-Signature"),
            "Failed for CA_ISOLATION=" + trueValue);
      } finally {
        System.clearProperty("CA_ISOLATION");
      }
    }

    // Test false values
    for (String falseValue : falseValues) {
      System.setProperty("CA_ISOLATION", falseValue);
      try {
        RestApiClient client = new RestApiClient(mockService, TEST_SIGNATURE);

        Field mandatoryHeadersField = RestApiClient.class.getDeclaredField("mandatoryHeaders");
        mandatoryHeadersField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, String> mandatoryHeaders =
            (Map<String, String>) mandatoryHeadersField.get(client);

        assertEquals(
            TEST_SIGNATURE,
            mandatoryHeaders.get("X-Digital-Signature"),
            "Failed for CA_ISOLATION=" + falseValue);
      } finally {
        System.clearProperty("CA_ISOLATION");
      }
    }
  }

  // ========== Tests for methods that use waitFor ==========

  public static class TestEntity implements IEntity {
    private String name;
    private String value;

    public TestEntity() {}

    public TestEntity(String name, String value) {
      this.name = name;
      this.value = value;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }

    public String getValue() {
      return value;
    }

    public void setValue(String value) {
      this.value = value;
    }
  }

  // ========== Test Entity for testing ==========

  @Nested
  @DisplayName("Methods using waitFor - Coverage Tests")
  class WaitForMethodsTests {

    @Mock private Response mockResponse;
    @Mock private ValidatableResponse mockValidatableResponse;
    @Mock private ExtractableResponse<Response> mockExtractableResponse;
    @Mock private ResponseBody mockResponseBody;
    private AutoCloseable nestedCloseable;

    @BeforeEach
    void setUpNested() {
      nestedCloseable = MockitoAnnotations.openMocks(this);
    }

    @AfterEach
    void tearDownNested() throws Exception {
      if (nestedCloseable != null) {
        nestedCloseable.close();
      }
    }

    @Test
    @DisplayName("Should cover get(String url) method")
    void shouldCoverGetByUrl() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      // Mock the waitFor method to return a response
      when(mockResponse.getStatusCode()).thenReturn(200);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.get("/test-endpoint");

      assertNotNull(result);
      assertEquals(200, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/test-endpoint"));
    }

    @Test
    @DisplayName("Should cover get(String id, String url) method with status validation")
    void shouldCoverGetByIdWithValidation() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      // Mock the waitFor method and response
      when(mockResponse.getStatusCode()).thenReturn(200);
      when(mockResponse.body()).thenReturn(mockResponseBody);
      when(mockResponseBody.asString()).thenReturn("{\"id\":\"123\"}");
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.get("123", "/api/entities/");

      assertNotNull(result);
      assertEquals(200, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities/123"));
    }

    @Test
    @DisplayName("Should cover getNegative method")
    void shouldCoverGetNegative() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      when(mockResponse.getStatusCode()).thenReturn(404);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.getNegative("non-existent", "/api/entities/");

      assertNotNull(result);
      assertEquals(404, result.getStatusCode());
      verify(spyClient)
          .waitFor(any(RequestSpecification.class), any(), eq("/api/entities/non-existent"));
    }

    @Test
    @DisplayName("Should cover post(IEntity payload, String url) method")
    void shouldCoverPostWithEntity() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("test", "value");
      when(mockResponse.getStatusCode()).thenReturn(201);
      when(mockResponse.body()).thenReturn(mockResponseBody);
      when(mockResponseBody.asString()).thenReturn("{\"id\":\"new-id\"}");
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.post(payload, "/api/entities");

      assertNotNull(result);
      assertEquals(201, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities"));
    }

    @Test
    @DisplayName("Should cover postNegative method")
    void shouldCoverPostNegative() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("invalid", "");
      when(mockResponse.getStatusCode()).thenReturn(400);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.postNegative(payload, "/api/entities");

      assertNotNull(result);
      assertEquals(400, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities"));
    }

    @Test
    @DisplayName("Should cover postWithWrongContentType method")
    void shouldCoverPostWithWrongContentType() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      String payload = "{\"test\":\"data\"}";
      when(mockResponse.getStatusCode()).thenReturn(415);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.postWithWrongContentType(payload, "/api/entities");

      assertNotNull(result);
      assertEquals(415, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities"));
    }

    @Test
    @DisplayName("Should cover post(String body, String url) method")
    void shouldCoverPostWithStringBody() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      String jsonBody = "{\"data\":\"test\"}";
      when(mockResponse.getStatusCode()).thenReturn(200);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.post(jsonBody, "/api/data");

      assertNotNull(result);
      assertEquals(200, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/data"));
    }

    @Test
    @DisplayName("Should cover postSearchCondition method")
    void shouldCoverPostSearchCondition() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("search", "criteria");
      when(mockResponse.getStatusCode()).thenReturn(200);
      when(mockResponse.body()).thenReturn(mockResponseBody);
      when(mockResponseBody.asString()).thenReturn("{\"results\":[]}");
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.postSearchCondition(payload, "/conditions");

      assertNotNull(result);
      assertEquals(200, result.getStatusCode());
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("search/conditions"));
    }

    @Test
    @DisplayName("Should cover postSearchConditionNegative method")
    void shouldCoverPostSearchConditionNegative() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("invalid", "search");
      when(mockResponse.getStatusCode()).thenReturn(400);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result = spyClient.postSearchConditionNegative(payload, "/invalid-conditions");

      assertNotNull(result);
      assertEquals(400, result.getStatusCode());
      verify(spyClient)
          .waitFor(any(RequestSpecification.class), any(), eq("search/invalid-conditions"));
    }

    @Test
    @DisplayName("Should cover put methods with waitFor")
    void shouldCoverPutMethods() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("updated", "value");

      // Mock for put(String id, IEntity payload, String url)
      when(mockResponse.then()).thenReturn(mockValidatableResponse);
      when(mockValidatableResponse.extract()).thenReturn(mockExtractableResponse);
      when(mockExtractableResponse.statusCode()).thenReturn(204);
      when(mockExtractableResponse.body()).thenReturn(mockResponseBody);
      when(mockResponseBody.asString()).thenReturn("");
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      assertDoesNotThrow(() -> spyClient.put("123", payload, "/api/entities/"));
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities/123"));
    }

    @Test
    @DisplayName("Should cover delete method")
    void shouldCoverDeleteMethod() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      when(mockResponse.then()).thenReturn(mockValidatableResponse);
      when(mockValidatableResponse.extract()).thenReturn(mockExtractableResponse);
      when(mockExtractableResponse.statusCode()).thenReturn(204);
      when(mockExtractableResponse.body()).thenReturn(mockResponseBody);
      when(mockResponseBody.asString()).thenReturn("");
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      assertDoesNotThrow(() -> spyClient.delete("123", "/api/entities/"));
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities/123"));
    }

    @Test
    @DisplayName("Should cover patch method")
    void shouldCoverPatchMethod() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("patched", "value");
      when(mockResponse.then()).thenReturn(mockValidatableResponse);
      when(mockValidatableResponse.extract()).thenReturn(mockExtractableResponse);
      when(mockExtractableResponse.statusCode()).thenReturn(204);
      when(mockExtractableResponse.body()).thenReturn(mockResponseBody);
      when(mockResponseBody.asString()).thenReturn("");
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      assertDoesNotThrow(() -> spyClient.patch("123", payload, "/api/entities/"));
      verify(spyClient).waitFor(any(RequestSpecification.class), any(), eq("/api/entities/123"));
    }

    @Test
    @DisplayName("Should cover error handling methods")
    void shouldCoverErrorHandlingMethods() {
      RestApiClient client = new RestApiClient(TEST_URL);
      RestApiClient spyClient = spy(client);

      TestEntity payload = new TestEntity("error", "test");

      // Test putWithError
      when(mockResponse.getStatusCode()).thenReturn(500);
      doReturn(mockResponse)
          .when(spyClient)
          .waitFor(any(RequestSpecification.class), any(), anyString());

      Response result1 = spyClient.putWithError("123", payload, "/api/entities/");
      assertNotNull(result1);
      assertEquals(500, result1.getStatusCode());

      // Test postWithError
      Response result2 = spyClient.postWithError(payload, "/api/entities");
      assertNotNull(result2);
      assertEquals(500, result2.getStatusCode());

      // Test getWithError
      Response result3 = spyClient.getWithError("123", "/api/entities/");
      assertNotNull(result3);
      assertEquals(500, result3.getStatusCode());

      verify(spyClient, times(3)).waitFor(any(RequestSpecification.class), any(), anyString());
    }
  }
}
