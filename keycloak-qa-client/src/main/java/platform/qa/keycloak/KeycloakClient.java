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

package platform.qa.keycloak;

import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.keycloak.util.JsonSerialization.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.ServerErrorException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.extern.log4j.Log4j2;
import org.apache.http.HttpStatus;
import org.jboss.resteasy.client.jaxrs.internal.ResteasyClientBuilderImpl;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.resource.IdentityProviderResource;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import platform.qa.entities.Service;
import platform.qa.entities.User;

@Log4j2
public class KeycloakClient {
  public static final String ADMIN_REALMS = "/admin/realms/";
  public static final String USERS_PROFILE = "/users/profile";
  public static final String AUTHORIZATION = "Authorization";
  public static final String BEARER = "Bearer ";
  private static final String MASTER_REALM_NAME = "master";
  private static final int CONNECTION_POOL_SIZE = 10;
  private final Keycloak keycloak;
  private final Service keycloakService;

  @SuppressWarnings("java:S1699")
  public KeycloakClient(Service keycloakService) {
    this.keycloakService = keycloakService;
    var user = keycloakService.getUser();
    this.keycloak =
        KeycloakBuilder.builder()
            .serverUrl(keycloakService.getUrl())
            .realm(MASTER_REALM_NAME)
            .grantType(OAuth2Constants.PASSWORD)
            .clientId("admin-cli")
            .username(user.getLogin())
            .password(user.getPassword())
            .resteasyClient(createResteasyClient())
            .build();
  }

  public IdentityProviderResource getIdentityProvider(String realm, String providerAlias) {
    return keycloak.realm(realm).identityProviders().get(providerAlias);
  }

  public UserRepresentation getKeyCloakUserByName(String realmName, String userName) {
    List<UserRepresentation> userList = keycloak.realm(realmName).users().search(userName, true);
    return (userList.isEmpty()) ? null : userList.get(0);
  }

  /**
   * Returns user Keycloak token depends on realm, client and user. Use when it is impossible to get
   * user token for client which specified to have Credentials: Client Authenticator -> Client
   * Secret
   *
   * <p>
   *
   * @param realm realm name
   * @param user user data {@link User}
   * @return keycloak user token
   */
  public String getAccessToken(String realm, User user) {
    try (Keycloak builtKeycloak =
        KeycloakBuilder.builder()
            .serverUrl(this.keycloakService.getUrl())
            .realm(realm)
            .grantType(OAuth2Constants.PASSWORD)
            .clientId(user.getClientId())
            .username(user.getLogin())
            .password(user.getPassword())
            .clientSecret(getClientSecret(user.getRealm(), user.getClientId()))
            .resteasyClient(createResteasyClient())
            .build()) {

      return builtKeycloak.tokenManager().getAccessTokenString();
    }
  }

  /**
   * Returns token for client GrantType = OAuth2Constants.CLIENT_CREDENTIALS
   *
   * @param client (!Set User realm and clientId)
   * @return keycloak user token
   */
  public String getAccessTokenClient(User client) {
    if (client == null || client.getRealm() == null || client.getClientId() == null) {
      throw new IllegalStateException("realm and clientId - required params " + client);
    }

    try (Keycloak builtKeycloak =
        KeycloakBuilder.builder()
            .serverUrl(this.keycloakService.getUrl())
            .realm(client.getRealm())
            .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
            .clientId(client.getClientId())
            .clientSecret(getClientSecret(client.getRealm(), client.getClientId()))
            .resteasyClient(createResteasyClient())
            .build()) {

      return builtKeycloak.tokenManager().getAccessTokenString();
    }
  }

  public String getClientSecret(String realmName, String clientId) {
    List<ClientRepresentation> clients = getClientRepresentation(realmName, clientId);
    if (clients == null || clients.size() != 1) return null;

    String id = clients.get(0).getId();
    return keycloak.realm(realmName).clients().get(id).getSecret().getValue();
  }

  public void createRealmRole(String realmName, String roleName) {
    var count =
        keycloak.realm(realmName).roles().list().stream()
            .filter(role -> roleName.equals(role.getName()))
            .count();
    if (count == 0) {
      RoleRepresentation roleRepresentation = new RoleRepresentation();
      roleRepresentation.setName(roleName);
      try {
        keycloak.realm(realmName).roles().create(roleRepresentation);
      } catch (ClientErrorException e) {
        log.error("Failed to create role {}", roleName, e);
      }
    }
  }

  public void createUser(User user) {
    createUserInternal(user, null);
  }

  public void createUser(User user, String namespace) {
    createUserInternal(user, namespace);
  }

  private void createUserInternal(User user, String namespace) {
    if (user.isInitiated()) {
      return;
    }

    log.info("Creating user: {} in realm: {}", user.getLogin(), user.getRealm());

    // 1. Ensure User Profile attributes (KC26+)
    if (user.getAttributes() != null && !user.getAttributes().isEmpty()) {
      ensureAttributesInUserProfile(user.getRealm(), user.getAttributes().keySet());
    }

    // 2. Enable Direct Access Grants if needed
    enableClientDirectAccessGrants(user.getRealm(), user.getClientId());

    // 3. Prepare UserRepresentation
    UserRepresentation fullUserRep = initUserData(user);
    UserRepresentation userRepWithoutAttrs = buildUserWithoutAttributes(fullUserRep);

    // 4. Create Keycloak user
    String userId = createKeycloakUser(user, userRepWithoutAttrs);

    // 5. Set attributes after creation
    if (userId != null) {
      updateUserAttributes(user, userId, fullUserRep);
    }

    // 6. Handle namespace modifications for roles
    List<String> roles = adjustRolesForNamespace(user.getRealmRoles(), namespace, user);

    // 7. Create and assign roles
    createRealmRoles(user.getRealm(), roles);
    setUserRealmRoles(user);

    // 8. Mark as initiated
    user.setInitiated(true);

    log.info("User created successfully: {}", user.getLogin());
  }

  // ---------------------- Helper Methods -------------------------

  private UserRepresentation buildUserWithoutAttributes(UserRepresentation rep) {
    UserRepresentation clean = new UserRepresentation();
    clean.setUsername(rep.getUsername());
    clean.setFirstName(rep.getFirstName());
    clean.setLastName(rep.getLastName());
    clean.setEmail(rep.getEmail());
    clean.setEnabled(rep.isEnabled());
    clean.setCredentials(rep.getCredentials());
    clean.setGroups(rep.getGroups());
    return clean;
  }

  private String createKeycloakUser(User user, UserRepresentation userRepWithoutAttrs) {
    try (Response response = keycloak.realm(user.getRealm()).users().create(userRepWithoutAttrs)) {

      int status = response != null ? response.getStatus() : -1;

      if (status == HttpStatus.SC_CREATED && response.getLocation() != null) {
        String userId = response.getLocation().getPath().replaceAll(".*/([^/]+)$", "$1");
        log.info("User created with ID: {}", userId);
        return userId;
      }

      if (status == HttpStatus.SC_CONFLICT) {
        log.info("User '{}' already exists in realm '{}'", user.getLogin(), user.getRealm());
      } else {
        log.error("Failed to create user, status: {}", status);
      }
    }

    return null;
  }

  private void updateUserAttributes(User user, String userId, UserRepresentation fullUserRep) {
    if (fullUserRep.getAttributes() == null || fullUserRep.getAttributes().isEmpty()) {
      return;
    }

    var userResource = keycloak.realm(user.getRealm()).users().get(userId);
    UserRepresentation before = userResource.toRepresentation();
    log.info("User BEFORE update, attributes: {}", before.getAttributes());

    before.setAttributes(fullUserRep.getAttributes());
    userResource.update(before);

    log.info(
        "Attributes set for user: {}, attributes: {}",
        user.getLogin(),
        fullUserRep.getAttributes());

    UserRepresentation after = userResource.toRepresentation();
    log.info("User AFTER update, attributes in Keycloak: {}", after.getAttributes());

    if (after.getAttributes() == null || after.getAttributes().isEmpty()) {
      log.error("WARNING: Attributes were NOT saved in Keycloak (likely User Profile issue)");
    }
  }

  private List<String> adjustRolesForNamespace(List<String> roles, String namespace, User user) {
    if (namespace == null || !"admin-portal".equals(user.getClientId())) {
      return roles;
    }

    List<String> updated = new ArrayList<>(roles);

    IntStream.range(0, updated.size())
        .filter(i -> "cp-registry-admin".equals(updated.get(i)))
        .forEach(i -> updated.set(i, "cp-registry-admin-" + namespace));

    return updated;
  }

  public void deleteUsersByPrefix(String realmName, String userPrefix) {
    var users =
        keycloak.realm(realmName).users().list().stream()
            .filter(user -> user.getUsername().startsWith(userPrefix))
            .toList();

    users.forEach(user -> keycloak.realm(realmName).users().delete(user.getId()));
  }

  public User getUserByAttributes(String realmName, Map<String, List<String>> attributes) {
    var user = searchUserByAttributes(realmName, attributes);
    if (user == null) return null;
    return User.builder()
        .login(user.getId())
        .mail(user.getEmail())
        .attributes(user.getAttributes())
        .build();
  }

  public void deleteUserByAttributes(String realmName, Map<String, List<String>> attributes) {
    var user = searchUserByAttributes(realmName, attributes);
    if (user == null) return;
    keycloak.realm(realmName).users().delete(user.getId());
  }

  public List<User> getAllUsersFromRealm(String realmName) {
    List<UserRepresentation> userRepresentationList = this.keycloak.realm(realmName).users().list();
    List<User> userList = new ArrayList<>();
    User user;

    for (UserRepresentation userRepresentation : userRepresentationList) {
      user =
          User.builder()
              .id(userRepresentation.getId())
              .login(userRepresentation.getUsername())
              .mail(userRepresentation.getEmail())
              .realmRoles(userRepresentation.getRealmRoles())
              .attributes(userRepresentation.getAttributes())
              .build();
      userList.add(user);
    }

    return userList;
  }

  public void deleteAllUsersInRealm(String realmName) {
    var users = new ArrayList<>(keycloak.realm(realmName).users().list());

    users.forEach(user -> keycloak.realm(realmName).users().delete(user.getId()));
  }

  public List<String> getRealmRolesForUser(String realm, String keycloakUserId) {
    var realmRoles =
        keycloak.realm(realm).users().get(keycloakUserId).roles().realmLevel().listAll();
    return realmRoles.stream().map(RoleRepresentation::getName).collect(Collectors.toList());
  }

  public void removeUserRealmRole(User user, String role) {
    var userRoles = user.getRealmRoles();
    userRoles.removeIf(x -> x.equals(role));
    user.setRealmRoles(userRoles);

    UserRepresentation keyCloakUser = getKeyCloakUserByName(user.getRealm(), user.getLogin());
    List<RoleRepresentation> realmRolesRep =
        getRealmRoleRepresentations(user.getRealm(), user.getRealmRoles());
    assignRealmRoleToUser(user, keyCloakUser, realmRolesRep);
  }

  public void removeAssignedUserRealmRoles(User user, List<String> roles) {
    UserRepresentation keyCloakUser = getKeyCloakUserByName(user.getRealm(), user.getLogin());

    List<RoleRepresentation> realmRolesRep = getRealmRoleRepresentations(user.getRealm(), roles);
    removeRealmRoleFromUser(user, keyCloakUser, realmRolesRep);
  }

  private UserRepresentation searchUserByAttributes(
      String realmName, Map<String, List<String>> attributes) {
    List<UserRepresentation> userResource = this.keycloak.realm(realmName).users().list();
    return userResource.stream()
        .filter(usr -> usr.getAttributes() != null)
        .filter(
            usr ->
                usr.getAttributes().keySet().containsAll(attributes.keySet())
                    && usr.getAttributes().entrySet().containsAll(attributes.entrySet()))
        .findFirst()
        .orElse(null);
  }

  protected void setUserRealmRoles(User user) {
    UserRepresentation keyCloakUser = getKeyCloakUserByName(user.getRealm(), user.getLogin());
    List<RoleRepresentation> realmRolesRep =
        getRealmRoleRepresentations(user.getRealm(), user.getRealmRoles());
    assignRealmRoleToUser(user, keyCloakUser, realmRolesRep);
  }

  protected void assignRealmRoleToUser(
      User user, UserRepresentation keyCloakUser, List<RoleRepresentation> realmRolesRep) {
    await("Assign role for user")
        .pollInterval(1, TimeUnit.SECONDS)
        .atMost(1, TimeUnit.MINUTES)
        .ignoreExceptionsInstanceOf(WebApplicationException.class)
        .untilAsserted(
            () -> {
              keycloak
                  .realm(user.getRealm())
                  .users()
                  .get(keyCloakUser.getId())
                  .roles()
                  .realmLevel()
                  .add(realmRolesRep);

              assertThat(isRoleAssignedForUser(user, keyCloakUser, realmRolesRep))
                  .as("Roles wasn't assigned for user: " + realmRolesRep)
                  .isTrue();
            });
  }

  private void removeRealmRoleFromUser(
      User user, UserRepresentation keyCloakUser, List<RoleRepresentation> realmRolesRep) {
    await("Remove role for user")
        .pollInterval(1, TimeUnit.SECONDS)
        .atMost(1, TimeUnit.MINUTES)
        .ignoreExceptionsInstanceOf(WebApplicationException.class)
        .untilAsserted(
            () -> {
              keycloak
                  .realm(user.getRealm())
                  .users()
                  .get(keyCloakUser.getId())
                  .roles()
                  .realmLevel()
                  .remove(realmRolesRep);

              assertThat(isRoleAssignedForUser(user, keyCloakUser, realmRolesRep))
                  .as("Roles wasn't removed for user: " + realmRolesRep)
                  .isFalse();
            });
  }

  protected boolean isRoleAssignedForUser(
      User user, UserRepresentation keyCloakUser, List<RoleRepresentation> realmRoles) {
    var assignedRoles = getRealmRolesForUser(user.getRealm(), keyCloakUser.getId());
    var expectedRoles = realmRoles.stream().map(RoleRepresentation::getName).toList();

    return assignedRoles.containsAll(expectedRoles);
  }

  protected void createRealmRoles(String realm, List<String> roles) {
    if (roles == null || roles.isEmpty()) return;
    roles.forEach(realmRole -> createRealmRole(realm, realmRole));
  }

  public UserRepresentation getRequiredUser(String realm, String username) {
    var users = keycloak.realm(realm).users().search(username, true);

    if (users == null || users.isEmpty()) {
      throw new IllegalStateException("User '" + username + "' not found in realm '" + realm + "'");
    }

    return users.get(0);
  }

  public void removeRealmRoleFromUser(String realm, String username, String roleName) {
    UserRepresentation user = getRequiredUser(realm, username);

    var userResource = keycloak.realm(realm).users().get(user.getId());

    List<String> currentRoles =
        userResource.roles().realmLevel().listAll().stream()
            .map(RoleRepresentation::getName)
            .toList();

    if (!currentRoles.contains(roleName)) {
      log.info("Role '{}' is not assigned to user '{}', nothing to remove", roleName, username);
      return;
    }

    RoleRepresentation roleRepresentation =
        keycloak.realm(realm).roles().get(roleName).toRepresentation();

    await("Remove realm role '" + roleName + "' from user '" + username + "'")
        .pollInterval(1, TimeUnit.SECONDS)
        .atMost(1, TimeUnit.MINUTES)
        .ignoreExceptionsInstanceOf(WebApplicationException.class)
        .untilAsserted(
            () -> {
              userResource.roles().realmLevel().remove(List.of(roleRepresentation));

              var rolesAfter =
                  userResource.roles().realmLevel().listAll().stream()
                      .map(RoleRepresentation::getName)
                      .toList();

              assertThat(rolesAfter).as("Role wasn't removed from user").doesNotContain(roleName);
            });
  }

  /**
   * Ensures that required attribute names exist in Keycloak User Profile (KC 26+). Keycloak Admin
   * Client does NOT expose this API, so we call it manually.
   */
  protected void ensureAttributesInUserProfile(String realmName, Set<String> attributeNames) {
    try {
      log.info("Ensuring User Profile attributes for realm {}: {}", realmName, attributeNames);

      String token = keycloak.tokenManager().getAccessTokenString();
      String profileJson = fetchUserProfileJson(realmName, token);

      if (profileJson == null) {
        log.warn(
            "User Profile retrieval failed for realm {} — attributes may not be stored", realmName);
        return;
      }

      Map<String, Object> profile = parseProfile(profileJson);
      List<Map<String, Object>> attributes = extractAttributesList(profile);

      boolean updated = addMissingAttributes(attributes, attributeNames, realmName);

      if (!updated) {
        log.info("No User Profile changes required — all attributes already exist");
        return;
      }

      updateUserProfile(realmName, token, profile);
      log.info("User Profile updated for realm {}", realmName);

    } catch (Exception e) {
      log.warn("Failed to configure User Profile for realm {}: {}", realmName, e.getMessage());
      log.debug("Full profile configuration error", e);
    }
  }

  String fetchUserProfileJson(String realmName, String token) {
    try (var client = createResteasyClient()) {
      String url = keycloakService.getUrl() + ADMIN_REALMS + realmName + USERS_PROFILE;

      Response response = client.target(url).request().header(AUTHORIZATION, BEARER + token).get();

      if (response.getStatus() != HttpStatus.SC_OK) {
        log.warn(
            "Failed to fetch User Profile for realm {} — status {}",
            realmName,
            response.getStatus());
        return null;
      }

      return response.readEntity(String.class);
    }
  }

  @SuppressWarnings("unchecked")
  Map<String, Object> parseProfile(String json) throws IOException {
    return mapper.readValue(json, Map.class);
  }

  @SuppressWarnings("unchecked")
  List<Map<String, Object>> extractAttributesList(Map<String, Object> profile) {
    return (List<Map<String, Object>>)
        profile.computeIfAbsent("attributes", k -> new ArrayList<>());
  }

  boolean addMissingAttributes(
      List<Map<String, Object>> existing, Set<String> required, String realmName) {
    Set<String> present =
        existing.stream().map(attr -> (String) attr.get("name")).collect(Collectors.toSet());

    boolean modified = false;

    for (String name : required) {
      if (!present.contains(name)) {
        existing.add(createAttributeBlock(name));
        modified = true;
        log.info("Added User Profile attribute '{}' for realm {}", name, realmName);
      }
    }

    return modified;
  }

  void updateUserProfile(String realmName, String token, Map<String, Object> profile)
      throws JsonProcessingException {

    try (var client = createResteasyClient()) {
      String url = keycloakService.getUrl() + ADMIN_REALMS + realmName + USERS_PROFILE;

      String json = mapper.writeValueAsString(profile);

      Response response =
          client
              .target(url)
              .request()
              .header(AUTHORIZATION, BEARER + token)
              .header("Content-Type", "application/json")
              .put(Entity.json(json));

      if (response.getStatus() >= HttpStatus.SC_MULTIPLE_CHOICES) {
        log.warn(
            "Failed to update User Profile for realm {} — status {}",
            realmName,
            response.getStatus());
      }
    }
  }

  Map<String, Object> createAttributeBlock(String name) {
    Map<String, Object> attr = new HashMap<>();
    attr.put("name", name);
    attr.put("displayName", name);

    Map<String, List<String>> perms = new HashMap<>();
    List<String> users = List.of("admin", "user");
    perms.put("view", users);
    perms.put("edit", users);
    attr.put("permissions", perms);

    return attr;
  }

  protected void enableClientDirectAccessGrants(String realmName, String clientId) {
    if (clientId == null) return;
    var clientRepresentations = getClientRepresentation(realmName, clientId);
    for (ClientRepresentation clientRepresentation : clientRepresentations) {
      if (!clientRepresentation.isDirectAccessGrantsEnabled()) {
        clientRepresentation.setDirectAccessGrantsEnabled(true);
        try {
          keycloak
              .realm(realmName)
              .clients()
              .get(clientRepresentation.getId())
              .update(clientRepresentation);
        } catch (ClientErrorException | ServerErrorException e) {
          log.error("Failed to enable client direct-access grants for realm: {}", realmName, e);
        }
      }
    }
  }

  protected List<ClientRepresentation> getClientRepresentation(String realmName, String clientId) {
    return keycloak.realm(realmName).clients().findByClientId(clientId);
  }

  protected List<RoleRepresentation> getRealmRoleRepresentations(
      String realmName, List<String> rolesToAdd) {
    if (realmName == null || realmName.isEmpty()) return new ArrayList<>();
    if (rolesToAdd == null || rolesToAdd.isEmpty()) return new ArrayList<>();

    List<RoleRepresentation> list = new ArrayList<>();
    rolesToAdd.forEach(
        role -> list.add(keycloak.realm(realmName).roles().get(role).toRepresentation()));

    return list;
  }

  protected UserRepresentation initUserData(User user) {
    CredentialRepresentation credentialRepresentation = initCredentialData(user);
    UserRepresentation userRepresentation = new UserRepresentation();
    userRepresentation.setUsername(user.getLogin());
    userRepresentation.setFirstName(user.getLogin());
    userRepresentation.setLastName(user.getLogin());
    userRepresentation.setEmail(
        user.getMail() != null ? user.getMail() : (user.getLogin() + "@epam.com"));
    userRepresentation.setEnabled(true);
    userRepresentation.setCredentials(singletonList(credentialRepresentation));
    userRepresentation.setGroups(user.getGroups());
    userRepresentation.setAttributes(user.getAttributes());
    return userRepresentation;
  }

  private CredentialRepresentation initCredentialData(User user) {
    CredentialRepresentation credentialRepresentation = new CredentialRepresentation();
    credentialRepresentation.setType(CredentialRepresentation.PASSWORD);
    credentialRepresentation.setValue(user.getPassword());
    credentialRepresentation.setTemporary(false);
    return credentialRepresentation;
  }

  Client createResteasyClient() {
    return new ResteasyClientBuilderImpl()
        .register(KeycloakLoggingFilter.class)
        .connectionPoolSize(CONNECTION_POOL_SIZE)
        .build();
  }

  public void setPassword(String realm, String userId, String newPassword) {
    CredentialRepresentation credential = new CredentialRepresentation();
    credential.setType(CredentialRepresentation.PASSWORD);
    credential.setValue(newPassword);
    credential.setTemporary(false);

    keycloak.realm(realm).users().get(userId).resetPassword(credential);
  }
}
