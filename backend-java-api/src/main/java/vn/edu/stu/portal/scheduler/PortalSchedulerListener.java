package vn.edu.stu.portal.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.service.FinanceService;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background Job Scheduler (UC-29 | API-070 | BR-23 | Asia/Ho_Chi_Minh UTC+07:00):
 * - Job 1: scanOverdueFeeLock00h() at 00:00:00 daily (+ startup catch-up if restarted after 00:00 maintenance).
 *          Locks TAI_KHOAN.CoKhoaCongHocPhi = 1 for overdue unpaid debts (excluding 'Đã tốt nghiệp' and on-time
 *          pending VietQR submissions <= 23:59:59). Strictly NEVER modifies CoCamThi.
 * - Job 2: markOverdue24hWorkingHours() every 15 minutes.
 *          Flags GIAO_DICH_VIETQR.CoQuaHan24h = 1 when elapsed administrative working hours (excluding Sat, Sun &
 *          NAM_HOC_HOC_KY.LichNghiLeJSON) exceed 24.0 hours.
 */
@WebListener
public class PortalSchedulerListener implements ServletContextListener {

    private static final Logger LOG = LoggerFactory.getLogger(PortalSchedulerListener.class);

    private ScheduledExecutorService executor;
    private final AtomicBoolean job1Running = new AtomicBoolean(false);
    private final AtomicBoolean job2Running = new AtomicBoolean(false);

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        if (!AppConfig.getInstance().isSchedulerEnabled()) {
            LOG.info("PortalSchedulerListener (API-070) disabled via configuration.");
            return;
        }

        executor = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "stu-finance-scheduler");
            t.setDaemon(true);
            return t;
        });

        // Job 1: Daily at 00:00:00 UTC+07:00
        long initialDelaySeconds = computeSecondsUntilNextMidnightVn(TimeUtil.nowZoned());
        executor.scheduleAtFixedRate(
                this::scanOverdueFeeLock00h,
                initialDelaySeconds,
                TimeUnit.DAYS.toSeconds(1),
                TimeUnit.SECONDS
        );

        // UC-29 Alternative Flow: Startup catch-up 30 seconds after boot (covers 00:00-04:00 maintenance downtime)
        executor.schedule(this::scanOverdueFeeLock00h, 30, TimeUnit.SECONDS);

        // Job 2: Every 15 minutes
        executor.scheduleAtFixedRate(
                this::markOverdue24hWorkingHours,
                1,
                15,
                TimeUnit.MINUTES
        );

        LOG.info("PortalSchedulerListener (API-070) started [TZ={}]: Job1 next 00:00 in {}s (+30s catch-up); Job2 every 15m.",
                TimeUtil.ZONE_VN, initialDelaySeconds);
    }

    /**
     * API-070 Job 1: Idempotent overdue tuition portal lock scan (00:00:00 UTC+07:00).
     */
    public int scanOverdueFeeLock00h() {
        if (!job1Running.compareAndSet(false, true)) {
            LOG.debug("scanOverdueFeeLock00h skipped because a previous run is still active.");
            return 0;
        }
        try {
            return FinanceService.getInstance().runScanOverdueFeeLock00h();
        } finally {
            job1Running.set(false);
        }
    }

    /**
     * API-070 Job 2: Idempotent 24-working-hours VietQR overdue marker (every 15 minutes).
     */
    public int markOverdue24hWorkingHours() {
        if (!job2Running.compareAndSet(false, true)) {
            LOG.debug("markOverdue24hWorkingHours skipped because a previous run is still active.");
            return 0;
        }
        try {
            return FinanceService.getInstance().runMarkOverdue24hWorkingHours();
        } finally {
            job2Running.set(false);
        }
    }

    public static long computeSecondsUntilNextMidnightVn(ZonedDateTime nowVn) {
        ZonedDateTime nextMidnight = nowVn.toLocalDate().plusDays(1).atStartOfDay(TimeUtil.ZONE_VN);
        long secs = Duration.between(nowVn, nextMidnight).getSeconds();
        return Math.max(1L, secs);
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (executor != null) {
            LOG.info("Shutting down PortalSchedulerListener (API-070)...");
            executor.shutdownNow();
        }
    }
}
