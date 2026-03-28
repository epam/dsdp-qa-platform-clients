package platform.qa.oc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import io.fabric8.kubernetes.api.model.*;
import io.fabric8.kubernetes.client.dsl.*;
import io.fabric8.kubernetes.client.http.HttpClient;
import io.fabric8.kubernetes.client.http.HttpRequest;
import io.fabric8.kubernetes.client.http.HttpResponse;
import io.fabric8.openshift.api.model.*;
import io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource;
import io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSourceList;
import io.fabric8.openshift.client.DefaultOpenShiftClient;
import io.fabric8.openshift.client.OpenShiftClient;
import io.fabric8.openshift.client.dsl.OpenShiftOperatorHubAPIGroupDSL;
import io.fabric8.tekton.client.TektonClient;
import java.net.URI;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockitoAnnotations;
import platform.qa.entities.Service;
import platform.qa.entities.User;

class OkdClientTest {

  @Mock private Service mockService;
  @Mock private User mockUser;

  private AutoCloseable closeable;

  @BeforeEach
  void setUp() {
    closeable = MockitoAnnotations.openMocks(this);
  }

  @AfterEach
  void tearDown() throws Exception {
    OkdClient.clearStaticRoutesCache(null);
    if (closeable != null) {
      closeable.close();
    }
  }

  @Test
  void testDeprecatedConstructor_withValidNamespace() {
    String namespace = "test-namespace";

    // Mock project list
    ProjectList projectList = mock(ProjectList.class);
    Project project = new Project();
    ObjectMeta meta = new ObjectMeta();
    meta.setName(namespace);
    project.setMetadata(meta);

    when(projectList.getItems()).thenReturn(List.of(project));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);

              // Mock projects
              io.fabric8.openshift.client.dsl.ProjectOperation projectOp =
                  mock(io.fabric8.openshift.client.dsl.ProjectOperation.class);
              when(mock.projects()).thenReturn(projectOp);
              when(projectOp.list()).thenReturn(projectList);
            })) {

      OkdClient client = new OkdClient(namespace);

      assertNotNull(client);
      assertNotNull(client.getOsClient());
    }
  }

  @Test
  void testDeprecatedConstructor_withEmptyNamespace() {
    assertThrows(IllegalStateException.class, () -> new OkdClient(""));
  }

  @Test
  void testDeprecatedConstructor_withNamespaceNotFound() {
    String namespace = "non-existent-namespace";

    ProjectList projectList = mock(ProjectList.class);
    Project project = new Project();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("different-namespace");
    project.setMetadata(meta);

    when(projectList.getItems()).thenReturn(List.of(project));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(namespace)).thenReturn(mock);

              io.fabric8.openshift.client.dsl.ProjectOperation projectOp =
                  mock(io.fabric8.openshift.client.dsl.ProjectOperation.class);
              when(mock.projects()).thenReturn(projectOp);
              when(projectOp.list()).thenReturn(projectList);
            })) {

      assertThrows(IllegalStateException.class, () -> new OkdClient(namespace));
    }
  }

  @Test
  void testConstructorWithServiceAndNamespace() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> when(mock.inNamespace("test-ns")).thenReturn(mock))) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      assertNotNull(client);
      assertNotNull(client.getOsClient());
    }
  }

  @Test
  void testConstructorWithServiceAndNamespace_emptyNamespace() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");

    assertThrows(IllegalStateException.class, () -> new OkdClient(mockService, ""));
  }

  @Test
  void testConstructorWithServiceAndNamespace_withServiceAccount() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("service-account");
    when(mockUser.getPassword()).thenReturn("token123");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> when(mock.inNamespace("test-ns")).thenReturn(mock))) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      assertNotNull(client);
      assertNotNull(client.getOsClient());
    }
  }

  @Test
  void testConstructorWithService() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> when(mock.inAnyNamespace()).thenReturn(mock))) {

      OkdClient client = new OkdClient(mockService);

      assertNotNull(client);
      assertNotNull(client.getOsClient());
    }
  }

  @Test
  void testClearStaticRoutesCache_specificNamespace() {
    assertDoesNotThrow(() -> OkdClient.clearStaticRoutesCache("test-ns"));
  }

  @Test
  void testClearStaticRoutesCache_allNamespaces() {
    assertDoesNotThrow(() -> OkdClient.clearStaticRoutesCache(null));
  }

  @Test
  void testGetType() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> when(mock.inNamespace("test-ns")).thenReturn(mock))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertEquals("openshift", client.getType());
    }
  }

  @Test
  void testSetOsClientNamespace() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.inAnyNamespace()).thenReturn(mock);
            })) {

      OkdClient client = new OkdClient(mockService);
      assertDoesNotThrow(() -> client.setOsClientNamespace("new-namespace"));
    }
  }

  @Test
  void testSetClientNamespace() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.inAnyNamespace()).thenReturn(mock);
            })) {

      OkdClient client = new OkdClient(mockService);
      assertDoesNotThrow(() -> client.setClientNamespace("new-namespace"));
    }
  }

  @Test
  void testGetPodList() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    PodList podList = new PodList();
    Pod pod = new Pod();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-pod");
    pod.setMetadata(meta);
    podList.setItems(List.of(pod));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Pod, PodList, PodResource<Pod>> podOp = mock(MixedOperation.class);
              when(mock.pods()).thenReturn(podOp);
              when(podOp.list()).thenReturn(podList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      PodList result = client.getPodList("test-ns");

      assertNotNull(result);
      assertEquals(1, result.getItems().size());
      assertEquals("test-pod", result.getItems().get(0).getMetadata().getName());
    }
  }

  @Test
  void testGetPodsWithNoJobOwner() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    PodList podList = new PodList();

    // Pod with Job owner
    Pod podWithJob = new Pod();
    ObjectMeta meta1 = new ObjectMeta();
    meta1.setName("pod-with-job");
    OwnerReference jobOwner = new OwnerReference();
    jobOwner.setKind("Job");
    meta1.setOwnerReferences(List.of(jobOwner));
    podWithJob.setMetadata(meta1);

    // Pod without Job owner
    Pod podWithoutJob = new Pod();
    ObjectMeta meta2 = new ObjectMeta();
    meta2.setName("pod-without-job");
    OwnerReference replicaSetOwner = new OwnerReference();
    replicaSetOwner.setKind("ReplicaSet");
    meta2.setOwnerReferences(List.of(replicaSetOwner));
    podWithoutJob.setMetadata(meta2);

    podList.setItems(List.of(podWithJob, podWithoutJob));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Pod, PodList, PodResource<Pod>> podOp = mock(MixedOperation.class);
              when(mock.pods()).thenReturn(podOp);
              when(podOp.list()).thenReturn(podList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<Pod> result = client.getPodsWithNoJobOwner("test-ns");

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("pod-without-job", result.get(0).getMetadata().getName());
    }
  }

  @Test
  void testGetPersistentVolumeClaims() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    PersistentVolumeClaimList pvcList = new PersistentVolumeClaimList();
    PersistentVolumeClaim pvc = new PersistentVolumeClaim();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-pvc");
    pvc.setMetadata(meta);
    pvcList.setItems(List.of(pvc));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<
                      PersistentVolumeClaim,
                      PersistentVolumeClaimList,
                      Resource<PersistentVolumeClaim>>
                  pvcOp = mock(MixedOperation.class);
              when(mock.persistentVolumeClaims()).thenReturn(pvcOp);
              when(pvcOp.list()).thenReturn(pvcList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<PersistentVolumeClaim> result = client.getPersistentVolumeClaims("test-ns");

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("test-pvc", result.get(0).getMetadata().getName());
    }
  }

  @Test
  void testCreateCentralWiremockRoute() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Route createdRoute = new Route();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("wiremock");
    createdRoute.setMetadata(meta);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Route, RouteList, Resource<Route>> routeOp =
                  mock(MixedOperation.class);
              when(mock.routes()).thenReturn(routeOp);
              when(routeOp.inNamespace("wiremock")).thenReturn(routeOp);
              when(routeOp.createOrReplace(any(Route.class))).thenReturn(createdRoute);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      Route result = client.createCentralWiremockRoute("test-cluster");

      assertNotNull(result);
      assertEquals("wiremock", result.getMetadata().getName());
    }
  }

  @Test
  void testGetCephObjectStores() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    String jsonResponse = "{\"items\":[{\"metadata\":{\"name\":\"test-ceph\"},\"spec\":{}}]}";

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getMasterUrl())
                  .thenReturn(new java.net.URL("https://openshift.example.com"));

              HttpClient httpClient = mock(HttpClient.class);
              when(mock.getHttpClient()).thenReturn(httpClient);

              HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
              when(httpClient.newHttpRequestBuilder()).thenReturn(requestBuilder);
              when(requestBuilder.uri(any(URI.class))).thenReturn(requestBuilder);
              when(requestBuilder.uri(anyString())).thenReturn(requestBuilder);

              HttpRequest httpRequest = mock(HttpRequest.class);
              when(requestBuilder.build()).thenReturn(httpRequest);

              HttpResponse<String> httpResponse = mock(HttpResponse.class);
              when(httpResponse.body()).thenReturn(jsonResponse);

              CompletableFuture<HttpResponse<String>> future =
                  CompletableFuture.completedFuture(httpResponse);
              when(httpClient.sendAsync(any(HttpRequest.class), eq(String.class)))
                  .thenReturn(future);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<Pod> result = client.getCephObjectStores("test-ns");

      assertNotNull(result);
      assertEquals(1, result.size());
    }
  }

  @Test
  void testGetCephObjectStores_coversSneakyThrows() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    // Invalid JSON to trigger JsonProcessingException
    String invalidJsonResponse = "{invalid json}";

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getMasterUrl())
                  .thenReturn(new java.net.URL("https://openshift.example.com"));

              HttpClient httpClient = mock(HttpClient.class);
              when(mock.getHttpClient()).thenReturn(httpClient);

              HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
              when(httpClient.newHttpRequestBuilder()).thenReturn(requestBuilder);
              when(requestBuilder.uri(any(URI.class))).thenReturn(requestBuilder);
              when(requestBuilder.uri(anyString())).thenReturn(requestBuilder);

              HttpRequest httpRequest = mock(HttpRequest.class);
              when(requestBuilder.build()).thenReturn(httpRequest);

              HttpResponse<String> httpResponse = mock(HttpResponse.class);
              when(httpResponse.body()).thenReturn(invalidJsonResponse);

              CompletableFuture<HttpResponse<String>> future =
                  CompletableFuture.completedFuture(httpResponse);
              when(httpClient.sendAsync(any(HttpRequest.class), eq(String.class)))
                  .thenReturn(future);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      // Covers @SneakyThrows annotation - JsonProcessingException is wrapped and rethrown
      assertThrows(Exception.class, () -> client.getCephObjectStores("test-ns"));
    }
  }

  @Test
  void testGetBackupStorageLocations() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    String jsonResponse = "{\"items\":[{\"metadata\":{\"name\":\"test-backup\"},\"spec\":{}}]}";

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getMasterUrl())
                  .thenReturn(new java.net.URL("https://openshift.example.com"));

              HttpClient httpClient = mock(HttpClient.class);
              when(mock.getHttpClient()).thenReturn(httpClient);

              HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
              when(httpClient.newHttpRequestBuilder()).thenReturn(requestBuilder);
              when(requestBuilder.uri(any(URI.class))).thenReturn(requestBuilder);
              when(requestBuilder.uri(anyString())).thenReturn(requestBuilder);

              HttpRequest httpRequest = mock(HttpRequest.class);
              when(requestBuilder.build()).thenReturn(httpRequest);

              HttpResponse<String> httpResponse = mock(HttpResponse.class);
              when(httpResponse.body()).thenReturn(jsonResponse);

              CompletableFuture<HttpResponse<String>> future =
                  CompletableFuture.completedFuture(httpResponse);
              when(httpClient.sendAsync(any(HttpRequest.class), eq(String.class)))
                  .thenReturn(future);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<Pod> result = client.getBackupStorageLocations("test-ns");

      assertNotNull(result);
      assertEquals(1, result.size());
    }
  }

  @Test
  void testGetBackupStorageLocations_coversSneakyThrows() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    // Invalid JSON to trigger JsonProcessingException
    String invalidJsonResponse = "{invalid json}";

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getMasterUrl())
                  .thenReturn(new java.net.URL("https://openshift.example.com"));

              HttpClient httpClient = mock(HttpClient.class);
              when(mock.getHttpClient()).thenReturn(httpClient);

              HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
              when(httpClient.newHttpRequestBuilder()).thenReturn(requestBuilder);
              when(requestBuilder.uri(any(URI.class))).thenReturn(requestBuilder);
              when(requestBuilder.uri(anyString())).thenReturn(requestBuilder);

              HttpRequest httpRequest = mock(HttpRequest.class);
              when(requestBuilder.build()).thenReturn(httpRequest);

              HttpResponse<String> httpResponse = mock(HttpResponse.class);
              when(httpResponse.body()).thenReturn(invalidJsonResponse);

              CompletableFuture<HttpResponse<String>> future =
                  CompletableFuture.completedFuture(httpResponse);
              when(httpClient.sendAsync(any(HttpRequest.class), eq(String.class)))
                  .thenReturn(future);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      // Covers @SneakyThrows annotation - JsonProcessingException is wrapped and rethrown
      assertThrows(Exception.class, () -> client.getBackupStorageLocations("test-ns"));
    }
  }

  @Test
  void testGetConfigurationMap_found() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    ConfigMapList configMapList = new ConfigMapList();
    ConfigMap configMap = new ConfigMap();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-config");
    configMap.setMetadata(meta);
    Map<String, String> data = new HashMap<>();
    data.put("key1", "value1");
    configMap.setData(data);
    configMapList.setItems(List.of(configMap));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<ConfigMap, ConfigMapList, Resource<ConfigMap>> configMapOp =
                  mock(MixedOperation.class);
              when(mock.configMaps()).thenReturn(configMapOp);
              when(configMapOp.list()).thenReturn(configMapList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      Map<String, String> result = client.getConfigurationMap("test-config");

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("value1", result.get("key1"));
    }
  }

  @Test
  void testGetConfigurationMap_notFound() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    ConfigMapList configMapList = new ConfigMapList();
    configMapList.setItems(List.of());

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<ConfigMap, ConfigMapList, Resource<ConfigMap>> configMapOp =
                  mock(MixedOperation.class);
              when(mock.configMaps()).thenReturn(configMapOp);
              when(configMapOp.list()).thenReturn(configMapList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      Map<String, String> result = client.getConfigurationMap("non-existent");

      assertNotNull(result);
      assertTrue(result.isEmpty());
    }
  }

  @Test
  void testGetRoutes() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    RouteList routeList = new RouteList();
    Route route = new Route();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-route");
    route.setMetadata(meta);
    RouteSpec spec = new RouteSpec();
    spec.setHost("test.example.com");
    route.setSpec(spec);
    routeList.setItems(List.of(route));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");

              MixedOperation<Route, RouteList, Resource<Route>> routeOp =
                  mock(MixedOperation.class);
              when(mock.routes()).thenReturn(routeOp);
              when(routeOp.list()).thenReturn(routeList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      HashMap<String, String> result = client.getRoutes();

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("https://test.example.com", result.get("test-route"));
    }
  }

  @Test
  void testGetOkdRoutes_withPath() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    RouteList routeList = new RouteList();
    Route route = new Route();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-route");
    route.setMetadata(meta);
    RouteSpec spec = new RouteSpec();
    spec.setHost("test.example.com");
    spec.setPath("/api");
    route.setSpec(spec);
    routeList.setItems(List.of(route));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");

              MixedOperation<Route, RouteList, Resource<Route>> routeOp =
                  mock(MixedOperation.class);
              when(mock.routes()).thenReturn(routeOp);
              when(routeOp.list()).thenReturn(routeList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      HashMap<String, String> result = client.getOkdRoutes();

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("https://test.example.com/api", result.get("test-route"));
    }
  }

  @Test
  void testGetOkdRoutes_caching() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    RouteList routeList = new RouteList();
    Route route = new Route();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-route");
    route.setMetadata(meta);
    RouteSpec spec = new RouteSpec();
    spec.setHost("test.example.com");
    route.setSpec(spec);
    routeList.setItems(List.of(route));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");

              MixedOperation<Route, RouteList, Resource<Route>> routeOp =
                  mock(MixedOperation.class);
              when(mock.routes()).thenReturn(routeOp);
              when(routeOp.list()).thenReturn(routeList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      // First call - should fetch from API
      HashMap<String, String> result1 = client.getOkdRoutes();
      assertNotNull(result1);
      assertEquals(1, result1.size());

      // Second call - should return from cache
      HashMap<String, String> result2 = client.getOkdRoutes();
      assertNotNull(result2);
      assertEquals(1, result2.size());

      // Verify list() was only called once (first time)
      verify(mockConstruction.constructed().get(0).routes(), times(1)).list();
    }
  }

  @Test
  void testClearRoutesCache() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(() -> client.clearRoutesCache("test-ns"));
    }
  }

  @Test
  void testGetOkdRoutes_coversExceptionCatch() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");

              MixedOperation<Route, RouteList, Resource<Route>> routeOp =
                  mock(MixedOperation.class);
              when(mock.routes()).thenReturn(routeOp);

              // Make list() throw RuntimeException to trigger catch block
              when(routeOp.list())
                  .thenThrow(new RuntimeException("Failed to fetch routes from API"));
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      RuntimeException exception = assertThrows(RuntimeException.class, client::getOkdRoutes);

      assertNotNull(exception);
      assertEquals("Failed to fetch routes from API", exception.getMessage());
    }
  }

  @Test
  void testGetCredentials() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Secret secret = new Secret();
    Map<String, String> data = new HashMap<>();
    data.put("username", Base64.getEncoder().encodeToString("testuser".getBytes()));
    data.put("password", Base64.getEncoder().encodeToString("testpass".getBytes()));
    secret.setData(data);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Secret, SecretList, Resource<Secret>> secretOp =
                  mock(MixedOperation.class);
              Resource<Secret> secretResource = mock(Resource.class);

              when(mock.secrets()).thenReturn(secretOp);
              when(secretOp.withName("test-secret")).thenReturn(secretResource);
              when(secretResource.get()).thenReturn(secret);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      User user = client.getCredentials("test-secret");

      assertNotNull(user);
      assertEquals("testuser", user.getLogin());
      assertEquals("testpass", user.getPassword());
    }
  }

  @Test
  void testGetCredentialsWithoutLogin() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Secret secret = new Secret();
    Map<String, String> data = new HashMap<>();
    data.put("password", Base64.getEncoder().encodeToString("testpass".getBytes()));
    secret.setData(data);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Secret, SecretList, Resource<Secret>> secretOp =
                  mock(MixedOperation.class);
              Resource<Secret> secretResource = mock(Resource.class);

              when(mock.secrets()).thenReturn(secretOp);
              when(secretOp.withName("test-secret")).thenReturn(secretResource);
              when(secretResource.get()).thenReturn(secret);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      User user = client.getCredentialsWithoutLogin("test-secret");

      assertNotNull(user);
      assertEquals("testpass", user.getPassword());
    }
  }

  @Test
  void testGetTokenVault() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Secret secret = new Secret();
    Map<String, String> data = new HashMap<>();
    data.put("vaultToken", Base64.getEncoder().encodeToString("vault-token-123".getBytes()));
    secret.setData(data);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Secret, SecretList, Resource<Secret>> secretOp =
                  mock(MixedOperation.class);
              Resource<Secret> secretResource = mock(Resource.class);

              when(mock.secrets()).thenReturn(secretOp);
              when(secretOp.withName("test-secret")).thenReturn(secretResource);
              when(secretResource.get()).thenReturn(secret);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      String token = client.getTokenVault("test-secret");

      assertNotNull(token);
      assertEquals("vault-token-123", token);
    }
  }

  @Test
  void testGetPodStatusByLabel() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    PodList podList = new PodList();
    Pod pod = new Pod();
    PodStatus podStatus = new PodStatus();
    ContainerStatus containerStatus = new ContainerStatus();
    containerStatus.setReady(true);
    podStatus.setContainerStatuses(List.of(containerStatus));
    pod.setStatus(podStatus);
    podList.setItems(List.of(pod));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Pod, PodList, PodResource<Pod>> podOp = mock(MixedOperation.class);
              FilterWatchListDeletable<Pod, PodList> filterable =
                  mock(FilterWatchListDeletable.class);

              when(mock.pods()).thenReturn(podOp);
              when(podOp.withLabel("app=test")).thenReturn(filterable);
              when(filterable.list()).thenReturn(podList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<Boolean> result = client.getPodStatusByLabel("app=test");

      assertNotNull(result);
      assertEquals(1, result.size());
      assertTrue(result.get(0));
    }
  }

  @Test
  void testGetPodByName() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Pod pod = new Pod();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-pod");
    pod.setMetadata(meta);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Pod, PodList, PodResource<Pod>> podOp = mock(MixedOperation.class);
              PodResource podResource = mock(PodResource.class);

              when(mock.pods()).thenReturn(podOp);
              when(podOp.withName("test-pod")).thenReturn(podResource);
              when(podResource.get()).thenReturn(pod);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      Pod result = client.getPodByName("test-pod");

      assertNotNull(result);
      assertEquals("test-pod", result.getMetadata().getName());
    }
  }

  @Test
  void testGetClusterSources() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    CatalogSourceList catalogSourceList = new CatalogSourceList();
    CatalogSource catalogSource = new CatalogSource();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-catalog");
    catalogSource.setMetadata(meta);
    catalogSourceList.setItems(List.of(catalogSource));

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              OpenShiftOperatorHubAPIGroupDSL operatorHub =
                  mock(OpenShiftOperatorHubAPIGroupDSL.class);
              MixedOperation<CatalogSource, CatalogSourceList, Resource<CatalogSource>>
                  catalogSourceOp = mock(MixedOperation.class);

              when(mock.operatorHub()).thenReturn(operatorHub);
              when(operatorHub.catalogSources()).thenReturn(catalogSourceOp);
              when(catalogSourceOp.list()).thenReturn(catalogSourceList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<CatalogSource> result = client.getClusterSources();

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("test-catalog", result.get(0).getMetadata().getName());
    }
  }

  @Test
  void testGetCustomResourceDefinitions() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    String jsonResponse = "{\"items\":[{\"metadata\":{\"name\":\"test-crd\"},\"spec\":{}}]}";

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getMasterUrl())
                  .thenReturn(new java.net.URL("https://openshift.example.com"));

              HttpClient httpClient = mock(HttpClient.class);
              when(mock.getHttpClient()).thenReturn(httpClient);

              HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
              when(httpClient.newHttpRequestBuilder()).thenReturn(requestBuilder);
              when(requestBuilder.uri(any(URI.class))).thenReturn(requestBuilder);
              when(requestBuilder.uri(anyString())).thenReturn(requestBuilder);

              HttpRequest httpRequest = mock(HttpRequest.class);
              when(requestBuilder.build()).thenReturn(httpRequest);

              HttpResponse<String> httpResponse = mock(HttpResponse.class);
              when(httpResponse.body()).thenReturn(jsonResponse);

              CompletableFuture<HttpResponse<String>> future =
                  CompletableFuture.completedFuture(httpResponse);
              when(httpClient.sendAsync(any(HttpRequest.class), eq(String.class)))
                  .thenReturn(future);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      List<Pod> result = client.getCustomResourceDefinitions("test-ns", "test-definition");

      assertNotNull(result);
      assertEquals(1, result.size());
    }
  }

  @Test
  void testGetCustomResourceDefinitions_coversSneakyThrows() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    // Invalid JSON to trigger JsonProcessingException
    String invalidJsonResponse = "{invalid json}";

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getMasterUrl())
                  .thenReturn(new java.net.URL("https://openshift.example.com"));

              HttpClient httpClient = mock(HttpClient.class);
              when(mock.getHttpClient()).thenReturn(httpClient);

              HttpRequest.Builder requestBuilder = mock(HttpRequest.Builder.class);
              when(httpClient.newHttpRequestBuilder()).thenReturn(requestBuilder);
              when(requestBuilder.uri(any(URI.class))).thenReturn(requestBuilder);
              when(requestBuilder.uri(anyString())).thenReturn(requestBuilder);

              HttpRequest httpRequest = mock(HttpRequest.class);
              when(requestBuilder.build()).thenReturn(httpRequest);

              HttpResponse<String> httpResponse = mock(HttpResponse.class);
              when(httpResponse.body()).thenReturn(invalidJsonResponse);

              CompletableFuture<HttpResponse<String>> future =
                  CompletableFuture.completedFuture(httpResponse);
              when(httpClient.sendAsync(any(HttpRequest.class), eq(String.class)))
                  .thenReturn(future);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      // Covers @SneakyThrows annotation - JsonProcessingException is wrapped and rethrown
      assertThrows(
          Exception.class, () -> client.getCustomResourceDefinitions("test-ns", "test-definition"));
    }
  }

  @Test
  void testGetNamespaceByName() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Namespace namespace = new Namespace();
    ObjectMeta meta = new ObjectMeta();
    meta.setName("test-namespace");
    namespace.setMetadata(meta);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              NonNamespaceOperation<Namespace, NamespaceList, Resource<Namespace>> namespaceOp =
                  mock(NonNamespaceOperation.class);
              Resource<Namespace> namespaceResource = mock(Resource.class);

              when(mock.namespaces()).thenReturn(namespaceOp);
              when(namespaceOp.withName("test-namespace")).thenReturn(namespaceResource);
              when(namespaceResource.get()).thenReturn(namespace);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      Namespace result = client.getNamespaceByName("test-namespace");

      assertNotNull(result);
      assertEquals("test-namespace", result.getMetadata().getName());
    }
  }

  @Test
  void testGetSecretsByName() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    Secret secret = new Secret();
    Map<String, String> data = new HashMap<>();
    data.put("key1", "value1");
    secret.setData(data);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);

              MixedOperation<Secret, SecretList, Resource<Secret>> secretOp =
                  mock(MixedOperation.class);
              Resource<Secret> secretResource = mock(Resource.class);

              when(mock.secrets()).thenReturn(secretOp);
              when(secretOp.withName("test-secret")).thenReturn(secretResource);
              when(secretResource.get()).thenReturn(secret);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      Map<String, String> result = client.getSecretsByName("test-secret");

      assertNotNull(result);
      assertEquals(1, result.size());
      assertEquals("value1", result.get("key1"));
    }
  }

  @Test
  void testGetNamespace() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      String result = client.getNamespace();

      assertNotNull(result);
      assertEquals("test-ns", result);
    }
  }

  @Test
  void testPerformPortForwarding_coversLambdaExpressions() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    // Create empty pod list to trigger fast exception
    // This will still cover the lambda expressions in the method
    PodList emptyPodList = new PodList();
    emptyPodList.setItems(List.of());

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
        mockConstruction(
            DefaultOpenShiftClient.class,
            (mock, context) -> {
              when(mock.inNamespace(anyString())).thenReturn(mock);
              when(mock.getNamespace()).thenReturn("test-ns");

              MixedOperation<Pod, PodList, PodResource<Pod>> podOp = mock(MixedOperation.class);
              FilterWatchListDeletable<Pod, PodList> filterable =
                  mock(FilterWatchListDeletable.class);

              when(mock.pods()).thenReturn(podOp);
              when(podOp.withLabel(anyString())).thenReturn(filterable);
              when(filterable.list()).thenReturn(emptyPodList);
            })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      // This will throw RuntimeException quickly because no pods found
      // But it still executes the lambda expressions: lbl -> osClient.pods().withLabel(lbl)...
      RuntimeException exception =
          assertThrows(
              RuntimeException.class,
              () -> client.performPortForwarding("app=test", "test-route", 8080));

      assertNotNull(exception);
      assertTrue(exception.getMessage().contains("No pods found"));
    }
  }

  @Test
  void testRunCleanUpJob() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> {
                  when(mock.inNamespace(anyString())).thenReturn(mock);

                  TektonClient tektonClient = mock(TektonClient.class);
                  when(mock.adapt(TektonClient.class)).thenReturn(tektonClient);
                });
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .runCleanUpJob(
                            any(OpenShiftClient.class), any(TektonClient.class), anyBoolean()))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(() -> client.runCleanUpJob(true));
    }
  }

  @Test
  void testRunRegistryRegulationsBuildPipeline() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> {
                  when(mock.inNamespace(anyString())).thenReturn(mock);

                  TektonClient tektonClient = mock(TektonClient.class);
                  when(mock.adapt(TektonClient.class)).thenReturn(tektonClient);
                });
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .runRegistryRegulationsBuildPipeline(
                            any(OpenShiftClient.class), any(TektonClient.class)))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(client::runRegistryRegulationsBuildPipeline);
    }
  }

  @Test
  void testRunDataModelBuildPipeline() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> {
                  when(mock.inNamespace(anyString())).thenReturn(mock);

                  TektonClient tektonClient = mock(TektonClient.class);
                  when(mock.adapt(TektonClient.class)).thenReturn(tektonClient);
                });
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .runDataModelBuildPipeline(
                            any(OpenShiftClient.class), any(TektonClient.class)))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(client::runDataModelBuildPipeline);
    }
  }

  @Test
  void testRunHistoryExcerptorPipeline() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    io.fabric8.tekton.pipeline.v1beta1.PipelineRun mockPipelineRun =
        mock(io.fabric8.tekton.pipeline.v1beta1.PipelineRun.class);

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> {
                  when(mock.inNamespace(anyString())).thenReturn(mock);

                  TektonClient tektonClient = mock(TektonClient.class);
                  when(mock.adapt(TektonClient.class)).thenReturn(tektonClient);
                });
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) -> {
                  when(mockHelper.runHistoryExcerptorPipeline(
                          any(OpenShiftClient.class),
                          any(TektonClient.class),
                          anyString(),
                          anyString()))
                      .thenReturn(mockPipelineRun);
                  when(mockHelper.extractReportDownloadLinkFromLogs(
                          any(OpenShiftClient.class),
                          any(io.fabric8.tekton.pipeline.v1beta1.PipelineRun.class)))
                      .thenReturn("https://example.com/report/download/test-uuid");
                })) {

      OkdClient client = new OkdClient(mockService, "test-ns");

      String result = client.runHistoryExcerptorPipeline("test-uuid", "test-table");

      assertNotNull(result);
      assertEquals("https://example.com/report/download/test-uuid", result);
    }
  }

  @Test
  void testWaitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock));
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .waitForLatestPipelineToBeCompleted(
                            any(OpenShiftClient.class), anyString()))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(client::waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted);
    }
  }

  @Test
  void testWaitForLatestRegistryRegulationsBuildPipelineToBeCompleted() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock));
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .waitForLatestPipelineToBeCompleted(
                            any(OpenShiftClient.class), anyString()))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(client::waitForLatestRegistryRegulationsBuildPipelineToBeCompleted);
    }
  }

  @Test
  void testAbortRegistryRegulationsCodeReviewPipelines() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock));
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .abortPipelines(any(OpenShiftClient.class), anyString()))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(client::abortRegistryRegulationsCodeReviewPipelines);
    }
  }

  @Test
  void testAbortRegistryRegulationsBuildPipelines() {
    when(mockService.getUser()).thenReturn(mockUser);
    when(mockUser.getLogin()).thenReturn("admin");
    when(mockUser.getPassword()).thenReturn("password");
    when(mockService.getUrl()).thenReturn("https://openshift.example.com");

    try (MockedConstruction<DefaultOpenShiftClient> mockConstruction =
            mockConstruction(
                DefaultOpenShiftClient.class,
                (mock, context) -> when(mock.inNamespace(anyString())).thenReturn(mock));
        MockedConstruction<TektonClientHelper> helperConstruction =
            mockConstruction(
                TektonClientHelper.class,
                (mockHelper, context) ->
                    doNothing()
                        .when(mockHelper)
                        .abortPipelines(any(OpenShiftClient.class), anyString()))) {

      OkdClient client = new OkdClient(mockService, "test-ns");
      assertDoesNotThrow(client::abortRegistryRegulationsBuildPipelines);
    }
  }
}
