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
import static org.mockito.Mockito.*;

import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.response.ResponseBodyExtractionOptions;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import platform.qa.entities.Service;

class SoapClientTest {

  private static final String TEST_URL = "http://test-soap-service.com";
  private static final String CUSTOM_CONTENT_TYPE = "application/soap+xml";
  @Mock private Service mockService;
  private AutoCloseable closeable;

  @BeforeEach
  void setUp() {
    closeable = MockitoAnnotations.openMocks(this);
    when(mockService.getUrl()).thenReturn(TEST_URL);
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
    // Covers: SoapClient(Service) constructor and init(String url) method
    SoapClient client = new SoapClient(mockService);

    assertNotNull(client);
    verify(mockService).getUrl();
  }

  @Test
  void testConstructorWithServiceAndContentType() {
    // Covers: SoapClient(Service, String) constructor and init(String url, String contentType)
    // method
    SoapClient client = new SoapClient(mockService, CUSTOM_CONTENT_TYPE);

    assertNotNull(client);
    verify(mockService).getUrl();
  }

  @Test
  void testConstructorWithNullService() {
    // Covers null handling in constructor
    assertThrows(NullPointerException.class, () -> new SoapClient(null));
  }

  @Test
  void testConstructorWithNullServiceAndContentType() {
    // Covers null handling in constructor with contentType
    assertThrows(NullPointerException.class, () -> new SoapClient(null, CUSTOM_CONTENT_TYPE));
  }

  @Test
  void testConstructorWithEmptyContentType() {
    // Covers edge case with empty string contentType
    SoapClient client = new SoapClient(mockService, "");

    assertNotNull(client);
    verify(mockService).getUrl();
  }

  @Test
  void testConstructorWithNullContentType() {
    // Covers edge case with null contentType
    SoapClient client = new SoapClient(mockService, null);

    assertNotNull(client);
    verify(mockService).getUrl();
  }

  // ========== Test for post method ==========

  @Test
  void testPost_coversLogInfo() {
    // Covers: log.info line in post() method
    SoapClient client = new SoapClient(mockService);
    SoapClient spyClient = spy(client);

    // Mock waitFor to avoid real HTTP calls
    Response mockResponse = mock(Response.class);
    ValidatableResponse mockValidatableResponse = mock(ValidatableResponse.class);
    io.restassured.response.ExtractableResponse mockExtractableResponse =
        mock(io.restassured.response.ExtractableResponse.class);
    ResponseBodyExtractionOptions mockBody = mock(ResponseBodyExtractionOptions.class);

    when(mockResponse.then()).thenReturn(mockValidatableResponse);
    when(mockValidatableResponse.statusCode(200)).thenReturn(mockValidatableResponse);
    when(mockValidatableResponse.extract()).thenReturn(mockExtractableResponse);
    when(mockExtractableResponse.body()).thenReturn(mockBody);

    doReturn(mockResponse)
        .when(spyClient)
        .waitFor(any(RequestSpecification.class), eq(Method.POST), anyString());

    String payload = "<?xml version=\"1.0\"?><soap:Envelope></soap:Envelope>";
    String url = "/api/soap";

    // Call the method - covers log.info line
    ResponseBodyExtractionOptions result = spyClient.post(payload, url);

    assertNotNull(result);
    verify(spyClient).waitFor(any(RequestSpecification.class), eq(Method.POST), eq(url));
  }
}
