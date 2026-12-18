package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Course Sections, Timetables, Makeup Classes, 2-Phase DKHP Config,
 * Semester Registration Lock (with Tuition Debt Generation), and Under-enrolled Cancellation Proposals
 * (UC-19..UC-22, UC-24 | API-047..054, API-058..059).
 */
public class PlanningDao {

    private static volatile PlanningDao instance;

    public static PlanningDao getInstance() {
        if (instance == null) {
            synchronized (PlanningDao.class) {
                if (instance == null) {
                    instance = new PlanningDao();
                }
            }
        }
        return instance;
    }

    public static final class ConflictDataset {
        public LocalDate semesterStartDate;
        public List<ScheduleConflictUtil.SectionSchedule> sections = new ArrayList<>();
        public List<ScheduleConflictUtil.MakeupSchedule> approvedMakeups = new ArrayList<>();
        public List<ScheduleConflictUtil.ExamSchedule> exams = new ArrayList<>();
    }

    public static final class SemesterLockResult {
        public int lockedSectionsCount;
        public int generatedDebtsCount;
        public BigDecimal totalReceivable = BigDecimal.ZERO;
    }

    private static final String SELECT_SECTION_BASE =
            "SELECT lhp.MaLHP, lhp.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, mh.SoTinChi, mh.HeSoHocPhi, "
                    + "lhp.MaHocKy, hk.NgayBatDau AS SemesterNgayBatDau, hk.NgayKetThuc AS SemesterNgayKetThuc, "
                    + "lhp.MaGV, COALESCE(gv.HoTen, '') AS TenGV, "
                    + "lhp.MaPhong, ph.TenPhong, ph.SucChuaToiDa AS SucChuaPhong, "
                    + "lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.SiSoToiThieu, lhp.SiSoToiDa, "
                    + "lhp.SiSoHienTai, lhp.RowVersion, lhp.TrangThaiLHP "
                    + "FROM dbo.LOP_HOC_PHAN lhp "
                    + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                    + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = lhp.MaHocKy "
                    + "INNER JOIN dbo.PHONG_HOC ph ON ph.MaPhong = lhp.MaPhong "
                    + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = lhp.MaGV ";

    public List<Map<String, Object>> listCourseSections(String maHocKy, String maKhoa, String maMonHoc,
                                                        String trangThaiLHP, String maGV) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_SECTION_BASE).append(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (maKhoa != null && !maKhoa.isBlank() && !"ALL".equalsIgnoreCase(maKhoa)) {
            sql.append(" AND mh.MaKhoa = ? ");
            params.add(maKhoa.trim());
        }
        if (maMonHoc != null && !maMonHoc.isBlank() && !"ALL".equalsIgnoreCase(maMonHoc)) {
            sql.append(" AND lhp.MaMonHoc = ? ");
            params.add(maMonHoc.trim());
        }
        if (trangThaiLHP != null && !trangThaiLHP.isBlank() && !"ALL".equalsIgnoreCase(trangThaiLHP)) {
            sql.append(" AND lhp.TrangThaiLHP = ? ");
            params.add(trangThaiLHP.trim());
        }
        if (maGV != null && !maGV.isBlank() && !"ALL".equalsIgnoreCase(maGV)) {
            sql.append(" AND lhp.MaGV = ? ");
            params.add(maGV.trim());
        }
        sql.append(" ORDER BY lhp.MaHocKy DESC, lhp.MaLHP ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapSectionRow(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findSectionById(Connection conn, String maLHP) throws SQLException {
        String sql = SELECT_SECTION_BASE + " WHERE lhp.MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSectionRow(rs) : null;
            }
        }
    }

    public ConflictDataset loadConflictDataset(Connection conn, String maHocKy) throws SQLException {
        ConflictDataset ds = new ConflictDataset();
        try (PreparedStatement ps = conn.prepareStatement("SELECT NgayBatDau FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?")) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getDate("NgayBatDau") != null) {
                    ds.semesterStartDate = rs.getDate("NgayBatDau").toLocalDate();
                }
            }
        }

        // 1. All non-cancelled LOP_HOC_PHAN in semester (school-wide)
        String secSql = "SELECT lhp.MaLHP, lhp.MaMonHoc, mh.TenMonHoc, lhp.MaPhong, lhp.MaGV, "
                + "lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.TrangThaiLHP "
                + "FROM dbo.LOP_HOC_PHAN lhp "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE lhp.MaHocKy = ? AND lhp.TrangThaiLHP <> N'Đã hủy'";
        try (PreparedStatement ps = conn.prepareStatement(secSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ScheduleConflictUtil.DayPeriodSpec dp =
                            ScheduleConflictUtil.parseThuTietSoTiet(rs.getString("Thu_TietBD_SoTiet"));
                    ds.sections.add(new ScheduleConflictUtil.SectionSchedule(
                            rs.getString("MaLHP"),
                            rs.getString("MaMonHoc"),
                            rs.getNString("TenMonHoc"),
                            rs.getString("MaPhong"),
                            rs.getString("MaGV"),
                            dp.getThu(), dp.getTietBD(), dp.getSoTiet(),
                            ScheduleConflictUtil.parseWeeks(rs.getString("TuanHoc")),
                            rs.getNString("TrangThaiLHP")
                    ));
                }
            }
        }

        // 2. All APPROVED PHIEU_DAY_BU in semester (school-wide)
        String mkSql = "SELECT mk.MaPhieuDayBu, mk.MaLHP, mk.MaGV, mk.MaPhongBu, mk.NgayDayBu, mk.TietBD_SoTiet, mk.TrangThai "
                + "FROM dbo.PHIEU_DAY_BU mk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = mk.MaLHP "
                + "WHERE lhp.MaHocKy = ? AND mk.TrangThai = N'Đã duyệt dạy bù'";
        try (PreparedStatement ps = conn.prepareStatement(mkSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ScheduleConflictUtil.PeriodRange pr =
                            ScheduleConflictUtil.parseTietBDSoTiet(rs.getString("TietBD_SoTiet"));
                    Date d = rs.getDate("NgayDayBu");
                    ds.approvedMakeups.add(new ScheduleConflictUtil.MakeupSchedule(
                            rs.getInt("MaPhieuDayBu"),
                            rs.getString("MaLHP"),
                            rs.getString("MaGV"),
                            rs.getString("MaPhongBu"),
                            d == null ? null : d.toLocalDate(),
                            pr.getTietBD(), pr.getSoTiet(),
                            rs.getNString("TrangThai")
                    ));
                }
            }
        }

        // 3. All TUI_BAI_THI exam schedules in semester (school-wide)
        String exSql = "SELECT t.MaTuiBaiThi, t.MaLHP, t.MaPhongThi, t.NgayThi, t.CaThi, "
                + "t.MaGVCham, t.CanBoCoiThi1, t.CanBoCoiThi2 "
                + "FROM dbo.TUI_BAI_THI t "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = t.MaLHP "
                + "WHERE lhp.MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(exSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date d = rs.getDate("NgayThi");
                    ds.exams.add(new ScheduleConflictUtil.ExamSchedule(
                            rs.getString("MaTuiBaiThi"),
                            rs.getString("MaLHP"),
                            rs.getString("MaPhongThi"),
                            d == null ? null : d.toLocalDate(),
                            rs.getString("CaThi"),
                            rs.getString("MaGVCham"),
                            rs.getNString("CanBoCoiThi1"),
                            rs.getNString("CanBoCoiThi2")
                    ));
                }
            }
        }
        return ds;
    }

    public void insertCourseSection(Connection conn, String maLHP, String maMonHoc, String maHocKy,
                                    String maGV, String maPhong, String thuTietSoTiet, String tuanHoc,
                                    int siSoToiThieu, int siSoToiDa) throws SQLException {
        String sql = "INSERT INTO dbo.LOP_HOC_PHAN "
                + "(MaLHP, MaMonHoc, MaHocKy, MaGV, MaPhong, Thu_TietBD_SoTiet, TuanHoc, "
                + "SiSoToiThieu, SiSoToiDa, SiSoHienTai, TrangThaiLHP) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, N'Dự kiến')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            ps.setString(2, maMonHoc);
            ps.setString(3, maHocKy);
            if (maGV == null || maGV.isBlank()) ps.setNull(4, Types.VARCHAR);
            else ps.setString(4, maGV);
            ps.setString(5, maPhong);
            ps.setString(6, thuTietSoTiet);
            ps.setString(7, tuanHoc);
            ps.setInt(8, siSoToiThieu);
            ps.setInt(9, siSoToiDa);
            ps.executeUpdate();
        }
    }

    public void updateCourseSection(Connection conn, String maLHP, String maPhong, String thuTietSoTiet,
                                    String tuanHoc, int siSoToiThieu, int siSoToiDa, String trangThaiLHP)
            throws SQLException {
        String sql = "UPDATE dbo.LOP_HOC_PHAN SET MaPhong = ?, Thu_TietBD_SoTiet = ?, TuanHoc = ?, "
                + "SiSoToiThieu = ?, SiSoToiDa = ?, TrangThaiLHP = ? WHERE MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maPhong);
            ps.setString(2, thuTietSoTiet);
            ps.setString(3, tuanHoc);
            ps.setInt(4, siSoToiThieu);
            ps.setInt(5, siSoToiDa);
            ps.setNString(6, trangThaiLHP);
            ps.setString(7, maLHP);
            ps.executeUpdate();
        }
    }

    public void assignLecturer(Connection conn, String maLHP, String maGV) throws SQLException {
        String sql = "UPDATE dbo.LOP_HOC_PHAN SET MaGV = ? WHERE MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maGV);
            ps.setString(2, maLHP);
            ps.executeUpdate();
        }
    }

    // ==================== Makeup Classes (PHIEU_DAY_BU | API-051, API-052) ====================

    public List<Map<String, Object>> listMakeupRequests(String maHocKy, String maGV, String trangThai) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT mk.MaPhieuDayBu, mk.MaLHP, lhp.MaMonHoc, mh.TenMonHoc, lhp.MaHocKy, mk.MaGV, gv.HoTen AS TenGV, "
                        + "mk.MaPhongBu, phBu.TenPhong AS TenPhongBu, phBu.SucChuaToiDa AS SucChuaPhongBu, "
                        + "mk.BuoiNghi, mk.NgayDayBu, mk.TietBD_SoTiet, mk.LyDo, mk.GhiChuDuyet, mk.TrangThai "
                        + "FROM dbo.PHIEU_DAY_BU mk "
                        + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = mk.MaLHP "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                        + "INNER JOIN dbo.GIANG_VIEN gv ON gv.MaGV = mk.MaGV "
                        + "LEFT JOIN dbo.PHONG_HOC phBu ON phBu.MaPhong = mk.MaPhongBu WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (maGV != null && !maGV.isBlank()) {
            sql.append(" AND mk.MaGV = ? ");
            params.add(maGV.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND mk.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        sql.append(" ORDER BY mk.MaPhieuDayBu DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapMakeupRow(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findMakeupById(Connection conn, int maPhieuDayBu) throws SQLException {
        String sql = "SELECT mk.MaPhieuDayBu, mk.MaLHP, lhp.MaMonHoc, mh.TenMonHoc, lhp.MaHocKy, mk.MaGV, gv.HoTen AS TenGV, "
                + "mk.MaPhongBu, phBu.TenPhong AS TenPhongBu, phBu.SucChuaToiDa AS SucChuaPhongBu, "
                + "mk.BuoiNghi, mk.NgayDayBu, mk.TietBD_SoTiet, mk.LyDo, mk.GhiChuDuyet, mk.TrangThai "
                + "FROM dbo.PHIEU_DAY_BU mk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = mk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "INNER JOIN dbo.GIANG_VIEN gv ON gv.MaGV = mk.MaGV "
                + "LEFT JOIN dbo.PHONG_HOC phBu ON phBu.MaPhong = mk.MaPhongBu "
                + "WHERE mk.MaPhieuDayBu = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maPhieuDayBu);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMakeupRow(rs) : null;
            }
        }
    }

    public int insertMakeupRequest(Connection conn, String maLHP, String maGV, String maPhongBu,
                                   LocalDate buoiNghi, LocalDate ngayDayBu, String tietBDSoTiet, String lyDo)
            throws SQLException {
        String sql = "INSERT INTO dbo.PHIEU_DAY_BU "
                + "(MaLHP, MaGV, MaPhongBu, BuoiNghi, NgayDayBu, TietBD_SoTiet, LyDo, GhiChuDuyet, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, NULL, N'Chờ duyệt dạy bù')";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maLHP);
            ps.setString(2, maGV);
            ps.setString(3, maPhongBu);
            ps.setDate(4, Date.valueOf(buoiNghi));
            ps.setDate(5, Date.valueOf(ngayDayBu));
            ps.setString(6, tietBDSoTiet);
            ps.setNString(7, lyDo);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void decideMakeupRequest(Connection conn, int maPhieuDayBu, String trangThai, String ghiChuDuyet)
            throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DAY_BU SET TrangThai = ?, GhiChuDuyet = ? WHERE MaPhieuDayBu = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, trangThai);
            if (ghiChuDuyet == null || ghiChuDuyet.isBlank()) ps.setNull(2, Types.NVARCHAR);
            else ps.setNString(2, ghiChuDuyet.trim());
            ps.setInt(3, maPhieuDayBu);
            ps.executeUpdate();
        }
    }

    // ==================== Timetable Queries (API-050: SV & GV) ====================

    public Map<String, Object> loadStudentTimetable(String maSV, String maHocKy) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String effectiveHK = (maHocKy == null || maHocKy.isBlank())
                    ? StudentDao.getInstance().findCurrentActiveSemesterCode(conn) : maHocKy.trim();
            Map<String, Object> sem = effectiveHK == null ? null : MasterDataDao.getInstance().findSemesterById(conn, effectiveHK);

            String clsSql = "SELECT lhp.MaLHP, lhp.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, mh.SoTinChi, mh.HeSoHocPhi, "
                    + "lhp.MaHocKy, hk.NgayBatDau AS SemesterNgayBatDau, hk.NgayKetThuc AS SemesterNgayKetThuc, "
                    + "lhp.MaGV, COALESCE(gv.HoTen, '') AS TenGV, lhp.MaPhong, ph.TenPhong, ph.SucChuaToiDa AS SucChuaPhong, "
                    + "lhp.Thu_TietBD_SoTiet, lhp.TuanHoc, lhp.SiSoToiThieu, lhp.SiSoToiDa, lhp.SiSoHienTai, "
                    + "lhp.RowVersion, lhp.TrangThaiLHP, dk.CoPhanLoai "
                    + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                    + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                    + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = lhp.MaHocKy "
                    + "INNER JOIN dbo.PHONG_HOC ph ON ph.MaPhong = lhp.MaPhong "
                    + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = lhp.MaGV "
                    + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.TrangThaiLHP <> N'Đã hủy' "
                    + "  AND lhp.MaHocKy = ? ORDER BY lhp.MaLHP ASC";
            List<Map<String, Object>> classes = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(clsSql)) {
                ps.setString(1, maSV);
                ps.setString(2, effectiveHK == null ? "" : effectiveHK);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> row = mapSectionRow(rs);
                        row.put("coPhanLoai", rs.getNString("CoPhanLoai"));
                        row.put("giangVien", row.get("tenGV"));
                        classes.add(row);
                    }
                }
            }

            // Approved makeup sessions for registered sections
            String mkSql = "SELECT mk.MaPhieuDayBu, mk.MaLHP, lhp.MaMonHoc, mh.TenMonHoc, lhp.MaHocKy, mk.MaGV, gv.HoTen AS TenGV, "
                    + "mk.MaPhongBu, phBu.TenPhong AS TenPhongBu, phBu.SucChuaToiDa AS SucChuaPhongBu, "
                    + "mk.BuoiNghi, mk.NgayDayBu, mk.TietBD_SoTiet, mk.LyDo, mk.GhiChuDuyet, mk.TrangThai "
                    + "FROM dbo.PHIEU_DAY_BU mk "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = mk.MaLHP "
                    + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                    + "INNER JOIN dbo.GIANG_VIEN gv ON gv.MaGV = mk.MaGV "
                    + "LEFT JOIN dbo.PHONG_HOC phBu ON phBu.MaPhong = mk.MaPhongBu "
                    + "INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaLHP = lhp.MaLHP "
                    + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.MaHocKy = ? "
                    + "  AND mk.TrangThai = N'Đã duyệt dạy bù' "
                    + "ORDER BY mk.NgayDayBu ASC";
            List<Map<String, Object>> approvedMakeups = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(mkSql)) {
                ps.setString(1, maSV);
                ps.setString(2, effectiveHK == null ? "" : effectiveHK);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) approvedMakeups.add(mapMakeupRow(rs));
                }
            }

            // Debt balance & exam schedule (for Portal 1 timetable page)
            BigDecimal conNo = BigDecimal.ZERO;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT ConNo FROM dbo.CONG_NO_HOC_KY WHERE MaSV = ? AND MaHocKy = ?")) {
                ps.setString(1, maSV);
                ps.setString(2, effectiveHK == null ? "" : effectiveHK);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getBigDecimal("ConNo") != null) conNo = rs.getBigDecimal("ConNo");
                }
            }

            String exSql = "SELECT dk.MaLHP, mh.TenMonHoc, dk.TyLeVang, dk.CoCamThi, dk.LyDoCamThi, dk.CoCamKetHocPhi, "
                    + "t.NgayThi, t.CaThi, t.MaPhongThi, bp.SoBaoDanh "
                    + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                    + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                    + "LEFT JOIN dbo.BAI_THI_PHACH bp ON bp.MaDK_KQHT = dk.MaDK_KQHT "
                    + "LEFT JOIN dbo.TUI_BAI_THI t ON t.MaTuiBaiThi = bp.MaTuiBaiThi "
                    + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.MaHocKy = ? "
                    + "  AND (t.MaTuiBaiThi IS NOT NULL OR dk.CoCamThi = 1) "
                    + "ORDER BY t.NgayThi ASC, dk.MaLHP ASC";
            List<Map<String, Object>> exams = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(exSql)) {
                ps.setString(1, maSV);
                ps.setString(2, effectiveHK == null ? "" : effectiveHK);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> ex = new LinkedHashMap<>();
                        ex.put("maLHP", rs.getString("MaLHP"));
                        ex.put("tenMonHoc", rs.getNString("TenMonHoc"));
                        ex.put("ngayThi", TimeUtil.formatDate(rs.getDate("NgayThi")));
                        ex.put("caThi", rs.getString("CaThi"));
                        ex.put("phongThi", rs.getString("MaPhongThi"));
                        ex.put("soBaoDanh", rs.getString("SoBaoDanh"));
                        ex.put("tyLeVangKP", rs.getBigDecimal("TyLeVang"));
                        ex.put("coCamThi", rs.getBoolean("CoCamThi"));
                        ex.put("lyDoCamThi", rs.getNString("LyDoCamThi"));
                        ex.put("coCamKetHocPhi", rs.getBoolean("CoCamKetHocPhi") || (conNo.compareTo(BigDecimal.ZERO) > 0 && !rs.getBoolean("CoCamThi")));
                        exams.add(ex);
                    }
                }
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("role", "ROLE_SINHVIEN");
            out.put("semester", sem);
            attachSemesterTopLevelFields(out, sem);
            out.put("semesters", loadCompactSemesterList(conn));
            out.put("conNoHocKy", conNo);
            out.put("classes", classes);
            out.put("items", classes);
            out.put("approvedMakeups", approvedMakeups);
            out.put("makeupClasses", approvedMakeups);
            out.put("exams", exams);
            return out;
        }
    }

    public Map<String, Object> loadLecturerTimetable(String maGV, String maHocKy) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String effectiveHK = (maHocKy == null || maHocKy.isBlank())
                    ? StudentDao.getInstance().findCurrentActiveSemesterCode(conn) : maHocKy.trim();
            Map<String, Object> sem = effectiveHK == null ? null : MasterDataDao.getInstance().findSemesterById(conn, effectiveHK);
            Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maGV);
            String tenGV = gv == null ? "" : String.valueOf(gv.get("hoTen"));

            List<Map<String, Object>> teaching = listCourseSections(effectiveHK, null, null, null, maGV);
            teaching.removeIf(s -> "Đã hủy".equals(s.get("trangThaiLHP")));

            List<Map<String, Object>> makeups = listMakeupRequests(effectiveHK, maGV, null);
            List<Map<String, Object>> approvedMakeups = new ArrayList<>();
            for (Map<String, Object> mk : makeups) {
                if ("Đã duyệt dạy bù".equals(mk.get("trangThai"))) {
                    approvedMakeups.add(mk);
                }
            }

            String procSql = "SELECT t.MaTuiBaiThi, t.MaLHP, mh.TenMonHoc, t.MaPhongThi, t.NgayThi, t.CaThi, "
                    + "t.CanBoCoiThi1, t.CanBoCoiThi2 "
                    + "FROM dbo.TUI_BAI_THI t "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = t.MaLHP "
                    + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                    + "WHERE lhp.MaHocKy = ? "
                    + "  AND (t.CanBoCoiThi1 = ? OR t.CanBoCoiThi2 = ? OR t.CanBoCoiThi1 = ? OR t.CanBoCoiThi2 = ? OR t.MaGVCham = ?) "
                    + "ORDER BY t.NgayThi ASC";
            List<Map<String, Object>> proctoring = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(procSql)) {
                ps.setString(1, effectiveHK == null ? "" : effectiveHK);
                ps.setNString(2, tenGV);
                ps.setNString(3, tenGV);
                ps.setNString(4, maGV);
                ps.setNString(5, maGV);
                ps.setString(6, maGV);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ScheduleConflictUtil.PeriodRange pr = ScheduleConflictUtil.parseExamShift(rs.getString("CaThi"));
                        Date ngayThiSql = rs.getDate("NgayThi");
                        int thuThi = ngayThiSql != null ? ScheduleConflictUtil.toThu(ngayThiSql.toLocalDate()) : 2;
                        String phongThi = rs.getString("MaPhongThi");
                        String cb1 = rs.getNString("CanBoCoiThi1");
                        String cb2 = rs.getNString("CanBoCoiThi2");
                        String vaiTro = (tenGV != null && !tenGV.isEmpty() && (tenGV.equalsIgnoreCase(cb1) || tenGV.equalsIgnoreCase(cb2)))
                                || maGV.equalsIgnoreCase(cb1) || maGV.equalsIgnoreCase(cb2)
                                ? "Cán bộ coi thi" : "Giảng viên chấm thi";
                        Map<String, Object> p = new LinkedHashMap<>();
                        p.put("maCaThi", rs.getString("MaTuiBaiThi"));
                        p.put("maLHP", rs.getString("MaLHP"));
                        p.put("tenMonThi", rs.getNString("TenMonHoc"));
                        p.put("maPhongThi", phongThi);
                        p.put("maPhong", phongThi);
                        p.put("ngayThi", TimeUtil.formatDate(ngayThiSql));
                        p.put("thu", thuThi);
                        p.put("caThi", rs.getString("CaThi"));
                        p.put("tietBD", pr.getTietBD());
                        p.put("soTiet", pr.getSoTiet());
                        p.put("vaiTro", vaiTro);
                        proctoring.add(p);
                    }
                }
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("role", "ROLE_GIANGVIEN");
            out.put("semester", sem);
            attachSemesterTopLevelFields(out, sem);
            out.put("semesters", loadCompactSemesterList(conn));
            out.put("teaching", teaching);
            out.put("classes", teaching);
            out.put("items", teaching);
            out.put("makeups", makeups);
            out.put("approvedMakeups", approvedMakeups);
            out.put("makeupClasses", approvedMakeups);
            out.put("proctoring", proctoring);
            out.put("rooms", MasterDataDao.getInstance().listRooms(null, "Đang sử dụng", null));
            return out;
        }
    }

    // ==================== 2-Phase DKHP Config & Lock (API-053, API-054) ====================

    public void updateRegistrationPeriodsAndPhase(Connection conn, String maHocKy, String mocJson,
                                                  String trangThaiDotDK) throws SQLException {
        String sql = "UPDATE dbo.NAM_HOC_HOC_KY SET MocDKHP_DRL_JSON = ?, TrangThaiDotDK = ? WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, mocJson);
            ps.setNString(2, trangThaiDotDK);
            ps.setString(3, maHocKy);
            ps.executeUpdate();
        }
    }

    public int openEligibleDraftSections(Connection conn, String maHocKy) throws SQLException {
        String sql = "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = N'Mở đăng ký' "
                + "WHERE MaHocKy = ? AND TrangThaiLHP = N'Dự kiến' AND MaGV IS NOT NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            return ps.executeUpdate();
        }
    }

    public int countPendingCancelSections(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT COUNT(*) FROM dbo.LOP_HOC_PHAN WHERE MaHocKy = ? AND TrangThaiLHP = N'Chờ duyệt hủy'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /**
     * API-054 Atomic Core:
     * 1. Locks semester TrangThaiDotDK = 'Đã khóa sổ đăng ký' (locks fee config BR-09).
     * 2. Transitions open LOP_HOC_PHAN -> 'Đã chốt lớp'.
     * 3. Generates/finalizes CONG_NO_HOC_KY in 'Chờ thanh toán' with CoDangKyBHTN = 0, PhiBHTN = 0,
     *    applying exact SoTinChi * DonGiaTinChi * HeSoHocPhi, BHYT exemption (BR-10),
     *    policy exemption (TienMienGiam), and prior-term carry-over credit (KhauTruKyTruoc).
     */
    public SemesterLockResult lockSemesterAndGenerateDebts(Connection conn, String maHocKy,
                                                           BigDecimal donGiaTinChi, BigDecimal phiBHYTDefault)
            throws SQLException {
        SemesterLockResult result = new SemesterLockResult();

        // 1. Lock NAM_HOC_HOC_KY
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.NAM_HOC_HOC_KY SET TrangThaiDotDK = N'Đã khóa sổ đăng ký', "
                        + "NgayChotSoDK = COALESCE(NgayChotSoDK, ?) WHERE MaHocKy = ?")) {
            ps.setTimestamp(1, TimeUtil.nowTimestamp());
            ps.setString(2, maHocKy);
            ps.executeUpdate();
        }

        // 2. Lock open LOP_HOC_PHAN -> 'Đã chốt lớp'
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = N'Đã chốt lớp' "
                        + "WHERE MaHocKy = ? AND TrangThaiLHP = N'Mở đăng ký'")) {
            ps.setString(1, maHocKy);
            result.lockedSectionsCount = ps.executeUpdate();
        }

        // 3. Gather active student course registrations in maHocKy and compute exact HocPhiTC via HeSoHocPhi
        Map<String, BigDecimal> studentTuitionMap = new LinkedHashMap<>();
        String regSql = "SELECT dk.MaSV, mh.SoTinChi, mh.HeSoHocPhi "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE lhp.MaHocKy = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.TrangThaiLHP <> N'Đã hủy'";
        try (PreparedStatement ps = conn.prepareStatement(regSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String maSV = rs.getString("MaSV");
                    BigDecimal courseFee = RegistrationRuleEvaluator.calculateTuitionVnd(
                            rs.getInt("SoTinChi"), donGiaTinChi, rs.getBigDecimal("HeSoHocPhi"));
                    studentTuitionMap.merge(maSV, courseFee, BigDecimal::add);
                }
            }
        }

        // 4. Upsert CONG_NO_HOC_KY per student
        for (Map.Entry<String, BigDecimal> entry : studentTuitionMap.entrySet()) {
            String maSV = entry.getKey();
            BigDecimal hocPhiTC = entry.getValue();

            // BR-10: BHYT exemption from PHIEU_DIEM_REN_LUYEN
            boolean bhytExempt = false;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT TOP (1) CoMienThuBHYT FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaSV = ? AND MaHocKy = ?")) {
                ps.setString(1, maSV);
                ps.setString(2, maHocKy);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) bhytExempt = rs.getBoolean("CoMienThuBHYT");
                }
            }
            BigDecimal phiBHYT = bhytExempt ? BigDecimal.ZERO
                    : (phiBHYTDefault == null ? BigDecimal.ZERO : phiBHYTDefault);

            // Check existing CONG_NO_HOC_KY (preserve TienMienGiam, KhauTruKyTruoc, DaThanhToan)
            Long existingDebtId = null;
            BigDecimal tienMienGiam = BigDecimal.ZERO;
            BigDecimal khauTruKyTruoc = BigDecimal.ZERO;
            BigDecimal daThanhToan = BigDecimal.ZERO;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaCongNo, TienMienGiam, KhauTruKyTruoc, DaThanhToan FROM dbo.CONG_NO_HOC_KY WHERE MaSV = ? AND MaHocKy = ?")) {
                ps.setString(1, maSV);
                ps.setString(2, maHocKy);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        existingDebtId = rs.getLong("MaCongNo");
                        tienMienGiam = nz(rs.getBigDecimal("TienMienGiam"));
                        khauTruKyTruoc = nz(rs.getBigDecimal("KhauTruKyTruoc"));
                        daThanhToan = nz(rs.getBigDecimal("DaThanhToan"));
                    }
                }
            }

            // If no explicit carry-over was recorded yet on this semester's debt, sum carry-over refunds from earlier semesters
            if (existingDebtId == null && khauTruKyTruoc.compareTo(BigDecimal.ZERO) == 0) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT ISNULL(SUM(hp.SoTienHoan), 0) "
                                + "FROM dbo.PHIEU_HOAN_PHI hp "
                                + "INNER JOIN dbo.CONG_NO_HOC_KY prevCn ON prevCn.MaCongNo = hp.MaCongNo "
                                + "WHERE prevCn.MaSV = ? AND prevCn.MaHocKy <> ? AND hp.TrangThai = N'Đã khấu trừ kỳ sau'")) {
                    ps.setString(1, maSV);
                    ps.setString(2, maHocKy);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) khauTruKyTruoc = nz(rs.getBigDecimal(1));
                    }
                }
            }

            // Default CoDangKyBHTN = 0, PhiBHTN = 0 (student opts in voluntarily at UC-27)
            BigDecimal tongPhaiThu = hocPhiTC.add(phiBHYT)
                    .subtract(tienMienGiam)
                    .subtract(khauTruKyTruoc);
            if (tongPhaiThu.compareTo(BigDecimal.ZERO) < 0) {
                tongPhaiThu = BigDecimal.ZERO;
            }
            BigDecimal conNo = tongPhaiThu.subtract(daThanhToan);
            if (conNo.compareTo(BigDecimal.ZERO) < 0) {
                conNo = BigDecimal.ZERO;
            }
            String trangThaiCN = (conNo.compareTo(BigDecimal.ZERO) == 0 && daThanhToan.compareTo(BigDecimal.ZERO) > 0)
                    ? "Đã thanh toán đủ" : "Chờ thanh toán";

            if (existingDebtId != null) {
                String upd = "UPDATE dbo.CONG_NO_HOC_KY "
                        + "SET HocPhiTC = ?, PhiBHYT = ?, CoDangKyBHTN = 0, PhiBHTN = 0, "
                        + "TienMienGiam = ?, KhauTruKyTruoc = ?, TongPhaiThu = ?, ConNo = ?, TrangThaiCongNo = ? "
                        + "WHERE MaCongNo = ?";
                try (PreparedStatement ps = conn.prepareStatement(upd)) {
                    ps.setBigDecimal(1, hocPhiTC);
                    ps.setBigDecimal(2, phiBHYT);
                    ps.setBigDecimal(3, tienMienGiam);
                    ps.setBigDecimal(4, khauTruKyTruoc);
                    ps.setBigDecimal(5, tongPhaiThu);
                    ps.setBigDecimal(6, conNo);
                    ps.setNString(7, trangThaiCN);
                    ps.setLong(8, existingDebtId);
                    ps.executeUpdate();
                }
            } else {
                String ins = "INSERT INTO dbo.CONG_NO_HOC_KY "
                        + "(MaSV, MaHocKy, HocPhiTC, PhiBHYT, CoDangKyBHTN, PhiBHTN, TienMienGiam, "
                        + "KhauTruKyTruoc, TongPhaiThu, DaThanhToan, ConNo, TrangThaiCongNo) "
                        + "VALUES (?, ?, ?, ?, 0, 0, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(ins)) {
                    ps.setString(1, maSV);
                    ps.setString(2, maHocKy);
                    ps.setBigDecimal(3, hocPhiTC);
                    ps.setBigDecimal(4, phiBHYT);
                    ps.setBigDecimal(5, tienMienGiam);
                    ps.setBigDecimal(6, khauTruKyTruoc);
                    ps.setBigDecimal(7, tongPhaiThu);
                    ps.setBigDecimal(8, daThanhToan);
                    ps.setBigDecimal(9, conNo);
                    ps.setNString(10, trangThaiCN);
                    ps.executeUpdate();
                }
            }
            result.generatedDebtsCount++;
            result.totalReceivable = result.totalReceivable.add(tongPhaiThu);
        }

        return result;
    }

    // ==================== Under-enrolled Sections & Cancel Requests (API-058, API-059) ====================

    public List<Map<String, Object>> listUnderEnrolledSections(String maHocKy, boolean includePostLock) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_SECTION_BASE).append(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (includePostLock) {
            sql.append(" AND ((lhp.SiSoHienTai < lhp.SiSoToiThieu AND lhp.TrangThaiLHP IN (N'Mở đăng ký', N'Chờ duyệt hủy', N'Dự kiến')) "
                    + "OR lhp.TrangThaiLHP IN (N'Đã chốt lớp', N'Đang học')) ");
        } else {
            sql.append(" AND lhp.SiSoHienTai < lhp.SiSoToiThieu AND lhp.TrangThaiLHP IN (N'Mở đăng ký', N'Chờ duyệt hủy', N'Dự kiến') ");
        }
        sql.append(" ORDER BY lhp.SiSoHienTai ASC, lhp.MaLHP ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapSectionRow(rs));
            }
        }
        return out;
    }

    public void updateSectionStatus(Connection conn, String maLHP, String trangThaiLHP) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = ? WHERE MaLHP = ?")) {
            ps.setNString(1, trangThaiLHP);
            ps.setString(2, maLHP);
            ps.executeUpdate();
        }
    }

    // ==================== Mappers ====================

    public static Map<String, Object> mapSectionRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        String maLHP = rs.getString("MaLHP");
        String thuTietRaw = rs.getString("Thu_TietBD_SoTiet");
        ScheduleConflictUtil.DayPeriodSpec dp = ScheduleConflictUtil.parseThuTietSoTiet(thuTietRaw);
        byte[] rv = rs.getBytes("RowVersion");
        String rvBase64 = rv == null ? null : Base64.getEncoder().encodeToString(rv);
        int sucChua = rs.getInt("SucChuaPhong");
        String tenPhong = rs.getNString("TenPhong");
        String ngayBatDau = TimeUtil.formatDate(rs.getDate("SemesterNgayBatDau"));
        String ngayKetThuc = TimeUtil.formatDate(rs.getDate("SemesterNgayKetThuc"));

        m.put("maLHP", maLHP);
        m.put("nhom", extractNhomFromMaLHP(maLHP));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("maMonHoc", rs.getString("MaMonHoc"));
        m.put("tenMonHoc", rs.getNString("TenMonHoc"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("soTinChi", rs.getInt("SoTinChi"));
        m.put("heSoHocPhi", rs.getBigDecimal("HeSoHocPhi"));
        m.put("maGV", rs.getString("MaGV"));
        m.put("tenGV", rs.getNString("TenGV"));
        m.put("maPhong", rs.getString("MaPhong"));
        m.put("tenPhong", tenPhong != null ? tenPhong : rs.getString("MaPhong"));
        m.put("sucChuaPhong", sucChua);
        m.put("sucChua", sucChua);
        m.put("thuTietBDSoTiet", thuTietRaw);
        m.put("thu", dp.getThu());
        m.put("thuTrongTuan", dp.getThu());
        m.put("tietBD", dp.getTietBD());
        m.put("tietBatDau", dp.getTietBD());
        m.put("soTiet", dp.getSoTiet());
        m.put("tuanHoc", rs.getString("TuanHoc"));
        m.put("ngayBatDau", ngayBatDau);
        m.put("ngayKetThuc", ngayKetThuc);
        m.put("siSoToiThieu", rs.getInt("SiSoToiThieu"));
        m.put("siSoToiDa", rs.getInt("SiSoToiDa"));
        m.put("siSoHienTai", rs.getInt("SiSoHienTai"));
        m.put("rowVersion", rvBase64);
        m.put("trangThaiLHP", rs.getNString("TrangThaiLHP"));
        return m;
    }

    private static Map<String, Object> mapMakeupRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        String maLHP = rs.getString("MaLHP");
        String tietRaw = rs.getString("TietBD_SoTiet");
        ScheduleConflictUtil.PeriodRange pr = ScheduleConflictUtil.parseTietBDSoTiet(tietRaw);
        String buoiNghi = TimeUtil.formatDate(rs.getDate("BuoiNghi"));
        String maPhongBu = rs.getString("MaPhongBu");
        String tenPhongBu = rs.getNString("TenPhongBu");
        Object sucChuaBuObj = rs.getObject("SucChuaPhongBu");

        m.put("maPhieuDayBu", rs.getInt("MaPhieuDayBu"));
        m.put("maLHP", maLHP);
        m.put("nhom", extractNhomFromMaLHP(maLHP));
        m.put("maMonHoc", rs.getString("MaMonHoc"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("tenMonHoc", rs.getNString("TenMonHoc"));
        m.put("maGV", rs.getString("MaGV"));
        m.put("tenGV", rs.getNString("TenGV"));
        m.put("maPhongBu", maPhongBu);
        m.put("tenPhongBu", tenPhongBu != null ? tenPhongBu : maPhongBu);
        m.put("sucChuaPhongBu", sucChuaBuObj == null ? null : ((Number) sucChuaBuObj).intValue());
        m.put("buoiNghi", buoiNghi);
        m.put("ngayNghi", buoiNghi);
        m.put("ngayDayBu", TimeUtil.formatDate(rs.getDate("NgayDayBu")));
        m.put("tietBD_SoTiet", tietRaw);
        m.put("tietBD", pr.getTietBD());
        m.put("tietBatDauBu", pr.getTietBD());
        m.put("soTiet", pr.getSoTiet());
        m.put("soTietBu", pr.getSoTiet());
        m.put("tietHoc", "Tiết " + pr.getTietBD() + "–" + pr.getTietKT());
        m.put("lyDo", rs.getNString("LyDo"));
        m.put("ghiChuDuyet", rs.getNString("GhiChuDuyet"));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    public static String extractNhomFromMaLHP(String maLHP) {
        if (maLHP == null || maLHP.isBlank()) return "01";
        String trimmed = maLHP.trim();
        int idx = trimmed.lastIndexOf('_');
        if (idx >= 0 && idx < trimmed.length() - 1) {
            return trimmed.substring(idx + 1);
        }
        return "01";
    }

    private static void attachSemesterTopLevelFields(Map<String, Object> out, Map<String, Object> sem) {
        out.put("maHocKy", sem == null ? null : sem.get("maHocKy"));
        out.put("tenHocKy", sem == null ? null : sem.get("tenHocKy"));
        out.put("ngayBatDau", sem == null ? null : sem.get("ngayBatDau"));
        out.put("ngayKetThuc", sem == null ? null : sem.get("ngayKetThuc"));
        out.put("lichNghiLeJSON", sem == null ? "[]" : sem.get("lichNghiLeJSON"));
        out.put("holidays", sem == null ? List.of() : sem.get("holidays"));
    }

    private static List<Map<String, Object>> loadCompactSemesterList(Connection conn) throws SQLException {
        String sql = "SELECT MaHocKy, NamHoc, NgayBatDau, NgayKetThuc, LoaiKy, TrangThaiDotDK "
                + "FROM dbo.NAM_HOC_HOC_KY ORDER BY NgayBatDau DESC, MaHocKy DESC";
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String maHK = rs.getString("MaHocKy");
                String namHoc = rs.getString("NamHoc");
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("maHocKy", maHK);
                row.put("namHoc", namHoc);
                row.put("tenHocKy", "Học kỳ " + maHK.replace("_", " – ") + " (" + namHoc + ")");
                row.put("ngayBatDau", TimeUtil.formatDate(rs.getDate("NgayBatDau")));
                row.put("ngayKetThuc", TimeUtil.formatDate(rs.getDate("NgayKetThuc")));
                row.put("loaiKy", rs.getNString("LoaiKy"));
                row.put("trangThaiDotDK", rs.getNString("TrangThaiDotDK"));
                list.add(row);
            }
        }
        return list;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof String) ps.setNString(i++, (String) p);
            else ps.setObject(i++, p);
        }
        return i;
    }
}
