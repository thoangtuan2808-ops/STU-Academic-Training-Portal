import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * STU Academic Training Portal - Phase 6 End-to-End Integration Test Suite (BRD v2.6).
 *
 * Standalone Java 17 single-file runner (zero external dependencies) executing live HTTP requests
 * against Apache Tomcat 9 + SQL Server (STU_AcademicPortalDB seeded by 04_seed_rbac_and_demo_data.sql).
 *
 * Run:
 *   java backend-java-api/tests/StuPortalIntegrationTests.java http://localhost:8080/api/v1
 *
 * Note:
 *   AC-06, AC-09/11/23, AC-14, and AC-15 intentionally mutate demo seed state (registers last seat in
 *   LHP_CS315_01, unlocks DH52403110 after full VietQR payment, merges LHP_CS301_02, approves grade unlock).
 *   Re-seed clean demo data afterward per RUN_LOCAL_GUIDE.md if you need a fresh demo walkthrough.
 */
public class StuPortalIntegrationTests {

    private static final String DEFAULT_BASE_URL = "http://localhost:8080/api/v1";
    private static final String DEMO_PWD = "Stu@2026";
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    // Minimal valid 1x1 PNG binary (passes strict Magic Bytes 89 50 4E 47 0D 0A 1A 0A validation)
    private static final byte[] MINIMAL_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");

    // Minimal valid PDF-1.4 binary (passes strict %PDF- Magic Bytes validation)
    private static final byte[] MINIMAL_PDF = (
            "%PDF-1.4\n"
            + "1 0 obj<< /Type /Catalog /Pages 2 0 R >>endobj\n"
            + "2 0 obj<< /Type /Pages /Kids [3 0 R] /Count 1 >>endobj\n"
            + "3 0 obj<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 200] >>endobj\n"
            + "xref\n0 4\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n"
            + "trailer<< /Size 4 /Root 1 0 R >>\nstartxref\n190\n%%EOF\n"
    ).getBytes(StandardCharsets.US_ASCII);

    private final String baseUrl;
    private final HttpClient http;
    private int passed = 0;
    private int failed = 0;

    public StuPortalIntegrationTests(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public static void main(String[] args) {
        String url = (args.length > 0 && !args[0].isBlank()) ? args[0].trim() : DEFAULT_BASE_URL;
        StuPortalIntegrationTests suite = new StuPortalIntegrationTests(url);
        int exitCode = suite.runAll();
        System.exit(exitCode);
    }

    public int runAll() {
        System.out.println("============================================================================");
        System.out.println(" STU ACADEMIC PORTAL - PHASE 6 INTEGRATION TEST SUITE (BRD v2.6)");
        System.out.println(" Target Java Core API: " + baseUrl);
        System.out.println("============================================================================");

        runScenario("PRE-FLIGHT: GET /health & Real PDF Upload/Download (API-015 / API-017)", this::testHealthAndRealFileUploadDownload);
        runScenario("AC-01: Brute-force Login >10 fails -> 429 (Retry-After: 60) & OTP 5x Invalidation", this::testAc01RateLimitAndOtpInvalidation);
        runScenario("AC-02: Student Read-Only (403), VAL-17 INSERT Reject (422), UPDATE MaLopHC Keep MSSV (200)", this::testAc02StudentRbacAndVal17);
        runScenario("AC-06: Optimistic Concurrency RowVersion Last Seat 59/60 (1x 200 OK, 1x 409 ERR-REG-002)", this::testAc06ConcurrencyLastSeat);
        runScenario("AC-09 / AC-11 / AC-23: Fee-Lock 403, Toggle BHTN, VietQR, Duplicate BankTx 409, Full Reconcile -> PDF + Unlock", this::testAc09Ac11Ac23FinanceVietQrAndUnlock);
        runScenario("AC-13 / AC-14 / AC-15: 5-Col Blind Bag + BM-EXAM-02, Merge 4.95->5.0 & 4.84->4.8, SoD 403 ERR-RBAC-002 & TP.DT Approve + AUDIT_LOG", this::testAc13Ac14Ac15BlindGradingRoundingAndSod);
        runScenario("AC-18 / AC-20 / AC-21: CTSV Anti-Skip 409, Pre-Grad Thesis Gate 422, 4-Cond Graduation + NguongApDungJSON", this::testAc18Ac20Ac21CtsvThesisAndGraduation);

        System.out.println("============================================================================");
        System.out.printf(" SUMMARY: %d PASSED, %d FAILED%n", passed, failed);
        System.out.println("============================================================================");
        return failed == 0 ? 0 : 1;
    }

    private void runScenario(String name, CheckedRunnable body) {
        System.out.println("\n[RUN] " + name);
        try {
            body.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable ex) {
            failed++;
            System.out.println("[FAIL] " + name + " -> " + ex.getMessage());
            ex.printStackTrace(System.out);
        }
    }

    // ==================== PRE-FLIGHT & REAL FILE UPLOAD/DOWNLOAD ====================

    private void testHealthAndRealFileUploadDownload() throws Exception {
        ApiRes health = request("GET", "/health", null, null, null);
        assertStatus(health, 200, "GET /health");
        assertTrue(Boolean.TRUE.equals(health.jsonMap().get("success")), "Health envelope success must be true");

        // Upload real PDF notification (multipart/form-data) as CV_MINHNV and download via /files/{guid}
        String cvToken = login("CV_MINHNV", DEMO_PWD);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("tieuDe", "Thông báo kiểm thử tích hợp Pha 6 (" + System.currentTimeMillis() + ")");
        fields.put("tomTat", "Kiểm chứng luồng upload PDF multipart và tải nhị phân từ Private Storage.");
        fields.put("coGhimTin", "false");
        ApiRes created = postMultipart("/notifications", cvToken, fields, "pdfFile", "IntegrationTest_Phase6.pdf", "application/pdf", MINIMAL_PDF);
        assertStatus(created, 201, "POST /notifications multipart PDF");

        Map<String, Object> noti = asMap(created.jsonMap().get("data"));
        String guid = asString(noti.get("filePdfGuid"));
        assertTrue(guid != null && guid.endsWith(".pdf"), "Expected stored GUID .pdf file name, got: " + guid);

        HttpResponse<byte[]> fileResp = getBinary("/files/" + urlEncode(guid), cvToken);
        assertEquals(200, fileResp.statusCode(), "GET /files/{guid} must return 200 OK");
        String ct = fileResp.headers().firstValue("content-type").orElse("");
        assertTrue(ct.toLowerCase().contains("application/pdf"), "Expected application/pdf, got: " + ct);
        byte[] bytes = fileResp.body();
        assertTrue(bytes.length >= 5 && new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-"),
                "Downloaded file must start with %PDF- magic bytes");
        System.out.println("  -> Uploaded & downloaded real PDF GUID: " + guid + " (" + bytes.length + " bytes)");
    }

    // ==================== AC-01: LOGIN RATE LIMIT & OTP 5x INVALIDATION ====================

    private void testAc01RateLimitAndOtpInvalidation() throws Exception {
        int randOctet = 10 + new Random().nextInt(200);
        String bruteIp = "10.99.99." + randOctet;
        Map<String, String> bruteHeaders = Map.of("X-Forwarded-For", bruteIp);
        String badBody = "{\"username\":\"DH52302228\",\"password\":\"WrongPass@999\"}";

        // Attempts 1..10 -> 401 ERR-AUTH-001
        for (int i = 1; i <= 10; i++) {
            ApiRes r = request("POST", "/auth/login", null, badBody, bruteHeaders);
            assertStatus(r, 401, "Bad login attempt #" + i);
            assertErrorCode(r, "ERR-AUTH-001", "Bad login attempt #" + i);
        }

        // Attempt 11 -> 429 ERR-AUTH-003 with Retry-After: 60
        ApiRes blocked11 = request("POST", "/auth/login", null, badBody, bruteHeaders);
        assertStatus(blocked11, 429, "Bad login attempt #11");
        assertErrorCode(blocked11, "ERR-AUTH-003", "Bad login attempt #11");
        String retryAfter = blocked11.headers.firstValue("retry-after").orElse("");
        assertTrue(!retryAfter.isBlank() && Integer.parseInt(retryAfter) > 0 && Integer.parseInt(retryAfter) <= 60,
                "Expected Retry-After header in 1..60s, got: " + retryAfter);

        // Attempt 12 -> immediately blocked by RateLimitFilter (429 ERR-AUTH-003 + Retry-After)
        ApiRes blocked12 = request("POST", "/auth/login", null, badBody, bruteHeaders);
        assertStatus(blocked12, 429, "Blocked login attempt #12");
        assertErrorCode(blocked12, "ERR-AUTH-003", "Blocked login attempt #12");
        System.out.println("  -> Brute-force IP " + bruteIp + " blocked on attempt #11 with 429 ERR-AUTH-003 (Retry-After=" + retryAfter + "s)");

        // OTP 5x wrong attempts -> invalidated on 5th try (use isolated IP & unused student account DH52301104)
        String otpIp = "10.99.98." + randOctet;
        ApiRes otpReq = request("POST", "/auth/forgot-password/otp", null,
                "{\"maTaiKhoan\":\"DH52301104\",\"emailTruong\":\"dh52301104@stu.edu.vn\"}",
                Map.of("X-Forwarded-For", otpIp));
        assertStatus(otpReq, 200, "POST /auth/forgot-password/otp");

        String wrongResetBody = "{\"maTaiKhoan\":\"DH52301104\",\"otpCode\":\"000000\","
                + "\"newPassword\":\"TempPass@2026\",\"confirmPassword\":\"TempPass@2026\"}";
        for (int attempt = 1; attempt <= 5; attempt++) {
            ApiRes resetRes = request("POST", "/auth/forgot-password/reset", null, wrongResetBody, Map.of("X-Forwarded-For", otpIp));
            assertStatus(resetRes, 400, "Wrong OTP attempt #" + attempt);
            assertErrorCode(resetRes, "ERR-AUTH-004", "Wrong OTP attempt #" + attempt);
            if (attempt == 5) {
                String msg = asString(resetRes.jsonMap().get("message"));
                assertTrue(msg != null && (msg.contains("lần thứ 5") || msg.contains("vô hiệu hóa")),
                        "5th wrong OTP must report invalidation, got: " + msg);
            }
        }
        System.out.println("  -> OTP for DH52301104 strictly invalidated after 5th wrong attempt (400 ERR-AUTH-004)");
    }

    // ==================== AC-02: STUDENT READ-ONLY, VAL-17 INSERT & UPDATE EXEMPTION ====================

    private void testAc02StudentRbacAndVal17() throws Exception {
        // 1. Student calls PUT /students/DH52302228 -> 403 ERR-RBAC-003
        String svToken = login("DH52302228", DEMO_PWD);
        ApiRes selfEdit = request("PUT", "/students/DH52302228", svToken,
                "{\"hoTen\":\"Hack Name\",\"dienThoai\":\"0900000000\"}", null);
        assertStatus(selfEdit, 403, "Student self-edit PUT /students/DH52302228");
        assertErrorCode(selfEdit, "ERR-RBAC-003", "Student self-edit must return ERR-RBAC-003");

        // 2. CV_MINHNV INSERT student violating VAL-17 (faculty digit '4' != CNTT '5' for D26_TH01) -> 422 ERR-VAL-002
        String cvToken = login("CV_MINHNV", DEMO_PWD);
        String badVal17 = "{"
                + "\"maSV\":\"DH42699901\","
                + "\"hoTen\":\"Sinh Viên Sai Mã VAL-17\","
                + "\"ngaySinh\":\"2008-05-10\","
                + "\"gioiTinh\":\"Nam\","
                + "\"soCCCD\":\"079208999901\","
                + "\"emailTruong\":\"dh42699901@stu.edu.vn\","
                + "\"maLopHC\":\"D26_TH01\","
                + "\"maCTK\":\"CTK_CNTT_K23\""
                + "}";
        ApiRes badInsert = request("POST", "/students", cvToken, badVal17, null);
        assertStatus(badInsert, 422, "INSERT student invalid VAL-17");
        assertErrorCode(badInsert, "ERR-VAL-002", "Invalid VAL-17 must return ERR-VAL-002");

        // 3. CV_MINHNV UPDATE MaLopHC for DH52400119 (Bảo lưu) preserving original MaSV -> 200 OK
        ApiRes detailRes = request("GET", "/students/DH52400119", cvToken, null, null);
        assertStatus(detailRes, 200, "GET /students/DH52400119");
        Map<String, Object> sv = asMap(detailRes.jsonMap().get("data"));
        String curClass = asString(sv.get("maLopHC"));
        String targetClass = "D23_TH03".equalsIgnoreCase(curClass) ? "D24_TH02" : "D23_TH03";

        String updateBody = "{"
                + "\"hoTen\":" + jsonStr(asString(sv.get("hoTen"))) + ","
                + "\"ngaySinh\":" + jsonStr(asString(sv.get("ngaySinh"))) + ","
                + "\"gioiTinh\":" + jsonStr(asString(sv.get("gioiTinh"))) + ","
                + "\"soCCCD\":" + jsonStr(asString(sv.get("soCCCD"))) + ","
                + "\"emailTruong\":" + jsonStr(asString(sv.get("emailTruong"))) + ","
                + "\"maLopHC\":" + jsonStr(targetClass) + ","
                + "\"maCTK\":" + jsonStr(asString(sv.get("maCTK"))) + ","
                + "\"dienThoai\":" + jsonStr(asString(sv.get("dienThoai")))
                + "}";
        ApiRes updRes = request("PUT", "/students/DH52400119", cvToken, updateBody, null);
        assertStatus(updRes, 200, "UPDATE MaLopHC keeping MaSV");
        Map<String, Object> updated = asMap(updRes.jsonMap().get("data"));
        assertEquals("DH52400119", asString(updated.get("maSV")), "Original MSSV must remain unchanged");
        assertEquals(targetClass, asString(updated.get("maLopHC")), "MaLopHC must update cleanly");
        System.out.println("  -> AC-02 verified: SV PUT=403 ERR-RBAC-003, VAL-17 INSERT=422 ERR-VAL-002, UPDATE MaLopHC (" + curClass + " -> " + targetClass + ")=200 OK");
    }

    // ==================== AC-06: ROWVERSION CONCURRENCY LAST SEAT (59/60) ====================

    private void testAc06ConcurrencyLastSeat() throws Exception {
        String cvToken = login("CV_MINHNV", DEMO_PWD);
        String itToken = login("IT_ADMIN", DEMO_PWD);

        // Ensure HK1_2627 registration window spans today (+07:00) so test works on any calendar date
        LocalDate today = LocalDate.now(VN_ZONE);
        String semUpdateBody = "{"
                + "\"namHoc\":\"2026-2027\","
                + "\"ngayBatDau\":\"2026-09-07\","
                + "\"ngayKetThuc\":\"2027-01-10\","
                + "\"loaiKy\":\"Chính\","
                + "\"ngayChotSoDK\":\"" + today.plusDays(10) + "T17:00:00+07:00\","
                + "\"ngayHanChotHocPhi\":\"" + today.plusDays(25) + "\""
                + "}";
        ApiRes semUpd = request("PUT", "/semesters/HK1_2627", cvToken, semUpdateBody, null);
        assertStatus(semUpd, 200, "Adjust HK1_2627 dates for active test window");

        String periodBody = "{"
                + "\"dotChinhStart\":\"" + today.minusDays(1) + "T08:00:00+07:00\","
                + "\"dotChinhEnd\":\"" + today.plusDays(3) + "T23:59:59+07:00\","
                + "\"dotDieuChinhStart\":\"" + today.plusDays(4) + "T08:00:00+07:00\","
                + "\"dotDieuChinhEnd\":\"" + today.plusDays(7) + "T23:59:59+07:00\","
                + "\"trangThaiDotDK\":\"Mở đăng ký chính thức\""
                + "}";
        ApiRes perUpd = request("PUT", "/semesters/HK1_2627/registration-periods", cvToken, periodBody, null);
        assertStatus(perUpd, 200, "Open HK1_2627 registration period");

        // Create & provision a second fresh D26 student to race against DH52600088 for seat 60/60 of LHP_CS315_01
        int suffix = 1000 + new Random().nextInt(8999);
        String racerMaSV = "DH5269" + suffix;
        String racerEmail = racerMaSV.toLowerCase() + "@stu.edu.vn";
        String racerCccd = "07920899" + suffix;
        String createRacer = "{"
                + "\"maSV\":" + jsonStr(racerMaSV) + ","
                + "\"hoTen\":\"Thí Sinh Đua Chỗ Cuối\","
                + "\"ngaySinh\":\"2008-08-18\","
                + "\"gioiTinh\":\"Nam\","
                + "\"soCCCD\":" + jsonStr(racerCccd) + ","
                + "\"emailTruong\":" + jsonStr(racerEmail) + ","
                + "\"maLopHC\":\"D26_TH01\","
                + "\"maCTK\":\"CTK_CNTT_K23\""
                + "}";
        ApiRes createdRacer = request("POST", "/students", cvToken, createRacer, null);
        assertStatus(createdRacer, 201, "Create racer student " + racerMaSV);

        ApiRes provisioned = request("POST", "/admin/accounts/bulk-provision", itToken,
                "{\"doiTuongFilter\":\"SINH_VIEN\",\"maTaiKhoanList\":[" + jsonStr(racerMaSV) + "]}", null);
        assertStatus(provisioned, 200, "Provision racer account " + racerMaSV);

        String tokenA = login("DH52600088", DEMO_PWD);
        String tokenB = login(racerMaSV, DEMO_PWD);

        // Fetch current RowVersion of LHP_CS315_01 (must be 59/60 on fresh seed)
        ApiRes openRes = request("GET", "/registrations/open-sections?maHocKy=HK1_2627", tokenA, null, null);
        assertStatus(openRes, 200, "GET /registrations/open-sections");
        List<Object> sections = asList(asMap(openRes.jsonMap().get("data")).get("sections"));
        Map<String, Object> targetSec = null;
        for (Object o : sections) {
            Map<String, Object> m = asMap(o);
            if ("LHP_CS315_01".equalsIgnoreCase(asString(m.get("maLHP")))) {
                targetSec = m;
                break;
            }
        }
        assertTrue(targetSec != null, "LHP_CS315_01 not found in open sections");
        int siSoHienTai = asInt(targetSec.get("siSoHienTai"));
        int siSoToiDa = asInt(targetSec.get("siSoToiDa"));
        String sharedRowVersion = asString(targetSec.get("rowVersion"));
        assertTrue(siSoHienTai == 59 && siSoToiDa == 60,
                "Expected LHP_CS315_01 to be at 59/60 before concurrency race, found " + siSoHienTai + "/" + siSoToiDa
                        + " (re-seed 04_seed_rbac_and_demo_data.sql if already tested).");
        assertTrue(sharedRowVersion != null && !sharedRowVersion.isBlank(), "RowVersion must be present");

        // Launch 2 synchronized threads with the exact same RowVersion snapshot
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        String regBody = "{\"maLHP\":\"LHP_CS315_01\",\"rowVersion\":" + jsonStr(sharedRowVersion) + "}";
        Callable<ApiRes> taskA = () -> {
            barrier.await();
            return request("POST", "/registrations", tokenA, regBody, null);
        };
        Callable<ApiRes> taskB = () -> {
            barrier.await();
            return request("POST", "/registrations", tokenB, regBody, null);
        };

        Future<ApiRes> fA = pool.submit(taskA);
        Future<ApiRes> fB = pool.submit(taskB);
        ApiRes resA = fA.get();
        ApiRes resB = fB.get();
        pool.shutdown();

        int okCount = 0;
        int conflictCount = 0;
        for (ApiRes r : List.of(resA, resB)) {
            if (r.status == 200) {
                okCount++;
            } else if (r.status == 409 && "ERR-REG-002".equals(asString(r.jsonMap().get("code")))) {
                conflictCount++;
            }
        }
        assertEquals(1, okCount, "Exactly 1 concurrent thread must succeed (200 OK); got statuses " + resA.status + " & " + resB.status);
        assertEquals(1, conflictCount, "Exactly 1 concurrent thread must fail with 409 ERR-REG-002; got " + resA.body + " | " + resB.body);
        System.out.println("  -> AC-06 verified on LHP_CS315_01 (59/60): ThreadA=" + resA.status + ", ThreadB=" + resB.status + " (exact 1x 200 + 1x 409 ERR-REG-002)");
    }

    // ==================== AC-09 / AC-11 / AC-23: FEE LOCK, BHTN, VIETQR, DUPLICATE BANK TX & UNLOCK ====================

    private void testAc09Ac11Ac23FinanceVietQrAndUnlock() throws Exception {
        // 1. Login fee-locked student DH52403110
        ApiRes loginRes = request("POST", "/auth/login", null,
                "{\"username\":\"DH52403110\",\"password\":" + jsonStr(DEMO_PWD) + "}", null);
        assertStatus(loginRes, 200, "Login DH52403110");
        Map<String, Object> loginData = asMap(loginRes.jsonMap().get("data"));
        assertTrue(Boolean.TRUE.equals(loginData.get("feeLocked")),
                "DH52403110 must start with feeLocked=true (re-seed if previously unlocked)");
        String svToken = asString(loginData.get("accessToken"));

        // 2. AC-23: Accessing non-finance endpoint while feeLocked -> 403 ERR-AUTH-006
        ApiRes blockedProfile = request("GET", "/students/me/profile", svToken, null, null);
        assertStatus(blockedProfile, 403, "Fee-locked GET /students/me/profile");
        assertErrorCode(blockedProfile, "ERR-AUTH-006", "Fee-locked access must return ERR-AUTH-006");

        // 3. Finance endpoint remains open -> GET /finance/me/debts
        ApiRes debtsRes = request("GET", "/finance/me/debts", svToken, null, null);
        assertStatus(debtsRes, 200, "Fee-locked GET /finance/me/debts");
        List<Object> debts = asList(asMap(debtsRes.jsonMap().get("data")).get("debts"));
        assertTrue(!debts.isEmpty(), "DH52403110 must have HK1_2627 debt");
        Map<String, Object> hkDebt = asMap(debts.get(0));
        long maCongNo = asLong(hkDebt.get("maCongNo"));
        BigDecimal initialTotal = asDecimal(hkDebt.get("tongPhaiThu"));
        BigDecimal mucPhiBhtn = asDecimal(hkDebt.get("mucPhiBHTN"));
        assertTrue(mucPhiBhtn.compareTo(BigDecimal.ZERO) > 0, "mucPhiBHTN must be > 0");

        // 4. AC-09: Toggle BHTN ON then OFF -> verify exact recalculation
        ApiRes bhtnOn = request("PATCH", "/finance/me/debts/" + maCongNo + "/bhtn", svToken,
                "{\"coDangKyBHTN\":true}", null);
        assertStatus(bhtnOn, 200, "PATCH BHTN ON");
        BigDecimal totalWithBhtn = asDecimal(asMap(bhtnOn.jsonMap().get("data")).get("tongPhaiThu"));
        assertEquals(0, totalWithBhtn.compareTo(initialTotal.add(mucPhiBhtn)),
                "Turning BHTN ON must add exact mucPhiBHTN (" + mucPhiBhtn + ")");

        ApiRes bhtnOff = request("PATCH", "/finance/me/debts/" + maCongNo + "/bhtn", svToken,
                "{\"coDangKyBHTN\":false}", null);
        assertStatus(bhtnOff, 200, "PATCH BHTN OFF");
        BigDecimal totalBack = asDecimal(asMap(bhtnOff.jsonMap().get("data")).get("tongPhaiThu"));
        assertEquals(0, totalBack.compareTo(initialTotal), "Turning BHTN OFF must restore original tongPhaiThu");

        // 5. Generate dynamic VietQR EMVCo Method 12
        ApiRes genQr = request("POST", "/vietqr-transactions/generate", svToken,
                "{\"maCongNo\":" + maCongNo + ",\"soTienChuyen\":" + initialTotal.toPlainString() + "}", null);
        assertStatus(genQr, 201, "POST /vietqr-transactions/generate");
        Map<String, Object> tx = asMap(genQr.jsonMap().get("data"));
        long txId = asLong(tx.get("maGiaoDichQR"));
        String qrPayload = asString(tx.get("vietQrPayload"));
        String qrRef = asString(tx.get("maThamChieuQR"));
        assertTrue(qrPayload != null && qrPayload.startsWith("000201010212") && qrPayload.contains(qrRef),
                "VietQR payload must be EMVCo Method 12 embedding " + qrRef);

        // 6. Upload real PNG receipt via multipart/form-data
        Map<String, String> rcFields = new LinkedHashMap<>();
        rcFields.put("soTienChuyen", initialTotal.toPlainString());
        rcFields.put("ngayChuyenKhoan", LocalDate.now(VN_ZONE).toString());
        ApiRes uploadRc = postMultipart("/vietqr-transactions/" + txId + "/receipt", svToken,
                rcFields, "anhBienLai", "vietqr_receipt_test.png", "image/png", MINIMAL_PNG);
        assertStatus(uploadRc, 200, "POST /vietqr-transactions/{id}/receipt multipart PNG");

        // 7. AC-11: Duplicate bank transaction ID ('FT261008819201' from seed) -> 409 ERR-FIN-002
        String ktToken = login("KT_HUONGTT", DEMO_PWD);
        ApiRes dupBank = request("POST", "/vietqr-transactions/" + txId + "/reconcile", ktToken,
                "{\"action\":\"CONFIRM_FULL\",\"maGDNganHang\":\"FT261008819201\",\"soTienThucNhan\":"
                        + initialTotal.toPlainString() + "}", null);
        assertStatus(dupBank, 409, "Reconcile duplicate MaGDNganHang");
        assertErrorCode(dupBank, "ERR-FIN-002", "Duplicate MaGDNganHang must return ERR-FIN-002");

        // 8. Confirm 100% with unique bank tx -> generates BM-FIN-01.pdf + auto-unlocks portal
        String uniqueBankTx = "FT26P6" + (System.currentTimeMillis() % 10_000_000L);
        ApiRes confirmFull = request("POST", "/vietqr-transactions/" + txId + "/reconcile", ktToken,
                "{\"action\":\"CONFIRM_FULL\",\"maGDNganHang\":" + jsonStr(uniqueBankTx)
                        + ",\"soTienThucNhan\":" + initialTotal.toPlainString() + "}", null);
        assertStatus(confirmFull, 200, "Reconcile CONFIRM_FULL");
        Map<String, Object> confirmed = asMap(confirmFull.jsonMap().get("data"));
        assertTrue(Boolean.TRUE.equals(confirmed.get("portalUnlocked")), "Expected portalUnlocked=true after 100% payment");

        // 9. Download electronic receipt BM-FIN-01.pdf -> verify %PDF- magic bytes
        HttpResponse<byte[]> pdfResp = getBinary("/finance/debts/" + maCongNo + "/receipt-pdf", svToken);
        assertEquals(200, pdfResp.statusCode(), "GET /finance/debts/{maCongNo}/receipt-pdf");
        assertTrue(pdfResp.body().length > 500 && new String(pdfResp.body(), 0, 5, StandardCharsets.US_ASCII).equals("%PDF-"),
                "BM-FIN-01.pdf must be valid %PDF- binary");

        // 10. AC-23: Re-login DH52403110 -> feeLocked=false & GET /students/me/profile returns 200 OK
        ApiRes relogin = request("POST", "/auth/login", null,
                "{\"username\":\"DH52403110\",\"password\":" + jsonStr(DEMO_PWD) + "}", null);
        assertStatus(relogin, 200, "Re-login DH52403110 after unlock");
        Map<String, Object> reloginData = asMap(relogin.jsonMap().get("data"));
        assertTrue(Boolean.FALSE.equals(reloginData.get("feeLocked")), "DH52403110 must now have feeLocked=false");
        ApiRes unlockedProfile = request("GET", "/students/me/profile", asString(reloginData.get("accessToken")), null, null);
        assertStatus(unlockedProfile, 200, "Unlocked GET /students/me/profile");
        System.out.println("  -> AC-09/11/23 verified: BHTN toggle, VietQR Method 12, duplicate FT261008819201=409 ERR-FIN-002, BM-FIN-01.pdf ("
                + pdfResp.body().length + "B), DH52403110 auto-unlocked!");
    }

    // ==================== AC-13 / AC-14 / AC-15: BLIND GRADING, ROUNDING & SOD ====================

    private void testAc13Ac14Ac15BlindGradingRoundingAndSod() throws Exception {
        String gvToken = login("GV0142", DEMO_PWD);
        String cvToken = login("CV_MINHNV", DEMO_PWD);
        String tpToken = login("TP_HAINQ", DEMO_PWD);

        // 1. AC-13: Blind bag GET /exams/bags/TUI_261_CS301_01/grades -> strictly 5 anonymous columns, ZERO identity fields
        ApiRes bagRes = request("GET", "/exams/bags/TUI_261_CS301_01/grades", gvToken, null, null);
        assertStatus(bagRes, 200, "GET /exams/bags/TUI_261_CS301_01/grades");
        String lowerRaw = bagRes.body.toLowerCase();
        for (String forbidden : List.of("\"masv\"", "\"hoten\"", "\"hotensv\"", "\"malophc\"", "\"sobaodanh\"", "dh52302228")) {
            assertTrue(!lowerRaw.contains(forbidden), "BR-13 violation: blind bag response leaked " + forbidden);
        }
        List<Object> items = asList(asMap(bagRes.jsonMap().get("data")).get("items"));
        assertEquals(4, items.size(), "TUI_261_CS301_01 must contain 4 anonymous scripts");

        // Download BM-EXAM-02.xlsx -> verify OOXML PK magic bytes
        HttpResponse<byte[]> xlsxResp = getBinary("/exams/bags/TUI_261_CS301_01/grades/export", gvToken);
        assertEquals(200, xlsxResp.statusCode(), "GET /exams/bags/TUI_261_CS301_01/grades/export");
        assertTrue(xlsxResp.body().length > 200 && xlsxResp.body()[0] == 'P' && xlsxResp.body()[1] == 'K',
                "BM-EXAM-02.xlsx must start with ZIP/OOXML PK magic bytes");

        // 2. AC-14: Save blind scores engineered to produce EXACT 4.95 -> 5.0 (DH52302228) and 4.84 -> 4.8 (DH52301845)
        // CS301 weights = 20-30-50:
        //   PH261-5510E (DH52302228, QT=9.0, GK=8.5): 0.2*9.0 + 0.3*8.5 + 0.5*1.20 = 4.95 -> 5.0 (D)
        //   PH261-5511G (DH52301845, QT=6.5, GK=6.0): 0.2*6.5 + 0.3*6.0 + 0.5*3.48 = 4.84 -> 4.8 (D)
        String saveGradesBody = "{\"items\":["
                + "{\"soPhachAnDanh\":\"PH261-5510E\",\"diemThiPhach\":1.20,\"vangThi\":false,\"ghiChuBaiThi\":\"Test 4.95->5.0\"},"
                + "{\"soPhachAnDanh\":\"PH261-5511G\",\"diemThiPhach\":3.48,\"vangThi\":false,\"ghiChuBaiThi\":\"Test 4.84->4.8\"},"
                + "{\"soPhachAnDanh\":\"PH261-5512H\",\"diemThiPhach\":9.25,\"vangThi\":false,\"ghiChuBaiThi\":\"\"},"
                + "{\"soPhachAnDanh\":\"PH261-5513J\",\"diemThiPhach\":8.50,\"vangThi\":false,\"ghiChuBaiThi\":\"\"}"
                + "]}";
        ApiRes saveRes = request("PUT", "/exams/bags/TUI_261_CS301_01/grades", gvToken, saveGradesBody, null);
        assertStatus(saveRes, 200, "PUT /exams/bags/TUI_261_CS301_01/grades");

        ApiRes lockRes = request("POST", "/exams/bags/TUI_261_CS301_01/lock", gvToken, "{}", null);
        assertStatus(lockRes, 200, "POST /exams/bags/TUI_261_CS301_01/lock");

        ApiRes mergeRes = request("POST", "/exams/course-sections/LHP_CS301_02/merge-publish", cvToken, "{}", null);
        assertStatus(mergeRes, 200, "POST /exams/course-sections/LHP_CS301_02/merge-publish");

        // Verify exact HALF_UP 4.95 -> 5.0 on DH52302228 transcript & 4.84 -> 4.8 on DH52301845 transcript
        BigDecimal tkTuan = findPublishedScoreInTranscript(login("DH52302228", DEMO_PWD), "LHP_CS301_02");
        BigDecimal tkKhoa = findPublishedScoreInTranscript(login("DH52301845", DEMO_PWD), "LHP_CS301_02");
        assertEquals(0, tkTuan.compareTo(new BigDecimal("5.0")), "4.95 must round HALF_UP to 5.0, got: " + tkTuan);
        assertEquals(0, tkKhoa.compareTo(new BigDecimal("4.8")), "4.84 must round HALF_UP to 4.8, got: " + tkKhoa);
        System.out.println("  -> AC-13 & AC-14 verified: 5-col blind bag + BM-EXAM-02.xlsx, live merge 4.95->" + tkTuan + " & 4.84->" + tkKhoa);

        // 3. AC-15: Locate pending grade-unlock proposal created by CV_MINHNV
        ApiRes approvalsRes = request("GET", "/approvals?pageSize=50", cvToken, null, null);
        assertStatus(approvalsRes, 200, "GET /approvals");
        Object rawAppr = approvalsRes.jsonMap().get("data");
        List<Object> apprList = rawAppr instanceof Map ? asList(asMap(rawAppr).get("items")) : asList(rawAppr);
        int targetProposalId = -1;
        for (Object o : apprList) {
            Map<String, Object> p = asMap(o);
            String loai = asString(p.get("loaiToTrinh"));
            String st = asString(p.get("trangThai"));
            String creator = asString(p.get("nguoiLap"));
            if ("CV_MINHNV".equalsIgnoreCase(creator)
                    && loai != null && (loai.contains("Điều chỉnh điểm") || loai.contains("SUA_DIEM"))
                    && "Chờ Trưởng P.ĐT duyệt".equals(st)) {
                targetProposalId = asInt(p.get("maToTrinh"));
                break;
            }
        }
        assertTrue(targetProposalId > 0,
                "Pending grade-unlock proposal by CV_MINHNV not found (re-seed 04_seed_rbac_and_demo_data.sql if already approved).");

        // Self-approval attempt by CV_MINHNV -> strictly 403 ERR-RBAC-002
        ApiRes selfDecide = request("POST", "/approvals/" + targetProposalId + "/decide", cvToken,
                "{\"action\":\"APPROVE\",\"ghiChu\":\"Tự duyệt vi phạm BKN\"}", null);
        assertStatus(selfDecide, 403, "Creator self-approval POST /approvals/{id}/decide");
        assertErrorCode(selfDecide, "ERR-RBAC-002", "Self-approval must return 403 ERR-RBAC-002");

        // Approval by TP_HAINQ -> 200 OK, updates grade + CPA + writes AUDIT_LOG
        ApiRes tpDecide = request("POST", "/approvals/" + targetProposalId + "/decide", tpToken,
                "{\"action\":\"APPROVE\",\"ghiChu\":\"Trưởng P.ĐT phê duyệt sửa điểm sau phúc khảo (AC-15).\"}", null);
        assertStatus(tpDecide, 200, "TP_HAINQ approves grade-unlock proposal #" + targetProposalId);
        Map<String, Object> decided = asMap(tpDecide.jsonMap().get("data"));
        assertTrue(decided.get("newCPA_ToanKhoa") != null, "Approval response must include recalculated newCPA_ToanKhoa");
        long auditLogId = asLong(decided.get("auditLogId"));
        assertTrue(auditLogId > 0, "Approval must write immutable AUDIT_LOG entry");

        // Verify AUDIT_LOG contains the entry
        ApiRes auditRes = request("GET", "/admin/audit-logs?tenBang=DANG_KY_VA_KET_QUA_HOC_TAP&pageSize=10", tpToken, null, null);
        assertStatus(auditRes, 200, "GET /admin/audit-logs");
        assertTrue(auditRes.body.contains("TP_HAINQ"), "AUDIT_LOG must record approver TP_HAINQ");
        System.out.println("  -> AC-15 verified: Self-approve=403 ERR-RBAC-002, TP_HAINQ approve=200 OK (newCPA="
                + decided.get("newCPA_ToanKhoa") + ", auditLogId=" + auditLogId + ")");
    }

    private BigDecimal findPublishedScoreInTranscript(String svToken, String maLHP) throws Exception {
        ApiRes tr = request("GET", "/students/me/transcript", svToken, null, null);
        assertStatus(tr, 200, "GET /students/me/transcript");
        List<Object> rows = asList(asMap(tr.jsonMap().get("data")).get("rows"));
        for (Object o : rows) {
            Map<String, Object> row = asMap(o);
            if (maLHP.equalsIgnoreCase(asString(row.get("maLHP")))) {
                return asDecimal(row.get("diemTK_He10"));
            }
        }
        throw new AssertionError("Published row for " + maLHP + " not found in student transcript");
    }

    // ==================== AC-18 / AC-20 / AC-21: CTSV ANTI-SKIP, THESIS GATE & 4-COND GRADUATION ====================

    private void testAc18Ac20Ac21CtsvThesisAndGraduation() throws Exception {
        String ctsvToken = login("CTSV_LANNT", DEMO_PWD);
        String cvToken = login("CV_MINHNV", DEMO_PWD);

        // 1. AC-18: CTSV attempts Level 3 lock on DH52302228 form (still 'Chờ CVHT duyệt') -> 409 ERR-CTSV-001
        ApiRes ctsvOv = request("GET", "/ctsv/overview?maHocKy=HK1_2627", ctsvToken, null, null);
        assertStatus(ctsvOv, 200, "GET /ctsv/overview");
        List<Object> drlQueue = asList(asMap(ctsvOv.jsonMap().get("data")).get("drlQueue"));
        long unapprovedDrlId = -1;
        for (Object o : drlQueue) {
            Map<String, Object> f = asMap(o);
            String st = asString(f.get("trangThaiDRL"));
            if ("Chờ CVHT duyệt".equals(st) || "Sinh viên đang chấm".equals(st)) {
                unapprovedDrlId = asLong(f.get("maPhieuDRL"));
                break;
            }
        }
        assertTrue(unapprovedDrlId > 0, "Expected at least 1 DRL form not yet approved by CVHT");
        ApiRes skipLock = request("POST", "/drl/" + unapprovedDrlId + "/ctsv-lock", ctsvToken, "{}", null);
        assertStatus(skipLock, 409, "CTSV anti-skip lock POST /drl/{id}/ctsv-lock");
        assertErrorCode(skipLock, "ERR-CTSV-001", "Skipping Level 2 CVHT must return 409 ERR-CTSV-001");

        // 2. AC-20: Assign Thesis to DH52301845 (CoDatTienTN = 0) -> 422 ERR-GRAD-001
        ApiRes batchesRes = request("GET", "/theses/batches", cvToken, null, null);
        assertStatus(batchesRes, 200, "GET /theses/batches");
        List<Object> batches = asList(batchesRes.jsonMap().get("data"));
        assertTrue(!batches.isEmpty(), "Expected seeded thesis batches");
        int maKhoaLuan = asInt(asMap(batches.get(0)).get("maKhoaLuan"));

        String badThesisBody = "{"
                + "\"maKhoaLuan\":" + maKhoaLuan + ","
                + "\"maSV\":\"DH52301845\","
                + "\"tenDeTai\":\"Đề tài kiểm thử chặn chưa đạt Tiền tốt nghiệp\","
                + "\"maGVHuongDan\":\"GV0142\","
                + "\"maGVPhanBien\":\"GV0089\","
                + "\"thongTinHoiDong\":\"Hội đồng CNTT-01\""
                + "}";
        ApiRes thesisBlocked = request("POST", "/theses/registrations", cvToken, badThesisBody, null);
        assertStatus(thesisBlocked, 422, "Assign thesis to CoDatTienTN=0 student");
        assertErrorCode(thesisBlocked, "ERR-GRAD-001", "Unqualified thesis assignment must return 422 ERR-GRAD-001");

        // 3. AC-21: Run 4-Condition Dynamic Graduation Batch -> saves NguongApDungJSON & 4 condition flags
        ApiRes gradRun = request("POST", "/graduations/batches/DOT_TN_2027_01/run", cvToken,
                "{\"namXetTN\":2027,\"createApproval\":true}", null);
        assertStatus(gradRun, 200, "POST /graduations/batches/DOT_TN_2027_01/run");
        Map<String, Object> gradData = asMap(gradRun.jsonMap().get("data"));
        int totalEval = asInt(gradData.get("totalEvaluated"));
        List<Object> gradItems = asList(gradData.get("items"));
        assertTrue(totalEval > 0 && !gradItems.isEmpty(), "Graduation batch must evaluate students and persist rows");
        for (Object o : gradItems) {
            Map<String, Object> row = asMap(o);
            String snap = asString(row.get("nguongApDungJSON"));
            assertTrue(snap != null && snap.contains("\"maCTK\"") && snap.contains("\"tongTC\""),
                    "Every HO_SO_XET_TOT_NGHIEP row must snapshot NguongApDungJSON, got: " + snap);
            assertTrue(row.containsKey("datDK1_TinChi") && row.containsKey("datDK2_MonBatBuoc_CPA")
                    && row.containsKey("datDK3_CTXH") && row.containsKey("datDK4_ChungChi"),
                    "Graduation row must contain all 4 condition flags");
        }
        System.out.println("  -> AC-18/20/21 verified: CTSV anti-skip=409 ERR-CTSV-001, Thesis gate=422 ERR-GRAD-001, Graduation batch evaluated "
                + totalEval + " SV with NguongApDungJSON snapshots!");
    }

    // ==================== HTTP & MULTIPART HELPERS ====================

    private String login(String username, String password) throws Exception {
        ApiRes res = request("POST", "/auth/login", null,
                "{\"username\":" + jsonStr(username) + ",\"password\":" + jsonStr(password) + "}", null);
        assertStatus(res, 200, "Login " + username);
        String token = asString(asMap(res.jsonMap().get("data")).get("accessToken"));
        assertTrue(token != null && !token.isBlank(), "Missing accessToken for " + username);
        return token;
    }

    private ApiRes request(String method, String path, String bearerToken, String jsonBody,
                           Map<String, String> extraHeaders) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");
        if (bearerToken != null && !bearerToken.isBlank()) {
            b.header("Authorization", "Bearer " + bearerToken);
        }
        if (extraHeaders != null) {
            for (Map.Entry<String, String> e : extraHeaders.entrySet()) {
                b.header(e.getKey(), e.getValue());
            }
        }
        if (jsonBody != null) {
            b.header("Content-Type", "application/json; charset=UTF-8");
            b.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        } else if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method) || "PATCH".equalsIgnoreCase(method)) {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new ApiRes(resp.statusCode(), resp.headers(), resp.body());
    }

    private ApiRes postMultipart(String path, String bearerToken, Map<String, String> fields,
                                 String fileField, String fileName, String contentType, byte[] fileBytes) throws Exception {
        String boundary = "----StuPhase6Boundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (fields != null) {
            for (Map.Entry<String, String> e : fields.entrySet()) {
                out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                out.write(("Content-Disposition: form-data; name=\"" + e.getKey() + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                out.write((e.getValue() == null ? "" : e.getValue()).getBytes(StandardCharsets.UTF_8));
                out.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
        }
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + fileField + "\"; filename=\"" + fileName + "\"\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(fileBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + bearerToken)
                .header("Accept", "application/json")
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new ApiRes(resp.statusCode(), resp.headers(), resp.body());
    }

    private HttpResponse<byte[]> getBinary(String path, String bearerToken) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + bearerToken)
                .GET()
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofByteArray());
    }

    // ==================== ASSERTIONS & TYPES ====================

    private static void assertStatus(ApiRes res, int expected, String ctx) {
        if (res.status != expected) {
            throw new AssertionError(ctx + ": expected HTTP " + expected + " but got " + res.status + " | body=" + res.body);
        }
    }

    private static void assertErrorCode(ApiRes res, String expectedCode, String ctx) {
        String actual = asString(res.jsonMap().get("code"));
        if (!expectedCode.equals(actual)) {
            throw new AssertionError(ctx + ": expected error code [" + expectedCode + "] but got [" + actual + "] | body=" + res.body);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object obj) {
        if (obj instanceof Map<?, ?>) return (Map<String, Object>) obj;
        throw new AssertionError("Expected JSON object, got: " + obj);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asList(Object obj) {
        if (obj instanceof List<?>) return (List<Object>) obj;
        throw new AssertionError("Expected JSON array, got: " + obj);
    }

    private static String asString(Object obj) {
        return obj == null ? null : String.valueOf(obj);
    }

    private static int asInt(Object obj) {
        if (obj instanceof Number) return ((Number) obj).intValue();
        return Integer.parseInt(String.valueOf(obj).trim());
    }

    private static long asLong(Object obj) {
        if (obj instanceof Number) return ((Number) obj).longValue();
        return Long.parseLong(String.valueOf(obj).trim());
    }

    private static BigDecimal asDecimal(Object obj) {
        if (obj instanceof BigDecimal) return (BigDecimal) obj;
        return new BigDecimal(String.valueOf(obj).trim());
    }

    private static String jsonStr(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else sb.append(c);
        }
        return sb.append('"').toString();
    }

    private static String urlEncode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    @FunctionalInterface
    private interface CheckedRunnable {
        void run() throws Exception;
    }

    private static final class ApiRes {
        final int status;
        final java.net.http.HttpHeaders headers;
        final String body;
        private Map<String, Object> cachedMap;

        ApiRes(int status, java.net.http.HttpHeaders headers, String body) {
            this.status = status;
            this.headers = headers;
            this.body = body == null ? "" : body;
        }

        Map<String, Object> jsonMap() {
            if (cachedMap == null) {
                Object parsed = MiniJson.parse(body);
                cachedMap = asMap(parsed);
            }
            return cachedMap;
        }
    }

    /**
     * Compact RFC 8259 JSON parser (zero external dependencies for single-file Java 17 execution).
     */
    private static final class MiniJson {
        private final String src;
        private int pos = 0;

        private MiniJson(String src) {
            this.src = src;
        }

        static Object parse(String json) {
            if (json == null || json.isBlank()) return Map.of();
            MiniJson p = new MiniJson(json);
            return p.readValue();
        }

        private Object readValue() {
            skipWs();
            if (pos >= src.length()) return null;
            char c = src.charAt(pos);
            if (c == '{') return readObject();
            if (c == '[') return readArray();
            if (c == '"') return readString();
            if (c == 't' || c == 'f') return readBool();
            if (c == 'n') { pos += 4; return null; }
            return readNumber();
        }

        private Map<String, Object> readObject() {
            pos++; // '{'
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == '}') { pos++; return map; }
            while (pos < src.length()) {
                skipWs();
                String key = readString();
                skipWs();
                if (pos < src.length() && src.charAt(pos) == ':') pos++;
                Object val = readValue();
                map.put(key, val);
                skipWs();
                if (pos < src.length() && src.charAt(pos) == ',') { pos++; continue; }
                if (pos < src.length() && src.charAt(pos) == '}') { pos++; break; }
                break;
            }
            return map;
        }

        private List<Object> readArray() {
            pos++; // '['
            List<Object> list = new ArrayList<>();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ']') { pos++; return list; }
            while (pos < src.length()) {
                list.add(readValue());
                skipWs();
                if (pos < src.length() && src.charAt(pos) == ',') { pos++; continue; }
                if (pos < src.length() && src.charAt(pos) == ']') { pos++; break; }
                break;
            }
            return list;
        }

        private String readString() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\' && pos < src.length()) {
                    char e = src.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            String hex = src.substring(pos, pos + 4);
                            pos += 4;
                            sb.append((char) Integer.parseInt(hex, 16));
                            break;
                        default: sb.append(e); break;
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private Boolean readBool() {
            if (src.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            pos += 5;
            return Boolean.FALSE;
        }

        private BigDecimal readNumber() {
            int start = pos;
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') pos++;
                else break;
            }
            return new BigDecimal(src.substring(start, pos));
        }

        private void skipWs() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
        }
    }
}
