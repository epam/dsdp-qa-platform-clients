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

package platform.qa.email.service;

import static io.restassured.RestAssured.given;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.util.List;
import lombok.extern.log4j.Log4j2;
import platform.qa.email.entities.response.UserMail;
import platform.qa.entities.Service;

/** Service to get mails, read or delete them */
@Log4j2
public class EmailService {

  public static final String API_PATH = "api/v1/mailbox/";
  private final RequestSpecification requestSpec;
  private final Service email;

  public EmailService(Service emailService) {
    this.email = emailService;
    this.requestSpec = new RequestSpecBuilder().setContentType(ContentType.JSON).build();
  }

  public ValidatableResponse getAllUserMails(String userName) {
    log.info("Get all user mails");
    return given().spec(requestSpec).when().get(email.getUrl() + API_PATH + userName).then();
  }

  /**
   * Returns only the mails that arrived after the given checkpoint, without fetching the body of
   * every mail in the mailbox. Use this instead of {@link #getAllUserMails} when checking for
   * absence of a mail in a shared, ever-growing mailbox - it keeps the check cost proportional to
   * the mails since the checkpoint, not to the whole mailbox history.
   */
  public List<UserMail> getUserMailsSince(String userName, Instant since) {
    log.info("Get user mails since: {}", since);
    List<UserMail> mails =
        getAllUserMails(userName).extract().body().jsonPath().getList(".", UserMail.class);
    return mails.stream()
        .filter(mail -> mail.getPosixMillis() >= since.toEpochMilli())
        .sorted()
        .toList();
  }

  public ValidatableResponse getUserMailById(String userName, String mailId) {
    log.info("Get user mail by id: {}", mailId);
    return given()
        .spec(requestSpec)
        .when()
        .get(email.getUrl() + API_PATH + userName + "/" + mailId)
        .then();
  }

  public ValidatableResponse deleteAllUserMails(String userName) {
    log.info("Delete all user mails");
    return given().spec(requestSpec).when().delete(email.getUrl() + API_PATH + userName).then();
  }

  public ValidatableResponse deleteUserMailById(String userName, String mailId) {
    log.info("Delete user mail by id: {}", mailId);
    return given()
        .spec(requestSpec)
        .when()
        .delete(email.getUrl() + API_PATH + userName + "/" + mailId)
        .then();
  }
}
