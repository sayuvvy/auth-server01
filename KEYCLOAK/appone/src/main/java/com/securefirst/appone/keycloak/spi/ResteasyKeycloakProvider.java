package com.securefirst.appone.keycloak.spi;

import org.jboss.resteasy.core.ResteasyContext;
import org.keycloak.common.util.ResteasyProvider;

public class ResteasyKeycloakProvider implements ResteasyProvider {

    @Override
    public <R> R getContextData(Class<R> type) {
        return ResteasyContext.getContextData(type);
    }

    @Override
    public void pushDefaultContextObject(Class type, Object obj) {
        ResteasyContext.pushContext(type, obj);
    }

    @Override
    public void pushContext(Class type, Object obj) {
        ResteasyContext.pushContext(type, obj);
    }

    @Override
    public void clearContextData() {
        ResteasyContext.clearContextData();
    }
}
