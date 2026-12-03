package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Lecturers (GIANG_VIEN) (UC-12 | API-031..033).
 * Strictly PreparedStatement; supports Upsert by MaGV & soft status disable (BR-03, BR-22).
 */
public class LecturerDao {

    private static volatile LecturerDao instance;

    public static LecturerDao getInstance() {
        if (instance == null) {
            synchronized (LecturerDao.class) {
                if (instance == null) {
                    instance = new LecturerDao();
                }
            }
        }
        return instance;
    }

    public static final class LecturerPage {
        private final List<Map<String, Object>> items;
        private final long totalItems;

        public LecturerPage(List<Map<String, Object>> items, long totalItems) {
            this.items = items;
            this.totalItems = totalItems;
        }

        public List<Map<String, Object>> getItems() { return items; }
        public long getTotalItems() { return totalItems; }
    }

    private static final String SELECT_LECTURER_BASE =
            "SELECT gv.MaGV, gv.MaKhoa, k.TenKhoa, gv.HoTen, gv.EmailTruong, gv.HocVi, gv.BoMon, "
                    + "gv.DienThoai, gv.TrangThaiGV, tk.MatKhauHash, tk.TrangThaiTK, "
                    + "CASE WHEN tk.MatKhauHash IS NOT NULL AND tk.TrangThaiTK = N'Đang hoạt động' THEN N'Đang hoạt động' "
                    + "     WHEN tk.MatKhauHash IS NULL AND EXISTS ("
                    + "         SELECT 1 FROM dbo.TO_TRINH_PHE_DUYET tt "
                    + "         WHERE tt.LoaiToTrinh = N'YEU_CAU_CAP_TK' "
                    + "           AND tt.TrangThai = N'Chờ IT cấp tài khoản' "
                    + "           AND (tt.MaThamChieu LIKE '%' + gv.MaGV + '%' OR tt.ChiTietDeXuat LIKE '%' + gv.MaGV + '%')"
                    + "     ) THEN N'Chờ IT cấp TK' "
                    + "     WHEN tk.MatKhauHash IS NULL THEN N'Chưa cấp TK' "
                    + "     ELSE tk.TrangThaiTK END AS TrangThaiTaiKhoan "
                    + "FROM dbo.GIANG_VIEN gv "
                    + "INNER JOIN dbo.KHOA k ON k.MaKhoa = gv.MaKhoa "
                    + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = gv.MaGV ";

    public LecturerPage listLecturers(String maKhoa, String trangThaiGV, String keyword,
                                      Integer offset, Integer pageSize, String sortDir) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (maKhoa != null && !maKhoa.isBlank() && !"ALL".equalsIgnoreCase(maKhoa)) {
            where.append(" AND gv.MaKhoa = ? ");
            params.add(maKhoa.trim());
        }
        if (trangThaiGV != null && !trangThaiGV.isBlank() && !"ALL".equalsIgnoreCase(trangThaiGV)) {
            where.append(" AND gv.TrangThaiGV = ? ");
            params.add(trangThaiGV.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (gv.MaGV LIKE ? OR gv.HoTen LIKE ? OR gv.EmailTruong LIKE ? OR gv.BoMon LIKE ?) ");
            String pat = "%" + keyword.trim() + "%";
            for (int i = 0; i < 4; i++) params.add(pat);
        }

        String dir = "DESC".equalsIgnoreCase(sortDir) ? "DESC" : "ASC";
        String countSql = "SELECT COUNT(*) FROM dbo.GIANG_VIEN gv" + where;
        StringBuilder dataSql = new StringBuilder(SELECT_LECTURER_BASE)
                .append(where)
                .append(" ORDER BY gv.MaGV ").append(dir);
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
                        items.add(mapRow(rs));
                    }
                }
            }
            return new LecturerPage(items, total);
        }
    }

    public Map<String, Object> findLecturerById(Connection conn, String maGV) throws SQLException {
        String sql = SELECT_LECTURER_BASE + " WHERE gv.MaGV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maGV);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public Map<String, Object> findLecturerById(String maGV) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return findLecturerById(conn, maGV);
        }
    }

    public void insertLecturerWithPendingAccount(Connection conn, String maGV, String maKhoa, String hoTen,
                                                 String emailTruong, String hocVi, String boMon,
                                                 String dienThoai, String trangThaiGV) throws SQLException {
        String sqlTk = "INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK) "
                + "VALUES (?, NULL, ?, 0, 0, N'Đã vô hiệu hóa')";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, maGV);
            ps.setString(2, emailTruong);
            ps.executeUpdate();
        }

        String sqlGv = "INSERT INTO dbo.GIANG_VIEN (MaGV, MaKhoa, HoTen, EmailTruong, HocVi, BoMon, DienThoai, TrangThaiGV) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sqlGv)) {
            ps.setString(1, maGV);
            ps.setString(2, maKhoa);
            ps.setNString(3, hoTen);
            ps.setString(4, emailTruong);
            ps.setNString(5, hocVi);
            setNullableNString(ps, 6, boMon);
            setNullableString(ps, 7, dienThoai);
            ps.setNString(8, trangThaiGV);
            ps.executeUpdate();
        }
    }

    public void updateLecturer(Connection conn, String maGV, String maKhoa, String hoTen, String emailTruong,
                               String hocVi, String boMon, String dienThoai, String trangThaiGV) throws SQLException {
        String sqlGv = "UPDATE dbo.GIANG_VIEN SET MaKhoa = ?, HoTen = ?, EmailTruong = ?, HocVi = ?, "
                + "BoMon = ?, DienThoai = ?, TrangThaiGV = ? WHERE MaGV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlGv)) {
            ps.setString(1, maKhoa);
            ps.setNString(2, hoTen);
            ps.setString(3, emailTruong);
            ps.setNString(4, hocVi);
            setNullableNString(ps, 5, boMon);
            setNullableString(ps, 6, dienThoai);
            ps.setNString(7, trangThaiGV);
            ps.setString(8, maGV);
            ps.executeUpdate();
        }

        String sqlTk = "UPDATE dbo.TAI_KHOAN SET EmailTruong = ? WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, emailTruong);
            ps.setString(2, maGV);
            ps.executeUpdate();
        }
    }

    public void updateLecturerStatus(Connection conn, String maGV, String trangThaiGV) throws SQLException {
        String sql = "UPDATE dbo.GIANG_VIEN SET TrangThaiGV = ? WHERE MaGV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, trangThaiGV);
            ps.setString(2, maGV);
            ps.executeUpdate();
        }
    }

    public Map<String, Object> loadLecturerSelfStats(String maGV) throws SQLException {
        Map<String, Object> stats = new LinkedHashMap<>();
        try (Connection conn = DataSourceProvider.getConnection()) {
            stats.put("soLopGiangDay", countSingle(conn,
                    "SELECT COUNT(*) FROM dbo.LOP_HOC_PHAN WHERE MaGV = ? AND TrangThaiLHP NOT IN (N'Đã hủy', N'Đã khóa điểm')", maGV));
            stats.put("soTuiChamPhach", countSingle(conn,
                    "SELECT COUNT(*) FROM dbo.TUI_BAI_THI WHERE MaGVCham = ? AND TrangThaiTui <> N'Đã ghép phách'", maGV));
            stats.put("soSinhVienHuongDanKL", countSingle(conn,
                    "SELECT COUNT(*) FROM dbo.DANG_KY_KHOA_LUAN WHERE MaGVHuongDan = ?", maGV));
            stats.put("soLopChuNhiem", countSingle(conn,
                    "SELECT COUNT(*) FROM dbo.LOP_HANH_CHINH WHERE MaCVHT = ? AND TrangThai <> N'Ngừng áp dụng'", maGV));
        }
        return stats;
    }

    private static int countSingle(Connection conn, String sql, String param) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static Map<String, Object> mapRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maGV", rs.getString("MaGV"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("tenKhoa", rs.getNString("TenKhoa"));
        m.put("hoTen", rs.getNString("HoTen"));
        m.put("emailTruong", rs.getString("EmailTruong"));
        m.put("hocVi", rs.getNString("HocVi"));
        m.put("boMon", rs.getNString("BoMon"));
        m.put("dienThoai", rs.getString("DienThoai"));
        m.put("trangThaiGV", rs.getNString("TrangThaiGV"));
        m.put("trangThaiTaiKhoan", rs.getNString("TrangThaiTaiKhoan"));
        return m;
    }

    private static int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof String) ps.setNString(i++, (String) p);
            else ps.setObject(i++, p);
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
