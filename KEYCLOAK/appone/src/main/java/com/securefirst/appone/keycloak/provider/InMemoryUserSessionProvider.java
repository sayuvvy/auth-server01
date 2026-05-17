package com.securefirst.appone.keycloak.provider;

import org.keycloak.models.AuthenticatedClientSessionModel;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.models.UserSessionProvider;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class InMemoryUserSessionProvider implements UserSessionProvider {

    private final KeycloakSession keycloakSession;
    // Static so sessions survive across multiple KeycloakSession instances (i.e. across HTTP requests)
    private static final Map<String, UserSessionModel> sessions = new ConcurrentHashMap<>();

    public InMemoryUserSessionProvider(KeycloakSession keycloakSession) {
        this.keycloakSession = keycloakSession;
    }

    @Override
    public KeycloakSession getKeycloakSession() {
        return keycloakSession;
    }

    @Override
    public AuthenticatedClientSessionModel createClientSession(RealmModel realm, ClientModel client, UserSessionModel userSession) {
        InMemoryAuthenticatedClientSession cs = new InMemoryAuthenticatedClientSession(realm, client, userSession);
        if (userSession instanceof InMemoryUserSession) {
            ((InMemoryUserSession) userSession).addClientSession(cs);
        }
        return cs;
    }

    @Override
    public AuthenticatedClientSessionModel getClientSession(UserSessionModel userSession, ClientModel client, String clientSessionId, boolean offline) {
        if (userSession == null || client == null) return null;
        return userSession.getAuthenticatedClientSessions().get(client.getId());
    }

    @Override
    public UserSessionModel createUserSession(String id, RealmModel realm, UserModel user,
                                              String loginUsername, String ipAddress,
                                              String authMethod, boolean rememberMe,
                                              String brokerSessionId, String brokerUserId,
                                              UserSessionModel.SessionPersistenceState persistenceState) {
        String sessionId = id != null ? id : UUID.randomUUID().toString();
        InMemoryUserSession session = new InMemoryUserSession(sessionId, realm, user, loginUsername,
                ipAddress, authMethod, rememberMe, brokerSessionId, brokerUserId, persistenceState);
        sessions.put(sessionId, session);
        return session;
    }

    @Override
    public UserSessionModel getUserSession(RealmModel realm, String id) {
        UserSessionModel s = sessions.get(id);
        if (s instanceof InMemoryUserSession ims) {
            ims.refreshWith(keycloakSession);
        }
        return s;
    }

    @Override
    public Stream<UserSessionModel> getUserSessionsStream(RealmModel realm, UserModel user) {
        return sessions.values().stream()
                .filter(s -> user.getId().equals(s.getUser() != null ? s.getUser().getId() : null))
                .peek(s -> { if (s instanceof InMemoryUserSession ims) ims.refreshWith(keycloakSession); });
    }

    @Override
    public Stream<UserSessionModel> getUserSessionsStream(RealmModel realm, ClientModel client) {
        return sessions.values().stream()
                .peek(s -> { if (s instanceof InMemoryUserSession ims) ims.refreshWith(keycloakSession); })
                .filter(s -> s.getAuthenticatedClientSessions().containsKey(client.getId()));
    }

    @Override
    public Stream<UserSessionModel> getUserSessionsStream(RealmModel realm, ClientModel client, Integer firstResult, Integer maxResults) {
        Stream<UserSessionModel> stream = getUserSessionsStream(realm, client);
        if (firstResult != null && firstResult > 0) stream = stream.skip(firstResult);
        if (maxResults != null && maxResults >= 0) stream = stream.limit(maxResults);
        return stream;
    }

    @Override
    public Stream<UserSessionModel> getUserSessionByBrokerUserIdStream(RealmModel realm, String brokerUserId) {
        return sessions.values().stream().filter(s -> brokerUserId.equals(s.getBrokerUserId()));
    }

    @Override
    public UserSessionModel getUserSessionByBrokerSessionId(RealmModel realm, String brokerSessionId) {
        return sessions.values().stream().filter(s -> brokerSessionId.equals(s.getBrokerSessionId())).findFirst().orElse(null);
    }

    @Override
    public UserSessionModel getUserSessionWithPredicate(RealmModel realm, String id, boolean offline, Predicate<UserSessionModel> predicate) {
        UserSessionModel s = sessions.get(id);
        if (s instanceof InMemoryUserSession ims) ims.refreshWith(keycloakSession);
        return (s != null && predicate.test(s)) ? s : null;
    }

    @Override
    public long getActiveUserSessions(RealmModel realm, ClientModel client) {
        return getUserSessionsStream(realm, client).count();
    }

    @Override
    public Map<String, Long> getActiveClientSessionStats(RealmModel realm, boolean offline) {
        return new java.util.HashMap<>();
    }

    @Override
    public void removeUserSession(RealmModel realm, UserSessionModel session) {
        sessions.remove(session.getId());
    }

    @Override
    public void removeUserSessions(RealmModel realm, UserModel user) {
        sessions.entrySet().removeIf(e -> user.getId().equals(e.getValue().getUser().getId()));
    }

    @Override
    public void removeAllExpired() {
        sessions.clear();
    }

    @Override
    public void removeExpired(RealmModel realm) {
        sessions.entrySet().removeIf(e -> realm.getId().equals(e.getValue().getRealm().getId()));
    }

    @Override
    public void removeUserSessions(RealmModel realm) {
        sessions.entrySet().removeIf(e -> realm.getId().equals(e.getValue().getRealm().getId()));
    }

    @Override
    public void onRealmRemoved(RealmModel realm) {
        removeUserSessions(realm);
    }

    @Override
    public void onClientRemoved(RealmModel realm, ClientModel client) {
        // no-op
    }

    @Override
    public UserSessionModel createOfflineUserSession(UserSessionModel userSession) {
        return userSession;
    }

    @Override
    public UserSessionModel getOfflineUserSession(RealmModel realm, String userSessionId) {
        return null;
    }

    @Override
    public void removeOfflineUserSession(RealmModel realm, UserSessionModel userSession) {
        // no-op
    }

    @Override
    public AuthenticatedClientSessionModel createOfflineClientSession(AuthenticatedClientSessionModel clientSession, UserSessionModel offlineUserSession) {
        return clientSession;
    }

    @Override
    public Stream<UserSessionModel> getOfflineUserSessionsStream(RealmModel realm, UserModel user) {
        return Stream.empty();
    }

    @Override
    @Deprecated
    public UserSessionModel getOfflineUserSessionByBrokerSessionId(RealmModel realm, String brokerSessionId) {
        return null;
    }

    @Override
    public Stream<UserSessionModel> getOfflineUserSessionByBrokerUserIdStream(RealmModel realm, String brokerUserId) {
        return Stream.empty();
    }

    @Override
    public long getOfflineSessionsCount(RealmModel realm, ClientModel client) {
        return 0;
    }

    @Override
    public Stream<UserSessionModel> getOfflineUserSessionsStream(RealmModel realm, ClientModel client, Integer firstResult, Integer maxResults) {
        return Stream.empty();
    }

    @Override
    public void importUserSessions(Collection<UserSessionModel> persistentUserSessions, boolean offline) {
        // no-op
    }

    @Override
    public int getStartupTime(RealmModel realm) {
        return (int) (System.currentTimeMillis() / 1000);
    }

    @Override
    public void close() {
        // no-op
    }
}
