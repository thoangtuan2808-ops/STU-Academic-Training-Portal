package vn.edu.stu.portal.common;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * VietQR EMVCo Napas247 (Dynamic QR - Point of Initiation Method 12) payload builder & VAL-12 reference generator.
 * - Reference format (VAL-12): STU + compact MaHK + MaSV + 4 random uppercase alphanumeric chars (<= 30 chars).
 * - EMVCo TLV tags: 00 (01), 01 (12 dynamic), 38 (NAPAS AID A000000727 + Bank BIN + Account + QRIBFTTA),
 *   53 (704 VND), 54 (Amount), 58 (VN), 62 (08 = MaThamChieuQR), 63 (CRC-16/CCITT-FALSE).
 */
public final class VietQrEmvCoUtil {

    private static final String NAPAS_AID = "A000000727";
    private static final String SERVICE_ACCOUNT_TRANSFER = "QRIBFTTA";
    private static final String CURRENCY_VND = "704";
    private static final char[] ALPHANUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern HK_PATTERN = Pattern.compile("^HK([1-3])_([0-9]{2})([0-9]{2})$", Pattern.CASE_INSENSITIVE);

    private VietQrEmvCoUtil() {
    }

    /**
     * Generates a VAL-12 compliant VietQR reference: STU{compactHK}{MaSV}{4_RANDOM}, e.g. STU261DH52302228A9F2.
     */
    public static String generateReference(String maHocKy, String maSV) {
        String hkCompact = compactSemesterCode(maHocKy);
        String svClean = maSV == null ? "" : maSV.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        StringBuilder rand = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            rand.append(ALPHANUM[RANDOM.nextInt(ALPHANUM.length)]);
        }
        String candidate = "STU" + hkCompact + svClean + rand;
        return candidate.length() <= 30 ? candidate : candidate.substring(0, 30);
    }

    /**
     * Converts HK1_2627 -> 261 (2-digit start year + term number), matching FRS VAL-12 & seed examples.
     */
    public static String compactSemesterCode(String maHocKy) {
        if (maHocKy == null || maHocKy.isBlank()) {
            return "000";
        }
        String trimmed = maHocKy.trim().toUpperCase(Locale.ROOT);
        Matcher m = HK_PATTERN.matcher(trimmed);
        if (m.matches()) {
            return m.group(2) + m.group(1); // HK1_2627 -> 261
        }
        String clean = trimmed.replaceAll("[^A-Z0-9]", "");
        return clean.length() <= 4 ? clean : clean.substring(clean.length() - 4);
    }

    /**
     * Builds an EMVCo QR Code Specification compliant Napas247 Dynamic QR string (Method 12) with CRC16.
     */
    public static String buildEmvCoNapas247Payload(String bankBin, String accountNo,
                                                   BigDecimal amountVnd, String maThamChieuQR) {
        if (bankBin == null || bankBin.isBlank() || accountNo == null || accountNo.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu cấu hình Bank BIN hoặc số tài khoản nhận VietQR.");
        }
        if (amountVnd == null || amountVnd.compareTo(BigDecimal.ZERO) <= 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tiền tạo mã VietQR phải lớn hơn 0 VNĐ (VAL-08).");
        }
        if (!ValidationUtil.isValidVietQrRef(maThamChieuQR)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã tham chiếu VietQR không hợp lệ theo VAL-12.");
        }

        // Tag 38: Merchant Account Information (VietQR / NAPAS247)
        //   Sub-tag 00: GUID = A000000727
        //   Sub-tag 01: Beneficiary Organization -> 00: Acquirer Bank BIN, 01: Beneficiary Account No
        //   Sub-tag 02: Service Code = QRIBFTTA
        String beneficiaryOrg = tlv("00", bankBin.trim()) + tlv("01", accountNo.trim());
        String merchantAccountInfo = tlv("00", NAPAS_AID)
                + tlv("01", beneficiaryOrg)
                + tlv("02", SERVICE_ACCOUNT_TRANSFER);

        // Tag 62: Additional Data Field Template -> Sub-tag 08: Purpose of Transaction (MaThamChieuQR)
        String additionalData = tlv("08", maThamChieuQR.trim());

        String amountStr = amountVnd.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString();

        StringBuilder payloadWithoutCrc = new StringBuilder();
        payloadWithoutCrc.append(tlv("00", "01"));                 // Payload Format Indicator
        payloadWithoutCrc.append(tlv("01", "12"));                 // Point of Initiation Method = 12 (Dynamic QR)
        payloadWithoutCrc.append(tlv("38", merchantAccountInfo));  // NAPAS247 VietQR
        payloadWithoutCrc.append(tlv("53", CURRENCY_VND));         // Transaction Currency = 704 (VND)
        payloadWithoutCrc.append(tlv("54", amountStr));            // Transaction Amount
        payloadWithoutCrc.append(tlv("58", "VN"));                 // Country Code
        payloadWithoutCrc.append(tlv("62", additionalData));       // Additional Data (Purpose / Reference)
        payloadWithoutCrc.append("6304");                          // CRC Tag + Length (04)

        String crc = computeCrc16Ccitt(payloadWithoutCrc.toString());
        return payloadWithoutCrc.append(crc).toString();
    }

    /**
     * Builds a standard VietQR Quicklink URL for optional QR image rendering in browser UIs.
     */
    public static String buildQuickLinkImageUrl(String bankBin, String accountNo, String accountName,
                                                BigDecimal amountVnd, String maThamChieuQR) {
        String amountStr = amountVnd == null ? "0" : amountVnd.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString();
        String addInfo = URLEncoder.encode(maThamChieuQR == null ? "" : maThamChieuQR, StandardCharsets.UTF_8);
        String accName = URLEncoder.encode(accountName == null ? "" : accountName, StandardCharsets.UTF_8);
        return "https://img.vietqr.io/image/" + bankBin + "-" + accountNo + "-compact2.png"
                + "?amount=" + amountStr + "&addInfo=" + addInfo + "&accountName=" + accName;
    }

    /**
     * Computes CRC-16/CCITT-FALSE (polynomial 0x1021, initial value 0xFFFF) as 4 uppercase hex characters.
     */
    public static String computeCrc16Ccitt(String data) {
        byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
        int crc = 0xFFFF;
        for (byte b : bytes) {
            crc ^= ((b & 0xFF) << 8);
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x8000) != 0) {
                    crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                } else {
                    crc = (crc << 1) & 0xFFFF;
                }
            }
        }
        return String.format(Locale.ROOT, "%04X", crc & 0xFFFF);
    }

    /**
     * Verifies the trailing Tag 63 CRC-16/CCITT-FALSE checksum of an EMVCo VietQR payload.
     */
    public static boolean verifyEmvCoCrc(String fullPayload) {
        if (fullPayload == null || fullPayload.length() < 12) {
            return false;
        }
        int crcTagIdx = fullPayload.length() - 8;
        if (!"6304".equals(fullPayload.substring(crcTagIdx, crcTagIdx + 4))) {
            return false;
        }
        String bodyWithTag = fullPayload.substring(0, fullPayload.length() - 4);
        String providedCrc = fullPayload.substring(fullPayload.length() - 4);
        return computeCrc16Ccitt(bodyWithTag).equalsIgnoreCase(providedCrc);
    }

    private static String tlv(String tag, String value) {
        String val = value == null ? "" : value;
        return tag + String.format(Locale.ROOT, "%02d", val.length()) + val;
    }
}
