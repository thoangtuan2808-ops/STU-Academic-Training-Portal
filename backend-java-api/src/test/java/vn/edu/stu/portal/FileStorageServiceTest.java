package vn.edu.stu.portal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.FileStorageService;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempStorageDir;

    @Test
    void testValidPdfAndRejectSpoofedPdf() {
        FileStorageService fs = new FileStorageService(tempStorageDir);

        byte[] realPdf = "%PDF-1.4\n1 0 obj <<>> endobj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        FileStorageService.StoredFile stored = fs.store("ThongBao.pdf", realPdf, FileStorageService.FileCategory.NOTIFICATION_PDF);
        assertTrue(stored.getGuidFileName().endsWith(".pdf"));
        assertNotEquals("ThongBao.pdf", stored.getGuidFileName());
        assertTrue(Files.isRegularFile(stored.getAbsolutePath()));
        assertNotNull(fs.locateExistingFile(stored.getGuidFileName()));

        // Spoofed JPEG renamed to .pdf -> must fail with ERR-FILE-001 (AC-04)
        byte[] fakePdf = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x10};
        AppException ex = assertThrows(AppException.class,
                () -> fs.store("FakeNotice.pdf", fakePdf, FileStorageService.FileCategory.NOTIFICATION_PDF));
        assertEquals(ErrorCodes.ERR_FILE_001.getCode(), ex.getCode());
        assertEquals(400, ex.getHttpStatus());
    }

    @Test
    void testFileSizeLimitAndPathTraversalGuard() {
        FileStorageService fs = new FileStorageService(tempStorageDir);

        // > 2MB avatar -> ERR-FILE-002
        byte[] oversizedJpg = new byte[2 * 1024 * 1024 + 10];
        oversizedJpg[0] = (byte) 0xFF;
        oversizedJpg[1] = (byte) 0xD8;
        oversizedJpg[2] = (byte) 0xFF;
        AppException sizeEx = assertThrows(AppException.class,
                () -> fs.store("avatar.jpg", oversizedJpg, FileStorageService.FileCategory.STUDENT_AVATAR));
        assertEquals(ErrorCodes.ERR_FILE_002.getCode(), sizeEx.getCode());

        // Path traversal blocked
        assertThrows(AppException.class, () -> fs.locateExistingFile("../../windows/win.ini"));
    }

    @Test
    void testExcelOoxmlMagicBytesAndErrorReportRoundTrip() {
        FileStorageService fs = new FileStorageService(tempStorageDir);
        List<ExcelReportUtil.ImportErrorRow> errors = List.of(
                new ExcelReportUtil.ImportErrorRow(2, "DH99900001", "D23_TH03", "ERR-VAL-002", "Sai tiền tố mã SV"),
                new ExcelReportUtil.ImportErrorRow(3, "CB_DUP", "P.ĐT", "ERR-DATA-001", "Trùng mã CBNV")
        );

        byte[] xlsxBytes = ExcelReportUtil.buildErrorReportXlsx("Test Import", errors);
        String ext = fs.validateBytes("BaoCaoDongLoi.xlsx", xlsxBytes, FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS);
        assertEquals(".xlsx", ext);

        List<ExcelReportUtil.ExcelRowData> parsed = ExcelReportUtil.readFirstSheetRows(xlsxBytes, 100);
        assertEquals(2, parsed.size());
        assertEquals("DH99900001", parsed.get(0).get(1));
        assertEquals("ERR-VAL-002", parsed.get(0).get(3));

        // Exceeding row limit (maxRows=1) -> ERR-FILE-002
        AppException rowEx = assertThrows(AppException.class,
                () -> ExcelReportUtil.readFirstSheetRows(xlsxBytes, 1));
        assertEquals(ErrorCodes.ERR_FILE_002.getCode(), rowEx.getCode());
    }
}
