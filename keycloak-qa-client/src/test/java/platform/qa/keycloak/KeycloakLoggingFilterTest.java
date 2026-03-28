package platform.qa.keycloak;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.ws.rs.client.ClientRequestContext;
import jakarta.ws.rs.client.ClientResponseContext;
import jakarta.ws.rs.core.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class KeycloakLoggingFilterTest {

  private KeycloakLoggingFilter filter;
  private ClientRequestContext mockRequestContext;
  private ClientResponseContext mockResponseContext;

  @BeforeEach
  void setUp() {
    filter = new KeycloakLoggingFilter();
    mockRequestContext = mock(ClientRequestContext.class);
    mockResponseContext = mock(ClientResponseContext.class);
  }

  @Test
  void testFilter_withServerError() {
    when(mockResponseContext.getStatus()).thenReturn(500);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/auth"));
    when(mockRequestContext.getMethod()).thenReturn("POST");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn("request body");
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.INTERNAL_SERVER_ERROR);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "Internal Server Error";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
    verify(mockResponseContext, atLeastOnce()).getEntityStream();
  }

  @Test
  void testFilter_withSuccessStatus() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/auth"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
  }

  @Test
  void testFilter_with401Unauthorized() {
    when(mockResponseContext.getStatus()).thenReturn(401);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/auth/token"));
    when(mockRequestContext.getMethod()).thenReturn("POST");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn("credentials");
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.UNAUTHORIZED);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "Unauthorized";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
  }

  @Test
  void testFilter_with404NotFound() {
    when(mockResponseContext.getStatus()).thenReturn(404);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/missing"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.NOT_FOUND);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
  }

  @Test
  void testFilter_with503ServiceUnavailable() {
    when(mockResponseContext.getStatus()).thenReturn(503);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/auth"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.SERVICE_UNAVAILABLE);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "Service Unavailable";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
  }

  @Test
  void testFilter_with201Created() {
    when(mockResponseContext.getStatus()).thenReturn(201);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/users"));
    when(mockRequestContext.getMethod()).thenReturn("POST");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn("{\"name\":\"testuser\"}");
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.CREATED);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "{\"id\":\"123\",\"name\":\"testuser\"}";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
  }

  @Test
  void testFilter_withHeaders() {
    MultivaluedHashMap<String, Object> headers = new MultivaluedHashMap<>();
    headers.add("Content-Type", "application/json");
    headers.add("Authorization", "Bearer token123");

    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(headers);
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getHeaders();
  }

  @Test
  void testFilter_withCookies() {
    Map<String, Cookie> cookies = new HashMap<>();
    cookies.put("session", new Cookie("session", "abc123"));

    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(cookies);
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getCookies();
  }

  @Test
  void testFilter_withLargeResponseBody() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/large"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String largeBody = "a".repeat(2048);
    InputStream entityStream = new ByteArrayInputStream(largeBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getEntityStream();
  }

  @Test
  void testFilter_withNullResponseStatusInfo() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(null);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatusInfo();
  }

  @Test
  void testFilter_withNullResponseDate() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(null);
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getDate();
  }

  @Test
  void testFilter_withJSONRequestBody() {
    String jsonRequest = "{\"username\":\"admin\",\"password\":\"secret\"}";

    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/login"));
    when(mockRequestContext.getMethod()).thenReturn("POST");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(jsonRequest);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getEntity();
  }

  @Test
  void testFilter_withDELETEMethod() {
    when(mockResponseContext.getStatus()).thenReturn(204);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/users/123"));
    when(mockRequestContext.getMethod()).thenReturn("DELETE");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.NO_CONTENT);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getMethod();
  }

  @Test
  void testFilter_withPUTMethod() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/users/123"));
    when(mockRequestContext.getMethod()).thenReturn("PUT");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn("{\"email\":\"new@example.com\"}");
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "{\"id\":\"123\",\"email\":\"new@example.com\"}";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getMethod();
  }

  @Test
  void testFilter_withMultipleHeaders() {
    MultivaluedHashMap<String, Object> headers = new MultivaluedHashMap<>();
    headers.add("Content-Type", "application/json");
    headers.add("Accept", "application/json");
    headers.add("User-Agent", "Test-Client/1.0");
    headers.add("X-Request-ID", "req-123");

    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(headers);
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getHeaders();
  }

  @Test
  void testFilter_withEmptyResponseBody() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    InputStream entityStream = new ByteArrayInputStream(new byte[0]);
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getEntityStream();
  }

  @Test
  void testFilter_with502BadGateway() {
    when(mockResponseContext.getStatus()).thenReturn(502);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.BAD_GATEWAY);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "Bad Gateway";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockResponseContext, atLeastOnce()).getStatus();
  }

  @Test
  void testFilter_consecutiveCalls() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    for (int i = 0; i < 5; i++) {
      assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));
    }

    verify(mockResponseContext, atLeast(5)).getStatus();
  }

  @Test
  void testFilter_withUTF8Characters() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri()).thenReturn(URI.create("http://keycloak.test/api"));
    when(mockRequestContext.getMethod()).thenReturn("POST");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn("{\"name\":\"用户\"}");
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(true);

    String responseBody = "{\"status\":\"成功\"}";
    InputStream entityStream =
        new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
    when(mockResponseContext.getEntityStream()).thenReturn(entityStream);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getEntity();
  }

  @Test
  void testFilter_withQueryParameters() {
    when(mockResponseContext.getStatus()).thenReturn(200);
    when(mockRequestContext.getUri())
        .thenReturn(URI.create("http://keycloak.test/api?param1=value1&param2=value2"));
    when(mockRequestContext.getMethod()).thenReturn("GET");
    when(mockRequestContext.getHeaders()).thenReturn(new MultivaluedHashMap<>());
    when(mockRequestContext.getCookies()).thenReturn(new HashMap<>());
    when(mockRequestContext.getEntity()).thenReturn(null);
    when(mockResponseContext.getStatusInfo()).thenReturn(Response.Status.OK);
    when(mockResponseContext.getDate()).thenReturn(new Date());
    when(mockResponseContext.hasEntity()).thenReturn(false);

    assertDoesNotThrow(() -> filter.filter(mockRequestContext, mockResponseContext));

    verify(mockRequestContext, atLeastOnce()).getUri();
  }
}
