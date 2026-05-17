package com.securefirst.appone.keycloak.cluster;

import org.keycloak.Config;
import org.keycloak.cluster.ClusterProvider;
import org.keycloak.cluster.ClusterProviderFactory;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Factory for StandaloneClusterProvider — single-node embedded Keycloak.
 */
public class StandaloneClusterProviderFactory implements ClusterProviderFactory {

    public static final String PROVIDER_ID = "standalone";

    private int startupTime;

    @Override
    public ClusterProvider create(KeycloakSession session) {
        return new StandaloneClusterProvider(startupTime);
    }

    @Override
    public void init(Config.Scope config) {
        startupTime = (int) (System.currentTimeMillis() / 1000);
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // no-op
    }

    @Override
    public void close() {
        // no-op
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
