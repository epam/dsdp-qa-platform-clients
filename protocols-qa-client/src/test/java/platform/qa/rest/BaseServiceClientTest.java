package platform.qa.rest;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.io.IOException;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BaseServiceClientTest {

  private MockWebServer mockWebServer;
  private TestBaseServiceClient client;

  @BeforeEach
  void setUp() throws IOException {
    mockWebServer = new MockWebServer();
    mockWebServer.start();
    client = new TestBaseServiceClient();
  }

  @AfterEach
  void tearDown() throws IOException {
    if (mockWebServer != null) {
      mockWebServer.shutdown();
    }
  }

  @Test
  void testRetrieveResponse_withUrl() {
    // Covers url != null branch (true)
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("{\"status\":\"success\"}"));

    String url = mockWebServer.url("/test-endpoint").toString();
    RequestSpecification request = given();

    Response response = client.retrieveResponse(request, Method.GET, url);

    assertNotNull(response);
    assertEquals(200, response.statusCode());
    assertEquals("{\"status\":\"success\"}", response.body().asString());
  }

  @Test
  void testRetrieveResponse_withNullUrl() {
    // Covers url != null branch (false)
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"status\":\"ok\"}"));

    String baseUrl = mockWebServer.url("/").toString();
    RequestSpecification request = given().baseUri(baseUrl);

    Response response = client.retrieveResponse(request, Method.GET, null);

    assertNotNull(response);
    assertEquals(200, response.statusCode());
  }

  @Test
  void testWaitFor_withSuccessfulResponse() {
    // Covers waitFor method with successful 200 response
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"result\":\"ok\"}"));

    String url = mockWebServer.url("/wait-test").toString();
    RequestSpecification request = given();

    Response response = client.waitFor(request, Method.GET, url);

    assertNotNull(response);
    assertEquals(200, response.statusCode());
    assertEquals("{\"result\":\"ok\"}", response.body().asString());
  }

  @Test
  void testWaitFor_with503ThenSuccess() {
    // Covers waitFor when first response is 503, then 200
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(503).setBody("{\"error\":\"service unavailable\"}"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"result\":\"ok\"}"));

    String url = mockWebServer.url("/retry-test").toString();
    RequestSpecification request = given();

    Response response = client.waitFor(request, Method.GET, url);

    assertNotNull(response);
    assertEquals(200, response.statusCode());
    assertEquals("{\"result\":\"ok\"}", response.body().asString());
  }

  @Test
  void testWaitFor_with504ThenSuccess() {
    // Covers waitFor when first response is 504, then 200
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(504).setBody("{\"error\":\"gateway timeout\"}"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"success\":true}"));

    String url = mockWebServer.url("/timeout-test").toString();
    RequestSpecification request = given();

    Response response = client.waitFor(request, Method.GET, url);

    assertNotNull(response);
    assertEquals(200, response.statusCode());
  }

  @Test
  void testWaitFor_withMultipleRetriesThenSuccess() {
    // Covers multiple retries with both 503 and 504
    mockWebServer.enqueue(new MockResponse().setResponseCode(503).setBody("{\"error\":\"1\"}"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(504).setBody("{\"error\":\"2\"}"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(503).setBody("{\"error\":\"3\"}"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"ok\":true}"));

    String url = mockWebServer.url("/multi-retry").toString();
    RequestSpecification request = given();

    Response response = client.waitFor(request, Method.GET, url);

    assertNotNull(response);
    assertEquals(200, response.statusCode());
  }

  private static class TestBaseServiceClient extends BaseServiceClient {
    @Override
    public Response retrieveResponse(RequestSpecification request, Method method, String url) {
      return super.retrieveResponse(request, method, url);
    }

    @Override
    public Response waitFor(RequestSpecification request, Method method, String url) {
      return super.waitFor(request, method, url);
    }
  }
}
