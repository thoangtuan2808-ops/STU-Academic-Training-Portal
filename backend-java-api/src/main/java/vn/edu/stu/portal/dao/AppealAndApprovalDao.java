package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Grade Appeals (DON_PHUC_KHAO) and Unified Approval Atomic Side Effects
 * across all proposal types in API-077 (UC-11, UC-24, UC-37, UC-40, UC-41, UC-43 | API-077, API-088, API-089).
 */
public class AppealAndApprovalDao {

    private static volatile AppealAndApprovalDao instance;

    public static AppealAndApprovalDao getInstance() {
        if (instance == null) {
            synchronized (AppealAndApprovalDao.class) {
                if (instance == null) {
                    instance = new AppealAndApprovalDao();
                }
            }
        }
        return instance;
    }

    // ==================== Grade Appeals (DON_PHUC_KHAO - API-088) ====================

    public List<Map<String, Object>> listAppeals(Connection conn, String maSVScope, String maKhoaScope,
                                                 String maHocKy, String trangThai) throws SQLException {
        boolean isStudentView = maSVScope != null && !maSVScope.isBlank();
        StringBuilder sql = new StringBuilder(
                "SELECT pk.MaDonPK, pk.MaDK_KQHT, dk.MaSV, sv.HoTen, lhp.MaLHP, lhp.MaHocKy, "
                        + "mh.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, btp.SoPhachAnDanh, "
                        + "pk.MaGVChamPK, pk.NgayGui, pk.DiemCu, pk.DiemMoi, pk.LyDoPhucKhao, pk.GhiChuKetQua, pk.TrangThai "
                        + "FROM dbo.DON_PHUC_KHAO pk "
                        + "INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = pk.MaDK_KQHT "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                        + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                        + "LEFT JOIN dbo.BAI_THI_PHACH btp ON btp.MaDK_KQHT = dk.MaDK_KQHT "
                        + "WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (isStudentView) {
            sql.append(" AND dk.MaSV = ? ");
            params.add(maSVScope.trim());
        }
        if (maKhoaScope != null && !maKhoaScope.isBlank() && !"ALL".equalsIgnoreCase(maKhoaScope)) {
            sql.append(" AND mh.MaKhoa = ? ");
            params.add(maKhoaScope.trim());
        }
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND pk.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        sql.append(" ORDER BY pk.NgayGui DESC, pk.MaDonPK DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (String p : params) ps.setNString(i++, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapAppealRow(rs, !isStudentView));
                }
            }
        }
        return out;
    }

    public Map<String, Object> findAppealById(Connection conn, int maDonPK) throws SQLException {
        String sql = "SELECT pk.MaDonPK, pk.MaDK_KQHT, dk.MaSV, sv.HoTen, lhp.MaLHP, lhp.MaHocKy, "
                + "mh.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, btp.SoPhachAnDanh, "
                + "pk.MaGVChamPK, pk.NgayGui, pk.DiemCu, pk.DiemMoi, pk.LyDoPhucKhao, pk.GhiChuKetQua, pk.TrangThai "
                + "FROM dbo.DON_PHUC_KHAO pk "
                + "INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = pk.MaDK_KQHT "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "LEFT JOIN dbo.BAI_THI_PHACH btp ON btp.MaDK_KQHT = dk.MaDK_KQHT "
                + "WHERE pk.MaDonPK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maDonPK);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAppealRow(rs, true) : null;
            }
        }
    }

    public boolean existsAppealForRegistration(Connection conn, long maDK_KQHT) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.DON_PHUC_KHAO WHERE MaDK_KQHT = ?")) {
            ps.setLong(1, maDK_KQHT);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int insertAppeal(Connection conn, long maDK_KQHT, BigDecimal diemCu, String lyDo) throws SQLException {
        String sql = "INSERT INTO dbo.DON_PHUC_KHAO (MaDK_KQHT, MaGVChamPK, NgayGui, DiemCu, DiemMoi, LyDoPhucKhao, TrangThai) "
                + "VALUES (?, NULL, ?, ?, NULL, ?, N'Chờ chấm phúc khảo')";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, maDK_KQHT);
            ps.setTimestamp(2, TimeUtil.nowTimestamp());
            ps.setBigDecimal(3, diemCu);
            ps.setNString(4, lyDo);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void updateAppealEvaluation(Connection conn, int maDonPK, String maGVChamPK, BigDecimal diemMoi,
                                       String ghiChuKetQua, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.DON_PHUC_KHAO "
                + "SET MaGVChamPK = COALESCE(?, MaGVChamPK), DiemMoi = ?, GhiChuKetQua = ?, TrangThai = ? "
                + "WHERE MaDonPK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (maGVChamPK == null || maGVChamPK.isBlank()) ps.setNull(1, Types.VARCHAR); else ps.setString(1, maGVChamPK);
            if (diemMoi == null) ps.setNull(2, Types.DECIMAL); else ps.setBigDecimal(2, diemMoi);
            if (ghiChuKetQua == null || ghiChuKetQua.isBlank()) ps.setNull(3, Types.NVARCHAR); else ps.setNString(3, ghiChuKetQua);
            ps.setNString(4, trangThai);
            ps.setInt(5, maDonPK);
            ps.executeUpdate();
        }
    }

    public int markAppealAdjustedForRegistration(Connection conn, long maDK_KQHT, BigDecimal diemMoi, String ghiChu)
            throws SQLException {
        String sql = "UPDATE dbo.DON_PHUC_KHAO "
                + "SET DiemMoi = ?, TrangThai = N'Hoàn tất – Đã điều chỉnh điểm', "
                + "    GhiChuKetQua = COALESCE(?, GhiChuKetQua) "
                + "WHERE MaDK_KQHT = ? AND TrangThai = N'Chờ chấm phúc khảo'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, diemMoi);
            if (ghiChu == null || ghiChu.isBlank()) ps.setNull(2, Types.NVARCHAR); else ps.setNString(2, ghiChu);
            ps.setLong(3, maDK_KQHT);
            return ps.executeUpdate();
        }
    }

    // ==================== Grade Row Loader for Appeal / Unlock / SUA_DIEM ====================

    public Map<String, Object> findGradeRecord(Connection conn, Long maDK_KQHT, String maSV, String maLHP)
            throws SQLException {
        String base = "SELECT dk.MaDK_KQHT, dk.MaSV, sv.HoTen, sv.TrangThaiHocVu, dk.MaLHP, lhp.MaHocKy, "
                + "lhp.MaGV, mh.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, mh.TyTrongQT_GK_CK, "
                + "dk.CoCamThi, dk.DiemQT, dk.DiemGK, dk.DiemCK, dk.DiemTK_He10, dk.DiemChu, dk.DiemHe4, "
                + "dk.CoKhoaDiemQTGK, dk.CoKhoaDiem, dk.NgayCongBo, ISNULL(btp.CoVangThi, 0) AS CoVangThi "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "LEFT JOIN dbo.BAI_THI_PHACH btp ON btp.MaDK_KQHT = dk.MaDK_KQHT ";
        String sql = maDK_KQHT != null ? (base + " WHERE dk.MaDK_KQHT = ?")
                : (base + " WHERE dk.MaSV = ? AND dk.MaLHP = ?");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (maDK_KQHT != null) {
                ps.setLong(1, maDK_KQHT);
            } else {
                ps.setString(1, maSV);
                ps.setString(2, maLHP);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maDK_KQHT", rs.getLong("MaDK_KQHT"));
                m.put("maSV", rs.getString("MaSV"));
                m.put("hoTen", rs.getNString("HoTen"));
                m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
                m.put("maLHP", rs.getString("MaLHP"));
                m.put("maHocKy", rs.getString("MaHocKy"));
                m.put("maGV", rs.getString("MaGV"));
                m.put("maMonHoc", rs.getString("MaMonHoc"));
                m.put("tenMonHoc", rs.getNString("TenMonHoc"));
                m.put("maKhoa", rs.getString("MaKhoa"));
                m.put("tyTrongQT_GK_CK", rs.getString("TyTrongQT_GK_CK"));
                m.put("coCamThi", rs.getBoolean("CoCamThi"));
                m.put("coVangThi", rs.getBoolean("CoVangThi"));
                m.put("diemQT", rs.getBigDecimal("DiemQT"));
                m.put("diemGK", rs.getBigDecimal("DiemGK"));
                m.put("diemCK", rs.getBigDecimal("DiemCK"));
                m.put("diemTK_He10", rs.getBigDecimal("DiemTK_He10"));
                m.put("diemChu", rs.getString("DiemChu"));
                m.put("diemHe4", rs.getBigDecimal("DiemHe4"));
                m.put("coKhoaDiemQTGK", rs.getBoolean("CoKhoaDiemQTGK"));
                m.put("coKhoaDiem", rs.getBoolean("CoKhoaDiem"));
                m.put("ngayCongBoTs", rs.getTimestamp("NgayCongBo"));
                m.put("ngayCongBo", TimeUtil.formatIso(rs.getTimestamp("NgayCongBo")));
                return m;
            }
        }
    }

    public void updateUnlockedGrade(Connection conn, long maDK_KQHT, BigDecimal diemQT, BigDecimal diemGK,
                                    BigDecimal diemCK, BigDecimal diemTKHe10, String diemChu, BigDecimal diemHe4,
                                    boolean keepFinalLocked) throws SQLException {
        String sql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                + "SET DiemQT = ?, DiemGK = ?, DiemCK = ?, DiemTK_He10 = ?, DiemChu = ?, DiemHe4 = ?, "
                + "    CoKhoaDiem = ? "
                + "WHERE MaDK_KQHT = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setNullableDecimal(ps, 1, diemQT);
            setNullableDecimal(ps, 2, diemGK);
            setNullableDecimal(ps, 3, diemCK);
            setNullableDecimal(ps, 4, diemTKHe10);
            if (diemChu == null) ps.setNull(5, Types.VARCHAR); else ps.setString(5, diemChu);
            setNullableDecimal(ps, 6, diemHe4);
            ps.setBoolean(7, keepFinalLocked);
            ps.setLong(8, maDK_KQHT);
            ps.executeUpdate();
        }
    }

    // ==================== Unified Approval Side-Effect Helpers (API-077) ====================

    public void updateStudentAcademicStatus(Connection conn, String maSV, String newTrangThaiHocVu) throws SQLException {
        String sql = "UPDATE dbo.SINH_VIEN SET TrangThaiHocVu = ? WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, newTrangThaiHocVu);
            ps.setString(2, maSV);
            ps.executeUpdate();
        }
    }

    public void applyAcademicWarningToStudent(Connection conn, String maSV) throws SQLException {
        String sql = "UPDATE dbo.SINH_VIEN "
                + "SET TrangThaiHocVu = N'Cảnh báo học vụ', "
                + "    SoLanCanhBaoLuyKe = SoLanCanhBaoLuyKe + 1, "
                + "    CoCanhBaoKyTruoc = 1 "
                + "WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.executeUpdate();
        }
    }

    public int applyAcademicWarningBatch(Connection conn, List<String> maSVs) throws SQLException {
        if (maSVs == null || maSVs.isEmpty()) return 0;
        String sql = "UPDATE dbo.SINH_VIEN "
                + "SET TrangThaiHocVu = N'Cảnh báo học vụ', "
                + "    SoLanCanhBaoLuyKe = SoLanCanhBaoLuyKe + 1, "
                + "    CoCanhBaoKyTruoc = 1 "
                + "WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        return executeStudentBatch(conn, sql, maSVs);
    }

    public int liftAcademicWarningBatch(Connection conn, List<String> maSVs) throws SQLException {
        if (maSVs == null || maSVs.isEmpty()) return 0;
        String sql = "UPDATE dbo.SINH_VIEN "
                + "SET TrangThaiHocVu = N'Đang học', CoCanhBaoKyTruoc = 0 "
                + "WHERE MaSV = ? AND TrangThaiHocVu = N'Cảnh báo học vụ'";
        return executeStudentBatch(conn, sql, maSVs);
    }

    public void markPreGraduationEligible(Connection conn, String maSV) throws SQLException {
        String sql = "UPDATE dbo.SINH_VIEN SET CoDatTienTN = 1 WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.executeUpdate();
        }
    }

    public int markPreGraduationEligibleBatch(Connection conn, List<String> maSVs) throws SQLException {
        if (maSVs == null || maSVs.isEmpty()) return 0;
        String sql = "UPDATE dbo.SINH_VIEN SET CoDatTienTN = 1 WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        return executeStudentBatch(conn, sql, maSVs);
    }

    public int dismissStudentsBatch(Connection conn, List<String> maSVs) throws SQLException {
        if (maSVs == null || maSVs.isEmpty()) return 0;
        String sql = "UPDATE dbo.SINH_VIEN SET TrangThaiHocVu = N'Thôi học' "
                + "WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        return executeStudentBatch(conn, sql, maSVs);
    }

    private int executeStudentBatch(Connection conn, String sql, List<String> maSVs) throws SQLException {
        int total = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int count = 0;
            for (String maSV : maSVs) {
                if (maSV == null || maSV.isBlank()) continue;
                ps.setString(1, maSV.trim());
                ps.addBatch();
                if (++count % 500 == 0) {
                    for (int r : ps.executeBatch()) {
                        if (r > 0) total += r;
                    }
                }
            }
            if (count % 500 != 0) {
                for (int r : ps.executeBatch()) {
                    if (r > 0) total += r;
                }
            }
        }
        return total;
    }

    /**
     * Cancels a course section BEFORE semester lock:
     * marks LOP_HOC_PHAN = 'Đã hủy' (SiSoHienTai=0), sets active registrations -> 'Hủy do lớp bị hủy',
     * and recalculates provisional tuition for affected students (SoTinChi * DonGiaTinChi * HeSoHocPhi).
     */
    public int cancelSectionBeforeLock(Connection conn, String maLHP, String maHocKy, BigDecimal donGiaTinChi)
            throws SQLException {
        List<String> affectedStudents = listActiveStudentIdsInSection(conn, maLHP);

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = N'Đã hủy', SiSoHienTai = 0 WHERE MaLHP = ?")) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP SET TrangThaiDK = N'Hủy do lớp bị hủy' "
                        + "WHERE MaLHP = ? AND TrangThaiDK = N'Đã đăng ký'")) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
        for (String maSV : affectedStudents) {
            RegistrationDao.getInstance().recalculateAndSyncProvisionalTuition(conn, maSV, maHocKy, donGiaTinChi);
        }
        return affectedStudents.size();
    }

    /**
     * Cancels a course section AFTER semester lock (UC-24 / BR-09):
     * - LOP_HOC_PHAN -> 'Đã hủy', SiSoHienTai = 0
     * - DANG_KY_VA_KET_QUA_HOC_TAP -> 'Hủy do lớp bị hủy'
     * - Automatically computes SoTienHoan = SoTinChi * DonGiaTinChi * HeSoHocPhi (BR-09 locked rate)
     * - Inserts PHIEU_HOAN_PHI ('Chờ Kế toán xử lý') & updates CONG_NO_HOC_KY -> 'Có số dư chờ hoàn'
     */
    public int cancelSectionAfterLockWithRefunds(Connection conn, String maLHP, String maHocKy,
                                                 int soTinChi, BigDecimal donGiaTinChi, BigDecimal heSoHocPhi)
            throws SQLException {
        List<String> affectedStudents = listActiveStudentIdsInSection(conn, maLHP);
        BigDecimal refundAmount = RegistrationRuleEvaluator.calculateTuitionVnd(soTinChi, donGiaTinChi, heSoHocPhi);

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = N'Đã hủy', SiSoHienTai = 0 WHERE MaLHP = ?")) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP SET TrangThaiDK = N'Hủy do lớp bị hủy' "
                        + "WHERE MaLHP = ? AND TrangThaiDK = N'Đã đăng ký'")) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }

        int createdRefunds = 0;
        String insRefund = "INSERT INTO dbo.PHIEU_HOAN_PHI (MaCongNo, MaLHP_BiHuy, SoTienHoan, GhiChu, NgayTao, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, N'Chờ Kế toán xử lý')";
        for (String maSV : affectedStudents) {
            Map<String, Object> debt = FinanceDao.getInstance().findDebtByStudentAndSemester(conn, maSV, maHocKy);
            if (debt == null) continue;

            long maCongNo = ((Number) debt.get("maCongNo")).longValue();
            try (PreparedStatement ps = conn.prepareStatement(insRefund)) {
                ps.setLong(1, maCongNo);
                ps.setString(2, maLHP);
                ps.setBigDecimal(3, refundAmount);
                ps.setNString(4, "Tự động sinh do Trưởng P.ĐT duyệt hủy lớp " + maLHP + " sau chốt sổ (BR-09).");
                ps.setTimestamp(5, TimeUtil.nowTimestamp());
                ps.executeUpdate();
            }
            createdRefunds++;

            BigDecimal oldHp = (BigDecimal) debt.get("hocPhiTC");
            BigDecimal newHp = oldHp.subtract(refundAmount);
            if (newHp.compareTo(BigDecimal.ZERO) < 0) newHp = BigDecimal.ZERO;
            BigDecimal bhyt = (BigDecimal) debt.get("phiBHYT");
            boolean coBhtn = Boolean.TRUE.equals(debt.get("coDangKyBHTN"));
            BigDecimal bhtn = (BigDecimal) debt.get("phiBHTN");
            BigDecimal mg = (BigDecimal) debt.get("tienMienGiam");
            BigDecimal kt = (BigDecimal) debt.get("khauTruKyTruoc");
            BigDecimal daTT = (BigDecimal) debt.get("daThanhToan");

            BigDecimal newTong = newHp.add(bhyt).add(coBhtn ? bhtn : BigDecimal.ZERO).subtract(mg).subtract(kt);
            if (newTong.compareTo(BigDecimal.ZERO) < 0) newTong = BigDecimal.ZERO;
            BigDecimal newConNo = ValidationUtil.calculateRemainingDebt(newTong, daTT);

            FinanceDao.getInstance().updateDebtComponents(conn, maCongNo, newHp, bhyt, coBhtn, bhtn,
                    mg, kt, newTong, newConNo, "Có số dư chờ hoàn");
        }
        return createdRefunds;
    }

    public int issueInternalCertificatesForProposal(Connection conn, String maThamChieu, String approver)
            throws SQLException {
        // MaThamChieu can be comma-separated MaCC_SV IDs or MaSV list
        String[] tokens = maThamChieu.split(",");
        int updated = 0;
        for (String raw : tokens) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            if (t.matches("^\\d+$")) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE dbo.CHUNG_CHI_SINH_VIEN SET TrangThaiCC = N'Đã cấp phát', NguoiDuyet = COALESCE(NguoiDuyet, ?) "
                                + "WHERE MaCC_SV = ?")) {
                    ps.setString(1, approver);
                    ps.setInt(2, Integer.parseInt(t));
                    updated += ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE cc SET cc.TrangThaiCC = N'Đã cấp phát', cc.NguoiDuyet = COALESCE(cc.NguoiDuyet, ?) "
                                + "FROM dbo.CHUNG_CHI_SINH_VIEN cc "
                                + "INNER JOIN dbo.DANH_MUC_CHUNG_CHI dm ON dm.MaLoaiCC = cc.MaLoaiCC "
                                + "WHERE cc.MaSV = ? AND dm.LoaiCapPhat = N'Nội bộ' AND cc.TrangThaiCC = N'Chờ duyệt'")) {
                    ps.setString(1, approver);
                    ps.setString(2, t);
                    updated += ps.executeUpdate();
                }
            }
        }
        return updated;
    }

    public int issueInternalCertificatesByIds(Connection conn, List<Integer> certIds, String approver)
            throws SQLException {
        if (certIds == null || certIds.isEmpty()) return 0;
        String sql = "UPDATE dbo.CHUNG_CHI_SINH_VIEN "
                + "SET TrangThaiCC = N'Đã cấp phát', NguoiDuyet = COALESCE(NguoiDuyet, ?) "
                + "WHERE MaCC_SV = ?";
        int total = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int count = 0;
            for (Integer id : certIds) {
                if (id == null || id <= 0) continue;
                ps.setString(1, approver);
                ps.setInt(2, id);
                ps.addBatch();
                if (++count % 500 == 0) {
                    for (int r : ps.executeBatch()) {
                        if (r > 0) total += r;
                    }
                }
            }
            if (count % 500 != 0) {
                for (int r : ps.executeBatch()) {
                    if (r > 0) total += r;
                }
            }
        }
        return total;
    }

    /**
     * Stage 1 TP.ĐT Graduation Approval (UC-43 / BR-21):
     * transitions eligible students in the proposal to SINH_VIEN.TrangThaiHocVu = N'Đủ điều kiện tốt nghiệp'
     * and HO_SO_XET_TOT_NGHIEP.KetQuaXet = N'Đủ ĐK – Trình TP.ĐT' before forwarding to BGH.
     */
    public int markGraduationStage1TpdtApproved(Connection conn, int maToTrinh, String maDotXetTN) throws SQLException {
        String updSv = "UPDATE sv SET sv.TrangThaiHocVu = N'Đủ điều kiện tốt nghiệp' "
                + "FROM dbo.SINH_VIEN sv "
                + "INNER JOIN dbo.HO_SO_XET_TOT_NGHIEP hs ON hs.MaSV = sv.MaSV "
                + "WHERE (hs.MaToTrinh = ? OR (hs.MaToTrinh IS NULL AND hs.MaDotXetTN = ?)) "
                + "  AND hs.KetQuaXet IN (N'Đủ điều kiện', N'Đủ ĐK – Trình TP.ĐT') "
                + "  AND sv.TrangThaiHocVu <> N'Đã tốt nghiệp'";
        int updatedStudents;
        try (PreparedStatement ps = conn.prepareStatement(updSv)) {
            ps.setInt(1, maToTrinh);
            ps.setString(2, maDotXetTN);
            updatedStudents = ps.executeUpdate();
        }
        String updHs = "UPDATE dbo.HO_SO_XET_TOT_NGHIEP "
                + "SET MaToTrinh = ?, KetQuaXet = N'Đủ ĐK – Trình TP.ĐT' "
                + "WHERE (MaToTrinh = ? OR (MaToTrinh IS NULL AND MaDotXetTN = ?)) "
                + "  AND KetQuaXet = N'Đủ điều kiện'";
        try (PreparedStatement ps = conn.prepareStatement(updHs)) {
            ps.setInt(1, maToTrinh);
            ps.setInt(2, maToTrinh);
            ps.setString(3, maDotXetTN);
            ps.executeUpdate();
        }
        return updatedStudents;
    }

    /**
     * BGH finalizes Graduation Decision (UC-43 / BR-21):
     * marks eligible HO_SO_XET_TOT_NGHIEP as 'Đã tốt nghiệp', assigns unique SoHieuVanBang,
     * and permanently freezes SINH_VIEN.TrangThaiHocVu = 'Đã tốt nghiệp'.
     */
    public int finalizeGraduationDecision(Connection conn, int maToTrinh, String maDotXetTN) throws SQLException {
        String findSql = "SELECT MaHoSoTN, MaSV, NamXetTN, SoHieuVanBang "
                + "FROM dbo.HO_SO_XET_TOT_NGHIEP "
                + "WHERE (MaToTrinh = ? OR MaDotXetTN = ?) "
                + "  AND KetQuaXet IN (N'Đủ điều kiện', N'Đủ ĐK – Trình TP.ĐT')";
        List<Object[]> targets = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(findSql)) {
            ps.setInt(1, maToTrinh);
            ps.setString(2, maDotXetTN);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    targets.add(new Object[]{
                            rs.getInt("MaHoSoTN"),
                            rs.getString("MaSV"),
                            rs.getInt("NamXetTN"),
                            rs.getString("SoHieuVanBang")
                    });
                }
            }
        }

        int graduated = 0;
        String updHs = "UPDATE dbo.HO_SO_XET_TOT_NGHIEP "
                + "SET MaToTrinh = ?, KetQuaXet = N'Đã tốt nghiệp', SoHieuVanBang = ? WHERE MaHoSoTN = ?";
        String freezeSv = "UPDATE dbo.SINH_VIEN SET TrangThaiHocVu = N'Đã tốt nghiệp' WHERE MaSV = ?";

        try (PreparedStatement psHs = conn.prepareStatement(updHs);
             PreparedStatement psSv = conn.prepareStatement(freezeSv)) {
            for (Object[] row : targets) {
                int maHoSoTN = (Integer) row[0];
                String maSV = (String) row[1];
                int nam = (Integer) row[2];
                String existingVb = (String) row[3];
                String soHieu = (existingVb != null && !existingVb.isBlank())
                        ? existingVb : ("VB-" + nam + "-" + maSV);

                psHs.setInt(1, maToTrinh);
                psHs.setString(2, soHieu);
                psHs.setInt(3, maHoSoTN);
                psHs.addBatch();

                psSv.setString(1, maSV);
                psSv.addBatch();

                graduated++;
                if (graduated % 500 == 0) {
                    psHs.executeBatch();
                    psSv.executeBatch();
                }
            }
            if (graduated % 500 != 0) {
                psHs.executeBatch();
                psSv.executeBatch();
            }
        }
        return graduated;
    }

    private List<String> listActiveStudentIdsInSection(Connection conn, String maLHP) throws SQLException {
        List<String> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaSV FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaLHP = ? AND TrangThaiDK = N'Đã đăng ký'")) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(rs.getString("MaSV"));
            }
        }
        return list;
    }

    private static Map<String, Object> mapAppealRow(ResultSet rs, boolean includePhach) throws SQLException {
        String ngayGui = TimeUtil.formatIso(rs.getTimestamp("NgayGui"));
        String trangThai = rs.getNString("TrangThai");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maDonPK", rs.getInt("MaDonPK"));
        m.put("maDK_KQHT", rs.getLong("MaDK_KQHT"));
        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTenSV", rs.getNString("HoTen"));
        m.put("maLHP", rs.getString("MaLHP"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("maMonHoc", rs.getString("MaMonHoc"));
        m.put("tenMonHoc", rs.getNString("TenMonHoc"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        if (includePhach) {
            m.put("soPhachAnDanh", rs.getString("SoPhachAnDanh"));
        }
        m.put("maGVChamPK", rs.getString("MaGVChamPK"));
        m.put("diemCu", rs.getBigDecimal("DiemCu"));
        m.put("diemMoi", rs.getBigDecimal("DiemMoi"));
        m.put("lyDoPhucKhao", rs.getNString("LyDoPhucKhao"));
        m.put("ghiChuKetQua", rs.getNString("GhiChuKetQua"));
        m.put("ngayGui", ngayGui);
        m.put("ngayNop", ngayGui);       // Portal 2 alias
        m.put("trangThai", trangThai);
        m.put("trangThaiPK", trangThai); // Portal 2 alias
        return m;
    }

    private static void setNullableDecimal(PreparedStatement ps, int idx, BigDecimal val) throws SQLException {
        if (val == null) ps.setNull(idx, Types.DECIMAL); else ps.setBigDecimal(idx, val);
    }
}
