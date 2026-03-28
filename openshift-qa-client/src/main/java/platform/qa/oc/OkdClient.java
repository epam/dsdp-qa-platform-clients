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

package platform.qa.oc;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.OwnerReference;
import io.fabric8.kubernetes.api.model.PersistentVolumeClaim;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodList;
import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.http.HttpClient;
import io.fabric8.kubernetes.client.http.HttpRequest;
import io.fabric8.openshift.api.model.Route;
import io.fabric8.openshift.api.model.RouteBuilder;
import io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource;
import io.fabric8.openshift.client.DefaultOpenShiftClient;
import io.fabric8.openshift.client.NamespacedOpenShiftClient;
import io.fabric8.openshift.client.OpenShiftClient;
import io.fabric8.tekton.client.TektonClient;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRun;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;
import platform.qa.entities.Service;
import platform.qa.entities.User;
import platform.qa.orchestrator.AbstractOrchestratorClient;

/** Client to work with Openshift */
@Getter
@Log4j2
public class OkdClient extends AbstractOrchestratorClient {

  // Cache for routes to avoid multiple concurrent API calls
  private static final Map<String, HashMap<String, String>> routesCache = new ConcurrentHashMap<>();
  private static final Object routesLock = new Object();
  private static final String CODE_REVIEW = "code-review";
  private static final String REGISTRY_REGULATIONS_BUILD = "registry-regulations-build";
  private OpenShiftClient osClient;

  @Deprecated
  public OkdClient(String namespace) {
    if (StringUtils.isEmpty(namespace)) {
      throw new IllegalStateException("Openshift namespace is NOT defined in your property file:");
    }

    osClient = new DefaultOpenShiftClient().inNamespace(namespace);

    List<String> nsList =
        osClient.projects().list().getItems().stream().map(a -> a.getMetadata().getName()).toList();
    if (!nsList.contains(namespace)) {
      throw new IllegalStateException(
          "Not found OpenShift namespace with name: \n"
              + namespace
              + "\n from the list:"
              + " "
              + nsList);
    }
  }

  public OkdClient(Service service, String namespace) {
    if (StringUtils.isEmpty(namespace)) {
      throw new IllegalStateException("Openshift namespace is NOT set!");
    }

    var configBuilder =
        new ConfigBuilder()
            .withUsername(service.getUser().getLogin())
            .withTrustCerts(true)
            .withMasterUrl(service.getUrl())
            .withMaxConcurrentRequests(64) // Limit concurrent requests
            .withMaxConcurrentRequestsPerHost(32); // Limit per-host requests
    var config = getOkdClientWithPassword(service, configBuilder);

    osClient = new DefaultOpenShiftClient(config).inNamespace(namespace);
  }

  public OkdClient(Service service) {
    var configBuilder =
        new ConfigBuilder()
            .withUsername(service.getUser().getLogin())
            .withTrustCerts(true)
            .withMasterUrl(service.getUrl())
            .withMaxConcurrentRequests(64) // Limit concurrent requests
            .withMaxConcurrentRequestsPerHost(32); // Limit per-host requests
    var config = getOkdClientWithPassword(service, configBuilder);

    osClient = new DefaultOpenShiftClient(config).inAnyNamespace();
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
    return "openshift";
  }

  public void setOsClientNamespace(String namespace) {
    osClient = ((DefaultOpenShiftClient) osClient).inNamespace(namespace);
  }

  @Override
  public void setClientNamespace(String namespace) {
    setOsClientNamespace(namespace);
  }

  public PodList getPodList(String namespace) {
    return ((DefaultOpenShiftClient) osClient).inNamespace(namespace).pods().list();
  }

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

  public List<PersistentVolumeClaim> getPersistentVolumeClaims(String namespace) {
    return ((DefaultOpenShiftClient) osClient)
        .inNamespace(namespace)
        .persistentVolumeClaims()
        .list()
        .getItems();
  }

  public Route createCentralWiremockRoute(String clusterName) {
    String wiremock = "wiremock";
    String host = "wiremock.apps." + clusterName + ".mdtu-ddm.projects.epam.com";
    int targetPort = 9021;

    Route route =
        new RouteBuilder()
            .withNewMetadata()
            .withName(wiremock)
            .withNamespace(wiremock)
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

    return osClient.routes().inNamespace(wiremock).createOrReplace(route);
  }

  @SneakyThrows
  public List<Pod> getCephObjectStores(String namespace) {
    String path = "apis/ceph.rook.io/v1/namespaces/" + namespace + "/cephobjectstores";
    String httpResponse = getHttpResponse(namespace, path);
    return new ObjectMapper().readValue(httpResponse, PodList.class).getItems();
  }

  @SneakyThrows
  public List<Pod> getBackupStorageLocations(String namespace) {
    String path = "apis/velero.io/v1/namespaces/" + namespace + "/backupstoragelocations";
    String httpResponse = getHttpResponse(namespace, path);
    return new ObjectMapper().readValue(httpResponse, PodList.class).getItems();
  }

  public Map<String, String> getConfigurationMap(String configMapName) {
    var list = osClient.configMaps().list().getItems();
    var metadata =
        list.parallelStream()
            .filter(configuration -> configuration.getMetadata().getName().equals(configMapName))
            .findFirst();

    return metadata.isPresent() ? metadata.get().getData() : new HashMap<>();
  }

  @Override
  public HashMap<String, String> getRoutes() {
    return getOkdRoutes();
  }

  public HashMap<String, String> getOkdRoutes() {
    String namespace = osClient.getNamespace();
    String cacheKey = namespace != null ? namespace : "default";

    // Use synchronized block for the entire method to ensure thread safety
    synchronized (routesLock) {
      // Check cache first
      HashMap<String, String> cachedRoutes = routesCache.get(cacheKey);
      if (cachedRoutes != null) {
        log.debug("Returning cached routes for namespace: {}", cacheKey);
        return new HashMap<>(cachedRoutes);
      }

      log.info(
          "Fetching routes from OpenShift API for namespace: {} (Thread: {})",
          cacheKey,
          Thread.currentThread().getName());

      try {
        var list = osClient.routes().list().getItems();

        HashMap<String, String> mapRoutes = new HashMap<>();

        for (var route : list) {
          var key = route.getMetadata().getName();
          var value =
              (route.getSpec().getPath() != null)
                  ? (route.getSpec().getHost() + route.getSpec().getPath())
                  : route.getSpec().getHost();
          mapRoutes.put(key, "https://" + value);
        }

        // Cache the result
        routesCache.put(cacheKey, new HashMap<>(mapRoutes));
        log.info("Successfully cached {} routes for namespace: {}", mapRoutes.size(), cacheKey);

        return mapRoutes;
      } catch (Exception e) {
        log.error("Failed to fetch routes for namespace: {} - {}", cacheKey, e.getMessage());
        throw e;
      }
    }
  }

  @Override
  public void clearRoutesCache(String namespace) {
    clearStaticRoutesCache(namespace);
  }

  @Override
  public User getCredentials(String secretName) {
    return decodeUserCredentials(osClient.secrets().withName(secretName).get(), true);
  }

  @Override
  public User getCredentialsWithoutLogin(String secretName) {
    return decodeUserCredentials(osClient.secrets().withName(secretName).get(), false);
  }

  @Override
  public String getTokenVault(String secretName) {
    return getTokenVaultCommon(name -> osClient.secrets().withName(name).get(), secretName);
  }

  public List<Boolean> getPodStatusByLabel(String podLabels) {
    return osClient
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

  public Pod getPodByName(String name) {
    return osClient.pods().withName(name).get();
  }

  @Override
  public List<CatalogSource> getClusterSources() {
    return osClient.operatorHub().catalogSources().list().getItems();
  }

  @SneakyThrows
  public List<Pod> getCustomResourceDefinitions(String namespace, String definitionName) {
    String path =
        "apis/v1.edp.epam.com/v1alpha1/namespaces/" + namespace + "/" + definitionName + "/";
    String httpResponse = getHttpResponse(namespace, path);
    return new ObjectMapper().readValue(httpResponse, PodList.class).getItems();
  }

  public Namespace getNamespaceByName(String name) {
    return osClient.namespaces().withName(name).get();
  }

  @Override
  public int performPortForwarding(String podLabel, String route, int defaultPort) {
    return performPortForwardingCommon(
        osClient.getNamespace(),
        podLabel,
        route,
        defaultPort,
        lbl -> osClient.pods().withLabel(lbl).list().getItems(),
        (podName, defaultPort1, localPort) ->
            osClient.pods().withName(podName).portForward(defaultPort1, localPort));
  }

  public Map<String, String> getSecretsByName(String secretName) {
    return osClient.secrets().withName(secretName).get().getData();
  }

  private String getHttpResponse(String namespace, String path)
      throws ExecutionException, InterruptedException {
    NamespacedOpenShiftClient openShiftClient =
        ((DefaultOpenShiftClient) osClient).inNamespace(namespace);
    HttpClient httpClient = openShiftClient.getHttpClient();
    HttpRequest httpRequest =
        httpClient.newHttpRequestBuilder().uri(openShiftClient.getMasterUrl() + path).build();

    return httpClient.sendAsync(httpRequest, String.class).get().body();
  }

  private Config getOkdClientWithPassword(Service service, ConfigBuilder configBuilder) {
    if (service.getUser().getLogin().contains("service")) {
      return configBuilder.withOauthToken(service.getUser().getPassword()).build();
    } else {
      return configBuilder.withPassword(service.getUser().getPassword()).build();
    }
  }

  public void runCleanUpJob(Boolean deleteRepository) {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);
    new TektonClientHelper().runCleanUpJob(osClient, tektonClient, deleteRepository);
  }

  public void runRegistryRegulationsBuildPipeline() {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);
    new TektonClientHelper().runRegistryRegulationsBuildPipeline(osClient, tektonClient);
  }

  public void runDataModelBuildPipeline() {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);
    new TektonClientHelper().runDataModelBuildPipeline(osClient, tektonClient);
  }

  public String runHistoryExcerptorPipeline(String uuid, String tableName) {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);

    TektonClientHelper helper = new TektonClientHelper();
    PipelineRun createdPipelineRun =
        helper.runHistoryExcerptorPipeline(osClient, tektonClient, uuid, tableName);

    return helper.extractReportDownloadLinkFromLogs(osClient, createdPipelineRun);
  }

  public void waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted() {
    new TektonClientHelper().waitForLatestPipelineToBeCompleted(osClient, CODE_REVIEW);
  }

  public void waitForLatestRegistryRegulationsBuildPipelineToBeCompleted() {
    new TektonClientHelper()
        .waitForLatestPipelineToBeCompleted(osClient, REGISTRY_REGULATIONS_BUILD);
  }

  public void abortRegistryRegulationsCodeReviewPipelines() {
    new TektonClientHelper().abortPipelines(osClient, CODE_REVIEW);
  }

  public void abortRegistryRegulationsBuildPipelines() {
    new TektonClientHelper().abortPipelines(osClient, REGISTRY_REGULATIONS_BUILD);
  }

  @Override
  public String getNamespace() {
    return osClient.getNamespace();
  }
}
