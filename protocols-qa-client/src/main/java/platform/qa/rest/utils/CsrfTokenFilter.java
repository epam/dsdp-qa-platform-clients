package platform.qa.rest.utils;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;

/**
 * Adds a valid CSRF token to state-changing requests sent to services running with
 * {@code platform.security.csrf.enabled: true}.
 */
@Log4j2
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CsrfTokenFilter implements Filter {

  public static final CsrfTokenFilter INSTANCE = new CsrfTokenFilter();

  public static final String SECRET_NAME = "CSRF_SECRET";

  private static final String ACCESS_TOKEN_HEADER = "X-Access-Token";
  private static final String XSRF_HEADER = "X-XSRF-TOKEN";
  private static final String XSRF_COOKIE = "XSRF-TOKEN";
  private static final String COOKIE_HEADER = "Cookie";
  private static final String HMAC_ALGORITHM = "HmacSHA256";
  private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

  @Setter
  private static volatile String secret;

  @Override
  public Response filter(
      FilterableRequestSpecification requestSpec,
      FilterableResponseSpecification responseSpec,
      FilterContext ctx) {
    String csrfSecret = resolveSecret();
    if (csrfSecret != null
        && !SAFE_METHODS.contains(requestSpec.getMethod().toUpperCase())
        && requestSpec.getHeaders().hasHeaderWithName(ACCESS_TOKEN_HEADER)) {
      String token =
          createToken(csrfSecret,
              sessionId(requestSpec.getHeaders().getValue(ACCESS_TOKEN_HEADER)));
      requestSpec.removeHeader(XSRF_HEADER);
      requestSpec.removeHeader(COOKIE_HEADER);
      requestSpec.header(XSRF_HEADER, token);
      requestSpec.header(COOKIE_HEADER, XSRF_COOKIE + "=" + token);
    }
    return ctx.next(requestSpec, responseSpec);
  }

  static String createToken(String csrfSecret, String sessionId) {
    String random = UUID.randomUUID().toString();
    String encodedRandom = base64(random.getBytes(StandardCharsets.UTF_8));
    String message =
        (sessionId == null || sessionId.isEmpty())
            ? String.format("%s!%s", random.length(), encodedRandom)
            : String.format(
                "%s!%s!%s!%s", sessionId.length(), sessionId, random.length(), encodedRandom);
    return encodedRandom + "." + sign(csrfSecret, message);
  }

  static String sign(String csrfSecret, String message) {
    try {
      Mac mac = Mac.getInstance(HMAC_ALGORITHM);
      mac.init(new SecretKeySpec(csrfSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
      return base64(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Could not sign CSRF token", e);
    }
  }

  public static void loadSecret(Supplier<Map<String, String>> secretValues) {
    try {
      String encoded = secretValues.get().get(SECRET_NAME);
      if (encoded != null) {
        setSecret(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8));
      }
    } catch (Exception e) {
      log.warn("CSRF secret was not loaded from the cluster, CSRF tokens will not be sent: {}",
          e.toString());
    }
  }

  private static String base64(byte[] bytes) {
    return Base64.getEncoder().encodeToString(bytes);
  }

  private static String resolveSecret() {
    if (secret != null) {
      return secret;
    }
    String fromProperty = System.getProperty(SECRET_NAME);
    return fromProperty != null && !fromProperty.isEmpty()
        ? fromProperty
        : System.getenv(SECRET_NAME);
  }

  private static String sessionId(String jwt) {
    try {
      String[] parts = jwt.split("\\.");
      String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
      JsonObject claims = JsonParser.parseString(payload).getAsJsonObject();
      return claims.has("sid") && !claims.get("sid").isJsonNull()
          ? claims.get("sid").getAsString()
          : null;
    } catch (Exception e) {
      log.debug(
          "Access token is not a JWT with a readable payload, signing CSRF token without sid");
      return null;
    }
  }
}
