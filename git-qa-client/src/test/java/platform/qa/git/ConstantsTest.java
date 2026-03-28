package platform.qa.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;

public class ConstantsTest {
  @Test
  void testPrivateConstructor_throwsException() throws Exception {
    Constructor<Constants> constructor = Constants.class.getDeclaredConstructor();
    constructor.setAccessible(true);

    InvocationTargetException ex =
        assertThrows(InvocationTargetException.class, constructor::newInstance);

    assertEquals("This is utility class!", ex.getCause().getMessage());
  }
}
