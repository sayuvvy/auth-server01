package com.securefirst.appone.keycloak.provider;

import org.keycloak.common.util.Time;
import org.keycloak.models.AuthenticatedClientSessionModel;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserSessionModel;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class InMemoryAuthenticatedClientSession implements AuthenticatedClientSessionModel {

    private final String id;
    // String IDs — safe to hold across JPA transactions
    private final String realmId;
    private final String clientId;
    // Transient cache — refreshed per-request via refreshWith()
    private transient RealmModel realm;
    private transient ClientModel client;
    private UserSessionModel userSession;
    private String redirectUri;
    private String action;
    private String protocol;
    private int timestamp;
    private String currentRefreshToken;
    private int currentRefreshTokenUseCount;
    private final Map<String, String> notes = new HashMap<>();

    public InMemoryAuthenticatedClientSession(RealmModel realm, ClientModel client, UserSessionModel userSession) {
        this.id = UUID.randomUUID().toString();
        this.realmId  = realm  != null ? realm.getId()  : null;
        this.clientId = client != null ? client.getId() : null;
        this.realm  = realm;
        this.client = client;
        this.userSession = userSession;
        this.timestamp = Time.currentTime();
        this.notes.put(STARTED_AT_NOTE, String.valueOf(timestamp));
        if (userSession != null) {
            this.notes.put(USER_SESSION_STARTED_AT_NOTE, String.valueOf(userSession.getStarted()));
            this.notes.put(USER_SESSION_REMEMBER_ME_NOTE, String.valueOf(userSession.isRememberMe()));
        }
    }

    /**
     * Re-hydrates the ClientModel (and RealmModel) from the current request's
     * JPA session. Must be called on every request to prevent stale proxy errors.
     */
    public void refreshWith(KeycloakSession kcSession, RealmModel freshRealm) {
        if (freshRealm != null) {
            this.realm = freshRealm;
        } else if (realmId != null) {
            this.realm = kcSession.realms().getRealm(realmId);
        }
        if (this.realm != null && clientId != null) {
            this.client = this.realm.getClientById(clientId);
        }
    }

    @Override public String getId() { return id; }
    @Override public int getTimestamp() { return timestamp; }
    @Override public void setTimestamp(int timestamp) { this.timestamp = timestamp; }

    @Override
    public void detachFromUserSession() {
        if (userSession instanceof InMemoryUserSession) {
            ((InMemoryUserSession) userSession).removeAuthenticatedClientSessions(
                    Collections.singleton(client.getId()));
        }
        this.userSession = null;
    }

    @Override public UserSessionModel getUserSession() { return userSession; }

    @Override public String getCurrentRefreshToken() { return currentRefreshToken; }
    @Override public void setCurrentRefreshToken(String t) { this.currentRefreshToken = t; }
    @Override public int getCurrentRefreshTokenUseCount() { return currentRefreshTokenUseCount; }
    @Override public void setCurrentRefreshTokenUseCount(int count) { this.currentRefreshTokenUseCount = count; }

    @Override public String getNote(String name) { return name == null ? null : notes.get(name); }
    @Override public void setNote(String name, String value) { if (name != null && value != null) notes.put(name, value); }
    @Override public void removeNote(String name) { if (name != null) notes.remove(name); }
    @Override public Map<String, String> getNotes() { return Collections.unmodifiableMap(notes); }

    // CommonClientSessionModel
    @Override public String getRedirectUri() { return redirectUri; }
    @Override public void setRedirectUri(String uri) { this.redirectUri = uri; }
    @Override public RealmModel getRealm() { return realm; }
    @Override public ClientModel getClient() { return client; }
    @Override public String getAction() { return action; }
    @Override public void setAction(String action) { this.action = action; }
    @Override public String getProtocol() { return protocol; }
    @Override public void setProtocol(String method) { this.protocol = method; }
}
