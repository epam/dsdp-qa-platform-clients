package platform.qa.orchestrator;

import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.Secret;
import lombok.SneakyThrows;
import lombok.extern.log4j.Log4j2;
import platform.qa.entities.User;
import platform.qa.extension.SocketAnalyzer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.awaitility.Awaitility;

/**
 * Base class for Orchestrator clients (OpenShift, Kubernetes)
 * Contains shared logic, port-forwarding helpers, and common utilities
 */
@Log4j2
public abstract class AbstractOrchestratorClient implements OrchestratorClient {

     /* ==========================================================
        Shared Base64 + Secret decoding utilities
       ========================================================== */

    protected String decodeBase64(String value) {
        if (value == null) return null;
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    /**
     * Common method for decoding a secret that contains username/password.
     */
    protected User decodeUserCredentials(Secret secret, boolean includeLogin) {
        if (secret == null || secret.getData() == null) {
            throw new IllegalStateException("Secret is null or has no data");
        }

        Map<String, String> data = secret.getData();
        String password = decodeBase64(data.get("password"));
        String username = null;

        if (includeLogin) {
            String userKey = data.keySet().stream()
                    .filter(key -> key.toLowerCase().contains("user"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No user field found in secret"));
            username = decodeBase64(data.get(userKey));
        }

        return new User(username, password);
    }

    /**
     * Common method for fetching and decoding token from secret.
     */
    protected String getTokenVaultCommon(Function<String, Secret> secretFetcher, String secretName) {
        Secret secret = secretFetcher.apply(secretName);
        String errorMessage = "token not found for secret " + secretName;

        if (secret == null) {
            log.error("Secret '{}' not found", secretName);
            throw new IllegalStateException(errorMessage);
        }

        Map<String, String> data = secret.getData();
        if (data == null || data.isEmpty()) {
            log.error("Secret '{}' has no data", secretName);
            throw new IllegalStateException(errorMessage);
        }

        return data.entrySet().stream()
                .filter(entry -> entry.getKey().toUpperCase().contains("TOKEN") && entry.getValue() != null)
                .findFirst()
                .map(entry -> decodeBase64(entry.getValue()))
                .orElseThrow(() -> new IllegalStateException(errorMessage));
    }

    /**
     * Shared helper for performing port forwarding logic.
     * Abstracts away the duplicate pod filtering / readiness / forwarding steps.
     *
     * @param namespace           target namespace (for logging)
     * @param podLabel            label to find the pod
     * @param route               part of pod name to match
     * @param defaultPort         port to forward from
     * @param listPodsFunction    supplier that lists pods by label
     * @param portForwardFunction function to actually perform port forwarding
     * @return local forwarded port
     */
    @SneakyThrows
    protected int performPortForwardingCommon(
            String namespace,
            String podLabel,
            String route,
            int defaultPort,
            Function<String, List<Pod>> listPodsFunction,
            PortForwarder portForwardFunction
    ) {
        List<String> labels = Arrays.stream(podLabel.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        List<Pod> podsWithLabel = new ArrayList<>();
        String usedLabel = null;

        for (String label : labels) {
            podsWithLabel = listPodsFunction.apply(label);
            if (!podsWithLabel.isEmpty()) {
                usedLabel = label;
                log.info("Found {} pod(s) with label '{}' in namespace {}", podsWithLabel.size(), label, namespace);
                break;
            } else {
                log.debug("No pods found with label '{}' in namespace {}", label, namespace);
            }
        }

        if (podsWithLabel.isEmpty()) {
            String msg = String.format("No pods found for any of labels: %s", String.join(", ", labels));
            log.error(msg);
            throw new RuntimeException(msg);
        }

        podsWithLabel.forEach(pod ->
                log.debug("Available pod: {}", pod.getMetadata().getName()));

        var filteredPods = podsWithLabel.stream()
                .filter(x -> x.getMetadata().getName().contains(route))
                .toList();

        if (filteredPods.isEmpty()) {
            String available = podsWithLabel.stream()
                    .map(p -> p.getMetadata().getName())
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("none");
            String msg = String.format(
                    "No pods found with label(s) '%s' and name containing '%s'. Available: %s",
                    String.join(", ", labels), route, available);
            log.error(msg);
            throw new RuntimeException(msg);
        }

        String podName = filteredPods.get(0).getMetadata().getName();
        log.info("Using pod '{}' (matched label '{}') for port forwarding", podName, usedLabel);

        // --- Wait for pod readiness ---
        Awaitility.await("Wait for pod to be ready: " + podName)
                .atMost(1, TimeUnit.MINUTES)
                .pollInterval(5, TimeUnit.SECONDS)
                .ignoreExceptions()
                .until(() -> {
                    var pod = filteredPods.get(0);
                    if (pod == null || pod.getStatus() == null) return false;
                    var statuses = pod.getStatus().getContainerStatuses();
                    if (statuses == null || statuses.isEmpty()) return false;
                    boolean allReady = statuses.stream().allMatch(ContainerStatus::getReady);
                    log.debug("Pod '{}' readiness: {}", podName, allReady);
                    return allReady;
                });

        int localPort = new SocketAnalyzer().getAvailablePort();

        try {
            portForwardFunction.forward(podName, defaultPort, localPort);
            log.info("Port forwarding established: localhost:{} → pod '{}' ({}:{})",
                    localPort, podName, usedLabel, defaultPort);
        } catch (Exception e) {
            log.error("Failed to establish port forwarding for pod '{}': {}", podName, e.getMessage(), e);
            throw new RuntimeException("Port forwarding failed for pod " + podName, e);
        }

        return localPort;
    }


    /**
     * Functional interface to abstract port forwarding call for K8s/OpenShift.
     */
    @FunctionalInterface
    protected interface PortForwarder {
        void forward(String podName, int defaultPort, int localPort) throws Exception;
    }
}
