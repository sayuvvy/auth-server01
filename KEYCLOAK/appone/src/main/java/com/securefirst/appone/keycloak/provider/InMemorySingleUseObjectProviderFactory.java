package com.securefirst.appone.keycloak.provider;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.SingleUseObjectProvider;
import org.keycloak.models.SingleUseObjectProviderFactory;

/**
 * Factory for {@link InMemorySingleUseObjectProvider}.
 * Registered as "infinispan" — the provider ID Keycloak resolves by default.
 */
public class InMemorySingleUseObjectProviderFactory
        implements SingleUseObjectProviderFactory<SingleUseObjectProvider> {

    public static final String PROVIDER_ID = "infinispan";

    @Override
    public SingleUseObjectProvider create(KeycloakSession session) {
        return new InMemorySingleUseObjectProvider();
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
