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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Append-only DAO for dbo.AUDIT_LOG (NFR-06, UC-06, API-018).
 * Strictly SELECT and INSERT only; UPDATE and DELETE are forbidden at both API and DB levels.
 */
public class AuditLogDao {

    private static volatile AuditLogDao instance;

    public static AuditLogDao getInstance() {
        if (instance == null) {
            synchronized (AuditLogDao.class) {
                if (instance == null) {
                    instance = new AuditLogDao();
                }
            }
        }
        return instance;
    }

    public static final class AuditPage {
        private final List<Map<String, Object>> items;
        private final long totalItems;

        public AuditPage(List<Map<String, Object>> items, long totalItems) {
            this.items = items;
            this.totalItems = totalItems;
        }

        public List<Map<String, Object>> getItems() {
            return items;
        }

        public long getTotalItems() {
            return totalItems;
        }
    }

    public long insert(Connection conn, String nguoiThucHien, String nguoiPheDuyet,
                       String loaiNghiepVu, String tenBang, String maBanGhi,
                       Object duLieuCu, Object duLieuMoi, String lyDo) throws SQLException {
        String sql = "INSERT INTO dbo.AUDIT_LOG "
                + "(NguoiThucHien, NguoiPheDuyet, LoaiNghiepVu, TenBang, MaBanGhi, DuLieuCu, DuLieuMoi, LyDo, ThoiGian) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, truncate(nguoiThucHien, 20));
            if (nguoiPheDuyet == null || nguoiPheDuyet.isBlank()) {
                ps.setNull(2, Types.VARCHAR);
            } else {
                ps.setString(2, truncate(nguoiPheDuyet, 20));
            }
            ps.setNString(3, truncate(loaiNghiepVu, 50));
            ps.setString(4, truncate(tenBang, 50));
            ps.setString(5, truncate(maBanGhi, 50));
            setNullableNString(ps, 6, serializeField(duLieuCu));
            setNullableNString(ps, 7, serializeField(duLieuMoi));
            setNullableNString(ps, 8, truncate(lyDo, 500));
            ps.setTimestamp(9, TimeUtil.nowTimestamp());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    public long insertAutoCommit(String nguoiThucHien, String nguoiPheDuyet,
                                 String loaiNghiepVu, String tenBang, String maBanGhi,
                                 Object duLieuCu, Object duLieuMoi, String lyDo) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return insert(conn, nguoiThucHien, nguoiPheDuyet, loaiNghiepVu, tenBang, maBanGhi,
                    duLieuCu, duLieuMoi, lyDo);
        }
    }

    public AuditPage search(LocalDateTime fromDate, LocalDateTime toDate, String loaiNghiepVu,
                            String tenBang, String nguoiThucHien, String maBanGhi, String keyword,
                            int offset, int pageSize, String sortDir) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (fromDate != null) {
            where.append(" AND ThoiGian >= ? ");
            params.add(TimeUtil.toTimestamp(fromDate));
        }
        if (toDate != null) {
            where.append(" AND ThoiGian <= ? ");
            params.add(TimeUtil.toTimestamp(toDate));
        }
        if (loaiNghiepVu != null && !loaiNghiepVu.isBlank() && !"ALL".equalsIgnoreCase(loaiNghiepVu)) {
            where.append(" AND LoaiNghiepVu LIKE ? ");
            params.add("%" + loaiNghiepVu.trim() + "%");
        }
        if (tenBang != null && !tenBang.isBlank() && !"ALL".equalsIgnoreCase(tenBang)) {
            where.append(" AND TenBang LIKE ? ");
            params.add("%" + tenBang.trim() + "%");
        }
        if (nguoiThucHien != null && !nguoiThucHien.isBlank()) {
            where.append(" AND NguoiThucHien = ? ");
            params.add(nguoiThucHien.trim());
        }
        if (maBanGhi != null && !maBanGhi.isBlank()) {
            where.append(" AND MaBanGhi LIKE ? ");
            params.add("%" + maBanGhi.trim() + "%");
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (NguoiThucHien LIKE ? OR NguoiPheDuyet LIKE ? OR LoaiNghiepVu LIKE ? "
                    + "OR TenBang LIKE ? OR MaBanGhi LIKE ? OR DuLieuMoi LIKE ? OR LyDo LIKE ?) ");
            String pattern = "%" + keyword.trim() + "%";
            for (int i = 0; i < 7; i++) {
                params.add(pattern);
            }
        }

        String direction = "ASC".equalsIgnoreCase(sortDir) ? "ASC" : "DESC";
        String countSql = "SELECT COUNT(*) FROM dbo.AUDIT_LOG" + where;
        String dataSql = "SELECT MaLog, NguoiThucHien, NguoiPheDuyet, LoaiNghiepVu, TenBang, MaBanGhi, "
                + "DuLieuCu, DuLieuMoi, LyDo, ThoiGian "
                + "FROM dbo.AUDIT_LOG" + where
                + " ORDER BY ThoiGian " + direction + ", MaLog " + direction
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = DataSourceProvider.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                bindParams(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    total = rs.next() ? rs.getLong(1) : 0L;
                }
            }

            List<Map<String, Object>> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dataSql)) {
                int idx = bindParams(ps, params);
                ps.setInt(idx++, offset);
                ps.setInt(idx, pageSize);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapRow(rs));
                    }
                }
            }
            return new AuditPage(items, total);
        }
    }

    public List<Map<String, Object>> findByTable(String tenBang, int limit) throws SQLException {
        String sql = "SELECT TOP (?) MaLog, NguoiThucHien, NguoiPheDuyet, LoaiNghiepVu, TenBang, MaBanGhi, "
                + "DuLieuCu, DuLieuMoi, LyDo, ThoiGian "
                + "FROM dbo.AUDIT_LOG WHERE TenBang = ? ORDER BY MaLog DESC";
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            ps.setString(2, tenBang);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public boolean existsByTableAndRecord(String tenBang, String maBanGhi) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.AUDIT_LOG WHERE TenBang = ? AND MaBanGhi = ?";
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tenBang);
            ps.setString(2, maBanGhi);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static Map<String, Object> mapRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        long maLog = rs.getLong("MaLog");
        String nguoiThucHien = rs.getString("NguoiThucHien");
        String nguoiPheDuyet = rs.getString("NguoiPheDuyet");
        String loaiNghiepVu = rs.getNString("LoaiNghiepVu");
        String tenBang = rs.getString("TenBang");
        String maBanGhi = rs.getString("MaBanGhi");
        String duLieuCu = rs.getNString("DuLieuCu");
        String duLieuMoi = rs.getNString("DuLieuMoi");
        String lyDo = rs.getNString("LyDo");
        String thoiGian = TimeUtil.formatIso(rs.getTimestamp("ThoiGian"));

        m.put("maLog", maLog);
        m.put("thoiGian", thoiGian);
        m.put("nguoiThucHien", nguoiThucHien);
        m.put("nguoiPheDuyet", nguoiPheDuyet);
        m.put("loaiNghiepVu", loaiNghiepVu);
        m.put("nghiepVu", loaiNghiepVu); // Portal 2 DTO alias
        m.put("tenBang", tenBang);
        m.put("bangTacDong", tenBang);   // Portal 2 DTO alias
        m.put("maBanGhi", maBanGhi);
        m.put("duLieuCu", duLieuCu == null ? "" : duLieuCu);
        m.put("duLieuMoi", duLieuMoi == null ? "" : duLieuMoi);
        m.put("lyDo", lyDo == null ? "" : lyDo);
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

    private static String serializeField(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof String) {
            return (String) obj;
        }
        return JsonUtil.toJson(obj);
    }

    private static void setNullableNString(PreparedStatement ps, int idx, String value) throws SQLException {
        if (value == null) {
            ps.setNull(idx, Types.NVARCHAR);
        } else {
            ps.setNString(idx, value);
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
