package platform.qa.keycloak;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.ServerErrorException;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionFactory;
import org.awaitility.core.ThrowingRunnable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.*;
import org.keycloak.representations.idm.*;
import org.mockito.MockedStatic;
import org.objenesis.ObjenesisStd;
import platform.qa.entities.Service;
import platform.qa.entities.User;

class KeycloakClientTest {

  private ObjenesisStd objenesis = new ObjenesisStd();

  private Keycloak mockKc;
  private RealmResource mockRealm;
  private UsersResource mockUsers;
  private RolesResource mockRoles;
  private ClientsResource mockClients;
  private IdentityProvidersResource mockIdps;

  @BeforeEach
  void setup() {
    mockKc = mock(Keycloak.class);
    mockRealm = mock(RealmResource.class);
    mockUsers = mock(UsersResource.class);
    mockRoles = mock(RolesResource.class);
    mockClients = mock(ClientsResource.class);
    mockIdps = mock(IdentityProvidersResource.class);
  }

  private KeycloakClient newClientWithInjectedKc() throws Exception {
    KeycloakClient client = objenesis.newInstance(KeycloakClient.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKc);

    Field s = KeycloakClient.class.getDeclaredField("keycloakService");
    s.setAccessible(true);
    s.set(client, mock(Service.class));

    return client;
  }

  // ==========================
  // BASIC METHODS
  // ==========================

  @Test
  void testGetIdentityProvider() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.identityProviders()).thenReturn(mockIdps);

    IdentityProviderResource res = mock(IdentityProviderResource.class);
    when(mockIdps.get("google")).thenReturn(res);

    assertSame(res, client.getIdentityProvider("r", "google"));
  }

  @Test
  void testGetKeyCloakUserByName_found() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    UserRepresentation rep = new UserRepresentation();
    rep.setUsername("alex");

    when(mockKc.realm("realm")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.search("alex", true)).thenReturn(List.of(rep));

    assertSame(rep, client.getKeyCloakUserByName("realm", "alex"));
  }

  @Test
  void testGetKeyCloakUserByName_notFound() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    when(mockKc.realm("realm")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.search("none", true)).thenReturn(Collections.emptyList());

    assertNull(client.getKeyCloakUserByName("realm", "none"));
  }

  @Test
  void testGetAccessTokenClient_nulls() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    assertThrows(IllegalStateException.class, () -> client.getAccessTokenClient(null));

    User noRealm = User.builder().clientId("x").build();
    assertThrows(IllegalStateException.class, () -> client.getAccessTokenClient(noRealm));

    User noClient = User.builder().realm("r").build();
    assertThrows(IllegalStateException.class, () -> client.getAccessTokenClient(noClient));
  }

  @Test
  void testGetClientSecret_single() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    ClientRepresentation rep = new ClientRepresentation();
    rep.setId("cid");
    rep.setClientId("demo");

    CredentialRepresentation secret = new CredentialRepresentation();
    secret.setValue("secret-123");

    ClientResource cr = mock(ClientResource.class);
    when(cr.getSecret()).thenReturn(secret);

    when(mockKc.realm("realm")).thenReturn(mockRealm);
    when(mockRealm.clients()).thenReturn(mockClients);

    when(mockClients.findByClientId("demo")).thenReturn(List.of(rep));
    when(mockClients.get("cid")).thenReturn(cr);

    assertEquals("secret-123", client.getClientSecret("realm", "demo"));
  }

  @Test
  void testGetClientSecret_none() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    when(mockKc.realm("realm")).thenReturn(mockRealm);
    when(mockRealm.clients()).thenReturn(mockClients);
    when(mockClients.findByClientId("x")).thenReturn(Collections.emptyList());

    assertNull(client.getClientSecret("realm", "x"));
  }

  // ==============================
  // CREATE & DELETE USERS
  // ==============================

  @Test
  void testCreateUser_alreadyInitiated_nothingExecutes() {
    var obj = new org.objenesis.ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);
    KeycloakClient spyClient = spy(client);

    User user = mock(User.class);
    when(user.isInitiated()).thenReturn(true);

    spyClient.createUser(user);

    // Verify nothing inside the IF is executed
    verify(spyClient, never()).enableClientDirectAccessGrants(any(), any());
    verify(spyClient, never()).createRealmRoles(any(), any());
    verify(spyClient, never()).setUserRealmRoles(any());
    verify(user, never()).setInitiated(true);
  }

  @Test
  void testCreateUser_withNamespace_adminPortal_noMatchingRoles() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKeycloak = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKeycloak);

    List<String> roles = new ArrayList<>(List.of("r1", "r2"));
    User user = mock(User.class);

    when(user.isInitiated()).thenReturn(false);
    when(user.getRealm()).thenReturn("realmZ");
    when(user.getClientId()).thenReturn("admin-portal");
    when(user.getRealmRoles()).thenReturn(roles);
    when(user.getLogin()).thenReturn("u2");
    when(user.getMail()).thenReturn("x");
    when(user.getAttributes()).thenReturn(Map.of());

    KeycloakClient spyClient = spy(client);

    UserRepresentation rep = new UserRepresentation();
    doReturn(rep).when(spyClient).initUserData(any());
    doNothing().when(spyClient).enableClientDirectAccessGrants(any(), any());
    doNothing().when(spyClient).setUserRealmRoles(any());
    doNothing().when(spyClient).createRealmRoles(any(), any());

    when(mockKeycloak.realm("realmZ")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.create(rep)).thenReturn(mock(Response.class));

    spyClient.createUser(user, "ABC");

    assertEquals(List.of("r1", "r2"), roles);
    verify(user).setInitiated(true);
  }

  @Test
  void testCreateUser_withNamespace_notAdminPortal_rolesUnchanged() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKeycloak = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKeycloak);

    List<String> roles = new ArrayList<>(List.of("cp-registry-admin"));
    User user = mock(User.class);

    when(user.isInitiated()).thenReturn(false);
    when(user.getRealm()).thenReturn("realmX");
    when(user.getClientId()).thenReturn("other-client");
    when(user.getRealmRoles()).thenReturn(roles);
    when(user.getLogin()).thenReturn("u3");
    when(user.getMail()).thenReturn("m");
    when(user.getAttributes()).thenReturn(Map.of());

    KeycloakClient spyClient = spy(client);

    UserRepresentation rep = new UserRepresentation();
    doReturn(rep).when(spyClient).initUserData(any());
    doNothing().when(spyClient).enableClientDirectAccessGrants(any(), any());
    doNothing().when(spyClient).setUserRealmRoles(any());
    doNothing().when(spyClient).createRealmRoles(any(), any());

    when(mockKeycloak.realm("realmX")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.create(rep)).thenReturn(mock(Response.class));

    spyClient.createUser(user, "ZZZ");

    assertEquals("cp-registry-admin", roles.get(0));
    verify(user).setInitiated(true);
  }

  @Test
  void testCreateUser_initiated_userDoesNothing() {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    KeycloakClient spyClient = spy(client);

    User user = mock(User.class);
    when(user.isInitiated()).thenReturn(true);

    spyClient.createUser(user, "AAA");

    verify(spyClient, never()).enableClientDirectAccessGrants(any(), any());
    verify(spyClient, never()).createRealmRoles(any(), any());
    verify(spyClient, never()).setUserRealmRoles(any());
    verify(user, never()).setInitiated(true);
  }

  @Test
  void testDeleteUsersByPrefix() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    UserRepresentation u = new UserRepresentation();
    u.setUsername("auto-1");
    u.setId("123");

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.list()).thenReturn(List.of(u));

    UsersResource ur = mockUsers;

    when(mockRealm.users()).thenReturn(ur);

    client.deleteUsersByPrefix("r", "auto-");

    verify(ur).delete("123");
  }

  @Test
  void testGetUserByAttributes_found() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    Map<String, List<String>> attrs = Map.of("org", List.of("epam"));

    UserRepresentation rep = new UserRepresentation();
    rep.setId("aaa");
    rep.setEmail("mail@test.com");
    rep.setAttributes(attrs);

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.list()).thenReturn(List.of(rep));

    User user = client.getUserByAttributes("r", attrs);

    assertNotNull(user);
    assertEquals("aaa", user.getLogin());
  }

  @Test
  void testGetUserByAttributes_notFound() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    Map<String, List<String>> attrs = Map.of("org", List.of("epam"));

    UserRepresentation rep = new UserRepresentation();
    rep.setAttributes(Map.of("x", List.of("y")));

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.list()).thenReturn(List.of(rep));

    assertNull(client.getUserByAttributes("r", attrs));
  }

  @Test
  void testDeleteUserByAttributes() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    Map<String, List<String>> attrs = Map.of("org", List.of("epam"));

    UserRepresentation rep = new UserRepresentation();
    rep.setId("55");
    rep.setAttributes(attrs);

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.list()).thenReturn(List.of(rep));

    client.deleteUserByAttributes("r", attrs);

    verify(mockUsers).delete("55");
  }

  @Test
  void testDeleteAllUsersInRealm_usersExist_allDeleted() throws Exception {
    // Create instance without constructor
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    // --- mocks ---
    Keycloak mockKeycloak = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);

    // Inject keycloak field
    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKeycloak);

    // Mock realm + users()
    when(mockKeycloak.realm("test-realm")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);

    // Fake user list returned by keycloak.realm().users().list()
    UserRepresentation u1 = new UserRepresentation();
    u1.setId("id1");
    UserRepresentation u2 = new UserRepresentation();
    u2.setId("id2");

    List<UserRepresentation> list = List.of(u1, u2);
    when(mUsers.list()).thenReturn(list);

    // --- act ---
    client.deleteAllUsersInRealm("test-realm");

    // --- assert ---
    verify(mUsers).delete("id1");
    verify(mUsers).delete("id2");
  }

  @Test
  void testDeleteAllUsersInRealm_emptyList_nothingDeleted() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKeycloak = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKeycloak);

    when(mockKeycloak.realm("empty")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);

    when(mUsers.list()).thenReturn(Collections.emptyList());

    client.deleteAllUsersInRealm("empty");

    // verify delete() never called
    verify(mUsers, never()).delete(anyString());
  }

  @Test
  void testRemoveUserRealmRole_roleExists_removedAndAssigned() {
    // Create client instance bypassing constructor
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);
    KeycloakClient spyClient = spy(client);

    // User with roles
    List<String> roles = new ArrayList<>(List.of("r1", "target-role", "r2"));
    User user = mock(User.class);

    when(user.getRealm()).thenReturn("realmX");
    when(user.getLogin()).thenReturn("userX");
    when(user.getRealmRoles()).thenReturn(roles);

    // Mock dependent methods
    UserRepresentation mockUserRep = new UserRepresentation();
    doReturn(mockUserRep).when(spyClient).getKeyCloakUserByName("realmX", "userX");

    List<RoleRepresentation> mockRoleReps = List.of(new RoleRepresentation());
    doReturn(mockRoleReps).when(spyClient).getRealmRoleRepresentations("realmX", roles);

    doNothing().when(spyClient).assignRealmRoleToUser(user, mockUserRep, mockRoleReps);

    // Act
    spyClient.removeUserRealmRole(user, "target-role");

    // Assert
    assertEquals(List.of("r1", "r2"), roles);
    verify(user).setRealmRoles(roles);
    verify(spyClient).assignRealmRoleToUser(user, mockUserRep, mockRoleReps);
  }

  @Test
  void testRemoveUserRealmRole_roleNotExists_noChangesButAssignCalled() {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);
    KeycloakClient spyClient = spy(client);

    // Roles without target
    List<String> roles = new ArrayList<>(List.of("r1", "r2"));
    User user = mock(User.class);

    when(user.getRealm()).thenReturn("realmZ");
    when(user.getLogin()).thenReturn("userZ");
    when(user.getRealmRoles()).thenReturn(roles);

    UserRepresentation mockUserRep = new UserRepresentation();
    doReturn(mockUserRep).when(spyClient).getKeyCloakUserByName("realmZ", "userZ");

    List<RoleRepresentation> mockRoleReps = List.of(new RoleRepresentation());
    doReturn(mockRoleReps).when(spyClient).getRealmRoleRepresentations("realmZ", roles);

    doNothing().when(spyClient).assignRealmRoleToUser(user, mockUserRep, mockRoleReps);

    // Act
    spyClient.removeUserRealmRole(user, "missing-role");

    // Assert
    assertEquals(List.of("r1", "r2"), roles);
    verify(user).setRealmRoles(roles);
    verify(spyClient).assignRealmRoleToUser(user, mockUserRep, mockRoleReps);
  }

  @Test
  void testGetAllUsersFromRealm_listWithUsers() throws Exception {
    // Create uninitialized instance
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    // Mock Keycloak API
    Keycloak mockKeycloak = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKeycloak);

    // Fake Keycloak users
    UserRepresentation u1 = new UserRepresentation();
    u1.setId("ID-111");
    u1.setUsername("username-111");
    u1.setEmail("u1@mail.com");
    u1.setRealmRoles(List.of("role1", "role2"));
    u1.setAttributes(Map.of("a", List.of("1")));

    UserRepresentation u2 = new UserRepresentation();
    u2.setId("ID-222");
    u2.setUsername("username-222");
    u2.setEmail("u2@mail.com");
    u2.setRealmRoles(List.of("role2"));
    u2.setAttributes(Map.of("b", List.of("2")));

    when(mockKeycloak.realm("realmB")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.list()).thenReturn(List.of(u1, u2));

    // Act
    List<User> result = client.getAllUsersFromRealm("realmB");

    // Assert
    assertEquals(2, result.size());

    assertEquals("ID-111", result.get(0).getId());
    assertEquals("username-111", result.get(0).getLogin());
    assertEquals("u1@mail.com", result.get(0).getMail());
    assertEquals(List.of("role1", "role2"), result.get(0).getRealmRoles());
    assertEquals(Map.of("a", List.of("1")), result.get(0).getAttributes());

    assertEquals("ID-222", result.get(1).getId());
    assertEquals("username-222", result.get(1).getLogin());
    assertEquals("u2@mail.com", result.get(1).getMail());
    assertEquals(List.of("role2"), result.get(1).getRealmRoles());
    assertEquals(Map.of("b", List.of("2")), result.get(1).getAttributes());
  }

  // ==============================
  // ROLES
  // ==============================

  @Test
  void testGetRealmRolesForUser() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    UserResource ur = mock(UserResource.class);
    RoleMappingResource rm = mock(RoleMappingResource.class);
    RoleScopeResource sc = mock(RoleScopeResource.class);

    RoleRepresentation r = new RoleRepresentation();
    r.setName("role1");

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.get("uid")).thenReturn(ur);
    when(ur.roles()).thenReturn(rm);
    when(rm.realmLevel()).thenReturn(sc);
    when(sc.listAll()).thenReturn(List.of(r));

    List<String> roles = client.getRealmRolesForUser("r", "uid");

    assertEquals(List.of("role1"), roles);
  }

  @Test
  void testCreateRealmRole() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.roles()).thenReturn(mockRoles);
    when(mockRoles.list()).thenReturn(Collections.emptyList());

    client.createRealmRole("r", "x");

    verify(mockRoles).create(any(RoleRepresentation.class));
  }

  @Test
  void testCreateRealmRoles() throws Exception {
    KeycloakClient client = spy(newClientWithInjectedKc());

    doNothing().when(client).createRealmRole("r", "a");

    client.createRealmRoles("r", List.of("a"));

    verify(client).createRealmRole("r", "a");
  }

  @Test
  void testCreateRealmRoles_nullRoles_returnsImmediately() throws Exception {
    KeycloakClient client = spy(newClientWithInjectedKc());

    client.createRealmRoles("realm", null);

    // Verify createRealmRole is never called
    verify(client, never()).createRealmRole(anyString(), anyString());
  }

  @Test
  void testCreateRealmRoles_emptyRoles_returnsImmediately() throws Exception {
    KeycloakClient client = spy(newClientWithInjectedKc());

    client.createRealmRoles("realm", Collections.emptyList());

    // Verify createRealmRole is never called
    verify(client, never()).createRealmRole(anyString(), anyString());
  }

  @Test
  void testCreateRealmRole_clientErrorExceptionIsCaught() throws Exception {
    // --- Create KeycloakClient without running constructor ---
    var objenesis1 = new org.objenesis.ObjenesisStd();
    KeycloakClient client = objenesis1.newInstance(KeycloakClient.class);

    // --- Mock Keycloak chain ---
    Keycloak mockKeycloak = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    RolesResource mRoles = mock(RolesResource.class);
    RoleRepresentation existingRole = new RoleRepresentation();
    existingRole.setName("other-role");

    // Inject mocked keycloak into private field of client
    Field kf = KeycloakClient.class.getDeclaredField("keycloak");
    kf.setAccessible(true);
    kf.set(client, mockKeycloak);

    // roles().list() returns a list WITHOUT our role → triggers creation branch
    when(mockKeycloak.realm("test-realm")).thenReturn(mRealm);
    when(mRealm.roles()).thenReturn(mRoles);
    when(mRoles.list()).thenReturn(List.of(existingRole));

    // roles().create(...) should throw ClientErrorException → catch block triggers
    doThrow(new ClientErrorException("boom", 400))
        .when(mRoles)
        .create(any(RoleRepresentation.class));

    // --- Act ---
    assertDoesNotThrow(() -> client.createRealmRole("test-realm", "target-role"));

    // --- Verify correct behavior ---
    verify(mRoles).create(any(RoleRepresentation.class));
  }

  // ==============================
  // getRealmRoleRepresentations()
  // ==============================

  @Test
  void testGetRealmRoleRepresentations() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    RoleResource rr = mock(RoleResource.class);
    RoleRepresentation rep = new RoleRepresentation();
    rep.setName("A");

    when(mockKc.realm("r")).thenReturn(mockRealm);
    when(mockRealm.roles()).thenReturn(mockRoles);
    when(mockRoles.get("A")).thenReturn(rr);
    when(rr.toRepresentation()).thenReturn(rep);

    List<RoleRepresentation> out = client.getRealmRoleRepresentations("r", List.of("A"));

    assertEquals(1, out.size());
    assertEquals("A", out.get(0).getName());
  }

  @Test
  void testGetRealmRoleRepresentations_nullRealmName_returnsEmpty() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    List<RoleRepresentation> result = client.getRealmRoleRepresentations(null, List.of("role1"));

    assertTrue(result.isEmpty());
  }

  @Test
  void testGetRealmRoleRepresentations_emptyRealmName_returnsEmpty() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    List<RoleRepresentation> result = client.getRealmRoleRepresentations("", List.of("role1"));

    assertTrue(result.isEmpty());
  }

  @Test
  void testGetRealmRoleRepresentations_nullRoles_returnsEmpty() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    List<RoleRepresentation> result = client.getRealmRoleRepresentations("realm", null);

    assertTrue(result.isEmpty());
  }

  @Test
  void testGetRealmRoleRepresentations_emptyRoles_returnsEmpty() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    List<RoleRepresentation> result =
        client.getRealmRoleRepresentations("realm", Collections.emptyList());

    assertTrue(result.isEmpty());
  }

  // ==============================
  // assign/remove realm roles
  // ==============================

  @Test
  void testRemoveAssignedUserRealmRoles() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);
    UserResource mUserRes = mock(UserResource.class);
    RoleMappingResource mRoleMapping = mock(RoleMappingResource.class);
    RoleScopeResource mRealmLevel = mock(RoleScopeResource.class);
    RolesResource mRoles = mock(RolesResource.class);
    RoleResource mRoleRes = mock(RoleResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKC);

    KeycloakClient spyClient = spy(client);

    // Mock user search
    UserRepresentation kcUser = new UserRepresentation();
    kcUser.setId("user-id-123");
    kcUser.setUsername("testuser");

    when(mockKC.realm("realm1")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.search("testuser", true)).thenReturn(List.of(kcUser));

    // Mock role representations
    RoleRepresentation role1 = new RoleRepresentation("role1", "", false);
    when(mRealm.roles()).thenReturn(mRoles);
    when(mRoles.get("role1")).thenReturn(mRoleRes);
    when(mRoleRes.toRepresentation()).thenReturn(role1);

    // Mock role removal
    when(mUsers.get("user-id-123")).thenReturn(mUserRes);
    when(mUserRes.roles()).thenReturn(mRoleMapping);
    when(mRoleMapping.realmLevel()).thenReturn(mRealmLevel);
    doNothing().when(mRealmLevel).remove(anyList());

    // Mock isRoleAssignedForUser to return false (role removed)
    doReturn(false).when(spyClient).isRoleAssignedForUser(any(), any(), anyList());

    User user = User.builder().realm("realm1").login("testuser").build();

    // Mock Awaitility
    MockedStatic<Awaitility> awaitMock = mockStatic(Awaitility.class);
    ConditionFactory mockCond = mock(ConditionFactory.class, RETURNS_SELF);

    awaitMock.when(() -> Awaitility.await(anyString())).thenReturn(mockCond);

    doAnswer(
            inv -> {
              ThrowingRunnable r = inv.getArgument(0);
              r.run();
              return null;
            })
        .when(mockCond)
        .untilAsserted(any());

    // Act
    spyClient.removeAssignedUserRealmRoles(user, List.of("role1"));

    // Verify
    verify(spyClient).getKeyCloakUserByName("realm1", "testuser");
    verify(spyClient).getRealmRoleRepresentations("realm1", List.of("role1"));
    verify(mRealmLevel).remove(anyList());

    awaitMock.close();
  }

  @Test
  void testAssignRealmRoleToUser() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);
    UserResource mUserRes = mock(UserResource.class);
    RoleMappingResource mRoleMapping = mock(RoleMappingResource.class);
    RoleScopeResource mRealmLevel = mock(RoleScopeResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKC);

    KeycloakClient spyClient = spy(client);

    when(mockKC.realm("r1")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.get("111")).thenReturn(mUserRes);
    when(mUserRes.roles()).thenReturn(mRoleMapping);
    when(mRoleMapping.realmLevel()).thenReturn(mRealmLevel);

    doNothing().when(mRealmLevel).add(any());

    User user = mock(User.class);
    when(user.getRealm()).thenReturn("r1");

    UserRepresentation kcUser = new UserRepresentation();
    kcUser.setId("111");

    List<RoleRepresentation> roles = List.of(new RoleRepresentation("roleA", "", false));

    doReturn(true).when(spyClient).isRoleAssignedForUser(user, kcUser, roles);

    MockedStatic<Awaitility> awaitMock = mockStatic(Awaitility.class);
    ConditionFactory mockCond = mock(ConditionFactory.class, RETURNS_SELF);

    awaitMock.when(() -> Awaitility.await(anyString())).thenReturn(mockCond);

    doAnswer(
            inv -> {
              ThrowingRunnable r = inv.getArgument(0);
              r.run();
              return null;
            })
        .when(mockCond)
        .untilAsserted(any());

    spyClient.assignRealmRoleToUser(user, kcUser, roles);

    verify(mRealmLevel).add(roles);
    verify(spyClient).isRoleAssignedForUser(user, kcUser, roles);

    awaitMock.close();
  }

  @Test
  void testRemoveRealmRoleFromUser_roleExists_removed() throws Exception {

    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);
    UserResource mUserRes = mock(UserResource.class);
    RoleMappingResource mRoleMapping = mock(RoleMappingResource.class);
    RoleScopeResource mRealmLevel = mock(RoleScopeResource.class);
    RolesResource mRoles = mock(RolesResource.class);
    RoleResource mRoleRes = mock(RoleResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKC);

    // --- setup user ---
    UserRepresentation rep = new UserRepresentation();
    rep.setId("user-id");
    rep.setUsername("alex");

    when(mockKC.realm("realm1")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.search("alex", true)).thenReturn(List.of(rep));
    when(mUsers.get("user-id")).thenReturn(mUserRes);

    when(mUserRes.roles()).thenReturn(mRoleMapping);
    when(mRoleMapping.realmLevel()).thenReturn(mRealmLevel);

    // 🔥 mutable state
    List<RoleRepresentation> currentRoles = new ArrayList<>();
    RoleRepresentation citizenRole = new RoleRepresentation();
    citizenRole.setName("citizen");
    currentRoles.add(citizenRole);

    when(mRealmLevel.listAll()).thenAnswer(inv -> currentRoles);

    when(mRealm.roles()).thenReturn(mRoles);
    when(mRoles.get("citizen")).thenReturn(mRoleRes);
    when(mRoleRes.toRepresentation()).thenReturn(citizenRole);

    doAnswer(
            inv -> {
              currentRoles.removeIf(r -> r.getName().equals("citizen"));
              return null;
            })
        .when(mRealmLevel)
        .remove(anyList());

    MockedStatic<Awaitility> awaitMock = mockStatic(Awaitility.class);
    ConditionFactory mockCond = mock(ConditionFactory.class, RETURNS_SELF);
    awaitMock.when(() -> Awaitility.await(anyString())).thenReturn(mockCond);

    doAnswer(
            inv -> {
              ThrowingRunnable r = inv.getArgument(0);
              r.run();
              return null;
            })
        .when(mockCond)
        .untilAsserted(any());

    client.removeRealmRoleFromUser("realm1", "alex", "citizen");

    verify(mRealmLevel).remove(anyList());

    awaitMock.close();
  }

  @Test
  void testRemoveRealmRoleFromUser_roleNotExists_nothingHappens() throws Exception {

    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    UsersResource mUsers = mock(UsersResource.class);
    UserResource mUserRes = mock(UserResource.class);
    RoleMappingResource mRoleMapping = mock(RoleMappingResource.class);
    RoleScopeResource mRealmLevel = mock(RoleScopeResource.class);

    Field f = KeycloakClient.class.getDeclaredField("keycloak");
    f.setAccessible(true);
    f.set(client, mockKC);

    UserRepresentation rep = new UserRepresentation();
    rep.setId("user-id");

    when(mockKC.realm("realm1")).thenReturn(mRealm);
    when(mRealm.users()).thenReturn(mUsers);
    when(mUsers.search("alex", true)).thenReturn(List.of(rep));
    when(mUsers.get("user-id")).thenReturn(mUserRes);

    when(mUserRes.roles()).thenReturn(mRoleMapping);
    when(mRoleMapping.realmLevel()).thenReturn(mRealmLevel);

    // current roles WITHOUT target
    RoleRepresentation existing = new RoleRepresentation();
    existing.setName("admin");

    when(mRealmLevel.listAll()).thenReturn(List.of(existing));

    // Act
    client.removeRealmRoleFromUser("realm1", "alex", "citizen");

    // remove should NEVER be called
    verify(mRealmLevel, never()).remove(anyList());
  }

  @Test
  void testRemoveRealmRoleFromUser_userNotFound_throwsException() throws Exception {

    KeycloakClient client = newClientWithInjectedKc();

    when(mockKc.realm("realm1")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.search("missing", true)).thenReturn(Collections.emptyList());

    assertThrows(
        IllegalStateException.class,
        () -> client.removeRealmRoleFromUser("realm1", "missing", "citizen"));
  }

  // ==============================
  // initUserData / initCredentialData
  // ==============================

  @Test
  void testGetRequiredUser_found() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    UserRepresentation rep = new UserRepresentation();
    rep.setId("id1");
    rep.setUsername("alex");

    when(mockKc.realm("realm1")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.search("alex", true)).thenReturn(List.of(rep));

    UserRepresentation result = client.getRequiredUser("realm1", "alex");

    assertEquals("alex", result.getUsername());
  }

  @Test
  void testGetRequiredUser_notFound_throwsException() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    when(mockKc.realm("realm1")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.search("missing", true)).thenReturn(Collections.emptyList());

    assertThrows(IllegalStateException.class, () -> client.getRequiredUser("realm1", "missing"));
  }

  @Test
  void testInitUserData() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    User u =
        User.builder()
            .login("me")
            .mail(null)
            .attributes(Map.of("x", List.of("y")))
            .groups(List.of("g"))
            .build();

    Method m = KeycloakClient.class.getDeclaredMethod("initUserData", User.class);
    m.setAccessible(true);

    UserRepresentation rep = (UserRepresentation) m.invoke(client, u);

    assertEquals("me", rep.getUsername());
    assertEquals("me@epam.com", rep.getEmail());
    assertEquals(List.of("g"), rep.getGroups());
  }

  @Test
  void testInitCredentialData() throws Exception {
    KeycloakClient client = newClientWithInjectedKc();

    User u = User.builder().password(generateTestPassword()).build();

    Method m = KeycloakClient.class.getDeclaredMethod("initCredentialData", User.class);
    m.setAccessible(true);

    CredentialRepresentation c = (CredentialRepresentation) m.invoke(client, u);

    assertTrue(c.getValue().contains("test-"));
    assertEquals("password", c.getType());
    assertFalse(c.isTemporary());
  }

  // ==============================
  // EnableDirectAccess
  // ==============================

  @Test
  void testEnableDirectAccess_nullClientId_returnsImmediately() {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);
    KeycloakClient spyClient = spy(client);

    // nothing should happen
    spyClient.enableClientDirectAccessGrants("realmX", null);

    // no calls to any internal methods
    verify(spyClient, never()).getClientRepresentation(any(), any());
  }

  @Test
  void testEnableDirectAccess_noClientRepresentations_noUpdates() {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);
    KeycloakClient spyClient = spy(client);

    // mock getClientRepresentation → empty list
    doReturn(Collections.emptyList()).when(spyClient).getClientRepresentation("realmX", "clientX");

    spyClient.enableClientDirectAccessGrants("realmX", "clientX");

    verify(spyClient).getClientRepresentation("realmX", "clientX");
  }

  @Test
  void testEnableDirectAccess_alreadyEnabled_skipsUpdate() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    // inject fake keycloak
    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    ClientsResource mClients = mock(ClientsResource.class);
    ClientResource mockClientRes = mock(ClientResource.class);

    Field field = KeycloakClient.class.getDeclaredField("keycloak");
    field.setAccessible(true);
    field.set(client, mockKC);

    // build representations
    ClientRepresentation rep = new ClientRepresentation();
    rep.setId("id1");
    rep.setDirectAccessGrantsEnabled(true);

    KeycloakClient spyClient = spy(client);

    doReturn(List.of(rep)).when(spyClient).getClientRepresentation("realmX", "clientY");

    when(mockKC.realm("realmX")).thenReturn(mRealm);
    when(mRealm.clients()).thenReturn(mClients);
    when(mClients.get("id1")).thenReturn(mockClientRes);

    spyClient.enableClientDirectAccessGrants("realmX", "clientY");

    // verify update is NOT called
    verify(mockClientRes, never()).update(any());
  }

  @Test
  void testEnableDirectAccess_disabled_updatesSuccessfully() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    ClientsResource mClients = mock(ClientsResource.class);
    ClientResource mockClientRes = mock(ClientResource.class);

    Field field = KeycloakClient.class.getDeclaredField("keycloak");
    field.setAccessible(true);
    field.set(client, mockKC);

    ClientRepresentation rep = new ClientRepresentation();
    rep.setId("id2");
    rep.setDirectAccessGrantsEnabled(false);

    KeycloakClient spyClient = spy(client);
    doReturn(List.of(rep)).when(spyClient).getClientRepresentation("realmA", "clientA");

    when(mockKC.realm("realmA")).thenReturn(mRealm);
    when(mRealm.clients()).thenReturn(mClients);
    when(mClients.get("id2")).thenReturn(mockClientRes);

    spyClient.enableClientDirectAccessGrants("realmA", "clientA");

    assertTrue(rep.isDirectAccessGrantsEnabled());
    verify(mockClientRes).update(rep);
  }

  @Test
  void testEnableDirectAccess_updateThrows_ClientErrorException_caught() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    ClientsResource mClients = mock(ClientsResource.class);
    ClientResource mockClientRes = mock(ClientResource.class);

    Field field = KeycloakClient.class.getDeclaredField("keycloak");
    field.setAccessible(true);
    field.set(client, mockKC);

    ClientRepresentation rep = new ClientRepresentation();
    rep.setId("id3");
    rep.setDirectAccessGrantsEnabled(false);

    KeycloakClient spyClient = spy(client);

    doReturn(List.of(rep)).when(spyClient).getClientRepresentation("realmB", "clientB");

    when(mockKC.realm("realmB")).thenReturn(mRealm);
    when(mRealm.clients()).thenReturn(mClients);
    when(mClients.get("id3")).thenReturn(mockClientRes);

    doThrow(new ClientErrorException("fail", 400)).when(mockClientRes).update(any());

    // Act — should NOT throw
    spyClient.enableClientDirectAccessGrants("realmB", "clientB");

    // verify update was attempted
    verify(mockClientRes).update(rep);
  }

  @Test
  void testEnableDirectAccess_updateThrows_ServerErrorException_caught() throws Exception {
    var obj = new ObjenesisStd();
    KeycloakClient client = obj.newInstance(KeycloakClient.class);

    Keycloak mockKC = mock(Keycloak.class);
    RealmResource mRealm = mock(RealmResource.class);
    ClientsResource mClients = mock(ClientsResource.class);
    ClientResource mockClientRes = mock(ClientResource.class);

    Field field = KeycloakClient.class.getDeclaredField("keycloak");
    field.setAccessible(true);
    field.set(client, mockKC);

    ClientRepresentation rep = new ClientRepresentation();
    rep.setId("id4");
    rep.setDirectAccessGrantsEnabled(false);

    KeycloakClient spyClient = spy(client);

    doReturn(List.of(rep)).when(spyClient).getClientRepresentation("realmC", "clientC");

    when(mockKC.realm("realmC")).thenReturn(mRealm);
    when(mRealm.clients()).thenReturn(mClients);
    when(mClients.get("id4")).thenReturn(mockClientRes);

    doThrow(new ServerErrorException("boom", Response.Status.INTERNAL_SERVER_ERROR))
        .when(mockClientRes)
        .update(any());

    spyClient.enableClientDirectAccessGrants("realmC", "clientC");

    verify(mockClientRes).update(rep);
  }

  // ==============================
  // setPassword()
  // ==============================

  @Test
  void testSetPassword_success() throws Exception {

    KeycloakClient client = newClientWithInjectedKc();

    // mocks
    UserResource userResource = mock(UserResource.class);

    when(mockKc.realm("realm1")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.get("user-123")).thenReturn(userResource);

    // act
    client.setPassword("realm1", "user-123", "Secret123!");

    // assert
    verify(userResource)
        .resetPassword(
            argThat(
                credential ->
                    credential.getType().equals(CredentialRepresentation.PASSWORD)
                        && credential.getValue().equals("Secret123!")
                        && !credential.isTemporary()));
  }

  @Test
  void testSetPassword_multipleCalls_eachTimeCallsReset() throws Exception {

    KeycloakClient client = newClientWithInjectedKc();

    UserResource userResource = mock(UserResource.class);

    when(mockKc.realm("realmX")).thenReturn(mockRealm);
    when(mockRealm.users()).thenReturn(mockUsers);
    when(mockUsers.get("id-999")).thenReturn(userResource);

    client.setPassword("realmX", "id-999", "pass1");
    client.setPassword("realmX", "id-999", "pass2");

    verify(userResource, times(2)).resetPassword(any());
  }

  private String generateTestPassword() {
    return "test-" + System.currentTimeMillis();
  }
}
