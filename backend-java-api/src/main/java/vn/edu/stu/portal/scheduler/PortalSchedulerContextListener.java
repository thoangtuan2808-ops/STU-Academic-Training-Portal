package vn.edu.stu.portal.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.security.JwtService;
import vn.edu.stu.portal.security.SessionSecurityStore;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * ServletContextListener managing HikariCP lifecycle, Private Storage initialization,
 * and scheduled background housekeeping tasks (and future Phase 4/5 BR-23 jobs).
 */
@WebListener
public class PortalSchedulerContextListener implements ServletContextListener {

    private static final Logger LOG = LoggerFactory.getLogger(PortalSchedulerContextListener.class);
    private ScheduledExecutorService scheduler;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        LOG.info("Starting STU Academic Training Portal Java Core API (TZ={})...", TimeUtil.ZONE_VN);
        AppConfig cfg = AppConfig.getInstance();
        JwtService.getInstance();
        FileStorageService.getInstance();

        try {
            DataSourceProvider.init();
        } catch (Exception e) {
            LOG.error("Initial HikariCP pool initialization encountered an error (will retry lazily on request): {}",
                    e.getMessage());
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "stu-portal-scheduler");
            t.setDaemon(true);
            return t;
        });

        // Housekeeping every 5 minutes: evict expired JWT blacklist entries, idle sessions & rate-limit buckets
        scheduler.scheduleAtFixedRate(() -> {
            try {
                SessionSecurityStore.getInstance().evictExpired();
            } catch (Exception e) {
                LOG.warn("Error during SessionSecurityStore eviction", e);
            }
        }, 5, 5, TimeUnit.MINUTES);

        LOG.info("STU Core API initialized. Private Storage: {}, Mail DevMode: {}",
                cfg.getPrivateStorageDir(), cfg.isMailDevMode());
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        LOG.info("Shutting down STU Academic Training Portal Java Core API...");
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        DataSourceProvider.shutdown();
    }
}
