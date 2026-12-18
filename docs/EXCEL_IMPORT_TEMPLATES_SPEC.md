# Đặc Tả Biểu Mẫu Import Excel (`.xlsx`) — Hệ thống Cổng thông tin Đào tạo Đại học (University Portal)

> Tài liệu này được rà soát **100% trực tiếp từ mã nguồn Java Core API và Cổng 2 ASP.NET Core MVC hiện hành** (không suy đoán), dùng làm chuẩn duy nhất khi chuẩn bị tệp Excel nạp dữ liệu thật sau khi khởi tạo CSDL sạch bằng `database/04_seed_core_only.sql`.

---

## 1. Quy Cách Chung Khi Đọc Tệp Excel (Áp Dụng Cho Cả 3 Luồng)

### 1.1. Tệp nguồn dùng chung (Java Backend)
- `backend-java-api/src/main/java/vn/edu/stu/portal/common/ExcelReportUtil.java`
- `backend-java-api/src/main/java/vn/edu/stu/portal/common/FileStorageService.java`
- `backend-java-api/src/main/java/vn/edu/stu/portal/common/ValidationUtil.java`
- `backend-java-api/src/main/java/vn/edu/stu/portal/web/BaseApiServlet.java`

### 1.2. Quy tắc kỹ thuật chung
| Tiêu chí | Quy định chính xác trong code |
| :--- | :--- |
| **Định dạng & Magic Bytes (`VAL-11` / `NFR-02`)** | Chỉ chấp nhận phần mở rộng **`.xlsx`** (OOXML). Kiểm tra chữ ký nhị phân đầu tệp phải là ZIP **`PK\x03\x04`** (`50 4B 03 04`) **VÀ** bên trong tệp nén phải tồn tại đồng thời `[Content_Types].xml` và `xl/workbook.xml` (`ValidationUtil.hasXlsxOoxmlSignature`). Sai chuẩn trả về `400 ERR-FILE-001`. |
| **Sheet được đọc** | Luôn đọc **sheet đầu tiên (index `0`)** qua `wb.getSheetAt(0)`. **Không bắt buộc tên sheet** (có thể đặt bất kỳ tên hợp lệ nào). |
| **Dòng tiêu đề & dòng bắt đầu đọc** | **Row index `0` (dòng 1 trong Excel)** luôn được bỏ qua làm dòng tiêu đề. Hệ thống **đọc cứng theo thứ tự vị trí cột (`0, 1, 2...` tương ứng `A, B, C...`)**, không so khớp theo tên chữ trên dòng tiêu đề. Dữ liệu bắt đầu đọc từ **row index `1` (dòng 2 trong Excel)** đến hết `sheet.getLastRowNum()`. |
| **Xử lý dòng trống** | Các dòng trống hoàn toàn (mọi ô đều rỗng/chỉ có khoảng trắng) được bỏ qua tự động và không tính vào số dòng giới hạn. |
| **Cách trích xuất giá trị ô** | Dùng Apache POI `new DataFormatter().formatCellValue(cell).trim()`. **Lưu ý quan trọng:** Các cột **Ngày sinh (`yyyy-MM-dd`)**, **Số CCCD (`12 chữ số`)**, **Số điện thoại (`09...`)** bắt buộc phải định dạng ô là **Text (`@`)** trong Excel (hoặc gõ dấu nháy đơn `'` ở đầu ô) để Excel không tự đổi thành `dd/MM/yyyy`, không cắt số `0` đầu hoặc biến thành ký hiệu khoa học `7.92E+11`. |
| **Tên trường Multipart** | Servlet tìm lần lượt tên part: `excelFile`, `file`, `xlsxFile` (hoặc lấy file part đầu tiên có dữ liệu). Cổng 2 MVC gửi đúng tên `excelFile`. |
| **Cơ chế Partial Commit & Báo cáo lỗi** | Mỗi dòng dữ liệu được xử lý trong một transaction độc lập (`DataSourceProvider.inTransaction`). Dòng hợp lệ được lưu ngay vào SQL Server; dòng lỗi bị từ chối và gom vào tệp **`BaoCaoDongLoi_<UUID>.xlsx`** lưu tại `private-storage/reports/` (5 cột: `Dòng Excel`, `Mã định danh`, `Thông tin ngữ cảnh`, `Mã lỗi (ERR-*)`, `Chi tiết lỗi`). |

### 1.3. Tổng hợp giới hạn dung lượng & số dòng theo từng luồng
| Luồng Import | Endpoint API | Quyền RBAC bắt buộc (`MaQuyen`) | Giới hạn dung lượng (Service / Servlet `@MultipartConfig`) | Giới hạn số dòng dữ liệu (`VAL-11`) | Cơ chế ghi DB |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Nhân sự (CBNV)** | `POST /api/v1/admin/staff/import` | `USER_CBNV_MANAGE` (`ROLE_ADMIN_IT`) | **≤ 5 MB** (`EXCEL_STAFF_LECTURERS`; Servlet cho 10 MB) | **≤ 1.000 dòng** | **Insert-only** (kích hoạt TK ngay, MK `Stu@2026`, `CoDoiMK = 0`) |
| **2. Giảng viên** | `POST /api/v1/lecturers/import` | `GV_PROFILE_MANAGE` (`ROLE_DAOTAO_CV`) | **≤ 5 MB** (`EXCEL_STAFF_LECTURERS`; Servlet cho 6 MB) | **≤ 1.000 dòng** | **Upsert theo `MaGV`** (GV mới ở trạng thái chờ IT cấp TK) |
| **3. Sinh viên** | `POST /api/v1/students/import` | `SV_PROFILE_MANAGE` (`ROLE_DAOTAO_CV`) | **≤ 10 MB** (`EXCEL_STUDENTS`; Servlet cho 12 MB) | **≤ 5.000 dòng** | **Insert-only** (SV mới ở trạng thái chờ IT cấp TK) |

---

## 2. Luồng 1: Import Nhân Sự (Cán Bộ Nhân Viên — CBNV)

### 2.1. Mã nguồn xử lý thực tế
- **Endpoint:** `POST /api/v1/admin/staff/import` (API-008)
- **Java Servlet:** `backend-java-api/src/main/java/vn/edu/stu/portal/servlet/AdminAccountServlet.java` (dòng 42–46, 108–130)
- **Java Service:** `backend-java-api/src/main/java/vn/edu/stu/portal/service/AdminAccountService.java` (dòng 31–39, 73–129, 174–259)
- **Java DAO:** `backend-java-api/src/main/java/vn/edu/stu/portal/dao/StaffAccountDao.java` (dòng 150–235)
- **Cổng 2 MVC:** `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Controllers/SystemAdminController.cs` (dòng 64–95), `Views/SystemAdmin/Index.cshtml` (dòng 90–102)

### 2.2. Quy cách Sheet, Dòng & Giới hạn
- **Sheet:** Sheet đầu tiên (index `0`); file mẫu Cổng 2 (`Mau_Import_CBNV.xlsx`) đặt tên `CBNV_Import`.
- **Dòng tiêu đề:** Row index `0` (dòng 1 Excel).
- **Dòng bắt đầu đọc dữ liệu:** Row index `1` (dòng 2 Excel).
- **Giới hạn:** Tệp `.xlsx` đúng Magic Bytes `PK`, dung lượng **≤ 5 MB**, tối đa **1.000 dòng dữ liệu**.

### 2.3. Bảng chi tiết 7 cột (Cột `A` → `G` / Index `0` → `6`)
| Cột Excel | Index | Tên cột trong code / template | Bắt buộc / Tùy chọn | Kiểu dữ liệu & Định dạng | Ràng buộc kiểm tra trong code & DB |
| :---: | :---: | :--- | :---: | :--- | :--- |
| **A** | `0` | `maCBNV` / `MaCBNV` | **Bắt buộc** | `VARCHAR(20)` — Chuỗi, tự động `trim()` & chuyển IN HOA | Khớp regex `^[A-Za-z0-9_.-]{2,20}$` (`ValidationUtil.isValidUsername`). Không được trùng `TAI_KHOAN.MaTaiKhoan` (`409 ERR-DATA-001`). **Không hỗ trợ Upsert.** |
| **B** | `1` | `hoTen` / `HoTen` | **Bắt buộc** | `NVARCHAR(100)` — Chuỗi tiếng Việt UTF-8 | Độ dài sau `trim()` phải từ **2 đến 100 ký tự** (`400 ERR-VAL-001`). |
| **C** | `2` | `emailTruong` / `EmailTruong` | **Bắt buộc** | `VARCHAR(100)` — Email, tự động `trim()` & chuyển chữ thường | Khớp `^[A-Za-z0-9._%+-]+@stu\.edu\.vn$` và độ dài ≤ 100 ký tự (`VAL-04`). Không trùng `TAI_KHOAN.EmailTruong` (không phân biệt hoa/thường) và `CAN_BO_NHAN_VIEN.EmailTruong` (`409 ERR-DATA-001`). |
| **D** | `3` | `phongBan` / `PhongBan` | **Bắt buộc** | `NVARCHAR(100)` — Chuỗi tên Phòng/Ban/Khoa | Không được để trống (`400 ERR-VAL-001`); tối đa 100 ký tự theo DDL. |
| **E** | `4` | `chucDanh` / `ChucDanh` | Tùy chọn | `NVARCHAR(50)` — Chuỗi chức danh | Để trống sẽ lưu `NULL`; nếu nhập tối đa 50 ký tự theo DDL. |
| **F** | `5` | `maRole` / `MaRole` | **Bắt buộc** | `VARCHAR(30)` — Mã vai trò, tự động `trim()` & IN HOA | Phải thuộc đúng **7 mã vai trò CBNV** (`ALLOWED_STAFF_ROLES`): `ROLE_GIAOVUKHOA`, `ROLE_DAOTAO_CV`, `ROLE_DAOTAO_TRUONG`, `ROLE_KETOAN`, `ROLE_CTSV`, `ROLE_BANGIAMHIEU`, `ROLE_ADMIN_IT` **VÀ** đang có `TrangThai = N'Đang áp dụng'` trong `dbo.VAI_TRO`. *(Cấm gán `ROLE_SINHVIEN`, `ROLE_GIANGVIEN`, `ROLE_CVHT` qua luồng này.)* |
| **G** | `6` | `maKhoa` / `MaKhoa` | **Bắt buộc có điều kiện** | `VARCHAR(10)` — Mã Khoa, tự động `trim()` & IN HOA | • Nếu cột `F = ROLE_GIAOVUKHOA`: **BẮT BUỘC** nhập (`BR-04`) và phải tồn tại trong `dbo.KHOA` với `TrangThai = N'Đang áp dụng'` (`400 ERR-VAL-001`).<br>• Nếu cột `F ≠ ROLE_GIAOVUKHOA`: **Bị bỏ qua và luôn lưu `NULL`** dù file Excel có ghi giá trị (`AdminAccountService.java` dòng 96–103). |

### 2.4. Ví dụ 2 dòng dữ liệu hợp lệ (Copy thẳng vào Excel)
> **Lưu ý:** Dòng 1 (`ROLE_DAOTAO_CV`) nạp được ngay trên CSDL sạch. Dòng 2 (`ROLE_GIAOVUKHOA`, `MaKhoa = CNTT`) chỉ hợp lệ **sau khi** đã tạo Khoa `CNTT` trong bảng `dbo.KHOA`.

| MaCBNV | HoTen | EmailTruong | PhongBan | ChucDanh | MaRole | MaKhoa |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| CV_DAOTAO01 | Nguyễn Thị Minh Thư | thu.ntm@stu.edu.vn | Phòng Đào tạo | Chuyên viên Đào tạo | ROLE_DAOTAO_CV | |
| GVK_CNTT01 | Trần Hoàng Nam | nam.th@stu.edu.vn | Khoa Công nghệ Thông tin | Giáo vụ Khoa | ROLE_GIAOVUKHOA | CNTT |

---

## 3. Luồng 2: Import Giảng Viên

### 3.1. Mã nguồn xử lý thực tế
- **Endpoint:** `POST /api/v1/lecturers/import` (API-032)
- **Java Servlet:** `backend-java-api/src/main/java/vn/edu/stu/portal/servlet/LecturerServlet.java` (dòng 35–39, 93–115)
- **Java Service:** `backend-java-api/src/main/java/vn/edu/stu/portal/service/LecturerService.java` (dòng 28–34, 68–150, 185–272, 288–294)
- **Java DAO:** `backend-java-api/src/main/java/vn/edu/stu/portal/dao/LecturerDao.java` (dòng 118–182)
- **Cổng 2 MVC:** `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Controllers/MasterDataController.cs` (dòng 47–109), `Views/MasterData/Index.cshtml` (dòng 21–54)

> **CẢNH BÁO QUAN TRỌNG (LỆCH FILE MẪU TRÊN CỔNG 2 MVC):**
> Nút **"Mẫu (.xlsx)"** tại Cổng 2 (`MasterDataController.DownloadLecturerTemplate`) đang xuất file 5 cột theo thứ tự **SAI** (`MaGV | HoTen | EmailTruong | MaKhoa | HocVi`), **KHÔNG KHỚP** thứ tự cột mà Java Backend đọc (`MaGV | MaKhoa | HoTen | EmailTruong | HocVi | BoMon | DienThoai | TrangThaiGV`). Nếu dùng nguyên file mẫu tải từ nút đó để upload sẽ lỗi **100% dòng**. Hãy dùng đúng bảng 8 cột dưới đây theo code Java Backend!

### 3.2. Quy cách Sheet, Dòng & Giới hạn
- **Sheet:** Sheet đầu tiên (index `0`), không ràng buộc tên sheet.
- **Dòng tiêu đề:** Row index `0` (dòng 1 Excel).
- **Dòng bắt đầu đọc dữ liệu:** Row index `1` (dòng 2 Excel).
- **Giới hạn:** Tệp `.xlsx` đúng Magic Bytes `PK`, dung lượng **≤ 5 MB**, tối đa **1.000 dòng dữ liệu**.
- **Cơ chế Upsert:** Nếu `MaGV` đã có trong `dbo.GIANG_VIEN` → cập nhật thông tin (`updateLecturer`); nếu chưa có → tạo mới (`createLecturer`) kèm tài khoản chờ IT cấp (`MatKhauHash = NULL`, `TrangThaiTK = N'Đã vô hiệu hóa'`).

### 3.3. Bảng chi tiết 8 cột theo đúng code Java Backend (Cột `A` → `H` / Index `0` → `7`)
| Cột Excel | Index | Tên trường trong Java (`LecturerService.java`) | Bắt buộc / Tùy chọn | Kiểu dữ liệu & Định dạng | Ràng buộc kiểm tra trong code & DB |
| :---: | :---: | :--- | :---: | :--- | :--- |
| **A** | `0` | `maGV` | **Bắt buộc** | `VARCHAR(20)` — Chuỗi, tự động `trim()` & IN HOA | Khớp regex `^[A-Za-z0-9_.-]{2,20}$` (`isValidUsername`). Nếu tạo mới: không được trùng `TAI_KHOAN.MaTaiKhoan` của CBNV/SV khác (`409 ERR-DATA-001`). Nếu đã có trong `GIANG_VIEN`: kích hoạt nhánh Update (Upsert). |
| **B** | `1` | `maKhoa` | **Bắt buộc** *(khi tạo mới)* | `VARCHAR(10)` — Mã Khoa, tự động `trim()` & IN HOA | Phải tồn tại trong `dbo.KHOA` với `TrangThai = N'Đang áp dụng'` (`400 ERR-VAL-001`). Khi Update, nếu để trống sẽ giữ `MaKhoa` cũ. |
| **C** | `2` | `hoTen` | **Bắt buộc** *(khi tạo mới)* | `NVARCHAR(100)` — Chuỗi tiếng Việt UTF-8 | Khi tạo mới: độ dài **2 đến 100 ký tự** (`400 ERR-VAL-001`). Khi Update, nếu để trống sẽ giữ `HoTen` cũ. |
| **D** | `3` | `emailTruong` | **Bắt buộc** *(khi tạo mới)* | `VARCHAR(100)` — Email, tự động `trim()` & chữ thường | Khớp `^[A-Za-z0-9._%+-]+@stu\.edu\.vn$` và ≤ 100 ký tự (`VAL-04`). Không trùng `TAI_KHOAN.EmailTruong` của tài khoản khác (`409 ERR-DATA-001`). Khi Update, nếu để trống sẽ giữ email cũ. |
| **E** | `4` | `hocVi` | Tùy chọn *(mặc định `Thạc sĩ`)* | `NVARCHAR(50)` — Enum tiếng Việt (phân biệt hoa/thường & dấu) | Nếu để trống khi tạo mới: tự gán `"Thạc sĩ"`; khi Update: giữ giá trị cũ. Nếu nhập, **phải khớp chính xác 1 trong 7 giá trị** (`VALID_DEGREES`): `Cử nhân/Kỹ sư`, `Cử nhân`, `Kỹ sư`, `Thạc sĩ`, `Tiến sĩ`, `Phó Giáo sư`, `Giáo sư`. |
| **F** | `5` | `boMon` | Tùy chọn | `NVARCHAR(100)` — Chuỗi tên Bộ môn | Để trống lưu `NULL`. *(Lưu ý khi Upsert Update: nếu cột F trống sẽ ghi đè `BoMon` cũ thành `NULL` vì map luôn chứa key `"boMon"`.)* |
| **G** | `6` | `dienThoai` | Tùy chọn | `VARCHAR(20)` — Chuỗi SĐT *(nên format Text trong Excel)* | Không có regex bắt buộc trong Java; tối đa 20 ký tự theo DDL; để trống lưu `NULL`. *(Lưu ý khi Upsert Update: để trống sẽ ghi đè SĐT cũ thành `NULL`.)* |
| **H** | `7` | `trangThaiGV` | Tùy chọn *(mặc định `Đang giảng dạy`)* | `NVARCHAR(30)` — Enum tiếng Việt | Chỉ đưa vào xử lý khi ô không rỗng. Nếu bỏ trống: tạo mới dùng `"Đang giảng dạy"`, Update giữ nguyên trạng thái cũ. Nếu nhập, **phải khớp chính xác 1 trong 2 giá trị** (`VALID_LECTURER_STATUSES`): `Đang giảng dạy` hoặc `Ngừng giảng dạy`. |

### 3.4. Ví dụ 2 dòng dữ liệu hợp lệ (Copy thẳng vào Excel — Chuẩn Java Backend 8 cột)
> **Điều kiện trước khi nạp:** Đã tạo Khoa `CNTT` và Khoa `QTKD` (`TrangThai = N'Đang áp dụng'`).

| MaGV | MaKhoa | HoTen | EmailTruong | HocVi | BoMon | DienThoai | TrangThaiGV |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| GV0001 | CNTT | TS. Nguyễn Minh Quân | quan.nm@stu.edu.vn | Tiến sĩ | Công nghệ Phần mềm | 0908123456 | Đang giảng dạy |
| GV0002 | QTKD | ThS. Lê Thị Hồng Nhung | nhung.lth@stu.edu.vn | Thạc sĩ | Quản trị Doanh nghiệp | 0912345678 | Đang giảng dạy |

---

## 4. Luồng 3: Import Sinh Viên & Tải Biểu Mẫu Sinh Viên

### 4.1. Mã nguồn xử lý thực tế
- **Endpoints:**
  - Import: `POST /api/v1/students/import` (API-024)
  - Tải biểu mẫu chuẩn từ Backend: `GET /api/v1/students/import-template` (API-025 — trả về tệp `MauImport_TanSinhVien_STU.xlsx`)
- **Java Servlet:** `backend-java-api/src/main/java/vn/edu/stu/portal/servlet/StudentServlet.java` (dòng 40–44, 75–87, 131–152)
- **Java Service:** `backend-java-api/src/main/java/vn/edu/stu/portal/service/StudentService.java` (dòng 69–78, 95–100, 167–252, 343–460)
- **Java DAO:** `backend-java-api/src/main/java/vn/edu/stu/portal/dao/StudentDao.java` (dòng 174–289)
- **Trigger & CHECK SQL:** `database/02_ddl_37tables_62fks.sql` (`CK_SINHVIEN_MaSV_Format`, `CK_SINHVIEN_SoCCCD_Digits`) và `database/03_triggers_and_security.sql` (`TRG_SINHVIEN_ValidateMaSV_Insert` — `VAL-17`)
- **Cổng 2 MVC:** `frontend-portal2-admin-mvc/STU.AcademicPortal.AdminMvc/Controllers/StudentsController.cs` (dòng 47–108), `Views/Students/Index.cshtml` (dòng 25–80)

### 4.2. Quy cách Sheet, Dòng & Giới hạn
- **Sheet:** Sheet đầu tiên (index `0`); file mẫu `GET /api/v1/students/import-template` đặt tên `MauImportTanSV`.
- **Dòng tiêu đề:** Row index `0` (dòng 1 Excel).
- **Dòng bắt đầu đọc dữ liệu:** Row index `1` (dòng 2 Excel).
- **Giới hạn:** Tệp `.xlsx` đúng Magic Bytes `PK`, dung lượng **≤ 10 MB**, tối đa **5.000 dòng dữ liệu**.
- **Cơ chế tự động gán Chương trình khung (`MaCTK`):** File Excel **không có cột `MaCTK`** (`StudentService.importStudentsExcel` chỉ đọc 14 cột `0..13`). Khi nạp từng sinh viên, backend tự tra `StudentDao.findDefaultCurriculumForCohort(MaNganh, NienKhoa)` từ lớp hành chính `MaLopHC`:
  1. Ưu tiên lấy `CHUONG_TRINH_KHUNG` khớp đúng `(MaNganh, NienKhoaApDung = NienKhoa)` có `TrangThai = N'Đang áp dụng'`.
  2. Nếu không có bản khớp niên khóa, tự động fallback lấy CTK gần nhất của cùng `MaNganh`.
  3. Nếu `MaNganh` chưa có bất kỳ bản ghi nào trong `CHUONG_TRINH_KHUNG` → báo lỗi `400 ERR-VAL-001`.

### 4.3. Bảng chi tiết 14 cột (Cột `A` → `N` / Index `0` → `13`)
| Cột Excel | Index | Tên cột trong Template / Code | Bắt buộc / Tùy chọn | Kiểu dữ liệu & Định dạng | Ràng buộc kiểm tra trong code & DB |
| :---: | :---: | :--- | :---: | :--- | :--- |
| **A** | `0` | `MaSV*` (`maSV`) | **Bắt buộc** | `VARCHAR(20)` — Đúng 10 ký tự, tự `trim()` & IN HOA | 1. Cú pháp (`VAL-17` + `CK_SINHVIEN_MaSV_Format`): **`^[A-Z]{2}[0-9]{8}$`** (2 chữ cái IN HOA + 8 chữ số).<br>2. Khớp liên bảng (`VAL-17` trong Java & Trigger `TRG_SINHVIEN_ValidateMaSV_Insert`): **5 ký tự đầu** `LEFT(MaSV, 5)` **BẮT BUỘC bằng** `NGANH.KyHieuBacHe + KHOA.MaSoKhoa + RIGHT(LOP_HANH_CHINH.NienKhoa, 2)` (VD: `DH` + `5` + `26` = `DH526` → `DH52600001`). Sai trả về **`422 ERR-VAL-002`**.<br>3. Không trùng `TAI_KHOAN.MaTaiKhoan` (`409 ERR-DATA-001`). **Không hỗ trợ Upsert.** |
| **B** | `1` | `HoTen*` (`hoTen`) | **Bắt buộc** | `NVARCHAR(100)` — Chuỗi tiếng Việt UTF-8 | Độ dài sau `trim()` phải từ **2 đến 100 ký tự** (`400 ERR-VAL-001`). |
| **C** | `2` | `NgaySinh* (YYYY-MM-DD)` (`ngaySinh`) | **Bắt buộc** | `DATE` — **Bắt buộc chuẩn `yyyy-MM-dd`** *(ô Excel phải để dạng Text)* | Parse chặt bằng `DateTimeFormatter.ISO_LOCAL_DATE` (`VAL-01`); **KHÔNG chấp nhận `dd/MM/yyyy`**. Độ tuổi tính theo `Năm hiện tại (UTC+07:00) − Năm sinh` phải thuộc **`[16..80]`** (`400 ERR-VAL-001`). |
| **D** | `3` | `GioiTinh` (`gioiTinh`) | Tùy chọn | `NVARCHAR(10)` — Chuỗi *(khuyến nghị `Nam` / `Nữ`)* | Không có ràng buộc enum cứng trong DB/Java; tối đa 10 ký tự; để trống lưu `NULL`. |
| **E** | `4` | `SoCCCD* (12 số)` (`soCCCD`) | **Bắt buộc** | `CHAR(12)` — **Đúng 12 chữ số** *(ô Excel phải để dạng Text)* | Khớp regex **`^[0-9]{12}$`** (`VAL-04` + `CK_SINHVIEN_SoCCCD_Digits`). Không được trùng `SINH_VIEN.SoCCCD` (`409 ERR-DATA-001`). |
| **F** | `5` | `EmailTruong* (@stu.edu.vn)` (`emailTruong`) | **Bắt buộc** | `VARCHAR(100)` — Email, tự `trim()` & chữ thường | Khớp `^[A-Za-z0-9._%+-]+@stu\.edu\.vn$` và ≤ 100 ký tự (`VAL-04`). Không trùng `TAI_KHOAN.EmailTruong` hoặc `SINH_VIEN.EmailTruong` (`409 ERR-DATA-001`). |
| **G** | `6` | `MaLopHC*` (`maLopHC`) | **Bắt buộc** | `VARCHAR(15)` — Mã lớp hành chính, tự `trim()` & IN HOA | Phải **tồn tại trước** trong `dbo.LOP_HANH_CHINH` (kết nối được `NGANH` → `KHOA`) và ngành tương ứng phải đã có ít nhất 1 `CHUONG_TRINH_KHUNG` (`400 ERR-VAL-001`). |
| **H** | `7` | `DienThoai` (`dienThoai`) | Tùy chọn | `VARCHAR(20)` — Chuỗi SĐT *(nên để dạng Text)* | Không có regex kiểm tra SĐT trong Java; tối đa 20 ký tự theo DDL; để trống lưu `NULL`. |
| **I** | `8` | `NoiSinh` (`noiSinh`) | Tùy chọn | `NVARCHAR(100)` — Chuỗi | Tối đa 100 ký tự; để trống lưu `NULL`. |
| **J** | `9` | `DanToc` (`danToc`) | Tùy chọn | `NVARCHAR(50)` — Chuỗi (VD: `Kinh`) | Tối đa 50 ký tự; để trống lưu `NULL`. |
| **K** | `10` | `TonGiao` (`tonGiao`) | Tùy chọn | `NVARCHAR(50)` — Chuỗi (VD: `Không`) | Tối đa 50 ký tự; để trống lưu `NULL`. |
| **L** | `11` | `QuocTich` (`quocTich`) | Tùy chọn | `NVARCHAR(50)` — Chuỗi | Nếu bỏ trống, cả Java (`StudentDao.java` dòng 283) và DB (`DF_SV_QuocTich`) tự động gán **`Việt Nam`**. |
| **M** | `12` | `DiaChiThuongTru` (`diaChiThuongTru`) | Tùy chọn | `NVARCHAR(250)` — Chuỗi | Tối đa 250 ký tự; để trống lưu `NULL`. |
| **N** | `13` | `DiaChiTamTru` (`diaChiTamTru`) | Tùy chọn | `NVARCHAR(250)` — Chuỗi | Tối đa 250 ký tự; để trống lưu `NULL`. |

### 4.4. Ví dụ 2 dòng dữ liệu hợp lệ (Copy thẳng vào Excel)
> **Điều kiện trước khi nạp:**
> - Khoa `CNTT` (`MaSoKhoa = 5`) → Ngành `CNTT` (`KyHieuBacHe = DH`) → CTK cho ngành `CNTT` khóa `D26` → Lớp `D26_TH01` (`NienKhoa = D26`) ⇒ tiền tố `VAL-17` là **`DH526`**.
> - Khoa `QTKD` (`MaSoKhoa = 7`) → Ngành `QTKD` (`KyHieuBacHe = DH`) → CTK cho ngành `QTKD` khóa `D26` → Lớp `D26_QT01` (`NienKhoa = D26`) ⇒ tiền tố `VAL-17` là **`DH726`**.

| MaSV* | HoTen* | NgaySinh* (YYYY-MM-DD) | GioiTinh | SoCCCD* (12 số) | EmailTruong* (@stu.edu.vn) | MaLopHC* | DienThoai | NoiSinh | DanToc | TonGiao | QuocTich | DiaChiThuongTru | DiaChiTamTru |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| DH52600001 | Nguyễn Văn An | 2008-05-15 | Nam | 079208001001 | dh52600001@stu.edu.vn | D26_TH01 | 0901234567 | TP. Hồ Chí Minh | Kinh | Không | Việt Nam | 180 Cao Lỗ, P.4, Q.8, TP. Hồ Chí Minh | 180 Cao Lỗ, P.4, Q.8, TP. Hồ Chí Minh |
| DH72600002 | Trần Thị Mai Chi | 2008-09-20 | Nữ | 079308002002 | dh72600002@stu.edu.vn | D26_QT01 | 0918765432 | Đồng Tháp | Kinh | Không | Việt Nam | TP. Sa Đéc, Tỉnh Đồng Tháp | Quận 8, TP. Hồ Chí Minh |

---

## 5. Thứ Tự Nạp Dữ Liệu Nền Bắt Buộc Trên Cổng 2 (Để Không Bị Rơi Vào `BaoCaoDongLoi.xlsx`)

Trên CSDL tinh khiết khởi tạo từ `database/04_seed_core_only.sql` (chỉ có 4 bảng RBAC và duy nhất tài khoản `IT_ADMIN`), cần thực hiện chính xác **6 bước theo thứ tự phụ thuộc khóa ngoại và giao diện Cổng 2** sau đây:

| Thứ tự | Tài khoản thao tác | Màn hình trên Cổng 2 MVC | Hành động & Lưu ý bắt buộc |
| :---: | :--- | :--- | :--- |
| **Bước 1** | `IT_ADMIN` (`ROLE_ADMIN_IT`) | `Quản trị Tài khoản & RBAC` → tab **CBNV & Kiêm nhiệm** | **Import Excel CBNV (Đợt 1 — các phòng ban cấp Trường)** hoặc tạo tay ít nhất 01 tài khoản **Chuyên viên Phòng Đào tạo (`ROLE_DAOTAO_CV`)**, cùng các vai trò `ROLE_DAOTAO_TRUONG`, `ROLE_KETOAN`, `ROLE_CTSV`, `ROLE_BANGIAMHIEU` *(cột `MaKhoa` để trống)*.<br>⚠️ **Chưa nạp dòng `ROLE_GIAOVUKHOA`** ở bước này vì bảng `KHOA` đang trống. |
| **Bước 2** | Chuyên viên P.ĐT (`ROLE_DAOTAO_CV`) | `Danh mục Nền & Giảng viên` → tab **Khoa, Ngành & Lớp HC** | **2a. Tạo Danh mục Khoa (`KHOA`):** nhập `MaKhoa` (VD: `CNTT`), **`MaSoKhoa` đúng 1 chữ số duy nhất `[0-9]`** (VD: `5`), `TenKhoa`, `EmailKhoa` (`@stu.edu.vn`).<br>**2b. Tạo Danh mục Ngành (`NGANH`):** chọn `MaKhoa`, nhập `MaNganh`, `TenNganh`, chọn `KyHieuBacHe` **đúng 2 chữ cái** (`DH`, `CD`, hoặc `LT` — bắt buộc đúng 2 ký tự để khớp `VAL-17`).<br>*(Sau bước 2a, `IT_ADMIN` đã có thể quay lại **Import Excel CBNV Đợt 2** cho các tài khoản **Giáo vụ Khoa `ROLE_GIAOVUKHOA`** có điền `MaKhoa` tương ứng.)* |
| **Bước 3** | Chuyên viên P.ĐT (`ROLE_DAOTAO_CV`) | `Chương trình Khung` → nút **Tạo mới CT Khung** | **Tạo Phiên bản Chương trình khung (`CHUONG_TRINH_KHUNG`)** cho từng Ngành & Niên khóa sắp nạp sinh viên (VD: `MaCTK = CTK_CNTT_D26`, `MaNganh = CNTT`, `NienKhoaApDung = D26`, thiết lập 5 ngưỡng Tiền TN & TN).<br>⚠️ Bắt buộc tạo trước Bước 6 vì luồng Import Sinh viên tự động tìm CTK theo `(MaNganh, NienKhoa)`. |
| **Bước 4** | Chuyên viên P.ĐT (`ROLE_DAOTAO_CV`) | `Danh mục Nền & Giảng viên` → tab **Giảng viên** | **Import Excel Giảng viên (`POST /api/v1/lecturers/import`)** bằng tệp tự soạn **đúng 8 cột chuẩn Java Backend (`A..H`)** ở Mục 3.3 *(không dùng thứ tự cột của nút "Mẫu (.xlsx)" trên Cổng 2)*.<br>⚠️ Nên thực hiện trước Bước 5 vì modal **Thêm Lớp hành chính** trên giao diện Cổng 2 yêu cầu chọn 01 Giảng viên `Đang giảng dạy` làm Cố vấn học tập. |
| **Bước 5** | Chuyên viên P.ĐT (`ROLE_DAOTAO_CV`) | `Danh mục Nền & Giảng viên` → tab **Khoa, Ngành & Lớp HC** | **Tạo Lớp hành chính (`LOP_HANH_CHINH`):**<br>• `MaLopHC`: khớp regex `^[A-Z][0-9]{2}_[A-Z0-9]{2,6}$` (VD: `D26_TH01`, `D26_QT01`).<br>• **`NienKhoa`: BẮT BUỘC nhập dạng ngắn kết thúc bằng 2 chữ số năm tuyển sinh** (VD: **`D26`**, `D25`, `D27`). ⚠️ **TUYỆT ĐỐI KHÔNG để nguyên giá trị mặc định `2027–2031`** của ô nhập trên Cổng 2 vì `VAL-17` cắt 2 ký tự cuối `RIGHT(NienKhoa, 2)` sẽ thành `31` thay vì `27`!<br>• Chọn `MaNganh` và `MaCVHT` (hệ thống tự động gán thêm vai trò `ROLE_CVHT` cho GV được chọn). |
| **Bước 6** | Chuyên viên P.ĐT (`ROLE_DAOTAO_CV`) → `IT_ADMIN` | `Hồ sơ Sinh viên` → `Quản trị Tài khoản & RBAC` | **6a.** Vào `Hồ sơ Sinh viên` → tải biểu mẫu chuẩn (`Tải mẫu (.xlsx)`) hoặc điền đúng 14 cột ở Mục 4.3 → bấm **Import Excel (.xlsx)**.<br>**6b.** Bấm **Gửi YC cấp TK** tại màn `Giảng viên` và màn `Hồ sơ Sinh viên` (`YEU_CAU_CAP_TK`).<br>**6c.** Đăng nhập `IT_ADMIN` → tab **Cấp tài khoản SV & GV** → bấm **Cấp tất cả hàng loạt** để kích hoạt đăng nhập (`Stu@2026`, `CoDoiMK = 0`, tự gán `ROLE_GIANGVIEN` / `ROLE_SINHVIEN`). |

---

## 6. Tổng Hợp Điểm Lệch Giữa Backend Java Và Cổng 2 MVC Ở 3 Luồng Import

| Luồng | Mức độ | Chi tiết điểm lệch (đối chiếu trực tiếp mã nguồn) | Cách tránh lỗi khi vận hành |
| :--- | :---: | :--- | :--- |
| **Import Giảng viên** (`POST /api/v1/lecturers/import`) | **Nghiêm trọng (Chặn Import)** | `MasterDataController.cs` (dòng 78–89) sinh tệp mẫu `BieuMau_Import_GiangVien.xlsx` với 5 cột theo thứ tự `MaGV, HoTen, EmailTruong, MaKhoa, HocVi`, trong khi Java `LecturerService.java` (dòng 194–203) đọc theo thứ tự 8 cột `maGV, maKhoa, hoTen, emailTruong, hocVi, boMon, dienThoai, trangThaiGV` (cột `B`, `C`, `D` bị đảo hoàn toàn). | **Không dùng nguyên thứ tự cột** của file mẫu tải từ nút **"Mẫu (.xlsx)"** trên Cổng 2; tạo file Excel theo đúng bảng 8 cột ở **Mục 3.3 & 3.4**. |
| **Import Nhân sự CBNV** (`POST /api/v1/admin/staff/import`) | **Trung bình (Hiển thị UI)** | Thứ tự 7 cột giữa `SystemAdminController.DownloadStaffTemplate()` và `AdminAccountService.importStaffExcel()` **khớp 100%**. Tuy nhiên: (1) `SystemAdminController.ImportStaff()` (dòng 77–95) và `Views/SystemAdmin/Index.cshtml` chỉ in `TempData["Success"] = res.Message`, **không hiển thị thống kê `successRows/errorRows` và không hiện nút tải `BaoCaoDongLoi.xlsx`** dù Backend có sinh tệp lỗi trong `private-storage/reports/`; (2) MVC chưa chặn kích thước `> 5 MB` trước khi gửi (Backend vẫn chặn `400 ERR-FILE-002`); (3) Dòng mẫu `GVK_XD` trong template Cổng 2 dùng `MaKhoa = XD` chưa tồn tại nếu chưa tạo Khoa `XD`. | Kiểm tra lại số CBNV mới hiển thị trong bảng danh sách sau khi upload; nếu thiếu dòng nào, kiểm tra tệp `BaoCaoDongLoi_*.xlsx` mới nhất trong `private-storage/reports/` hoặc gọi API trực tiếp để xem JSON `errors`. |
| **Import Sinh viên** (`POST /api/v1/students/import`) | **Khớp 100% ở luồng Import** *(có 2 lưu ý ở modal tạo Lớp HC)* | Luồng tải mẫu (`GET /api/v1/students/import-template`), upload multipart `excelFile`, giới hạn `10 MB`, hiển thị bảng lỗi và tải `BaoCaoDongLoi.xlsx` **khớp 100%** giữa Java Backend và Cổng 2 MVC.<br>*Lưu ý liên quan dữ liệu nền tại `Views/MasterData/Index.cshtml` (dòng 468, 473):* Modal **Thêm Lớp hành chính** để sẵn `value="2027–2031"` ở ô `NienKhoa` (sẽ làm sai tiền tố `VAL-17` nếu không sửa thành dạng `D27`) và dropdown `MaCVHT` không có dòng trống (nên cần nạp Giảng viên trước khi tạo Lớp HC trên giao diện Cổng 2). | Sửa ô `NienKhoa` thành dạng ngắn `D26`/`D27` khi tạo Lớp HC và nạp Giảng viên + Chương trình khung trước khi Import Sinh viên. |
