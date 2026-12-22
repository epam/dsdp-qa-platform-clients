package platform.qa.oc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.fabric8.knative.internal.pkg.apis.Condition;
import io.fabric8.kubernetes.api.model.ConfigMap;
import io.fabric8.kubernetes.api.model.ConfigMapList;
import io.fabric8.kubernetes.api.model.ObjectMeta;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodList;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.MixedOperation;
import io.fabric8.kubernetes.client.dsl.NonNamespaceOperation;
import io.fabric8.kubernetes.client.dsl.PodResource;
import io.fabric8.kubernetes.client.dsl.Resource;
import io.fabric8.openshift.client.OpenShiftClient;
import io.fabric8.tekton.client.TektonClient;
import io.fabric8.tekton.client.dsl.V1beta1APIGroupDSL;
import io.fabric8.tekton.pipeline.v1beta1.*;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

class TektonClientHelperMockedTest {

  private TektonClientHelper helper;

  private OpenShiftClient osClient;
  private TektonClient tekton;
  private V1beta1APIGroupDSL v1;

  private MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> pipelineOps;
  private NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> pipelineNN;
  private Resource<PipelineRun> pipelineRes;

  @BeforeEach
  void setup() {
    helper = new TektonClientHelper();

    osClient = mock(OpenShiftClient.class);

    tekton = mock(TektonClient.class);
    v1 = mock(V1beta1APIGroupDSL.class);

    when(osClient.adapt(TektonClient.class)).thenReturn(tekton);
    when(osClient.getNamespace()).thenReturn("test-ns");

    pipelineOps = mock(MixedOperation.class);
    pipelineNN = mock(NonNamespaceOperation.class);
    pipelineRes = mock(Resource.class);

    when(tekton.v1beta1()).thenReturn(v1);
    when(v1.pipelineRuns()).thenReturn(pipelineOps);
  }

  // ---------------------------------------------------------------------
  // 1. getPipelineRunsList
  // ---------------------------------------------------------------------
  @Test
  void testGetPipelineRunsList() {
    PipelineRun pr = new PipelineRun();
    PipelineRunList list = new PipelineRunList();
    list.setItems(List.of(pr));

    // chain of mocks
    when(pipelineOps.inNamespace("test-ns")).thenReturn(pipelineNN);
    when(pipelineNN.list()).thenReturn(list);

    List<PipelineRun> items = helper.getPipelineRunsList(osClient, "test-ns");

    assertEquals(1, items.size());
  }

  // ---------------------------------------------------------------------
  // 2. extractReportDownloadLinkFromLogs SUCCESS
  // ---------------------------------------------------------------------
  @Test
  void testExtractReportDownloadLink_success() {
    Pod pod = new Pod();
    ObjectMeta md = new ObjectMeta();
    md.setName("pod-1");
    pod.setMetadata(md);

    PodList podList = new PodList();
    podList.setItems(List.of(pod));

    MixedOperation<Pod, PodList, PodResource<Pod>> podOps = mock(MixedOperation.class);
    NonNamespaceOperation<Pod, PodList, PodResource<Pod>> podNN = mock(NonNamespaceOperation.class);
    PodResource<Pod> podRes = mock(PodResource.class);

    when(osClient.pods()).thenReturn(podOps);
    when(podOps.inNamespace("test-ns")).thenReturn(podNN);
    when(podNN.withLabel("tekton.dev/pipelineRun", "run123")).thenReturn(podNN);
    when(podNN.list()).thenReturn(podList);
    when(podNN.withName("pod-1")).thenReturn(podRes);

    when(podRes.getLog(true)).thenReturn("REPORT_DOWNLOAD_LINK: https://site.com/x");

    PipelineRun pr = new PipelineRun();
    ObjectMeta prMd = new ObjectMeta();
    prMd.setName("run123");
    prMd.setNamespace("test-ns");
    pr.setMetadata(prMd);

    String link = helper.extractReportDownloadLinkFromLogs(osClient, pr);

    assertEquals("https://site.com/x", link);
  }

  // ---------------------------------------------------------------------
  // 3. extractReportDownloadLinkFromLogs FAILS
  // ---------------------------------------------------------------------
  @Test
  void testExtractReportDownloadLink_noLink() {

    Pod pod = new Pod();
    ObjectMeta md = new ObjectMeta();
    md.setName("pod-2");
    pod.setMetadata(md);

    PodList podList = new PodList();
    podList.setItems(List.of(pod));

    MixedOperation<Pod, PodList, PodResource<Pod>> podOps = mock(MixedOperation.class);
    NonNamespaceOperation<Pod, PodList, PodResource<Pod>> podNN = mock(NonNamespaceOperation.class);
    PodResource<Pod> podRes = mock(PodResource.class);

    when(osClient.pods()).thenReturn(podOps);
    when(podOps.inNamespace("test-ns")).thenReturn(podNN);
    when(podNN.withLabel("tekton.dev/pipelineRun", "run999")).thenReturn(podNN);
    when(podNN.list()).thenReturn(podList);
    when(podNN.withName("pod-2")).thenReturn(podRes);

    when(podRes.getLog(true)).thenReturn("boring logs");

    PipelineRun pr = new PipelineRun();
    ObjectMeta prMd = new ObjectMeta();
    prMd.setName("run999");
    prMd.setNamespace("test-ns");
    pr.setMetadata(prMd);

    assertThrows(
        RuntimeException.class, () -> helper.extractReportDownloadLinkFromLogs(osClient, pr));
  }

  // ---------------------------------------------------------------------
  // 4. abortPipelines — running → patch
  // ---------------------------------------------------------------------
  @Test
  void testAbortPipelines() {

    // RUNNING pipeline
    PipelineRun pr = new PipelineRun();

    ObjectMeta md = new ObjectMeta();
    md.setName("abc-running");
    pr.setMetadata(md);

    Condition cond = new Condition();
    cond.setReason("Running");

    PipelineRunStatus status = new PipelineRunStatus();
    status.setConditions(List.of(cond)); // <-- FIXED
    pr.setStatus(status);

    PipelineRunList list = new PipelineRunList();
    list.setItems(List.of(pr));

    // pipeline mocks
    when(pipelineOps.inNamespace("test-ns")).thenReturn(pipelineNN);
    when(pipelineNN.list()).thenReturn(list);
    when(pipelineNN.withName("abc-running")).thenReturn(pipelineRes);

    // configMap mocks
    MixedOperation<ConfigMap, ConfigMapList, Resource<ConfigMap>> cmOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<ConfigMap, ConfigMapList, Resource<ConfigMap>> cmNN =
        mock(NonNamespaceOperation.class);
    Resource<ConfigMap> cmRes = mock(Resource.class);

    when(osClient.configMaps()).thenReturn(cmOps);
    when(cmOps.inNamespace("test-ns")).thenReturn(cmNN);
    when(cmNN.withName(any())).thenReturn(cmRes);
    when(cmRes.get()).thenReturn(new ConfigMap());

    helper.abortPipelines(osClient, "abc");

    verify(pipelineRes, atLeastOnce()).patch(any(PipelineRun.class));
  }

  // ---------------------------------------------------------------------
  // 5. runCleanUpJob — create() MUST return REAL object
  // ---------------------------------------------------------------------
  @Test
  void testRunCleanUpJob_callsCreate() throws Exception {

    TektonClientHelper spyHelper = spy(new TektonClientHelper());

    var method =
        TektonClientHelper.class.getDeclaredMethod(
            "waitForTektonPipelineToBeCompleted", TektonClient.class, PipelineRun.class);
    method.setAccessible(true);

    doNothing().when(spyHelper).waitForTektonPipelineToBeCompleted(any(), any());

    PipelineRun created = new PipelineRun();
    ObjectMeta md = new ObjectMeta();
    md.setName("cleanup-run-123");
    md.setNamespace("test-ns");
    created.setMetadata(md);

    when(pipelineOps.inNamespace("test-ns")).thenReturn(pipelineNN);

    when(pipelineNN.create(ArgumentMatchers.<PipelineRun>any())).thenReturn(created);

    spyHelper.runCleanUpJob(osClient, tekton, true);

    verify(pipelineNN, atLeastOnce()).create(ArgumentMatchers.<PipelineRun>any());

    verify(spyHelper, times(1)).waitForTektonPipelineToBeCompleted(any(), any());
  }

  @Test
  void testAbortPipelines_k8s_variant() {
    KubernetesClient k8sClient = mock(KubernetesClient.class);
    when(k8sClient.getNamespace()).thenReturn("test-ns");

    TektonClient tekCl = mock(TektonClient.class);
    when(k8sClient.adapt(TektonClient.class)).thenReturn(tekCl);

    V1beta1APIGroupDSL v1Api = mock(V1beta1APIGroupDSL.class);
    when(tekCl.v1beta1()).thenReturn(v1Api);

    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> pipeOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> nnOps =
        mock(NonNamespaceOperation.class);

    Resource<PipelineRun> replaceRes = mock(Resource.class);

    when(v1Api.pipelineRuns()).thenReturn(pipeOps);
    when(pipeOps.inNamespace("test-ns")).thenReturn(nnOps);

    PipelineRun pr = new PipelineRun();

    ObjectMeta meta = new ObjectMeta();
    meta.setName("abc-123-running");
    pr.setMetadata(meta);

    PipelineRunSpec spec = new PipelineRunSpec();
    pr.setSpec(spec);

    io.fabric8.knative.internal.pkg.apis.Condition cond =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    cond.setReason("Running");

    PipelineRunStatus st = new PipelineRunStatus();
    st.setConditions(List.of(cond));

    pr.setStatus(st);

    PipelineRunList list = new PipelineRunList();
    list.setItems(List.of(pr));

    when(nnOps.list()).thenReturn(list);

    when(nnOps.withName("abc-123-running")).thenReturn(replaceRes);

    TektonClientHelper help = new TektonClientHelper();
    help.abortPipelines(k8sClient, "abc");

    verify(replaceRes, times(1)).replace(any(PipelineRun.class));

    assertEquals(
        "CancelledRunFinally",
        pr.getSpec().getStatus(),
        "PipelineRun status must be changed before replace()");
  }

  @Test
  void testWaitForLatestPipelineToBeCompleted() {
    KubernetesClient k8sClient = mock(KubernetesClient.class);
    TektonClient tekCl = mock(TektonClient.class);
    V1beta1APIGroupDSL v1Api = mock(V1beta1APIGroupDSL.class);
    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);

    when(k8sClient.getNamespace()).thenReturn("test-ns");
    when(k8sClient.adapt(TektonClient.class)).thenReturn(tekCl);
    when(tekCl.v1beta1()).thenReturn(v1Api);
    when(v1Api.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("test-ns")).thenReturn(prNN);

    PipelineRun prOld = new PipelineRun();
    ObjectMeta mdOld = new ObjectMeta();
    mdOld.setName("pipe-123");
    mdOld.setCreationTimestamp("2024-01-01T10:00:00Z");
    prOld.setMetadata(mdOld);

    PipelineRunStatus stOld = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition cOld =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    cOld.setReason("Running");
    stOld.setConditions(List.of(cOld));
    prOld.setStatus(stOld);

    PipelineRun prLatest = new PipelineRun();
    ObjectMeta mdLatest = new ObjectMeta();
    mdLatest.setName("pipe-123");
    mdLatest.setCreationTimestamp("2024-01-01T12:00:00Z");
    prLatest.setMetadata(mdLatest);

    PipelineRunStatus stLatest = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition cLatest =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    cLatest.setReason("Succeeded");
    stLatest.setConditions(List.of(cLatest));
    prLatest.setStatus(stLatest);

    PipelineRunList prList = new PipelineRunList();
    prList.setItems(List.of(prOld, prLatest));

    when(prNN.list()).thenReturn(prList);

    TektonClientHelper help = new TektonClientHelper();

    help.waitForLatestPipelineToBeCompleted(k8sClient, "pipe-");

    assertEquals("Succeeded", prLatest.getStatus().getConditions().get(0).getReason());
  }

  @Test
  void testRunRegistryRegulationsBuildPipeline_callsCreateAndWait() throws Exception {

    TektonClientHelper spyHelper = spy(new TektonClientHelper());

    var waitMethod =
        TektonClientHelper.class.getDeclaredMethod(
            "waitForTektonPipelineToBeCompleted", TektonClient.class, PipelineRun.class);
    waitMethod.setAccessible(true);
    doNothing().when(spyHelper).waitForTektonPipelineToBeCompleted(any(), any());

    OpenShiftClient osClientMock = mock(OpenShiftClient.class);
    when(osClientMock.getNamespace()).thenReturn("test-ns");

    TektonClient tekCl = mock(TektonClient.class);
    V1beta1APIGroupDSL v1beta1 = mock(V1beta1APIGroupDSL.class);
    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);

    when(osClientMock.adapt(TektonClient.class)).thenReturn(tekCl);
    when(tekCl.v1beta1()).thenReturn(v1beta1);
    when(v1beta1.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("test-ns")).thenReturn(prNN);

    PipelineRun created = new PipelineRun();
    ObjectMeta md = new ObjectMeta();
    md.setName("registry-regulations-build-run-12345");
    md.setNamespace("test-ns");
    created.setMetadata(md);

    when(prNN.create(ArgumentMatchers.<PipelineRun>any())).thenReturn(created);

    // ---- WHEN ----
    spyHelper.runRegistryRegulationsBuildPipeline(osClientMock, tekCl);

    // ---- THEN ----
    verify(prNN, times(1)).create(ArgumentMatchers.<PipelineRun>any());

    verify(spyHelper, times(1))
        .waitForTektonPipelineToBeCompleted(eq(tekCl), any(PipelineRun.class));

    ArgumentCaptor<PipelineRun> captor = ArgumentCaptor.forClass(PipelineRun.class);
    verify(prNN).create(captor.capture());
    PipelineRun createdArg = captor.getValue();

    assertTrue(
        createdArg.getMetadata().getName().startsWith("registry-regulations-build-run-"),
        "Имя пайплайна должно начинаться с registry-regulations-build-run-");

    assertNotNull(createdArg.getSpec());
  }

  @Test
  void testExtractReportDownloadLinkFromLogs_k8s() {
    KubernetesClient k8sClient = mock(KubernetesClient.class);
    when(k8sClient.getNamespace()).thenReturn("test-ns");

    TektonClient tekCl = mock(TektonClient.class);
    when(k8sClient.adapt(TektonClient.class)).thenReturn(tekCl);

    V1beta1APIGroupDSL v1Api = mock(V1beta1APIGroupDSL.class);
    when(tekCl.v1beta1()).thenReturn(v1Api);

    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);
    Resource<PipelineRun> prRes = mock(Resource.class);

    when(v1Api.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("test-ns")).thenReturn(prNN);

    PipelineRun prInput = new PipelineRun();
    ObjectMeta md = new ObjectMeta();
    md.setName("my-pipe");
    md.setNamespace("test-ns");
    prInput.setMetadata(md);

    PipelineRun actual = new PipelineRun();
    actual.setMetadata(md);

    PipelineRunStatus st = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition c =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    c.setReason("Succeeded");
    st.setConditions(List.of(c));
    actual.setStatus(st);

    when(prNN.withName("my-pipe")).thenReturn(prRes);
    when(prRes.get()).thenReturn(actual);

    MixedOperation<Pod, PodList, PodResource<Pod>> podOps = mock(MixedOperation.class);
    NonNamespaceOperation<Pod, PodList, PodResource<Pod>> podNN = mock(NonNamespaceOperation.class);
    PodResource<Pod> podRes = mock(PodResource.class);

    when(k8sClient.pods()).thenReturn(podOps);
    when(podOps.inNamespace("test-ns")).thenReturn(podNN);

    Pod pod = new Pod();
    ObjectMeta podMd = new ObjectMeta();
    podMd.setName("pod-111");
    pod.setMetadata(podMd);

    PodList podList = new PodList();
    podList.setItems(List.of(pod));

    when(podNN.withLabel("tekton.dev/pipelineRun", "my-pipe")).thenReturn(podNN);
    when(podNN.list()).thenReturn(podList);
    when(podNN.withName("pod-111")).thenReturn(podRes);

    when(podRes.getLog()).thenReturn("some logs\nDownload report: https://example.com/report.pdf");

    // ---------- WHEN ----------
    TektonClientHelper help = new TektonClientHelper();
    String link = help.extractReportDownloadLinkFromLogs(k8sClient, prInput);

    // ---------- THEN ----------
    assertEquals("https://example.com/report.pdf", link);
  }

  @Test
  void testExtractReportDownloadLinkFromLogs_success_secondPart() {

    KubernetesClient k8s = mock(KubernetesClient.class);
    when(k8s.getNamespace()).thenReturn("test-ns");

    // --- Tekton chain for first await() call ---
    TektonClient tekCl = mock(TektonClient.class);
    when(k8s.adapt(TektonClient.class)).thenReturn(tekCl);

    V1beta1APIGroupDSL v1Api = mock(V1beta1APIGroupDSL.class);
    when(tekCl.v1beta1()).thenReturn(v1Api);

    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> op =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> nn =
        mock(NonNamespaceOperation.class);
    Resource<PipelineRun> res = mock(Resource.class);

    when(v1Api.pipelineRuns()).thenReturn(op);
    when(op.inNamespace("test-ns")).thenReturn(nn);

    // pipelineRun passed by user
    PipelineRun input = new PipelineRun();
    ObjectMeta md = new ObjectMeta();
    md.setName("my-run");
    md.setNamespace("test-ns");
    input.setMetadata(md);

    // returned by NN.withName().get()
    PipelineRun completed = new PipelineRun();
    completed.setMetadata(md);

    PipelineRunStatus st = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition c =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    c.setReason("Succeeded");
    st.setConditions(List.of(c));
    completed.setStatus(st);

    when(nn.withName("my-run")).thenReturn(res);
    when(res.get()).thenReturn(completed);

    // -------- POD LOG PART -----------

    MixedOperation<Pod, PodList, PodResource<Pod>> podOps = mock(MixedOperation.class);
    NonNamespaceOperation<Pod, PodList, PodResource<Pod>> podNN = mock(NonNamespaceOperation.class);
    PodResource<Pod> podRes = mock(PodResource.class);

    when(k8s.pods()).thenReturn(podOps);
    when(podOps.inNamespace("test-ns")).thenReturn(podNN);
    when(podNN.withLabel("tekton.dev/pipelineRun", "my-run")).thenReturn(podNN);

    Pod pod = new Pod();
    ObjectMeta podMd = new ObjectMeta();
    podMd.setName("pod-1");
    pod.setMetadata(podMd);

    PodList podList = new PodList();
    podList.setItems(List.of(pod));
    when(podNN.list()).thenReturn(podList);

    when(podNN.withName("pod-1")).thenReturn(podRes);

    when(podRes.getLog())
        .thenReturn(
            "some logs\nstuff\nDownload report: https://files.example.com/report123.pdf\nend");

    TektonClientHelper help = new TektonClientHelper();
    String link = help.extractReportDownloadLinkFromLogs(k8s, input);

    assertEquals("https://files.example.com/report123.pdf", link);
  }

  @Test
  void testExtractReportDownloadLinkFromLogs_noLink_fail() {
    KubernetesClient k8s = mock(KubernetesClient.class);
    when(k8s.getNamespace()).thenReturn("test-ns");

    TektonClient tekCl = mock(TektonClient.class);
    when(k8s.adapt(TektonClient.class)).thenReturn(tekCl);

    V1beta1APIGroupDSL v1Api = mock(V1beta1APIGroupDSL.class);
    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> op =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> nn =
        mock(NonNamespaceOperation.class);
    Resource<PipelineRun> res = mock(Resource.class);

    when(tekCl.v1beta1()).thenReturn(v1Api);
    when(v1Api.pipelineRuns()).thenReturn(op);
    when(op.inNamespace("test-ns")).thenReturn(nn);

    PipelineRun pr = new PipelineRun();
    ObjectMeta md = new ObjectMeta();
    md.setName("my-run");
    md.setNamespace("test-ns");
    pr.setMetadata(md);

    PipelineRun completed = new PipelineRun();
    completed.setMetadata(md);

    PipelineRunStatus st = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition c =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    c.setReason("Completed");
    st.setConditions(List.of(c));
    completed.setStatus(st);

    when(nn.withName("my-run")).thenReturn(res);
    when(res.get()).thenReturn(completed);

    MixedOperation<Pod, PodList, PodResource<Pod>> podOps = mock(MixedOperation.class);
    NonNamespaceOperation<Pod, PodList, PodResource<Pod>> podNN = mock(NonNamespaceOperation.class);
    PodResource<Pod> podRes = mock(PodResource.class);

    when(k8s.pods()).thenReturn(podOps);
    when(podOps.inNamespace("test-ns")).thenReturn(podNN);
    when(podNN.withLabel("tekton.dev/pipelineRun", "my-run")).thenReturn(podNN);

    Pod pod = new Pod();
    ObjectMeta podMd = new ObjectMeta();
    podMd.setName("pod-only");
    pod.setMetadata(podMd);

    PodList pl = new PodList();
    pl.setItems(List.of(pod));
    when(podNN.list()).thenReturn(pl);

    when(podNN.withName("pod-only")).thenReturn(podRes);

    when(podRes.getLog()).thenReturn("random logs\nno link here\n");

    TektonClientHelper help = new TektonClientHelper();

    assertThrows(AssertionError.class, () -> help.extractReportDownloadLinkFromLogs(k8s, pr));
  }

  @Test
  void testRunHistoryExcerptorPipeline_openshift_callsCreateAndReturnsPipelineRun() {
    TektonClientHelper spyHelper = spy(new TektonClientHelper());

    doNothing()
        .when(spyHelper)
        .waitForTektonPipelineToBeCompleted(any(TektonClient.class), any(PipelineRun.class));

    OpenShiftClient osClientMock = mock(OpenShiftClient.class);
    when(osClientMock.getNamespace()).thenReturn("test-ns");

    TektonClient tektonMock = mock(TektonClient.class);
    when(osClientMock.adapt(TektonClient.class)).thenReturn(tektonMock);

    V1beta1APIGroupDSL v1Mock = mock(V1beta1APIGroupDSL.class);
    when(tektonMock.v1beta1()).thenReturn(v1Mock);

    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);

    when(v1Mock.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("test-ns")).thenReturn(prNN);

    PipelineRun created = new PipelineRun();
    ObjectMeta createdMd = new ObjectMeta();
    createdMd.setName("history-excerptor-run-5555");
    createdMd.setNamespace("test-ns");
    created.setMetadata(createdMd);

    when(prNN.create(ArgumentMatchers.<PipelineRun>any())).thenReturn(created);

    // ---- WHEN ----
    String uuid = "abc-123";
    String table = "my_table";

    PipelineRun result =
        spyHelper.runHistoryExcerptorPipeline(osClientMock, tektonMock, uuid, table);

    // ---- THEN ----

    verify(prNN, times(1)).create(ArgumentMatchers.<PipelineRun>any());

    verify(spyHelper, times(1))
        .waitForTektonPipelineToBeCompleted(eq(tektonMock), any(PipelineRun.class));

    assertEquals("history-excerptor-run-5555", result.getMetadata().getName());
    assertEquals("test-ns", result.getMetadata().getNamespace());

    ArgumentCaptor<PipelineRun> captor = ArgumentCaptor.forClass(PipelineRun.class);
    verify(prNN).create(captor.capture());

    PipelineRun sent = captor.getValue();
    PipelineRunSpec sentSpec = sent.getSpec();

    assertNotNull(sentSpec);
    assertNotNull(sentSpec.getParams());
    assertEquals(2, sentSpec.getParams().size());

    // uuid param
    assertEquals("uuid", sentSpec.getParams().get(0).getName());
    assertEquals(uuid, sentSpec.getParams().get(0).getValue().getStringVal());

    // table_name param
    assertEquals("table_name", sentSpec.getParams().get(1).getName());
    assertEquals(table, sentSpec.getParams().get(1).getValue().getStringVal());

    assertNotNull(sentSpec.getWorkspaces());
    assertEquals(1, sentSpec.getWorkspaces().size());
    assertEquals("source", sentSpec.getWorkspaces().get(0).getName());

    assertTrue(
        sent.getMetadata().getName().startsWith("history-excerptor-run-"),
        "Имя должно начинаться с history-excerptor-run-");
  }

  @Test
  void testRunDataModelBuildPipeline_openshift_callsCreateAndWait() {
    TektonClientHelper spyHelper = spy(new TektonClientHelper());

    doNothing()
        .when(spyHelper)
        .waitForTektonPipelineToBeCompleted(any(TektonClient.class), any(PipelineRun.class));

    OpenShiftClient osClientMock = mock(OpenShiftClient.class);
    when(osClientMock.getNamespace()).thenReturn("test-ns");

    TektonClient tektonMock = mock(TektonClient.class);
    when(osClientMock.adapt(TektonClient.class)).thenReturn(tektonMock);

    V1beta1APIGroupDSL v1Mock = mock(V1beta1APIGroupDSL.class);
    when(tektonMock.v1beta1()).thenReturn(v1Mock);

    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);

    when(v1Mock.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("test-ns")).thenReturn(prNN);

    PipelineRun created = new PipelineRun();
    ObjectMeta createdMd = new ObjectMeta();
    createdMd.setName("registry-regulations-data-model-build-run-999");
    createdMd.setNamespace("test-ns");
    created.setMetadata(createdMd);

    when(prNN.create(ArgumentMatchers.<PipelineRun>any())).thenReturn(created);

    // ---- WHEN ----
    spyHelper.runDataModelBuildPipeline(osClientMock, tektonMock);

    // ---- THEN ----

    verify(prNN, times(1)).create(ArgumentMatchers.<PipelineRun>any());

    verify(spyHelper, times(1))
        .waitForTektonPipelineToBeCompleted(eq(tektonMock), any(PipelineRun.class));

    ArgumentCaptor<PipelineRun> captor = ArgumentCaptor.forClass(PipelineRun.class);
    verify(prNN).create(captor.capture());
    PipelineRun sent = captor.getValue();

    assertTrue(
        sent.getMetadata().getName().startsWith("registry-regulations-data-model-build-run-"),
        "Имя должно начинаться с registry-regulations-data-model-build-run-");

    PipelineRunSpec spec = sent.getSpec();
    assertNotNull(spec);

    assertNotNull(spec.getParams());
    assertEquals(1, spec.getParams().size());
    assertEquals("gerrit_project", spec.getParams().get(0).getName());
    assertEquals("registry-regulations", spec.getParams().get(0).getValue().getStringVal());

    assertNotNull(spec.getWorkspaces());
    assertEquals(1, spec.getWorkspaces().size());
    assertEquals("source", spec.getWorkspaces().get(0).getName());

    assertNotNull(spec.getWorkspaces().get(0).getEmptyDir());
  }

  @Test
  void testWaitForTektonPipelineToBeCompleted_success() {
    TektonClientHelper help = spy(new TektonClientHelper());

    TektonClient tektonMock = mock(TektonClient.class);
    V1beta1APIGroupDSL v1Mock = mock(V1beta1APIGroupDSL.class);

    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);
    Resource<PipelineRun> prRes = mock(Resource.class);

    PipelineRun initial = new PipelineRun();
    ObjectMeta md = new ObjectMeta();
    md.setName("my-pipe");
    md.setNamespace("ns-1");
    initial.setMetadata(md);

    PipelineRun completed = new PipelineRun();
    completed.setMetadata(md);

    PipelineRunStatus status = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition cond =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    cond.setReason("Succeeded");
    status.setConditions(List.of(cond));
    completed.setStatus(status);

    when(tektonMock.v1beta1()).thenReturn(v1Mock);
    when(v1Mock.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("ns-1")).thenReturn(prNN);
    when(prNN.withName("my-pipe")).thenReturn(prRes);

    when(prRes.fromServer()).thenReturn(prRes);
    when(prRes.get()).thenReturn(completed);

    assertDoesNotThrow(() -> help.waitForTektonPipelineToBeCompleted(tektonMock, initial));

    verify(tektonMock, atLeastOnce()).v1beta1();
    verify(v1Mock, atLeastOnce()).pipelineRuns();
    verify(prOps, atLeastOnce()).inNamespace("ns-1");
    verify(prNN, atLeastOnce()).withName("my-pipe");
    verify(prRes, atLeastOnce()).fromServer();
    verify(prRes, atLeastOnce()).get();

    assertEquals("Succeeded", completed.getStatus().getConditions().get(0).getReason());
  }

  @Test
  void testWaitForLatestPipelineToBeCompleted_openshift_success() {

    // spy helper
    TektonClientHelper help = spy(new TektonClientHelper());

    // ---- OpenShiftClient ----
    OpenShiftClient os = mock(OpenShiftClient.class);
    when(os.getNamespace()).thenReturn("ns-1");

    // ---- Tekton mocks ----
    TektonClient tektonMock = mock(TektonClient.class);
    when(os.adapt(TektonClient.class)).thenReturn(tektonMock);

    V1beta1APIGroupDSL v1Mock = mock(V1beta1APIGroupDSL.class);
    MixedOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prOps =
        mock(MixedOperation.class);
    NonNamespaceOperation<PipelineRun, PipelineRunList, Resource<PipelineRun>> prNN =
        mock(NonNamespaceOperation.class);
    Resource<PipelineRun> prRes = mock(Resource.class);

    when(tektonMock.v1beta1()).thenReturn(v1Mock);
    when(v1Mock.pipelineRuns()).thenReturn(prOps);
    when(prOps.inNamespace("ns-1")).thenReturn(prNN);

    // ---- prepare 2 pipelineRuns ----
    PipelineRun prOld = new PipelineRun();
    ObjectMeta mdOld = new ObjectMeta();
    mdOld.setName("pipe-abc-old");
    mdOld.setCreationTimestamp("2024-01-01T10:00:00Z"); // older
    prOld.setMetadata(mdOld);

    PipelineRun prNew = new PipelineRun();
    ObjectMeta mdNew = new ObjectMeta();
    mdNew.setName("pipe-abc-new");
    mdNew.setCreationTimestamp("2024-01-01T12:00:00Z"); // latest
    prNew.setMetadata(mdNew);

    // put status = succeeded → await finishes
    PipelineRunStatus st = new PipelineRunStatus();
    io.fabric8.knative.internal.pkg.apis.Condition cond =
        new io.fabric8.knative.internal.pkg.apis.Condition();
    cond.setReason("Succeeded");
    st.setConditions(List.of(cond));
    prNew.setStatus(st);

    PipelineRunList list = new PipelineRunList();
    list.setItems(List.of(prOld, prNew));

    when(prNN.list()).thenReturn(list);

    // chain for await:
    when(prNN.withName("pipe-abc-new")).thenReturn(prRes);
    when(prRes.fromServer()).thenReturn(prRes);
    when(prRes.get()).thenReturn(prNew);

    // ---- WHEN / THEN ----
    assertDoesNotThrow(() -> help.waitForLatestPipelineToBeCompleted(os, "pipe-abc"));

    // ---- verify Tekton chain ----
    verify(tektonMock, atLeastOnce()).v1beta1();
    verify(v1Mock, atLeastOnce()).pipelineRuns();
    verify(prOps, atLeastOnce()).inNamespace("ns-1");
    verify(prNN, atLeastOnce()).withName("pipe-abc-new");
    verify(prRes, atLeastOnce()).fromServer();
    verify(prRes, atLeastOnce()).get();

    // check status used in await
    assertEquals("Succeeded", prNew.getStatus().getConditions().get(0).getReason());
  }
}
