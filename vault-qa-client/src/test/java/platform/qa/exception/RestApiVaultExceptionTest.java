package platform.qa.exception;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RestApiVaultExceptionTest {

  @Test
  void testExceptionCreation() {
    RestApiVaultException exception = new RestApiVaultException("Test error message");
    assertNotNull(exception);
  }

  @Test
  void testExceptionWithMessage() {
    String errorMessage = "Vault API returned error";
    RestApiVaultException exception = new RestApiVaultException(errorMessage);

    assertEquals(errorMessage, exception.getMessage());
  }

  @Test
  void testExceptionWithThrowable() {
    Throwable cause = new RuntimeException("Original error");
    RestApiVaultException exception = new RestApiVaultException(cause);

    assertNotNull(exception.getCause());
    assertEquals(cause, exception.getCause());
    assertEquals("Original error", exception.getCause().getMessage());
  }

  @Test
  void testExceptionIsRuntimeException() {
    RestApiVaultException exception = new RestApiVaultException("Test");

    assertTrue(exception instanceof RuntimeException);
  }

  @Test
  void testExceptionWithNullMessage() {
    RestApiVaultException exception = new RestApiVaultException((String) null);

    assertNull(exception.getMessage());
  }

  @Test
  void testExceptionWithNullThrowable() {
    RestApiVaultException exception = new RestApiVaultException((Throwable) null);

    assertNull(exception.getCause());
  }

  @Test
  void testExceptionWithEmptyMessage() {
    String emptyMessage = "";
    RestApiVaultException exception = new RestApiVaultException(emptyMessage);

    assertEquals(emptyMessage, exception.getMessage());
  }

  @Test
  void testExceptionWithDetailedMessage() {
    String detailedMessage = "statusCode: 500, body: Internal Server Error";
    RestApiVaultException exception = new RestApiVaultException(detailedMessage);

    assertEquals(detailedMessage, exception.getMessage());
    assertTrue(exception.getMessage().contains("statusCode"));
    assertTrue(exception.getMessage().contains("500"));
  }

  @Test
  void testExceptionWithNestedThrowable() {
    RuntimeException originalCause = new RuntimeException("Root cause");
    Exception intermediateCause = new Exception("Intermediate", originalCause);
    RestApiVaultException exception = new RestApiVaultException(intermediateCause);

    assertEquals(intermediateCause, exception.getCause());
    assertEquals(originalCause, exception.getCause().getCause());
  }

  @Test
  void testExceptionStackTrace() {
    RestApiVaultException exception = new RestApiVaultException("Test exception");

    StackTraceElement[] stackTrace = exception.getStackTrace();
    assertNotNull(stackTrace);
    assertTrue(stackTrace.length > 0);
  }

  @Test
  void testExceptionThrowAndCatch() {
    assertThrows(
        RestApiVaultException.class,
        () -> {
          throw new RestApiVaultException("Expected exception");
        });
  }

  @Test
  void testExceptionMessageFormat() {
    int statusCode = 404;
    String body = "Secret not found";
    String message = String.format("statusCode: %s, body: %s", statusCode, body);

    RestApiVaultException exception = new RestApiVaultException(message);

    assertTrue(exception.getMessage().contains("404"));
    assertTrue(exception.getMessage().contains("Secret not found"));
  }

  @Test
  void testExceptionWithDifferentStatusCodes() {
    int[] statusCodes = {400, 401, 403, 404, 500, 502, 503};

    for (int code : statusCodes) {
      String message = String.format("statusCode: %d, body: Error", code);
      RestApiVaultException exception = new RestApiVaultException(message);

      assertTrue(exception.getMessage().contains(String.valueOf(code)));
    }
  }

  @Test
  void testExceptionWithLongMessage() {
    StringBuilder longMessage = new StringBuilder();
    for (int i = 0; i < 100; i++) {
      longMessage.append("Error message part ").append(i).append(". ");
    }

    RestApiVaultException exception = new RestApiVaultException(longMessage.toString());

    assertNotNull(exception.getMessage());
    assertTrue(exception.getMessage().length() > 1000);
  }

  @Test
  void testMultipleExceptionInstances() {
    RestApiVaultException exception1 = new RestApiVaultException("Error 1");
    RestApiVaultException exception2 = new RestApiVaultException("Error 2");
    RestApiVaultException exception3 = new RestApiVaultException(new RuntimeException());

    assertNotEquals(exception1.getMessage(), exception2.getMessage());
    assertNotNull(exception3.getCause());
  }

  @Test
  void testExceptionMessageWithSpecialCharacters() {
    String message = "Error: \"invalid\" request with \n newline and \t tab";
    RestApiVaultException exception = new RestApiVaultException(message);

    assertEquals(message, exception.getMessage());
  }

  @Test
  void testExceptionToString() {
    RestApiVaultException exception = new RestApiVaultException("Test error");

    String toString = exception.toString();

    assertNotNull(toString);
    assertTrue(toString.contains("RestApiVaultException"));
  }
}
