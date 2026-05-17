package com.securefirst.appone.keycloak.provider;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.UserSessionProvider;
import org.keycloak.models.UserSessionProviderFactory;

public class InMemoryUserSessionProviderFactory
        implements UserSessionProviderFactory<UserSessionProvider> {

    public static final String PROVIDER_ID = "infinispan";

    @Override
    public UserSessionProvider create(KeycloakSession session) {
        return new InMemoryUserSessionProvider(session);
    }

    @Override
    public void loadPersistentSessions(KeycloakSessionFactory sessionFactory, int maxErrors, int sessionsPerSegment) {
        // no-op
    }

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public void close() {
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
