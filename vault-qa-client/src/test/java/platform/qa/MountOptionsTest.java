package platform.qa;

import static org.junit.jupiter.api.Assertions.*;

import com.bettercloud.vault.api.mounts.MountPayload;
import com.bettercloud.vault.api.mounts.MountType;
import org.junit.jupiter.api.Test;

class MountOptionsTest {

  @Test
  void testMountOptionsCreation() {
    MountOptions mountOptions = new MountOptions();
    assertNotNull(mountOptions);
  }

  @Test
  void testBuilderPattern() {
    MountOptions mountOptions =
        MountOptions.builder().pathSecretEngine("test-secret-engine").build();

    assertNotNull(mountOptions);
    assertEquals("test-secret-engine", mountOptions.getPathSecretEngine());
  }

  @Test
  void testBuilderWithAllFields() {
    MountPayload customPayload = new MountPayload();
    MountOptions mountOptions =
        MountOptions.builder()
            .pathSecretEngine("custom-engine")
            .description("Custom description")
            .mountType(MountType.KEY_VALUE_V2)
            .mountPayload(customPayload)
            .build();

    assertEquals("custom-engine", mountOptions.getPathSecretEngine());
    assertEquals("Custom description", mountOptions.getDescription());
    assertEquals(MountType.KEY_VALUE_V2, mountOptions.getMountType());
    assertEquals(customPayload, mountOptions.getMountPayload());
  }

  @Test
  void testDefaultDescription() {
    MountOptions mountOptions = MountOptions.builder().pathSecretEngine("test").build();

    assertEquals("test not Trembita", mountOptions.getDescription());
  }

  @Test
  void testDefaultMountType() {
    MountOptions mountOptions = MountOptions.builder().pathSecretEngine("test").build();

    assertEquals(MountType.KEY_VALUE_V2, mountOptions.getMountType());
  }

  @Test
  void testDefaultMountPayload() {
    MountOptions mountOptions = MountOptions.builder().pathSecretEngine("test").build();

    assertNotNull(mountOptions.getMountPayload());
    assertTrue(mountOptions.getMountPayload() instanceof MountPayload);
  }

  @Test
  void testSettersAndGetters() {
    MountOptions mountOptions = new MountOptions();

    mountOptions.setPathSecretEngine("test-engine");
    mountOptions.setDescription("test description");
    mountOptions.setMountType(MountType.KEY_VALUE_V2);
    MountPayload payload = new MountPayload();
    mountOptions.setMountPayload(payload);

    assertEquals("test-engine", mountOptions.getPathSecretEngine());
    assertEquals("test description", mountOptions.getDescription());
    assertEquals(MountType.KEY_VALUE_V2, mountOptions.getMountType());
    assertEquals(payload, mountOptions.getMountPayload());
  }

  @Test
  void testAllArgsConstructor() {
    MountPayload payload = new MountPayload();
    MountOptions mountOptions =
        new MountOptions("engine-path", "custom desc", MountType.KEY_VALUE_V2, payload);

    assertEquals("engine-path", mountOptions.getPathSecretEngine());
    assertEquals("custom desc", mountOptions.getDescription());
    assertEquals(MountType.KEY_VALUE_V2, mountOptions.getMountType());
    assertEquals(payload, mountOptions.getMountPayload());
  }

  @Test
  void testNoArgsConstructor() {
    MountOptions mountOptions = new MountOptions();

    // Due to Lombok @Builder.Default, these fields get default values even with no-args constructor
    assertNull(mountOptions.getPathSecretEngine());
    assertNotNull(mountOptions); // Just verify the object is created
  }

  @Test
  void testBuilderWithNullPathSecretEngine() {
    MountOptions mountOptions = MountOptions.builder().pathSecretEngine(null).build();

    assertNull(mountOptions.getPathSecretEngine());
  }

  @Test
  void testBuilderWithEmptyPathSecretEngine() {
    MountOptions mountOptions = MountOptions.builder().pathSecretEngine("").build();

    assertEquals("", mountOptions.getPathSecretEngine());
  }

  @Test
  void testBuilderOverrideDefaults() {
    MountOptions mountOptions =
        MountOptions.builder().pathSecretEngine("test").description("custom description").build();

    assertEquals("custom description", mountOptions.getDescription());
    assertNotEquals("test not Trembita", mountOptions.getDescription());
  }

  @Test
  void testMountTypeV2() {
    MountOptions v2Options =
        MountOptions.builder().pathSecretEngine("v2").mountType(MountType.KEY_VALUE_V2).build();

    assertEquals(MountType.KEY_VALUE_V2, v2Options.getMountType());
  }

  @Test
  void testPathSecretEngineWithSpecialCharacters() {
    String[] specialPaths = {
      "test-engine",
      "test_engine",
      "test/engine",
      "test.engine",
      "test-engine-v2",
      "integration/test/path"
    };

    for (String path : specialPaths) {
      MountOptions mountOptions = MountOptions.builder().pathSecretEngine(path).build();
      assertEquals(path, mountOptions.getPathSecretEngine());
    }
  }

  @Test
  void testDescriptionVariations() {
    String[] descriptions = {
      "Test description", "Production secrets", "Dev environment", "Integration testing", ""
    };

    for (String desc : descriptions) {
      MountOptions mountOptions =
          MountOptions.builder().pathSecretEngine("test").description(desc).build();
      assertEquals(desc, mountOptions.getDescription());
    }
  }

  @Test
  void testToStringMethod() {
    MountOptions mountOptions =
        MountOptions.builder().pathSecretEngine("test-engine").description("test desc").build();

    String toString = mountOptions.toString();

    assertNotNull(toString);
    assertTrue(toString.contains("MountOptions"));
  }

  @Test
  void testEqualsAndHashCode() {
    MountPayload payload = new MountPayload();

    MountOptions options1 = new MountOptions("engine1", "desc1", MountType.KEY_VALUE_V2, payload);

    MountOptions options2 = new MountOptions("engine1", "desc1", MountType.KEY_VALUE_V2, payload);

    assertEquals(options1, options2);
    assertEquals(options1.hashCode(), options2.hashCode());
  }

  @Test
  void testNotEquals() {
    MountOptions options1 =
        MountOptions.builder().pathSecretEngine("engine1").description("desc1").build();

    MountOptions options2 =
        MountOptions.builder().pathSecretEngine("engine2").description("desc2").build();

    assertNotEquals(options1, options2);
  }

  @Test
  void testBuilderChaining() {
    MountOptions mountOptions =
        MountOptions.builder()
            .pathSecretEngine("chain-test")
            .description("chained")
            .mountType(MountType.KEY_VALUE_V2)
            .mountPayload(new MountPayload())
            .build();

    assertNotNull(mountOptions);
    assertEquals("chain-test", mountOptions.getPathSecretEngine());
    assertEquals("chained", mountOptions.getDescription());
  }
}
