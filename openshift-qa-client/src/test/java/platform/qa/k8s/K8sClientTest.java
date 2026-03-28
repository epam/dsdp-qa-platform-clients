package platform.qa.k8s;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import io.fabric8.kubernetes.api.model.*;
import io.fabric8.kubernetes.api.model.networking.v1.*;
import io.fabric8.kubernetes.client.*;
import io.fabric8.kubernetes.client.dsl.*;
import io.fabric8.openshift.api.model.Route;
import io.fabric8.tekton.client.TektonClient;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;
import platform.qa.entities.Service;
import platform.qa.entities.User;
import platform.qa.oc.TektonClientHelper;

class K8sClientTest {

  @Mock
  private NonNamespaceOperation<Namespace, NamespaceList, Resource<Namespace>> mockNamespaceOp;

  @Mock private Resource<Namespace> mockNamespaceResource;
  @Mock private NamespaceList mockNamespaceList;
  @Mock private Service mockService;
  @Mock private User mockUser;
  @Mock private NetworkAPIGroupDSL mockNetworkDSL;
  @Mock private MixedOperation<Ingress, IngressList, Resource<Ingress>> mockIngressOp;
  @Mock private IngressList mockIngressList;

  @Mock
  private MixedOperation<
          io.fabric8.kubernetes.api.model.Service,
          ServiceList,
          ServiceResource<io.fabric8.kubernetes.api.model.Service>>
      mockServiceOp;

  @Mock private ServiceList mockServiceList;
  @Mock private MixedOperation<Secret, SecretList, Resource<Secret>> mockSecretOp;
  @Mock private Resource<Secret> mockSecretResource;
  @Mock private Secret mockSecret;
  @Mock private MixedOperation<Pod, PodList, PodResource<Pod>> mockPodOp;
  @Mock private PodResource<Pod> mockPodResource;
  @Mock private PodList mockPodList;
  @Mock private MixedOperation<ConfigMap, ConfigMapList, Resource<ConfigMap>> mockConfigMapOp;
  @Mock private ConfigMapList mockConfigMapList;

  @Mock
  private MixedOperation<
          PersistentVolumeClaim, PersistentVolumeClaimList, Resource<PersistentVolumeClaim>>
      mockPvcOp;

  @Mock private PersistentVolumeClaimList mockPvcList;

  private AutoCloseable closeable;

  @BeforeEach
  void setUp() {
    closeable = MockitoAnnotations.openMocks(this);
    K8sClient.clearStaticRoutesCache(null); // Clear cache before each test
  }

  @AfterEach
  void tearDown() throws Exception {
    K8sClient.clearStaticRoutesCache(null); // Clear cache after each test
    if (closeable != null) {
      closeable.close();
    }
  }

  @Test
  void testDeprecatedConstructorWithEmptyNamespace() {
    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.list()).thenReturn(mockNamespaceList);
              when(mockNamespaceList.getItems()).thenReturn(List.of());
            })) {
      assertThrows(IllegalStateException.class, () -> new K8sClient(""));
    }
  }

  @Test
  void testDeprecatedConstructorWithNullNamespace() {
    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.list()).thenReturn(mockNamespaceList);
              when(mockNamespaceList.getItems()).thenReturn(List.of());
            })) {
      assertThrows(IllegalStateException.class, () -> new K8sClient((String) null));
    }
  }

  @Test
  void testDeprecatedConstructorWithValidNamespace() {
    String namespace = "test-namespace";
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName(namespace);
    Namespace ns = new Namespace();
    ns.setMetadata(metadata);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.list()).thenReturn(mockNamespaceList);
              when(mockNamespaceList.getItems()).thenReturn(List.of(ns));
            })) {
      K8sClient client = new K8sClient(namespace);
      assertNotNull(client);
      assertEquals("kubernetes", client.getType());
    }
  }

  @Test
  void testDeprecatedConstructorNamespaceNotFound() {
    String namespace = "missing-namespace";
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName("different-namespace");
    Namespace ns = new Namespace();
    ns.setMetadata(metadata);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.list()).thenReturn(mockNamespaceList);
              when(mockNamespaceList.getItems()).thenReturn(List.of(ns));
            })) {
      assertThrows(IllegalStateException.class, () -> new K8sClient(namespace));
    }
  }

  @Test
  void testConstructorWithServiceAndNamespace() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("service-account");
    when(mockUser.getPassword())
        .thenReturn("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace("test-ns")).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertNotNull(client);
      assertEquals("kubernetes", client.getType());
    }
  }

  @Test
  void testConstructorWithServiceAndEmptyNamespace() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    assertThrows(IllegalStateException.class, () -> new K8sClient(mockService, ""));
  }

  @Test
  void testConstructorWithTokenEmptyNamespace() {
    assertThrows(
        IllegalStateException.class,
        () -> new K8sClient("https://k8s.example.com", "valid-token", ""));
  }

  @Test
  void testConstructorWithTokenEmptyToken() {
    assertThrows(
        IllegalStateException.class, () -> new K8sClient("https://k8s.example.com", "", "test-ns"));
  }

  @Test
  void testConstructorWithTokenSuccessfulConnection() {
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    Namespace ns = new Namespace();
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName(namespace);
    ns.setMetadata(metadata);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get()).thenReturn(ns);
              when(mock.getNamespace()).thenReturn(namespace);
            })) {
      K8sClient client = new K8sClient(masterUrl, token, namespace);
      assertNotNull(client);
      assertEquals("kubernetes", client.getType());
    }
  }

  @Test
  void testConstructorWithTokenUnauthorizedException() {
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("401 Unauthorized"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithTokenForbiddenException() {
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("403 Forbidden"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithTokenCertificateException() {
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("SSL certificate error"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithTokenUnauthorizedWithoutCode() {
    // Covers 4th condition: contains("Unauthorized") without "401"
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("Unauthorized access"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithTokenForbiddenWithoutCode() {
    // Covers 4th condition: contains("Forbidden") without "403"
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("Forbidden request"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithTokenSSLException() {
    // Covers: contains("SSL") without "certificate"
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("SSL handshake failed"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithTokenCertificateWithoutSSL() {
    // Covers: contains("certificate") without "SSL"
    String masterUrl = "https://k8s.example.com";
    String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.signature";
    String namespace = "test-ns";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get())
                  .thenThrow(new KubernetesClientException("certificate validation failed"));
            })) {
      IllegalStateException exception =
          assertThrows(
              IllegalStateException.class, () -> new K8sClient(masterUrl, token, namespace));
      assertTrue(exception.getMessage().contains("Failed to authenticate"));
    }
  }

  @Test
  void testConstructorWithInvalidTokenFormat() {
    // Covers: token.split("\\.").length < 3 (2nd condition)
    String masterUrl = "https://k8s.example.com";
    String token = "invalid.token"; // Only 2 parts, not 3
    String namespace = "test-ns";

    Namespace ns = new Namespace();
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName(namespace);
    ns.setMetadata(metadata);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName(namespace)).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get()).thenReturn(ns);
              when(mock.getNamespace()).thenReturn(namespace);
            })) {
      // Should still create client but log warning about token format
      K8sClient client = new K8sClient(masterUrl, token, namespace);
      assertNotNull(client);
      assertEquals("kubernetes", client.getType());
    }
  }

  @Test
  void testConstructorWithServiceOnly() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inAnyNamespace()).thenReturn(mock);
            })) {
      K8sClient client = new K8sClient(mockService);
      assertNotNull(client);
      assertEquals("kubernetes", client.getType());
    }
  }

  @Test
  void testClearStaticRoutesCacheWithNamespace() {
    // Pre-populate cache
    K8sClient.clearStaticRoutesCache(null);
    K8sClient.clearStaticRoutesCache("test-namespace");

    // This should not throw exception
    assertDoesNotThrow(() -> K8sClient.clearStaticRoutesCache("test-namespace"));
  }

  @Test
  void testClearStaticRoutesCacheWithNull() {
    assertDoesNotThrow(() -> K8sClient.clearStaticRoutesCache(null));
  }

  @Test
  void testGetType() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace("test-ns")).thenReturn(mock);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertEquals("kubernetes", client.getType());
    }
  }

  @Test
  void testSetClientNamespace() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(() -> client.setClientNamespace("new-namespace"));
    }
  }

  @Test
  void testGetPodList() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.pods()).thenReturn(mockPodOp);
              when(mockPodOp.list()).thenReturn(mockPodList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      PodList result = client.getPodList("test-namespace");
      assertNotNull(result);
    }
  }

  @Test
  void testGetPodsWithNoJobOwner() {
    Pod pod1 = new Pod();
    ObjectMeta meta1 = new ObjectMeta();
    meta1.setName("pod1");
    OwnerReference jobOwner = new OwnerReference();
    jobOwner.setKind("Job");
    meta1.setOwnerReferences(List.of(jobOwner));
    pod1.setMetadata(meta1);

    Pod pod2 = new Pod();
    ObjectMeta meta2 = new ObjectMeta();
    meta2.setName("pod2");
    OwnerReference deploymentOwner = new OwnerReference();
    deploymentOwner.setKind("Deployment");
    meta2.setOwnerReferences(List.of(deploymentOwner));
    pod2.setMetadata(meta2);

    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockPodList.getItems()).thenReturn(List.of(pod1, pod2));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.pods()).thenReturn(mockPodOp);
              when(mockPodOp.list()).thenReturn(mockPodList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<Pod> result = client.getPodsWithNoJobOwner("test-namespace");
      assertEquals(1, result.size());
      assertEquals("pod2", result.get(0).getMetadata().getName());
    }
  }

  @Test
  void testGetPersistentVolumeClaims() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.persistentVolumeClaims()).thenReturn(mockPvcOp);
              when(mockPvcOp.list()).thenReturn(mockPvcList);
              when(mockPvcList.getItems()).thenReturn(new ArrayList<>());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<PersistentVolumeClaim> result = client.getPersistentVolumeClaims("test-namespace");
      assertNotNull(result);
    }
  }

  @Test
  void testCreateCentralWiremockRoute() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    Ingress mockIngress = new Ingress();
    ObjectMeta ingressMeta = new ObjectMeta();
    ingressMeta.setName("wiremock");
    ingressMeta.setNamespace("wiremock");
    mockIngress.setMetadata(ingressMeta);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.network()).thenReturn(mockNetworkDSL);
              when(mockNetworkDSL.v1()).thenReturn(mock(V1NetworkAPIGroupDSL.class));
              when(mock(V1NetworkAPIGroupDSL.class).ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.inNamespace("wiremock")).thenReturn(mockIngressOp);
              when(mockIngressOp.createOrReplace(any(Ingress.class))).thenReturn(mockIngress);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");

      // Mock network DSL properly
      V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
      when(client.getK8sClient().network()).thenReturn(mockNetworkDSL);
      when(mockNetworkDSL.v1()).thenReturn(v1Network);
      when(v1Network.ingresses()).thenReturn(mockIngressOp);
      when(mockIngressOp.inNamespace("wiremock")).thenReturn(mockIngressOp);
      when(mockIngressOp.createOrReplace(any(Ingress.class))).thenReturn(mockIngress);

      Route result = client.createCentralWiremockRoute("test-cluster");
      assertNotNull(result);
      assertEquals("wiremock", result.getMetadata().getName());
    }
  }

  @Test
  void testCreateCentralWiremockRouteException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.network())
                  .thenThrow(new KubernetesClientException("Failed to create ingress"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertThrows(
          IllegalStateException.class, () -> client.createCentralWiremockRoute("test-cluster"));
    }
  }

  @Test
  void testGetConfigurationMapFound() {
    ConfigMap configMap = new ConfigMap();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-config");
    configMap.setMetadata(meta);
    Map<String, String> data = new HashMap<>();
    data.put("key1", "value1");
    configMap.setData(data);

    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockConfigMapList.getItems()).thenReturn(List.of(configMap));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.configMaps()).thenReturn(mockConfigMapOp);
              when(mockConfigMapOp.list()).thenReturn(mockConfigMapList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      Map<String, String> result = client.getConfigurationMap("test-config");
      assertEquals(1, result.size());
      assertEquals("value1", result.get("key1"));
    }
  }

  @Test
  void testGetConfigurationMapNotFound() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockConfigMapList.getItems()).thenReturn(List.of());

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.configMaps()).thenReturn(mockConfigMapOp);
              when(mockConfigMapOp.list()).thenReturn(mockConfigMapList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      Map<String, String> result = client.getConfigurationMap("missing-config");
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testGetK8sRoutesWithCachedRoutes() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    Ingress ingress = new Ingress();
    ObjectMeta ingressMeta = new ObjectMeta();
    ingressMeta.setName("test-ingress");
    ingress.setMetadata(ingressMeta);
    IngressSpec spec = new IngressSpec();
    IngressRule rule = new IngressRule();
    rule.setHost("test.example.com");
    spec.setRules(List.of(rule));
    ingress.setSpec(spec);
    when(mockIngressList.getItems()).thenReturn(List.of(ingress));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");

      // First call should fetch from API
      HashMap<String, String> result1 = client.getK8sRoutes();
      assertNotNull(result1);

      // Second call should return cached results
      HashMap<String, String> result2 = client.getK8sRoutes();
      assertNotNull(result2);
    }
  }

  @Test
  void testGetK8sRoutesFetchIngressRoutesException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list())
                  .thenThrow(new KubernetesClientException("Failed to list ingresses"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertThrows(IllegalStateException.class, client::getK8sRoutes);
    }
  }

  @Test
  void testGetK8sRoutesFallbackToServiceRoutes() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Empty ingress list to trigger fallback
    when(mockIngressList.getItems()).thenReturn(List.of());

    // Create a NodePort service
    io.fabric8.kubernetes.api.model.Service service = new io.fabric8.kubernetes.api.model.Service();
    ObjectMeta serviceMeta = new ObjectMeta();
    serviceMeta.setName("test-service");
    service.setMetadata(serviceMeta);
    ServiceSpec serviceSpec = new ServiceSpec();
    serviceSpec.setType("NodePort");
    ServicePort port = new ServicePort();
    port.setPort(8080);
    port.setNodePort(30080);
    serviceSpec.setPorts(List.of(port));
    service.setSpec(serviceSpec);
    ServiceStatus status = new ServiceStatus();
    service.setStatus(status);

    when(mockServiceList.getItems()).thenReturn(List.of(service));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      assertTrue(result.containsKey("test-service"));
    }
  }

  @Test
  void testGetK8sRoutesWithLoadBalancerService() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    when(mockIngressList.getItems()).thenReturn(List.of());

    // Create a LoadBalancer service with IP
    io.fabric8.kubernetes.api.model.Service service = new io.fabric8.kubernetes.api.model.Service();
    ObjectMeta serviceMeta = new ObjectMeta();
    serviceMeta.setName("lb-service");
    service.setMetadata(serviceMeta);
    ServiceSpec serviceSpec = new ServiceSpec();
    serviceSpec.setType("LoadBalancer");
    ServicePort port = new ServicePort();
    port.setPort(8080);
    serviceSpec.setPorts(List.of(port));
    service.setSpec(serviceSpec);

    ServiceStatus status = new ServiceStatus();
    LoadBalancerStatus lbStatus = new LoadBalancerStatus();
    LoadBalancerIngress lbIngress = new LoadBalancerIngress();
    lbIngress.setIp("192.168.1.100");
    lbStatus.setIngress(List.of(lbIngress));
    status.setLoadBalancer(lbStatus);
    service.setStatus(status);

    when(mockServiceList.getItems()).thenReturn(List.of(service));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      assertTrue(result.containsKey("lb-service"));
      assertTrue(result.get("lb-service").contains("192.168.1.100"));
    }
  }

  @Test
  void testGetK8sRoutesWithLoadBalancerServiceHostname() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    when(mockIngressList.getItems()).thenReturn(List.of());

    // Create a LoadBalancer service with hostname
    io.fabric8.kubernetes.api.model.Service service = new io.fabric8.kubernetes.api.model.Service();
    ObjectMeta serviceMeta = new ObjectMeta();
    serviceMeta.setName("lb-service-hostname");
    service.setMetadata(serviceMeta);
    ServiceSpec serviceSpec = new ServiceSpec();
    serviceSpec.setType("LoadBalancer");
    ServicePort port = new ServicePort();
    port.setPort(8080);
    serviceSpec.setPorts(List.of(port));
    service.setSpec(serviceSpec);

    ServiceStatus status = new ServiceStatus();
    LoadBalancerStatus lbStatus = new LoadBalancerStatus();
    LoadBalancerIngress lbIngress = new LoadBalancerIngress();
    lbIngress.setHostname("lb.example.com");
    lbStatus.setIngress(List.of(lbIngress));
    status.setLoadBalancer(lbStatus);
    service.setStatus(status);

    when(mockServiceList.getItems()).thenReturn(List.of(service));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      assertTrue(result.containsKey("lb-service-hostname"));
      assertTrue(result.get("lb-service-hostname").contains("lb.example.com"));
    }
  }

  @Test
  void testClearRoutesCache() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(() -> client.clearRoutesCache("test-ns"));
    }
  }

  @Test
  void testGetCredentials() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    Map<String, String> secretData = new HashMap<>();
    secretData.put("username", Base64.getEncoder().encodeToString("testuser".getBytes()));
    secretData.put("password", Base64.getEncoder().encodeToString("testpass".getBytes()));
    when(mockSecret.getData()).thenReturn(secretData);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.secrets()).thenReturn(mockSecretOp);
              when(mockSecretOp.withName("test-secret")).thenReturn(mockSecretResource);
              when(mockSecretResource.get()).thenReturn(mockSecret);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      User result = client.getCredentials("test-secret");
      assertNotNull(result);
    }
  }

  @Test
  void testGetCredentialsWithoutLogin() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    Map<String, String> secretData = new HashMap<>();
    secretData.put("password", Base64.getEncoder().encodeToString("testpass".getBytes()));
    when(mockSecret.getData()).thenReturn(secretData);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.secrets()).thenReturn(mockSecretOp);
              when(mockSecretOp.withName("test-secret")).thenReturn(mockSecretResource);
              when(mockSecretResource.get()).thenReturn(mockSecret);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      User result = client.getCredentialsWithoutLogin("test-secret");
      assertNotNull(result);
    }
  }

  @Test
  void testGetTokenVault() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    Map<String, String> secretData = new HashMap<>();
    secretData.put("token", Base64.getEncoder().encodeToString("vault-token".getBytes()));
    when(mockSecret.getData()).thenReturn(secretData);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.secrets()).thenReturn(mockSecretOp);
              when(mockSecretOp.withName("vault-secret")).thenReturn(mockSecretResource);
              when(mockSecretResource.get()).thenReturn(mockSecret);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      String result = client.getTokenVault("vault-secret");
      assertNotNull(result);
    }
  }

  @Test
  void testGetPodStatusByLabel() {
    Pod pod = new Pod();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-pod");
    pod.setMetadata(meta);
    PodStatus podStatus = new PodStatus();
    ContainerStatus containerStatus = new ContainerStatus();
    containerStatus.setReady(true);
    podStatus.setContainerStatuses(List.of(containerStatus));
    pod.setStatus(podStatus);

    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockPodList.getItems()).thenReturn(List.of(pod));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.pods()).thenReturn(mockPodOp);
              when(mockPodOp.withLabel("app=test")).thenReturn(mockPodOp);
              when(mockPodOp.list()).thenReturn(mockPodList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<Boolean> result = client.getPodStatusByLabel("app=test");
      assertEquals(1, result.size());
      assertTrue(result.get(0));
    }
  }

  @Test
  void testGetPodByName() {
    Pod pod = new Pod();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-pod");
    pod.setMetadata(meta);

    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.pods()).thenReturn(mockPodOp);
              when(mockPodOp.withName("test-pod")).thenReturn(mockPodResource);
              when(mockPodResource.get()).thenReturn(pod);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      Pod result = client.getPodByName("test-pod");
      assertNotNull(result);
      assertEquals("test-pod", result.getMetadata().getName());
    }
  }

  @Test
  void testGetNamespace() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace("test-ns")).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertEquals("test-ns", client.getNamespace());
    }
  }

  @Test
  void testRunCleanUpJob() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    TektonClient mockTektonClient = mock(TektonClient.class);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class)).thenReturn(mockTektonClient);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(() -> client.runCleanUpJob(true));
    }
  }

  @Test
  void testRunCleanUpJobWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class))
                  .thenThrow(new RuntimeException("Failed to adapt"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(() -> client.runCleanUpJob(true)); // Should catch and log error
    }
  }

  @Test
  void testRunRegistryRegulationsBuildPipeline() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    TektonClient mockTektonClient = mock(TektonClient.class);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class)).thenReturn(mockTektonClient);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::runRegistryRegulationsBuildPipeline);
    }
  }

  @Test
  void testRunRegistryRegulationsBuildPipelineWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class))
                  .thenThrow(new RuntimeException("Failed to run pipeline"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::runRegistryRegulationsBuildPipeline);
    }
  }

  @Test
  void testRunDataModelBuildPipeline() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    TektonClient mockTektonClient = mock(TektonClient.class);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class)).thenReturn(mockTektonClient);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::runDataModelBuildPipeline);
    }
  }

  @Test
  void testRunDataModelBuildPipelineWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class))
                  .thenThrow(new RuntimeException("Failed to run pipeline"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::runDataModelBuildPipeline);
    }
  }

  @Test
  void testRunHistoryExcerptorPipelineWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class))
                  .thenThrow(new RuntimeException("Failed to run pipeline"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      String result = client.runHistoryExcerptorPipeline("uuid", "table");
      assertNull(result);
    }
  }

  @Test
  void testWaitForLatestRegistryRegulationsCodeReviewPipelineToBeCompletedWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted);
    }
  }

  @Test
  void testWaitForLatestRegistryRegulationsBuildPipelineToBeCompletedWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::waitForLatestRegistryRegulationsBuildPipelineToBeCompleted);
    }
  }

  @Test
  void testAbortRegistryRegulationsCodeReviewPipelinesWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::abortRegistryRegulationsCodeReviewPipelines);
    }
  }

  @Test
  void testAbortRegistryRegulationsBuildPipelinesWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      assertDoesNotThrow(client::abortRegistryRegulationsBuildPipelines);
    }
  }

  @Test
  void testGetCephObjectStores() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    String jsonResponse = "{\"items\":[{\"metadata\":{\"name\":\"test-ceph\"},\"spec\":{}}]}";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              try {
                when(mock.inNamespace(anyString())).thenReturn(mock);
                when(mock.getMasterUrl()).thenReturn(new java.net.URL("https://k8s.example.com"));

                // Mock HTTP client for custom API call
                io.fabric8.kubernetes.client.http.HttpClient httpClient =
                    mock(io.fabric8.kubernetes.client.http.HttpClient.class);
                io.fabric8.kubernetes.client.http.HttpRequest.Builder builder =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.Builder.class);
                io.fabric8.kubernetes.client.http.HttpRequest request =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.class);
                io.fabric8.kubernetes.client.http.HttpResponse<String> response =
                    mock(io.fabric8.kubernetes.client.http.HttpResponse.class);

                when(mock.getHttpClient()).thenReturn(httpClient);
                when(httpClient.newHttpRequestBuilder()).thenReturn(builder);
                when(builder.uri(anyString())).thenReturn(builder);
                when(builder.build()).thenReturn(request);
                when(httpClient.sendAsync(eq(request), eq(String.class)))
                    .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(response));
                when(response.body()).thenReturn(jsonResponse);
              } catch (java.net.MalformedURLException e) {
                throw new RuntimeException(e);
              }
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<Pod> result = client.getCephObjectStores("test-namespace");
      assertNotNull(result);
    }
  }

  @Test
  void testGetCephObjectStores_coversSneakyThrows() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Invalid JSON to trigger JsonProcessingException
    String invalidJsonResponse = "{invalid json}";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              try {
                when(mock.inNamespace(anyString())).thenReturn(mock);
                when(mock.getMasterUrl()).thenReturn(new java.net.URL("https://k8s.example.com"));

                // Mock HTTP client for custom API call
                io.fabric8.kubernetes.client.http.HttpClient httpClient =
                    mock(io.fabric8.kubernetes.client.http.HttpClient.class);
                io.fabric8.kubernetes.client.http.HttpRequest.Builder builder =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.Builder.class);
                io.fabric8.kubernetes.client.http.HttpRequest request =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.class);
                io.fabric8.kubernetes.client.http.HttpResponse<String> response =
                    mock(io.fabric8.kubernetes.client.http.HttpResponse.class);

                when(mock.getHttpClient()).thenReturn(httpClient);
                when(httpClient.newHttpRequestBuilder()).thenReturn(builder);
                when(builder.uri(anyString())).thenReturn(builder);
                when(builder.build()).thenReturn(request);
                when(httpClient.sendAsync(eq(request), eq(String.class)))
                    .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(response));
                when(response.body()).thenReturn(invalidJsonResponse);
              } catch (java.net.MalformedURLException e) {
                throw new RuntimeException(e);
              }
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");

      assertThrows(
          com.fasterxml.jackson.core.JsonParseException.class,
          () -> client.getCephObjectStores("test-namespace"));
    }
  }

  @Test
  void testGetBackupStorageLocations() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    String jsonResponse = "{\"items\":[{\"metadata\":{\"name\":\"test-backup\"},\"spec\":{}}]}";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              try {
                when(mock.inNamespace(anyString())).thenReturn(mock);
                when(mock.getMasterUrl()).thenReturn(new java.net.URL("https://k8s.example.com"));

                // Mock HTTP client for custom API call
                io.fabric8.kubernetes.client.http.HttpClient httpClient =
                    mock(io.fabric8.kubernetes.client.http.HttpClient.class);
                io.fabric8.kubernetes.client.http.HttpRequest.Builder builder =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.Builder.class);
                io.fabric8.kubernetes.client.http.HttpRequest request =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.class);
                io.fabric8.kubernetes.client.http.HttpResponse<String> response =
                    mock(io.fabric8.kubernetes.client.http.HttpResponse.class);

                when(mock.getHttpClient()).thenReturn(httpClient);
                when(httpClient.newHttpRequestBuilder()).thenReturn(builder);
                when(builder.uri(anyString())).thenReturn(builder);
                when(builder.build()).thenReturn(request);
                when(httpClient.sendAsync(eq(request), eq(String.class)))
                    .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(response));
                when(response.body()).thenReturn(jsonResponse);
              } catch (java.net.MalformedURLException e) {
                throw new RuntimeException(e);
              }
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<Pod> result = client.getBackupStorageLocations("test-namespace");
      assertNotNull(result);
    }
  }

  @Test
  void testGetCustomResourceDefinitions() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    String jsonResponse = "{\"items\":[{\"metadata\":{\"name\":\"test-crd\"},\"spec\":{}}]}";

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              try {
                when(mock.inNamespace(anyString())).thenReturn(mock);
                when(mock.getMasterUrl()).thenReturn(new java.net.URL("https://k8s.example.com"));

                // Mock HTTP client for custom API call
                io.fabric8.kubernetes.client.http.HttpClient httpClient =
                    mock(io.fabric8.kubernetes.client.http.HttpClient.class);
                io.fabric8.kubernetes.client.http.HttpRequest.Builder builder =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.Builder.class);
                io.fabric8.kubernetes.client.http.HttpRequest request =
                    mock(io.fabric8.kubernetes.client.http.HttpRequest.class);
                io.fabric8.kubernetes.client.http.HttpResponse<String> response =
                    mock(io.fabric8.kubernetes.client.http.HttpResponse.class);

                when(mock.getHttpClient()).thenReturn(httpClient);
                when(httpClient.newHttpRequestBuilder()).thenReturn(builder);
                when(builder.uri(anyString())).thenReturn(builder);
                when(builder.build()).thenReturn(request);
                when(httpClient.sendAsync(eq(request), eq(String.class)))
                    .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(response));
                when(response.body()).thenReturn(jsonResponse);
              } catch (java.net.MalformedURLException e) {
                throw new RuntimeException(e);
              }
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<Pod> result = client.getCustomResourceDefinitions("test-namespace", "codebasebranches");
      assertNotNull(result);
    }
  }

  @Test
  void testGetNamespaceByName() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    Namespace namespace = new Namespace();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-namespace");
    namespace.setMetadata(meta);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.namespaces()).thenReturn(mockNamespaceOp);
              when(mockNamespaceOp.withName("test-namespace")).thenReturn(mockNamespaceResource);
              when(mockNamespaceResource.get()).thenReturn(namespace);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      Namespace result = client.getNamespaceByName("test-namespace");
      assertNotNull(result);
      assertEquals("test-namespace", result.getMetadata().getName());
    }
  }

  @Test
  void testPerformPortForwarding() {
    Pod pod = new Pod();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-route-pod"); // Pod name should contain the route name
    pod.setMetadata(meta);

    // Set pod status as ready
    PodStatus podStatus = new PodStatus();
    podStatus.setPhase("Running");
    ContainerStatus containerStatus = new ContainerStatus();
    containerStatus.setReady(true);
    podStatus.setContainerStatuses(List.of(containerStatus));
    pod.setStatus(podStatus);

    when(mockPodList.getItems()).thenReturn(List.of(pod));

    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.pods()).thenReturn(mockPodOp);
              when(mockPodOp.withLabel("app=test")).thenReturn(mockPodOp);
              when(mockPodOp.list()).thenReturn(mockPodList);
              when(mockPodOp.withName("test-route-pod")).thenReturn(mockPodResource);

              // Mock port forward
              io.fabric8.kubernetes.client.LocalPortForward portForward =
                  mock(io.fabric8.kubernetes.client.LocalPortForward.class);
              when(mockPodResource.portForward(anyInt(), anyInt())).thenReturn(portForward);
              when(portForward.getLocalPort()).thenReturn(8080);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      int port = client.performPortForwarding("app=test", "test-route", 8080);
      assertTrue(port > 0);
    }
  }

  @Test
  void testGetSecretsByName() {
    Map<String, String> secretData = new HashMap<>();
    secretData.put("key1", Base64.getEncoder().encodeToString("value1".getBytes()));
    secretData.put("key2", Base64.getEncoder().encodeToString("value2".getBytes()));
    when(mockSecret.getData()).thenReturn(secretData);

    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.secrets()).thenReturn(mockSecretOp);
              when(mockSecretOp.withName("test-secret")).thenReturn(mockSecretResource);
              when(mockSecretResource.get()).thenReturn(mockSecret);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      Map<String, String> result = client.getSecretsByName("test-secret");
      assertNotNull(result);
      assertEquals(2, result.size());
      assertTrue(result.containsKey("key1"));
    }
  }

  @Test
  void testGetClusterSourcesWithOLM() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource catalogSource =
        new io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource();
    io.fabric8.kubernetes.api.model.ObjectMeta meta =
        new io.fabric8.kubernetes.api.model.ObjectMeta();
    meta.setName("test-catalog");
    catalogSource.setMetadata(meta);

    io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition crd =
        new io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition();
    io.fabric8.kubernetes.api.model.ObjectMeta crdMeta =
        new io.fabric8.kubernetes.api.model.ObjectMeta();
    crdMeta.setName("catalogsources.operators.coreos.com");
    crd.setMetadata(crdMeta);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              // Mock API extensions for CRD check
              ApiextensionsAPIGroupDSL apiExt = mock(ApiextensionsAPIGroupDSL.class);
              io.fabric8.kubernetes.client.V1ApiextensionAPIGroupDSL v1ApiExt =
                  mock(io.fabric8.kubernetes.client.V1ApiextensionAPIGroupDSL.class);
              io.fabric8.kubernetes.client.dsl.MixedOperation<
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition,
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionList,
                      io.fabric8.kubernetes.client.dsl.Resource<
                          io.fabric8.kubernetes.api.model.apiextensions.v1
                              .CustomResourceDefinition>>
                  crdOp = mock(io.fabric8.kubernetes.client.dsl.MixedOperation.class);
              io.fabric8.kubernetes.client.dsl.Resource<
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition>
                  crdResource = mock(io.fabric8.kubernetes.client.dsl.Resource.class);

              when(mock.apiextensions()).thenReturn(apiExt);
              when(apiExt.v1()).thenReturn(v1ApiExt);
              when(v1ApiExt.customResourceDefinitions()).thenReturn(crdOp);
              when(crdOp.withName("catalogsources.operators.coreos.com")).thenReturn(crdResource);
              when(crdResource.get()).thenReturn(crd);

              // Mock CatalogSource resource operations
              io.fabric8.kubernetes.client.dsl.MixedOperation catalogOp =
                  mock(io.fabric8.kubernetes.client.dsl.MixedOperation.class);
              io.fabric8.kubernetes.client.dsl.MixedOperation inAnyNs =
                  mock(io.fabric8.kubernetes.client.dsl.MixedOperation.class);
              io.fabric8.kubernetes.api.model.KubernetesResourceList catalogList =
                  mock(io.fabric8.kubernetes.api.model.KubernetesResourceList.class);

              when(mock.resources(
                      io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource.class))
                  .thenReturn(catalogOp);
              when(catalogOp.inAnyNamespace()).thenReturn(inAnyNs);
              when(inAnyNs.list()).thenReturn(catalogList);
              when(catalogList.getItems()).thenReturn(List.of(catalogSource));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource> result =
          client.getClusterSources();
      assertNotNull(result);
      assertEquals(1, result.size());
    }
  }

  @Test
  void testGetClusterSourcesWithoutOLMButWithCRDs() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition crd1 =
        new io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition();
    io.fabric8.kubernetes.api.model.ObjectMeta crd1Meta =
        new io.fabric8.kubernetes.api.model.ObjectMeta();
    crd1Meta.setName("subscriptions.operators.coreos.com");
    crd1.setMetadata(crd1Meta);
    io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionSpec crd1Spec =
        new io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionSpec();
    crd1Spec.setGroup("operators.coreos.com");
    crd1.setSpec(crd1Spec);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              // Mock API extensions for CRD check - CatalogSource CRD not found
              ApiextensionsAPIGroupDSL apiExt = mock(ApiextensionsAPIGroupDSL.class);
              io.fabric8.kubernetes.client.V1ApiextensionAPIGroupDSL v1ApiExt =
                  mock(io.fabric8.kubernetes.client.V1ApiextensionAPIGroupDSL.class);
              io.fabric8.kubernetes.client.dsl.MixedOperation<
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition,
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionList,
                      io.fabric8.kubernetes.client.dsl.Resource<
                          io.fabric8.kubernetes.api.model.apiextensions.v1
                              .CustomResourceDefinition>>
                  crdOp = mock(io.fabric8.kubernetes.client.dsl.MixedOperation.class);
              io.fabric8.kubernetes.client.dsl.Resource<
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition>
                  crdResource = mock(io.fabric8.kubernetes.client.dsl.Resource.class);
              io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionList
                  crdList =
                      mock(
                          io.fabric8.kubernetes.api.model.apiextensions.v1
                              .CustomResourceDefinitionList.class);

              when(mock.apiextensions()).thenReturn(apiExt);
              when(apiExt.v1()).thenReturn(v1ApiExt);
              when(v1ApiExt.customResourceDefinitions()).thenReturn(crdOp);
              when(crdOp.withName("catalogsources.operators.coreos.com")).thenReturn(crdResource);
              when(crdResource.get()).thenReturn(null); // CatalogSource CRD not found
              when(crdOp.list()).thenReturn(crdList);
              when(crdList.getItems()).thenReturn(List.of(crd1));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource> result =
          client.getClusterSources();
      assertNotNull(result);
      assertTrue(result.size() > 0); // Should create mock catalog sources from CRDs
    }
  }

  @Test
  void testGetClusterSourcesWithoutOLMNoCRDs() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              // Mock API extensions for CRD check - CatalogSource CRD not found
              ApiextensionsAPIGroupDSL apiExt = mock(ApiextensionsAPIGroupDSL.class);
              io.fabric8.kubernetes.client.V1ApiextensionAPIGroupDSL v1ApiExt =
                  mock(io.fabric8.kubernetes.client.V1ApiextensionAPIGroupDSL.class);
              io.fabric8.kubernetes.client.dsl.MixedOperation<
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition,
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionList,
                      io.fabric8.kubernetes.client.dsl.Resource<
                          io.fabric8.kubernetes.api.model.apiextensions.v1
                              .CustomResourceDefinition>>
                  crdOp = mock(io.fabric8.kubernetes.client.dsl.MixedOperation.class);
              io.fabric8.kubernetes.client.dsl.Resource<
                      io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinition>
                  crdResource = mock(io.fabric8.kubernetes.client.dsl.Resource.class);
              io.fabric8.kubernetes.api.model.apiextensions.v1.CustomResourceDefinitionList
                  crdList =
                      mock(
                          io.fabric8.kubernetes.api.model.apiextensions.v1
                              .CustomResourceDefinitionList.class);

              when(mock.apiextensions()).thenReturn(apiExt);
              when(apiExt.v1()).thenReturn(v1ApiExt);
              when(v1ApiExt.customResourceDefinitions()).thenReturn(crdOp);
              when(crdOp.withName("catalogsources.operators.coreos.com")).thenReturn(crdResource);
              when(crdResource.get()).thenReturn(null); // CatalogSource CRD not found
              when(crdOp.list()).thenReturn(crdList);
              when(crdList.getItems()).thenReturn(List.of()); // No operator CRDs found
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource> result =
          client.getClusterSources();
      assertNotNull(result);
      assertEquals(0, result.size()); // Should return empty list
    }
  }

  @Test
  void testGetClusterSourcesWithException() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              ApiextensionsAPIGroupDSL apiExt = mock(ApiextensionsAPIGroupDSL.class);
              when(mock.apiextensions()).thenReturn(apiExt);
              when(apiExt.v1()).thenThrow(new RuntimeException("API extensions not available"));
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      List<io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource> result =
          client.getClusterSources();
      assertNotNull(result);
      assertEquals(0, result.size()); // Should return empty list on exception
    }
  }

  @Test
  void testIsIngressValidWithNullIngress() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    when(mockIngressList.getItems()).thenReturn(List.of());

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(List.of());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testIsIngressValidWithNullIngressInList() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Create a list with null ingress
    List<Ingress> ingressesWithNull = new ArrayList<>();
    ingressesWithNull.add(null);

    when(mockIngressList.getItems()).thenReturn(ingressesWithNull);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(List.of());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      // Should be empty because ingress is null (return false)
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testIsIngressValidWithNullMetadata() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Create ingress with null metadata
    Ingress ingress = new Ingress();
    ingress.setMetadata(null);
    IngressSpec spec = new IngressSpec();
    IngressRule rule = new IngressRule();
    rule.setHost("test.example.com");
    spec.setRules(List.of(rule));
    ingress.setSpec(spec);

    when(mockIngressList.getItems()).thenReturn(List.of(ingress));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(List.of());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      // Should be empty because ingress is invalid (null metadata)
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testIsIngressValidWithNullSpec() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Create ingress with null spec
    Ingress ingress = new Ingress();
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName("test-ingress");
    ingress.setMetadata(metadata);
    ingress.setSpec(null);

    when(mockIngressList.getItems()).thenReturn(List.of(ingress));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(List.of());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      // Should be empty because ingress is invalid (null spec)
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testIsIngressValidWithNullRules() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Create ingress with null rules
    Ingress ingress = new Ingress();
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName("test-ingress");
    ingress.setMetadata(metadata);
    IngressSpec spec = new IngressSpec();
    spec.setRules(null);
    ingress.setSpec(spec);

    when(mockIngressList.getItems()).thenReturn(List.of(ingress));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(List.of());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      // Should be empty because ingress is invalid (null rules)
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testIsIngressValidWithEmptyRules() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    // Create ingress with empty rules list
    Ingress ingress = new Ingress();
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName("test-ingress");
    ingress.setMetadata(metadata);
    IngressSpec spec = new IngressSpec();
    spec.setRules(List.of()); // Empty list
    ingress.setSpec(spec);

    when(mockIngressList.getItems()).thenReturn(List.of(ingress));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(List.of());
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      // Should be empty because ingress is invalid (empty rules)
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testFetchServiceRoutesWithNullService() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    when(mockIngressList.getItems()).thenReturn(List.of()); // Empty ingresses to trigger fallback

    // Create a list with null service
    List<io.fabric8.kubernetes.api.model.Service> servicesWithNull = new ArrayList<>();
    servicesWithNull.add(null);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
              when(mockServiceList.getItems()).thenReturn(servicesWithNull);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testFetchServiceRoutesWithServiceWithoutPorts() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    when(mockIngressList.getItems()).thenReturn(List.of());

    io.fabric8.kubernetes.api.model.Service service = new io.fabric8.kubernetes.api.model.Service();
    ObjectMeta serviceMeta = new ObjectMeta();
    serviceMeta.setName("test-service");
    service.setMetadata(serviceMeta);
    ServiceSpec serviceSpec = new ServiceSpec();
    serviceSpec.setType("NodePort");
    serviceSpec.setPorts(null); // No ports
    service.setSpec(serviceSpec);
    ServiceStatus status = new ServiceStatus();
    service.setStatus(status);

    when(mockServiceList.getItems()).thenReturn(List.of(service));

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
              when(mock.network()).thenReturn(mockNetworkDSL);
              V1NetworkAPIGroupDSL v1Network = mock(V1NetworkAPIGroupDSL.class);
              when(mockNetworkDSL.v1()).thenReturn(v1Network);
              when(v1Network.ingresses()).thenReturn(mockIngressOp);
              when(mockIngressOp.list()).thenReturn(mockIngressList);
              when(mock.services()).thenReturn(mockServiceOp);
              when(mockServiceOp.list()).thenReturn(mockServiceList);
            })) {
      K8sClient client = new K8sClient(mockService, "test-ns");
      HashMap<String, String> result = client.getK8sRoutes();
      assertNotNull(result);
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testRunHistoryExcerptorPipelineSuccess() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    TektonClient mockTektonClient = mock(TektonClient.class);

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class)).thenReturn(mockTektonClient);
            })) {

      K8sClient client = new K8sClient(mockService, "test-ns");

      assertDoesNotThrow(() -> client.runHistoryExcerptorPipeline("uuid-1", "table-1"));
    }
  }

  @Test
  void testWaitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {

      K8sClient client = new K8sClient(mockService, "test-ns");

      assertDoesNotThrow(client::waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted);
    }
  }

  @Test
  void testWaitForLatestRegistryRegulationsBuildPipelineToBeCompleted() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {

      K8sClient client = new K8sClient(mockService, "test-ns");

      assertDoesNotThrow(client::waitForLatestRegistryRegulationsBuildPipelineToBeCompleted);
    }
  }

  @Test
  void testAbortRegistryRegulationsCodeReviewPipelines() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {

      K8sClient client = new K8sClient(mockService, "test-ns");

      assertDoesNotThrow(client::abortRegistryRegulationsCodeReviewPipelines);
    }
  }

  @Test
  void testAbortRegistryRegulationsBuildPipelines() {
    when(mockService.getUrl()).thenReturn("https://k8s.example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {

      K8sClient client = new K8sClient(mockService, "test-ns");

      assertDoesNotThrow(client::abortRegistryRegulationsBuildPipelines);
    }
  }

  @Test
  void testRunCleanUpJob_Positive() {
    // Arrange
    when(mockService.getUrl()).thenReturn("https://example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("svc");
    when(mockUser.getPassword()).thenReturn("eyJhbGciOi..."); // token-like

    try (MockedConstruction<DefaultKubernetesClient> mockConstruction =
        mockConstruction(
            DefaultKubernetesClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.adapt(TektonClient.class)).thenReturn(mock(TektonClient.class));
            })) {

      // Act
      K8sClient client = new K8sClient(mockService, "ns-test");

      // Assert — reaching the call to TektonClientHelper()
      assertDoesNotThrow(() -> client.runCleanUpJob(true));
    }
  }

  @Test
  void testRunRegistryRegulationsBuildPipeline_Positive() {
    when(mockService.getUrl()).thenReturn("https://example.com");
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("svc-account");
    when(mockUser.getPassword()).thenReturn("ey.....");

    TektonClient mockTekton = mock(TektonClient.class);

    try (MockedConstruction<DefaultKubernetesClient> k8sConstr =
            mockConstruction(
                DefaultKubernetesClient.class,
                (mock, context) -> {
                  when(mock.inNamespace(anyString())).thenReturn(mock);
                  when(mock.adapt(TektonClient.class)).thenReturn(mockTekton);
                });
        MockedConstruction<TektonClientHelper> helperConstr =
            mockConstruction(
                TektonClientHelper.class,
                (helperMock, context) ->
                    doNothing()
                        .when(helperMock)
                        .runRegistryRegulationsBuildPipeline(any(), any()))) {

      K8sClient client = new K8sClient(mockService, "ns-test");

      client.runRegistryRegulationsBuildPipeline();

      TektonClientHelper helper = helperConstr.constructed().get(0);

      DefaultKubernetesClient mockK8s = k8sConstr.constructed().get(0);

      verify(helper).runRegistryRegulationsBuildPipeline(same(mockK8s), same(mockTekton));
    }
  }
}
