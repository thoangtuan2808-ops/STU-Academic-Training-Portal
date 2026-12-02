package vn.edu.stu.portal.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Manages the HikariCP JDBC connection pool to Microsoft SQL Server (STU_AcademicPortalDB).
 */
public final class DataSourceProvider {

    private static final Logger LOG = LoggerFactory.getLogger(DataSourceProvider.class);
    private static volatile HikariDataSource dataSource;

    private DataSourceProvider() {
    }

    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection conn) throws Exception;
    }

    public static synchronized void init() {
        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }
        AppConfig cfg = AppConfig.getInstance();
        HikariConfig hc = new HikariConfig();
        hc.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
        hc.setJdbcUrl(cfg.getDbUrl());
        hc.setUsername(cfg.getDbUsername());
        hc.setPassword(cfg.getDbPassword());
        hc.setPoolName("STU-Portal-HikariPool");
        hc.setMaximumPoolSize(cfg.getDbPoolMaxSize());
        hc.setMinimumIdle(cfg.getDbPoolMinIdle());
        hc.setConnectionTimeout(cfg.getDbConnectionTimeoutMs());
        hc.setIdleTimeout(cfg.getLong("db.pool.idleTimeoutMs", null, 300000L));
        hc.setMaxLifetime(cfg.getLong("db.pool.maxLifetimeMs", null, 1800000L));
        hc.setConnectionTestQuery("SELECT 1");
        hc.setAutoCommit(true);
        // SQL Server RCSI works optimally with default TRANSACTION_READ_COMMITTED
        hc.setTransactionIsolation("TRANSACTION_READ_COMMITTED");

        dataSource = new HikariDataSource(hc);
        LOG.info("Initialized HikariCP pool [{}] -> {}", hc.getPoolName(), maskUrl(cfg.getDbUrl()));
    }

    public static Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            init();
        }
        return dataSource.getConnection();
    }

    /**
     * Executes work inside a single atomic JDBC transaction (auto-rollback on any exception).
     */
    public static <T> T inTransaction(SqlFunction<T> work) throws Exception {
        try (Connection conn = getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                T result = work.apply(conn);
                conn.commit();
                return result;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // ignore reset errors on closing connection
                }
            }
        }
    }

    public static boolean isHealthy() {
        try (Connection conn = getConnection()) {
            return conn.isValid(3);
        } catch (Exception e) {
            LOG.warn("Database health check failed: {}", e.getMessage());
            return false;
        }
    }

    public static synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            LOG.info("HikariCP pool shut down cleanly.");
        }
    }

    private static String maskUrl(String url) {
        if (url == null) {
            return "";
        }
        return url.replaceAll("(?i)(password=)[^;]+", "$1***");
    }
}
