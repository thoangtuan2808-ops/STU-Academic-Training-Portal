# Hệ thống Cổng thông tin Đào tạo Đại học (University Portal) — Cẩm Nang Kiến Trúc & Mã Nguồn Toàn Hệ Thống

> **Phạm vi đối chiếu:** Toàn bộ 6 pha phát triển của **Hệ thống Cổng thông tin Đào tạo Đại học (University Portal)** đã hoàn tất trên monorepo `STU-Academic-Training-Portal`. Mọi tên lớp, tên tệp, tên hàm, đường dẫn API, mã lỗi và tên bảng/cột SQL trong tài liệu này đều được giữ nguyên định danh kỹ thuật thực tế và kiểm chứng trực tiếp 100% từ mã nguồn trên đĩa (`database/`, `backend-java-api/`, `frontend-portal1-web/stu-portal-web/`, `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/`).

---

## Phần 1: Bản đồ Kiến trúc Tổng thể & Cây thư mục Monorepo

### 1.1 Sơ đồ luồng Request tổng thể qua 4 tầng

Hệ thống vận hành theo kiến trúc **Single API Gateway** (mọi kết nối CSDL SQL Server và Private Storage đều đi duy nhất qua Java Core API trên Apache Tomcat 9; hai cổng Frontend tuyệt đối không truy cập trực tiếp CSDL):

```mermaid
flowchart TB
    Browser["Trinh duyet nguoi dung (Desktop & Mobile)"]

    subgraph P1["Tang 2A: Cong 1 - Sinh vien / Giang vien / CVHT (Live Server :5500)"]
        P1Pages["18 trang HTML + 17 page JS (HTML5 / Bootstrap 5 / Vanilla JS)"]
        P1Core["Shared JS: config.js -> authGuard.js -> layout.js -> apiClient.js (Bearer JWT)"]
        P1Pages --> P1Core
    end

    subgraph P2["Tang 2B: Cong 2 BFF - Quan tri & Nghiep vu (ASP.NET Core 9.0 MVC :7145 / :5145)"]
        P2Mvc["14 Controllers + 18 Razor Views (Cookie Auth + Session + Global CSRF)"]
        P2Client["JavaCoreApiClient (Bearer InternalJwt + X-Forwarded-For) & FilesController Proxy"]
        P2Filter["ApiUnauthorizedFilter (401 -> SignOut -> Login)"]
        P2Mvc --> P2Client
        P2Client -.-> P2Filter
    end

    subgraph API["Tang 3: Java Core API (Java 17 / Servlet 4.0 / Apache Tomcat 9 :8080 - ROOT.war)"]
        F1["Filter 1: CorsAndEncodingFilter (/*)"]
        F2["Filter 2: RateLimitFilter (/api/v1/auth/login)"]
        F3["Filter 3: AuthAndRbacFilter (/api/v1/* -> JWT + RCSI Live State + feeLocked + RBAC)"]
        Servlets["25 @WebServlet (23 domain + HealthServlet + ErrorJsonServlet) ke thua BaseApiServlet"]
        Services["21 Service Classes (Validation, Transaction, AuditLog, POI/OpenPDF/VietQR)"]
        DAOs["23 DAO Classes (PreparedStatement + DataSourceProvider / HikariCP)"]
        Sched["2 @WebListener Schedulers (PortalSchedulerContextListener + PortalSchedulerListener)"]

        F1 --> F2 --> F3 --> Servlets --> Services --> DAOs
        Sched --> Services
    end

    subgraph DATA["Tang 4: Du lieu & Luu tru (SQL Server + Private Storage)"]
        SQL["Microsoft SQL Server - STU_AcademicPortalDB (37 bang, 62 FK, 5 Triggers, RCSI, stu_api_user)"]
        Storage["Private Storage ngoai webapp/ (notifications, syllabi, avatars, sensitive, imports, reports, backups)"]
    end

    Browser -->|"HTTP :5500"| P1Pages
    Browser -->|"HTTPS :7145 (Cookie + CSRF)"| P2Mvc
    P1Core -->|"REST JSON / Multipart / Blob + Authorization: Bearer JWT"| F1
    P2Client -->|"Server-to-Server HTTP + Bearer InternalJwt + X-Forwarded-For"| F1
    DAOs -->|"JDBC mssql-jdbc (TRANSACTION_READ_COMMITTED / RCSI)"| SQL
    Services -->|"FileStorageService (Magic Bytes + UUID)"| Storage
```

### 1.2 Bảng vai trò từng thư mục gốc trong Monorepo

| Thư mục / Tệp gốc | Vai trò chính | Thành phần cốt lõi thực tế trên đĩa |
| :--- | :--- | :--- |
| `database/` | Định nghĩa toàn bộ lược đồ CSDL SQL Server 3NF, ràng buộc toàn vẹn, Trigger bảo mật, quyền user ứng dụng và dữ liệu seed demo. | 5 script SQL: `01_create_database.sql`, `02_ddl_37tables_62fks.sql`, `03_triggers_and_security.sql`, `04_seed_rbac_and_demo_data.sql`, `05_verify_schema.sql`. *(Lưu ý: tên tệp DDL thực tế trên đĩa là `02_ddl_37tables_62fks.sql`, không phải `02_create_tables_and_constraints.sql` như ghi chú ở hướng dẫn cũ).* |
| `backend-java-api/` | **Single API Gateway** (Java 17 + Servlet 4.0 `javax.servlet.*`, không dùng Spring Boot), đóng gói `target/ROOT.war` chạy ở context path `/` trên Apache Tomcat 9 (`http://localhost:8080/api/v1/*`). | 97 lớp nguồn chính (`src/main/java/vn/edu/stu/portal/`): 25 `@WebServlet`, 21 `Service`, 23 `DAO`, 3 `Filter`, 2 `@WebListener`, 14 lớp `common/`, 4 lớp `config/`, `WEB-INF/web.xml`, `application.properties`, `sql-optional/sp_rbac_sync_role_permissions.sql`, `src/test/` (9 file JUnit 5 với 46 `@Test`). |
| `frontend-portal1-web/` | **Cổng 1** dành cho Sinh viên (`ROLE_SINHVIEN`), Giảng viên (`ROLE_GIANGVIEN`) và Cố vấn học tập (`ROLE_CVHT`). Chạy tĩnh (VS Code Live Server `:5500`), xác thực trực tiếp bằng Bearer JWT. | Thư mục ứng dụng `stu-portal-web/`: 18 file HTML (`index.html` + 17 trang trong `pages/`), 5 module JS dùng chung (`assets/js/`), 17 page controller JS (`assets/js/pages/`), `assets/css/stu-theme.css`. |
| `frontend-portal2-admin-mvc/` | **Cổng 2 (BFF — Backend-for-Frontend)** dành cho 7 khối Quản trị & Nghiệp vụ (`CV.PĐT`, `TP.ĐT`, `Kế toán`, `CTSV`, `GVK`, `BGH`, `IT Admin`). ASP.NET Core 9.0 MVC dùng Cookie Auth + Session + CSRF, tuyệt đối không nối thẳng SQL Server. | Thư mục dự án `STU.AcademicPortal.AdminMvc/`: `Program.cs`, `appsettings.json`, 14 `Controllers/`, 18 Razor `Views/`, 5 lớp trong `Services/` (`JavaCoreApiClient`, `MockJavaCoreApiClient`, `ApiUnauthorizedFilter`, `SimpleXlsxHelper`, `IJavaCoreApiClient`), `Models/DomainModels.cs`. |
| `backend-java-api/tests/` | Bộ kiểm thử tích hợp End-to-End (E2E) Pha 6 chạy trực tiếp chống lại Tomcat 9 + SQL Server thật (kiểm chứng đầy đủ `AC-01`, `AC-02`, `AC-06` đa luồng thật, `AC-09/11/23`, `AC-13/14/15`, `AC-18/20/21` và upload/download tệp nhị phân). | 2 tệp: `StuPortalIntegrationTests.java` (trình chạy Java 17 độc lập gồm 7 kịch bản live E2E) và `STU_Phase6_Integration_Tests.postman_collection.json` (Postman v2.1 gồm 7 thư mục, 42 request nối chuỗi kèm `pm.test`). |
| `docs/` | Kho tài liệu đặc tả nghiệp vụ, kiến trúc, ERD và sổ tay kỹ thuật của dự án. | `BRD_CongThongTinDaoTaoTinChi_v2.6.docx`, `SRS_CongThongTinDaoTaoTinChi_v1.2.docx`, `FRS_CongThongTinDaoTaoTinChi_v1.2_Final.docx`, `ERD_37Bang_BFD_99La_BRDv25_DrawIO-v7.1 (1).xml`, bản Markdown `docs/md/*.md`, và tệp sổ tay này `docs/PROJECT_ARCHITECTURE_HANDBOOK.md`. |
| `private-storage/` | Kho lưu trữ tệp nhị phân đặt **ngoài** thư mục `webapp/` của Tomcat (`NFR-02`), được cấu hình qua `storage.privateDir` / `STU_STORAGE_DIR` và chỉ truy xuất qua API có kiểm tra quyền sở hữu. | 7 thư mục con: `avatars/`, `backups/`, `imports/`, `notifications/`, `reports/`, `sensitive/`, `syllabi/`. |
| `.agent/rules/` & `RUN_LOCAL_GUIDE.md` | Quy tắc kiến trúc đơn nguồn chân lý (`PROJECT_RULES.md`) và hướng dẫn dựng môi trường local 4 bước (`RUN_LOCAL_GUIDE.md`). | Ràng buộc tech stack, công thức `SoTinChi * DonGiaTinChi * HeSoHocPhi`, tài khoản demo và lệnh reset CSDL. |

---

## Phần 2: Cấu trúc CHUNG (Bộ khung dùng lặp lại toàn dự án)

### 2.1 Backend Java Core (`backend-java-api/`)

#### A. Chuỗi Filter Pipeline (Thứ tự cố định trong `WEB-INF/web.xml`)

Cả 3 Filter **không** dùng `@WebFilter` mà được khai báo tường minh theo thứ tự tuyệt đối trong `backend-java-api/src/main/webapp/WEB-INF/web.xml` (`version="4.0"`, `metadata-complete="false"` để vẫn quét `@WebServlet` và `@WebListener`):

| Thứ tự | Lớp Filter (`vn.edu.stu.portal.security.*`) | URL Pattern | Nhiệm vụ chính | Dữ liệu gắn vào `HttpServletRequest` / Header trả ra |
| :---: | :--- | :--- | :--- | :--- |
| **1** | `CorsAndEncodingFilter` | `/*` | Ép `UTF-8` cho cả request/response; gắn security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy: strict-origin-when-cross-origin`); kiểm tra `Origin` theo `AppConfig.getCorsAllowedOrigins()`, expose `Content-Disposition, Retry-After`; cắt ngắn preflight `OPTIONS` bằng `204 No Content`. | Không gắn request attribute. Gắn các CORS & Security response headers. |
| **2** | `RateLimitFilter` | `/api/v1/auth/login` | Chỉ áp dụng với `POST`. Trích xuất IP thật qua `extractClientIp(req)` (ưu tiên IP đầu tiên của `X-Forwarded-For` do Cổng 2 BFF gửi sang -> `X-Real-IP` -> `getRemoteAddr()`). Hỏi `SessionSecurityStore.getLoginBlockRemainingSeconds(clientIp)`: nếu `> 0`, chặn ngay với **`429 ERR-AUTH-003`** và header `Retry-After`. | Không gắn request attribute. Khi chặn: trả JSON Envelope + header `Retry-After: <giây>`. |
| **3** | `AuthAndRbacFilter` | `/api/v1/*` | Bỏ qua `OPTIONS` và 4 public endpoint (`GET /api/v1/health`, `POST /api/v1/auth/login`, `/forgot-password/otp`, `/forgot-password/reset`). Trích Bearer JWT từ header `Authorization` (riêng `GET /api/v1/files/*` cho phép thêm query `?token=` để trình duyệt mở PDF inline). Xác thực chữ ký & hạn 8 giờ qua `JwtService.parseAndVerify`; kiểm tra JTI blacklist và sliding Idle Timeout qua `SessionSecurityStore`; truy vấn SQL Server realtime qua `AuthDao.loadRealtimeAuthState(maTaiKhoan)` để kiểm tra `TrangThaiTK == 'Đang hoạt động'` (`403 ERR-AUTH-002`), kiểm tra khóa cổng học phí `CoKhoaCongHocPhi` (`403 ERR-AUTH-006`) và nạp danh sách vai trò + quyền sống (`VAI_TRO_QUYEN_HAN`). | Gắn duy nhất 1 attribute chuẩn: **`req.setAttribute(AuthAndRbacFilter.ATTR_PRINCIPAL, principal)`** với key `"STU_AUTH_PRINCIPAL"`, kiểu `vn.edu.stu.portal.security.AuthPrincipal` (bất biến, chứa `jti`, `maTaiKhoan`, `hoTen`, `emailTruong`, `maKhoa`, `roles`, `permissions`, `feeLocked`, `scope`, `idleTimeoutMinutes`, `issuedAtEpochSec`, `absoluteExpiryEpochSec`). |

> **Xử lý lỗi cấp Container:** Mọi lỗi `404`, `405`, `500` hoặc `java.lang.Throwable` lọt ra ngoài Servlet đều được `web.xml` định tuyến về `<location>/internal-error</location>` (`web/ErrorJsonServlet.java`), đọc attribute chuẩn `"javax.servlet.error.status_code"` và chuyển thành JSON Envelope thay vì trang HTML stack trace của Tomcat.

#### B. Khung kiến trúc 4 lớp chuẩn (`BaseApiServlet` -> `AuthAndRbacFilter` -> `Service` -> `DAO`)

1. **Tầng Web — `vn.edu.stu.portal.web.BaseApiServlet`:**
   Lớp trừu tượng nền của toàn bộ 24 REST Servlet (`HealthServlet` + 23 Servlet trong `servlet/`). Liệt kê đầy đủ toàn bộ nhóm hàm tiện ích có trong `BaseApiServlet`:

   | Nhóm chức năng | Tên hàm thực tế trong `BaseApiServlet` | Vai trò cụ thể |
   | :--- | :--- | :--- |
   | **Điều phối & Bắt lỗi tập trung** | `service(req, resp)`, `doPatch(req, resp)`, `findCause(ex, type)`, `handleSqlException(req, resp, sqlEx)`, `cleanTriggerPrefix(raw, fallback)` | Bổ sung dispatch `HTTP PATCH` (Servlet 4.0 không có sẵn); chặn mọi `AppException`, `JsonProcessingException` (`400 ERR-VAL-001`), `IllegalStateException` quá giới hạn multipart (`400 ERR-FILE-002`), và tự bóc tách `SQLException` lồng sâu tới 10 tầng (`2627`/`2601` -> `409 ERR-DATA-001`, `50017` -> `422 ERR-VAL-002`, `50022`/`229` -> `403 ERR-DATA-002`, `547` -> `400 ERR-VAL-001`, còn lại -> `500 ERR-SYS-500`), tuyệt đối không lộ stack trace. |
   | **Đọc JSON & Path/IP** | `readJsonBody(req, clazz)`, `readJsonMap(req)`, `getPathSegments(req)`, `getClientIp(req)` | Đọc payload JSON sang DTO hoặc `Map<String, Object>` bằng `JsonUtil`; cắt `req.getPathInfo()` thành `List<String>` sạch dấu `/`; trích xuất IP client qua `RateLimitFilter.extractClientIp(req)`. |
   | **Đọc Multipart & Base64** | `isMultipart(req)`, `findFilePart(req, preferredNames...)`, `readPartText(req, name)`, `decodeBase64File(base64Raw, fieldLabel)` | Phát hiện `multipart/form-data`, tìm file `Part` theo danh sách tên ưu tiên (fallback sang file part đầu tiên), đọc text part UTF-8, và giải mã chuỗi Base64 / `data:...;base64,...` (lỗi -> `400 ERR-FILE-001`). |
   | **Trích xuất trường linh hoạt từ Map** | `str(map, keys...)`, `boolVal(map, defaultVal, keys...)`, `stringList(map, keys...)`, `nullableIntVal(map, keys...)`, `intVal(map, defaultVal, keys...)`, `nullableLongVal(map, keys...)`, `decimalVal(map, keys...)` | Đọc giá trị theo nhiều khóa alias (hỗ trợ cả camelCase lẫn tên tương thích Portal 1/2), chuẩn hóa dấu phẩy thập phân `,` -> `.`, ném `400 ERR-VAL-001` khi sai kiểu số. |
   | **Ghi JSON Envelope chuẩn** | `writeSuccess(resp, httpStatus, data, message)`, `writeSuccess(resp, data, message)`, `writeError(resp, httpStatus, code, message, errors)` | Ghi UTF-8 JSON theo `ApiResponse<T>`. Riêng `writeError` tự gắn header `Retry-After: 60` nếu `code` là `ERR-AUTH-003` và chưa có header. |

   *Lưu ý quan trọng khi đọc mã nguồn:*
   - Lấy `AuthPrincipal` và kiểm tra RBAC **không** nằm trên `BaseApiServlet` mà gọi trực tiếp hàm static trên `AuthAndRbacFilter`: `AuthAndRbacFilter.getPrincipal(req)`, `AuthAndRbacFilter.requirePermission(req, "MA_QUYEN")`, `AuthAndRbacFilter.requireAnyPermission(req, "Q1", "Q2")`.
   - Phân trang chuẩn `VAL-16` nằm trên `ValidationUtil.parsePagination(page, pageSize, keyword, sortDir)` (mặc định `page=1`, `pageSize=20`, biên `[10..100]`).

   **JSON Envelope chuẩn (`common/ApiResponse.java`) & 39 Mã lỗi chuẩn (`common/ErrorCodes.java`):**
   ```json
   {
     "success": true,
     "code": "OK",
     "message": "Thao tác thành công.",
     "data": {},
     "errors": null,
     "timestamp": "2026-12-05T10:15:00+07:00"
   }
   ```
   Toàn bộ 39 mã lỗi trong enum `ErrorCodes` chia thành 13 nhóm khớp 1-1 với FRS Bảng 1.4:
   - `AUTH` (7): `ERR-AUTH-001` (401), `002` (403 khóa TK), `003` (429 rate-limit IP), `004` (400 OTP sai/hết hạn), `005` (429 giới hạn gửi OTP), `006` (403 khóa cổng học phí), `007` (401 hết phiên/JWT).
   - `RBAC` (3): `ERR-RBAC-001` (403 thiếu quyền), `002` (403 bất kiêm nhiệm SoD), `003` (403 ngoài phạm vi Khoa/Lớp/Sở hữu).
   - `VAL` (2): `ERR-VAL-001` (400 dữ liệu sai), `002` (422 vi phạm `VAL-17` mã SV).
   - `FILE` (2): `ERR-FILE-001` (400 sai Magic Bytes/định dạng), `002` (400 quá dung lượng/số dòng).
   - `NOTFOUND` (1): `ERR-NOTFOUND-001` (404).
   - `DATA` (2): `ERR-DATA-001` (409 trùng khóa duy nhất), `002` (403 cấm xóa cứng `BR-22` / sửa `AUDIT_LOG`).
   - `PLAN` (5): `ERR-PLAN-001` (422 trùng lịch 3D), `002` (422 vượt sức chứa phòng), `003` (409 CTK đang áp dụng), `004` (422 tổng tỷ trọng != 100%), `005` (422 hạn học phí `VAL-15`).
   - `REG` (5): `ERR-REG-001` (422 ngoài đợt ĐK/trạng thái HV), `002` (409 đầy chỗ / xung đột `RowVersion`), `003` (422 trùng môn / trùng TKB 3D), `004` (422 vượt trần 30/15 TC), `005` (422 đã đạt B/A không học cải thiện).
   - `FIN` (3): `ERR-FIN-001` (409 đang có GD VietQR chờ đối soát), `002` (409 trùng `MaGDNganHang`), `003` (409 biểu phí đã khóa).
   - `EXAM` (4): `ERR-EXAM-001` (422 chưa nhập đủ 100% phách), `002` (409 điểm đã khóa sổ), `003` (422 quá hạn 7 ngày phúc khảo), `004` (409 đã nộp đơn phúc khảo môn này).
   - `CTSV` (1): `ERR-CTSV-001` (409 nhảy cóc cấp duyệt ĐRL).
   - `GRAD` (2): `ERR-GRAD-001` (422 chưa đạt Tiền TN / chưa được GVHD cho bảo vệ), `002` (409 hồ sơ đã tốt nghiệp đóng băng vĩnh viễn).
   - `MIG` (1): `ERR-MIG-001` (403 đã khóa cổng Migration sau Go-live).
   - `SYS` (1): `ERR-SYS-001` (503 lỗi SMTP). *(Lỗi không lường trước dùng chuỗi `"ERR-SYS-500"`, HTTP 500).*

2. **Tầng Nghiệp vụ — `Service` (`vn.edu.stu.portal.service.*`, 21 lớp):**
   - Triển khai mẫu Singleton double-checked locking (`getInstance()`).
   - Kiểm tra dữ liệu đầu vào (`ValidationUtil` + các utility domain trong `common/`), kiểm tra phạm vi sở hữu (`ERR-RBAC-003`), lưu tệp qua `FileStorageService` **trước** khi mở transaction DB.
   - Bọc mọi tác vụ ghi vào `DataSourceProvider.inTransaction(conn -> { ... })` để toàn bộ thao tác trên nhiều DAO + `AuditLogDao.getInstance().insert(conn, ...)` chạy nguyên tử (commit/rollback đồng bộ). *(Duy nhất `RegistrationService` không gọi `AuditLogDao`; 20/21 Service còn lại đều ghi `AUDIT_LOG`).*

3. **Tầng Truy cập Dữ liệu — `DAO` (`vn.edu.stu.portal.dao.*`, 23 lớp):**
   - Kết nối thông qua `DataSourceProvider` (`config/DataSourceProvider.java`) quản lý pool `HikariDataSource` (`STU-Portal-HikariPool`, `maximumPoolSize=30`, `minimumIdle=5`, `connectionTimeout=10000ms`, `idleTimeout=300000ms`, `maxLifetime=1800000ms`, `transactionIsolation=TRANSACTION_READ_COMMITTED` tối ưu cho RCSI).
   - Lưu ý: `DataSourceProvider` cung cấp `getConnection()` (cho truy vấn đọc độc lập) và `inTransaction(SqlFunction<T>)` (tự `setAutoCommit(false)` -> `commit()` -> `rollback()` khi lỗi -> khôi phục `autoCommit` trong `finally`).
   - 100% dùng `PreparedStatement` có tham số `?` (`setString`, `setNString` cho cột `NVARCHAR` tiếng Việt, `setBigDecimal`, `setBytes`) và `try-with-resources` để tự động đóng `Connection`, `PreparedStatement`, `ResultSet`.
   - Ánh xạ dòng kết quả bằng hàm private `map*(ResultSet rs)` sang `LinkedHashMap<String, Object>` hoặc DTO nội bộ tĩnh. Tuyệt đối không dùng `DELETE` vật lý trên bảng nghiệp vụ (`BR-22`).

#### C. Bộ khung code mẫu rút gọn (Boilerplate Skeleton) cho 1 API CRUD chuẩn

Mẫu chuẩn dưới đây khớp 100% phong cách mã nguồn thực tế (`RbacServlet`, `MasterDataServlet`, `MasterDataService`, `MasterDataDao`) để tái tạo nhanh 1 tài nguyên CRUD mềm:

```java
// ==================== 1. SERVLET (servlet/SampleCatalogServlet.java) ====================
@WebServlet(name = "SampleCatalogServlet", urlPatterns = {"/api/v1/samples", "/api/v1/samples/*"})
public class SampleCatalogServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (!segs.isEmpty()) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
        try {
            AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_ORG_MANAGE");
            List<Map<String, Object>> items = SampleCatalogService.getInstance()
                    .list(req.getParameter("trangThai"), req.getParameter("keyword"));
            writeSuccess(resp, items, "Tải danh mục thành công.");
        } catch (AppException e) { throw e; } catch (Exception e) { throw new RuntimeException(e); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!getPathSegments(req).isEmpty()) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
        try {
            AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
            Map<String, Object> body = readJsonMap(req);
            Map<String, Object> created = SampleCatalogService.getInstance()
                    .create(actor, str(body, "ma"), str(body, "ten"));
            writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo bản ghi mới thành công.");
        } catch (AppException e) { throw e; } catch (Exception e) { throw new RuntimeException(e); }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
            Map<String, Object> body = readJsonMap(req);
            String id = segs.size() == 1 ? segs.get(0) : str(body, "ma");
            Map<String, Object> updated = SampleCatalogService.getInstance()
                    .update(actor, id, str(body, "ten"), str(body, "trangThai"));
            writeSuccess(resp, updated, "Cập nhật thành công.");
        } catch (AppException e) { throw e; } catch (Exception e) { throw new RuntimeException(e); }
    }

    @Override
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                writeSuccess(resp, SampleCatalogService.getInstance().toggleStatus(actor, segs.get(0)),
                        "Cập nhật trạng thái thành công.");
                return;
            } catch (AppException e) { throw e; } catch (Exception e) { throw new RuntimeException(e); }
        }
        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002); // BR-22: Cấm xóa cứng
    }
}

// ==================== 2. SERVICE (service/SampleCatalogService.java) ====================
public class SampleCatalogService {
    private static volatile SampleCatalogService instance;
    public static SampleCatalogService getInstance() {
        if (instance == null) synchronized (SampleCatalogService.class) {
            if (instance == null) instance = new SampleCatalogService();
        }
        return instance;
    }

    public List<Map<String, Object>> list(String trangThai, String keyword) throws Exception {
        return SampleCatalogDao.getInstance().list(trangThai, keyword);
    }

    public Map<String, Object> create(AuthPrincipal actor, String maRaw, String tenRaw) throws Exception {
        if (maRaw == null || tenRaw == null) throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã hoặc tên.");
        String ma = maRaw.trim().toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            if (SampleCatalogDao.getInstance().findById(conn, ma) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã [" + ma + "] đã tồn tại.");
            }
            SampleCatalogDao.getInstance().insert(conn, ma, tenRaw.trim());
            Map<String, Object> created = SampleCatalogDao.getInstance().findById(conn, ma);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo danh mục", "TEN_BANG", ma, null, created, "Tạo mới chuẩn CRUD.");
            return created;
        });
    }
    // update() & toggleStatus() tuân theo cùng mẫu: đọc old -> validate -> update -> AuditLogDao.insert()
}

// ==================== 3. DAO (dao/SampleCatalogDao.java) ====================
public class SampleCatalogDao {
    private static volatile SampleCatalogDao instance;
    public static SampleCatalogDao getInstance() { /* Double-checked Singleton */ return instance; }

    public List<Map<String, Object>> list(String trangThai, String keyword) throws SQLException {
        String sql = "SELECT Ma, Ten, TrangThai FROM dbo.TEN_BANG WHERE (? IS NULL OR TrangThai = ?) ORDER BY Ma ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, trangThai);
            ps.setNString(2, trangThai);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("ma", rs.getString("Ma"));
                    row.put("ten", rs.getNString("Ten"));
                    row.put("trangThai", rs.getNString("TrangThai"));
                    out.add(row);
                }
            }
        }
        return out;
    }

    public void insert(Connection conn, String ma, String ten) throws SQLException {
        String sql = "INSERT INTO dbo.TEN_BANG (Ma, Ten, TrangThai) VALUES (?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ma);
            ps.setNString(2, ten);
            ps.executeUpdate();
        }
    }
}
```

---

### 2.2 CSDL SQL Server (`database/`)

Toàn bộ lược đồ nằm trong `STU_AcademicPortalDB` (`Vietnamese_CI_AS`) với **37 bảng 3NF** và **62 khóa ngoại vật lý** (`CONSTRAINT FK_*`, tất cả `ON DELETE NO ACTION ON UPDATE NO ACTION`), chia thành 6 cụm miền dữ liệu trong `database/02_ddl_37tables_62fks.sql`:

- **Cụm 1A — RBAC (4 bảng, 4 FK):** `VAI_TRO`, `QUYEN_HAN`, `VAI_TRO_QUYEN_HAN`, `TAI_KHOAN_VAI_TRO`.
- **Cụm 1B — Định danh, Thông báo & Kiểm toán (4 bảng, 5 FK):** `TAI_KHOAN`, `CAN_BO_NHAN_VIEN`, `THONG_BAO`, `AUDIT_LOG`.
- **Cụm 2 — Danh mục & Hồ sơ Đào tạo (9 bảng, 13 FK):** `KHOA`, `NGANH`, `CHUONG_TRINH_KHUNG`, `MON_HOC`, `CT_CHUONG_TRINH_KHUNG`, `DANH_MUC_CHUNG_CHI`, `GIANG_VIEN`, `LOP_HANH_CHINH`, `SINH_VIEN`.
- **Cụm 3 — Học kỳ, Phòng, LHP, Dạy bù, ĐKHP & Điểm danh (6 bảng, 10 FK):** `NAM_HOC_HOC_KY`, `PHONG_HOC`, `LOP_HOC_PHAN`, `PHIEU_DAY_BU`, `DANG_KY_VA_KET_QUA_HOC_TAP`, `BUOI_DIEM_DANH`.
- **Cụm 4 — Phách ẩn danh, Phúc khảo & Phê duyệt (4 bảng, 8 FK):** `TUI_BAI_THI`, `BAI_THI_PHACH`, `DON_PHUC_KHAO`, `TO_TRINH_PHE_DUYET`.
- **Cụm 5 — Tài chính, VietQR & Hoàn phí (3 bảng, 7 FK):** `CONG_NO_HOC_KY`, `GIAO_DICH_VIETQR`, `PHIEU_HOAN_PHI`.
- **Cụm 6 — CTSV, ĐRL, Chứng chỉ, Tốt nghiệp & Khóa luận (7 bảng, 15 FK):** `PHIEU_DIEM_REN_LUYEN`, `HOAT_DONG_CTSV`, `THAM_GIA_HOAT_DONG`, `CHUNG_CHI_SINH_VIEN`, `HO_SO_XET_TOT_NGHIEP`, `KHOA_LUAN_TOT_NGHIEP`, `DANG_KY_KHOA_LUAN`.

*(Lưu ý đối chiếu tên bảng thực tế: ĐKHP và điểm lưu chung tại `DANG_KY_VA_KET_QUA_HOC_TAP`; công nợ tại `CONG_NO_HOC_KY`; giao dịch tại `GIAO_DICH_VIETQR`; phiếu ĐRL & BHYT/cư trú tại `PHIEU_DIEM_REN_LUYEN`; điểm danh buổi học tại `BUOI_DIEM_DANH`; biểu phí học kỳ lưu trực tiếp trên các cột `DonGiaTinChi`, `PhiBHYT`, `PhiBHTN_TuNguyen`, `DonGiaCoiThi`, `DinhMucThuLaoJSON` của `NAM_HOC_HOC_KY`.)*

**5 Quy ước kỹ thuật dùng chung trên toàn CSDL:**
1. **RCSI & Snapshot Isolation (`01_create_database.sql`):** Bật `ALLOW_SNAPSHOT_ISOLATION ON` và `READ_COMMITTED_SNAPSHOT ON` cùng `RECOVERY FULL`, `PAGE_VERIFY CHECKSUM` -> truy vấn đọc (như Dashboard BI hoặc danh sách LHP ĐKHP) không bị khóa chéo bởi giao dịch ghi.
2. **Khóa lạc quan `ROWVERSION`:** Cột `dbo.LOP_HOC_PHAN.RowVersion` (`ROWVERSION NOT NULL`) là cột `ROWVERSION` duy nhất trong 37 bảng, phục vụ chống tranh chấp chỗ cuối ĐKHP (`BR-06`).
3. **Xóa mềm & Miền giá trị (`CHECK`):** Không có bất kỳ cột `IsDeleted` nào. 31/37 bảng quản lý vòng đời bằng các cột trạng thái tiếng Việt (`TrangThai`, `TrangThaiTK`, `TrangThaiHocVu`, `TrangThaiLHP`, `TrangThaiDK`, `TrangThaiDRL`, `TrangThaiCongNo`...) bị ràng buộc bởi tổng cộng **82 `CHECK` constraints** (6 bảng không có cột trạng thái: `QUYEN_HAN`, `VAI_TRO_QUYEN_HAN`, `AUDIT_LOG`, `CT_CHUONG_TRINH_KHUNG`, `BAI_THI_PHACH`, `THAM_GIA_HOAT_DONG`). Mọi cột thời gian mặc định dùng `DATETIME2(0) DEFAULT DATEADD(HOUR, 7, SYSUTCDATETIME())`.
4. **Ràng buộc duy nhất & Filtered Unique Index:** Có **16** ràng buộc `UNIQUE` cấp bảng, **24** index hiệu năng và **3 Filtered Unique Index** (cho phép nhiều giá trị `NULL`, chỉ chặn trùng khi khác `NULL`):
   - `UX_GIAO_DICH_VIETQR_MaGDNganHang` trên `GIAO_DICH_VIETQR(MaGDNganHang) WHERE MaGDNganHang IS NOT NULL` (`BR-11`)
   - `UX_HO_SO_XET_TOT_NGHIEP_SoHieuVanBang` trên `HO_SO_XET_TOT_NGHIEP(SoHieuVanBang) WHERE SoHieuVanBang IS NOT NULL`
   - `UX_DANG_KY_KHOA_LUAN_MaDK_KQHT` trên `DANG_KY_KHOA_LUAN(MaDK_KQHT) WHERE MaDK_KQHT IS NOT NULL`
5. **Nguyên tắc đặc quyền tối thiểu (`stu_api_user`) & Bất biến `AUDIT_LOG` (`03_triggers_and_security.sql`):**
   - `GRANT SELECT, INSERT, UPDATE ON SCHEMA::[dbo] TO [stu_api_user];`
   - `DENY DELETE ON SCHEMA::[dbo] TO [stu_api_user];` (`BR-22` — cấm xóa cứng ở tầng DB)
   - `DENY UPDATE, DELETE ON OBJECT::dbo.AUDIT_LOG TO [stu_api_user];` (`NFR-06`)
   - `REVOKE CONTROL` và `DENY ALTER, TAKE OWNERSHIP ON SCHEMA::[dbo] TO [stu_api_user];`
   - **Phòng thủ 2 lớp cho `AUDIT_LOG`:** Trigger `dbo.TRG_AUDIT_LOG_Immutable` (`AFTER UPDATE, DELETE`) cưỡng chế rollback và ném lỗi `50022` (`[ERR-DATA-002]`) ngay cả với tài khoản cấp cao; kết hợp `TRG_AUDIT_LOG_ValidateApprover` (`AFTER INSERT`, kiểm tra `NguoiPheDuyet` thuộc `TAI_KHOAN`, lỗi `50023`).
   - **Ngoại lệ đồng bộ bảng nối RBAC:** Vì `VAI_TRO_QUYEN_HAN` không có cột `TrangThai` và `stu_api_user` bị `DENY DELETE`, dự án cung cấp thủ tục tùy chọn `backend-java-api/sql-optional/sp_rbac_sync_role_permissions.sql` (`dbo.sp_RbacSyncRolePermissions` dùng ownership chaining, được `RbacDao.syncRolePermissions` tự gọi fallback khi gặp lỗi SQL `229`).

---

### 2.3 Frontend Cổng 1 (`frontend-portal1-web/stu-portal-web/`)

Cổng 1 gồm **18 tệp HTML** (`index.html` chuyển hướng sang `pages/login.html` + **17 trang nghiệp vụ** trong `pages/`), chạy trên **5 module JS dùng chung** (`assets/js/`) và **17 page controller JS** (`assets/js/pages/`) ánh xạ 1-1:

1. **`assets/js/config.js` (`window.STU.CONFIG` & `window.STU.Utils`):**
   - Cấu hình toàn cục: `USE_MOCK: false`, `API_BASE_URL: "http://localhost:8080/api/v1"`, `TIMEZONE_OFFSET: "+07:00"`, `CURRENT_SEMESTER: "HK1_2627"`, `IDLE_TIMEOUT_MINUTES_SV: 60`, `IDLE_TIMEOUT_MINUTES_GV: 30`, `ABSOLUTE_TIMEOUT_HOURS: 8`.
   - Bộ khóa `STORAGE_KEYS`: `TOKEN ("stu_access_token")`, `USER ("stu_current_user")`, `LAST_ACTIVITY ("stu_last_activity_at")`, `MOCK_DB ("stu_mock_db_v2_0")`, `RATE_LIMIT`, `OTP_STATE`.
   - Tiện ích `STU.Utils`: định dạng tiền/ngày (`formatVnd`, `formatDateVn`, `formatDateTimeVn`), tính tuổi động (`calcDynamicAge`), làm tròn `BR-14` (`roundGradeBR14`), quy đổi 5 mức (`toLetterGrade`), kiểm tra mật khẩu `VAL-02` (`validatePasswordVAL02`), chống XSS (`escapeHtml`), toast thông báo (`showToast`), vẽ QR dự phòng (`buildVietQrSvg`), badge màu (`statusBadgeClass`).
2. **`assets/js/apiClient.js` (`window.STU.ApiClient`):**
   - Xuất các hàm: `request`, `get`, `post`, `put`, `patch`, `postForm`, `putForm`, `downloadFile`, `touchActivity`, `getSession`, `setSession`, `clearSession`.
   - **Gắn Bearer JWT & cập nhật hoạt động:** Đọc `stu_access_token` từ `localStorage`, tự gắn `Authorization: Bearer <token>`, chỉ đặt `Content-Type: application/json` khi payload **không** phải `FormData`, và gọi `touchActivity()`.
   - **Bộ chặn tập trung `handleAuthAndFeeIntercept(status, code, path)`** (áp dụng cho cả `request()` và `downloadFile()`):
     - **`401 Unauthorized`** (trừ `/auth/login`, `/auth/forgot-password`): gọi `clearSession()` và chuyển hướng `login.html?reason=timeout`.
     - **`403` kèm `code === "ERR-AUTH-006"`**: gán nóng `session.user.feeLocked = true`, `session.user.scope = "FINANCE_ONLY"`, lưu lại `localStorage` qua `setSession()` và ép điều hướng sang `finance.html?locked=1`.
   - **`postForm(path, formData)` / `putForm(path, formData)`:** Gửi trực tiếp `FormData` ở Live mode (trình duyệt tự sinh `boundary` multipart).
   - **`downloadFile(path, fallbackFileName, openInline)`:** Gọi `fetch` kèm `Authorization: Bearer`, trích tên tệp từ header `Content-Disposition` (hỗ trợ cả RFC 5987 `filename*=UTF-8''...` lẫn `filename="..."`), tạo Blob URL (`URL.createObjectURL(blob)`), mở tab mới (`openInline=true`, fallback sang tải xuống nếu bị chặn popup) hoặc tải tệp (`<a download>`), và giải phóng Blob URL sau `60000ms`.
3. **`assets/js/authGuard.js` (`window.STU.AuthGuard`):**
   - `requireAuth({ allowWhenFeeLocked = false, requiredAnyRoles = null })`: kiểm tra lần lượt (1) có session không -> (2) vượt Absolute Timeout 8h chưa -> (3) vượt Idle Timeout (60p SV / 30p GV-CVHT) chưa + đăng ký 1 lần sự kiện `click`/`keydown` để gọi `touchActivity()` -> (4) nếu `user.feeLocked && !allowWhenFeeLocked` thì ép về `finance.html?locked=1` -> (5) kiểm tra giao nhau với `requiredAnyRoles`, thiếu quyền hiện toast `403 ERR-RBAC-001` và chuyển về `getHomePage(user)`.
   - `getHomePage(user)`: SV đang khóa học phí -> `finance.html?locked=1`; SV bình thường -> `notifications.html`; GV/CVHT -> `gv-timetable.html`.
4. **`assets/js/layout.js` (`window.STU.Layout`):**
   - `renderShell(activeKey, user)`: dựng thống nhất thanh Navbar desktop (`#stu-header`), Footer + Bottom Nav mobile (`#stu-footer`) và modal đổi mật khẩu `#changePwdModal` (`PUT /auth/change-password`), gắn sự kiện đăng xuất `#btn-logout` (`POST /auth/logout` -> `clearSession()` -> `login.html`).
   - Tự động chọn tập menu theo vai trò: `STUDENT_NAV` (9 mục), `getLecturerNav(roles)` (7 mục cho GV, thêm mục thứ 8 `cvht-portal` nếu có `ROLE_CVHT`).

---

### 2.4 Frontend Cổng 2 BFF (`frontend-portal2-admin-mvc/`)

Cổng 2 (`STU.AcademicPortal.AdminMvc`, `.NET 9.0`, không phụ thuộc NuGet ngoài) đóng vai trò **BFF** tách biệt hoàn toàn Cookie của trình duyệt khỏi JWT gọi vào Java Core API:

1. **Cơ chế Cookie Auth + Session/Internal JWT + CSRF (`Program.cs`, `AuthController.cs`, `ApiUnauthorizedFilter.cs`):**
   - **Cookie Auth:** `CookieAuthenticationDefaults.AuthenticationScheme`, cookie `STU.AdminPortal.Auth` (`HttpOnly = true`, `SameSite = Lax`, `ExpireTimeSpan = 30m`, `SlidingExpiration = true`, tuyệt đối `ExpiresUtc = +8h` lúc `SignInAsync`), `LoginPath = "/Auth/Login"`, `AccessDeniedPath = "/Auth/AccessDenied"`.
   - **Session & cầu nối Internal JWT:** Cookie session `STU.AdminPortal.Session` (`IdleTimeout = 30m`, `IsEssential = true`). Khi `POST /Auth/Login` gọi Java `POST auth/login` thành công, `AuthController` lưu JWT vào **2 nơi**: `HttpContext.Session.SetString("InternalJwt", token)` **và** một bản dự phòng trong Claim `"InternalJwt"` của cookie xác thực đã mã hóa (giúp sống sót khi restart bộ nhớ Session in-memory).
   - **Chống CSRF toàn cục:** Đăng ký `new AutoValidateAntiforgeryTokenAttribute()` vào bộ lọc MVC toàn cục trong `Program.cs` -> mọi request `POST`/`PUT`/`PATCH`/`DELETE` bắt buộc có `__RequestVerificationToken` (được Razor `FormTagHelper` tự nhúng vào mọi `<form asp-action=... method="post">`).
   - **Xử lý hết phiên `401` không ném ngoại lệ (`ApiUnauthorizedFilter`):** Khi `JavaCoreApiClient` nhận HTTP `401` từ Java Core API (trừ login/forgot-password), `FlagUnauthorizedIfNeeded` đánh dấu cờ `HttpContext.Items["ApiUnauthorized"] = true` và `HttpContext.Items["ApiUnauthorizedMessage"]`. Sau khi Action kết thúc, `ApiUnauthorizedFilter.OnActionExecutionAsync` phát hiện cờ này, gọi `Session.Clear()`, `SignOutAsync()`, ghi `TempData["Error"]` và thay kết quả thành redirect về `/Auth/Login?reason=timeout`.
   - **Chuyển đổi Mock/Live bằng DI:** Đọc `appsettings.json` (`JavaCoreApi:UseMockMode = false`, `BaseUrl = "http://localhost:8080/api/v1"`): nếu `true` đăng ký `MockJavaCoreApiClient` Singleton; nếu `false` đăng ký `AddHttpClient<IJavaCoreApiClient, JavaCoreApiClient>`.

2. **Lớp nền `Services/JavaCoreApiClient.cs`:**
   - Cấu hình `JsonSerializerOptions`: `PropertyNameCaseInsensitive = true`, `PropertyNamingPolicy = JsonNamingPolicy.CamelCase`.
   - `AttachBffHeaders(req, clientIp)`: lấy JWT từ `Session["InternalJwt"] ?? User.FindFirst("InternalJwt")`, gắn `Authorization: Bearer <jwt>` và `X-Forwarded-For: <clientIp>` (để `RateLimitFilter` phía Java đếm brute-force theo đúng IP người dùng thật chứ không phải IP máy chủ MVC).
   - 3 phương thức giao tiếp lõi:
     - `SendAsync<T>(method, relativeUrl, body, clientIp)`: gọi `SendRawAsync`, serialize JSON UTF-8, phân giải JSON Envelope `{ success, code, message, data, errors, timestamp }` sang `ApiEnvelope<T>`, chuyển lỗi timeout/mất mạng thành `504 ERR-SYS-504` / `503 ERR-SYS-503`.
     - `SendMultipartAsync<T>(method, relativeUrl, MultipartFormDataContent form, clientIp)`: đẩy form multipart (tệp `.xlsx`, `.pdf`, ảnh minh chứng) qua `SendRawAsync`.
     - `GetBinaryAsync(relativeUrl, fallbackFileName, defaultInline)`: tải luồng byte thô (PDF/XLSX/ảnh), đọc `Content-Type` và `Content-Disposition` (nhận diện `inline` vs `attachment` và tên tệp) trả về `ApiBinaryResult`.

3. **Cơ chế BFF File Proxy qua `Controllers/FilesController.cs`:**
   - Gắn `[Authorize]` cấp lớp; trình duyệt **không bao giờ** biết URL hay Bearer JWT của Java Core API mà chỉ gọi về Cổng 2:
     - **`GET /Files/Get/{*guid}`** (`FilesController.Get`): gọi `_api.DownloadFileByGuidAsync(guid)` -> Java `GET /api/v1/files/{guid}`, gắn `X-Content-Type-Options: nosniff`, giữ nguyên `Content-Disposition` (`inline`/`attachment`), trả `File(res.Bytes, contentType)`. Nếu Java trả `401` thì chuyển về `/Auth/Login?reason=timeout`.
     - **`GET /Files/ReceiptPdf/{maCongNo:long}`** (`FilesController.ReceiptPdf`): gọi `_api.DownloadReceiptPdfAsync(maCongNo)` -> Java `GET /api/v1/finance/debts/{maCongNo}/receipt-pdf`, gắn `Content-Disposition: inline; filename="BM-FIN-01_{maCongNo}.pdf"` và `nosniff`, stream thẳng PDF biên lai về trình duyệt.

---

## Phần 3: Cấu trúc RIÊNG (Đặc thù từng phân hệ & Kỹ thuật ngoại lệ)

### 3.1 Bảng phân loại toàn bộ các lớp `@WebServlet` (25 lớp triển khai 106 API FRS)

> **Thống kê thực tế:** Mã nguồn có **25** lớp gắn `@WebServlet` (**23** Servlet nghiệp vụ trong `servlet/` + **2** Servlet hạ tầng trong `web/`: `HealthServlet`, `ErrorJsonServlet`), triển khai tổng cộng **203** nhánh định tuyến HTTP cụ thể (tương ứng **105** REST API + **1** nhóm Scheduler nội bộ `API-070` = **106 API FRS** kèm các endpoint `/overview` và alias tương thích cho Cổng 1/2). Trong đó chỉ **1** Servlet thuần CRUD mềm (`RbacServlet`), **1** Servlet hỗn hợp CRUD danh mục + nghiệp vụ đặc thù (`MasterDataServlet`), và **23** Servlet còn lại đều có xử lý đặc thù.

| STT | Lớp `@WebServlet` | URL Patterns (`@WebServlet`) | Multipart | Phạm vi API FRS (Số nhánh HTTP thực tế) | Phân loại | Lý do đặc thù / Điểm cần lưu ý |
| :-: | :--- | :--- | :-: | :--- | :--- | :--- |
| 1 | `HealthServlet` (`web/`) | `/api/v1/health` | Không | Hạ tầng *(1 nhánh)* | **Có xử lý đặc thù** | Public endpoint; kiểm tra sống `DataSourceProvider.isHealthy()` (`200 UP` / `503 DEGRADED`). |
| 2 | `ErrorJsonServlet` (`web/`) | `/internal-error` | Không | Hạ tầng *(error-page)* | **Có xử lý đặc thù** | Bắt lỗi container 404/405/500/`Throwable` từ `web.xml` đổi thành JSON Envelope. |
| 3 | `AuthServlet` | `/api/v1/auth/*` | Không | `API-001`–`006` *(6 nhánh)* | **Có xử lý đặc thù** | BCrypt, phát JWT HS256/RS256, brute-force IP, JTI blacklist, OTP 6 số (10p, sai 5 lần hủy), SMTP retry backoff. |
| 4 | `AdminAccountServlet` | `/api/v1/admin/staff[/*]`, `/accounts/*`, `/overview` | Có (10MB) | `API-007`–`010`, `013` + overview *(9 nhánh)* | **Có xử lý đặc thù** | Import Excel CBNV Partial Commit (`BaoCaoDongLoi.xlsx`), cấp TK hàng loạt (`CoDoiMK=0`), ủy quyền `API-013` sang `RbacService`. |
| 5 | `RbacServlet` | `/api/v1/admin/roles[/*]` | Không | `API-011`–`012` *(5 nhánh)* | **Chuẩn CRUD** | CRUD mềm `VAI_TRO` + đồng bộ ma trận 68 quyền `VAI_TRO_QUYEN_HAN` (fallback SP `sp_RbacSyncRolePermissions` khi gặp SQL 229). |
| 6 | `NotificationAndFileServlet` | `/api/v1/notifications[/*]`, `/api/v1/files/*` | Có (12MB) | `API-014`–`017` *(5 nhánh)* | **Có xử lý đặc thù** | Upload PDF đa chế độ (multipart/Base64), cô lập 2 cấp Trường/Khoa, stream Private Storage kiểm tra sở hữu & `feeLocked` (`?token=`). |
| 7 | `AuditAndBackupServlet` | `/api/v1/admin/audit-logs[/*]`, `/backups[/*]` | Không | `API-018`–`019` *(4 nhánh)* | **Có xử lý đặc thù** | `AUDIT_LOG` chỉ đọc (chặn POST/PUT/PATCH/DELETE -> `403 ERR-DATA-002`, biên lọc ≤ 90 ngày); `BACKUP DATABASE` + fallback logical snapshot JSON. |
| 8 | `MigrationServlet` | `/api/v1/migration/*` | Có (22MB) | `API-020`–`022` *(5 nhánh)* | **Có xử lý đặc thù** | Import Go-live tuần tự 6 bước (≤ 20MB / 20.000 dòng), tính lại CPA hàng loạt, khóa vĩnh viễn không đảo ngược (`403 ERR-MIG-001`). |
| 9 | `StudentServlet` | `/api/v1/students[/*]` | Có (12MB) | `API-023`–`026`, `044` + alias TKB *(9 nhánh)* | **Có xử lý đặc thù** | `VAL-17` chỉ khi `INSERT` (miễn khi `UPDATE`), đóng băng SV `Đã tốt nghiệp` (`ERR-GRAD-002`), cấm SV tự sửa (`ERR-RBAC-003`), import ≤ 5.000 dòng, xuất mẫu `.xlsx`. |
| 10 | `AdvisorServlet` | `/api/v1/advisors/*` | Không | `API-027`–`028` *(2 nhánh)* | **Có xử lý đặc thù** | Chỉ đọc; cô lập cứng `MaCVHT == JWT.maTaiKhoan` (`403 ERR-RBAC-003`). |
| 11 | `StudentStatusServlet` | `/api/v1/student-status-requests[/*]` | Có (6MB) | `API-029` *(2 nhánh)* | **Có xử lý đặc thù** | Tạo tờ trình `DOI_TRANG_THAI_SV` bắt buộc `soQuyetDinh`/`lyDo` kèm tệp minh chứng Private Storage. |
| 12 | `LecturerServlet` | `/api/v1/lecturers[/*]` | Có (6MB) | `API-031`–`033` *(6 nhánh)* | **Có xử lý đặc thù** | Import Excel `.xlsx` Upsert + Partial Commit (≤ 5MB / 1.000 dòng), hồ sơ cá nhân ghim chặt theo JWT. |
| 13 | `MasterDataServlet` | 17 pattern (`/master-data`, `/faculties`, `/majors`, `/admin-classes`, `/rooms`, `/courses`, `/curricula`, `/semesters`, `/certificate-types`) | Có (12MB) | `API-034`–`043`, `045`–`046`, `053`–`054` *(40 nhánh)* | **Có xử lý đặc thù** *(Hỗn hợp CRUD + đặc thù)* | Phần danh mục (`faculties`, `majors`, `rooms`, `certificate-types`) theo khung **Chuẩn CRUD**; nhưng tích hợp chuyển CVHT nguyên tử (`API-037`), upload đề cương PDF + tỷ trọng `=100%` (`API-041`), khóa/nhân bản CTK `BR-24` (`API-042/043`), cấu hình lễ JSON (`API-039`) và ủy quyền `API-053/054` sang `PlanningService`. |
| 14 | `PlanningServlet` | `/api/v1/planning`, `/course-sections[/*]`, `/timetables/me`, `/makeup-classes[/*]` | Có (6MB) | `API-047`–`052`, `058`–`059` *(13 nhánh trực tiếp + chuyển tiếp 6 nhánh)* | **Có xử lý đặc thù** | Động cơ trùng lịch 3D (`BR-07`), kiểm tra sức chứa (`ERR-PLAN-002`), TKB hợp nhất (chuẩn + dạy bù − lễ), tờ trình hủy lớp, và chuyển tiếp nội bộ bằng `NamedDispatcher` sang `AttendanceAndMidtermServlet`. |
| 15 | `RegistrationServlet` | `/api/v1/registrations[/*]` | Không | `API-055`–`057` *(3 nhánh)* | **Có xử lý đặc thù** | RCSI, gán nhãn tự động (`Học mới`/`Học lại`/`Học cải thiện`/chặn B-A), 3 điều kiện `BR-05`, khóa lạc quan `RowVersion` (`409 ERR-REG-002`), hủy mềm trả sĩ số. |
| 16 | `FinanceServlet` | `/api/v1/finance[/*]`, `/vietqr-transactions[/*]`, `/health-insurance[/*]` | Có (6MB) | `API-060`–`069`, `071`–`072` *(18 nhánh)* | **Có xử lý đặc thù** | VietQR EMVCo Method 12 (`ERR-FIN-001`), upload ảnh BHYT/biên lai, đối soát 24h LV (`ERR-FIN-002` + mở khóa `BR-23`), xuất `BM-FIN-01.pdf` (OpenPDF), xuất thù lao `.xlsx` (POI), khóa biểu phí (`ERR-FIN-003`). |
| 17 | `AttendanceAndMidtermServlet` | `/api/v1/lecturer/classes`, `/attendance[/*]` + đích `NamedDispatcher` | Không | `API-073`–`076` *(7 nhánh)* | **Có xử lý đặc thù** | Điểm danh quy đổi `FLOOR(SoLanTre/2)` (`BR-12`) & gắn cờ cấm thi `>20%`, khóa điểm danh/QT-GK bất biến (`409 ERR-EXAM-002`), bắt buộc đủ 100% điểm trước khi khóa. |
| 18 | `ExamServlet` | `/api/v1/exams[/*]`, `/students/me/exam-schedules`, `/students/me/transcript` | Có (6MB) | `API-078`–`087` *(16 nhánh)* | **Có xử lý đặc thù** | Exact-path override dưới `/students/me/*`; chia phòng/xuất `BM-EXAM-01.xlsx`, sinh phách ẩn danh, chấm phách 5 cột (`BR-13` + `BM-EXAM-02.xlsx`), khóa 100% túi (`ERR-EXAM-001`), ghép phách + tính lại CPA (`BR-14`). |
| 19 | `AppealAndApprovalServlet` | `/api/v1/grade-appeals[/*]`, `/approvals[/*]` | Có (32MB) | `API-030`, `077`, `088`–`089` *(8 nhánh)* | **Có xử lý đặc thù** | Hạn 7 ngày phúc khảo (`ERR-EXAM-003`), 1 lần/môn (`ERR-EXAM-004`), upload tối đa 5 tệp minh chứng, động cơ duyệt 2 cấp TP.ĐT -> BGH (`API-077`) kiểm tra SoD (`ERR-RBAC-002`) + manifest JSON tới 5.000 dòng. |
| 20 | `CtsvServlet` | `/api/v1/ctsv[/*]`, `/drl[/*]`, `/students/me/ctsv`, `/students/me/residence` | Có (12MB) | `API-090`–`095` *(23 nhánh)* | **Có xử lý đặc thù** | Khởi tạo sàn 70đ, 2 luồng import Excel Partial Commit (SHCD/SK & CTXH cộng trần 20đ `BR-19`), upload VNeID/M5, ĐRL 3 cấp chống nhảy cóc (`ERR-CTSV-001`), xuất `BM-CTSV-01.xlsx`. |
| 21 | `CertificateServlet` | `/api/v1/certificates[/*]` | Có (6MB) | `API-096`–`098` *(5 nhánh)* | **Có xử lý đặc thù** | Upload ảnh/PDF chứng chỉ quốc tế vào Private Storage, xác minh CV.PĐT, lập tờ trình 2 cấp cấp phát chứng chỉ nội bộ hàng loạt. |
| 22 | `EvaluationServlet` | `/api/v1/evaluations[/*]` | Không | `API-099` *(2 nhánh)* | **Có xử lý đặc thù** | Động cơ xét hàng loạt (`<60s / 5.000 SV`): Cảnh báo, Buộc thôi học, Học bổng (chỉ học kỳ `Chính`, `BR-20`) và Tiền tốt nghiệp động theo CTK (độc lập học kỳ). |
| 23 | `ThesisServlet` | `/api/v1/theses[/*]` | Không | `API-100`–`103` *(9 nhánh)* | **Có xử lý đặc thù** | Đợt khóa luận tách khỏi học kỳ (`DotSo 1..12`), chặn nếu `CoDatTienTN = 0` (`ERR-GRAD-001`), ID số nguyên tất định từ khóa phức hợp bằng CRC32 (`computeThesisRegIntId`), GVHD cho bảo vệ (từ chối -> `0.0/F`), khóa điểm đồng bộ CPA `UNION ALL`. |
| 24 | `GraduationServlet` | `/api/v1/graduations[/*]`, `/students/me/graduation-progress` | Không | `API-104`–`105` *(4 nhánh)* | **Có xử lý đặc thù** | Xét hàng loạt 4 điều kiện động theo niên khóa/CTK, lưu snapshot `NguongApDungJSON` + `DatDK1..4`, lập tờ trình 2 cấp TP.ĐT -> BGH cấp số hiệu văn bằng & đóng băng vĩnh viễn (`ERR-GRAD-002`). |
| 25 | `AnalyticsServlet` | `/api/v1/analytics[/*]` | Không | `API-106` *(1 nhánh)* | **Có xử lý đặc thù** | Dashboard BI (`EXEC-01`): chỉ thống kê VietQR đã xác nhận & điểm đã khóa, mặt nạ khối widget `BiWidgetScope` theo vai trò, RCSI không khóa bảng, cache bộ nhớ TTL 30 giây (`?refresh=true`). |

---

### 3.2 6 Nhóm cơ chế riêng trên Backend Java

#### Nhóm 1: Bảo mật & Phiên (`security/`, `service/AuthService.java`, `dao/AuthDao.java`)
- **JWT HS256 (hỗ trợ tùy chọn RS256):** `security/JwtService.java` (`issueToken`, `parseAndVerify`). Mặc định ký `SignatureAlgorithm.HS256` bằng secret từ `STU_JWT_SECRET`/`jwt.secret` (băm SHA-256 nếu `< 32` byte); hỗ trợ `RS256` nếu cấu hình đủ cặp PEM. Payload lưu: `jti`, `iss="stu-academic-portal-api"`, `sub`, `maTaiKhoan`, `roles`, `permissions`, `maKhoa`, `feeLocked`, `scope`, `issuedAt`, `idleTimeoutMinutes` (**60 phút** nếu chỉ có `ROLE_SINHVIEN`, **30 phút** cho CBNV/GV/đa vai trò), `idleExpiry`, `absoluteExpiry` (**8 giờ**).
- **Quản lý phiên, Blacklist & Brute-force IP (`security/SessionSecurityStore.java`):**
  - 5 `ConcurrentHashMap` an toàn đa luồng: `blacklistedTokens` (`blacklistToken`, `isBlacklisted`), `activeSessions` (`registerSession`, `checkAndTouchIdleSession`), `loginIpBuckets`, `otpAccountBuckets`, `otpIpBuckets`.
  - **Chặn IP brute-force > 10 lần sai/phút:** `recordLoginFailure(clientIp)` cắt cửa sổ trượt `60.000ms`; khi số lần sai vượt `MAX_LOGIN_FAILS_PER_MINUTE = 10` (tức lần sai thứ **11** trong 60 giây), đặt `blockedUntilMs = now + 60.000ms` và ném `429 ERR-AUTH-003` (`BaseApiServlet.writeError` tự gắn `Retry-After: 60`). Các request kế tiếp trong 60 giây bị `RateLimitFilter.doFilter` chặn sớm và trả `Retry-After: <remainingSec>`. Đăng nhập đúng gọi `resetLoginFailures(clientIp)`.
  - **Giới hạn gửi OTP (`VAL-03`):** `checkAndConsumeOtpQuota(maTK, clientIp)` ép 4 hạn mức (ném `429 ERR-AUTH-005`): giãn cách 60 giây/TK, ≤ 3 lần/15p/TK, ≤ 5 lần/24h/TK, ≤ 10 lần/15p/IP.
- **OTP hiệu lực 10 phút & sai 5 lần tự hủy:** Lưu bền vững tại SQL Server trên `TAI_KHOAN` (`MaOTPHash` BCrypt cost 10, `HanOTP = now + 10 phút`, `SoLanSaiOTP`), thực thi tại `AuthService.requestForgotPasswordOtp` & `AuthService.resetPasswordWithOtp` (`service/AuthService.java:245-319`) gọi `AuthDao.recordWrongOtpAttempt(conn, maTK, nextWrong, invalidate)`. Khi `nextWrong >= 5`, câu SQL gán `MaOTPHash = NULL, HanOTP = NULL` để hủy mã ngay lập tức và trả `400 ERR-AUTH-004`. Email gửi qua `SmtpEmailService.sendOtpEmail` (retry 2 lần exponential backoff `3s -> 6s`, lỗi trả `503 ERR-SYS-001`; chế độ local `mail.devMode=true` in mã OTP ra log Tomcat).
- **Khóa cổng học phí `feeLocked` (`BR-23`):** `AuthAndRbacFilter.doFilter` đọc realtime `TAI_KHOAN.CoKhoaCongHocPhi`. Nếu `= 1`:
  - Chỉ cho phép danh sách trắng `isAllowedWhenFeeLocked(method, path)`: `/api/v1/finance*`, `/api/v1/vietqr-transactions*`, `/api/v1/health-insurance*`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me`, `PUT /api/v1/auth/change-password`, và `GET /api/v1/files/*` (có lớp kiểm tra thứ 2 trong `NotificationAndFileService.authorizeAndLocateFile`: chỉ mở tệp liên quan tài chính/BHYT). Mọi đường dẫn khác (kể cả `/notifications`, `/students/me/profile`, `/registrations`) bị chặn **`403 ERR-AUTH-006`**.
  - Thu hẹp `AuthPrincipal.permissions` chỉ còn giao với `FINANCE_LOCK_ALLOWED_PERMISSIONS` (`AUTH_SELF_PWD`, `FIN_DEBT_SELF_VIEW`, `FIN_VIETQR_SUBMIT`, `BHYT_SUBMIT_SELF`) và gán `scope = "FINANCE_ONLY"`.
- **Kiểm tra 68 `MaQuyen` RBAC động:** `AuthDao.loadRealtimeAuthState` JOIN sống `TAI_KHOAN_VAI_TRO -> VAI_TRO -> VAI_TRO_QUYEN_HAN` (`TrangThai = N'Đang áp dụng'`) trên mọi request (thay đổi phân quyền ở `UC-04` có hiệu lực ngay không cần đăng nhập lại). Mỗi Servlet/Service kiểm tra bằng `AuthAndRbacFilter.requirePermission` / `requireAnyPermission` (`403 ERR-RBAC-001`).

#### Nhóm 2: Transaction & Tranh chấp đồng thời (`service/RegistrationService.java`, `dao/RegistrationDao.java`, `config/DataSourceProvider.java`)
- **Luồng ĐKHP khóa lạc quan (`POST /api/v1/registrations`, `API-056`):**
  1. `RegistrationService.registerCourseSection` giải mã chuỗi Base64/Hex `rowVersion` (8 byte) qua `ValidationUtil.decodeRowVersionOrThrow`.
  2. Mở giao dịch JDBC duy nhất qua `DataSourceProvider.inTransaction(conn -> ...)` (`conn.setAutoCommit(false)`).
  3. Đọc `SINH_VIEN`, `LOP_HOC_PHAN` (kèm `RowVersion`), `NAM_HOC_HOC_KY`, lịch sử điểm đã khóa và các lớp đã ĐK trong kỳ; chạy lần lượt `RegistrationRuleEvaluator.validateStudentEligibilityAndPeriod` và `evaluateRegistrationRules` (chặn cải thiện B/A `ERR-REG-005`, kiểm tra đúng **3 điều kiện `BR-05`** và **tuyệt đối không xét môn tiên quyết**: chỗ trống `ERR-REG-002`, không trùng môn & không trùng TKB 3D qua `ScheduleConflictUtil.has3DOverlap` `ERR-REG-003`, trần `30` TC bình thường / `15` TC cảnh báo `ERR-REG-004`).
  4. Thực thi cập nhật nguyên tử có điều kiện tại `RegistrationDao.incrementSeatWithRowVersion(conn, maLHP, expectedRowVersion)`:
     ```sql
     UPDATE dbo.LOP_HOC_PHAN
     SET SiSoHienTai = SiSoHienTai + 1
     WHERE MaLHP = ? AND RowVersion = ? AND SiSoHienTai < SiSoToiDa AND TrangThaiLHP = N'Mở đăng ký'
     ```
  5. Kiểm tra số dòng ảnh hưởng (`executeUpdate()`): nếu `affected == 0` -> ném `AppException.of(ErrorCodes.ERR_REG_002)` (**HTTP `409 Conflict`**) -> khối `catch` trong `DataSourceProvider.inTransaction` tự động gọi `conn.rollback()`.
  6. Nếu `affected == 1`: gọi `RegistrationDao.upsertActiveRegistration` (chèn mới hoặc kích hoạt lại dòng đã hủy mềm trong `DANG_KY_VA_KET_QUA_HOC_TAP`), gọi `RegistrationDao.recalculateAndSyncProvisionalTuition` (tính lại công nợ tạm tính trên `CONG_NO_HOC_KY`), rồi `inTransaction` gọi `conn.commit()` và trả về `rowVersion` mới.
- **Các giao dịch đa bảng nguyên tử khác cũng dùng `DataSourceProvider.inTransaction`:** `RegistrationService.cancelRegistration` (hủy mềm + trừ sĩ số + tính lại công nợ), `PlanningService.lockSemesterRegistrations` (chốt kỳ + chốt biểu phí + sinh công nợ), `MasterDataService.changeClassAdvisor` (đổi CVHT + cấp/thu hồi `ROLE_CVHT` + bàn giao phiếu ĐRL chờ duyệt), `FinanceService.reconcileVietQr` (đối soát + gạch nợ + mở khóa cổng + lưu PDF biên lai), `ExamService.mergeAndPublishSection` (ghép phách + khóa điểm + tính lại CPA), `AppealAndApprovalService.decideApproval` (duyệt tờ trình + thực thi tác động miền + ghi `AUDIT_LOG`).

#### Nhóm 3: Nghiệp vụ & Luật ràng buộc riêng
1. **`VAL-17` Phân biệt `INSERT` vs `UPDATE`:**
   - **Tầng CSDL (`database/03_triggers_and_security.sql`):** Trigger `dbo.TRG_SINHVIEN_ValidateMaSV_Insert` gắn **`AFTER INSERT`** (cố ý miễn trừ `UPDATE`), kiểm tra `LEFT(MaSV, 5) == KyHieuBacHe + MaSoKhoa + RIGHT(NienKhoa, 2)`, sai ném lỗi `50017` (`BaseApiServlet` đổi thành `422 ERR-VAL-002`).
   - **Tầng Java (`service/StudentService.java`, `dao/MigrationDao.java`, `common/ValidationUtil.java`):** `StudentService.createStudent` gọi `validateStudentCodeOnInsert` (và `MigrationDao.upsertStep2Student` khi tạo mới) -> `422 ERR-VAL-002`. Ngược lại, `StudentService.updateStudent` gọi `validateStudentUpdateEligibility` (đóng băng SV `'Đã tốt nghiệp'` bằng `409 ERR-GRAD-002`, cấm đổi trực tiếp `TrangThaiHocVu` bằng `400 ERR-VAL-001`) và **miễn trừ `VAL-17`** để SV chuyển lớp/ngành hoặc đi học lại sau `'Bảo lưu'` giữ nguyên `MaSV` cũ.
2. **Công thức học phí bắt buộc `SoTinChi * DonGiaTinChi * HeSoHocPhi`:**
   - Hàm duy nhất chuẩn hóa tại `common/RegistrationRuleEvaluator.java#calculateTuitionVnd(soTinChi, donGiaTinChi, heSoHocPhi)` (làm tròn `RoundingMode.HALF_UP` về đồng VND nguyên; mặc định `HeSoHocPhi = 1.00` nếu null/<=0).
   - Được gọi thống nhất tại: `RegistrationService` (ước tính tạm), `RegistrationDao.recalculateAndSyncProvisionalTuition` (`CONG_NO_HOC_KY.HocPhiTC`), `PlanningDao.lockSemesterAndGenerateDebts` (chốt công nợ), `FinanceDao.computeRegisteredTuitionVnd` & `listCourseTuitionBreakdown`, `FinanceService.applySinglePolicyExemption` & `computeTongPhaiThu`, và `AppealAndApprovalDao.cancelSectionAfterLockWithRefunds` (tính `PHIEU_HOAN_PHI.SoTienHoan`).
3. **Tính điểm, Điểm danh `BR-12`, Làm tròn `BR-14` & CPA:**
   - `common/GradeCalculationUtil.java`: `calculateAttendance` quy đổi `FLOOR(SoLanTre / 2)` buổi vắng KP, `TyLeVang > 20.00%` gắn cờ cấm thi `CoCamThi = 1`; `parseWeights` kiểm tra `QT + GK + CK == 100` (`422 ERR-PLAN-004`); `computeFinalGrade` nhân tỷ trọng bằng `BigDecimal`, làm tròn `HALF_UP` đúng 1 chữ số thập phân (`4.95 -> 5.0`, `4.84 -> 4.8`) qua `ValidationUtil.roundGradeHalfUp1`, quy đổi thang 5 mức không có dấu `+` (`A=4.0 >=8.5`, `B=3.0 >=7.0`, `C=2.0 >=5.5`, `D=1.0 >=4.0`, `F=0.0 <4.0`, ép `0.0/F` nếu cấm thi/vắng thi).
   - `ExamDao.recalculateAndPersistStudentCpa`: tổng hợp `UNION ALL` giữa học phần đã `CoKhoaDiem = 1` (`DANG_KY_VA_KET_QUA_HOC_TAP`) và khóa luận đã khóa điểm (`DANG_KY_KHOA_LUAN`), lấy `MAX(DiemHe4)` theo từng `MaMonHoc` để không tính trùng tín chỉ khi học lại/cải thiện, rồi cập nhật `SINH_VIEN.TinChiTichLuy` và `CPA_ToanKhoa` (`roundCpaHalfUp2`).
4. **Tách quyền Lập/Duyệt Bất kiêm nhiệm (SoD) trên Tờ trình:**
   - Bảo vệ 2 lớp: `CHECK` constraint DB (`CK_TOTRINH_SoD_TPDT`, `CK_TOTRINH_SoD_BGH`, `CK_DKKL_SoD_GVPB`) và hàm Java `GradeCalculationUtil.assertNotSelfApproval(approverAccount, creatorAccount)` -> ném **`403 ERR-RBAC-002`** ngay đầu `AppealAndApprovalService.decideApproval` (`service/AppealAndApprovalService.java`).
   - Kiến trúc tách 2 DAO bổ trợ nhau: `ApprovalDao` quản lý CRUD/chuyển trạng thái `TO_TRINH_PHE_DUYET` (dùng chung cho 7 Service), còn `AppealAndApprovalDao` quản lý `DON_PHUC_KHAO` và thực thi toàn bộ tác động nghiệp vụ khi tờ trình được phê duyệt (đổi trạng thái SV, cảnh báo/buộc thôi học, hủy lớp + sinh `PHIEU_HOAN_PHI`, mở khóa sửa điểm + tính lại CPA, cấp chứng chỉ nội bộ, công nhận tốt nghiệp + cấp số hiệu văn bằng).
5. **Chống nhảy cóc ĐRL 3 cấp (`CtsvService`, `CtsvDao`, `DrlAndEvaluationUtil`):**
   - Khởi tạo sàn `DiemSan = 70` (`initFloor70` -> `batchInitFloor70`), tính trừ Mục 2 bằng `DrlAndEvaluationUtil.calculateDiemTruMuc2` (`-10` SHCD, `-5` khám SK, `-10` cư trú quá hạn, tối đa `25`, **tuyệt đối không trừ vì nợ học phí/BHYT**), cộng Mục 3 trần `20đ/kỳ` (`addDiemCongMuc3Capped`) trong khi `SINH_VIEN.TongNgayCTXH` cộng dồn không trần (`addCtxhDaysUncapped`).
   - Máy trạng thái cưỡng chế tuần tự:
     - **Cấp 1 (SV):** `submitMyDrlLevel1` chỉ nhận trạng thái `{'Khởi tạo sàn 70đ', 'SV đang chấm', 'Sinh viên đang chấm'}` (khác -> `409 ERR-CTSV-001`), kiểm tra khung 5 mục `VAL-07` (`validateAndSumFiveCriteria`), nộp chuyển sang `'Chờ CVHT duyệt'`.
     - **Cấp 2 (CVHT):** `cvhtDecideDrl` kiểm tra đúng lớp chủ nhiệm (`403 ERR-RBAC-003`) và trạng thái bắt buộc `'Chờ CVHT duyệt'` (khác -> `409 ERR-CTSV-001`); trả về `'Sinh viên đang chấm'` hoặc duyệt lên `'Chờ CTSV chốt'`.
     - **Cấp 3 (CTSV):** `ctsvLockSingleDrl` và `ctsvLockSemesterDrl` chỉ chấp nhận phiếu đang ở `'Chờ CTSV chốt'`; mọi nỗ lực chốt nhảy cóc phiếu chưa qua CVHT đều bị chặn **`409 ERR-CTSV-001`**. Khi chốt chuyển `'Đã chốt cấp Trường'` và xếp 6 bậc (`Xuất sắc/Tốt/Khá/Trung bình/Yếu/Kém`).
6. **Batch xét tốt nghiệp 4 điều kiện động theo niên khóa (`GraduationService`, `GraduationDao`, `DrlAndEvaluationUtil`):**
   - `GraduationService.runGraduationBatch` (`API-104`, tách hoàn toàn khỏi `NAM_HOC_HOC_KY`) tải dữ liệu hàng loạt không N+1 qua 6 hàm của `GraduationDao` (`loadCandidates`, `loadCurriculumCoursesByCtk`, `loadBestCourseGradesByStudent`, `loadStudentsWithPassedLockedThesis`, `loadRequiredCertsByMajorCohort`, `loadStudentCertificates`).
   - Hàm `DrlAndEvaluationUtil.evaluateGraduation4Conditions` kiểm tra đồng thời 4 điều kiện đọc động từ `CHUONG_TRINH_KHUNG(MaCTK)` và `DANH_MUC_CHUNG_CHI(MaNganh, NienKhoaApDung)`:
     1. **`DatDK1_TinChi`:** `TinChiTichLuy >= TongTinChiChuan`.
     2. **`DatDK2_MonBatBuoc_CPA`:** Đạt 100% môn `Bắt buộc` (`MAX(DiemHe4) >= 1.0`, trong đó học phần Khóa luận `*499` thỏa mãn khi có Khóa luận đã khóa điểm đạt OR đạt môn OR đạt toàn bộ môn thay thế `CoMonThayTheTN = 1`) **VÀ** `CPA_ToanKhoa >= CPA_ToiThieuTN`.
     3. **`DatDK3_CTXH`:** `TongNgayCTXH >= SoNgayCTXH_ToiThieu`.
     4. **`DatDK4_ChungChi`:** Đạt 100% chứng chỉ đầu ra bắt buộc (`CoBatBuoc = 1`, trạng thái SV thuộc `{'Hợp lệ', 'Đã cấp phát'}`).
   - Ghi nhận đồng loạt vào `HO_SO_XET_TOT_NGHIEP` kèm snapshot `NguongApDungJSON` (`batchUpsertGraduationRecords`, bỏ qua SV đã tốt nghiệp) và tự lập tờ trình 2 cấp TP.ĐT -> BGH chỉ cho danh sách đạt đủ 4/4 điều kiện.

#### Nhóm 4: Upload Multipart, Magic Bytes & Import Partial-Commit (`common/FileStorageService.java`, `common/ValidationUtil.java`, `common/ExcelReportUtil.java`)
- **Kiểm tra Magic Bytes & Lưu Private Storage (`FileStorageService`):**
  - 13 Servlet gắn `@MultipartConfig` (`AdminAccountServlet`, `AppealAndApprovalServlet`, `CertificateServlet`, `CtsvServlet`, `ExamServlet`, `FinanceServlet`, `LecturerServlet`, `MasterDataServlet`, `MigrationServlet`, `NotificationAndFileServlet`, `PlanningServlet`, `StudentServlet`, `StudentStatusServlet`).
  - `FileStorageService.validateBytes` kiểm tra dung lượng theo 16 nhóm `FileCategory` (`400 ERR-FILE-002`), kiểm tra đuôi tệp và chữ ký nhị phân thật (`400 ERR-FILE-001`): PDF `%PDF-` (`25 50 44 46 2D`), JPEG (`FF D8 FF`), PNG (`89 50 4E 47 0D 0A 1A 0A`), Excel `.xlsx` OOXML (ZIP `50 4B 03 04` đồng thời chứa cả `[Content_Types].xml` và `xl/workbook.xml`).
  - `FileStorageService.store` đổi tên tệp sang `<prefix>_<UUID>.<ext>`, chống path traversal (`validateSafeGuidFileName` + `targetPath.startsWith(baseDir)`), lưu vào 7 thư mục con trong `private-storage/` ngoài `webapp/`.
- **6 luồng Import Excel Partial-Commit sinh `BaoCaoDongLoi.xlsx` (trên 5 Service):**
  1. `AdminAccountService.importStaffExcel` (`API-008`, ≤ 5MB / 1.000 dòng)
  2. `StudentService.importStudentsExcel` (`API-024`, ≤ 10MB / 5.000 dòng, kiểm tra `VAL-17` từng dòng)
  3. `LecturerService.importLecturersExcel` (`API-032`, ≤ 5MB / 1.000 dòng, Upsert theo `MaGV`)
  4. `MigrationService.importStepExcel` (`API-020`, 6 bước Go-live tuần tự, bước 2 ≤ 10MB / 5.000 dòng, các bước khác ≤ 20MB / 20.000 dòng)
  5. `CtsvService.importDisciplineExcel` (`API-090`, ≤ 10MB / 5.000 dòng, SHCD & Khám SK)
  6. `CtsvService.importActivityParticipantsExcel` (`API-092`, ≤ 5MB / 2.000 dòng, bỏ qua trùng khóa PK `skippedDuplicates`)
- **Cơ chế Partial-Commit & Báo cáo lỗi:** Đọc sheet đầu qua `ExcelReportUtil.readFirstSheetRows(bytes, maxRows)`. Từng dòng chạy trong **một transaction riêng** (`DataSourceProvider.inTransaction`): dòng hợp lệ commit độc lập; dòng lỗi bắt ngoại lệ gom vào danh sách `ExcelReportUtil.ImportErrorRow`. Cuối lô, nếu có ít nhất 1 dòng lỗi, hệ thống gọi `ExcelReportUtil.buildErrorReportXlsx(title, errorRows)` (5 cột: `Dòng Excel`, `Mã định danh`, `Thông tin ngữ cảnh`, `Mã lỗi`, `Chi tiết lỗi`), lưu vào `private-storage/reports/BaoCaoDongLoi_<UUID>.xlsx` qua `FileStorageService.storeGeneratedReport` (ghi nhớ chủ sở hữu trong `generatedReportOwners`) và trả về `errorReportFileGuid` + URL tải `/api/v1/files/{guid}`.

#### Nhóm 5: Sinh tệp nhị phân & VietQR
- **OpenPDF — Biên lai điện tử `BM-FIN-01.pdf` (`common/ReceiptPdfGenerator.java`):**
  - `generateReceiptPdf(ReceiptData)` tạo tài liệu PDF A4 (`com.lowagie.text.*`), nhúng font TTF Unicode tiếng Việt (`BaseFont.IDENTITY_H`, `EMBEDDED` dò `arial.ttf`/`tahoma.ttf`/`DejaVuSans.ttf`, fallback an toàn Helvetica bỏ dấu). Sinh tự động khi Kế toán đối soát `CONFIRM_FULL` trong `FinanceService.reconcileVietQr` (lưu vào `private-storage/sensitive/`) và xuất trực tiếp (hoặc sinh on-demand) tại `GET /api/v1/finance/debts/{maCongNo}/receipt-pdf` (`FinanceService.getReceiptPdf`).
- **Apache POI (`XSSFWorkbook`) — 5 biểu mẫu Excel nghiệp vụ (ngoài `BaoCaoDongLoi.xlsx`):**
  - **`BM-EXAM-01.xlsx`** (Danh sách phòng thi 14 cột, tô nổi bật `CoCamThi` vs `CoCamKetHocPhi`): `GradeCalculationUtil.buildBmExam01Xlsx` gọi từ `ExamService.exportBmExam01Xlsx` (`GET /api/v1/exams/bags/{maTui}/bm-exam-01` & `/course-sections/{maLHP}/bm-exam-01`).
  - **`BM-EXAM-02.xlsx`** (Bảng chấm phách **ẩn danh tuyệt đối 5 cột**: `STT`, `MaTuiBaiThi`, `SoPhachAnDanh`, `DiemThiPhach / VangThi`, `GhiChuBaiThi` — 0 cột định danh SV): `GradeCalculationUtil.buildBmExam02Xlsx` gọi từ `ExamService.exportBmExam02Xlsx` truy vấn độc lập `ExamDao.listBlindPapersStrictlyAnonymous` (`GET /api/v1/exams/bags/{maTui}/grades/export`).
  - **`BM-CTSV-01.xlsx`** (Bảng tổng hợp ĐRL 3 cấp 22 cột): `DrlAndEvaluationUtil.buildBmCtsv01Xlsx` gọi từ `CtsvService.exportBmCtsv01Xlsx` (`GET /api/v1/drl/semesters/{maHK}/export`).
  - **2 tệp POI bổ sung trên tầng Service:** `StudentService.buildStudentImportTemplateXlsx` (`MauImport_TanSinhVien_STU.xlsx`, 14 cột) và `FinanceService.exportPayrollXlsx` (`BangQuyetToanThuLao_<maHK>.xlsx`, 14 cột).
- **VietQR EMVCo Napas247 Method 12 (`common/VietQrEmvCoUtil.java`):**
  - `generateReference(maHocKy, maSV)` sinh mã tham chiếu `VAL-12` (`STU{compactHK}{MaSV}{4_RANDOM}`, ≤ 30 ký tự).
  - `buildEmvCoNapas247Payload(bankBin, accountNo, amountVnd, ref)` đóng gói chuẩn TLV EMVCo (`00=01`, `01=12` Dynamic QR Method 12, `38` AID `A000000727` + BIN/STK + `QRIBFTTA`, `53=704` VND, `54=số tiền`, `58=VN`, `62.08=nội dung CK`, `6304` + mã kiểm tra `computeCrc16Ccitt` đa thức `0x1021`, khởi tạo `0xFFFF`). Đồng thời tạo `vietQrImageUrl` qua `buildQuickLinkImageUrl`.

#### Nhóm 6: Tác vụ chạy nền (Scheduler) — 2 lớp `@WebListener` song song (`scheduler/`)

> **Điểm đối chiếu mã nguồn quan trọng:** Trong `vn.edu.stu.portal.scheduler/` có **cả 2 lớp** đều gắn `@WebListener` và cùng chạy trên Tomcat 9 với hai trách nhiệm tách biệt:

| Lớp `@WebListener` | Thread Pool | Tên Job / Hàm thực thi | Lịch chạy (`Asia/Ho_Chi_Minh`) | Tác vụ thực tế gọi xuống tầng dưới |
| :--- | :--- | :--- | :--- | :--- |
| **`PortalSchedulerContextListener`** | Single-thread (`stu-portal-scheduler`) | Khởi tạo/Hủy vòng đời + **Housekeeping Job** | Định kỳ **mỗi 5 phút** (delay đầu 5p) | Khởi tạo `AppConfig`, `JwtService`, `FileStorageService`, `DataSourceProvider.init()` khi start (và `shutdown()` khi stop). Dọn dẹp định kỳ `SessionSecurityStore.getInstance().evictExpired()` (xả JWT blacklist, phiên idle và bucket rate-limit quá hạn). |
| **`PortalSchedulerListener`** *(tắt/bật qua `AppConfig.isSchedulerEnabled()`, mỗi job khóa chống chạy chồng bằng `AtomicBoolean`)* | 4 threads (`stu-portal-bg-job-1..4`) | **Job 1:** `scanOverdueFeeLock00h()` (`API-070`, `BR-23`) | Hằng ngày **00:00:00** (+ chạy bù sau khởi động `30s`) | `FinanceService.runScanOverdueFeeLock00h()` -> Quét công nợ quá hạn (`WorkingHoursCalculator.isPastTuitionDeadline`), bật `TAI_KHOAN.CoKhoaCongHocPhi = 1` cho SV chưa nộp biên lai đúng hạn (`<= 23:59:59`), **tuyệt đối không sửa `CoCamThi`**. |
| *(nt)* | *(nt)* | **Job 2:** `markOverdue24hWorkingHours()` (`API-070`, `BR-11`) | Định kỳ **mỗi 15 phút** (delay đầu `1p`) | `FinanceService.runMarkOverdue24hWorkingHours()` -> Dùng `WorkingHoursCalculator.isOverdue24hWorkingHours` (trừ T7, CN & `LichNghiLeJSON`) gắn `GIAO_DICH_VIETQR.CoQuaHan24h = 1` cho giao dịch chờ đối soát `> 24.0h` hành chính. |
| *(nt)* | *(nt)* | **Job 3:** `autoTransitionExpiredDrlLevel1()` (`UC-39`, `BR-17`) | Hằng ngày **00:05:00** (+ chạy bù `45s`) | `CtsvService.runAutoTransitionExpiredDrlLevel1Job()` -> Trừ `-10đ` cư trú quá hạn (`hanCuTru`) và tự chuyển phiếu ĐRL quá hạn Cấp 1 (`hanCap1SV`) sang `'Chờ CVHT duyệt'` với điểm `CLAMP(70 - DiemTruMuc2 + MIN(20, DiemCongMuc3), 0, 100)`. |
| *(nt)* | *(nt)* | **Job 4:** `autoOpenDefaultThesisBatches()` (`UC-42`, `API-100`) | Hằng ngày **00:10:00** (+ chạy bù `60s`) | `ThesisService.runAutoOpenDefaultThesisBatchesJob()` -> Tự khởi tạo/mở idempotent 2 đợt khóa luận mặc định trong năm (Đợt 1 ngày `'05-01'`, Đợt 2 ngày `'11-01'`). |

---

### 3.3 Điểm riêng biệt trên 2 Cổng Frontend

#### A. Điểm đặc thù trên Cổng 1 (`frontend-portal1-web/stu-portal-web/`)
1. **Vòng đời khóa & tự động mở khóa menu theo `feeLocked`:**
   - Khi đăng nhập (`pages/loginPage.js`): nếu `res.data.feeLocked === true`, đẩy thẳng sang `finance.html?locked=1`.
   - Khi đang mở trang khác: `authGuard.js` kiểm tra trước lúc tải trang; nếu bị khóa đột xuất giữa phiên, `apiClient.js#handleAuthAndFeeIntercept` bắt `403 ERR-AUTH-006`, bật `feeLocked=true`, `scope="FINANCE_ONLY"` và ép chuyển về `finance.html?locked=1`.
   - Tại thanh điều hướng (`layout.js#renderShell`): khóa mọi mục menu trừ `finance` (`href="#"`, class `.fee-locked-link`, đổi icon thành `bi-lock-fill` trên cả desktop navbar và mobile bottom nav).
   - **Tự mở khóa tức thì không cần đăng nhập lại (`pages/financePage.js#loadFinance`):** Mỗi lần tải trang Tài chính, `GET /finance/me/debts` trả về cờ sống `finData.feeLocked`. Nếu phát hiện `!!sess.user.feeLocked !== finData.feeLocked` (ví dụ Kế toán vừa gạch nợ đủ 100%), `loadFinance()` lập tức cập nhật `sess.user.feeLocked = false`, `scope = "FULL"` vào `localStorage` qua `API.setSession(...)`, gọi lại `window.STU.Layout.renderShell("finance", sess.user)` để mở khóa toàn bộ 9 mục menu và ẩn banner `#fee-lock-banner`.
2. **Hiển thị VietQR & Upload tệp thật (Biên lai / BHYT / VNeID / Chứng chỉ):**
   - **VietQR & Biên lai (`pages/financePage.js`):** Nút `#btn-generate-qr` gọi `POST /vietqr-transactions/generate`; `renderVietQrPanel()` hiển thị ảnh thật `<img id="vietqr-img-el" src="vietQrImageUrl">` kèm cơ chế fallback tự động sang `STU.Utils.buildVietQrSvg(maThamChieuQR, 148)` khi ảnh lỗi mạng. Form `#form-submit-receipt` kiểm tra `.jpg/.jpeg/.png <= 5MB` rồi gọi `API.postForm("/vietqr-transactions/{id}/receipt", fd)`. Tải biên lai điện tử `BM-FIN-01.pdf` qua `API.downloadFile("/finance/debts/{maCongNo}/receipt-pdf", ..., true)`.
   - **Upload thẻ BHYT (`pages/financePage.js`, `#form-bhyt`):** `API.postForm("/health-insurance/me", fd)` gửi `maSoBHXH`, `maHocKy`, `anhTheBHYT`.
   - **Upload ảnh VNeID cư trú (`pages/studentCtsvPage.js`, `#form-sv-residence`):** `API.postForm("/students/me/residence", fd)` gửi `loaiCuTru`, `diaChiCuTru`, `anhVNeID`; xem lại ảnh đã nộp qua `API.downloadFile("/files/{guid}", ..., true)`. *(Lưu ý: trang `profile.html` / `profilePage.js` là 100% chỉ đọc, không có form sửa hay upload).*
   - **Upload khác:** Chứng chỉ quốc tế (`graduationPage.js` -> `POST /certificates/me`), 1–5 tệp minh chứng xin mở khóa sửa điểm (`gvMidtermGradesPage.js` -> `POST /grade-appeals/unlock-requests`).
3. **Giao diện đặc thù Giảng viên / CVHT & ĐKHP `RowVersion`:**
   - **Chấm phách ẩn danh (`pages/gvBlindGradingPage.js`):** Hiển thị cứng 5 cột ẩn danh (`STT`, `Mã túi`, `Số phách ẩn danh`, `Điểm thi / Vắng`, `Ghi chú`); tick `.blind-absent` tự khóa ô điểm về `"0.00"` và điền `"Vắng thi"`; nút Khóa gọi tuần tự `PUT /exams/bags/{maTui}/grades` rồi `POST .../lock`; nút Xuất tải `BM-EXAM-02_{maTui}.xlsx` qua `API.downloadFile`.
   - **Điểm QT/GK & Điểm danh (`gvMidtermGradesPage.js`, `gvAttendancePage.js`):** Đều lưu bản nháp trước khi gọi API `/lock`; `gvAttendancePage.js#calcStats` tính quy đổi `Math.floor(totalLate / 2)` và cảnh báo đỏ `CẢNH BÁO CẤM THI` khi `pct > 20.0`.
   - **Cổng CVHT (`cvhtPortalPage.js`) & Khóa luận (`gvThesisPage.js`):** CVHT duyệt ĐRL Cấp 2 (giữ `c2-m3` readonly, gọi `POST /drl/{id}/cvht-decide`) và lọc SV cảnh báo; GVHD khóa các ô nhập điểm khóa luận nếu `coChoPhepBaoVe !== true`.
   - **ĐKHP xử lý `RowVersion` & `409` (`registrationPage.js`):** Nhúng `data-rv="${s.rowVersion}"` vào từng nút đăng ký, gửi `{ maLHP, rowVersion }` lên `POST /registrations`, phân biệt lỗi tranh chấp `res.status === 409` bằng toast cảnh báo `"warn"` và tải lại danh sách để lấy `rowVersion` mới.

#### B. Điểm đặc thù trên Cổng 2 BFF (`frontend-portal2-admin-mvc/`)
1. **Các trang tổng hợp Overview (tránh N+1 từ trình duyệt):**
   - **7 Controller gọi 1 endpoint tổng hợp duy nhất:** `DashboardController` (`GET analytics/dashboard-bi`), `MasterDataController` (`GET master-data` trả 8 danh mục), `PlanningController` (`GET planning`), `FinanceController` (`GET finance/overview`), `ExamsController` (`GET exams/overview`), `CtsvController` (`GET ctsv/overview`), `SystemAdminController` (`GET admin/overview`).
   - **1 Controller tổng hợp kèm fallback fan-out:** `GraduationController` gọi `GET graduations/overview`, nếu `vm.Lecturers.Count == 0` gọi bổ sung `GET master-data`.
   - **1 Controller fan-out 3 gọi tuần tự:** `CurriculumController` gọi `GET curricula`, `GET certificate-types`, và `GET master-data`.
2. **Xử lý DTO có dấu gạch dưới bằng `[JsonPropertyName]` (`Models/DomainModels.cs`):**
   - **3 lớp / 7 thuộc tính** gắn `[JsonPropertyName(...)]` tường minh:
     - `CurriculumVersionDto` & `CloneCurriculumRequest`: ánh xạ `CPA_ToiThieuTienTN` -> `"cpaToiThieuTienTN"`, `CPA_ToiThieuTN` -> `"cpaToiThieuTN"`, `SoNgayCTXH_ToiThieu` -> `"soNgayCTXHToiThieu"`.
     - `FeeConfigDto`: ánh xạ `PhiBHTN_TuNguyen` -> `"phiBHTN_TuNguyen"`.
   - **Lý do tồn tại:** Các form Razor dùng tên cột có dấu gạch dưới theo chuẩn ERD/SQL (`name="CPA_ToiThieuTienTN"`, `name="PhiBHTN_TuNguyen"`), nhưng `JavaCoreApiClient` bật `JsonNamingPolicy.CamelCase` (vốn giữ nguyên dấu `_`). Gắn `[JsonPropertyName]` giúp khớp chính xác tên JSON camelCase không gạch dưới của API Chương trình khung và giữ đúng dấu gạch dưới mà API Biểu phí yêu cầu. *(Các DTO chỉ đọc response như `GradeAppealDto.MaDK_KQHT`, `DrlLevel3Dto.Muc1_HocTap..Muc5_CanBoThanhTich`, `GraduationEvalRowDto.DK1_TinChi..DK4_ChungChi` khớp tự động nhờ `PropertyNameCaseInsensitive = true`.)*
3. **Import Excel & nút tải báo cáo lỗi qua `TempData` (`StudentsController`, `MasterDataController`, `SimpleXlsxHelper.cs`):**
   - `StudentsController.ImportPartialCommit` lưu JSON `ImportPartialResultDto` vào `TempData["ImportResultJson"]`; `Index()` đọc ra `ViewBag.ImportResult` và gọi `TempData.Keep("ImportResultJson")` để dữ liệu còn tồn tại cho request `GET /Students/DownloadErrorReport` kế tiếp. `Views/Students/Index.cshtml` hiển thị bảng dòng lỗi và nút `Tải BaoCaoDongLoi.xlsx` khi `ErrorRows > 0`.
   - Cơ chế tương tự tại `MasterDataController.ImportLecturers` với `TempData["GvImportResultJson"]` và `DownloadLecturerErrorReport`.
   - Cả hai action tải báo cáo đều ưu tiên tải tệp thật từ Java qua `_api.DownloadFileByGuidAsync(data.ErrorReportFileGuid)` và tự dự phòng sinh tệp `.xlsx` tại chỗ bằng `SimpleXlsxHelper.CreateXlsxBytes(...)` (lớp `SimpleXlsxHelper` dùng ở **cả Live mode** để xuất 5 file mẫu template + fallback báo cáo lỗi, lẫn **Mock mode**).
4. **Stream tệp nhị phân thật trên toàn Cổng 2:**
   - Qua `FilesController`: `/Files/Get/{*guid}` dùng cho PDF thông báo (`Notifications`), đề cương môn học (`MasterData`), minh chứng tờ trình (`Approvals`), scan chứng chỉ (`Graduation`), ảnh biên lai VietQR (`Finance`), ảnh VNeID & thẻ BHYT (`Ctsv`); `/Files/ReceiptPdf/{maCongNo}` xuất biên lai `BM-FIN-01.pdf` (`Finance`).
   - 5 Action stream trực tiếp `.xlsx` từ `JavaCoreApiClient.GetBinaryAsync`: `StudentsController.DownloadTemplate`, `FinanceController.ExportPayrollXlsx`, `ExamsController.ExportExamRoomList` (`BM-EXAM-01`), `ExamsController.ExportBlindBagGrades` (`BM-EXAM-02`), và `CtsvController.ExportDrlXlsx` (`BM-CTSV-01`).

---

## Phần 4: Cẩm nang Đọc nhanh & Luyện Live-Code (Cho Vấn đáp / Thực tập)

### 4.1 Bảng tra nhanh: "Nếu cần sửa/thêm 1 chức năng thì mở những file nào?"

| Tình huống thực hành | Các file cần mở theo đúng thứ tự xử lý |
| :--- | :--- |
| **1. Thêm 1 API CRUD mới** | 1. **DB (nếu thêm bảng/quyền):** `database/02_ddl_37tables_62fks.sql`, `database/04_seed_rbac_and_demo_data.sql` (`QUYEN_HAN`, `VAI_TRO_QUYEN_HAN`).<br>2. **Java DAO:** `backend-java-api/.../dao/<Module>Dao.java` (viết `PreparedStatement` + mapper, không `DELETE` vật lý).<br>3. **Java Service:** `backend-java-api/.../service/<Module>Service.java` (validate, bọc `DataSourceProvider.inTransaction`, ghi `AuditLogDao`).<br>4. **Java Servlet:** `backend-java-api/.../servlet/<Module>Servlet.java` (kế thừa `BaseApiServlet`, gắn `@WebServlet`, gọi `AuthAndRbacFilter.requirePermission`, chặn `doDelete` -> `ERR_DATA_002`).<br>5. **Frontend:** Cổng 1 (`assets/js/pages/<page>Page.js` gọi `window.STU.ApiClient`) hoặc Cổng 2 (`Models/DomainModels.cs` -> `Services/IJavaCoreApiClient.cs` -> `Services/JavaCoreApiClient.cs` -> `Controllers/<Module>Controller.cs` -> `Views/<Module>/Index.cshtml`). |
| **2. Sửa 1 quy tắc nghiệp vụ** | 1. **Hàm luật thuần (Pure Domain Logic):** Mở đúng file trong `backend-java-api/.../common/` (`ValidationUtil.java`, `RegistrationRuleEvaluator.java`, `ScheduleConflictUtil.java`, `GradeCalculationUtil.java`, `DrlAndEvaluationUtil.java`, `WorkingHoursCalculator.java`, `VietQrEmvCoUtil.java`).<br>2. **Luồng gọi & Transaction:** Mở `service/<Module>Service.java` và `dao/<Module>Dao.java` tương ứng.<br>3. **Ràng buộc CSDL (nếu luật ở tầng DB):** Kiểm tra `CHECK` trong `database/02_ddl_37tables_62fks.sql` và Trigger trong `database/03_triggers_and_security.sql`.<br>4. **Unit Test kiểm chứng:** Cập nhật & chạy `mvn test` trên file test tương ứng trong `backend-java-api/src/test/java/vn/edu/stu/portal/`. |
| **3. Thêm 1 cột DB hiển thị lên UI (cả Cổng 1 & 2)** | 1. **SQL:** `database/02_ddl_37tables_62fks.sql` (+ `04_seed_rbac_and_demo_data.sql` nếu cần dữ liệu mẫu).<br>2. **Java DAO:** Cập nhật câu `SELECT`/`INSERT`/`UPDATE` và hàm `map*(ResultSet rs)` trong `dao/<Module>Dao.java`.<br>3. **Java Service & Servlet:** Nhận/validate tham số mới trong `service/<Module>Service.java` và trích từ `readJsonMap(req)` trong `servlet/<Module>Servlet.java`.<br>4. **Cổng 1 (nếu hiển thị cho SV/GV):** Cập nhật HTML trong `pages/<trang>.html` và hàm `render*()` trong `assets/js/pages/<trang>Page.js`.<br>5. **Cổng 2 (nếu hiển thị cho Admin):** Thêm property (cân nhắc `[JsonPropertyName]` nếu có dấu `_`) vào `Models/DomainModels.cs`, cập nhật payload trong `Services/JavaCoreApiClient.cs` + `Controllers/<Module>Controller.cs`, và hiển thị cột/input trong `Views/<Module>/Index.cshtml`. |
| **4. Debug lỗi `401` / `403` / `500`** | - **Lỗi `401` (`ERR-AUTH-001` / `ERR-AUTH-007`):** Kiểm tra `AuthAndRbacFilter.java` (JWT hết hạn 8h, Idle Timeout 30p/60p, JTI blacklist trong `SessionSecurityStore.java`), `JwtService.java` (khớp `jwt.secret`), Cổng 1 `apiClient.js` (`stu_access_token`), Cổng 2 `AuthController.cs` + `JavaCoreApiClient.AttachBffHeaders` + `ApiUnauthorizedFilter.cs`.<br>- **Lỗi `403` (`ERR-AUTH-002` / `006`, `ERR-RBAC-001/002/003`, `ERR-DATA-002`):** Kiểm tra `AuthAndRbacFilter.java` (`TrangThaiTK`, `CoKhoaCongHocPhi` và danh sách trắng `isAllowedWhenFeeLocked`), quyền `MaQuyen` thực tế trong DB (`TAI_KHOAN_VAI_TRO`, `VAI_TRO_QUYEN_HAN`), kiểm tra SoD trong `AppealAndApprovalService.java`, kiểm tra phạm vi Khoa/Lớp/Sở hữu trong Service.<br>- **Lỗi `500` (`ERR-SYS-500`):** Mở log console Tomcat (`BaseApiServlet.service` và `handleSqlException` ghi chi tiết stack trace bằng SLF4J nhưng che với client), đối chiếu cấu hình DB trong `application.properties` / `DataSourceProvider.java`, và kiểm tra quyền `stu_api_user` trong `database/03_triggers_and_security.sql`. |

---

### 4.2 3 Luồng code tiêu biểu nhất để lần theo từng dòng (Luyện Live-Code)

#### Luồng 1 — CRUD cơ bản chuẩn mực: Quản lý Danh mục Khoa (`KHOA` · `API-034`)
Phù hợp để nắm trọn khung 4 lớp, mềm hóa `DELETE`, kiểm tra `UNIQUE` và ghi `AUDIT_LOG` mà không bị nhiễu bởi logic phức tạp:
1. **Frontend Cổng 2:**
   - `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Views/MasterData/Index.cshtml` (Tab Khoa: form tạo/sửa + nút đổi trạng thái)
   - `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Controllers/MasterDataController.cs` (`Index`, `SaveFaculty`, `ToggleFacultyStatus`)
   - `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Services/JavaCoreApiClient.cs` (`GetMasterDataAsync`, `SaveFacultyAsync`, `ToggleFacultyStatusAsync` -> `GET /master-data`, `POST/PUT /faculties`, `PATCH /faculties/{maKhoa}/status`)
2. **Backend Servlet:** `backend-java-api/src/main/java/vn/edu/stu/portal/servlet/MasterDataServlet.java` (`doGet`, `doPost`, `doPut`, `doPatch`, `doDelete`)
3. **Backend Service:** `backend-java-api/src/main/java/vn/edu/stu/portal/service/MasterDataService.java` (`listFaculties`, `createFaculty`, `updateFaculty`, `toggleFacultyStatus` — kiểm tra 1 chữ số `MaSoKhoa`, email `@stu.edu.vn`, trùng khóa `ERR-DATA-001`, bọc `DataSourceProvider.inTransaction`)
4. **Backend DAO:** `backend-java-api/src/main/java/vn/edu/stu/portal/dao/MasterDataDao.java` (`listFaculties`, `findFacultyById`, `maSoKhoaExists`, `insertFaculty`, `updateFaculty`) + `AuditLogDao.java` (`insert`)
5. **Bảng SQL:** `dbo.KHOA`, `dbo.AUDIT_LOG`.

#### Luồng 2 — Validate + Tính toán & Đổi trạng thái liên bảng: Sinh VietQR & Đối soát Gạch nợ tự mở khóa cổng (`API-064/065/066/069`)
Phù hợp để luyện xử lý `BigDecimal`, công thức học phí `HeSoHocPhi`, upload multipart Magic Bytes, sinh chuỗi EMVCo Method 12, sinh PDF bằng OpenPDF và mở khóa `BR-23`:
1. **Frontend Cổng 1 (Sinh viên):**
   - `frontend-portal1-web/stu-portal-web/pages/finance.html` & `assets/js/pages/financePage.js` (`loadFinance` tự mở khóa menu khi `feeLocked` đổi, `#btn-generate-qr`, `#form-submit-receipt`, `bindReceiptButtons`)
2. **Frontend Cổng 2 (Phòng Kế toán):**
   - `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Views/Finance/Index.cshtml` & `Controllers/FinanceController.cs` (`Index`, `ReconcileVietQr`) + `Controllers/FilesController.cs` (`Get`, `ReceiptPdf`)
   - `Services/JavaCoreApiClient.cs` (`GetFinanceDataAsync`, `ReconcileVietQrAsync`, `DownloadReceiptPdfAsync`)
3. **Backend Servlet:** `backend-java-api/src/main/java/vn/edu/stu/portal/servlet/FinanceServlet.java` (`doGet`, `doPost`, `doPatch`/`doPut` cho `/finance/me/debts`, `/vietqr-transactions/generate`, `/receipt`, `/reconcile`, `/receipt-pdf`)
4. **Backend Service & Utilities:**
   - `backend-java-api/src/main/java/vn/edu/stu/portal/service/FinanceService.java` (`getMyDebts`, `toggleMyBhtn`, `generateVietQr`, `uploadVietQrReceipt`, `reconcileVietQr`, `getReceiptPdf`)
   - `common/RegistrationRuleEvaluator.java` (`calculateTuitionVnd`), `common/VietQrEmvCoUtil.java` (`buildEmvCoNapas247Payload`), `common/FileStorageService.java` (`store`), `common/ReceiptPdfGenerator.java` (`generateReceiptPdf`), `common/WorkingHoursCalculator.java` (`isOverdue24hWorkingHours`)
5. **Backend DAO:** `backend-java-api/src/main/java/vn/edu/stu/portal/dao/FinanceDao.java` (`computeRegisteredTuitionVnd`, `updateBhtnAndRecalculateDebt`, `insertVietQrTransaction`, `updateVietQrReceiptUploaded`, `updateVietQrReconciled`, `updateDebtAfterPayment`, `setAccountFeeLocked`) + `AuditLogDao.java` (`insert`)
6. **Bảng SQL:** `dbo.NAM_HOC_HOC_KY`, `dbo.MON_HOC`, `dbo.CONG_NO_HOC_KY`, `dbo.GIAO_DICH_VIETQR` (filtered unique `MaGDNganHang`), `dbo.TAI_KHOAN` (`CoKhoaCongHocPhi`), `dbo.AUDIT_LOG`.

*(Gợi ý luồng Validate + Tính toán học vụ thay thế nếu muốn luyện về điểm: `PlanningServlet` forward -> `AttendanceAndMidtermServlet` -> `AttendanceAndMidtermService` -> `GradeCalculationUtil.calculateAttendance` (`BR-12`) -> `AttendanceAndMidtermDao` -> `dbo.LOP_HOC_PHAN`, `dbo.DANG_KY_VA_KET_QUA_HOC_TAP`, `dbo.BUOI_DIEM_DANH`.)*

#### Luồng 3 — Transaction & Optimistic Locking (`RowVersion`): Đăng ký học phần chống vượt sĩ số (`API-055/056`)
Phù hợp để giải thích sâu cơ chế chống tranh chấp đa luồng (như kịch bản 2 luồng `CyclicBarrier` tranh ghế cuối `59/60` của lớp `LHP_CS315_01` trong `StuPortalIntegrationTests.java` `AC-06`):
1. **Frontend Cổng 1 (Sinh viên):**
   - `frontend-portal1-web/stu-portal-web/pages/registration.html` & `assets/js/pages/registrationPage.js` (`loadData` gọi `GET /registrations/open-sections`, nhúng `data-rv="${s.rowVersion}"`, gửi `POST /registrations`, xử lý `res.status === 409`)
2. **Backend Servlet:** `backend-java-api/src/main/java/vn/edu/stu/portal/servlet/RegistrationServlet.java` (`doGet` đọc danh sách mở + `rowVersion`, `doPost` gọi `AuthAndRbacFilter.requirePermission(req, "DKHP_REGISTER_SELF")` -> `registerCourseSection`)
3. **Backend Service & Utilities:**
   - `backend-java-api/src/main/java/vn/edu/stu/portal/service/RegistrationService.java` (`listOpenSectionsForStudent`, `registerCourseSection`)
   - `common/ValidationUtil.java` (`decodeRowVersionOrThrow`), `common/RegistrationRuleEvaluator.java` (`validateStudentEligibilityAndPeriod`, `evaluateRegistrationRules`, `calculateTuitionVnd`), `common/ScheduleConflictUtil.java` (`has3DOverlap`), `config/DataSourceProvider.java` (`inTransaction`: `setAutoCommit(false)` / `commit` / `rollback`)
4. **Backend DAO:**
   - `backend-java-api/src/main/java/vn/edu/stu/portal/dao/RegistrationDao.java` (`findSectionForRegistration`, `loadLockedGradeHistoryByCourse`, `listStudentRegistrationsInSemester`, `incrementSeatWithRowVersion` trả `0` -> `409 ERR-REG-002`, `upsertActiveRegistration`, `recalculateAndSyncProvisionalTuition`)
   - Hỗ trợ đọc ngữ cảnh: `StudentDao.java` (`findStudentById`), `MasterDataDao.java` (`findSemesterById`)
5. **Bảng SQL:** `dbo.SINH_VIEN`, `dbo.NAM_HOC_HOC_KY`, `dbo.LOP_HOC_PHAN` (`RowVersion`, `SiSoHienTai`, `SiSoToiDa`), `dbo.MON_HOC` (`SoTinChi`, `HeSoHocPhi`), `dbo.DANG_KY_VA_KET_QUA_HOC_TAP`, `dbo.CONG_NO_HOC_KY`.
