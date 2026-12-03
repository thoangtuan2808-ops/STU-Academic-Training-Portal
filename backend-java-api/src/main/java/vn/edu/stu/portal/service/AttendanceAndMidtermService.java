package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AttendanceAndMidtermDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business service for Module 6 Part A: Session Attendance (BR-12) & Midterm/Process Grades (UC-31, UC-32 | API-073..076).
 */
public class AttendanceAndMidtermService {

    private static final Set<String> VALID_ATTENDANCE_STATUSES = Set.of(
            "Có mặt", "Đi trễ", "Vắng có phép", "Vắng không phép"
    );

    private static volatile AttendanceAndMidtermService instance;

    public static AttendanceAndMidtermService getInstance() {
        if (instance == null) {
            synchronized (AttendanceAndMidtermService.class) {
                if (instance == null) {
                    instance = new AttendanceAndMidtermService();
                }
            }
        }
        return instance;
    }

    public List<Map<String, Object>> listMyTeachingClasses(AuthPrincipal principal, String maHocKy) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return AttendanceAndMidtermDao.getInstance()
                    .listLecturerClassesWithRoster(conn, principal.getMaTaiKhoan(), maHocKy);
        }
    }

    // ==================== API-073: Session Attendance (BR-12: 02 Late = 01 Unexcused Absence) ====================

    public Map<String, Object> getAttendance(AuthPrincipal principal, String maLHPRaw, Integer buoiSo) throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        try (Connection conn = DataSourceProvider.getConnection()) {
            AttendanceAndMidtermDao.SectionMeta meta = loadAndVerifyLecturerOwner(conn, maLHP, principal);
            return AttendanceAndMidtermDao.getInstance().buildSectionFullPayload(conn, meta, buoiSo);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> saveAttendance(AuthPrincipal principal, String maLHPRaw, Map<String, Object> body)
            throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        Object itemsObj = body.get("items");
        if (!(itemsObj instanceof List<?>) || ((List<?>) itemsObj).isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Danh sách điểm danh (items) không được để trống.");
        }
        List<Map<String, Object>> items = (List<Map<String, Object>>) itemsObj;

        Integer requestedBuoi = parseNullableInt(body.get("buoiSo"));
        String ngayHocStr = body.get("ngayHoc") == null ? null : String.valueOf(body.get("ngayHoc")).trim();
        LocalDate ngayHoc = (ngayHocStr == null || ngayHocStr.isBlank())
                ? TimeUtil.today()
                : ValidationUtil.parseIsoDateOrThrow(ngayHocStr, "ngayHoc");

        return DataSourceProvider.inTransaction(conn -> {
            AttendanceAndMidtermDao.SectionMeta meta = loadAndVerifyLecturerOwner(conn, maLHP, principal);
            if (meta.coKhoaDiemDanhCuoi || !"Đang học".equals(meta.trangThaiLHP)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Lớp học phần [" + maLHP + "] đã khóa điểm danh buổi cuối hoặc không ở trạng thái Đang học.");
            }

            int buoiSo = requestedBuoi != null ? requestedBuoi
                    : Math.max(1, AttendanceAndMidtermDao.getInstance().findMaxSessionNumber(conn, maLHP));
            if (buoiSo < 1) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Số thứ tự buổi học (buoiSo) phải >= 1.");
            }

            // Use approved makeup period count if ngayHoc matches an approved PHIEU_DAY_BU, else section standard periods
            Integer makeupPeriods = AttendanceAndMidtermDao.getInstance()
                    .findApprovedMakeupPeriodsOnDate(conn, maLHP, ngayHoc);
            int soTietBuoi = makeupPeriods != null ? makeupPeriods : meta.soTietBuoi;

            for (Map<String, Object> item : items) {
                Long maDK = parseNullableLong(item.get("maDK_KQHT"));
                String status = item.get("trangThaiChuyenCan") == null ? ""
                        : String.valueOf(item.get("trangThaiChuyenCan")).trim();
                if (maDK == null || !VALID_ATTENDANCE_STATUSES.contains(status)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Dữ liệu điểm danh không hợp lệ (trạng thái chỉ nhận: Có mặt, Đi trễ, Vắng có phép, Vắng không phép).");
                }
                if (!AttendanceAndMidtermDao.getInstance().isActiveRegistrationInSection(conn, maDK, maLHP)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Lượt đăng ký #" + maDK + " không thuộc lớp học phần [" + maLHP + "].");
                }
                AttendanceAndMidtermDao.getInstance()
                        .upsertAttendanceSession(conn, maDK, buoiSo, ngayHoc, soTietBuoi, status);
                AttendanceAndMidtermDao.getInstance()
                        .recomputeAndUpdateRegistrationAttendance(conn, maDK, meta.soTietBuoi, meta.tongSoTietMon);
            }

            AttendanceAndMidtermDao.SectionMeta refreshed = AttendanceAndMidtermDao.getInstance().findSectionMeta(conn, maLHP);
            return AttendanceAndMidtermDao.getInstance().buildSectionFullPayload(conn, refreshed, buoiSo);
        });
    }

    // ==================== API-074: Lock Final Attendance -> 'Chờ điểm thi' ====================

    public Map<String, Object> lockFinalAttendance(AuthPrincipal principal, String maLHPRaw) throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        return DataSourceProvider.inTransaction(conn -> {
            AttendanceAndMidtermDao.SectionMeta meta = loadAndVerifyLecturerOwner(conn, maLHP, principal);
            if (meta.coKhoaDiemDanhCuoi) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Điểm danh buổi cuối của lớp [" + maLHP + "] đã được khóa trước đó.");
            }
            if (!"Đang học".equals(meta.trangThaiLHP)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Chỉ được khóa điểm danh buổi cuối cho lớp đang ở trạng thái 'Đang học' (hiện tại: " + meta.trangThaiLHP + ").");
            }

            AttendanceAndMidtermDao.getInstance().lockFinalAttendanceAndAdvanceSection(conn, maLHP, meta.soTietBuoi);
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Khóa điểm danh buổi cuối LHP", "LOP_HOC_PHAN", maLHP,
                    Map.of("trangThaiLHP", meta.trangThaiLHP, "coKhoaDiemDanhCuoi", false),
                    Map.of("trangThaiLHP", "Chờ điểm thi", "coKhoaDiemDanhCuoi", true),
                    "Khóa điểm danh cuối & chuyển trạng thái LHP sang Chờ điểm thi (UC-31 / API-074).");

            AttendanceAndMidtermDao.SectionMeta refreshed = AttendanceAndMidtermDao.getInstance().findSectionMeta(conn, maLHP);
            return AttendanceAndMidtermDao.getInstance().buildSectionFullPayload(conn, refreshed, null);
        });
    }

    // ==================== API-075 & API-076: Midterm & Process Grades ====================

    public Map<String, Object> getMidtermGrades(AuthPrincipal principal, String maLHPRaw) throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        try (Connection conn = DataSourceProvider.getConnection()) {
            AttendanceAndMidtermDao.SectionMeta meta = loadAndVerifyLecturerOwner(conn, maLHP, principal);
            return AttendanceAndMidtermDao.getInstance().buildSectionFullPayload(conn, meta, null);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> saveMidtermGrades(AuthPrincipal principal, String maLHPRaw, Map<String, Object> body)
            throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        Object gradesObj = body.get("grades");
        if (!(gradesObj instanceof List<?>) || ((List<?>) gradesObj).isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Danh sách điểm quá trình/giữa kỳ (grades) không được để trống.");
        }
        List<Map<String, Object>> grades = (List<Map<String, Object>>) gradesObj;

        return DataSourceProvider.inTransaction(conn -> {
            AttendanceAndMidtermDao.SectionMeta meta = loadAndVerifyLecturerOwner(conn, maLHP, principal);
            if (!"Đang học".equals(meta.trangThaiLHP) && !"Chờ điểm thi".equals(meta.trangThaiLHP)) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Lớp [" + maLHP + "] không ở trạng thái cho phép nhập điểm QT/GK (" + meta.trangThaiLHP + ").");
            }
            if (meta.coKhoaDiemQTGK || meta.coKhoaDiem) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002);
            }

            for (Map<String, Object> g : grades) {
                Long maDK = parseNullableLong(g.get("maDK_KQHT"));
                if (maDK == null || !AttendanceAndMidtermDao.getInstance().isActiveRegistrationInSection(conn, maDK, maLHP)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Lượt đăng ký #" + maDK + " không thuộc lớp học phần [" + maLHP + "].");
                }
                BigDecimal qt = parseScoreVal05(g.get("diemQT"), "diemQT");
                BigDecimal gk = parseScoreVal05(g.get("diemGK"), "diemGK");
                AttendanceAndMidtermDao.getInstance().updateMidtermGrades(conn, maDK, maLHP, qt, gk);
            }

            AttendanceAndMidtermDao.SectionMeta refreshed = AttendanceAndMidtermDao.getInstance().findSectionMeta(conn, maLHP);
            return AttendanceAndMidtermDao.getInstance().buildSectionFullPayload(conn, refreshed, null);
        });
    }

    public Map<String, Object> lockMidtermGrades(AuthPrincipal principal, String maLHPRaw) throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        return DataSourceProvider.inTransaction(conn -> {
            AttendanceAndMidtermDao.SectionMeta meta = loadAndVerifyLecturerOwner(conn, maLHP, principal);
            if (!"Đang học".equals(meta.trangThaiLHP) && !"Chờ điểm thi".equals(meta.trangThaiLHP)) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002);
            }
            if (meta.coKhoaDiemQTGK || meta.coKhoaDiem) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002);
            }

            GradeCalculationUtil.GradeWeights w = GradeCalculationUtil.parseWeights(meta.tyTrongQtGkCk);
            List<String> missing = AttendanceAndMidtermDao.getInstance()
                    .findStudentsMissingMidtermGrades(conn, maLHP, w.getQt() > 0, w.getGk() > 0);
            if (!missing.isEmpty()) {
                throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                        "Chưa thể khóa điểm QT/GK! Còn " + missing.size() + " sinh viên chưa đủ điểm thành phần: "
                                + String.join(", ", missing.subList(0, Math.min(5, missing.size()))));
            }

            int lockedCount = AttendanceAndMidtermDao.getInstance().lockMidtermGrades(conn, maLHP);
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Khóa Điểm Quá trình & Giữa kỳ", "DANG_KY_VA_KET_QUA_HOC_TAP", maLHP,
                    Map.of("coKhoaDiemQTGK", false),
                    Map.of("coKhoaDiemQTGK", true, "lockedRows", lockedCount),
                    "Khóa và công bố điểm QT/GK lên cổng Sinh viên (UC-32 / API-076).");

            AttendanceAndMidtermDao.SectionMeta refreshed = AttendanceAndMidtermDao.getInstance().findSectionMeta(conn, maLHP);
            return AttendanceAndMidtermDao.getInstance().buildSectionFullPayload(conn, refreshed, null);
        });
    }

    // ==================== Helpers ====================

    private static AttendanceAndMidtermDao.SectionMeta loadAndVerifyLecturerOwner(
            Connection conn, String maLHP, AuthPrincipal principal) throws Exception {
        AttendanceAndMidtermDao.SectionMeta meta = AttendanceAndMidtermDao.getInstance().findSectionMeta(conn, maLHP);
        if (meta == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
        }
        if (meta.maGV == null || !meta.maGV.equalsIgnoreCase(principal.getMaTaiKhoan())) {
            throw AppException.of(ErrorCodes.ERR_RBAC_003,
                    "Bạn không phải giảng viên được phân công phụ trách lớp học phần [" + maLHP + "].");
        }
        return meta;
    }

    private static BigDecimal parseScoreVal05(Object raw, String field) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        BigDecimal score;
        try {
            score = new BigDecimal(s.replace(',', '.'));
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm [" + field + "] không đúng định dạng số.");
        }
        if (!ValidationUtil.isValidScoreRange(score)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm [" + field + "] phải nằm trong khoảng [0.00..10.00] (VAL-05).");
        }
        return score;
    }

    private static String requireCode(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã [" + field + "].");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static Integer parseNullableInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return null;
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị số nguyên không hợp lệ: " + s); }
    }

    private static Long parseNullableLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return null;
        try { return Long.parseLong(s); }
        catch (NumberFormatException e) { throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị mã định danh không hợp lệ: " + s); }
    }
}
