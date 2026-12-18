# Hệ thống Cổng thông tin Đào tạo Đại học (University Portal) – Cổng 2 Quản trị (ASP.NET Core MVC .NET 9.0 BFF) – v2.0 Clean

Bản hoàn thiện toàn bộ 13 Controller & 17 Razor Views cho **7 vai trò Quản trị**, đã làm sạch 100% nhãn chú thích kỹ thuật khỏi giao diện hiển thị (sẵn sàng chụp ảnh trực tiếp cho tài liệu FRS v1.2) và bổ sung đầy đủ:
- **Cấp tài khoản hàng loạt SV & GV (`SystemAdmin`)** liên thông trực tiếp với nút **Gửi yêu cầu cấp tài khoản** từ `Students` & `MasterData` (Phòng Đào tạo).
- **Danh mục Nền & Giảng viên (`MasterData`)**: Giảng viên, Khoa, Ngành, Lớp HC & Đổi CVHT, Phòng học & Lịch nghỉ Lễ, Môn học & Đề cương PDF, Năm học – Học kỳ.
- **Tổ chức Thi & Phách (`Exams`)**: Đề cử coi/chấm thi, xác nhận bàn giao đề thi, dọc phách & giao túi chấm, ghép phách & công bố điểm.
- **Lớp học phần & ĐKHP (`Planning`)**: Mở lớp & Xếp phòng, Phân công GV, Duyệt Báo nghỉ – Dạy bù, Điều phối 2 Đợt ĐKHP & Chốt sổ.
- **Tài chính (`Finance`)**: Đối soát VietQR 24h LV, Biểu phí (kèm mức **BHTN tự nguyện**), Hoàn phí & Quyết toán thù lao GV.
- **CTSV (`Ctsv`)** & **Khóa luận / Tốt nghiệp (`Graduation`)**: Mở đợt Khóa luận linh hoạt (mặc định T5/T11 & bổ sung `DotSo 1..12`), Hậu kiểm chứng chỉ, Xét Học vụ / Học bổng / Tiền TN và Xét Tốt nghiệp 4 ĐK động.

## Cách chạy nhanh
```bash
dotnet run
```
Truy cập `https://localhost:7145`, mở mục thu gọn *"Chọn nhanh tài khoản phòng ban dùng thử"* ở cuối trang đăng nhập (mật khẩu chung `Stu@2026`). Đổi `"UseMockMode": false` trong `appsettings.json` để nối sang Java Core API.
