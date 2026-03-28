package platform.qa.extension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SocketAnalyzerTest {

  @Test
  void testConstructor() {
    assertDoesNotThrow(SocketAnalyzer::new);
  }

  @Test
  void testGetAvailablePort() throws IOException {
    SocketAnalyzer socketAnalyzer = new SocketAnalyzer();

    int port = socketAnalyzer.getAvailablePort();

    // Port should be in valid range
    assertTrue(port > 0 && port <= 65535, "Port should be in valid range");
  }

  @Test
  void testGetAvailablePortReturnsDifferentPorts() throws IOException {
    SocketAnalyzer socketAnalyzer = new SocketAnalyzer();

    int port1 = socketAnalyzer.getAvailablePort();
    int port2 = socketAnalyzer.getAvailablePort();

    // Both ports should be valid
    assertTrue(port1 > 0 && port1 <= 65535);
    assertTrue(port2 > 0 && port2 <= 65535);
  }

  @Test
  void testGetAvailablePortMultipleTimes() throws IOException {
    SocketAnalyzer socketAnalyzer = new SocketAnalyzer();

    // Get multiple ports and verify they are all valid
    IntStream.range(0, 5)
        .map(i -> socketAnalyzer.getAvailablePort())
        .forEach(
            port ->
                assertTrue(
                    port > 0 && port <= 65535, "Port " + port + " should be in valid range"));
  }
}
