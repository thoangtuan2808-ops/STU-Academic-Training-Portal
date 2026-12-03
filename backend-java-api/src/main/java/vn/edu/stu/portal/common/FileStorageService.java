package vn.edu.stu.portal.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.config.AppConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Private File Storage service outside Tomcat webapp/ enforcing NFR-02 & SRS Table 4.5:
 * - Magic Bytes inspection (%PDF-, JPEG, PNG, OOXML .xlsx)
 * - Category-specific max file size & Excel row limits
 * - UUID/GUID renaming & strict path traversal protection
 */
public class FileStorageService {

    private static final Logger LOG = LoggerFactory.getLogger(FileStorageService.class);
    private static final long MB = 1024L * 1024L;

    public enum FileCategory {
        NOTIFICATION_PDF("notifications", 10 * MB, 0, Set.of(".pdf")),
        SYLLABUS_PDF("syllabi", 10 * MB, 0, Set.of(".pdf")),
        STUDENT_AVATAR("avatars", 2 * MB, 0, Set.of(".jpg", ".jpeg", ".png")),
        VIETQR_RECEIPT("sensitive", 5 * MB, 0, Set.of(".jpg", ".jpeg", ".png")),
        FINANCE_RECEIPT_PDF("sensitive", 10 * MB, 0, Set.of(".pdf")),
        CERTIFICATE_SCAN("sensitive", 5 * MB, 0, Set.of(".jpg", ".jpeg", ".png", ".pdf")),
        BHYT_CARD("sensitive", 5 * MB, 0, Set.of(".jpg", ".jpeg", ".png")),
        VNEID_RESIDENCE("sensitive", 5 * MB, 0, Set.of(".jpg", ".jpeg", ".png")),
        EXAM_EVIDENCE("sensitive", 5 * MB, 0, Set.of(".jpg", ".jpeg", ".png", ".pdf")),
        EXCEL_STUDENTS("imports", 10 * MB, 5000, Set.of(".xlsx")),
        EXCEL_STAFF_LECTURERS("imports", 5 * MB, 1000, Set.of(".xlsx")),
        EXCEL_DISCIPLINE("imports", 10 * MB, 5000, Set.of(".xlsx")),
        EXCEL_ACTIVITIES("imports", 5 * MB, 2000, Set.of(".xlsx")),
        EXCEL_MIGRATION("imports", 20 * MB, 20000, Set.of(".xlsx")),
        EXCEL_MIGRATION_STUDENTS("imports", 10 * MB, 5000, Set.of(".xlsx")),
        ERROR_REPORT_XLSX("reports", 20 * MB, 0, Set.of(".xlsx"));

        private final String subDir;
        private final long maxBytes;
        private final int maxRows;
        private final Set<String> allowedExtensions;

        FileCategory(String subDir, long maxBytes, int maxRows, Set<String> allowedExtensions) {
            this.subDir = subDir;
            this.maxBytes = maxBytes;
            this.maxRows = maxRows;
            this.allowedExtensions = allowedExtensions;
        }

        public String getSubDir() {
            return subDir;
        }

        public long getMaxBytes() {
            return maxBytes;
        }

        public int getMaxRows() {
            return maxRows;
        }

        public Set<String> getAllowedExtensions() {
            return allowedExtensions;
        }
    }

    public static final class StoredFile {
        private final String guidFileName;
        private final String originalFileName;
        private final long sizeBytes;
        private final String readableSize;
        private final String contentType;
        private final Path absolutePath;

        public StoredFile(String guidFileName, String originalFileName, long sizeBytes,
                          String contentType, Path absolutePath) {
            this.guidFileName = guidFileName;
            this.originalFileName = originalFileName;
            this.sizeBytes = sizeBytes;
            this.readableSize = formatSize(sizeBytes);
            this.contentType = contentType;
            this.absolutePath = absolutePath;
        }

        public String getGuidFileName() {
            return guidFileName;
        }

        public String getOriginalFileName() {
            return originalFileName;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }

        public String getReadableSize() {
            return readableSize;
        }

        public String getContentType() {
            return contentType;
        }

        public Path getAbsolutePath() {
            return absolutePath;
        }
    }

    private static volatile FileStorageService instance;
    private final Path baseDir;
    /** Tracks generated error report owners so GET /api/v1/files/{guid} can authorize report downloads. */
    private final ConcurrentHashMap<String, String> generatedReportOwners = new ConcurrentHashMap<>();

    public FileStorageService(Path baseDir) {
        this.baseDir = baseDir.toAbsolutePath().normalize();
        ensureDirectories();
    }

    public static FileStorageService getInstance() {
        if (instance == null) {
            synchronized (FileStorageService.class) {
                if (instance == null) {
                    instance = new FileStorageService(AppConfig.getInstance().getPrivateStorageDir());
                }
            }
        }
        return instance;
    }

    private void ensureDirectories() {
        try {
            Files.createDirectories(baseDir);
            for (String sub : new String[]{"notifications", "syllabi", "avatars", "sensitive", "imports", "reports", "backups"}) {
                Files.createDirectories(baseDir.resolve(sub));
            }
        } catch (IOException e) {
            LOG.error("Unable to initialize Private Storage directory at {}", baseDir, e);
        }
    }

    /**
     * Validates extension, file size (Table 4.5 SRS), and real binary Magic Bytes without persisting.
     */
    public String validateBytes(String originalFileName, byte[] content, FileCategory category) {
        if (originalFileName == null || originalFileName.isBlank() || content == null || content.length == 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng chọn tệp tải lên hợp lệ (không rỗng).");
        }
        if (content.length > category.getMaxBytes()) {
            long maxMb = Math.max(1, category.getMaxBytes() / MB);
            throw AppException.of(ErrorCodes.ERR_FILE_002,
                    "Tệp tải lên vượt quá dung lượng tối đa cho phép (" + maxMb + " MB).");
        }

        String ext = extractExtension(originalFileName);
        if (!category.getAllowedExtensions().contains(ext)) {
            throw AppException.of(ErrorCodes.ERR_FILE_001,
                    "Phần mở rộng tệp không được phép. Định dạng hợp lệ: " + category.getAllowedExtensions());
        }

        validateMagicBytesByExtension(ext, content);
        return ext;
    }

    /**
     * Validates and stores an uploaded file under a GUID filename in Private Storage.
     */
    public StoredFile store(String originalFileName, byte[] content, FileCategory category) {
        String ext = validateBytes(originalFileName, content, category);
        String guidFileName = UUID.randomUUID() + ext;
        Path targetDir = baseDir.resolve(category.getSubDir()).normalize();
        Path targetPath = targetDir.resolve(guidFileName).normalize();

        if (!targetPath.startsWith(baseDir)) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Đường dẫn lưu trữ tệp không hợp lệ.");
        }

        try {
            Files.createDirectories(targetDir);
            Files.write(targetPath, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            LOG.error("Failed to write file to Private Storage: {}", targetPath, e);
            throw new AppException(500, "ERR-SYS-500", "Không thể lưu tệp vào kho lưu trữ bảo mật.");
        }

        String cleanOriginal = sanitizeDisplayName(originalFileName);
        return new StoredFile(guidFileName, cleanOriginal, content.length, contentTypeForExtension(ext), targetPath);
    }

    /**
     * Stores a system-generated Excel error report (BaoCaoDongLoi.xlsx) in reports/ and tracks owner.
     */
    public StoredFile storeGeneratedReport(byte[] xlsxBytes, String originalLabel, String ownerAccount) {
        String guidFileName = "BaoCaoDongLoi_" + UUID.randomUUID() + ".xlsx";
        Path targetDir = baseDir.resolve("reports").normalize();
        Path targetPath = targetDir.resolve(guidFileName).normalize();
        try {
            Files.createDirectories(targetDir);
            Files.write(targetPath, xlsxBytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            if (ownerAccount != null) {
                generatedReportOwners.put(guidFileName, ownerAccount);
            }
        } catch (IOException e) {
            LOG.error("Failed to store generated Excel report", e);
            throw new AppException(500, "ERR-SYS-500", "Không thể xuất tệp báo cáo dòng lỗi.");
        }
        return new StoredFile(guidFileName, originalLabel, xlsxBytes.length,
                contentTypeForExtension(".xlsx"), targetPath);
    }

    public String getGeneratedReportOwner(String guidFileName) {
        return generatedReportOwners.get(guidFileName);
    }

    /**
     * Stores an internal proposal batch manifest JSON (for large API-098 / API-099 approval proposals up to 5,000 rows)
     * in reports/ Private Storage without requiring schema changes to TO_TRINH_PHE_DUYET.MaThamChieu (VARCHAR(50)).
     */
    public String storeProposalManifestJson(String prefix, String jsonContent) {
        String safePrefix = (prefix == null ? "manifest" : prefix.replaceAll("[^A-Za-z0-9_-]", ""));
        String fileName = safePrefix + "_" + UUID.randomUUID() + ".json";
        Path targetDir = baseDir.resolve("reports").normalize();
        Path targetPath = targetDir.resolve(fileName).normalize();
        if (!targetPath.startsWith(baseDir)) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Đường dẫn lưu manifest tờ trình không hợp lệ.");
        }
        try {
            Files.createDirectories(targetDir);
            Files.writeString(targetPath, jsonContent == null ? "{}" : jsonContent,
                    java.nio.charset.StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            LOG.error("Failed to store proposal manifest JSON at {}", targetPath, e);
            throw new AppException(500, "ERR-SYS-500", "Không thể lưu tệp danh sách đối tượng của tờ trình.");
        }
        return fileName;
    }

    /**
     * Reads a previously stored proposal manifest JSON from reports/ Private Storage.
     */
    public String readProposalManifestJson(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        validateSafeGuidFileName(fileName);
        Path candidate = baseDir.resolve("reports").resolve(fileName.trim()).normalize();
        if (!candidate.startsWith(baseDir) || !Files.isRegularFile(candidate)) {
            return null;
        }
        try {
            return Files.readString(candidate, java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Unable to read proposal manifest JSON {}: {}", fileName, e.getMessage());
            return null;
        }
    }

    /**
     * Stores a system-generated electronic tuition receipt PDF (BM-FIN-01) in sensitive/ Private Storage.
     */
    public StoredFile storeGeneratedReceiptPdf(byte[] pdfBytes, String requestedFileName) {
        if (pdfBytes == null || pdfBytes.length == 0 || !ValidationUtil.hasPdfMagicBytes(pdfBytes)) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Tệp Biên lai điện tử PDF không hợp lệ (%PDF-).");
        }
        String fileName;
        if (requestedFileName != null && !requestedFileName.isBlank()) {
            validateSafeGuidFileName(requestedFileName);
            fileName = requestedFileName.toLowerCase(Locale.ROOT).endsWith(".pdf")
                    ? requestedFileName.trim() : requestedFileName.trim() + ".pdf";
        } else {
            fileName = "receipt-" + UUID.randomUUID().toString().substring(0, 8) + "-bm-fin-01.pdf";
        }
        Path targetDir = baseDir.resolve("sensitive").normalize();
        Path targetPath = targetDir.resolve(fileName).normalize();
        if (!targetPath.startsWith(baseDir)) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Đường dẫn lưu trữ biên lai PDF không hợp lệ.");
        }
        try {
            Files.createDirectories(targetDir);
            Files.write(targetPath, pdfBytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException e) {
            LOG.error("Failed to store generated receipt PDF at {}", targetPath, e);
            throw new AppException(500, "ERR-SYS-500", "Không thể lưu Biên lai điện tử PDF vào kho lưu trữ bảo mật.");
        }
        return new StoredFile(fileName, fileName, pdfBytes.length, contentTypeForExtension(".pdf"), targetPath);
    }

    /**
     * Locates an existing file by safe GUID filename across Private Storage subdirectories.
     */
    public Path locateExistingFile(String guidFileName) {
        validateSafeGuidFileName(guidFileName);
        for (String sub : new String[]{"notifications", "syllabi", "avatars", "sensitive", "reports", "imports"}) {
            Path candidate = baseDir.resolve(sub).resolve(guidFileName).normalize();
            if (candidate.startsWith(baseDir) && Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public static void validateSafeGuidFileName(String guidFileName) {
        if (guidFileName == null || guidFileName.isBlank()
                || guidFileName.contains("..")
                || guidFileName.contains("/")
                || guidFileName.contains("\\")
                || guidFileName.contains("\0")) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã tệp (GUID) không hợp lệ.");
        }
    }

    public static String contentTypeForExtension(String ext) {
        String lower = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        switch (lower) {
            case ".pdf":
                return "application/pdf";
            case ".jpg":
            case ".jpeg":
                return "image/jpeg";
            case ".png":
                return "image/png";
            case ".xlsx":
                return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            default:
                return "application/octet-stream";
        }
    }

    public static String extractExtension(String fileName) {
        String clean = sanitizeDisplayName(fileName);
        int dot = clean.lastIndexOf('.');
        if (dot < 0 || dot == clean.length() - 1) {
            return "";
        }
        return clean.substring(dot).toLowerCase(Locale.ROOT);
    }

    public static String sanitizeDisplayName(String fileName) {
        if (fileName == null) {
            return "file";
        }
        String name = fileName.replace('\\', '/');
        int idx = name.lastIndexOf('/');
        return idx >= 0 ? name.substring(idx + 1) : name;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < MB) {
            return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.2f MB", bytes / (double) MB);
    }

    private void validateMagicBytesByExtension(String ext, byte[] content) {
        switch (ext) {
            case ".pdf":
                if (!ValidationUtil.hasPdfMagicBytes(content)) {
                    throw AppException.of(ErrorCodes.ERR_FILE_001,
                            "Tệp tải lên không đúng định dạng PDF thật (sai chữ ký Magic Bytes %PDF-).");
                }
                break;
            case ".jpg":
            case ".jpeg":
                if (!ValidationUtil.hasJpegMagicBytes(content)) {
                    throw AppException.of(ErrorCodes.ERR_FILE_001,
                            "Tệp ảnh không đúng định dạng JPEG hợp lệ (sai Magic Bytes FF D8 FF).");
                }
                break;
            case ".png":
                if (!ValidationUtil.hasPngMagicBytes(content)) {
                    throw AppException.of(ErrorCodes.ERR_FILE_001,
                            "Tệp ảnh không đúng định dạng PNG hợp lệ (sai Magic Bytes 89 50 4E 47).");
                }
                break;
            case ".xlsx":
                if (!ValidationUtil.hasXlsxOoxmlSignature(content)) {
                    throw AppException.of(ErrorCodes.ERR_FILE_001,
                            "Tệp Excel không đúng chuẩn OOXML (.xlsx) hoặc bị giả mạo phần mở rộng.");
                }
                break;
            default:
                throw AppException.of(ErrorCodes.ERR_FILE_001);
        }
    }
}
