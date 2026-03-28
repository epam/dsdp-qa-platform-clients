package platform.qa.keycloak;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.net.URI;
import java.util.*;
import org.apache.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.admin.client.token.TokenManager;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import platform.qa.entities.Service;
import platform.qa.entities.User;

class KeycloakClientUserProfileTest {

  KeycloakClient client;
  Keycloak kc;
  TokenManager tokenManager;
  Service service;
  RealmResource realm;
  UsersResource users;
  UserResource userResource;

  private String generateTestPassword() {
    return "test-" + System.currentTimeMillis();
  }

  @BeforeEach
  void setUp() {
    kc = mock(Keycloak.class);
    tokenManager = mock(TokenManager.class);

    service = mock(Service.class);

    when(service.getUrl()).thenReturn("http://kc:8080");
    when(service.getUser())
        .thenReturn(
            platform.qa.entities.User.builder()
                .login("admin")
                .password(generateTestPassword())
                .build());

    client = spy(new KeycloakClient(service));

    // replace real keycloak inside client
    injectKeycloak(client, kc);

    realm = mock(RealmResource.class);
    users = mock(UsersResource.class);
    userResource = mock(UserResource.class);

    when(kc.realm(anyString())).thenReturn(realm);
    when(realm.users()).thenReturn(users);
    when(kc.tokenManager()).thenReturn(tokenManager);
  }

  private void injectKeycloak(KeycloakClient target, Keycloak mockKc) {
    try {
      var field = KeycloakClient.class.getDeclaredField("keycloak");
      field.setAccessible(true);
      field.set(target, mockKc);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  // -----------------------
  // TEST ensureAttributesInUserProfile() – profile == null
  // -----------------------
  @Test
  void testEnsureAttributes_profileNull() throws JsonProcessingException {
    when(tokenManager.getAccessTokenString()).thenReturn("TKN");
    doReturn(null).when(client).fetchUserProfileJson("realm", "TKN");

    client.ensureAttributesInUserProfile("realm", Set.of("attr1"));

    verify(client, never()).updateUserProfile(any(), any(), any());
  }

  // -----------------------
  // TEST ensureAttributes – no missing attrs → no update
  // -----------------------
  @Test
  void testEnsureAttributes_noMissing() throws Exception {
    when(tokenManager.getAccessTokenString()).thenReturn("TKN");

    String json = "{\"attributes\":[{\"name\":\"x\"}]}";
    doReturn(json).when(client).fetchUserProfileJson("realm", "TKN");

    Map<String, Object> parsed = new HashMap<>();
    parsed.put("attributes", new ArrayList<>(List.of(Map.of("name", "x"))));

    doReturn(parsed).when(client).parseProfile(json);

    client.ensureAttributesInUserProfile("realm", Set.of("x"));

    verify(client, never()).updateUserProfile(any(), any(), any());
  }

  // -----------------------
  // TEST ensureAttributes – missing → update executes
  // -----------------------
  @Test
  void testEnsureAttributes_missing_addsAndUpdates() throws Exception {
    when(tokenManager.getAccessTokenString()).thenReturn("TKN");

    String json = "{\"attributes\":[]}";
    doReturn(json).when(client).fetchUserProfileJson("realm", "TKN");

    Map<String, Object> parsed = new HashMap<>();
    parsed.put("attributes", new ArrayList<>());

    doReturn(parsed).when(client).parseProfile(json);

    doNothing().when(client).updateUserProfile(eq("realm"), eq("TKN"), any());

    client.ensureAttributesInUserProfile("realm", Set.of("fullName"));

    List<Map<String, Object>> attrs = (List<Map<String, Object>>) parsed.get("attributes");
    assertEquals(1, attrs.size());
    assertEquals("fullName", attrs.get(0).get("name"));

    verify(client, times(1)).updateUserProfile(eq("realm"), eq("TKN"), any());
  }

  // -----------------------
  // TEST parseProfile()
  // -----------------------
  @Test
  void testParseProfile() throws IOException {
    String json = "{\"attributes\":[{\"name\":\"a\"}]}";
    Map<String, Object> result = client.parseProfile(json);

    List<Map<String, Object>> attrs = (List<Map<String, Object>>) result.get("attributes");

    assertEquals(1, attrs.size());
    assertEquals("a", attrs.get(0).get("name"));
  }

  // -----------------------
  // TEST extractAttributesList – missing → auto-create
  // -----------------------
  @Test
  void testExtractAttributesList_creates() {
    Map<String, Object> map = new HashMap<>();

    List<Map<String, Object>> list = client.extractAttributesList(map);

    assertNotNull(list);
    assertEquals(0, list.size());
  }

  // -----------------------
  // TEST addMissingAttributes
  // -----------------------
  @Test
  void testAddMissingAttributes() {
    List<Map<String, Object>> existing = new ArrayList<>();

    boolean changed = client.addMissingAttributes(existing, Set.of("a", "b"), "realm");

    assertTrue(changed);
    assertEquals(2, existing.size());
  }

  // -----------------------
  // TEST addMissingAttributes – no changes
  // -----------------------
  @Test
  void testAddMissingAttributes_noChange() {
    List<Map<String, Object>> existing = new ArrayList<>(List.of(Map.of("name", "x")));

    boolean changed = client.addMissingAttributes(existing, Set.of("x"), "realm");

    assertFalse(changed);
  }

  // -----------------------
  // TEST updateUserProfile – verifies PUT request is executed
  // -----------------------
  @Test
  void testUpdateUserProfile() throws JsonProcessingException {

    Client restClient = mock(Client.class);
    var target = mock(jakarta.ws.rs.client.WebTarget.class);
    var request = mock(jakarta.ws.rs.client.Invocation.Builder.class);
    Response response = mock(Response.class);

    doReturn(restClient).when(client).createResteasyClient();

    when(restClient.target(anyString())).thenReturn(target);
    when(target.request()).thenReturn(request);
    when(request.header(anyString(), anyString())).thenReturn(request);
    when(request.put(any(Entity.class))).thenReturn(response);

    when(response.getStatus()).thenReturn(200);

    Map<String, Object> profile = Map.of("attributes", List.of(Map.of("name", "a")));

    client.updateUserProfile("realm", "TOKEN", profile);

    verify(restClient).target(contains("/admin/realms/realm/users/profile"));
    verify(request, times(1)).put(any(Entity.class));
  }

  // -----------------------
  // TEST createAttributeBlock()
  // -----------------------
  @Test
  void testCreateAttributeBlock() {
    Map<String, Object> block = client.createAttributeBlock("fullName");

    assertEquals("fullName", block.get("name"));
    assertNotNull(block.get("permissions"));
  }

  // ---------------------------------------------
  // TESTS: createKeycloakUser
  // ---------------------------------------------

  @Test
  void createKeycloakUser_returnsUserId_on201() {
    // given
    User user =
        User.builder().realm("test-realm").login("xxx").password(generateTestPassword()).build();

    UserRepresentation rep = new UserRepresentation();

    Response response = mock(Response.class);
    when(response.getStatus()).thenReturn(HttpStatus.SC_CREATED);
    when(response.getLocation()).thenReturn(URI.create("http://kc/users/abc123"));

    when(users.create(rep)).thenReturn(response);

    // when
    String id = invokeCreateKeycloakUser(user, rep);

    // then
    assertThat(id).isEqualTo("abc123");
    verify(users).create(rep);
  }

  @Test
  void createKeycloakUser_returnsNull_when_noLocation() {
    User user = User.builder().realm("test").build();
    UserRepresentation rep = new UserRepresentation();

    Response response = mock(Response.class);
    when(response.getStatus()).thenReturn(HttpStatus.SC_CREATED);
    when(response.getLocation()).thenReturn(null);

    when(users.create(rep)).thenReturn(response);

    String id = invokeCreateKeycloakUser(user, rep);

    assertThat(id).isNull();
  }

  @Test
  void createKeycloakUser_returnsNull_when_statusNot201() {
    User user = User.builder().realm("test").build();
    UserRepresentation rep = new UserRepresentation();

    Response response = mock(Response.class);
    when(response.getStatus()).thenReturn(400);

    when(users.create(rep)).thenReturn(response);

    String id = invokeCreateKeycloakUser(user, rep);

    assertThat(id).isNull();
  }

  // helper: call private method
  private String invokeCreateKeycloakUser(User user, UserRepresentation rep) {
    try {
      var m =
          KeycloakClient.class.getDeclaredMethod(
              "createKeycloakUser", User.class, UserRepresentation.class);
      m.setAccessible(true);
      return (String) m.invoke(client, user, rep);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  // ---------------------------------------------
  // TESTS: updateUserAttributes
  // ---------------------------------------------

  @Test
  void updateUserAttributes_doesNothing_when_noAttributes() {
    User user = User.builder().realm("test").login("x").build();

    UserRepresentation rep = new UserRepresentation();
    rep.setAttributes(null);

    userResource = mock(UserResource.class);
    when(users.get("id1")).thenReturn(userResource);

    invokeUpdateUserAttributes(user, "id1", rep);

    verify(userResource, never()).toRepresentation();
    verify(userResource, never()).update(any());
  }

  @Test
  void updateUserAttributes_updatesAttributes_when_present() {
    User user = User.builder().realm("test").login("x").build();

    Map<String, List<String>> attrs = Map.of("fullName", List.of("A B C"));

    UserRepresentation fullRep = new UserRepresentation();
    fullRep.setAttributes(attrs);

    UserRepresentation before = new UserRepresentation();
    before.setAttributes(new HashMap<>());

    UserRepresentation after = new UserRepresentation();
    after.setAttributes(attrs);

    when(users.get("id1")).thenReturn(userResource);
    when(userResource.toRepresentation()).thenReturn(before).thenReturn(after);

    invokeUpdateUserAttributes(user, "id1", fullRep);

    verify(userResource).update(before);
  }

  @Test
  void updateUserAttributes_logsError_when_afterAttributesEmpty() {
    User user = User.builder().realm("test").login("x").build();

    Map<String, List<String>> attrs = Map.of("xxx", List.of("yyy"));

    UserRepresentation fullRep = new UserRepresentation();
    fullRep.setAttributes(attrs);

    UserRepresentation before = new UserRepresentation();
    before.setAttributes(new HashMap<>());

    UserRepresentation after = new UserRepresentation();

    when(users.get("id1")).thenReturn(userResource);
    when(userResource.toRepresentation()).thenReturn(before).thenReturn(after);

    invokeUpdateUserAttributes(user, "id1", fullRep);

    verify(userResource).update(before);
  }

  @Test
  void setUserRealmRoles_callsInternalMethodsCorrectly() {

    User user =
        User.builder()
            .realm("test-realm")
            .login("alisa")
            .realmRoles(List.of("role1", "role2"))
            .build();

    UserRepresentation mockKCUser = new UserRepresentation();
    List<RoleRepresentation> mockRoles =
        List.of(
            new RoleRepresentation("role1", null, true),
            new RoleRepresentation("role2", null, true));

    doReturn(mockKCUser).when(client).getKeyCloakUserByName("test-realm", "alisa");

    doReturn(mockRoles)
        .when(client)
        .getRealmRoleRepresentations("test-realm", user.getRealmRoles());

    doNothing().when(client).assignRealmRoleToUser(user, mockKCUser, mockRoles);

    // when
    client.setUserRealmRoles(user);

    // then
    verify(client).getKeyCloakUserByName("test-realm", "alisa");
    verify(client).getRealmRoleRepresentations("test-realm", user.getRealmRoles());
    verify(client).assignRealmRoleToUser(user, mockKCUser, mockRoles);
  }

  private void invokeUpdateUserAttributes(User user, String id, UserRepresentation rep) {
    try {
      var m =
          KeycloakClient.class.getDeclaredMethod(
              "updateUserAttributes", User.class, String.class, UserRepresentation.class);
      m.setAccessible(true);
      m.invoke(client, user, id, rep);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}
