package vn.edu.stu.portal.dao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only RCSI Analytics DAO for Executive BI Dashboard (UC-44 | API-106 | EXEC-01, NFR-05):
 * - STRICT EXEC-01 Finance: ONLY GIAO_DICH_VIETQR.TrangThai = N'Đã xác nhận' counted in confirmed revenue.
 * - STRICT EXEC-01 Grades:  ONLY DANG_KY_VA_KET_QUA_HOC_TAP.CoKhoaDiem = 1 counted in grade distributions.
 */
public class AnalyticsDao {

    private static volatile AnalyticsDao instance;

    public static AnalyticsDao getInstance() {
        if (instance == null) {
            synchronized (AnalyticsDao.class) {
                if (instance == null) {
                    instance = new AnalyticsDao();
                }
            }
        }
        return instance;
    }

    // ==================== KPI 1 & KPI 3 (Academic / Grades / Graduation) ====================

    public Map<String, Object> queryAcademicBlock(Connection conn, String maHocKy, String maKhoa, String nienKhoa)
            throws SQLException {
        boolean filterKhoa = isActiveFilter(maKhoa);
        boolean filterCohort = isActiveFilter(nienKhoa);

        // 1A. Distribution across all 6 TrangThaiHocVu
        Map<String, Integer> statusDist = new LinkedHashMap<>();
        statusDist.put("Đang học", 0);
        statusDist.put("Cảnh báo học vụ", 0);
        statusDist.put("Bảo lưu", 0);
        statusDist.put("Thôi học", 0);
        statusDist.put("Đủ điều kiện tốt nghiệp", 0);
        statusDist.put("Đã tốt nghiệp", 0);

        StringBuilder sqlStatus = new StringBuilder(
                "SELECT sv.TrangThaiHocVu, COUNT(*) AS Cnt "
                        + "FROM dbo.SINH_VIEN sv "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (filterKhoa) {
            sqlStatus.append(" AND n.MaKhoa = ? ");
            params.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlStatus.append(" AND lhc.NienKhoa = ? ");
            params.add(nienKhoa.trim());
        }
        sqlStatus.append(" GROUP BY sv.TrangThaiHocVu");

        int totalStudents = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlStatus.toString())) {
            bindStrings(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String st = rs.getNString("TrangThaiHocVu");
                    int c = rs.getInt("Cnt");
                    statusDist.put(st, c);
                    totalStudents += c;
                }
            }
        }
        int totalActiveStudents = statusDist.getOrDefault("Đang học", 0)
                + statusDist.getOrDefault("Cảnh báo học vụ", 0)
                + statusDist.getOrDefault("Đủ điều kiện tốt nghiệp", 0);

        // 1B. Warning rate by Faculty
        StringBuilder sqlWarnByFaculty = new StringBuilder(
                "SELECT k.MaKhoa, k.TenKhoa, COUNT(*) AS TongSV, "
                        + "SUM(CASE WHEN sv.TrangThaiHocVu = N'Cảnh báo học vụ' THEN 1 ELSE 0 END) AS SoSVCanhBao "
                        + "FROM dbo.SINH_VIEN sv "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "INNER JOIN dbo.KHOA k ON k.MaKhoa = n.MaKhoa "
                        + "WHERE 1=1 ");
        List<String> wfParams = new ArrayList<>();
        if (filterKhoa) {
            sqlWarnByFaculty.append(" AND k.MaKhoa = ? ");
            wfParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlWarnByFaculty.append(" AND lhc.NienKhoa = ? ");
            wfParams.add(nienKhoa.trim());
        }
        sqlWarnByFaculty.append(" GROUP BY k.MaKhoa, k.TenKhoa ORDER BY k.MaKhoa ASC");

        List<Map<String, Object>> warningByFaculty = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sqlWarnByFaculty.toString())) {
            bindStrings(ps, wfParams);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int tong = rs.getInt("TongSV");
                    int cb = rs.getInt("SoSVCanhBao");
                    BigDecimal rate = tong > 0
                            ? BigDecimal.valueOf(cb * 100.0 / tong).setScale(1, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("maKhoa", rs.getString("MaKhoa"));
                    row.put("tenKhoa", rs.getNString("TenKhoa"));
                    row.put("tongSV", tong);
                    row.put("soSVCanhBao", cb);
                    row.put("tyLeCanhBao", rate);
                    warningByFaculty.add(row);
                }
            }
        }

        // 1C. Active Lecturers & Open Course Sections
        int totalLecturers = countLecturers(conn, filterKhoa ? maKhoa.trim() : null);
        int totalOpenSections = countOpenSections(conn, maHocKy, filterKhoa ? maKhoa.trim() : null);

        // 3A. STRICT EXEC-01 Grade Distribution (ONLY CoKhoaDiem = 1)
        Map<String, Integer> gradeDist = new LinkedHashMap<>();
        gradeDist.put("A", 0);
        gradeDist.put("B", 0);
        gradeDist.put("C", 0);
        gradeDist.put("D", 0);
        gradeDist.put("F", 0);

        StringBuilder sqlGrades = new StringBuilder(
                "SELECT dk.DiemChu, COUNT(*) AS Cnt "
                        + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE dk.TrangThaiDK = N'Đã đăng ký' "
                        + "  AND dk.CoKhoaDiem = 1 "
                        + "  AND dk.DiemChu IS NOT NULL ");
        List<String> gParams = new ArrayList<>();
        if (isActiveFilter(maHocKy)) {
            sqlGrades.append(" AND lhp.MaHocKy = ? ");
            gParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlGrades.append(" AND n.MaKhoa = ? ");
            gParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlGrades.append(" AND lhc.NienKhoa = ? ");
            gParams.add(nienKhoa.trim());
        }
        sqlGrades.append(" GROUP BY dk.DiemChu");

        int totalLockedGrades = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlGrades.toString())) {
            bindStrings(ps, gParams);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String letter = rs.getString("DiemChu");
                    int c = rs.getInt("Cnt");
                    gradeDist.put(letter, c);
                    totalLockedGrades += c;
                }
            }
        }

        // 3B. Graduation 4-condition pass rate (HO_SO_XET_TOT_NGHIEP)
        StringBuilder sqlGrad = new StringBuilder(
                "SELECT COUNT(*) AS TotalEval, "
                        + "SUM(CASE WHEN hs.DatDK1_TinChi = 1 AND hs.DatDK2_MonBatBuoc_CPA = 1 "
                        + "          AND hs.DatDK3_CTXH = 1 AND hs.DatDK4_ChungChi = 1 THEN 1 ELSE 0 END) AS Passed4 "
                        + "FROM dbo.HO_SO_XET_TOT_NGHIEP hs "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = hs.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE 1=1 ");
        List<String> gradParams = new ArrayList<>();
        if (filterKhoa) {
            sqlGrad.append(" AND n.MaKhoa = ? ");
            gradParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlGrad.append(" AND lhc.NienKhoa = ? ");
            gradParams.add(nienKhoa.trim());
        }
        int gradTotal = 0;
        int gradPassed = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlGrad.toString())) {
            bindStrings(ps, gradParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    gradTotal = rs.getInt("TotalEval");
                    gradPassed = rs.getInt("Passed4");
                }
            }
        }
        BigDecimal gradPassRate = gradTotal > 0
                ? BigDecimal.valueOf(gradPassed * 100.0 / gradTotal).setScale(1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        // Approval queues count
        int pendingTpdt = countScalar(conn, "SELECT COUNT(*) FROM dbo.TO_TRINH_PHE_DUYET WHERE TrangThai = N'Chờ Trưởng P.ĐT duyệt'");
        int pendingBgh = countScalar(conn, "SELECT COUNT(*) FROM dbo.TO_TRINH_PHE_DUYET WHERE TrangThai IN (N'Chờ BGH phê duyệt', N'Chờ Ban Giám hiệu phê duyệt')");
        int pendingProv = countScalar(conn, "SELECT COUNT(*) FROM dbo.TAI_KHOAN WHERE MatKhauHash IS NULL");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalStudents", totalStudents);
        out.put("totalActiveStudents", totalActiveStudents);
        out.put("totalLecturers", totalLecturers);
        out.put("totalOpenSections", totalOpenSections);
        out.put("studentStatusDistribution", statusDist);
        out.put("warningByFaculty", warningByFaculty);
        out.put("lockedGradeDistribution", gradeDist);
        out.put("totalLockedGrades", totalLockedGrades);
        out.put("graduationTotalEvaluated", gradTotal);
        out.put("graduationPassedCount", gradPassed);
        out.put("graduationPassRate", gradPassRate);
        out.put("pendingApprovalsTpdt", pendingTpdt);
        out.put("pendingDecisionsBgh", pendingBgh);
        out.put("pendingAccountProvisions", pendingProv);
        return out;
    }

    // ==================== KPI 2: Finance Block (STRICT EXEC-01 Confirmed VietQR Only) ====================

    public Map<String, Object> queryFinanceBlock(Connection conn, String maHocKy, String maKhoa, String nienKhoa)
            throws SQLException {
        boolean filterHk = isActiveFilter(maHocKy);
        boolean filterKhoa = isActiveFilter(maKhoa);
        boolean filterCohort = isActiveFilter(nienKhoa);

        // 2A. STRICT EXEC-01: ONLY GIAO_DICH_VIETQR.TrangThai = N'Đã xác nhận' counted in confirmed revenue!
        StringBuilder sqlConfirmed = new StringBuilder(
                "SELECT COALESCE(SUM(COALESCE(qr.SoTienThucNhan, qr.SoTien)), 0) AS ConfirmedVnd, "
                        + "COUNT(*) AS ConfirmedTxCount "
                        + "FROM dbo.GIAO_DICH_VIETQR qr "
                        + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = qr.MaCongNo "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE qr.TrangThai = N'Đã xác nhận' ");
        List<String> cParams = new ArrayList<>();
        if (filterHk) {
            sqlConfirmed.append(" AND cn.MaHocKy = ? ");
            cParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlConfirmed.append(" AND n.MaKhoa = ? ");
            cParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlConfirmed.append(" AND lhc.NienKhoa = ? ");
            cParams.add(nienKhoa.trim());
        }

        BigDecimal confirmedVnd = BigDecimal.ZERO;
        int confirmedTxCount = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlConfirmed.toString())) {
            bindStrings(ps, cParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    confirmedVnd = rs.getBigDecimal("ConfirmedVnd");
                    if (confirmedVnd == null) confirmedVnd = BigDecimal.ZERO;
                    confirmedTxCount = rs.getInt("ConfirmedTxCount");
                }
            }
        }

        // 2B. Total Receivable & Pending / Overdue-24h Transactions
        StringBuilder sqlReceivable = new StringBuilder(
                "SELECT COALESCE(SUM(cn.TongPhaiThu), 0) AS TongPhaiThu, "
                        + "COALESCE(SUM(cn.ConNo), 0) AS TongConNo "
                        + "FROM dbo.CONG_NO_HOC_KY cn "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE 1=1 ");
        List<String> rParams = new ArrayList<>();
        if (filterHk) {
            sqlReceivable.append(" AND cn.MaHocKy = ? ");
            rParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlReceivable.append(" AND n.MaKhoa = ? ");
            rParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlReceivable.append(" AND lhc.NienKhoa = ? ");
            rParams.add(nienKhoa.trim());
        }

        BigDecimal totalReceivableVnd = BigDecimal.ZERO;
        BigDecimal totalRemainingVnd = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(sqlReceivable.toString())) {
            bindStrings(ps, rParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalReceivableVnd = rs.getBigDecimal("TongPhaiThu") == null ? BigDecimal.ZERO : rs.getBigDecimal("TongPhaiThu");
                    totalRemainingVnd = rs.getBigDecimal("TongConNo") == null ? BigDecimal.ZERO : rs.getBigDecimal("TongConNo");
                }
            }
        }

        // Pending & Overdue 24h VietQR counts
        StringBuilder sqlPending = new StringBuilder(
                "SELECT COUNT(*) AS PendingCnt, "
                        + "SUM(CASE WHEN qr.CoQuaHan24h = 1 THEN 1 ELSE 0 END) AS OverdueCnt "
                        + "FROM dbo.GIAO_DICH_VIETQR qr "
                        + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = qr.MaCongNo "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE qr.TrangThai = N'Chờ đối soát' ");
        List<String> pParams = new ArrayList<>();
        if (filterHk) {
            sqlPending.append(" AND cn.MaHocKy = ? ");
            pParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlPending.append(" AND n.MaKhoa = ? ");
            pParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlPending.append(" AND lhc.NienKhoa = ? ");
            pParams.add(nienKhoa.trim());
        }
        int pendingTx = 0;
        int overdue24hTx = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlPending.toString())) {
            bindStrings(ps, pParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    pendingTx = rs.getInt("PendingCnt");
                    overdue24hTx = rs.getInt("OverdueCnt");
                }
            }
        }

        // Fee-locked student accounts (CoKhoaCongHocPhi = 1)
        StringBuilder sqlLocked = new StringBuilder(
                "SELECT COUNT(*) FROM dbo.TAI_KHOAN tk "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = tk.MaTaiKhoan "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE tk.CoKhoaCongHocPhi = 1 ");
        List<String> lParams = new ArrayList<>();
        if (filterKhoa) {
            sqlLocked.append(" AND n.MaKhoa = ? ");
            lParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlLocked.append(" AND lhc.NienKhoa = ? ");
            lParams.add(nienKhoa.trim());
        }
        int feeLockedStudents = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlLocked.toString())) {
            bindStrings(ps, lParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) feeLockedStudents = rs.getInt(1);
            }
        }

        BigDecimal confirmedBillion = confirmedVnd.divide(new BigDecimal("1000000000"), 3, RoundingMode.HALF_UP);
        BigDecimal collectionPct = totalReceivableVnd.compareTo(BigDecimal.ZERO) > 0
                ? confirmedVnd.multiply(new BigDecimal("100")).divide(totalReceivableVnd, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        if (collectionPct.compareTo(new BigDecimal("100.0")) > 0) {
            collectionPct = new BigDecimal("100.0");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("confirmedRevenueVnd", confirmedVnd);
        out.put("confirmedRevenueBillion", confirmedBillion);
        out.put("confirmedTransactionsCount", confirmedTxCount);
        out.put("totalReceivableVnd", totalReceivableVnd);
        out.put("totalRemainingDebtVnd", totalRemainingVnd);
        out.put("collectionPercent", collectionPct);
        out.put("feeLockedStudents", feeLockedStudents);
        out.put("pendingTransactions", pendingTx);
        out.put("overdue24hTransactions", overdue24hTx);
        return out;
    }

    // ==================== KPI 3B: CTSV Block (DRL 6 Levels, CTXH, BHYT, Policy Exemptions) ====================

    public Map<String, Object> queryCtsvBlock(Connection conn, String maHocKy, String maKhoa, String nienKhoa)
            throws SQLException {
        boolean filterHk = isActiveFilter(maHocKy);
        boolean filterKhoa = isActiveFilter(maKhoa);
        boolean filterCohort = isActiveFilter(nienKhoa);

        // DRL 6-level distribution (only Level-3 locked forms)
        Map<String, Integer> drlDist = new LinkedHashMap<>();
        drlDist.put("Xuất sắc", 0);
        drlDist.put("Tốt", 0);
        drlDist.put("Khá", 0);
        drlDist.put("Trung bình", 0);
        drlDist.put("Yếu", 0);
        drlDist.put("Kém", 0);

        StringBuilder sqlDrl = new StringBuilder(
                "SELECT p.XepLoaiDRL, COUNT(*) AS Cnt "
                        + "FROM dbo.PHIEU_DIEM_REN_LUYEN p "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = p.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE p.TrangThaiDRL = N'Đã chốt cấp Trường' AND p.XepLoaiDRL IS NOT NULL ");
        List<String> dParams = new ArrayList<>();
        if (filterHk) {
            sqlDrl.append(" AND p.MaHocKy = ? ");
            dParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlDrl.append(" AND n.MaKhoa = ? ");
            dParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlDrl.append(" AND lhc.NienKhoa = ? ");
            dParams.add(nienKhoa.trim());
        }
        sqlDrl.append(" GROUP BY p.XepLoaiDRL");

        int totalLockedDrl = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlDrl.toString())) {
            bindStrings(ps, dParams);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String rank = rs.getNString("XepLoaiDRL");
                    int c = rs.getInt("Cnt");
                    drlDist.put(rank, c);
                    totalLockedDrl += c;
                }
            }
        }

        // BHYT approved & pending counts
        StringBuilder sqlBhyt = new StringBuilder(
                "SELECT SUM(CASE WHEN p.CoMienThuBHYT = 1 THEN 1 ELSE 0 END) AS ApprovedCnt, "
                        + "SUM(CASE WHEN p.TrangThaiBHYT = N'Chờ CTSV duyệt' THEN 1 ELSE 0 END) AS PendingCnt "
                        + "FROM dbo.PHIEU_DIEM_REN_LUYEN p "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = p.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE 1=1 ");
        List<String> bParams = new ArrayList<>();
        if (filterHk) {
            sqlBhyt.append(" AND p.MaHocKy = ? ");
            bParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlBhyt.append(" AND n.MaKhoa = ? ");
            bParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlBhyt.append(" AND lhc.NienKhoa = ? ");
            bParams.add(nienKhoa.trim());
        }
        int bhytApproved = 0;
        int bhytPending = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlBhyt.toString())) {
            bindStrings(ps, bParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    bhytApproved = rs.getInt("ApprovedCnt");
                    bhytPending = rs.getInt("PendingCnt");
                }
            }
        }

        // Policy exemptions count
        StringBuilder sqlPol = new StringBuilder(
                "SELECT COUNT(*) FROM dbo.CONG_NO_HOC_KY cn "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE cn.TienMienGiam > 0 ");
        List<String> polParams = new ArrayList<>();
        if (filterHk) {
            sqlPol.append(" AND cn.MaHocKy = ? ");
            polParams.add(maHocKy.trim());
        }
        if (filterKhoa) {
            sqlPol.append(" AND n.MaKhoa = ? ");
            polParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlPol.append(" AND lhc.NienKhoa = ? ");
            polParams.add(nienKhoa.trim());
        }
        int policyExemptionCount = 0;
        try (PreparedStatement ps = conn.prepareStatement(sqlPol.toString())) {
            bindStrings(ps, polParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) policyExemptionCount = rs.getInt(1);
            }
        }

        // Average CTXH days
        StringBuilder sqlCtxh = new StringBuilder(
                "SELECT AVG(CAST(sv.TongNgayCTXH AS DECIMAL(6,2))) AS AvgCtxh "
                        + "FROM dbo.SINH_VIEN sv "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "WHERE sv.TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ', N'Đủ điều kiện tốt nghiệp') ");
        List<String> ctxhParams = new ArrayList<>();
        if (filterKhoa) {
            sqlCtxh.append(" AND n.MaKhoa = ? ");
            ctxhParams.add(maKhoa.trim());
        }
        if (filterCohort) {
            sqlCtxh.append(" AND lhc.NienKhoa = ? ");
            ctxhParams.add(nienKhoa.trim());
        }
        BigDecimal avgCtxh = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(sqlCtxh.toString())) {
            bindStrings(ps, ctxhParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getBigDecimal("AvgCtxh") != null) {
                    avgCtxh = rs.getBigDecimal("AvgCtxh").setScale(1, RoundingMode.HALF_UP);
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("drl6LevelDistribution", drlDist);
        out.put("totalLockedDrl", totalLockedDrl);
        out.put("bhytApprovedCount", bhytApproved);
        out.put("bhytPendingCount", bhytPending);
        out.put("policyExemptionCount", policyExemptionCount);
        out.put("averageCtxhDays", avgCtxh);
        return out;
    }

    // ==================== Private Helpers ====================

    private int countLecturers(Connection conn, String maKhoa) throws SQLException {
        String sql = maKhoa == null
                ? "SELECT COUNT(*) FROM dbo.GIANG_VIEN WHERE TrangThaiGV = N'Đang giảng dạy'"
                : "SELECT COUNT(*) FROM dbo.GIANG_VIEN WHERE TrangThaiGV = N'Đang giảng dạy' AND MaKhoa = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (maKhoa != null) ps.setString(1, maKhoa);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private int countOpenSections(Connection conn, String maHocKy, String maKhoa) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM dbo.LOP_HOC_PHAN lhp "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                        + "WHERE lhp.TrangThaiLHP <> N'Đã hủy' ");
        List<String> params = new ArrayList<>();
        if (isActiveFilter(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (maKhoa != null) {
            sql.append(" AND mh.MaKhoa = ? ");
            params.add(maKhoa);
        }
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindStrings(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private int countScalar(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void bindStrings(PreparedStatement ps, List<String> params) throws SQLException {
        int i = 1;
        for (String p : params) ps.setNString(i++, p);
    }

    private static boolean isActiveFilter(String val) {
        return val != null && !val.isBlank() && !"ALL".equalsIgnoreCase(val.trim());
    }
}
