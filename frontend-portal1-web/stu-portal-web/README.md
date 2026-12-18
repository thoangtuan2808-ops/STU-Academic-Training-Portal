# Hệ thống Cổng thông tin Đào tạo Đại học (University Portal) – Cổng 1 Hoàn chỉnh (Sinh viên + Giảng viên + CVHT) – v1.2

Mã nguồn Frontend **Cổng 1 (Web HTML5/CSS3/Vanilla JS + Bootstrap 5)** hỗ trợ đầy đủ 03 vai trò **Sinh viên (`ROLE_SINHVIEN`)**, **Giảng viên (`ROLE_GIANGVIEN`)** và **Cố vấn học tập kiêm nhiệm (`ROLE_CVHT`)**, kèm **Mock Mode (`USE_MOCK = true`)** bám sát 100% **BRD v2.5**, **SRS v1.2**, **FRS v1.2** và **ERD v7 (37 Bảng – 62 FK)**.

## 1. Danh mục 17 trang HTML hoàn chỉnh (`pages/`)
### Nhóm Dùng chung & Sinh viên (10 trang)
- `pages/login.html` (`SCR-001`, `SCR-003`): Đăng nhập 2 nhóm vai trò (không mở tự ĐK, IP Rate-Limit 10 lỗi/phút/IP) & Quên mật khẩu OTP 6 số qua Email trường (10p, Cooldown 60s).
- `pages/notifications.html` (`SCR-008`): Khung Thông báo PDF 2 tab (Phòng Đào tạo / Khoa CNTT) dùng chung cho cả SV, GV, CVHT.
- `pages/profile.html` (`SCR-014`): Hồ sơ cá nhân Sinh viên khóa Read-only 100%, Độ tuổi tính động.
- `pages/curriculum.html` (`SCR-024`): Chương trình khung theo phiên bản Niên khóa + 5 ngưỡng Tiền TN & Tốt nghiệp động (ERD v7).
- `pages/registration.html` (`SCR-031`): ĐKHP 2 đợt (3 ĐK BR-05, RowVersion 409 BR-06, Xóa mềm BR-22).
- `pages/timetable.html` (`FR-SV-03`): Thời khóa biểu tuần (chính khóa + dạy bù đã duyệt) & Lịch thi cuối kỳ kèm SBD, Cấm thi (>20%) và cờ Cần làm bản cam kết học phí (BR-23).
- `pages/finance.html` (`SCR-036`, `SCR-034`): Công nợ, BHYT, mã động VietQR EMVCo, Khóa cổng BR-23 & Biên lai PDF `BM-FIN-01`.
- `pages/grades.html` (`SCR-046`): Bảng điểm, GPA/CPA & gửi Đơn phúc khảo trong 7 ngày (`BR-16`).
- `pages/student-ctsv.html` (`FR-SV-05`): Điểm sàn 70đ, kết quả SHCD/Khám SK, Khai báo nội/ngoại trú kèm ảnh VNeID, Hoạt động CTXH và Tự chấm ĐRL Cấp 1 liên thông trực tiếp sang CVHT `GV0142`.
- `pages/graduation.html` (`SCR-053`, `SCR-050`): Tiến độ 4 ĐK Tốt nghiệp động theo niên khóa, Khóa luận T5/T11 & nộp chứng chỉ quốc tế.

### Nhóm Giảng viên & Cố vấn học tập (7 trang mới)
- `pages/gv-timetable.html` (`SCR-028`): TKB giảng dạy, Lịch coi thi & Lập phiếu Báo nghỉ – Dạy bù kiểm tra xung đột phòng/GV tức thời (`BR-07`).
- `pages/gv-attendance.html` (`SCR-039`): Điểm danh chuyên cần **Mobile-First & PC**, mặc định Có mặt, quy đổi `02 đi trễ = 01 vắng KP`, tô đỏ `> 20%` & Khóa điểm danh buổi cuối (`Đang học → Chờ điểm thi`).
- `pages/gv-midterm-grades.html` (`SCR-040`, `SCR-047`): Nhập/Khóa Điểm QT & GK + Lập Tờ trình xin Mở khóa Sửa điểm kèm ảnh minh chứng (`API-089` / `BR-15`).
- `pages/gv-blind-grading.html` (`SCR-044`): Chấm & Khóa Túi bài thi dọc phách ẩn danh **đúng 5 cột chuẩn `BM-EXAM-02`** (tuyệt đối không có MSSV/Họ tên – `BR-13`), kiểm tra đủ 100% phách trước khi khóa (`ERR-EXAM-001`), có nút test gọi chéo túi GV khác (`403 ERR-RBAC-003`) và xuất mẫu CSV 5 cột.
- `pages/gv-thesis.html` (`SCR-052`): Hướng dẫn & Chấm Khóa luận theo **02 Đợt cố định (Tháng 5 & Tháng 11 – độc lập học kỳ)**, tích Cho phép bảo vệ (`0 → 0.0/F`) và chấm 3 đầu điểm `30–30–40 = 100%` (`BR-14`).
- `pages/cvht-portal.html` (`SCR-015`, `SCR-049`): Phân hệ riêng cho **Cố vấn học tập (`ROLE_CVHT`)** gồm Tab theo dõi Lớp hành chính chủ nhiệm (`D23_TH03`) và Tab duyệt/trả về Phiếu ĐRL Cấp 2 theo khung 5 tiêu chí (`BM-CTSV-01`).
- `pages/gv-profile.html` (`SCR-018`): Hồ sơ cơ bản Giảng viên (đồng bộ từ Nhân sự – `BR-03`) hiển thị đầy đủ vai trò kiêm nhiệm RBAC.

## 2. Tài khoản Demo nhanh (Mật khẩu chung: `Stu@2026`)
- **`GV0142`** (*ThS. Nguyễn Minh Tâm* – **Kiêm nhiệm `ROLE_GIANGVIEN` + `ROLE_CVHT`**): Thử đầy đủ tất cả các màn hình Giảng viên + Tab `CVHT & ĐRL C2`.
- **`GV0089`** (*TS. Phạm Minh Đức* – `ROLE_GIANGVIEN` thuần): Menu tự ẩn mục CVHT; có túi phách `TUI_261_CS315_01` (thiếu 1 số phách để test `ERR-EXAM-001`) và 2 SV Khóa luận (1 đạt, 1 bị đánh Không được bảo vệ `0.0/F`).
- **`DH52302228`**, **`DH52301845`** (Cảnh báo 15 TC), **`DH52403110`** (Khóa cổng học phí `BR-23`).

## 3. Chuyển sang gọi Java Core API thật
Mở `assets/js/config.js` và đổi:
```js
USE_MOCK: false,
API_BASE_URL: "http://localhost:8080/api/v1"
```
