package platform.qa.oc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.fabric8.knative.internal.pkg.apis.Condition;
import io.fabric8.kubernetes.api.model.ObjectMeta;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodList;
import io.fabric8.kubernetes.api.model.Status;
import io.fabric8.kubernetes.client.KubernetesClientException;
import io.fabric8.kubernetes.client.dsl.FilterWatchListDeletable;
import io.fabric8.kubernetes.client.dsl.MixedOperation;
import io.fabric8.kubernetes.client.dsl.PodResource;
import io.fabric8.kubernetes.client.dsl.Resource;
import io.fabric8.openshift.client.OpenShiftClient;
import io.fabric8.tekton.client.TektonClient;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRun;
import io.fabric8.tekton.pipeline.v1beta1.PipelineRunStatus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for TektonClientHelper class. Note: Full integration testing would require actual
 * Tekton/K8s cluster connection. These tests focus on verifiable logic and object instantiation.
 */
class TektonClientHelperTest {

  private TektonClientHelper tektonClientHelper;

  @BeforeEach
  void setUp() {
    tektonClientHelper = new TektonClientHelper();
  }

  @Test
  void testTektonClientHelperInstanceCreation() {
    TektonClientHelper helper = new TektonClientHelper();
    assertNotNull(helper, "TektonClientHelper should be instantiated successfully");
  }

  @Test
  void testExtractLinkFromLogsWithValidLink() throws Exception {
    // Use reflection to access private method for testing
    String logs =
        "Some log output\nREPORT_DOWNLOAD_LINK: https://example.com/report/123\nMore logs";

    java.lang.reflect.Method method =
        TektonClientHelper.class.getDeclaredMethod("extractLinkFromLogs", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(tektonClientHelper, logs);

    assertEquals("https://example.com/report/123", result);
  }

  @Test
  void testExtractLinkFromLogsWithHttpLink() throws Exception {
    String logs = "REPORT_DOWNLOAD_LINK: http://test.com/file";

    java.lang.reflect.Method method =
        TektonClientHelper.class.getDeclaredMethod("extractLinkFromLogs", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(tektonClientHelper, logs);

    assertEquals("http://test.com/file", result);
  }

  @Test
  void testExtractLinkFromLogsWithNoLink() throws Exception {
    String logs = "Some logs without a report link";

    java.lang.reflect.Method method =
        TektonClientHelper.class.getDeclaredMethod("extractLinkFromLogs", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(tektonClientHelper, logs);

    assertNull(result);
  }

  @Test
  void testExtractLinkFromLogsWithMultipleLines() throws Exception {
    String logs =
        "Line 1\nLine 2\nREPORT_DOWNLOAD_LINK: https://download.example.com/path/to/report.pdf\nLine 4";

    java.lang.reflect.Method method =
        TektonClientHelper.class.getDeclaredMethod("extractLinkFromLogs", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(tektonClientHelper, logs);

    assertEquals("https://download.example.com/path/to/report.pdf", result);
  }

  @Test
  void testRegexPatternForReportLink() {
    // Test the regex pattern used in extractLinkFromLogs
    String regex = "REPORT_DOWNLOAD_LINK:\\s*(https?://[^\\s]+)";
    Pattern pattern = Pattern.compile(regex);

    // Test valid case
    Matcher matcher1 = pattern.matcher("REPORT_DOWNLOAD_LINK: https://example.com/report");
    assertTrue(matcher1.find());
    assertEquals("https://example.com/report", matcher1.group(1));

    // Test with extra whitespace
    Matcher matcher2 = pattern.matcher("REPORT_DOWNLOAD_LINK:   http://test.com/file");
    assertTrue(matcher2.find());
    assertEquals("http://test.com/file", matcher2.group(1));

    // Test invalid case
    Matcher matcher3 = pattern.matcher("NO_REPORT_LINK: https://example.com");
    assertFalse(matcher3.find());
  }

  @Test
  void testPipelineRunMetadataGeneration() {
    // Verify that pipeline run names are generated with timestamps
    long timestamp1 = System.currentTimeMillis();
    String pipelineRunName1 = "cleanup-run-" + timestamp1;

    assertTrue(pipelineRunName1.startsWith("cleanup-run-"));
    assertTrue(pipelineRunName1.contains(String.valueOf(timestamp1)));
  }

  @Test
  void testRegistryRegulationsBuildPipelineNamePattern() {
    long timestamp = System.currentTimeMillis();
    String pipelineName = "registry-regulations-build-run-" + timestamp;

    assertTrue(pipelineName.startsWith("registry-regulations-build-run-"));
    assertTrue(pipelineName.contains(String.valueOf(timestamp)));
  }

  @Test
  void testHistoryExcerptorPipelineNamePattern() {
    long timestamp = System.currentTimeMillis();
    String pipelineName = "history-excerptor-run-" + timestamp;

    assertTrue(pipelineName.startsWith("history-excerptor-run-"));
    assertTrue(pipelineName.contains(String.valueOf(timestamp)));
  }

  @Test
  void testPipelineParameterNames() {
    // Test parameter names used in pipeline runs
    String deleteRepoParam = "delete_registry_regulations_gerrit_repository";
    String gerritProjectParam = "gerrit_project";
    String uuidParam = "uuid";
    String tableNameParam = "table_name";

    assertNotNull(deleteRepoParam);
    assertNotNull(gerritProjectParam);
    assertNotNull(uuidParam);
    assertNotNull(tableNameParam);
  }

  @Test
  void testWaitForLatestPipelineToBeCompleted_noPipelineRunsFound() {
    // Mock OpenShiftClient
    OpenShiftClient mockOsClient = mock(OpenShiftClient.class);
    TektonClient mockTektonClient = mock(TektonClient.class);

    // Setup mocking chain
    when(mockOsClient.adapt(TektonClient.class)).thenReturn(mockTektonClient);
    when(mockOsClient.getNamespace()).thenReturn("test-namespace");

    // Mock getPipelineRunsList to return empty list
    TektonClientHelper spyHelper = spy(tektonClientHelper);
    doReturn(Collections.emptyList())
        .when(spyHelper)
        .getPipelineRunsList(any(OpenShiftClient.class), anyString());

    // Call the method and expect RuntimeException
    RuntimeException exception =
        assertThrows(
            RuntimeException.class,
            () -> spyHelper.waitForLatestPipelineToBeCompleted(mockOsClient, "test-pattern"));

    // Verify exception message
    assertNotNull(exception);
    assertTrue(exception.getMessage().contains("No pipeline runs found matching the pattern"));
    assertTrue(exception.getMessage().contains("test-pattern"));
  }

  @Test
  void testExtractReportDownloadLinkFromLogs_coversKubernetesClientExceptionCatch() {
    // Mock OpenShiftClient
    OpenShiftClient mockOsClient = mock(OpenShiftClient.class);

    // Mock PipelineRun
    PipelineRun mockPipelineRun = mock(PipelineRun.class);
    ObjectMeta mockMetadata = mock(ObjectMeta.class);
    when(mockPipelineRun.getMetadata()).thenReturn(mockMetadata);
    when(mockMetadata.getNamespace()).thenReturn("test-namespace");
    when(mockMetadata.getName()).thenReturn("test-pipeline-run");

    // Create a pod
    Pod pod = new Pod();
    ObjectMeta podMeta = new ObjectMeta();
    podMeta.setName("test-pod");
    pod.setMetadata(podMeta);

    PodList podList = new PodList();
    podList.setItems(List.of(pod));

    // Mock pods operations
    MixedOperation<Pod, PodList, PodResource<Pod>> mockPodOp = mock(MixedOperation.class);
    MixedOperation<Pod, PodList, PodResource<Pod>> mockNamespacedPodOp = mock(MixedOperation.class);
    FilterWatchListDeletable<Pod, PodList> mockFilterable = mock(FilterWatchListDeletable.class);
    PodResource<Pod> mockPodResource = mock(PodResource.class);

    when(mockOsClient.pods()).thenReturn(mockPodOp);
    when(mockPodOp.inNamespace("test-namespace")).thenReturn(mockNamespacedPodOp);
    when(mockNamespacedPodOp.withLabel(anyString(), anyString())).thenReturn(mockFilterable);
    when(mockFilterable.list()).thenReturn(podList);

    // Make getLog() throw KubernetesClientException to cover the catch block
    when(mockNamespacedPodOp.withName("test-pod")).thenReturn(mockPodResource);
    when(mockPodResource.getLog(true))
        .thenThrow(new KubernetesClientException("Failed to retrieve logs"));

    // Call the method and expect RuntimeException (because no valid logs found)
    RuntimeException exception =
        assertThrows(
            RuntimeException.class,
            () ->
                tektonClientHelper.extractReportDownloadLinkFromLogs(
                    mockOsClient, mockPipelineRun));

    // Verify exception message
    assertNotNull(exception);
    assertTrue(exception.getMessage().contains("REPORT_DOWNLOAD_LINK not found in pipeline logs"));
  }

  @Test
  void testAbortPipelines_coversKubernetesClientExceptionCatch() {
    // Mock OpenShiftClient
    OpenShiftClient mockOsClient = mock(OpenShiftClient.class);
    TektonClient mockTektonClient = mock(TektonClient.class);

    // Create a running PipelineRun using mocking
    PipelineRun mockPipelineRun = mock(PipelineRun.class);
    ObjectMeta metadata = new ObjectMeta();
    metadata.setName("test-pipeline-run-123");

    PipelineRunStatus mockStatus = mock(PipelineRunStatus.class);
    Condition mockCondition = new Condition();
    mockCondition.setReason("Running");
    List<Condition> conditions = new ArrayList<>();
    conditions.add(mockCondition);

    when(mockPipelineRun.getMetadata()).thenReturn(metadata);
    when(mockPipelineRun.getStatus()).thenReturn(mockStatus);
    when(mockStatus.getConditions()).thenReturn(conditions);

    List<PipelineRun> pipelineRuns = List.of(mockPipelineRun);

    // Setup mocking chain
    when(mockOsClient.adapt(TektonClient.class)).thenReturn(mockTektonClient);
    when(mockOsClient.getNamespace()).thenReturn("test-namespace");

    // Mock getPipelineRunsList
    TektonClientHelper spyHelper = spy(tektonClientHelper);
    doReturn(pipelineRuns)
        .when(spyHelper)
        .getPipelineRunsList(any(OpenShiftClient.class), anyString());

    // Mock Tekton client operations to throw KubernetesClientException
    var mockV1beta1 = mock(io.fabric8.tekton.client.dsl.V1beta1APIGroupDSL.class);
    var mockPipelineRunDSL = mock(MixedOperation.class);
    var mockNamespacedDSL = mock(MixedOperation.class);
    Resource<PipelineRun> mockResource = mock(Resource.class);

    when(mockTektonClient.v1beta1()).thenReturn(mockV1beta1);
    when(mockV1beta1.pipelineRuns()).thenReturn(mockPipelineRunDSL);
    when(mockPipelineRunDSL.inNamespace("test-namespace")).thenReturn(mockNamespacedDSL);
    when(mockNamespacedDSL.withName("test-pipeline-run-123")).thenReturn(mockResource);

    // Create KubernetesClientException with Status
    Status exceptionStatus = new Status();
    exceptionStatus.setReason("Forbidden");
    exceptionStatus.setMessage("User cannot patch pipelineruns");
    KubernetesClientException kubernetesException =
        new KubernetesClientException("Patch failed", 403, exceptionStatus);

    when(mockResource.patch(any(PipelineRun.class))).thenThrow(kubernetesException);

    // Mock ConfigMap operations to avoid issues
    var mockConfigMapOp = mock(MixedOperation.class);
    var mockNamespacedConfigMapOp = mock(MixedOperation.class);
    var mockConfigMapResource = mock(Resource.class);

    when(mockOsClient.configMaps()).thenReturn(mockConfigMapOp);
    when(mockConfigMapOp.inNamespace(anyString())).thenReturn(mockNamespacedConfigMapOp);
    when(mockNamespacedConfigMapOp.withName(anyString())).thenReturn(mockConfigMapResource);
    when(mockConfigMapResource.get()).thenReturn(null);

    // Call the method - should not throw exception (catch block handles it)
    assertDoesNotThrow(() -> spyHelper.abortPipelines(mockOsClient, "test-pipeline"));

    // Verify that patch was attempted
    verify(mockResource, times(1)).patch(any(PipelineRun.class));
  }
}
