/*
 * Copyright 2022 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package platform.qa.git;

import static platform.qa.git.Constants.CHANGE_ID;
import static platform.qa.git.Constants.COMMIT_MSG;
import static platform.qa.git.Constants.CONNECTION_TIMEOUT_MILLIS;
import static platform.qa.git.Constants.FIVE_DIEZ;
import static platform.qa.git.Constants.GROOVY;
import static platform.qa.git.Constants.PACKAGE;
import static platform.qa.git.Constants.READ_TIMEOUT_MILLIS;
import static platform.qa.git.Constants.REFS_HEADS;
import static platform.qa.git.Constants.TARGET;
import static platform.qa.git.Constants.THEME;

import com.github.javafaker.Faker;
import com.google.common.collect.Lists;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileFilter;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOCase;
import org.apache.commons.io.filefilter.FileFilterUtils;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.eclipse.jgit.transport.RefSpec;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.eclipse.jgit.util.FS;
import org.eclipse.jgit.util.StringUtils;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import platform.qa.entities.Repository;
import platform.qa.entities.Service;

/** Client to work with Git create, review, submit changes */
@Log4j2
public class JgitClient {
  private Repository gerritToUploadData;
  private Repository gerritInitialData;
  private List<String> foldersToCopy;

  @Getter private Service gerrit;

  public JgitClient(Service gerritToUploadData) {
    this.gerrit = gerritToUploadData;
    this.gerritToUploadData = new Repository(gerritToUploadData, "registry-regulations", "master");
  }

  public JgitClient(Repository gerritToUploadData) {
    this.gerritToUploadData = gerritToUploadData;
  }

  public JgitClient takeTestDataFrom(Repository gitBud, List<String> foldersToCopy) {
    this.gerritInitialData = gitBud;
    this.foldersToCopy = List.copyOf(foldersToCopy);
    return this;
  }

  @SneakyThrows
  private Git cloneGerritRepositoryWithHooks(Repository repository, String path) {
    Git repo = cloneRepoLocally(repository, TARGET);

    Path pathHooks =
        Path.of(path, repository.getRepoName(), ".git/hooks", FilenameUtils.getName(COMMIT_MSG));
    FileUtils.copyURLToFile(
        new URL(repository.getUrl() + "tools/hooks/commit-msg"),
        pathHooks.toFile(),
        CONNECTION_TIMEOUT_MILLIS,
        READ_TIMEOUT_MILLIS);

    FS.DETECTED.setExecute(pathHooks.toFile(), true);
    return Git.wrap(repo.getRepository());
  }

  public Git cloneGerritRepositoryWithHooksLocally() {
    return cloneGerritRepositoryWithHooks(gerritToUploadData, TARGET);
  }

  public Git cloneGerritRepositoryLocally() {
    return cloneRepoLocally(gerritInitialData, TARGET);
  }

  public String submitChange(Git gerritLocal, Git gerritTestDataLocal) {
    copyFilesToRepository(gerritTestDataLocal, gerritLocal);

    String changeId =
        commitAndPush(
            gerritLocal,
            gerritToUploadData,
            "Committed content: " + StringUtils.join(foldersToCopy, ","));
    gerritLocal.close();
    gerritTestDataLocal.close();

    return changeId;
  }

  public String submitChange() {
    Git gerritLocal = cloneGerritRepositoryWithHooks(gerritToUploadData, TARGET);
    Git gerritTestDataLocal = cloneRepoLocally(gerritInitialData, TARGET);
    return submitChange(gerritLocal, gerritTestDataLocal);
  }

  private void copyFilesToRepository(Git source, Git target) {
    if (foldersToCopy.isEmpty()) {
      copyAllFilesFromLocalRepository(source, target);
    } else {
      copyFolderContent(source, target, foldersToCopy);
    }
  }

  public Git cloneRepoLocally(Repository repository, String path) {
    CredentialsProvider cp =
        new UsernamePasswordCredentialsProvider(repository.getTokenName(), repository.getToken());
    try {
      Git project =
          Git.cloneRepository()
              .setCredentialsProvider(cp)
              .setURI(repository.getUrl() + repository.getRepoName())
              .setBranch(REFS_HEADS + repository.getBranch())
              .setDirectory(
                  createTmpFolder(
                      path
                          + "/"
                          + repository.getRepoName()
                          + "_"
                          + new Faker().numerify(FIVE_DIEZ)))
              .call();

      return repository.getTag() == null ? project : checkoutOnTag(project, repository.getTag());
    } catch (GitAPIException e) {
      throw new IllegalStateException("Repository was not cloned!", e);
    }
  }

  public Git cloneRepo() {
    CredentialsProvider cp =
        new UsernamePasswordCredentialsProvider(
            gerrit.getUser().getLogin(), gerrit.getUser().getPassword());

    try {
      return Git.cloneRepository()
          .setCredentialsProvider(cp)
          .setURI(gerrit.getUrl() + "/registry-regulations")
          .setBranch("refs/heads/master")
          .setDirectory(
              createTmpFolder(
                  TARGET + "/" + "registry-regulations" + "_" + new Faker().numerify(FIVE_DIEZ)))
          .call();
    } catch (GitAPIException e) {
      throw new IllegalStateException("Repository was not cloned!", e);
    }
  }

  public List<String> getRepositoryFolders() {
    Git git = cloneRepoLocally(gerritToUploadData, TARGET);
    git.close();
    return Arrays.asList(Objects.requireNonNull(git.getRepository().getWorkTree().list()));
  }

  public List getFilesFromFolder(String folder) {
    log.info("Getting list of files in the given directory and in the main 'registry-regulations' repository");
    Git git = cloneRepoLocally(gerritToUploadData, TARGET);
    git.close();
    return Arrays.stream(Objects.requireNonNull(git.getRepository().getWorkTree().listFiles()))
        .filter(a -> folder.equals(a.getName()))
        .map(a -> Arrays.asList(a.listFiles()))
        .collect(Collectors.toList());
  }

  public List getRepositoryContent() {
    log.info("Getting list of files in the specified directory");
    Git git = cloneRepoLocally(gerritToUploadData, TARGET);
    var array = git.getRepository().getWorkTree().listFiles();
    var list = Lists.newArrayList();
    for (var item : array) {
      list.add(item.getName());
    }

    return list;
  }

  public Git cloneRepositoryAndCheckout(Repository repository, String path) {
    CredentialsProvider cp =
        new UsernamePasswordCredentialsProvider(repository.getTokenName(), repository.getToken());
    try {
      Git project =
          Git.cloneRepository()
              .setCredentialsProvider(cp)
              .setURI(repository.getUrl() + repository.getRepoName())
              .setBranch(REFS_HEADS + repository.getBranch())
              .setDirectory(
                  createTmpFolder(
                      path
                          + "/"
                          + repository.getRepoName()
                          + "_"
                          + new Faker().numerify(FIVE_DIEZ)))
              .call();

      return repository.getTag() == null ? project : checkoutOnTag(project, repository.getTag());

    } catch (GitAPIException e) {
      throw new IllegalStateException("Repository was not cloned!", e);
    }
  }

  @SneakyThrows
  private String commitAndPush(Git repository, Repository gerrit, String commitMessage) {
    repository.add().addFilepattern(".").call();
    ByteArrayOutputStream out = new ByteArrayOutputStream();

    try (PrintStream printStream = new PrintStream(out, true, StandardCharsets.UTF_8)) {
      RevCommit commit =
          repository
              .commit()
              .setInsertChangeId(true)
              .setMessage(commitMessage)
              .setHookOutputStream(COMMIT_MSG, printStream)
              .call();

      String changeId = commit.getFooterLines(CHANGE_ID).get(0);
      log.info("Commit changeId: {}", changeId);

      repository
          .push()
          .setRemote("origin")
          .setCredentialsProvider(
              new UsernamePasswordCredentialsProvider(gerrit.getTokenName(), gerrit.getToken()))
          .setRefSpecs(new RefSpec("HEAD:refs/for/master"))
          .call();

      return changeId;
    }
  }

  File createTmpFolder(String pathName) {
    try {
      Path path = Path.of(pathName);
      File file = path.toFile();
      FileUtils.deleteDirectory(file);
      Files.createDirectory(path);
      return path.toFile();
    } catch (IOException e) {
      throw new UncheckedIOException("Impossible to create the folder:" + pathName, e);
    }
  }

  public Git checkoutOnTag(Git project, String tag) throws GitAPIException {
    project
        .checkout()
        .setCreateBranch(true)
        .setName(tag)
        .setStartPoint("refs/tags/".concat(tag))
        .call();

    return project;
  }

  public JgitClient replaceDataInFolder(
      Git targetGit, String folderPath, String originalText, String replacementText) {
    File[] filesDataFolder =
        Path.of(
                targetGit.getRepository().getWorkTree().getAbsolutePath(),
                FilenameUtils.getName(folderPath))
            .toFile()
            .listFiles();
    Arrays.stream(Objects.requireNonNull(filesDataFolder))
        .forEach(
            file -> {
              List<String> lines;
              try {
                if (file.isDirectory()) return;

                lines = FileUtils.readLines(file, Charset.defaultCharset());
                List<String> replaced =
                    lines.stream()
                        .map(line -> line.replace(originalText, replacementText))
                        .collect(Collectors.toList());

                FileUtils.writeLines(file, replaced);
              } catch (IOException e) {
                log.error("Impossible to read file:{}", file.getAbsolutePath(), e);
              }
            });
    return this;
  }

  public JgitClient removeFoldersFromLocalRepository(Git targetGit, List<String> folderPaths) {
    if (folderPaths != null && !folderPaths.isEmpty()) {
      folderPaths.forEach(
          path -> {
            File file =
                Path.of(targetGit.getRepository().getWorkTree().getAbsolutePath(), path).toFile();
            try {
              FileUtils.deleteDirectory(file);
            } catch (IOException e) {
              log.error("Impossible to delete folder: {}", file.getAbsolutePath(), e);
            }
          });
    }
    return this;
  }

  private void copyFolderContent(Git sourceGit, Git targetGit, List<String> foldersToCopy) {
    foldersToCopy.forEach(
        item -> {
          try {
            File sourceFilesOrFolder =
                Path.of(
                        sourceGit.getRepository().getWorkTree().getAbsolutePath(),
                        FilenameUtils.getName(item))
                    .toFile();

            if (sourceFilesOrFolder.isDirectory()) {
              FileUtils.copyDirectory(
                  sourceFilesOrFolder,
                  Path.of(
                          targetGit.getRepository().getWorkTree().getAbsolutePath(),
                          FilenameUtils.getName(item))
                      .toFile());
            } else {
              FileUtils.copyFile(
                  sourceFilesOrFolder,
                  Path.of(
                          targetGit.getRepository().getWorkTree().getAbsolutePath(),
                          FilenameUtils.getName(item))
                      .toFile());
            }

          } catch (IOException e) {
            log.error("Impossible to copy the folders etc.", e);
          }
        });
  }

  private void copyAllFilesFromLocalRepository(Git sourceGit, Git targetGit) {
    try {
      File sourceDirectory =
          Path.of(sourceGit.getRepository().getWorkTree().getAbsolutePath()).toFile();
      File targetDirectory =
          Path.of(targetGit.getRepository().getWorkTree().getAbsolutePath()).toFile();

      FileFilter filter =
          FileFilterUtils.notFileFilter(FileFilterUtils.suffixFileFilter(".git", IOCase.SYSTEM))
              .and(
                  FileFilterUtils.notFileFilter(
                      FileFilterUtils.suffixFileFilter(".md", IOCase.SYSTEM)))
              .and(
                  FileFilterUtils.notFileFilter(
                      FileFilterUtils.suffixFileFilter(GROOVY, IOCase.SYSTEM)));

      FileUtils.copyDirectory(sourceDirectory, targetDirectory, filter);
    } catch (IOException e) {
      throw new UncheckedIOException("Files wasn't copied successful!", e);
    }
  }

  @SneakyThrows
  private List<String> getWorkTreeFiles(Git source) {
    File[] files = source.getRepository().getWorkTree().listFiles();
    String prefix = source.getRepository().getDirectory().getPath().replace(".git", "");

    List<String> result = new ArrayList<>();

    for (File file : files) {
      String fileName = file.getPath().replace(prefix, "");

      if (!fileName.contains(GROOVY)) {
        result.add(fileName);
      }
    }

    return result;
  }

  public void modifyThemeProperty(File yamlFile, String newTheme) {
    modifyYamlProperty(
        yamlFile,
        data -> {
          if (data != null && data.containsKey(THEME)) {
            data.put(THEME, newTheme);
          }
        });
  }

  public void modifyPackageProperty(File yamlFile, String newPackage) {
    modifyYamlProperty(
        yamlFile,
        data -> {
          if (data != null) {
            Map<String, Object> settings = (Map<String, Object>) data.get("settings");
            if (settings != null) {
              Map<String, Object> general = (Map<String, Object>) settings.get("general");
              if (general != null && general.containsKey(PACKAGE)) {
                general.put(PACKAGE, newPackage);
              }
            }
          }
        });
  }

  private void modifyYamlProperty(File yamlFile, Consumer<Map<String, Object>> modifier) {
    try (FileInputStream inputStream = new FileInputStream(yamlFile)) {
      Yaml yaml = new Yaml();
      Map<String, Object> data = yaml.load(inputStream);

      modifier.accept(data);

      DumperOptions options = new DumperOptions();
      options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
      Yaml yamlWriter = new Yaml(options);

      try (FileWriter writer = new FileWriter(yamlFile, StandardCharsets.UTF_8)) {
        yamlWriter.dump(data, writer);
      }

    } catch (IOException e) {
      throw new UncheckedIOException(
          "Error modifying the YAML file at " + yamlFile.getAbsolutePath(), e);
    }
  }
}
