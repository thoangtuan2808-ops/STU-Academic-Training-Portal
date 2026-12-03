package vn.edu.stu.portal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Loads application.properties from classpath (with optional external file override)
 * and overlays STU_* environment variables.
 */
public final class AppConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AppConfig.class);
    private static volatile AppConfig instance;

    private final Properties props;

    private AppConfig() {
        this.props = new Properties();
        loadClasspathDefaults();
        loadExternalOverrides();
    }

    public static AppConfig getInstance() {
        if (instance == null) {
            synchronized (AppConfig.class) {
                if (instance == null) {
                    instance = new AppConfig();
                }
            }
        }
        return instance;
    }

    private void loadClasspathDefaults() {
        try (InputStream is = AppConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (is != null) {
                props.load(is);
            } else {
                LOG.warn("application.properties not found on classpath; using built-in fallbacks.");
            }
        } catch (IOException e) {
            LOG.error("Failed to load application.properties from classpath", e);
        }
    }

    private void loadExternalOverrides() {
        String extPath = System.getProperty("stu.config.path");
        if (extPath == null || extPath.isBlank()) {
            extPath = System.getenv("STU_CONFIG_PATH");
        }
        if (extPath != null && !extPath.isBlank()) {
            Path p = Paths.get(extPath);
            if (Files.isRegularFile(p)) {
                try (InputStream is = Files.newInputStream(p)) {
                    props.load(is);
                    LOG.info("Loaded external configuration override from {}", p.toAbsolutePath());
                } catch (IOException e) {
                    LOG.error("Failed to load external configuration from {}", extPath, e);
                }
            }
        }
    }

    public String get(String key, String envVar, String defaultValue) {
        if (envVar != null && !envVar.isBlank()) {
            String envVal = System.getenv(envVar);
            if (envVal != null && !envVal.isBlank()) {
                return envVal.trim();
            }
        }
        String sysProp = System.getProperty(key);
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp.trim();
        }
        String val = props.getProperty(key);
        if (val != null && !val.isBlank()) {
            return val.trim();
        }
        return defaultValue;
    }

    public int getInt(String key, String envVar, int defaultValue) {
        String raw = get(key, envVar, null);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public long getLong(String key, String envVar, long defaultValue) {
        String raw = get(key, envVar, null);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBoolean(String key, String envVar, boolean defaultValue) {
        String raw = get(key, envVar, null);
        if (raw == null) {
            return defaultValue;
        }
        return "true".equalsIgnoreCase(raw) || "1".equals(raw);
    }

    // ---- Database ----
    public String getDbUrl() {
        return get("db.url", "STU_DB_URL",
                "jdbc:sqlserver://localhost:1433;databaseName=STU_AcademicPortalDB;encrypt=true;trustServerCertificate=true");
    }

    public String getDbUsername() {
        return get("db.username", "STU_DB_USER", "stu_api_login");
    }

    public String getDbPassword() {
        return get("db.password", "STU_DB_PASSWORD", "StuApi@2026#ChangeMe!");
    }

    public int getDbPoolMaxSize() {
        return getInt("db.pool.maxSize", "STU_DB_POOL_MAX", 30);
    }

    public int getDbPoolMinIdle() {
        return getInt("db.pool.minIdle", "STU_DB_POOL_MIN_IDLE", 5);
    }

    public long getDbConnectionTimeoutMs() {
        return getLong("db.pool.connectionTimeoutMs", "STU_DB_CONN_TIMEOUT_MS", 10000L);
    }

    // ---- JWT & Session ----
    public String getJwtAlgorithm() {
        return get("jwt.algorithm", "STU_JWT_ALGORITHM", "HS256").toUpperCase();
    }

    public String getJwtSecret() {
        return get("jwt.secret", "STU_JWT_SECRET",
                "STU-Academic-Portal-2026-Super-Secret-HMAC-SHA256-Key-Change-In-Production!");
    }

    public String getJwtPrivateKeyPath() {
        return get("jwt.privateKeyPath", "STU_JWT_PRIVATE_KEY", "");
    }

    public String getJwtPublicKeyPath() {
        return get("jwt.publicKeyPath", "STU_JWT_PUBLIC_KEY", "");
    }

    public String getJwtIssuer() {
        return get("jwt.issuer", "STU_JWT_ISSUER", "stu-academic-portal-api");
    }

    public int getIdleTimeoutSvMinutes() {
        return getInt("jwt.idleTimeoutSvMinutes", "STU_IDLE_TIMEOUT_SV_MIN", 60);
    }

    public int getIdleTimeoutStaffMinutes() {
        return getInt("jwt.idleTimeoutStaffMinutes", "STU_IDLE_TIMEOUT_STAFF_MIN", 30);
    }

    public int getAbsoluteTimeoutHours() {
        return getInt("jwt.absoluteTimeoutHours", "STU_ABSOLUTE_TIMEOUT_HOURS", 8);
    }

    public String getDefaultPassword() {
        return get("auth.defaultPassword", "STU_DEFAULT_PASSWORD", "Stu@2026");
    }

    // ---- CORS ----
    public List<String> getCorsAllowedOrigins() {
        String raw = get("cors.allowedOrigins", "STU_CORS_ALLOWED_ORIGINS", "*");
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    // ---- Storage & Backup ----
    public Path getPrivateStorageDir() {
        String dir = get("storage.privateDir", "STU_STORAGE_DIR",
                Paths.get(System.getProperty("user.home"), "stu-portal-private-storage").toString());
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    public Path getBackupDir() {
        String dir = get("backup.dir", "STU_BACKUP_DIR",
                getPrivateStorageDir().resolve("backups").toString());
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    // ---- SMTP Mail ----
    public boolean isMailDevMode() {
        return getBoolean("mail.devMode", "STU_MAIL_DEV_MODE", true);
    }

    public String getSmtpHost() {
        return get("mail.smtp.host", "STU_SMTP_HOST", "smtp.gmail.com");
    }

    public int getSmtpPort() {
        return getInt("mail.smtp.port", "STU_SMTP_PORT", 587);
    }

    public String getSmtpUsername() {
        return get("mail.smtp.username", "STU_SMTP_USER", "noreply-daotao@stu.edu.vn");
    }

    public String getSmtpPassword() {
        return get("mail.smtp.password", "STU_SMTP_PASS", "");
    }

    public String getSmtpFrom() {
        return get("mail.smtp.from", "STU_SMTP_FROM", "noreply-daotao@stu.edu.vn");
    }

    public boolean isSmtpStartTls() {
        return getBoolean("mail.smtp.starttls", "STU_SMTP_STARTTLS", true);
    }

    public boolean isSmtpSsl() {
        return getBoolean("mail.smtp.ssl", "STU_SMTP_SSL", false);
    }

    public int getMailRetryCount() {
        return getInt("mail.retryCount", "STU_MAIL_RETRY_COUNT", 2);
    }

    public long getMailRetryBackoffMs() {
        return getLong("mail.retryBackoffMs", "STU_MAIL_RETRY_BACKOFF_MS", 3000L);
    }

    // ---- VietQR EMVCo Napas247 ----
    public String getVietQrBankBin() {
        return get("vietqr.bankBin", "STU_VIETQR_BANK_BIN", "970436");
    }

    public String getVietQrBankName() {
        return get("vietqr.bankName", "STU_VIETQR_BANK_NAME", "Vietcombank");
    }

    public String getVietQrAccountNo() {
        return get("vietqr.accountNo", "STU_VIETQR_ACCOUNT_NO", "0071001234567");
    }

    public String getVietQrAccountName() {
        return get("vietqr.accountName", "STU_VIETQR_ACCOUNT_NAME", "TRUONG DAI HOC CONG NGHE SAI GON");
    }

    // ---- Background Scheduler ----
    public boolean isSchedulerEnabled() {
        return getBoolean("scheduler.enabled", "STU_SCHEDULER_ENABLED", true);
    }
}
