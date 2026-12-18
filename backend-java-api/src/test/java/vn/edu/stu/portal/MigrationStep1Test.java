package vn.edu.stu.portal;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.dao.MigrationDao;
import vn.edu.stu.portal.service.MigrationService;
import vn.edu.stu.portal.service.MigrationService.Step1CurriculumRow;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for upgraded Migration Step 1 (14-column Excel import, backward compatibility,
 * validation constraints, and idempotent DAO upsert on MON_HOC & CT_CHUONG_TRINH_KHUNG).
 */
class MigrationStep1Test {

    // ==================== 1. Valid 14-column Parsing ====================

    @Test
    void testParseValid14Columns_PracticalElectiveCustomWeights() {
        ExcelReportUtil.ExcelRowData row = rowOf(
                "ctk_cntt_k23", "cntt", "D23", "cs410", "3",
                "An toàn & Bảo mật Ứng dụng Web",
                "7", "Tự chọn", "30", "15", "1.25", "30-0-70", "0", "1"
        );

        Step1CurriculumRow parsed = MigrationService.parseStep1Row(row, "D24");

        assertEquals("CTK_CNTT_K23", parsed.getMaCTK());
        assertEquals("CNTT", parsed.getMaNganh());
        assertEquals("D23", parsed.getNienKhoa());
        assertEquals("CS410", parsed.getMaMonHoc());
        assertEquals(3, parsed.getSoTinChi());
        assertEquals("An toàn & Bảo mật Ứng dụng Web", parsed.getTenMonHoc());
        assertEquals(7, parsed.getHocKyDuKien());
        assertEquals("Tự chọn", parsed.getLoaiHocPhan());
        assertEquals(30, parsed.getSoTietLT());
        assertEquals(15, parsed.getSoTietTH());
        assertEquals(new BigDecimal("1.25"), parsed.getHeSoHocPhi());
        assertEquals("30-0-70", parsed.getTyTrongQtGkCk());
        assertFalse(parsed.isCoTienQuyetKL());
        assertTrue(parsed.isCoMonThayTheTN());
    }

    @Test
    void testParseValid14Columns_CommaDecimalAndCaseWhitespaceNormalization() {
        // Project/Internship fee multiplier 1,35 (comma decimal), extra spaces & uppercase LoaiHocPhan, boolean true/false
        ExcelReportUtil.ExcelRowData projectRow = rowOf(
                "CTK_CNTT_K23", "CNTT", "D23", "CS450", "4",
                "Đồ án Chuyên ngành",
                "7", "  TỰ   CHỌN  ", "0", "60", "1,35", "20-30-50", "true", "false"
        );
        Step1CurriculumRow p1 = MigrationService.parseStep1Row(projectRow, "D23");
        assertEquals("Tự chọn", p1.getLoaiHocPhan());
        assertEquals(0, p1.getSoTietLT());
        assertEquals(60, p1.getSoTietTH());
        assertEquals(new BigDecimal("1.35"), p1.getHeSoHocPhi());
        assertTrue(p1.isCoTienQuyetKL());
        assertFalse(p1.isCoMonThayTheTN());

        // Thesis fee multiplier 1.50, blank SoTietLT + non-blank SoTietTH, lowercase "bắt buộc"
        ExcelReportUtil.ExcelRowData thesisRow = rowOf(
                "CTK_CNTT_K23", "CNTT", "D23", "CS499", "10",
                "Khóa luận Tốt nghiệp",
                "12", "bắt   buộc", "", "150", "1.50", "30-30-40", "FALSE", "TRUE"
        );
        Step1CurriculumRow p2 = MigrationService.parseStep1Row(thesisRow, "D23");
        assertEquals(12, p2.getHocKyDuKien());
        assertEquals("Bắt buộc", p2.getLoaiHocPhan());
        assertEquals(0, p2.getSoTietLT());
        assertEquals(150, p2.getSoTietTH());
        assertEquals(new BigDecimal("1.50"), p2.getHeSoHocPhi());
        assertEquals("30-30-40", p2.getTyTrongQtGkCk());
        assertFalse(p2.isCoTienQuyetKL());
        assertTrue(p2.isCoMonThayTheTN());
    }

    @Test
    void testEndToEndXlsxReadAndParse14ColumnsAnd6Columns() throws Exception {
        byte[] xlsxBytes = buildXlsxBytes(
                new String[]{
                        "MaCTK", "MaNganh", "NienKhoa", "MaMonHoc", "SoTinChi", "TenMonHoc",
                        "HocKyDuKien", "LoaiHocPhan", "SoTietLT", "SoTietTH", "HeSoHocPhi",
                        "TyTrongQT_GK_CK", "CoTienQuyetKL", "CoMonThayTheTN"
                },
                List.of(
                        new String[]{"CTK_CNTT_K23", "CNTT", "D23", "CS410", "3", "An toàn Web", "7", "Tự chọn", "30", "15", "1.25", "30-0-70", "0", "1"},
                        new String[]{"CTK_CNTT_K23", "CNTT", "", "CS101", "3", "Nhập môn Lập trình"}
                )
        );

        List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(xlsxBytes, 100);
        assertEquals(2, rows.size());

        Step1CurriculumRow r1 = MigrationService.parseStep1Row(rows.get(0), "D23");
        assertEquals("CS410", r1.getMaMonHoc());
        assertEquals(new BigDecimal("1.25"), r1.getHeSoHocPhi());
        assertEquals("Tự chọn", r1.getLoaiHocPhan());
        assertEquals("30-0-70", r1.getTyTrongQtGkCk());
        assertTrue(r1.isCoMonThayTheTN());

        Step1CurriculumRow r2 = MigrationService.parseStep1Row(rows.get(1), "D25");
        assertEquals("CS101", r2.getMaMonHoc());
        assertEquals("D25", r2.getNienKhoa());
        assertEquals(1, r2.getHocKyDuKien());
        assertEquals("Bắt buộc", r2.getLoaiHocPhan());
        assertEquals(45, r2.getSoTietLT());
        assertEquals(0, r2.getSoTietTH());
        assertEquals(new BigDecimal("1.00"), r2.getHeSoHocPhi());
        assertEquals("20-30-50", r2.getTyTrongQtGkCk());
        assertFalse(r2.isCoTienQuyetKL());
        assertFalse(r2.isCoMonThayTheTN());
    }

    // ==================== 2. Backward Compatibility (6-column legacy & blank extended cols) ====================

    @Test
    void testBackwardCompatibility_Legacy6ColumnsOnly() {
        ExcelReportUtil.ExcelRowData legacy6 = rowOf(
                "CTK_CNTT_K23", "CNTT", "D23", "CS301", "4", "Phân tích Thiết kế HTTT"
        );

        Step1CurriculumRow parsed = MigrationService.parseStep1Row(legacy6, "D24");

        assertEquals("CTK_CNTT_K23", parsed.getMaCTK());
        assertEquals("CNTT", parsed.getMaNganh());
        assertEquals("D23", parsed.getNienKhoa());
        assertEquals("CS301", parsed.getMaMonHoc());
        assertEquals(4, parsed.getSoTinChi());
        assertEquals("Phân tích Thiết kế HTTT", parsed.getTenMonHoc());
        assertEquals(1, parsed.getHocKyDuKien());
        assertEquals("Bắt buộc", parsed.getLoaiHocPhan());
        assertEquals(60, parsed.getSoTietLT());
        assertEquals(0, parsed.getSoTietTH());
        assertEquals(new BigDecimal("1.00"), parsed.getHeSoHocPhi());
        assertEquals("20-30-50", parsed.getTyTrongQtGkCk());
        assertFalse(parsed.isCoTienQuyetKL());
        assertFalse(parsed.isCoMonThayTheTN());
    }

    @Test
    void testBackwardCompatibility_EmptyOptionalColumnsUseValidDefaults() {
        ExcelReportUtil.ExcelRowData minimal = rowOf(
                "CTK_CNTT_K23", "CNTT", "", "CS101", "", "",
                "", "", "", "", "", "", "", ""
        );

        Step1CurriculumRow parsedWithFallback = MigrationService.parseStep1Row(minimal, "D26");
        assertEquals("D26", parsedWithFallback.getNienKhoa());
        assertEquals(3, parsedWithFallback.getSoTinChi());
        assertEquals("", parsedWithFallback.getTenMonHoc());
        assertEquals(1, parsedWithFallback.getHocKyDuKien());
        assertEquals("Bắt buộc", parsedWithFallback.getLoaiHocPhan());
        assertEquals(45, parsedWithFallback.getSoTietLT());
        assertEquals(0, parsedWithFallback.getSoTietTH());
        assertEquals(new BigDecimal("1.00"), parsedWithFallback.getHeSoHocPhi());
        assertEquals("20-30-50", parsedWithFallback.getTyTrongQtGkCk());
        assertFalse(parsedWithFallback.isCoTienQuyetKL());
        assertFalse(parsedWithFallback.isCoMonThayTheTN());

        Step1CurriculumRow parsedDefaultNienKhoa = MigrationService.parseStep1Row(minimal, null);
        assertEquals("D23", parsedDefaultNienKhoa.getNienKhoa());
    }

    // ==================== 3. Validation Rejections ====================

    @Test
    void testRejectInvalidSoTinChi() {
        for (String badCredits : List.of("0", "-2", "3.5", "abc")) {
            ExcelReportUtil.ExcelRowData row = rowOf("CTK_CNTT_K23", "CNTT", "D23", "CS301", badCredits, "Môn mẫu");
            AppException ex = assertThrows(AppException.class,
                    () -> MigrationService.parseStep1Row(row, "D23"),
                    "Expected ERR-VAL-001 for SoTinChi=" + badCredits);
            assertEquals(400, ex.getHttpStatus());
            assertEquals(ErrorCodes.ERR_VAL_001.getCode(), ex.getCode());
        }
    }

    @Test
    void testRejectInvalidHeSoHocPhi() {
        for (String badFactor : List.of("0.99", "0,95", "0", "-1.25", "10.00", "xyz")) {
            ExcelReportUtil.ExcelRowData row = rowOf(
                    "CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn mẫu",
                    "5", "Bắt buộc", "30", "15", badFactor, "20-30-50", "0", "0"
            );
            AppException ex = assertThrows(AppException.class,
                    () -> MigrationService.parseStep1Row(row, "D23"),
                    "Expected ERR-VAL-001 for HeSoHocPhi=" + badFactor);
            assertEquals(400, ex.getHttpStatus());
            assertEquals(ErrorCodes.ERR_VAL_001.getCode(), ex.getCode());
        }
    }

    @Test
    void testRejectInvalidTyTrongSumNot100() {
        for (String badWeights : List.of("20-30-40", "30-30-50", "-10-60-50", "50-50", "abc")) {
            ExcelReportUtil.ExcelRowData row = rowOf(
                    "CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn mẫu",
                    "5", "Bắt buộc", "30", "15", "1.00", badWeights, "0", "0"
            );
            AppException ex = assertThrows(AppException.class,
                    () -> MigrationService.parseStep1Row(row, "D23"),
                    "Expected 422 ERR-PLAN-004 for TyTrongQT_GK_CK=" + badWeights);
            assertEquals(422, ex.getHttpStatus());
            assertEquals(ErrorCodes.ERR_PLAN_004.getCode(), ex.getCode());
        }
    }

    @Test
    void testRejectInvalidLoaiHocPhan() {
        for (String badType : List.of("Chuyên ngành", "Bat buoc", "Tu chon", "Môn đại cương")) {
            ExcelReportUtil.ExcelRowData row = rowOf(
                    "CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn mẫu",
                    "5", badType, "30", "15", "1.00", "20-30-50", "0", "0"
            );
            AppException ex = assertThrows(AppException.class,
                    () -> MigrationService.parseStep1Row(row, "D23"),
                    "Expected ERR-VAL-001 for LoaiHocPhan=" + badType);
            assertEquals(400, ex.getHttpStatus());
            assertEquals(ErrorCodes.ERR_VAL_001.getCode(), ex.getCode());
        }
    }

    @Test
    void testRejectInvalidHocKySoTietAndBooleanFlags() {
        // HocKyDuKien out of [1..12]
        for (String badHk : List.of("0", "13", "-1", "HK1")) {
            ExcelReportUtil.ExcelRowData row = rowOf("CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn", badHk);
            AppException ex = assertThrows(AppException.class, () -> MigrationService.parseStep1Row(row, "D23"));
            assertEquals(400, ex.getHttpStatus());
            assertEquals(ErrorCodes.ERR_VAL_001.getCode(), ex.getCode());
        }

        // SoTietLT + SoTietTH == 0 or negative
        ExcelReportUtil.ExcelRowData bothZero = rowOf("CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn", "1", "Bắt buộc", "0", "0");
        AppException exZero = assertThrows(AppException.class, () -> MigrationService.parseStep1Row(bothZero, "D23"));
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), exZero.getCode());

        ExcelReportUtil.ExcelRowData negLt = rowOf("CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn", "1", "Bắt buộc", "-15", "30");
        AppException exNeg = assertThrows(AppException.class, () -> MigrationService.parseStep1Row(negLt, "D23"));
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), exNeg.getCode());

        // Invalid boolean flag
        ExcelReportUtil.ExcelRowData badFlag = rowOf("CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Môn", "1", "Bắt buộc", "30", "15", "1.00", "20-30-50", "2", "0");
        AppException exFlag = assertThrows(AppException.class, () -> MigrationService.parseStep1Row(badFlag, "D23"));
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), exFlag.getCode());
    }

    // ==================== 4. DAO Idempotent Upsert Verification ====================

    @Test
    void testDaoUpsertInsertAndUpdatePathsAndLegacyOverload() throws Exception {
        // Case A: Fresh INSERT path (CTK, MON_HOC, CT_CTK do not exist)
        RecordedJdbc insertJdbc = new RecordedJdbc(false, false, false);
        MigrationDao.getInstance().upsertStep1CurriculumItem(
                insertJdbc.connection(), "CTK_CNTT_K23", "CNTT", "D23",
                "CS410", 3, "An toàn Web", 7, "Tự chọn",
                30, 15, new BigDecimal("1.25"), "30-0-70", false, true
        );
        RecordedStatement insMh = insertJdbc.findExecuted("INSERT INTO dbo.MON_HOC");
        assertNotNull(insMh, "Must INSERT into MON_HOC when missing");
        assertEquals("CS410", insMh.params.get(1));
        assertEquals("CNTT", insMh.params.get(2));
        assertEquals("An toàn Web", insMh.params.get(3));
        assertEquals(3, insMh.params.get(4));
        assertEquals(30, insMh.params.get(5));
        assertEquals(15, insMh.params.get(6));
        assertEquals(new BigDecimal("1.25"), insMh.params.get(7));
        assertEquals("30-0-70", insMh.params.get(8));

        RecordedStatement insCt = insertJdbc.findExecuted("INSERT INTO dbo.CT_CHUONG_TRINH_KHUNG");
        assertNotNull(insCt, "Must INSERT into CT_CHUONG_TRINH_KHUNG when missing");
        assertEquals("CTK_CNTT_K23", insCt.params.get(1));
        assertEquals("CS410", insCt.params.get(2));
        assertEquals(7, insCt.params.get(3));
        assertEquals("Tự chọn", insCt.params.get(4));
        assertEquals(Boolean.FALSE, insCt.params.get(5));
        assertEquals(Boolean.TRUE, insCt.params.get(6));

        // Case B: Idempotent UPDATE path with non-blank TenMonHoc
        RecordedJdbc updateWithName = new RecordedJdbc(true, true, true);
        MigrationDao.getInstance().upsertStep1CurriculumItem(
                updateWithName.connection(), "CTK_CNTT_K23", "CNTT", "D23",
                "CS410", 4, "An toàn Web Nâng cao", 8, "Tự chọn",
                45, 15, new BigDecimal("1.35"), "30-0-70", true, true
        );
        RecordedStatement updMh = updateWithName.findExecuted("UPDATE dbo.MON_HOC SET TenMonHoc = ?");
        assertNotNull(updMh, "Must UPDATE MON_HOC including TenMonHoc when non-blank");
        assertEquals("An toàn Web Nâng cao", updMh.params.get(1));
        assertEquals(4, updMh.params.get(2));
        assertEquals(45, updMh.params.get(3));
        assertEquals(15, updMh.params.get(4));
        assertEquals(new BigDecimal("1.35"), updMh.params.get(5));
        assertEquals("30-0-70", updMh.params.get(6));
        assertEquals("CS410", updMh.params.get(7));

        RecordedStatement updCt = updateWithName.findExecuted("UPDATE dbo.CT_CHUONG_TRINH_KHUNG");
        assertNotNull(updCt, "Must UPDATE CT_CHUONG_TRINH_KHUNG when already exists");
        assertEquals(8, updCt.params.get(1));
        assertEquals("Tự chọn", updCt.params.get(2));
        assertEquals(Boolean.TRUE, updCt.params.get(3));
        assertEquals(Boolean.TRUE, updCt.params.get(4));
        assertEquals("CTK_CNTT_K23", updCt.params.get(5));
        assertEquals("CS410", updCt.params.get(6));

        // Case C: Idempotent UPDATE path with blank TenMonHoc preserves existing TenMonHoc
        RecordedJdbc updateNoName = new RecordedJdbc(true, true, true);
        MigrationDao.getInstance().upsertStep1CurriculumItem(
                updateNoName.connection(), "CTK_CNTT_K23", "CNTT", "D23",
                "CS410", 3, "", 6, "Bắt buộc",
                30, 15, new BigDecimal("1.50"), "20-30-50", false, false
        );
        RecordedStatement updMhNoName = updateNoName.findExecuted("UPDATE dbo.MON_HOC SET SoTinChi = ?");
        assertNotNull(updMhNoName, "Must UPDATE MON_HOC without overwriting TenMonHoc when TenMonHoc is blank");
        assertFalse(updMhNoName.sql.contains("TenMonHoc"));
        assertEquals(new BigDecimal("1.50"), updMhNoName.params.get(4));

        // Case D: Legacy 6-parameter overload delegates with defaults
        RecordedJdbc legacyJdbc = new RecordedJdbc(false, false, false);
        MigrationDao.getInstance().upsertStep1CurriculumItem(
                legacyJdbc.connection(), "CTK_CNTT_K23", "CNTT", "D23", "CS101", 3, "Nhập môn Lập trình"
        );
        RecordedStatement legacyInsMh = legacyJdbc.findExecuted("INSERT INTO dbo.MON_HOC");
        assertNotNull(legacyInsMh);
        assertEquals(45, legacyInsMh.params.get(5));
        assertEquals(0, legacyInsMh.params.get(6));
        assertEquals(new BigDecimal("1.00"), legacyInsMh.params.get(7));
        assertEquals("20-30-50", legacyInsMh.params.get(8));
    }

    // ==================== Helpers ====================

    private static ExcelReportUtil.ExcelRowData rowOf(String... cols) {
        return new ExcelReportUtil.ExcelRowData(2, Arrays.asList(cols));
    }

    private static byte[] buildXlsxBytes(String[] headers, List<String[]> rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("B1_DanhMuc_CTK");
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) {
                headerRow.createCell(c).setCellValue(headers[c]);
            }
            for (int r = 0; r < rows.size(); r++) {
                Row dataRow = sheet.createRow(r + 1);
                String[] vals = rows.get(r);
                for (int c = 0; c < vals.length; c++) {
                    dataRow.createCell(c).setCellValue(vals[c]);
                }
            }
            wb.write(baos);
            return baos.toByteArray();
        }
    }

    private static final class RecordedStatement {
        final String sql;
        final Map<Integer, Object> params = new LinkedHashMap<>();
        boolean executedUpdate;

        RecordedStatement(String sql) {
            this.sql = sql;
        }
    }

    private static final class RecordedJdbc {
        private final boolean ctkExists;
        private final boolean monHocExists;
        private final boolean ctCtkExists;
        private final List<RecordedStatement> statements = new ArrayList<>();

        RecordedJdbc(boolean ctkExists, boolean monHocExists, boolean ctCtkExists) {
            this.ctkExists = ctkExists;
            this.monHocExists = monHocExists;
            this.ctCtkExists = ctCtkExists;
        }

        RecordedStatement findExecuted(String sqlPrefix) {
            for (RecordedStatement st : statements) {
                if (st.executedUpdate && st.sql.startsWith(sqlPrefix)) {
                    return st;
                }
            }
            return null;
        }

        Connection connection() {
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> {
                        if ("prepareStatement".equals(method.getName())) {
                            String sql = (String) args[0];
                            RecordedStatement rec = new RecordedStatement(sql);
                            statements.add(rec);
                            return createPreparedStatement(rec);
                        }
                        if ("close".equals(method.getName())) {
                            return null;
                        }
                        return defaultValue(method.getReturnType());
                    }
            );
        }

        private PreparedStatement createPreparedStatement(RecordedStatement rec) {
            return (PreparedStatement) Proxy.newProxyInstance(
                    PreparedStatement.class.getClassLoader(),
                    new Class<?>[]{PreparedStatement.class},
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if (name.startsWith("set") && args != null && args.length >= 2 && args[0] instanceof Integer) {
                            rec.params.put((Integer) args[0], args[1]);
                            return null;
                        }
                        if ("executeUpdate".equals(name)) {
                            rec.executedUpdate = true;
                            return 1;
                        }
                        if ("executeQuery".equals(name)) {
                            return createResultSet(rec.sql);
                        }
                        if ("close".equals(name)) {
                            return null;
                        }
                        return defaultValue(method.getReturnType());
                    }
            );
        }

        private ResultSet createResultSet(String sql) {
            final boolean hasRow;
            final String maKhoaVal;
            if (sql.contains("FROM dbo.NGANH")) {
                hasRow = true;
                maKhoaVal = "CNTT";
            } else if (sql.contains("FROM dbo.CHUONG_TRINH_KHUNG")) {
                hasRow = ctkExists;
                maKhoaVal = null;
            } else if (sql.contains("FROM dbo.MON_HOC")) {
                hasRow = monHocExists;
                maKhoaVal = null;
            } else if (sql.contains("FROM dbo.CT_CHUONG_TRINH_KHUNG")) {
                hasRow = ctCtkExists;
                maKhoaVal = null;
            } else {
                hasRow = false;
                maKhoaVal = null;
            }
            final boolean[] consumed = {false};
            return (ResultSet) Proxy.newProxyInstance(
                    ResultSet.class.getClassLoader(),
                    new Class<?>[]{ResultSet.class},
                    (proxy, method, args) -> {
                        if ("next".equals(method.getName())) {
                            if (hasRow && !consumed[0]) {
                                consumed[0] = true;
                                return true;
                            }
                            return false;
                        }
                        if ("getString".equals(method.getName())) {
                            return maKhoaVal;
                        }
                        if ("close".equals(method.getName())) {
                            return null;
                        }
                        return defaultValue(method.getReturnType());
                    }
            );
        }

        private static Object defaultValue(Class<?> type) {
            if (type == boolean.class) return false;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            return null;
        }
    }
}
