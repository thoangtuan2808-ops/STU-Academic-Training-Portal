package vn.edu.stu.portal.common;

import vn.edu.stu.portal.config.TimeUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Full implementation of all 17 shared validation rules (VAL-01 through VAL-17) from FRS v1.2 Final Table 1.3.
 */
public final class ValidationUtil {

    // VAL-02: 8-64 chars, >=1 upper, >=1 lower, >=1 digit
    private static final Pattern UPPER_PATTERN = Pattern.compile("[A-Z]");
    private static final Pattern LOWER_PATTERN = Pattern.compile("[a-z]");
    private static final Pattern DIGIT_PATTERN = Pattern.compile("[0-9]");

    // VAL-03: 6-digit OTP
    private static final Pattern OTP_PATTERN = Pattern.compile("^[0-9]{6}$");

    // VAL-04: @stu.edu.vn school email (<=100 chars) & 12-digit CCCD
    private static final Pattern SCHOOL_EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@stu\\.edu\\.vn$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CCCD_PATTERN = Pattern.compile("^[0-9]{12}$");

    // VAL-12: VietQR reference STU + MaHK + MaSV + 4 random chars (<= 30 chars)
    private static final Pattern VIETQR_REF_PATTERN = Pattern.compile("^STU[A-Z0-9]{8,27}$");
    private static final char[] ALPHANUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    // VAL-17: MaSV, MaLopHC, MaHocKy, MaRole
    private static final Pattern MASV_PATTERN = Pattern.compile("^[A-Z]{2}[0-9]{8}$");
    private static final Pattern MALOPHC_PATTERN = Pattern.compile("^[A-Z][0-9]{2}_[A-Z0-9]{2,6}$");
    private static final Pattern MAHOCKY_PATTERN = Pattern.compile("^HK[1-3]_[0-9]{4}$");
    private static final Pattern MAROLE_PATTERN = Pattern.compile("^ROLE_[A-Z0-9_]{2,25}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.-]{2,20}$");

    // Magic Bytes
    private static final byte[] MAGIC_PDF = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D}; // %PDF-
    private static final byte[] MAGIC_JPEG = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] MAGIC_PNG = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] MAGIC_ZIP = new byte[]{0x50, 0x4B, 0x03, 0x04}; // PK\x03\x04

    private ValidationUtil() {
    }

    // ==================== VAL-01: ISO-8601 +07:00 & YYYY-MM-DD ====================
    public static boolean isValidIsoDateTime(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            OffsetDateTime.parse(value.trim());
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static boolean isValidIsoDate(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            LocalDate.parse(value.trim(), TimeUtil.DATE_FORMATTER);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static LocalDate parseIsoDateOrThrow(String value, String fieldName) {
        if (!isValidIsoDate(value)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Trường " + fieldName + " phải đúng định dạng ngày YYYY-MM-DD (VAL-01).");
        }
        return LocalDate.parse(value.trim(), TimeUtil.DATE_FORMATTER);
    }

    public static LocalDateTime parseIsoDateTimeOrThrow(String value, String fieldName, boolean endOfDayIfDateOnly) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return TimeUtil.parseIsoToLocalVn(value, endOfDayIfDateOnly);
        } catch (DateTimeParseException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Trường " + fieldName + " không đúng chuẩn thời gian ISO-8601 +07:00 (VAL-01).");
        }
    }

    // ==================== VAL-02: Password Policy ====================
    public static boolean isValidPassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64) {
            return false;
        }
        return UPPER_PATTERN.matcher(password).find()
                && LOWER_PATTERN.matcher(password).find()
                && DIGIT_PATTERN.matcher(password).find();
    }

    public static void requireValidPassword(String password) {
        if (!isValidPassword(password)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Mật khẩu phải dài 8–64 ký tự, bao gồm ít nhất 01 chữ hoa, 01 chữ thường và 01 chữ số (VAL-02).");
        }
    }

    // ==================== VAL-03: OTP Code ====================
    public static boolean isValidOtpCode(String otp) {
        return otp != null && OTP_PATTERN.matcher(otp.trim()).matches();
    }

    // ==================== VAL-04: School Email & 12-digit CCCD ====================
    public static boolean isValidSchoolEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        return trimmed.length() <= 100 && SCHOOL_EMAIL_PATTERN.matcher(trimmed).matches();
    }

    public static boolean isValidCccd(String cccd) {
        return cccd != null && CCCD_PATTERN.matcher(cccd.trim()).matches();
    }

    // ==================== VAL-05: Grades, Weights & BR-14 HALF_UP Rounding ====================
    public static boolean isValidScoreRange(BigDecimal score) {
        return score != null
                && score.compareTo(BigDecimal.ZERO) >= 0
                && score.compareTo(BigDecimal.TEN) <= 0;
    }

    public static boolean isValidWeightSum(int w1, int w2, int w3) {
        return w1 >= 0 && w2 >= 0 && w3 >= 0 && (w1 + w2 + w3 == 100);
    }

    /**
     * BR-14 / VAL-05: Round 10-scale score to 1 decimal place HALF_UP (4.95->5.0, 4.84->4.8, 4.8->4.8).
     */
    public static BigDecimal roundGradeHalfUp1(BigDecimal rawScore) {
        if (rawScore == null) {
            return null;
        }
        return rawScore.setScale(1, RoundingMode.HALF_UP);
    }

    public static BigDecimal roundCpaHalfUp2(BigDecimal rawCpa) {
        if (rawCpa == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return rawCpa.setScale(2, RoundingMode.HALF_UP);
    }

    // ==================== VAL-06: Fixed 5-level Letter Grade & 4-scale (No '+') ====================
    public static final class GradeConversion {
        private final String diemChu;
        private final BigDecimal diemHe4;
        private final boolean passed;

        public GradeConversion(String diemChu, BigDecimal diemHe4, boolean passed) {
            this.diemChu = diemChu;
            this.diemHe4 = diemHe4;
            this.passed = passed;
        }

        public String getDiemChu() {
            return diemChu;
        }

        public BigDecimal getDiemHe4() {
            return diemHe4;
        }

        public boolean isPassed() {
            return passed;
        }
    }

    public static GradeConversion convertGradeScale(BigDecimal score10, boolean camThi, boolean vangThi) {
        if (camThi || vangThi || score10 == null) {
            return new GradeConversion("F", new BigDecimal("0.0"), false);
        }
        BigDecimal rounded = roundGradeHalfUp1(score10);
        if (rounded.compareTo(new BigDecimal("8.5")) >= 0) {
            return new GradeConversion("A", new BigDecimal("4.0"), true);
        }
        if (rounded.compareTo(new BigDecimal("7.0")) >= 0) {
            return new GradeConversion("B", new BigDecimal("3.0"), true);
        }
        if (rounded.compareTo(new BigDecimal("5.5")) >= 0) {
            return new GradeConversion("C", new BigDecimal("2.0"), true);
        }
        if (rounded.compareTo(new BigDecimal("5.0")) >= 0) {
            return new GradeConversion("D", new BigDecimal("1.0"), true);
        }
        return new GradeConversion("F", new BigDecimal("0.0"), false);
    }

    // ==================== VAL-07: DRL 5 Criteria & 6-level Classification ====================
    public static boolean isValidDrlCriteria(int m1, int m2, int m3, int m4, int m5) {
        return m1 >= 0 && m1 <= 20
                && m2 >= 0 && m2 <= 25
                && m3 >= 0 && m3 <= 20
                && m4 >= 0 && m4 <= 25
                && m5 >= 0 && m5 <= 10;
    }

    public static int clampDrlTotal(int rawTotal) {
        return Math.max(0, Math.min(100, rawTotal));
    }

    public static String classifyDrl(int totalScore) {
        int s = clampDrlTotal(totalScore);
        if (s >= 90) return "Xuất sắc";
        if (s >= 80) return "Tốt";
        if (s >= 65) return "Khá";
        if (s >= 50) return "Trung bình";
        if (s >= 35) return "Yếu";
        return "Kém";
    }

    // ==================== VAL-08: Currency VND (DECIMAL(18,0) >= 0) ====================
    public static boolean isValidVndAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            return false;
        }
        return amount.stripTrailingZeros().scale() <= 0;
    }

    public static BigDecimal calculateRemainingDebt(BigDecimal tongPhaiThu, BigDecimal daThanhToan) {
        BigDecimal total = tongPhaiThu == null ? BigDecimal.ZERO : tongPhaiThu;
        BigDecimal paid = daThanhToan == null ? BigDecimal.ZERO : daThanhToan;
        BigDecimal diff = total.subtract(paid);
        return diff.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : diff;
    }

    // ==================== VAL-09, VAL-10, VAL-11: Magic Bytes Helpers ====================
    public static boolean hasPdfMagicBytes(byte[] bytes) {
        return startsWith(bytes, MAGIC_PDF);
    }

    public static boolean hasJpegMagicBytes(byte[] bytes) {
        return startsWith(bytes, MAGIC_JPEG);
    }

    public static boolean hasPngMagicBytes(byte[] bytes) {
        return startsWith(bytes, MAGIC_PNG);
    }

    public static boolean hasImageMagicBytes(byte[] bytes) {
        return hasJpegMagicBytes(bytes) || hasPngMagicBytes(bytes);
    }

    /**
     * VAL-11: Verifies OOXML .xlsx signature (ZIP PK header AND contains [Content_Types].xml & xl/workbook.xml).
     */
    public static boolean hasXlsxOoxmlSignature(byte[] bytes) {
        if (!startsWith(bytes, MAGIC_ZIP)) {
            return false;
        }
        boolean hasContentTypes = false;
        boolean hasWorkbook = false;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            int entriesChecked = 0;
            while ((entry = zis.getNextEntry()) != null && entriesChecked < 200) {
                entriesChecked++;
                String name = entry.getName();
                if ("[Content_Types].xml".equals(name)) {
                    hasContentTypes = true;
                } else if ("xl/workbook.xml".equals(name)) {
                    hasWorkbook = true;
                }
                if (hasContentTypes && hasWorkbook) {
                    return true;
                }
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data == null || data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    // ==================== VAL-12: VietQR Reference ====================
    public static boolean isValidVietQrRef(String ref) {
        return ref != null && ref.length() <= 30 && VIETQR_REF_PATTERN.matcher(ref).matches();
    }

    public static String generateVietQrRef(String maHocKy, String maSV) {
        String hkCompact = (maHocKy == null ? "000" : maHocKy.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT));
        if (hkCompact.length() > 6) {
            hkCompact = hkCompact.substring(hkCompact.length() - 4);
        }
        String svClean = (maSV == null ? "" : maSV.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT));
        StringBuilder rand = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            rand.append(ALPHANUM[RANDOM.nextInt(ALPHANUM.length)]);
        }
        String candidate = "STU" + hkCompact + svClean + rand;
        return candidate.length() <= 30 ? candidate : candidate.substring(0, 30);
    }

    // ==================== VAL-13: Bank Transaction Reference ====================
    public static boolean isValidBankTransactionId(String maGD) {
        if (maGD == null || maGD.isEmpty() || maGD.length() > 50) {
            return false;
        }
        return maGD.equals(maGD.trim());
    }

    // ==================== VAL-14: RowVersion Base64 / Hex ====================
    public static byte[] decodeRowVersionOrThrow(String rowVersionStr) {
        if (rowVersionStr == null || rowVersionStr.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã khóa lạc quan RowVersion (VAL-14).");
        }
        String clean = rowVersionStr.trim();
        if (clean.startsWith("0x") || clean.startsWith("0X")) {
            clean = clean.substring(2);
            if (clean.length() != 16 || !clean.matches("^[0-9A-Fa-f]{16}$")) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Định dạng RowVersion (Hex) không hợp lệ (VAL-14).");
            }
            byte[] out = new byte[8];
            for (int i = 0; i < 8; i++) {
                out[i] = (byte) Integer.parseInt(clean.substring(i * 2, i * 2 + 2), 16);
            }
            return out;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(clean);
            if (decoded.length != 8) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Độ dài RowVersion không hợp lệ (phải là 8 bytes – VAL-14).");
            }
            return decoded;
        } catch (IllegalArgumentException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Định dạng RowVersion (Base64) không hợp lệ (VAL-14).");
        }
    }

    // ==================== VAL-15: Tuition Deadline Gap ====================
    public static boolean isValidTuitionDeadline(LocalDate ngayChotSoDK, LocalDate ngayHanChotHocPhi, String loaiKy) {
        if (ngayChotSoDK == null || ngayHanChotHocPhi == null || loaiKy == null) {
            return false;
        }
        int minDays = "Hè".equalsIgnoreCase(loaiKy.trim()) ? 5 : 14;
        return !ngayHanChotHocPhi.isBefore(ngayChotSoDK.plusDays(minDays));
    }

    // ==================== VAL-16: Pagination & Search ====================
    public static final class PageRequest {
        private final int page;
        private final int pageSize;
        private final String keyword;
        private final String sortDir;

        public PageRequest(int page, int pageSize, String keyword, String sortDir) {
            this.page = page;
            this.pageSize = pageSize;
            this.keyword = keyword;
            this.sortDir = sortDir;
        }

        public int getPage() {
            return page;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getOffset() {
            return (page - 1) * pageSize;
        }

        public String getKeyword() {
            return keyword;
        }

        public String getSortDir() {
            return sortDir;
        }
    }

    public static PageRequest parsePagination(String pageParam, String pageSizeParam, String keywordParam, String sortDirParam) {
        int page = 1;
        int pageSize = 20;
        if (pageParam != null && !pageParam.isBlank()) {
            try {
                page = Integer.parseInt(pageParam.trim());
            } catch (NumberFormatException e) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số page phải là số nguyên >= 1 (VAL-16).");
            }
            if (page < 1) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số page phải >= 1 (VAL-16).");
            }
        }
        if (pageSizeParam != null && !pageSizeParam.isBlank()) {
            try {
                pageSize = Integer.parseInt(pageSizeParam.trim());
            } catch (NumberFormatException e) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số pageSize phải là số nguyên trong [10..100] (VAL-16).");
            }
            if (pageSize < 10 || pageSize > 100) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số pageSize phải nằm trong khoảng [10..100] (VAL-16).");
            }
        }
        String keyword = keywordParam == null ? "" : keywordParam.trim();
        if (keyword.length() > 100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Từ khóa tìm kiếm (keyword) tối đa 100 ký tự (VAL-16).");
        }
        String sortDir = "DESC";
        if (sortDirParam != null && !sortDirParam.isBlank()) {
            String upper = sortDirParam.trim().toUpperCase(Locale.ROOT);
            if (!"ASC".equals(upper) && !"DESC".equals(upper)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số sortDir chỉ chấp nhận ASC hoặc DESC (VAL-16).");
            }
            sortDir = upper;
        }
        return new PageRequest(page, pageSize, keyword, sortDir);
    }

    // ==================== VAL-17: MaSV, MaLopHC, MaHocKy & Cross-check ====================
    public static boolean isValidMaSVFormat(String maSV) {
        return maSV != null && MASV_PATTERN.matcher(maSV.trim().toUpperCase(Locale.ROOT)).matches();
    }

    /**
     * VAL-17 cross-table check (INSERT ONLY): LEFT(MaSV, 5) == KyHieuBacHe + MaSoKhoa + RIGHT(NienKhoa, 2).
     */
    public static boolean matchesMaSVPrefix(String maSV, String kyHieuBacHe, String maSoKhoa, String nienKhoa) {
        if (!isValidMaSVFormat(maSV) || kyHieuBacHe == null || maSoKhoa == null || nienKhoa == null || nienKhoa.length() < 2) {
            return false;
        }
        String expectedPrefix = kyHieuBacHe.trim().toUpperCase(Locale.ROOT)
                + maSoKhoa.trim()
                + nienKhoa.trim().substring(nienKhoa.trim().length() - 2);
        return maSV.trim().toUpperCase(Locale.ROOT).startsWith(expectedPrefix);
    }

    public static boolean isValidMaLopHC(String maLopHC) {
        return maLopHC != null && MALOPHC_PATTERN.matcher(maLopHC.trim().toUpperCase(Locale.ROOT)).matches();
    }

    public static boolean isValidMaHocKy(String maHocKy) {
        return maHocKy != null && MAHOCKY_PATTERN.matcher(maHocKy.trim().toUpperCase(Locale.ROOT)).matches();
    }

    public static boolean isValidMaRole(String maRole) {
        return maRole != null && MAROLE_PATTERN.matcher(maRole.trim().toUpperCase(Locale.ROOT)).matches();
    }

    public static boolean isValidUsername(String username) {
        return username != null && USERNAME_PATTERN.matcher(username.trim()).matches();
    }
}
