package vn.edu.stu.portal.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.service.CtsvService;
import vn.edu.stu.portal.service.FinanceService;
import vn.edu.stu.portal.service.ThesisService;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Unified Background Job Scheduler (Asia/Ho_Chi_Minh UTC+07:00):
 * - Job 1 (UC-29 | API-070 | BR-23): scanOverdueFeeLock00h() at 00:00:00 daily (+ 30s startup catch-up).
 *         Locks TAI_KHOAN.CoKhoaCongHocPhi = 1 for overdue unpaid debts (never modifies CoCamThi).
 * - Job 2 (UC-29 | API-070 | BR-11): markOverdue24hWorkingHours() every 15 minutes.
 *         Flags GIAO_DICH_VIETQR.CoQuaHan24h = 1 after 24.0 administrative working hours.
 * - Job 3 (UC-39 | BR-17): autoTransitionExpiredDrlLevel1() at 00:05:00 daily (+ 45s startup catch-up).
 *         Applies -10pt overdue residence penalty after hanCuTru and auto-transitions overdue Level-1
 *         DRL forms after hanCap1SV to 'Chờ CVHT duyệt' with CLAMP(70 - DiemTruMuc2 + DiemCongMuc3, 0, 100).
 * - Job 4 (UC-42 | API-100): autoOpenDefaultThesisBatches() at 00:10:00 daily (+ 60s startup catch-up).
 *         Idempotently creates/opens the 2 default annual thesis batches (Dot 1 May '05-01', Dot 2 Nov '11-01').
 */
@WebListener
public class PortalSchedulerListener implements ServletContextListener {

    private static final Logger LOG = LoggerFactory.getLogger(PortalSchedulerListener.class);

    private ScheduledExecutorService executor;
    private final AtomicBoolean job1Running = new AtomicBoolean(false);
    private final AtomicBoolean job2Running = new AtomicBoolean(false);
    private final AtomicBoolean job3Running = new AtomicBoolean(false);
    private final AtomicBoolean job4Running = new AtomicBoolean(false);

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        if (!AppConfig.getInstance().isSchedulerEnabled()) {
            LOG.info("PortalSchedulerListener disabled via configuration.");
            return;
        }

        AtomicInteger threadNum = new AtomicInteger(1);
        executor = Executors.newScheduledThreadPool(4, r -> {
            Thread t = new Thread(r, "stu-portal-bg-job-" + threadNum.getAndIncrement());
            t.setDaemon(true);
            return t;
        });

        ZonedDateTime nowVn = TimeUtil.nowZoned();
        long secsToMidnight = computeSecondsUntilNextMidnightVn(nowVn);

        // Job 1: Overdue Tuition Portal Lock — Daily at 00:00:00 UTC+07:00 (+30s startup catch-up)
        executor.scheduleAtFixedRate(
                this::scanOverdueFeeLock00h,
                secsToMidnight,
                TimeUnit.DAYS.toSeconds(1),
                TimeUnit.SECONDS
        );
        executor.schedule(this::scanOverdueFeeLock00h, 30, TimeUnit.SECONDS);

        // Job 2: VietQR 24h Working-Hours Overdue Marker — Every 15 minutes
        executor.scheduleAtFixedRate(
                this::markOverdue24hWorkingHours,
                1,
                15,
                TimeUnit.MINUTES
        );

        // Job 3: Overdue Residence (-10) & Level-1 DRL Auto-Transition — Daily at 00:05:00 UTC+07:00 (+45s catch-up)
        executor.scheduleAtFixedRate(
                this::autoTransitionExpiredDrlLevel1,
                secsToMidnight + TimeUnit.MINUTES.toSeconds(5),
                TimeUnit.DAYS.toSeconds(1),
                TimeUnit.SECONDS
        );
        executor.schedule(this::autoTransitionExpiredDrlLevel1, 45, TimeUnit.SECONDS);

        // Job 4: Auto-Open 2 Default Annual Thesis Batches (May '05-01' & Nov '11-01') — Daily at 00:10:00 (+60s catch-up)
        executor.scheduleAtFixedRate(
                this::autoOpenDefaultThesisBatches,
                secsToMidnight + TimeUnit.MINUTES.toSeconds(10),
                TimeUnit.DAYS.toSeconds(1),
                TimeUnit.SECONDS
        );
        executor.schedule(this::autoOpenDefaultThesisBatches, 60, TimeUnit.SECONDS);

        LOG.info("PortalSchedulerListener started [TZ={}]: 4 jobs active (FeeLock 00:00, VietQR 15m, DRL C1 00:05, Thesis T5/T11 00:10; next midnight in {}s).",
                TimeUtil.ZONE_VN, secsToMidnight);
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

    /**
     * UC-39 / BR-17 Job 3: Overdue residence deduction & Level-1 DRL auto-transition to 'Chờ CVHT duyệt'
     * with automatic score CLAMP(70 - DiemTruMuc2 + DiemCongMuc3, 0, 100).
     */
    public int autoTransitionExpiredDrlLevel1() {
        if (!job3Running.compareAndSet(false, true)) {
            LOG.debug("autoTransitionExpiredDrlLevel1 skipped because a previous run is still active.");
            return 0;
        }
        try {
            return CtsvService.getInstance().runAutoTransitionExpiredDrlLevel1Job();
        } finally {
            job3Running.set(false);
        }
    }

    /**
     * UC-42 / API-100 Job 4: Idempotent creation & automatic opening of the 2 default annual thesis batches
     * (Dot 1 May '05-01' and Dot 2 November '11-01').
     */
    public int autoOpenDefaultThesisBatches() {
        if (!job4Running.compareAndSet(false, true)) {
            LOG.debug("autoOpenDefaultThesisBatches skipped because a previous run is still active.");
            return 0;
        }
        try {
            return ThesisService.getInstance().runAutoOpenDefaultThesisBatchesJob();
        } finally {
            job4Running.set(false);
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
            LOG.info("Shutting down PortalSchedulerListener (4 background jobs)...");
            executor.shutdownNow();
        }
    }
}
