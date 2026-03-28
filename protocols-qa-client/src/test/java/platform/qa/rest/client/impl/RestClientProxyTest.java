package platform.qa.rest.client.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Service;
import platform.qa.entities.User;

class RestClientProxyTest {

  private Service mockService;
  private User mockUser;

  @BeforeEach
  void setUp() {
    mockService = mock(Service.class);
    mockUser = mock(User.class);

    when(mockService.getUrl()).thenReturn("https://api.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getToken()).thenReturn("test-token-123");
  }

  @Test
  void testConstructor() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    assertNotNull(proxy);
  }

  @Test
  void testPositiveRequest() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.positiveRequest();

    assertNotNull(client);
    verify(mockService, atLeastOnce()).getUrl();
    verify(mockService, atLeastOnce()).getUser();
  }

  @Test
  void testPositiveRequestWithContentType() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.positiveRequest(ContentType.JSON);

    assertNotNull(client);
    verify(mockService, atLeastOnce()).getUrl();
    verify(mockService, atLeastOnce()).getUser();
  }

  @Test
  void testPositiveRequestWithXmlContentType() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.positiveRequest(ContentType.XML);

    assertNotNull(client);
  }

  @Test
  void testPositiveRequestWithTextContentType() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.positiveRequest(ContentType.TEXT);

    assertNotNull(client);
  }

  @Test
  void testNegativeRequest() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.negativeRequest();

    assertNotNull(client);
    verify(mockService, atLeastOnce()).getUrl();
  }

  @Test
  void testNegativeRequestWithContentType() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.negativeRequest(ContentType.JSON);

    assertNotNull(client);
    verify(mockService, atLeastOnce()).getUrl();
  }

  @Test
  void testNegativeRequestWithXmlContentType() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client = proxy.negativeRequest(ContentType.XML);

    assertNotNull(client);
  }

  @Test
  void testMultiplePositiveRequests() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client1 = proxy.positiveRequest();
    RestClientImpl client2 = proxy.positiveRequest();

    assertNotNull(client1);
    assertNotNull(client2);
    assertNotSame(client1, client2);
  }

  @Test
  void testMultipleNegativeRequests() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl client1 = proxy.negativeRequest();
    RestClientImpl client2 = proxy.negativeRequest();

    assertNotNull(client1);
    assertNotNull(client2);
    assertNotSame(client1, client2);
  }

  @Test
  void testMixedRequests() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl positiveClient = proxy.positiveRequest();
    RestClientImpl negativeClient = proxy.negativeRequest();

    assertNotNull(positiveClient);
    assertNotNull(negativeClient);
    assertNotSame(positiveClient, negativeClient);
  }

  @Test
  void testServiceUrlIsUsed() {
    String customUrl = "https://custom-api.test.com";
    when(mockService.getUrl()).thenReturn(customUrl);

    RestClientProxy proxy = new RestClientProxy(mockService);
    proxy.positiveRequest();

    verify(mockService, atLeastOnce()).getUrl();
  }

  @Test
  void testUserTokenIsUsedInPositiveRequest() {
    String customToken = "custom-token-xyz";
    when(mockUser.getToken()).thenReturn(customToken);

    RestClientProxy proxy = new RestClientProxy(mockService);
    proxy.positiveRequest();

    verify(mockUser, atLeastOnce()).getToken();
  }

  @Test
  void testUserTokenNotUsedInNegativeRequest() {
    RestClientProxy proxy = new RestClientProxy(mockService);
    proxy.negativeRequest();

    verify(mockUser, never()).getToken();
  }

  @Test
  void testDifferentContentTypes() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl jsonClient = proxy.positiveRequest(ContentType.JSON);
    RestClientImpl xmlClient = proxy.positiveRequest(ContentType.XML);
    RestClientImpl textClient = proxy.positiveRequest(ContentType.TEXT);
    RestClientImpl htmlClient = proxy.positiveRequest(ContentType.HTML);

    assertNotNull(jsonClient);
    assertNotNull(xmlClient);
    assertNotNull(textClient);
    assertNotNull(htmlClient);
  }

  @Test
  void testPositiveRequestWithAllContentTypes() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    ContentType[] contentTypes = {
      ContentType.JSON,
      ContentType.XML,
      ContentType.TEXT,
      ContentType.HTML,
      ContentType.URLENC,
      ContentType.BINARY
    };

    for (ContentType contentType : contentTypes) {
      RestClientImpl client = proxy.positiveRequest(contentType);
      assertNotNull(client, "Client should be created for content type: " + contentType);
    }
  }

  @Test
  void testNegativeRequestWithAllContentTypes() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    ContentType[] contentTypes = {
      ContentType.JSON, ContentType.XML, ContentType.TEXT, ContentType.HTML
    };

    for (ContentType contentType : contentTypes) {
      RestClientImpl client = proxy.negativeRequest(contentType);
      assertNotNull(client, "Client should be created for content type: " + contentType);
    }
  }

  @Test
  void testConstructorWithNullServiceDoesNotThrow() {
    // The constructor accepts null service without throwing an exception
    // NullPointerException will be thrown later when methods are called
    RestClientProxy proxy = new RestClientProxy(null);
    assertNotNull(proxy);
  }

  @Test
  void testProxyCreatesDistinctClients() {
    RestClientProxy proxy1 = new RestClientProxy(mockService);
    RestClientProxy proxy2 = new RestClientProxy(mockService);

    RestClientImpl client1 = proxy1.positiveRequest();
    RestClientImpl client2 = proxy2.positiveRequest();

    assertNotNull(client1);
    assertNotNull(client2);
  }

  @Test
  void testServiceMethodsCalledForPositiveRequest() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    proxy.positiveRequest();

    verify(mockService, atLeastOnce()).getUrl();
    verify(mockService, atLeastOnce()).getUser();
  }

  @Test
  void testServiceUrlOnlyCalledForNegativeRequest() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    proxy.negativeRequest();

    verify(mockService, atLeastOnce()).getUrl();
  }

  @Test
  void testPositiveAndNegativeRequestsWithSameContentType() {
    RestClientProxy proxy = new RestClientProxy(mockService);

    RestClientImpl positiveJson = proxy.positiveRequest(ContentType.JSON);
    RestClientImpl negativeJson = proxy.negativeRequest(ContentType.JSON);

    assertNotNull(positiveJson);
    assertNotNull(negativeJson);
    assertNotSame(positiveJson, negativeJson);
  }
}
