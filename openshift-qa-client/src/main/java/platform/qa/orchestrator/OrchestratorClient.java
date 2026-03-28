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

package platform.qa.orchestrator;

import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.PersistentVolumeClaim;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodList;
import io.fabric8.openshift.api.model.Route;
import io.fabric8.openshift.api.model.operatorhub.v1alpha1.CatalogSource;
import platform.qa.entities.User;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Common interface for orchestrator clients (OpenShift, Kubernetes)
 * Provides abstraction for cluster operations independent of the orchestrator type
 */
public interface OrchestratorClient {

    String getType();

    /**
     * Set the namespace for the client operations
     *
     * @param namespace the namespace to work with
     */
    void setClientNamespace(String namespace);

    /**
     * Get the current namespace the client is operating in
     *
     * @return current namespace
     */
    String getNamespace();

    /**
     * Get list of pods in the specified namespace
     *
     * @param namespace the namespace to search in
     * @return list of pods
     */
    PodList getPodList(String namespace);

    /**
     * Get pods that don't have Job as owner
     *
     * @param namespace the namespace to search in
     * @return list of pods without job owners
     */
    List<Pod> getPodsWithNoJobOwner(String namespace);

    /**
     * Get persistent volume claims in namespace
     *
     * @param namespace the namespace to search in
     * @return list of persistent volume claims
     */
    List<PersistentVolumeClaim> getPersistentVolumeClaims(String namespace);

    /**
     * Get routes or ingresses (depending on orchestrator type)
     *
     * @return map of route names to URLs
     */
    HashMap<String, String> getRoutes();

    /**
     * Clear routes cache
     *
     * @param namespace the namespace to clear cache for, or null for all
     */
    void clearRoutesCache(String namespace);

    /**
     * Get credentials from secret
     *
     * @param secretName name of the secret
     * @return user credentials
     */
    User getCredentials(String secretName);

    /**
     * Get credentials without login from secret
     *
     * @param secretName name of the secret
     * @return user credentials (password only)
     */
    User getCredentialsWithoutLogin(String secretName);

    /**
     * Get token from vault secret
     *
     * @param secretName name of the secret
     * @return decoded token
     */
    String getTokenVault(String secretName);

    /**
     * Get pod status by label
     *
     * @param podLabels pod labels to search for
     * @return list of readiness statuses
     */
    List<Boolean> getPodStatusByLabel(String podLabels);

    /**
     * Get pod by name
     *
     * @param name pod name
     * @return pod object
     */
    Pod getPodByName(String name);

    /**
     * Get configuration map data
     *
     * @param configMapName name of the config map
     * @return map of configuration data
     */
    Map<String, String> getConfigurationMap(String configMapName);

    /**
     * Perform port forwarding for a pod
     *
     * @param podLabel    label to find the pod
     * @param route       route identifier for pod selection
     * @param defaultPort default port to forward from
     * @return local port number
     */
    int performPortForwarding(String podLabel, String route, int defaultPort);

    /**
     * Get secrets by name
     *
     * @param secretName name of the secret
     * @return map of secret data
     */
    Map<String, String> getSecretsByName(String secretName);

    /**
     * Get namespace by name
     *
     * @param name namespace name
     * @return namespace object
     */
    Namespace getNamespaceByName(String name);

    /**
     * Get catalog sources (OpenShift specific, may return empty for K8s)
     *
     * @return list of catalog sources
     */
    List<CatalogSource> getClusterSources();

    /**
     * Get custom resource definitions
     *
     * @param namespace      target namespace
     * @param definitionName CRD name
     * @return list of pods (custom resources)
     */
    List<Pod> getCustomResourceDefinitions(String namespace, String definitionName);

    /**
     * Get Ceph object stores
     *
     * @param namespace target namespace
     * @return list of ceph object stores
     */
    List<Pod> getCephObjectStores(String namespace);

    /**
     * Get backup storage locations
     *
     * @param namespace target namespace
     * @return list of backup storage locations
     */
    List<Pod> getBackupStorageLocations(String namespace);

    /**
     * Create a route (OpenShift) or ingress (Kubernetes) for central wiremock
     *
     * @param clusterName cluster name for host generation
     * @return route object (or equivalent)
     */
    Route createCentralWiremockRoute(String clusterName);

    /**
     * Run cleanup job using Tekton
     *
     * @param deleteRepository whether to delete repository
     */
    void runCleanUpJob(Boolean deleteRepository);

    /**
     * Run registry regulations build pipeline
     */
    void runRegistryRegulationsBuildPipeline();

    /**
     * Run data model build pipeline
     */
    void runDataModelBuildPipeline();

    /**
     * Run history excerptor pipeline
     *
     * @param uuid      unique identifier
     * @param tableName table name
     * @return report download link
     */
    String runHistoryExcerptorPipeline(String uuid, String tableName);

    /**
     * Wait for latest registry regulations code review pipeline to complete
     */
    void waitForLatestRegistryRegulationsCodeReviewPipelineToBeCompleted();

    /**
     * Wait for latest registry regulations build pipeline to complete
     */
    void waitForLatestRegistryRegulationsBuildPipelineToBeCompleted();

    /**
     * Abort registry regulations code review pipelines
     */
    void abortRegistryRegulationsCodeReviewPipelines();

    /**
     * Abort registry regulations build pipelines
     */
    void abortRegistryRegulationsBuildPipelines();
}
