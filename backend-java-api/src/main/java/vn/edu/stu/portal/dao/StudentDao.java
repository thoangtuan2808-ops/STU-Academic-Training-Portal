package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Student profiles (SINH_VIEN) & Advisor class tracking (UC-08, UC-09, UC-10 | API-023..028).
 * Strictly PreparedStatement only; zero physical DELETE statements (BR-22).
 */
public class StudentDao {

    private static volatile StudentDao instance;

    public static StudentDao getInstance() {
        if (instance == null) {
            synchronized (StudentDao.class) {
                if (instance == null) {
                    instance = new StudentDao();
                }
            }
        }
        return instance;
    }

    public static final class StudentPage {
        private final List<Map<String, Object>> items;
        private final long totalItems;

        public StudentPage(List<Map<String, Object>> items, long totalItems) {
            this.items = items;
            this.totalItems = totalItems;
        }

        public List<Map<String, Object>> getItems() { return items; }
        public long getTotalItems() { return totalItems; }
    }

    public static final class AdminClassContext {
        public String maLopHC;
        public String tenLopHC;
        public String maNganh;
        public String nienKhoa;
        public String kyHieuBacHe;
        public String maKhoa;
        public String maSoKhoa;
        public String trangThai;
    }

    private static final String SELECT_STUDENT_BASE =
            "SELECT sv.MaSV, sv.MaLopHC, sv.MaCTK, sv.HoTen, sv.NgaySinh, sv.GioiTinh, sv.SoCCCD, "
                    + "sv.EmailTruong, sv.DienThoai, sv.NoiSinh, sv.DanToc, sv.TonGiao, sv.QuocTich, "
                    + "sv.DiaChiThuongTru, sv.DiaChiTamTru, sv.AnhThe_GUID, sv.TinChiTichLuy, "
                    + "sv.CPA_ToanKhoa, sv.TongNgayCTXH, sv.SoLanCanhBaoLuyKe, sv.CoCanhBaoKyTruoc, "
                    + "sv.CoDatTienTN, sv.TrangThaiHocVu, "
                    + "lhc.TenLopHC, lhc.NienKhoa, lhc.MaCVHT, gvCvht.HoTen AS CvhtHoTen, "
                    + "ng.MaNganh, ng.TenNganh, ng.BacHeDaoTao, ng.KyHieuBacHe, "
                    + "k.MaKhoa, k.TenKhoa, k.MaSoKhoa, "
                    + "ctk.TongTinChiChuan, ctk.PhienBan AS PhienBanCTK, "
                    + "tk.MatKhauHash, tk.CoKhoaCongHocPhi, tk.TrangThaiTK, "
                    + "CASE WHEN tk.MatKhauHash IS NOT NULL AND tk.TrangThaiTK = N'Đang hoạt động' THEN N'Đang hoạt động' "
                    + "     WHEN tk.MatKhauHash IS NULL AND EXISTS ("
                    + "         SELECT 1 FROM dbo.TO_TRINH_PHE_DUYET tt "
                    + "         WHERE tt.LoaiToTrinh = N'YEU_CAU_CAP_TK' "
                    + "           AND tt.TrangThai = N'Chờ IT cấp tài khoản' "
                    + "           AND (tt.MaThamChieu LIKE '%' + sv.MaSV + '%' OR tt.ChiTietDeXuat LIKE '%' + sv.MaSV + '%')"
                    + "     ) THEN N'Chờ IT cấp TK' "
                    + "     WHEN tk.MatKhauHash IS NULL THEN N'Chưa cấp TK' "
                    + "     ELSE tk.TrangThaiTK END AS TrangThaiTaiKhoan "
                    + "FROM dbo.SINH_VIEN sv "
                    + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                    + "LEFT JOIN dbo.GIANG_VIEN gvCvht ON gvCvht.MaGV = lhc.MaCVHT "
                    + "INNER JOIN dbo.NGANH ng ON ng.MaNganh = lhc.MaNganh "
                    + "INNER JOIN dbo.KHOA k ON k.MaKhoa = ng.MaKhoa "
                    + "INNER JOIN dbo.CHUONG_TRINH_KHUNG ctk ON ctk.MaCTK = sv.MaCTK "
                    + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = sv.MaSV ";

    public StudentPage listStudents(String keyword, String trangThaiHocVu, String maLopHC,
                                    String maKhoaScope, String maCvhtScope,
                                    Integer offset, Integer pageSize, String sortDir) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (sv.MaSV LIKE ? OR sv.HoTen LIKE ? OR sv.EmailTruong LIKE ? OR sv.SoCCCD LIKE ? OR sv.MaLopHC LIKE ?) ");
            String p = "%" + keyword.trim() + "%";
            for (int i = 0; i < 5; i++) params.add(p);
        }
        if (trangThaiHocVu != null && !trangThaiHocVu.isBlank() && !"ALL".equalsIgnoreCase(trangThaiHocVu)) {
            where.append(" AND sv.TrangThaiHocVu = ? ");
            params.add(trangThaiHocVu.trim());
        }
        if (maLopHC != null && !maLopHC.isBlank() && !"ALL".equalsIgnoreCase(maLopHC)) {
            where.append(" AND sv.MaLopHC = ? ");
            params.add(maLopHC.trim());
        }
        if (maKhoaScope != null && !maKhoaScope.isBlank() && !"ALL".equalsIgnoreCase(maKhoaScope)) {
            where.append(" AND k.MaKhoa = ? ");
            params.add(maKhoaScope.trim());
        }
        if (maCvhtScope != null && !maCvhtScope.isBlank()) {
            where.append(" AND lhc.MaCVHT = ? ");
            params.add(maCvhtScope.trim());
        }

        String dir = "DESC".equalsIgnoreCase(sortDir) ? "DESC" : "ASC";
        String countSql = "SELECT COUNT(*) FROM dbo.SINH_VIEN sv "
                + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                + "INNER JOIN dbo.NGANH ng ON ng.MaNganh = lhc.MaNganh "
                + "INNER JOIN dbo.KHOA k ON k.MaKhoa = ng.MaKhoa " + where;

        StringBuilder dataSql = new StringBuilder(SELECT_STUDENT_BASE)
                .append(where)
                .append(" ORDER BY sv.MaSV ").append(dir);
        boolean paged = offset != null && pageSize != null;
        if (paged) {
            dataSql.append(" OFFSET ? ROWS FETCH NEXT ? ROWS ONLY");
        }

        try (Connection conn = DataSourceProvider.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                bindParams(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    total = rs.next() ? rs.getLong(1) : 0L;
                }
            }

            List<Map<String, Object>> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dataSql.toString())) {
                int idx = bindParams(ps, params);
                if (paged) {
                    ps.setInt(idx++, offset);
                    ps.setInt(idx, pageSize);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapStudentRow(rs));
                    }
                }
            }
            return new StudentPage(items, total);
        }
    }

    public Map<String, Object> findStudentById(Connection conn, String maSV) throws SQLException {
        String sql = SELECT_STUDENT_BASE + " WHERE sv.MaSV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapStudentRow(rs) : null;
            }
        }
    }

    public Map<String, Object> findStudentById(String maSV) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return findStudentById(conn, maSV);
        }
    }

    public AdminClassContext findClassContext(Connection conn, String maLopHC) throws SQLException {
        String sql = "SELECT lhc.MaLopHC, lhc.TenLopHC, lhc.MaNganh, lhc.NienKhoa, lhc.TrangThai, "
                + "ng.KyHieuBacHe, ng.MaKhoa, k.MaSoKhoa "
                + "FROM dbo.LOP_HANH_CHINH lhc "
                + "INNER JOIN dbo.NGANH ng ON ng.MaNganh = lhc.MaNganh "
                + "INNER JOIN dbo.KHOA k ON k.MaKhoa = ng.MaKhoa "
                + "WHERE lhc.MaLopHC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLopHC);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                AdminClassContext ctx = new AdminClassContext();
                ctx.maLopHC = rs.getString("MaLopHC");
                ctx.tenLopHC = rs.getNString("TenLopHC");
                ctx.maNganh = rs.getString("MaNganh");
                ctx.nienKhoa = rs.getString("NienKhoa");
                ctx.trangThai = rs.getNString("TrangThai");
                ctx.kyHieuBacHe = rs.getString("KyHieuBacHe");
                ctx.maKhoa = rs.getString("MaKhoa");
                ctx.maSoKhoa = rs.getString("MaSoKhoa");
                return ctx;
            }
        }
    }

    public String findDefaultCurriculumForCohort(Connection conn, String maNganh, String nienKhoa) throws SQLException {
        String exactSql = "SELECT TOP (1) MaCTK FROM dbo.CHUONG_TRINH_KHUNG "
                + "WHERE MaNganh = ? AND NienKhoaApDung = ? "
                + "ORDER BY CASE WHEN TrangThai = N'Đang áp dụng' THEN 0 ELSE 1 END, MaCTK DESC";
        try (PreparedStatement ps = conn.prepareStatement(exactSql)) {
            ps.setString(1, maNganh);
            ps.setString(2, nienKhoa);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("MaCTK");
                }
            }
        }
        String fallbackSql = "SELECT TOP (1) MaCTK FROM dbo.CHUONG_TRINH_KHUNG "
                + "WHERE MaNganh = ? "
                + "ORDER BY CASE WHEN TrangThai = N'Đang áp dụng' THEN 0 ELSE 1 END, NienKhoaApDung DESC, MaCTK DESC";
        try (PreparedStatement ps = conn.prepareStatement(fallbackSql)) {
            ps.setString(1, maNganh);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("MaCTK") : null;
            }
        }
    }

    public boolean curriculumExists(Connection conn, String maCTK) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.CHUONG_TRINH_KHUNG WHERE MaCTK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCTK);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean cccdExists(Connection conn, String soCCCD, String excludeMaSV) throws SQLException {
        String sql = excludeMaSV == null
                ? "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE SoCCCD = ?"
                : "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE SoCCCD = ? AND MaSV <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, soCCCD);
            if (excludeMaSV != null) {
                ps.setString(2, excludeMaSV);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insertStudentWithPendingAccount(Connection conn, String maSV, String maLopHC, String maCTK,
                                                String hoTen, LocalDate ngaySinh, String gioiTinh,
                                                String soCCCD, String emailTruong, String dienThoai,
                                                String noiSinh, String danToc, String tonGiao, String quocTich,
                                                String diaChiThuongTru, String diaChiTamTru, String anhTheGuid)
            throws SQLException {
        // Pending account awaiting IT bulk provisioning (API-009)
        String sqlTk = "INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK) "
                + "VALUES (?, NULL, ?, 0, 0, N'Đã vô hiệu hóa')";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, maSV);
            ps.setString(2, emailTruong);
            ps.executeUpdate();
        }

        String sqlSv = "INSERT INTO dbo.SINH_VIEN "
                + "(MaSV, MaLopHC, MaCTK, HoTen, NgaySinh, GioiTinh, SoCCCD, EmailTruong, DienThoai, "
                + "NoiSinh, DanToc, TonGiao, QuocTich, DiaChiThuongTru, DiaChiTamTru, AnhThe_GUID, "
                + "TinChiTichLuy, CPA_ToanKhoa, TongNgayCTXH, SoLanCanhBaoLuyKe, CoCanhBaoKyTruoc, CoDatTienTN, TrangThaiHocVu) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 0.00, 0.0, 0, 0, 0, N'Đang học')";
        try (PreparedStatement ps = conn.prepareStatement(sqlSv)) {
            ps.setString(1, maSV);
            ps.setString(2, maLopHC);
            ps.setString(3, maCTK);
            ps.setNString(4, hoTen);
            ps.setDate(5, Date.valueOf(ngaySinh));
            setNullableNString(ps, 6, gioiTinh);
            ps.setString(7, soCCCD);
            ps.setString(8, emailTruong);
            setNullableString(ps, 9, dienThoai);
            setNullableNString(ps, 10, noiSinh);
            setNullableNString(ps, 11, danToc);
            setNullableNString(ps, 12, tonGiao);
            setNullableNString(ps, 13, (quocTich == null || quocTich.isBlank()) ? "Việt Nam" : quocTich);
            setNullableNString(ps, 14, diaChiThuongTru);
            setNullableNString(ps, 15, diaChiTamTru);
            setNullableString(ps, 16, anhTheGuid);
            ps.executeUpdate();
        }
    }

    public void updateStudent(Connection conn, String maSV, String maLopHC, String hoTen, LocalDate ngaySinh,
                              String gioiTinh, String soCCCD, String emailTruong, String dienThoai,
                              String noiSinh, String danToc, String tonGiao, String quocTich,
                              String diaChiThuongTru, String diaChiTamTru, String anhTheGuid) throws SQLException {
        String sqlSv = "UPDATE dbo.SINH_VIEN SET "
                + "MaLopHC = ?, HoTen = ?, NgaySinh = ?, GioiTinh = ?, SoCCCD = ?, EmailTruong = ?, "
                + "DienThoai = ?, NoiSinh = ?, DanToc = ?, TonGiao = ?, QuocTich = ?, "
                + "DiaChiThuongTru = ?, DiaChiTamTru = ?, AnhThe_GUID = ? "
                + "WHERE MaSV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlSv)) {
            ps.setString(1, maLopHC);
            ps.setNString(2, hoTen);
            ps.setDate(3, Date.valueOf(ngaySinh));
            setNullableNString(ps, 4, gioiTinh);
            ps.setString(5, soCCCD);
            ps.setString(6, emailTruong);
            setNullableString(ps, 7, dienThoai);
            setNullableNString(ps, 8, noiSinh);
            setNullableNString(ps, 9, danToc);
            setNullableNString(ps, 10, tonGiao);
            setNullableNString(ps, 11, quocTich);
            setNullableNString(ps, 12, diaChiThuongTru);
            setNullableNString(ps, 13, diaChiTamTru);
            setNullableString(ps, 14, anhTheGuid);
            ps.setString(15, maSV);
            ps.executeUpdate();
        }

        String sqlTk = "UPDATE dbo.TAI_KHOAN SET EmailTruong = ? WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, emailTruong);
            ps.setString(2, maSV);
            ps.executeUpdate();
        }
    }

    // ==================== Advisor Queries (UC-10 | API-027, API-028) ====================

    public List<Map<String, Object>> listAdvisorClasses(String maCVHT) throws SQLException {
        String sql = "SELECT lhc.MaLopHC, lhc.TenLopHC, lhc.MaNganh, lhc.NienKhoa, lhc.MaCVHT, "
                + "lhc.NgayHieuLucCVHT, lhc.TrangThai, ng.TenNganh, ng.MaKhoa, k.TenKhoa, "
                + "COUNT(sv.MaSV) AS SiSo, "
                + "SUM(CASE WHEN sv.TrangThaiHocVu = N'Cảnh báo học vụ' THEN 1 ELSE 0 END) AS SoCanhBao, "
                + "SUM(CASE WHEN sv.CoDatTienTN = 1 THEN 1 ELSE 0 END) AS SoDatTienTN, "
                + "(SELECT COUNT(*) FROM dbo.PHIEU_DIEM_REN_LUYEN drl "
                + " INNER JOIN dbo.SINH_VIEN sv2 ON sv2.MaSV = drl.MaSV "
                + " WHERE sv2.MaLopHC = lhc.MaLopHC AND drl.TrangThaiDRL = N'Chờ CVHT duyệt') AS SoPhieuDRLChoDuyet "
                + "FROM dbo.LOP_HANH_CHINH lhc "
                + "INNER JOIN dbo.NGANH ng ON ng.MaNganh = lhc.MaNganh "
                + "INNER JOIN dbo.KHOA k ON k.MaKhoa = ng.MaKhoa "
                + "LEFT JOIN dbo.SINH_VIEN sv ON sv.MaLopHC = lhc.MaLopHC "
                + "WHERE lhc.MaCVHT = ? "
                + "GROUP BY lhc.MaLopHC, lhc.TenLopHC, lhc.MaNganh, lhc.NienKhoa, lhc.MaCVHT, "
                + "lhc.NgayHieuLucCVHT, lhc.TrangThai, ng.TenNganh, ng.MaKhoa, k.TenKhoa "
                + "ORDER BY lhc.NienKhoa DESC, lhc.MaLopHC ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCVHT);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maLopHC", rs.getString("MaLopHC"));
                    m.put("tenLopHC", rs.getNString("TenLopHC"));
                    m.put("maNganh", rs.getString("MaNganh"));
                    m.put("tenNganh", rs.getNString("TenNganh"));
                    m.put("maKhoa", rs.getString("MaKhoa"));
                    m.put("tenKhoa", rs.getNString("TenKhoa"));
                    m.put("nienKhoa", rs.getString("NienKhoa"));
                    m.put("maCVHT", rs.getString("MaCVHT"));
                    m.put("ngayHieuLucCVHT", TimeUtil.formatDate(rs.getDate("NgayHieuLucCVHT")));
                    m.put("trangThai", rs.getNString("TrangThai"));
                    m.put("siSo", rs.getInt("SiSo"));
                    m.put("soCanhBao", rs.getInt("SoCanhBao"));
                    m.put("soDatTienTN", rs.getInt("SoDatTienTN"));
                    m.put("soPhieuDRLChoDuyet", rs.getInt("SoPhieuDRLChoDuyet"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public Map<String, Object> findAdminClassHeader(String maLopHC) throws SQLException {
        String sql = "SELECT lhc.MaLopHC, lhc.TenLopHC, lhc.MaNganh, lhc.NienKhoa, lhc.MaCVHT, "
                + "lhc.NgayHieuLucCVHT, lhc.TrangThai, ng.TenNganh, ng.MaKhoa, k.TenKhoa "
                + "FROM dbo.LOP_HANH_CHINH lhc "
                + "INNER JOIN dbo.NGANH ng ON ng.MaNganh = lhc.MaNganh "
                + "INNER JOIN dbo.KHOA k ON k.MaKhoa = ng.MaKhoa "
                + "WHERE lhc.MaLopHC = ?";
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLopHC);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maLopHC", rs.getString("MaLopHC"));
                m.put("tenLopHC", rs.getNString("TenLopHC"));
                m.put("maNganh", rs.getString("MaNganh"));
                m.put("tenNganh", rs.getNString("TenNganh"));
                m.put("maKhoa", rs.getString("MaKhoa"));
                m.put("tenKhoa", rs.getNString("TenKhoa"));
                m.put("nienKhoa", rs.getString("NienKhoa"));
                m.put("maCVHT", rs.getString("MaCVHT"));
                m.put("ngayHieuLucCVHT", TimeUtil.formatDate(rs.getDate("NgayHieuLucCVHT")));
                m.put("trangThai", rs.getNString("TrangThai"));
                return m;
            }
        }
    }

    public String findCurrentActiveSemesterCode(Connection conn) throws SQLException {
        String sql = "SELECT TOP (1) MaHocKy FROM dbo.NAM_HOC_HOC_KY "
                + "ORDER BY CASE WHEN TrangThaiDotDK IN (N'Mở đăng ký chính thức', N'Mở ĐK chính thức', N'Mở điều chỉnh bổ sung') THEN 0 "
                + "              WHEN TrangThaiDotDK = N'Đã khóa sổ đăng ký' THEN 1 ELSE 2 END, NgayBatDau DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString("MaHocKy") : null;
        }
    }

    public List<Map<String, Object>> listAdvisorClassStudents(String maLopHC, String trangThaiHocVu,
                                                              String keyword, String maHocKy) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String effectiveHK = (maHocKy == null || maHocKy.isBlank()) ? findCurrentActiveSemesterCode(conn) : maHocKy.trim();

            StringBuilder sql = new StringBuilder(
                    "SELECT sv.MaSV, sv.HoTen, sv.EmailTruong, sv.DienThoai, sv.MaCTK, sv.TinChiTichLuy, "
                            + "ctk.TongTinChiChuan, sv.CPA_ToanKhoa, sv.TongNgayCTXH, sv.SoLanCanhBaoLuyKe, "
                            + "sv.CoCanhBaoKyTruoc, sv.CoDatTienTN, sv.TrangThaiHocVu, "
                            + "(SELECT COUNT(*) FROM ("
                            + "    SELECT lhp.MaMonHoc "
                            + "    FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                            + "    INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                            + "    WHERE dk.MaSV = sv.MaSV AND dk.CoKhoaDiem = 1 AND dk.TrangThaiDK = N'Đã đăng ký' "
                            + "    GROUP BY lhp.MaMonHoc "
                            + "    HAVING MAX(ISNULL(dk.DiemHe4, 0.0)) < 1.0"
                            + ") failed_c) AS SoMonNo, "
                            + "ISNULL((SELECT SUM(mh.SoTinChi) "
                            + "        FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                            + "        INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                            + "        INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                            + "        WHERE dk.MaSV = sv.MaSV AND dk.TrangThaiDK = N'Đã đăng ký' AND lhp.MaHocKy = ?), 0) AS TinChiDangKyKyNay "
                            + "FROM dbo.SINH_VIEN sv "
                            + "INNER JOIN dbo.CHUONG_TRINH_KHUNG ctk ON ctk.MaCTK = sv.MaCTK "
                            + "WHERE sv.MaLopHC = ? ");
            List<Object> params = new ArrayList<>();
            params.add(effectiveHK == null ? "" : effectiveHK);
            params.add(maLopHC);

            if (trangThaiHocVu != null && !trangThaiHocVu.isBlank() && !"ALL".equalsIgnoreCase(trangThaiHocVu)) {
                sql.append(" AND sv.TrangThaiHocVu = ? ");
                params.add(trangThaiHocVu.trim());
            }
            if (keyword != null && !keyword.isBlank()) {
                sql.append(" AND (sv.MaSV LIKE ? OR sv.HoTen LIKE ?) ");
                String pat = "%" + keyword.trim() + "%";
                params.add(pat);
                params.add(pat);
            }
            sql.append(" ORDER BY sv.MaSV ASC");

            List<Map<String, Object>> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                bindParams(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        BigDecimal cpa = rs.getBigDecimal("CPA_ToanKhoa");
                        BigDecimal ctxh = rs.getBigDecimal("TongNgayCTXH");
                        m.put("maSV", rs.getString("MaSV"));
                        m.put("hoTen", rs.getNString("HoTen"));
                        m.put("emailTruong", rs.getString("EmailTruong"));
                        m.put("dienThoai", rs.getString("DienThoai"));
                        m.put("maCTK", rs.getString("MaCTK"));
                        m.put("tinChiTichLuy", rs.getInt("TinChiTichLuy"));
                        m.put("tongTinChiChuan", rs.getInt("TongTinChiChuan"));
                        m.put("cpaToanKhoa", cpa);
                        m.put("soMonNo", rs.getInt("SoMonNo"));
                        m.put("tongNgayCTXH", ctxh);
                        m.put("soLanCanhBaoLuyKe", rs.getInt("SoLanCanhBaoLuyKe"));
                        m.put("coCanhBaoKyTruoc", rs.getBoolean("CoCanhBaoKyTruoc"));
                        m.put("coDatTienTN", rs.getBoolean("CoDatTienTN"));
                        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
                        m.put("maHocKyHienTai", effectiveHK);
                        m.put("tinChiDangKyKyNay", rs.getInt("TinChiDangKyKyNay"));
                        list.add(m);
                    }
                }
            }
            return list;
        }
    }

    private static Map<String, Object> mapStudentRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        Date ngaySinhSql = rs.getDate("NgaySinh");
        LocalDate ngaySinh = ngaySinhSql == null ? null : ngaySinhSql.toLocalDate();
        Integer doTuoi = ngaySinh == null ? null : (TimeUtil.today().getYear() - ngaySinh.getYear());
        String dienThoai = rs.getString("DienThoai");
        String anhTheGuid = rs.getString("AnhThe_GUID");
        BigDecimal cpa = rs.getBigDecimal("CPA_ToanKhoa");
        BigDecimal ctxh = rs.getBigDecimal("TongNgayCTXH");

        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTen", rs.getNString("HoTen"));
        m.put("emailTruong", rs.getString("EmailTruong"));
        m.put("ngaySinh", TimeUtil.formatDate(ngaySinh));
        m.put("doTuoi", doTuoi);
        m.put("gioiTinh", rs.getNString("GioiTinh"));
        m.put("soCCCD", rs.getString("SoCCCD"));
        m.put("dienThoai", dienThoai == null ? "" : dienThoai);
        m.put("soDienThoai", dienThoai == null ? "" : dienThoai); // Portal 2 alias
        m.put("noiSinh", rs.getNString("NoiSinh"));
        m.put("danToc", rs.getNString("DanToc"));
        m.put("tonGiao", rs.getNString("TonGiao"));
        m.put("quocTich", rs.getNString("QuocTich"));
        m.put("diaChiThuongTru", rs.getNString("DiaChiThuongTru"));
        m.put("diaChiTamTru", rs.getNString("DiaChiTamTru"));
        m.put("anhTheGuid", anhTheGuid);
        m.put("anhTheUrl", anhTheGuid == null ? null : "/api/v1/files/" + anhTheGuid);
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("tenLopHC", rs.getNString("TenLopHC"));
        m.put("maCVHT", rs.getString("MaCVHT"));
        m.put("cvhtHoTen", rs.getNString("CvhtHoTen"));
        String nienKhoa = rs.getString("NienKhoa");
        m.put("nienKhoa", nienKhoa);
        m.put("nienKhoaHienThi", nienKhoa);
        m.put("maNganh", rs.getString("MaNganh"));
        m.put("tenNganh", rs.getNString("TenNganh"));
        m.put("bacHeDaoTao", rs.getNString("BacHeDaoTao"));
        m.put("kyHieuBacHe", rs.getString("KyHieuBacHe"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("tenKhoa", rs.getNString("TenKhoa"));
        m.put("maSoKhoa", rs.getString("MaSoKhoa"));
        m.put("maCTK", rs.getString("MaCTK"));
        m.put("tongTinChiChuan", rs.getInt("TongTinChiChuan"));
        m.put("tinChiTichLuy", rs.getInt("TinChiTichLuy"));
        m.put("cpaToanKhoa", cpa);
        m.put("tongNgayCTXH", ctxh);
        m.put("soLanCanhBaoLuyKe", rs.getInt("SoLanCanhBaoLuyKe"));
        m.put("coCanhBaoKyTruoc", rs.getBoolean("CoCanhBaoKyTruoc"));
        m.put("coDatTienTN", rs.getBoolean("CoDatTienTN"));
        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
        m.put("trangThaiTaiKhoan", rs.getNString("TrangThaiTaiKhoan"));
        m.put("coKhoaCongHocPhi", rs.getBoolean("CoKhoaCongHocPhi"));
        return m;
    }

    private static int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof String) {
                ps.setNString(i++, (String) p);
            } else {
                ps.setObject(i++, p);
            }
        }
        return i;
    }

    private static void setNullableString(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null || val.isBlank()) ps.setNull(idx, Types.VARCHAR);
        else ps.setString(idx, val.trim());
    }

    private static void setNullableNString(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null || val.isBlank()) ps.setNull(idx, Types.NVARCHAR);
        else ps.setNString(idx, val.trim());
    }
}
