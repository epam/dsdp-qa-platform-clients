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

import static io.restassured.RestAssured.basic;
import static io.restassured.RestAssured.given;
import static io.restassured.config.ConnectionConfig.connectionConfig;
import static io.restassured.config.LogConfig.logConfig;
import static io.restassured.config.RestAssuredConfig.config;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static platform.qa.git.Constants.BRANCH;
import static platform.qa.git.Constants.LABELS;
import static platform.qa.git.Constants.MESSAGE;
import static platform.qa.git.Constants.PROJECT_NAME;
import static platform.qa.git.Constants.REVIEWERS;
import static platform.qa.git.Constants.REVISION;
import static platform.qa.git.Constants.SUBJECT_LENGTH;
import static platform.qa.git.Constants.VERIFIED;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.ConnectionConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Setter;
import lombok.SneakyThrows;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpStatus;
import platform.qa.entities.Service;
import platform.qa.entities.WaitConfiguration;
import platform.qa.git.entity.Status;
import platform.qa.git.entity.changes.ChangesDetailResponse;

/** Client to work with Gerrit create, review, submit changes */
@Log4j2
public class GerritClient {
  public static final String BUILD_SUCCESSFUL = "Build Successful";
  public static final String BUILD_FAILED = "Build Failed";
  private static final String CHANGE_ID = "changeId";
  private static final String CHANGE_ENDPOINT = "/a/changes/";
  private static final String PUBLISH_ENDPOINT = "/a/changes/{changeId}/edit:publish";
  private static final String DETAILS_ENDPOINT = "/a/changes/{changeId}/detail";
  private static final String REVIEW_ENDPOINT = "/a/changes/{changeId}/revisions/{revision}/review";
  private static final String SUBMIT_ENDPOINT = "/a/changes/{changeId}/revisions/{revision}/submit";
  private static final String PROJECT_ENDPOINT = "/a/projects/{projectName}";
  private static final String FETCH_CONTENT_FILE_ENDPOINT =
      "a/projects/{projectName}/branches/{branch}/files" + "/{filePathInProjectGerrit}/content";
  private static final String DELETE_ENDPOINT = "/a/changes/{changeId}";
  private final RequestSpecification requestSpec;
  private final ObjectMapper objectMapper = new ObjectMapper();
  @Setter private WaitConfiguration waitConfiguration;
  private String defaultRepositoryName = "registry-regulations";
  private String folder;

  public GerritClient(Service gerrit) {
    waitConfiguration = WaitConfiguration.newBuilder().build();
    RequestSpecBuilder requestSpecBuilder = new RequestSpecBuilder();
    requestSpecBuilder
        .setConfig(
            config()
                .logConfig(
                    logConfig()
                        .enableLoggingOfRequestAndResponseIfValidationFails()
                        .enablePrettyPrinting(Boolean.TRUE))
                .connectionConfig(connectionConfig().closeIdleConnectionsAfterEachResponse()))
        .setBaseUri(gerrit.getUrl())
        .setAuth(basic(gerrit.getLogin(), gerrit.getPassword()))
        .setContentType(ContentType.JSON);

    requestSpec = requestSpecBuilder.build();
  }

  public GerritClient setRepositoryName(String repositoryName) {
    defaultRepositoryName = repositoryName;
    return this;
  }

  public GerritClient setFolderName(String folder) {
    this.folder = folder;
    return this;
  }

  public String createChange() {
    log.info("Creating new change in Gerrit");
    Map<String, String> payload =
        Map.of(
            "project",
            defaultRepositoryName,
            "subject",
            RandomStringUtils.secure().nextAlphabetic(SUBJECT_LENGTH),
            BRANCH,
            "master",
            "topic",
            "test",
            "status",
            "NEW");

    String response =
        given()
            .spec(requestSpec)
            .body(payload)
            .post(CHANGE_ENDPOINT)
            .then()
            .statusCode(HttpStatus.SC_CREATED)
            .extract()
            .body()
            .asString();

    var changeId = StringUtils.substringBetween(response, "change_id\":\"", "\"");

    assertThat(changeId).withFailMessage("ChangeId is empty: " + response).isNotBlank();
    log.info("Change is created: {}", changeId);
    return changeId;
  }

  public void addFileToChange(String changeId, String fileName, String folder) {
    log.info("Adding file {} in folder {}", fileName, folder);
    String file = encodeFileToString("target", fileName);
    Map<String, String> payload = Map.of("binary_content", "data:text/plain;base64," + file);

    await()
        .pollInterval(
            waitConfiguration.getPoolIntervalTimeout(), waitConfiguration.getPoolIntervalTimeUnit())
        .pollInSameThread()
        .atMost(waitConfiguration.getWaitTimeout(), waitConfiguration.getWaitTimeUnit())
        .ignoreExceptions()
        .pollInSameThread()
        .untilAsserted(
            () -> {
              int statusCode =
                  given()
                      .spec(requestSpec)
                      .pathParam("f", folder + "/")
                      .body(payload)
                      .when()
                      .put(String.format("/a/changes/%s/edit/{f}%s", changeId, fileName))
                      .then()
                      .extract()
                      .response()
                      .statusCode();
              ConnectionConfig connectionConfig = new ConnectionConfig();
              connectionConfig.closeIdleConnectionsAfterEachResponse();
              assertThat(statusCode).as("Status Code:").isEqualTo(HttpStatus.SC_NO_CONTENT);
            });
    log.info("File {} was added to change {}", fileName, changeId);
  }

  public void publishChangeEdit(String changeId) {
    log.info("Publishing change edit {}", changeId);
    given()
        .spec(requestSpec)
        .pathParam(CHANGE_ID, changeId)
        .when()
        .body(Map.of("notify", "NONE"))
        .post(PUBLISH_ENDPOINT)
        .then()
        .statusCode(HttpStatus.SC_NO_CONTENT);
  }

  @SneakyThrows(JsonProcessingException.class)
  public ChangesDetailResponse getChangesDetailById(String changeId) {
    String string =
        given()
            .spec(requestSpec)
            .pathParam(CHANGE_ID, changeId)
            .when()
            .get(DETAILS_ENDPOINT)
            .then()
            .statusCode(HttpStatus.SC_OK)
            .contentType(ContentType.JSON)
            .extract()
            .body()
            .asString()
            .replace(")]}'", "");

    return objectMapper.readValue(string, ChangesDetailResponse.class);
  }

  public void markChangeAsReviewed(String changeId, int revision) {
    log.info("Marking change as reviewed {}", changeId);
    Map<String, Object> payload =
        Map.of(
            "drafts",
            "PUBLISH_ALL_REVISIONS",
            LABELS,
            Map.of("Code-Review", 2, VERIFIED, 1, "Sonar-Verified", 1),
            MESSAGE,
            StringUtils.EMPTY,
            REVIEWERS,
            Collections.emptyList().toArray());

    given()
        .spec(requestSpec)
        .pathParam(CHANGE_ID, changeId)
        .pathParam(REVISION, revision)
        .when()
        .body(payload)
        .post(REVIEW_ENDPOINT)
        .then()
        .statusCode(HttpStatus.SC_OK);
  }

  public void submitChange(String changeId, int revision) {
    log.info("Submitting change {}", changeId);
    given()
        .spec(requestSpec)
        .pathParam(CHANGE_ID, changeId)
        .pathParam(REVISION, revision)
        .when()
        .body("{}")
        .post(SUBMIT_ENDPOINT)
        .then()
        .statusCode(HttpStatus.SC_OK);
  }

  public void deployChange(String file) {
    String changeId = createChange();
    addFileToChange(changeId, file, folder);
    publishChangeEdit(changeId);
    markChangeAsReviewed(changeId, 2);
    submitChange(changeId, 2);
    waitForChangeToBeVerifiedOnPipeline(changeId);
  }

  public void reviewAndSubmitRequest(String changeId) {
    markChangeAsReviewed(changeId, 1);
    submitChange(changeId, 1);
    waitForChangeToBeVerifiedOnPipeline(changeId);
  }

  public void reviewRevisionOneAndSubmit(String changeId) {
    markChangeAsReviewed(changeId, 1);
    submitChange(changeId, 1);
  }

  public void deployChange(List<String> files) {
    String changeId = createChange();
    IntStream.range(0, files.size()).forEach(i -> addFileToChange(changeId, files.get(i), folder));
    publishChangeEdit(changeId);
    markChangeAsReviewed(changeId, 2);
    submitChange(changeId, 2);
    waitForChangeToBeVerifiedOnPipeline(changeId);
  }

  @SneakyThrows(JsonProcessingException.class)
  public List<Map<String, Object>> getChangeInfo(Status status, int countLastChanges) {
    String json =
        given()
            .spec(requestSpec)
            .queryParam("q", status.getName())
            .queryParam("n", countLastChanges)
            .get(CHANGE_ENDPOINT)
            .body()
            .asString()
            .replace(")]}'", "");

    return new ObjectMapper().readValue(json, new TypeReference<>() {});
  }

  @SneakyThrows(JsonProcessingException.class)
  public Map<String, Object> getRepository(String name) {
    String json =
        given()
            .spec(requestSpec)
            .pathParam(PROJECT_NAME, name)
            .get(PROJECT_ENDPOINT)
            .body()
            .asString()
            .replace(")]}'", "")
            .replaceAll("Not found.*\\n", "{}");

    return new ObjectMapper().readValue(json, new TypeReference<>() {});
  }

  public void markChangeAsVerified(String changeId, int revision, Object verified) {
    log.info("Marking change as verified {}", changeId);
    Map<String, Object> payload =
        Map.of(
            LABELS,
            Map.of(VERIFIED, verified),
            MESSAGE,
            StringUtils.EMPTY,
            REVIEWERS,
            Collections.emptyList().toArray());

    given()
        .spec(requestSpec)
        .pathParam(CHANGE_ID, changeId)
        .pathParam(REVISION, revision)
        .when()
        .body(payload)
        .post(REVIEW_ENDPOINT)
        .then()
        .statusCode(HttpStatus.SC_OK);
    log.info("Verified status has been set");
  }

  public String getChangesDetailByIdAsString(String changeId) {
    return given()
        .spec(requestSpec)
        .pathParam(CHANGE_ID, changeId)
        .when()
        .get(DETAILS_ENDPOINT)
        .then()
        .statusCode(HttpStatus.SC_OK)
        .contentType(ContentType.JSON)
        .extract()
        .body()
        .asString()
        .replace(")]}'", "");
  }

  public void deleteChange(String changeId) {
    log.info("Deleting change with id {}", changeId);
    given()
        .spec(requestSpec)
        .pathParam(CHANGE_ID, changeId)
        .when()
        .body("{}")
        .delete(DELETE_ENDPOINT)
        .then()
        .statusCode(HttpStatus.SC_NO_CONTENT);
  }

  public String fetchFileContentFromGerrit(
      String projectName, String branch, String filePathInProjectGerrit) {
    log.info("Getting content from file: {}", filePathInProjectGerrit);

    String encodeContent =
        given()
            .spec(requestSpec)
            .pathParam(PROJECT_NAME, projectName)
            .pathParam(BRANCH, branch)
            .pathParam("filePathInProjectGerrit", filePathInProjectGerrit)
            .get(FETCH_CONTENT_FILE_ENDPOINT)
            .then()
            .statusCode(HttpStatus.SC_OK)
            .extract()
            .body()
            .asString();

    return new String(Base64.getDecoder().decode(encodeContent), StandardCharsets.UTF_8);
  }

  private void waitForChangeToBeVerifiedOnPipeline(String changeId) {
    log.info("Checking if change {} is verified", changeId);
    String response = fetchPipelineDetails(changeId);
    assertThat(response).as("Pipeline Failed: ").contains(BUILD_SUCCESSFUL);

    String urlFromText = getUrlFromText(response);
    log.info("Change verified on pipeline: {}", urlFromText);
  }

  private String fetchPipelineDetails(String changeId) {
    final String[] response = new String[1];
    await()
        .pollInterval(
            waitConfiguration.getPoolIntervalTimeout(), waitConfiguration.getPoolIntervalTimeUnit())
        .pollInSameThread()
        .atMost(waitConfiguration.getWaitTimeout(), waitConfiguration.getWaitTimeUnit())
        .untilAsserted(
            () -> {
              response[0] =
                  given()
                      .spec(requestSpec)
                      .pathParam(CHANGE_ID, changeId)
                      .when()
                      .get(DETAILS_ENDPOINT)
                      .then()
                      .statusCode(HttpStatus.SC_OK)
                      .contentType(ContentType.JSON)
                      .extract()
                      .response()
                      .asString();

              assertThat(response[0])
                  .as("Pipeline wasn't marked as Success or Fail")
                  .matches(
                      resp -> Stream.of(BUILD_SUCCESSFUL, BUILD_FAILED).anyMatch(resp::contains));
            });
    return response[0];
  }

  private String getUrlFromText(String lineToSearch) {
    String regExp = "(http|https)://[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*";
    Pattern pattern = Pattern.compile(regExp);
    Matcher matcher = pattern.matcher(lineToSearch);
    assertThat(matcher.find()).as("Url was not find").isTrue();
    return matcher.group(0);
  }

  private String encodeFileToString(String folder, String fileName) {
    try {
      Path path = Path.of(folder, FilenameUtils.getName(fileName));
      byte[] fileBytes = readFileBytes(path);
      return Base64.getEncoder().encodeToString(fileBytes);
    } catch (IOException e) {
      throw new UncheckedIOException("Error encoding file to Base64", e);
    }
  }

  private byte[] readFileBytes(Path path) throws IOException {
    if (Files.notExists(path)) {
      throw new IOException("File does not exist: " + path);
    }
    return Files.readAllBytes(path);
  }
}
