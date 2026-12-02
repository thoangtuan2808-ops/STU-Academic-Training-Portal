**TRƯỜNG ĐẠI HỌC CÔNG NGHỆ SÀI GÒN (STU)**  
**KHOA CÔNG NGHỆ THÔNG TIN**

━━━━━━━━━━━━━━━ ◆ ━━━━━━━━━━━━━━━

| **TÀI LIỆU ĐẶC TẢ YÊU CẦU HỆ THỐNG**<br>**(SOFTWARE REQUIREMENTS SPECIFICATION – SRS)**<br><br>**ĐỀ TÀI: HỆ THỐNG CỔNG THÔNG TIN ĐÀO TẠO TÍN CHỈ**<br>**(ACADEMIC TRAINING PORTAL)** |
| --- |

| Hạng mục thông tin | Nội dung chi tiết |
| --- | --- |
| **Tên dự án** | Hệ thống Cổng thông tin Đào tạo Tín chỉ (Academic Training Portal) |
| **Đơn vị áp dụng** | Trường Đại học Công nghệ Sài Gòn (STU) – Khoa Công nghệ Thông tin |
| **Tác giả / Người biên soạn** | Trần Hoàng Tuấn  \|  MSSV: DH52302228  \|  Lớp: D23_TH03 |
| **Ngày ban hành** | 28/11/2026 |
| **Phiên bản tài liệu** | Phiên bản 1.2 (Đồng bộ 100% BRD v2.6, ERD v7.1 – 37 Bảng / 62 FK, FRS v1.2 Final & 24 Sơ đồ UML/ERD) |
| **Chuẩn đặc tả tuân thủ** | IEEE Std 830-1998 / ISO/IEC/IEEE 29148 & UML 2.5 |
| **Kiến trúc công nghệ khóa** | Web HTML5/CSS3/JS + Bootstrap 5 (SV/GV)  \|  ASP.NET Core MVC C# – BFF (Admin)  \|  Java Core API (Single Gateway)  \|  Microsoft SQL Server (37 Bảng – 62 FK – Chuẩn 3NF) |
| **Quy mô thiết kế & Múi giờ** | 15.000–20.000 SV Active, 2.000–3.000 CCU giờ cao điểm, SLA >= 99.9%, RPO <= 15p, RTO <= 2h, Múi giờ chuẩn UTC+07:00 |

## BẢNG KIỂM SOÁT PHIÊN BẢN TÀI LIỆU (VERSION CONTROL)

| Phiên bản | Ngày cập nhật | Tác giả | Mô tả nội dung thay đổi | Trạng thái |
| --- | --- | --- | --- | --- |
| **0.5** | 15/11/2026 | Trần Hoàng Tuấn | Chốt khung Mục lục SRS 7 chương chuẩn IEEE 830 / ISO 29148 và kiến trúc 4 tầng lai (2 Frontend + Java Core API + SQL Server). | Bản nháp |
| **0.8** | 18/11/2026 | Trần Hoàng Tuấn | Hoàn thiện kiểm toán đồng bộ 100% 24 sơ đồ (Kiến trúc, BFD 99 lá, 8 Use Case & 44 mã UC, 6 Activity v2, 4 State Machine, 3 SSD, ERD v6 – 37 bảng 64 FK) với BRD v2.4. | Đã rà soát |
| **1.0** | 20/11/2026 | Trần Hoàng Tuấn | Tổng hợp tài liệu SRS v1.0 đầy đủ 7 chương, chuẩn hóa quy ước REST API, chừa sẵn 24 khung định vị chèn sơ đồ và khóa ma trận truy vết 4 chiều sang FRS. | Đã thay thế |
| **1.1** | 23/11/2026 | Trần Hoàng Tuấn | Đồng bộ hoàn toàn với BRD v2.5, ERD v7 (37 Bảng – 62 FK) & FRS v1.1: tách KHOA_LUAN_TOT_NGHIEP (2 đợt cố định T5/T11) & HO_SO_XET_TOT_NGHIEP khỏi NAM_HOC_HOC_KY (-2 FK), bổ sung 5 cột ngưỡng TN động trên CHUONG_TRINH_KHUNG, NienKhoaApDung trên DANH_MUC_CHUNG_CHI, MaSoKhoa/KyHieuBacHe & VAL-17 (mã SV DH523xxxxx). | Đã thay thế |
| **1.2** | 28/11/2026 | Trần Hoàng Tuấn | Đồng bộ 100% với BRD v2.6, ERD v7.1 (37 Bảng – 62 FK) & FRS v1.2 Final (giữ nguyên 106 REST API): (1) Tách PhiBHTN_TuNguyen trên NAM_HOC_HOC_KY & thêm CoDangKyBHTN BIT DEFAULT 0 trên CONG_NO_HOC_KY; (2) Nới linh hoạt Đợt Khóa luận CHECK (DotSo BETWEEN 1 AND 12) mặc định T5 & T11; (3) Bổ sung luồng P.ĐT gửi yêu cầu cấp TK SV/GV mới (YEU_CAU_CAP_TK) sang IT trên TO_TRINH_PHE_DUYET. | Chính thức |

## PHÊ DUYỆT & BÀN GIAO TÀI LIỆU (SIGN-OFF)

| Vai trò thẩm định | Họ và tên | Ngày duyệt | Chữ ký xác nhận |
| --- | --- | --- | --- |
| **Người biên soạn (BA / System Analyst)** | Trần Hoàng Tuấn (DH52302228) | 28/11/2026 |  |
| **Giảng viên hướng dẫn / Thẩm định** | .................................................. | ....../....../2026 |  |
| **Đại diện Phòng Đào tạo / Nghiệp vụ** | .................................................. | ....../....../2026 |  |

# MỤC LỤC TÀI LIỆU (TABLE OF CONTENTS)

Mục lục dưới đây trình bày đầy đủ cấu trúc 7 Chương của tài liệu SRS v1.2 chuẩn IEEE 830 / ISO 29148. (Trong Microsoft Word, có thể vào References -> Table of Contents để sinh thêm bảng đánh số trang tự động để cập nhật số trang tự động (tài liệu đã chèn đủ 24 sơ đồ PNG)).

| Mục | Nội dung chương / đề mục | Vị trí |
| --- | --- | --- |
| **CHƯƠNG 1** | GIỚI THIỆU (INTRODUCTION) | Mục 1.1 – 1.4 |
| **1.1** | Mục đích & Vị trí cầu nối tài liệu (BRD v2.6 -> SRS v1.2 -> FRS v1.2 Final) | Chương 1 |
| **1.2** | Phạm vi hệ thống (In-Scope 9 phân hệ + Migration 6 bước & Out-of-Scope) | Chương 1 |
| **1.3** | Thuật ngữ chuyên ngành & Từ viết tắt (Glossary chuẩn hóa) | Chương 1 |
| **1.4** | Tài liệu tham chiếu & Bộ hiện vật sơ đồ đồng bộ (ERD v7.1 – 62 FK) | Chương 1 |
| **CHƯƠNG 2** | MÔ TẢ TỔNG QUAN HỆ THỐNG (OVERALL DESCRIPTION) | Mục 2.1 – 2.5 |
| **2.1** | Kiến trúc tổng thể 4 tầng lai & Ngữ cảnh hệ thống (Hình 2.1) | Chương 2 |
| **2.2** | Phân rã chức năng hệ thống BFD – 7 Phân hệ, 25 Nhóm, 99 Ô lá (Hình 2.2) | Chương 2 |
| **2.3** | Tác nhân người dùng (10 Vai trò), RBAC động 4 bảng & Ma trận CRUD+A (30 dòng) | Chương 2 |
| **2.4** | Môi trường vận hành & Ma trận tương thích Thiết bị / Trình duyệt | Chương 2 |
| **2.5** | Giả định & Ràng buộc thiết kế bắt buộc | Chương 2 |
| **CHƯƠNG 3** | MÔ HÌNH HÓA YÊU CẦU & LUỒNG NGHIỆP VỤ | Mục 3.1 – 3.5 |
| **3.1** | Biểu đồ Use Case (Hình 3.1 – 3.8) & Danh mục 44 mã định danh UC-01 – UC-44 | Chương 3 |
| **3.2** | Đặc tả 6 Luồng Hoạt động cốt lõi chuẩn UML 2.5 (Hình 3.9 – 3.14) | Chương 3 |
| **3.3** | Mô hình Vòng đời Trạng thái 15 thực thể & 4 State Machine (Hình 3.15 – 3.18) | Chương 3 |
| **3.4** | Sơ đồ Tuần tự mức Hệ thống – 3 SSD kỹ thuật lõi (Hình 3.19 – 3.21) | Chương 3 |
| **3.5** | Chuẩn hóa 25 Quy tắc nghiệp vụ (BR-01 – BR-25) sang cơ chế cưỡng chế kỹ thuật | Chương 3 |
| **CHƯƠNG 4** | YÊU CẦU GIAO DIỆN NGOÀI & TÍCH HỢP | Mục 4.1 – 4.4 |
| **4.1** | Nguyên tắc Giao diện Người dùng (UI/UX Mobile-First vs Admin PC) | Chương 4 |
| **4.2** | Tích hợp Dịch vụ Ngoài (SMTP TLS, VietQR EMVCo) & Quy ước RESTful API | Chương 4 |
| **4.3** | Bảo mật Kênh truyền, Xác thực, Phiên & Kiểm soát Truy cập (NFR-01) | Chương 4 |
| **4.4** | Đặc tả 5 Mẫu biểu xuất bản & Quy tắc Nạp tệp / Import Excel (NFR-02) | Chương 4 |
| **CHƯƠNG 5** | YÊU CẦU DỮ LIỆU & CHUYỂN ĐỔI GO-LIVE | Mục 5.1 – 5.3 |
| **5.1** | Mô hình Dữ liệu tổng thể ERD v7.1 – 37 Bảng, 62 Khóa ngoại, Chuẩn 3NF (Hình 5.1) | Chương 5 |
| **5.2** | Tóm tắt Kiến trúc CSDL 37 bảng (6 nhóm) & 5 Quyết định Thiết kế trọng yếu | Chương 5 |
| **5.3** | Yêu cầu Chuyển đổi & Nạp dữ liệu lịch sử 6 bước trước Go-live (FR-PDT-05) | Chương 5 |
| **CHƯƠNG 6** | YÊU CẦU PHI CHỨC NĂNG & KHUNG NGHIỆM THU | Mục 6.1 – 6.4 |
| **6.1** | Chỉ số định lượng Quy mô, Hiệu năng (P95) & Độ khả dụng SLA (NFR-05, NFR-07) | Chương 6 |
| **6.2** | Toàn vẹn Dữ liệu, Kiểm soát Đồng thời (RCSI/RowVersion) & Kiểm toán (NFR-04, NFR-06) | Chương 6 |
| **6.3** | Sao lưu, Khôi phục Thảm họa (RPO/RTO) & Khả năng Bảo trì (NFR-07, NFR-08) | Chương 6 |
| **6.4** | Bộ 26 Tiêu chí Nghiệm thu Nghiệp vụ & Kỹ thuật (AC-01 – AC-26) | Chương 6 |
| **CHƯƠNG 7** | MA TRẬN TRUY VẾT YÊU CẦU & TIỀN ĐỀ BÀN GIAO SANG FRS | Mục 7.1 – 7.2 |
| **7.1** | Ma trận Truy vết 4 chiều (SRS 44 UC ↔ BRD v2.6 ↔ ERD v7.1 ↔ FRS v1.2 Final & AC) | Chương 7 |
| **7.2** | Quy ước Kế thừa & Khung Chuẩn Đặc tả Chi tiết cho Tài liệu FRS v1.2 Final | Chương 7 |

# DANH MỤC 24 HÌNH SƠ ĐỒ TRONG TÀI LIỆU

Tài liệu đã chèn đầy đủ trọn bộ 24 sơ đồ PNG chất lượng cao kèm chú thích chuẩn tại từng chương mục tương ứng (trong đó Hình 2.2 và Hình 5.1 được bố trí riêng trên trang xoay ngang Landscape, đã cập nhật Hình 5.1 sang ERD v7.1 – 37 Bảng, 62 Khóa ngoại):

| Số hình | Tên sơ đồ trong SRS v1.2 | Tệp Draw.io nguồn | Tab tương ứng | Vị trí |
| --- | --- | --- | --- | --- |
| **Hình 2.1** | Sơ đồ Kiến trúc Tổng thể Hệ thống (4 Tầng lai & Dịch vụ ngoài) | Goi1_KienTruc_3SSD_SRS_DrawIO.xml | 1. Kiến trúc Tổng thể Hệ thống | Chương 2.1 |
| **Hình 2.2** | Sơ đồ Phân rã Chức năng BFD Toàn hệ thống (7 Phân hệ – 25 Nhóm – 99 Ô lá) | ERD_37Bang_BFD_99La_BRDv25_DrawIO-v7.1.xml | 2. BFD Toàn hệ thống (BRD v2.4 – 99 lá) | Chương 2.2 |
| **Hình 3.1** | Biểu đồ Use Case Tổng quát Toàn hệ thống (UC-01 – UC-44) | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 0. Use Case Tổng quát | Chương 3.1 |
| **Hình 3.2** | Biểu đồ Use Case Phân hệ 1 – Quản trị Tài khoản, RBAC, Thông báo & Migration | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 1. Tài khoản, RBAC & Thông báo | Chương 3.1 |
| **Hình 3.3** | Biểu đồ Use Case Phân hệ 2 – Quản lý Hồ sơ Sinh viên, Giảng viên & Trạng thái | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 2. Hồ sơ SV & Giảng viên | Chương 3.1 |
| **Hình 3.4** | Biểu đồ Use Case Phân hệ 3 – Quản lý Danh mục Đào tạo nền & CT Khung | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 3. Danh mục Đào tạo nền | Chương 3.1 |
| **Hình 3.5** | Biểu đồ Use Case Phân hệ 4 – Mở lớp, TKB, Báo nghỉ – Dạy bù & ĐKHP 2 đợt | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 4. Mở lớp, TKB & ĐKHP 2 đợt | Chương 3.1 |
| **Hình 3.6** | Biểu đồ Use Case Phân hệ 5 – Tài chính, BHYT, VietQR 24h LV & Thù lao | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 5. Tài chính, BHYT & VietQR | Chương 3.1 |
| **Hình 3.7** | Biểu đồ Use Case Phân hệ 6 – Điểm danh, Khảo thí Dọc phách, Điểm & Phúc khảo | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 6. Điểm danh, Khảo thí & Điểm | Chương 3.1 |
| **Hình 3.8** | Biểu đồ Use Case Phân hệ 7 – CTSV, ĐRL 3 cấp, Khóa luận (N:N), TN & BI | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | 7. CTSV, Khóa luận, TN & BI | Chương 3.1 |
| **Hình 3.9** | Sơ đồ Hoạt động 1 – Xác thực, Phân quyền RBAC động & Khôi phục OTP | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | 1. Đăng nhập, RBAC & OTP | Chương 3.2 |
| **Hình 3.10** | Sơ đồ Hoạt động 2 – Mở lớp, ĐKHP 2 đợt, Duyệt hủy lớp & Chốt sổ | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | 2. Mở lớp & ĐKHP 2 đợt | Chương 3.2 |
| **Hình 3.11** | Sơ đồ Hoạt động 3 – Thanh toán VietQR, Đối soát 24h LV & Hoàn phí | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | 3. Tài chính, VietQR & Hoàn phí | Chương 3.2 |
| **Hình 3.12** | Sơ đồ Hoạt động 4 – Điểm danh, Khảo thí Dọc phách & Công bố Bảng điểm | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | 4. Điểm danh, Dọc phách & Điểm | Chương 3.2 |
| **Hình 3.13** | Sơ đồ Hoạt động 5 – Phúc khảo (7 ngày) & Mở khóa Sửa điểm bất kiêm nhiệm | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | 5. Phúc khảo & Sửa điểm | Chương 3.2 |
| **Hình 3.14** | Sơ đồ Hoạt động 6 – ĐRL 3 cấp, Tiền TN – Khóa luận (T5/T11) & Xét Tốt nghiệp 4 ĐK | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | 6. ĐRL 3 cấp, Khóa luận & TN | Chương 3.2 |
| **Hình 3.15** | Sơ đồ Máy trạng thái 1 – Vòng đời Lớp học phần (8 trạng thái chuẩn) | Goi3_StateMachine_4VongDoi_UML25_SRS_DrawIO.xml | 1. Lớp học phần (8 trạng thái) | Chương 3.3 |
| **Hình 3.16** | Sơ đồ Máy trạng thái 2 – Vòng đời Túi bài thi dọc phách (5 TT) & Đơn phúc khảo (3 TT) | Goi3_StateMachine_4VongDoi_UML25_SRS_DrawIO.xml | 2. Túi bài thi (5 TT) & Phúc khảo | Chương 3.3 |
| **Hình 3.17** | Sơ đồ Máy trạng thái 3 – Vòng đời Giao dịch VietQR (4 TT), Công nợ (5 TT) & Hoàn phí (3 TT) | Goi3_StateMachine_4VongDoi_UML25_SRS_DrawIO.xml | 3. Công nợ, VietQR & Hoàn phí | Chương 3.3 |
| **Hình 3.18** | Sơ đồ Máy trạng thái 4 – Vòng đời Hồ sơ Học vụ SV (6 TT) & Khóa luận TN (4 TT) | Goi3_StateMachine_4VongDoi_UML25_SRS_DrawIO.xml | 4. Hồ sơ Học vụ (6 TT) & Khóa luận | Chương 3.3 |
| **Hình 3.19** | Sơ đồ Tuần tự SSD-01 – Xác thực 2 cổng (HTML/JS JWT vs MVC BFF), Rate-Limit & Khóa cổng HP | Goi1_KienTruc_3SSD_SRS_DrawIO.xml | 2. SSD-01 Xác thực 2 cổng & Khóa cổng | Chương 3.4 |
| **Hình 3.20** | Sơ đồ Tuần tự SSD-02 – Đăng ký Học phần đồng thời 2 SV tranh 1 chỗ cuối (RowVersion) | Goi1_KienTruc_3SSD_SRS_DrawIO.xml | 3. SSD-02 ĐKHP đồng thời (RowVersion) | Chương 3.4 |
| **Hình 3.21** | Sơ đồ Tuần tự SSD-03 – Lập & Phê duyệt Mở khóa Sửa điểm bất kiêm nhiệm & AUDIT_LOG | Goi1_KienTruc_3SSD_SRS_DrawIO.xml | 4. SSD-03 Sửa điểm & AUDIT_LOG | Chương 3.4 |
| **Hình 5.1** | Sơ đồ Thực thể Kết hợp ERD v7.1 Toàn hệ thống (37 Bảng – 62 Khóa ngoại – Chuẩn 3NF) | ERD_37Bang_BFD_99La_BRDv25_DrawIO-v7.1.xml | 1. Sơ đồ ERD (37 Bảng – 62 FK – BRD v2.4 / FRS v1.2 Final) | Chương 5.1 |

# CHƯƠNG 1. GIỚI THIỆU (INTRODUCTION)

## 1.1. Mục đích & Vị trí cầu nối của tài liệu

Tài liệu Đặc tả Yêu cầu Hệ thống (Software Requirements Specification – SRS) phiên bản 1.2 cho Hệ thống Cổng thông tin Đào tạo Tín chỉ (Trường Đại học Công nghệ Sài Gòn – STU) được biên soạn theo tiêu chuẩn IEEE Std 830-1998 và ISO/IEC/IEEE 29148. Tài liệu chuyển hóa toàn bộ nhu cầu nghiệp vụ, 25 quy tắc nghiệp vụ (BR-01 – BR-25) và 26 tiêu chí nghiệm thu (AC-01 – AC-26) từ Tài liệu Đặc tả Yêu cầu Nghiệp vụ (BRD v2.6) thành bản đặc tả yêu cầu hệ thống hoàn chỉnh gồm kiến trúc phân tầng, mô hình hóa UML 2.5, hợp đồng tích hợp ngoài, mô hình dữ liệu ERD v7.1 (37 bảng – 62 khóa ngoại chuẩn 3NF) và các chỉ tiêu phi chức năng định lượng.

Trong bộ ba tài liệu phân tích – thiết kế chuẩn (BRD v2.6 -> SRS v1.2 -> FRS v1.2 Final), mỗi tài liệu đảm nhận một tầng trách nhiệm độc lập nhằm loại bỏ hoàn toàn sự trùng lặp nội dung:

- **BRD v2.6 (Why & Business What):** Chốt bài toán nghiệp vụ, phạm vi 9 phân hệ, 10 nhóm bên liên quan, quy trình vận hành đại học, 25 quy tắc nghiệp vụ (gồm Đợt Khóa luận linh hoạt (mặc định T5/T11, mở rộng DotSo 1..12), Đợt xét tốt nghiệp độc lập học kỳ, 5 ngưỡng TN động theo niên khóa) và khung nghiệm thu UAT.
- **SRS v1.2 (Tài liệu này – System Scope, Architecture, Models, Data & NFRs):** Khóa kiến trúc công nghệ 4 tầng lai (2 Frontend + Java Core API Single Gateway + SQL Server), chuẩn hóa 24 sơ đồ mô hình hóa (Kiến trúc, BFD 99 lá, 8 Use Case & 44 mã định danh UC-01 – UC-44, 6 Activity, 4 State Machine, 3 SSD, ERD v7.1 – 37 bảng 62 FK), quy ước chung RESTful API, mẫu biểu và chỉ tiêu hiệu năng/bảo mật.
- **FRS v1.2 Final (Screen-level & API-level How):** Kế thừa trực tiếp dải mã UC-01 – UC-44, cấu trúc ERD v7.1 và quy ước REST API từ SRS để đặc tả chi tiết 54 màn hình (SCR-001 – SCR-054), 17 quy tắc kiểm tra (VAL-01 – VAL-17), 39 mã lỗi (ERR-*), 68 mã quyền nguyên tử (MaQuyen) và 106 Endpoint RESTful (API-001 – API-106).

## 1.2. Phạm vi hệ thống (Project Scope)

### 1.2.1. Trong phạm vi hệ thống (In-Scope)

Hệ thống số hóa khép kín toàn bộ vòng đời học tập của sinh viên từ lúc nhập học đầu khóa đến khi xét công nhận tốt nghiệp, bao gồm 9 phân hệ nghiệp vụ (gom thành 7 phân hệ cấu trúc trên BFD & Use Case) và công cụ chuyển đổi dữ liệu Go-live:

- **Phân hệ 1 – Định danh, Bảo mật, RBAC động & Khung thông báo PDF:** Cấp phát tài khoản tập trung (2 trạng thái, không khóa tạm 15p), nạp danh mục CBNV do IT thực hiện (FR-IT-02), phân quyền RBAC động 4 bảng hỗ trợ kiêm nhiệm, đổi MK, khôi phục OTP 6 số qua Email trường (10p), Khung thông báo PDF 2 tab và AUDIT_LOG bất biến.
- **Phân hệ 2 – Hồ sơ Học vụ, Danh mục Đào tạo nền & Migration 6 bước Go-live:** Hồ sơ gốc SV khóa Read-only 100% (6 trạng thái, kiểm tra cấu trúc mã SV DH523xxxxx lúc tạo mới/import theo VAL-17; sửa tay trạng thái cần TP.ĐT duyệt); đồng bộ GV từ Nhân sự; quản lý Khoa (MaSoKhoa), Ngành (KyHieuBacHe), Lớp HC, Phòng học, Lịch lễ, CT Khung theo phiên bản niên khóa (kèm 5 ngưỡng Tiền TN & Tốt nghiệp động – BR-24), Học kỳ, CVHT, Đề cương môn, DM Chứng chỉ chuẩn đầu ra gắn Niên khóa và Migration 6 bước Go-live (FR-PDT-05, BR-25).
- **Phân hệ 3 – Kế hoạch Mở lớp, Thời khóa biểu & Dạy bù:** Khởi tạo học kỳ (kèm hạn chót học phí), mở lớp dự kiến, phân công GV, xếp phòng/TKB chống trùng lịch và kiểm tra sức chứa (BR-07), lập và duyệt phiếu Báo nghỉ – Dạy bù.
- **Phân hệ 4 – Đăng ký Học phần Tín chỉ (2 đợt):** Cấu hình Đợt chính thức & Đợt điều chỉnh bổ sung; tự gắn cờ Học mới/Lại/Cải thiện; kiểm tra tuần tự đúng 3 ĐK (không xét tiên quyết – BR-05) kèm khóa lạc quan RowVersion (BR-06); trình TP.ĐT duyệt hủy lớp thiếu sĩ số / mở đặc thù (BR-08) và chốt sổ.
- **Phân hệ 5 – Tài chính, BHYT & Đối soát VietQR 24h LV:** Cấu hình biểu phí lưu cứng theo kỳ (BR-09, tách BHYT bắt buộc & BHTN tự nguyện CoDangKyBHTN mặc định 0đ); tính công nợ; sinh mã VietQR EMVCo; Kế toán đối soát trong 24h LV hành chính (BR-23) kèm MaGDNganHang UNIQUE và xuất Biên lai PDF (BM-FIN-01); xử lý Phiếu hoàn phí và quyết toán thù lao GV.
- **Phân hệ 6 – Giảng dạy & Điểm danh chuyên cần:** Điểm danh từng buổi trên Mobile/PC (02 đi trễ = 01 vắng KP; cảnh báo > 20%) và khóa điểm danh buổi cuối; nhập và khóa Điểm QT/GK trước kỳ thi.
- **Phân hệ 7 – Khảo thí, Dọc phách ẩn danh, Điểm số & Phúc khảo:** Xét ĐK dự thi (chỉ cấm thi khi vắng KP > 20%; nợ HP không cấm thi mà gắn cờ Cần làm bản cam kết); lập phòng, đề cử coi/chấm thi, dọc phách ẩn danh (BR-13); ghép phách, tính điểm tổng kết làm tròn 1 số thập phân khi TP2 >= 5 (BR-14), GPA/CPA; phúc khảo 7 ngày (BR-16) và mở khóa sửa điểm bất kiêm nhiệm ghi AUDIT_LOG (BR-15).
- **Phân hệ 8 – Công tác Sinh viên (CTSV) & Điểm rèn luyện 3 cấp:** Điểm sàn 70đ đầu kỳ; SHCD, Khám SK, khai báo cư trú kèm VNeID (trừ tự động M2: -10/-5/-10đ); hoạt động phong trào (M3 tối đa 20đ & cộng dồn ngày CTXH chống trùng – BR-19); duyệt BHYT & miễn giảm CS (BR-10); ĐRL 3 cấp 5 tiêu chí (SV -> CVHT -> CTSV chốt 6 mức xếp loại).
- **Phân hệ 9 – Chứng chỉ, Khóa luận linh hoạt (mặc định T5/T11, mở rộng 1..12 – N:N), Xét Học vụ / Tốt nghiệp động theo Niên khóa & BI:** Hậu kiểm chứng chỉ QT & cấp chứng chỉ nội bộ; xét Cảnh báo HV, Buộc thôi học, Học bổng (chỉ Học kỳ Chính); chạy Xét tiền tốt nghiệp độc lập học kỳ theo bộ ngưỡng động CTK từng niên khóa làm đầu vào mở các đợt Khóa luận (mặc định 02 đợt Tháng 5 & Tháng 11, hỗ trợ mở rộng linh hoạt DotSo 1..12 – độc lập học kỳ, chấm 3 đầu điểm = 100%); chạy Xét công nhận tốt nghiệp 4 ĐK độc lập học kỳ đối chiếu động theo phiên bản CTK & Chứng chỉ từng niên khóa trình 2 cấp (TP.ĐT -> BGH); Dashboard BI thời gian thực.

### 1.2.2. Ngoài phạm vi hệ thống (Out-of-Scope)

- **Phân hệ Quản trị Nhân sự (HRM):** Không quản lý hợp đồng lao động, bậc lương hay hồ sơ nhân sự chi tiết của cán bộ/giảng viên (do Phòng Nhân sự quản lý ngoài hệ thống và bàn giao Excel đầu kỳ).
- **Hệ thống E-Learning (LMS) & Tuyển sinh đầu vào:** Không bao gồm học trực tuyến video, nộp bài tập e-learning, thi trắc nghiệm online hay quy trình xét tuyển đầu vào.
- **Gạch nợ tự động qua Webhook ngân hàng 24/7:** Phiên bản cơ sở không mở cổng Webhook IPN kết nối trực tiếp ngân hàng; mọi giao dịch VietQR qua Kế toán đối chiếu sao kê và xác nhận.
- **Thiết bị phần cứng ngoại vi & SMS trả phí:** Không tích hợp máy chấm công vân tay/thẻ từ, USB Token ký số vật lý, và không gửi OTP qua SMS Brandname/Zalo ZNS.

## 1.3. Thuật ngữ chuyên ngành & Từ viết tắt (Glossary)

**Bảng 1.1. Bảng thuật ngữ chuyên ngành và từ viết tắt dùng thống nhất trong SRS v1.2 & FRS v1.2 Final**

| Thuật ngữ / Viết tắt | Định nghĩa chuẩn hóa trong phạm vi hệ thống |
| --- | --- |
| **SRS** | Software Requirements Specification – Tài liệu Đặc tả Yêu cầu Hệ thống theo chuẩn IEEE 830 / ISO/IEC/IEEE 29148, làm cầu nối giữa BRD v2.6 và FRS v1.2 Final. |
| **BRD / FRS** | Business Requirements Document (v2.6 – bài toán nghiệp vụ) và Functional Requirements Specification (v1.2 Final – đặc tả chi tiết mức màn hình, trường nhập liệu và hợp đồng API). |
| **BFF (Backend-for-Frontend)** | Mô hình kiến trúc cho Cổng Quản trị ASP.NET Core MVC: trình duyệt giữ Cookie Auth (HttpOnly, Secure, SameSite=Lax) + CSRF Token; máy chủ MVC gọi nội bộ sang Java Core API bằng Bearer JWT, tuyệt đối không kết nối thẳng vào SQL Server. |
| **Single Gateway** | Nguyên tắc chỉ duy nhất Java Core API được phép kết nối vào SQL Server (qua JDBC) và Private File Storage, đảm bảo mọi quy tắc BR-01 – BR-25 được cưỡng chế tập trung tại một nơi. |
| **RBAC động (4 bảng)** | Role-Based Access Control chuẩn hóa gồm VAI_TRO, QUYEN_HAN, VAI_TRO_QUYEN_HAN và TAI_KHOAN_VAI_TRO; kiểm tra phân quyền theo mã quyền nguyên tử MaQuyen và hỗ trợ một tài khoản kiêm nhiệm đồng thời nhiều vai trò. |
| **Khung thông báo PDF** | Bảng tin 2 tab (Phòng Đào tạo và Khoa), mỗi bản tin bắt buộc gắn tệp văn bản .pdf chính thức (<= 10MB, kiểm tra chữ ký %PDF-) và mở trực tiếp bằng trình đọc PDF tích hợp của trình duyệt. |
| **Dọc phách / Số phách** | Cơ chế xáo trộn ngẫu nhiên bài thi trong Túi bài thi và sinh mã ẩn danh (SoPhachAnDanh UNIQUE) nhằm che giấu tuyệt đối MSSV và Họ tên đối với giảng viên chấm thi cuối kỳ (BR-13). |
| **Ghép phách** | Thao tác của Chuyên viên Phòng Đào tạo sau khi 100% túi phách đã khóa điểm, giúp ánh xạ ngược DiemThiPhach về DiemCK trên DANG_KY_VA_KET_QUA_HOC_TAP để tính điểm tổng kết và công bố. |
| **Đối soát VietQR (24h LV)** | Nhân viên Phòng Kế toán đối chiếu MaThamChieuQR và ảnh biên lai sinh viên nộp với sao kê ngân hàng để bấm Xác nhận thu (gắn MaGDNganHang UNIQUE) trong vòng 24 giờ làm việc hành chính (trừ Thứ Bảy, Chủ Nhật, ngày Lễ theo UTC+07:00). |
| **Thanh toán đúng hạn / Quá hạn đối soát** | Thanh toán đúng hạn: thời điểm sinh viên gửi biên lai CreatedAt <= 23:59:59 (UTC+07:00) của Ngày hạn chót. Quá hạn đối soát: giao dịch Chờ đối soát quá 24 giờ làm việc hành chính chưa được Kế toán xử lý (BR-23). |
| **Khóa cổng quá hạn học phí** | Cờ CoKhoaCongHocPhi (không phải trạng thái tài khoản) tự động bật lúc 00:00:00 (UTC+07:00) ngày kế tiếp sau hạn chót nếu còn nợ chưa nộp đúng hạn hoặc bị Từ chối đối soát sau hạn. Sinh viên vẫn đăng nhập được nhưng chỉ vào được màn hình Tài chính và Đăng xuất. |
| **Bản cam kết học phí** | Mẫu giấy in sẵn tại phòng thi do sinh viên còn nợ học phí ký tay nộp Cán bộ coi thi (hệ thống không lưu bản cam kết). Công nợ không gây Cấm thi; danh sách phòng thi in đậm cờ 'Cần làm bản cam kết'. |
| **RowVersion & RCSI** | Cột ROWVERSION (khóa lạc quan) trên LOP_HOC_PHAN trong SQL Server (kiểm tra qua Java Core API / JDBC) kết hợp mức cô lập READ COMMITTED + READ_COMMITTED_SNAPSHOT ON để triệt tiêu xung đột vượt sĩ số và Deadlock ở tải 2.000–3.000 CCU (BR-06, NFR-04). |
| **Soft Delete (Cấm xóa cứng)** | Quy tắc BR-22 cấm thực thi lệnh DELETE vật lý trên dữ liệu nghiệp vụ/danh mục; mọi thao tác xóa đều chuyển trạng thái (Đã vô hiệu hóa, Đã ẩn, Ngừng áp dụng, Đã hủy đăng ký, Đã hủy). |
| **AUDIT_LOG (Append-only)** | Bảng nhật ký kiểm toán chỉ cho phép ghi thêm (INSERT), cấm UPDATE/DELETE; lưu Người thực hiện, Người phê duyệt, Dữ liệu cũ, Dữ liệu mới, Lý do và Dấu thời gian UTC+07:00 (NFR-06). |
| **Điểm sàn ĐRL (70đ) & Ngày CTXH** | Mức điểm nền đầu kỳ 70đ (tự động trừ Mục 2 nếu vi phạm SHCD -10đ, Khám SK -5đ, Cư trú -10đ; kết chuyển mặc định 70 - M2 + M3 nếu quá hạn Cấp 1). Quỹ ngày CTXH cộng dồn toàn khóa; ngưỡng đạt xét tốt nghiệp cấu hình động theo Niên khóa trên CHUONG_TRINH_KHUNG (mặc định >= 10.0 ngày). |
| **GPA / CPA** | GPA: Điểm trung bình chung học kỳ (thang 4, tính theo các môn học trong kỳ; xét học bổng chỉ tính lần học đầu). CPA: Điểm trung bình tích lũy toàn khóa (thang 4, luôn lấy điểm cao nhất của cùng một môn, tổng hợp cả DANG_KY_VA_KQHT và DANG_KY_KHOA_LUAN). |
| **Xét tiền tốt nghiệp & Đợt Khóa luận (mặc định T5/T11, linh hoạt 1..12)** | Xét tiền TN chạy độc lập học kỳ (trước các đợt Khóa luận mở mặc định Tháng 5 & Tháng 11 (hỗ trợ mở rộng linh hoạt DotSo 1..12)), lọc SV theo bộ ngưỡng động trên CHUONG_TRINH_KHUNG của niên khóa (mặc định >= 80% TC, nợ <= 08 TC, CPA >= 2.00 và đạt môn tiên quyết KL) để bật Cờ Đạt tiền tốt nghiệp. |
| **Đợt Xét Tốt nghiệp (Độc lập học kỳ)** | Đợt chạy xét công nhận tốt nghiệp theo NamXetTN & MaDotXetTN (tách khỏi NAM_HOC_HOC_KY), đối chiếu động 4 điều kiện theo phiên bản CTK & Chứng chỉ từng Niên khóa và lưu chụp NguongApDungJSON. |
| **Biên lai điện tử (BM-FIN-01)** | Tệp PDF biên lai thu học phí/BHYT/BHTN tự nguyện do Java Core API (OpenPDF) sinh tự động ngay khi Kế toán gạch nợ thành công (không dùng thuật ngữ hóa đơn điện tử E-Invoice). |
| **Tiết thực dạy** | Đơn vị chuẩn tính khối lượng giảng dạy phục vụ quyết toán thù lao theo học vị (không dùng cách gọi 'giờ giảng', 'giờ dạy'). |
| **Migration 6 bước (Cut-over)** | Quy trình nạp dữ liệu lịch sử 6 bước trước Go-live (FR-PDT-05, BR-25) cho các khóa đang học và đối soát khớp 100% CPA tích lũy trước khi IT khóa công cụ. |
| **P95 / SLA / RPO / RTO** | P95: Thời gian phản hồi phân vị 95%. SLA: Độ khả dụng (>= 99.5% thường / >= 99.9% cao điểm). RPO <= 15 phút (mất dữ liệu tối đa). RTO <= 2 giờ (thời gian khôi phục tối đa). |

## 1.4. Tài liệu tham chiếu & Bộ hiện vật đồng bộ

**Bảng 1.2. Danh mục tài liệu tham chiếu và bộ sơ đồ đầu vào đã khóa chuẩn (đồng bộ ERD v7.1)**

| Mã | Tên tệp / Tài liệu | Phiên bản | Vai trò & Phạm vi tham chiếu |
| --- | --- | --- | --- |
| **REF-01** | BRD_CongThongTinDaoTaoTinChi_v2.6.docx | v2.6 (28/11/2026) | Tài liệu Đặc tả Yêu cầu Nghiệp vụ gốc: 9 phân hệ, 10 tác nhân, 15 vòng đời thực thể, BR-01 – BR-25 (động hóa ngưỡng TN theo Niên khóa & tách Khóa luận/Xét TN khỏi học kỳ), Ma trận RBAC 30 dòng, NFR-01 – NFR-08 và AC-01 – AC-26. |
| **REF-02** | BaoCao_DacTa_CSDL_37Bang_CongThongTinDaoTao-v3.docx | v3 + ERD v7.1 | Đặc tả chi tiết 37 bảng chuẩn 3NF, kiểu dữ liệu, ràng buộc PK/FK/UNIQUE/CHECK; bản cập nhật ERD v7.1 điều chỉnh 7 bảng và giảm từ 64 FK xuống 62 FK. |
| **REF-03** | FRS_CongThongTinDaoTaoTinChi_v1.2_Final.docx | v1.2 Final (28/11/2026) | Tài liệu Đặc tả Chức năng Chi tiết cho 44 UC (54 SCR, 106 API, 68 MaQuyen, 17 VAL gồm VAL-17 mã SV DH523xxxxx, 39 ERR) đồng bộ 100% ERD v7.1. |
| **REF-04** | Bang_DanhMuc_44UC_XuongSong_SRS_FRS.xlsx | v1.0 (11/2026) | Danh mục 44 mã Use Case chuẩn hóa (UC-01 – UC-44) liên kết 4 chiều BRD ↔ SRS ↔ ERD v7.1 ↔ Chương FRS & AC. |
| **REF-05** | Goi1_KienTruc_3SSD_SRS_DrawIO.xml | v1.0 (4 Tab) | Sơ đồ Kiến trúc Tổng thể 4 tầng và 3 Sơ đồ Tuần tự mức Hệ thống (SSD-01, SSD-02, SSD-03). |
| **REF-06** | ERD_37Bang_BFD_99La_BRDv25_DrawIO-v7.1.xml | v7.1 (2 Tab) | Sơ đồ Thực thể Kết hợp ERD v7.1 (37 bảng – 62 FK – tách Khóa luận & Xét TN khỏi Học kỳ, thêm 5 ngưỡng TN trên CTK, NienKhoaApDung trên Chứng chỉ, MaSoKhoa/KyHieuBacHe) và Sơ đồ BFD Toàn hệ thống (7 phân hệ – 25 nhóm – 99 ô lá). |
| **REF-07** | Goi2_UseCase_TongQuat_7PhanHe_SRS_DrawIO.xml | v1.0 (8 Tab) | Biểu đồ Use Case Tổng quát và 7 Biểu đồ Use Case chi tiết theo 7 phân hệ nghiệp vụ (chuẩn UML 2.5). |
| **REF-08** | Activity_6LuongLoi_UML25_SRS_DrawIO-v2.xml | v2 (6 Tab) | 6 Sơ đồ Hoạt động UML 2.5 dạng Swimlane (đã kiểm toán sạch 100% lỗi nghiệp vụ & 0 Deadlock). |
| **REF-09** | Goi3_StateMachine_4VongDoi_UML25_SRS_DrawIO.xml | v1.0 (4 Tab) | 4 Sơ đồ Máy trạng thái UML 2.5 cho Lớp học phần (8 TT), Túi bài thi (5 TT) & Phúc khảo, Công nợ/VietQR/Hoàn phí và Hồ sơ Học vụ (6 TT)/Khóa luận (4 TT). |

# CHƯƠNG 2. MÔ TẢ TỔNG QUAN HỆ THỐNG (OVERALL DESCRIPTION)

## 2.1. Kiến trúc tổng thể 4 tầng lai & Ngữ cảnh hệ thống

Hệ thống Cổng thông tin Đào tạo Tín chỉ được thiết kế theo mô hình kiến trúc 4 tầng tách biệt (4-Tier Polyglot Single Gateway Architecture) nhằm đồng thời đáp ứng tải truy cập di động cực lớn (2.000–3.000 CCU) ở khối Sinh viên/Giảng viên và bảo mật, xử lý bảng lớn/Excel/phê duyệt đa cấp ở khối Quản trị phòng ban.

| **Nguyên tắc Kiến trúc triển khai chốt (Single Backend Gateway):**<br>Tầng trình diễn tách 02 cổng Web độc lập gọi chung về 01 máy chủ Java Core API duy nhất: Web HTML5/CSS3/JS + Bootstrap 5 (SV, GV, CVHT) và ASP.NET Core MVC C# đóng vai trò BFF (7 nhóm Quản trị, Giáo vụ Khoa, BGH và IT). ASP.NET Core MVC tuyệt đối KHÔNG kết nối trực tiếp vào SQL Server; chỉ duy nhất Java Core API thao tác CSDL (37 bảng – 62 FK) và Kho lưu trữ tệp bảo mật. |
| --- |

- **Tầng 1 – Người dùng & Thiết bị truy cập (Client Tier):** 10 nhóm tác nhân chia 2 khối: Học tập & Giảng dạy (SV 15k–20k Active, GV 600–800, CVHT – Mobile-First >= 360px) và Quản trị & Lãnh đạo (GVK, CV.PĐT, TP.ĐT, KT, CTSV, BGH, IT – Desktop >= 1280×720px & Tablet >= 768×1024px).
- **Tầng 2 – Trình diễn & 02 Cổng Giao diện (Presentation Tier):** (a) Web HTML5/CSS3/JS + Bootstrap 5 giao tiếp trực tiếp Java Core API qua REST JSON + Bearer JWT; (b) ASP.NET Core MVC (C# BFF): trình duyệt giữ Cookie HttpOnly/Secure/SameSite=Lax + CSRF Token, server MVC gọi nội bộ sang Java Core API.
- **Tầng 3 – Ứng dụng Lõi: Java Core API (Single Backend Gateway):** Security Pipeline (HTTPS/TLS, IP Rate-Limit 10 lỗi/p/IP, JWT & RBAC 4 bảng theo 68 MaQuyen, Fee-Lock BR-23, UTC+07:00), 07 Business Services, Background Scheduler (quét khóa cổng 00:00, cảnh báo 24h LV, tự mở mặc định 2 đợt Khóa luận định kỳ 01/05 & 01/11 (hỗ trợ mở rộng linh hoạt DotSo 1..12)), OpenPDF, Apache POI và Repository/JDBC (PreparedStatement & Transaction Manager).
- **Tầng Tích hợp Dịch vụ Ngoài:** SMTP Email trường (cổng 587/465, Failover SES/SendGrid) và chuẩn sinh mã động VietQR EMVCo / Napas247 (Method 12).
- **Tầng 4 – Dữ liệu, Lưu trữ & Khôi phục Thảm họa (Data Tier):** Microsoft SQL Server (37 bảng – 62 khóa ngoại – chuẩn 3NF theo ERD v7.1, RCSI, RowVersion, AUDIT_LOG Append-only), Private File Storage (GUID ngoài public) và hệ thống Backup đạt RPO <= 15p, RTO <= 2h.

***Hình 2.1.*** *Sơ đồ Kiến trúc Tổng thể Hệ thống (4 Tầng lai & Dịch vụ ngoài)*

## 2.2. Phân rã chức năng hệ thống (BFD – 7 Phân hệ, 25 Nhóm, 99 Ô lá)

Toàn bộ phạm vi In-Scope được phân rã theo cây BFD chuẩn hóa thành 3 mức: 01 Nút gốc -> 07 Phân hệ Mức 1 -> 25 Nhóm Mức 2 -> 99 Ô lá Mức 3 (đủ MIG-01 & FR-KHOA-01/02).

**Bảng 2.1. Tóm tắt cấu trúc phân rã chức năng BFD Toàn hệ thống (99 ô lá)**

| STT | Phân hệ Mức 1 (BFD) | Số nhóm M2 | Số ô lá M3 | Tóm tắt phạm vi nghiệp vụ cốt lõi |
| --- | --- | --- | --- | --- |
| **1** | **Quản trị Tài khoản & Thông báo** | 4 nhóm | 17 ô lá | Tài khoản/RBAC động 4 bảng, Xác thực & OTP, Thông báo PDF 2 cấp, Kiểm toán/Sao lưu & Migration Go-live (MIG-01). |
| **2** | **Quản lý Hồ sơ SV & Giảng viên** | 3 nhóm | 11 ô lá | Đồng bộ Hồ sơ GV từ Nhân sự, Hồ sơ gốc SV (Read-only trên cổng SV, kiểm tra mã SV VAL-17), Sửa tay Trạng thái học vụ có duyệt TP.ĐT. |
| **3** | **Quản lý Danh mục Đào tạo nền** | 4 nhóm | 18 ô lá | Khoa (MaSoKhoa)/Ngành (KyHieuBacHe)/Lớp HC/CVHT, Phòng học & Lịch lễ, Môn học/Đề cương/CT Khung BR-24 (+5 ngưỡng TN động), Học kỳ & DM Chứng chỉ gắn Niên khóa. |
| **4** | **Quản lý Mở lớp, TKB & ĐKHP** | 3 nhóm | 13 ô lá | Mở LHP/Phân công GV/Xếp TKB, Phiếu Báo nghỉ – Dạy bù, Cấu hình 2 đợt ĐKHP, ĐK/Hủy (RowVersion), Duyệt hủy lớp & Chốt sổ. |
| **5** | **Quản lý Tài chính, BHYT & VietQR** | 4 nhóm | 14 ô lá | Biểu phí TC/BHYT/Thù lao, Duyệt thẻ BHYT & Miễn giảm, Công nợ/VietQR/Đối soát 24h LV/Biên lai PDF/Khóa cổng, Hoàn phí & Quyết toán. |
| **6** | **Quản lý Điểm danh, Khảo thí & Điểm** | 3 nhóm | 11 ô lá | Điểm danh (02 trễ=01 vắng) & Điểm QT/GK, Xét dự thi/Đề cử coi chấm/Dọc phách ẩn danh, Ghép phách/GPA-CPA/Phúc khảo/Sửa điểm. |
| **7** | **Quản lý CTSV, ĐRL & Tốt nghiệp** | 4 nhóm | 15 ô lá | SHCD/Khám SK/Cư trú/CTXH, ĐRL 3 cấp (5 tiêu chí), Chứng chỉ & Khóa luận linh hoạt T5/T11 (DotSo 1..12 – N:N), Xét Học vụ/Tiền TN/Tốt nghiệp 4 ĐK động theo Niên khóa & Dashboard BI. |
| **TỔNG** | **7 Phân hệ Mức 1** | **25 nhóm Mức 2** | **99 ô lá Mức 3** | **Bao phủ 100% phạm vi In-Scope của BRD v2.6 (bao gồm MIG-01 & FR-KHOA-01/02).** |

***Hình 2.2.*** *Sơ đồ Phân rã Chức năng BFD Toàn hệ thống (7 Phân hệ – 25 Nhóm – 99 Ô lá)*

## 2.3. Tác nhân người dùng, RBAC động 4 bảng & Ma trận Phân quyền CRUD+A

### 2.3.1. Phân loại 10 nhóm Tác nhân mặc định (Actors)

**Bảng 2.2. Đặc tả 10 nhóm tác nhân vận hành hệ thống, Mã Role và Cổng giao diện tương ứng**

| STT | Tác nhân | Mã Role chuẩn | Cổng & Thiết bị | Trách nhiệm nghiệp vụ chính trong hệ thống |
| --- | --- | --- | --- | --- |
| **1** | **Sinh viên** | ROLE_SINHVIEN | Web HTML/JS<br>(Mobile / PC) | Đăng nhập/Đổi-Quên MK (OTP); xem Thông báo PDF & Hồ sơ chỉ đọc; ĐKHP 2 đợt (3 ĐK); xem TKB, lịch thi, bảng điểm, gửi phúc khảo; kê khai BHYT, tùy chọn BHTN tự nguyện (CoDangKyBHTN), tạo VietQR & gửi biên lai; khai báo cư trú, chấm ĐRL C1, nộp chứng chỉ, ĐK Khóa luận (mặc định T5/T11, mở rộng 1..12) & theo dõi 4 ĐK tốt nghiệp động theo niên khóa. |
| **2** | **Giảng viên bộ môn** | ROLE_GIANGVIEN | Web HTML/JS<br>(Mobile / PC) | Xem Thông báo, TKB dạy & lịch coi thi; điểm danh chuyên cần & khóa buổi cuối; lập phiếu Báo nghỉ – Dạy bù; nhập/khóa Điểm QT/GK; chấm điểm Túi phách ẩn danh (BR-13); lập tờ trình sửa điểm sau khóa sổ; duyệt điều kiện bảo vệ & chấm Khóa luận (mặc định T5/T11, mở rộng 1..12). |
| **3** | **Cố vấn học tập (CVHT)** | ROLE_CVHT | Web HTML/JS<br>(Mobile / PC) | Kế thừa quyền Giảng viên (Generalization trong UML); theo dõi tiến độ tích lũy, nợ môn, ngày CTXH & Cảnh báo học vụ của Lớp hành chính chủ nhiệm; rà soát, Trả về hoặc Duyệt Phiếu ĐRL Cấp 2. |
| **4** | **Giáo vụ Khoa / Bộ môn** | ROLE_GIAOVUKHOA | Admin MVC BFF<br>(PC) | Đăng thông báo PDF cấp Khoa (khóa cứng theo Mã khoa); cập nhật Đề cương & tỷ trọng điểm (=100%); phân công GV đứng lớp; đề cử GV coi/chấm thi & bàn giao đề thi; tổ chức Khóa luận theo các đợt định kỳ hằng năm (mặc định Tháng 5 & Tháng 11, hỗ trợ mở rộng linh hoạt DotSo 1..12 – độc lập học kỳ): gán đề tài, GVHD & Hội đồng cho SV có cờ Đạt tiền tốt nghiệp. |
| **5** | **Chuyên viên P.Đào tạo** | ROLE_DAOTAO_CV | Admin MVC BFF<br>(PC) | Đăng TB cấp Trường; quản lý hồ sơ SV (kiểm tra mã SV VAL-17), đồng bộ GV từ Nhân sự, gửi yêu cầu cấp TK SV/GV mới (YEU_CAU_CAP_TK) sang IT, danh mục đào tạo nền & CT Khung BR-24 (kèm 5 ngưỡng TN động & DM Chứng chỉ theo Niên khóa); mở LHP, xếp phòng/TKB, cấu hình 2 đợt ĐKHP, duyệt dạy bù, chốt sổ; xét dự thi, lập phòng, dọc/ghép phách, công bố điểm & xử lý phúc khảo; hậu kiểm chứng chỉ, chạy xét học vụ/học bổng (kỳ Chính), mở đợt Khóa luận (mặc định T5/T11, mở rộng 1..12) & chạy xét Tiền TN/Tốt nghiệp 4 ĐK độc lập học kỳ theo ngưỡng động từng niên khóa; nạp Migration 6 bước. |
| **6** | **Trưởng P.Đào tạo** | ROLE_DAOTAO_TRUONG | Admin MVC BFF<br>(PC) | Phê duyệt bất kiêm nhiệm (NguoiDuyet != NguoiLap): duyệt hủy lớp thiếu sĩ số / mở đặc thù / hủy sau chốt sổ; duyệt mở khóa sửa điểm sau khóa sổ (AUDIT_LOG); duyệt sửa tay Trạng thái học vụ; quyết định áp dụng ngay Cảnh báo HV & Tiền TN; thẩm định trình BGH DS Tốt nghiệp, Chứng chỉ, Học bổng, Buộc thôi học; nghiệm thu Migration. |
| **7** | **Phòng Kế toán – Tài chính** | ROLE_KETOAN | Admin MVC BFF<br>(PC) | Cấu hình đơn giá TC, mức thu BHYT bắt buộc, BHTN tự nguyện (PhiBHTN_TuNguyen) & định mức thù lao tiết thực dạy/ca coi thi; đối soát sao kê VietQR trong 24h LV hành chính, nhập MaGDNganHang UNIQUE gạch nợ & xuất Biên lai PDF (hoặc Từ chối / Thanh toán 1 phần); xử lý Phiếu hoàn phí/Khấu trừ; xuất quyết toán thù lao; nạp số dư đầu kỳ Go-live. |
| **8** | **Phòng CTSV** | ROLE_CTSV | Admin MVC BFF<br>(PC) | Khởi tạo điểm sàn 70đ, cấu hình hạn Cư trú & 3 cấp ĐRL; nạp kết quả SHCD, Khám SK & kiểm tra cư trú (-10/-5/-10đ); tạo hoạt động phong trào & cộng ngày CTXH (trần M3 20đ); duyệt ảnh thẻ BHYT & miễn giảm chính sách; chốt ĐRL Cấp 3 (6 mức xếp loại); nạp số dư CTXH/ĐRL lịch sử Go-live. |
| **9** | **Ban Giám hiệu** | ROLE_BANGIAMHIEU | Admin MVC BFF<br>(PC / Tablet) | Theo dõi Dashboard BI điều hành toàn trường thời gian thực; phê duyệt ban hành Quyết định cấp Trường cho 4 danh sách đã qua TP.ĐT thẩm định (Công nhận tốt nghiệp -> đóng băng hồ sơ, Cấp chứng chỉ nội bộ, Học bổng, Buộc thôi học -> Thôi học). |
| **10** | **Quản trị viên Hệ thống (IT)** | ROLE_ADMIN_IT | Admin MVC BFF<br>(PC) | Nạp Danh mục CBNV, tiếp nhận yêu cầu cấp TK từ P.ĐT (YEU_CAU_CAP_TK) & khởi tạo tài khoản hàng loạt; quản trị Vai trò & Quyền hạn (RBAC động 4 bảng hỗ trợ kiêm nhiệm); quản lý 2 trạng thái TK; khóa công cụ Migration sau Go-live; giám sát AUDIT_LOG (chỉ đọc) & vận hành sao lưu/phục hồi CSDL. |

### 2.3.2. Cơ chế Phân quyền RBAC động hỗ trợ kiêm nhiệm (4 Bảng CSDL)

- **Kiểm tra phân quyền theo Quyền nguyên tử (68 MaQuyen):** Mọi Endpoint trên Java Core API và nút thao tác trên UI được bảo vệ bằng MaQuyen trong QUYEN_HAN thay vì kiểm tra cứng theo tên Role, giúp mở rộng vai trò mới không cần sửa mã nguồn.
- **Hỗ trợ đa vai trò kiêm nhiệm (N:N):** Nhờ bảng trung gian TAI_KHOAN_VAI_TRO, một cá nhân có thể đồng thời giữ nhiều vai trò (VD: Giảng viên kiêm CVHT hoặc Giáo vụ Khoa) trên cùng một tài khoản đăng nhập duy nhất.

### 2.3.3. Ma trận Phân quyền chi tiết 30 Chức năng × 10 Vai trò (CRUD+A)

Quy ước: V (View), C (Create/Import), U (Update/Lock), A (Approve/Reject – BKN), '-' (HTTP 403 Forbidden).

**Bảng 2.3. Ma trận Phân quyền chi tiết RBAC CRUD+A (30 nhóm chức năng AUTH-01 – EXEC-01)**

| Mã | Nghiệp vụ | SV | GV | CVHT | GVK | CV.ĐT | TP.ĐT | KT | CTSV | BGH | IT | Phạm vi & Bất kiêm nhiệm |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **AUTH-01** | Đổi MK / Quên MK (OTP Email trường) | U | U | U | U | U | U | U | U | U | U | Chỉ thao tác trên tài khoản cá nhân (BR-01). |
| **AUTH-02** | Nạp CBNV, Cấp TK hàng loạt & RBAC | - | - | - | - | - | - | - | - | - | V,C,U | Chỉ IT có quyền cấp & quản trị TK/RBAC (ghi Audit Log khi đổi Role/Email); CV.PĐT được gửi yêu cầu kích hoạt TK SV/GV mới (YEU_CAU_CAP_TK) sang hàng đợi IT. |
| **AUTH-03** | Tra cứu AUDIT_LOG & Sao lưu CSDL | - | - | - | - | - | V | - | - | V | V,C | AUDIT_LOG Append-only, cấm sửa/xóa (NFR-06). |
| **NOTI-01** | Khung thông báo PDF cấp Trường | V | V | V | V | V,C,U | V | V | V | V | V | CV.ĐT đăng/ẩn .pdf <= 10MB; cấm xóa cứng. |
| **NOTI-02** | Khung thông báo PDF cấp Khoa | V | V | V | V,C,U | V | V | - | - | V | V | GVK khóa cứng theo MaKhoa (BR-04). |
| **PROF-01** | Hồ sơ gốc Sinh viên (Lý lịch & Khóa) | V | - | V | V | V,C,U | V | V | V | V | - | SV chỉ xem 100%; CVHT xem lớp CN; check VAL-17. |
| **PROF-02** | Yêu cầu sửa tay Trạng thái học vụ SV | - | - | - | - | V,C | V,A | - | - | V | - | CV.ĐT lập kèm Số QĐ -> TP.ĐT duyệt bất kiêm nhiệm. |
| **PROF-03** | Danh mục Giảng viên (Excel Nhân sự) | - | V | V | V | V,C,U | V | V | - | V | V | CV.ĐT nạp từ Nhân sự; GV chỉ xem hồ sơ mình. |
| **PLAN-01** | Danh mục nền (Khoa, Ngành, CTK+Ngưỡng TN, HK...) | V | V | V | V | V,C,U | V | V | V | V | - | CTK & Chứng chỉ theo phiên bản Niên khóa (BR-24). |
| **PLAN-02** | Đề cương môn (Tỷ trọng) & Phân công GV | V | V | V | V,C,U | V | V | - | - | V | - | Tổng tỷ trọng = 100%; khóa sửa khi đã nhập điểm. |
| **PLAN-03** | Mở LHP, Xếp Phòng/TKB & Cấu hình ĐKHP | V | V | V | V | V,C,U | V | - | - | V | - | Sức chứa >= Sĩ số tối đa; chống trùng lịch (BR-07). |
| **PLAN-04** | Phiếu Báo nghỉ – Dạy bù | V | V,C | V,C | V | V,A | V | - | - | V | - | GV lập -> CV.ĐT kiểm tra phòng trống & duyệt. |
| **REG-01** | Đăng ký / Hủy đăng ký Học phần (3 ĐK) | V,C,U | - | V | - | V | V | - | - | - | - | SV Đang học/CB thao tác trong hạn; RowVersion. |
| **REG-02** | Tờ trình Mở đặc thù / Hủy lớp (BR-08) | - | - | - | V | V,C | V,A | - | - | V | - | CV.ĐT lập -> TP.ĐT duyệt bất kiêm nhiệm. |
| **FIN-01** | Biểu phí TC, BHYT, BHTN tự nguyện & Thù lao GV | V | V | - | - | V | V | V,C,U | - | V | - | Khóa sửa/xóa biểu phí khi học kỳ đã chốt sổ (BR-09). |
| **FIN-02** | VietQR, Nộp biên lai & Đối soát (24h LV) | V,C | - | - | - | V | V | V,A | - | V | - | SV gửi -> KT xác nhận kèm MaGD UNIQUE (BR-11,23). |
| **FIN-03** | Phiếu Hoàn phí & Quyết toán thù lao GV | V | V | - | - | V | V | V,C,U,A | - | V | - | Tự sinh khi hủy LHP sau chốt; KT xử lý/quyết toán. |
| **ACA-01** | Điểm danh từng buổi & Khóa buổi cuối | V | V,C,U | V | V | V | V | - | - | - | - | Chỉ GV dạy thao tác khi Đang học; 02 trễ=01 vắng. |
| **EXAM-01** | Xét dự thi, Lập phòng, Dọc phách, Giao túi | V | V | V | V,C | V,C,U | V | - | - | - | - | GVK đề cử GV -> CV.ĐT xếp phòng, dọc phách & giao. |
| **EXAM-02** | Nhập & Khóa Điểm QT / Điểm túi phách | V | V,U | V | V | V | V | - | - | - | - | GV chỉ thấy Số phách túi được giao (BR-13). |
| **EXAM-03** | Ghép phách, Tính Điểm TK & Công bố | V | V | V | V | V,U | V | - | - | V | - | Làm tròn 1 số TP khi chữ số thứ 2 >= 5 (BR-14). |
| **EXAM-04** | Đơn phúc khảo điểm thi cuối kỳ | V,C | - | - | V,U | V,U | V | - | - | - | - | SV gửi (1 lần/môn <=7 ngày) -> CV.ĐT giao Khoa. |
| **EXAM-05** | Tờ trình Mở khóa sửa điểm (Audit Log) | - | V,C | - | - | V,C | V,A | - | - | V | - | GV/CV.ĐT lập kèm ảnh bài thi -> TP.ĐT duyệt BKN. |
| **CTSV-01** | Điểm sàn 70đ, SHCD, SK, Cư trú & CTXH | V,C | - | V | - | V | - | - | V,C,U | V | - | SV khai báo cư trú; CTSV nạp SHCD/SK/HĐ CTXH. |
| **CTSV-02** | Duyệt ảnh thẻ BHYT & Miễn giảm CS | V,C | - | - | - | - | - | V | V,C,U,A | - | - | SV tải thẻ BHYT -> CTSV duyệt miễn thu BHYT & thẩm định Miễn giảm chính sách (API-063); Kế toán chỉ có quyền Xem (V) công nợ sau giảm trừ. |
| **CTSV-03** | Đánh giá ĐRL 3 cấp (5 tiêu chí) | V,C,U | - | V,U,A | - | V | - | - | V,U,A | V | - | C1: SV -> C2: CVHT trả về/duyệt -> C3: CTSV chốt. |
| **GRAD-01** | Chứng chỉ quốc tế & Chứng chỉ nội bộ | V,C | - | V | V | V,C,U,A | V,A | - | - | V,A | - | SV nộp -> CV.ĐT hậu kiểm; nội bộ trình TP.ĐT & BGH. |
| **GRAD-02** | Tiền TN, Khóa luận (T5/T11), Học vụ & TN | V | V,U | V | V,C,U | V,C | V,A | - | - | V,A | - | Tiền TN, KL (T5/T11, DotSo 1..12) & TN tách HK, đọc ngưỡng động. |
| **MIG-01** | Nạp dữ liệu lịch sử 6 bước Go-live | - | - | - | - | V,C | V,A | V,C | V,C | V | V,U | Chạy 1 lần; khớp 100% CPA cũ rồi IT khóa công cụ. |
| **EXEC-01** | Xem Dashboard BI điều hành toàn trường | - | - | - | - | V | V | V | V | V | - | BGH xem toàn trường; phòng ban xem phạm vi nghiệp vụ. |

## 2.4. Môi trường vận hành & Ma trận tương thích Thiết bị / Trình duyệt

**Bảng 2.4. Yêu cầu môi trường vận hành, trình duyệt và thiết bị tối thiểu được hỗ trợ (NFR-03)**

| Nhóm môi trường / Thiết bị | Đối tượng tác nhân sử dụng | Cấu hình tối thiểu được hỗ trợ chính thức |
| --- | --- | --- |
| **1. Máy tính (Desktop / Laptop)** | Toàn bộ 10 tác nhân (bắt buộc cho Khối Quản trị, Khoa, IT xử lý bảng lớn & Excel) | HĐH: Windows 10/11 (64-bit), macOS 12+, Ubuntu 20.04 LTS+. Trình duyệt: Chrome 115+, Edge 115+, Firefox 115+, Safari 16+. Phần cứng: RAM >= 4GB (KN 8GB), màn hình >= 1280×720 px (tối ưu 1920×1080 px). |
| **2. Điện thoại (Mobile Web)** | Sinh viên, Giảng viên (điểm danh tại lớp, xem TKB/TB), CVHT (duyệt ĐRL C2) | Android 10.0+ (Chrome Mobile / Samsung Internet 2 bản mới nhất); iOS 15.0+ (Safari Mobile / Chrome iOS). Responsive Mobile-First không vỡ khung từ Viewport >= 360 px. |
| **3. Máy tính bảng (Tablet)** | Ban Giám hiệu (Dashboard BI & phê duyệt QĐ), Giảng viên / CVHT | iPadOS 15.0+ (Safari) hoặc Android Tablet 10.0+ (Chrome). Khung nhìn >= 768×1024 px, hỗ trợ xoay ngang/dọc tự động. |
| **4. Mạng & Trình đọc tệp** | Toàn bộ 10 tác nhân | Băng thông 4G/LTE hoặc Wi-Fi/LAN ổn định >= 5 Mbps; bật JavaScript và First-party Cookie. Đọc PDF trực tiếp bằng Built-in PDF Viewer trình duyệt; nạp/xuất .xlsx bằng Excel 2016+ / LibreOffice Calc / Google Sheets. |

## 2.5. Giả định và Ràng buộc thiết kế bắt buộc

### 2.5.1. Các giả định của hệ thống (Assumptions)

- **Giả định 1 – Bàn giao danh mục Giảng viên từ Phòng Nhân sự:** Phòng Nhân sự quản lý hồ sơ nhân sự gốc bên ngoài và bàn giao Excel chuẩn đầu kỳ cho Phòng Đào tạo nạp đồng bộ.
- **Giả định 2 – Hạ tầng Email trường sẵn sàng:** Mọi SV, GV và CBNV đều có sẵn Email trường (@stu.edu.vn) hoạt động thông suốt để nhận mã OTP 6 số.
- **Giả định 3 – Văn bản thông báo chuẩn hóa PDF:** Toàn bộ thông báo và quyết định học vụ được xuất sang tệp .pdf chính thức trước khi đăng.
- **Giả định 4 – Phối hợp niêm phong vật lý túi bài thi giấy:** Dọc phách phần mềm vận hành đồng bộ với niêm phong túi bài thi giấy phục vụ rút bài theo Số phách khi phúc khảo.
- **Giả định 5 – Làm sạch & nghiệm thu dữ liệu lịch sử trước Go-live:** P.ĐT, CTSV và Kế toán chuẩn hóa dữ liệu các khóa đang học để nạp theo 6 bước FR-PDT-05 và nghiệm thu khớp 100% CPA cũ.

### 2.5.2. Các ràng buộc thiết kế cứng (Mandatory Design Constraints)

- **Ràng buộc 1 – Định danh tập trung, Khóa chỉ đọc Hồ sơ SV & Quy chuẩn MSSV:** Không mở tự đăng ký và không khóa tạm 15p (dùng IP Rate-Limit 10 lỗi/p/IP). Hồ sơ SV khóa Read-only 100%; kiểm tra cấu trúc mã SV (DH523xxxxx) lúc INSERT (miễn trừ khi UPDATE lớp bảo lưu/chuyển ngành).
- **Ràng buộc 2 – Đúng 3 điều kiện Đăng ký tín chỉ (Không kiểm tra tiên quyết):** Chỉ kiểm tra tuần tự đúng 3 điều kiện (còn chỗ, không trùng lịch/môn, trần 30/15 TC) và tuyệt đối KHÔNG kiểm tra tiên quyết ở bước ĐKHP.
- **Ràng buộc 3 – Múi giờ UTC+07:00, Đối soát 24h LV & Hạn chót học phí:** Cố định UTC+07:00. Hạn HP kỳ Chính >= chốt sổ + 14 ngày, kỳ Hè >= + 5 ngày. Kế toán đối soát trong 24h LV hành chính (trừ T7, CN, Lễ); nộp <= 23:59:59 không bị khóa cổng.
- **Ràng buộc 4 – Bất kiêm nhiệm, Làm tròn điểm & Độc lập học kỳ cho Luận văn / Tốt nghiệp:** Mọi phê duyệt trọng yếu bắt buộc NguoiDuyet != NguoiLap. Điểm hệ 10 làm tròn 1 số TP khi TP2 >= 5. Khóa luận (mở mặc định 02 đợt/năm: Tháng 5 & Tháng 11, hỗ trợ mở rộng linh hoạt DotSo 1..12) và Xét Tiền TN / Xét Tốt nghiệp vận hành độc lập học kỳ, đối chiếu ngưỡng động theo Niên khóa trên CHUONG_TRINH_KHUNG.

# CHƯƠNG 3. MÔ HÌNH HÓA YÊU CẦU & LUỒNG NGHIỆP VỤ

## 3.1. Biểu đồ Use Case & Danh mục 44 mã định danh UC (Xương sống cho FRS)

Mô hình Use Case chuẩn UML 2.5 gồm 01 Biểu đồ Tổng quát (10 tác nhân, kế thừa CVHT -> GV, 02 dịch vụ ngoài SMTP & VietQR) và 07 Biểu đồ Phân hệ tương ứng 07 nhánh BFD, khóa chặt 44 mã Use Case chuẩn hóa từ UC-01 đến UC-44 làm đề mục Chương 2 – Chương 8 của FRS v1.2 Final.

***Hình 3.1.*** *Biểu đồ Use Case Tổng quát Toàn hệ thống (10 Tác nhân – 7 Phân hệ – UC-01 đến UC-44)*

Điểm nhấn UML: UC-02 (OTP SMTP) «extend» UC-01; UC-04 (RBAC 4 bảng) «include» AUDIT_LOG; UC-07 (Migration 6 bước) «include» Recalculate & Đối soát 100% CPA lịch sử.

***Hình 3.2.*** *Biểu đồ Use Case Phân hệ 1 – Quản trị Tài khoản, RBAC động, Thông báo PDF & Migration (UC-01 – UC-07)*

Điểm nhấn UML: Kế thừa CVHT -> Giảng viên; Xuất BaoCaoDongLoi.xlsx (Partial Commit) «extend» UC-08 (kèm VAL-17) và UC-12; UC-11 (Sửa tay trạng thái SV) «include» Bất kiêm nhiệm & AUDIT_LOG.

***Hình 3.3.*** *Biểu đồ Use Case Phân hệ 2 – Quản lý Hồ sơ Sinh viên, Giảng viên & Trạng thái học vụ (UC-08 – UC-12)*

Điểm nhấn UML: UC-17 (CT Khung + 5 ngưỡng TN động BR-24) «include» Chặn sửa CTK đang chạy; UC-14 (Đổi CVHT) & UC-18 (Hạn HP & DM Chứng chỉ theo Niên khóa) «include» AUDIT_LOG.

***Hình 3.4.*** *Biểu đồ Use Case Phân hệ 3 – Quản lý Danh mục Đào tạo nền & Chương trình khung (UC-13 – UC-18)*

Điểm nhấn UML: UC-23 (ĐKHP) «include» 3 ĐK (BR-05) & RowVersion (BR-06); Tự sinh PHIEU_HOAN_PHI «extend» UC-24 khi duyệt hủy lớp sau chốt sổ.

***Hình 3.5.*** *Biểu đồ Use Case Phân hệ 4 – Mở lớp, TKB, Báo nghỉ – Dạy bù & ĐKHP 2 đợt (UC-19 – UC-24)*

Điểm nhấn UML: Tách rõ <<system>> Scheduler (00:00 UTC+07) cho UC-29 và <<external>> VietQR EMVCo cho UC-27; Biên lai PDF (BM-FIN-01) «extend» UC-27 và «include» UC-28.

***Hình 3.6.*** *Biểu đồ Use Case Phân hệ 5 – Tài chính, BHYT, Đối soát VietQR 24h LV & Thù lao (UC-25 – UC-30)*

Điểm nhấn UML: UC-31 «include» 02 trễ = 01 vắng KP (Cấm thi > 20%); UC-37 (Phúc khảo & Sửa điểm) «include» Bất kiêm nhiệm & AUDIT_LOG (BR-15).

***Hình 3.7.*** *Biểu đồ Use Case Phân hệ 6 – Điểm danh, Khảo thí Dọc phách, Điểm tổng kết & Phúc khảo (UC-31 – UC-37)*

Điểm nhấn UML: Tự chuyển 70 - M2 + M3 quá hạn C1 «extend» UC-39; UC-42 vận hành Đợt Khóa luận linh hoạt (mặc định T5/T11, mở rộng DotSo 1..12) độc lập học kỳ; UC-43 «include» Đối soát 4 ĐK động theo Niên khóa (BR-21) & Đóng băng hồ sơ.

***Hình 3.8.*** *Biểu đồ Use Case Phân hệ 7 – CTSV, ĐRL 3 cấp, Chứng chỉ, Khóa luận (T5/T11), Xét TN & BI (UC-38 – UC-44)*

### Bảng Danh mục chuẩn hóa 44 mã Use Case (UC-01 – UC-44)

**Bảng 3.1. Danh mục đầy đủ 44 Use Case làm xương sống ánh xạ từ BRD v2.6 sang SRS v1.2 và Chương 2–8 của FRS v1.2 Final**

| Mã UC | FRS | Tên Use Case chuẩn hóa | Tác nhân chính | Cổng giao diện | FR / RBAC (BRD) | BR / NFR |
| --- | --- | --- | --- | --- | --- | --- |
| **UC-01** | Chương 2 | Đăng nhập, Đăng xuất & Đổi mật khẩu | 10 Tác nhân | HTML/JS & MVC BFF | FR-COMMON-01/02 \| AUTH-01 | BR-01, BR-23, NFR-01 |
| **UC-02** | Chương 2 | Khôi phục mật khẩu bằng OTP qua Email trường (10p) | 10 Tác nhân, SMTP | HTML/JS & MVC BFF | FR-COMMON-02 \| AUTH-01 | BR-01, NFR-01 |
| **UC-03** | Chương 2 | Nạp Danh mục CBNV & Khởi tạo tài khoản hàng loạt | Quản trị viên IT | Admin MVC BFF | FR-IT-01/02 \| AUTH-02 | BR-01, BR-22, NFR-02 |
| **UC-04** | Chương 2 | Quản lý Vai trò, Quyền hạn (RBAC động) & Gán kiêm nhiệm | Quản trị viên IT | Admin MVC BFF | FR-IT-01/02 \| AUTH-02 | BR-01, BR-22, NFR-06 |
| **UC-05** | Chương 2 | Quản lý & Tra cứu Khung Thông báo PDF 2 cấp (Trường/Khoa) | CV.PĐT, GVK; 10 TN | HTML/JS & MVC BFF | FR-COMMON-03 \| NOTI-01/02 | BR-04, BR-22, NFR-02 |
| **UC-06** | Chương 2 | Tra cứu Nhật ký kiểm toán (AUDIT_LOG) & Sao lưu/Phục hồi | IT; TP.ĐT, BGH | Admin MVC BFF | FR-IT-01 \| AUTH-03 | NFR-06, NFR-07 |
| **UC-07** | Chương 2 | Chuyển đổi & Nạp dữ liệu lịch sử 6 bước Go-live (Migration) | CV.PĐT, KT, CTSV, TP.ĐT, IT | Admin MVC BFF | FR-PDT-05 \| MIG-01 | BR-25, NFR-02 |
| **UC-08** | Chương 3 | Quản lý & Import Excel Hồ sơ gốc Sinh viên (Partial Commit & VAL-17) | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-01 \| PROF-01 | BR-02, BR-22, NFR-02 |
| **UC-09** | Chương 3 | Tra cứu Hồ sơ cá nhân Sinh viên (Chỉ đọc 100%, 6 trạng thái) | Sinh viên | Web HTML/JS | FR-SV-01 \| PROF-01 | BR-02, NFR-03 |
| **UC-10** | Chương 3 | Theo dõi tiến độ tích lũy, nợ môn & Cảnh báo lớp chủ nhiệm | Cố vấn học tập (CVHT) | Web HTML/JS | FR-CVHT-01 \| PROF-01, GRAD-02 | BR-20 |
| **UC-11** | Chương 3 | Lập & Phê duyệt Yêu cầu sửa tay Trạng thái học vụ SV (BKN) | CV.PĐT; TP.ĐT | Admin MVC BFF | FR-PDT-01, FR-TPDT-02 \| PROF-02 | BR-02, NFR-06 |
| **UC-12** | Chương 3 | Đồng bộ & Quản lý Danh mục Giảng viên cơ bản từ Nhân sự | CV.PĐT; GV | MVC BFF & HTML/JS | FR-PDT-01 \| PROF-03 | BR-03, BR-22, NFR-02 |
| **UC-13** | Chương 4 | Quản lý Khoa (MaSoKhoa), Ngành (KyHieuBacHe) & Lớp hành chính | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-04 \| PLAN-01 | BR-22 |
| **UC-14** | Chương 4 | Phân công & Chuyển đổi Cố vấn học tập (Chuyển phiếu ĐRL) | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-04 \| PLAN-01 | BR-18, NFR-06 |
| **UC-15** | Chương 4 | Quản lý Danh mục Phòng học (Sức chứa) & Lịch nghỉ Lễ hằng năm | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-04 \| PLAN-01 | BR-07, BR-22, BR-23 |
| **UC-16** | Chương 4 | Quản lý Môn học, Đề cương PDF & Tỷ trọng điểm (= 100%) | GVK, CV.PĐT; SV/GV | MVC BFF & HTML/JS | FR-KHOA-01, FR-PDT-04 \| PLAN-02 | BR-14, BR-22, NFR-02 |
| **UC-17** | Chương 4 | Quản lý & Tra cứu Phiên bản Chương trình khung + 5 Ngưỡng TN động theo Niên khóa | CV.PĐT; Sinh viên | MVC BFF & HTML/JS | FR-PDT-04, FR-SV-02 \| PLAN-01 | BR-24, BR-22 |
| **UC-18** | Chương 4 | Quản lý Năm học – Học kỳ (Hạn HP) & DM Chứng chỉ chuẩn ĐR theo Niên khóa | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-04 \| PLAN-01 | BR-22, BR-23, BR-24, NFR-06 |
| **UC-19** | Chương 5 | Mở Lớp học phần dự kiến, Xếp phòng học & Thời khóa biểu | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-01 \| PLAN-03 | BR-07, BR-22 |
| **UC-20** | Chương 5 | Phân công Giảng viên giảng dạy Lớp học phần (Chống trùng lịch) | Giáo vụ Khoa | Admin MVC BFF | FR-KHOA-01 \| PLAN-02 | BR-07, BR-03 |
| **UC-21** | Chương 5 | Lập, Phê duyệt Phiếu Báo nghỉ – Dạy bù & Tra cứu TKB tuần | GV; CV.PĐT; SV | HTML/JS & MVC BFF | FR-GV-01, FR-PDT-01, FR-SV-03 \| PLAN-04 | BR-07 |
| **UC-22** | Chương 5 | Cấu hình 2 Đợt ĐKHP (Chính/Điều chỉnh) & Chốt sổ Đăng ký HK | Chuyên viên P.ĐT | Admin MVC BFF | FR-PDT-01 \| PLAN-03, REG-01 | BR-07, BR-09 |
| **UC-23** | Chương 5 | Đăng ký & Hủy đăng ký Học phần tín chỉ (3 ĐK & RowVersion) | Sinh viên | Web HTML/JS | FR-SV-02 \| REG-01 | BR-05, BR-06, BR-22, NFR-04/05 |
| **UC-24** | Chương 5 | Lập & Duyệt Hủy lớp thiếu sĩ số / Mở đặc thù / Hủy sau chốt sổ | CV.PĐT; TP.ĐT | Admin MVC BFF | FR-PDT-01, FR-TPDT-01 \| REG-02 | BR-08, BR-22, NFR-06 |
| **UC-25** | Chương 6 | Cấu hình Biểu phí tín chỉ, BHYT, BHTN tự nguyện & Định mức thù lao GV | Phòng Kế toán | Admin MVC BFF | FR-KT-01 \| FIN-01 | BR-09 |
| **UC-26** | Chương 6 | Kê khai thẻ BHYT địa phương & Duyệt Miễn thu / Chính sách | Sinh viên; CTSV | HTML/JS & MVC BFF | FR-SV-04, FR-CTSV-01 \| CTSV-02 | BR-10, NFR-02 |
| **UC-27** | Chương 6 | Xem bảng kê Công nợ, Sinh mã VietQR, Nộp biên lai & Tải PDF | SV, VietQR EMVCo | Web HTML/JS | FR-SV-04 \| FIN-02 | BR-11, BR-23, NFR-02 |
| **UC-28** | Chương 6 | Đối soát sao kê VietQR (24h LV), Gạch nợ, TT 1 phần & Từ chối | Phòng Kế toán | Admin MVC BFF | FR-KT-01 \| FIN-02 | BR-11, BR-23, NFR-04/06 |
| **UC-29** | Chương 6 | Tự động Quét Khóa cổng quá hạn HP (00:00) & Quá hạn 24h LV | <<sys>> Scheduler | Java Core API Job | FR-SV-04, FR-KT-01 \| FIN-02 | BR-23 |
| **UC-30** | Chương 6 | Xử lý Phiếu Hoàn phí / Khấu trừ kỳ sau & Quyết toán thù lao GV | Phòng Kế toán; GV, SV | MVC BFF & HTML/JS | FR-KT-01 \| FIN-03 | BR-09, BR-11, BR-22 |
| **UC-31** | Chương 7 | Điểm danh chuyên cần từng buổi (02 trễ = 01 vắng) & Khóa cuối | Giảng viên | Web HTML/JS | FR-GV-02 \| ACA-01 | BR-12 |
| **UC-32** | Chương 7 | Nhập & Khóa Điểm quá trình, Điểm giữa kỳ trước kỳ thi | Giảng viên | Web HTML/JS | FR-GV-03 \| EXAM-02 | BR-14 |
| **UC-33** | Chương 7 | Đề cử Giảng viên coi/chấm thi & Xác nhận bàn giao đề thi | Giáo vụ Khoa | Admin MVC BFF | FR-KHOA-01 \| EXAM-01 | BR-07 |
| **UC-34** | Chương 7 | Xét ĐK dự thi (Cấm thi >20%/Cam kết HP), Lập phòng, Dọc phách | CV.PĐT; SV | MVC BFF & HTML/JS | FR-PDT-02, FR-SV-03 \| EXAM-01 | BR-12, BR-13, BR-23 |
| **UC-35** | Chương 7 | Chấm & Khóa điểm Túi bài thi dọc phách ẩn danh (Số phách) | Giảng viên | Web HTML/JS | FR-GV-03 \| EXAM-02 | BR-13, NFR-02 |
| **UC-36** | Chương 7 | Ghép phách, Tính Điểm TK (Làm tròn TP2>=5), GPA/CPA & Công bố | CV.PĐT; SV | MVC BFF & HTML/JS | FR-PDT-02, FR-SV-03 \| EXAM-03 | BR-14 |
| **UC-37** | Chương 7 | Xử lý Đơn phúc khảo (7 ngày) & Duyệt Mở khóa Sửa điểm BKN | SV, GVK, GV, CV.PĐT, TP.ĐT | HTML/JS & MVC BFF | FR-SV-03, FR-GV-03, FR-PDT-02, FR-TPDT-02 \| EXAM-04/05 | BR-14, BR-15, BR-16, NFR-02/06 |
| **UC-38** | Chương 8 | Quản lý Điểm sàn 70đ, Tuần SHCD, Khám SK, Cư trú (VNeID) & CTXH | Phòng CTSV; SV | MVC BFF & HTML/JS | FR-CTSV-01, FR-SV-05 \| CTSV-01 | BR-17, BR-19, NFR-02 |
| **UC-39** | Chương 8 | Đánh giá Điểm rèn luyện 3 cấp theo khung 5 tiêu chí (SV->CVHT->CTSV) | SV, CVHT, CTSV | HTML/JS & MVC BFF | FR-SV-05, FR-CVHT-02, FR-CTSV-01 \| CTSV-03 | BR-17, BR-18 |
| **UC-40** | Chương 8 | Nộp, Hậu kiểm Chứng chỉ quốc tế & Cấp phát Chứng chỉ nội bộ | SV, CV.PĐT, TP.ĐT, BGH | HTML/JS & MVC BFF | FR-SV-05, FR-PDT-03, FR-TPDT-02, FR-BGH-01 \| GRAD-01 | BR-21, NFR-02 |
| **UC-41** | Chương 8 | Chạy tự động Xét Học vụ, Học bổng (kỳ Chính) & Tiền TN (độc lập HK, động CTK) | CV.PĐT, TP.ĐT, BGH | Admin MVC BFF | FR-PDT-03, FR-TPDT-02, FR-BGH-01 \| GRAD-02 | BR-20, BR-24, NFR-05 |
| **UC-42** | Chương 8 | Quản lý Đợt Khóa luận (mặc định T5/T11, mở rộng 1..12 – độc lập HK), ĐK (N:N) & Chấm 3 điểm | GVK, SV, GV, CV.PĐT | MVC BFF & HTML/JS | FR-KHOA-02, FR-GV-04, FR-PDT-03 \| GRAD-02 | BR-14, BR-20, BR-21 |
| **UC-43** | Chương 8 | Chạy Xét Công nhận Tốt nghiệp 4 ĐK động theo Niên khóa (độc lập HK) & QĐ TN | CV.PĐT, TP.ĐT, BGH, SV | MVC BFF & HTML/JS | FR-PDT-03, FR-TPDT-02, FR-BGH-01, FR-SV-05 \| GRAD-02 | BR-21, BR-24, NFR-05/06 |
| **UC-44** | Chương 8 | Xem Dashboard BI thống kê điều hành toàn trường thời gian thực | BGH; TP.ĐT, CV.PĐT, KT, CTSV | Admin MVC BFF | FR-BGH-01 \| EXEC-01 | NFR-03, NFR-05 |

## 3.2. Đặc tả 6 Luồng Hoạt động cốt lõi (Activity Diagrams chuẩn UML 2.5)

SRS mô hình hóa chuyên sâu 06 quy trình nghiệp vụ đa vai trò phức tạp nhất bằng Sơ đồ Hoạt động UML 2.5 dạng làn bơi nằm ngang (Horizontal Swimlanes), áp dụng đầy đủ khung act, đối tượng dữ liệu, Fork/Join, vùng hoạt động có thể gián đoạn và mũi tên ngắt zigzag (đã kiểm toán sạch 100% & 0 Deadlock).

### Hình 3.9: Sơ đồ Hoạt động 1 – Xác thực, Phân quyền RBAC động & Khôi phục OTP

**Phân vùng làn bơi (Swimlanes):** 3 làn bơi: Người dùng (Web/MVC), Core API (Java Backend), <<external>> SMTP Email trường.

**Mô tả luồng xử lý & Ràng buộc:** Kiểm tra BCrypt, IP Rate-Limit (10 lần sai/p/IP, không khóa tài khoản) và cờ CoKhoaCongHocPhi (BR-23): = 1 ép vào màn hình Tài chính; = 0 nạp RBAC động 4 bảng & cấp JWT/Cookie (ép đổi MK nếu CoDoiMK = 0). Nhánh OTP (Cooldown 60s, <=3/15p) nằm trong vùng gián đoạn hiệu lực 10 phút / tối đa sai 5 lần.

***Hình 3.9.*** *Sơ đồ Hoạt động 1 – Xác thực, Phân quyền RBAC động & Khôi phục OTP*

### Hình 3.10: Sơ đồ Hoạt động 2 – Mở lớp, ĐKHP 2 đợt, Duyệt hủy lớp & Chốt sổ

**Phân vùng làn bơi (Swimlanes):** 4 làn bơi: Chuyên viên P.ĐT (MVC), Trưởng P.ĐT (MVC), Core API (Java & SQL Server), Sinh viên (Web HTML/JS).

**Mô tả luồng xử lý & Ràng buộc:** SV chọn lớp -> tự gắn cờ Mới/Lại/Cải thiện & kiểm tra đúng 3 ĐK BR-05 (KHÔNG xét tiên quyết) -> tăng SiSoHienTai theo RowVersion (BR-06); hủy ĐK xóa mềm (BR-22). Đóng Đợt 1 -> lọc lớp thiếu sĩ số -> TP.ĐT duyệt bất kiêm nhiệm (BR-08) -> mở Đợt điều chỉnh -> Chốt sổ ĐKHP -> Fork chuyển Đã chốt lớp & sinh CONG_NO_HOC_KY.

***Hình 3.10.*** *Sơ đồ Hoạt động 2 – Mở lớp, ĐKHP 2 đợt, Duyệt hủy lớp & Chốt sổ*

### Hình 3.11: Sơ đồ Hoạt động 3 – Thanh toán VietQR, Đối soát 24h LV & Hoàn phí

**Phân vùng làn bơi (Swimlanes):** 3 làn bơi: Sinh viên (Web HTML/JS), Core API & <<external>> VietQR, Phòng Kế toán (MVC).

**Mô tả luồng xử lý & Ràng buộc:** Vùng gián đoạn 00:00 Quá hạn CHỈ bao bọc giai đoạn trước khi SV nộp minh chứng (<= 23:59:59 UTC+07). Bước Đối soát sao kê 24h LV hành chính của Kế toán rẽ 3 nhánh: Từ chối (bật khóa cổng ngay nếu sau 00:00), Thanh toán 1 phần, Đủ 100% -> mở khóa cổng & xuất BM-FIN-01.pdf. Nhánh PHIEU_HOAN_PHI kích hoạt khi hủy LHP sau chốt sổ.

***Hình 3.11.*** *Sơ đồ Hoạt động 3 – Thanh toán VietQR, Đối soát 24h LV & Hoàn phí*

### Hình 3.12: Sơ đồ Hoạt động 4 – Điểm danh, Khảo thí Dọc phách & Công bố Bảng điểm

**Phân vùng làn bơi (Swimlanes):** 3 làn bơi: Giảng viên (Web HTML/JS), Core API (Java & SQL Server), Phòng Đào tạo (MVC).

**Mô tả luồng xử lý & Ràng buộc:** GV điểm danh (02 trễ = 01 vắng KP), khóa buổi cuối & nhập QT/GK. API xét dự thi (BR-12): chỉ vắng KP > 20% mới Cấm thi (0.0/F); nợ HP gắn cờ Cần làm bản cam kết (KHÔNG cấm thi) -> lập phòng, dọc phách ẩn danh (BR-13) -> chấm túi phách -> ghép phách -> tính DiemTK_He10 (làm tròn TP2 >= 5 – BR-14) & CPA -> Công bố.

***Hình 3.12.*** *Sơ đồ Hoạt động 4 – Điểm danh, Khảo thí Dọc phách & Công bố Bảng điểm*

### Hình 3.13: Sơ đồ Hoạt động 5 – Phúc khảo (7 ngày) & Mở khóa Sửa điểm bất kiêm nhiệm

**Phân vùng làn bơi (Swimlanes):** 3 làn bơi: SV / Giảng viên (Web HTML/JS), Chuyên viên P.ĐT & Core API, Trưởng Phòng ĐT (MVC).

**Mô tả luồng xử lý & Ràng buộc:** 2 nhánh đầu vào khi CoKhoaDiem = 1: (1) SV gửi đơn phúc khảo (<= 7 ngày, UNIQUE MaDK_KQHT – BR-16) -> Khoa chấm lại (Giữ nguyên kết thúc; Đổi điểm hội tụ về nhánh Tờ trình); (2) GV/CV lập tờ trình kèm ảnh bài thi (<= 5MB, max 5). Kiểm tra bất kiêm nhiệm (NguoiLap != NguoiDuyet) -> TP.ĐT duyệt -> Atomic Transaction cập nhật điểm/CPA/PK & ghi AUDIT_LOG.

***Hình 3.13.*** *Sơ đồ Hoạt động 5 – Phúc khảo (7 ngày) & Mở khóa Sửa điểm bất kiêm nhiệm*

### Hình 3.14: Sơ đồ Hoạt động 6 – ĐRL 3 cấp, Tiền TN – Khóa luận (T5/T11) & Xét Tốt nghiệp 4 ĐK

**Phân vùng làn bơi (Swimlanes):** 4 làn bơi: Sinh viên (Web), CVHT / GVHD / Hội đồng (Web), P.CTSV, Khoa & P.ĐT (MVC), Ban Giám hiệu (MVC).

**Mô tả luồng xử lý & Ràng buộc:** Fork song song 2 nhánh: (a) ĐRL 3 cấp & CTXH (sàn 70đ BR-17 -> SV chấm C1 / quá hạn chuyển 70-M2+M3 -> CVHT duyệt/trả về C2 -> CTSV chốt C3 & duyệt miễn BHYT); (b) Xét Tiền TN độc lập học kỳ theo bộ ngưỡng động CTK (BR-20) -> Mở Đợt Khóa luận (mặc định T5/T11, hỗ trợ mở rộng linh hoạt DotSo 1..12 – N:N, độc lập học kỳ) + Hậu kiểm chứng chỉ theo Niên khóa -> GVHD duyệt bảo vệ (0 -> 0.0/F; 1 -> chấm 3 đầu điểm = 100%, khóa sổ đồng bộ trực tiếp DiemChu/DiemHe4 & CPA). Sau Join chạy Đợt Xét Tốt nghiệp độc lập học kỳ theo 4 ĐK động của Niên khóa (lưu chụp NguongApDungJSON – BR-21) -> TP.ĐT (Đủ ĐK TN) -> BGH ký QĐ (Đã TN, đóng băng hồ sơ) & cấp SoHieuVanBang.

***Hình 3.14.*** *Sơ đồ Hoạt động 6 – ĐRL 3 cấp, Tiền TN – Khóa luận (T5/T11) & Xét Tốt nghiệp 4 ĐK*

## 3.3. Mô hình Vòng đời Trạng thái (15 Thực thể & 4 State Machine Diagrams)

Hệ thống quản lý vòng đời chặt chẽ cho 15 thực thể nghiệp vụ cốt lõi (khác với nhóm danh mục nền chỉ có 2 trạng thái Đang áp dụng / Ngừng áp dụng và Danh mục CBNV có 2 trạng thái Đang công tác / Đã nghỉ). Bảng 3.2 tổng hợp 15 thực thể, Bảng 3.3 đặc tả chi tiết ma trận chuyển trạng thái Lớp học phần và Hình 3.15 – Hình 3.18 trực quan hóa 4 Sơ đồ Máy trạng thái UML 2.5.

**Bảng 3.2. Tổng hợp vòng đời trạng thái của 15 thực thể nghiệp vụ cốt lõi (Đồng bộ Mục 7.9 BRD v2.6)**

| STT | Thực thể nghiệp vụ | Tập giá trị trạng thái chuẩn | Quy tắc khóa và điều kiện chuyển đổi |
| --- | --- | --- | --- |
| **1** | **Tài khoản người dùng** | Đang hoạt động, Đã vô hiệu hóa | Không khóa tạm 15p; quên MK khôi phục duy nhất bằng OTP 6 số qua Email trường (10p). |
| **2** | **Thông báo PDF** | Hiển thị, Đã ẩn | Cấm xóa cứng (BR-22); khóa cứng Cấp Trường / Cấp Khoa theo phiên đăng nhập. |
| **3** | **Danh mục Giảng viên** | Đang giảng dạy, Ngừng giảng dạy | Đồng bộ từ Excel Nhân sự; Ngừng giảng dạy chặn gán lớp mới nhưng giữ lịch sử. |
| **4** | **Đợt đăng ký tín chỉ** | Chưa mở, Mở ĐK chính thức, Mở điều chỉnh bổ sung, Đã khóa sổ đăng ký | Mở Đợt điều chỉnh sau khi duyệt hủy lớp thiếu sĩ số; Khóa sổ phát sinh công nợ. |
| **5** | **Lớp học phần** | Dự kiến, Mở đăng ký, Chờ duyệt hủy, Đã chốt lớp, Đang học, Chờ điểm thi, Đã khóa điểm, Đã hủy | 8 trạng thái chi tiết tại Bảng 3.3 & Hình 3.15; hủy lớp phải do Trưởng P.ĐT duyệt. |
| **6** | **Kết quả đăng ký môn** | Đã đăng ký, Đã hủy đăng ký, Hủy do lớp bị hủy | Tự gắn cờ Học mới / Học lại / Học cải thiện; hủy trong hạn xóa mềm (BR-22). |
| **7** | **Phiếu Báo nghỉ – Dạy bù** | Chờ duyệt dạy bù, Đã duyệt dạy bù, Từ chối | Chỉ cập nhật TKB sinh viên & quyết toán tiết thực dạy sau khi P.ĐT duyệt phòng trống. |
| **8** | **Giao dịch VietQR** | Khởi tạo mã QR, Chờ đối soát, Đã xác nhận, Từ chối đối soát | SV tải biên lai -> Chờ đối soát; Kế toán xử lý trong 24h LV hành chính (Hình 3.17). |
| **9** | **Công nợ & Phiếu hoàn phí** | Công nợ (5): Tạm tính, Chờ thanh toán, Thanh toán một phần, Đã thanh toán đủ, Có số dư chờ hoàn.<br>Hoàn phí (3): Chờ KT xử lý, Đã khấu trừ kỳ sau, Đã chi hoàn tiền | 00:00 quá hạn bật khóa cổng (không cấm thi, thi làm bản cam kết giấy – BR-23); hoàn phí sinh tự động khi hủy lớp sau chốt sổ. |
| **10** | **Túi bài thi dọc phách** | Mới tạo túi, Đã dọc phách, Đã giao chấm, Đã khóa điểm túi phách, Đã ghép phách | Ẩn danh tuyệt đối khi chấm (BR-13); khóa túi yêu cầu 100% số phách hợp lệ (Hình 3.16). |
| **11** | **Đơn phúc khảo điểm** | Chờ chấm phúc khảo, Hoàn tất – Giữ nguyên điểm, Hoàn tất – Đã điều chỉnh điểm | Đổi điểm sau phúc khảo bắt buộc qua tờ trình Trưởng P.ĐT duyệt bất kiêm nhiệm (BR-15). |
| **12** | **Tờ trình phê duyệt** | Chờ Trưởng P.ĐT duyệt, Trưởng P.ĐT đã duyệt, Chờ BGH phê duyệt, Đã ban hành QĐ, Từ chối / Trả lại | Bất kiêm nhiệm NguoiLap != NguoiDuyet; duyệt sửa điểm ghi AUDIT_LOG; đổi trạng thái SV dừng ở TP.ĐT. |
| **13** | **Phiếu ĐRL & Thẻ BHYT** | ĐRL (5): Khởi tạo sàn 70đ, SV đang chấm, Chờ CVHT duyệt, Chờ CTSV chốt, Đã chốt cấp Trường.<br>BHYT (3): Chờ CTSV duyệt, Hợp lệ – Đã miễn thu, Từ chối | CVHT có quyền Trả về SV chấm lại; quá hạn C1 tự kết chuyển 70 - M2 + M3 (BR-17, BR-18). |
| **14** | **Chứng chỉ & Khóa luận** | Chứng chỉ (4): Chờ duyệt, Hợp lệ, Đã cấp phát, Từ chối.<br>Khóa luận (4): Đã giao đề tài, Đủ ĐK bảo vệ, Không được bảo vệ, Đã khóa điểm bảo vệ | Khóa luận mở mặc định 02 đợt/năm (Tháng 5 & Tháng 11 – độc lập học kỳ) và hỗ trợ mở rộng linh hoạt tối đa 12 đợt/năm (DotSo 1..12); chỉ SV có cờ Đạt tiền TN được giao đề tài; Không được bảo vệ tự nhận 0.0 / F (đăng ký lại đợt sau theo N:N – Hình 3.18). |
| **15** | **Hồ sơ học vụ Sinh viên** | Đang học, Cảnh báo học vụ, Bảo lưu, Thôi học, Đủ điều kiện tốt nghiệp, Đã tốt nghiệp | TP.ĐT thẩm định đạt DS xét TN (độc lập HK) -> Đủ ĐK tốt nghiệp; BGH ký QĐ -> Đã tốt nghiệp (đóng băng vĩnh viễn). |

**Bảng 3.3. Ma trận chuyển trạng thái chi tiết của thực thể Lớp học phần (8 trạng thái – Mục 7.10 BRD v2.6)**

| Từ trạng thái | Sang trạng thái | Tác nhân và điều kiện kích hoạt bắt buộc |
| --- | --- | --- |
| **Dự kiến** | **Mở đăng ký** | Chuyên viên P.ĐT: Lớp đã đủ giảng viên, phòng học, TKB hợp lệ (BR-07) và Đợt ĐK chính thức mở. |
| **Mở đăng ký** | **Chờ duyệt hủy** | Chuyên viên P.ĐT lập tờ trình sau khi đóng Đợt ĐK chính thức với SiSoHienTai < SiSoToiThieu (BR-08). |
| **Chờ duyệt hủy** | **Đã hủy** | Trưởng P.ĐT duyệt hủy (bất kiêm nhiệm); các lượt ĐK chuyển Hủy do lớp bị hủy, mở Đợt điều chỉnh bổ sung. |
| **Chờ duyệt hủy** | **Mở đăng ký** | Trưởng P.ĐT duyệt mở đặc thù kèm lý do, hoặc trả lại tờ trình (đường chuyển ngược duy nhất). |
| **Mở đăng ký** | **Đã chốt lớp** | Chuyên viên P.ĐT bấm Chốt sổ đăng ký học kỳ -> khóa sổ ĐKHP và sinh bảng kê CONG_NO_HOC_KY chính thức. |
| **Đã chốt lớp** | **Đang học** | Hệ thống tự động chuyển trạng thái khi đến Tuần bắt đầu của lớp học phần. |
| **Đang học** | **Chờ điểm thi** | Hệ thống tự động chuyển trạng thái khi giảng viên bấm Khóa điểm danh buổi học cuối. |
| **Chờ điểm thi** | **Đã khóa điểm** | Chuyên viên P.ĐT bấm Ghép phách & Công bố điểm khi 100% túi bài thi của lớp đã ở Đã khóa điểm túi phách. |
| **Đã chốt lớp / Đang học** | **Đã hủy** | Trưởng P.ĐT duyệt hủy bất khả kháng sau chốt sổ -> hệ thống tự động sinh PHIEU_HOAN_PHI chuyển Kế toán. |

***Hình 3.15.*** *Sơ đồ Máy trạng thái 1 – Vòng đời Lớp học phần (8 trạng thái chuẩn)*

***Hình 3.16.*** *Sơ đồ Máy trạng thái 2 – Vòng đời Túi bài thi dọc phách (5 TT) & Đơn phúc khảo (3 TT)*

***Hình 3.17.*** *Sơ đồ Máy trạng thái 3 – Vòng đời Giao dịch VietQR (4 TT), Công nợ (5 TT) & Phiếu Hoàn phí (3 TT)*

***Hình 3.18.*** *Sơ đồ Máy trạng thái 4 – Vòng đời Hồ sơ Học vụ Sinh viên (6 TT) & Khóa luận Tốt nghiệp (4 TT)*

## 3.4. Sơ đồ Tuần tự mức Hệ thống (3 SSD kỹ thuật lõi)

Ba Sơ đồ Tuần tự mức Hệ thống (SSD-01, SSD-02, SSD-03) chuẩn UML 2.5 khóa chặt thứ tự Request/Response, HTTP Status Code và ranh giới Transaction trên SQL Server làm tiền đề cho hợp đồng API trong FRS v1.2 Final:

### Hình 3.19: Sơ đồ Tuần tự SSD-01 – Xác thực 2 cổng (HTML/JS JWT vs MVC BFF), IP Rate-Limit & Khóa cổng HP

Tách 2 nhánh xác thực trong khung alt: Nhánh A (Web HTML/JS gửi POST /api/v1/auth/login nhận Bearer JWT trực tiếp; >10 lần sai/p/IP trả 429 chặn 60s; sai BCrypt/vô hiệu hóa trả 401/403; CoKhoaCongHocPhi=1 trả 200 kèm scope FINANCE_ONLY ép vào Tài chính; bình thường nạp MaRole[] & MaQuyen[] từ RBAC 4 bảng); Nhánh B (Admin ASP.NET Core MVC kiểm tra CSRF Token, chuyển tiếp X-Forwarded-For, lưu JWT trong Session server và trả 302 Redirect + Set-Cookie HttpOnly/Secure/SameSite=Lax, Idle 30p).

***Hình 3.19.*** *Sơ đồ Tuần tự SSD-01 – Xác thực 2 cổng (HTML/JS JWT vs MVC BFF), IP Rate-Limit & Khóa cổng HP*

### Hình 3.20: Sơ đồ Tuần tự SSD-02 – Đăng ký Học phần đồng thời 2 SV tranh 1 chỗ cuối (Transaction & RowVersion)

Kịch bản biên AC-06: LHP01 còn 1 chỗ cuối (59/60, RowVersion=0x001A). Khung par: SV A & SV B bấm cùng mili-giây; RCSI cho phép đọc đồng thời không khóa chặn. Cả 2 vượt qua 3 ĐK BR-05 (không xét tiên quyết). Critical A: UPDATE WHERE RowVersion=0x001A AND SiSoHienTai<60 thành công (RowVersion -> 0x001B), INSERT DANG_KY_VA_KQHT, COMMIT trả 200 OK. Critical B: nhận 0 rows affected -> ROLLBACK trả 409 Conflict (CLASS_FULL_CONFLICT).

***Hình 3.20.*** *Sơ đồ Tuần tự SSD-02 – Đăng ký Học phần đồng thời 2 SV tranh 1 chỗ cuối (Transaction & RowVersion)*

### Hình 3.21: Sơ đồ Tuần tự SSD-03 – Lập & Phê duyệt Mở khóa Sửa điểm bất kiêm nhiệm, Tính lại CPA & Ghi AUDIT_LOG

2 giai đoạn BR-14 & BR-15: Giai đoạn 1 (opt) — gửi POST /api/v1/grade-appeals/unlock-requests kèm ảnh bài thi (<=5MB, max 5), kiểm tra chữ ký, lưu GUID vào Private Storage và INSERT TO_TRINH_PHE_DUYET (201 Created). Giai đoạn 2 — Trưởng P.ĐT xem ảnh qua API kiểm tra quyền rồi quyết định qua MVC BFF (CSRF + JWT); API kiểm tra Bất kiêm nhiệm (NguoiDuyet != NguoiLap; vi phạm trả 403 SOD_VIOLATION); nếu APPROVE mở 1 Atomic Transaction cập nhật tờ trình, bảng điểm (làm tròn TP2>=5), đơn phúc khảo, tính lại CPA và ghi AUDIT_LOG Append-only.

***Hình 3.21.*** *Sơ đồ Tuần tự SSD-03 – Lập & Phê duyệt Mở khóa Sửa điểm bất kiêm nhiệm, Tính lại CPA & Ghi AUDIT_LOG*

## 3.5. Chuẩn hóa 25 Quy tắc nghiệp vụ (BR-01 – BR-25) sang cơ chế kỹ thuật

Toàn bộ 25 quy tắc nghiệp vụ từ BRD v2.6 được ánh xạ trực tiếp sang cơ chế cưỡng chế ở tầng Java Core API và Microsoft SQL Server:

**Bảng 3.4. Ánh xạ 25 Quy tắc nghiệp vụ (BR-01 – BR-25) sang cơ chế cưỡng chế kỹ thuật Backend & Database**

| Mã BR | Tên quy tắc nghiệp vụ | Cơ chế cưỡng chế kỹ thuật tại Java Core API & SQL Server |
| --- | --- | --- |
| **BR-01** | **Đổi MK & OTP Email trường** | Java Security Filter chặn self-registration & tự sửa Role/Email; mật khẩu & OTP 6 số lưu băm BCrypt; OTP hiệu lực 10p, tối đa sai 5 lần, Cooldown 60s, Rate-limit <=3/15p & <=10/15p/IP. |
| **BR-02** | **Khóa chỉ đọc Hồ sơ SV, Quy chuẩn MSSV & Đổi TT** | Endpoint cập nhật hồ sơ SV chỉ cấp MaQuyen cho CV.PĐT (SV gọi PUT/POST trả 403). Tuổi tính động tại API. Đặt CHECK nội bảng CK_SINHVIEN_MaSV_Format và kiểm tra chéo MaSV khớp (KyHieuBacHe + MaSoKhoa + 2 số cuối NienKhoa) CHỈ KHI INSERT (miễn trừ khi UPDATE MaLopHC bảo lưu/chuyển ngành – VAL-17). Sửa tay trạng thái SV qua TO_TRINH_PHE_DUYET + TP.ĐT duyệt BKN + AUDIT_LOG. |
| **BR-03** | **Ranh giới Hồ sơ Giảng viên** | Import danh mục GV từ Excel Nhân sự (Partial Commit); GV Ngừng giảng dạy bị lọc khỏi combobox phân công lớp mới nhưng bảo toàn FK lịch sử. |
| **BR-04** | **Khung thông báo liên kết PDF** | Kiểm tra Magic Bytes %PDF- và dung lượng <= 10MB tại Java API; trường CapThongBao & MaKhoa trích từ JWT Claims của phiên đăng nhập, bỏ qua tham số client gửi lên. |
| **BR-05** | **3 ĐK ĐKHP & Phân loại học lại** | Service kiểm tra tuần tự 3 ĐK: (1) SiSoHienTai < SiSoToiDa, (2) Không giao Thứ/Tiết/Tuần & không trùng MaMonHoc, (3) Tổng TC <= 30 (thường) / 15 (CBHV) — KHÔNG kiểm tra môn tiên quyết. Tự gắn cờ Mới/Lại(F)/Cải thiện(D,C), chặn cải thiện B/A. |
| **BR-06** | **Chống vượt sĩ số đồng thời** | Bọc thao tác ĐKHP trong SQL Transaction: UPDATE LOP_HOC_PHAN SET SiSoHienTai=SiSoHienTai+1 WHERE MaLHP=? AND RowVersion=? AND SiSoHienTai<SiSoToiDa; nếu affected=0 thì ROLLBACK và trả HTTP 409 Conflict. |
| **BR-07** | **Không trùng phòng & lịch GV** | Truy vấn kiểm tra giao tập (Thứ, Tiết, Tuần) trên cả LOP_HOC_PHAN, PHIEU_DAY_BU và TUI_BAI_THI; cưỡng chế ràng buộc SiSoToiDa <= PHONG_HOC.SucChuaToiDa (kể cả khi tăng sĩ số ở Đợt điều chỉnh). |
| **BR-08** | **Phê duyệt hủy lớp thiếu sĩ số** | Chặn chuyển LOP_HOC_PHAN sang Đã hủy nếu không đi qua TO_TRINH_PHE_DUYET có NguoiDuyet_TPDT != NguoiLap; hủy sau chốt sổ tự trigger INSERT PHIEU_HOAN_PHI trong cùng Transaction. |
| **BR-09** | **Bảo toàn đơn giá & Thù lao** | Lưu snapshot DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, DonGiaCoiThi và DinhMucThuLaoJSON trực tiếp vào NAM_HOC_HOC_KY & CONG_NO_HOC_KY khi chốt sổ; khóa API sửa biểu phí của học kỳ đã chốt. |
| **BR-10** | **Duyệt thẻ & Miễn thu BHYT** | Khi CTSV duyệt Hợp lệ thẻ BHYT (CoMienThuBHYT = 1) hoặc SV thuộc diện miễn giảm chính sách, công thức tính CONG_NO_HOC_KY tự động trừ khoản PhiBHYT đầu năm. |
| **BR-11** | **Đối soát xác nhận VietQR** | SV tải biên lai chỉ INSERT GIAO_DICH_VIETQR (Chờ đối soát); Kế toán xác nhận phải cung cấp MaGDNganHang có ràng buộc UNIQUE trên SQL Server chống gạch nợ trùng; công thức TongPhaiThu & ConNo tính ở Backend. |
| **BR-12** | **Điều kiện dự thi & Đi trễ** | Hàm tổng hợp chuyên cần quy đổi FLOOR(SoLanTre / 2) buổi vắng KP; chỉ gán CoCamThi = 1 khi TyLeVang > 20%. Công nợ HP KHÔNG đặt CoCamThi = 1 mà đặt cờ CoCamKetHocPhi = 1 trên danh sách phòng thi. |
| **BR-13** | **Ẩn danh tuyệt đối khi chấm phách** | API chấm túi phách kiểm tra currentUser == TUI_BAI_THI.MaGVCham (khác trả 403); DTO JSON và file Excel xuất ra tuyệt đối không chứa cột MaSV, HoTen; chỉ hiện SoPhachAnDanh. |
| **BR-14** | **Công thức & Quy tắc làm tròn điểm** | CHECK tổng tỷ trọng QT+GK+CK (hoặc 3 đầu điểm Khóa luận) == 100%. Làm tròn hệ 10 đến 1 số thập phân theo chuẩn HALF_UP khi chữ số thập phân thứ 2 >= 5 (4.95->5.0; 4.84->4.8; 4.8/4.9 giữ nguyên). GPA tính theo kỳ, CPA lấy MAX(DiemHe4) mỗi môn (tổng hợp cả DANG_KY_VA_KQHT UNION ALL DANG_KY_KHOA_LUAN). |
| **BR-15** | **Bất kiêm nhiệm sửa điểm + Audit** | Chặn sửa trực tiếp bảng điểm khi CoKhoaDiem = 1; yêu cầu TO_TRINH có NguoiDuyet_TPDT != NguoiLap; cập nhật điểm + tính lại CPA + INSERT AUDIT_LOG chạy trong 1 Atomic Transaction. |
| **BR-16** | **Giới hạn & Quy trình phúc khảo** | Kiểm tra NOW(UTC+07) <= NgayCongBo + 7 ngày và ràng buộc UNIQUE(MaDK_KQHT) trên DON_PHUC_KHAO (tối đa 1 đơn/môn); đổi điểm sau chấm phúc khảo đi qua quy trình duyệt TP.ĐT của BR-15. |
| **BR-17** | **Điểm sàn 70đ & Trừ vi phạm đầu kỳ** | Batch khởi tạo PHIEU_DIEM_REN_LUYEN gán DiemSan = 70; trừ tự động Mục 2 theo KqSHCD (-10đ), KqKhamSK (-5đ), TrangThaiCuTru (-10đ); không trừ vì đóng trễ HP/BHYT; hết hạn C1 tự kết chuyển CLAMP(70 - M2 + M3, 0, 100). |
| **BR-18** | **Đánh giá ĐRL 3 cấp (5 tiêu chí)** | Máy trạng thái cưỡng chế thứ tự C1 -> C2 -> C3 (chặn CTSV chốt vượt cấp); Mục 1 độc lập GPA; đổi CVHT trên LOP_HANH_CHINH tự động UPDATE MaCVHT cho các phiếu đang Chờ CVHT duyệt + ghi AUDIT_LOG. |
| **BR-19** | **Chống cộng trùng ngày CTXH** | Khóa chính phức hợp PK(MaHoatDong, MaSV) trên THAM_GIA_HOAT_DONG tự bỏ qua dòng trùng khi import; giới hạn trần điểm cộng Mục 3 <= 20đ trong khi cộng dồn đầy đủ TongNgayCTXH. |
| **BR-20** | **Ngưỡng Học vụ, Học bổng & Tiền TN động theo Niên khóa** | Batch Cảnh báo HV (GPA<1.0/0.8 hoặc CPA<ngưỡng), Buộc thôi học (2 kỳ liền / >3 lần / hết hạn), Học bổng (>=15 TC lần 1, GPA 2.5/3.2/3.6 & ĐRL >=70/80/90) chỉ chạy trên Học kỳ Chính. Riêng Tiền TN chạy ĐỘC LẬP học kỳ (trước các đợt Luận văn mặc định Tháng 5 & Tháng 11 hoặc đợt bổ sung DotSo 1..12), đọc động TyLeTinChiTienTN, SoTinChiNoToiDaTienTN, CPA_ToiThieuTienTN từ CHUONG_TRINH_KHUNG(MaCTK) của từng SV và kiểm tra môn CoTienQuyetKL. |
| **BR-21** | **4 Điều kiện Tốt nghiệp động theo Niên khóa (Độc lập HK)** | Chạy theo đợt xét độc lập học kỳ (NamXetTN, MaDotXetTN), đọc động từ CHUONG_TRINH_KHUNG(MaCTK) & DANH_MUC_CHUNG_CHI(MaNganh, NienKhoaApDung) và lưu chụp NguongApDungJSON vào HO_SO_XET_TOT_NGHIEP: (1) >=100% TongTinChiChuan, (2) 100% môn bắt buộc (gồm Khóa luận trên DANG_KY_KHOA_LUAN hoặc môn thay thế) & CPA >= CPA_ToiThieuTN, (3) TongNgayCTXH >= SoNgayCTXH_ToiThieu, (4) 100% chứng chỉ bắt buộc theo khóa Hợp lệ/Đã cấp phát. TP.ĐT duyệt -> Đủ ĐK TN; BGH ký -> Đã TN (đóng băng). |
| **BR-22** | **Cấm xóa cứng (Soft Delete)** | Tài khoản kết nối DB của Java Core API bị thu hồi quyền DELETE trên toàn bộ các bảng nghiệp vụ & danh mục; mọi thao tác hủy/xóa chỉ thực hiện UPDATE cột TrangThai. |
| **BR-23** | **Hạn chót HP, Khóa cổng & 24h LV** | Cố định múi giờ UTC+07:00; kỳ chính >= NgayChotSoDK+14d, kỳ Hè >= +5d; nộp <=23:59:59 không bị khóa cổng; Scheduler chạy 00:00:00 bật CoKhoaCongHocPhi=1 (và bật ngay nếu KT từ chối sau 00:00); đếm 24h LV hành chính trừ T7, CN, LichNghiLeJSON. |
| **BR-24** | **Hiệu lực CT Khung, Ngưỡng TN & Chứng chỉ theo Niên khóa** | Mỗi SINH_VIEN gắn cứng MaCTK của khóa nhập học (chứa cả danh sách môn và 5 ngưỡng Tiền TN/Tốt nghiệp) cùng bộ chứng chỉ theo NienKhoaApDung; API chặn sửa trực tiếp phiên bản đã có SV đang học, chỉ cho nhân bản tạo phiên bản mới cho khóa tuyển sinh mới. |
| **BR-25** | **Chuyển đổi dữ liệu 6 bước Go-live** | Cổng Migration kiểm tra chặt thứ tự 6 bước khóa ngoại, tự chạy hàm Recalculate CPA & TinChiTichLuy đối soát 100% khớp bảng điểm cũ; IT bấm khóa công cụ sau nghiệm thu và ghi AUDIT_LOG. |

# CHƯƠNG 4. YÊU CẦU GIAO DIỆN NGOÀI & TÍCH HỢP

## 4.1. Nguyên tắc Giao diện Người dùng (UI / UX Guidelines)

- **Phân tách 02 trải nghiệm cổng Web:** Web HTML5/CSS3/JS + Bootstrap 5 (SV/GV/CVHT) thiết kế Mobile-First Responsive (360px–1920px); Admin ASP.NET Core MVC tối ưu Desktop/Tablet cho bảng lớn, Import/Export Excel, hàng đợi đối soát và Dashboard BI.
- **Khóa chỉ đọc 100% Hồ sơ Sinh viên (BR-02):** Hồ sơ SV hiển thị văn bản tĩnh / Read-only, không có nút Lưu/Sửa; Độ tuổi tính động theo Năm hiện tại − Năm sinh.
- **Chế độ Khóa cổng quá hạn học phí (BR-23):** Khi feeLocked = true, ẩn toàn bộ menu học vụ và chỉ mở duy nhất màn hình Tài chính (tạo VietQR, nộp biên lai) & Đăng xuất.
- **Khung thông báo PDF 2 tab & Màn hình chấm phách mù:** 2 tab Phòng Đào tạo / Khoa mở Built-in PDF Viewer; màn hình chấm túi phách của GV chỉ render đúng 4 cột tác nghiệp (STT, Số phách, Điểm/Vắng, Ghi chú), tuyệt đối không chứa MSSV/Họ tên.

## 4.2. Tích hợp Dịch vụ Ngoài & Quy ước Chuẩn RESTful API

### 4.2.1. Đặc tả Tích hợp Dịch vụ Ngoài (SMTP Email & Chuẩn VietQR EMVCo)

**Bảng 4.1. Thông số kỹ thuật, giới hạn tần suất (Rate Limit) và xử lý lỗi tích hợp SMTP & VietQR**

| Dịch vụ tích hợp | Thông số kỹ thuật, Nhà cung cấp & Chuẩn giao thức | Rate-Limit / Quota & Quy tắc xử lý lỗi |
| --- | --- | --- |
| **1. Dịch vụ SMTP gửi mã OTP qua Email trường (FR-COMMON-02, BR-01)** | • Primary: Google Workspace SMTP Relay / Microsoft 365 SMTP (@stu.edu.vn); Failover: Amazon SES / SendGrid.<br>• Port 587 (STARTTLS) / 465 (SSL/TLS), noreply-daotao@stu.edu.vn, SPF/DKIM/DMARC.<br>• Template '[STU Portal] Mã xác thực OTP khôi phục mật khẩu', mã 6 số, hạn 10 phút (UTC+07:00). | • Cooldown >= 60s giữa 2 lần gửi lại.<br>• <= 03 yêu cầu/15p & <= 05/24h mỗi tài khoản; <= 10/15p mỗi IP.<br>• Quota >= 2.000 email/ngày; retry 02 lần (Exponential Backoff 3s). |
| **2. Chuẩn sinh mã động VietQR EMVCo / Napas247 (FR-SV-04, BR-11)** | • Chuỗi EMVCo QR Code chuẩn Napas247 (Method 12 – Mã QR động 1 lần).<br>• Payload khóa BIN, STK trường, Số tiền (= ConNo), Nội dung (= MaThamChieuQR: STU + MaHK + MaSV + 4 ký tự ngẫu nhiên).<br>• Hiển thị kèm nút Sao chép nhanh. | • Phiên bản cơ sở KHÔNG mở Webhook IPN ngân hàng.<br>• Mỗi SV tối đa 01 giao dịch Chờ đối soát tại một thời điểm.<br>• Khi Kế toán Từ chối đối soát, mở khóa ngay cho SV tạo QR/gửi lại biên lai mới. |

### 4.2.2. Quy ước Chuẩn RESTful API (Hợp đồng nền cho FRS v1.2 Final)

- **Định dạng URI & Múi giờ:** Tiền tố /api/v1/{resource} (danh từ số nhiều gạch ngang); toàn bộ timestamp theo ISO-8601 múi giờ +07:00.
- **Cấu trúc JSON Envelope chuẩn:** Bọc thống nhất {success, code, message, data, errors, timestamp}.

| **Mẫu chuẩn JSON Response Envelope (Thành công & Lỗi xung đột RowVersion 409):**<br>/* 200 OK - Thành công */<br>{<br>  "success": true, "code": "OK", "message": "Đăng ký học phần thành công.",<br>  "data": { "maDK_KQHT": 102485, "maLHP": "LHP01", "siSo": "60/60", "coPhanLoai": "Học mới" },<br>  "timestamp": "2026-11-23T08:00:01.245+07:00"<br>}<br><br>/* 409 Conflict - Xung đột đồng thời RowVersion (BR-06 / AC-06) */<br>{<br>  "success": false, "code": "ERR-REG-002",<br>  "message": "Lớp học phần LHP01 vừa đầy chỗ (60/60), vui lòng chọn nhóm lớp khác.",<br>  "errors": null, "timestamp": "2026-11-23T08:00:01.268+07:00"<br>} |
| --- |

**Bảng 4.2. Bảng mã trạng thái HTTP chuẩn áp dụng thống nhất trên toàn bộ Java Core API**

| HTTP Status Code | Ngữ nghĩa áp dụng trong SRS v1.2 & FRS v1.2 Final |
| --- | --- |
| **200 OK / 201 Created** | Thao tác truy vấn, cập nhật, phê duyệt hoặc khởi tạo bản ghi thành công. |
| **400 Bad Request** | Dữ liệu sai kiểu, thiếu trường bắt buộc, sai chữ ký định dạng tệp (%PDF-/JPEG/PNG/OOXML) hoặc vượt dung lượng. |
| **401 Unauthorized** | Chưa đăng nhập, JWT hết hạn (Idle/Absolute Timeout), sai BCrypt hoặc phiên BFF không hợp lệ. |
| **403 Forbidden** | Thiếu MaQuyen, truy cập ngoài phạm vi sở hữu, vi phạm bất kiêm nhiệm (SOD_VIOLATION) hoặc Khóa cổng học phí (BR-23). |
| **404 Not Found** | Không tìm thấy tài nguyên (mã LHP, tờ trình, GUID tệp) hoặc bản ghi đã ngừng áp dụng. |
| **409 Conflict** | Xung đột RowVersion (BR-06), trùng khóa UNIQUE (MaGDNganHang, SoPhachAnDanh, MaSV+MaLHP, phúc khảo lần 2), sai vòng đời. |
| **422 Unprocessable Entity** | Vi phạm quy tắc nghiệp vụ (mã SV sai quy chuẩn VAL-17 lúc INSERT, trùng TKB, vượt 30/15 TC, tỷ trọng !=100%, phúc khảo quá 7 ngày, chưa đạt Tiền TN). |
| **429 Too Many Requests** | Vượt IP Rate-Limit đăng nhập (>10 lỗi/p/IP chặn 60s) hoặc giới hạn gửi OTP. |
| **500 / 503** | Lỗi nội bộ hoặc SMTP gián đoạn sau 2 lần retry (không lộ stack trace ra client). |

## 4.3. Bảo mật Kênh truyền, Xác thực & Quản lý Phiên (NFR-01)

**Bảng 4.3. Các chốt kiểm soát bảo mật bắt buộc theo NFR-01**

| Hạng mục bảo mật | Tiêu chuẩn kỹ thuật bắt buộc cài đặt |
| --- | --- |
| **1. Mã hóa đường truyền & Mật khẩu** | Bắt buộc HTTPS (TLS 1.2+) cho 100% lưu lượng. Mật khẩu và OTP băm một chiều có Salt bằng BCrypt/PBKDF2. |
| **2. Bảo mật Cookie BFF & JWT** | Admin MVC dùng Cookie HttpOnly, Secure, SameSite=Lax (lưu JWT nội bộ phía server). Web HTML/JS truyền Bearer JWT qua HTTPS. |
| **3. Chống Brute-force bằng IP Rate-Limit** | Giới hạn tối đa 10 lần đăng nhập sai / 1 phút trên cùng 1 IP; vượt ngưỡng tạm chặn IP 60 giây (HTTP 429, không khóa TK). |
| **4. Thời hạn phiên & Thu hồi tức thời** | Idle Timeout: 30p (CBNV/GV) và 60p (SV); Absolute Timeout: 8h. Middleware kiểm tra Đã vô hiệu hóa & CoKhoaCongHocPhi trên mọi request. |
| **5. Phòng chống lỗ hổng Web OWASP** | Bắt buộc Anti-Forgery Token (CSRF) trên MVC; mã hóa đầu ra chống XSS; Parameterized Queries (JDBC PreparedStatement) chống SQL Injection. |
| **6. Bảo vệ tệp nhạy cảm (Private Storage)** | Ảnh VNeID, thẻ BHYT, biên lai VietQR, chứng chỉ, bài thi lưu tên GUID ngoài public; tải qua /api/v1/files/{guid} kiểm tra quyền (trái phép trả 403). |

## 4.4. Đặc tả 5 Mẫu biểu Xuất bản & Quy tắc Nạp tệp / Import Excel (NFR-02)

**Bảng 4.4. Cấu trúc trường dữ liệu của 5 Mẫu biểu cốt lõi xuất bản từ hệ thống (Đồng bộ Mục 7.15 BRD v2.6)**

| Mã mẫu | Tên mẫu biểu | Nguồn & Định dạng | Các trường dữ liệu bắt buộc & Quy tắc vận hành |
| --- | --- | --- | --- |
| **BM-FIN-01** | **Biên lai điện tử thu học phí, BHYT & BHTN tự nguyện** | Tự động sinh .pdf (OpenPDF, A5 ngang / A4) khi Kế toán gạch nợ | Tiêu đề trường, Số biên lai duy nhất theo năm, Ngày giờ thu (UTC+07); Thông tin SV; Bảng chi tiết khoản thu (Học phí TC, BHYT bắt buộc, BHTN tự nguyện [nếu ĐK], Miễn giảm, Khấu trừ kỳ trước, Phải thu, Thực thu, Còn nợ); MaThamChieuQR, MaGDNganHang UNIQUE, Tên Kế toán, QR xác thực toàn vẹn. Cấm xóa cứng. |
| **BM-EXAM-01** | **Danh sách phòng thi & Quy định Bản cam kết giấy** | Danh sách thi: xuất .pdf/.xlsx; Bản cam kết: mẫu giấy in sẵn tại phòng thi | Quốc hiệu, Môn thi, Mã LHP, Ngày/Ca/Phòng thi; Bảng thí sinh: STT, SBD, MSSV, Họ tên, Ngày sinh, Lớp, Cột 'CẦN LÀM BẢN CAM KẾT HỌC PHÍ' (in đậm nếu Còn nợ > 0đ), Cột Điểm, Chữ ký SV & 2 CBCT. Hệ thống KHÔNG tạo form/lưu Bản cam kết giấy. |
| **BM-GRAD-01** | **Tờ trình thẩm định & Quyết định cấp Trường** | Danh sách đính kèm: xuất .xlsx/.pdf; Văn bản QĐ: đăng .pdf lên Thông báo | Áp dụng cho 4 QĐ: Công nhận TN, Cấp chứng chỉ nội bộ, Học bổng, Xử lý học vụ. Gồm Số QĐ, Ngày ban hành, Căn cứ (kèm ngưỡng niên khóa), Danh sách SV kèm chỉ số (TC tích lũy, CPA, Xếp loại / Lý do), Chữ ký TP.ĐT & BGH. |
| **BM-EXAM-02** | **Danh sách Túi bài thi dọc phách & Mẫu chấm phách** | Bản gốc (Mật) lưu P.ĐT; Mẫu .xlsx ẩn danh giao GV chấm thi | Bản mật P.ĐT chứa ánh xạ STT – SBD – MSSV – Họ tên – Số phách. Bản giao GV chấm thi (BR-13) gồm đúng 5 cột: STT, Mã túi, Số phách, Điểm thi (0.0–10.0) / Vắng thi, Ghi chú — tuyệt đối không có MSSV/Họ tên. |
| **BM-CTSV-01** | **Phiếu đánh giá Điểm rèn luyện 5 tiêu chí** | Trực tuyến trên Web/Mobile & xuất tổng hợp .xlsx/.pdf theo Lớp HC | 5 mục cố định (Tổng 100đ): M1 Học tập (0–20đ), M2 Nội quy (0–25đ, trừ tự động SHCD/SK/Cư trú), M3 Hoạt động CT-XH (0–20đ), M4 Công dân (0–25đ), M5 Cán bộ/Thành tích (0–10đ); 3 cột điểm song song C1–C2–C3 & Xếp loại 6 mức. |

**Bảng 4.5. Quy định định dạng, giới hạn dung lượng/số dòng cho 13 loại tệp tải lên & Import Excel (NFR-02)**

| STT | Loại tệp | Tác nhân | Định dạng (Magic Bytes) | Giới hạn tối đa | Quy tắc lưu trữ & xử lý |
| --- | --- | --- | --- | --- | --- |
| **1** | **Thông báo PDF** | CV.PĐT, GVK | .pdf (%PDF-) | <= 10MB | Lưu GUID; hiển thị Built-in PDF Viewer. |
| **2** | **Đề cương môn học** | Giáo vụ Khoa | .pdf (%PDF-) | <= 10MB | Gắn với MON_HOC.FileDeCuongPDF. |
| **3** | **Ảnh thẻ sinh viên** | Chuyên viên P.ĐT | .jpg / .png | <= 2MB | Lưu GUID; hiển thị trên Hồ sơ SV chỉ đọc. |
| **4** | **Ảnh biên lai VietQR** | Sinh viên | .jpg / .png | <= 5MB | Private Storage; kiểm tra quyền khi KT/SV xem. |
| **5** | **Minh chứng chứng chỉ QT** | Sinh viên | .jpg / .png / .pdf | <= 5MB | Private Storage; phục vụ hậu kiểm P.ĐT. |
| **6** | **Ảnh thẻ BHYT địa phương** | Sinh viên | .jpg / .png | <= 5MB | Private Storage; CTSV xem duyệt miễn thu. |
| **7** | **Ảnh minh chứng cư trú (VNeID)** | Sinh viên | .jpg / .png | <= 5MB | Private Storage; bảo mật cao chống truy cập chéo. |
| **8** | **Ảnh bài thi minh chứng sửa điểm** | GV, CV.PĐT | .jpg / .png / .pdf | <= 5MB/tệp, tối đa 5 tệp | Private Storage; gắn TO_TRINH_PHE_DUYET. |
| **9** | **Excel hồ sơ Tân sinh viên** | Chuyên viên P.ĐT | .xlsx (OOXML) | <= 10MB, <= 5.000 dòng | Partial Commit + xuất BaoCaoDongLoi.xlsx (check VAL-17). |
| **10** | **Excel danh mục GV / CBNV** | CV.PĐT / IT | .xlsx (OOXML) | <= 5MB, <= 1.000 dòng | Partial Commit; kiểm tra trùng mã & Email trường. |
| **11** | **Excel KQ Tuần SHCD, Khám SK** | Phòng CTSV | .xlsx (OOXML) | <= 10MB, <= 5.000 dòng | Partial Commit; tự tính điểm trừ Mục 2 ĐRL. |
| **12** | **Excel SV tham gia hoạt động** | Phòng CTSV | .xlsx (OOXML) | <= 5MB, <= 2.000 dòng | Chặn trùng PK(MaHoatDong, MaSV) theo BR-19. |
| **13** | **Excel Migration dữ liệu Go-live** | CV.PĐT, CTSV, KT | .xlsx (OOXML) | <= 20MB, <= 20.000 dòng | Chỉ mở giai đoạn Cut-over (FR-PDT-05); IT khóa sau nghiệm thu. |

| **Quy tắc chung xử lý Import Excel (Partial Commit & Chấm túi phách):**<br>Mọi màn hình Import Excel đều có nút 'Tải tệp biểu mẫu chuẩn (.xlsx)'. Khi nạp định kỳ (SV, GV, CBNV, SHCD, Hoạt động, Migration), áp dụng Partial Commit: dòng hợp lệ lưu CSDL, dòng lỗi xuất tự động thành BaoCaoDongLoi.xlsx. Riêng nhập điểm Túi bài thi dọc phách (UC-35) bắt buộc 100% số phách trong túi hợp lệ mới được bấm Khóa điểm túi phách. |
| --- |

# CHƯƠNG 5. YÊU CẦU DỮ LIỆU & CHUYỂN ĐỔI GO-LIVE

## 5.1. Mô hình Dữ liệu tổng thể ERD v7.1 (37 Bảng – 62 Khóa ngoại – Chuẩn 3NF)

Cơ sở dữ liệu hệ thống triển khai tập trung trên Microsoft SQL Server gồm 37 bảng chuẩn hóa 3NF với đầy đủ 62 ràng buộc khóa ngoại (hiển thị 100% trên sơ đồ ERD v7.1, không ẩn đường nối). Phiên bản ERD v7.1 cập nhật đồng bộ theo BRD v2.6 và FRS v1.2 Final gồm 05 điểm nâng cấp chính: (1) Gỡ 02 khóa ngoại từ NAM_HOC_HOC_KY sang KHOA_LUAN_TOT_NGHIEP và HO_SO_XET_TOT_NGHIEP (64 FK -> 62 FK) để tách Đợt Khóa luận (mặc định Tháng 5 & Tháng 11, mở rộng linh hoạt DotSo 1..12) và Đợt Xét Tốt nghiệp hoàn toàn độc lập với Học kỳ; (2) Bổ sung 05 cột ngưỡng Tiền TN & Tốt nghiệp động trên CHUONG_TRINH_KHUNG và cột NienKhoaApDung trên DANH_MUC_CHUNG_CHI theo từng Niên khóa; (3) Cho phép DANG_KY_KHOA_LUAN.MaDK_KQHT [NULL, UQ] kèm DiemChu/DiemHe4 và lưu chụp NguongApDungJSON trên HO_SO_XET_TOT_NGHIEP; (4) Bổ sung 02 cột ánh xạ KHOA.MaSoKhoa (CHAR(1) UNIQUE) và NGANH.KyHieuBacHe (VARCHAR(4)) hỗ trợ kiểm tra quy chuẩn mã SV DH523xxxxx (VAL-17); (5) Tách PhiBHTN_TuNguyen trên NAM_HOC_HOC_KY, bổ sung CoDangKyBHTN BIT DEFAULT 0 trên CONG_NO_HOC_KY (BHTN tự nguyện) và nới ràng buộc CHECK (DotSo BETWEEN 1 AND 12) trên KHOA_LUAN_TOT_NGHIEP (mở rộng linh hoạt từ mặc định 2 đợt T5 & T11).

***Hình 5.1.*** *Sơ đồ Thực thể Kết hợp ERD v7.1 Toàn hệ thống (37 Bảng – 62 Khóa ngoại – Chuẩn 3NF)*

## 5.2. Kiến trúc CSDL 37 Bảng theo 6 Nhóm & Giải trình Thiết kế trọng yếu

**Bảng 5.1. Phân bổ 37 bảng CSDL chuẩn 3NF theo 6 nhóm nghiệp vụ (ERD v7.1 – 62 Khóa ngoại)**

| Nhóm | Tên phân nhóm nghiệp vụ | Số bảng | Danh sách bảng thuộc nhóm |
| --- | --- | --- | --- |
| **1A** | **Phân quyền RBAC Động** | 4 | VAI_TRO, QUYEN_HAN, VAI_TRO_QUYEN_HAN, TAI_KHOAN_VAI_TRO |
| **1B** | **Định danh, Thông báo & Kiểm toán** | 4 | TAI_KHOAN, CAN_BO_NHAN_VIEN, THONG_BAO, AUDIT_LOG |
| **2** | **Danh mục Đào tạo nền & Hồ sơ Học vụ** | 9 | KHOA, NGANH, CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG, MON_HOC, DANH_MUC_CHUNG_CHI, GIANG_VIEN, LOP_HANH_CHINH, SINH_VIEN |
| **3** | **Học kỳ, Lớp học phần, ĐK & Điểm danh** | 6 | NAM_HOC_HOC_KY, PHONG_HOC, LOP_HOC_PHAN, PHIEU_DAY_BU, DANG_KY_VA_KET_QUA_HOC_TAP, BUOI_DIEM_DANH |
| **4** | **Khảo thí Dọc phách, Phúc khảo & Tờ trình** | 4 | TUI_BAI_THI, BAI_THI_PHACH, DON_PHUC_KHAO, TO_TRINH_PHE_DUYET |
| **5** | **Tài chính, Đối soát VietQR & Hoàn phí** | 3 | CONG_NO_HOC_KY, GIAO_DICH_VIETQR, PHIEU_HOAN_PHI |
| **6** | **CTSV, ĐRL, Chứng chỉ, Khóa luận & TN** | 7 | PHIEU_DIEM_REN_LUYEN, HOAT_DONG_CTSV, THAM_GIA_HOAT_DONG, CHUNG_CHI_SINH_VIEN, HO_SO_XET_TOT_NGHIEP, KHOA_LUAN_TOT_NGHIEP, DANG_KY_KHOA_LUAN |
| **TỔNG** | **Toàn bộ hệ thống (Chuẩn 3NF – ERD v7.1)** | **37** | **62 ràng buộc Khóa ngoại (100% hiển thị trên ERD v7.1 – giảm 2 FK do tách Khóa luận & Xét TN khỏi Học kỳ).** |

**Bảng 5.2. Danh mục tóm tắt 37 bảng CSDL, Khóa chính và Vai trò nghiệp vụ (Đồng bộ ERD v7.1 – 62 FK)**

| STT | Nhóm | Tên bảng (SQL Server) | Khóa chính (PK) | Vai trò nghiệp vụ & Ràng buộc trọng yếu |
| --- | --- | --- | --- | --- |
| **1** | 1A | **VAI_TRO** | MaRole (VARCHAR) | Danh mục vai trò chuẩn hóa & mở rộng động; xóa mềm BR-22. |
| **2** | 1A | **QUYEN_HAN** | MaQuyen (VARCHAR) | Danh mục 68 mã quyền nguyên tử gắn trực tiếp với từng endpoint API. |
| **3** | 1A | **VAI_TRO_QUYEN_HAN** | (MaRole, MaQuyen) | Bảng tách N:N phân quyền động giữa Vai trò và Quyền hạn. |
| **4** | 1A | **TAI_KHOAN_VAI_TRO** | (MaTaiKhoan, MaRole) | Bảng tách N:N hỗ trợ 1 tài khoản kiêm nhiệm đồng thời nhiều vai trò. |
| **5** | 1B | **TAI_KHOAN** | MaTaiKhoan (VARCHAR) | Định danh tập trung, BCrypt, OTP (10p, <=5 sai), CoKhoaCongHocPhi. |
| **6** | 1B | **CAN_BO_NHAN_VIEN** | MaCBNV (PK,FK 1:1) | Hồ sơ tối thiểu CBNV phòng ban & Giáo vụ Khoa (MaKhoa NULLABLE). |
| **7** | 1B | **THONG_BAO** | MaThongBao (INT) | Thông báo PDF 2 cấp (FilePDF_GUID, Ghim tin, Ẩn xóa mềm). |
| **8** | 1B | **AUDIT_LOG** | MaLog (BIGINT) | Nhật ký kiểm toán bất biến Append-only lưu JSON cũ/mới & UTC+07. |
| **9** | 2 | **KHOA** | MaKhoa (VARCHAR) | Danh mục Khoa chuyên môn; bổ sung MaSoKhoa CHAR(1) [UNIQUE] đối chiếu VAL-17. |
| **10** | 2 | **NGANH** | MaNganh (VARCHAR) | Danh mục Ngành, bậc/hệ, KyHieuBacHe VARCHAR(4) (DH/CD/LT – VAL-17) & thời gian tối đa. |
| **11** | 2 | **CHUONG_TRINH_KHUNG** | MaCTK (VARCHAR) | Phiên bản CT Khung gắn Niên khóa (BR-24) + 5 cột ngưỡng TN động (TyLeTinChiTienTN, SoTinChiNoToiDaTienTN, CPA_ToiThieuTienTN, CPA_ToiThieuTN, SoNgayCTXH_ToiThieu). |
| **12** | 2 | **CT_CHUONG_TRINH_KHUNG** | (MaCTK, MaMonHoc) | Tách N:N giữa CTK và Môn học; cờ tiên quyết KL & môn thay thế TN. |
| **13** | 2 | **MON_HOC** | MaMonHoc (VARCHAR) | Học phần, số TC, tiết LT/TH, hệ số HP, tỷ trọng QT-GK-CK (=100%), PDF. |
| **14** | 2 | **DANH_MUC_CHUNG_CHI** | MaLoaiCC (VARCHAR) | Chuẩn đầu ra chứng chỉ theo MaNganh & NienKhoaApDung (Quốc tế / Nội bộ, bắt buộc). |
| **15** | 2 | **GIANG_VIEN** | MaGV (PK,FK 1:1) | Danh mục GV đồng bộ từ Nhân sự, Học vị tính thù lao, Trạng thái GV. |
| **16** | 2 | **LOP_HANH_CHINH** | MaLopHC (VARCHAR) | Lớp sinh hoạt theo niên khóa & phân công MaCVHT theo ngày hiệu lực. |
| **17** | 2 | **SINH_VIEN** | MaSV (PK,FK 1:1) | Hồ sơ gốc SV (Read-only, CHECK MaSV VAL-17), CPA, TC tích lũy, CTXH, CoCanhBaoKyTruoc, 6 TT. |
| **18** | 3 | **NAM_HOC_HOC_KY** | MaHocKy (VARCHAR) | Học kỳ Chính/Hè, NgayBD_KT, MocDKHP_DRL_JSON, Hạn HP, DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON. |
| **19** | 3 | **PHONG_HOC** | MaPhong (VARCHAR) | Danh mục phòng lý thuyết/thực hành kèm SucChuaToiDa (BR-07). |
| **20** | 3 | **LOP_HOC_PHAN** | MaLHP (VARCHAR) | Lớp mở trong kỳ, TKB, sĩ số min/max/hiện tại, ROWVERSION (BR-06), 8 TT. |
| **21** | 3 | **PHIEU_DAY_BU** | MaPhieuDayBu (INT) | Phiếu báo nghỉ – dạy bù gắn trực tiếp MaGV dạy & MaPhongBu. |
| **22** | 3 | **DANG_KY_VA_KET_QUA_HOC_TAP** | MaDK_KQHT (BIGINT) | Bảng trung tâm: UQ(MaSV, MaLHP), Mới/Lại/CT, Chuyên cần, Cấm thi/Cam kết, Bảng điểm. |
| **23** | 3 | **BUOI_DIEM_DANH** | MaDiemDanh (BIGINT) | Điểm danh từng buổi nối chuẩn 3NF qua MaDK_KQHT, khóa buổi cuối. |
| **24** | 4 | **TUI_BAI_THI** | MaTuiBaiThi (VARCHAR) | Túi bài thi theo LHP/phòng/ca thi, MaGVCham (BR-13) và 5 trạng thái. |
| **25** | 4 | **BAI_THI_PHACH** | MaBaiThiPhach (BIGINT) | Ánh xạ mật SBD, SoPhachAnDanh [UNIQUE] & DiemThiPhach (1:0..1 KQHT). |
| **26** | 4 | **DON_PHUC_KHAO** | MaDonPK (INT) | Đơn phúc khảo (UQ MaDK_KQHT, <=7 ngày, DiemCu/DiemMoi, 3 TT). |
| **27** | 4 | **TO_TRINH_PHE_DUYET** | MaToTrinh (INT) | Hợp nhất tờ trình duyệt 1–2 cấp BKN (NguoiDuyet_TPDT & BGH NULLABLE) và hỗ trợ luồng yêu cầu kích hoạt tài khoản YEU_CAU_CAP_TK (P.ĐT → IT). |
| **28** | 5 | **CONG_NO_HOC_KY** | MaCongNo (BIGINT) | Công nợ học kỳ UQ(MaSV, MaHK), HocPhiTC, PhiBHYT (bắt buộc trừ diện miễn), CoDangKyBHTN BIT DEFAULT 0 & PhiBHTN (tự nguyện), TienMienGiam, KhauTruKyTruoc, FileBienLaiPDF. |
| **29** | 5 | **GIAO_DICH_VIETQR** | MaGiaoDichQR (BIGINT) | Giao dịch VietQR: MaThamChieuQR & MaGDNganHang [UNIQUE], CreatedAt, CoQuaHan24h. |
| **30** | 5 | **PHIEU_HOAN_PHI** | MaPhieuHoan (INT) | Phiếu hoàn phí / khấu trừ kỳ sau phát sinh khi hủy LHP sau chốt sổ. |
| **31** | 6 | **PHIEU_DIEM_REN_LUYEN** | MaPhieuDRL (BIGINT) | Phiếu ĐRL UQ(MaSV, MaHK): sàn 70đ, SHCD/SK/Cư trú/VNeID, C1–C2–C3 & Thẻ BHYT. |
| **32** | 6 | **HOAT_DONG_CTSV** | MaHoatDong (VARCHAR) | Hoạt động phong trào/tình nguyện theo kỳ, định mức điểm M3 & ngày CTXH. |
| **33** | 6 | **THAM_GIA_HOAT_DONG** | (MaHoatDong, MaSV) | Tách N:N & chống cộng trùng điểm ĐRL/ngày CTXH (BR-19). |
| **34** | 6 | **CHUNG_CHI_SINH_VIEN** | MaCC_SV (INT) | Chứng chỉ SV nộp hậu kiểm hoặc Trường cấp nội bộ (FileScan <=5MB, 4 TT). |
| **35** | 6 | **HO_SO_XET_TOT_NGHIEP** | MaHoSoTN (INT) | Độc lập Học kỳ (gỡ FK MaHocKy): NamXetTN, MaDotXetTN [UQ(MaSV)], NgayChayXet, NguongApDungJSON, 4 cờ ĐK (BR-21), Xếp loại & Số hiệu bằng. |
| **36** | 6 | **KHOA_LUAN_TOT_NGHIEP** | MaKhoaLuan (INT) | Độc lập Học kỳ (gỡ FK MaHocKy): NamToChuc, DotSo TINYINT CHECK (DotSo BETWEEN 1 AND 12) (UQ(Nam, DotSo), mặc định 1: T5 '05-01', 2: T11 '11-01', cho phép mở đợt bổ sung), các mốc ngày & 4 trạng thái. |
| **37** | 6 | **DANG_KY_KHOA_LUAN** | (MaKhoaLuan, MaSV) | Tách N:N độc lập học kỳ: MaDK_KQHT [NULL, UQ], đề tài, GVHD/GVPB/HĐ, CoChoPhepBaoVe, 3 đầu điểm, DiemTongKetKL, DiemChu & DiemHe4. |

### Tóm tắt 5 Quyết định Thiết kế CSDL cốt lõi (Đồng bộ ERD v7.1)

- **1. Kiến trúc RBAC động 4 bảng & Chiến lược INT vs BIGINT:** Tách VAI_TRO, QUYEN_HAN (68 MaQuyen), VAI_TRO_QUYEN_HAN và TAI_KHOAN_VAI_TRO hỗ trợ kiêm nhiệm và mở rộng vai trò không sửa code. Dùng BIGINT IDENTITY cho 7 bảng giao dịch khối lượng lớn và INT IDENTITY cho các bảng quy mô vừa.
- **2. Hợp nhất bảng trung tâm DANG_KY_VA_KET_QUA_HOC_TAP & Quy chuẩn mã SV (VAL-17):** Hợp nhất đăng ký – chuyên cần – điểm số theo cặp UNIQUE(MaSV, MaLHP) triệt tiêu quan hệ 1:1 dư thừa. Bổ sung KHOA.MaSoKhoa và NGANH.KyHieuBacHe kết hợp CHECK nội bảng trên SINH_VIEN.MaSV để đối chiếu mã DH523xxxxx lúc INSERT mà vẫn cho phép UPDATE lớp khi bảo lưu/chuyển ngành.
- **3. Chuẩn 3NF cho BUOI_DIEM_DANH vs Giữ MaGV trên PHIEU_DAY_BU:** BUOI_DIEM_DANH chỉ nối qua MaDK_KQHT (tránh phụ thuộc bắc cầu). Riêng PHIEU_DAY_BU giữ khóa ngoại trực tiếp tới GIANG_VIEN để lưu vết chính xác giảng viên thực dạy bù phục vụ quyết toán thù lao.
- **4. Tách HO_SO_XET_TOT_NGHIEP khỏi NAM_HOC_HOC_KY (-1 FK) & Động hóa ngưỡng theo Niên khóa:** Gỡ FK MaHocKy khỏi HO_SO_XET_TOT_NGHIEP, thay bằng NamXetTN, MaDotXetTN (UNIQUE với MaSV), NgayChayXet và NguongApDungJSON. Toàn bộ 5 ngưỡng Tiền TN & Tốt nghiệp được cấu hình động trên CHUONG_TRINH_KHUNG và chuẩn chứng chỉ gắn NienKhoaApDung trên DANH_MUC_CHUNG_CHI (giữ nguyên đúng 37 bảng chuẩn 3NF).
- **5. Tách KHOA_LUAN_TOT_NGHIEP khỏi NAM_HOC_HOC_KY (-1 FK) & Chuẩn hóa N:N:** Gỡ FK MaHocKy khỏi KHOA_LUAN_TOT_NGHIEP để vận hành mặc định 02 đợt định kỳ hằng năm (Tháng 5 '05-01' & Tháng 11 '11-01') và hỗ trợ mở rộng linh hoạt CHECK (DotSo BETWEEN 1 AND 12) không cần sửa mã nguồn. Trên bảng tách N:N DANG_KY_KHOA_LUAN, MaDK_KQHT chuyển sang NULLABLE [UNIQUE] và lưu trực tiếp DiemTongKetKL, DiemChu, DiemHe4 để tính CPA/Tín chỉ tích lũy độc lập học kỳ. TO_TRINH_PHE_DUYET hợp nhất mọi luồng phê duyệt bất kiêm nhiệm 1–2 cấp.

## 5.3. Yêu cầu Chuyển đổi & Nạp dữ liệu lịch sử 6 bước trước Go-live (FR-PDT-05, BR-25)

Công cụ Migration (UC-07 / MIG-01) tuân thủ trình tự khóa ngoại 6 bước dưới đây trong giai đoạn Cut-over trước khi IT bấm khóa vĩnh viễn:

**Bảng 5.3. Quy trình chuyển đổi và nghiệm thu dữ liệu lịch sử 6 bước trước Go-live (BR-25)**

| Bước | Nhóm dữ liệu lịch sử nạp | Đơn vị phụ trách | Yêu cầu kỹ thuật, Ràng buộc khóa ngoại & Nghiệm thu |
| --- | --- | --- | --- |
| **Bước 1** | **Danh mục nền & Các phiên bản CT Khung (+Ngưỡng TN)** | Chuyên viên P.ĐT | Nạp Khoa (kèm MaSoKhoa), Ngành (kèm KyHieuBacHe), Lớp HC, Phòng học, Học kỳ, DM Chứng chỉ theo Niên khóa và đầy đủ phiên bản CT Khung kèm 5 ngưỡng TN của mọi khóa đang học. |
| **Bước 2** | **Hồ sơ Sinh viên các khóa đang học** | Chuyên viên P.ĐT | Nạp hồ sơ SV (<= 5.000 dòng/lần) kèm MaCTK đúng khóa, TrangThaiHocVu hiện hành, SoLanCanhBaoLuyKe và CoCanhBaoKyTruoc. |
| **Bước 3** | **Điểm tổng kết lịch sử các môn đã học** | Chuyên viên P.ĐT | Nạp bảng Kết quả học phần lịch sử (<= 20.000 dòng/lần, không nạp điểm danh/túi phách cũ). Chạy hàm Recalculate GPA/CPA & Tín chỉ tích lũy đối soát khớp 100% phần mềm cũ. |
| **Bước 4** | **Số dư Ngày CTXH & Lịch sử ĐRL** | Phòng CTSV | Nạp Excel chốt Tổng số ngày CTXH tích lũy tính đến kỳ trước (đầu kỳ) và Điểm rèn luyện tổng kết các học kỳ trước. |
| **Bước 5** | **Chứng chỉ chuẩn đầu ra đã đạt** | Chuyên viên P.ĐT | Nạp danh sách chứng chỉ quốc tế & nội bộ sinh viên các khóa đang học đã hoàn thành trước Go-live (gán Hợp lệ / Đã cấp phát). |
| **Bước 6** | **Số dư công nợ / Khấu trừ kỳ trước & Khóa** | Phòng Kế toán -> TP.ĐT, CTSV -> IT | Kế toán nạp số dư khấu trừ / công nợ tồn đọng kỳ trước. Ba đơn vị ký biên bản nghiệm thu khớp 100% số liệu -> Quản trị viên IT bấm khóa công cụ Migration (ghi AUDIT_LOG). |

# CHƯƠNG 6. YÊU CẦU PHI CHỨC NĂNG & KHUNG NGHIỆM THU

## 6.1. Chỉ số định lượng Quy mô, Hiệu năng (P95) & Độ khả dụng (NFR-05, NFR-07)

**Bảng 6.1. Bộ chỉ số định lượng hiệu năng, tải đồng thời, SLA và khôi phục thảm họa (Benchmark SRS)**

| Nhóm chỉ số kỹ thuật | Thông số định lượng bắt buộc (Pass/Fail Benchmark) | Căn cứ nghiệp vụ & Thiết kế đáp ứng |
| --- | --- | --- |
| **1. Quy mô Dữ liệu & Người dùng** | 15.000–20.000 SV Active (~30.000 hồ sơ cựu SV lưu trữ); 600–800 GV; 100–150 CBNV; 800–1.200 LHP/học kỳ chính. | Căn cứ giới hạn nạp Excel <= 5.000 dòng (tân SV/SHCD), <= 1.000 dòng (GV/CBNV) và đánh chỉ mục SQL Server. |
| **2. Tải đồng thời (CCU & RPS)** | Ngày thường: 300–500 CCU. Giờ cao điểm ĐKHP: 2.000–3.000 CCU (chia khung giờ theo khóa), tương đương 300–500 requests/giây (RPS). | Tách tĩnh Web HTML/JS cho SV/GV; kiểm thử chịu tải JMeter/k6 đảm bảo 0 Deadlock và 0 vượt sĩ số. |
| **3. Thời gian phản hồi P95** | Tra cứu TKB/Bảng điểm/Thông báo PDF: < 1.5s. Đăng ký/Hủy LHP (RowVersion): < 2.0s (cao điểm < 3.0s). Batch Xét học vụ/Tốt nghiệp 5.000 SV: < 60s. | Đo ở phân vị thứ 95 (P95) làm tiêu chí Pass/Fail khi chạy kiểm thử hiệu năng (AC-26). |
| **4. Độ khả dụng (Availability SLA)** | Học kỳ thông thường: >= 99.5% (bảo trì 00:00–04:00 UTC+07). Ngày mở cổng ĐKHP & công bố điểm: >= 99.9% (cấm bảo trì 06:00–22:00). | Đảm bảo vận hành liên tục trên cả Mobile và Desktop trong các giai đoạn học vụ trọng điểm. |
| **5. Khôi phục Thảm họa (RPO / RTO)** | RPO <= 15 phút (Full Backup 01:00 hằng ngày + Transaction Log Backup mỗi 15 phút + Snapshot trước giờ mở/chốt ĐKHP & ghép phách). RTO <= 2 giờ. | Đảm bảo mất dữ liệu tối đa <= 15 phút giao dịch và khôi phục hoạt động trong <= 2 giờ khi sự cố hạ tầng. |

## 6.2. Toàn vẹn Dữ liệu, Kiểm soát Đồng thời & Kiểm toán (NFR-04, NFR-06)

- **Mức cô lập giao dịch SQL Server (NFR-04):** Cấu hình READ COMMITTED kết hợp READ_COMMITTED_SNAPSHOT ON (RCSI) triệt tiêu khóa chặn đọc và Deadlock trong mùa cao điểm ĐKHP.
- **Khóa lạc quan & Ràng buộc duy nhất:** Cột ROWVERSION trên LOP_HOC_PHAN (BR-06); UNIQUE trên MaGDNganHang, SoPhachAnDanh, (MaSV, MaLHP), (MaSV, MaHocKy), MaDK_KQHT trên DON_PHUC_KHAO, (MaHoatDong, MaSV), (NamToChuc, DotSo) trên KHOA_LUAN_TOT_NGHIEP và (MaSV, MaDotXetTN) trên HO_SO_XET_TOT_NGHIEP.
- **Cấm xóa cứng & Nhật ký kiểm toán bất biến (BR-22, NFR-06):** Thu hồi quyền DELETE vật lý; bảng AUDIT_LOG vận hành Append-only lưu đủ NguoiThucHien, NguoiPheDuyet, DuLieuCu, DuLieuMoi, LyDo và ThoiGian (UTC+07:00).

## 6.3. Sao lưu, Khôi phục Thảm họa & Khả năng Bảo trì (NFR-07, NFR-08)

- **Chiến lược Sao lưu đạt RPO <= 15 phút & RTO <= 2 giờ (NFR-07):** Full Backup 01:00 hằng ngày + Transaction Log Backup mỗi 15 phút (lưu bản sao ngoài máy chủ chính) + Snapshot trước mở/chốt ĐKHP và ghép phách; diễn tập phục hồi định kỳ đạt RTO <= 2 giờ.
- **Kiến trúc tách lớp phục vụ Bảo trì & Unit Test (NFR-08):** Tách biệt Presentation (HTML/JS & MVC BFF), API Controller, Business Service và Repository/JDBC cho phép chạy Automated Unit Test độc lập.

## 6.4. Bộ 26 Tiêu chí Nghiệm thu Nghiệp vụ & Kỹ thuật (UAT Checklist AC-01 – AC-26)

Một phân hệ hoặc Use Case chỉ đạt chuẩn nghiệm thu (Pass UAT) khi vượt qua toàn bộ các kịch bản biên và kịch bản phủ định tương ứng (đồng bộ 100% Mục 7.16 BRD v2.6):

**Bảng 6.2. Bộ 26 Tiêu chí Nghiệm thu Nghiệp vụ & Kỹ thuật (AC-01 – AC-26)**

| Mã AC (BR) | UC liên quan | Điều kiện kiểm thử đầu vào & Kịch bản biên | Kết quả nghiệm thu mong đợi (Expected Result) |
| --- | --- | --- | --- |
| **AC-01 (BR-01)** | UC-01..04 | OTP đúng/sai/quá 10p/sai lần 5; gửi lại <60s hoặc >3 lần/15p; gọi API tự đăng ký/sửa Role; CBNV chuyển Đã nghỉ. | OTP đúng đổi MK thành công; quá 10p/sai lần 5 vô hiệu hóa; vi phạm Rate-Limit bị chặn (429); tự sửa Role trả 403; CBNV nghỉ tự vô hiệu hóa TK. |
| **AC-02 (BR-02)** | UC-08,09,11 | SV gọi API PUT/POST sửa hồ sơ; nạp MaSV sai quy chuẩn VAL-17 lúc INSERT vs chuyển lớp SV bảo lưu lúc UPDATE; sửa tay trạng thái chưa duyệt; người lập tự duyệt. | SV nhận 403; MaSV sai quy chuẩn lúc INSERT xuất BaoCaoDongLoi.xlsx còn UPDATE lớp giữ nguyên MSSV; tự duyệt trả 403; mọi bước duyệt ghi AUDIT_LOG. |
| **AC-03 (BR-03)** | UC-12 | Import Excel GV thiếu Mã GV/Email hoặc sai MaKhoa; nạp trùng Mã GV; chuyển GV sang Ngừng giảng dạy. | Dòng lỗi xuất BaoCaoDongLoi.xlsx; mã trùng cập nhật thông tin cơ bản; GV ngừng dạy không hiện ở DS phân công mới. |
| **AC-04 (BR-04)** | UC-05 | Đổi đuôi .docx/.jpg thành .pdf; tải .pdf đúng 10MB vs 10MB+1B; GVK sửa payload đăng sang Khoa khác/Cấp Trường. | Kiểm tra %PDF- chặn file giả; >10MB bị từ chối; CapThongBao & MaKhoa gán cứng từ phiên đăng nhập. |
| **AC-05 (BR-05)** | UC-23 | Biên sĩ số max-1 vs max; trùng đúng 1 tiết; tổng TC 30/15 vs vượt 1 TC; đăng ký lại môn F, D, C vs B/A. | Đạt 3 ĐK cho ĐK; chặn khi đầy/trùng/vượt trần; tự gắn cờ Học lại (F), Cải thiện (D,C), chặn B/A; không cộng trùng TC tích lũy. |
| **AC-06 (BR-06)** | UC-23 | Giả lập 2 SV bấm Đăng ký cùng mili-giây vào đúng 01 chỗ trống cuối cùng của LHP (59/60). | Đúng 1 SV thành công (200 OK, 60/60); giao dịch thứ 2 phát hiện lệch RowVersion tự rollback và nhận 409 Conflict. |
| **AC-07 (BR-07)** | UC-15,19..21,33 | Xếp phòng/GV trùng Thứ–Tiết–Tuần giữa 2 LHP hoặc dạy bù–coi thi; chọn phòng Sức chứa < Sĩ số tối đa. | Chặn lưu và chỉ rõ mã lớp/ca thi xung đột; cho lưu khi Sức chứa >= Sĩ số tối đa; dạy bù đã duyệt lên TKB & tính thù lao. |
| **AC-08 (BR-08)** | UC-22,24 | Đóng Đợt 1 kiểm tra sĩ số min-1 vs min; CV.ĐT tự duyệt hủy; TP.ĐT duyệt hủy trước chốt / mở đặc thù / hủy sau chốt. | Sĩ số < min vào Chờ duyệt hủy; tự duyệt trả 403; hủy trước chốt giải phóng phòng & mở Đợt 2; hủy sau chốt sinh PHIEU_HOAN_PHI. |
| **AC-09 (BR-09)** | UC-22,25,30 | Sau khi chốt sổ HK1, Kế toán cập nhật đơn giá tín chỉ, phí BHYT, phí BHTN tự nguyện hoặc định mức thù lao cho HK2; kiểm thử SV bật/tắt BHTN tự nguyện (CoDangKyBHTN = 0 vs 1). | Biểu phí HK1 bị khóa sửa/xóa; biểu phí mới của HK2 không làm thay đổi công nợ hay thù lao HK1; BHTN tự nguyện mặc định 0đ và tự khóa thay đổi sau khi SV gửi biên lai Chờ đối soát. |
| **AC-10 (BR-10)** | UC-26 | SV tải ảnh thẻ BHYT địa phương: TH1 CTSV duyệt Hợp lệ; TH2 Từ chối; TH3 thuộc diện miễn thu chính sách. | TH1 & TH3 tự bật CoMienThuBHYT=1 và trừ phí BHYT khỏi Tổng phải thu; TH2 giữ nguyên khoản thu BHYT. |
| **AC-11 (BR-11)** | UC-27,28,30 | SV gửi biên lai VietQR; KT nhập trùng MaGDNganHang; KT xác nhận chuyển thiếu tiền; xử lý Phiếu hoàn phí. | SV gửi ở Chờ đối soát (chưa giảm nợ); trùng MaGD bị chặn UNIQUE; thiếu tiền sang Thanh toán 1 phần; đủ 100% xuất Biên lai PDF. |
| **AC-12 (BR-12)** | UC-31,34 | Điểm danh 01 đi trễ lẻ vs 02 đi trễ; vắng KP đúng 20.0% vs 20.1%; SV còn nợ HP khi chạy xét ĐK dự thi. | 02 trễ = 01 vắng KP (01 lẻ không cộng); <=20% được thi, >20% Cấm thi; nợ HP KHÔNG cấm thi mà gắn cờ 'Cần làm bản cam kết'. |
| **AC-13 (BR-13)** | UC-34,35 | GV A gọi API chấm túi phách giao cho GV B; kiểm tra UI, Excel xuất ra và JSON API màn hình chấm phách. | GV không được giao túi nhận 403; UI, Excel và JSON chỉ có Số phách, tuyệt đối không có MSSV và Họ tên. |
| **AC-14 (BR-14)** | UC-16,32,36,42 | Kiểm tra làm tròn 4.95, 4.84, 4.80, 4.90; mốc biên 8.5, 7.0, 5.5, 4.0; lưu tỷ trọng != 100%; tính CPA có môn học lại & Khóa luận. | 4.95->5.0; 4.84->4.8; 4.80/4.90 giữ nguyên; quy đổi đúng A/B/C/D/F; chặn tỷ trọng !=100%; CPA lấy điểm cao nhất của môn. |
| **AC-15 (BR-15)** | UC-37 | GV sửa điểm trực tiếp sau khóa sổ; người lập tờ trình tự duyệt; TP.ĐT (khác người lập) phê duyệt sửa điểm. | Sửa trực tiếp & tự duyệt bị chặn (403); TP.ĐT duyệt cập nhật điểm, tính lại CPA và ghi đầy đủ vào AUDIT_LOG. |
| **AC-16 (BR-16)** | UC-37 | SV gửi đơn phúc khảo lần 2 cùng môn; gửi ngày thứ 7 vs ngày thứ 8; Khoa chấm giữ nguyên điểm vs đổi điểm. | Chặn lần 2 & chặn từ ngày thứ 8; kết quả Giữ nguyên hoặc Đã điều chỉnh (sau duyệt TP.ĐT) hiển thị ngay trên cổng SV. |
| **AC-17 (BR-17)** | UC-38,39 | SV vi phạm cả SHCD (-10), Khám SK (-5), Cư trú (-10); SV không tự chấm quá hạn C1; SV đóng học phí/BHYT trễ. | M2 trừ đúng 25đ; quá hạn C1 tự chuyển CVHT với 70-M2+M3 (0–100); đóng trễ HP/BHYT không bị tự động trừ điểm. |
| **AC-18 (BR-18)** | UC-14,39 | CTSV chốt vượt cấp khi CVHT chưa duyệt; CVHT bấm Trả về; đổi CVHT khi đang có phiếu Chờ duyệt; biên 35/50/65/80/90. | Chặn duyệt nhảy cóc; Trả về quay lại SV đang chấm; đổi CVHT tự chuyển phiếu sang CVHT mới; xếp loại chính xác 6 mức. |
| **AC-19 (BR-19)** | UC-38 | CTSV import Excel sự kiện có dòng trùng (MaHoatDong, MaSV); SV tham gia nhiều hoạt động tổng cộng > 20đ. | Dòng trùng bị bỏ qua không cộng nhân đôi; điểm cộng M3 dừng trần 20đ, còn ngày CTXH cộng dồn đầy đủ toàn khóa. |
| **AC-20 (BR-20)** | UC-10,41,42 | Biên GPA/CPA cảnh báo & học bổng (kỳ Chính); chạy Tiền TN độc lập HK cho 02 niên khóa có ngưỡng CTK khác nhau; gán Khóa luận đợt T5/T11 khi chưa đạt Tiền TN. | Phân loại đúng mọi mốc biên; Tiền TN đọc đúng ngưỡng riêng từng niên khóa & chạy độc lập HK; chặn giao Khóa luận nếu chưa đạt Tiền TN; Tiền TN & CBHV hiệu lực ngay sau TP.ĐT, HB & Thôi học trình BGH. |
| **AC-21 (BR-21)** | UC-40,42,43 | Nhập điểm HĐ Khóa luận đợt T5/T11 khi GVHD chưa duyệt BV; chạy Đợt xét TN độc lập HK cho SV thuộc 02 niên khóa có ngưỡng CPA/CTXH/Chứng chỉ khác nhau (thiếu 1/4 vs đủ 4/4 ĐK). | Chặn nhập điểm HĐ nếu chưa duyệt BV (Không được BV nhận 0.0/F, ĐK lại đợt T5/T11 sau); xét TN đối chiếu đúng ngưỡng CTK & Chứng chỉ theo niên khóa SV và lưu NguongApDungJSON; thiếu >=1 ĐK lưu LyDoChuaDat; đủ 4 ĐK qua TP.ĐT -> Đủ ĐK TN, BGH -> Đã TN (đóng băng). |
| **AC-22 (BR-22)** | Toàn bộ UC | Thử hủy môn, ẩn thông báo, ngừng dạy, hủy LHP hoặc thực thi DELETE vật lý trên các bảng giao dịch/điểm số. | Không có bản ghi nào bị xóa vật lý; toàn bộ chuyển trạng thái tương ứng và bảo toàn 100% toàn vẹn khóa ngoại. |
| **AC-23 (BR-23)** | UC-01,27..29,34 | SV nộp VietQR 23:59:00 vs 00:01:00; quét 00:00:00; KT xử lý 23h59 vs 24h01 LV; KT từ chối sau hạn; SV làm cam kết vào cổng. | Nộp <=23:59:59 đang chờ không bị khóa; từ chối sau hạn bật khóa ngay; quá 24h LV gắn nhãn quá hạn; SV làm cam kết vẫn dọc/ghép phách nhưng không xem điểm/ĐKHP kỳ sau. |
| **AC-24 (BR-24)** | UC-17,18 | Thử sửa trực tiếp phiên bản CTK / ngưỡng TN đang chạy giữa năm; nhân bản tạo phiên bản CTK + 5 ngưỡng TN + DM Chứng chỉ mới cho khóa tuyển sinh mới. | Chặn sửa phiên bản đang chạy; bản mới chỉ gắn Niên khóa mới; SV khóa cũ luôn tra cứu, xét Tiền TN & xét Tốt nghiệp theo đúng bộ quy chuẩn khóa mình. |
| **AC-25 (BR-25)** | UC-07 | Chạy Migration 6 bước cho SV năm 2, 3, 4; chạy Recalculate CPA & TC tích lũy; thử gọi lại công cụ sau khi IT khóa. | Nạp đúng thứ tự FK; CPA & TC tính lại khớp 100% phần mềm cũ; sau khi IT khóa mọi thao tác nạp đè bị chặn và ghi AUDIT_LOG. |
| **AC-26 (NFR 1–8)** | Toàn bộ NFR | >10 login sai/p/IP; Idle >30p/60p; gọi URL tệp nhạy cảm trái phép; Excel 5 đúng + 2 lỗi; JMeter 2k–3k CCU; diễn tập Backup. | IP bị chặn 60s (không khóa TK); hết phiên ép login lại; tệp nhạy cảm trả 403; Excel Partial Commit; JMeter P95 <3.0s 0 Deadlock; Backup đạt RPO<=15p, RTO<=2h. |

# CHƯƠNG 7. MA TRẬN TRUY VẾT YÊU CẦU & TIỀN ĐỀ BÀN GIAO SANG FRS

## 7.1. Ma trận Truy vết 4 chiều (SRS 44 UC ↔ BRD v2.6 ↔ ERD v7.1 ↔ FRS v1.2 Final & AC)

Ma trận truy vết xuôi và ngược cho toàn bộ 44 Use Case đồng bộ tuyệt đối giữa BRD v2.6, SRS v1.2, ERD v7.1 (37 Bảng – 62 FK) và FRS v1.2 Final:

**Bảng 7.1. Ma trận Truy vết 4 chiều toàn bộ 44 Use Case (UC-01 – UC-44) bàn giao sang FRS v1.2 Final**

| Mã UC | Tên Use Case (SRS v1.2) | FR & RBAC (BRD v2.6) | BR / NFR | Bảng CSDL tác động (ERD v7.1) | Chương FRS & AC |
| --- | --- | --- | --- | --- | --- |
| **UC-01** | Đăng nhập, Đăng xuất & Đổi mật khẩu | FR-COMMON-01/02 \| AUTH-01 | BR-01, BR-23, NFR-01 | TAI_KHOAN, TAI_KHOAN_VAI_TRO, VAI_TRO_QUYEN_HAN | Chương 2 (FRS)<br>AC-01, AC-23, AC-26 |
| **UC-02** | Khôi phục mật khẩu bằng OTP qua Email trường (10p) | FR-COMMON-02 \| AUTH-01 | BR-01, NFR-01 | TAI_KHOAN | Chương 2 (FRS)<br>AC-01 |
| **UC-03** | Nạp Danh mục CBNV & Khởi tạo tài khoản hàng loạt | FR-IT-01/02 \| AUTH-02 | BR-01, BR-22, NFR-02 | TAI_KHOAN, CAN_BO_NHAN_VIEN, TO_TRINH_PHE_DUYET, AUDIT_LOG | Chương 2 (FRS)<br>AC-01, AC-22 |
| **UC-04** | Quản lý Vai trò, Quyền hạn (RBAC động) & Gán kiêm nhiệm | FR-IT-01/02 \| AUTH-02 | BR-01, BR-22, NFR-06 | VAI_TRO, QUYEN_HAN, VAI_TRO_QUYEN_HAN, TAI_KHOAN_VAI_TRO, AUDIT_LOG | Chương 2 (FRS)<br>AC-01, AC-22 |
| **UC-05** | Quản lý & Tra cứu Khung Thông báo PDF 2 cấp (Trường/Khoa) | FR-COMMON-03 \| NOTI-01/02 | BR-04, BR-22, NFR-02 | THONG_BAO, KHOA | Chương 2 (FRS)<br>AC-04, AC-22 |
| **UC-06** | Tra cứu Nhật ký kiểm toán (AUDIT_LOG) & Sao lưu/Phục hồi | FR-IT-01 \| AUTH-03 | NFR-06, NFR-07 | AUDIT_LOG | Chương 2 (FRS)<br>AC-26 |
| **UC-07** | Chuyển đổi & Nạp dữ liệu lịch sử 6 bước Go-live (Migration) | FR-PDT-05 \| MIG-01 | BR-25, NFR-02 | SINH_VIEN, DANG_KY_VA_KQHT, CHUNG_CHI_SV, CONG_NO_HK, PHIEU_DRL | Chương 2 (FRS)<br>AC-25 |
| **UC-08** | Quản lý & Import Excel Hồ sơ gốc Sinh viên (Partial Commit & VAL-17) | FR-PDT-01 \| PROF-01 | BR-02, BR-22, NFR-02 | SINH_VIEN, TAI_KHOAN, LOP_HANH_CHINH, CHUONG_TRINH_KHUNG, TO_TRINH_PHE_DUYET | Chương 3 (FRS)<br>AC-02, AC-26 |
| **UC-09** | Tra cứu Hồ sơ cá nhân Sinh viên (Chỉ đọc 100%, 6 trạng thái) | FR-SV-01 \| PROF-01 | BR-02, NFR-03 | SINH_VIEN, LOP_HANH_CHINH, NGANH, KHOA | Chương 3 (FRS)<br>AC-02 |
| **UC-10** | Theo dõi tiến độ tích lũy, nợ môn & Cảnh báo lớp chủ nhiệm | FR-CVHT-01 \| PROF-01, GRAD-02 | BR-20 | SINH_VIEN, LOP_HANH_CHINH, DANG_KY_VA_KQHT | Chương 3 (FRS)<br>AC-20 |
| **UC-11** | Lập & Phê duyệt Yêu cầu sửa tay Trạng thái học vụ SV (BKN) | FR-PDT-01, FR-TPDT-02 \| PROF-02 | BR-02, NFR-06 | SINH_VIEN, TO_TRINH_PHE_DUYET, AUDIT_LOG | Chương 3 (FRS)<br>AC-02 |
| **UC-12** | Đồng bộ & Quản lý Danh mục Giảng viên cơ bản từ Nhân sự | FR-PDT-01 \| PROF-03 | BR-03, BR-22, NFR-02 | GIANG_VIEN, TAI_KHOAN, KHOA, TO_TRINH_PHE_DUYET | Chương 3 (FRS)<br>AC-03, AC-22 |
| **UC-13** | Quản lý Khoa (MaSoKhoa), Ngành (KyHieuBacHe) & Lớp hành chính | FR-PDT-04 \| PLAN-01 | BR-22 | KHOA, NGANH, LOP_HANH_CHINH | Chương 4 (FRS)<br>AC-22 |
| **UC-14** | Phân công & Chuyển đổi Cố vấn học tập (Chuyển phiếu ĐRL) | FR-PDT-04 \| PLAN-01 | BR-18, NFR-06 | LOP_HANH_CHINH, GIANG_VIEN, PHIEU_DIEM_REN_LUYEN, AUDIT_LOG | Chương 4 (FRS)<br>AC-18 |
| **UC-15** | Quản lý Danh mục Phòng học (Sức chứa) & Lịch nghỉ Lễ hằng năm | FR-PDT-04 \| PLAN-01 | BR-07, BR-22, BR-23 | PHONG_HOC, NAM_HOC_HOC_KY | Chương 4 (FRS)<br>AC-07, AC-23 |
| **UC-16** | Quản lý Môn học, Đề cương PDF & Tỷ trọng điểm (= 100%) | FR-KHOA-01, FR-PDT-04 \| PLAN-02 | BR-14, BR-22, NFR-02 | MON_HOC, KHOA | Chương 4 (FRS)<br>AC-14 |
| **UC-17** | Quản lý & Tra cứu Phiên bản Chương trình khung + 5 Ngưỡng TN động theo Niên khóa | FR-PDT-04, FR-SV-02 \| PLAN-01 | BR-24, BR-22 | CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG, MON_HOC | Chương 4 (FRS)<br>AC-24 |
| **UC-18** | Quản lý Năm học – Học kỳ (Hạn HP) & DM Chứng chỉ chuẩn ĐR theo Niên khóa | FR-PDT-04 \| PLAN-01 | BR-22, BR-23, BR-24, NFR-06 | NAM_HOC_HOC_KY, DANH_MUC_CHUNG_CHI, AUDIT_LOG | Chương 4 (FRS)<br>AC-23, AC-24 |
| **UC-19** | Mở Lớp học phần dự kiến, Xếp phòng học & Thời khóa biểu | FR-PDT-01 \| PLAN-03 | BR-07, BR-22 | LOP_HOC_PHAN, PHONG_HOC, NAM_HOC_HOC_KY, MON_HOC | Chương 5 (FRS)<br>AC-07 |
| **UC-20** | Phân công Giảng viên giảng dạy Lớp học phần (Chống trùng lịch) | FR-KHOA-01 \| PLAN-02 | BR-07, BR-03 | LOP_HOC_PHAN, GIANG_VIEN | Chương 5 (FRS)<br>AC-07 |
| **UC-21** | Lập, Phê duyệt Phiếu Báo nghỉ – Dạy bù & Tra cứu TKB tuần | FR-GV-01, FR-PDT-01, FR-SV-03 \| PLAN-04 | BR-07 | PHIEU_DAY_BU, LOP_HOC_PHAN, PHONG_HOC | Chương 5 (FRS)<br>AC-07 |
| **UC-22** | Cấu hình 2 Đợt ĐKHP (Chính/Điều chỉnh) & Chốt sổ Đăng ký HK | FR-PDT-01 \| PLAN-03, REG-01 | BR-07, BR-09 | NAM_HOC_HOC_KY, LOP_HOC_PHAN, CONG_NO_HOC_KY | Chương 5 (FRS)<br>AC-08, AC-09 |
| **UC-23** | Đăng ký & Hủy đăng ký Học phần tín chỉ (3 ĐK & RowVersion) | FR-SV-02 \| REG-01 | BR-05, BR-06, BR-22, NFR-04/05 | LOP_HOC_PHAN, DANG_KY_VA_KQHT | Chương 5 (FRS)<br>AC-05, AC-06, AC-26 |
| **UC-24** | Lập & Duyệt Hủy lớp thiếu sĩ số / Mở đặc thù / Hủy sau chốt sổ | FR-PDT-01, FR-TPDT-01 \| REG-02 | BR-08, BR-22, NFR-06 | LOP_HOC_PHAN, TO_TRINH_PHE_DUYET, PHIEU_HOAN_PHI, AUDIT_LOG | Chương 5 (FRS)<br>AC-08 |
| **UC-25** | Cấu hình Biểu phí tín chỉ, BHYT, BHTN tự nguyện & Định mức thù lao GV | FR-KT-01 \| FIN-01 | BR-09 | NAM_HOC_HOC_KY | Chương 6 (FRS)<br>AC-09 |
| **UC-26** | Kê khai thẻ BHYT địa phương & Duyệt Miễn thu / Chính sách | FR-SV-04, FR-CTSV-01 \| CTSV-02 | BR-10, NFR-02 | PHIEU_DIEM_REN_LUYEN, CONG_NO_HOC_KY | Chương 6 (FRS)<br>AC-10 |
| **UC-27** | Xem bảng kê Công nợ, Sinh mã VietQR, Nộp biên lai & Tải PDF | FR-SV-04 \| FIN-02 | BR-11, BR-23, NFR-02 | CONG_NO_HOC_KY, GIAO_DICH_VIETQR | Chương 6 (FRS)<br>AC-11, AC-23 |
| **UC-28** | Đối soát sao kê VietQR (24h LV), Gạch nợ, TT 1 phần & Từ chối | FR-KT-01 \| FIN-02 | BR-11, BR-23, NFR-04/06 | GIAO_DICH_VIETQR, CONG_NO_HOC_KY, TAI_KHOAN, AUDIT_LOG | Chương 6 (FRS)<br>AC-11, AC-23 |
| **UC-29** | Tự động Quét Khóa cổng quá hạn HP (00:00) & Quá hạn 24h LV | FR-SV-04, FR-KT-01 \| FIN-02 | BR-23 | TAI_KHOAN, CONG_NO_HOC_KY, GIAO_DICH_VIETQR, NAM_HOC_HOC_KY | Chương 6 (FRS)<br>AC-23 |
| **UC-30** | Xử lý Phiếu Hoàn phí / Khấu trừ kỳ sau & Quyết toán thù lao GV | FR-KT-01 \| FIN-03 | BR-09, BR-11, BR-22 | PHIEU_HOAN_PHI, CONG_NO_HOC_KY, LOP_HOC_PHAN, PHIEU_DAY_BU, TUI_BAI_THI | Chương 6 (FRS)<br>AC-09, AC-11 |
| **UC-31** | Điểm danh chuyên cần từng buổi (02 trễ = 01 vắng) & Khóa cuối | FR-GV-02 \| ACA-01 | BR-12 | BUOI_DIEM_DANH, DANG_KY_VA_KQHT, LOP_HOC_PHAN | Chương 7 (FRS)<br>AC-12 |
| **UC-32** | Nhập & Khóa Điểm quá trình, Điểm giữa kỳ trước kỳ thi | FR-GV-03 \| EXAM-02 | BR-14 | DANG_KY_VA_KQHT | Chương 7 (FRS)<br>AC-14 |
| **UC-33** | Đề cử Giảng viên coi/chấm thi & Xác nhận bàn giao đề thi | FR-KHOA-01 \| EXAM-01 | BR-07 | GIANG_VIEN, LOP_HOC_PHAN, TUI_BAI_THI | Chương 7 (FRS)<br>AC-07 |
| **UC-34** | Xét ĐK dự thi (Cấm thi >20%/Cam kết HP), Lập phòng, Dọc phách | FR-PDT-02, FR-SV-03 \| EXAM-01 | BR-12, BR-13, BR-23 | DANG_KY_VA_KQHT, TUI_BAI_THI, BAI_THI_PHACH, PHONG_HOC | Chương 7 (FRS)<br>AC-12, AC-13, AC-23 |
| **UC-35** | Chấm & Khóa điểm Túi bài thi dọc phách ẩn danh (Số phách) | FR-GV-03 \| EXAM-02 | BR-13, NFR-02 | TUI_BAI_THI, BAI_THI_PHACH | Chương 7 (FRS)<br>AC-13 |
| **UC-36** | Ghép phách, Tính Điểm TK (Làm tròn TP2>=5), GPA/CPA & Công bố | FR-PDT-02, FR-SV-03 \| EXAM-03 | BR-14 | TUI_BAI_THI, BAI_THI_PHACH, DANG_KY_VA_KQHT, SINH_VIEN | Chương 7 (FRS)<br>AC-14 |
| **UC-37** | Xử lý Đơn phúc khảo (7 ngày) & Duyệt Mở khóa Sửa điểm BKN | FR-SV-03, FR-GV-03, FR-PDT-02, FR-TPDT-02 \| EXAM-04/05 | BR-14, BR-15, BR-16, NFR-02/06 | DON_PHUC_KHAO, TO_TRINH_PHE_DUYET, DANG_KY_VA_KQHT, SINH_VIEN, AUDIT_LOG | Chương 7 (FRS)<br>AC-15, AC-16 |
| **UC-38** | Quản lý Điểm sàn 70đ, Tuần SHCD, Khám SK, Cư trú (VNeID) & CTXH | FR-CTSV-01, FR-SV-05 \| CTSV-01 | BR-17, BR-19, NFR-02 | PHIEU_DIEM_REN_LUYEN, HOAT_DONG_CTSV, THAM_GIA_HOAT_DONG, SINH_VIEN | Chương 8 (FRS)<br>AC-17, AC-19 |
| **UC-39** | Đánh giá Điểm rèn luyện 3 cấp theo khung 5 tiêu chí (SV->CVHT->CTSV) | FR-SV-05, FR-CVHT-02, FR-CTSV-01 \| CTSV-03 | BR-17, BR-18 | PHIEU_DIEM_REN_LUYEN | Chương 8 (FRS)<br>AC-17, AC-18 |
| **UC-40** | Nộp, Hậu kiểm Chứng chỉ quốc tế & Cấp phát Chứng chỉ nội bộ | FR-SV-05, FR-PDT-03, FR-TPDT-02, FR-BGH-01 \| GRAD-01 | BR-21, NFR-02 | CHUNG_CHI_SINH_VIEN, DANH_MUC_CHUNG_CHI, TO_TRINH_PHE_DUYET | Chương 8 (FRS)<br>AC-21 |
| **UC-41** | Chạy tự động Xét Học vụ, Học bổng (kỳ Chính) & Tiền TN (độc lập HK, động CTK) | FR-PDT-03, FR-TPDT-02, FR-BGH-01 \| GRAD-02 | BR-20, BR-24, NFR-05 | SINH_VIEN, CHUONG_TRINH_KHUNG, DANG_KY_VA_KQHT, PHIEU_DIEM_REN_LUYEN, TO_TRINH_PHE_DUYET | Chương 8 (FRS)<br>AC-20 |
| **UC-42** | Quản lý Đợt Khóa luận (mặc định T5/T11, mở rộng 1..12 – độc lập HK), ĐK (N:N) & Chấm 3 điểm | FR-KHOA-02, FR-GV-04, FR-PDT-03 \| GRAD-02 | BR-14, BR-20, BR-21 | KHOA_LUAN_TOT_NGHIEP, DANG_KY_KHOA_LUAN, SINH_VIEN | Chương 8 (FRS)<br>AC-20, AC-21 |
| **UC-43** | Chạy Xét Công nhận Tốt nghiệp 4 ĐK động theo Niên khóa (độc lập HK) & QĐ TN | FR-PDT-03, FR-TPDT-02, FR-BGH-01, FR-SV-05 \| GRAD-02 | BR-21, BR-24, NFR-05/06 | HO_SO_XET_TOT_NGHIEP, CHUONG_TRINH_KHUNG, DANG_KY_KHOA_LUAN, SINH_VIEN, TO_TRINH_PHE_DUYET, AUDIT_LOG | Chương 8 (FRS)<br>AC-21 |
| **UC-44** | Xem Dashboard BI thống kê điều hành toàn trường thời gian thực | FR-BGH-01 \| EXEC-01 | NFR-03, NFR-05 | SINH_VIEN, CONG_NO_HOC_KY, DANG_KY_VA_KQHT, HO_SO_XET_TOT_NGHIEP | Chương 8 (FRS)<br>AC-26 |

## 7.2. Quy ước Kế thừa & Khung Chuẩn Đặc tả Chi tiết cho Tài liệu FRS v1.2 Final

Tài liệu Đặc tả Chức năng Chi tiết (FRS v1.2 Final) kế thừa nguyên trạng kiến trúc 4 tầng (Chương 2), quy ước RESTful API & HTTP Status (Chương 4.2), cấu trúc 37 bảng – 62 FK (Chương 5) và 44 mã định danh UC-01 – UC-44 (Chương 3.1) mà không viết lặp lại.

**Bảng 7.2. Cấu trúc kế thừa 1-1 từ 7 Phân hệ / 44 UC của SRS v1.2 sang 8 Chương của tài liệu FRS v1.2 Final**

| Chương FRS | Phạm vi đặc tả chi tiết mức màn hình & API | Dải mã kế thừa từ SRS |
| --- | --- | --- |
| **Chương 1 (FRS)** | Quy ước đọc tài liệu, 17 quy tắc VAL-01..17 (gồm VAL-17 mã SV DH523xxxxx), 39 mã lỗi ERR-*, 68 MaQuyen, 54 SCR & 106 API | Kế thừa Chương 4.2 SRS |
| **Chương 2 (FRS)** | Đặc tả chi tiết Phân hệ 1: Tài khoản, RBAC động 4 bảng, Thông báo PDF & Migration 6 bước | UC-01 – UC-07 (7 UC) |
| **Chương 3 (FRS)** | Đặc tả chi tiết Phân hệ 2: Hồ sơ SV (Read-only & VAL-17 SQL), Giảng viên & Duyệt sửa tay Trạng thái học vụ | UC-08 – UC-12 (5 UC) |
| **Chương 4 (FRS)** | Đặc tả chi tiết Phân hệ 3: Danh mục nền (MaSoKhoa/KyHieuBacHe), CT Khung + 5 ngưỡng TN động (BR-24) & DM Chứng chỉ theo khóa | UC-13 – UC-18 (6 UC) |
| **Chương 5 (FRS)** | Đặc tả chi tiết Phân hệ 4: Mở lớp, TKB, Báo nghỉ – Dạy bù & Đăng ký Học phần 2 đợt (RowVersion) | UC-19 – UC-24 (6 UC) |
| **Chương 6 (FRS)** | Đặc tả chi tiết Phân hệ 5: Biểu phí, BHYT, Thanh toán VietQR 24h LV, Khóa cổng, Hoàn phí & Thù lao | UC-25 – UC-30 (6 UC) |
| **Chương 7 (FRS)** | Đặc tả chi tiết Phân hệ 6: Điểm danh, Khảo thí Dọc phách ẩn danh, Tính điểm BR-14, Phúc khảo & Sửa điểm | UC-31 – UC-37 (7 UC) |
| **Chương 8 (FRS)** | Đặc tả chi tiết Phân hệ 7: CTSV, ĐRL 3 cấp, Chứng chỉ, Khóa luận linh hoạt (mặc định T5/T11, mở rộng 1..12), Xét TN 4 ĐK động & BI | UC-38 – UC-44 (7 UC) |

### Khung cấu trúc 5 phần bắt buộc cho MỖI Use Case (UC-01 – UC-44) trong FRS v1.2 Final

- **Phần 1 – Thông tin định danh & Phân quyền:** Mã UC, Mã màn hình (SCR-xxx), Tác nhân, Mã quyền nguyên tử MaQuyen, Cổng triển khai và Mã BR/NFR áp dụng.
- **Phần 2 – Tiền điều kiện & Hậu điều kiện:** Trạng thái thực thể bắt buộc trước khi kích hoạt và trạng thái sau khi hoàn tất (khớp 4 Sơ đồ Máy trạng thái tại Chương 3.3 SRS).
- **Phần 3 – Đặc tả Giao diện & Bảng Field Validation:** Mô tả bố cục/wireframe và bảng chi tiết từng trường nhập liệu (Tên trường, Control UI, Bắt buộc, Kiểu dữ liệu & độ dài khớp ERD v7.1, Quy tắc Validate Client & Server).
- **Phần 4 – Luồng xử lý chi tiết & Bảng Ngoại lệ:** Luồng sự kiện chính, luồng rẽ nhánh biên và danh mục thông báo lỗi tiếng Việt kèm mã ERR-xxx.
- **Phần 5 – Hợp đồng API & Tác động CSDL:** Endpoint cụ thể (/api/v1/...), mẫu Payload Request/Response JSON, Mã HTTP Status, danh sách bảng đọc/ghi trên ERD v7.1 (37 bảng – 62 FK), yêu cầu Transaction/RowVersion và sự kiện ghi AUDIT_LOG.

| **Kết thúc Tài liệu Đặc tả Yêu cầu Hệ thống (SRS v1.2):**<br>Tài liệu này đã hoàn tất 100% phần đặc tả kỹ thuật, mô hình hóa và truy vết đồng bộ với BRD v2.6, ERD v7.1 (37 bảng – 62 khóa ngoại), FRS v1.2 Final và đã chèn đầy đủ trọn bộ 24 sơ đồ PNG từ Hình 2.1 đến Hình 5.1. Sau khi cập nhật số trang Mục lục trong Word (nếu cần), bộ hồ sơ sẵn sàng nghiệm thu và triển khai lập trình. |
| --- |
