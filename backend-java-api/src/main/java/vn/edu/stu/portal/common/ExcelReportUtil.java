package vn.edu.stu.portal.common;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Apache POI helper for reading OOXML (.xlsx) imports (enforcing VAL-11 row limits)
 * and generating BaoCaoDongLoi.xlsx for Partial Commit operations.
 */
public final class ExcelReportUtil {

    public static final class ImportErrorRow {
        private final int rowNumber;
        private final String identifier;
        private final String context;
        private final String errorCode;
        private final String reason;

        public ImportErrorRow(int rowNumber, String identifier, String context, String errorCode, String reason) {
            this.rowNumber = rowNumber;
            this.identifier = identifier == null ? "" : identifier;
            this.context = context == null ? "" : context;
            this.errorCode = errorCode == null ? ErrorCodes.ERR_VAL_001.getCode() : errorCode;
            this.reason = reason == null ? "" : reason;
        }

        public int getRowNumber() {
            return rowNumber;
        }

        public String getIdentifier() {
            return identifier;
        }

        public String getContext() {
            return context;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public String getReason() {
            return reason;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("rowNumber", rowNumber);
            map.put("identifier", identifier);
            map.put("maSV", identifier);
            map.put("maLopHC", context);
            map.put("context", context);
            map.put("errorCode", errorCode);
            map.put("reason", reason);
            return map;
        }
    }

    public static final class ExcelRowData {
        private final int excelRowNumber; // 1-based Excel row (data usually starts at row 2)
        private final List<String> cells;

        public ExcelRowData(int excelRowNumber, List<String> cells) {
            this.excelRowNumber = excelRowNumber;
            this.cells = cells;
        }

        public int getExcelRowNumber() {
            return excelRowNumber;
        }

        public String get(int colIndex) {
            if (colIndex < 0 || colIndex >= cells.size()) {
                return "";
            }
            return cells.get(colIndex) == null ? "" : cells.get(colIndex).trim();
        }

        public int size() {
            return cells.size();
        }
    }

    private ExcelReportUtil() {
    }

    /**
     * Reads the first sheet of an .xlsx file (skipping header row 0), enforcing maxRows (VAL-11).
     */
    public static List<ExcelRowData> readFirstSheetRows(byte[] xlsxBytes, int maxRows) {
        if (!ValidationUtil.hasXlsxOoxmlSignature(xlsxBytes)) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Tệp Excel không đúng chuẩn OOXML (.xlsx).");
        }
        DataFormatter formatter = new DataFormatter();
        List<ExcelRowData> rows = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            if (wb.getNumberOfSheets() == 0) {
                return rows;
            }
            Sheet sheet = wb.getSheetAt(0);
            int lastRowNum = sheet.getLastRowNum();
            for (int r = 1; r <= lastRowNum; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                int lastCell = Math.max(0, row.getLastCellNum());
                List<String> values = new ArrayList<>(lastCell);
                boolean hasAnyNonBlank = false;
                for (int c = 0; c < lastCell; c++) {
                    Cell cell = row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    String val = cell == null ? "" : formatter.formatCellValue(cell).trim();
                    if (!val.isEmpty()) {
                        hasAnyNonBlank = true;
                    }
                    values.add(val);
                }
                if (hasAnyNonBlank) {
                    rows.add(new ExcelRowData(r + 1, values));
                    if (maxRows > 0 && rows.size() > maxRows) {
                        throw AppException.of(ErrorCodes.ERR_FILE_002,
                                "Tệp Excel vượt quá giới hạn tối đa " + maxRows + " dòng/lần nạp (VAL-11).");
                    }
                }
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw AppException.of(ErrorCodes.ERR_FILE_001,
                    "Không thể đọc nội dung tệp Excel (.xlsx): tệp bị hỏng hoặc sai định dạng.");
        }
        return rows;
    }

    /**
     * Generates a downloadable BaoCaoDongLoi.xlsx workbook listing every rejected row in Partial Commit.
     */
    public static byte[] buildErrorReportXlsx(String title, List<ImportErrorRow> errors) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("BaoCaoDongLoi");

            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row header = sheet.createRow(0);
            String[] cols = {"Dòng Excel", "Mã định danh", "Thông tin ngữ cảnh", "Mã lỗi (ERR-*)", "Chi tiết lỗi (" + title + ")"};
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
            }

            int rIdx = 1;
            for (ImportErrorRow err : errors) {
                Row row = sheet.createRow(rIdx++);
                row.createCell(0).setCellValue(err.getRowNumber());
                row.createCell(1).setCellValue(err.getIdentifier());
                row.createCell(2).setCellValue(err.getContext());
                row.createCell(3).setCellValue(err.getErrorCode());
                row.createCell(4).setCellValue(err.getReason());
            }

            for (int i = 0; i < cols.length; i++) {
                sheet.setColumnWidth(i, i == 4 ? 14000 : 5200);
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new AppException(500, "ERR-SYS-500", "Lỗi tạo tệp báo cáo dòng lỗi BaoCaoDongLoi.xlsx.");
        }
    }
}
