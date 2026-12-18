package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * High-concurrency JDBC DAO for Course Registration (UC-23 | API-055..057 | SSD-02, BR-05, BR-06, BR-22):
 * - RCSI non-blocking reads of open sections & RowVersion.
 * - Optimistic Concurrency Control:
 *     UPDATE LOP_HOC_PHAN SET SiSoHienTai = SiSoHienTai + 1
 *     WHERE MaLHP = ? AND RowVersion = ? AND SiSoHienTai < SiSoToiDa AND TrangThaiLHP = N'Mở đăng ký'
 * - Soft-delete cancellation (TrangThaiDK = N'Đã hủy đăng ký') + provisional tuition sync (SoTinChi * DonGiaTinChi * HeSoHocPhi).
 */
public class RegistrationDao {

    private static volatile RegistrationDao instance;

    public static RegistrationDao getInstance() {
        if (instance == null) {
            synchronized (RegistrationDao.class) {
                if (instance == null) {
                    instance = new RegistrationDao();
                }
            }
        }
        return instance;
    }

    public static final class RegistrationRecord {
        public long maDK_KQHT;
        public String maSV;
        public String maLHP;
        public String maHocKy;
        public String maMonHoc;
        public String tenMonHoc;
        public int soTinChi;
        public BigDecimal heSoHocPhi;
        public String coPhanLoai;
        public String trangThaiDK;
        public String trangThaiLHP;
        public String trangThaiDotDK;
        public String ngayDangKy;
        public String thuTietBDSoTiet;
        public String tuanHoc;
        public String maPhong;
    }

    public static final class SectionDetailForReg {
        public String maLHP;
        public String maHocKy;
        public String maMonHoc;
        public String tenMonHoc;
        public int soTinChi;
        public BigDecimal heSoHocPhi;
        public String maPhong;
        public String maGV;
        public String tenGV;
        public int thu;
        public int tietBD;
        public int soTiet;
        public String thuTietBDSoTiet;
        public String tuanHoc;
        public int siSoHienTai;
        public int siSoToiDa;
        public byte[] rowVersionBytes;
        public String rowVersionBase64;
        public String trangThaiLHP;
    }

    public List<SectionDetailForReg> listOpenSectionsInSemester(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT lhp.MaLHP, lhp.MaHocKy, lhp.MaMonHoc, mh.TenMonHoc, mh.SoTinChi, mh.HeSoHocPhi, "
                + "lhp.MaPhong, lhp.MaGV, COALESCE(gv.HoTen, '') AS TenGV, "
                + "lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.SiSoHienTai, lhp.SiSoToiDa, lhp.RowVersion, lhp.TrangThaiLHP "
                + "FROM dbo.LOP_HOC_PHAN lhp "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = lhp.MaGV "
                + "WHERE lhp.MaHocKy = ? AND lhp.TrangThaiLHP = N'Mở đăng ký' "
                + "ORDER BY lhp.MaMonHoc ASC, lhp.MaLHP ASC";
        List<SectionDetailForReg> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapSectionDetail(rs));
                }
            }
        }
        return out;
    }

    public SectionDetailForReg findSectionForRegistration(Connection conn, String maLHP) throws SQLException {
        String sql = "SELECT lhp.MaLHP, lhp.MaHocKy, lhp.MaMonHoc, mh.TenMonHoc, mh.SoTinChi, mh.HeSoHocPhi, "
                + "lhp.MaPhong, lhp.MaGV, COALESCE(gv.HoTen, '') AS TenGV, "
                + "lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.SiSoHienTai, lhp.SiSoToiDa, lhp.RowVersion, lhp.TrangThaiLHP "
                + "FROM dbo.LOP_HOC_PHAN lhp "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = lhp.MaGV "
                + "WHERE lhp.MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSectionDetail(rs) : null;
            }
        }
    }

    /**
     * Loads all locked historical grades (CoKhoaDiem = 1) for a student, grouped by MaMonHoc.
     */
    public Map<String, List<RegistrationRuleEvaluator.LockedGradeAttempt>> loadLockedGradeHistoryByCourse(
            Connection conn, String maSV) throws SQLException {
        String sql = "SELECT lhp.MaMonHoc, dk.DiemTK_He10, dk.DiemChu, dk.DiemHe4 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "WHERE dk.MaSV = ? AND dk.CoKhoaDiem = 1 AND dk.TrangThaiDK = N'Đã đăng ký'";
        Map<String, List<RegistrationRuleEvaluator.LockedGradeAttempt>> map = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String maMon = rs.getString("MaMonHoc");
                    map.computeIfAbsent(maMon, k -> new ArrayList<>()).add(
                            new RegistrationRuleEvaluator.LockedGradeAttempt(
                                    maMon,
                                    rs.getBigDecimal("DiemTK_He10"),
                                    rs.getString("DiemChu"),
                                    rs.getBigDecimal("DiemHe4")
                            )
                    );
                }
            }
        }
        return map;
    }

    public List<RegistrationRecord> listStudentRegistrationsInSemester(Connection conn, String maSV, String maHocKy)
            throws SQLException {
        String sql = "SELECT dk.MaDK_KQHT, dk.MaSV, dk.MaLHP, lhp.MaHocKy, lhp.MaMonHoc, mh.TenMonHoc, "
                + "mh.SoTinChi, mh.HeSoHocPhi, dk.CoPhanLoai, dk.TrangThaiDK, dk.NgayDangKy, "
                + "lhp.TrangThaiLHP, hk.TrangThaiDotDK, lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.MaPhong "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = lhp.MaHocKy "
                + "WHERE dk.MaSV = ? AND lhp.MaHocKy = ? "
                + "ORDER BY dk.NgayDangKy DESC, dk.MaDK_KQHT DESC";
        List<RegistrationRecord> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRegistrationRecord(rs));
            }
        }
        return list;
    }

    public RegistrationRecord findRegistrationById(Connection conn, long maDK_KQHT) throws SQLException {
        String sql = "SELECT dk.MaDK_KQHT, dk.MaSV, dk.MaLHP, lhp.MaHocKy, lhp.MaMonHoc, mh.TenMonHoc, "
                + "mh.SoTinChi, mh.HeSoHocPhi, dk.CoPhanLoai, dk.TrangThaiDK, dk.NgayDangKy, "
                + "lhp.TrangThaiLHP, hk.TrangThaiDotDK, lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.MaPhong "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = lhp.MaHocKy "
                + "WHERE dk.MaDK_KQHT = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maDK_KQHT);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRegistrationRecord(rs) : null;
            }
        }
    }

    /**
     * BR-06 / SSD-02 Optimistic Concurrency Seat Increment:
     * Executes atomic conditional UPDATE checking RowVersion, seat ceiling, and open status.
     * @return number of affected rows (1 = acquired seat, 0 = stale RowVersion or full -> caller must ROLLBACK + 409 ERR-REG-002)
     */
    public int incrementSeatWithRowVersion(Connection conn, String maLHP, byte[] expectedRowVersion) throws SQLException {
        String sql = "UPDATE dbo.LOP_HOC_PHAN "
                + "SET SiSoHienTai = SiSoHienTai + 1 "
                + "WHERE MaLHP = ? "
                + "  AND RowVersion = ? "
                + "  AND SiSoHienTai < SiSoToiDa "
                + "  AND TrangThaiLHP = N'Mở đăng ký'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            ps.setBytes(2, expectedRowVersion);
            return ps.executeUpdate();
        }
    }

    /**
     * Inserts registration or re-activates a soft-cancelled row for UNIQUE(MaSV, MaLHP) (BR-22).
     */
    public long upsertActiveRegistration(Connection conn, String maSV, String maLHP, String coPhanLoai) throws SQLException {
        Long existingId = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = ? AND MaLHP = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) existingId = rs.getLong("MaDK_KQHT");
            }
        }
        if (existingId != null) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                            + "SET TrangThaiDK = N'Đã đăng ký', CoPhanLoai = ?, NgayDangKy = ? "
                            + "WHERE MaDK_KQHT = ?")) {
                ps.setNString(1, coPhanLoai);
                ps.setTimestamp(2, TimeUtil.nowTimestamp());
                ps.setLong(3, existingId);
                ps.executeUpdate();
            }
            return existingId;
        }
        String ins = "INSERT INTO dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaSV, MaLHP, CoPhanLoai, TrangThaiDK, NgayDangKy) "
                + "VALUES (?, ?, ?, N'Đã đăng ký', ?)";
        try (PreparedStatement ps = conn.prepareStatement(ins, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maSV);
            ps.setString(2, maLHP);
            ps.setNString(3, coPhanLoai);
            ps.setTimestamp(4, TimeUtil.nowTimestamp());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    /**
     * API-057 Soft Cancel (BR-22): Strictly UPDATE TrangThaiDK = N'Đã hủy đăng ký' (never DELETE).
     */
    public int softCancelRegistration(Connection conn, long maDK_KQHT) throws SQLException {
        String sql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                + "SET TrangThaiDK = N'Đã hủy đăng ký' "
                + "WHERE MaDK_KQHT = ? AND TrangThaiDK = N'Đã đăng ký'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maDK_KQHT);
            return ps.executeUpdate();
        }
    }

    public void decrementSectionSeat(Connection conn, String maLHP) throws SQLException {
        String sql = "UPDATE dbo.LOP_HOC_PHAN "
                + "SET SiSoHienTai = CASE WHEN SiSoHienTai > 0 THEN SiSoHienTai - 1 ELSE 0 END "
                + "WHERE MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
    }

    /**
     * Recalculates provisional tuition (SoTinChi * DonGiaTinChi * HeSoHocPhi) across all active registrations
     * in maHocKy and syncs CONG_NO_HOC_KY if it is still provisional ('Tạm tính') or doesn't exist yet.
     */
    public BigDecimal recalculateAndSyncProvisionalTuition(Connection conn, String maSV, String maHocKy,
                                                           BigDecimal donGiaTinChi) throws SQLException {
        BigDecimal hocPhiTC = BigDecimal.ZERO;
        String sql = "SELECT mh.SoTinChi, mh.HeSoHocPhi "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE dk.MaSV = ? AND lhp.MaHocKy = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.TrangThaiLHP <> N'Đã hủy'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hocPhiTC = hocPhiTC.add(RegistrationRuleEvaluator.calculateTuitionVnd(
                            rs.getInt("SoTinChi"), donGiaTinChi, rs.getBigDecimal("HeSoHocPhi")));
                }
            }
        }

        // Sync provisional CONG_NO_HOC_KY (only insert or update if TrangThaiCongNo = 'Tạm tính')
        Long existingId = null;
        String existingStatus = null;
        BigDecimal phiBHYT = BigDecimal.ZERO;
        BigDecimal phiBHTN = BigDecimal.ZERO;
        BigDecimal mienGiam = BigDecimal.ZERO;
        BigDecimal khauTru = BigDecimal.ZERO;
        BigDecimal daTT = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaCongNo, TrangThaiCongNo, PhiBHYT, PhiBHTN, TienMienGiam, KhauTruKyTruoc, DaThanhToan "
                        + "FROM dbo.CONG_NO_HOC_KY WHERE MaSV = ? AND MaHocKy = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingId = rs.getLong("MaCongNo");
                    existingStatus = rs.getNString("TrangThaiCongNo");
                    phiBHYT = nz(rs.getBigDecimal("PhiBHYT"));
                    phiBHTN = nz(rs.getBigDecimal("PhiBHTN"));
                    mienGiam = nz(rs.getBigDecimal("TienMienGiam"));
                    khauTru = nz(rs.getBigDecimal("KhauTruKyTruoc"));
                    daTT = nz(rs.getBigDecimal("DaThanhToan"));
                }
            }
        }

        if (existingId == null) {
            String ins = "INSERT INTO dbo.CONG_NO_HOC_KY "
                    + "(MaSV, MaHocKy, HocPhiTC, PhiBHYT, CoDangKyBHTN, PhiBHTN, TienMienGiam, "
                    + "KhauTruKyTruoc, TongPhaiThu, DaThanhToan, ConNo, TrangThaiCongNo) "
                    + "VALUES (?, ?, ?, 0, 0, 0, 0, 0, ?, 0, ?, N'Tạm tính')";
            try (PreparedStatement ps = conn.prepareStatement(ins)) {
                ps.setString(1, maSV);
                ps.setString(2, maHocKy);
                ps.setBigDecimal(3, hocPhiTC);
                ps.setBigDecimal(4, hocPhiTC);
                ps.setBigDecimal(5, hocPhiTC);
                ps.executeUpdate();
            }
        } else if ("Tạm tính".equals(existingStatus)) {
            BigDecimal tong = hocPhiTC.add(phiBHYT).add(phiBHTN).subtract(mienGiam).subtract(khauTru);
            if (tong.compareTo(BigDecimal.ZERO) < 0) tong = BigDecimal.ZERO;
            BigDecimal conNo = tong.subtract(daTT);
            if (conNo.compareTo(BigDecimal.ZERO) < 0) conNo = BigDecimal.ZERO;
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE dbo.CONG_NO_HOC_KY SET HocPhiTC = ?, TongPhaiThu = ?, ConNo = ? WHERE MaCongNo = ?")) {
                ps.setBigDecimal(1, hocPhiTC);
                ps.setBigDecimal(2, tong);
                ps.setBigDecimal(3, conNo);
                ps.setLong(4, existingId);
                ps.executeUpdate();
            }
        }

        return hocPhiTC;
    }

    private static SectionDetailForReg mapSectionDetail(ResultSet rs) throws SQLException {
        SectionDetailForReg s = new SectionDetailForReg();
        s.maLHP = rs.getString("MaLHP");
        s.maHocKy = rs.getString("MaHocKy");
        s.maMonHoc = rs.getString("MaMonHoc");
        s.tenMonHoc = rs.getNString("TenMonHoc");
        s.soTinChi = rs.getInt("SoTinChi");
        s.heSoHocPhi = rs.getBigDecimal("HeSoHocPhi");
        s.maPhong = rs.getString("MaPhong");
        s.maGV = rs.getString("MaGV");
        s.tenGV = rs.getNString("TenGV");
        s.thuTietBDSoTiet = rs.getString("Thu_TietBD_SoTiet");
        ScheduleConflictUtil.DayPeriodSpec dp = ScheduleConflictUtil.parseThuTietSoTiet(s.thuTietBDSoTiet);
        s.thu = dp.getThu();
        s.tietBD = dp.getTietBD();
        s.soTiet = dp.getSoTiet();
        s.tuanHoc = rs.getString("TuanHoc");
        s.siSoHienTai = rs.getInt("SiSoHienTai");
        s.siSoToiDa = rs.getInt("SiSoToiDa");
        s.rowVersionBytes = rs.getBytes("RowVersion");
        s.rowVersionBase64 = s.rowVersionBytes == null ? null : Base64.getEncoder().encodeToString(s.rowVersionBytes);
        s.trangThaiLHP = rs.getNString("TrangThaiLHP");
        return s;
    }

    private static RegistrationRecord mapRegistrationRecord(ResultSet rs) throws SQLException {
        RegistrationRecord r = new RegistrationRecord();
        r.maDK_KQHT = rs.getLong("MaDK_KQHT");
        r.maSV = rs.getString("MaSV");
        r.maLHP = rs.getString("MaLHP");
        r.maHocKy = rs.getString("MaHocKy");
        r.maMonHoc = rs.getString("MaMonHoc");
        r.tenMonHoc = rs.getNString("TenMonHoc");
        r.soTinChi = rs.getInt("SoTinChi");
        r.heSoHocPhi = rs.getBigDecimal("HeSoHocPhi");
        r.coPhanLoai = rs.getNString("CoPhanLoai");
        r.trangThaiDK = rs.getNString("TrangThaiDK");
        r.ngayDangKy = TimeUtil.formatIso(rs.getTimestamp("NgayDangKy"));
        r.trangThaiLHP = rs.getNString("TrangThaiLHP");
        r.trangThaiDotDK = rs.getNString("TrangThaiDotDK");
        r.thuTietBDSoTiet = rs.getString("Thu_TietBD_SoTiet");
        r.tuanHoc = rs.getString("TuanHoc");
        r.maPhong = rs.getString("MaPhong");
        return r;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
