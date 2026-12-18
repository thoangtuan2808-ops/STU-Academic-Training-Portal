package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.RegistrationDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * High-concurrency Course Registration Service (UC-23 | API-055..057 | SSD-02, BR-05, BR-06, BR-22):
 * - API-055: Lists open sections via RCSI with auto-labeling (Học mới / Học lại / Học cải thiện / block B,A).
 * - API-056: Evaluates strictly 3 BR-05 conditions (NO prerequisite checks!) then acquires seat atomically
 *            via Optimistic Concurrency Control (RowVersion). Rolls back with 409 ERR-REG-002 on race/full.
 * - API-057: Soft-cancels registration in-window ('Đã hủy đăng ký'), decrements seat, recalculates tuition.
 */
public class RegistrationService {

    private static volatile RegistrationService instance;

    public static RegistrationService getInstance() {
        if (instance == null) {
            synchronized (RegistrationService.class) {
                if (instance == null) {
                    instance = new RegistrationService();
                }
            }
        }
        return instance;
    }

    /**
     * API-055: GET /api/v1/registrations/open-sections (RCSI non-blocking read).
     */
    public Map<String, Object> listOpenSectionsForStudent(AuthPrincipal principal, String requestedMaHK) throws Exception {
        String maSV = principal.getMaTaiKhoan();

        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            String maHK = (requestedMaHK == null || requestedMaHK.isBlank())
                    ? StudentDao.getInstance().findCurrentActiveSemesterCode(conn)
                    : requestedMaHK.trim().toUpperCase(Locale.ROOT);
            Map<String, Object> sem = maHK == null ? null : MasterDataDao.getInstance().findSemesterById(conn, maHK);
            if (sem == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ đăng ký học phần.");
            }
            BigDecimal donGiaTC = (BigDecimal) sem.get("donGiaTinChi");

            List<RegistrationDao.SectionDetailForReg> openSections =
                    RegistrationDao.getInstance().listOpenSectionsInSemester(conn, maHK);
            Map<String, List<RegistrationRuleEvaluator.LockedGradeAttempt>> gradeHistory =
                    RegistrationDao.getInstance().loadLockedGradeHistoryByCourse(conn, maSV);
            List<RegistrationDao.RegistrationRecord> myRegs =
                    RegistrationDao.getInstance().listStudentRegistrationsInSemester(conn, maSV, maHK);

            Map<String, RegistrationDao.SectionDetailForReg> sectionByCode = new LinkedHashMap<>();
            for (RegistrationDao.SectionDetailForReg s : openSections) {
                sectionByCode.put(s.maLHP, s);
            }

            int tongTinChi = 0;
            BigDecimal hocPhiTamTinh = BigDecimal.ZERO;
            java.util.Set<String> activeRegisteredLhps = new java.util.HashSet<>();
            List<Map<String, Object>> regDtos = new ArrayList<>();

            for (RegistrationDao.RegistrationRecord r : myRegs) {
                BigDecimal fee = RegistrationRuleEvaluator.calculateTuitionVnd(r.soTinChi, donGiaTC, r.heSoHocPhi);
                if ("Đã đăng ký".equals(r.trangThaiDK)) {
                    tongTinChi += r.soTinChi;
                    hocPhiTamTinh = hocPhiTamTinh.add(fee);
                    activeRegisteredLhps.add(r.maLHP);
                }
                Map<String, Object> rMap = new LinkedHashMap<>();
                rMap.put("maDK_KQHT", r.maDK_KQHT);
                rMap.put("maHocKy", r.maHocKy);
                rMap.put("maLHP", r.maLHP);
                rMap.put("maMonHoc", r.maMonHoc);
                rMap.put("tenMonHoc", r.tenMonHoc);
                rMap.put("soTinChi", r.soTinChi);
                rMap.put("heSoHocPhi", r.heSoHocPhi);
                rMap.put("coPhanLoai", r.coPhanLoai);
                rMap.put("trangThaiDK", r.trangThaiDK);
                rMap.put("ngayDangKy", r.ngayDangKy);
                rMap.put("hocPhiMon", fee);
                RegistrationDao.SectionDetailForReg matched = sectionByCode.get(r.maLHP);
                if (matched != null) {
                    rMap.put("section", toOpenSectionDto(matched, null, true, donGiaTC));
                } else {
                    ScheduleConflictUtil.DayPeriodSpec dp = ScheduleConflictUtil.parseThuTietSoTiet(r.thuTietBDSoTiet);
                    Map<String, Object> secFallback = new LinkedHashMap<>();
                    secFallback.put("maLHP", r.maLHP);
                    secFallback.put("maHocKy", r.maHocKy);
                    secFallback.put("maMonHoc", r.maMonHoc);
                    secFallback.put("tenMonHoc", r.tenMonHoc);
                    secFallback.put("soTinChi", r.soTinChi);
                    secFallback.put("heSoHocPhi", r.heSoHocPhi);
                    secFallback.put("maPhong", r.maPhong);
                    secFallback.put("thuTietBDSoTiet", r.thuTietBDSoTiet);
                    secFallback.put("thu", dp.getThu());
                    secFallback.put("tietBD", dp.getTietBD());
                    secFallback.put("soTiet", dp.getSoTiet());
                    secFallback.put("tuanHoc", r.tuanHoc);
                    secFallback.put("trangThaiLHP", r.trangThaiLHP);
                    rMap.put("section", secFallback);
                }
                regDtos.add(rMap);
            }

            List<Map<String, Object>> sectionDtos = new ArrayList<>();
            for (RegistrationDao.SectionDetailForReg s : openSections) {
                RegistrationRuleEvaluator.CourseClassification cls =
                        RegistrationRuleEvaluator.classifyCourse(gradeHistory.get(s.maMonHoc));
                sectionDtos.add(toOpenSectionDto(s, cls, activeRegisteredLhps.contains(s.maLHP), donGiaTC));
            }

            String studentStatus = String.valueOf(sv.get("trangThaiHocVu"));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("semester", sem);
            out.put("studentStatus", studentStatus);
            out.put("tranTinChi", RegistrationRuleEvaluator.maxCreditsForStatus(studentStatus));
            out.put("tongTinChi", tongTinChi);
            out.put("hocPhiTamTinh", hocPhiTamTinh);
            out.put("sections", sectionDtos);
            out.put("myRegistrations", regDtos);
            return out;
        }
    }

    /**
     * API-056: POST /api/v1/registrations (SSD-02 | BR-05 3 Conditions | BR-06 RowVersion Optimistic Lock).
     */
    public Map<String, Object> registerCourseSection(AuthPrincipal principal, String maLHPRaw, String rowVersionStr)
            throws Exception {
        String maSV = principal.getMaTaiKhoan();
        if (maLHPRaw == null || maLHPRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng chọn mã lớp học phần (maLHP).");
        }
        String maLHP = maLHPRaw.trim().toUpperCase(Locale.ROOT);
        byte[] expectedRowVersion = ValidationUtil.decodeRowVersionOrThrow(rowVersionStr);

        return DataSourceProvider.inTransaction(conn -> {
            // 1. Load Student, Target Section, and Semester
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            RegistrationDao.SectionDetailForReg target =
                    RegistrationDao.getInstance().findSectionForRegistration(conn, maLHP);
            if (target == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, target.maHocKy);
            if (sem == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + target.maHocKy + "].");
            }

            // 2. Validate Student Eligibility & Open Registration Window (ERR-REG-001)
            String studentStatus = String.valueOf(sv.get("trangThaiHocVu"));
            RegistrationRuleEvaluator.RegistrationWindow window = buildWindowFromSemester(sem);
            RegistrationRuleEvaluator.validateStudentEligibilityAndPeriod(
                    studentStatus, String.valueOf(sem.get("trangThaiDotDK")), TimeUtil.nowLocal(), window
            );

            // 3. Load student locked history (for B/A improvement block ERR-REG-005) & active registrations in semester
            Map<String, List<RegistrationRuleEvaluator.LockedGradeAttempt>> gradeHistory =
                    RegistrationDao.getInstance().loadLockedGradeHistoryByCourse(conn, maSV);
            List<RegistrationDao.RegistrationRecord> myRegs =
                    RegistrationDao.getInstance().listStudentRegistrationsInSemester(conn, maSV, target.maHocKy);

            List<RegistrationRuleEvaluator.SectionSnapshot> activeSnapshots = new ArrayList<>();
            int activeCreditsBefore = 0;
            for (RegistrationDao.RegistrationRecord r : myRegs) {
                if (!"Đã đăng ký".equals(r.trangThaiDK)) continue;
                ScheduleConflictUtil.DayPeriodSpec rdp = ScheduleConflictUtil.parseThuTietSoTiet(r.thuTietBDSoTiet);
                Set<Integer> rWeeks = ScheduleConflictUtil.parseWeeks(r.tuanHoc);
                activeSnapshots.add(new RegistrationRuleEvaluator.SectionSnapshot(
                        r.maLHP, r.maMonHoc, r.tenMonHoc, r.soTinChi,
                        rdp.getThu(), rdp.getTietBD(), rdp.getSoTiet(), rWeeks,
                        0, 1, r.trangThaiLHP
                ));
                activeCreditsBefore += r.soTinChi;
            }

            RegistrationRuleEvaluator.SectionSnapshot targetSnap = new RegistrationRuleEvaluator.SectionSnapshot(
                    target.maLHP, target.maMonHoc, target.tenMonHoc, target.soTinChi,
                    target.thu, target.tietBD, target.soTiet, ScheduleConflictUtil.parseWeeks(target.tuanHoc),
                    target.siSoHienTai, target.siSoToiDa, target.trangThaiLHP
            );

            // 4. Sequentially check improvement block (ERR-REG-005) & EXACTLY 3 BR-05 conditions (NO prerequisites!)
            String coPhanLoai = RegistrationRuleEvaluator.evaluateRegistrationRules(
                    targetSnap, activeSnapshots, gradeHistory.get(target.maMonHoc), studentStatus
            );

            // 5. Optimistic Concurrency Control UPDATE (BR-06 / AC-06):
            //    UPDATE LOP_HOC_PHAN SET SiSoHienTai = SiSoHienTai + 1
            //    WHERE MaLHP = ? AND RowVersion = ? AND SiSoHienTai < SiSoToiDa AND TrangThaiLHP = N'Mở đăng ký'
            int affected = RegistrationDao.getInstance()
                    .incrementSeatWithRowVersion(conn, maLHP, expectedRowVersion);
            if (affected == 0) {
                // Triggers automatic transaction ROLLBACK via DataSourceProvider.inTransaction
                throw AppException.of(ErrorCodes.ERR_REG_002,
                        "Lớp học phần " + maLHP + " vừa đầy chỗ hoặc dữ liệu sĩ số vừa thay đổi, vui lòng chọn nhóm lớp khác.");
            }

            // 6. Insert (or reactivate soft-cancelled) registration record
            long maDK = RegistrationDao.getInstance().upsertActiveRegistration(conn, maSV, maLHP, coPhanLoai);

            // 7. Recalculate provisional tuition using SoTinChi * DonGiaTinChi * HeSoHocPhi
            BigDecimal donGiaTC = (BigDecimal) sem.get("donGiaTinChi");
            BigDecimal hocPhiMon = RegistrationRuleEvaluator.calculateTuitionVnd(target.soTinChi, donGiaTC, target.heSoHocPhi);
            BigDecimal hocPhiTamTinh = RegistrationDao.getInstance()
                    .recalculateAndSyncProvisionalTuition(conn, maSV, target.maHocKy, donGiaTC);

            RegistrationDao.SectionDetailForReg refreshed =
                    RegistrationDao.getInstance().findSectionForRegistration(conn, maLHP);

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maDK_KQHT", maDK);
            out.put("maHocKy", target.maHocKy);
            out.put("maLHP", maLHP);
            out.put("maMonHoc", target.maMonHoc);
            out.put("tenMonHoc", target.tenMonHoc);
            out.put("coPhanLoai", coPhanLoai);
            out.put("trangThaiDK", "Đã đăng ký");
            out.put("siSo", refreshed.siSoHienTai + "/" + refreshed.siSoToiDa);
            out.put("siSoHienTai", refreshed.siSoHienTai);
            out.put("siSoToiDa", refreshed.siSoToiDa);
            out.put("rowVersion", refreshed.rowVersionBase64);
            out.put("tongTinChiKy", activeCreditsBefore + target.soTinChi);
            out.put("hocPhiMon", hocPhiMon);
            out.put("hocPhiTamTinh", hocPhiTamTinh);
            return out;
        });
    }

    /**
     * API-057: PUT /api/v1/registrations/{maDK}/cancel (Soft-delete per BR-22, decrements seat & updates provisional tuition).
     */
    public Map<String, Object> cancelRegistration(AuthPrincipal principal, long maDK_KQHT) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        return DataSourceProvider.inTransaction(conn -> {
            RegistrationDao.RegistrationRecord rec = RegistrationDao.getInstance().findRegistrationById(conn, maDK_KQHT);
            if (rec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lượt đăng ký học phần #" + maDK_KQHT + ".");
            }
            if (!maSV.equalsIgnoreCase(rec.maSV)) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn không có quyền hủy lượt đăng ký học phần của sinh viên khác.");
            }
            if (!"Đã đăng ký".equals(rec.trangThaiDK)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Lượt đăng ký #" + maDK_KQHT + " không ở trạng thái 'Đã đăng ký' (" + rec.trangThaiDK + ").");
            }

            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, rec.maHocKy);
            if (sem == null || !RegistrationRuleEvaluator.isOpenPhase(String.valueOf(sem.get("trangThaiDotDK")))
                    || !"Mở đăng ký".equals(rec.trangThaiLHP)) {
                throw AppException.of(ErrorCodes.ERR_REG_001,
                        "Hết thời hạn hủy đăng ký học phần hoặc lớp học phần đã chốt sổ.");
            }

            // BR-22 Soft Delete ONLY: UPDATE TrangThaiDK = N'Đã hủy đăng ký'
            int cancelled = RegistrationDao.getInstance().softCancelRegistration(conn, maDK_KQHT);
            if (cancelled == 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Lượt đăng ký đã được hủy trước đó.");
            }
            RegistrationDao.getInstance().decrementSectionSeat(conn, rec.maLHP);

            BigDecimal donGiaTC = (BigDecimal) sem.get("donGiaTinChi");
            BigDecimal hocPhiTamTinh = RegistrationDao.getInstance()
                    .recalculateAndSyncProvisionalTuition(conn, maSV, rec.maHocKy, donGiaTC);

            List<RegistrationDao.RegistrationRecord> remaining =
                    RegistrationDao.getInstance().listStudentRegistrationsInSemester(conn, maSV, rec.maHocKy);
            int remainingCredits = 0;
            for (RegistrationDao.RegistrationRecord r : remaining) {
                if ("Đã đăng ký".equals(r.trangThaiDK)) remainingCredits += r.soTinChi;
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maDK_KQHT", rec.maDK_KQHT);
            out.put("maLHP", rec.maLHP);
            out.put("maMonHoc", rec.maMonHoc);
            out.put("trangThaiDK", "Đã hủy đăng ký");
            out.put("tongTinChiKy", remainingCredits);
            out.put("hocPhiTamTinh", hocPhiTamTinh);
            return out;
        });
    }

    private static Map<String, Object> toOpenSectionDto(RegistrationDao.SectionDetailForReg s,
                                                        RegistrationRuleEvaluator.CourseClassification cls,
                                                        boolean alreadyRegistered,
                                                        BigDecimal donGiaTC) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maLHP", s.maLHP);
        m.put("maHocKy", s.maHocKy);
        m.put("maMonHoc", s.maMonHoc);
        m.put("tenMonHoc", s.tenMonHoc);
        m.put("soTinChi", s.soTinChi);
        m.put("heSoHocPhi", s.heSoHocPhi);
        m.put("hocPhiDuKien", RegistrationRuleEvaluator.calculateTuitionVnd(s.soTinChi, donGiaTC, s.heSoHocPhi));
        m.put("maPhong", s.maPhong);
        m.put("maGV", s.maGV);
        m.put("giangVien", s.tenGV);
        m.put("tenGV", s.tenGV);
        m.put("thuTietBDSoTiet", s.thuTietBDSoTiet);
        m.put("thu", s.thu);
        m.put("tietBD", s.tietBD);
        m.put("soTiet", s.soTiet);
        m.put("tuanHoc", s.tuanHoc);
        m.put("siSoHienTai", s.siSoHienTai);
        m.put("siSoToiDa", s.siSoToiDa);
        m.put("rowVersion", s.rowVersionBase64);
        m.put("trangThaiLHP", s.trangThaiLHP);
        m.put("alreadyRegistered", alreadyRegistered);
        if (cls != null) {
            Map<String, Object> clsMap = new LinkedHashMap<>();
            clsMap.put("label", cls.getLabel());
            clsMap.put("blocked", cls.isBlocked());
            clsMap.put("highestLetter", cls.getHighestLetter());
            clsMap.put("highestScore", cls.getHighestScore());
            m.put("classification", clsMap);
        }
        return m;
    }

    private static RegistrationRuleEvaluator.RegistrationWindow buildWindowFromSemester(Map<String, Object> sem) {
        LocalDateTime d1Start = parseIsoSafe(sem.get("dotChinhStart"), false);
        LocalDateTime d1End = parseIsoSafe(sem.get("dotChinhEnd"), true);
        LocalDateTime d2Start = parseIsoSafe(sem.get("dotDieuChinhStart"), false);
        LocalDateTime d2End = parseIsoSafe(sem.get("dotDieuChinhEnd"), true);
        return new RegistrationRuleEvaluator.RegistrationWindow(d1Start, d1End, d2Start, d2End);
    }

    private static LocalDateTime parseIsoSafe(Object obj, boolean endOfDay) {
        if (obj == null) return null;
        String s = String.valueOf(obj).trim();
        if (s.isEmpty()) return null;
        try {
            return TimeUtil.parseIsoToLocalVn(s, endOfDay);
        } catch (Exception e) {
            return null;
        }
    }
}
