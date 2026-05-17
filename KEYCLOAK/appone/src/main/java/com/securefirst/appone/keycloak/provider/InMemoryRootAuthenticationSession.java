package com.securefirst.appone.keycloak.provider;

import org.keycloak.models.ClientModel;
import org.keycloak.models.RealmModel;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.keycloak.sessions.RootAuthenticationSessionModel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class InMemoryRootAuthenticationSession implements RootAuthenticationSessionModel {

    private final String id;
    private RealmModel realm;
    private int timestamp;
    private final Map<String, AuthenticationSessionModel> authSessions = new HashMap<>();

    public InMemoryRootAuthenticationSession(String id, RealmModel realm) {
        this.id = id;
        this.realm = realm;
        this.timestamp = (int) (System.currentTimeMillis() / 1000);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public RealmModel getRealm() {
        return realm;
    }

    public void setRealm(RealmModel realm) {
        this.realm = realm;
    }

    @Override
    public int getTimestamp() {
        return timestamp;
    }

    @Override
    public void setTimestamp(int timestamp) {
        this.timestamp = timestamp;
    }

    @Override
    public Map<String, AuthenticationSessionModel> getAuthenticationSessions() {
        return authSessions;
    }

    @Override
    public AuthenticationSessionModel getAuthenticationSession(ClientModel client, String tabId) {
        if (tabId == null) return null;
        InMemoryAuthenticationSession session = (InMemoryAuthenticationSession) authSessions.get(tabId);
        if (session != null && client != null) {
            // Refresh the client reference so JPA-backed model stays valid across requests
            session.refreshClient(client);
        }
        return session;
    }

    @Override
    public AuthenticationSessionModel createAuthenticationSession(ClientModel client) {
        String tabId = UUID.randomUUID().toString().substring(0, 8);
        InMemoryAuthenticationSession session = new InMemoryAuthenticationSession(this, client, tabId);
        authSessions.put(tabId, session);
        return session;
    }

    @Override
    public void removeAuthenticationSessionByTabId(String tabId) {
        authSessions.remove(tabId);
        // if empty, the provider will handle removal
    }

    @Override
    public void restartSession(RealmModel realm) {
        this.realm = realm;
        authSessions.clear();
        this.timestamp = (int) (System.currentTimeMillis() / 1000);
    }
}
