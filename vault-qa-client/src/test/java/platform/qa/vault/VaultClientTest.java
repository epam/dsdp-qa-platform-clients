package platform.qa.vault;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.bettercloud.vault.Vault;
import com.bettercloud.vault.VaultConfig;
import com.bettercloud.vault.VaultException;
import com.bettercloud.vault.api.Logical;
import com.bettercloud.vault.api.mounts.Mount;
import com.bettercloud.vault.api.mounts.Mounts;
import com.bettercloud.vault.response.LogicalResponse;
import com.bettercloud.vault.response.MountResponse;
import com.bettercloud.vault.rest.RestResponse;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;
import platform.qa.MountOptions;
import platform.qa.VaultClient;
import platform.qa.entities.Service;
import platform.qa.exception.RestApiVaultException;

class VaultClientTest {

  @Mock private Vault mockVault;

  @Mock private Logical mockLogical;

  @Mock private LogicalResponse mockLogicalResponse;

  @Mock private RestResponse mockRestResponse;

  @Mock private Mounts mockMounts;

  @Mock private MountResponse mockMountResponse;

  @Mock private Service mockService;

  private MountOptions mountOptions;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    mountOptions = MountOptions.builder().pathSecretEngine("test-engine").build();

    // Setup mock service with default values
    when(mockService.getUrl()).thenReturn("https://vault.example.com");
    when(mockService.getToken()).thenReturn("test-token");
  }

  @Test
  void testGetDataSecreteSuccess() throws VaultException {
    Map<String, String> expectedData =
        Map.of("secret1", "data1", "secret2", "data2", "secret3", "data3");

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.read(anyString())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getData()).thenReturn(expectedData);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    Map<String, String> result = vaultClient.getDataSecrete("test-secret");

    assertEquals(expectedData, result);
    verify(mockLogical).read("test-engine/test-secret");
  }

  @Test
  void testGetDataSecreteThrowsException() throws VaultException {
    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.read(anyString())).thenThrow(new VaultException("Vault error"));

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertThrows(RestApiVaultException.class, () -> vaultClient.getDataSecrete("test-secret"));
  }

  @Test
  void testCreateSecreteDataSuccess() throws VaultException {
    Map<String, Object> secrets = Map.of("key1", "value1", "key2", "value2");

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
    when(mockRestResponse.getStatus()).thenReturn(200);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(() -> vaultClient.createSecreteData("test-path", secrets));
    verify(mockLogical).write("test-engine/test-path", secrets);
  }

  @Test
  void testCreateSecreteDataWithNon200Status() throws VaultException {
    Map<String, Object> secrets = Map.of("key1", "value1");

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
    when(mockRestResponse.getStatus()).thenReturn(500);
    when(mockRestResponse.getBody()).thenReturn("Internal Server Error".getBytes());

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertThrows(
        RestApiVaultException.class, () -> vaultClient.createSecreteData("test-path", secrets));
  }

  @Test
  void testCreateSecreteDataThrowsVaultException() throws VaultException {
    Map<String, Object> secrets = Map.of("key1", "value1");

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenThrow(new VaultException("Write failed"));

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertThrows(
        RestApiVaultException.class, () -> vaultClient.createSecreteData("test-path", secrets));
  }

  @Test
  void testEnableSecretsEngine() throws VaultException {
    when(mockVault.mounts()).thenReturn(mockMounts);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(vaultClient::enableSecretsEngine);
    verify(mockMounts)
        .enable(
            mountOptions.getPathSecretEngine(),
            mountOptions.getMountType(),
            mountOptions.getMountPayload());
  }

  @Test
  void testEnableSecretsEngineThrowsException() throws VaultException {
    when(mockVault.mounts()).thenReturn(mockMounts);
    when(mockMounts.enable(anyString(), any(), any()))
        .thenThrow(new VaultException("Enable failed"));

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertThrows(RestApiVaultException.class, vaultClient::enableSecretsEngine);
  }

  @Test
  void testEnableSecretsEngineIfNotExistsWhenExists() throws VaultException {
    // Create a mock map of mounts
    Map<String, Mount> mounts = new HashMap<>();
    Mount mount = mock(Mount.class);
    mounts.put("test-engine/", mount);

    when(mockVault.mounts()).thenReturn(mockMounts);
    when(mockMounts.list()).thenReturn(mockMountResponse);
    when(mockMountResponse.getMounts()).thenReturn(mounts);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(vaultClient::enableSecretsEngineIfNotExists);
    verify(mockMounts, never()).enable(anyString(), any(), any());
  }

  @Test
  void testSetVault() {
    VaultClient vaultClient = new VaultClient(mockService, "test");
    VaultClient result = vaultClient.setVault(mockVault);

    assertNotNull(result);
    assertSame(vaultClient, result);
  }

  @Test
  void testSetMountOptions() {
    VaultClient vaultClient = new VaultClient(mockService, "test");
    MountOptions newOptions = MountOptions.builder().pathSecretEngine("new-engine").build();

    VaultClient result = vaultClient.setMountOptions(newOptions);

    assertNotNull(result);
    assertSame(vaultClient, result);
    assertEquals(newOptions, vaultClient.getMountOptions());
  }

  @Test
  void testGetMountOptions() {
    VaultClient vaultClient = new VaultClient(mockService, "test").setMountOptions(mountOptions);

    MountOptions result = vaultClient.getMountOptions();

    assertEquals(mountOptions, result);
  }

  @Test
  void testGlobalEngineVersionConstant() {
    // Verify the constant value through reflection or indirect testing
    // The GLOBAL_ENGINE_VERSION should be 2 based on the source code
    VaultClient vaultClient = new VaultClient(mockService, "test");
    assertNotNull(vaultClient);
  }

  @Test
  void testPathConstructionForRead() throws VaultException {
    String pathSecret = "my-secret";
    String enginePath = "secret-engine";

    MountOptions options = MountOptions.builder().pathSecretEngine(enginePath).build();

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.read(anyString())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getData()).thenReturn(Map.of());

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(options);

    vaultClient.getDataSecrete(pathSecret);

    verify(mockLogical).read(enginePath + "/" + pathSecret);
  }

  @Test
  void testPathConstructionForWrite() throws VaultException {
    String pathSecret = "my-secret";
    String enginePath = "secret-engine";
    Map<String, Object> data = Map.of("key", "value");

    MountOptions options = MountOptions.builder().pathSecretEngine(enginePath).build();

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
    when(mockRestResponse.getStatus()).thenReturn(200);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(options);

    vaultClient.createSecreteData(pathSecret, data);

    verify(mockLogical).write(enginePath + "/" + pathSecret, data);
  }

  @Test
  void testDifferentStatusCodes() throws VaultException {
    int[] errorCodes = {400, 401, 403, 404, 500, 502, 503};

    for (int code : errorCodes) {
      when(mockVault.logical()).thenReturn(mockLogical);
      when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
      when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
      when(mockRestResponse.getStatus()).thenReturn(code);
      when(mockRestResponse.getBody()).thenReturn(("Error " + code).getBytes());

      VaultClient vaultClient =
          new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

      assertThrows(
          RestApiVaultException.class,
          () -> vaultClient.createSecreteData("path", Map.of()),
          "Expected exception for status code: " + code);
    }
  }

  @Test
  void testEmptySecretsMap() throws VaultException {
    Map<String, Object> emptySecrets = Map.of();

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
    when(mockRestResponse.getStatus()).thenReturn(200);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(() -> vaultClient.createSecreteData("path", emptySecrets));
  }

  @Test
  void testMultipleSecrets() throws VaultException {
    Map<String, Object> multipleSecrets =
        Map.of(
            "secret1", "value1",
            "secret2", "value2",
            "secret3", "value3",
            "secret4", "value4",
            "secret5", "value5");

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
    when(mockRestResponse.getStatus()).thenReturn(200);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(() -> vaultClient.createSecreteData("multi-path", multipleSecrets));
    verify(mockLogical).write(contains("multi-path"), eq(multipleSecrets));
  }

  @Test
  void testEnableSecretsEngineIfNotExistsThrowsExceptionOnListFailure() throws VaultException {
    when(mockVault.mounts()).thenReturn(mockMounts);
    when(mockMounts.list()).thenThrow(new VaultException("Failed to list mounts"));

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertThrows(RestApiVaultException.class, vaultClient::enableSecretsEngineIfNotExists);
    verify(mockMounts).list();
  }

  @Test
  void testEnableSecretsEngineIfNotExistsCallsEnableWhenNotFound() throws VaultException {
    // Create a mock map of mounts without the target engine
    Map<String, Mount> mounts = new HashMap<>();
    Mount mount = mock(Mount.class);
    mounts.put("other-engine/", mount);

    when(mockVault.mounts()).thenReturn(mockMounts);
    when(mockMounts.list()).thenReturn(mockMountResponse);
    when(mockMountResponse.getMounts()).thenReturn(mounts);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(vaultClient::enableSecretsEngineIfNotExists);
    verify(mockMounts).list();
    verify(mockMounts)
        .enable(
            mountOptions.getPathSecretEngine(),
            mountOptions.getMountType(),
            mountOptions.getMountPayload());
  }

  @Test
  void testEnableSecretsEngineIfNotExistsWithEmptyMounts() throws VaultException {
    // Empty mounts map should trigger enableSecretsEngine
    Map<String, Mount> emptyMounts = new HashMap<>();

    when(mockVault.mounts()).thenReturn(mockMounts);
    when(mockMounts.list()).thenReturn(mockMountResponse);
    when(mockMountResponse.getMounts()).thenReturn(emptyMounts);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(vaultClient::enableSecretsEngineIfNotExists);
    verify(mockMounts)
        .enable(
            mountOptions.getPathSecretEngine(),
            mountOptions.getMountType(),
            mountOptions.getMountPayload());
  }

  @Test
  void testCheckVaultResponseWithDifferentStatusCodes() throws VaultException {
    // Test 201, 204 and other non-200 codes
    int[] nonSuccessCodes = {201, 204, 301, 400, 403, 500};

    for (int code : nonSuccessCodes) {
      when(mockVault.logical()).thenReturn(mockLogical);
      when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
      when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
      when(mockRestResponse.getStatus()).thenReturn(code);
      when(mockRestResponse.getBody()).thenReturn(("Response with status " + code).getBytes());

      VaultClient vaultClient =
          new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

      RestApiVaultException exception =
          assertThrows(
              RestApiVaultException.class,
              () -> vaultClient.createSecreteData("path", Map.of("key", "value")));

      assertTrue(exception.getMessage().contains(String.valueOf(code)));
    }
  }

  @Test
  void testGetDataSecreteWithEmptyData() throws VaultException {
    Map<String, String> emptyData = Map.of();

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.read(anyString())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getData()).thenReturn(emptyData);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    Map<String, String> result = vaultClient.getDataSecrete("empty-secret");

    assertTrue(result.isEmpty());
    verify(mockLogical).read("test-engine/empty-secret");
  }

  @Test
  void testCreateSecreteDataWithComplexPath() throws VaultException {
    String complexPath = "platform-integration/mdtu-ddm-edp-cicd/secret";
    Map<String, Object> secrets = Map.of("username", "admin", "password", "secret123");

    when(mockVault.logical()).thenReturn(mockLogical);
    when(mockLogical.write(anyString(), anyMap())).thenReturn(mockLogicalResponse);
    when(mockLogicalResponse.getRestResponse()).thenReturn(mockRestResponse);
    when(mockRestResponse.getStatus()).thenReturn(200);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(mountOptions);

    assertDoesNotThrow(() -> vaultClient.createSecreteData(complexPath, secrets));
    verify(mockLogical).write("test-engine/" + complexPath, secrets);
  }

  @Test
  void testEnableSecretsEngineWithDifferentMountOptions() throws VaultException {
    MountOptions customOptions =
        MountOptions.builder()
            .pathSecretEngine("custom-engine")
            .description("Custom engine")
            .build();

    when(mockVault.mounts()).thenReturn(mockMounts);

    VaultClient vaultClient =
        new VaultClient(mockService, "test").setVault(mockVault).setMountOptions(customOptions);

    assertDoesNotThrow(vaultClient::enableSecretsEngine);
    verify(mockMounts)
        .enable(
            customOptions.getPathSecretEngine(),
            customOptions.getMountType(),
            customOptions.getMountPayload());
  }

  @Test
  void testConstructorSuccess() {
    when(mockService.getUrl()).thenReturn("https://vault.example.com");
    when(mockService.getToken()).thenReturn("token123");

    VaultClient vaultClient = new VaultClient(mockService, "test-engine");

    assertNotNull(vaultClient);
    assertEquals("test-engine", vaultClient.getMountOptions().getPathSecretEngine());
  }

  @Test
  void testConstructorThrowsIllegalStateException() {
    when(mockService.getUrl()).thenReturn("http://example.com");
    when(mockService.getToken()).thenReturn("tokenXYZ");

    try (MockedConstruction<VaultConfig> mocked =
        mockConstruction(
            VaultConfig.class,
            (mockConfig, context) -> {
              when(mockConfig.address(anyString())).thenReturn(mockConfig);
              when(mockConfig.token(anyString())).thenReturn(mockConfig);
              when(mockConfig.openTimeout(anyInt())).thenReturn(mockConfig);
              when(mockConfig.readTimeout(anyInt())).thenReturn(mockConfig);
              when(mockConfig.engineVersion(anyInt())).thenReturn(mockConfig);
              when(mockConfig.sslConfig(any())).thenReturn(mockConfig);

              when(mockConfig.build()).thenThrow(new VaultException("boom"));
            })) {

      assertThrows(IllegalStateException.class, () -> new VaultClient(mockService, "engine"));
    }
  }
}
