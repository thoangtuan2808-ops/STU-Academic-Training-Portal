package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Module 6 Part B: Exam Nominations, Handover, Eligibility (BR-12/23),
 * Exam Rooms, Blind Phach Generation (BR-13), Blind Grading (5-column strictly anonymous SQL),
 * Merge & Publish (BR-14 + CPA), Student Exam Schedule & Transcript (UC-33..UC-36 | API-078..087).
 */
public class ExamDao {

    private static volatile ExamDao instance;

    public static ExamDao getInstance() {
        if (instance == null) {
            synchronized (ExamDao.class) {
                if (instance == null) {
                    instance = new ExamDao();
                }
            }
        }
        return instance;
    }

    // ==================== UC-33: Nominations & Paper Handover (AUDIT_LOG + TUI_BAI_THI) ====================

    public Map<String, Object> findLatestNomination(Connection conn, String maBanGhi) throws SQLException {
        String sql = "SELECT TOP (1) DuLieuMoi, ThoiGian, NguoiThucHien FROM dbo.AUDIT_LOG "
                + "WHERE LoaiNghiepVu = N'EXAM_NOMINATION' AND MaBanGhi = ? ORDER BY MaLog DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maBanGhi);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return parseJsonMap(rs.getNString("DuLieuMoi"));
            }
        }
    }

    public boolean isPaperHandedOver(Connection conn, String maLHP) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.TUI_BAI_THI WHERE MaLHP = ? AND DaBanGiaoDeThi = 1")) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return true;
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) DuLieuMoi FROM dbo.AUDIT_LOG "
                        + "WHERE LoaiNghiepVu = N'EXAM_PAPER_HANDOVER' AND MaBanGhi = ? ORDER BY MaLog DESC")) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Map<String, Object> m = parseJsonMap(rs.getNString("DuLieuMoi"));
                    return Boolean.TRUE.equals(m.get("coBanGiaoDeThi"));
                }
            }
        }
        return false;
    }

    public int updateBagsPaperHandover(Connection conn, String maLHP, boolean handedOver) throws SQLException {
        String sql = "UPDATE dbo.TUI_BAI_THI SET DaBanGiaoDeThi = ? WHERE MaLHP = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, handedOver);
            ps.setString(2, maLHP);
            return ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listNominationsAdmin(Connection conn, String maKhoaFilter) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT lhp.MaLHP, mh.TenMonHoc, mh.MaKhoa, lhp.MaHocKy, lhp.TrangThaiLHP "
                        + "FROM dbo.LOP_HOC_PHAN lhp "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                        + "WHERE lhp.TrangThaiLHP IN (N'Đang học', N'Chờ điểm thi', N'Đã khóa điểm') ");
        if (maKhoaFilter != null && !maKhoaFilter.isBlank() && !"ALL".equalsIgnoreCase(maKhoaFilter)) {
            sql.append(" AND mh.MaKhoa = ? ");
        }
        sql.append(" ORDER BY lhp.MaHocKy DESC, lhp.MaLHP ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (maKhoaFilter != null && !maKhoaFilter.isBlank() && !"ALL".equalsIgnoreCase(maKhoaFilter)) {
                ps.setString(1, maKhoaFilter.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String maLHP = rs.getString("MaLHP");
                    String maKhoa = rs.getString("MaKhoa");
                    String maHK = rs.getString("MaHocKy");
                    Map<String, Object> nom = findLatestNomination(conn, maLHP);
                    if (nom == null) {
                        nom = findLatestNomination(conn, maHK + ":" + maKhoa);
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("maLHP", maLHP);
                    item.put("tenMonHoc", rs.getNString("TenMonHoc"));
                    item.put("maKhoa", maKhoa);
                    item.put("maHocKy", maHK);
                    item.put("gvCoiThiDeCu", nom != null ? joinList(nom.get("coiThiCodes")) : "");
                    item.put("gvChamThiDeCu", nom != null ? joinList(nom.get("chamThiCodes")) : "");
                    item.put("gvPhucKhaoDeCu", nom != null ? joinList(nom.get("phucKhaoCodes")) : "");
                    item.put("nominatedGraderCodes", nom != null ? toStringList(nom.get("chamThiCodes")) : List.of());
                    item.put("daBanGiaoDeThi", isPaperHandedOver(conn, maLHP));
                    out.add(item);
                }
            }
        }
        return out;
    }

    // ==================== UC-34: Eligibility, Bags, Blind Phach & Student Schedules ====================

    public static final class EligibilityRunSummary {
        public int totalStudents;
        public int eligibleCount;
        public int bannedCount;
        public int feeCommitmentCount;
    }

    /**
     * API-080 Core:
     * - TyLeVang > 20.0% -> CoCamThi = 1, 0.0 / F, CoCamKetHocPhi = 0 (BR-12).
     * - TyLeVang <= 20.0% -> CoCamThi = 0; if CONG_NO_HOC_KY.ConNo > 0 -> CoCamKetHocPhi = 1 (NEVER banned - BR-23).
     */
    public EligibilityRunSummary runEligibilityForSection(Connection conn, String maLHP, String maHocKy) throws SQLException {
        EligibilityRunSummary sum = new EligibilityRunSummary();
        String selSql = "SELECT dk.MaDK_KQHT, dk.MaSV, dk.TyLeVang, ISNULL(cn.ConNo, 0) AS ConNo "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "LEFT JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaSV = dk.MaSV AND cn.MaHocKy = ? "
                + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký'";

        String updBanSql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                + "SET CoCamThi = 1, LyDoCamThi = ?, CoCamKetHocPhi = 0, "
                + "    DiemCK = 0.00, DiemTK_He10 = 0.0, DiemChu = 'F', DiemHe4 = 0.0 "
                + "WHERE MaDK_KQHT = ?";
        String updEligibleSql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                + "SET CoCamThi = 0, LyDoCamThi = NULL, CoCamKetHocPhi = ? "
                + "WHERE MaDK_KQHT = ?";

        try (PreparedStatement sel = conn.prepareStatement(selSql);
             PreparedStatement updBan = conn.prepareStatement(updBanSql);
             PreparedStatement updOk = conn.prepareStatement(updEligibleSql)) {
            sel.setString(1, maHocKy);
            sel.setString(2, maLHP);
            try (ResultSet rs = sel.executeQuery()) {
                while (rs.next()) {
                    sum.totalStudents++;
                    long maDK = rs.getLong("MaDK_KQHT");
                    BigDecimal tyLeVang = rs.getBigDecimal("TyLeVang") == null
                            ? BigDecimal.ZERO : rs.getBigDecimal("TyLeVang");
                    BigDecimal conNo = rs.getBigDecimal("ConNo") == null
                            ? BigDecimal.ZERO : rs.getBigDecimal("ConNo");

                    if (tyLeVang.compareTo(GradeCalculationUtil.BAN_ABSENCE_THRESHOLD_PCT) > 0) {
                        sum.bannedCount++;
                        updBan.setNString(1, "Vắng không phép vượt 20% (" + tyLeVang + "%)");
                        updBan.setLong(2, maDK);
                        updBan.addBatch();
                    } else {
                        sum.eligibleCount++;
                        boolean needCommitment = conNo.compareTo(BigDecimal.ZERO) > 0;
                        if (needCommitment) sum.feeCommitmentCount++;
                        updOk.setBoolean(1, needCommitment);
                        updOk.setLong(2, maDK);
                        updOk.addBatch();
                    }
                }
            }
            if (sum.bannedCount > 0) updBan.executeBatch();
            if (sum.eligibleCount > 0) updOk.executeBatch();
        }
        return sum;
    }

    public List<Map<String, Object>> listStudentsForBmExam01(Connection conn, String maLHP, String maTuiOpt)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT dk.MaDK_KQHT, dk.MaSV, sv.HoTen, sv.MaLopHC, dk.TyLeVang, "
                        + "dk.CoCamThi, dk.LyDoCamThi, dk.CoCamKetHocPhi, btp.SoBaoDanh, btp.MaTuiBaiThi "
                        + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                        + "LEFT JOIN dbo.BAI_THI_PHACH btp ON btp.MaDK_KQHT = dk.MaDK_KQHT "
                        + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký' ");
        if (maTuiOpt != null && !maTuiOpt.isBlank()) {
            sql.append(" AND (btp.MaTuiBaiThi = ? OR dk.CoCamThi = 1 OR btp.MaTuiBaiThi IS NULL) ");
        }
        sql.append(" ORDER BY CASE WHEN btp.SoBaoDanh IS NULL THEN 1 ELSE 0 END, btp.SoBaoDanh ASC, dk.MaSV ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, maLHP);
            if (maTuiOpt != null && !maTuiOpt.isBlank()) {
                ps.setString(2, maTuiOpt.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maDK_KQHT", rs.getLong("MaDK_KQHT"));
                    m.put("maSV", rs.getString("MaSV"));
                    m.put("hoTen", rs.getNString("HoTen"));
                    m.put("maLopHC", rs.getString("MaLopHC"));
                    m.put("tyLeVang", rs.getBigDecimal("TyLeVang"));
                    m.put("coCamThi", rs.getBoolean("CoCamThi"));
                    m.put("lyDoCamThi", rs.getNString("LyDoCamThi"));
                    m.put("coCamKetHocPhi", rs.getBoolean("CoCamKetHocPhi"));
                    m.put("soBaoDanh", rs.getString("SoBaoDanh"));
                    m.put("maTuiBaiThi", rs.getString("MaTuiBaiThi"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public Map<String, Object> findBagById(Connection conn, String maTui) throws SQLException {
        String sql = SELECT_BAG_BASE + " WHERE t.MaTuiBaiThi = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTui);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapBagAdminRow(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> listBagsBySection(Connection conn, String maLHP) throws SQLException {
        String sql = SELECT_BAG_BASE + " WHERE t.MaLHP = ? ORDER BY t.MaTuiBaiThi ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapBagAdminRow(rs));
            }
        }
        return out;
    }

    public List<Map<String, Object>> listAllBagsAdmin(Connection conn, String maKhoaFilter) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_BAG_BASE).append(" WHERE 1=1 ");
        if (maKhoaFilter != null && !maKhoaFilter.isBlank() && !"ALL".equalsIgnoreCase(maKhoaFilter)) {
            sql.append(" AND mh.MaKhoa = ? ");
        }
        sql.append(" ORDER BY t.NgayThi DESC, t.MaTuiBaiThi ASC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (maKhoaFilter != null && !maKhoaFilter.isBlank() && !"ALL".equalsIgnoreCase(maKhoaFilter)) {
                ps.setString(1, maKhoaFilter.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapBagAdminRow(rs));
            }
        }
        return out;
    }

    /**
     * Lists bags assigned to a specific grader (BR-13: zero student identities exposed).
     */
    public List<Map<String, Object>> listBagsAssignedToGrader(Connection conn, String maGVCham) throws SQLException {
        String sql = "SELECT t.MaTuiBaiThi, t.MaLHP, mh.TenMonHoc, t.NgayThi, t.CaThi, t.TrangThaiTui, "
                + "(SELECT COUNT(*) FROM dbo.BAI_THI_PHACH b WHERE b.MaTuiBaiThi = t.MaTuiBaiThi) AS TongSoBai, "
                + "(SELECT COUNT(*) FROM dbo.BAI_THI_PHACH b WHERE b.MaTuiBaiThi = t.MaTuiBaiThi "
                + "   AND (b.CoVangThi = 1 OR b.DiemThiPhach IS NOT NULL)) AS DaNhap "
                + "FROM dbo.TUI_BAI_THI t "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = t.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE t.MaGVCham = ? "
                + "ORDER BY t.NgayThi DESC, t.MaTuiBaiThi ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maGVCham);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maTuiBaiThi", rs.getString("MaTuiBaiThi"));
                    m.put("maLHP", rs.getString("MaLHP"));
                    m.put("tenMonHoc", rs.getNString("TenMonHoc"));
                    m.put("ngayThi", TimeUtil.formatDate(rs.getDate("NgayThi")));
                    m.put("caThi", rs.getString("CaThi"));
                    m.put("trangThaiTui", rs.getNString("TrangThaiTui"));
                    m.put("tongSoBai", rs.getInt("TongSoBai"));
                    m.put("daNhap", rs.getInt("DaNhap"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public void insertExamBag(Connection conn, String maTui, String maLHP, String maPhongThi, LocalDate ngayThi,
                              String caThi, String cbct1, String cbct2, boolean daBanGiaoDe) throws SQLException {
        String sql = "INSERT INTO dbo.TUI_BAI_THI "
                + "(MaTuiBaiThi, MaLHP, MaGVCham, MaPhongThi, NgayThi, CaThi, CanBoCoiThi1, CanBoCoiThi2, DaBanGiaoDeThi, TrangThaiTui) "
                + "VALUES (?, ?, NULL, ?, ?, ?, ?, ?, ?, N'Mới tạo túi')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTui);
            ps.setString(2, maLHP);
            ps.setString(3, maPhongThi);
            ps.setDate(4, Date.valueOf(ngayThi));
            ps.setString(5, caThi);
            if (cbct1 == null || cbct1.isBlank()) ps.setNull(6, Types.NVARCHAR); else ps.setNString(6, cbct1);
            if (cbct2 == null || cbct2.isBlank()) ps.setNull(7, Types.NVARCHAR); else ps.setNString(7, cbct2);
            ps.setBoolean(8, daBanGiaoDe);
            ps.executeUpdate();
        }
    }

    public List<Long> listEligibleRegistrationIdsWithoutPhach(Connection conn, String maLHP) throws SQLException {
        String sql = "SELECT dk.MaDK_KQHT "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoCamThi = 0 "
                + "  AND NOT EXISTS (SELECT 1 FROM dbo.BAI_THI_PHACH b WHERE b.MaDK_KQHT = dk.MaDK_KQHT) "
                + "ORDER BY dk.MaSV ASC";
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getLong("MaDK_KQHT"));
            }
        }
        return ids;
    }

    public boolean existsSoPhach(Connection conn, String soPhach) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.BAI_THI_PHACH WHERE SoPhachAnDanh = ?")) {
            ps.setString(1, soPhach);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int countPapersInBag(Connection conn, String maTui) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM dbo.BAI_THI_PHACH WHERE MaTuiBaiThi = ?")) {
            ps.setString(1, maTui);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void insertBaiThiPhach(Connection conn, String maTui, long maDK_KQHT, String soBaoDanh, String soPhach)
            throws SQLException {
        String sql = "INSERT INTO dbo.BAI_THI_PHACH "
                + "(MaTuiBaiThi, MaDK_KQHT, SoBaoDanh, SoPhachAnDanh, DiemThiPhach, CoVangThi, GhiChuBaiThi) "
                + "VALUES (?, ?, ?, ?, NULL, 0, NULL)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTui);
            ps.setLong(2, maDK_KQHT);
            ps.setString(3, soBaoDanh);
            ps.setString(4, soPhach);
            ps.executeUpdate();
        }
    }

    public void updateBagStatus(Connection conn, String maTui, String trangThaiTui) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.TUI_BAI_THI SET TrangThaiTui = ? WHERE MaTuiBaiThi = ?")) {
            ps.setNString(1, trangThaiTui);
            ps.setString(2, maTui);
            ps.executeUpdate();
        }
    }

    public void assignGrader(Connection conn, String maTui, String maGVCham) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.TUI_BAI_THI SET MaGVCham = ?, TrangThaiTui = N'Đã giao chấm' WHERE MaTuiBaiThi = ?")) {
            ps.setString(1, maGVCham);
            ps.setString(2, maTui);
            ps.executeUpdate();
        }
    }

    // ==================== UC-35: Strictly Anonymous Blind Grading SQL (BR-13) ====================

    /**
     * API-084 Defense-in-Depth SQL: Queries ONLY dbo.BAI_THI_PHACH (never joins SINH_VIEN or MaDK_KQHT identity).
     */
    public List<GradeCalculationUtil.BlindGradeRowDto> listBlindPapersStrictlyAnonymous(Connection conn, String maTui)
            throws SQLException {
        String sql = "SELECT SoPhachAnDanh, DiemThiPhach, CoVangThi, GhiChuBaiThi "
                + "FROM dbo.BAI_THI_PHACH WHERE MaTuiBaiThi = ? ORDER BY SoPhachAnDanh ASC";
        List<GradeCalculationUtil.BlindGradeRowDto> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTui);
            try (ResultSet rs = ps.executeQuery()) {
                int stt = 1;
                while (rs.next()) {
                    rows.add(new GradeCalculationUtil.BlindGradeRowDto(
                            stt++,
                            maTui,
                            rs.getString("SoPhachAnDanh"),
                            rs.getBigDecimal("DiemThiPhach"),
                            rs.getBoolean("CoVangThi"),
                            rs.getNString("GhiChuBaiThi")
                    ));
                }
            }
        }
        return rows;
    }

    public int updateBlindPaperGrade(Connection conn, String maTui, String soPhach,
                                     BigDecimal diemThiPhach, boolean coVangThi, String ghiChu) throws SQLException {
        String sql = "UPDATE dbo.BAI_THI_PHACH "
                + "SET DiemThiPhach = ?, CoVangThi = ?, GhiChuBaiThi = ? "
                + "WHERE MaTuiBaiThi = ? AND SoPhachAnDanh = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (diemThiPhach == null) ps.setNull(1, Types.DECIMAL); else ps.setBigDecimal(1, diemThiPhach);
            ps.setBoolean(2, coVangThi);
            if (ghiChu == null || ghiChu.isBlank()) ps.setNull(3, Types.NVARCHAR); else ps.setNString(3, ghiChu);
            ps.setString(4, maTui);
            ps.setString(5, soPhach);
            return ps.executeUpdate();
        }
    }

    public List<String> findIncompletePhachCodes(Connection conn, String maTui) throws SQLException {
        String sql = "SELECT SoPhachAnDanh FROM dbo.BAI_THI_PHACH "
                + "WHERE MaTuiBaiThi = ? AND CoVangThi = 0 AND DiemThiPhach IS NULL ORDER BY SoPhachAnDanh ASC";
        List<String> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTui);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(rs.getString("SoPhachAnDanh"));
            }
        }
        return out;
    }

    // ==================== UC-36: Merge Phach, Publish & Recalculate Student CPA ====================

    public static final class MergeCandidateRow {
        public long maDK_KQHT;
        public String maSV;
        public boolean coCamThi;
        public boolean coKhoaDiemQTGK;
        public BigDecimal diemQT;
        public BigDecimal diemGK;
        public BigDecimal diemThiPhach;
        public boolean hasPaper;
        public boolean coVangThi;
    }

    public List<MergeCandidateRow> loadMergeCandidatesForSection(Connection conn, String maLHP) throws SQLException {
        String sql = "SELECT dk.MaDK_KQHT, dk.MaSV, dk.CoCamThi, dk.CoKhoaDiemQTGK, dk.DiemQT, dk.DiemGK, "
                + "btp.MaBaiThiPhach, btp.DiemThiPhach, btp.CoVangThi "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "LEFT JOIN dbo.BAI_THI_PHACH btp ON btp.MaDK_KQHT = dk.MaDK_KQHT "
                + "WHERE dk.MaLHP = ? AND dk.TrangThaiDK = N'Đã đăng ký'";
        List<MergeCandidateRow> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MergeCandidateRow r = new MergeCandidateRow();
                    r.maDK_KQHT = rs.getLong("MaDK_KQHT");
                    r.maSV = rs.getString("MaSV");
                    r.coCamThi = rs.getBoolean("CoCamThi");
                    r.coKhoaDiemQTGK = rs.getBoolean("CoKhoaDiemQTGK");
                    r.diemQT = rs.getBigDecimal("DiemQT");
                    r.diemGK = rs.getBigDecimal("DiemGK");
                    r.hasPaper = rs.getObject("MaBaiThiPhach") != null;
                    r.diemThiPhach = rs.getBigDecimal("DiemThiPhach");
                    r.coVangThi = r.hasPaper && rs.getBoolean("CoVangThi");
                    out.add(r);
                }
            }
        }
        return out;
    }

    public void updateMergedGradeRow(Connection conn, long maDK_KQHT, BigDecimal diemCK,
                                     BigDecimal diemTKHe10, String diemChu, BigDecimal diemHe4,
                                     Timestamp ngayCongBo) throws SQLException {
        String sql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                + "SET DiemCK = ?, DiemTK_He10 = ?, DiemChu = ?, DiemHe4 = ?, CoKhoaDiem = 1, NgayCongBo = ? "
                + "WHERE MaDK_KQHT = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, diemCK);
            ps.setBigDecimal(2, diemTKHe10);
            ps.setString(3, diemChu);
            ps.setBigDecimal(4, diemHe4);
            ps.setTimestamp(5, ngayCongBo);
            ps.setLong(6, maDK_KQHT);
            ps.executeUpdate();
        }
    }

    public void markSectionAndBagsMerged(Connection conn, String maLHP) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.TUI_BAI_THI SET TrangThaiTui = N'Đã ghép phách' WHERE MaLHP = ?")) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.LOP_HOC_PHAN SET TrangThaiLHP = N'Đã khóa điểm' WHERE MaLHP = ?")) {
            ps.setString(1, maLHP);
            ps.executeUpdate();
        }
    }

    /**
     * Reusable BR-14 Single-Student CPA & Earned Credits recalculation (used by API-086 & API-077 SUA_DIEM).
     * Strictly takes MAX(DiemHe4) per MaMonHoc across all locked course grades + locked thesis grades.
     */
    public GradeCalculationUtil.CpaSummary recalculateAndPersistStudentCpa(Connection conn, String maSV)
            throws SQLException {
        List<GradeCalculationUtil.CourseAttempt> attempts = new ArrayList<>();

        String sqlCourses = "SELECT lhp.MaMonHoc, mh.SoTinChi, dk.DiemHe4 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' "
                + "  AND dk.CoKhoaDiem = 1 AND dk.DiemHe4 IS NOT NULL";
        try (PreparedStatement ps = conn.prepareStatement(sqlCourses)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    attempts.add(new GradeCalculationUtil.CourseAttempt(
                            rs.getString("MaMonHoc"), rs.getInt("SoTinChi"), rs.getBigDecimal("DiemHe4")));
                }
            }
        }

        // Include locked thesis grades dynamically resolved from student's CTK (fallback CS499 / 10 TC)
        String thesisCourseCode = "CS499";
        int thesisCredits = 10;
        String thesisLookupSql = "SELECT TOP (1) mh.MaMonHoc, mh.SoTinChi "
                + "FROM dbo.SINH_VIEN sv "
                + "INNER JOIN dbo.CT_CHUONG_TRINH_KHUNG ct ON ct.MaCTK = sv.MaCTK "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = ct.MaMonHoc "
                + "WHERE sv.MaSV = ? AND (mh.MaMonHoc LIKE '%499' OR mh.TenMonHoc LIKE N'%Khóa luận%') "
                + "ORDER BY CASE WHEN mh.MaMonHoc LIKE '%499' THEN 0 ELSE 1 END, mh.SoTinChi DESC";
        try (PreparedStatement ps = conn.prepareStatement(thesisLookupSql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    thesisCourseCode = rs.getString("MaMonHoc");
                    thesisCredits = rs.getInt("SoTinChi");
                } else {
                    try (PreparedStatement fb = conn.prepareStatement(
                            "SELECT TOP (1) MaMonHoc, SoTinChi FROM dbo.MON_HOC WHERE MaMonHoc = 'CS499'");
                         ResultSet fbRs = fb.executeQuery()) {
                        if (fbRs.next()) {
                            thesisCourseCode = fbRs.getString("MaMonHoc");
                            thesisCredits = fbRs.getInt("SoTinChi");
                        }
                    }
                }
            }
        }
        String sqlThesis = "SELECT DiemHe4 FROM dbo.DANG_KY_KHOA_LUAN "
                + "WHERE MaSV = ? AND TrangThaiKhoaLuan = N'Đã khóa điểm bảo vệ' AND DiemHe4 IS NOT NULL";
        try (PreparedStatement ps = conn.prepareStatement(sqlThesis)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    attempts.add(new GradeCalculationUtil.CourseAttempt(
                            thesisCourseCode, thesisCredits, rs.getBigDecimal("DiemHe4")));
                }
            }
        }

        GradeCalculationUtil.CpaSummary summary = GradeCalculationUtil.computeCumulativeCpaAndCredits(attempts);

        String updSv = "UPDATE dbo.SINH_VIEN SET TinChiTichLuy = ?, CPA_ToanKhoa = ? "
                + "WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'";
        try (PreparedStatement ps = conn.prepareStatement(updSv)) {
            ps.setInt(1, summary.getTinChiTichLuy());
            ps.setBigDecimal(2, summary.getCpaToanKhoa());
            ps.setString(3, maSV);
            ps.executeUpdate();
        }
        return summary;
    }

    // ==================== API-083 & API-087: Student Exam Schedules & Transcript ====================

    /**
     * API-083: Student exam schedule & SBD (strictly NEVER exposes SoPhachAnDanh).
     */
    public List<Map<String, Object>> listStudentExamSchedules(Connection conn, String maSV, String maHocKy)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT dk.MaDK_KQHT, lhp.MaHocKy, lhp.MaLHP, mh.MaMonHoc, mh.TenMonHoc, mh.SoTinChi, "
                        + "dk.TyLeVang, dk.CoCamThi, dk.LyDoCamThi, dk.CoCamKetHocPhi, "
                        + "btp.SoBaoDanh, t.MaTuiBaiThi, t.MaPhongThi, t.NgayThi, t.CaThi "
                        + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                        + "LEFT JOIN dbo.BAI_THI_PHACH btp ON btp.MaDK_KQHT = dk.MaDK_KQHT "
                        + "LEFT JOIN dbo.TUI_BAI_THI t ON t.MaTuiBaiThi = btp.MaTuiBaiThi "
                        + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' ");
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND lhp.MaHocKy = ? ");
        }
        sql.append(" ORDER BY t.NgayThi ASC, lhp.MaMonHoc ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, maSV);
            if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
                ps.setString(2, maHocKy.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    boolean camThi = rs.getBoolean("CoCamThi");
                    boolean camKet = rs.getBoolean("CoCamKetHocPhi");
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maDK_KQHT", rs.getLong("MaDK_KQHT"));
                    m.put("maHocKy", rs.getString("MaHocKy"));
                    m.put("maLHP", rs.getString("MaLHP"));
                    m.put("maMonHoc", rs.getString("MaMonHoc"));
                    m.put("tenMonHoc", rs.getNString("TenMonHoc"));
                    m.put("soTinChi", rs.getInt("SoTinChi"));
                    m.put("soBaoDanh", camThi ? null : rs.getString("SoBaoDanh"));
                    m.put("maPhongThi", rs.getString("MaPhongThi"));
                    m.put("ngayThi", TimeUtil.formatDate(rs.getDate("NgayThi")));
                    m.put("caThi", rs.getString("CaThi"));
                    m.put("tyLeVang", rs.getBigDecimal("TyLeVang"));
                    m.put("coCamThi", camThi);
                    m.put("lyDoCamThi", rs.getNString("LyDoCamThi"));
                    m.put("coCamKetHocPhi", camKet);
                    m.put("ghiChuTaiChinh", camThi ? "Cấm thi do vắng quá 20%"
                            : (camKet ? "CẦN LÀM BẢN CAM KẾT HỌC PHÍ" : "Đủ điều kiện dự thi"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    /**
     * API-087: Student personal transcript with per-semester GPA, overall CPA, and 7-day appeal eligibility.
     */
    public Map<String, Object> loadStudentTranscript(Connection conn, String maSV) throws SQLException {
        Map<String, Object> student = StudentDao.getInstance().findStudentById(conn, maSV);
        String sql = "SELECT dk.MaDK_KQHT, lhp.MaHocKy, hk.NamHoc, lhp.MaLHP, mh.MaMonHoc, mh.TenMonHoc, "
                + "mh.SoTinChi, mh.TyTrongQT_GK_CK, dk.CoPhanLoai, dk.CoCamThi, dk.CoCamKetHocPhi, "
                + "dk.DiemQT, dk.DiemGK, dk.DiemCK, dk.DiemTK_He10, dk.DiemChu, dk.DiemHe4, "
                + "dk.CoKhoaDiemQTGK, dk.CoKhoaDiem, dk.NgayCongBo, "
                + "pk.MaDonPK, pk.NgayGui, pk.DiemCu AS PkDiemCu, pk.DiemMoi AS PkDiemMoi, "
                + "pk.LyDoPhucKhao, pk.GhiChuKetQua, pk.TrangThai AS PkTrangThai "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = lhp.MaHocKy "
                + "LEFT JOIN dbo.DON_PHUC_KHAO pk ON pk.MaDK_KQHT = dk.MaDK_KQHT "
                + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' "
                + "  AND (dk.CoKhoaDiem = 1 OR dk.CoKhoaDiemQTGK = 1) "
                + "ORDER BY hk.NgayBatDau DESC, mh.MaMonHoc ASC";

        LocalDateTime nowVn = TimeUtil.nowLocal();
        List<Map<String, Object>> flatRows = new ArrayList<>();
        Map<String, List<Map<String, Object>>> rowsBySem = new LinkedHashMap<>();
        Map<String, List<GradeCalculationUtil.CourseAttempt>> lockedAttemptsBySem = new LinkedHashMap<>();
        Map<String, String> namHocBySem = new LinkedHashMap<>();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String maHK = rs.getString("MaHocKy");
                    namHocBySem.put(maHK, rs.getString("NamHoc"));
                    boolean coKhoaDiem = rs.getBoolean("CoKhoaDiem");
                    Timestamp ngayCongBoTs = rs.getTimestamp("NgayCongBo");
                    LocalDateTime ngayCongBo = TimeUtil.fromTimestamp(ngayCongBoTs);
                    BigDecimal diemTK = rs.getBigDecimal("DiemTK_He10");
                    BigDecimal diemHe4 = rs.getBigDecimal("DiemHe4");

                    Map<String, Object> appeal = null;
                    if (rs.getObject("MaDonPK") != null) {
                        appeal = new LinkedHashMap<>();
                        appeal.put("maDonPK", rs.getInt("MaDonPK"));
                        appeal.put("ngayGui", TimeUtil.formatIso(rs.getTimestamp("NgayGui")));
                        appeal.put("diemCu", rs.getBigDecimal("PkDiemCu"));
                        appeal.put("diemMoi", rs.getBigDecimal("PkDiemMoi"));
                        appeal.put("lyDo", rs.getNString("LyDoPhucKhao"));
                        appeal.put("ghiChuKetQua", rs.getNString("GhiChuKetQua"));
                        appeal.put("trangThai", rs.getNString("PkTrangThai"));
                    }

                    boolean canAppeal = coKhoaDiem && appeal == null && ngayCongBo != null
                            && !nowVn.isAfter(ngayCongBo.plusDays(7));

                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("maDK_KQHT", rs.getLong("MaDK_KQHT"));
                    row.put("maHocKy", maHK);
                    row.put("maLHP", rs.getString("MaLHP"));
                    row.put("maMonHoc", rs.getString("MaMonHoc"));
                    row.put("tenMonHoc", rs.getNString("TenMonHoc"));
                    row.put("soTinChi", rs.getInt("SoTinChi"));
                    row.put("tyTrongQT_GK_CK", rs.getString("TyTrongQT_GK_CK"));
                    String coPhanLoai = rs.getNString("CoPhanLoai");
                    row.put("coPhanLoai", coPhanLoai);
                    row.put("lanHoc", coPhanLoai);
                    row.put("coCamThi", rs.getBoolean("CoCamThi"));
                    row.put("diemQT", rs.getBigDecimal("DiemQT"));
                    row.put("diemGK", rs.getBigDecimal("DiemGK"));
                    row.put("diemCK", coKhoaDiem ? rs.getBigDecimal("DiemCK") : null);
                    row.put("diemTK", coKhoaDiem ? diemTK : null);         // Portal 1 alias
                    row.put("diemTK_He10", coKhoaDiem ? diemTK : null);    // FRS field
                    row.put("diemChu", coKhoaDiem ? rs.getString("DiemChu") : null);
                    row.put("diemHe4", coKhoaDiem ? diemHe4 : null);
                    row.put("coKhoaDiemQTGK", rs.getBoolean("CoKhoaDiemQTGK"));
                    row.put("coKhoaDiem", coKhoaDiem);
                    row.put("ngayCongBo", TimeUtil.formatIso(ngayCongBoTs));
                    row.put("canAppeal", canAppeal);
                    row.put("appeal", appeal);

                    flatRows.add(row);
                    rowsBySem.computeIfAbsent(maHK, k -> new ArrayList<>()).add(row);
                    if (coKhoaDiem && diemHe4 != null) {
                        lockedAttemptsBySem.computeIfAbsent(maHK, k -> new ArrayList<>())
                                .add(new GradeCalculationUtil.CourseAttempt(
                                        rs.getString("MaMonHoc"), rs.getInt("SoTinChi"), diemHe4));
                    }
                }
            }
        }

        List<Map<String, Object>> semesters = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> e : rowsBySem.entrySet()) {
            String maHK = e.getKey();
            List<GradeCalculationUtil.CourseAttempt> semAttempts = lockedAttemptsBySem.getOrDefault(maHK, List.of());
            BigDecimal gpa = GradeCalculationUtil.computeSemesterGpa(semAttempts);
            int tcDat = 0;
            int tcDangKy = 0;
            for (GradeCalculationUtil.CourseAttempt a : semAttempts) {
                tcDangKy += a.getSoTinChi();
                if (a.getDiemHe4().compareTo(BigDecimal.ONE) >= 0) tcDat += a.getSoTinChi();
            }
            Map<String, Object> semSummary = new LinkedHashMap<>();
            semSummary.put("maHocKy", maHK);
            semSummary.put("namHoc", namHocBySem.get(maHK));
            semSummary.put("gpaHocKy", gpa);
            semSummary.put("tinChiDatKy", tcDat);
            semSummary.put("tinChiTinhGpaKy", tcDangKy);
            semSummary.put("courses", e.getValue());
            semesters.add(semSummary);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("student", student);
        out.put("tinChiTichLuy", student != null ? student.get("tinChiTichLuy") : 0);
        out.put("cpaToanKhoa", student != null ? student.get("cpaToanKhoa") : BigDecimal.ZERO);
        out.put("semesters", semesters);
        out.put("rows", flatRows);
        return out;
    }

    // ==================== Private SQL & Mappers ====================

    private static final String SELECT_BAG_BASE =
            "SELECT t.MaTuiBaiThi, t.MaLHP, lhp.MaHocKy, mh.MaMonHoc, mh.TenMonHoc, mh.MaKhoa, "
                    + "t.MaGVCham, COALESCE(gv.HoTen, '') AS TenGVCham, "
                    + "t.MaPhongThi, t.NgayThi, t.CaThi, t.CanBoCoiThi1, t.CanBoCoiThi2, "
                    + "t.DaBanGiaoDeThi, t.TrangThaiTui, "
                    + "(SELECT COUNT(*) FROM dbo.BAI_THI_PHACH b WHERE b.MaTuiBaiThi = t.MaTuiBaiThi) AS TongBaiThi, "
                    + "(SELECT COUNT(*) FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                    + "  WHERE dk.MaLHP = t.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoCamThi = 1) AS SoSvCamThi, "
                    + "(SELECT COUNT(*) FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                    + "  WHERE dk.MaLHP = t.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoCamKetHocPhi = 1) AS SoSvCamKetHocPhi "
                    + "FROM dbo.TUI_BAI_THI t "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = t.MaLHP "
                    + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                    + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = t.MaGVCham ";

    private static Map<String, Object> mapBagAdminRow(ResultSet rs) throws SQLException {
        String ngayThi = TimeUtil.formatDate(rs.getDate("NgayThi"));
        String caThi = rs.getString("CaThi");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maTuiBaiThi", rs.getString("MaTuiBaiThi"));
        m.put("maLHP", rs.getString("MaLHP"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("maMonHoc", rs.getString("MaMonHoc"));
        m.put("tenMonHoc", rs.getNString("TenMonHoc"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("maPhongThi", rs.getString("MaPhongThi"));
        m.put("phongThi", rs.getString("MaPhongThi")); // Portal 2 alias
        m.put("ngayThi", ngayThi);
        m.put("caThi", caThi);
        m.put("ngayCaThi", (ngayThi == null ? "" : ngayThi) + " – " + (caThi == null ? "" : caThi)); // Portal 2 alias
        m.put("canBoCoiThi1", rs.getNString("CanBoCoiThi1"));
        m.put("canBoCoiThi2", rs.getNString("CanBoCoiThi2"));
        m.put("daBanGiaoDeThi", rs.getBoolean("DaBanGiaoDeThi"));
        m.put("maGVCham", rs.getString("MaGVCham"));
        m.put("tenGVCham", rs.getNString("TenGVCham"));
        m.put("tongBaiThi", rs.getInt("TongBaiThi"));
        m.put("soSvCamThi", rs.getInt("SoSvCamThi"));
        m.put("soSvCamKetHocPhi", rs.getInt("SoSvCamKetHocPhi"));
        m.put("trangThaiTui", rs.getNString("TrangThaiTui"));
        return m;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseJsonMap(String raw) {
        if (raw == null || raw.isBlank()) return Collections.emptyMap();
        try {
            return JsonUtil.mapper().readValue(raw, Map.class);
        } catch (Exception ignored) {
            return Collections.emptyMap();
        }
    }

    private static List<String> toStringList(Object obj) {
        if (!(obj instanceof List<?>)) return List.of();
        List<String> out = new ArrayList<>();
        for (Object o : (List<?>) obj) {
            if (o != null && !String.valueOf(o).isBlank()) out.add(String.valueOf(o).trim());
        }
        return out;
    }

    private static String joinList(Object obj) {
        return String.join(", ", toStringList(obj));
    }
}
