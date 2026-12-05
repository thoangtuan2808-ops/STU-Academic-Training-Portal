package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.WorkingHoursCalculator;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JDBC DAO for Module 5: Fee Configuration, BHYT/Policy Exemptions, Student Debts & Optional BHTN,
 * VietQR EMVCo 24h Working-Hours Queue & Reconciliation, Refunds, Lecturer Payroll, and BR-23 Scheduler Jobs
 * (UC-25..UC-30 | API-060..API-072).
 */
public class FinanceDao {

    private static volatile FinanceDao instance;

    public static FinanceDao getInstance() {
        if (instance == null) {
            synchronized (FinanceDao.class) {
                if (instance == null) {
                    instance = new FinanceDao();
                }
            }
        }
        return instance;
    }

    // ==================== API-060: Fee Configuration (NAM_HOC_HOC_KY) ====================

    public Map<String, Object> findFeeConfig(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT MaHocKy, NamHoc, LoaiKy, NgayBatDau, NgayKetThuc, NgayChotSoDK, NgayHanChotHocPhi, "
                + "DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON, TrangThaiDotDK "
                + "FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapFeeConfigRow(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> listAllFeeConfigs(Connection conn) throws SQLException {
        String sql = "SELECT MaHocKy, NamHoc, LoaiKy, NgayBatDau, NgayKetThuc, NgayChotSoDK, NgayHanChotHocPhi, "
                + "DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON, TrangThaiDotDK "
                + "FROM dbo.NAM_HOC_HOC_KY ORDER BY NgayBatDau DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(mapFeeConfigRow(rs));
            }
        }
        return out;
    }

    public void updateFeeConfig(Connection conn, String maHocKy, BigDecimal donGiaTinChi, BigDecimal phiBHYT,
                                BigDecimal phiBHTN, BigDecimal donGiaCoiThi, String dinhMucThuLaoJson) throws SQLException {
        String sql = "UPDATE dbo.NAM_HOC_HOC_KY "
                + "SET DonGiaTinChi = ?, PhiBHYT = ?, PhiBHTN_TuNguyen = ?, DonGiaCoiThi = ?, DinhMucThuLaoJSON = ? "
                + "WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, donGiaTinChi);
            ps.setBigDecimal(2, phiBHYT);
            ps.setBigDecimal(3, phiBHTN);
            ps.setBigDecimal(4, donGiaCoiThi);
            ps.setNString(5, dinhMucThuLaoJson);
            ps.setString(6, maHocKy);
            ps.executeUpdate();
        }
    }

    // ==================== API-061 & API-062: BHYT Submission & CTSV Decision ====================

    public long upsertStudentBhyt(Connection conn, String maSV, String maHocKy,
                                  String maSoBHXH, String anhTheBhytGuid) throws SQLException {
        Long existingId = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaPhieuDRL FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaSV = ? AND MaHocKy = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) existingId = rs.getLong("MaPhieuDRL");
            }
        }

        if (existingId != null) {
            String upd = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                    + "SET MaSoBHXH = ?, AnhTheBHYT = ?, CoMienThuBHYT = 0, TrangThaiBHYT = N'Chờ CTSV duyệt' "
                    + "WHERE MaPhieuDRL = ?";
            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                ps.setString(1, maSoBHXH);
                ps.setString(2, anhTheBhytGuid);
                ps.setLong(3, existingId);
                ps.executeUpdate();
            }
            return existingId;
        }

        // Resolve student's current advisor MaCVHT
        String maCVHT = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT lhc.MaCVHT FROM dbo.SINH_VIEN sv "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC WHERE sv.MaSV = ?")) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) maCVHT = rs.getString("MaCVHT");
            }
        }

        String ins = "INSERT INTO dbo.PHIEU_DIEM_REN_LUYEN "
                + "(MaSV, MaHocKy, MaCVHT, DiemSan, TrangThaiDRL, MaSoBHXH, AnhTheBHYT, CoMienThuBHYT, TrangThaiBHYT) "
                + "VALUES (?, ?, ?, 70, N'Khởi tạo sàn 70đ', ?, ?, 0, N'Chờ CTSV duyệt')";
        try (PreparedStatement ps = conn.prepareStatement(ins, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            if (maCVHT == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, maCVHT);
            ps.setString(4, maSoBHXH);
            ps.setString(5, anhTheBhytGuid);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    public Map<String, Object> findBhytRecordById(Connection conn, long maPhieuDRL) throws SQLException {
        String sql = "SELECT drl.MaPhieuDRL, drl.MaSV, sv.HoTen, sv.MaLopHC, drl.MaHocKy, "
                + "drl.MaSoBHXH, drl.AnhTheBHYT, drl.CoMienThuBHYT, drl.TrangThaiBHYT "
                + "FROM dbo.PHIEU_DIEM_REN_LUYEN drl "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = drl.MaSV "
                + "WHERE drl.MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maPhieuDRL);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maPhieuDRL", rs.getLong("MaPhieuDRL"));
                m.put("maHoSoBHYT", rs.getLong("MaPhieuDRL"));
                m.put("maSV", rs.getString("MaSV"));
                m.put("hoTenSV", rs.getNString("HoTen"));
                m.put("maLopHC", rs.getString("MaLopHC"));
                m.put("maHocKy", rs.getString("MaHocKy"));
                m.put("maSoBHXH", rs.getString("MaSoBHXH"));
                m.put("anhTheBHYT", rs.getString("AnhTheBHYT"));
                m.put("coMienThuBHYT", rs.getBoolean("CoMienThuBHYT"));
                m.put("trangThaiBHYT", rs.getNString("TrangThaiBHYT"));
                return m;
            }
        }
    }

    public void updateBhytDecision(Connection conn, long maPhieuDRL, boolean coMienThu, String trangThaiBHYT)
            throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN SET CoMienThuBHYT = ?, TrangThaiBHYT = ? WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, coMienThu);
            ps.setNString(2, trangThaiBHYT);
            ps.setLong(3, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    // ==================== Debt Calculation & Student Debt Queries (API-062..064) ====================

    /**
     * Computes exact tuition from active registrations using mandatory formula:
     * SUM(MON_HOC.SoTinChi * NAM_HOC_HOC_KY.DonGiaTinChi * MON_HOC.HeSoHocPhi).
     */
    public BigDecimal computeRegisteredTuitionVnd(Connection conn, String maSV, String maHocKy, BigDecimal donGiaTinChi)
            throws SQLException {
        String sql = "SELECT mh.SoTinChi, mh.HeSoHocPhi "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE dk.MaSV = ? AND lhp.MaHocKy = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.TrangThaiLHP <> N'Đã hủy'";
        BigDecimal total = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total = total.add(RegistrationRuleEvaluator.calculateTuitionVnd(
                            rs.getInt("SoTinChi"), donGiaTinChi, rs.getBigDecimal("HeSoHocPhi")));
                }
            }
        }
        return total;
    }

    public Map<String, Object> findDebtByStudentAndSemester(Connection conn, String maSV, String maHocKy) throws SQLException {
        String sql = SELECT_DEBT_BASE + " WHERE cn.MaSV = ? AND cn.MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDebtRow(rs) : null;
            }
        }
    }

    public Map<String, Object> findDebtById(Connection conn, long maCongNo) throws SQLException {
        String sql = SELECT_DEBT_BASE + " WHERE cn.MaCongNo = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maCongNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDebtRow(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> listDebtsByStudent(Connection conn, String maSV) throws SQLException {
        String sql = SELECT_DEBT_BASE + " WHERE cn.MaSV = ? ORDER BY hk.NgayBatDau DESC, cn.MaCongNo DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapDebtRow(rs));
                }
            }
        }
        return out;
    }

    public List<Map<String, Object>> listCourseTuitionBreakdown(Connection conn, String maSV, String maHocKy,
                                                                BigDecimal donGiaTinChi) throws SQLException {
        String sql = "SELECT dk.MaDK_KQHT, lhp.MaLHP, mh.MaMonHoc, mh.TenMonHoc, mh.SoTinChi, mh.HeSoHocPhi, dk.CoPhanLoai "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE dk.MaSV = ? AND lhp.MaHocKy = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.TrangThaiLHP <> N'Đã hủy' "
                + "ORDER BY mh.MaMonHoc ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int tc = rs.getInt("SoTinChi");
                    BigDecimal heSo = rs.getBigDecimal("HeSoHocPhi");
                    BigDecimal thanhTien = RegistrationRuleEvaluator.calculateTuitionVnd(tc, donGiaTinChi, heSo);
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("maDK_KQHT", rs.getLong("MaDK_KQHT"));
                    item.put("maLHP", rs.getString("MaLHP"));
                    item.put("maMonHoc", rs.getString("MaMonHoc"));
                    item.put("tenMonHoc", rs.getNString("TenMonHoc"));
                    item.put("soTinChi", tc);
                    item.put("donGiaTinChi", donGiaTinChi);
                    item.put("heSoHocPhi", heSo);
                    item.put("coPhanLoai", rs.getNString("CoPhanLoai"));
                    item.put("thanhTien", thanhTien);
                    out.add(item);
                }
            }
        }
        return out;
    }

    public List<Map<String, Object>> listAllDebts(Connection conn, String maHocKy) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_DEBT_BASE).append(" WHERE 1=1 ");
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND cn.MaHocKy = ? ");
        }
        sql.append(" ORDER BY hk.NgayBatDau DESC, cn.ConNo DESC, cn.MaSV ASC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
                ps.setString(1, maHocKy.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapDebtRow(rs));
                }
            }
        }
        return out;
    }

    public long ensureDebtExists(Connection conn, String maSV, String maHocKy, BigDecimal hocPhiTC, BigDecimal phiBHYT)
            throws SQLException {
        Map<String, Object> existing = findDebtByStudentAndSemester(conn, maSV, maHocKy);
        if (existing != null) {
            return ((Number) existing.get("maCongNo")).longValue();
        }
        BigDecimal hp = nz(hocPhiTC);
        BigDecimal bhyt = nz(phiBHYT);
        BigDecimal tong = hp.add(bhyt);
        String ins = "INSERT INTO dbo.CONG_NO_HOC_KY "
                + "(MaSV, MaHocKy, HocPhiTC, PhiBHYT, CoDangKyBHTN, PhiBHTN, TienMienGiam, "
                + "KhauTruKyTruoc, TongPhaiThu, DaThanhToan, ConNo, TrangThaiCongNo) "
                + "VALUES (?, ?, ?, ?, 0, 0, 0, 0, ?, 0, ?, N'Chờ thanh toán')";
        try (PreparedStatement ps = conn.prepareStatement(ins, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            ps.setBigDecimal(3, hp);
            ps.setBigDecimal(4, bhyt);
            ps.setBigDecimal(5, tong);
            ps.setBigDecimal(6, tong);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    public void updateDebtComponents(Connection conn, long maCongNo, BigDecimal hocPhiTC, BigDecimal phiBHYT,
                                     boolean coDangKyBHTN, BigDecimal phiBHTN, BigDecimal tienMienGiam,
                                     BigDecimal khauTruKyTruoc, BigDecimal tongPhaiThu, BigDecimal conNo,
                                     String trangThaiCongNo) throws SQLException {
        String sql = "UPDATE dbo.CONG_NO_HOC_KY "
                + "SET HocPhiTC = ?, PhiBHYT = ?, CoDangKyBHTN = ?, PhiBHTN = ?, "
                + "TienMienGiam = ?, KhauTruKyTruoc = ?, TongPhaiThu = ?, ConNo = ?, TrangThaiCongNo = ? "
                + "WHERE MaCongNo = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, nz(hocPhiTC));
            ps.setBigDecimal(2, nz(phiBHYT));
            ps.setBoolean(3, coDangKyBHTN);
            ps.setBigDecimal(4, coDangKyBHTN ? nz(phiBHTN) : BigDecimal.ZERO);
            ps.setBigDecimal(5, nz(tienMienGiam));
            ps.setBigDecimal(6, nz(khauTruKyTruoc));
            ps.setBigDecimal(7, nz(tongPhaiThu));
            ps.setBigDecimal(8, nz(conNo));
            ps.setNString(9, trangThaiCongNo);
            ps.setLong(10, maCongNo);
            ps.executeUpdate();
        }
    }

    // ==================== API-065..069: VietQR Transactions & Reconciliation ====================

    public boolean hasPendingReconciliationForStudent(Connection conn, String maSV, Long excludeTxId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT TOP (1) 1 FROM dbo.GIAO_DICH_VIETQR qr "
                        + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = qr.MaCongNo "
                        + "WHERE cn.MaSV = ? AND qr.TrangThai = N'Chờ đối soát'");
        if (excludeTxId != null) {
            sql.append(" AND qr.MaGiaoDichQR <> ?");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, maSV);
            if (excludeTxId != null) ps.setLong(2, excludeTxId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean hasPendingReconciliationForDebt(Connection conn, long maCongNo) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.GIAO_DICH_VIETQR WHERE MaCongNo = ? AND TrangThai = N'Chờ đối soát'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maCongNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsVietQrRef(Connection conn, String maThamChieuQR) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.GIAO_DICH_VIETQR WHERE MaThamChieuQR = ?")) {
            ps.setString(1, maThamChieuQR);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsBankTransactionId(Connection conn, String maGDNganHang) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.GIAO_DICH_VIETQR WHERE MaGDNganHang = ?")) {
            ps.setString(1, maGDNganHang);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public long insertVietQrTransaction(Connection conn, long maCongNo, String maThamChieuQR, BigDecimal soTien)
            throws SQLException {
        String sql = "INSERT INTO dbo.GIAO_DICH_VIETQR "
                + "(MaCongNo, MaThamChieuQR, SoTien, CreatedAt, CoQuaHan24h, TrangThai) "
                + "VALUES (?, ?, ?, ?, 0, N'Khởi tạo mã QR')";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, maCongNo);
            ps.setString(2, maThamChieuQR);
            ps.setBigDecimal(3, soTien);
            ps.setTimestamp(4, TimeUtil.nowTimestamp());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    public void submitVietQrReceipt(Connection conn, long maGiaoDichQR, BigDecimal soTien, String anhBienLaiGuid)
            throws SQLException {
        String sql = "UPDATE dbo.GIAO_DICH_VIETQR "
                + "SET SoTien = ?, AnhBienLai = ?, CreatedAt = ?, CoQuaHan24h = 0, TrangThai = N'Chờ đối soát' "
                + "WHERE MaGiaoDichQR = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, soTien);
            ps.setString(2, anhBienLaiGuid);
            ps.setTimestamp(3, TimeUtil.nowTimestamp());
            ps.setLong(4, maGiaoDichQR);
            ps.executeUpdate();
        }
    }

    public Map<String, Object> findVietQrById(Connection conn, long maGiaoDichQR) throws SQLException {
        String sql = SELECT_VIETQR_BASE + " WHERE qr.MaGiaoDichQR = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maGiaoDichQR);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapVietQrRow(rs) : null;
            }
        }
    }

    public Map<String, Object> findLatestConfirmedVietQrForDebt(Connection conn, long maCongNo) throws SQLException {
        String sql = "SELECT TOP (1) qr.MaGiaoDichQR, qr.MaThamChieuQR, qr.MaGDNganHang, qr.ThoiGianDoiSoat, "
                + "qr.NguoiDoiSoat_KT, COALESCE(cb.HoTen, qr.NguoiDoiSoat_KT) AS TenNguoiDoiSoat "
                + "FROM dbo.GIAO_DICH_VIETQR qr "
                + "LEFT JOIN dbo.CAN_BO_NHAN_VIEN cb ON cb.MaCBNV = qr.NguoiDoiSoat_KT "
                + "WHERE qr.MaCongNo = ? AND qr.TrangThai = N'Đã xác nhận' "
                + "ORDER BY qr.ThoiGianDoiSoat DESC, qr.MaGiaoDichQR DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maCongNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maGiaoDichQR", rs.getLong("MaGiaoDichQR"));
                m.put("maThamChieuQR", rs.getString("MaThamChieuQR"));
                m.put("maGDNganHang", rs.getString("MaGDNganHang"));
                m.put("thoiGianDoiSoat", TimeUtil.formatIso(rs.getTimestamp("ThoiGianDoiSoat")));
                m.put("nguoiDoiSoat", rs.getNString("TenNguoiDoiSoat"));
                return m;
            }
        }
    }

    public List<Map<String, Object>> listVietQrByStudent(Connection conn, String maSV) throws SQLException {
        String sql = SELECT_VIETQR_BASE + " WHERE cn.MaSV = ? ORDER BY qr.CreatedAt DESC, qr.MaGiaoDichQR DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapVietQrRow(rs));
                }
            }
        }
        return out;
    }

    /**
     * API-068: Pending VietQR queue strictly sorted CoQuaHan24h DESC, CreatedAt ASC.
     */
    public List<Map<String, Object>> listVietQrQueue(Connection conn, String maHocKy, String trangThaiFilter)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_VIETQR_BASE).append(" WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (trangThaiFilter != null && !trangThaiFilter.isBlank() && !"ALL".equalsIgnoreCase(trangThaiFilter)) {
            sql.append(" AND qr.TrangThai = ? ");
            params.add(trangThaiFilter.trim());
        }
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND cn.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        // Mandatory UC-28 priority ordering: Overdue >24h working hours pinned to top, oldest first
        sql.append(" ORDER BY qr.CoQuaHan24h DESC, qr.CreatedAt ASC, qr.MaGiaoDichQR ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            for (String p : params) {
                ps.setNString(idx++, p);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapVietQrRow(rs));
                }
            }
        }
        return out;
    }

    public void confirmVietQr(Connection conn, long maGiaoDichQR, String nguoiDoiSoat,
                              String maGDNganHang, BigDecimal soTienThucNhan) throws SQLException {
        String sql = "UPDATE dbo.GIAO_DICH_VIETQR "
                + "SET NguoiDoiSoat_KT = ?, MaGDNganHang = ?, SoTienThucNhan = ?, "
                + "ThoiGianDoiSoat = ?, TrangThai = N'Đã xác nhận', LyDoTuChoi = NULL "
                + "WHERE MaGiaoDichQR = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nguoiDoiSoat);
            ps.setString(2, maGDNganHang);
            ps.setBigDecimal(3, soTienThucNhan);
            ps.setTimestamp(4, TimeUtil.nowTimestamp());
            ps.setLong(5, maGiaoDichQR);
            ps.executeUpdate();
        }
    }

    public void rejectVietQr(Connection conn, long maGiaoDichQR, String nguoiDoiSoat, String lyDoTuChoi)
            throws SQLException {
        String sql = "UPDATE dbo.GIAO_DICH_VIETQR "
                + "SET NguoiDoiSoat_KT = ?, ThoiGianDoiSoat = ?, LyDoTuChoi = ?, TrangThai = N'Từ chối đối soát' "
                + "WHERE MaGiaoDichQR = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nguoiDoiSoat);
            ps.setTimestamp(2, TimeUtil.nowTimestamp());
            ps.setNString(3, lyDoTuChoi);
            ps.setLong(4, maGiaoDichQR);
            ps.executeUpdate();
        }
    }

    public void updateDebtPaymentAndReceipt(Connection conn, long maCongNo, BigDecimal daThanhToan,
                                            BigDecimal conNo, String trangThaiCongNo, String fileBienLaiPdf)
            throws SQLException {
        String sql = "UPDATE dbo.CONG_NO_HOC_KY "
                + "SET DaThanhToan = ?, ConNo = ?, TrangThaiCongNo = ?, "
                + "FileBienLaiPDF = COALESCE(?, FileBienLaiPDF) "
                + "WHERE MaCongNo = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, nz(daThanhToan));
            ps.setBigDecimal(2, nz(conNo));
            ps.setNString(3, trangThaiCongNo);
            if (fileBienLaiPdf == null || fileBienLaiPdf.isBlank()) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, fileBienLaiPdf);
            }
            ps.setLong(5, maCongNo);
            ps.executeUpdate();
        }
    }

    public boolean hasOtherOverdueUnpaidDebts(Connection conn, String maSV, long excludeMaCongNo, LocalDate todayVn)
            throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.CONG_NO_HOC_KY cn "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = cn.MaHocKy "
                + "WHERE cn.MaSV = ? AND cn.MaCongNo <> ? AND cn.ConNo > 0 "
                + "  AND hk.NgayHanChotHocPhi IS NOT NULL AND hk.NgayHanChotHocPhi < ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setLong(2, excludeMaCongNo);
            ps.setDate(3, Date.valueOf(todayVn));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * BR-23: Updates ONLY TAI_KHOAN.CoKhoaCongHocPhi (strictly never modifies CoCamThi).
     */
    public void setPortalFeeLock(Connection conn, String maSV, boolean locked) throws SQLException {
        String sql = "UPDATE dbo.TAI_KHOAN SET CoKhoaCongHocPhi = ? WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, locked);
            ps.setString(2, maSV);
            ps.executeUpdate();
        }
    }

    // ==================== API-071: Refund Requests (PHIEU_HOAN_PHI) ====================

    public List<Map<String, Object>> listRefunds(Connection conn, String maHocKy, String maSVScope, String trangThai)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT hp.MaPhieuHoan, hp.MaCongNo, cn.MaSV, sv.HoTen, cn.MaHocKy, hp.MaLHP_BiHuy, "
                        + "hp.NguoiXuLy_KT, hp.SoTienHoan, hp.GhiChu, hp.NgayTao, hp.NgayXuLy, hp.TrangThai "
                        + "FROM dbo.PHIEU_HOAN_PHI hp "
                        + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = hp.MaCongNo "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                        + "WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND cn.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (maSVScope != null && !maSVScope.isBlank()) {
            sql.append(" AND cn.MaSV = ? ");
            params.add(maSVScope.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND hp.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        sql.append(" ORDER BY hp.NgayTao DESC, hp.MaPhieuHoan DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (String p : params) ps.setNString(i++, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapRefundRow(rs));
                }
            }
        }
        return out;
    }

    public Map<String, Object> findRefundById(Connection conn, int maPhieuHoan) throws SQLException {
        String sql = "SELECT hp.MaPhieuHoan, hp.MaCongNo, cn.MaSV, sv.HoTen, cn.MaHocKy, hp.MaLHP_BiHuy, "
                + "hp.NguoiXuLy_KT, hp.SoTienHoan, hp.GhiChu, hp.NgayTao, hp.NgayXuLy, hp.TrangThai "
                + "FROM dbo.PHIEU_HOAN_PHI hp "
                + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = hp.MaCongNo "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                + "WHERE hp.MaPhieuHoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maPhieuHoan);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRefundRow(rs) : null;
            }
        }
    }

    public void updateRefundProcessed(Connection conn, int maPhieuHoan, String nguoiXuLy,
                                      String newTrangThai, String ghiChu) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_HOAN_PHI "
                + "SET NguoiXuLy_KT = ?, NgayXuLy = ?, GhiChu = ?, TrangThai = ? "
                + "WHERE MaPhieuHoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nguoiXuLy);
            ps.setTimestamp(2, TimeUtil.nowTimestamp());
            ps.setNString(3, ghiChu);
            ps.setNString(4, newTrangThai);
            ps.setInt(5, maPhieuHoan);
            ps.executeUpdate();
        }
    }

    /**
     * When refund is KHAU_TRU_KY_SAU, locates next chronological semester after currentMaHK;
     * if student already has a CONG_NO_HOC_KY row for that next semester, adds soTienHoan to KhauTruKyTruoc & recomputes ConNo.
     * Returns next semester code if applied immediately, or null if it will be applied when next semester locks.
     */
    public String applyCarryOverToNextSemesterDebt(Connection conn, String maSV, String currentMaHK, BigDecimal soTienHoan)
            throws SQLException {
        String nextHK = null;
        String findNextSql = "SELECT TOP (1) nxt.MaHocKy FROM dbo.NAM_HOC_HOC_KY nxt "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY cur ON cur.MaHocKy = ? "
                + "WHERE nxt.NgayBatDau > cur.NgayBatDau ORDER BY nxt.NgayBatDau ASC";
        try (PreparedStatement ps = conn.prepareStatement(findNextSql)) {
            ps.setString(1, currentMaHK);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) nextHK = rs.getString("MaHocKy");
            }
        }
        if (nextHK == null) {
            return null;
        }
        Map<String, Object> nextDebt = findDebtByStudentAndSemester(conn, maSV, nextHK);
        if (nextDebt == null) {
            return null; // PlanningDao.lockSemesterAndGenerateDebts will pick it up at lock time
        }
        long nextDebtId = ((Number) nextDebt.get("maCongNo")).longValue();
        BigDecimal hp = (BigDecimal) nextDebt.get("hocPhiTC");
        BigDecimal bhyt = (BigDecimal) nextDebt.get("phiBHYT");
        boolean coBhtn = Boolean.TRUE.equals(nextDebt.get("coDangKyBHTN"));
        BigDecimal bhtn = (BigDecimal) nextDebt.get("phiBHTN");
        BigDecimal mg = (BigDecimal) nextDebt.get("tienMienGiam");
        BigDecimal kt = ((BigDecimal) nextDebt.get("khauTruKyTruoc")).add(nz(soTienHoan));
        BigDecimal daTT = (BigDecimal) nextDebt.get("daThanhToan");

        BigDecimal tong = hp.add(bhyt).add(coBhtn ? bhtn : BigDecimal.ZERO).subtract(mg).subtract(kt);
        if (tong.compareTo(BigDecimal.ZERO) < 0) tong = BigDecimal.ZERO;
        BigDecimal conNo = tong.subtract(daTT);
        if (conNo.compareTo(BigDecimal.ZERO) < 0) conNo = BigDecimal.ZERO;
        String status = String.valueOf(nextDebt.get("trangThaiCongNo"));
        if (conNo.compareTo(BigDecimal.ZERO) == 0 && !"Tạm tính".equals(status)) {
            status = "Đã thanh toán đủ";
        }
        updateDebtComponents(conn, nextDebtId, hp, bhyt, coBhtn, bhtn, mg, kt, tong, conNo, status);
        return nextHK;
    }

    // ==================== API-072: Lecturer Payroll Settlement (BR-09 Locked Rates) ====================

    public List<Map<String, Object>> computePayrollRows(Connection conn, String maHocKy, String maKhoa, String maGVScope)
            throws SQLException {
        Map<String, Object> feeCfg = findFeeConfig(conn, maHocKy);
        if (feeCfg == null) {
            return List.of();
        }
        BigDecimal donGiaCoiThi = nz((BigDecimal) feeCfg.get("donGiaCoiThi"));
        @SuppressWarnings("unchecked")
        Map<String, BigDecimal> degreeRates = (Map<String, BigDecimal>) feeCfg.get("dinhMucMap");

        // 1. Load lecturers matching scope
        StringBuilder gvSql = new StringBuilder(
                "SELECT MaGV, HoTen, MaKhoa, HocVi, TrangThaiGV FROM dbo.GIANG_VIEN WHERE 1=1 ");
        List<String> gvParams = new ArrayList<>();
        if (maKhoa != null && !maKhoa.isBlank() && !"ALL".equalsIgnoreCase(maKhoa)) {
            gvSql.append(" AND MaKhoa = ? ");
            gvParams.add(maKhoa.trim());
        }
        if (maGVScope != null && !maGVScope.isBlank()) {
            gvSql.append(" AND MaGV = ? ");
            gvParams.add(maGVScope.trim());
        }
        gvSql.append(" ORDER BY MaKhoa ASC, MaGV ASC");

        Map<String, PayrollAccumulator> byGv = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(gvSql.toString())) {
            int i = 1;
            for (String p : gvParams) ps.setString(i++, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PayrollAccumulator acc = new PayrollAccumulator();
                    acc.maGV = rs.getString("MaGV");
                    acc.hoTen = rs.getNString("HoTen");
                    acc.maKhoa = rs.getString("MaKhoa");
                    acc.hocVi = rs.getNString("HocVi");
                    byGv.put(acc.maGV, acc);
                }
            }
        }
        if (byGv.isEmpty()) {
            return List.of();
        }

        // 2. Teaching periods from active/completed LOP_HOC_PHAN in maHocKy
        String lhpSql = "SELECT lhp.MaGV, SUM(mh.SoTietLT + mh.SoTietTH) AS BaseTiet "
                + "FROM dbo.LOP_HOC_PHAN lhp "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE lhp.MaHocKy = ? AND lhp.MaGV IS NOT NULL "
                + "  AND lhp.TrangThaiLHP NOT IN (N'Dự kiến', N'Đã hủy') "
                + "GROUP BY lhp.MaGV";
        try (PreparedStatement ps = conn.prepareStatement(lhpSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PayrollAccumulator acc = byGv.get(rs.getString("MaGV"));
                    if (acc != null) {
                        acc.tietLop += rs.getInt("BaseTiet");
                    }
                }
            }
        }

        // 3. Approved PHIEU_DAY_BU in maHocKy:
        //    Subtract leave session from original LHP.MaGV, add approved makeup periods directly to PHIEU_DAY_BU.MaGV
        String mkSql = "SELECT pb.MaGV AS MakeupGV, lhp.MaGV AS OriginalGV, pb.TietBD_SoTiet "
                + "FROM dbo.PHIEU_DAY_BU pb "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = pb.MaLHP "
                + "WHERE lhp.MaHocKy = ? AND pb.TrangThai = N'Đã duyệt dạy bù'";
        try (PreparedStatement ps = conn.prepareStatement(mkSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int soTietBu = 0;
                    try {
                        soTietBu = ScheduleConflictUtil.parseTietBDSoTiet(rs.getString("TietBD_SoTiet")).getSoTiet();
                    } catch (Exception ignored) {
                        // ignore malformed period
                    }
                    if (soTietBu <= 0) continue;
                    String origGv = rs.getString("OriginalGV");
                    String mkGv = rs.getString("MakeupGV");
                    if (origGv != null && byGv.containsKey(origGv)) {
                        byGv.get(origGv).tietNghi += soTietBu;
                    }
                    if (mkGv != null && byGv.containsKey(mkGv)) {
                        byGv.get(mkGv).tietDayBu += soTietBu;
                    }
                }
            }
        }

        // 4. Proctoring shifts from TUI_BAI_THI (CanBoCoiThi1, CanBoCoiThi2) in maHocKy
        String examSql = "SELECT t.CanBoCoiThi1, t.CanBoCoiThi2 "
                + "FROM dbo.TUI_BAI_THI t "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = t.MaLHP "
                + "WHERE lhp.MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(examSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String cb1 = rs.getNString("CanBoCoiThi1");
                    String cb2 = rs.getNString("CanBoCoiThi2");
                    for (PayrollAccumulator acc : byGv.values()) {
                        if (matchesProctor(cb1, acc.maGV, acc.hoTen)) acc.caCoiThi++;
                        if (matchesProctor(cb2, acc.maGV, acc.hoTen)) acc.caCoiThi++;
                    }
                }
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (PayrollAccumulator acc : byGv.values()) {
            int tongTietThucDay = Math.max(0, acc.tietLop - acc.tietNghi + acc.tietDayBu);
            BigDecimal donGiaTiet = resolveRateForDegree(acc.hocVi, degreeRates);
            BigDecimal tienGiangDay = donGiaTiet.multiply(BigDecimal.valueOf(tongTietThucDay));
            BigDecimal tienCoiThi = donGiaCoiThi.multiply(BigDecimal.valueOf(acc.caCoiThi));
            BigDecimal thanhTien = tienGiangDay.add(tienCoiThi);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("maGV", acc.maGV);
            m.put("hoTen", acc.hoTen);
            m.put("maKhoa", acc.maKhoa);
            m.put("maHocKy", maHocKy);
            m.put("hocVi", acc.hocVi);
            m.put("tietLopGoc", acc.tietLop);
            m.put("tietNghi", acc.tietNghi);
            m.put("tietDayBuDaDuyet", acc.tietDayBu);
            m.put("tongTietThucDay", tongTietThucDay);
            m.put("tongCaCoiThi", acc.caCoiThi);
            m.put("donGiaTiet", donGiaTiet);
            m.put("donGiaCoiThi", donGiaCoiThi);
            m.put("tienGiangDay", tienGiangDay);
            m.put("tienCoiThi", tienCoiThi);
            m.put("thanhTien", thanhTien);
            rows.add(m);
        }
        return rows;
    }

    public List<Map<String, Object>> listPolicyExemptionsFromAudit(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT TOP (100) a.MaLog, a.NguoiThucHien, a.MaBanGhi, a.DuLieuMoi, a.LyDo, a.ThoiGian "
                + "FROM dbo.AUDIT_LOG a "
                + "WHERE a.LoaiNghiepVu = N'Miễn giảm chính sách' AND a.TenBang = 'CONG_NO_HOC_KY' "
                + "ORDER BY a.MaLog DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> parsed = parseJsonObjectSafe(rs.getNString("DuLieuMoi"));
                String hk = parsed.get("maHocKy") == null ? "" : String.valueOf(parsed.get("maHocKy"));
                if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)
                        && !hk.isEmpty() && !maHocKy.equalsIgnoreCase(hk)) {
                    continue;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("MaLog"));
                row.put("maSV", parsed.getOrDefault("maSV", rs.getString("MaBanGhi")));
                row.put("hoTenSV", parsed.getOrDefault("hoTenSV", ""));
                row.put("maLopHC", parsed.getOrDefault("maLopHC", ""));
                row.put("maHocKy", hk);
                row.put("dienChinhSach", parsed.getOrDefault("dienChinhSach", ""));
                row.put("phanTramMienGiam", parsed.getOrDefault("phanTramMienGiam", 0));
                row.put("soTienGiam", parsed.getOrDefault("soTienGiam", 0));
                row.put("lyDo", rs.getNString("LyDo"));
                row.put("nguoiDuyetCTSV", rs.getString("NguoiThucHien"));
                row.put("ngayDuyet", TimeUtil.formatIso(rs.getTimestamp("ThoiGian")));
                out.add(row);
            }
        }
        return out;
    }

    // ==================== API-070: Background Scheduler Queries ====================

    /**
     * Job 1 (00:00:00 UTC+07:00): Finds student accounts eligible for CoKhoaCongHocPhi = 1:
     * - ConNo > 0 on a semester with NgayHanChotHocPhi < todayVn
     * - Student TrangThaiHocVu <> 'Đã tốt nghiệp'
     * - Account not yet locked (CoKhoaCongHocPhi = 0)
     * - NO pending VietQR receipt submitted on time (CreatedAt <= NgayHanChotHocPhi 23:59:59)
     */
    public List<String> findOverdueUnpaidStudentAccounts(Connection conn, LocalDate todayVn, int limit) throws SQLException {
        String sql = "SELECT DISTINCT TOP (?) cn.MaSV "
                + "FROM dbo.CONG_NO_HOC_KY cn "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = cn.MaHocKy "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = cn.MaSV "
                + "WHERE cn.ConNo > 0 "
                + "  AND hk.NgayHanChotHocPhi IS NOT NULL "
                + "  AND hk.NgayHanChotHocPhi < ? "
                + "  AND sv.TrangThaiHocVu <> N'Đã tốt nghiệp' "
                + "  AND tk.CoKhoaCongHocPhi = 0 "
                + "  AND NOT EXISTS ( "
                + "      SELECT 1 FROM dbo.GIAO_DICH_VIETQR qr "
                + "      WHERE qr.MaCongNo = cn.MaCongNo "
                + "        AND qr.TrangThai = N'Chờ đối soát' "
                + "        AND qr.CreatedAt <= DATEADD(SECOND, 86399, CAST(hk.NgayHanChotHocPhi AS DATETIME2(0))) "
                + "  ) "
                + "ORDER BY cn.MaSV ASC";
        List<String> accounts = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            ps.setDate(2, Date.valueOf(todayVn));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    accounts.add(rs.getString("MaSV"));
                }
            }
        }
        return accounts;
    }

    /**
     * Batch locks TAI_KHOAN.CoKhoaCongHocPhi = 1 ONLY (NEVER modifies CoCamThi).
     */
    public int lockAccountsBatch(Connection conn, List<String> maSVList) throws SQLException {
        if (maSVList == null || maSVList.isEmpty()) return 0;
        String sql = "UPDATE dbo.TAI_KHOAN SET CoKhoaCongHocPhi = 1 WHERE MaTaiKhoan = ? AND CoKhoaCongHocPhi = 0";
        int total = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String maSV : maSVList) {
                ps.setString(1, maSV);
                ps.addBatch();
            }
            int[] counts = ps.executeBatch();
            for (int c : counts) {
                if (c > 0) total += c;
            }
        }
        return total;
    }

    public static final class PendingVietQrCheckRow {
        public long maGiaoDichQR;
        public LocalDateTime createdAt;
        public String lichNghiLeJson;
    }

    /**
     * Job 2 (every 15 min): Loads pending VietQR transactions not yet flagged CoQuaHan24h = 1.
     */
    public List<PendingVietQrCheckRow> listPendingVietQrFor24hCheck(Connection conn) throws SQLException {
        String sql = "SELECT qr.MaGiaoDichQR, qr.CreatedAt, hk.LichNghiLeJSON "
                + "FROM dbo.GIAO_DICH_VIETQR qr "
                + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = qr.MaCongNo "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = cn.MaHocKy "
                + "WHERE qr.TrangThai = N'Chờ đối soát' AND qr.CoQuaHan24h = 0";
        List<PendingVietQrCheckRow> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                PendingVietQrCheckRow r = new PendingVietQrCheckRow();
                r.maGiaoDichQR = rs.getLong("MaGiaoDichQR");
                r.createdAt = TimeUtil.fromTimestamp(rs.getTimestamp("CreatedAt"));
                r.lichNghiLeJson = rs.getNString("LichNghiLeJSON");
                out.add(r);
            }
        }
        return out;
    }

    public int markVietQrOverdue24hBatch(Connection conn, List<Long> txIds) throws SQLException {
        if (txIds == null || txIds.isEmpty()) return 0;
        String sql = "UPDATE dbo.GIAO_DICH_VIETQR SET CoQuaHan24h = 1 WHERE MaGiaoDichQR = ? AND CoQuaHan24h = 0";
        int total = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Long id : txIds) {
                ps.setLong(1, id);
                ps.addBatch();
            }
            int[] counts = ps.executeBatch();
            for (int c : counts) {
                if (c > 0) total += c;
            }
        }
        return total;
    }

    // ==================== Private SQL & Row Mappers ====================

    private static final String SELECT_DEBT_BASE =
            "SELECT cn.MaCongNo, cn.MaSV, sv.HoTen, sv.MaLopHC, sv.TrangThaiHocVu, tk.CoKhoaCongHocPhi, "
                    + "cn.MaHocKy, hk.NamHoc, hk.NgayHanChotHocPhi, hk.DonGiaTinChi, hk.PhiBHYT AS MucPhiBHYT, "
                    + "hk.PhiBHTN_TuNguyen AS MucPhiBHTN, hk.TrangThaiDotDK, "
                    + "cn.HocPhiTC, cn.PhiBHYT, cn.CoDangKyBHTN, cn.PhiBHTN, cn.TienMienGiam, cn.KhauTruKyTruoc, "
                    + "cn.TongPhaiThu, cn.DaThanhToan, cn.ConNo, cn.FileBienLaiPDF, cn.TrangThaiCongNo, "
                    + "drl.MaPhieuDRL, drl.MaSoBHXH, drl.AnhTheBHYT, drl.CoMienThuBHYT, drl.TrangThaiBHYT "
                    + "FROM dbo.CONG_NO_HOC_KY cn "
                    + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                    + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = cn.MaSV "
                    + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = cn.MaHocKy "
                    + "LEFT JOIN dbo.PHIEU_DIEM_REN_LUYEN drl ON drl.MaSV = cn.MaSV AND drl.MaHocKy = cn.MaHocKy ";

    private static final String SELECT_VIETQR_BASE =
            "SELECT qr.MaGiaoDichQR, qr.MaCongNo, cn.MaSV, sv.HoTen, sv.MaLopHC, sv.TrangThaiHocVu, "
                    + "cn.MaHocKy, cn.ConNo AS CongNoHienTai, cn.TongPhaiThu, cn.DaThanhToan, cn.FileBienLaiPDF, "
                    + "hk.NgayHanChotHocPhi, hk.LichNghiLeJSON, "
                    + "qr.NguoiDoiSoat_KT, qr.MaThamChieuQR, qr.SoTien, qr.SoTienThucNhan, qr.AnhBienLai, "
                    + "qr.CreatedAt, qr.ThoiGianDoiSoat, qr.MaGDNganHang, qr.CoQuaHan24h, qr.LyDoTuChoi, qr.TrangThai "
                    + "FROM dbo.GIAO_DICH_VIETQR qr "
                    + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = qr.MaCongNo "
                    + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                    + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = cn.MaHocKy ";

    private static Map<String, Object> mapFeeConfigRow(ResultSet rs) throws SQLException {
        String trangThaiDotDK = rs.getNString("TrangThaiDotDK");
        boolean isLocked = "Đã khóa sổ đăng ký".equals(trangThaiDotDK);
        String dinhMucJson = rs.getNString("DinhMucThuLaoJSON");
        Map<String, BigDecimal> rates = parseDinhMucRates(dinhMucJson);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("namHoc", rs.getString("NamHoc"));
        m.put("loaiKy", rs.getNString("LoaiKy"));
        m.put("ngayBatDau", TimeUtil.formatDate(rs.getDate("NgayBatDau")));
        m.put("ngayKetThuc", TimeUtil.formatDate(rs.getDate("NgayKetThuc")));
        m.put("ngayChotSoDK", TimeUtil.formatIso(rs.getTimestamp("NgayChotSoDK")));
        String hanChot = TimeUtil.formatDate(rs.getDate("NgayHanChotHocPhi"));
        m.put("ngayHanChotHocPhi", hanChot);
        m.put("ngayHanChot", hanChot);
        m.put("trangThaiDotDK", trangThaiDotDK);
        m.put("isLocked", isLocked);
        m.put("donGiaTinChi", nz(rs.getBigDecimal("DonGiaTinChi")));
        m.put("phiBHYT", nz(rs.getBigDecimal("PhiBHYT")));
        m.put("phiBHTN_TuNguyen", nz(rs.getBigDecimal("PhiBHTN_TuNguyen")));
        m.put("donGiaCoiThi", nz(rs.getBigDecimal("DonGiaCoiThi")));
        m.put("dinhMucThuLaoJSON", dinhMucJson);
        m.put("dinhMucThuLaoTheoHocVi", rates);
        m.put("dinhMucMap", rates);
        // Flat Portal 2 FeeConfigDto aliases
        m.put("dinhMucCuNhan", rates.getOrDefault("CuNhan", BigDecimal.ZERO));
        m.put("dinhMucThacSi", rates.getOrDefault("ThacSi", BigDecimal.ZERO));
        m.put("dinhMucTienSi", rates.getOrDefault("TienSi", BigDecimal.ZERO));
        m.put("dinhMucPGS", rates.getOrDefault("PGS", BigDecimal.ZERO));
        m.put("dinhMucGS", rates.getOrDefault("GS", BigDecimal.ZERO));
        return m;
    }

    private static Map<String, Object> mapDebtRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        String filePdf = rs.getString("FileBienLaiPDF");
        m.put("maCongNo", rs.getLong("MaCongNo"));
        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTenSV", rs.getNString("HoTen"));
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
        m.put("coKhoaCongHocPhi", rs.getBoolean("CoKhoaCongHocPhi"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("namHoc", rs.getString("NamHoc"));
        String hanChot = TimeUtil.formatDate(rs.getDate("NgayHanChotHocPhi"));
        m.put("ngayHanChotHocPhi", hanChot);
        m.put("ngayHanChot", hanChot);
        m.put("donGiaTinChi", nz(rs.getBigDecimal("DonGiaTinChi")));
        m.put("mucPhiBHYT", nz(rs.getBigDecimal("MucPhiBHYT")));
        m.put("mucPhiBHTN", nz(rs.getBigDecimal("MucPhiBHTN")));
        m.put("hocPhiTC", nz(rs.getBigDecimal("HocPhiTC")));
        m.put("phiBHYT", nz(rs.getBigDecimal("PhiBHYT")));
        m.put("coDangKyBHTN", rs.getBoolean("CoDangKyBHTN"));
        m.put("phiBHTN", nz(rs.getBigDecimal("PhiBHTN")));
        m.put("tienMienGiam", nz(rs.getBigDecimal("TienMienGiam")));
        m.put("khauTruKyTruoc", nz(rs.getBigDecimal("KhauTruKyTruoc")));
        m.put("tongPhaiThu", nz(rs.getBigDecimal("TongPhaiThu")));
        m.put("daThanhToan", nz(rs.getBigDecimal("DaThanhToan")));
        m.put("conNo", nz(rs.getBigDecimal("ConNo")));
        m.put("fileBienLaiPDF", filePdf);
        m.put("soBienLai", filePdf);
        m.put("receiptPdfUrl", filePdf != null ? ("/api/v1/finance/debts/" + rs.getLong("MaCongNo") + "/receipt-pdf") : null);
        m.put("trangThaiCongNo", rs.getNString("TrangThaiCongNo"));
        m.put("maPhieuDRL", rs.getObject("MaPhieuDRL") != null ? rs.getLong("MaPhieuDRL") : null);
        m.put("maSoBHXH", rs.getString("MaSoBHXH"));
        m.put("anhTheBHYT", rs.getString("AnhTheBHYT"));
        m.put("coMienThuBHYT", rs.getObject("CoMienThuBHYT") != null && rs.getBoolean("CoMienThuBHYT"));
        m.put("trangThaiBHYT", rs.getNString("TrangThaiBHYT") != null ? rs.getNString("TrangThaiBHYT") : "Chưa kê khai");
        return m;
    }

    private static Map<String, Object> mapVietQrRow(ResultSet rs) throws SQLException {
        Timestamp createdTs = rs.getTimestamp("CreatedAt");
        LocalDateTime createdLdt = TimeUtil.fromTimestamp(createdTs);
        Date hanChotSql = rs.getDate("NgayHanChotHocPhi");
        LocalDate hanChot = hanChotSql == null ? null : hanChotSql.toLocalDate();
        String holidaysJson = rs.getNString("LichNghiLeJSON");
        List<ScheduleConflictUtil.HolidayItem> holidays = WorkingHoursCalculator.parseHolidaysJson(holidaysJson);

        String trangThai = rs.getNString("TrangThai");
        LocalDateTime refEnd = "Chờ đối soát".equals(trangThai)
                ? TimeUtil.nowLocal()
                : (rs.getTimestamp("ThoiGianDoiSoat") != null ? TimeUtil.fromTimestamp(rs.getTimestamp("ThoiGianDoiSoat")) : TimeUtil.nowLocal());
        long workingSec = WorkingHoursCalculator.calculateWorkingSeconds(createdLdt, refEnd, holidays);
        boolean liveOverdue24h = rs.getBoolean("CoQuaHan24h")
                || ("Chờ đối soát".equals(trangThai) && workingSec > WorkingHoursCalculator.WORKING_24H_THRESHOLD_SECONDS);
        boolean nopDungHan = hanChot == null || WorkingHoursCalculator.isSubmittedOnTime(createdLdt, hanChot);

        String anhBienLai = rs.getString("AnhBienLai");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maGiaoDichQR", rs.getLong("MaGiaoDichQR"));
        m.put("maCongNo", rs.getLong("MaCongNo"));
        m.put("maThamChieuQR", rs.getString("MaThamChieuQR"));
        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTenSV", rs.getNString("HoTen"));
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("ngayHanChotHocPhi", TimeUtil.formatDate(hanChotSql));
        m.put("congNoHienTai", nz(rs.getBigDecimal("CongNoHienTai")));
        m.put("tongPhaiThu", nz(rs.getBigDecimal("TongPhaiThu")));
        m.put("daThanhToan", nz(rs.getBigDecimal("DaThanhToan")));
        m.put("soTien", nz(rs.getBigDecimal("SoTien")));
        m.put("soTienKhaiBao", nz(rs.getBigDecimal("SoTien")));
        m.put("soTienThucNhan", rs.getBigDecimal("SoTienThucNhan"));
        m.put("anhBienLai", anhBienLai);
        m.put("anhBienLaiUrl", anhBienLai != null ? ("/api/v1/files/" + anhBienLai) : null);
        m.put("createdAt", TimeUtil.formatIso(createdTs));
        m.put("thoiGianDoiSoat", TimeUtil.formatIso(rs.getTimestamp("ThoiGianDoiSoat")));
        m.put("nguoiDoiSoatKT", rs.getString("NguoiDoiSoat_KT"));
        m.put("maGDNganHang", rs.getString("MaGDNganHang"));
        m.put("soBienLai", rs.getString("FileBienLaiPDF"));
        m.put("coQuaHan24h", liveOverdue24h);
        m.put("workingHoursElapsed", Math.round((workingSec / 3600.0) * 100.0) / 100.0);
        m.put("thoiGianChoLV", WorkingHoursCalculator.formatWorkingDuration(workingSec));
        m.put("nopDungHan", nopDungHan);
        m.put("lyDoTuChoi", rs.getNString("LyDoTuChoi"));
        m.put("trangThai", trangThai);
        return m;
    }

    private static Map<String, Object> mapRefundRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maPhieuHoan", rs.getInt("MaPhieuHoan"));
        m.put("maCongNo", rs.getLong("MaCongNo"));
        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTenSV", rs.getNString("HoTen"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("maLHP_BiHuy", rs.getString("MaLHP_BiHuy"));
        m.put("maLHPBiHuy", rs.getString("MaLHP_BiHuy")); // Portal 2 alias
        m.put("nguoiXuLyKT", rs.getString("NguoiXuLy_KT"));
        m.put("soTienHoan", nz(rs.getBigDecimal("SoTienHoan")));
        m.put("ghiChu", rs.getNString("GhiChu"));
        m.put("ngayTao", TimeUtil.formatIso(rs.getTimestamp("NgayTao")));
        m.put("ngayXuLy", TimeUtil.formatIso(rs.getTimestamp("NgayXuLy")));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static final class PayrollAccumulator {
        String maGV;
        String hoTen;
        String maKhoa;
        String hocVi;
        int tietLop;
        int tietNghi;
        int tietDayBu;
        int caCoiThi;
    }

    private static boolean matchesProctor(String canBoLabel, String maGV, String hoTen) {
        if (canBoLabel == null || canBoLabel.isBlank()) return false;
        String norm = canBoLabel.trim().toLowerCase(Locale.ROOT);
        if (maGV != null && norm.equals(maGV.trim().toLowerCase(Locale.ROOT))) return true;
        if (maGV != null && norm.contains(maGV.trim().toLowerCase(Locale.ROOT))) return true;
        return hoTen != null && !hoTen.isBlank() && norm.contains(hoTen.trim().toLowerCase(Locale.ROOT));
    }

    public static Map<String, BigDecimal> parseDinhMucRates(String json) {
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        rates.put("CuNhan", BigDecimal.ZERO);
        rates.put("ThacSi", BigDecimal.ZERO);
        rates.put("TienSi", BigDecimal.ZERO);
        rates.put("PGS", BigDecimal.ZERO);
        rates.put("GS", BigDecimal.ZERO);
        if (json == null || json.isBlank()) return rates;
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> raw = JsonUtil.mapper().readValue(json, Map.class);
            for (Map.Entry<String, Object> e : raw.entrySet()) {
                if (e.getValue() != null) {
                    rates.put(e.getKey(), new BigDecimal(String.valueOf(e.getValue()).trim()));
                }
            }
        } catch (Exception ignored) {
            // keep defaults
        }
        return rates;
    }

    public static BigDecimal resolveRateForDegree(String hocVi, Map<String, BigDecimal> rates) {
        if (rates == null || rates.isEmpty()) return BigDecimal.ZERO;
        if (hocVi == null) return rates.getOrDefault("CuNhan", BigDecimal.ZERO);
        String norm = hocVi.trim().toLowerCase(Locale.ROOT);
        if (norm.contains("phó giáo sư") || norm.contains("pgs")) {
            return rates.getOrDefault("PGS", BigDecimal.ZERO);
        }
        if (norm.contains("giáo sư") || norm.equals("gs") || norm.startsWith("gs.")) {
            return rates.getOrDefault("GS", BigDecimal.ZERO);
        }
        if (norm.contains("tiến sĩ") || norm.contains("ts")) {
            return rates.getOrDefault("TienSi", BigDecimal.ZERO);
        }
        if (norm.contains("thạc sĩ") || norm.contains("ths")) {
            return rates.getOrDefault("ThacSi", BigDecimal.ZERO);
        }
        return rates.getOrDefault("CuNhan", BigDecimal.ZERO);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseJsonObjectSafe(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        try {
            return JsonUtil.mapper().readValue(raw, Map.class);
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
