package com.securefirst.appone.keycloak.cluster;

import org.keycloak.cluster.ClusterEvent;
import org.keycloak.cluster.ClusterListener;
import org.keycloak.cluster.ClusterProvider;
import org.keycloak.cluster.ExecutionResult;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

/**
 * A standalone (no-op) ClusterProvider for embedded single-node Keycloak.
 */
public class StandaloneClusterProvider implements ClusterProvider {

    private final int startupTime;

    public StandaloneClusterProvider(int startupTime) {
        this.startupTime = startupTime;
    }

    @Override
    public int getClusterStartupTime() {
        return startupTime;
    }

    @Override
    public <T> ExecutionResult<T> executeIfNotExecuted(String taskKey, int taskTimeout, Callable<T> task) {
        try {
            T result = task.call();
            return ExecutionResult.executed(result);
        } catch (Exception e) {
            // Swallow non-fatal background task errors (e.g. missing session providers in embedded mode)
            return ExecutionResult.executed(null);
        }
    }

    @Override
    public Future<Boolean> executeIfNotExecutedAsync(String taskKey, int taskTimeout, Callable task) {
        try {
            task.call();
            return CompletableFuture.completedFuture(Boolean.TRUE);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(Boolean.FALSE);
        }
    }

    @Override
    public void registerListener(String taskKey, ClusterListener listener) {
        // no-op for standalone
    }

    @Override
    public void notify(String taskKey, ClusterEvent event, boolean ignoreSender, DCNotify dcNotify) {
        // no-op for standalone
    }

    @Override
    public void close() {
        // no-op
    }
}
