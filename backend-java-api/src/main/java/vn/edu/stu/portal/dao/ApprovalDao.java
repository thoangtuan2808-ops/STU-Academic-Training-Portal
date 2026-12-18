package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shared JDBC DAO for Approval Proposals (TO_TRINH_PHE_DUYET) used across UC-11, UC-24, and future UC-37/40/41/43.
 * Enforces append/status-transition workflow without hard deletion (BR-22).
 */
public class ApprovalDao {

    private static volatile ApprovalDao instance;

    public static ApprovalDao getInstance() {
        if (instance == null) {
            synchronized (ApprovalDao.class) {
                if (instance == null) {
                    instance = new ApprovalDao();
                }
            }
        }
        return instance;
    }

    public static final class ApprovalPage {
        private final List<Map<String, Object>> items;
        private final long totalItems;

        public ApprovalPage(List<Map<String, Object>> items, long totalItems) {
            this.items = items;
            this.totalItems = totalItems;
        }

        public List<Map<String, Object>> getItems() { return items; }
        public long getTotalItems() { return totalItems; }
    }

    public int insertProposal(Connection conn, String nguoiLap, String loaiToTrinh, String maThamChieu,
                              String tieuDe, String chiTietCu, String chiTietDeXuat, String lyDo,
                              String fileMinhChung, String soQuyetDinh, String trangThai) throws SQLException {
        String sql = "INSERT INTO dbo.TO_TRINH_PHE_DUYET "
                + "(NguoiLap, NguoiDuyet_TPDT, NguoiDuyet_BGH, LoaiToTrinh, MaThamChieu, TieuDe, "
                + "ChiTietCu, ChiTietDeXuat, LyDo, FileMinhChung, SoQuyetDinh, NgayLap, TrangThai) "
                + "VALUES (?, NULL, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, nguoiLap);
            ps.setNString(2, truncate(loaiToTrinh, 50));
            ps.setString(3, truncate(maThamChieu, 50));
            setNullableNString(ps, 4, truncate(tieuDe, 250));
            setNullableNString(ps, 5, truncate(chiTietCu, 500));
            setNullableNString(ps, 6, truncate(chiTietDeXuat, 500));
            setNullableNString(ps, 7, truncate(lyDo, 500));
            setNullableNString(ps, 8, truncate(fileMinhChung, 1000));
            setNullableString(ps, 9, truncate(soQuyetDinh, 50));
            ps.setTimestamp(10, TimeUtil.nowTimestamp());
            ps.setNString(11, (trangThai == null || trangThai.isBlank()) ? "Chờ Trưởng P.ĐT duyệt" : trangThai);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public Map<String, Object> findById(Connection conn, int maToTrinh) throws SQLException {
        String sql = "SELECT MaToTrinh, NguoiLap, NguoiDuyet_TPDT, NguoiDuyet_BGH, LoaiToTrinh, MaThamChieu, "
                + "TieuDe, ChiTietCu, ChiTietDeXuat, LyDo, FileMinhChung, SoQuyetDinh, "
                + "NgayLap, NgayDuyet_TPDT, NgayDuyet_BGH, TrangThai "
                + "FROM dbo.TO_TRINH_PHE_DUYET WHERE MaToTrinh = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maToTrinh);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public Map<String, Object> findById(int maToTrinh) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return findById(conn, maToTrinh);
        }
    }

    public void updateTpdtDecision(Connection conn, int maToTrinh, String nguoiDuyetTpdt, String nextTrangThai)
            throws SQLException {
        String sql = "UPDATE dbo.TO_TRINH_PHE_DUYET "
                + "SET NguoiDuyet_TPDT = ?, NgayDuyet_TPDT = ?, TrangThai = ? "
                + "WHERE MaToTrinh = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nguoiDuyetTpdt);
            ps.setTimestamp(2, TimeUtil.nowTimestamp());
            ps.setNString(3, nextTrangThai);
            ps.setInt(4, maToTrinh);
            ps.executeUpdate();
        }
    }

    public void updateBghDecision(Connection conn, int maToTrinh, String nguoiDuyetBgh,
                                  String soQuyetDinh, String nextTrangThai) throws SQLException {
        String sql = "UPDATE dbo.TO_TRINH_PHE_DUYET "
                + "SET NguoiDuyet_BGH = ?, NgayDuyet_BGH = ?, "
                + "    SoQuyetDinh = COALESCE(?, SoQuyetDinh), TrangThai = ? "
                + "WHERE MaToTrinh = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nguoiDuyetBgh);
            ps.setTimestamp(2, TimeUtil.nowTimestamp());
            setNullableString(ps, 3, truncate(soQuyetDinh, 50));
            ps.setNString(4, nextTrangThai);
            ps.setInt(5, maToTrinh);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listByCreatorAndTypes(Connection conn, String nguoiLap, List<String> loaiList)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT MaToTrinh, NguoiLap, NguoiDuyet_TPDT, NguoiDuyet_BGH, LoaiToTrinh, MaThamChieu, "
                        + "TieuDe, ChiTietCu, ChiTietDeXuat, LyDo, FileMinhChung, SoQuyetDinh, "
                        + "NgayLap, NgayDuyet_TPDT, NgayDuyet_BGH, TrangThai "
                        + "FROM dbo.TO_TRINH_PHE_DUYET WHERE NguoiLap = ? ");
        if (loaiList != null && !loaiList.isEmpty()) {
            sql.append(" AND LoaiToTrinh IN (");
            for (int i = 0; i < loaiList.size(); i++) {
                if (i > 0) sql.append(',');
                sql.append('?');
            }
            sql.append(") ");
        }
        sql.append(" ORDER BY NgayLap DESC, MaToTrinh DESC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setString(idx++, nguoiLap);
            if (loaiList != null) {
                for (String t : loaiList) ps.setNString(idx++, t);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapRow(rs));
            }
        }
        return out;
    }

    public ApprovalPage listProposals(String typeFilter, String stageFilter, String keyword,
                                      Integer offset, Integer pageSize, String sortDir) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (typeFilter != null && !typeFilter.isBlank() && !"ALL".equalsIgnoreCase(typeFilter)) {
            String t = typeFilter.trim().toUpperCase(Locale.ROOT);
            if ("STATUS_CHANGE".equals(t) || "DOI_TRANG_THAI_SV".equals(t)) {
                where.append(" AND LoaiToTrinh = N'DOI_TRANG_THAI_SV' ");
            } else if ("LHP_CANCEL".equals(t) || "CANCEL_SECTION".equals(t) || "HUY_LOP".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'Hủy lớp học phần', N'Mở lớp đặc thù', N'Hủy lớp sau chốt sổ', N'HUY_LOP', N'HUY_THIEU_SI_SO', N'MO_DAC_THU', N'HUY_SAU_CHOT_SO') ");
            } else if ("SUA_DIEM".equals(t) || "GRADE_UNLOCK".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'SUA_DIEM', N'Điều chỉnh điểm') ");
            } else if ("TOT_NGHIEP".equals(t) || "GRADUATION".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'TOT_NGHIEP', N'Quyết định Tốt nghiệp') ");
            } else if ("CHUNG_CHI_NOI_BO".equals(t) || "INTERNAL_CERT".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'CHUNG_CHI_NOI_BO', N'Cấp chứng chỉ nội bộ') ");
            } else if ("CANH_BAO_HOC_VU".equals(t) || "ACADEMIC_WARNING".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'CANH_BAO_HOC_VU', N'Cảnh báo học vụ') ");
            } else if ("BUOC_THOI_HOC".equals(t) || "DISMISSAL".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'BUOC_THOI_HOC', N'Buộc thôi học') ");
            } else if ("HOC_BONG".equals(t) || "SCHOLARSHIP".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'HOC_BONG', N'Học bổng KKHT') ");
            } else if ("TIEN_TOT_NGHIEP".equals(t) || "PRE_GRADUATION".equals(t)) {
                where.append(" AND LoaiToTrinh IN (N'TIEN_TOT_NGHIEP', N'Xét Tiền tốt nghiệp') ");
            } else {
                where.append(" AND LoaiToTrinh = ? ");
                params.add(typeFilter.trim());
            }
        }

        if (stageFilter != null && !stageFilter.isBlank() && !"ALL".equalsIgnoreCase(stageFilter)) {
            String s = stageFilter.trim();
            if ("TPDT".equalsIgnoreCase(s)) {
                where.append(" AND TrangThai = N'Chờ Trưởng P.ĐT duyệt' ");
            } else if ("BGH".equalsIgnoreCase(s)) {
                where.append(" AND TrangThai IN (N'Chờ BGH phê duyệt', N'Chờ Ban Giám hiệu phê duyệt') ");
            } else {
                where.append(" AND TrangThai = ? ");
                params.add(s);
            }
        }

        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (MaThamChieu LIKE ? OR TieuDe LIKE ? OR LyDo LIKE ? OR SoQuyetDinh LIKE ? OR NguoiLap LIKE ?) ");
            String pat = "%" + keyword.trim() + "%";
            for (int i = 0; i < 5; i++) params.add(pat);
        }

        String dir = "ASC".equalsIgnoreCase(sortDir) ? "ASC" : "DESC";
        String countSql = "SELECT COUNT(*) FROM dbo.TO_TRINH_PHE_DUYET" + where;
        StringBuilder dataSql = new StringBuilder(
                "SELECT MaToTrinh, NguoiLap, NguoiDuyet_TPDT, NguoiDuyet_BGH, LoaiToTrinh, MaThamChieu, "
                        + "TieuDe, ChiTietCu, ChiTietDeXuat, LyDo, FileMinhChung, SoQuyetDinh, "
                        + "NgayLap, NgayDuyet_TPDT, NgayDuyet_BGH, TrangThai "
                        + "FROM dbo.TO_TRINH_PHE_DUYET")
                .append(where)
                .append(" ORDER BY NgayLap ").append(dir).append(", MaToTrinh ").append(dir);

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
            return new ApprovalPage(items, total);
        }
    }

    private static Map<String, Object> mapRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        String fileRaw = rs.getNString("FileMinhChung");
        List<String> files = parseFileList(fileRaw);
        String ngayLap = TimeUtil.formatIso(rs.getTimestamp("NgayLap"));
        String maThamChieu = rs.getString("MaThamChieu");

        String chiTietDeXuatRaw = rs.getNString("ChiTietDeXuat");
        String chiTietDeXuatDisplay = chiTietDeXuatRaw;
        Map<String, Object> gradeSpec = parseGradeProposalJson(chiTietDeXuatRaw);
        if (gradeSpec != null && gradeSpec.get("loaiDiemSua") != null && gradeSpec.get("diemDeXuat") != null) {
            String loai = String.valueOf(gradeSpec.get("loaiDiemSua")).trim();
            String deXuat = String.valueOf(gradeSpec.get("diemDeXuat")).trim();
            chiTietDeXuatDisplay = loai + ": " + deXuat;
            m.put("loaiDiemSua", loai);
            m.put("diemCu", gradeSpec.get("diemCu"));
            m.put("diemDeXuat", gradeSpec.get("diemDeXuat"));
            if (gradeSpec.get("maSV") != null) m.put("maSV", gradeSpec.get("maSV"));
            if (gradeSpec.get("maLHP") != null) m.put("maLHP", gradeSpec.get("maLHP"));
        }

        m.put("maToTrinh", rs.getInt("MaToTrinh"));
        m.put("loaiToTrinh", rs.getNString("LoaiToTrinh"));
        m.put("maThamChieu", maThamChieu);
        m.put("doiTuong", maThamChieu); // Portal 2 alias
        m.put("tieuDe", rs.getNString("TieuDe"));
        m.put("chiTietCu", rs.getNString("ChiTietCu"));
        m.put("chiTietDeXuat", chiTietDeXuatDisplay);
        m.put("lyDo", rs.getNString("LyDo"));
        m.put("soQuyetDinh", rs.getString("SoQuyetDinh"));
        m.put("nguoiLap", rs.getString("NguoiLap"));
        m.put("nguoiDuyetTPDT", rs.getString("NguoiDuyet_TPDT"));
        m.put("nguoiDuyetBGH", rs.getString("NguoiDuyet_BGH"));
        m.put("fileMinhChung", fileRaw);
        m.put("minhChungFiles", files); // Portal 2 alias
        m.put("ngayLap", ngayLap);
        m.put("createdAt", ngayLap); // Portal 2 alias
        m.put("ngayDuyetTPDT", TimeUtil.formatIso(rs.getTimestamp("NgayDuyet_TPDT")));
        m.put("ngayDuyetBGH", TimeUtil.formatIso(rs.getTimestamp("NgayDuyet_BGH")));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static List<String> parseFileList(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            try {
                List<?> parsed = JsonUtil.mapper().readValue(trimmed, List.class);
                List<String> out = new ArrayList<>();
                for (Object o : parsed) {
                    if (o != null && !String.valueOf(o).isBlank()) {
                        out.add(String.valueOf(o).trim());
                    }
                }
                return out;
            } catch (Exception ignored) {
                // fall through
            }
        }
        return List.of(trimmed);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseGradeProposalJson(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (!trimmed.startsWith("{")) return null;
        try {
            return JsonUtil.mapper().readValue(trimmed, Map.class);
        } catch (Exception ignored) {
            return null;
        }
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

    private static String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
