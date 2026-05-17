package com.securefirst.appone.keycloak.server;

import jakarta.annotation.Priority;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.ext.Provider;
import org.jboss.resteasy.core.ResteasyContext;
import org.keycloak.common.ClientConnection;
import org.keycloak.common.util.Resteasy;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * JAX-RS ContainerRequestFilter that runs inside RESTEasy's request processing lifecycle.
 * Pushes {@link ClientConnection} and {@link KeycloakSession} into RESTEasy context
 * so that Keycloak resources (e.g. RealmsResource) can have them injected via @Context.
 * Also implements ContainerResponseFilter to close the session after the response.
 */
@Provider
@PreMatching
@Priority(Priorities.AUTHENTICATION - 200)
public class KeycloakClientConnectionFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final Logger LOG = LoggerFactory.getLogger(KeycloakClientConnectionFilter.class);
    private static final String SESSION_KEY = "keycloak.session";

    @Context
    private HttpServletRequest httpRequest;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        LOG.debug("KeycloakClientConnectionFilter.filter() called for: {}", requestContext.getUriInfo().getRequestUri());
        if (httpRequest != null) {
            final HttpServletRequest req = httpRequest;
            ClientConnection cc = new ClientConnection() {
                @Override public String getRemoteAddr() { return req.getRemoteAddr(); }
                @Override public String getRemoteHost() { return req.getRemoteHost(); }
                @Override public int    getRemotePort() { return req.getRemotePort(); }
                @Override public String getLocalAddr()  { return req.getLocalAddr(); }
                @Override public int    getLocalPort()  { return req.getLocalPort(); }
            };
            ResteasyContext.pushContext(ClientConnection.class, cc);
            // Also push via Keycloak's own Resteasy utility (same mechanism, different entry point)
            org.keycloak.common.util.Resteasy.pushContext(ClientConnection.class, cc);
            LOG.debug("Pushed ClientConnection: remoteAddr={}", cc.getRemoteAddr());
        } else {
            LOG.warn("httpRequest is null in KeycloakClientConnectionFilter!");
        }

        // Also push KeycloakSession if not already in context
        if (ResteasyContext.getContextData(KeycloakSession.class) == null) {
            EmbeddedKeycloakApplication app = EmbeddedKeycloakApplication.getInstance();
            if (app != null) {
                KeycloakSessionFactory factory = app.getSessionFactory();
                if (factory != null) {
                    KeycloakSession session = factory.create();
                    // Begin the transaction so Hibernate/JPA queries can execute
                    session.getTransactionManager().begin();
                    ResteasyContext.pushContext(KeycloakSession.class, session);
                    requestContext.setProperty(SESSION_KEY, session);
                }
            }
        }
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext)
            throws IOException {
        Object session = requestContext.getProperty(SESSION_KEY);
        if (session instanceof KeycloakSession ks) {
            try {
                if (ks.getTransactionManager().isActive()) {
                    if (responseContext.getStatus() >= 500) {
                        ks.getTransactionManager().rollback();
                    } else {
                        ks.getTransactionManager().commit();
                    }
                }
            } catch (Exception e) {
                LOG.warn("Failed to commit/rollback KeycloakSession transaction", e);
                try { ks.getTransactionManager().rollback(); } catch (Exception ignored) {}
            } finally {
                try { ks.close(); } catch (Exception e) { LOG.warn("Failed to close KeycloakSession", e); }
            }
        }
    }
}
