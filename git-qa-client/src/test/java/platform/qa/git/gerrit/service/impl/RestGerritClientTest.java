package platform.qa.git.gerrit.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.google.gerrit.extensions.api.GerritApi;
import com.google.gerrit.extensions.api.changes.*;
import com.google.gerrit.extensions.common.ChangeInfo;
import com.google.gerrit.extensions.common.ChangeInput;
import com.google.gerrit.extensions.common.FileInfo;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Service;
import platform.qa.entities.User;

public class RestGerritClientTest {

  private RestGerritClient createClientWithMock(GerritApi gerrit) {
    User user = new User("login", generateTestPassword());
    Service serv = new Service("http://gerrit/", user);

    RestGerritClient client = new RestGerritClient(serv);

    try {
      Field f = RestGerritClient.class.getDeclaredField("gerrit");
      f.setAccessible(true);
      f.set(client, gerrit);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }

    return client;
  }

  @Test
  void testGetChangesByQuery_success() throws Exception {
    GerritApi mockApi = mock(GerritApi.class);
    Changes changes = mock(Changes.class);
    Changes.QueryRequest queryRequest = mock(Changes.QueryRequest.class);

    when(mockApi.changes()).thenReturn(changes);
    when(changes.query("myQ")).thenReturn(queryRequest);

    List<ChangeInfo> expected = List.of(new ChangeInfo());
    when(queryRequest.get()).thenReturn(expected);

    RestGerritClient client = createClientWithMock(mockApi);
    List<ChangeInfo> result = client.getChangesByQuery("myQ");

    assertEquals(expected, result);
  }

  @Test
  void testCreateChange_success() throws Exception {
    GerritApi mockApi = mock(GerritApi.class);
    Changes changes = mock(Changes.class);
    ChangeInput input = new ChangeInput();
    ChangeApi changeApi = mock(ChangeApi.class);

    when(mockApi.changes()).thenReturn(changes);
    when(changes.create(input)).thenReturn(changeApi);

    RestGerritClient client = createClientWithMock(mockApi);
    ChangeApi result = client.createChange(input);

    assertEquals(changeApi, result);
  }

  @Test
  void testGetChangeInfo_success() throws Exception {
    GerritApi mockApi = mock(GerritApi.class);
    Changes changes = mock(Changes.class);
    ChangeApi changeApi = mock(ChangeApi.class);

    when(mockApi.changes()).thenReturn(changes);
    when(changes.id("77")).thenReturn(changeApi);

    ChangeInfo info = new ChangeInfo();
    when(changeApi.get()).thenReturn(info);

    RestGerritClient client = createClientWithMock(mockApi);

    assertEquals(info, client.getChangeInfo("77"));
  }

  @Test
  void testGetFileChangesFromChange_success() throws Exception {
    GerritApi mockApi = mock(GerritApi.class);
    Changes changes = mock(Changes.class);
    ChangeApi change = mock(ChangeApi.class);
    RevisionApi rev = mock(RevisionApi.class);

    Map<String, FileInfo> files = Map.of("a.txt", new FileInfo());

    when(mockApi.changes()).thenReturn(changes);
    when(changes.id("99")).thenReturn(change);
    when(change.current()).thenReturn(rev);
    when(rev.files()).thenReturn(files);

    RestGerritClient client = createClientWithMock(mockApi);

    assertEquals(files, client.getFileChangesFromChange("99"));
  }

  @Test
  void testDeleteChange_success() throws Exception {
    GerritApi mockApi = mock(GerritApi.class);
    Changes changes = mock(Changes.class);
    ChangeApi api = mock(ChangeApi.class);

    when(mockApi.changes()).thenReturn(changes);
    when(changes.id("123")).thenReturn(api);

    RestGerritClient client = createClientWithMock(mockApi);

    client.deleteChange("123");

    verify(api).delete();
  }

  private String generateTestPassword() {
    return "test-" + System.currentTimeMillis();
  }
}
