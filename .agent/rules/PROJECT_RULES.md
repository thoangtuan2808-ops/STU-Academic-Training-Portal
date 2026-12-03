\# PROJECT\_RULES – STU Academic Training Portal (Single Source of Truth)



\## 1. Kiến trúc \& Tech Stack bắt buộc

\- \*\*Database:\*\* Microsoft SQL Server (37 bảng – 62 khóa ngoại – chuẩn 3NF theo ERD v7.1), bật `READ\_COMMITTED\_SNAPSHOT ON` (RCSI).

\- \*\*Backend (Single Gateway):\*\* Java 17 (OpenJDK 17) + \*\*Java Servlet 4.0 (`javax.servlet.\*`, KHÔNG dùng `jakarta.servlet.\*`)\*\* + \*\*Apache Tomcat 9.0.x\*\*, quản lý bằng Maven (`packaging = war`, deploy ở context path `/` để phục vụ trực tiếp `http://localhost:8080/api/v1/\*`).

\- \*\*Thư viện Java Backend:\*\* `mssql-jdbc`, `HikariCP`, `jackson-databind` + `jackson-datatype-jsr310`, `jBCrypt`, `jjwt` (0.11.5), `openpdf`, `poi-ooxml`, `javax.mail` (SMTP TLS), `slf4j-simple`. Không dùng Spring Boot.

\- \*\*Frontend Cổng 1:\*\* `frontend-portal1-web/` (HTML5/CSS3/Vanilla JS + Bootstrap 5, xác thực Bearer JWT trực tiếp).

\- \*\*Frontend Cổng 2:\*\* `frontend-portal2-admin-mvc/` (ASP.NET Core MVC .NET 9.0 BFF – Cookie Auth + CSRF + gọi nội bộ Java Core API bằng Bearer JWT, TUYỆT ĐỐI không nối thẳng SQL Server).



\## 2. Chuẩn giao tiếp \& Bảo mật bắt buộc

\- \*\*Múi giờ:\*\* Cố định `Asia/Ho\_Chi\_Minh` (`UTC+07:00`), ISO-8601 (`YYYY-MM-DDTHH:mm:ss+07:00`).

\- \*\*JSON Envelope chuẩn cho 100% API:\*\*

&#x20; `{ "success": true|false, "code": "OK"|"ERR-...", "message": "...", "data": ..., "errors": ..., "timestamp": "...+07:00" }`

\- \*\*Mã lỗi \& Validation:\*\* Tuân thủ đúng 17 quy tắc `VAL-01..VAL-17`, 39 mã lỗi `ERR-\*`, 68 mã quyền nguyên tử `QUYEN\_HAN.MaQuyen` và 25 quy tắc nghiệp vụ `BR-01..BR-25` trong `docs/FRS\_CongThongTinDaoTaoTinChi\_v1.2\_Final.docx`.

\- \*\*Chống SQL Injection:\*\* 100% dùng `PreparedStatement`, tuyệt đối không nối chuỗi SQL.

\- \*\*Cấm xóa cứng (BR-22):\*\* Không thực thi `DELETE` vật lý trên bảng nghiệp vụ/danh mục; chỉ `UPDATE TrangThai`. Bảng `AUDIT\_LOG` chỉ `INSERT` (Append-only).

\- \*\*File nhạy cảm (NFR-02):\*\* Kiểm tra Magic Bytes (`%PDF-`, `FF D8 FF`, `89 50 4E 47`, OOXML `PK`), đổi tên GUID, lưu vào thư mục Private Storage ngoài `webapp` và tải qua `GET /api/v1/files/{guid}` có kiểm tra quyền.

\- \*\*Tiếng Việt:\*\* Toàn bộ thông báo trả về (`message`) viết tiếng Việt chuẩn có dấu, không làm lộ Stack Trace ra client.



\## 3. Quy tắc làm việc của Agent

\- Luôn lập Implementation Plan ngắn gọn trước khi tạo/sửa file hàng loạt.

\- Sau mỗi pha, bắt buộc chạy build kiểm tra biên dịch (`mvn clean package` / `dotnet build`) và tự sửa hết lỗi compile trước khi báo xong.

\- Không sinh dữ liệu giả trong code Java; mọi API phải đọc/ghi thật trên SQL Server.
### Quy ước phân loại đơn giá tín chỉ (dùng HeSoHocPhi)
- `NAM_HOC_HOC_KY.DonGiaTinChi` là đơn giá chuẩn cho 1 tín chỉ Lý thuyết (`HeSoHocPhi = 1.00`).
- Các loại tín chỉ khác quy đổi qua `MON_HOC.HeSoHocPhi` (Lý thuyết `1.00`, Thực hành `1.25`, Thực tập/Đồ án `1.35`, Khóa luận `1.50`; môn lai nhập hệ số quy đổi `>= 1.00`).
- Mọi tính toán học phí, công nợ và hoàn phí bắt buộc áp dụng công thức: `SoTinChi * DonGiaTinChi * HeSoHocPhi` (tuyệt đối không bỏ qua `HeSoHocPhi`).
