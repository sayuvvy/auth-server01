package com.securefirst.appone.keycloak.provider;

import org.keycloak.models.ClientModel;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.keycloak.sessions.RootAuthenticationSessionModel;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class InMemoryAuthenticationSession implements AuthenticationSessionModel {

    private final RootAuthenticationSessionModel parentSession;
    private ClientModel client;
    private final String tabId;

    private String redirectUri;
    private String action;
    private String protocol;
    private UserModel authenticatedUser;

    private final Map<String, ExecutionStatus> executionStatus = new HashMap<>();
    private final Set<String> requiredActions = new HashSet<>();
    private final Map<String, String> userSessionNotes = new HashMap<>();
    private final Map<String, String> authNotes = new HashMap<>();
    private final Map<String, String> clientNotes = new HashMap<>();
    private Set<String> clientScopes = new HashSet<>();

    public InMemoryAuthenticationSession(RootAuthenticationSessionModel parentSession, ClientModel client, String tabId) {
        this.parentSession = parentSession;
        this.client = client;
        this.tabId = tabId;
    }

    // --- CommonClientSessionModel ---

    @Override
    public String getRedirectUri() { return redirectUri; }
    @Override
    public void setRedirectUri(String uri) { this.redirectUri = uri; }

    @Override
    public RealmModel getRealm() { return parentSession.getRealm(); }
    @Override
    public ClientModel getClient() { return client; }

    /** Refresh client reference to a live JPA-backed model from the current request's session. */
    public void refreshClient(ClientModel freshClient) {
        this.client = freshClient;
    }

    @Override
    public String getAction() { return action; }
    @Override
    public void setAction(String action) { this.action = action; }

    @Override
    public String getProtocol() { return protocol; }
    @Override
    public void setProtocol(String method) { this.protocol = method; }

    // --- AuthenticationSessionModel ---

    @Override
    public String getTabId() { return tabId; }

    @Override
    public RootAuthenticationSessionModel getParentSession() { return parentSession; }

    @Override
    public Map<String, ExecutionStatus> getExecutionStatus() { return executionStatus; }

    @Override
    public void setExecutionStatus(String authenticator, ExecutionStatus status) {
        executionStatus.put(authenticator, status);
    }

    @Override
    public void clearExecutionStatus() { executionStatus.clear(); }

    @Override
    public UserModel getAuthenticatedUser() { return authenticatedUser; }

    @Override
    public void setAuthenticatedUser(UserModel user) { this.authenticatedUser = user; }

    @Override
    public Set<String> getRequiredActions() { return requiredActions; }

    @Override
    public void addRequiredAction(String action) { requiredActions.add(action); }

    @Override
    public void removeRequiredAction(String action) { requiredActions.remove(action); }

    @Override
    public void addRequiredAction(UserModel.RequiredAction action) { requiredActions.add(action.name()); }

    @Override
    public void removeRequiredAction(UserModel.RequiredAction action) { requiredActions.remove(action.name()); }

    @Override
    public void setUserSessionNote(String name, String value) {
        if (name != null && value != null) userSessionNotes.put(name, value);
    }

    @Override
    public Map<String, String> getUserSessionNotes() { return Collections.unmodifiableMap(userSessionNotes); }

    @Override
    public void clearUserSessionNotes() { userSessionNotes.clear(); }

    @Override
    public String getAuthNote(String name) { return name == null ? null : authNotes.get(name); }

    @Override
    public void setAuthNote(String name, String value) {
        if (name != null && value != null) authNotes.put(name, value);
    }

    @Override
    public void removeAuthNote(String name) { if (name != null) authNotes.remove(name); }

    @Override
    public void clearAuthNotes() { authNotes.clear(); }

    @Override
    public String getClientNote(String name) { return name == null ? null : clientNotes.get(name); }

    @Override
    public void setClientNote(String name, String value) {
        if (name != null && value != null) clientNotes.put(name, value);
    }

    @Override
    public void removeClientNote(String name) { if (name != null) clientNotes.remove(name); }

    @Override
    public Map<String, String> getClientNotes() { return Collections.unmodifiableMap(clientNotes); }

    @Override
    public void clearClientNotes() { clientNotes.clear(); }

    @Override
    public Set<String> getClientScopes() { return clientScopes; }

    @Override
    public void setClientScopes(Set<String> clientScopes) { this.clientScopes = clientScopes; }
}
