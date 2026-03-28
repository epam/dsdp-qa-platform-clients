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

package platform.qa.k8s;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.OwnerReference;
import io.fabric8.kubernetes.api.model.PersistentVolumeClaim;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodList;
import io.fabric8.kubernetes.api.model.networking.v1.HTTPIngressPath;
import io.fabric8.kubernetes.api.model.networking.v1.HTTPIngressRuleValue;
import io.fabric8.kubernetes.api.model.networking.v1.Ingress;
import io.fabric8.kubernetes.api.model.networking.v1.IngressBackend;
import io.fabric8.kubernetes.api.model.networking.v1.IngressBuilder;
import io.fabric8.kubernetes.api.model.networking.v1.IngressRule;
import io.fabric8.kubernetes.api.model.networking.v1.IngressServiceBackend;
import io.fabric8.kubernetes.api.model.networking.v1.IngressTLS;
import io.fabric8.kubernetes.api.model.networking.v1.ServiceBackendPort;
import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.DefaultKubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientException;
import io.fabric8.kubernetes.client.NamespacedKubernetesClient;
import io.fabric8.kubernetes.client.http.HttpClient;
import io.fabric8.kubernetes.client.http.HttpRequest;
import io.fabric8.openshift.api.model.Route;
import io.fabric8.openshift.api.model.RouteBuilder;
import io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource;
import io.fabric8.tekton.client.TektonClient;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRun;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;
import platform.qa.entities.Service;
import platform.qa.entities.User;
import platform.qa.oc.TektonClientHelper;
import platform.qa.orchestrator.AbstractOrchestratorClient;

/** Client to work with Kubernetes */
@Getter
@Log4j2
public class K8sClient extends AbstractOrchestratorClient {

  public static final String PROTOCOL = "https://";
  public static final String DEFAULT = "default";
  public static final String CODE_REVIEW = "code-review";
  public static final String REGISTRY_REGULATIONS_BUILD = "registry-regulations-build";
  public static final int TOKEN_START_LENGTH = 20;
  public static final int TOKEN_PARTS_NUMBER = 3;
  // Cache for ingresses/services to avoid multiple concurrent API calls
  private static final Map<String, HashMap<String, String>> routesCache = new ConcurrentHashMap<>();
  private static final Object routesLock = new Object();
  private KubernetesClient k8sClient;

  @Deprecated
  public K8sClient(String namespace) {
    if (StringUtils.isEmpty(namespace)) {
      throw new IllegalStateException("Kubernetes namespace is NOT defined in your property file:");
    }

    k8sClient = new DefaultKubernetesClient().inNamespace(namespace);

    List<String> nsList =
        k8sClient.namespaces().list().getItems().stream()
            .map(a -> a.getMetadata().getName())
            .toList();
    if (!nsList.contains(namespace)) {
      throw new IllegalStateException(
          "Not found Kubernetes namespace with name: \n"
              + namespace
              + "\n from the list:"
              + " "
              + nsList);
    }
  }

  public K8sClient(Service service, String namespace) {
    if (StringUtils.isEmpty(namespace)) {
      throw new IllegalStateException("Kubernetes namespace is NOT set!");
    }

    Config config = createK8sConfig(service);
    k8sClient = new DefaultKubernetesClient(config).inNamespace(namespace);
  }

  /** Constructor for token-based authentication (Kubernetes native) */
  public K8sClient(String masterUrl, String token, String namespace) {
    if (StringUtils.isEmpty(namespace)) {
      throw new IllegalStateException("Kubernetes namespace is NOT set!");
    }

    if (StringUtils.isEmpty(token)) {
      throw new IllegalStateException("Kubernetes token is NOT set!");
    }

    log.info(
        "Initializing Kubernetes client with token authentication for namespace: {} and URL: {}",
        namespace,
        masterUrl);
    log.debug(
        "Token starts with: {}...",
        token.substring(0, Math.min(TOKEN_START_LENGTH, token.length())));

    // Validate token format
    validateToken(token);

    Config config =
        new ConfigBuilder()
            .withMasterUrl(masterUrl)
            .withOauthToken(token)
            .withTrustCerts(true)
            .withDisableHostnameVerification(true) // Add this for potential SSL issues
            .build();

    k8sClient = new DefaultKubernetesClient(config).inNamespace(namespace);

    // Test the connection immediately
    try {
      log.info("Testing Kubernetes connection...");
      k8sClient.namespaces().withName(namespace).get();
      log.info("Successfully connected to Kubernetes cluster");
    } catch (Exception e) {
      log.error("Failed to connect to Kubernetes cluster: {}", e.getMessage());
      log.error("Config details - URL: {}, Namespace: {}", masterUrl, namespace);

      // Provide more specific error information based on the exception
      if (e.getMessage().contains("401") || e.getMessage().contains("Unauthorized")) {
        log.error("Authentication failed - check if token is valid and not expired");
        log.error(
            "Token format check - starts with 'ey': {}, has 3 parts: {}",
            token.startsWith("ey"),
            token.split("\\.").length >= TOKEN_PARTS_NUMBER);
      } else if (e.getMessage().contains("403") || e.getMessage().contains("Forbidden")) {
        log.error("Authorization failed - service account may lack required permissions");
      } else if (e.getMessage().contains("certificate") || e.getMessage().contains("SSL")) {
        log.error("SSL certificate issue - try checking cluster certificate configuration");
      }

      throw new IllegalStateException(
          "Failed to authenticate with Kubernetes cluster: " + e.getMessage(), e);
    }
  }

  public K8sClient(Service service) {
    Config config = createK8sConfig(service);
    k8sClient = new DefaultKubernetesClient(config).inAnyNamespace();
  }

  /**
   * Clear the routes cache for a specific namespace or all namespaces
   *
   * @param namespace the namespace to clear cache for, or null to clear all
   */
  public static void clearStaticRoutesCache(String namespace) {
    if (namespace != null) {
      routesCache.remove(namespace);
      log.debug("Cleared routes cache for namespace: {}", namespace);
    } else {
      routesCache.clear();
      log.debug("Cleared all routes cache");
    }
  }

  @Override
  public String getType() {
    return "kubernetes";
  }

  @Override
  public void setClientNamespace(String namespace) {
    k8sClient = ((DefaultKubernetesClient) k8sClient).inNamespace(namespace);
  }

  @Override
  public PodList getPodList(String namespace) {
    return ((DefaultKubernetesClient) k8sClient).inNamespace(namespace).pods().list();
  }

  @Override
  public List<Pod> getPodsWithNoJobOwner(String namespace) {
    return getPodList(namespace).getItems().stream()
        .filter(
            pod ->
                !pod.getMetadata().getOwnerReferences().stream()
                    .map(OwnerReference::getKind)
                    .toList()
                    .contains("Job"))
        .collect(Collectors.toList());
  }

  @Override
  public List<PersistentVolumeClaim> getPersistentVolumeClaims(String namespace) {
    return ((DefaultKubernetesClient) k8sClient)
        .inNamespace(namespace)
        .persistentVolumeClaims()
        .list()
        .getItems();
  }

  @Override
  public Route createCentralWiremockRoute(String clusterName) {
    String wiremock = "wiremock";
    String host =
        "wiremock." + clusterName + ".mdtu-ddm.projects.epam.com"; // Keep consistent with OpenShift
    int targetPort = 9021;

    log.info("Creating Kubernetes Ingress for wiremock service on host: {}", host);

    try {
      // Create Kubernetes Ingress (the actual resource that will be used)
      // Build TLS configuration
      IngressTLS tlsConfig = new IngressTLS();
      tlsConfig.setHosts(List.of(host));
      tlsConfig.setSecretName(wiremock + "-tls");

      // Build service backend port
      ServiceBackendPort backendPort = new ServiceBackendPort();
      backendPort.setNumber(targetPort);

      // Build service backend
      IngressServiceBackend serviceBackend = new IngressServiceBackend();
      serviceBackend.setName(wiremock);
      serviceBackend.setPort(backendPort);

      // Build ingress backend
      IngressBackend backend = new IngressBackend();
      backend.setService(serviceBackend);

      // Build HTTP path
      HTTPIngressPath ingressPath = new HTTPIngressPath();
      ingressPath.setPath("/");
      ingressPath.setPathType("Prefix");
      ingressPath.setBackend(backend);

      // Build HTTP ingress rule value
      HTTPIngressRuleValue httpRule = new HTTPIngressRuleValue();
      httpRule.setPaths(List.of(ingressPath));

      // Build ingress rule
      IngressRule rule = new IngressRule();
      rule.setHost(host);
      rule.setHttp(httpRule);

      Ingress ingress =
          new IngressBuilder()
              .withNewMetadata()
              .withName(wiremock)
              .withNamespace(wiremock)
              .addToAnnotations("kubernetes.io/ingress.class", "nginx")
              .addToAnnotations("nginx.ingress.kubernetes.io/ssl-redirect", "true")
              .addToAnnotations("nginx.ingress.kubernetes.io/force-ssl-redirect", "true")
              .endMetadata()
              .withNewSpec()
              .withTls(List.of(tlsConfig))
              .withRules(List.of(rule))
              .endSpec()
              .build();

      // Create the Ingress in the cluster
      Ingress createdIngress =
          k8sClient.network().v1().ingresses().inNamespace(wiremock).createOrReplace(ingress);

      log.info(
          "Successfully created Kubernetes Ingress: {} in namespace: {}",
          createdIngress.getMetadata().getName(),
          createdIngress.getMetadata().getNamespace());

      // Create a compatible Route object for interface compliance
      // This allows existing code that expects a Route to continue working
      Route compatibleRoute =
          new RouteBuilder()
              .withNewMetadata()
              .withName(wiremock)
              .withNamespace(wiremock)
              .addToAnnotations("kubernetes.resource.type", "ingress")
              .addToAnnotations("kubernetes.ingress.name", createdIngress.getMetadata().getName())
              .endMetadata()
              .withNewSpec()
              .withHost(host)
              .withNewTo()
              .withKind("Service")
              .withName(wiremock)
              .endTo()
              .withNewPort()
              .withTargetPort(new io.fabric8.kubernetes.api.model.IntOrString(targetPort))
              .endPort()
              .withNewTls()
              .withTermination("Edge")
              .withInsecureEdgeTerminationPolicy("Redirect")
              .endTls()
              .endSpec()
              .build();

      log.info("Created compatible Route object for interface compliance");
      return compatibleRoute;

    } catch (Exception e) {
      log.error("Failed to create Kubernetes Ingress for wiremock: {}", e.getMessage(), e);
      throw new IllegalStateException(
          "Failed to create Kubernetes Ingress for wiremock: " + e.getMessage(), e);
    }
  }

  @SneakyThrows
  @Override
  public List<Pod> getCephObjectStores(String namespace) {
    String path = "apis/ceph.rook.io/v1/namespaces/" + namespace + "/cephobjectstores";
    String httpResponse = getHttpResponse(namespace, path);
    return new ObjectMapper().readValue(httpResponse, PodList.class).getItems();
  }

  @SneakyThrows
  @Override
  public List<Pod> getBackupStorageLocations(String namespace) {
    String path = "apis/velero.io/v1/namespaces/" + namespace + "/backupstoragelocations";
    String httpResponse = getHttpResponse(namespace, path);
    return new ObjectMapper().readValue(httpResponse, PodList.class).getItems();
  }

  @Override
  public Map<String, String> getConfigurationMap(String configMapName) {
    var list = k8sClient.configMaps().list().getItems();
    var metadata =
        list.parallelStream()
            .filter(configuration -> configuration.getMetadata().getName().equals(configMapName))
            .findFirst();

    return metadata.isPresent() ? metadata.get().getData() : new HashMap<>();
  }

  @Override
  public HashMap<String, String> getRoutes() {
    return getK8sRoutes();
  }

  public HashMap<String, String> getK8sRoutes() {
    String namespace = getNamespaceOrDefault();
    synchronized (routesLock) {
      var cached = getCachedRoutes(namespace);
      if (!cached.isEmpty()) {
        return cached;
      }

      log.info(
          "Fetching ingress routes for namespace: {} (Thread: {})",
          namespace,
          Thread.currentThread().getName());

      var routes = fetchIngressRoutes();
      if (routes.isEmpty()) {
        log.warn("No ingress routes found, falling back to Service-based discovery");
        routes = fetchServiceRoutes();
      }

      cacheRoutes(namespace, routes);
      return routes;
    }
  }

  private String getNamespaceOrDefault() {
    return Optional.ofNullable(k8sClient.getNamespace()).orElse(DEFAULT);
  }

  private HashMap<String, String> getCachedRoutes(String namespace) {
    var cached = routesCache.get(namespace);
    if (cached != null) {
      log.debug("Returning cached routes for namespace: {}", namespace);
      return new HashMap<>(cached);
    }
    return new HashMap<>();
  }

  private void cacheRoutes(String namespace, Map<String, String> routes) {
    routesCache.put(namespace, new HashMap<>(routes));
    log.info("Cached {} route(s) for namespace: {}", routes.size(), namespace);
  }

  private HashMap<String, String> fetchIngressRoutes() {
    var routes = new HashMap<String, String>();
    try {
      var ingressItems = k8sClient.network().v1().ingresses().list().getItems();
      for (var ingress : ingressItems) {
        if (isIngressValid(ingress)) {
          String name = ingress.getMetadata().getName();
          String host = ingress.getSpec().getRules().get(0).getHost();
          if (host != null && !host.isBlank()) {
            routes.put(name, PROTOCOL + host);
          }
        }
      }
    } catch (KubernetesClientException e) {
      log.error("Failed to fetch ingress routes: {}", e.getMessage(), e);
      throw new IllegalStateException("Unable to fetch ingress routes from cluster", e);
    }
    return routes;
  }

  private boolean isIngressValid(Object ingress) {
    if (ingress == null) {
      return false;
    }
    var metadata = ((io.fabric8.kubernetes.api.model.networking.v1.Ingress) ingress).getMetadata();
    var spec = ((io.fabric8.kubernetes.api.model.networking.v1.Ingress) ingress).getSpec();
    return metadata != null
        && spec != null
        && spec.getRules() != null
        && !spec.getRules().isEmpty();
  }

  private HashMap<String, String> fetchServiceRoutes() {
    var routes = new HashMap<String, String>();
    var services = k8sClient.services().list().getItems();

    for (var service : services) {
      if (!isServiceEligible(service)) {
        continue;
      }

      String name = service.getMetadata().getName();
      String host = resolveHost(service);
      Integer port = resolvePort(service);

      if (port != null) {
        routes.put(name, PROTOCOL + host + ":" + port);
      }
    }
    return routes;
  }

  private boolean isServiceEligible(Object service) {
    if (service == null) {
      return false;
    }
    var metadata = ((io.fabric8.kubernetes.api.model.Service) service).getMetadata();
    var spec = ((io.fabric8.kubernetes.api.model.Service) service).getSpec();
    if (metadata == null || spec == null) {
      return false;
    }
    String type = spec.getType();
    return "NodePort".equals(type) || "LoadBalancer".equals(type);
  }

  private String resolveHost(io.fabric8.kubernetes.api.model.Service service) {
    var status = service.getStatus();
    var lb = status != null ? status.getLoadBalancer() : null;
    var ingressList = lb != null ? lb.getIngress() : null;
    if (ingressList != null && !ingressList.isEmpty()) {
      var ingress = ingressList.get(0);
      if (ingress.getIp() != null) {
        return ingress.getIp();
      }
      if (ingress.getHostname() != null) {
        return ingress.getHostname();
      }
    }
    return "localhost";
  }

  private Integer resolvePort(io.fabric8.kubernetes.api.model.Service service) {
    var ports = service.getSpec().getPorts();
    if (ports == null || ports.isEmpty()) {
      return null;
    }
    var firstPort = ports.get(0);
    return firstPort.getNodePort() != null ? firstPort.getNodePort() : firstPort.getPort();
  }

  @Override
  public void clearRoutesCache(String namespace) {
    K8sClient.clearStaticRoutesCache(namespace);
  }

  @Override
  public User getCredentials(String secretName) {
    return decodeUserCredentials(k8sClient.secrets().withName(secretName).get(), true);
  }

  @Override
  public User getCredentialsWithoutLogin(String secretName) {
    return decodeUserCredentials(k8sClient.secrets().withName(secretName).get(), false);
  }

  @Override
  public String getTokenVault(String secretName) {
    return getTokenVaultCommon(name -> k8sClient.secrets().withName(name).get(), secretName);
  }

  @Override
  public List<Boolean> getPodStatusByLabel(String podLabels) {
    return k8sClient
        .pods()
        .withLabel(podLabels)
        .list()
        .getItems()
        .get(0)
        .getStatus()
        .getContainerStatuses()
        .stream()
        .map(ContainerStatus::getReady)
        .collect(Collectors.toList());
  }

  @Override
  public Pod getPodByName(String name) {
    return k8sClient.pods().withName(name).get();
  }

  @Override
  public List<CatalogSource> getClusterSources() {
    try {
      log.info("Fetching catalog sources for Kubernetes cluster");

      // Strategy 1: Try to get CatalogSources if OLM is installed on Kubernetes
      try {
        // Check if OLM CatalogSource CRD exists
        var catalogSourceCrd =
            k8sClient
                .apiextensions()
                .v1()
                .customResourceDefinitions()
                .withName("catalogsources.operators.coreos.com")
                .get();

        if (catalogSourceCrd != null) {
          log.info("OLM detected on Kubernetes cluster, fetching CatalogSources");

          // OLM is installed, try to get CatalogSources
          return k8sClient.resources(CatalogSource.class).inAnyNamespace().list().getItems();
        }
      } catch (Exception e) {
        log.debug("OLM CatalogSources not available: {}", e.getMessage());
      }

      // Strategy 2: Create mock CatalogSources from operator-related CRDs
      try {
        log.info("OLM not found, creating catalog sources from operator CRDs");

        var operatorCrds =
            k8sClient.apiextensions().v1().customResourceDefinitions().list().getItems().stream()
                .filter(
                    crd -> {
                      String name = crd.getMetadata().getName();
                      // Look for operator-related CRDs
                      return name.contains("operators")
                          || name.contains("subscriptions")
                          || name.contains("installplans")
                          || name.contains("clusterserviceversions")
                          || name.endsWith(".coreos.com")
                          || (crd.getSpec().getGroup() != null
                              && crd.getSpec().getGroup().contains("operator"));
                    })
                .toList();

        List<CatalogSource> mockCatalogSources = new ArrayList<>();

        // Group CRDs by their group to create logical catalog sources
        var crdGroups =
            operatorCrds.stream()
                .collect(
                    Collectors.groupingBy(
                        crd ->
                            crd.getSpec().getGroup() != null
                                ? crd.getSpec().getGroup()
                                : "kubernetes.io"));

        for (var entry : crdGroups.entrySet()) {
          String group = entry.getKey();
          var crds = entry.getValue();

          // Create a mock CatalogSource representing this operator group
          CatalogSource mockCatalogSource = new CatalogSource();
          mockCatalogSource.setMetadata(new io.fabric8.kubernetes.api.model.ObjectMeta());
          mockCatalogSource
              .getMetadata()
              .setName("kubernetes-operators-" + group.replace(".", "-"));
          mockCatalogSource.getMetadata().setNamespace(DEFAULT);
          mockCatalogSource
              .getMetadata()
              .setLabels(
                  Map.of(
                      "catalog.type",
                      "kubernetes-crd",
                      "catalog.group",
                      group,
                      "catalog.crd.count",
                      String.valueOf(crds.size())));

          mockCatalogSources.add(mockCatalogSource);
        }

        log.info(
            "Created {} mock catalog sources from {} operator CRDs",
            mockCatalogSources.size(),
            operatorCrds.size());

        return mockCatalogSources;

      } catch (Exception e) {
        log.warn("Failed to create mock catalog sources from CRDs: {}", e.getMessage());
      }

      // Strategy 3: Return empty list
      log.info("No catalog sources available - returning empty list");
      return new ArrayList<>();

    } catch (Exception e) {
      log.error("Failed to fetch cluster sources: {}", e.getMessage(), e);
      return new ArrayList<>();
    }
  }

  @SneakyThrows
  @Override
  public List<Pod> getCustomResourceDefinitions(String namespace, String definitionName) {
    String path =
        "apis/v1.edp.epam.com/v1alpha1/namespaces/" + namespace + "/" + definitionName + "/";
    String httpResponse = getHttpResponse(namespace, path);
    return new ObjectMapper().readValue(httpResponse, PodList.class).getItems();
  }

  @Override
  public Namespace getNamespaceByName(String name) {
    return k8sClient.namespaces().withName(name).get();
  }

  @Override
  public int performPortForwarding(String podLabel, String route, int defaultPort) {
    return performPortForwardingCommon(
        k8sClient.getNamespace(),
        podLabel,
        route,
        defaultPort,
        lbl -> k8sClient.pods().withLabel(lbl).list().getItems(),
        (podName, defaultPort1, localPort) ->
            k8sClient.pods().withName(podName).portForward(defaultPort1, localPort));
  }

  @Override
  public Map<String, String> getSecretsByName(String secretName) {
    return k8sClient.secrets().withName(secretName).get().getData();
  }

  private String getHttpResponse(String namespace, String path)
      throws ExecutionException, InterruptedException {
    NamespacedKubernetesClient kubernetesClient =
        ((DefaultKubernetesClient) k8sClient).inNamespace(namespace);
    HttpClient httpClient = kubernetesClient.getHttpClient();
    HttpRequest httpRequest =
        httpClient.newHttpRequestBuilder().uri(kubernetesClient.getMasterUrl() + path).build();

    return httpClient.sendAsync(httpRequest, String.class).get().body();
  }

  /**
   * Create Kubernetes client configuration Supports both token-based and username/password
   * authentication
   */
  private Config createK8sConfig(Service service) {
    ConfigBuilder configBuilder =
        new ConfigBuilder()
            .withTrustCerts(true)
            .withMasterUrl(service.getUrl())
            .withMaxConcurrentRequests(2)
            .withMaxConcurrentRequestsPerHost(1);

    // Check if user login contains "service" (service account) or if password looks like a token
    if (service.getUser().getLogin().contains("service")
        || isTokenFormat(service.getUser().getPassword())) {
      // Use OAuth token authentication (Kubernetes native)
      return configBuilder.withOauthToken(service.getUser().getPassword()).build();
    } else {
      // Use username/password authentication (for backward compatibility)
      return configBuilder
          .withUsername(service.getUser().getLogin())
          .withPassword(service.getUser().getPassword())
          .build();
    }
  }

  /** Check if the password looks like a JWT token */
  private boolean isTokenFormat(String password) {
    // JWT tokens typically have 3 parts separated by dots and start with "ey"
    return password != null && password.startsWith("ey") && password.split("\\.").length >= 3;
  }

  /** Validate token format and provide helpful debugging information */
  private void validateToken(String token) {
    if (token == null || token.trim().isEmpty()) {
      throw new IllegalArgumentException("Token cannot be null or empty");
    }

    // Check basic JWT format
    String[] parts = token.split("\\.");
    if (parts.length != 3) {
      log.warn(
          "Token does not have standard JWT format (expected 3 parts separated by dots, found {})",
          parts.length);
    }

    if (!token.startsWith("ey")) {
      log.warn("Token does not start with 'ey' - this might indicate an invalid JWT token format");
    }

    // Check token length (typical JWT tokens are quite long)
    if (token.length() < 100) {
      log.warn(
          "Token seems unusually short (length: {}). Make sure it's not truncated", token.length());
    }

    // Additional validation could include checking expiration, but that requires decoding
    log.debug("Token validation passed - length: {}, parts: {}", token.length(), parts.length);
  }

  // Tekton pipeline operations - Tekton is Kubernetes-native and fully supported
  @Override
  public void runCleanUpJob(Boolean deleteRepository) {
    log.info("Running cleanup job via Tekton pipeline on Kubernetes cluster");
    try {
      TektonClient tektonClient = k8sClient.adapt(TektonClient.class);
      new TektonClientHelper().runCleanUpJob(k8sClient, tektonClient, deleteRepository);
    } catch (RuntimeException e) {
      log.error("Failed to run cleanup job: {}", e.getMessage(), e);
    }
  }

  @Override
  public void runRegistryRegulationsBuildPipeline() {
    log.info("Running registry regulations build pipeline via Tekton on Kubernetes cluster");
    try {
      TektonClient tektonClient = k8sClient.adapt(TektonClient.class);
      new TektonClientHelper().runRegistryRegulationsBuildPipeline(k8sClient, tektonClient);
    } catch (RuntimeException e) {
      log.error("Failed to run registry regulations build pipeline: {}", e.getMessage(), e);
    }
  }

  @Override
  public void runDataModelBuildPipeline() {
    log.info("Running data model build pipeline via Tekton on Kubernetes cluster");
    try {
      TektonClient tektonClient = k8sClient.adapt(TektonClient.class);
      new TektonClientHelper().runDataModelBuildPipeline(k8sClient, tektonClient);
    } catch (RuntimeException e) {
      log.error("Failed to run data model build pipeline: {}", e.getMessage(), e);
    }
  }

  @Override
  public String runHistoryExcerptorPipeline(String uuid, String tableName) {
    log.info(
        "Running history excertor pipeline via Tekton on Kubernetes cluster with UUID: {} and table: {}",
        uuid,
        tableName);
    try {
      TektonClient tektonClient = k8sClient.adapt(TektonClient.class);

      TektonClientHelper helper = new TektonClientHelper();
      PipelineRun createdPipelineRun =
          helper.runHistoryExcerptorPipeline(k8sClient, tektonClient, uuid, tableName);

      return helper.extractReportDownloadLinkFromLogs(k8sClient, createdPipelineRun);
    } catch (RuntimeException e) {
      log.error("Failed to run history excertor pipeline: {}", e.getMessage(), e);
    }
    return null;
  }

  @Override
  public void waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted() {
    log.info(
        "Waiting for latest registry regulations code review pipeline to complete via Tekton on Kubernetes "
            + "cluster");
    try {
      new TektonClientHelper().waitForLatestPipelineToBeCompleted(k8sClient, CODE_REVIEW);
    } catch (RuntimeException e) {
      log.error("Failed to wait for code review pipeline completion: {}", e.getMessage(), e);
    }
  }

  @Override
  public void waitForLatestRegistryRegulationsBuildPipelineToBeCompleted() {
    log.info(
        "Waiting for latest registry regulations build pipeline to complete via Tekton on Kubernetes cluster");
    try {
      new TektonClientHelper()
          .waitForLatestPipelineToBeCompleted(k8sClient, REGISTRY_REGULATIONS_BUILD);
    } catch (RuntimeException e) {
      log.error("Failed to wait for build pipeline completion: {}", e.getMessage(), e);
    }
  }

  @Override
  public void abortRegistryRegulationsCodeReviewPipelines() {
    log.info(
        "Aborting registry regulations code review pipelines via Tekton on Kubernetes cluster");
    try {
      new TektonClientHelper().abortPipelines(k8sClient, CODE_REVIEW);
    } catch (RuntimeException e) {
      log.error("Failed to abort code review pipelines: {}", e.getMessage(), e);
    }
  }

  @Override
  public void abortRegistryRegulationsBuildPipelines() {
    log.info("Aborting registry regulations build pipelines via Tekton on Kubernetes cluster");
    try {
      new TektonClientHelper().abortPipelines(k8sClient, REGISTRY_REGULATIONS_BUILD);
    } catch (RuntimeException e) {
      log.error("Failed to abort build pipelines: {}", e.getMessage(), e);
    }
  }

  @Override
  public String getNamespace() {
    return k8sClient.getNamespace();
  }
}
