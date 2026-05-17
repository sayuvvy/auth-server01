package com.securefirst.appone.keycloak.spi;

import org.keycloak.Config;
import org.keycloak.platform.PlatformProvider;

import java.io.File;

public class SpringBootPlatformProvider implements PlatformProvider {

    private Runnable startupHook;
    private Runnable shutdownHook;

    @Override
    public String name() {
        return "Spring Boot";
    }

    @Override
    public void onStartup(Runnable runnable) {
        this.startupHook = runnable;
        runnable.run();
    }

    @Override
    public void onShutdown(Runnable runnable) {
        this.shutdownHook = runnable;
    }

    @Override
    public void exit(Throwable cause) {
        throw new RuntimeException(cause);
    }

    @Override
    public File getTmpDirectory() {
        return new File(System.getProperty("java.io.tmpdir"));
    }

    @Override
    public ClassLoader getScriptEngineClassLoader(Config.Scope config) {
        return Thread.currentThread().getContextClassLoader();
    }
}
