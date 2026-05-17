package com.securefirst.appone.keycloak.provider;

import org.keycloak.models.ClientModel;
import org.keycloak.models.RealmModel;
import org.keycloak.sessions.AuthenticationSessionCompoundId;
import org.keycloak.sessions.AuthenticationSessionProvider;
import org.keycloak.sessions.RootAuthenticationSessionModel;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryAuthenticationSessionProvider implements AuthenticationSessionProvider {

    // Static so sessions survive across multiple KeycloakSession instances (i.e. across HTTP requests)
    private static final Map<String, RootAuthenticationSessionModel> sessions = new ConcurrentHashMap<>();

    @Override
    public RootAuthenticationSessionModel createRootAuthenticationSession(RealmModel realm) {
        return createRootAuthenticationSession(realm, UUID.randomUUID().toString());
    }

    @Override
    public RootAuthenticationSessionModel createRootAuthenticationSession(RealmModel realm, String id) {
        String sessionId = id != null ? id : UUID.randomUUID().toString();
        InMemoryRootAuthenticationSession session = new InMemoryRootAuthenticationSession(sessionId, realm);
        sessions.put(sessionId, session);
        return session;
    }

    @Override
    public RootAuthenticationSessionModel getRootAuthenticationSession(RealmModel realm, String authenticationSessionId) {
        InMemoryRootAuthenticationSession session =
                (InMemoryRootAuthenticationSession) sessions.get(authenticationSessionId);
        if (session != null) {
            // Always refresh the realm reference so the current request's JPA EntityManager is used
            session.setRealm(realm);
        }
        return session;
    }

    @Override
    public void removeRootAuthenticationSession(RealmModel realm, RootAuthenticationSessionModel authenticationSession) {
        sessions.remove(authenticationSession.getId());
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
    public void onRealmRemoved(RealmModel realm) {
        sessions.entrySet().removeIf(e -> realm.getId().equals(e.getValue().getRealm().getId()));
    }

    @Override
    public void onClientRemoved(RealmModel realm, ClientModel client) {
        // no-op for in-memory
    }

    @Override
    public void updateNonlocalSessionAuthNotes(AuthenticationSessionCompoundId compoundId, Map<String, String> authNotesFragment) {
        if (compoundId == null) return;
        RootAuthenticationSessionModel root = sessions.get(compoundId.getRootSessionId());
        if (root != null) {
            var authSession = root.getAuthenticationSession(null, compoundId.getTabId());
            if (authSession != null) {
                authNotesFragment.forEach((k, v) -> {
                    if (v == null) authSession.removeAuthNote(k);
                    else authSession.setAuthNote(k, v);
                });
            }
        }
    }

    @Override
    public void close() {
        // Do NOT clear the static store — sessions must survive across requests.
    }
}
