package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Module 6 Part A: Session Attendance (BR-12) & Midterm/Process Grades (UC-31, UC-32 | API-073..076).
 * Strictly honors 3NF BUOI_DIEM_DANH linked via MaDK_KQHT only.
 */
public class AttendanceAndMidtermDao {

    private static volatile AttendanceAndMidtermDao instance;

    public static AttendanceAndMidtermDao getInstance() {
        if (instance == null) {
            synchronized (AttendanceAndMidtermDao.class) {
                if (instance == null) {
                    instance = new AttendanceAndMidtermDao();
                }
            }
        }
        return instance;
    }

    public static final class SectionMeta {
        public String maLHP;
        public String maHocKy;
        public String maMonHoc;
        public String tenMonHoc;
        public String maKhoa;
        public String maGV;
        public String maPhong;
        public String thuTietBDSoTiet;
        public int soTietBuoi;
        public int tongSoTietMon;
        public String tyTrongQtGkCk;
        public String trangThaiLHP;
        public boolean coKhoaDiemDanhCuoi;
        public boolean coKhoaDiemQTGK;
        public boolean coKhoaDiem;
    }

    public SectionMeta findSectionMeta(Connection conn, String maLHP) throws SQLException {
        String sql = "SELECT lhp.MaLHP, lhp.MaHocKy, lhp.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, "
                + "lhp.MaGV, lhp.MaPhong, lhp.Thu_TietBD_SoTiet, mh.SoTietLT, mh.SoTietTH, "
                + "mh.TyTrongQT_GK_CK, lhp.TrangThaiLHP, "
                + "CAST(CASE WHEN EXISTS ( "
                + "    SELECT 1 FROM dbo.BUOI_DIEM_DANH bd "
                + "    INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = bd.MaDK_KQHT "
                + "    WHERE dk.MaLHP = lhp.MaLHP AND bd.CoKhoaDiemDanhCuoi = 1 "
                + ") THEN 1 ELSE 0 END AS BIT) AS CoKhoaDDCuoi, "
                + "CAST(CASE WHEN EXISTS ( "
                + "    SELECT 1 FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "    WHERE dk.MaLHP = lhp.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiemQTGK = 1 "
                + ") THEN 1 ELSE 0 END AS BIT) AS CoKhoaQTGK, "
                + "CAST(CASE WHEN EXISTS ( "
                + "    SELECT 1 FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "    WHERE dk.MaLHP = lhp.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 1 "
                + ") THEN 1 ELSE 0 END AS BIT) AS CoKhoaDiem "
                + "FROM dbo.LOP_HOC_PHAN lhp "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE lhp.MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSectionMeta(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> listLecturerClassesWithRoster(Connection conn, String maGV, String maHocKy)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT lhp.MaLHP, lhp.MaHocKy, lhp.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, "
                        + "lhp.MaGV, lhp.MaPhong, lhp.Thu_TietBD_SoTiet, mh.SoTietLT, mh.SoTietTH, "
                        + "mh.TyTrongQT_GK_CK, lhp.TrangThaiLHP, "
                        + "CAST(CASE WHEN EXISTS ( "
                        + "    SELECT 1 FROM dbo.BUOI_DIEM_DANH bd "
                        + "    INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = bd.MaDK_KQHT "
                        + "    WHERE dk.MaLHP = lhp.MaLHP AND bd.CoKhoaDiemDanhCuoi = 1 "
                        + ") THEN 1 ELSE 0 END AS BIT) AS CoKhoaDDCuoi, "
                        + "CAST(CASE WHEN EXISTS ( "
                        + "    SELECT 1 FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "    WHERE dk.MaLHP = lhp.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiemQTGK = 1 "
                        + ") THEN 1 ELSE 0 END AS BIT) AS CoKhoaQTGK, "
                        + "CAST(CASE WHEN EXISTS ( "
                        + "    SELECT 1 FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "    WHERE dk.MaLHP = lhp.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 1 "
                        + ") THEN 1 ELSE 0 END AS BIT) AS CoKhoaDiem "
                        + "FROM dbo.LOP_HOC_PHAN lhp "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                        + "WHERE lhp.MaGV = ? AND lhp.TrangThaiLHP <> N'Đã hủy' ");
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
        }
        sql.append(" ORDER BY lhp.MaHocKy DESC, lhp.MaLHP ASC");

        List<SectionMeta> sections = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, maGV);
            if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
                ps.setString(2, maHocKy.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sections.add(mapSectionMeta(rs));
                }
            }
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (SectionMeta meta : sections) {
            out.add(buildSectionFullPayload(conn, meta, null));
        }
        return out;
    }

    public Map<String, Object> buildSectionFullPayload(Connection conn, SectionMeta meta, Integer targetBuoiSo)
            throws SQLException {
        GradeCalculationUtil.GradeWeights w = GradeCalculationUtil.parseWeights(meta.tyTrongQtGkCk);
        int maxSession = findMaxSessionNumber(conn, meta.maLHP);
        int activeBuoi = targetBuoiSo != null && targetBuoiSo >= 1 ? targetBuoiSo : Math.max(1, maxSession);

        // Load all BUOI_DIEM_DANH rows for this LHP
        Map<Long, List<Map<String, Object>>> sessionsByDk = new HashMap<>();
        String sessSql = "SELECT bd.MaDiemDanh, bd.MaDK_KQHT, bd.BuoiSo, bd.NgayHoc, bd.SoTietBuoi, "
                + "bd.TrangThaiChuyenCan, bd.CoKhoaDiemDanhCuoi "
                + "FROM dbo.BUOI_DIEM_DANH bd "
                + "INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = bd.MaDK_KQHT "
                + "WHERE dk.MaLHP = ? ORDER BY bd.BuoiSo ASC";
        try (PreparedStatement ps = conn.prepareStatement(sessSql)) {
            ps.setString(1, meta.maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long dkId = rs.getLong("MaDK_KQHT");
                    Map<String, Object> s = new LinkedHashMap<>();
                    s.put("maDiemDanh", rs.getLong("MaDiemDanh"));
                    s.put("buoiSo", rs.getInt("BuoiSo"));
                    s.put("ngayHoc", TimeUtil.formatDate(rs.getDate("NgayHoc")));
                    s.put("soTietBuoi", rs.getInt("SoTietBuoi"));
                    s.put("trangThaiChuyenCan", rs.getNString("TrangThaiChuyenCan"));
                    s.put("coKhoaDiemDanhCuoi", rs.getBoolean("CoKhoaDiemDanhCuoi"));
                    sessionsByDk.computeIfAbsent(dkId, k -> new ArrayList<>()).add(s);
                }
            }
        }

        // Load active roster
        String rosterSql = "SELECT dk.MaDK_KQHT, dk.MaSV, sv.HoTen, sv.MaLopHC, dk.SoLanTre, dk.TyLeVang, "
                + "dk.CoCamThi, dk.CoCamKetHocPhi, dk.DiemQT, dk.DiemGK, dk.DiemCK, dk.DiemTK_He10, dk.DiemChu, "
                + "dk.CoKhoaDiemQTGK, dk.CoKhoaDiem "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký' "
                + "ORDER BY dk.MaSV ASC";
        List<Map<String, Object>> roster = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(rosterSql)) {
            ps.setString(1, meta.maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long dkId = rs.getLong("MaDK_KQHT");
                    List<Map<String, Object>> sessList = sessionsByDk.getOrDefault(dkId, List.of());

                    int priorLate = 0;
                    int priorAbsentKpTiet = 0;
                    String currentStatus = "Có mặt";
                    for (Map<String, Object> s : sessList) {
                        int b = ((Number) s.get("buoiSo")).intValue();
                        String st = String.valueOf(s.get("trangThaiChuyenCan"));
                        int tiet = ((Number) s.get("soTietBuoi")).intValue();
                        if (b == activeBuoi) {
                            currentStatus = st;
                        } else {
                            if ("Đi trễ".equals(st)) priorLate++;
                            else if ("Vắng không phép".equals(st)) priorAbsentKpTiet += tiet;
                        }
                    }

                    int soLanTre = rs.getInt("SoLanTre");
                    BigDecimal tyLeVang = rs.getBigDecimal("TyLeVang") == null ? BigDecimal.ZERO : rs.getBigDecimal("TyLeVang");
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("maDK_KQHT", dkId);
                    row.put("maSV", rs.getString("MaSV"));
                    row.put("hoTen", rs.getNString("HoTen"));
                    row.put("maLopHC", rs.getString("MaLopHC"));
                    row.put("soLanTre", soLanTre);
                    row.put("soBuoiVangQuyDoi", soLanTre / 2);
                    row.put("tyLeVang", tyLeVang);
                    row.put("canhBaoCamThi", tyLeVang.compareTo(GradeCalculationUtil.BAN_ABSENCE_THRESHOLD_PCT) > 0);
                    row.put("coCamThi", rs.getBoolean("CoCamThi"));
                    row.put("coCamKetHocPhi", rs.getBoolean("CoCamKetHocPhi"));
                    row.put("priorLate", priorLate);
                    row.put("priorAbsentUnexcusedTiet", priorAbsentKpTiet);
                    row.put("currentStatus", currentStatus);
                    row.put("sessions", sessList);
                    row.put("diemQT", rs.getBigDecimal("DiemQT"));
                    row.put("diemGK", rs.getBigDecimal("DiemGK"));
                    row.put("diemCK", rs.getBigDecimal("DiemCK"));
                    row.put("diemTK_He10", rs.getBigDecimal("DiemTK_He10"));
                    row.put("diemChu", rs.getString("DiemChu"));
                    row.put("coKhoaDiemQTGK", rs.getBoolean("CoKhoaDiemQTGK"));
                    row.put("coKhoaDiem", rs.getBoolean("CoKhoaDiem"));
                    roster.add(row);
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("maLHP", meta.maLHP);
        out.put("maHocKy", meta.maHocKy);
        out.put("maMonHoc", meta.maMonHoc);
        out.put("tenMonHoc", meta.tenMonHoc);
        out.put("maKhoa", meta.maKhoa);
        out.put("maGV", meta.maGV);
        out.put("maPhong", meta.maPhong);
        out.put("soTietBuoi", meta.soTietBuoi);
        out.put("tongSoTiet", meta.tongSoTietMon);
        out.put("tyTrongQT_GK_CK", meta.tyTrongQtGkCk);
        out.put("tyTrongQT", w.getQt());
        out.put("tyTrongGK", w.getGk());
        out.put("tyTrongCK", w.getCk());
        out.put("trangThaiLHP", meta.trangThaiLHP);
        out.put("coKhoaDiemDanhCuoi", meta.coKhoaDiemDanhCuoi);
        out.put("coKhoaDiemQTGK", meta.coKhoaDiemQTGK);
        out.put("coKhoaDiem", meta.coKhoaDiem);
        out.put("maxBuoiSo", maxSession);
        out.put("buoiSoHienTai", activeBuoi);
        out.put("siSoHienTai", roster.size());
        out.put("roster", roster);
        return out;
    }

    public int findMaxSessionNumber(Connection conn, String maLHP) throws SQLException {
        String sql = "SELECT ISNULL(MAX(bd.BuoiSo), 0) FROM dbo.BUOI_DIEM_DANH bd "
                + "INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = bd.MaDK_KQHT "
                + "WHERE dk.MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public Integer findApprovedMakeupPeriodsOnDate(Connection conn, String maLHP, LocalDate ngayHoc) throws SQLException {
        String sql = "SELECT TOP (1) TietBD_SoTiet FROM dbo.PHIEU_DAY_BU "
                + "WHERE MaLHP = ? AND NgayDayBu = ? AND TrangThai = N'Đã duyệt dạy bù'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            ps.setDate(2, Date.valueOf(ngayHoc));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return ScheduleConflictUtil.parseTietBDSoTiet(rs.getString("TietBD_SoTiet")).getSoTiet();
                }
            }
        }
        return null;
    }

    public boolean isActiveRegistrationInSection(Connection conn, long maDK_KQHT, String maLHP) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                + "WHERE MaDK_KQHT = ? AND MaLHP = ? AND TrangThaiDK = N'Đã đăng ký'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maDK_KQHT);
            ps.setString(2, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void upsertAttendanceSession(Connection conn, long maDK_KQHT, int buoiSo, LocalDate ngayHoc,
                                        int soTietBuoi, String trangThaiChuyenCan) throws SQLException {
        Long existingId = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaDiemDanh FROM dbo.BUOI_DIEM_DANH WHERE MaDK_KQHT = ? AND BuoiSo = ?")) {
            ps.setLong(1, maDK_KQHT);
            ps.setInt(2, buoiSo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) existingId = rs.getLong("MaDiemDanh");
            }
        }
        if (existingId != null) {
            String upd = "UPDATE dbo.BUOI_DIEM_DANH SET NgayHoc = ?, SoTietBuoi = ?, TrangThaiChuyenCan = ? "
                    + "WHERE MaDiemDanh = ?";
            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                ps.setDate(1, Date.valueOf(ngayHoc));
                ps.setInt(2, soTietBuoi);
                ps.setNString(3, trangThaiChuyenCan);
                ps.setLong(4, existingId);
                ps.executeUpdate();
            }
        } else {
            String ins = "INSERT INTO dbo.BUOI_DIEM_DANH "
                    + "(MaDK_KQHT, BuoiSo, NgayHoc, SoTietBuoi, TrangThaiChuyenCan, CoKhoaDiemDanhCuoi) "
                    + "VALUES (?, ?, ?, ?, ?, 0)";
            try (PreparedStatement ps = conn.prepareStatement(ins)) {
                ps.setLong(1, maDK_KQHT);
                ps.setInt(2, buoiSo);
                ps.setDate(3, Date.valueOf(ngayHoc));
                ps.setInt(4, soTietBuoi);
                ps.setNString(5, trangThaiChuyenCan);
                ps.executeUpdate();
            }
        }
    }

    /**
     * Recomputes BR-12 SoLanTre, FLOOR(SoLanTre / 2) converted absences, and TyLeVang from BUOI_DIEM_DANH
     * and updates DANG_KY_VA_KET_QUA_HOC_TAP.
     */
    public GradeCalculationUtil.AttendanceMetrics recomputeAndUpdateRegistrationAttendance(
            Connection conn, long maDK_KQHT, int soTiet1BuoiChuan, int tongSoTietMon) throws SQLException {
        int lateCount = 0;
        int directAbsentKpTiet = 0;
        String sql = "SELECT TrangThaiChuyenCan, SoTietBuoi FROM dbo.BUOI_DIEM_DANH WHERE MaDK_KQHT = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, maDK_KQHT);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String status = rs.getNString("TrangThaiChuyenCan");
                    if ("Đi trễ".equals(status)) {
                        lateCount++;
                    } else if ("Vắng không phép".equals(status)) {
                        directAbsentKpTiet += rs.getInt("SoTietBuoi");
                    }
                }
            }
        }

        GradeCalculationUtil.AttendanceMetrics m = GradeCalculationUtil.calculateAttendance(
                lateCount, directAbsentKpTiet, soTiet1BuoiChuan, tongSoTietMon);

        String upd = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP SET SoLanTre = ?, TyLeVang = ? WHERE MaDK_KQHT = ?";
        try (PreparedStatement ps = conn.prepareStatement(upd)) {
            ps.setInt(1, m.getSoLanTre());
            ps.setBigDecimal(2, m.getTyLeVang());
            ps.setLong(3, maDK_KQHT);
            ps.executeUpdate();
        }
        return m;
    }

    /**
     * API-074: Locks CoKhoaDiemDanhCuoi = 1 across BUOI_DIEM_DANH for maLHP & transitions LOP_HOC_PHAN -> 'Chờ điểm thi'.
     */
    public void lockFinalAttendanceAndAdvanceSection(Connection conn, String maLHP, int defaultSoTietBuoi)
            throws SQLException {
        // Ensure at least one attendance row exists for active students who had zero sessions logged yet
        String ensureSql = "INSERT INTO dbo.BUOI_DIEM_DANH (MaDK_KQHT, BuoiSo, NgayHoc, SoTietBuoi, TrangThaiChuyenCan, CoKhoaDiemDanhCuoi) "
                + "SELECT dk.MaDK_KQHT, 1, ?, ?, N'Có mặt', 1 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký' "
                + "  AND NOT EXISTS (SELECT 1 FROM dbo.BUOI_DIEM_DANH bd WHERE bd.MaDK_KQHT = dk.MaDK_KQHT)";
        try (PreparedStatement ps = conn.prepareStatement(ensureSql)) {
            ps.setDate(1, Date.valueOf(TimeUtil.today()));
            ps.setInt(2, Math.max(1, defaultSoTietBuoi));
            ps.setString(3, maLHP);
            ps.executeUpdate();
        }

        String lockRowsSql = "UPDATE bd SET bd.CoKhoaDiemDanhCuoi = 1 "
                + "FROM dbo.BUOI_DIEM_DANH bd "
                + "INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = bd.MaDK_KQHT "
                + "WHERE dk.MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(lockRowsSql)) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }

        String advLhpSql = "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = N'Chờ điểm thi' WHERE MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(advLhpSql)) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
    }

    // ==================== API-075 & API-076: Midterm & Process Grades ====================

    public void updateMidtermGrades(Connection conn, long maDK_KQHT, String maLHP,
                                    BigDecimal diemQT, BigDecimal diemGK) throws SQLException {
        String sql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP SET DiemQT = ?, DiemGK = ? "
                + "WHERE MaDK_KQHT = ? AND MaLHP = ? AND TrangThaiDK = N'Đã đăng ký'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (diemQT == null) ps.setNull(1, Types.DECIMAL); else ps.setBigDecimal(1, diemQT);
            if (diemGK == null) ps.setNull(2, Types.DECIMAL); else ps.setBigDecimal(2, diemGK);
            ps.setLong(3, maDK_KQHT);
            ps.setString(4, maLHP);
            ps.executeUpdate();
        }
    }

    public List<String> findStudentsMissingMidtermGrades(Connection conn, String maLHP,
                                                         boolean requireQT, boolean requireGK) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT dk.MaSV, sv.HoTen FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                        + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND (1=0 ");
        if (requireQT) sql.append(" OR dk.DiemQT IS NULL ");
        if (requireGK) sql.append(" OR dk.DiemGK IS NULL ");
        sql.append(") ORDER BY dk.MaSV ASC");

        List<String> missing = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    missing.add(rs.getString("MaSV") + " (" + rs.getNString("HoTen") + ")");
                }
            }
        }
        return missing;
    }

    public int lockMidtermGrades(Connection conn, String maLHP) throws SQLException {
        String sql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP SET CoKhoaDiemQTGK = 1 "
                + "WHERE MaLHP = ? AND TrangThaiDK = N'Đã đăng ký'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            return ps.executeUpdate();
        }
    }

    private static SectionMeta mapSectionMeta(ResultSet rs) throws SQLException {
        SectionMeta m = new SectionMeta();
        m.maLHP = rs.getString("MaLHP");
        m.maHocKy = rs.getString("MaHocKy");
        m.maMonHoc = rs.getString("MaMonHoc");
        m.tenMonHoc = rs.getNString("TenMonHoc");
        m.maKhoa = rs.getString("MaKhoa");
        m.maGV = rs.getString("MaGV");
        m.maPhong = rs.getString("MaPhong");
        m.thuTietBDSoTiet = rs.getString("Thu_TietBD_SoTiet");
        try {
            m.soTietBuoi = ScheduleConflictUtil.parseThuTietSoTiet(m.thuTietBDSoTiet).getSoTiet();
        } catch (Exception ignored) {
            m.soTietBuoi = 3;
        }
        m.tongSoTietMon = Math.max(1, rs.getInt("SoTietLT") + rs.getInt("SoTietTH"));
        m.tyTrongQtGkCk = rs.getString("TyTrongQT_GK_CK");
        m.trangThaiLHP = rs.getNString("TrangThaiLHP");
        m.coKhoaDiemDanhCuoi = rs.getBoolean("CoKhoaDDCuoi");
        m.coKhoaDiemQTGK = rs.getBoolean("CoKhoaQTGK");
        m.coKhoaDiem = rs.getBoolean("CoKhoaDiem");
        return m;
    }
}
