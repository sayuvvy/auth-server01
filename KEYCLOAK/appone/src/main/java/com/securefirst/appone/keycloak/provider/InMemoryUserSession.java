package com.securefirst.appone.keycloak.provider;

import org.keycloak.models.AuthenticatedClientSessionModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * In-memory UserSessionModel that stores string IDs for JPA-backed entities
 * (realmId, userId) so they can be re-resolved via a fresh KeycloakSession on
 * every request — avoiding "Session/EntityManager is closed" errors.
 */
public class InMemoryUserSession implements UserSessionModel {

    private final String id;
    // String IDs — JPA-safe across requests
    private String realmId;
    private String userId;
    // Transient cache — refreshed per-request via refreshWith()
    private transient RealmModel realm;
    private transient UserModel user;
    private final String loginUsername;
    private final String ipAddress;
    private final String authMethod;
    private final boolean rememberMe;
    private final String brokerSessionId;
    private final String brokerUserId;
    private final int started;
    private int lastSessionRefresh;
    private State state = State.LOGGED_IN;
    private final SessionPersistenceState persistenceState;
    private final Map<String, String> notes = new HashMap<>();
    private final Map<String, AuthenticatedClientSessionModel> clientSessions = new HashMap<>();

    public InMemoryUserSession(String id, RealmModel realm, UserModel user,
                               String loginUsername, String ipAddress, String authMethod,
                               boolean rememberMe, String brokerSessionId, String brokerUserId,
                               SessionPersistenceState persistenceState) {
        this.id = id;
        this.realmId = realm != null ? realm.getId() : null;
        this.userId  = user  != null ? user.getId()  : null;
        this.realm = realm;
        this.user  = user;
        this.loginUsername = loginUsername;
        this.ipAddress = ipAddress;
        this.authMethod = authMethod;
        this.rememberMe = rememberMe;
        this.brokerSessionId = brokerSessionId;
        this.brokerUserId = brokerUserId;
        this.persistenceState = persistenceState;
        this.started = (int) (System.currentTimeMillis() / 1000);
        this.lastSessionRefresh = this.started;
    }

    public void addClientSession(AuthenticatedClientSessionModel clientSession) {
        clientSessions.put(clientSession.getClient().getId(), clientSession);
    }

    /**
     * Re-hydrates JPA-backed realm, user, and all client sessions from the current
     * request's KeycloakSession. Must be called whenever this session is retrieved
     * from the static map to avoid "EntityManager is closed" errors.
     */
    public void refreshWith(KeycloakSession kcSession) {
        if (realmId != null) {
            this.realm = kcSession.realms().getRealm(realmId);
        }
        if (this.realm != null && userId != null) {
            this.user = kcSession.users().getUserById(this.realm, userId);
        }
        clientSessions.values().forEach(cs -> {
            if (cs instanceof InMemoryAuthenticatedClientSession ics) {
                ics.refreshWith(kcSession, this.realm);
            }
        });
    }

    @Override public String getId() { return id; }
    @Override public RealmModel getRealm() { return realm; }
    @Override public String getBrokerSessionId() { return brokerSessionId; }
    @Override public String getBrokerUserId() { return brokerUserId; }
    @Override public UserModel getUser() { return user; }
    @Override public String getLoginUsername() { return loginUsername; }
    @Override public String getIpAddress() { return ipAddress; }
    @Override public String getAuthMethod() { return authMethod; }
    @Override public boolean isRememberMe() { return rememberMe; }
    @Override public int getStarted() { return started; }
    @Override public int getLastSessionRefresh() { return lastSessionRefresh; }
    @Override public void setLastSessionRefresh(int seconds) { this.lastSessionRefresh = seconds; }
    @Override public boolean isOffline() { return false; }

    @Override
    public Map<String, AuthenticatedClientSessionModel> getAuthenticatedClientSessions() {
        return Collections.unmodifiableMap(clientSessions);
    }

    @Override
    public void removeAuthenticatedClientSessions(Collection<String> removedClientUUIDS) {
        removedClientUUIDS.forEach(clientSessions::remove);
    }

    @Override public String getNote(String name) { return name == null ? null : notes.get(name); }
    @Override public void setNote(String name, String value) { if (name != null && value != null) notes.put(name, value); }
    @Override public void removeNote(String name) { if (name != null) notes.remove(name); }
    @Override public Map<String, String> getNotes() { return Collections.unmodifiableMap(notes); }

    @Override public State getState() { return state; }
    @Override public void setState(State state) { this.state = state; }

    @Override
    public SessionPersistenceState getPersistenceState() { return persistenceState; }

    @Override
    public void restartSession(RealmModel realm, UserModel user, String loginUsername,
                               String ipAddress, String authMethod, boolean rememberMe,
                               String brokerSessionId, String brokerUserId) {
        this.realm   = realm;
        this.realmId = realm != null ? realm.getId() : null;
        this.user    = user;
        this.userId  = user  != null ? user.getId()  : null;
        notes.clear();
        clientSessions.clear();
        this.state = State.LOGGED_IN;
    }
}
