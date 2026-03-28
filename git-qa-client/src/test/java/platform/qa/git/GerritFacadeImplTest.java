package platform.qa.git;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.google.gerrit.extensions.common.ChangeInfo;
import com.google.gerrit.extensions.common.ChangeInput;
import com.google.gerrit.extensions.common.FileInfo;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Repository;
import platform.qa.entities.Service;
import platform.qa.git.gerrit.dto.FileDateDto;
import platform.qa.git.gerrit.service.impl.GerritFacadeImpl;
import platform.qa.git.gerrit.service.impl.JGitGerritClient;
import platform.qa.git.gerrit.service.impl.RestGerritClient;

public class GerritFacadeImplTest {
  private GerritFacadeImpl facade;

  private JGitGerritClient jgitMock;
  private RestGerritClient restMock;

  @BeforeEach
  void setUp() {
    jgitMock = mock(JGitGerritClient.class);
    restMock = mock(RestGerritClient.class);

    facade = new GerritFacadeImpl(jgitMock, restMock);
  }

  // ----------------------------------------------------------
  // cloneRepository
  // ----------------------------------------------------------
  @Test
  void testCloneRepository() throws Exception {
    Git git = mock(Git.class);
    Repository repo = mock(Repository.class);

    when(jgitMock.cloneRepository(repo, "/path")).thenReturn(git);

    Git result = facade.cloneRepository(repo, "/path");

    assertEquals(git, result);
    verify(jgitMock).cloneRepository(repo, "/path");
  }

  // ----------------------------------------------------------
  // fetchRepository
  // ----------------------------------------------------------
  @Test
  void testFetchRepository() throws Exception {
    Git git = mock(Git.class);

    when(jgitMock.fetchRepository(git, "refs")).thenReturn(git);

    Git result = facade.fetchRepository(git, "refs");

    assertEquals(git, result);
    verify(jgitMock).fetchRepository(git, "refs");
  }

  // ----------------------------------------------------------
  // pullRepository
  // ----------------------------------------------------------
  @Test
  void testPullRepository() throws Exception {
    Git git = mock(Git.class);

    when(jgitMock.pullRepository(git, "main")).thenReturn(git);

    Git result = facade.pullRepository(git, "main");

    assertEquals(git, result);
    verify(jgitMock).pullRepository(git, "main");
  }

  // ----------------------------------------------------------
  // getFirstAndLastCommit
  // ----------------------------------------------------------
  @Test
  void testGetFirstAndLastCommit() throws Exception {
    Git git = mock(Git.class);

    FileDateDto dto = new FileDateDto();

    when(jgitMock.log(git, "src")).thenReturn(dto);

    FileDateDto result = facade.getFirstAndLastCommit(git, "src");

    assertEquals(dto, result);
    verify(jgitMock).log(git, "src");
  }

  // ----------------------------------------------------------
  // getChanges
  // ----------------------------------------------------------
  @Test
  void testGetChanges() throws Exception {
    FileInfo fileInfo = new FileInfo();
    Map<String, FileInfo> map = Map.of("test", fileInfo);

    when(restMock.getFileChangesFromChange("123")).thenReturn(map);

    Map<String, FileInfo> result = facade.getChanges("123");

    assertEquals(map, result);
    verify(restMock).getFileChangesFromChange("123");
  }

  // ----------------------------------------------------------
  // getChangesByQuery
  // ----------------------------------------------------------
  @Test
  void testGetChangesByQuery() throws Exception {
    ChangeInfo ci = new ChangeInfo();
    List<ChangeInfo> list = List.of(ci);

    when(restMock.getChangesByQuery("label:foo")).thenReturn(list);

    List<ChangeInfo> result = facade.getChangesByQuery("label:foo");

    assertEquals(list, result);
    verify(restMock).getChangesByQuery("label:foo");
  }

  // ----------------------------------------------------------
  // createChange
  // ----------------------------------------------------------
  @Test
  void testCreateChange() throws Exception {
    ChangeInput input = new ChangeInput();

    facade.createChange(input);

    verify(restMock).createChange(input);
  }

  // ----------------------------------------------------------
  // getChangeInfo
  // ----------------------------------------------------------
  @Test
  void testGetChangeInfo() throws Exception {
    ChangeInfo info = new ChangeInfo();
    when(restMock.getChangeInfo("X")).thenReturn(info);

    ChangeInfo result = facade.getChangeInfo("X");

    assertEquals(info, result);
    verify(restMock).getChangeInfo("X");
  }

  // ----------------------------------------------------------
  // deleteChange
  // ----------------------------------------------------------
  @Test
  void testDeleteChange() throws Exception {
    facade.deleteChange("DEL-1");

    verify(restMock).deleteChange("DEL-1");
  }
}
