package platform.qa.rest.utils;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CsrfTokenFilterTest {

  private static final String SECRET = "test-secret";

  private MockWebServer server;

  @BeforeEach
  void setUp() throws IOException {
    CsrfTokenFilter.setSecret(SECRET);
    server = new MockWebServer();
    server.start();
    // like the backend: 200 only for a token that matches the one it computes for the JWT
    server.setDispatcher(
        new Dispatcher() {
          @Override
          public MockResponse dispatch(RecordedRequest request) {
            return new MockResponse().setResponseCode(isValid(request) ? 200 : 403);
          }
        });
  }

  @AfterEach
  void tearDown() throws IOException {
    CsrfTokenFilter.setSecret(null);
    server.shutdown();
  }

  /** Mirrors {@code HmacCsrfTokenRepository#loadToken}, written independently of the filter. */
  private static boolean isValid(RecordedRequest request) {
    String header = request.getHeader("X-XSRF-TOKEN");
    String cookie = request.getHeader("Cookie");
    if (header == null || !("XSRF-TOKEN=" + header).equals(cookie)) {
      return false;
    }
    String sid = sidOf(request.getHeader("X-Access-Token"));
    String encodedRandom = header.split("[.]")[0];
    int randomLength =
        new String(Base64.getDecoder().decode(encodedRandom), StandardCharsets.UTF_8).length();
    String message =
        sid == null
            ? randomLength + "!" + encodedRandom
            : sid.length() + "!" + sid + "!" + randomLength + "!" + encodedRandom;
    return header.equals(encodedRandom + "." + CsrfTokenFilter.sign(SECRET, message));
  }

  private static String sidOf(String jwt) {
    String[] parts = jwt.split("[.]");
    if (parts.length < 2) {
      return null;
    }
    String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
    int i = payload.indexOf("\"sid\":\"");
    return i < 0 ? null : payload.substring(i + 7, payload.indexOf('"', i + 7));
  }

  private static String jwt(String claims) {
    Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
    return enc.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8))
        + "."
        + enc.encodeToString(claims.getBytes(StandardCharsets.UTF_8))
        + ".sig";
  }

  private int send(String method, String accessToken) {
    var spec = given().baseUri("http://localhost:" + server.getPort()).filter(CsrfTokenFilter.INSTANCE);
    if (accessToken != null) {
      spec = spec.header("X-Access-Token", accessToken);
    }
    return spec.request(method, "/resource").statusCode();
  }

  @Test
  void signatureMatchesIndependentHmacSha256() {
    // reference value computed with: openssl dgst -sha256 -hmac test-secret -binary | base64
    String message = "7!abc-123!36!MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1";
    assertEquals("GoHiocZGbuIxwFxfRB0mKKobxyWDMI1Zvt9/ELEi18s=", CsrfTokenFilter.sign(SECRET, message));
  }

  @Test
  void shouldSendTokenBoundToSessionId() {
    assertEquals(200, send("POST", jwt("{\"sub\":\"u1\",\"sid\":\"session-1\"}")));
  }

  @Test
  void shouldSendTokenForJwtWithoutSessionId() {
    assertEquals(200, send("POST", jwt("{\"sub\":\"u1\"}")));
  }

  @Test
  void shouldSendTokenForNonJwtAccessToken() {
    // signed without sid, so a server that finds a sid would reject it; here none is found either
    assertEquals(200, send("POST", "not-a-jwt"));
  }

  @Test
  void shouldCoverAllStateChangingMethods() {
    String token = jwt("{\"sid\":\"s\"}");
    for (String method : new String[] {"POST", "PUT", "PATCH", "DELETE"}) {
      assertEquals(200, send(method, token), method);
    }
  }

  @Test
  void shouldUseFreshTokenForEachRequest() throws InterruptedException {
    String token = jwt("{\"sid\":\"s\"}");
    send("POST", token);
    send("POST", token);

    assertNotEquals(
        server.takeRequest().getHeader("X-XSRF-TOKEN"), server.takeRequest().getHeader("X-XSRF-TOKEN"));
  }

  @Test
  void shouldNotMatchTokenSignedWithAnotherSecret() {
    CsrfTokenFilter.setSecret("another-secret");

    assertEquals(403, send("POST", jwt("{\"sid\":\"s\"}")));
  }

  @Test
  void shouldSkipSafeMethods() throws InterruptedException {
    send("GET", jwt("{\"sid\":\"s\"}"));

    assertNull(server.takeRequest().getHeader("X-XSRF-TOKEN"));
  }

  @Test
  void shouldNotTouchRequestWithoutAccessToken() throws InterruptedException {
    send("POST", null);

    assertNull(server.takeRequest().getHeader("X-XSRF-TOKEN"));
  }

  @Test
  void shouldNotTouchRequestWhenSecretIsUnknown() throws InterruptedException {
    CsrfTokenFilter.setSecret(null);

    send("POST", jwt("{\"sid\":\"s\"}"));

    RecordedRequest request = server.takeRequest();
    assertNull(request.getHeader("X-XSRF-TOKEN"));
    assertNull(request.getHeader("Cookie"));
  }

  @Test
  void shouldLoadBase64EncodedSecretFromClusterSecret() {
    CsrfTokenFilter.setSecret(null);
    String encoded = Base64.getEncoder().encodeToString(SECRET.getBytes(StandardCharsets.UTF_8));

    CsrfTokenFilter.loadSecret(() -> Map.of(CsrfTokenFilter.SECRET_NAME, encoded));

    assertEquals(200, send("POST", jwt("{\"sid\":\"s\"}")));
  }

  @Test
  void shouldKeepWorkingWithoutSecretWhenClusterSecretHasNoKey() throws InterruptedException {
    CsrfTokenFilter.setSecret(null);

    CsrfTokenFilter.loadSecret(Map::of);
    send("POST", jwt("{\"sid\":\"s\"}"));

    assertNull(server.takeRequest().getHeader("X-XSRF-TOKEN"));
  }

  @Test
  void shouldKeepWorkingWithoutSecretWhenClusterSecretCannotBeRead() throws InterruptedException {
    CsrfTokenFilter.setSecret(null);

    CsrfTokenFilter.loadSecret(
        () -> {
          throw new IllegalStateException("secret not found");
        });
    send("POST", jwt("{\"sid\":\"s\"}"));

    assertNull(server.takeRequest().getHeader("X-XSRF-TOKEN"));
  }
}
