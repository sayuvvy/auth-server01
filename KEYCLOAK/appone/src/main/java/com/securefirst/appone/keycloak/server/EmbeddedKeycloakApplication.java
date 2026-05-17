package com.securefirst.appone.keycloak.server;

import org.keycloak.Config;
import org.keycloak.exportimport.ExportImportConfig;
import org.keycloak.exportimport.ExportImportManager;
import org.keycloak.models.KeycloakSession;
import org.keycloak.representations.idm.RealmRepresentation;
import org.keycloak.services.managers.ApplianceBootstrap;
import org.keycloak.services.managers.RealmManager;
import org.keycloak.services.resources.KeycloakApplication;
import org.keycloak.services.util.JsonConfigProviderFactory;
import org.keycloak.util.JsonSerialization;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

public class EmbeddedKeycloakApplication extends KeycloakApplication {

    private static final Logger LOG = LoggerFactory.getLogger(EmbeddedKeycloakApplication.class);

    /** Singleton set when RESTEasy instantiates this class via the servlet. */
    private static volatile EmbeddedKeycloakApplication instance;

    public static KeycloakServerProperties keycloakServerProperties;

    public EmbeddedKeycloakApplication() {
        instance = this;
    }

    /** Returns the singleton created by the RESTEasy servlet container. */
    public static EmbeddedKeycloakApplication getInstance() {
        return instance;
    }

    @Override
    public Set<Object> getSingletons() {
        Set<Object> singletons = new HashSet<>(super.getSingletons());
        singletons.add(new KeycloakClientConnectionFilter());
        return singletons;
    }

    @Override
    protected void loadConfig() {
        JsonConfigProviderFactory factory = new RegularJsonConfigProviderFactory();
        Config.init(factory.create()
            .orElseThrow(() -> new RuntimeException("Failed to load Keycloak config")));
    }

    /**
     * Creates the master realm admin user on first startup.
     */
    public void createMasterRealmAdminUser() {
        KeycloakSession session = getSessionFactory().create();
        String adminUser = keycloakServerProperties.getAdminUser().getUsername();
        String adminPassword = keycloakServerProperties.getAdminUser().getPassword();
        try {
            session.getTransactionManager().begin();
            org.keycloak.models.RealmModel masterRealm = session.realms().getRealmByName("master");
            if (masterRealm == null) {
                LOG.warn("Master realm not found, cannot create admin user.");
                session.getTransactionManager().rollback();
                return;
            }
            if (session.users().getUserByUsername(masterRealm, adminUser) == null) {
                new ApplianceBootstrap(session).createMasterRealmUser(adminUser, adminPassword);
                LOG.info("Created Keycloak master realm admin user: {}", adminUser);
            } else {
                LOG.info("Master realm admin user '{}' already exists, skipping creation.", adminUser);
            }
            session.getTransactionManager().commit();
        } catch (Exception ex) {
            LOG.warn("Could not create Keycloak master realm admin user: {}", ex.getMessage());
            session.getTransactionManager().rollback();
        } finally {
            session.close();
        }
    }

    /**
     * Imports the realm defined in the realm import file on startup.
     */
    public void createRealmsFromJson() {
        String realmImportFile = keycloakServerProperties.getRealmImportFile();
        KeycloakSession session = getSessionFactory().create();
        try {
            session.getTransactionManager().begin();
            RealmManager manager = new RealmManager(session);

            InputStream resourceStream = getClass().getClassLoader()
                .getResourceAsStream(realmImportFile);

            if (resourceStream == null) {
                LOG.warn("Realm import file '{}' not found on classpath, skipping.", realmImportFile);
                session.getTransactionManager().rollback();
                return;
            }

            RealmRepresentation realmRepresentation = JsonSerialization
                .readValue(resourceStream, RealmRepresentation.class);

            String realmName = realmRepresentation.getRealm();
            if (manager.getRealmByName(realmName) != null) {
                LOG.info("Realm '{}' already exists, skipping import.", realmName);
                session.getTransactionManager().rollback();
                return;
            }

            manager.importRealm(realmRepresentation);
            LOG.info("Realm '{}' imported successfully from '{}'.", realmName, realmImportFile);
            session.getTransactionManager().commit();

            // Re-set user passwords as non-temporary and clear required actions,
            // because Keycloak 24 treats plaintext "value" credentials in realm JSON
            // as temporary (triggers UPDATE_PASSWORD required action).
            if (realmRepresentation.getUsers() != null) {
                for (org.keycloak.representations.idm.UserRepresentation userRep : realmRepresentation.getUsers()) {
                    if (userRep.getCredentials() == null) continue;
                    for (org.keycloak.representations.idm.CredentialRepresentation cred : userRep.getCredentials()) {
                        if ("password".equals(cred.getType()) && cred.getValue() != null) {
                            KeycloakSession pwSession = getSessionFactory().create();
                            try {
                                pwSession.getTransactionManager().begin();
                                org.keycloak.models.RealmModel realm2 = pwSession.realms().getRealmByName(realmName);
                                org.keycloak.models.UserModel user = pwSession.users().getUserByUsername(realm2, userRep.getUsername());
                                if (user != null) {
                                    user.credentialManager().updateCredential(
                                        org.keycloak.models.UserCredentialModel.password(cred.getValue(), false)
                                    );
                                    // Remove ALL required actions so the user can log in immediately
                                    java.util.List<String> actions = user.getRequiredActionsStream()
                                        .collect(java.util.stream.Collectors.toList());
                                    LOG.info("Required actions before clear for '{}': {}", userRep.getUsername(), actions);
                                    actions.forEach(user::removeRequiredAction);
                                    user.setEmailVerified(true);
                                    LOG.info("Reset password and cleared required actions for user '{}' in realm '{}'.", userRep.getUsername(), realmName);
                                }
                                pwSession.getTransactionManager().commit();
                            } catch (Exception e) {
                                LOG.warn("Could not reset password for user '{}': {}", userRep.getUsername(), e.getMessage());
                                pwSession.getTransactionManager().rollback();
                            } finally {
                                pwSession.close();
                            }
                        }
                    }
                }
            }

        } catch (Exception ex) {
            LOG.error("Failed to import realm from '{}': {}", realmImportFile, ex.getMessage(), ex);
            session.getTransactionManager().rollback();
        } finally {
            session.close();
        }
    }
}
