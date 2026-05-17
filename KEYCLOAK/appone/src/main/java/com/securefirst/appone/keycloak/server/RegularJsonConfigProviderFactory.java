package com.securefirst.appone.keycloak.server;

import org.keycloak.services.util.JsonConfigProviderFactory;

/**
 * A simple extension of JsonConfigProviderFactory used for loading
 * Keycloak configuration in embedded (Spring Boot) mode.
 */
public class RegularJsonConfigProviderFactory extends JsonConfigProviderFactory {
    // Inherits all config loading behaviour from JsonConfigProviderFactory.
    // Can be extended to customise config loading if needed.
}
