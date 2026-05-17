package com.securefirst.appone.keycloak.config;

import com.securefirst.appone.keycloak.server.EmbeddedKeycloakApplication;
import com.securefirst.appone.keycloak.server.EmbeddedKeycloakRequestFilter;
import com.securefirst.appone.keycloak.server.KeycloakServerProperties;
import com.securefirst.appone.keycloak.spi.SpringBootPlatformProvider;
import org.jboss.resteasy.plugins.server.servlet.HttpServlet30Dispatcher;
import org.jboss.resteasy.plugins.server.servlet.ResteasyContextParameters;
import org.keycloak.common.Profile;
import org.keycloak.platform.PlatformProvider;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.naming.CompositeName;
import javax.naming.InitialContext;
import javax.naming.Name;
import javax.naming.NameParser;
import javax.naming.NamingException;
import javax.naming.spi.NamingManager;
import javax.sql.DataSource;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class KeycloakConfig {

    @Bean
    ServletRegistrationBean keycloakJaxRsApplication(
      KeycloakServerProperties keycloakServerProperties, DataSource dataSource) throws Exception {

        mockJndiEnvironment(dataSource);
        EmbeddedKeycloakApplication.keycloakServerProperties = keycloakServerProperties;
        ServletRegistrationBean servlet = new ServletRegistrationBean<>(
          new HttpServlet30Dispatcher());
        servlet.addInitParameter("jakarta.ws.rs.Application",
          EmbeddedKeycloakApplication.class.getName());
        servlet.addInitParameter(ResteasyContextParameters.RESTEASY_SERVLET_MAPPING_PREFIX,
          keycloakServerProperties.getContextPath());
        servlet.addInitParameter(ResteasyContextParameters.RESTEASY_USE_CONTAINER_FORM_PARAMS,
          "true");
        servlet.addUrlMappings(keycloakServerProperties.getContextPath() + "/*");
        servlet.setLoadOnStartup(1);
        servlet.setAsyncSupported(true);
        return servlet;
    }

    /**
     * Triggers realm import and admin user creation after the application context is ready.
     * Uses the singleton EmbeddedKeycloakApplication created by the RESTEasy servlet to avoid
     * double-initialising the Keycloak session factory.
     */
    @Bean
    public org.springframework.boot.ApplicationRunner keycloakStartupRunner() {
        return args -> {
            EmbeddedKeycloakApplication app = EmbeddedKeycloakApplication.getInstance();
            if (app != null) {
                app.createMasterRealmAdminUser();
                app.createRealmsFromJson();
            }
        };
    }

    @Bean
    FilterRegistrationBean keycloakSessionManagement(
      KeycloakServerProperties keycloakServerProperties) {
        FilterRegistrationBean filter = new FilterRegistrationBean<>();
        filter.setName("Keycloak Session Management");
        filter.setFilter(new EmbeddedKeycloakRequestFilter());
        filter.addUrlPatterns(keycloakServerProperties.getContextPath() + "/*");
        return filter;
    }

    private void mockJndiEnvironment(DataSource dataSource) throws NamingException {
        try {
            NamingManager.setInitialContextFactoryBuilder(
              (env) -> (environment) -> new InitialContext() {
                @Override
                public Object lookup(Name name) {
                    return lookup(name.toString());
                }

                @Override
                public Object lookup(String name) {
                    if ("spring/datasource".equals(name)) {
                        return dataSource;
                    } else if (name.startsWith("java:jboss/ee/concurrency/executor/")) {
                        return fixedThreadPool();
                    }
                    return null;
                }

                @Override
                public NameParser getNameParser(String name) {
                    return CompositeName::new;
                }

                @Override
                public void close() {
                }
            });
        } catch (IllegalStateException e) {
            // Already set (e.g. second context load in tests) — safe to ignore
        }
    }

    @Bean(name = "fixedThreadPool")
    public ExecutorService fixedThreadPool() {
        return Executors.newFixedThreadPool(5);
    }

    @Bean
    public PlatformProvider springBootPlatform() {
        Profile.configure();
        return new SpringBootPlatformProvider();
    }
}
