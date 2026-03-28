package platform.qa.orchestrator;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.fabric8.kubernetes.api.model.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import platform.qa.entities.User;

class AbstractOrchestratorClientTest {

  private TestableOrchestratorClient orchestratorClient;

  @Mock private Secret mockSecret;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    orchestratorClient = new TestableOrchestratorClient();
  }

  @Test
  void testDecodeBase64WithValidValue() {
    String encoded =
        Base64.getEncoder().encodeToString("test-value".getBytes(StandardCharsets.UTF_8));
    String decoded = orchestratorClient.publicDecodeBase64(encoded);

    assertEquals("test-value", decoded);
  }

  @Test
  void testDecodeBase64WithNull() {
    String decoded = orchestratorClient.publicDecodeBase64(null);

    assertNull(decoded);
  }

  @Test
  void testDecodeUserCredentialsWithLogin() {
    Map<String, String> data = new HashMap<>();
    data.put(
        "username",
        Base64.getEncoder().encodeToString("testuser".getBytes(StandardCharsets.UTF_8)));
    data.put(
        "password",
        Base64.getEncoder().encodeToString("testpass".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    User user = orchestratorClient.publicDecodeUserCredentials(mockSecret, true);

    assertNotNull(user);
    assertEquals("testuser", user.getLogin());
    assertEquals("testpass", user.getPassword());
  }

  @Test
  void testDecodeUserCredentialsWithoutLogin() {
    Map<String, String> data = new HashMap<>();
    data.put(
        "password",
        Base64.getEncoder().encodeToString("testpass".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    User user = orchestratorClient.publicDecodeUserCredentials(mockSecret, false);

    assertNotNull(user);
    assertNull(user.getLogin());
    assertEquals("testpass", user.getPassword());
  }

  @Test
  void testDecodeUserCredentialsWithNullSecret() {
    assertThrows(
        IllegalStateException.class,
        () -> orchestratorClient.publicDecodeUserCredentials(null, true));
  }

  @Test
  void testDecodeUserCredentialsWithNullData() {
    when(mockSecret.getData()).thenReturn(null);

    assertThrows(
        IllegalStateException.class,
        () -> orchestratorClient.publicDecodeUserCredentials(mockSecret, true));
  }

  @Test
  void testDecodeUserCredentialsWithUserKeyVariations() {
    // Test with "user" key
    Map<String, String> data = new HashMap<>();
    data.put(
        "user", Base64.getEncoder().encodeToString("testuser".getBytes(StandardCharsets.UTF_8)));
    data.put(
        "password",
        Base64.getEncoder().encodeToString("testpass".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    User user = orchestratorClient.publicDecodeUserCredentials(mockSecret, true);

    assertNotNull(user);
    assertEquals("testuser", user.getLogin());
    assertEquals("testpass", user.getPassword());
  }

  @Test
  void testDecodeUserCredentialsWithoutUserKey() {
    Map<String, String> data = new HashMap<>();
    data.put(
        "password",
        Base64.getEncoder().encodeToString("testpass".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    assertThrows(
        IllegalStateException.class,
        () -> orchestratorClient.publicDecodeUserCredentials(mockSecret, true));
  }

  @Test
  void testGetTokenVaultCommonWithValidToken() {
    Map<String, String> data = new HashMap<>();
    data.put(
        "token",
        Base64.getEncoder().encodeToString("test-token-123".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    String token = orchestratorClient.publicGetTokenVaultCommon(name -> mockSecret, "test-secret");

    assertEquals("test-token-123", token);
  }

  @Test
  void testGetTokenVaultCommonWithUppercaseToken() {
    Map<String, String> data = new HashMap<>();
    data.put(
        "TOKEN",
        Base64.getEncoder().encodeToString("test-token-456".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    String token = orchestratorClient.publicGetTokenVaultCommon(name -> mockSecret, "test-secret");

    assertEquals("test-token-456", token);
  }

  @Test
  void testGetTokenVaultCommonWithNullSecret() {
    assertThrows(
        IllegalStateException.class,
        () -> orchestratorClient.publicGetTokenVaultCommon(name -> null, "test-secret"));
  }

  @Test
  void testGetTokenVaultCommonWithEmptyData() {
    when(mockSecret.getData()).thenReturn(new HashMap<>());

    assertThrows(
        IllegalStateException.class,
        () -> orchestratorClient.publicGetTokenVaultCommon(name -> mockSecret, "test-secret"));
  }

  @Test
  void testGetTokenVaultCommonWithNoTokenKey() {
    Map<String, String> data = new HashMap<>();
    data.put(
        "password",
        Base64.getEncoder().encodeToString("not-a-token".getBytes(StandardCharsets.UTF_8)));

    when(mockSecret.getData()).thenReturn(data);

    assertThrows(
        IllegalStateException.class,
        () -> orchestratorClient.publicGetTokenVaultCommon(name -> mockSecret, "test-secret"));
  }

  // ========== Tests for performPortForwardingCommon ==========

  @Test
  void testPerformPortForwardingCommon_filtersEmptyStrings() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route1");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    when(mockContainerStatus.getReady()).thenReturn(true);
    when(mockStatus.getContainerStatuses()).thenReturn(List.of(mockContainerStatus));

    String podLabel = "app=test, , ,label2=value";

    java.util.function.Function<String, List<Pod>> listPodsFunction =
        label -> {
          if (label.equals("app=test")) {
            return List.of(mockPod);
          }
          return List.of();
        };

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {
          // Mock port forwarding - do nothing
        };

    // This should work - empty strings filtered out, "app=test" finds the pod
    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", podLabel, "route1", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  @Test
  void testPerformPortForwardingCommon_filteredPodsEmpty() {
    Pod mockPod1 = mock(Pod.class);
    Pod mockPod2 = mock(Pod.class);
    ObjectMeta mockMetadata1 = mock(ObjectMeta.class);
    ObjectMeta mockMetadata2 = mock(ObjectMeta.class);

    when(mockPod1.getMetadata()).thenReturn(mockMetadata1);
    when(mockMetadata1.getName()).thenReturn("pod-without-matching-route");

    when(mockPod2.getMetadata()).thenReturn(mockMetadata2);
    when(mockMetadata2.getName()).thenReturn("another-pod-no-match");

    // Pods exist with the label, but none contain the route string
    java.util.function.Function<String, List<Pod>> listPodsFunction =
        label -> List.of(mockPod1, mockPod2);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {
          // Mock port forwarding
        };

    RuntimeException exception =
        assertThrows(
            RuntimeException.class,
            () ->
                orchestratorClient.publicPerformPortForwardingCommon(
                    "test-namespace",
                    "app=test",
                    "specific-route",
                    8080,
                    listPodsFunction,
                    portForwardFunction));

    // Verify exception message contains expected parts
    assertTrue(exception.getMessage().contains("No pods found with label(s)"));
    assertTrue(exception.getMessage().contains("specific-route"));
    assertTrue(exception.getMessage().contains("pod-without-matching-route"));
    assertTrue(exception.getMessage().contains("another-pod-no-match"));
  }

  @Test
  void testPerformPortForwardingCommon_filteredPodsEmptyWithNoAvailablePods() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("pod-xyz");

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    RuntimeException exception =
        assertThrows(
            RuntimeException.class,
            () ->
                orchestratorClient.publicPerformPortForwardingCommon(
                    "test-namespace",
                    "app=test",
                    "non-existent-route",
                    8080,
                    listPodsFunction,
                    portForwardFunction));

    // Verify the reduce operation works and includes pod name
    assertTrue(exception.getMessage().contains("pod-xyz"));
    assertTrue(exception.getMessage().contains("non-existent-route"));
  }

  @Test
  void testPerformPortForwardingCommon_podElementIsNull() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    when(mockContainerStatus.getReady()).thenReturn(true);
    when(mockStatus.getContainerStatuses()).thenReturn(List.of(mockContainerStatus));

    // Use counter to control behavior - return list with null first, then valid pod
    final int[] callCount = {0};
    
    java.util.function.Function<String, List<Pod>> listPodsFunction =
        label -> {
          callCount[0]++;
          if (callCount[0] <= 2) {
            // First calls return valid pod for filtering
            return List.of(mockPod);
          } else {
            // Subsequent calls: alternate between null and valid pod to trigger both conditions
            if (callCount[0] == 3) {
              return java.util.Collections.singletonList(null);
            } else {
              return List.of(mockPod);
            }
          }
        };

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", "app=test", "route", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  @Test
  void testPerformPortForwardingCommon_podStatusIsNull() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus()).thenReturn(null).thenReturn(createReadyPodStatus());

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", "app=test", "route", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  @Test
  void testPerformPortForwardingCommon_containerStatusesIsNull() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    when(mockStatus.getContainerStatuses())
        .thenReturn(null)
        .thenReturn(List.of(createReadyContainerStatus()));

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", "app=test", "route", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  @Test
  void testPerformPortForwardingCommon_containerStatusesIsEmpty() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    when(mockStatus.getContainerStatuses())
        .thenReturn(List.of())
        .thenReturn(List.of(createReadyContainerStatus()));

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", "app=test", "route", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  @Test
  void testPerformPortForwardingCommon_portForwardingFails() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    when(mockContainerStatus.getReady()).thenReturn(true);
    when(mockStatus.getContainerStatuses()).thenReturn(List.of(mockContainerStatus));

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {
          throw new Exception("Port forwarding failed: connection refused");
        };

    RuntimeException exception =
        assertThrows(
            RuntimeException.class,
            () ->
                orchestratorClient.publicPerformPortForwardingCommon(
                    "test-namespace",
                    "app=test",
                    "route",
                    8080,
                    listPodsFunction,
                    portForwardFunction));

    assertTrue(exception.getMessage().contains("Port forwarding failed for pod"));
    assertTrue(exception.getMessage().contains("test-pod-route"));
    assertNotNull(exception.getCause());
    assertEquals("Port forwarding failed: connection refused", exception.getCause().getMessage());
  }

  @Test
  void testPerformPortForwardingCommon_portForwardingFailsWithIOException() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("another-pod-route");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    when(mockContainerStatus.getReady()).thenReturn(true);
    when(mockStatus.getContainerStatuses()).thenReturn(List.of(mockContainerStatus));

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    // PortForwarder that throws IOException
    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {
          throw new java.io.IOException("Network timeout");
        };

    RuntimeException exception =
        assertThrows(
            RuntimeException.class,
            () ->
                orchestratorClient.publicPerformPortForwardingCommon(
                    "test-namespace",
                    "app=prod",
                    "route",
                    9090,
                    listPodsFunction,
                    portForwardFunction));

    assertNotNull(exception);
    assertTrue(exception.getMessage().contains("Port forwarding failed for pod"));
    assertInstanceOf(IOException.class, exception.getCause());
  }

  @Test
  void testPerformPortForwardingCommon_allConditionsCombinations() {
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus())
        .thenReturn(null) // First: status null
        .thenReturn(mockStatus) // Second: status not null
        .thenReturn(mockStatus); // Third: all good
    
    when(mockStatus.getContainerStatuses())
        .thenReturn(null) // First when status not null: containers null  
        .thenReturn(List.of()) // Second: containers empty
        .thenReturn(List.of(mockContainerStatus)); // Third: has containers
    
    when(mockContainerStatus.getReady()).thenReturn(true);

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", "app=test", "route", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  @Test
  void testPerformPortForwardingCommon_containerNotReady() {
    // Test container not ready case
    Pod mockPod = mock(Pod.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus1 = mock(ContainerStatus.class);
    ContainerStatus mockContainerStatus2 = mock(ContainerStatus.class);

    when(mockPod.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getName()).thenReturn("test-pod-route");
    when(mockPod.getStatus()).thenReturn(mockStatus);
    
    // First call: one container not ready, second call: all ready
    when(mockContainerStatus1.getReady()).thenReturn(false).thenReturn(true);
    when(mockContainerStatus2.getReady()).thenReturn(true);
    when(mockStatus.getContainerStatuses())
        .thenReturn(List.of(mockContainerStatus1, mockContainerStatus2));

    java.util.function.Function<String, List<Pod>> listPodsFunction = label -> List.of(mockPod);

    AbstractOrchestratorClient.PortForwarder portForwardFunction =
        (podName, defaultPort, localPort) -> {};

    int port =
        orchestratorClient.publicPerformPortForwardingCommon(
            "test-namespace", "app=test", "route", 8080, listPodsFunction, portForwardFunction);

    assertTrue(port > 0);
  }

  // Helper methods to create mock objects
  private PodStatus createReadyPodStatus() {
    PodStatus mockStatus = mock(PodStatus.class);
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);
    when(mockContainerStatus.getReady()).thenReturn(true);
    when(mockStatus.getContainerStatuses()).thenReturn(List.of(mockContainerStatus));
    return mockStatus;
  }

  private ContainerStatus createReadyContainerStatus() {
    ContainerStatus mockContainerStatus = mock(ContainerStatus.class);
    when(mockContainerStatus.getReady()).thenReturn(true);
    return mockContainerStatus;
  }

  // Test implementation that exposes protected methods
  private static class TestableOrchestratorClient extends AbstractOrchestratorClient {

    public String publicDecodeBase64(String value) {
      return decodeBase64(value);
    }

    public User publicDecodeUserCredentials(Secret secret, boolean includeLogin) {
      return decodeUserCredentials(secret, includeLogin);
    }

    public String publicGetTokenVaultCommon(
        java.util.function.Function<String, Secret> secretFetcher, String secretName) {
      return getTokenVaultCommon(secretFetcher, secretName);
    }

    public int publicPerformPortForwardingCommon(
        String namespace,
        String podLabel,
        String route,
        int defaultPort,
        java.util.function.Function<String, List<Pod>> listPodsFunction,
        PortForwarder portForwardFunction) {
      return performPortForwardingCommon(
          namespace, podLabel, route, defaultPort, listPodsFunction, portForwardFunction);
    }

    @Override
    public String getType() {
      return "test";
    }

    @Override
    public void setClientNamespace(String namespace) {
      // no-op: Tekton client namespace is managed by Kubernetes/OpenShift context
    }

    @Override
    public String getNamespace() {
      return "test-namespace";
    }

    @Override
    public PodList getPodList(String namespace) {
      return null;
    }

    @Override
    public List<Pod> getPodsWithNoJobOwner(String namespace) {
      return null;
    }

    @Override
    public List<PersistentVolumeClaim> getPersistentVolumeClaims(String namespace) {
      return null;
    }

    @Override
    public HashMap<String, String> getRoutes() {
      return null;
    }

    @Override
    public void clearRoutesCache(String namespace) {
      // no-op: route cache is not used or is managed externally
    }

    @Override
    public User getCredentials(String secretName) {
      return null;
    }

    @Override
    public User getCredentialsWithoutLogin(String secretName) {
      return null;
    }

    @Override
    public String getTokenVault(String secretName) {
      return null;
    }

    @Override
    public List<Boolean> getPodStatusByLabel(String podLabels) {
      return null;
    }

    @Override
    public Pod getPodByName(String name) {
      return null;
    }

    @Override
    public Map<String, String> getConfigurationMap(String configMapName) {
      return null;
    }

    @Override
    public int performPortForwarding(String podLabel, String route, int defaultPort) {
      return 0;
    }

    @Override
    public Map<String, String> getSecretsByName(String secretName) {
      return null;
    }

    @Override
    public Namespace getNamespaceByName(String name) {
      return null;
    }

    @Override
    public List<io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource>
        getClusterSources() {
      return null;
    }

    @Override
    public List<Pod> getCustomResourceDefinitions(String namespace, String definitionName) {
      return null;
    }

    @Override
    public List<Pod> getCephObjectStores(String namespace) {
      return null;
    }

    @Override
    public List<Pod> getBackupStorageLocations(String namespace) {
      return null;
    }

    @Override
    public io.fabric8.openshift.api.model.Route createCentralWiremockRoute(String clusterName) {
      return null;
    }

    @Override
    public void runCleanUpJob(Boolean deleteRepository) {
      // no-op: managed by Kubernetes/OpenShift context
    }

    @Override
    public void runRegistryRegulationsBuildPipeline() {
      // no-op: managed by Kubernetes/OpenShift context
    }

    @Override
    public void runDataModelBuildPipeline() {
      // no-op: managed by Kubernetes/OpenShift context
    }

    @Override
    public String runHistoryExcerptorPipeline(String uuid, String tableName) {
      return null;
    }

    @Override
    public void waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted() {
      // no-op: managed by Kubernetes/OpenShift context
    }

    @Override
    public void waitForLatestRegistryRegulationsBuildPipelineToBeCompleted() {
      // no-op: managed by Kubernetes/OpenShift context
    }

    @Override
    public void abortRegistryRegulationsCodeReviewPipelines() {
      // no-op: managed by Kubernetes/OpenShift context
    }

    @Override
    public void abortRegistryRegulationsBuildPipelines() {
      // no-op: managed by Kubernetes/OpenShift context
    }
  }
}
