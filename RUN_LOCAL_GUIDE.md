# Hướng Dẫn Chạy Hệ Thống Local — Hệ thống Cổng thông tin Đào tạo Đại học (University Portal)

Tài liệu hướng dẫn ngắn gọn đúng **4 bước** để khởi chạy đồng bộ toàn bộ **Hệ thống Cổng thông tin Đào tạo Đại học (University Portal)** (CSDL SQL Server `STU_AcademicPortalDB` + Java Core API `vn.edu.stu.portal` trên Apache Tomcat 9 + Cổng 2 Quản trị ASP.NET Core MVC `STU.AcademicPortal.AdminMvc` + Cổng 1 Sinh viên/Giảng viên/CVHT HTML/JS) ở chế độ kết nối API thật (`UseMockMode: false` / `USE_MOCK: false`).

## Yêu cầu môi trường tối thiểu

| Thành phần | Phiên bản khuyến nghị |
| :--- | :--- |
| **Microsoft SQL Server** | 2019 / 2022 (bật SQL Server Authentication & TCP/IP cổng `1433`) |
| **JDK & Maven** | OpenJDK / Oracle JDK **17**, Apache Maven **3.9+** |
| **Apache Tomcat** | **9.0.67** (Servlet 4.0 `javax.servlet.*`, chạy tại `http://localhost:8080`) |
| **.NET SDK** | **.NET 9.0** (hoặc .NET 10 SDK biên dịch target `net9.0`) |
| **VS Code Live Server** | Extension *Live Server* (chạy tại `http://127.0.0.1:5500`) |

---

## Bước 1: Khởi tạo CSDL SQL Server (4 script SQL)

Mở **SQL Server Management Studio (SSMS)** (đăng nhập bằng tài khoản quản trị `sa` hoặc Windows Auth có quyền `sysadmin`) và thực thi tuần tự đúng **4 script** trong thư mục `database/`:

1. `database/01_create_database.sql` — Tạo CSDL `STU_AcademicPortalDB`, bật `READ_COMMITTED_SNAPSHOT ON` (RCSI) và collation hỗ trợ tiếng Việt.
2. `database/02_create_tables_and_constraints.sql` — Tạo đủ 37 bảng, 62 khóa ngoại, ràng buộc `CHECK`/`UNIQUE` (gồm `MaGDNganHang` filtered unique) và cột `RowVersion`.
3. `database/03_triggers_and_security.sql` — Tạo trigger `VAL-17` (chỉ kiểm tra trên `INSERT`, miễn trừ `UPDATE`), trigger bất biến `AUDIT_LOG`, đồng thời tạo tài khoản kết nối ứng dụng **`stu_api_user`** (mật khẩu mặc định `StuApi@2026#ChangeMe!`, `DENY DELETE` toàn schema & `DENY UPDATE/DELETE` trên `AUDIT_LOG`).
4. `database/04_seed_rbac_and_demo_data.sql` — Nạp 10 vai trò, 68 mã quyền, danh mục đào tạo và bộ dữ liệu demo (mật khẩu chung `Stu@2026`).

*(Tùy chọn kiểm chứng)* Chạy thêm `database/05_verify_schema.sql` để xác nhận toàn bộ kiểm tra schema, trigger `VAL-17`, `AUDIT_LOG` và quyền `stu_api_user` đạt `PASS`.

*(Tùy chọn đồng bộ nội dung hiển thị thương hiệu trên DB đang chạy)* Chạy `database/07_rebrand_display_university_portal.sql` (idempotent) để cập nhật các cụm từ thương hiệu cũ trong bảng `dbo.THONG_BAO` sang `University Portal`.

> **Hoặc chạy nhanh bằng `sqlcmd` (PowerShell):**
> ```powershell
> sqlcmd -S localhost -E -i database\01_create_database.sql
> sqlcmd -S localhost -E -i database\02_create_tables_and_constraints.sql
> sqlcmd -S localhost -E -i database\03_triggers_and_security.sql
> sqlcmd -S localhost -E -i database\04_seed_rbac_and_demo_data.sql
> ```

---

## Bước 2: Build & Deploy `ROOT.war` lên Apache Tomcat 9.0.67

Kiểm tra tệp cấu hình `backend-java-api/src/main/resources/application.properties` (đã đồng bộ sẵn `db.username=stu_api_user`, `db.password=StuApi@2026#ChangeMe!`, thư mục Private Storage `D:/STU-Academic-Training-Portal/private-storage`, hoặc ghi đè bằng biến môi trường `STU_DB_USER`, `STU_DB_PASSWORD`, `STU_DB_URL`).

1. Biên dịch gói `ROOT.war` sạch:
   ```powershell
   cd backend-java-api
   mvn clean package
   ```
2. Sao chép `backend-java-api\target\ROOT.war` vào thư mục `<TOMCAT_9.0.67_HOME>\webapps\ROOT.war` (xóa thư mục `webapps\ROOT` cũ nếu có trước khi copy để Tomcat giải nén mới).
3. Khởi động Tomcat 9:
   ```powershell
   <TOMCAT_9.0.67_HOME>\bin\startup.bat
   ```
4. Kiểm tra Java Core API đã hoạt động tại `http://localhost:8080/api/v1`:
   ```powershell
   Invoke-RestMethod http://localhost:8080/api/v1/health
   ```
   Kết quả trả về `"success": true` và `"status": "UP"`.

---

## Bước 3: Chạy Cổng 2 Quản trị — Admin MVC (ASP.NET Core)

Tệp `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/appsettings.json` đã cấu hình sẵn `"UseMockMode": false` và `"BaseUrl": "http://localhost:8080/api/v1"`.

```powershell
cd frontend-portal2-admin-mvc\STU.AcademicPortal.AdminMvc
dotnet run
```

Truy cập trình duyệt tại:
- **HTTPS:** `https://localhost:7145`
- **HTTP:** `http://localhost:5145`

---

## Bước 4: Mở Cổng 1 Sinh viên / Giảng viên / CVHT (Live Server)

Tệp `frontend-portal1-web/stu-portal-web/assets/js/config.js` đã cấu hình sẵn `USE_MOCK: false` và `API_BASE_URL: "http://localhost:8080/api/v1"`.

1. Mở thư mục `frontend-portal1-web/stu-portal-web` trong **VS Code**.
2. Nhấp chuột phải vào `index.html` (hoặc `pages/login.html`) chọn **Open with Live Server**.
3. Truy cập trình duyệt tại `http://127.0.0.1:5500/index.html` (hoặc `http://127.0.0.1:5500/pages/login.html`).

---

## Tài khoản Demo nhanh (Mật khẩu chung: `Stu@2026`)

| Cổng sử dụng | Tài khoản | Vai trò | Ghi chú nghiệp vụ demo |
| :--- | :--- | :--- | :--- |
| **Cổng 1** | `DH52302228` | Sinh viên (`D23_TH03`) | Đang học, đạt Tiền TN, có công nợ & phiếu ĐRL `Chờ CVHT duyệt` |
| **Cổng 1** | `DH52403110` | Sinh viên (`D24_TH02`) | Đang **khóa cổng học phí** (`feeLocked = true` → chỉ mở `finance.html`) |
| **Cổng 1** | `DH52301845` | Sinh viên (`D23_TH03`) | Cảnh báo học vụ, `CoDatTienTN = 0` (chặn đăng ký Khóa luận) |
| **Cổng 1** | `DH52600088` | Tân SV (`D26_TH01`) | Dùng kiểm thử tranh chấp chỗ cuối `59/60` (`LHP_CS315_01`) |
| **Cổng 1** | `GV0142` | Giảng viên + CVHT | Chủ nhiệm `D23_TH03`, được giao túi phách `TUI_261_CS301_01` |
| **Cổng 2** | `CV_MINHNV` | Chuyên viên P.ĐT | Lập hồ sơ, mở lớp, ghép phách, xét tốt nghiệp, lập tờ trình |
| **Cổng 2** | `TP_HAINQ` | Trưởng Phòng Đào tạo | Phê duyệt bất kiêm nhiệm (SoD) tờ trình sửa điểm / hủy lớp / học vụ |
| **Cổng 2** | `KT_HUONGTT` | Phòng Kế toán – Tài chính | Cấu hình biểu phí, đối soát VietQR 24h LV, hoàn phí, thù lao |
| **Cổng 2** | `CTSV_LANNT` | Phòng CTSV | Điểm sàn 70đ, duyệt BHYT/miễn giảm, hoạt động CTXH, chốt ĐRL Cấp 3 |
| **Cổng 2** | `GVK_CNTT` | Giáo vụ Khoa CNTT | Thông báo cấp Khoa, phân công GV, đề cử khảo thí, tổ chức KLTN |
| **Cổng 2** | `BGH_HIEUTRUONG` | Ban Giám hiệu | Dashboard BI điều hành toàn trường & ký ban hành QĐ cấp Trường |
| **Cổng 2** | `IT_ADMIN` | Quản trị Hệ thống (IT) | Quản lý CBNV, cấp TK hàng loạt, RBAC 4 bảng, Audit Log, Backup |

---

## Chạy bộ Kiểm thử Tích hợp Pha 6 (BRD v2.6)

Đảm bảo **Bước 1** (dữ liệu seed sạch) và **Bước 2** (Tomcat 9 đang chạy tại `http://localhost:8080/api/v1`) đã sẵn sàng:

1. **Java 17 Integration Test Suite (chạy tự động toàn bộ AC-01, AC-02, AC-06 đa luồng thật, AC-09/11/23, AC-13/14/15, AC-18/20/21 & upload/download tệp thật):**
   ```powershell
   java backend-java-api\tests\StuPortalIntegrationTests.java http://localhost:8080/api/v1
   ```
2. **Postman Collection v2.1:**
   - Import tệp `backend-java-api/tests/STU_Phase6_Integration_Tests.postman_collection.json` vào Postman (hoặc chạy bằng Newman):
     ```powershell
     npx newman run backend-java-api\tests\STU_Phase6_Integration_Tests.postman_collection.json
     ```
3. **JUnit 5 Unit & Contract Tests (chạy offline không cần Tomcat/SQL Server):**
   ```powershell
   cd backend-java-api
   mvn test
   ```

---

## Khôi phục dữ liệu mẫu sau khi chạy Integration Test

> **Lưu ý quan trọng:** Các kịch bản kiểm thử tích hợp thực thi ghi thật xuống SQL Server và làm thay đổi trạng thái dữ liệu demo ban đầu — cụ thể:
> - **AC-06** đăng ký lấp đầy chỗ cuối cùng (`59/60 → 60/60`) của lớp `LHP_CS315_01` và thêm 1 sinh viên tạm khóa `D26`.
> - **AC-09 / AC-11 / AC-23** gạch nợ đủ 100% qua VietQR và **tự động mở khóa cổng học phí** cho sinh viên `DH52403110` (`CoKhoaCongHocPhi: 1 → 0`).
> - **AC-13 / AC-14** chấm, khóa túi phách `TUI_261_CS301_01` và ghép phách công bố điểm lớp `LHP_CS301_02`.
> - **AC-15** `TP_HAINQ` phê duyệt tờ trình sửa điểm đang chờ (`Điều chỉnh điểm` của `DH52302228`), cập nhật điểm, CPA và ghi mới dòng bất biến vào `AUDIT_LOG`.

Vì script `database/04_seed_rbac_and_demo_data.sql` sử dụng các lệnh `INSERT` chuẩn cho CSDL sạch (và bảng `AUDIT_LOG` bị khóa bất biến chống `DELETE` theo NFR-06), để **khôi phục hoàn toàn nguyên trạng dữ liệu mẫu** trước khi demo lại từ đầu hoặc chạy lại Integration Test, hãy thực hiện nhanh bằng tài khoản `sa` / Windows Auth (`sysadmin`) trong SSMS hoặc PowerShell:

```powershell
# 1. Xóa sạch CSDL cũ và khởi tạo lại schema + trigger + user stu_api_user
sqlcmd -S localhost -E -Q "IF DB_ID(N'STU_AcademicPortalDB') IS NOT NULL BEGIN ALTER DATABASE [STU_AcademicPortalDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [STU_AcademicPortalDB]; END"
sqlcmd -S localhost -E -i database\01_create_database.sql
sqlcmd -S localhost -E -i database\02_create_tables_and_constraints.sql
sqlcmd -S localhost -E -i database\03_triggers_and_security.sql

# 2. Nạp lại toàn bộ dữ liệu RBAC & demo mẫu chuẩn
sqlcmd -S localhost -E -i database\04_seed_rbac_and_demo_data.sql
```

Sau khi khôi phục, nếu vừa chạy test brute-force hoặc đã thay đổi cấu hình, khởi động lại Tomcat 9 (hoặc chờ 60 giây cho bộ đếm IP rate-limit tự xả) để bắt đầu phiên demo sạch hoàn toàn.
