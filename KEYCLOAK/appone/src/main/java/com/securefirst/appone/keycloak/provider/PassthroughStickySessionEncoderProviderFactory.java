package com.securefirst.appone.keycloak.provider;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.sessions.StickySessionEncoderProvider;
import org.keycloak.sessions.StickySessionEncoderProviderFactory;

/**
 * Factory for {@link PassthroughStickySessionEncoderProvider}.
 * Registered as the "infinispan" SPI so Keycloak picks it up automatically
 * in an embedded / single-node deployment where true sticky sessions are not needed.
 */
public class PassthroughStickySessionEncoderProviderFactory
        implements StickySessionEncoderProviderFactory {

    public static final String PROVIDER_ID = "infinispan";

    @Override
    public StickySessionEncoderProvider create(KeycloakSession session) {
        return new PassthroughStickySessionEncoderProvider();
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
