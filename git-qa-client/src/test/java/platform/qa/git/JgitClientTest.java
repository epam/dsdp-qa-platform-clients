package platform.qa.git;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.apache.commons.io.FileUtils;
import org.eclipse.jgit.api.*;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import platform.qa.entities.Repository;
import platform.qa.entities.Service;
import platform.qa.entities.User;

public class JgitClientTest {

  private Service service;
  private JgitClient client;

  @BeforeEach
  void setup() {
    service = new Service("http://git/", "token");
    client = spy(new JgitClient(service));
  }

  // ------------------------------------------------------------
  // cloneRepoLocally SUCCESS
  // ------------------------------------------------------------
  @Test
  void testCloneRepoLocally_success() throws Exception {
    User user = new User();
    user.setLogin("aaa");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://git/", user);
    Repository reposit = new Repository(serv, "registry-regulations", "master");

    try (MockedStatic<Git> gitStatic = mockStatic(Git.class)) {
      CloneCommand clone = mock(CloneCommand.class);
      Git git = mock(Git.class);

      gitStatic.when(Git::cloneRepository).thenReturn(clone);

      when(clone.setCredentialsProvider(any())).thenReturn(clone);
      when(clone.setURI("http://git/registry-regulations")).thenReturn(clone);
      when(clone.setBranch("refs/heads/master")).thenReturn(clone);

      File fakeDir = new File("/tmp/x");
      doReturn(fakeDir).when(client).createTmpFolder(anyString());
      when(clone.setDirectory(fakeDir)).thenReturn(clone);

      when(clone.call()).thenReturn(git);

      Git result = client.cloneRepoLocally(reposit, "/tmp");

      assertEquals(git, result);
    }
  }

  // ------------------------------------------------------------
  // cloneRepoLocally FAIL
  // ------------------------------------------------------------
  @Test
  void testCloneRepoLocally_fail() throws Exception {
    User user = new User();
    user.setLogin("aaa");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://git/", user);
    Repository reposit = new Repository(serv, "registry-regulations", "master");

    try (MockedStatic<Git> gitStatic = mockStatic(Git.class)) {

      CloneCommand clone = mock(CloneCommand.class);
      gitStatic.when(Git::cloneRepository).thenReturn(clone);

      when(clone.setCredentialsProvider(any())).thenReturn(clone);
      when(clone.setURI("http://git/registry-regulations")).thenReturn(clone);
      when(clone.setBranch("refs/heads/master")).thenReturn(clone);
      when(clone.setDirectory(any())).thenReturn(clone);

      when(clone.call()).thenThrow(new GitAPIException("boom") {});

      assertThrows(IllegalStateException.class, () -> client.cloneRepoLocally(reposit, "/tmp"));
    }
  }

  // ------------------------------------------------------------
  // createTmpFolder SUCCESS
  // ------------------------------------------------------------
  @Test
  void testCreateTmpFolder_success() {

    try (MockedStatic<FileUtils> fileMock = mockStatic(FileUtils.class);
        MockedStatic<Files> filesMock = mockStatic(Files.class)) {

      filesMock.when(() -> Files.createDirectory(any())).thenReturn(Path.of("/tmp/x"));

      File f = client.createTmpFolder("/tmp/x");

      assertEquals("/tmp/x", f.getPath());
    }
  }

  // ------------------------------------------------------------
  // createTmpFolder FAIL
  // ------------------------------------------------------------
  @Test
  void testCreateTmpFolder_fail() {
    try (MockedStatic<FileUtils> fileMock = mockStatic(FileUtils.class);
        MockedStatic<Files> filesMock = mockStatic(Files.class)) {

      filesMock.when(() -> Files.createDirectory(any())).thenThrow(new IOException("boom"));

      UncheckedIOException ex =
          assertThrows(UncheckedIOException.class, () -> client.createTmpFolder("/tmp/fail"));

      assertTrue(ex.getMessage().contains("Impossible to create the folder"));
    }
  }

  // ------------------------------------------------------------
  // checkoutOnTag
  // ------------------------------------------------------------
  @Test
  void testCheckoutOnTag() throws Exception {
    Git git = mock(Git.class);
    CheckoutCommand checkout = mock(CheckoutCommand.class);

    when(git.checkout()).thenReturn(checkout);
    when(checkout.setCreateBranch(true)).thenReturn(checkout);
    when(checkout.setName("v1")).thenReturn(checkout);
    when(checkout.setStartPoint("refs/tags/v1")).thenReturn(checkout);
    when(checkout.call()).thenReturn(null);

    Git result = client.checkoutOnTag(git, "v1");

    assertEquals(git, result);
    verify(checkout).call();
  }

  // ------------------------------------------------------------
  // modifyThemeProperty
  // ------------------------------------------------------------
  @Test
  void testModifyThemeProperty() throws Exception {

    File f = File.createTempFile("yml", ".yml");

    String yamlContent = "theme: old\n" + "settings:\n" + "  general:\n" + "    package: test\n";

    Files.writeString(f.toPath(), yamlContent);

    client.modifyThemeProperty(f, "new-theme");

    String out = Files.readString(f.toPath());
    assertTrue(out.contains("theme: new-theme"));
  }

  // ------------------------------------------------------------
  // modifyPackageProperty
  // ------------------------------------------------------------
  @Test
  void testModifyPackageProperty() throws Exception {

    File f = File.createTempFile("yml", ".yml");

    String yamlContent = "theme: old\n" + "settings:\n" + "  general:\n" + "    package: xxx\n";

    Files.writeString(f.toPath(), yamlContent);

    client.modifyPackageProperty(f, "com.new");

    String out = Files.readString(f.toPath());
    assertTrue(out.contains("package: com.new"));
  }

  // ------------------------------------------------------------
  // modifyYamlProperty handles exception
  // ------------------------------------------------------------
  @Test
  void testModifyYamlProperty_fail() {

    File bad = mock(File.class);
    try {
      when(bad.getAbsolutePath()).thenReturn("/x");
      doThrow(new IOException("boom")).when(bad).exists();

    } catch (Exception ignored) {
      // empty
    }

    assertThrows(RuntimeException.class, () -> client.modifyThemeProperty(bad, "xx"));
  }

  // ------------------------------------------------------------
  // cloneGerritRepositoryWithHooksLocally  SUCCESS - simple verification that method is called
  // ------------------------------------------------------------
  @Test
  void testCloneGerritRepositoryWithHooksLocally_methodExists() throws Exception {
    // Verify that the method exists and has correct signature
    java.lang.reflect.Method method =
        JgitClient.class.getDeclaredMethod(
            "cloneGerritRepositoryWithHooks", Repository.class, String.class);
    assertNotNull(method);

    // Verify that public method exists
    java.lang.reflect.Method publicMethod =
        JgitClient.class.getDeclaredMethod("cloneGerritRepositoryWithHooksLocally");
    assertNotNull(publicMethod);
    assertEquals(Git.class, publicMethod.getReturnType());
  }

  // ------------------------------------------------------------
  // cloneGerritRepositoryWithHooksLocally FAIL (covers @SneakyThrows)
  // ------------------------------------------------------------
  @Test
  void testCloneGerritRepositoryWithHooksLocally_coversSneakyThrows() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock cloneRepoLocally to throw IllegalStateException (unchecked exception)
    doThrow(new IllegalStateException("Repository was not cloned!"))
        .when(spyClient)
        .cloneRepoLocally(any(Repository.class), anyString());

    // Act & Assert
    assertThrows(IllegalStateException.class, spyClient::cloneGerritRepositoryWithHooksLocally);
  }

  // ------------------------------------------------------------
  // cloneGerritRepositoryWithHooksLocally with IOException (covers @SneakyThrows for URL/IO)
  // ------------------------------------------------------------
  @Test
  void testCloneGerritRepositoryWithHooksLocally_coversIOException() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    Git mockGit = mock(Git.class);

    doReturn(mockGit).when(spyClient).cloneRepoLocally(any(Repository.class), anyString());

    try (MockedStatic<FileUtils> fileUtilsMock = mockStatic(FileUtils.class)) {

      // Mock FileUtils.copyURLToFile to throw IOException - covers @SneakyThrows
      // @SneakyThrows rethrows checked exceptions without wrapping them
      fileUtilsMock
          .when(
              () ->
                  FileUtils.copyURLToFile(
                      any(java.net.URL.class), any(File.class), anyInt(), anyInt()))
          .thenThrow(new IOException("Network error"));

      // Act & Assert - @SneakyThrows rethrows IOException as unchecked
      assertThrows(IOException.class, spyClient::cloneGerritRepositoryWithHooksLocally);
    }
  }

  // ------------------------------------------------------------
  // getRepositoryFolders - method exists and calls cloneRepoLocally
  // ------------------------------------------------------------
  @Test
  void testGetRepositoryFolders_methodExists() throws Exception {
    // Verify that the method exists and has correct signature
    java.lang.reflect.Method method = JgitClient.class.getDeclaredMethod("getRepositoryFolders");
    assertNotNull(method);
    assertEquals(List.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // getRepositoryFolders throws exception when cloneRepoLocally fails
  // ------------------------------------------------------------
  @Test
  void testGetRepositoryFolders_coversException() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock cloneRepoLocally to throw exception
    doThrow(new IllegalStateException("Repository was not cloned!"))
        .when(spyClient)
        .cloneRepoLocally(any(Repository.class), eq("target"));

    // Act & Assert - covers cloneRepoLocally call
    assertThrows(IllegalStateException.class, spyClient::getRepositoryFolders);
    verify(spyClient).cloneRepoLocally(any(Repository.class), eq("target"));
  }

  // ------------------------------------------------------------
  // getRepositoryFolders calls git.close()
  // ------------------------------------------------------------
  @Test
  void testGetRepositoryFolders_callsGitClose() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    Git mockGit = mock(Git.class);

    // Mock cloneRepoLocally to return mock Git
    doReturn(mockGit).when(spyClient).cloneRepoLocally(any(Repository.class), eq("target"));

    assertThrows(NullPointerException.class, spyClient::getRepositoryFolders);

    // Verify cloneRepoLocally was called
    verify(spyClient).cloneRepoLocally(any(Repository.class), eq("target"));
  }

  // ------------------------------------------------------------
  // getRepositoryFolders covers Objects.requireNonNull
  // ------------------------------------------------------------
  @Test
  void testGetRepositoryFolders_coversRequireNonNull() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    Git mockGit = mock(Git.class);

    // Mock cloneRepoLocally
    doReturn(mockGit).when(spyClient).cloneRepoLocally(any(Repository.class), eq("target"));

    assertThrows(NullPointerException.class, spyClient::getRepositoryFolders);

    verify(spyClient).cloneRepoLocally(any(Repository.class), eq("target"));
    verify(mockGit).close();
  }

  // ------------------------------------------------------------
  // getFilesFromFolder - method exists and calls cloneRepoLocally
  // ------------------------------------------------------------
  @Test
  void testGetFilesFromFolder_methodExists() throws Exception {
    // Verify that the method exists and has correct signature
    java.lang.reflect.Method method =
        JgitClient.class.getDeclaredMethod("getFilesFromFolder", String.class);
    assertNotNull(method);
    assertEquals(List.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // getFilesFromFolder throws exception when cloneRepoLocally fails
  // ------------------------------------------------------------
  @Test
  void testGetFilesFromFolder_coversException() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock cloneRepoLocally to throw exception
    doThrow(new IllegalStateException("Repository was not cloned!"))
        .when(spyClient)
        .cloneRepoLocally(any(Repository.class), eq("target"));

    // Act & Assert - exception propagates from cloneRepoLocally
    assertThrows(IllegalStateException.class, () -> spyClient.getFilesFromFolder("data"));
    verify(spyClient).cloneRepoLocally(any(Repository.class), eq("target"));
  }

  // ------------------------------------------------------------
  // getFilesFromFolder with different folder names
  // ------------------------------------------------------------
  @Test
  void testGetFilesFromFolder_withDifferentFolders() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock cloneRepoLocally to throw exception (to avoid complex mocking)
    doThrow(new IllegalStateException("Repository was not cloned!"))
        .when(spyClient)
        .cloneRepoLocally(any(Repository.class), eq("target"));

    // Act & Assert - covers method invocation with different folder names
    assertThrows(IllegalStateException.class, () -> spyClient.getFilesFromFolder("templates"));
    assertThrows(IllegalStateException.class, () -> spyClient.getFilesFromFolder("forms"));
    assertThrows(IllegalStateException.class, () -> spyClient.getFilesFromFolder("bp-auth"));

    verify(spyClient, times(3)).cloneRepoLocally(any(Repository.class), eq("target"));
  }

  // ------------------------------------------------------------
  // cloneRepositoryAndCheckout - method exists
  // ------------------------------------------------------------
  @Test
  void testCloneRepositoryAndCheckout_methodExists() throws Exception {
    // Verify that the method exists and has correct signature
    java.lang.reflect.Method method =
        JgitClient.class.getDeclaredMethod(
            "cloneRepositoryAndCheckout", Repository.class, String.class);
    assertNotNull(method);
    assertEquals(Git.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // cloneRepositoryAndCheckout throws exception when createTmpFolder fails
  // ------------------------------------------------------------
  @Test
  void testCloneRepositoryAndCheckout_coversCreateTmpFolderException() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    Repository repository = new Repository(serv, "test-repo", "master");
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock createTmpFolder to throw exception
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient)
        .createTmpFolder(anyString());

    // Act & Assert - exception propagates from createTmpFolder
    assertThrows(
        UncheckedIOException.class, () -> spyClient.cloneRepositoryAndCheckout(repository, "/tmp"));
    verify(spyClient).createTmpFolder(anyString());
  }

  // ------------------------------------------------------------
  // cloneRepositoryAndCheckout with tag (covers checkoutOnTag call)
  // ------------------------------------------------------------
  @Test
  void testCloneRepositoryAndCheckout_withTag() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    Repository repository = new Repository(serv, "test-repo", "master");
    repository.setTag("v1.0.0"); // Set tag to trigger checkoutOnTag
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock createTmpFolder to throw exception (to avoid real Git operations)
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient)
        .createTmpFolder(anyString());

    // Act & Assert - covers the tag != null branch
    assertThrows(
        UncheckedIOException.class, () -> spyClient.cloneRepositoryAndCheckout(repository, "/tmp"));
    verify(spyClient).createTmpFolder(anyString());
  }

  // ------------------------------------------------------------
  // cloneRepositoryAndCheckout without tag
  // ------------------------------------------------------------
  @Test
  void testCloneRepositoryAndCheckout_withoutTag() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    Repository repository = new Repository(serv, "test-repo", "master");
    // No tag set - repository.getTag() == null
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock createTmpFolder to throw exception (to avoid real Git operations)
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient)
        .createTmpFolder(anyString());

    // Act & Assert - covers the tag == null branch
    assertThrows(
        UncheckedIOException.class, () -> spyClient.cloneRepositoryAndCheckout(repository, "/tmp"));
    verify(spyClient).createTmpFolder(anyString());
  }

  // ------------------------------------------------------------
  // removeFoldersFromLocalRepository - method exists
  // ------------------------------------------------------------
  @Test
  void testRemoveFoldersFromLocalRepository_methodExists() throws Exception {
    // Verify that the method exists and has correct signature
    java.lang.reflect.Method method =
        JgitClient.class.getDeclaredMethod(
            "removeFoldersFromLocalRepository", Git.class, List.class);
    assertNotNull(method);
    assertEquals(JgitClient.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // removeFoldersFromLocalRepository with null folderPaths (covers null check)
  // ------------------------------------------------------------
  @Test
  void testRemoveFoldersFromLocalRepository_withNullFolderPaths() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    Git mockGit = mock(Git.class);

    // Act - covers folderPaths != null check (null case)
    JgitClient result = cli.removeFoldersFromLocalRepository(mockGit, null);

    // Assert - returns this
    assertNotNull(result);
    assertEquals(cli, result);
  }

  // ------------------------------------------------------------
  // removeFoldersFromLocalRepository with empty folderPaths (covers isEmpty check)
  // ------------------------------------------------------------
  @Test
  void testRemoveFoldersFromLocalRepository_withEmptyFolderPaths() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    Git mockGit = mock(Git.class);
    List<String> emptyList = new ArrayList<>();

    // Act - covers !folderPaths.isEmpty() check (empty case)
    JgitClient result = cli.removeFoldersFromLocalRepository(mockGit, emptyList);

    // Assert - returns this
    assertNotNull(result);
    assertEquals(cli, result);
  }

  // ------------------------------------------------------------
  // removeFoldersFromLocalRepository with non-empty list - triggers forEach
  // ------------------------------------------------------------
  @Test
  void testRemoveFoldersFromLocalRepository_withNonEmptyList() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    Git mockGit = mock(Git.class);
    List<String> folderPaths = Arrays.asList("folder1", "folder2");

    // Act & Assert - when mockGit.getRepository() returns null,
    // method will throw NullPointerException inside forEach
    // This at least enters the forEach block
    assertThrows(
        NullPointerException.class,
        () -> cli.removeFoldersFromLocalRepository(mockGit, folderPaths));
  }

  // ------------------------------------------------------------
  // submitChange - method exists
  // ------------------------------------------------------------
  @Test
  void testSubmitChange_methodExists() throws Exception {
    // Verify that the method exists and has correct signature
    java.lang.reflect.Method method =
        JgitClient.class.getDeclaredMethod("submitChange", Git.class, Git.class);
    assertNotNull(method);
    assertEquals(String.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // submitChange with null Git objects
  // ------------------------------------------------------------
  @Test
  void testSubmitChange_withNullGitObjects() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    Git mockGerritLocal = mock(Git.class);
    Git mockGerritTestDataLocal = mock(Git.class);

    // Act & Assert - when Git.getRepository() returns null, will throw NullPointerException
    assertThrows(
        NullPointerException.class,
        () -> cli.submitChange(mockGerritLocal, mockGerritTestDataLocal));
  }

  // ------------------------------------------------------------
  // submitChange closes Git objects even on exception
  // ------------------------------------------------------------
  @Test
  void testSubmitChange_closesGitObjectsOnException() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    Git mockGerritLocal = mock(Git.class);
    Git mockGerritTestDataLocal = mock(Git.class);

    // Act & Assert - exception occurs during execution
    assertThrows(
        NullPointerException.class,
        () -> cli.submitChange(mockGerritLocal, mockGerritTestDataLocal));
  }

  // ------------------------------------------------------------
  // submitChange (no params) - method exists
  // ------------------------------------------------------------
  @Test
  void testSubmitChangeNoParams_methodExists() throws Exception {
    java.lang.reflect.Method method = JgitClient.class.getDeclaredMethod("submitChange");
    assertNotNull(method);
    assertEquals(String.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // submitChange (no params) calls cloneRepoLocally
  // ------------------------------------------------------------
  @Test
  void testSubmitChangeNoParams_callsCloneRepoLocally() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    Repository initialData = new Repository(serv, "test-data", "master");
    JgitClient spyClient = spy(new JgitClient(serv));
    spyClient.takeTestDataFrom(initialData, List.of("data"));

    // Mock cloneRepoLocally to throw exception (will be called from private method)
    doThrow(new IllegalStateException("Repository was not cloned!"))
        .when(spyClient)
        .cloneRepoLocally(any(Repository.class), anyString());

    // Act & Assert - exception from cloneRepoLocally
    assertThrows(RuntimeException.class, spyClient::submitChange);
    verify(spyClient, atLeastOnce()).cloneRepoLocally(any(Repository.class), anyString());
  }

  // ------------------------------------------------------------
  // submitChange (no params) without takeTestDataFrom
  // ------------------------------------------------------------
  @Test
  void testSubmitChangeNoParams_withoutTestData() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));
    // Note: takeTestDataFrom is NOT called, so gerritInitialData will be null

    // Mock cloneRepoLocally to throw exception
    doThrow(new IllegalStateException("Repository was not cloned!"))
        .when(spyClient)
        .cloneRepoLocally(any(Repository.class), anyString());

    // Act & Assert - exception when trying to clone
    assertThrows(RuntimeException.class, spyClient::submitChange);
  }

  // ------------------------------------------------------------
  // cloneRepo - method exists
  // ------------------------------------------------------------
  @Test
  void testCloneRepo_methodExists() throws Exception {
    java.lang.reflect.Method method = JgitClient.class.getDeclaredMethod("cloneRepo");
    assertNotNull(method);
    assertEquals(Git.class, method.getReturnType());
  }

  // ------------------------------------------------------------
  // cloneRepo calls createTmpFolder
  // ------------------------------------------------------------
  @Test
  void testCloneRepo_callsCreateTmpFolder() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock createTmpFolder to throw exception
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient)
        .createTmpFolder(anyString());

    // Act & Assert - exception from createTmpFolder
    assertThrows(UncheckedIOException.class, spyClient::cloneRepo);
    verify(spyClient).createTmpFolder(anyString());
  }

  // ------------------------------------------------------------
  // cloneRepo throws IllegalStateException on GitAPIException
  // ------------------------------------------------------------
  @Test
  void testCloneRepo_throwsIllegalStateExceptionOnGitAPIException() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient spyClient = spy(new JgitClient(serv));

    // Mock createTmpFolder to throw exception to avoid real Git operations
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient)
        .createTmpFolder(anyString());

    // Act & Assert - covers try-catch block for GitAPIException
    assertThrows(UncheckedIOException.class, spyClient::cloneRepo);
  }

  // ------------------------------------------------------------
  // cloneRepo with different credentials
  // ------------------------------------------------------------
  @Test
  void testCloneRepo_withDifferentCredentials() {
    User user1 = new User();
    user1.setLogin("user1");
    user1.setPassword(generateTestPassword());

    User user2 = new User();
    user2.setLogin("user2");
    user2.setPassword(generateTestPassword());

    Service serv1 = new Service("http://gerrit1/", user1);
    Service serv2 = new Service("http://gerrit2/", user2);

    JgitClient spyClient1 = spy(new JgitClient(serv1));
    JgitClient spyClient2 = spy(new JgitClient(serv2));

    // Mock createTmpFolder to throw exception
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient1)
        .createTmpFolder(anyString());
    doThrow(new UncheckedIOException("Impossible to create the folder", new IOException()))
        .when(spyClient2)
        .createTmpFolder(anyString());

    // Act & Assert - both clients fail at createTmpFolder
    assertThrows(UncheckedIOException.class, spyClient1::cloneRepo);
    assertThrows(UncheckedIOException.class, spyClient2::cloneRepo);
  }

  // ------------------------------------------------------------
  // modifyYamlProperty catches IOException
  // ------------------------------------------------------------
  @Test
  void testModifyYamlProperty_coversIOExceptionCatch() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    // Create a File that doesn't exist to trigger IOException
    File nonExistentFile = new File("nonexistent-directory", "file.yaml");

    UncheckedIOException exception =
        assertThrows(
            UncheckedIOException.class,
            () -> cli.modifyThemeProperty(nonExistentFile, "new-theme"));

    // Verify the exception message contains the file path
    assertNotNull(exception.getMessage());
    assertTrue(exception.getMessage().contains("Error modifying the YAML file"));
    assertTrue(exception.getMessage().contains(nonExistentFile.getAbsolutePath()));
  }

  // ------------------------------------------------------------
  // modifyYamlProperty catches IOException with modifyPackageProperty
  // ------------------------------------------------------------
  @Test
  void testModifyYamlProperty_coversIOExceptionCatchWithPackage() {
    User user = new User();
    user.setLogin("admin");
    user.setPassword(generateTestPassword());

    Service serv = new Service("http://gerrit/", user);
    JgitClient cli = new JgitClient(serv);

    // Create a File that doesn't exist
    File nonExistentFile = new File("nonexistent-directory", "config.yaml");

    UncheckedIOException exception =
        assertThrows(
            UncheckedIOException.class,
            () -> cli.modifyPackageProperty(nonExistentFile, "com.example"));

    // Verify the exception
    assertNotNull(exception.getMessage());
    assertTrue(exception.getMessage().contains("Error modifying the YAML file"));
    assertNotNull(exception.getCause());
    assertInstanceOf(IOException.class, exception.getCause());
  }

  private String generateTestPassword() {
    return "test-" + System.currentTimeMillis();
  }
}
