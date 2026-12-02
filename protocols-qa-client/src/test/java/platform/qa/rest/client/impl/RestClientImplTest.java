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

package platform.qa.rest.client.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.specification.RequestSpecification;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockitoAnnotations;

class RestClientImplTest {

  private static final String TEST_BASE_URL = "http://test-api.com";
  private static final String TEST_ACCESS_TOKEN = "test-token-123";
  private AutoCloseable closeable;
  private MockWebServer mockWebServer;

  @BeforeEach
  void setUp() throws IOException {
    closeable = MockitoAnnotations.openMocks(this);
    mockWebServer = new MockWebServer();
    mockWebServer.start();
  }

  @AfterEach
  void tearDown() throws Exception {
    if (closeable != null) {
      closeable.close();
    }
    mockWebServer.shutdown();
  }

  private String mockBaseUrl() {
    return "http://" + mockWebServer.getHostName() + ":" + mockWebServer.getPort();
  }

  @Test
  void testConstructorWithBaseUrlAndToken() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithBaseUrlTokenAndContentType() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN, ContentType.JSON);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithNullToken() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, null);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithXmlContentType() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN, ContentType.XML);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithTextContentType() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN, ContentType.TEXT);

    assertNotNull(client);
  }

  @Test
  void testPrepareRequestSpecificationWithNullPathParams() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    RequestSpecification result = client.prepareRequestSpecification(null);

    assertNotNull(result);
  }

  @Test
  void testPrepareRequestSpecificationWithEmptyPathParams() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    Map<String, String> emptyParams = new HashMap<>();

    RequestSpecification result = client.prepareRequestSpecification(emptyParams);

    assertNotNull(result);
  }

  @Test
  void testPrepareRequestSpecificationWithPathParams() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    Map<String, String> params = new HashMap<>();
    params.put("id", "123");
    params.put("name", "test");

    RequestSpecification result = client.prepareRequestSpecification(params);

    assertNotNull(result);
  }

  @Test
  void testPrepareRequestSpecificationNoArgs() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    RequestSpecification result = client.prepareRequestSpecification();

    assertNotNull(result);
  }

  @Test
  void testExtractResultForVoidType() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    ExtractableResponse mockResponse = mock(ExtractableResponse.class);
    when(mockResponse.asString()).thenReturn("Success");

    String result = client.extractResult(mockResponse, Void.class);

    assertEquals("Success", result);
    verify(mockResponse).asString();
  }

  @Test
  void testExtractResultForStringType() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    ExtractableResponse mockResponse = mock(ExtractableResponse.class);
    when(mockResponse.asString()).thenReturn("Test String");

    String result = client.extractResult(mockResponse, String.class);

    assertEquals("Test String", result);
    verify(mockResponse).asString();
  }

  @Test
  void testExtractResultForCustomType() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    ExtractableResponse mockResponse = mock(ExtractableResponse.class);
    TestEntity expectedEntity = new TestEntity("test");
    when(mockResponse.as(any(Type.class))).thenReturn(expectedEntity);

    TestEntity result = client.extractResult(mockResponse, TestEntity.class);

    assertNotNull(result);
    assertEquals("test", result.getName());
    verify(mockResponse, times(1)).as(any(Type.class));
  }

  @Test
  void testRequestSpecificationFieldIsInitialized() throws Exception {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    Field field = RestClientImpl.class.getDeclaredField("requestSpecification");
    field.setAccessible(true);
    RequestSpecification rs = (RequestSpecification) field.get(client);

    assertNotNull(rs);
  }

  @Test
  void testGetRequestSpecificationPrivateMethod() throws Exception {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "getRequestSpecification", String.class, String.class, ContentType.class);
    method.setAccessible(true);

    RequestSpecification result =
        (RequestSpecification)
            method.invoke(client, TEST_BASE_URL, TEST_ACCESS_TOKEN, ContentType.JSON);

    assertNotNull(result);
  }

  @Test
  void testGetRequestSpecificationWithNullAccessToken() throws Exception {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, null);

    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "getRequestSpecification", String.class, String.class, ContentType.class);
    method.setAccessible(true);

    RequestSpecification result =
        (RequestSpecification) method.invoke(client, TEST_BASE_URL, null, ContentType.JSON);

    assertNotNull(result);
  }

  @Test
  void testConstructorWithDifferentContentTypes() {
    ContentType[] contentTypes = {
      ContentType.JSON, ContentType.XML, ContentType.TEXT, ContentType.HTML, ContentType.URLENC
    };

    for (ContentType contentType : contentTypes) {
      RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN, contentType);
      assertNotNull(client, "Client should be created with content type: " + contentType);
    }
  }

  @Test
  void testMultipleInstancesAreIndependent() {
    RestClientImpl client1 = new RestClientImpl(TEST_BASE_URL, "token1");
    RestClientImpl client2 = new RestClientImpl(TEST_BASE_URL, "token2");

    assertNotNull(client1);
    assertNotNull(client2);
    assertNotSame(client1, client2);
  }

  @Test
  void testConstructorWithLongUrl() {
    String longUrl =
        "https://very-long-api-endpoint.example.com/api/v1/resources/subresoruces/items";
    RestClientImpl client = new RestClientImpl(longUrl, TEST_ACCESS_TOKEN);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithHttpsUrl() {
    String httpsUrl = "https://secure-api.example.com";
    RestClientImpl client = new RestClientImpl(httpsUrl, TEST_ACCESS_TOKEN);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithLocalhostUrl() {
    String localhostUrl = "http://localhost:8080";
    RestClientImpl client = new RestClientImpl(localhostUrl, TEST_ACCESS_TOKEN);

    assertNotNull(client);
  }

  @Test
  void testConstructorWithIpUrl() {
    String ipUrl = "http://192.168.1.100:8080";
    RestClientImpl client = new RestClientImpl(ipUrl, TEST_ACCESS_TOKEN);

    assertNotNull(client);
  }

  @Test
  void testPrepareRequestSpecificationPreservesState() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    RequestSpecification result1 = client.prepareRequestSpecification();
    RequestSpecification result2 = client.prepareRequestSpecification();

    assertNotNull(result1);
    assertNotNull(result2);
  }

  @Test
  void testExtractResultWithNullResponse() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);

    assertThrows(
        NullPointerException.class,
        () -> {
          client.extractResult(null, String.class);
        });
  }

  @Test
  void testPrepareRequestSpecificationWithMultipleParams() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    Map<String, String> params = new HashMap<>();
    params.put("param1", "value1");
    params.put("param2", "value2");
    params.put("param3", "value3");

    RequestSpecification result = client.prepareRequestSpecification(params);

    assertNotNull(result);
  }

  @Test
  void testConstructorWithEmptyUrl() {
    assertDoesNotThrow(() -> new RestClientImpl("", TEST_ACCESS_TOKEN));
  }

  @Test
  void testConstructorWithEmptyToken() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, "");

    assertNotNull(client);
  }

  @Test
  void testExtractResultForDifferentTypes() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    ExtractableResponse mockResponse = mock(ExtractableResponse.class);

    // Test with Void type
    when(mockResponse.asString()).thenReturn("void result");
    String voidResult = client.extractResult(mockResponse, Void.class);
    assertEquals("void result", voidResult);

    // Reset mock
    reset(mockResponse);

    // Test with String type
    when(mockResponse.asString()).thenReturn("string result");
    String stringResult = client.extractResult(mockResponse, String.class);
    assertEquals("string result", stringResult);
  }

  @Test
  void testPrepareRequestSpecificationWithSpecialCharactersInParams() {
    RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN);
    Map<String, String> params = new HashMap<>();
    params.put("special", "value@#$%");
    params.put("unicode", "测试");

    RequestSpecification result = client.prepareRequestSpecification(params);

    assertNotNull(result);
  }

  @Test
  void testRequestSpecificationFieldExists() throws NoSuchFieldException {
    Field field = RestClientImpl.class.getDeclaredField("requestSpecification");

    assertNotNull(field);
    assertEquals("requestSpecification", field.getName());
    assertEquals(RequestSpecification.class, field.getType());
  }

  @Test
  void testGetRequestSpecificationMethodExists() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "getRequestSpecification", String.class, String.class, ContentType.class);

    assertNotNull(method);
    assertEquals("getRequestSpecification", method.getName());
  }

  @Test
  void testExtractResultMethodExists() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "extractResult", ExtractableResponse.class, Type.class);

    assertNotNull(method);
    assertEquals("extractResult", method.getName());
  }

  @Test
  void testPrepareRequestSpecificationMethodWithParamsExists() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod("prepareRequestSpecification", Map.class);

    assertNotNull(method);
    assertEquals("prepareRequestSpecification", method.getName());
  }

  @Test
  void testPrepareRequestSpecificationMethodNoArgsExists() throws NoSuchMethodException {
    Method method = RestClientImpl.class.getDeclaredMethod("prepareRequestSpecification");

    assertNotNull(method);
    assertEquals("prepareRequestSpecification", method.getName());
  }

  @Test
  void testConstructorInitializesRequestSpecificationWithDifferentContentTypes() throws Exception {
    ContentType[] contentTypes = {ContentType.JSON, ContentType.XML, ContentType.TEXT};

    for (ContentType contentType : contentTypes) {
      RestClientImpl client = new RestClientImpl(TEST_BASE_URL, TEST_ACCESS_TOKEN, contentType);

      Field field = RestClientImpl.class.getDeclaredField("requestSpecification");
      field.setAccessible(true);
      RequestSpecification rs = (RequestSpecification) field.get(client);

      assertNotNull(rs, "Request specification should be initialized for " + contentType);
    }
  }

  @Test
  void testGetWithPathParams() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    Map<String, String> pathParams = new HashMap<>();
    pathParams.put("id", "123");

    assertThrows(
        AssertionError.class, () -> client.get("/users/{id}", pathParams, TestEntity.class, 200));
  }

  @Test
  void testGetWithNullPathParams() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);

    assertThrows(AssertionError.class, () -> client.get("/users", null, TestEntity.class, 200));
  }

  @Test
  void testPostWithBodyAndPathParams() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");
    Map<String, String> pathParams = new HashMap<>();
    pathParams.put("id", "123");

    assertThrows(
        AssertionError.class,
        () -> client.post("/users/{id}", pathParams, body, TestEntity.class, 201));
  }

  @Test
  void testPostWithNullBody() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    Map<String, String> pathParams = new HashMap<>();
    pathParams.put("id", "123");

    assertThrows(
        AssertionError.class,
        () -> client.post("/users/{id}", pathParams, null, TestEntity.class, 201));
  }

  @Test
  void testPostWithNullPathParams() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");

    assertThrows(
        AssertionError.class, () -> client.post("/users", null, body, TestEntity.class, 201));
  }

  @Test
  void testPutWithBodyPathParamsAndHeaders() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");
    Map<String, String> pathParams = new HashMap<>();
    pathParams.put("id", "123");
    Map<String, String> headers = new HashMap<>();
    headers.put("X-Custom-Header", "value");

    assertThrows(
        AssertionError.class,
        () -> client.put("/users/{id}", pathParams, body, TestEntity.class, 200, headers));
  }

  @Test
  void testPutWithNullHeaders() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");
    Map<String, String> pathParams = new HashMap<>();
    pathParams.put("id", "123");

    assertThrows(
        AssertionError.class,
        () -> client.put("/users/{id}", pathParams, body, TestEntity.class, 200, null));
  }

  @Test
  void testPutWithNullPathParams() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");
    Map<String, String> headers = new HashMap<>();
    headers.put("X-Custom-Header", "value");

    assertThrows(
        AssertionError.class,
        () -> client.put("/users", null, body, TestEntity.class, 200, headers));
  }

  @Test
  void testDeleteWithHeaders() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    Map<String, String> headers = new HashMap<>();
    headers.put("X-Custom-Header", "value");

    assertThrows(AssertionError.class, () -> client.delete("/users/123", 204, headers));
  }

  @Test
  void testDeleteWithNullHeaders() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);

    assertThrows(AssertionError.class, () -> client.delete("/users/123", 204, null));
  }

  @Test
  void testGetMethodExistsWithCorrectSignature() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "get", String.class, Map.class, Type.class, int.class);

    assertNotNull(method);
    assertEquals("get", method.getName());
  }

  @Test
  void testPostMethodExistsWithCorrectSignature() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "post", String.class, Map.class, Object.class, Type.class, int.class);

    assertNotNull(method);
    assertEquals("post", method.getName());
  }

  @Test
  void testPutMethodExistsWithCorrectSignature() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod(
            "put", String.class, Map.class, Object.class, Type.class, int.class, Map.class);

    assertNotNull(method);
    assertEquals("put", method.getName());
  }

  @Test
  void testDeleteMethodExistsWithCorrectSignature() throws NoSuchMethodException {
    Method method =
        RestClientImpl.class.getDeclaredMethod("delete", String.class, int.class, Map.class);

    assertNotNull(method);
    assertEquals("delete", method.getName());
  }

  @Test
  void testPostWithEmptyPathParams() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");
    Map<String, String> emptyParams = new HashMap<>();

    assertThrows(
        AssertionError.class,
        () -> client.post("/users", emptyParams, body, TestEntity.class, 201));
  }

  @Test
  void testPutWithEmptyHeaders() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    TestEntity body = new TestEntity("test");
    Map<String, String> pathParams = new HashMap<>();
    pathParams.put("id", "123");
    Map<String, String> emptyHeaders = new HashMap<>();

    assertThrows(
        AssertionError.class,
        () -> client.put("/users/{id}", pathParams, body, TestEntity.class, 200, emptyHeaders));
  }

  @Test
  void testDeleteWithEmptyHeaders() {
    mockWebServer.enqueue(new MockResponse().setResponseCode(404));
    RestClientImpl client = new RestClientImpl(mockBaseUrl(), TEST_ACCESS_TOKEN);
    Map<String, String> emptyHeaders = new HashMap<>();

    assertThrows(AssertionError.class, () -> client.delete("/users/123", 204, emptyHeaders));
  }

  // Helper class for testing
  @Setter
  @Getter
  private static class TestEntity {
    private String name;

    public TestEntity(String name) {
      this.name = name;
    }
  }
}
