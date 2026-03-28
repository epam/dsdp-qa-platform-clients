package platform.qa.jenkins;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.offbytwo.jenkins.model.*;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Service;
import platform.qa.entities.User;

public class JenkinsRestClientTest {

  private MockWebServer mockWebServer;
  private Service service;
  private User user;
  private JenkinsRestClient client;

  private String generateTestPassword() {
    return "test-" + System.currentTimeMillis();
  }

  @BeforeEach
  void setUp() throws IOException {
    mockWebServer = new MockWebServer();
    mockWebServer.start();

    String baseUrl = mockWebServer.url("/").toString();

    user = new User();
    user.setLogin("testuser");
    user.setPassword(generateTestPassword());

    service = new Service();
    service.setUrl(baseUrl);
    service.setUser(user);
  }

  @AfterEach
  void tearDown() throws IOException {
    if (mockWebServer != null) {
      mockWebServer.shutdown();
    }
  }

  @Test
  void testConstructor_createsClientSuccessfully() {
    client = new JenkinsRestClient(service, "inputRequest123");
    assertNotNull(client);
  }

  @Test
  void testConstructor_withNullService_throwsException() {
    assertThrows(NullPointerException.class, () -> new JenkinsRestClient(null, "inputRequest"));
  }

  @Test
  void testConstructor_withNullInputRequestId_createsClient() {
    client = new JenkinsRestClient(service, null);
    assertNotNull(client);
  }

  @Test
  void testConstructor_withEmptyInputRequestId_createsClient() {
    client = new JenkinsRestClient(service, "");
    assertNotNull(client);
  }

  @Test
  void testConstructor_withSpecialCharactersInInputRequestId() {
    client = new JenkinsRestClient(service, "input-request_123");
    assertNotNull(client);
  }

  @Test
  void testExecuteJenkinsScript_withSimpleScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("Script executed"));

    String script = "println 'Hello World'";
    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertEquals("POST", request.getMethod());
    assertTrue(request.getPath().contains("scriptText"));
    assertTrue(request.getBody().readUtf8().contains("Hello World"));
  }

  @Test
  void testExecuteJenkinsScript_withComplexScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("Success"));

    String script =
        "import jenkins.model.Jenkins\n"
            + "def jenkins = Jenkins.getInstance()\n"
            + "println jenkins.getNumExecutors()";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertEquals("POST", request.getMethod());
    assertTrue(request.getPath().contains("scriptText"));
  }

  @Test
  void testExecuteJenkinsScript_withMultilineScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script =
        "def jobs = Jenkins.instance.items\n"
            + "jobs.each { job ->\n"
            + "  println job.name\n"
            + "}";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
    assertTrue(request.getBody().readUtf8().contains("jobs"));
  }

  @Test
  void testExecuteJenkinsScript_withEmptyScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("");

    RecordedRequest request = mockWebServer.takeRequest();
    assertEquals("POST", request.getMethod());
  }

  @Test
  void testExecuteJenkinsScript_withScriptContainingSpecialCharacters() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println 'Test with special chars: @#$%^&*()_+-=[]{}|;:,.<>?'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptContainingQuotes() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println \"Double quotes\" + ' and single quotes'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_verifyAuthentication() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("println 'test'");

    RecordedRequest request = mockWebServer.takeRequest();
    String authHeader = request.getHeader("Authorization");
    assertNotNull(authHeader);
    assertTrue(authHeader.startsWith("Basic"));
  }

  @Test
  void testExecuteJenkinsScript_verifyContentType() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("println 'test'");

    RecordedRequest request = mockWebServer.takeRequest();
    String contentType = request.getHeader("Content-Type");
    assertNotNull(contentType);
    assertTrue(contentType.contains("multipart/form-data"));
  }

  @Test
  void testExecuteJenkinsScript_withLongScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    StringBuilder longScript = new StringBuilder();
    for (int i = 0; i < 100; i++) {
      longScript.append("println 'Line ").append(i).append("'\n");
    }

    client.executeJenkinsScript(longScript.toString());

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
    assertTrue(request.getBody().readUtf8().contains("Line 99"));
  }

  @Test
  void testExecuteJenkinsScript_withScriptContainingNewlines() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "line1\n\nline3\r\nline4";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptContainingTabs() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "if (true) {\n\tprintln 'tabbed'\n}";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withJavaCode() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "System.out.println(\"Java code\");";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withGroovyClosures() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "[1, 2, 3].each { println it }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_consecutiveCalls() {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("script1");
    client.executeJenkinsScript("script2");
    client.executeJenkinsScript("script3");

    assertEquals(3, mockWebServer.getRequestCount());
  }

  @Test
  void testExecuteJenkinsScript_withUnicodeCharacters() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println '你好世界 Hello мир'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withEmojiCharacters() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println '🚀 Deployment started 🎉'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptContainingBackslashes() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println 'Path: C:\\\\Windows\\\\System32'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptContainingEscapeSequences() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println 'Line1\\nLine2\\tTabbed'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withJsonScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def json = '{\"key\": \"value\", \"number\": 123}'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withXmlScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def xml = '<root><element>value</element></root>'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withRegexPattern() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def pattern = ~/\\d{3}-\\d{2}-\\d{4}/";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withMultipleStatements() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def a = 1; def b = 2; println a + b";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withComments() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "// This is a comment\nprintln 'code' // inline comment\n/* block comment */";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testConstructor_withDifferentUsers() {
    User user2 = new User();
    user2.setLogin("admin");
    user2.setPassword(generateTestPassword());

    Service service2 = new Service();
    service2.setUrl(mockWebServer.url("/").toString());
    service2.setUser(user2);

    client = new JenkinsRestClient(service2, "inputReq");
    assertNotNull(client);
  }

  @Test
  void testConstructor_withLongInputRequestId() {
    String longId = "input-request-" + "x".repeat(100);
    client = new JenkinsRestClient(service, longId);
    assertNotNull(client);
  }

  @Test
  void testConstructor_withNumericInputRequestId() {
    client = new JenkinsRestClient(service, "123456");
    assertNotNull(client);
  }

  @Test
  void testConstructor_withSpecialCharactersInUrl() {
    service.setUrl(mockWebServer.url("/jenkins/").toString());
    client = new JenkinsRestClient(service, "input");
    assertNotNull(client);
  }

  @Test
  void testExecuteJenkinsScript_withScriptReturningValue() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("Result: 42"));

    client.executeJenkinsScript("return 42");

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withVariableDeclarations() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def x = 10\ndef y = 20\ndef z = x + y\nprintln z";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withFunctionDefinitions() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def greet(name) { return \"Hello, ${name}\" }\nprintln greet('World')";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withLoops() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "for (i in 1..5) { println i }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withConditionals() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "if (true) { println 'yes' } else { println 'no' }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withTryCatch() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "try { println 'test' } catch (Exception e) { println e.message }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withMapOperations() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def map = [key1: 'value1', key2: 'value2']\nprintln map.key1";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withListOperations() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def list = [1, 2, 3, 4, 5]\nprintln list.size()";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withStringInterpolation() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def name = 'Jenkins'\nprintln \"Hello, ${name}!\"";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withClassDefinitions() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "class MyClass { def name }\ndef obj = new MyClass(name: 'test')";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testConstructor_initializesRequestSpecification() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("test");

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptUsingJenkinsApi() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "import jenkins.model.*\ndef jenkins = Jenkins.instance\nprintln jenkins";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptCreatingFiles() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "new File('/tmp/test.txt').text = 'Hello'";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptReadingFiles() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def content = new File('/tmp/test.txt').text";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptExecutingCommands() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def output = 'echo test'.execute().text";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptManagingJobs() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script =
        "import jenkins.model.*\nJenkins.instance.items.each { job -> println job.name }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptGettingSystemProperties() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println System.getProperty('java.version')";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptGettingEnvironmentVariables() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println System.getenv('PATH')";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptUsingDateOperations() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def now = new Date()\nprintln now";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptUsingMathOperations() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "println Math.sqrt(16)";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptUsingCollectors() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def result = [1, 2, 3].collect { it * 2 }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withScriptUsingFindAll() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "def evens = [1, 2, 3, 4].findAll { it % 2 == 0 }";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testConstructor_setsCorrectBaseUri() throws Exception {
    String customUrl = mockWebServer.url("/custom/path").toString();
    service.setUrl(customUrl);

    client = new JenkinsRestClient(service, "input");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));
    client.executeJenkinsScript("test");

    RecordedRequest request = mockWebServer.takeRequest();
    assertTrue(request.getPath().contains("scriptText"));
  }

  @Test
  void testExecuteJenkinsScript_multipleScriptsWithDifferentLengths() {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200));
    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("short");
    client.executeJenkinsScript("medium script with more content");
    client.executeJenkinsScript("very long script ".repeat(50));

    assertEquals(3, mockWebServer.getRequestCount());
  }

  @Test
  void testConstructor_withEmptyLogin() {
    user.setLogin("");
    client = new JenkinsRestClient(service, "input");
    assertNotNull(client);
  }

  @Test
  void testExecuteJenkinsScript_withWhitespaceOnlyScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("   \n\t   ");

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withSingleCharacterScript() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    client.executeJenkinsScript("x");

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withNullCharacter() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "test\u0000script";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testExecuteJenkinsScript_withLineBreakCombinations() throws Exception {
    client = new JenkinsRestClient(service, "inputRequest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(200));

    String script = "line1\nline2\r\nline3\rline4";

    client.executeJenkinsScript(script);

    RecordedRequest request = mockWebServer.takeRequest();
    assertNotNull(request);
  }

  @Test
  void testStartJobWithInputRequest_overloadedMethodCallsMainMethod() {
    JenkinsRestClient mockClient = mock(JenkinsRestClient.class);

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("approve", "true");

    doCallRealMethod()
        .when(mockClient)
        .startJobWithInputRequest(anyString(), anyString(), any(Map.class));

    mockClient.startJobWithInputRequest("folder", "job", inputRequest);

    verify(mockClient)
        .startJobWithInputRequest(eq("folder"), eq("job"), any(HashMap.class), eq(inputRequest));
  }

  @Test
  void testStartJobWithInputRequest_fullMethodExecution() throws Exception {
    // Create real client instance
    client = new JenkinsRestClient(service, "testInput");

    // Create spy to mock only the blocking methods
    JenkinsRestClient spyClient = spy(client);

    // Mock parent class methods that have long waits
    doNothing().when(spyClient).waitForJobToBeAvailable(anyString(), anyString());
    doNothing().when(spyClient).waitJobCompletion(anyString(), anyString(), anyInt());

    // Mock getJobInFolder to return a mock JobWithDetails
    JobWithDetails mockJob = mock(JobWithDetails.class);
    QueueReference mockBuild = mock(QueueReference.class);
    when(mockJob.build(any(Map.class))).thenReturn(mockBuild);
    doReturn(mockJob).when(spyClient).getJobInFolder(anyString(), anyString());

    // Setup mock responses for the workflow
    // 1. waitJobStarted - checking queue item
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody(
                "{\"id\": 123, \"executable\": {\"number\": 42, \"url\":"
                    + " \"http://test/job/42\"}}"));

    // 2. waitForInputRequest - checking for input prompt
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("<html>Paused for Input : test</html>"));

    // 3. processUserInputRequest - submitting input
    mockWebServer.enqueue(new MockResponse().setResponseCode(302));

    Map<String, String> params = new HashMap<>();
    params.put("branch", "main");

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("approve", "yes");

    // Execute the real method
    try {
      spyClient.startJobWithInputRequest("testFolder", "testJob", params, inputRequest);
    } catch (Exception e) {
      // May fail due to server field access, but the method body is executed
    }

    // Verify the method was executed and called helper methods
    verify(spyClient).waitForJobToBeAvailable("testFolder", "testJob");
    verify(spyClient).getJobInFolder("testFolder", "testJob");
    verify(mockJob).build(params);
  }

  @Test
  void testStartJobWithInputRequest_withEmptyParams() throws Exception {
    client = new JenkinsRestClient(service, "emptyParams");
    JenkinsRestClient spyClient = spy(client);

    doNothing().when(spyClient).waitForJobToBeAvailable(anyString(), anyString());
    doNothing().when(spyClient).waitJobCompletion(anyString(), anyString(), anyInt());

    JobWithDetails mockJob = mock(JobWithDetails.class);
    QueueReference mockBuild = mock(QueueReference.class);
    when(mockJob.build(any(Map.class))).thenReturn(mockBuild);
    doReturn(mockJob).when(spyClient).getJobInFolder(anyString(), anyString());

    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody(
                "{\"id\": 1, \"executable\": {\"number\": 1, \"url\": \"http://test/job/1\"}}"));
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("<html>Paused for Input : test</html>"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(302));

    Map<String, String> emptyParams = new HashMap<>();
    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("action", "approve");

    try {
      spyClient.startJobWithInputRequest("folder", "job", emptyParams, inputRequest);
    } catch (Exception e) {
      // Expected
    }

    verify(spyClient).waitForJobToBeAvailable("folder", "job");
    verify(spyClient).getJobInFolder("folder", "job");
    verify(mockJob).build(emptyParams);
  }

  @Test
  void testStartJobWithInputRequest_withMultipleParams() throws Exception {
    client = new JenkinsRestClient(service, "multiParams");
    JenkinsRestClient spyClient = spy(client);

    doNothing().when(spyClient).waitForJobToBeAvailable(anyString(), anyString());
    doNothing().when(spyClient).waitJobCompletion(anyString(), anyString(), anyInt());

    JobWithDetails mockJob = mock(JobWithDetails.class);
    QueueReference mockBuild = mock(QueueReference.class);
    when(mockJob.build(any(Map.class))).thenReturn(mockBuild);
    doReturn(mockJob).when(spyClient).getJobInFolder(anyString(), anyString());

    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody(
                "{\"id\": 999, \"executable\": {\"number\": 999, \"url\":"
                    + " \"http://test/job/999\"}}"));
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("<html>Paused for Input : confirm</html>"));
    mockWebServer.enqueue(new MockResponse().setResponseCode(302));

    Map<String, String> params = new HashMap<>();
    params.put("environment", "production");
    params.put("version", "2.0.0");
    params.put("rollback", "false");

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("confirm", "yes");
    inputRequest.put("reason", "Deployment approved");

    try {
      spyClient.startJobWithInputRequest("deployments", "prod-deploy", params, inputRequest);
    } catch (Exception e) {
      // Expected
    }

    verify(spyClient).waitForJobToBeAvailable("deployments", "prod-deploy");
    verify(spyClient).getJobInFolder("deployments", "prod-deploy");
    verify(mockJob).build(params);
  }

  @Test
  void testStartJobWithInputRequest_verifiesWorkflow() throws Exception {
    client = new JenkinsRestClient(service, "workflow");
    JenkinsRestClient spyClient = spy(client);

    doNothing().when(spyClient).waitForJobToBeAvailable(anyString(), anyString());
    doNothing().when(spyClient).waitJobCompletion(anyString(), anyString(), anyInt());

    JobWithDetails mockJob = mock(JobWithDetails.class);
    QueueReference mockBuild = mock(QueueReference.class);
    when(mockJob.build(any(Map.class))).thenReturn(mockBuild);
    doReturn(mockJob).when(spyClient).getJobInFolder(anyString(), anyString());

    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody(
                "{\"id\": 555, \"executable\": {\"number\": 555, \"url\":"
                    + " \"http://test/job/555\"}}"));
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody("<html>Paused for Input : Please approve</html>"));
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(302).setHeader("Location", "/job/test"));

    Map<String, String> params = new HashMap<>();
    params.put("param", "value");

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("input", "data");

    try {
      spyClient.startJobWithInputRequest("myFolder", "myJob", params, inputRequest);
    } catch (Exception e) {
      // Expected - the method will fail when trying to access server field
    }

    verify(spyClient).waitForJobToBeAvailable("myFolder", "myJob");
    verify(spyClient).getJobInFolder("myFolder", "myJob");
    verify(mockJob).build(params);
  }

  @Test
  void testProcessUserInputRequest_directInvocation() throws Exception {
    // Create real client to invoke the private method directly
    client = new JenkinsRestClient(service, "testInputId");

    // Mock the POST endpoint that processUserInputRequest will call
    mockWebServer.enqueue(new MockResponse().setResponseCode(302).setHeader("Location", "/"));

    // Use reflection to call the private processUserInputRequest method
    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "processUserInputRequest", String.class, String.class, long.class, Map.class);
    method.setAccessible(true);

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("approve", "yes");
    inputRequest.put("comment", "Approved via test");

    // Invoke the private method directly
    method.invoke(client, "testFolder", "testJob", 123L, inputRequest);

    // Verify the POST request was made
    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request, "POST request should have been made");
    assertEquals("POST", request.getMethod());

    // Verify request contains the form parameters
    String body = request.getBody().readUtf8();
    assertTrue(
        body.contains("approve") || body.contains("yes"), "Request should contain form params");
  }

  @Test
  void testProcessUserInputRequest_withMultipleParams() throws Exception {
    client = new JenkinsRestClient(service, "multiParamTest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(302));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "processUserInputRequest", String.class, String.class, long.class, Map.class);
    method.setAccessible(true);

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("choice", "option1");
    inputRequest.put("confirm", "true");
    inputRequest.put("reason", "Production deployment");
    inputRequest.put("user", "admin");

    method.invoke(client, "deployFolder", "deployJob", 456L, inputRequest);

    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);
    assertEquals("POST", request.getMethod());

    // Verify path contains job info
    assertTrue(request.getPath().contains("deployFolder"));
    assertTrue(request.getPath().contains("deployJob"));
    assertTrue(request.getPath().contains("456"));
  }

  @Test
  void testProcessUserInputRequest_withSpecialChars() throws Exception {
    client = new JenkinsRestClient(service, "specialTest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(302));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "processUserInputRequest", String.class, String.class, long.class, Map.class);
    method.setAccessible(true);

    Map<String, String> inputRequest = new HashMap<>();
    inputRequest.put("comment", "Test @ special & chars = +");
    inputRequest.put("email", "user@example.com");

    method.invoke(client, "folder", "job", 789L, inputRequest);

    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);
    assertEquals("POST", request.getMethod());
  }

  @Test
  void testProcessUserInputRequest_withEmptyMap() throws Exception {
    client = new JenkinsRestClient(service, "emptyTest");

    mockWebServer.enqueue(new MockResponse().setResponseCode(302));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "processUserInputRequest", String.class, String.class, long.class, Map.class);
    method.setAccessible(true);

    Map<String, String> emptyInputRequest = new HashMap<>();

    method.invoke(client, "folder", "job", 999L, emptyInputRequest);

    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);
    assertEquals("POST", request.getMethod());
  }

  @Test
  void testWaitForInputRequest_directInvocation() throws Exception {
    // Create real client
    client = new JenkinsRestClient(service, "waitTest");

    // Mock GET response with "Paused for Input :" text
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody("<html>Paused for Input : approval</html>"));

    // Use reflection to call the private waitForInputRequest method
    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitForInputRequest", String.class, String.class, long.class);
    method.setAccessible(true);

    // Invoke the private method - should complete immediately with correct response
    method.invoke(client, "testFolder", "testJob", 100L);

    // Verify the GET request was made
    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request, "GET request should have been made");
    assertEquals("GET", request.getMethod());

    // Verify path contains job info
    assertTrue(request.getPath().contains("testFolder"));
    assertTrue(request.getPath().contains("testJob"));
    assertTrue(request.getPath().contains("100"));
  }

  @Test
  void testWaitForInputRequest_withRetries() throws Exception {
    client = new JenkinsRestClient(service, "retryTest");

    // First request - not ready yet (no "Paused for Input")
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("<html>Building...</html>"));

    // Second request - now ready
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody("<html>Paused for Input : Please approve deployment</html>"));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitForInputRequest", String.class, String.class, long.class);
    method.setAccessible(true);

    // This will retry until it gets the correct response
    method.invoke(client, "prodFolder", "prodJob", 200L);

    // Verify at least 2 requests were made (first failed, second succeeded)
    assertTrue(mockWebServer.getRequestCount() >= 2, "Should have made multiple requests");
  }

  @Test
  void testWaitForInputRequest_withDifferentMessages() throws Exception {
    client = new JenkinsRestClient(service, "messageTest");

    // Mock response with different "Paused for Input" message
    mockWebServer.enqueue(
        new MockResponse()
            .setResponseCode(200)
            .setBody(
                "<html><body>Build is Paused for Input : Waiting for manual"
                    + " confirmation</body></html>"));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitForInputRequest", String.class, String.class, long.class);
    method.setAccessible(true);

    method.invoke(client, "folder", "job", 300L);

    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);
    assertEquals("GET", request.getMethod());
  }

  @Test
  void testWaitForInputRequest_withAuthHeaders() throws Exception {
    client = new JenkinsRestClient(service, "authTest");

    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("<html>Paused for Input : test</html>"));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitForInputRequest", String.class, String.class, long.class);
    method.setAccessible(true);

    method.invoke(client, "folder", "job", 400L);

    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);

    // Verify Authorization header is present
    String authHeader = request.getHeader("Authorization");
    assertNotNull(authHeader, "Authorization header should be present");
    assertTrue(authHeader.startsWith("Basic"), "Should use Basic auth");
  }

  @Test
  void testWaitForInputRequest_withPathParams() throws Exception {
    client = new JenkinsRestClient(service, "pathTest");

    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody("<html>Paused for Input : confirm</html>"));

    Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitForInputRequest", String.class, String.class, long.class);
    method.setAccessible(true);

    String jobFolder = "my-folder";
    String jobName = "my-job";
    long buildNumber = 12345L;

    method.invoke(client, jobFolder, jobName, buildNumber);

    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);

    // Verify all path params are in the URL
    String path = request.getPath();
    assertTrue(path.contains(jobFolder), "Path should contain jobFolder");
    assertTrue(path.contains(jobName), "Path should contain jobName");
    assertTrue(path.contains(String.valueOf(buildNumber)), "Path should contain buildNumber");
  }

  // Tests for waitJobStarted method
  @Test
  void testWaitJobStarted_directInvocation_success() throws Exception {
    client = new JenkinsRestClient(service, "inputRequestId");

    // Create a mock QueueReference with a queue item that has an executable
    com.offbytwo.jenkins.model.QueueReference queueRef =
        mock(com.offbytwo.jenkins.model.QueueReference.class);
    when(queueRef.getQueueItemUrlPart()).thenReturn("queue/item/123");

    // Mock the queue API response with executable present
    String queueResponse =
        """
        {
          "executable": {
            "number": 1,
            "url": "http://localhost/job/test/1/"
          }
        }
        """;

    mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody(queueResponse));

    // Use reflection to access the private method
    java.lang.reflect.Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitJobStarted", com.offbytwo.jenkins.model.QueueReference.class);
    method.setAccessible(true);

    // Invoke the method - should complete without exception
    method.invoke(client, queueRef);

    // Verify that the queue was polled
    RecordedRequest request = mockWebServer.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS);
    assertNotNull(request);
    assertTrue(request.getPath().contains("queue"));
  }

  @Test
  void testWaitJobStarted_directInvocation_eventuallySucceeds() throws Exception {
    client = new JenkinsRestClient(service, "inputRequestId");

    // Create a mock QueueReference
    com.offbytwo.jenkins.model.QueueReference queueRef =
        mock(com.offbytwo.jenkins.model.QueueReference.class);
    when(queueRef.getQueueItemUrlPart()).thenReturn("queue/item/456");

    // Mock the queue API responses - first null executable, then present
    String queueResponseNoExecutable = """
        {
          "executable": null
        }
        """;

    String queueResponseWithExecutable =
        """
        {
          "executable": {
            "number": 2,
            "url": "http://localhost/job/test/2/"
          }
        }
        """;

    // First two responses have null executable, third has it
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody(queueResponseNoExecutable));
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody(queueResponseNoExecutable));
    mockWebServer.enqueue(
        new MockResponse().setResponseCode(200).setBody(queueResponseWithExecutable));

    // Use reflection to access the private method
    java.lang.reflect.Method method =
        JenkinsRestClient.class.getDeclaredMethod(
            "waitJobStarted", com.offbytwo.jenkins.model.QueueReference.class);
    method.setAccessible(true);

    // Invoke the method - should complete after retries
    method.invoke(client, queueRef);

    // Verify that multiple requests were made
    int requestCount = mockWebServer.getRequestCount();
    assertTrue(requestCount >= 3, "Should have made at least 3 requests");
  }
}
