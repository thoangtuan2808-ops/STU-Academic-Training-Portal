package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AnalyticsDao;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.CtsvDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Business service for Executive BI Dashboard (UC-44 | API-106 | EXEC-01, NFR-05):
 * - Role-based widget scope filtering (BGH full; P.ĐT Academic/Grades/Grad; Kế toán Finance; CTSV DRL/BHYT/CTXH).
 * - Strictly sums confirmed VietQR only (TrangThai = 'Đã xác nhận') & locked grades only (CoKhoaDiem = 1).
 * - 30-second in-memory TTL cache per (maHocKy, maKhoa, nienKhoa, scopeMask) achieving P95 < 1.5s.
 */
public class AnalyticsService {

    public static final long CACHE_TTL_MS = 30_000L;
    private static final int MAX_CACHE_ENTRIES = 256;

    private static volatile AnalyticsService instance;

    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public static AnalyticsService getInstance() {
        if (instance == null) {
            synchronized (AnalyticsService.class) {
                if (instance == null) {
                    instance = new AnalyticsService();
                }
            }
        }
        return instance;
    }

    public static final class CacheEntry {
        public final Map<String, Object> payload;
        public final long expiresAtMs;

        public CacheEntry(Map<String, Object> payload, long expiresAtMs) {
            this.payload = payload;
            this.expiresAtMs = expiresAtMs;
        }
    }

    public void invalidateCache() {
        cache.clear();
    }

    /**
     * Exposed helper for unit testing 30-second TTL cache behavior cleanly.
     */
    public Map<String, Object> getOrComputeCached(String key, long nowMs, java.util.function.Supplier<Map<String, Object>> loader) {
        CacheEntry existing = cache.get(key);
        if (existing != null && nowMs < existing.expiresAtMs) {
            Map<String, Object> copy = new LinkedHashMap<>(existing.payload);
            copy.put("cacheHit", true);
            return copy;
        }
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            evictExpired(nowMs);
            if (cache.size() >= MAX_CACHE_ENTRIES) {
                cache.clear();
            }
        }
        Map<String, Object> computed = loader.get();
        cache.put(key, new CacheEntry(Collections.unmodifiableMap(new LinkedHashMap<>(computed)), nowMs + CACHE_TTL_MS));
        Map<String, Object> copy = new LinkedHashMap<>(computed);
        copy.put("cacheHit", false);
        return copy;
    }

    /**
     * API-106: GET /api/v1/analytics/dashboard-bi?maHocKy=&maKhoa=&nienKhoa=
     */
    public Map<String, Object> getDashboardBi(AuthPrincipal principal, String maHocKyParam,
                                              String maKhoaParam, String nienKhoaParam,
                                              boolean bypassCache) throws Exception {
        DrlAndEvaluationUtil.BiWidgetScope scope =
                DrlAndEvaluationUtil.resolveDashboardWidgetScope(principal.getRoles());

        String normalizedKhoa = normalizeFilter(maKhoaParam);
        String normalizedCohort = normalizeFilter(nienKhoaParam);
        String resolvedSemester;
        try (Connection conn = DataSourceProvider.getConnection()) {
            resolvedSemester = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyParam);
        }
        if (resolvedSemester == null) {
            resolvedSemester = (maHocKyParam != null && !maHocKyParam.isBlank()) ? maHocKyParam.trim() : "ALL";
        }

        final String sem = resolvedSemester;
        String cacheKey = sem + "|" + normalizedKhoa + "|" + normalizedCohort + "|" + scope.scopeMask;
        long nowMs = System.currentTimeMillis();

        if (!bypassCache) {
            CacheEntry cached = cache.get(cacheKey);
            if (cached != null && nowMs < cached.expiresAtMs) {
                Map<String, Object> resp = new LinkedHashMap<>(cached.payload);
                resp.put("cacheHit", true);
                return resp;
            }
        }

        Map<String, Object> fresh = loadDashboardFromDb(sem, normalizedKhoa, normalizedCohort, scope);
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            evictExpired(nowMs);
        }
        cache.put(cacheKey, new CacheEntry(Collections.unmodifiableMap(new LinkedHashMap<>(fresh)), nowMs + CACHE_TTL_MS));

        Map<String, Object> resp = new LinkedHashMap<>(fresh);
        resp.put("cacheHit", false);
        return resp;
    }

    private Map<String, Object> loadDashboardFromDb(String maHocKy, String maKhoa, String nienKhoa,
                                                    DrlAndEvaluationUtil.BiWidgetScope scope) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            AnalyticsDao dao = AnalyticsDao.getInstance();

            Map<String, Object> acad = scope.showAcademicBlock
                    ? dao.queryAcademicBlock(conn, maHocKy, maKhoa, nienKhoa) : null;
            Map<String, Object> fin = scope.showFinanceBlock
                    ? dao.queryFinanceBlock(conn, maHocKy, maKhoa, nienKhoa) : null;
            Map<String, Object> ctsv = scope.showCtsvBlock
                    ? dao.queryCtsvBlock(conn, maHocKy, maKhoa, nienKhoa) : null;

            List<Map<String, Object>> semesters = MasterDataDao.getInstance().listSemesters();
            List<Map<String, Object>> faculties = MasterDataDao.getInstance().listFaculties("Đang áp dụng", null);

            List<Map<String, Object>> bghPendingDecisions = scope.executiveBgh
                    ? ApprovalDao.getInstance().listProposals(null, "BGH", null, 0, 15, "DESC").getItems()
                    : List.of();
            List<Map<String, Object>> recentAudits = scope.executiveBgh
                    ? AuditLogDao.getInstance().search(null, null, null, null, null, null, null, 0, 15, "DESC").getItems()
                    : List.of();

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("selectedSemester", maHocKy);
            out.put("selectedFaculty", maKhoa);
            out.put("selectedCohort", nienKhoa);
            out.put("showAcademicBlock", scope.showAcademicBlock);
            out.put("showFinanceBlock", scope.showFinanceBlock);
            out.put("showCtsvBlock", scope.showCtsvBlock);
            out.put("scopeMask", scope.scopeMask);
            out.put("cacheTtlSeconds", CACHE_TTL_MS / 1000L);
            out.put("generatedAt", TimeUtil.nowIso());
            out.put("semesters", semesters);
            out.put("faculties", faculties);

            // Structured FRS Table 8.7 blocks (null when outside caller's Role scope)
            out.put("kpi1Academic", acad);
            out.put("kpi2Finance", fin);
            out.put("kpi3Ctsv", ctsv);

            // Flat top-level aliases matching Portal 2 DashboardBiViewModel
            out.put("totalActiveStudents", acad != null ? acad.get("totalActiveStudents") : 0);
            out.put("totalLecturers", acad != null ? acad.get("totalLecturers") : 0);
            out.put("totalOpenSections", acad != null ? acad.get("totalOpenSections") : 0);
            out.put("graduationPassRate", acad != null ? acad.get("graduationPassRate") : BigDecimal.ZERO);
            out.put("pendingApprovalsTpdt", acad != null ? acad.get("pendingApprovalsTpdt") : 0);
            out.put("pendingDecisionsBgh", acad != null ? acad.get("pendingDecisionsBgh") : 0);
            out.put("pendingAccountProvisions", acad != null ? acad.get("pendingAccountProvisions") : 0);

            out.put("confirmedRevenueBillion", fin != null ? fin.get("confirmedRevenueBillion") : BigDecimal.ZERO);
            out.put("collectionPercent", fin != null ? fin.get("collectionPercent") : BigDecimal.ZERO);
            out.put("feeLockedStudents", fin != null ? fin.get("feeLockedStudents") : 0);
            out.put("overdue24hTransactions", fin != null ? fin.get("overdue24hTransactions") : 0);
            out.put("pendingTransactions", fin != null ? fin.get("pendingTransactions") : 0);

            out.put("bhytApprovedCount", ctsv != null ? ctsv.get("bhytApprovedCount") : 0);
            out.put("policyExemptionCount", ctsv != null ? ctsv.get("policyExemptionCount") : 0);

            out.put("bghPendingDecisions", bghPendingDecisions);
            out.put("recentAudits", recentAudits);
            return out;
        }
    }

    private void evictExpired(long nowMs) {
        cache.entrySet().removeIf(e -> nowMs >= e.getValue().expiresAtMs);
    }

    private static String normalizeFilter(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return "ALL";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }
}
