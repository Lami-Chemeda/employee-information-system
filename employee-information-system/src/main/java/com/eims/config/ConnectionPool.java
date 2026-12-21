package com.eims.config;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight bounded JDBC connection pool using standard Java concurrency primitives.
 */
public final class ConnectionPool {
    private static final int MAX_POOL_SIZE = 8;
    private static final BlockingQueue<Connection> IDLE = new ArrayBlockingQueue<>(MAX_POOL_SIZE);

    private ConnectionPool() {
    }

    /**
     * Borrows a valid connection from the pool or opens a new one. Calling {@link Connection#close()}
     * on the returned handle returns the underlying connection to the pool when healthy.
     */
    public static Connection borrow() throws SQLException {
        Connection physical = pollValid();
        if (physical == null) {
            physical = DatabaseConfig.openConnection();
        }
        final Connection delegate = physical;
        final AtomicBoolean released = new AtomicBoolean(false);
        return (Connection) Proxy.newProxyInstance(
                ConnectionPool.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName()) && (args == null || args.length == 0)) {
                        if (released.compareAndSet(false, true)) {
                            release(delegate);
                        }
                        return null;
                    }
                    if ("isClosed".equals(method.getName()) && (args == null || args.length == 0)) {
                        return released.get() || delegate.isClosed();
                    }
                    try {
                        return method.invoke(delegate, args);
                    } catch (java.lang.reflect.InvocationTargetException ex) {
                        throw ex.getCause();
                    }
                });
    }

    public static void clear() {
        Connection conn;
        while ((conn = IDLE.poll()) != null) {
            closeQuietly(conn);
        }
    }

    private static Connection pollValid() {
        Connection conn;
        while ((conn = IDLE.poll()) != null) {
            try {
                if (!conn.isClosed() && conn.isValid(2)) {
                    return conn;
                }
            } catch (SQLException ignored) {
                // Discard broken connection and try next.
            }
            closeQuietly(conn);
        }
        return null;
    }

    private static void release(Connection delegate) {
        try {
            if (!delegate.isClosed()) {
                if (!delegate.getAutoCommit()) {
                    delegate.rollback();
                    delegate.setAutoCommit(true);
                }
                if (IDLE.offer(delegate)) {
                    return;
                }
            }
        } catch (SQLException ignored) {
            // Fall through to physical close.
        }
        closeQuietly(delegate);
    }

    private static void closeQuietly(Connection conn) {
        try {
            conn.close();
        } catch (SQLException ignored) {
            // Ignore close failure on broken connection.
        }
    }
}
