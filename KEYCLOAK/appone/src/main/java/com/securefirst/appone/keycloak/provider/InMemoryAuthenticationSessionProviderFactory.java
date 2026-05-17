package com.securefirst.appone.keycloak.provider;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.sessions.AuthenticationSessionProvider;
import org.keycloak.sessions.AuthenticationSessionProviderFactory;

public class InMemoryAuthenticationSessionProviderFactory
        implements AuthenticationSessionProviderFactory<AuthenticationSessionProvider> {

    public static final String PROVIDER_ID = "infinispan"; // use standard ID so Keycloak picks it up

    @Override
    public AuthenticationSessionProvider create(KeycloakSession session) {
        return new InMemoryAuthenticationSessionProvider();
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
