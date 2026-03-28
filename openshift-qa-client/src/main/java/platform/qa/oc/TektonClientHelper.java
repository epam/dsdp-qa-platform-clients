package platform.qa.oc;

import static org.awaitility.Awaitility.await;

import io.fabric8.kubernetes.api.model.ConfigMap;
import io.fabric8.kubernetes.api.model.EmptyDirVolumeSource;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientException;
import io.fabric8.kubernetes.client.dsl.Resource;
import io.fabric8.openshift.client.OpenShiftClient;
import io.fabric8.tekton.client.TektonClient;
import io.fabric8.tekton.pipeline.v1beta1.ArrayOrString;
import io.fabric8.tekton.pipeline.v1beta1.Param;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRefBuilder;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRun;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRunBuilder;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRunSpec;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRunSpecBuilder;
import io.fabric8.tekton.pipeline.v1beta1.WorkspaceBindingBuilder;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.extern.log4j.Log4j2;
import org.assertj.core.api.Assertions;

@Log4j2
public class TektonClientHelper {

  public static final String CLEANUP = "cleanup";
  public static final String DELETE_REGISTRY_REGULATIONS_GERRIT_REPOSITORY =
      "delete_registry_regulations_gerrit_repository";
  public static final String SOURCE = "source";
  public static final String CLEANUP_RUN = "cleanup-run-";
  public static final String REGISTRY_REGULATIONS_BUILD = "registry-regulations-build";
  public static final String GERRIT_PROJECT = "gerrit_project";
  public static final String REGISTRY_REGULATIONS = "registry-regulations";
  public static final String REGISTRY_REGULATIONS_BUILD_RUN = "registry-regulations-build-run-";
  public static final String HISTORY_EXCERPTOR = "history-excerptor";
  public static final String TABLE_NAME = "table_name";
  public static final String HISTORY_EXCERPTOR_RUN = "history-excerptor-run-";
  public static final String SUCCEEDED = "Succeeded";
  public static final String COMPLETED = "Completed";
  public static final String TEKTON_DEV_PIPELINE_RUN = "tekton.dev/pipelineRun";
  public static final String RUNNING = "Running";
  public static final String STATUS_OF_PIPELINE_RUN = "Status of PipelineRun {}: {}";
  public static final int TIME_TO_COMPLETE_PIPE = 15;
  public static final int INTERVAL = 10;

  public void runCleanUpJob(
      OpenShiftClient osClient, TektonClient tektonClient, Boolean deleteRepository) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName(CLEANUP).build())
            .withParams(
                List.of(
                    new Param(
                        DELETE_REGISTRY_REGULATIONS_GERRIT_REPOSITORY,
                        new ArrayOrString(String.valueOf(deleteRepository)))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(CLEANUP_RUN.concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(osClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
  }

  public void runRegistryRegulationsBuildPipeline(
      OpenShiftClient osClient, TektonClient tektonClient) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName(REGISTRY_REGULATIONS_BUILD).build())
            .withParams(List.of(new Param(GERRIT_PROJECT, new ArrayOrString(REGISTRY_REGULATIONS))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(REGISTRY_REGULATIONS_BUILD_RUN.concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(osClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
  }

  public void runDataModelBuildPipeline(OpenShiftClient osClient, TektonClient tektonClient) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(
                new PipelineRefBuilder().withName("registry-regulations-data-model-build").build())
            .withParams(List.of(new Param(GERRIT_PROJECT, new ArrayOrString(REGISTRY_REGULATIONS))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(
                "registry-regulations-data-model-build-run-"
                    .concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(osClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
  }

  public PipelineRun runHistoryExcerptorPipeline(
      OpenShiftClient osClient, TektonClient tektonClient, String uuid, String tableName) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName(HISTORY_EXCERPTOR).build())
            .withParams(
                List.of(
                    new Param("uuid", new ArrayOrString(uuid)),
                    new Param(TABLE_NAME, new ArrayOrString(tableName))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(HISTORY_EXCERPTOR_RUN.concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(osClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
    return createdPipelineRun;
  }

  protected void waitForTektonPipelineToBeCompleted(
      TektonClient tektonClient, PipelineRun createdPipelineRun) {
    log.info(
        "Waiting for Tekton pipeline to be completed: {}",
        createdPipelineRun.getMetadata().getName());
    await()
        .pollInterval(INTERVAL, TimeUnit.SECONDS)
        .atMost(TIME_TO_COMPLETE_PIPE, TimeUnit.MINUTES)
        .pollInSameThread()
        .ignoreExceptionsInstanceOf(NullPointerException.class)
        .untilAsserted(
            () -> {
              String status =
                  tektonClient
                      .v1beta1()
                      .pipelineRuns()
                      .inNamespace(createdPipelineRun.getMetadata().getNamespace())
                      .withName(createdPipelineRun.getMetadata().getName())
                      .fromServer()
                      .get()
                      .getStatus()
                      .getConditions()
                      .get(0)
                      .getReason();
              Assertions.assertThat(status).isIn(SUCCEEDED, COMPLETED);
            });
    log.info("Tekton pipeline completed: {}", createdPipelineRun.getMetadata().getName());
  }

  public void waitForLatestPipelineToBeCompleted(OpenShiftClient osClient, String namePattern) {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);
    String namespace = osClient.getNamespace();

    List<PipelineRun> matchingPipelineRuns =
        getPipelineRunsList(osClient, namespace).stream()
            .filter(pipelineRun -> pipelineRun.getMetadata().getName().contains(namePattern))
            .toList();

    PipelineRun latestPipelineRun =
        matchingPipelineRuns.stream()
            .max(
                Comparator.comparing(
                    pipelineRun -> pipelineRun.getMetadata().getCreationTimestamp()))
            .orElseThrow(
                () ->
                    new RuntimeException(
                        "No pipeline runs found matching the pattern: " + namePattern));

    String pipelineRunName = latestPipelineRun.getMetadata().getName();

    await()
        .pollInterval(INTERVAL, TimeUnit.SECONDS)
        .atMost(TIME_TO_COMPLETE_PIPE, TimeUnit.MINUTES)
        .pollInSameThread()
        .ignoreExceptionsInstanceOf(NullPointerException.class)
        .untilAsserted(
            () -> {
              String status =
                  tektonClient
                      .v1beta1()
                      .pipelineRuns()
                      .inNamespace(namespace)
                      .withName(pipelineRunName)
                      .fromServer()
                      .get()
                      .getStatus()
                      .getConditions()
                      .get(0)
                      .getReason();
              Assertions.assertThat(status).isIn(SUCCEEDED, COMPLETED);
            });

    log.info("Pipeline run '{}' completed successfully", pipelineRunName);
  }

  public String extractReportDownloadLinkFromLogs(
      OpenShiftClient osClient, PipelineRun pipelineRun) {
    log.info(
        "Extracting report download link from pipeline logs: {}",
        pipelineRun.getMetadata().getName());

    String namespace = pipelineRun.getMetadata().getNamespace();
    String pipelineRunName = pipelineRun.getMetadata().getName();

    var pods =
        osClient
            .pods()
            .inNamespace(namespace)
            .withLabel(TEKTON_DEV_PIPELINE_RUN, pipelineRunName)
            .list()
            .getItems();

    for (var pod : pods) {
      String podName = pod.getMetadata().getName();
      log.info("Retrieving logs for pod: {}", podName);

      try {
        String logs = osClient.pods().inNamespace(namespace).withName(podName).getLog(true);
        String reportLink = extractLinkFromLogs(logs);
        if (reportLink != null) {
          log.info("Extracted report download link: {}", reportLink);
          return reportLink;
        }
      } catch (KubernetesClientException e) {
        log.error("Failed to retrieve logs for pod: {}", podName, e);
      }
    }

    throw new RuntimeException("REPORT_DOWNLOAD_LINK not found in pipeline logs");
  }

  private String extractLinkFromLogs(String logs) {
    String regex = "REPORT_DOWNLOAD_LINK:\\s*(https?://[^\\s]+)";
    Pattern pattern = Pattern.compile(regex);
    Matcher matcher = pattern.matcher(logs);

    if (matcher.find()) {
      return matcher.group(1);
    }

    return null;
  }

  public List<PipelineRun> getPipelineRunsList(OpenShiftClient osClient, String namespace) {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);
    return tektonClient.v1beta1().pipelineRuns().inNamespace(namespace).list().getItems();
  }

  public void abortPipelines(OpenShiftClient osClient, String namePattern) {
    TektonClient tektonClient = osClient.adapt(TektonClient.class);
    String namespace = osClient.getNamespace();
    List<PipelineRun> runningPipelineRuns = getPipelineRunsList(osClient, namespace);
    List<PipelineRun> pipelinesToAbort =
        runningPipelineRuns.stream()
            .filter(pipelineRun -> pipelineRun.getMetadata().getName().contains(namePattern))
            .filter(
                pipelineRun ->
                    pipelineRun.getStatus() != null
                        && pipelineRun.getStatus().getConditions() != null
                        && pipelineRun.getStatus().getConditions().stream()
                            .anyMatch(reason -> RUNNING.equals(reason.getReason())))
            .toList();
    List<String> pipelineNamesToAbort =
        pipelinesToAbort.stream()
            .map(pipelineRun -> pipelineRun.getMetadata().getName())
            .collect(Collectors.toList());
    log.info("Отримання списку пайплайнів для зупинки '{}'", pipelineNamesToAbort);

    pipelinesToAbort.forEach(
        pipelineRun -> {
          try {
            PipelineRun updatedPipelineRun =
                new PipelineRunBuilder(pipelineRun)
                    .editOrNewSpec()
                    .withStatus("Cancelled")
                    .endSpec()
                    .build();

            tektonClient
                .v1beta1()
                .pipelineRuns()
                .inNamespace(namespace)
                .withName(pipelineRun.getMetadata().getName())
                .patch(updatedPipelineRun);
            log.info("Пайплайн '{}' успішно зупинений", pipelineRun.getMetadata().getName());
          } catch (KubernetesClientException e) {
            log.error(
                "Failed to abort pipeline '{}': {}",
                pipelineRun.getMetadata().getName(),
                e.getMessage());
            log.error("Status code: {}", e.getCode());
            log.error("Status reason: {}", e.getStatus().getReason());
            log.error("Status message: {}", e.getStatus().getMessage());
          }
        });

    deleteConfigMapIfExists(osClient, namespace);

    log.info("Pipelines aborted with pattern '{}'", namePattern);
  }

  private void deleteConfigMapIfExists(OpenShiftClient osClient, String namespace) {
    try {
      deleteSpecificConfigMap(osClient, namespace, "registry-regulations-build-pipeline-lock");
      deleteSpecificConfigMap(
          osClient, namespace, "registry-regulations-code-review-pipeline-lock");
    } catch (Exception e) {
      log.error("Failed to delete one of the ConfigMaps in namespace '{}'", namespace, e);
    }
  }

  private void deleteSpecificConfigMap(
      OpenShiftClient osClient, String namespace, String configMapName) {
    try {
      Resource<ConfigMap> configMapResource =
          osClient.configMaps().inNamespace(namespace).withName(configMapName);

      if (configMapResource.get() != null) {
        configMapResource.delete();
        log.info("Deleted ConfigMap '{}' in namespace '{}'", configMapName, namespace);
      } else {
        log.info("ConfigMap '{}' does not exist in namespace '{}'", configMapName, namespace);
      }
    } catch (Exception e) {
      log.error("Failed to delete ConfigMap '{}' in namespace '{}'", configMapName, namespace, e);
    }
  }

  // Overloaded methods for KubernetesClient (used by K8sClient)
  public void runCleanUpJob(
      KubernetesClient k8sClient, TektonClient tektonClient, Boolean deleteRepository) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName(CLEANUP).build())
            .withParams(
                List.of(
                    new Param(
                        DELETE_REGISTRY_REGULATIONS_GERRIT_REPOSITORY,
                        new ArrayOrString(String.valueOf(deleteRepository)))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(CLEANUP_RUN.concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(k8sClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
  }

  public void runRegistryRegulationsBuildPipeline(
      KubernetesClient k8sClient, TektonClient tektonClient) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName(REGISTRY_REGULATIONS_BUILD).build())
            .withParams(List.of(new Param(GERRIT_PROJECT, new ArrayOrString(REGISTRY_REGULATIONS))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(REGISTRY_REGULATIONS_BUILD_RUN.concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(k8sClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
  }

  public void runDataModelBuildPipeline(KubernetesClient k8sClient, TektonClient tektonClient) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName("data-model-build").build())
            .withParams(List.of(new Param(GERRIT_PROJECT, new ArrayOrString("data-model"))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName("data-model-build-run-".concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    PipelineRun createdPipelineRun =
        tektonClient
            .v1beta1()
            .pipelineRuns()
            .inNamespace(k8sClient.getNamespace())
            .create(pipelineRun);

    waitForTektonPipelineToBeCompleted(tektonClient, createdPipelineRun);
  }

  public PipelineRun runHistoryExcerptorPipeline(
      KubernetesClient k8sClient, TektonClient tektonClient, String uuid, String tableName) {
    PipelineRunSpec spec =
        new PipelineRunSpecBuilder()
            .withPipelineRef(new PipelineRefBuilder().withName(HISTORY_EXCERPTOR).build())
            .withParams(
                List.of(
                    new Param("excerpt_uuid", new ArrayOrString(uuid)),
                    new Param(TABLE_NAME, new ArrayOrString(tableName))))
            .withWorkspaces(
                Collections.singletonList(
                    new WorkspaceBindingBuilder()
                        .withName(SOURCE)
                        .withEmptyDir(new EmptyDirVolumeSource())
                        .build()))
            .build();

    PipelineRun pipelineRun =
        new PipelineRunBuilder()
            .withNewMetadata()
            .withName(HISTORY_EXCERPTOR_RUN.concat(System.currentTimeMillis() + ""))
            .endMetadata()
            .withSpec(spec)
            .build();

    return tektonClient
        .v1beta1()
        .pipelineRuns()
        .inNamespace(k8sClient.getNamespace())
        .create(pipelineRun);
  }

  public String extractReportDownloadLinkFromLogs(
      KubernetesClient k8sClient, PipelineRun pipelineRun) {
    log.info("Waiting for completion of PipelineRun {}", pipelineRun.getMetadata().getName());
    await()
        .atMost(TIME_TO_COMPLETE_PIPE, TimeUnit.MINUTES)
        .until(
            () -> {
              PipelineRun actualPipelineRun =
                  k8sClient
                      .adapt(TektonClient.class)
                      .v1beta1()
                      .pipelineRuns()
                      .inNamespace(k8sClient.getNamespace())
                      .withName(pipelineRun.getMetadata().getName())
                      .get();
              log.info(
                  STATUS_OF_PIPELINE_RUN,
                  actualPipelineRun.getMetadata().getName(),
                  actualPipelineRun.getStatus().getConditions().get(0).getReason());
              return !actualPipelineRun
                  .getStatus()
                  .getConditions()
                  .get(0)
                  .getReason()
                  .equalsIgnoreCase(RUNNING);
            });

    log.info("Getting logs for PipelineRun {}", pipelineRun.getMetadata().getName());
    try {
      List<Pod> pods =
          k8sClient
              .pods()
              .inNamespace(k8sClient.getNamespace())
              .withLabel(TEKTON_DEV_PIPELINE_RUN, pipelineRun.getMetadata().getName())
              .list()
              .getItems();

      for (Pod pod : pods) {
        String logs =
            k8sClient
                .pods()
                .inNamespace(k8sClient.getNamespace())
                .withName(pod.getMetadata().getName())
                .getLog();

        Pattern pattern = Pattern.compile("Download report: (.*)");
        Matcher matcher = pattern.matcher(logs);
        if (matcher.find()) {
          return matcher.group(1);
        }
      }
    } catch (Exception e) {
      log.error("Failed to extract download link from logs", e);
    }

    Assertions.fail("Failed to extract report download link from pipeline logs");
    return null;
  }

  public void waitForLatestPipelineToBeCompleted(KubernetesClient k8sClient, String pipelineName) {
    log.info("Waiting for completion of pipeline: {}", pipelineName);
    await()
        .atMost(TIME_TO_COMPLETE_PIPE, TimeUnit.MINUTES)
        .until(
            () -> {
              List<PipelineRun> pipelineRuns =
                  k8sClient
                      .adapt(TektonClient.class)
                      .v1beta1()
                      .pipelineRuns()
                      .inNamespace(k8sClient.getNamespace())
                      .list()
                      .getItems()
                      .stream()
                      .filter(x -> x.getMetadata().getName().contains(pipelineName))
                      .sorted(Comparator.comparing(x -> x.getMetadata().getCreationTimestamp()))
                      .toList();

              PipelineRun latestPipelineRun = pipelineRuns.get(pipelineRuns.size() - 1);
              log.info(
                  STATUS_OF_PIPELINE_RUN,
                  latestPipelineRun.getMetadata().getName(),
                  latestPipelineRun.getStatus().getConditions().get(0).getReason());

              return !latestPipelineRun
                  .getStatus()
                  .getConditions()
                  .get(0)
                  .getReason()
                  .equalsIgnoreCase(RUNNING);
            });
  }

  public void abortPipelines(KubernetesClient k8sClient, String pipelineNamePattern) {
    log.info("Aborting pipelines with name pattern: {}", pipelineNamePattern);
    List<PipelineRun> pipelineRuns =
        k8sClient
            .adapt(TektonClient.class)
            .v1beta1()
            .pipelineRuns()
            .inNamespace(k8sClient.getNamespace())
            .list()
            .getItems()
            .stream()
            .filter(x -> x.getMetadata().getName().contains(pipelineNamePattern))
            .filter(x -> x.getStatus().getConditions().get(0).getReason().equalsIgnoreCase(RUNNING))
            .toList();

    for (PipelineRun pipelineRun : pipelineRuns) {
      log.info("Cancelling PipelineRun: {}", pipelineRun.getMetadata().getName());
      pipelineRun.getSpec().setStatus("CancelledRunFinally");
      k8sClient
          .adapt(TektonClient.class)
          .v1beta1()
          .pipelineRuns()
          .inNamespace(k8sClient.getNamespace())
          .withName(pipelineRun.getMetadata().getName())
          .replace(pipelineRun);
    }
  }
}
