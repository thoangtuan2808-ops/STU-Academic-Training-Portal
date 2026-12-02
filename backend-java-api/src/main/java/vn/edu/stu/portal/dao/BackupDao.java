package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JDBC DAO for SQL Server BACKUP DATABASE execution and logical snapshot collection (UC-06 | API-019).
 */
public class BackupDao {

    private static volatile BackupDao instance;

    public static BackupDao getInstance() {
        if (instance == null) {
            synchronized (BackupDao.class) {
                if (instance == null) {
                    instance = new BackupDao();
                }
            }
        }
        return instance;
    }

    /**
     * Attempts native SQL Server BACKUP DATABASE [STU_AcademicPortalDB] TO DISK = ? WITH INIT.
     * Note: Requires SQL Server backup privilege and SQL Server service write permission on target path.
     */
    public void executeNativeBackup(String targetDiskPath) throws SQLException {
        String sql = "BACKUP DATABASE [STU_AcademicPortalDB] TO DISK = ? WITH INIT, NAME = ?";
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, targetDiskPath);
            ps.setNString(2, "STU_AcademicPortalDB_Backup_" + TimeUtil.compactNow());
            ps.execute();
        }
    }

    /**
     * Collects real-time metadata & exact row counts across all 37 tables for fallback logical snapshot.
     */
    public Map<String, Object> collectLogicalSnapshotMetadata() throws SQLException {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("database", "STU_AcademicPortalDB");
        snapshot.put("capturedAt", TimeUtil.nowIso());
        snapshot.put("timezone", TimeUtil.ZONE_VN.getId());

        Map<String, Long> tableCounts = new LinkedHashMap<>();
        String sql = "SELECT t.name AS TableName, SUM(p.rows) AS RowCnt "
                + "FROM sys.tables t "
                + "INNER JOIN sys.partitions p ON t.object_id = p.object_id "
                + "WHERE p.index_id IN (0, 1) AND t.schema_id = SCHEMA_ID('dbo') "
                + "GROUP BY t.name ORDER BY t.name";

        try (Connection conn = DataSourceProvider.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tableCounts.put(rs.getString("TableName"), rs.getLong("RowCnt"));
                }
            }
            snapshot.put("totalTables", tableCounts.size());
            snapshot.put("tableRowCounts", tableCounts);

            String dbInfoSql = "SELECT collation_name, is_read_committed_snapshot_on, recovery_model_desc "
                    + "FROM sys.databases WHERE name = DB_NAME()";
            try (PreparedStatement ps = conn.prepareStatement(dbInfoSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    snapshot.put("collation", rs.getString("collation_name"));
                    snapshot.put("rcsiEnabled", rs.getBoolean("is_read_committed_snapshot_on"));
                    snapshot.put("recoveryModel", rs.getString("recovery_model_desc"));
                }
            }
        }
        return snapshot;
    }
}
