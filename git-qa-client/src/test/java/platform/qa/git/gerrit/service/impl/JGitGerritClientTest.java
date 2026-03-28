package platform.qa.git.gerrit.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import org.apache.commons.io.FileUtils;
import org.eclipse.jgit.api.CheckoutCommand;
import org.eclipse.jgit.api.CloneCommand;
import org.eclipse.jgit.api.FetchCommand;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.LogCommand;
import org.eclipse.jgit.api.PullCommand;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import platform.qa.entities.Repository;
import platform.qa.entities.Service;
import platform.qa.git.gerrit.dto.FileDateDto;

public class JGitGerritClientTest {

  private JGitGerritClient client;
  private CredentialsProvider creds;

  @SuppressWarnings("unchecked")
  private static <T> T invoke(Object target, String method, Object... args) {
    try {
      Class<?>[] types = Arrays.stream(args).map(Object::getClass).toArray(Class<?>[]::new);
      Method m = target.getClass().getDeclaredMethod(method, types);
      m.setAccessible(true);
      return (T) m.invoke(target, args);
    } catch (InvocationTargetException e) {
      Throwable cause = e.getCause();
      if (cause instanceof RuntimeException re) throw re;
      throw new RuntimeException(cause);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  @BeforeEach
  void setup() {
    creds = mock(CredentialsProvider.class);
    client = new JGitGerritClient(creds);
  }

  // ----------------------------------------------------------
  // cloneRepository()
  // ----------------------------------------------------------
  @Test
  void testCloneRepository_success() throws Exception {
    Repository repo = mock(Repository.class);
    when(repo.getRepoName()).thenReturn("my-repo");
    when(repo.getUrl()).thenReturn("http://git/");
    when(repo.getBranch()).thenReturn("main");

    Service serviceMock = mock(Service.class);
    when(serviceMock.getLogin()).thenReturn("u");
    when(serviceMock.getPassword()).thenReturn("p");

    JGitGerritClient spyClient = spy(new JGitGerritClient(serviceMock));

    File fakeDir = new File("/tmp/fake");
    doReturn(fakeDir).when(spyClient).testCreateTemporaryFolder(anyString());

    Git fakeGit = mock(Git.class);

    try (MockedStatic<Git> gitStatic = mockStatic(Git.class)) {

      gitStatic
          .when(Git::cloneRepository)
          .thenAnswer(
              inv -> {
                CloneCommand cmd = mock(CloneCommand.class);

                when(cmd.setCredentialsProvider(any())).thenReturn(cmd);
                when(cmd.setURI(anyString())).thenReturn(cmd);
                when(cmd.setBranch(anyString())).thenReturn(cmd);
                when(cmd.setDirectory(any())).thenReturn(cmd);

                when(cmd.call()).thenReturn(fakeGit);

                return cmd;
              });

      Git result = spyClient.cloneRepository(repo, "/tmp");

      assertSame(fakeGit, result);
    }
  }

  // ----------------------------------------------------------
  // fetchRepository()
  // ----------------------------------------------------------
  @Test
  void testFetchRepository() throws Exception {
    Git git = mock(Git.class);

    FetchCommand fetch = mock(FetchCommand.class);
    CheckoutCommand checkout = mock(CheckoutCommand.class);

    when(git.fetch()).thenReturn(fetch);
    when(fetch.setCredentialsProvider(creds)).thenReturn(fetch);
    when(fetch.setRefSpecs("refs")).thenReturn(fetch);
    when(fetch.call()).thenReturn(null);

    when(git.checkout()).thenReturn(checkout);
    when(checkout.setName("FETCH_HEAD")).thenReturn(checkout);
    when(checkout.call()).thenReturn(null);

    Git result = client.fetchRepository(git, "refs");

    assertEquals(git, result);
  }

  // ----------------------------------------------------------
  // pullRepository()
  // ----------------------------------------------------------
  @Test
  void testPullRepository() throws Exception {
    Git git = mock(Git.class);

    CheckoutCommand checkout = mock(CheckoutCommand.class);
    PullCommand pull = mock(PullCommand.class);

    when(git.checkout()).thenReturn(checkout);
    when(checkout.setName("refs/heads/dev")).thenReturn(checkout);
    when(checkout.call()).thenReturn(null);

    when(git.pull()).thenReturn(pull);
    when(pull.setCredentialsProvider(creds)).thenReturn(pull);
    when(pull.setRebase(true)).thenReturn(pull);
    when(pull.call()).thenReturn(null);

    Git result = client.pullRepository(git, "dev");

    assertEquals(git, result);
  }

  // ----------------------------------------------------------
  // log()
  // ----------------------------------------------------------
  @Test
  void testLog_parsesCommitsCorrectly() throws Exception {
    Git git = mock(Git.class);
    LogCommand log = mock(LogCommand.class);

    when(git.log()).thenReturn(log);
    when(log.addPath("file.txt")).thenReturn(log);

    RevCommit c1 = mock(RevCommit.class);
    RevCommit c2 = mock(RevCommit.class);
    RevCommit c3 = mock(RevCommit.class);

    when(c1.getCommitTime()).thenReturn(1); // 1 sec
    when(c2.getCommitTime()).thenReturn(2); // 2 sec
    when(c3.getCommitTime()).thenReturn(3); // 3 sec

    List<RevCommit> list = List.of(c1, c2, c3);
    when(log.call()).thenReturn(list);

    FileDateDto dto = client.log(git, "file.txt");

    assertNotNull(dto);
    assertEquals("1970-01-01T00:00:03.000Z", dto.getCreated()); // firstCommit = last in iteration
    assertEquals("1970-01-01T00:00:02.000Z", dto.getUpdated()); // lastCommit = second commit
  }

  // ----------------------------------------------------------
  // log(): iterator too short (empty fallback)
  // ----------------------------------------------------------
  @Test
  void testLog_handlesShortIterator() throws Exception {
    Git git = mock(Git.class);
    LogCommand log = mock(LogCommand.class);

    when(git.log()).thenReturn(log);
    when(log.addPath("f")).thenReturn(log);

    List<RevCommit> list = List.of();

    when(log.call()).thenReturn(list);

    assertThrows(NoSuchElementException.class, () -> client.log(git, "f"));
  }

  // ----------------------------------------------------------
  // log(): covers firstCommit == null branch
  // ----------------------------------------------------------
  @Test
  void testLog_whenFirstCommitIsNull() throws Exception {
    Git git = mock(Git.class);
    LogCommand log = mock(LogCommand.class);

    when(git.log()).thenReturn(log);
    when(log.addPath("file.txt")).thenReturn(log);

    RevCommit c2 = mock(RevCommit.class);
    when(c2.getCommitTime()).thenReturn(2);

    // firstCommit will be null, lastCommit will be c2
    List<RevCommit> list = Arrays.asList(null, c2);
    when(log.call()).thenReturn(list);

    FileDateDto dto = client.log(git, "file.txt");

    assertNotNull(dto);
    // When firstCommit is null, created should use System.currentTimeMillis()
    assertNotNull(dto.getCreated());
    assertEquals("1970-01-01T00:00:02.000Z", dto.getUpdated());
  }

  // ----------------------------------------------------------
  // log(): covers lastCommit == null branch
  // ----------------------------------------------------------
  @Test
  void testLog_whenLastCommitIsNull() throws Exception {
    Git git = mock(Git.class);
    LogCommand log = mock(LogCommand.class);

    when(git.log()).thenReturn(log);
    when(log.addPath("file.txt")).thenReturn(log);

    RevCommit c1 = mock(RevCommit.class);
    when(c1.getCommitTime()).thenReturn(1);

    // firstCommit will be c1, lastCommit will be null
    List<RevCommit> list = Arrays.asList(c1, null);
    when(log.call()).thenReturn(list);

    FileDateDto dto = client.log(git, "file.txt");

    assertNotNull(dto);
    assertEquals("1970-01-01T00:00:01.000Z", dto.getCreated());
    // When lastCommit is null, updated should equal created
    assertEquals(dto.getCreated(), dto.getUpdated());
  }

  // ----------------------------------------------------------
  // createTemporaryFolder SUCCESS
  // ----------------------------------------------------------
  @Test
  void testCreateTemporaryFolder_success() {
    JGitGerritClient jGitclient = new JGitGerritClient(creds);

    String dirPath = System.getProperty("java.io.tmpdir") + "/jgit-test-" + System.nanoTime();

    File result = jGitclient.testCreateTemporaryFolder(dirPath);

    assertTrue(result.exists());
    assertTrue(result.isDirectory());

    // cleanup
    assertTrue(result.delete());
  }

  // ----------------------------------------------------------
  // createTemporaryFolder FAIL
  // ----------------------------------------------------------
  @Test
  void testCreateTemporaryFolder_fail() {
    JGitGerritClient spyClient = spy(new JGitGerritClient(creds));

    try (MockedStatic<FileUtils> fileUtils = mockStatic(FileUtils.class);
        MockedStatic<Files> files = mockStatic(Files.class)) {

      fileUtils.when(() -> FileUtils.deleteDirectory(any(File.class))).thenAnswer(inv -> null);

      files.when(() -> Files.createDirectory(any(Path.class))).thenThrow(new IOException("boom"));

      RuntimeException ex =
          assertThrows(
              RuntimeException.class,
              () -> invoke(spyClient, "createTemporaryFolder", "/tmp/oops"));

      assertTrue(
          ex.getMessage().contains("Impossible to create the folder:/tmp/oops"),
          "Wrong error message: " + ex.getMessage());

      assertNotNull(ex.getCause());
      assertEquals(IOException.class, ex.getCause().getClass());
      assertEquals("boom", ex.getCause().getMessage());
    }
  }

  // ----------------------------------------------------------
  // convertDate()
  // ----------------------------------------------------------
  @Test
  void testConvertDate() throws Exception {
    JGitGerritClient jGitGerritClient = new JGitGerritClient(creds);

    Method m = JGitGerritClient.class.getDeclaredMethod("convertDate", long.class);
    m.setAccessible(true);

    String date = (String) m.invoke(jGitGerritClient, 0L);

    assertEquals("1970-01-01T00:00:00.000Z", date);
  }
}
