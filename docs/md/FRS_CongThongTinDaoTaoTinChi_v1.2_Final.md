**TRƯỜNG ĐẠI HỌC CÔNG NGHỆ SÀI GÒN (STU)**  
**KHOA CÔNG NGHỆ THÔNG TIN**

━━━━━━━━━━━━━━━ ◆ ━━━━━━━━━━━━━━━

| **TÀI LIỆU ĐẶC TẢ CHỨC NĂNG CHI TIẾT**<br>**(FUNCTIONAL REQUIREMENTS SPECIFICATION – FRS)**<br><br>**ĐỀ TÀI: HỆ THỐNG CỔNG THÔNG TIN ĐÀO TẠO TÍN CHỈ**<br>**(ACADEMIC TRAINING PORTAL)** |
| --- |

| Hạng mục thông tin | Nội dung chi tiết |
| --- | --- |
| **Mã tài liệu (Document ID)** | FRS-STU-ATP-v1.2  \|  Phân loại (Classification): Internal / Academic |
| **Tên dự án** | Hệ thống Cổng thông tin Đào tạo Tín chỉ (Academic Training Portal) |
| **Đơn vị áp dụng** | Trường Đại học Công nghệ Sài Gòn (STU) – Khoa Công nghệ Thông tin |
| **Tác giả / Người biên soạn** | Trần Hoàng Tuấn  \|  MSSV: DH52302228  \|  Lớp: D23_TH03 |
| **Ngày ban hành** | 28/11/2026 |
| **Phiên bản tài liệu** | Phiên bản 1.2 Final (Đồng bộ 100% BRD v2.6, SRS v1.2 đủ 24 sơ đồ & ERD v7.1: 37 Bảng – 62 FK; BHTN tự chọn CoDangKyBHTN; Khóa luận linh hoạt DotSo 1..12; luồng yêu cầu cấp TK SV/GV P.ĐT → IT; giữ nguyên 106 API; đã chèn đủ 16/16 mục hình ảnh (25 ảnh chụp giao diện thực tế Cổng 1 Web HTML/JS & Cổng 2 Admin MVC)) |
| **Chuẩn khung tài liệu** | Chuẩn doanh nghiệp FRS lai (Khung FRS Template 3 + Lõi Use Case FRD Sample + IPO Template 1 + RTM Template 4) |
| **Phạm vi đặc tả** | 44 Use Case (UC-01 – UC-44)  \|  54 Màn hình (SCR-001 – SCR-054)  \|  106 REST Endpoint (API-001 – API-106)  \|  68 Mã quyền (MaQuyen)  \|  17 Quy tắc (VAL-01 – VAL-17)  \|  39 Mã lỗi (ERR-*) |
| **Kiến trúc công nghệ khóa** | Web HTML5/CSS3/JS + Bootstrap 5 (SV/GV)  \|  ASP.NET Core MVC C# – BFF (Admin)  \|  Java Core API (Single Gateway)  \|  Microsoft SQL Server (37 Bảng – 62 FK – Chuẩn 3NF) |

## BẢNG KIỂM SOÁT PHIÊN BẢN TÀI LIỆU (REVISION HISTORY)

| Phiên bản | Ngày cập nhật | Tác giả | Mô tả nội dung thay đổi | Trạng thái |
| --- | --- | --- | --- | --- |
| **0.1** | 21/11/2026 | Trần Hoàng Tuấn | Chốt khung FRS chuẩn doanh nghiệp lai và hoàn thiện Chương 1: 17 VAL (gồm VAL-17 quy chuẩn MaSV DH523xxxxx), 39 ERR (gồm ERR-VAL-002), 54 SCR, 106 API. | Bản nháp |
| **0.5** | 22/11/2026 | Trần Hoàng Tuấn | Hoàn thiện đặc tả chi tiết 5 phần cho Chương 2–6 (UC-01 – UC-30), bổ sung chú thích thiết kế vật lý SQL & CHECK nội bảng ngay tại UC-08 Chương 3. | Đã rà soát |
| **1.0** | 23/11/2026 | Trần Hoàng Tuấn | Hoàn thiện Chương 7–8 (UC-31 – UC-44), Phụ lục A (Analysis Models), Phụ lục B (RTM 5 chiều & Issues List) và chừa 16 khung chờ chèn ảnh giao diện/wireframe. | Đã thay thế |
| **1.1** | 23/11/2026 | Trần Hoàng Tuấn | Cập nhật theo trao đổi giảng viên & ERD v7 (37 Bảng – 62 FK): (1) Tách Đợt Khóa luận khỏi Học kỳ, mở 02 đợt cố định/năm (Tháng 5 & Tháng 11 – UC-42); (2) Tách Hồ sơ Xét tốt nghiệp khỏi Học kỳ sang Đợt xét theo năm (UC-43, API-104); (3) Động hóa 5 ngưỡng Tiền TN & Tốt nghiệp trên CHUONG_TRINH_KHUNG và NienKhoaApDung trên DANH_MUC_CHUNG_CHI theo từng Niên khóa (UC-17, UC-18, UC-41, UC-43). | Đã thay thế |
| **1.2 Final** | 28/11/2026 | Trần Hoàng Tuấn | Đồng bộ hoàn chỉnh 100% với BRD v2.6, SRS v1.2 (24 sơ đồ PNG) & ERD v7.1 (37 Bảng – 62 FK), giữ nguyên tổng 106 API: (1) BHTN tự nguyện CoDangKyBHTN & mở rộng API-064 (GET/PATCH); (2) Đợt Khóa luận linh hoạt DotSo 1..12 mặc định T5/T11; (3) Luồng P.ĐT gửi yêu cầu cấp TK SV/GV sang IT (gộp vào API-009 trên UC-03, UC-08, UC-12); (4) Mở rộng API-088 (GET/POST/PATCH) cho phúc khảo; (5) Đóng ISS-06 & chèn đủ 16/16 mục hình ảnh (25 ảnh chụp giao diện thực tế Cổng 1 Web HTML/JS & Cổng 2 Admin MVC). | Chính thức |

## PHÊ DUYỆT & XÁC NHẬN BÀN GIAO (AUTHORIZATION & SIGN-OFF)

Chữ ký dưới đây xác nhận Tài liệu Đặc tả Chức năng Chi tiết (FRS-STU-ATP-v1.2 Final) đã được rà soát đầy đủ, khớp 100% với BRD v2.6 và SRS v1.2, đủ điều kiện bàn giao cho giai đoạn Thiết kế chi tiết (SDD), Lập trình và Kiểm thử (QA/UAT):

| Vai trò thẩm định | Họ và tên | Ngày ký | Chữ ký xác nhận |
| --- | --- | --- | --- |
| **Người biên soạn (System Analyst / BA)** | Trần Hoàng Tuấn (DH52302228) | 28/11/2026 |  |
| **Giảng viên hướng dẫn / Thẩm định** | .................................................. | ....../....../2026 |  |
| **Đại diện Kỹ thuật (Tech Lead / QA Lead)** | .................................................. | ....../....../2026 |  |
| **Đại diện Nghiệp vụ (Phòng Đào tạo STU)** | .................................................. | ....../....../2026 |  |

# MỤC LỤC TÀI LIỆU (TABLE OF CONTENTS)

Mục lục dưới đây trình bày trọn bộ 8 Chương đặc tả và 2 Phụ lục của tài liệu FRS v1.2 Final. (Trong Microsoft Word, có thể vào References -> Table of Contents để cập nhật bảng đánh số trang tự động sau khi hoàn thiện dàn trang).

| Chương / Mục | Nội dung đặc tả chi tiết | Phạm vi |
| --- | --- | --- |
| **CHƯƠNG 1** | GIỚI THIỆU & QUY ƯỚC ĐẶC TẢ CHỨC NĂNG | Mục 1.1 – 1.6 |
| **1.1 – 1.2** | Mục đích, Tài liệu tham chiếu & Quy ước đặt mã toàn tài liệu | Chương 1 |
| **1.3** | Danh mục 17 Quy tắc kiểm tra dữ liệu dùng chung (VAL-01 – VAL-17) | Chương 1 |
| **1.4** | Chiến lược xử lý lỗi & Bảng 39 mã lỗi chuẩn hóa (ERR-*) | Chương 1 |
| **1.5** | Danh mục 68 Mã quyền nguyên tử (MaQuyen) cho RBAC động 4 bảng | Chương 1 |
| **1.6** | Danh mục tổng hợp 54 Màn hình (SCR-001 – SCR-054) & 106 API (API-001 – API-106) | Chương 1 |
| **CHƯƠNG 2** | PHÂN HỆ 1 – TÀI KHOẢN, RBAC ĐỘNG, THÔNG BÁO PDF & MIGRATION | UC-01 – UC-07 |
| **CHƯƠNG 3** | PHÂN HỆ 2 – HỒ SƠ SINH VIÊN (VAL-17 SQL), GIẢNG VIÊN & TRẠNG THÁI | UC-08 – UC-12 |
| **CHƯƠNG 4** | PHÂN HỆ 3 – DANH MỤC ĐÀO TẠO NỀN & CHƯƠNG TRÌNH KHUNG (BR-24) | UC-13 – UC-18 |
| **CHƯƠNG 5** | PHÂN HỆ 4 – MỞ LỚP, TKB, DẠY BÙ & ĐKHP 2 ĐỢT (ROWVERSION) | UC-19 – UC-24 |
| **CHƯƠNG 6** | PHÂN HỆ 5 – TÀI CHÍNH, BHYT, ĐỐI SOÁT VIETQR 24H LV & THÙ LAO | UC-25 – UC-30 |
| **CHƯƠNG 7** | PHÂN HỆ 6 – ĐIỂM DANH, KHẢO THÍ DỌC PHÁCH, ĐIỂM & PHÚC KHẢO | UC-31 – UC-37 |
| **CHƯƠNG 8** | PHÂN HỆ 7 – CTSV, ĐRL 3 CẤP, CHỨNG CHỈ, KHÓA LUẬN, TN 4 ĐK & BI | UC-38 – UC-44 |
| **PHỤ LỤC A** | DẪN CHIẾU 24 SƠ ĐỒ PHÂN TÍCH (ANALYSIS MODELS – SRS v1.2) | Phụ lục A |
| **PHỤ LỤC B** | MA TRẬN TRUY VẾT KIỂM THỬ (RTM 5 CHIỀU – 44 UC) & ISSUES LIST | Phụ lục B |

# DANH MỤC 16 HÌNH ẢNH GIAO DIỆN THỰC TẾ (ĐỦ 16/16 MỤC – 25 ẢNH CỔNG WEB & ADMIN MVC)

Tài liệu đã chèn đầy đủ trọn bộ 16/16 mục hình ảnh (25 ảnh chụp giao diện thực tế) của cả 02 cổng: Cổng Sinh viên / Giảng viên (Web HTML5/CSS3/JS + Bootstrap 5) và Cổng Quản trị (ASP.NET Core MVC BFF). Toàn bộ 24 sơ đồ kiến trúc và UML/ERD đã nằm trong SRS v1.2 và được dẫn chiếu lại tại Phụ lục A.

| Số hình | Mã màn hình | Tên giao diện thực tế đã chèn | Vị trí trong FRS |
| --- | --- | --- | --- |
| **Hình 2.1** | **SCR-001 / SCR-003** | Giao diện Đăng nhập (2 cổng) & Khôi phục mật khẩu OTP Email trường | Chương 2 – UC-01 |
| **Hình 2.2** | **SCR-008 / SCR-009** | Giao diện Khung Thông báo PDF 2 tab (Phòng Đào tạo / Khoa) | Chương 2 – UC-05 |
| **Hình 3.1** | **SCR-013** | Giao diện Quản lý & Import Excel Hồ sơ gốc Sinh viên (Partial Commit) | Chương 3 – UC-08 |
| **Hình 3.2** | **SCR-014** | Giao diện Hồ sơ cá nhân Sinh viên (Chế độ Chỉ đọc 100%, 6 trạng thái) | Chương 3 – UC-09 |
| **Hình 4.1** | **SCR-023 / SCR-024** | Giao diện Quản lý phiên bản & Tra cứu Chương trình khung (BR-24) | Chương 4 – UC-17 |
| **Hình 5.1** | **SCR-026** | Giao diện Mở Lớp học phần, Xếp phòng học & Kiểm tra xung đột TKB | Chương 5 – UC-19 |
| **Hình 5.2** | **SCR-031** | Giao diện Đăng ký & Hủy Học phần tín chỉ 2 đợt (Mobile/PC – BR-05/06) | Chương 5 – UC-23 |
| **Hình 6.1** | **SCR-036** | Giao diện Bảng kê Công nợ, Mã động VietQR EMVCo & Tải Biên lai PDF | Chương 6 – UC-27 |
| **Hình 6.2** | **SCR-037** | Giao diện Hàng đợi Đối soát sao kê VietQR 24h LV (Phòng Kế toán) | Chương 6 – UC-28 |
| **Hình 7.1** | **SCR-039** | Giao diện Điểm danh chuyên cần Mobile-First (02 trễ = 01 vắng KP) | Chương 7 – UC-31 |
| **Hình 7.2** | **SCR-044** | Giao diện Chấm điểm Túi bài thi dọc phách ẩn danh (Chỉ hiện Số phách) | Chương 7 – UC-35 |
| **Hình 7.3** | **SCR-047** | Giao diện Đơn phúc khảo & Phê duyệt Mở khóa Sửa điểm bất kiêm nhiệm | Chương 7 – UC-37 |
| **Hình 8.1** | **SCR-049** | Giao diện Phiếu đánh giá Điểm rèn luyện 3 cấp (Khung 5 tiêu chí) | Chương 8 – UC-39 |
| **Hình 8.2** | **SCR-052** | Giao diện Quản lý Khóa luận Tốt nghiệp (N:N) & Chấm 3 đầu điểm | Chương 8 – UC-42 |
| **Hình 8.3** | **SCR-053** | Giao diện Xét Công nhận Tốt nghiệp 4 điều kiện & Theo dõi tiến độ SV | Chương 8 – UC-43 |
| **Hình 8.4** | **SCR-054** | Giao diện Dashboard BI Thống kê điều hành toàn trường (PC / Tablet) | Chương 8 – UC-44 |

# CHƯƠNG 1. GIỚI THIỆU & QUY ƯỚC ĐẶC TẢ CHỨC NĂNG

## 1.1. Mục đích, Phạm vi kế thừa & Tài liệu tham chiếu

Tài liệu Đặc tả Chức năng Chi tiết (Functional Requirements Specification – FRS, mã FRS-STU-ATP-v1.2 Final) đặc tả đầy đủ yêu cầu ở mức thực thi lập trình và kiểm thử cho toàn bộ 44 Use Case (UC-01 – UC-44) của Hệ thống Cổng thông tin Đào tạo Tín chỉ (STU). Mỗi Use Case được chuẩn hóa thành 5 phần nhất quán: (1) Định danh & Phân quyền nguyên tử MaQuyen, (2) Tiền/Hậu điều kiện khớp State Machine, (3) Giao diện & Bảng Field Validation, (4) Luồng xử lý chính/rẽ nhánh/ngoại lệ kèm mã ERR-xxx, và (5) Hợp đồng REST API & Tác động CSDL 37 bảng.

| **Nguyên tắc Single Source of Truth (Kế thừa trực tiếp, không viết lặp lại SRS v1.2):**<br>Tài liệu FRS kế thừa nguyên trạng Kiến trúc 4 tầng lai (Web HTML/JS + ASP.NET Core MVC BFF + Java Core API Single Gateway + SQL Server), 24 Sơ đồ UML/ERD, quy ước JSON Envelope & 9 mã HTTP Status từ SRS v1.2, cùng 37 bảng chuẩn 3NF từ Báo cáo Đặc tả CSDL v3. Khi có thay đổi về chỉ tiêu phi chức năng (P95, SLA, RPO/RTO) hoặc kiến trúc nền, chỉ cập nhật tại SRS v1.2. |
| --- |

**Bảng 1.1. Danh mục tài liệu nguồn tham chiếu bắt buộc**

| Mã | Tên tài liệu phê duyệt | Phiên bản | Nội dung kế thừa trực tiếp sang FRS |
| --- | --- | --- | --- |
| **REF-BRD** | BRD_CongThongTinDaoTaoTinChi_v2.6.docx | v2.6 (28/11/2026) | 25 quy tắc nghiệp vụ (BR-01 – BR-25), Ma trận phân quyền 30 dòng CRUD+A, 5 mẫu biểu (BM-*), 26 tiêu chí nghiệm thu (AC-01 – AC-26). |
| **REF-SRS** | SRS_CongThongTinDaoTaoTinChi_v1.2.docx | v1.2 (28/11/2026) | Kiến trúc 4 tầng lai, 24 sơ đồ UML/ERD, 44 mã UC-01 – UC-44, 3 SSD, 4 State Machine, quy ước RESTful JSON Envelope và bảng 9 mã HTTP Status. |
| **REF-DB** | BaoCao_DacTa_CSDL_37Bang_CongThongTinDaoTao-v3.docx | ERD v7.1 (37 Bảng – 62 FK) | Đặc tả chi tiết 37 bảng chuẩn 3NF, kiểu dữ liệu, độ dài cột, 62 ràng buộc khóa ngoại và ràng buộc UNIQUE/CHECK. |

## 1.2. Quy ước đặt mã toàn tài liệu (Document & Coding Conventions)

**Bảng 1.2. Hệ thống quy ước định danh dùng thống nhất xuyên suốt Chương 1 – Chương 8 & Phụ lục**

| Loại định danh | Quy ước cú pháp | Ví dụ chuẩn hóa | Phạm vi sử dụng |
| --- | --- | --- | --- |
| **Mã Use Case** | UC-NN (01 – 44) | UC-23, UC-37 | Giữ nguyên 100% từ Bảng 3.1 SRS v1.2, ánh xạ 1-1 vào Chương 2 – Chương 8 FRS. |
| **Mã Màn hình** | SCR-NNN (001 – 054) | SCR-001 (Web), SCR-031 (Web), SCR-037 (MVC) | Định danh duy nhất từng màn hình/modal trên 2 cổng Web HTML/JS & Admin MVC BFF. |
| **Mã Quyền RBAC** | {NHOM}_{HANHDONG} (VARCHAR(50)) | LHP_MO_LOP, EXAM_PHACH_GRADE | 68 mã quyền nguyên tử nạp trực tiếp vào QUYEN_HAN(MaQuyen) kiểm tra tại Java API. |
| **Mã Endpoint API** | API-NNN (001 – 106) | API-056 (POST /api/v1/registrations) | Ánh xạ 1-1 với 106 REST Endpoint & Background Job của Java Core API. |
| **Mã Quy tắc Validate** | VAL-NN (01 – 17) | VAL-04 (CCCD 12 số), VAL-17 (Mã SV DH523xxxxx) | Tham chiếu nhanh trong cột Quy tắc kiểm tra của mọi bảng Field Validation. |
| **Mã Lỗi chuẩn** | ERR-{NHOM}-{NNN} | ERR-REG-002 (409), ERR-VAL-002 (422) | 39 mã lỗi chuẩn trả trong trường code của JSON Envelope kèm thông báo tiếng Việt. |

## 1.3. Quy tắc kiểm tra dữ liệu dùng chung (Validation Rules – VAL-01 đến VAL-17)

Mọi quy tắc dưới đây bắt buộc được kiểm tra đồng thời ở tầng Client (hỗ trợ UX tức thời) và cưỡng chế tuyệt đối ở tầng Java Core API / SQL Server (không tin cậy dữ liệu từ trình duyệt). Đặc biệt, quy tắc VAL-17 chuẩn hóa cấu trúc và ràng buộc đối chiếu chéo cho mã sinh viên (DH523xxxxx), mã lớp hành chính và mã học kỳ.

**Bảng 1.3. Danh mục 17 quy tắc kiểm tra dữ liệu dùng chung (VAL-01 – VAL-17)**

| Mã VAL | Tên quy tắc kiểm tra | Quy tắc bắt buộc kiểm tra tại Client, Java Core API & SQL Server | Tham chiếu |
| --- | --- | --- | --- |
| **VAL-01** | **Thời gian & Múi giờ** | Chuẩn ISO-8601 cố định múi giờ Việt Nam +07:00 (YYYY-MM-DDTHH:mm:ss+07:00); ngày thuần YYYY-MM-DD. | BR-23 |
| **VAL-02** | **Mật khẩu người dùng** | Độ dài 8–64 ký tự, bắt buộc gồm ít nhất 01 chữ hoa (A-Z), 01 chữ thường (a-z), 01 chữ số (0-9) và khác mật khẩu hiện tại (đối chiếu BCrypt). | FR-COMMON-02 |
| **VAL-03** | **Mã OTP khôi phục MK** | Đúng 6 chữ số (^[0-9]{6}$); hiệu lực 10 phút (HanOTP); sai tối đa 5 lần (SoLanSaiOTP <= 5); gửi lại cách nhau >= 60s, <= 3 lần/15p, <= 5 lần/24h, <= 10 lần/15p/IP. | BR-01, Mục 7.14 |
| **VAL-04** | **Email trường & CCCD** | EmailTruong đúng định dạng nội bộ @stu.edu.vn, tối đa 100 ký tự, UNIQUE. SoCCCD đúng 12 chữ số (^[0-9]{12}$), UNIQUE. | FR-PDT-01, CSDL v3 |
| **VAL-05** | **Điểm thành phần & Điểm TK** | Điểm đầu vào 0.00–10.00 (hoặc cờ Vắng thi); tổng tỷ trọng môn học / 3 đầu điểm Khóa luận = 100%. Điểm tổng kết hệ 10 làm tròn HALF_UP đến 1 chữ số thập phân khi chữ số thứ 2 >= 5 (4.95->5.0; 4.84->4.8; 4.8/4.9 giữ nguyên). | BR-14 |
| **VAL-06** | **Quy đổi Điểm chữ & Hệ 4** | Cố định đúng 5 bậc: 8.5–10.0 -> A (4.0); 7.0–8.4 -> B (3.0); 5.5–6.9 -> C (2.0); 4.0–5.4 -> D (1.0); < 4.0 / Cấm thi / Vắng thi -> F (0.0). Không sử dụng mức dấu cộng (+). | FR-GV-03, AC-14 |
| **VAL-07** | **Điểm rèn luyện (5 tiêu chí)** | Số nguyên INT không âm: Mục 1 (0–20), Mục 2 (0–25), Mục 3 (0–20), Mục 4 (0–25), Mục 5 (0–10); Tổng giới hạn CLAMP(0, 100). Xếp loại 6 mức: 90–100 Xuất sắc, 80–89 Tốt, 65–79 Khá, 50–64 TB, 35–49 Yếu, < 35 Kém. | BR-17, BR-18 |
| **VAL-08** | **Tiền tệ (VND) & Số lượng** | Số nguyên không âm DECIMAL(18,0) >= 0 (đơn vị VNĐ); đơn giá/mức thu không âm; ConNo = MAX(0, TongPhaiThu - DaThanhToan). | BR-11, CSDL v3 |
| **VAL-09** | **Tệp PDF (Thông báo / Đề cương)** | Đuôi .pdf, kiểm tra chữ ký nhị phân đầu tệp (Magic Bytes %PDF- / 25 50 44 46 2D), dung lượng <= 10MB, đổi tên lưu GUID. | BR-04, NFR-02 |
| **VAL-10** | **Tệp ảnh & Minh chứng nhạy cảm** | Đuôi .jpg/.png (Magic Bytes FF D8 FF / 89 50 4E 47) hoặc .pdf (Chứng chỉ QT, Ảnh bài thi); dung lượng <= 2MB (Ảnh thẻ SV) hoặc <= 5MB (Biên lai, BHYT, VNeID, Chứng chỉ, Bài thi – tối đa 5 tệp/tờ trình). Lưu Private Storage ngoài Public. | NFR-02, Bảng 4.5 SRS |
| **VAL-11** | **Tệp Excel Import (.xlsx)** | Kiểm tra cấu trúc OOXML (PK + [Content_Types].xml); giới hạn <= 5MB/1.000 dòng (GV/CBNV), <= 5MB/2.000 dòng (Hoạt động), <= 10MB/5.000 dòng (SV/SHCD), <= 20MB/20.000 dòng (Migration). Partial Commit + xuất BaoCaoDongLoi.xlsx. | NFR-02, Mục 8.1 BRD |
| **VAL-12** | **Mã tham chiếu VietQR** | Định dạng cố định STU + MaHK + MaSV + 4 ký tự ngẫu nhiên (A-Z0-9), tối đa 30 ký tự, UNIQUE (VD: STU261DH52302228A9F2). | Mục 7.14 BRD |
| **VAL-13** | **Mã giao dịch ngân hàng** | Chuỗi 1–50 ký tự không khoảng trắng đầu/cuối, bắt buộc UNIQUE trên GIAO_DICH_VIETQR(MaGDNganHang) chống gạch nợ lặp. | BR-11, CSDL v3 |
| **VAL-14** | **Khóa lạc quan RowVersion** | Truyền dạng Base64/Hex từ lần đọc LOP_HOC_PHAN gần nhất; bắt buộc khớp tại mệnh đề WHERE RowVersion = ? trong Transaction. | BR-06, SSD-02 |
| **VAL-15** | **Ràng buộc hạn học phí** | Học kỳ Chính: NgayHanChotHocPhi >= NgayChotSoDK + 14 ngày; Học kỳ Hè: NgayHanChotHocPhi >= NgayChotSoDK + 5 ngày. | BR-23 |
| **VAL-16** | **Phân trang & Tìm kiếm API** | Tham số chuẩn: page >= 1 (mặc định 1), pageSize trong [10..100] (mặc định 20), keyword tối đa 100 ký tự, sortDir thuộc {ASC, DESC}. | Mục 4.2.2 SRS |
| **VAL-17** | **Quy chuẩn cấu trúc & Đối chiếu mã định danh (MaSV, MaLopHC, MaHocKy)** | MaSV (10 ký tự, ^[A-Z]{2}[0-9]{8}$): KyHieuBacHe (2 chữ: DH/CD/LT) + MaSoKhoa (1 số: CNTT='5') + 2 số cuối NienKhoa (D23->23) + 5 số thứ tự (VD: DH52302228). Đặt CHECK nội bảng tại SQL Server và kiểm tra liên bảng MaLopHC->NGANH->KHOA CHỈ KHI INSERT (tuyệt đối không chặn khi UPDATE MaLopHC để giữ nguyên MSSV khi SV bảo lưu/chuyển ngành). MaLopHC: ^[A-Z][0-9]{2}_[A-Z0-9]{2,6}$ (VD: D23_TH03); MaHocKy: ^HK[1-3]_[0-9]{4}$ (VD: HK1_2627). | PTTK HTTT, UC-08, UC-13 |

## 1.4. Chiến lược xử lý lỗi & Bảng mã lỗi chuẩn hóa (39 mã ERR-*)

Mọi phản hồi lỗi đều tuân thủ khung JSON Envelope chuẩn tại Mục 4.2.2 SRS v1.2 (success: false, code, message, errors, timestamp theo +07:00) và tuyệt đối không làm lộ Stack Trace kỹ thuật ra giao diện người dùng.

**Bảng 1.4. Bảng 39 mã lỗi chuẩn hóa (ERR-*) ánh xạ HTTP Status Code và thông báo tiếng Việt**

| Mã lỗi (code) | HTTP | Ngữ nghĩa & Điều kiện kích hoạt | Thông báo tiếng Việt chuẩn hiển thị cho người dùng |
| --- | --- | --- | --- |
| **ERR-AUTH-001** | 401 | Sai tên đăng nhập hoặc mật khẩu BCrypt. | Tên đăng nhập hoặc mật khẩu không chính xác. |
| **ERR-AUTH-002** | 403 | Tài khoản ở trạng thái Đã vô hiệu hóa. | Tài khoản đã bị vô hiệu hóa. Vui lòng liên hệ Phòng IT. |
| **ERR-AUTH-003** | 429 | Vượt quá 10 lần đăng nhập sai / phút từ cùng 1 IP. | Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau 60 giây. |
| **ERR-AUTH-004** | 400 | Mã OTP sai, hết hạn 10 phút, hoặc sai lần thứ 5 (đã vô hiệu hóa). | Mã OTP không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu cấp mã mới. |
| **ERR-AUTH-005** | 429 | Vi phạm Cooldown 60s hoặc hạn mức OTP (>3/15p, >5/24h, >10/15p/IP). | Vượt giới hạn gửi mã OTP. Vui lòng chờ hết thời gian quy định rồi thử lại. |
| **ERR-AUTH-006** | 403 | Sinh viên có CoKhoaCongHocPhi = 1 gọi API ngoài màn hình Tài chính (BR-23). | Tài khoản đang bị khóa cổng do quá hạn học phí. Vui lòng hoàn tất công nợ tại mục Tài chính. |
| **ERR-AUTH-007** | 401 | Phiên JWT/Cookie hết hạn (Idle 30p/60p, Absolute 8h) hoặc thiếu CSRF Token. | Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại. |
| **ERR-RBAC-001** | 403 | Tài khoản không sở hữu mã quyền MaQuyen yêu cầu. | Bạn không có quyền thực hiện chức năng này. |
| **ERR-RBAC-002** | 403 | Vi phạm nguyên tắc Bất kiêm nhiệm (NguoiDuyet == NguoiLap – BR-02/08/15). | Người lập tờ trình không được phép tự phê duyệt tờ trình của chính mình. |
| **ERR-RBAC-003** | 403 | Truy cập ngoài phạm vi dữ liệu (SV sửa hồ sơ, GVK khác Khoa, GV chấm túi khác, CVHT khác lớp). | Bạn không có quyền truy cập hoặc tác động lên dữ liệu ngoài phạm vi được phân công. |
| **ERR-VAL-001** | 400 | Thiếu trường bắt buộc, sai định dạng, sai độ dài hoặc giá trị ngoài miền. | Dữ liệu đầu vào không hợp lệ. Vui lòng kiểm tra các trường được đánh dấu lỗi. |
| **ERR-VAL-002** | 422 | MaSV không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp hành chính lúc INSERT (VAL-17). | Mã sinh viên [MaSV] không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp hành chính [MaLopHC]. |
| **ERR-FILE-001** | 400 | Sai chữ ký định dạng thực tế (%PDF-, JPEG/PNG, OOXML) dù đổi đuôi file. | Định dạng tệp không hợp lệ hoặc tệp bị giả mạo phần mở rộng. |
| **ERR-FILE-002** | 400 | Vượt giới hạn dung lượng (2MB/5MB/10MB/20MB), vượt số tệp (>5) hoặc số dòng Excel. | Tệp tải lên vượt quá dung lượng hoặc số dòng tối đa cho phép. |
| **ERR-NOTFOUND-001** | 404 | Không tìm thấy bản ghi theo khóa chính / GUID hoặc đã ngừng áp dụng. | Không tìm thấy dữ liệu yêu cầu hoặc bản ghi đã ngừng áp dụng. |
| **ERR-DATA-001** | 409 | Trùng khóa duy nhất (MaSV, MaGV, MaCBNV, EmailTruong, SoCCCD, mã danh mục). | Mã định danh hoặc thông tin duy nhất đã tồn tại trong hệ thống. |
| **ERR-DATA-002** | 403 | Cố tình thực thi xóa vật lý (DELETE) bản ghi vi phạm BR-22. | Hệ thống không cho phép xóa cứng dữ liệu nghiệp vụ. Vui lòng sử dụng thao tác Ẩn/Ngừng áp dụng. |
| **ERR-PLAN-001** | 422 | Xung đột phòng học hoặc lịch giảng viên (trùng Thứ–Tiết–Tuần với LHP, Dạy bù hoặc Ca thi – BR-07). | Phòng học hoặc giảng viên bị trùng lịch với lớp/ca thi [MaXungDot]. |
| **ERR-PLAN-002** | 422 | SiSoToiDa > PHONG_HOC.SucChuaToiDa (BR-07). | Sĩ số tối đa của lớp không được vượt quá sức chứa phòng học. |
| **ERR-PLAN-003** | 409 | Thử sửa trực tiếp phiên bản Chương trình khung đã có sinh viên đang học (BR-24). | Không được sửa phiên bản Chương trình khung đang áp dụng. Vui lòng tạo phiên bản mới cho khóa kế tiếp. |
| **ERR-PLAN-004** | 422 | Tổng tỷ trọng điểm (QT+GK+CK hoặc 3 đầu điểm Khóa luận) khác 100% (BR-14). | Tổng tỷ trọng các thành phần điểm bắt buộc phải bằng đúng 100%. |
| **ERR-PLAN-005** | 422 | Ngày hạn chót học phí không đạt >= NgayChotSoDK + 14 ngày (Chính) hoặc + 5 ngày (Hè). | Ngày hạn chót đóng học phí không thỏa khoảng cách tối thiểu sau ngày chốt sổ đăng ký. |
| **ERR-REG-001** | 422 | Ngoài khung giờ Đợt ĐKHP hoặc trạng thái SV không thuộc {Đang học, Cảnh báo học vụ}. | Hiện không trong thời gian mở cổng đăng ký học phần hoặc trạng thái học vụ không đủ điều kiện. |
| **ERR-REG-002** | 409 | Lớp đã đầy chỗ hoặc xung đột đồng thời RowVersion (BR-06, AC-06). | Lớp học phần [MaLHP] vừa đầy chỗ, vui lòng chọn nhóm lớp khác. |
| **ERR-REG-003** | 422 | Trùng lịch học trên TKB tuần hoặc đã đăng ký cùng MaMonHoc trong học kỳ (BR-05). | Lớp học phần bị trùng thời khóa biểu hoặc trùng môn học đã đăng ký trong kỳ. |
| **ERR-REG-004** | 422 | Vượt trần tín chỉ đăng ký (> 30 TC SV thường / > 15 TC SV Cảnh báo học vụ – BR-05). | Tổng số tín chỉ đăng ký vượt quá giới hạn cho phép ([30/15] tín chỉ). |
| **ERR-REG-005** | 422 | Sinh viên đăng ký học cải thiện môn đã đạt điểm B hoặc A (>= 7.0 – FR-SV-02). | Môn học đã đạt từ điểm B trở lên, không thuộc diện đăng ký học cải thiện. |
| **ERR-FIN-001** | 409 | Sinh viên đã có 01 giao dịch VietQR đang ở trạng thái Chờ đối soát. | Bạn đang có một giao dịch chờ Phòng Kế toán đối soát. Không thể gửi thêm giao dịch mới. |
| **ERR-FIN-002** | 409 | Trùng mã bút toán sao kê MaGDNganHang (UNIQUE – BR-11). | Mã giao dịch ngân hàng này đã được sử dụng để gạch nợ trước đó. |
| **ERR-FIN-003** | 409 | Thử sửa/xóa biểu phí của học kỳ đã chốt sổ công nợ (BR-09). | Biểu phí của học kỳ đã chốt sổ công nợ bị khóa và không thể chỉnh sửa. |
| **ERR-EXAM-001** | 422 | Bấm khóa túi phách khi chưa nhập đủ 100% số phách hợp lệ trong túi. | Vui lòng nhập đầy đủ điểm (hoặc đánh dấu Vắng thi) cho 100% bài thi trong túi trước khi khóa. |
| **ERR-EXAM-002** | 409 | Sửa trực tiếp điểm khi CoKhoaDiem = 1 hoặc túi phách Đã khóa điểm (BR-15). | Bảng điểm đã khóa sổ. Mọi điều chỉnh bắt buộc phải lập Tờ trình xin mở khóa sửa điểm. |
| **ERR-EXAM-003** | 422 | Gửi đơn phúc khảo sau 7 ngày kể từ ngày công bố điểm (BR-16). | Đã quá thời hạn 07 ngày nộp đơn phúc khảo cho học phần này. |
| **ERR-EXAM-004** | 409 | Gửi đơn phúc khảo lần thứ 2 cho cùng 1 môn (UNIQUE MaDK_KQHT – BR-16). | Bạn đã gửi đơn phúc khảo cho học phần này trước đó. |
| **ERR-CTSV-001** | 409 | Duyệt phiếu ĐRL nhảy cóc sai thứ tự C1 -> C2 -> C3 (BR-18). | Phiếu điểm rèn luyện chưa hoàn tất bước duyệt của cấp trước đó. |
| **ERR-GRAD-001** | 422 | Gán đề tài Khóa luận khi SV có CoDatTienTN = 0 (BR-20) hoặc nhập điểm HĐ khi CoChoPhepBaoVe != 1. | Sinh viên chưa đạt điều kiện Tiền tốt nghiệp hoặc chưa được GVHD xác nhận cho phép bảo vệ. |
| **ERR-GRAD-002** | 409 | Thao tác sửa đổi hồ sơ sinh viên đã chuyển Đã tốt nghiệp (đóng băng vĩnh viễn – BR-21). | Hồ sơ sinh viên đã tốt nghiệp và được đóng băng vĩnh viễn, không thể chỉnh sửa. |
| **ERR-MIG-001** | 403 | Gọi công cụ Migration sau khi Quản trị viên IT đã bấm khóa (BR-25). | Công cụ chuyển đổi dữ liệu lịch sử đã bị khóa sau khi nghiệm thu Go-live. |
| **ERR-SYS-001** | 503 | Dịch vụ SMTP Email gặp sự cố sau 2 lần thử lại (Exponential Backoff 3s). | Hệ thống gửi email tạm thời gián đoạn. Vui lòng thử lại sau ít phút. |

## 1.5. Danh mục 68 Mã quyền nguyên tử (MaQuyen) cho RBAC động 4 bảng

Toàn bộ 30 dòng Ma trận phân quyền CRUD+A (AUTH-01 – EXEC-01) trong BRD v2.6 & SRS v1.2 được phân rã thành các mã quyền nguyên tử nạp thẳng vào bảng QUYEN_HAN(MaQuyen), làm chốt kiểm soát cho lớp Security Pipeline trên Java Core API.

**Bảng 1.5. Phân rã 68 mã quyền nguyên tử MaQuyen theo 7 phân hệ nghiệp vụ**

| Phân hệ (BFD) | Mã nhóm RBAC (BRD) | SL | Danh sách mã quyền nguyên tử (QUYEN_HAN.MaQuyen) |
| --- | --- | --- | --- |
| **P1 – Tài khoản, RBAC & TB** | AUTH-01..03, NOTI-01..02, MIG-01 | 12 | AUTH_SELF_PWD, USER_CBNV_MANAGE, USER_BULK_CREATE, RBAC_ROLE_MANAGE, AUDIT_VIEW, BACKUP_MANAGE, NOTI_VIEW, NOTI_SCHOOL_MANAGE, NOTI_FACULTY_MANAGE, MIG_IMPORT, MIG_APPROVE, MIG_LOCK |
| **P2 – Hồ sơ SV & Giảng viên** | PROF-01..03 | 7 | SV_PROFILE_SELF_VIEW, SV_PROFILE_VIEW, SV_PROFILE_MANAGE, SV_STATUS_REQUEST, SV_STATUS_APPROVE, GV_PROFILE_SELF_VIEW, GV_PROFILE_MANAGE |
| **P3 – Danh mục Đào tạo nền** | PLAN-01..02 | 8 | MASTER_VIEW, MASTER_ORG_MANAGE, MASTER_CVHT_ASSIGN, MASTER_ROOM_HOLIDAY_MANAGE, MASTER_COURSE_MANAGE, MASTER_SYLLABUS_MANAGE, MASTER_CTK_MANAGE, MASTER_SEMESTER_CC_MANAGE |
| **P4 – Mở lớp, TKB & ĐKHP** | PLAN-03..04, REG-01..02 | 8 | LHP_OPEN_SCHEDULE, LHP_ASSIGN_GV, DAYBU_REQUEST, DAYBU_APPROVE, DKHP_PERIOD_CONFIG, DKHP_REGISTER_SELF, LHP_CANCEL_REQUEST, LHP_CANCEL_APPROVE |
| **P5 – Tài chính & VietQR** | FIN-01..03, CTSV-02 | 8 | FIN_FEE_CONFIG, BHYT_SUBMIT_SELF, BHYT_EXEMPT_APPROVE, FIN_DEBT_SELF_VIEW, FIN_VIETQR_SUBMIT, FIN_VIETQR_RECONCILE, FIN_REFUND_PROCESS, FIN_PAYROLL_SETTLE |
| **P6 – Điểm danh & Khảo thí** | ACA-01, EXAM-01..05 | 10 | ATTENDANCE_MANAGE, GRADE_QTGK_MANAGE, EXAM_NOMINATE_GV, EXAM_ROOM_PHACH_MANAGE, EXAM_PHACH_GRADE, EXAM_MERGE_PUBLISH, APPEAL_SUBMIT_SELF, APPEAL_PROCESS, GRADE_UNLOCK_REQUEST, GRADE_UNLOCK_APPROVE |
| **P7 – CTSV, KL, TN & BI** | CTSV-01/03, GRAD-01..02, EXEC-01 | 15 | CTSV_DISCIPLINE_MANAGE, CTSV_RESIDENCE_SUBMIT, CTSV_ACTIVITY_MANAGE, DRL_SELF_SUBMIT, DRL_CVHT_APPROVE, DRL_CTSV_LOCK, CERT_SUBMIT_SELF, CERT_VERIFY_ISSUE, ACAD_EVAL_RUN, ACAD_EVAL_TPDT_APPROVE, ACAD_EVAL_BGH_DECIDE, THESIS_MANAGE, THESIS_GV_GRADE, GRAD_EVAL_RUN, DASHBOARD_BI_VIEW |
| **TỔNG** | **30 dòng RBAC (BRD v2.6)** | **68** | **68 mã quyền nguyên tử nạp bảng QUYEN_HAN, bảo vệ 100% 106 Endpoint API-001 – API-106.** |

## 1.6. Danh mục tổng hợp 54 Màn hình (SCR) & 106 Endpoint RESTful (API)

Bảng tổng hợp dưới đây khóa 100% định danh 54 màn hình (SCR-001 – SCR-054) và 106 Endpoint RESTful (API-001 – API-106) tương ứng với 44 Use Case (UC-01 – UC-44), đồng bộ tuyệt đối với 3 Sơ đồ Tuần tự (SSD-01, SSD-02, SSD-03) trong SRS v1.2.

**Bảng 1.6. Danh mục ánh xạ 44 Use Case <-> 54 Màn hình (SCR) <-> 106 Endpoint (API)**

| Mã UC | Ch. | Mã & Tên Màn hình (SCR-001 – SCR-054) | Cổng | Mã & Endpoint RESTful (API-001 – API-106) |
| --- | --- | --- | --- | --- |
| **UC-01** | Ch.2 | SCR-001 Đăng nhập; SCR-002 Đổi mật khẩu | HTML/JS & MVC | API-001 POST /api/v1/auth/login; API-002 POST /api/v1/auth/logout; API-003 PUT /api/v1/auth/change-password; API-004 GET /api/v1/auth/me |
| **UC-02** | Ch.2 | SCR-003 Quên mật khẩu & Xác thực OTP | HTML/JS & MVC | API-005 POST /api/v1/auth/forgot-password/otp; API-006 POST /api/v1/auth/forgot-password/reset |
| **UC-03** | Ch.2 | SCR-004 Danh mục CBNV; SCR-005 Cấp TK hàng loạt | Admin MVC | API-007 GET/POST/PUT /api/v1/admin/staff; API-008 POST /api/v1/admin/staff/import; API-009 POST /api/v1/admin/accounts/provision-requests & /bulk-provision; API-010 PATCH /api/v1/admin/accounts/{maTK}/status |
| **UC-04** | Ch.2 | SCR-006 Vai trò & Quyền; SCR-007 Gán kiêm nhiệm | Admin MVC | API-011 GET/POST/PUT /api/v1/admin/roles; API-012 PUT /api/v1/admin/roles/{maRole}/permissions; API-013 PUT /api/v1/admin/accounts/{maTK}/roles |
| **UC-05** | Ch.2 | SCR-008 Khung TB PDF 2 tab; SCR-009 Quản trị TB | HTML/JS & MVC | API-014 GET /api/v1/notifications; API-015 POST/PUT /api/v1/notifications; API-016 PATCH /api/v1/notifications/{id}/visibility; API-017 GET /api/v1/files/{guid} |
| **UC-06** | Ch.2 | SCR-010 AUDIT_LOG (Read-only); SCR-011 Sao lưu | Admin MVC | API-018 GET /api/v1/admin/audit-logs; API-019 GET/POST /api/v1/admin/backups |
| **UC-07** | Ch.2 | SCR-012 Cổng Migration 6 bước Go-live | Admin MVC | API-020 POST /api/v1/migration/step/{1..6}/import; API-021 POST /api/v1/migration/recalculate-cpa; API-022 POST /api/v1/migration/lock |
| **UC-08** | Ch.3 | SCR-013 Quản lý & Import Hồ sơ gốc SV | Admin MVC | API-023 GET/POST/PUT /api/v1/students; API-024 POST /api/v1/students/import; API-025 GET /api/v1/students/import-template; API-009 POST /api/v1/admin/accounts/provision-requests |
| **UC-09** | Ch.3 | SCR-014 Hồ sơ cá nhân SV (Read-only 100%) | Web HTML/JS | API-026 GET /api/v1/students/me/profile |
| **UC-10** | Ch.3 | SCR-015 Theo dõi Lớp chủ nhiệm (CVHT) | Web HTML/JS | API-027 GET /api/v1/advisors/me/classes; API-028 GET /api/v1/advisors/classes/{maLopHC}/students |
| **UC-11** | Ch.3 | SCR-016 Lập & Duyệt sửa tay Trạng thái HV | Admin MVC | API-029 POST /api/v1/student-status-requests; API-030 GET /api/v1/approvals?type=STATUS_CHANGE (+ API-077) |
| **UC-12** | Ch.3 | SCR-017 Quản lý GV (Nhân sự); SCR-018 Hồ sơ GV | MVC & HTML/JS | API-031 GET/POST/PUT /api/v1/lecturers; API-032 POST /api/v1/lecturers/import; API-033 GET /api/v1/lecturers/me/profile; API-009 POST /api/v1/admin/accounts/provision-requests |
| **UC-13** | Ch.4 | SCR-019 Quản lý Khoa, Ngành & Lớp HC | Admin MVC | API-034 /api/v1/faculties; API-035 /api/v1/majors; API-036 /api/v1/admin-classes |
| **UC-14** | Ch.4 | SCR-020 Phân công & Chuyển đổi CVHT | Admin MVC | API-037 PUT /api/v1/admin-classes/{maLopHC}/advisor |
| **UC-15** | Ch.4 | SCR-021 Danh mục Phòng học & Lịch nghỉ Lễ | Admin MVC | API-038 /api/v1/rooms; API-039 GET/PUT /api/v1/semesters/{maHK}/holidays |
| **UC-16** | Ch.4 | SCR-022 Môn học, Đề cương PDF & Tỷ trọng | MVC & HTML/JS | API-040 /api/v1/courses; API-041 POST /api/v1/courses/{maMon}/syllabus |
| **UC-17** | Ch.4 | SCR-023 Quản trị CTK; SCR-024 Tra cứu CTK (SV) | MVC & HTML/JS | API-042 GET/POST /api/v1/curricula; API-043 POST /api/v1/curricula/{maCTK}/clone; API-044 GET /api/v1/students/me/curriculum |
| **UC-18** | Ch.4 | SCR-025 Năm học–Học kỳ & DM Chứng chỉ ĐR | Admin MVC | API-045 /api/v1/semesters; API-046 /api/v1/certificate-types |
| **UC-19** | Ch.5 | SCR-026 Mở Lớp học phần, Xếp phòng & TKB | Admin MVC | API-047 /api/v1/course-sections; API-048 POST /api/v1/course-sections/check-conflict |
| **UC-20** | Ch.5 | SCR-027 Phân công Giảng viên dạy (GVK) | Admin MVC | API-049 PUT /api/v1/course-sections/{maLHP}/assign-lecturer |
| **UC-21** | Ch.5 | SCR-028 TKB & Lập Dạy bù; SCR-029 Duyệt Dạy bù | HTML/JS & MVC | API-050 GET /api/v1/timetables/me; API-051 POST /api/v1/makeup-classes; API-052 POST /api/v1/makeup-classes/{id}/decide |
| **UC-22** | Ch.5 | SCR-030 Cấu hình 2 Đợt ĐKHP & Chốt sổ HK | Admin MVC | API-053 PUT /api/v1/semesters/{maHK}/registration-periods; API-054 POST /api/v1/semesters/{maHK}/lock-registrations |
| **UC-23** | Ch.5 | SCR-031 Đăng ký & Hủy học phần tín chỉ (SV) | Web HTML/JS | API-055 GET /api/v1/registrations/open-sections; API-056 POST /api/v1/registrations; API-057 PUT /api/v1/registrations/{maDK}/cancel |
| **UC-24** | Ch.5 | SCR-032 Lập & Duyệt Hủy lớp / Mở đặc thù | Admin MVC | API-058 GET /api/v1/course-sections/under-enrolled; API-059 POST /api/v1/course-sections/cancel-requests (+ API-077) |
| **UC-25** | Ch.6 | SCR-033 Biểu phí tín chỉ, BHYT & Thù lao GV | Admin MVC | API-060 GET/PUT /api/v1/finance/semesters/{maHK}/fee-config |
| **UC-26** | Ch.6 | SCR-034 Nộp thẻ BHYT (SV); SCR-035 Duyệt (CTSV) | HTML/JS & MVC | API-061 POST /api/v1/health-insurance/me; API-062 POST /api/v1/health-insurance/{maPhieu}/decide; API-063 POST /api/v1/finance/policy-exemptions |
| **UC-27** | Ch.6 | SCR-036 Công nợ, Sinh VietQR & Tải Biên lai PDF | Web HTML/JS | API-064 GET/PATCH /api/v1/finance/me/debts (và /debts/{maCongNo}/bhtn); API-065 POST /api/v1/vietqr-transactions/generate; API-066 POST /api/v1/vietqr-transactions/{id}/receipt; API-067 GET /api/v1/finance/debts/{maCongNo}/receipt-pdf |
| **UC-28** | Ch.6 | SCR-037 Hàng đợi Đối soát sao kê VietQR 24h LV | Admin MVC | API-068 GET /api/v1/vietqr-transactions/pending; API-069 POST /api/v1/vietqr-transactions/{id}/reconcile |
| **UC-29** | Ch.6 | (Background Scheduler – Không có UI) | Java Job | API-070 Internal Jobs: scanOverdueFeeLock00h() & markOverdue24hWorkingHours() |
| **UC-30** | Ch.6 | SCR-038 Phiếu Hoàn phí & Quyết toán thù lao GV | MVC & HTML/JS | API-071 GET/POST /api/v1/finance/refunds/{id}/process; API-072 GET /api/v1/finance/payroll/export |
| **UC-31** | Ch.7 | SCR-039 Điểm danh từng buổi & Khóa buổi cuối | Web HTML/JS | API-073 GET/POST /api/v1/course-sections/{maLHP}/attendance; API-074 POST /api/v1/course-sections/{maLHP}/attendance/lock |
| **UC-32** | Ch.7 | SCR-040 Nhập & Khóa Điểm QT, GK (GV) | Web HTML/JS | API-075 PUT /api/v1/course-sections/{maLHP}/grades/midterm; API-076 POST /api/v1/course-sections/{maLHP}/grades/midterm/lock |
| **UC-33** | Ch.7 | SCR-041 Đề cử GV coi/chấm thi & Giao đề (GVK) | Admin MVC | API-078 POST /api/v1/exams/nominations; API-079 PATCH /api/v1/exams/{maLHP}/paper-handover |
| **UC-34** | Ch.7 | SCR-042 Điều phối Khảo thí; SCR-043 Lịch thi SV | MVC & HTML/JS | API-080 POST /api/v1/exams/eligibility/run; API-081 POST /api/v1/exams/bags/generate-phach; API-082 PUT /api/v1/exams/bags/{maTui}/assign-grader; API-083 GET /api/v1/students/me/exam-schedules |
| **UC-35** | Ch.7 | SCR-044 Chấm & Khóa điểm Túi phách ẩn danh | Web HTML/JS | API-084 GET/PUT /api/v1/exams/bags/{maTui}/grades; API-085 POST /api/v1/exams/bags/{maTui}/lock |
| **UC-36** | Ch.7 | SCR-045 Ghép phách & Công bố; SCR-046 Bảng điểm | MVC & HTML/JS | API-086 POST /api/v1/exams/course-sections/{maLHP}/merge-publish; API-087 GET /api/v1/students/me/transcript |
| **UC-37** | Ch.7 | SCR-047 Đơn phúc khảo & Mở khóa Sửa điểm BKN | HTML/JS & MVC | API-088 GET/POST/PATCH /api/v1/grade-appeals; API-089 POST /api/v1/grade-appeals/unlock-requests; API-077 POST /api/v1/approvals/{maToTrinh}/decide |
| **UC-38** | Ch.8 | SCR-048 Sàn 70đ, SHCD/SK, Cư trú & HĐ CTXH | MVC & HTML/JS | API-090 POST /api/v1/ctsv/discipline/import; API-091 POST /api/v1/ctsv/residence/me; API-092 /api/v1/ctsv/activities (+ participants/import) |
| **UC-39** | Ch.8 | SCR-049 Đánh giá ĐRL 3 cấp (5 tiêu chí) | HTML/JS & MVC | API-093 GET/PUT /api/v1/drl/me; API-094 POST /api/v1/drl/{maPhieu}/cvht-decide; API-095 POST /api/v1/drl/semesters/{maHK}/ctsv-lock |
| **UC-40** | Ch.8 | SCR-050 Nộp/Hậu kiểm Chứng chỉ QT & Nội bộ | HTML/JS & MVC | API-096 POST /api/v1/certificates/me; API-097 POST /api/v1/certificates/{id}/verify; API-098 POST /api/v1/certificates/internal-issue (+ API-077) |
| **UC-41** | Ch.8 | SCR-051 Xét Học vụ, Học bổng & Tiền tốt nghiệp | Admin MVC | API-099 POST /api/v1/evaluations/run (maHocKy bắt buộc cho CBHV/Thôi học/HB; tùy chọn cho Tiền TN) (+ API-077) |
| **UC-42** | Ch.8 | SCR-052 Quản lý Đợt KL (mặc định T5/T11, mở rộng 1..12), ĐK & Chấm 3 điểm | MVC & HTML/JS | API-100 /api/v1/theses/batches; API-101 POST /api/v1/theses/registrations; API-102 PATCH .../defense-eligibility; API-103 PUT .../grades |
| **UC-43** | Ch.8 | SCR-053 Xét Công nhận Tốt nghiệp 4 ĐK & QĐ TN | MVC & HTML/JS | API-104 POST /api/v1/graduations/batches/{maDotXetTN}/run; API-105 GET /api/v1/students/me/graduation-progress (+ API-077) |
| **UC-44** | Ch.8 | SCR-054 Dashboard BI điều hành toàn trường | Admin MVC | API-106 GET /api/v1/analytics/dashboard-bi |

# CHƯƠNG 2. ĐẶC TẢ PHÂN HỆ 1 – TÀI KHOẢN, RBAC ĐỘNG, THÔNG BÁO PDF & MIGRATION (UC-01 – UC-07)

## 2.1. UC-01: Đăng nhập, Đăng xuất & Đổi mật khẩu

| Mã Use Case | UC-01 | Mã Màn hình (SCR) | SCR-001 (Đăng nhập), SCR-002 (Đổi mật khẩu) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS & Admin MVC BFF | **Tác nhân (Actors)** | 10 Tác nhân (Người dùng) |
| **Mã quyền (MaQuyen)** | Công khai (Login), AUTH_SELF_PWD (Đổi MK) | **Tham chiếu BRD/SRS** | FR-COMMON-01/02, AUTH-01, BR-01, BR-23, NFR-01, SSD-01, AC-01/23/26 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Tài khoản đã tồn tại trong bảng TAI_KHOAN (do Quản trị viên IT cấp sẵn; hệ thống tuyệt đối không mở tự đăng ký tài khoản).
- **Hậu điều kiện:** Cấp phiên hợp lệ (Bearer JWT trực tiếp cho Web HTML/JS; Cookie HttpOnly/Secure/SameSite=Lax + JWT nội bộ trong Session server cho Admin MVC BFF). Nếu CoKhoaCongHocPhi = 1 chỉ cấp phạm vi FINANCE_ONLY; nếu CoDoiMK = 0 ép chuyển sang SCR-002. Đổi MK thành công cập nhật MatKhauHash (BCrypt) và đặt CoDoiMK = 1.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-001 (Đăng nhập), SCR-002 (Đổi mật khẩu))

***Hình 2.1.*** *Wireframe SCR-001 / SCR-003 – Giao diện Đăng nhập (2 cổng) & Khôi phục mật khẩu OTP Email trường*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **username (MaTaiKhoan)** | Textbox | Có | VARCHAR(20) | Không rỗng, cắt khoảng trắng đầu/cuối, không chứa ký tự đặc biệt. |
| **password** | Password Input | Có | VARCHAR(64) | Bắt buộc nhập; đối chiếu mã băm BCrypt với TAI_KHOAN.MatKhauHash. |
| **currentPassword (SCR-002)** | Password Input | Có | VARCHAR(64) | Bắt buộc trùng khớp MatKhauHash hiện tại khi đổi mật khẩu. |
| **newPassword (SCR-002)** | Password Input | Có | VARCHAR(64) | Thỏa VAL-02 (8–64 ký tự, gồm chữ hoa, chữ thường, chữ số và khác mật khẩu cũ). |
| **confirmPassword (SCR-002)** | Password Input | Có | VARCHAR(64) | Bắt buộc trùng khớp hoàn toàn với newPassword. |
| **__RequestVerificationToken** | Hidden (MVC) | Có (MVC) | Anti-Forgery Token | Bắt buộc hợp lệ trên mọi POST/PUT ở cổng Admin MVC BFF (NFR-01). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính (Đăng nhập – khớp SSD-01):** (1) Người dùng nhập username, password và bấm Đăng nhập; (2) Với Admin MVC BFF, máy chủ MVC kiểm tra CSRF Token rồi chuyển tiếp POST /api/v1/auth/login kèm X-Forwarded-For: ClientIP; (3) Java Core API kiểm tra IP Rate-Limit (<= 10 lần sai/phút/IP); (4) Truy vấn TAI_KHOAN kiểm tra TrangThaiTK == 'Đang hoạt động' và đối chiếu BCrypt; (5) Nếu CoKhoaCongHocPhi == 0, JOIN TAI_KHOAN_VAI_TRO & VAI_TRO_QUYEN_HAN hợp nhất MaRole[] & MaQuyen[]; (6) Cấp JWT (Idle 60p SV / 30p CBNV–GV, Absolute 8h); MVC lưu JWT vào Session server và trả 302 Redirect + Set-Cookie.
- **Luồng rẽ nhánh (Khóa cổng học phí & Đổi MK lần đầu):** Nếu CoKhoaCongHocPhi = 1 (BR-23), vẫn trả 200 OK kèm feeLocked: true, scope: 'FINANCE_ONLY' và điều hướng cưỡng bức vào SCR-036 Tài chính (chỉ xem công nợ, nộp VietQR & Đăng xuất; mọi API khác trả ERR-AUTH-006). Nếu CoDoiMK = 0, ép chuyển hướng sang SCR-002 để đổi mật khẩu mặc định.
- **Luồng ngoại lệ:** Vượt > 10 lần sai/phút/IP -> tạm chặn IP 60 giây trả ERR-AUTH-003 (429, không khóa tài khoản). Sai mật khẩu -> tăng bộ đếm IP, trả ERR-AUTH-001 (401). Tài khoản Đã vô hiệu hóa -> ERR-AUTH-002 (403). Phiên hết hạn -> ERR-AUTH-007 (401).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-001 POST /api/v1/auth/login; API-002 POST /api/v1/auth/logout; API-003 PUT /api/v1/auth/change-password; API-004 GET /api/v1/auth/me
- **Tác động CSDL (ERD v7.1):** Đọc TAI_KHOAN, TAI_KHOAN_VAI_TRO, VAI_TRO, VAI_TRO_QUYEN_HAN, QUYEN_HAN; Ghi TAI_KHOAN(MatKhauHash, CoDoiMK) khi đổi MK.

| **Mẫu JSON Response – API-001 POST /api/v1/auth/login (200 OK):**<br>{<br>  "success": true, "code": "OK", "message": "Đăng nhập thành công.",<br>  "data": {<br>    "accessToken": "eyJhbGciOiJSUzI1NiIs...", "idleTimeoutMinutes": 60, "absoluteTimeoutHours": 8,<br>    "maTaiKhoan": "DH52302228", "roles": ["ROLE_SINHVIEN"], "permissions": ["AUTH_SELF_PWD", "SV_PROFILE_SELF_VIEW"],<br>    "forceChangePassword": false, "feeLocked": false, "scope": "FULL"<br>  },<br>  "timestamp": "2026-11-20T08:05:12+07:00"<br>} |
| --- |

## 2.2. UC-02: Khôi phục mật khẩu bằng OTP qua Email trường (10 phút)

| Mã Use Case | UC-02 | Mã Màn hình (SCR) | SCR-003 (Quên mật khẩu & Xác thực OTP) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS & Admin MVC BFF | **Tác nhân (Actors)** | 10 Tác nhân, <<external>> SMTP Email trường |
| **Mã quyền (MaQuyen)** | Công khai (chưa đăng nhập) | **Tham chiếu BRD/SRS** | FR-COMMON-02, AUTH-01, BR-01, NFR-01, Mục 7.14 BRD, AC-01 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Tài khoản tồn tại trong TAI_KHOAN ở trạng thái Đang hoạt động và khớp đúng EmailTruong (@stu.edu.vn).
- **Hậu điều kiện:** Sinh mã OTP 6 chữ số (lưu băm MaOTPHash, HanOTP = NOW + 10 phút, SoLanSaiOTP = 0) gửi qua SMTP TLS. Sau khi xác thực thành công: cập nhật MatKhauHash (BCrypt), đặt CoDoiMK = 1 và xóa rỗng MaOTPHash.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-003 (Quên mật khẩu & Xác thực OTP))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maTaiKhoan** | Textbox | Có | VARCHAR(20) | Không rỗng; tồn tại trong TAI_KHOAN và TrangThaiTK = 'Đang hoạt động'. |
| **emailTruong** | Email Input | Có | VARCHAR(100) | Thỏa VAL-04 (@stu.edu.vn), khớp chính xác TAI_KHOAN.EmailTruong. |
| **otpCode** | OTP Input (6 ô) | Có (Bước 2) | CHAR(6) | Thỏa VAL-03 (^[0-9]{6}$), khớp BCrypt MaOTPHash, NOW <= HanOTP và SoLanSaiOTP < 5. |
| **newPassword** | Password Input | Có (Bước 2) | VARCHAR(64) | Thỏa VAL-02 (8–64 ký tự, hoa/thường/số). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Bước 1 (Yêu cầu OTP – API-005):** (1) Người dùng nhập maTaiKhoan + emailTruong bấm Gửi mã OTP; (2) API kiểm tra Rate-Limit (Cooldown 60s, <=3/15p, <=5/24h theo tài khoản và <=10/15p/IP); (3) Sinh mã OTP 6 số, lưu băm BCrypt vào TAI_KHOAN (HanOTP = +10 phút, SoLanSaiOTP = 0), gửi email qua SMTP Relay cổng 587/465 (thử lại tối đa 2 lần, Exponential Backoff 3 giây).
- **Luồng chính – Bước 2 (Đặt lại mật khẩu – API-006):** (1) Người dùng nhập otpCode + newPassword; (2) API kiểm tra hiệu lực <= 10 phút, SoLanSaiOTP < 5 và khớp BCrypt; (3) Cập nhật MatKhauHash, CoDoiMK = 1, đặt MaOTPHash = NULL, HanOTP = NULL.
- **Luồng ngoại lệ:** Vượt Cooldown 60s hoặc hạn mức OTP -> ERR-AUTH-005 (429). Tài khoản vô hiệu hóa -> ERR-AUTH-002 (403). Nhập sai OTP -> tăng SoLanSaiOTP += 1; nếu sai lần thứ 5 hoặc quá 10 phút lập tức vô hiệu hóa mã (MaOTPHash = NULL) và trả ERR-AUTH-004 (400). Lỗi SMTP sau 2 lần retry -> ERR-SYS-001 (503).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-005 POST /api/v1/auth/forgot-password/otp; API-006 POST /api/v1/auth/forgot-password/reset
- **Tác động CSDL (ERD v7.1):** Đọc/Ghi TAI_KHOAN(MaOTPHash, HanOTP, SoLanSaiOTP, MatKhauHash, CoDoiMK).

## 2.3. UC-03: Nạp Danh mục CBNV & Khởi tạo tài khoản hàng loạt

| Mã Use Case | UC-03 | Mã Màn hình (SCR) | SCR-004 (Danh mục CBNV), SCR-005 (Cấp TK hàng loạt) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Quản trị viên IT (ROLE_ADMIN_IT) |
| **Mã quyền (MaQuyen)** | USER_CBNV_MANAGE, USER_BULK_CREATE | **Tham chiếu BRD/SRS** | FR-IT-01, FR-IT-02, AUTH-02, BR-01, BR-22, NFR-02, AC-01/22 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** IT đã đăng nhập hợp lệ qua MVC BFF; danh mục KHOA và 7 vai trò nhân viên đã được khởi tạo trong VAI_TRO.
- **Hậu điều kiện:** Tạo đồng bộ TAI_KHOAN (mật khẩu mặc định băm BCrypt, CoDoiMK = 0), CAN_BO_NHAN_VIEN, TAI_KHOAN_VAI_TRO và ghi AUDIT_LOG. Khi CBNV chuyển Đã nghỉ, tài khoản tự động chuyển Đã vô hiệu hóa.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-004 (Danh mục CBNV), SCR-005 (Cấp TK hàng loạt))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maCBNV** | Textbox | Có | VARCHAR(20) | Duy nhất (UNIQUE), dùng làm MaTaiKhoan đăng nhập. |
| **hoTen** | Textbox | Có | NVARCHAR(100) | Không rỗng, 2–100 ký tự. |
| **emailTruong** | Email Input | Có | VARCHAR(100) | Thỏa VAL-04, UNIQUE; đổi Email chỉ do IT thực hiện theo văn bản và bắt buộc ghi AUDIT_LOG. |
| **phongBan / chucDanh** | Textbox | Có / Không | NVARCHAR(100/50) | phongBan bắt buộc; chucDanh tùy chọn. |
| **maRole** | Dropdown | Có | VARCHAR(30) | Chỉ cho phép chọn trong 7 Role nhân viên (GVK, CV.ĐT, TP.ĐT, KT, CTSV, BGH, IT). |
| **maKhoa** | Dropdown | Có ĐK | VARCHAR(10) | Bắt buộc nếu maRole == ROLE_GIAOVUKHOA; để NULL với 6 Role cấp Trường. |
| **trangThaiCongTac** | Select | Có | NVARCHAR(30) | Thuộc {'Đang công tác', 'Đã nghỉ'} (xóa mềm BR-22). |
| **excelFile (Import)** | File Upload | Có (Import) | .xlsx (OOXML) | Thỏa VAL-11: <= 5MB, <= 1.000 dòng/lần nạp (Partial Commit + BaoCaoDongLoi.xlsx). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính (Nạp CBNV & Cấp TK hàng loạt SV/GV):** (1) Tại SCR-004, IT thêm tay (API-007) hoặc upload danh sách CBNV (API-008) theo cơ chế Partial Commit -> Transaction INSERT TAI_KHOAN (CoDoiMK=0) + CAN_BO_NHAN_VIEN + TAI_KHOAN_VAI_TRO + AUDIT_LOG; (2) Sau khi P.ĐT nạp hồ sơ tân SV (UC-08) hoặc GV mới (UC-12), hệ thống tự khởi tạo dòng chờ (MatKhauHash=NULL, TrangThaiTK='Đã vô hiệu hóa') và cho phép P.ĐT gửi yêu cầu cấp tài khoản (tái sử dụng TO_TRINH_PHE_DUYET với LoaiToTrinh='YEU_CAU_CAP_TK'); (3) Tại SCR-005, IT lọc danh sách SV/GV chờ cấp và chạy API-009 khởi tạo mật khẩu BCrypt, gán Role và kích hoạt Đang hoạt động hàng loạt kèm AUDIT_LOG; (4) Khi CBNV chuyển Đã nghỉ (API-010), tài khoản tự động chuyển Đã vô hiệu hóa.
- **Luồng ngoại lệ:** Trùng MaCBNV/Email -> ERR-DATA-001 (409). Thiếu MaKhoa cho Giáo vụ Khoa hoặc gán sai nhóm Role -> ERR-VAL-001 (400). Sai định dạng hoặc > 5MB / > 1.000 dòng -> ERR-FILE-001, ERR-FILE-002. Thử xóa cứng -> ERR-DATA-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-007 GET/POST/PUT /api/v1/admin/staff; API-008 POST /api/v1/admin/staff/import; API-009 POST /api/v1/admin/accounts/provision-requests & /bulk-provision; API-010 PATCH /api/v1/admin/accounts/{maTK}/status
- **Tác động CSDL (ERD v7.1):** Đọc KHOA, VAI_TRO, SINH_VIEN, GIANG_VIEN; Ghi TAI_KHOAN, CAN_BO_NHAN_VIEN, TAI_KHOAN_VAI_TRO, TO_TRINH_PHE_DUYET, AUDIT_LOG (Atomic Transaction).

## 2.4. UC-04: Quản lý Vai trò, Quyền hạn (RBAC động) & Gán kiêm nhiệm

| Mã Use Case | UC-04 | Mã Màn hình (SCR) | SCR-006 (Vai trò & Quyền hạn), SCR-007 (Gán kiêm nhiệm) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Quản trị viên IT (ROLE_ADMIN_IT) |
| **Mã quyền (MaQuyen)** | RBAC_ROLE_MANAGE | **Tham chiếu BRD/SRS** | FR-IT-01/02, AUTH-02, BR-01, BR-22, NFR-06, Mục 4.1 CSDL v3, AC-01/22 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Danh mục quyền nguyên tử đã được nạp sẵn trong bảng QUYEN_HAN.
- **Hậu điều kiện:** Vai trò mới, thay đổi ma trận quyền (VAI_TRO_QUYEN_HAN) hoặc gán đa vai trò kiêm nhiệm (TAI_KHOAN_VAI_TRO) có hiệu lực ngay mà không phải sửa mã nguồn Backend; bắt buộc ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-006 (Vai trò & Quyền hạn), SCR-007 (Gán kiêm nhiệm))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maRole** | Textbox | Có | VARCHAR(30) | Tiền tố ROLE_, chữ in hoa và gạch dưới, UNIQUE (ERR-DATA-001). |
| **tenVaiTro / moTa** | Textbox / Textarea | Có / Không | NVARCHAR(100/255) | tenVaiTro không rỗng. |
| **trangThai** | Select | Có | NVARCHAR(30) | {'Đang áp dụng', 'Ngừng áp dụng'} (xóa mềm BR-22). |
| **maQuyenList[]** | Checkbox Tree (7 nhóm) | Có | ARRAY<VARCHAR(50)> | Mọi mã quyền phải tồn tại trong bảng QUYEN_HAN. |
| **maRoleList[] (SCR-007)** | Multi-select | Có | ARRAY<VARCHAR(30)> | Chỉ gán các vai trò Đang áp dụng; PK(MaTaiKhoan, MaRole) chống gán trùng. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Tại SCR-006, IT tạo vai trò mới (VD: tách ROLE_KHAOTHI) hoặc sửa cấu hình quyền trên cây 7 nhóm BFD rồi bấm Lưu (API-011, API-012); (2) Tại SCR-007, IT chọn tài khoản người dùng (VD: Giảng viên kiêm Cố vấn học tập), gán đồng thời nhiều vai trò hoặc thu hồi vai trò (cập nhật TAI_KHOAN_VAI_TRO.TrangThai = 'Thu hồi' thay vì xóa cứng – API-013); (3) Backend lưu toàn bộ trong Transaction và ghi JSON cũ/mới vào AUDIT_LOG.
- **Luồng ngoại lệ:** Thu hồi quyền RBAC_ROLE_MANAGE của tài khoản IT duy nhất đang hoạt động -> ERR-VAL-001 (400). Cố xóa cứng vai trò -> ERR-DATA-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-011 GET/POST/PUT /api/v1/admin/roles; API-012 PUT /api/v1/admin/roles/{maRole}/permissions; API-013 PUT /api/v1/admin/accounts/{maTK}/roles
- **Tác động CSDL (ERD v7.1):** Đọc QUYEN_HAN, TAI_KHOAN; Ghi VAI_TRO, VAI_TRO_QUYEN_HAN, TAI_KHOAN_VAI_TRO, AUDIT_LOG (Transaction).

## 2.5. UC-05: Quản lý & Tra cứu Khung Thông báo PDF 2 cấp (Trường / Khoa)

| Mã Use Case | UC-05 | Mã Màn hình (SCR) | SCR-008 (Khung TB PDF 2 tab), SCR-009 (Quản trị TB PDF) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS & Admin MVC BFF | **Tác nhân (Actors)** | CV.PĐT, Giáo vụ Khoa (Đăng/Ẩn); 10 Tác nhân (Xem) |
| **Mã quyền (MaQuyen)** | NOTI_VIEW, NOTI_SCHOOL_MANAGE, NOTI_FACULTY_MANAGE | **Tham chiếu BRD/SRS** | FR-COMMON-03, NOTI-01/02, BR-04, BR-22, NFR-02, AC-04/22 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Người đăng có quyền cấp Trường hoặc cấp Khoa. Người xem không bị khóa cổng học phí (SV Bảo lưu/Thôi học/Đã tốt nghiệp có ConNo = 0đ vẫn được xem).
- **Hậu điều kiện:** Tệp .pdf lưu bằng tên GUID; bản ghi lưu vào THONG_BAO ở trạng thái Hiển thị, tin ghim xếp lên đầu đúng tab Cấp Trường hoặc Cấp Khoa.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-008 (Khung TB PDF 2 tab), SCR-009 (Quản trị TB PDF))

***Hình 2.2.*** *Wireframe SCR-008 / SCR-009 – Giao diện Khung Thông báo PDF 2 tab (Phòng Đào tạo / Khoa)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **tieuDe** | Textbox | Có | NVARCHAR(250) | Không rỗng, 5–250 ký tự. |
| **pdfFile** | File Upload | Có (Tạo) | .pdf (%PDF-) | Thỏa VAL-09: kiểm tra Magic Bytes %PDF-, dung lượng <= 10MB, đổi tên lưu FilePDF_GUID. |
| **coGhimTin** | Checkbox | Không | BIT | Mặc định 0; nếu = 1 ưu tiên hiển thị đầu danh sách. |
| **capThongBao / maKhoa** | Read-only (Server-set) | Tự động | NVARCHAR(20) / VARCHAR(10) | Gán cứng từ JWT Claims (bỏ qua payload client): CV.PĐT -> Cấp Trường (MaKhoa=NULL); GVK -> Cấp Khoa (MaKhoa=JWT.maKhoa). |
| **trangThai** | Toggle | Có | NVARCHAR(20) | {'Hiển thị', 'Đã ẩn'} (cấm xóa cứng BR-22). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Đăng & Ẩn thông báo (SCR-009):** (1) CV.PĐT hoặc GVK nhập tiêu đề, chọn tệp .pdf, tùy chọn ghim tin và gửi API-015 (multipart/form-data); (2) API kiểm tra Magic Bytes %PDF- và <= 10MB, lưu tệp GUID, trích cứng CapThongBao & MaKhoa từ phiên đăng nhập rồi INSERT THONG_BAO; (3) Khi cần gỡ tin, gọi API-016 chuyển trạng thái sang Đã ẩn.
- **Luồng chính – Tra cứu 2 tab (SCR-008):** (1) Người dùng mở Khung thông báo 2 tab (Phòng Đào tạo / Khoa) gọi API-014 (sắp xếp CoGhimTin DESC, NgayDang DESC); (2) Nhấp tiêu đề -> gọi API-017 mở trực tiếp tệp PDF ở tab mới bằng Built-in PDF Viewer trình duyệt.
- **Luồng ngoại lệ:** Đổi đuôi .docx/.jpg thành .pdf -> chặn ngay bằng %PDF- trả ERR-FILE-001 (400, AC-04). Tệp > 10MB -> ERR-FILE-002 (400). GVK cố đăng/sửa tin Khoa khác hoặc Cấp Trường -> ERR-RBAC-003 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-014 GET /api/v1/notifications; API-015 POST/PUT /api/v1/notifications; API-016 PATCH /api/v1/notifications/{id}/visibility; API-017 GET /api/v1/files/{guid}
- **Tác động CSDL (ERD v7.1):** Đọc KHOA; Đọc/Ghi THONG_BAO; Ghi Private/Document File Storage (GUID).

## 2.6. UC-06: Tra cứu Nhật ký kiểm toán (AUDIT_LOG) & Sao lưu / Phục hồi

| Mã Use Case | UC-06 | Mã Màn hình (SCR) | SCR-010 (AUDIT_LOG – Chỉ đọc), SCR-011 (Sao lưu & Phục hồi) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Quản trị viên IT (Tra cứu & Sao lưu); TP.ĐT, Ban Giám hiệu (Chỉ xem Log) |
| **Mã quyền (MaQuyen)** | AUDIT_VIEW, BACKUP_MANAGE | **Tham chiếu BRD/SRS** | FR-IT-01, AUTH-03, NFR-06, NFR-07, AC-26 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Người dùng có quyền AUDIT_VIEW hoặc BACKUP_MANAGE.
- **Hậu điều kiện:** Hiển thị/xuất báo cáo nhật ký kiểm toán ở chế độ chỉ đọc (Append-only); kích hoạt sao lưu/snapshot SQL Server thành công đạt chuẩn RPO <= 15 phút, RTO <= 2 giờ.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-010 (AUDIT_LOG – Chỉ đọc), SCR-011 (Sao lưu & Phục hồi))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **fromDate / toDate** | DateTime Pickers | Không | ISO-8601 (+07:00) | Thỏa VAL-01; fromDate <= toDate, khoảng tra cứu tối đa 90 ngày/lần. |
| **loaiNghiepVu / tenBang** | Dropdowns | Không | NVARCHAR(50) | Lọc theo nghiệp vụ (Sửa điểm, Hủy lớp, Đổi TT SV, VietQR, RBAC, Tốt nghiệp, Migration). |
| **nguoiThucHien / maBanGhi** | Search Input | Không | VARCHAR(20/50) | Tra cứu theo mã tài khoản hoặc mã dòng bị tác động. |
| **backupType (SCR-011)** | Radio Group | Có | Enum | {'FULL_MANUAL', 'PRE_DKHP_SNAPSHOT', 'PRE_MERGE_PHACH_SNAPSHOT'}. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính (Tra cứu AUDIT_LOG – SCR-010):** (1) IT, TP.ĐT hoặc BGH lọc nhật ký qua API-018; (2) Bấm xem chi tiết từng bản ghi hiển thị giao diện đối chiếu 2 cột JSON Diff (DuLieuCu vs DuLieuMoi), thời gian UTC+07, người lập, người duyệt và lý do; tuyệt đối không có nút Sửa/Xóa.
- **Luồng chính (Sao lưu – SCR-011):** (1) IT giám sát tiến trình sao lưu tự động (Full 01:00 hằng ngày + Transaction Log mỗi 15 phút); (2) Bấm tạo Snapshot thủ công (API-019) trước các mốc mở/chốt ĐKHP và ghép phách.
- **Luồng ngoại lệ:** Mọi yêu cầu PUT/DELETE lên AUDIT_LOG bị chặn ở cả API lẫn phân quyền SQL Server -> ERR-DATA-002 (403). TP.ĐT/BGH gọi API-019 -> ERR-RBAC-001 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-018 GET /api/v1/admin/audit-logs; API-019 GET/POST /api/v1/admin/backups
- **Tác động CSDL (ERD v7.1):** Chỉ đọc AUDIT_LOG (tài khoản ứng dụng chỉ được SELECT/INSERT trên AUDIT_LOG).

## 2.7. UC-07: Chuyển đổi & Nạp dữ liệu lịch sử 6 bước Go-live (Migration)

| Mã Use Case | UC-07 | Mã Màn hình (SCR) | SCR-012 (Cổng Chuyển đổi dữ liệu Go-live 6 bước) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | CV.PĐT, Phòng Kế toán, Phòng CTSV (Nạp); TP.ĐT (Nghiệm thu); IT (Khóa) |
| **Mã quyền (MaQuyen)** | MIG_IMPORT, MIG_APPROVE, MIG_LOCK | **Tham chiếu BRD/SRS** | FR-PDT-05, MIG-01, BR-25, NFR-02, AC-25 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Cờ hệ thống MIGRATION_LOCKED = false; bước N chỉ được mở sau khi bước N-1 đã hoàn tất nạp đúng thứ tự khóa ngoại.
- **Hậu điều kiện:** Nạp đủ 6 nhóm dữ liệu lịch sử cho SV các khóa đang học (năm 2, 3, 4); đối soát Recalculate khớp 100% CPA cũ; IT bấm khóa vĩnh viễn công cụ (MIGRATION_LOCKED = true) và ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-012 (Cổng Chuyển đổi dữ liệu Go-live 6 bước))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **stepNumber** | Stepper (1..6) | Có | INT (1–6) | B1 Danh mục & CTK -> B2 Hồ sơ SV (SoLanCanhBaoLuyKe, CoCanhBaoKyTruoc) -> B3 Điểm tổng kết lịch sử -> B4 Số dư CTXH & ĐRL cũ -> B5 Chứng chỉ đã đạt -> B6 Số dư công nợ/khấu trừ. |
| **nienKhoa** | Dropdown | Có (B2–B6) | VARCHAR(10) | Chia gói nạp theo từng niên khóa (VD: 2023-2027, 2024-2028). |
| **excelFile** | File Upload | Có | .xlsx (OOXML) | Thỏa VAL-11: <= 20MB, <= 20.000 dòng/lần nạp (riêng B2 hồ sơ SV <= 5.000 dòng). |
| **soBienBanNghiemThu** | Textbox (Khóa) | Có (Khóa) | NVARCHAR(100) | Số biên bản ký nghiệm thu giữa Trưởng P.ĐT, Kế toán và CTSV trước khi IT khóa. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Từng đơn vị tải biểu mẫu chuẩn .xlsx và nạp lần lượt từ Bước 1 đến Bước 6 qua API-020 (Partial Commit + BaoCaoDongLoi.xlsx; Bước 3 chỉ nạp bảng điểm tổng kết lịch sử, không nạp điểm danh/túi phách cũ); (2) Sau Bước 3, CV.PĐT bấm Chạy Recalculate & Đối soát CPA (API-021): hệ thống tính lại GPA từng kỳ, CPA tích lũy và Tín chỉ tích lũy (lấy điểm cao nhất theo BR-14) rồi xuất báo cáo đối chiếu khớp 100% phần mềm cũ; (3) Trưởng P.ĐT xác nhận nghiệm thu; (4) IT nhập số biên bản và bấm Khóa công cụ Migration (API-022), ghi AUDIT_LOG.
- **Luồng ngoại lệ:** Nạp nhảy cóc sai thứ tự khóa ngoại -> ERR-VAL-001 (400). Gọi bất kỳ API Migration nào sau khi IT đã khóa -> chặn cứng trả ERR-MIG-001 (403, AC-25) và ghi AUDIT_LOG.

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-020 POST /api/v1/migration/step/{1..6}/import; API-021 POST /api/v1/migration/recalculate-cpa; API-022 POST /api/v1/migration/lock
- **Tác động CSDL (ERD v7.1):** Ghi tuần tự 6 bước vào KHOA, NGANH, LOP_HANH_CHINH, CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG, SINH_VIEN, DANG_KY_VA_KET_QUA_HOC_TAP, PHIEU_DIEM_REN_LUYEN, CHUNG_CHI_SINH_VIEN, CONG_NO_HOC_KY và AUDIT_LOG.

# CHƯƠNG 3. ĐẶC TẢ PHÂN HỆ 2 – HỒ SƠ SINH VIÊN, GIẢNG VIÊN & TRẠNG THÁI HỌC VỤ (UC-08 – UC-12)

## 3.1. UC-08: Quản lý & Import Excel Hồ sơ gốc Sinh viên (Partial Commit & Ràng buộc Mã SV)

| Mã Use Case | UC-08 | Mã Màn hình (SCR) | SCR-013 (Quản lý & Import Hồ sơ gốc Sinh viên) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | SV_PROFILE_MANAGE | **Tham chiếu BRD/SRS** | FR-PDT-01, PROF-01, BR-02, BR-22, BR-24, NFR-02, VAL-17, AC-02/26 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Danh mục LOP_HANH_CHINH, NGANH, KHOA và phiên bản CHUONG_TRINH_KHUNG tương ứng niên khóa đã tồn tại.
- **Hậu điều kiện:** Lưu hồ sơ gốc vào SINH_VIEN gắn cứng MaCTK của khóa nhập học (BR-24); với Import Excel, các dòng hợp lệ được lưu và mọi dòng lỗi ràng buộc (kể cả lệch quy chuẩn mã MaSV) được xuất tự động ra BaoCaoDongLoi.xlsx.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-013 (Quản lý & Import Hồ sơ gốc Sinh viên))

***Hình 3.1.*** *Wireframe SCR-013 – Giao diện Quản lý & Import Excel Hồ sơ gốc Sinh viên (Partial Commit)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maSV** | Textbox | Có | VARCHAR(20) | UNIQUE. Khi INSERT bắt buộc thỏa VAL-17 (^[A-Z]{2}[0-9]{8}$ và khớp KyHieuBacHe + MaSoKhoa + 2 số cuối NienKhoa của maLopHC; VD: DH52302228). Khóa sửa sau khi tạo. |
| **hoTen / ngaySinh** | Textbox / Date | Có | NVARCHAR(100) / DATE | ngaySinh thỏa VAL-01, tuổi hợp lệ >= 16 (không lưu cột Tuổi tĩnh). |
| **soCCCD / emailTruong** | Textbox / Email | Có | CHAR(12) / VARCHAR(100) | Thỏa VAL-04 (CCCD đúng 12 chữ số, Email @stu.edu.vn), đều UNIQUE (ERR-DATA-001). |
| **maLopHC** | Dropdown | Có | VARCHAR(15) | Tồn tại trong LOP_HANH_CHINH. Khi UPDATE chuyển lớp (SV bảo lưu/chuyển ngành), miễn trừ VAL-17 để giữ nguyên MaSV gốc. |
| **maCTK** | Auto / Read-only | Tự động | VARCHAR(20) | Tự ánh xạ CHUONG_TRINH_KHUNG theo MaNganh & NienKhoa của khóa nhập học (BR-24). |
| **anhThe** | Image Upload | Không | .jpg / .png | Thỏa VAL-10 (<= 2MB, Magic Bytes JPEG/PNG, lưu tên GUID). |
| **lyLichBoSung** | Form Inputs | Tùy trường | NVARCHAR | Giới tính, SĐT, Nơi sinh, Dân tộc, Tôn giáo, Quốc tịch, Thường trú, Tạm trú (hiển thị tại UC-09). |
| **excelFile (Import)** | File Upload | Có (Import) | .xlsx (OOXML) | Thỏa VAL-11: <= 10MB, <= 5.000 dòng/lần nạp (đủ 1 khóa tuyển sinh). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính (Thêm / Sửa / Import):** (1) CV.PĐT thêm/sửa hồ sơ qua API-023 hoặc tải mẫu chuẩn (API-025) và nạp Excel tân sinh viên (API-024); (2) Java Core API kiểm tra VAL-04, khóa ngoại MaLopHC/MaCTK và thực thi kiểm tra VAL-17 (đối chiếu MaSV khớp Bậc/Hệ + Khoa + Niên khóa khi INSERT); (3) Áp dụng Partial Commit: dòng hợp lệ được INSERT vào SINH_VIEN (khởi tạo TrangThaiHocVu='Đang học', TinChiTichLuy=0, CPA_ToanKhoa=0.00, TongNgayCTXH=0.0, SoLanCanhBaoLuyKe=0, CoDatTienTN=0, CoCanhBaoKyTruoc=0); dòng lỗi ghi rõ số dòng & lý do ra BaoCaoDongLoi.xlsx; (4) Ô TrangThaiHocVu hiển thị chỉ đọc trên SCR-013 — muốn sửa tay trạng thái phải chuyển sang UC-11; (5) Với các hồ sơ tân sinh viên mới thêm/import đang ở trạng thái Chưa cấp TK, CV.PĐT bấm nút Gửi yêu cầu cấp tài khoản (API-009: POST /api/v1/admin/accounts/provision-requests) để sinh TO_TRINH_PHE_DUYET (LoaiToTrinh = 'YEU_CAU_CAP_TK') chuyển sang hàng đợi của Trung tâm CNTT (UC-03).
- **Luồng ngoại lệ:** MaSV sai định dạng hoặc không khớp Bậc/Hệ, Khoa, Niên khóa của lớp khi thêm/import -> từ chối trả ERR-VAL-002 (422) và ghi vào BaoCaoDongLoi.xlsx. Trùng MaSV/SoCCCD/EmailTruong -> ERR-DATA-001 (409). Hồ sơ SV Đã tốt nghiệp -> chặn sửa trả ERR-GRAD-002 (409).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-023 GET/POST/PUT /api/v1/students; API-024 POST /api/v1/students/import; API-025 GET /api/v1/students/import-template; API-009 POST /api/v1/admin/accounts/provision-requests
- **Tác động CSDL (ERD v7.1):** Đọc LOP_HANH_CHINH, NGANH, KHOA, CHUONG_TRINH_KHUNG; Ghi SINH_VIEN, TAI_KHOAN, TO_TRINH_PHE_DUYET (kèm ràng buộc thiết kế vật lý SQL bên dưới).

| **Ràng buộc CHECK nội bảng & Quy tắc đối chiếu SQL vật lý cho SINH_VIEN.MaSV (VAL-17):**<br>-- 1. Hai cột ánh xạ bổ sung ở tầng vật lý SQL (đồng bộ mô hình logic ERD v7.1 – 37 bảng):<br>--    KHOA.MaSoKhoa CHAR(1) NOT NULL UNIQUE  (VD: CNTT -> '5')<br>--    NGANH.KyHieuBacHe VARCHAR(4) NOT NULL  (VD: Đại học chính quy -> 'DH', Cao đẳng -> 'CD', Liên thông -> 'LT')<br><br>-- 2. Ràng buộc CHECK nội bảng chặn sai cú pháp ngay tại SQL Server:<br>ALTER TABLE SINH_VIEN<br>ADD CONSTRAINT CK_SINHVIEN_MaSV_Format<br>CHECK (MaSV LIKE '[A-Z][A-Z][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]');<br><br>-- 3. Đối chiếu liên bảng CHỈ áp dụng lúc INSERT (Java Core API + AFTER INSERT Trigger):<br>--    LEFT(MaSV, 5) = NGANH.KyHieuBacHe + KHOA.MaSoKhoa + RIGHT(LOP_HANH_CHINH.NienKhoa, 2)<br>--    (VD: DH + 5 + 23 = 'DH523' cho lớp D23_TH03 Khoa CNTT bậc Đại học) |
| --- |

| **Chú thích Thiết kế Vật lý SQL & Miễn trừ khi UPDATE MaLopHC (UC-08):**<br>Ràng buộc đối chiếu liên bảng MaSV <-> (Bậc/Hệ + Khoa + Niên khóa) CHỈ được thực thi khi INSERT (thêm mới hoặc Import Excel tân sinh viên). Tuyệt đối KHÔNG kích hoạt chặn khi UPDATE cột MaLopHC đối với sinh viên đang tồn tại, nhằm bảo toàn MaSV gốc không đổi trong trường hợp sinh viên Bảo lưu quay lại học ghép lớp khóa sau hoặc chuyển ngành. |
| --- |

## 3.2. UC-09: Tra cứu Hồ sơ cá nhân Sinh viên (Chỉ đọc 100%, 6 trạng thái)

| Mã Use Case | UC-09 | Mã Màn hình (SCR) | SCR-014 (Hồ sơ cá nhân Sinh viên – Read-only) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (Mobile / PC) | **Tác nhân (Actors)** | Sinh viên (ROLE_SINHVIEN) |
| **Mã quyền (MaQuyen)** | SV_PROFILE_SELF_VIEW | **Tham chiếu BRD/SRS** | FR-SV-01, PROF-01, BR-02, NFR-03, AC-02 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Sinh viên đã đăng nhập hợp lệ và CoKhoaCongHocPhi = 0 (SV Bảo lưu, Thôi học, Đã tốt nghiệp có ConNo = 0đ vẫn truy cập được ở chế độ chỉ đọc).
- **Hậu điều kiện:** Hiển thị toàn bộ thông tin lý lịch và khóa học ở chế độ chỉ đọc 100%, không phát sinh thay đổi dữ liệu.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-014 (Hồ sơ cá nhân Sinh viên – Read-only))

Màn hình chia 2 khối chỉ đọc (tuyệt đối không có ô input hay nút Lưu): Khối Lý lịch cá nhân (Ảnh thẻ, MaSV, EmailTruong, HoTen, NgaySinh, Độ tuổi tính động = Year(NOW) - Year(NgaySinh), Giới tính, SoCCCD, SĐT, Badge 6 trạng thái học vụ, Nơi sinh, Dân tộc, Tôn giáo, Quốc tịch, Thường trú, Tạm trú) và Khối Khóa học (MaLopHC, NienKhoa, TenNganh, TenKhoa, BacHeDaoTao, MaCTK, TinChiTichLuy, CPA_ToanKhoa, TongNgayCTXH).

***Hình 3.2.*** *Wireframe SCR-014 – Giao diện Hồ sơ cá nhân Sinh viên (Chế độ Chỉ đọc 100%, 6 trạng thái)*

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Web HTML/JS gọi API-026 (GET /api/v1/students/me/profile); (2) Java API trích MaSV trực tiếp từ JWT Claims (không nhận tham số maSV từ URL để chống IDOR); (3) JOIN SINH_VIEN -> LOP_HANH_CHINH -> NGANH -> KHOA, tính động trường doTuoi và trả DTO chỉ đọc.
- **Luồng ngoại lệ:** Sinh viên cố gọi PUT/POST vào /api/v1/students -> RBAC Guard chặn cứng trả ERR-RBAC-003 (403 Forbidden, AC-02). Sinh viên bị CoKhoaCongHocPhi = 1 -> Middleware trả ERR-AUTH-006 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-026 GET /api/v1/students/me/profile
- **Tác động CSDL (ERD v7.1):** Chỉ đọc SINH_VIEN, LOP_HANH_CHINH, NGANH, KHOA.

## 3.3. UC-10: Theo dõi tiến độ tích lũy, nợ môn & Cảnh báo lớp chủ nhiệm

| Mã Use Case | UC-10 | Mã Màn hình (SCR) | SCR-015 (Theo dõi Lớp hành chính chủ nhiệm – CVHT) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (Mobile / PC) | **Tác nhân (Actors)** | Cố vấn học tập (ROLE_CVHT) |
| **Mã quyền (MaQuyen)** | SV_PROFILE_VIEW | **Tham chiếu BRD/SRS** | FR-CVHT-01, PROF-01, GRAD-02, BR-20, AC-20 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Giảng viên sở hữu vai trò ROLE_CVHT và đang là MaCVHT hiệu lực của ít nhất 01 Lớp hành chính.
- **Hậu điều kiện:** Hiển thị chính xác bảng tổng hợp tiến độ học tập, nợ môn, ngày CTXH và trạng thái Cảnh báo học vụ của sinh viên thuộc đúng các lớp chủ nhiệm.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-015 (Theo dõi Lớp hành chính chủ nhiệm – CVHT))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLopHC** | Dropdown lọc | Có | VARCHAR(15) | Chỉ nạp các lớp có LOP_HANH_CHINH.MaCVHT == JWT.maTaiKhoan. |
| **trangThaiHocVu / keyword** | Select / Search | Không | NVARCHAR / String | Lọc theo Đang học / Cảnh báo học vụ / Bảo lưu hoặc tìm theo MaSV/HoTen (VAL-16). |
| **Cột hiển thị bảng** | Responsive Table | Chỉ xem | DTO tổng hợp | MaSV, HoTen, TinChiTichLuy / TongTinChiChuan, CPA_ToanKhoa, SoMonNo (điểm F chưa qua), TongNgayCTXH, TrangThaiHocVu (tô cảnh báo đỏ/cam), TinChiDangKyKyNay. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CVHT mở SCR-015 gọi API-027 lấy danh sách các lớp được phân công chủ nhiệm; (2) Chọn lớp gọi API-028 lấy danh sách sinh viên kèm chỉ số tích lũy, số môn nợ và kết quả đăng ký học phần kỳ hiện tại.
- **Luồng ngoại lệ:** CVHT cố truyền maLopHC của lớp không do mình chủ nhiệm -> ERR-RBAC-003 (403 Forbidden).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-027 GET /api/v1/advisors/me/classes; API-028 GET /api/v1/advisors/classes/{maLopHC}/students
- **Tác động CSDL (ERD v7.1):** Chỉ đọc LOP_HANH_CHINH, SINH_VIEN, CHUONG_TRINH_KHUNG, DANG_KY_VA_KET_QUA_HOC_TAP.

## 3.4. UC-11: Lập & Phê duyệt Yêu cầu sửa tay Trạng thái học vụ SV (Bất kiêm nhiệm)

| Mã Use Case | UC-11 | Mã Màn hình (SCR) | SCR-016 (Yêu cầu sửa tay Trạng thái học vụ SV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (Lập); Trưởng P.ĐT (Phê duyệt) |
| **Mã quyền (MaQuyen)** | SV_STATUS_REQUEST, SV_STATUS_APPROVE | **Tham chiếu BRD/SRS** | FR-PDT-01, FR-TPDT-02, PROF-02, BR-02, NFR-06, AC-02 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Sinh viên tồn tại và TrangThaiHocVu != 'Đã tốt nghiệp' (hồ sơ đã tốt nghiệp bị đóng băng vĩnh viễn).
- **Hậu điều kiện:** Khi CV.PĐT lập: sinh TO_TRINH_PHE_DUYET (Chờ Trưởng P.ĐT duyệt), trạng thái SV giữ nguyên. Chỉ khi Trưởng P.ĐT (khác người lập) bấm duyệt: cập nhật SINH_VIEN.TrangThaiHocVu và ghi AUDIT_LOG (dừng ở TP.ĐT, không chuyển BGH).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-016 (Yêu cầu sửa tay Trạng thái học vụ SV))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maSV** | Autocomplete | Có | VARCHAR(20) | Tồn tại trong SINH_VIEN và chưa ở trạng thái Đã tốt nghiệp (ERR-GRAD-002). |
| **trangThaiMoi** | Dropdown | Có | NVARCHAR(30) | Thuộc 6 giá trị chuẩn (Đang học, Cảnh báo học vụ, Bảo lưu, Thôi học, Đủ ĐK tốt nghiệp, Đã tốt nghiệp) và khác trạng thái hiện tại. |
| **soQuyetDinh** | Textbox | Có | VARCHAR(50) | Nhập tay làm căn cứ pháp lý (hệ thống không đối chiếu tính hợp lệ với sổ ngoài). |
| **lyDo** | Textarea | Có | NVARCHAR(500) | 10–500 ký tự giải trình lý do thay đổi. |
| **fileMinhChung** | File Upload | Không | .pdf / .jpg / .png | Thỏa VAL-10 (<= 5MB), lưu tên GUID vào Private File Storage. |
| **action (TP.ĐT duyệt)** | Buttons | Có (TP.ĐT) | Enum | {'APPROVE', 'REJECT', 'RETURN'} kèm ghi chú (bắt buộc nếu Từ chối/Trả lại). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT lập yêu cầu đổi trạng thái qua API-029 -> INSERT TO_TRINH_PHE_DUYET (LoaiToTrinh='DOI_TRANG_THAI_SV', NguoiLap=JWT.maTK, NguoiDuyet_TPDT=NULL, TrangThai='Chờ Trưởng P.ĐT duyệt') + ghi AUDIT_LOG; (2) Trưởng P.ĐT mở danh sách chờ duyệt (API-030) và gửi quyết định qua API-077; (3) API kiểm tra chốt Bất kiêm nhiệm JWT.maTK != TO_TRINH.NguoiLap; (4) Nếu APPROVE: mở Atomic Transaction cập nhật TO_TRINH ('Trưởng P.ĐT đã duyệt'), cập nhật SINH_VIEN.TrangThaiHocVu = trangThaiMoi và INSERT AUDIT_LOG (đủ DuLieuCu, DuLieuMoi, SoQuyetDinh, LyDo). Nếu REJECT/RETURN: giữ nguyên trạng thái cũ của SV và ghi AUDIT_LOG.
- **Luồng ngoại lệ:** Người lập tự bấm duyệt -> ERR-RBAC-002 (403, AC-02). Sinh viên đã tốt nghiệp -> ERR-GRAD-002 (409).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-029 POST /api/v1/student-status-requests; API-030 GET /api/v1/approvals?type=STATUS_CHANGE; API-077 POST /api/v1/approvals/{maToTrinh}/decide
- **Tác động CSDL (ERD v7.1):** Ghi TO_TRINH_PHE_DUYET, SINH_VIEN(TrangThaiHocVu), AUDIT_LOG (Atomic Transaction).

## 3.5. UC-12: Đồng bộ & Quản lý Danh mục Giảng viên cơ bản từ Nhân sự

| Mã Use Case | UC-12 | Mã Màn hình (SCR) | SCR-017 (Quản lý GV), SCR-018 (Hồ sơ cá nhân GV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF & Web HTML/JS | **Tác nhân (Actors)** | CV.PĐT (Quản lý/Import); Giảng viên (Xem hồ sơ cá nhân) |
| **Mã quyền (MaQuyen)** | GV_PROFILE_MANAGE, GV_PROFILE_SELF_VIEW | **Tham chiếu BRD/SRS** | FR-PDT-01, PROF-03, BR-03, BR-22, NFR-02, AC-03/22 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Danh mục KHOA đã tồn tại; file Excel thông tin cơ bản giảng viên được Phòng Nhân sự bàn giao theo mẫu chuẩn.
- **Hậu điều kiện:** Đồng bộ (Upsert) danh mục GIANG_VIEN; GV chuyển Ngừng giảng dạy bị ẩn khỏi danh sách phân công lớp mới nhưng bảo toàn 100% lịch sử giảng dạy/chấm thi cũ.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-017 (Quản lý GV), SCR-018 (Hồ sơ cá nhân GV))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maGV** | Textbox | Có | VARCHAR(20) | Không rỗng; khi Import trùng MaGV thực hiện UPDATE thông tin cơ bản (AC-03). |
| **maKhoa** | Dropdown | Có | VARCHAR(10) | Phải tồn tại trong KHOA (Đang áp dụng). |
| **hoTen / emailTruong** | Textbox / Email | Có | NVARCHAR(100) / VARCHAR(100) | emailTruong thỏa VAL-04, UNIQUE. |
| **hocVi** | Select | Có | NVARCHAR(50) | {'Cử nhân/Kỹ sư', 'Thạc sĩ', 'Tiến sĩ', 'Phó Giáo sư', 'Giáo sư'} (căn cứ định mức thù lao). |
| **trangThaiGV** | Select | Có | NVARCHAR(30) | {'Đang giảng dạy', 'Ngừng giảng dạy'} (xóa mềm BR-03, BR-22). |
| **excelFile (Import)** | File Upload | Có (Import) | .xlsx (OOXML) | Thỏa VAL-11: <= 5MB, <= 1.000 dòng/lần nạp (Partial Commit). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT thêm/sửa tay (API-031) hoặc nạp Excel danh mục GV từ Phòng Nhân sự (API-032); (2) API thực thi Partial Commit: dòng hợp lệ Upsert vào GIANG_VIEN, dòng thiếu MaGV/Email hoặc sai MaKhoa xuất BaoCaoDongLoi.xlsx (AC-03); (3) Trên SCR-018, Giảng viên gọi API-033 chỉ xem được thông tin hồ sơ của chính mình; (4) Đối với các giảng viên mới đồng bộ chưa có tài khoản đăng nhập, CV.PĐT bấm Gửi yêu cầu cấp tài khoản (API-009: POST /api/v1/admin/accounts/provision-requests) chuyển sang hàng đợi của Trung tâm CNTT (UC-03).
- **Luồng ngoại lệ:** Trùng EmailTruong với tài khoản khác -> ghi lỗi dòng vào BaoCaoDongLoi.xlsx. Thử xóa cứng giảng viên -> ERR-DATA-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-031 GET/POST/PUT /api/v1/lecturers; API-032 POST /api/v1/lecturers/import; API-033 GET /api/v1/lecturers/me/profile; API-009 POST /api/v1/admin/accounts/provision-requests
- **Tác động CSDL (ERD v7.1):** Đọc KHOA; Ghi GIANG_VIEN, TAI_KHOAN, TO_TRINH_PHE_DUYET.

# CHƯƠNG 4. ĐẶC TẢ PHÂN HỆ 3 – DANH MỤC ĐÀO TẠO NỀN & CHƯƠNG TRÌNH KHUNG (UC-13 – UC-18)

## 4.1. UC-13: Quản lý Khoa, Ngành đào tạo & Lớp hành chính

| Mã Use Case | UC-13 | Mã Màn hình (SCR) | SCR-019 (3 Tab: Khoa / Ngành / Lớp hành chính) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | MASTER_ORG_MANAGE, MASTER_VIEW | **Tham chiếu BRD/SRS** | FR-PDT-04, PLAN-01, BR-22, VAL-17, AC-22 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Đã có KHOA trước khi tạo NGANH; đã có NGANH & GIANG_VIEN (Đang giảng dạy) trước khi tạo LOP_HANH_CHINH.
- **Hậu điều kiện:** Lưu mới/cập nhật hoặc ngừng áp dụng (xóa mềm BR-22) danh mục tổ chức đào tạo nền.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-019 (3 Tab: Khoa / Ngành / Lớp hành chính))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **Khoa: maKhoa, tenKhoa, maSoKhoa (vật lý), dienThoai, emailKhoa** | Text / Email | Có (3 đầu) | VARCHAR(10), NVARCHAR(100), CHAR(1) | maKhoa & maSoKhoa (0–9) UNIQUE; maSoKhoa dùng đối chiếu VAL-17 cho MaSV. |
| **Ngành: maNganh, maKhoa, tenNganh, bacHeDaoTao, kyHieuBacHe (vật lý), thoiGianDaoTaoToiDa** | Text / Select / Number | Có | VARCHAR(15), VARCHAR(4), DECIMAL(3,1) | maNganh UNIQUE; kyHieuBacHe (DH/CD/LT) dùng đối chiếu VAL-17; thoiGianDaoTaoToiDa trong [2.0..10.0]. |
| **Lớp HC: maLopHC, maNganh, tenLopHC, nienKhoa, maCVHT, ngayHieuLucCVHT** | Text / Select / Date | Có | VARCHAR(15), VARCHAR(10), DATE | maLopHC UNIQUE thỏa VAL-17 (VD: D23_TH03); maCVHT thuộc GV Đang giảng dạy. |
| **trangThai (cả 3 bảng)** | Toggle | Có | NVARCHAR(30) | {'Đang áp dụng', 'Ngừng áp dụng'} (Lớp HC: Đang hoạt động / Đã tốt nghiệp). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT thao tác trên 3 tab Khoa, Ngành, Lớp hành chính (API-034, API-035, API-036); (2) API kiểm tra tính duy nhất của mã danh mục, kiểm tra khóa ngoại và lưu dữ liệu; khi ngừng áp dụng chỉ UPDATE TrangThai (không xóa cứng).
- **Luồng ngoại lệ:** Trùng mã danh mục hoặc trùng MaSoKhoa -> ERR-DATA-001 (409). Gán CVHT Ngừng giảng dạy -> ERR-VAL-001 (400). Thử gọi DELETE -> ERR-DATA-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-034 GET/POST/PUT/PATCH /api/v1/faculties; API-035 GET/POST/PUT/PATCH /api/v1/majors; API-036 GET/POST/PUT/PATCH /api/v1/admin-classes
- **Tác động CSDL (ERD v7.1):** Đọc GIANG_VIEN; Ghi KHOA, NGANH, LOP_HANH_CHINH.

## 4.2. UC-14: Phân công & Chuyển đổi Cố vấn học tập (Tự động chuyển phiếu ĐRL)

| Mã Use Case | UC-14 | Mã Màn hình (SCR) | SCR-020 (Phân công & Chuyển đổi CVHT) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | MASTER_CVHT_ASSIGN | **Tham chiếu BRD/SRS** | FR-PDT-04, PLAN-01, BR-18, NFR-06, AC-18 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Lớp hành chính đang hoạt động; giảng viên mới ở trạng thái Đang giảng dạy.
- **Hậu điều kiện:** Mỗi lớp có đúng 01 MaCVHT hiệu lực; toàn bộ phiếu ĐRL của sinh viên lớp đó đang ở trạng thái Chờ CVHT duyệt tự động chuyển sang CVHT mới và ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-020 (Phân công & Chuyển đổi CVHT))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLopHC** | Selector | Có | VARCHAR(15) | Lớp hành chính đang ở trạng thái Đang hoạt động. |
| **maCVHTMoi** | Autocomplete | Có | VARCHAR(20) | Tồn tại trong GIANG_VIEN, TrangThaiGV = 'Đang giảng dạy', phải khác MaCVHT hiện tại. |
| **ngayHieuLuc** | Date Picker | Có | DATE | Thỏa VAL-01. |
| **lyDo** | Textarea | Có | NVARCHAR(500) | Không rỗng, ghi lưu vết vào AUDIT_LOG. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT chọn lớp, chọn CVHT mới, ngày hiệu lực, nhập lý do và xác nhận (API-037); (2) Java API mở Atomic Transaction: (a) UPDATE LOP_HANH_CHINH (MaCVHT, NgayHieuLucCVHT); (b) Tự động gán bổ sung ROLE_CVHT trong TAI_KHOAN_VAI_TRO nếu GV mới chưa có; (c) UPDATE PHIEU_DIEM_REN_LUYEN SET MaCVHT = ? cho mọi phiếu đang Chờ CVHT duyệt của SV lớp đó (AC-18); (d) INSERT AUDIT_LOG lưu CVHT cũ/mới, ngày hiệu lực và số phiếu ĐRL đã chuyển.
- **Luồng ngoại lệ:** Chọn GV Ngừng giảng dạy hoặc trùng CVHT hiện tại -> ERR-VAL-001 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-037 PUT /api/v1/admin-classes/{maLopHC}/advisor
- **Tác động CSDL (ERD v7.1):** Ghi LOP_HANH_CHINH, PHIEU_DIEM_REN_LUYEN(MaCVHT), TAI_KHOAN_VAI_TRO, AUDIT_LOG (Atomic Transaction).

## 4.3. UC-15: Quản lý Danh mục Phòng học (Sức chứa) & Lịch nghỉ Lễ hằng năm

| Mã Use Case | UC-15 | Mã Màn hình (SCR) | SCR-021 (2 Tab: Phòng học / Lịch nghỉ Lễ) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | MASTER_ROOM_HOLIDAY_MANAGE | **Tham chiếu BRD/SRS** | FR-PDT-04, PLAN-01, BR-07, BR-22, BR-23, AC-07/23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Bản ghi NAM_HOC_HOC_KY đã tồn tại khi thiết lập Lịch nghỉ Lễ theo kỳ.
- **Hậu điều kiện:** Danh mục PHONG_HOC sẵn sàng làm căn cứ kiểm tra sức chứa (BR-07); LichNghiLeJSON sẵn sàng làm căn cứ trừ ngày lễ khi tính 24 giờ làm việc hành chính đối soát VietQR (BR-23).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-021 (2 Tab: Phòng học / Lịch nghỉ Lễ))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maPhong / tenPhong** | Textbox | Có | VARCHAR(15) / NVARCHAR(50) | maPhong UNIQUE (VD: C501, PM04). |
| **sucChuaToiDa** | Number Input | Có | INT | Trong [10..500]; khi sửa giảm phải >= MAX(SiSoToiDa) của các LHP đang mở xếp tại phòng đó. |
| **loaiPhong / trangThai** | Select | Có | NVARCHAR(20/30) | loaiPhong: {'Lý thuyết', 'Thực hành', 'Hội trường'}; trangThai: {'Đang sử dụng', 'Bảo trì', 'Ngừng áp dụng'}. |
| **holidays[] (Tab 2)** | Editable Grid | Có (Tab 2) | LichNghiLeJSON | Mảng {maKyNghi, tenNgayLe, tuNgay, denNgay}: thỏa VAL-01, tuNgay <= denNgay, không giao trùng khoảng ngày. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Tại Tab 1, CV.PĐT quản lý phòng học qua API-038 (thêm, sửa sức chứa, chuyển Bảo trì/Ngừng áp dụng – cấm xóa cứng); (2) Tại Tab 2, chọn maHocKy và cấu hình các kỳ nghỉ lễ hằng năm qua API-039 -> lưu vào NAM_HOC_HOC_KY.LichNghiLeJSON.
- **Luồng ngoại lệ:** Giảm sucChuaToiDa nhỏ hơn sĩ số tối đa của LHP đang gán phòng -> ERR-PLAN-002 (422). tuNgay > denNgay -> ERR-VAL-001 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-038 GET/POST/PUT/PATCH /api/v1/rooms; API-039 GET/PUT /api/v1/semesters/{maHK}/holidays
- **Tác động CSDL (ERD v7.1):** Ghi PHONG_HOC, NAM_HOC_HOC_KY(LichNghiLeJSON).

## 4.4. UC-16: Quản lý Môn học, Đề cương PDF & Tỷ trọng điểm (= 100%)

| Mã Use Case | UC-16 | Mã Màn hình (SCR) | SCR-022 (Quản lý Môn học & Đề cương) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF & Web HTML/JS (Xem) | **Tác nhân (Actors)** | CV.PĐT, Giáo vụ Khoa; SV/GV (Xem) |
| **Mã quyền (MaQuyen)** | MASTER_COURSE_MANAGE, MASTER_SYLLABUS_MANAGE, MASTER_VIEW | **Tham chiếu BRD/SRS** | FR-KHOA-01, FR-PDT-04, PLAN-02, BR-14, BR-22, NFR-02, AC-14 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** MaKhoa phụ trách môn học đã tồn tại; GVK chỉ được cập nhật đề cương/tỷ trọng cho môn học thuộc đúng Khoa mình.
- **Hậu điều kiện:** Lưu học phần kèm cơ cấu tỷ trọng tổng bằng đúng 100% và tệp Đề cương .pdf (GUID).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-022 (Quản lý Môn học & Đề cương))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maMonHoc / tenMonHoc** | Textbox | Có | VARCHAR(15) / NVARCHAR(150) | maMonHoc UNIQUE. |
| **maKhoa** | Dropdown | Có | VARCHAR(10) | Tồn tại trong KHOA; với GVK khóa cứng theo JWT.maKhoa. |
| **soTinChi / soTietLT / soTietTH** | Number Inputs | Có | INT | soTinChi >= 1; soTietLT >= 0, soTietTH >= 0 và soTietLT + soTietTH > 0. |
| **heSoHocPhi** | Decimal Input | Có | DECIMAL(3,2) | >= 1.00 (VD: 1.00 lý thuyết, 1.25 thực hành phòng máy). |
| **tyTrongQT, tyTrongGK, tyTrongCK** | 3 Number Inputs | Có | TyTrongQT_GK_CK VARCHAR(20) | Số nguyên >= 0 và bắt buộc QT + GK + CK == 100 (VAL-05, ERR-PLAN-004). Khóa sửa khi lớp đã nhập điểm. |
| **fileDeCuongPDF** | File Upload | Không | .pdf (%PDF-) | Thỏa VAL-09 (<= 10MB, kiểm tra %PDF-), lưu GUID vào FileDeCuongPDF. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT tạo/sửa thông tin cơ bản học phần (API-040); (2) Giáo vụ Khoa cập nhật 3 tỷ trọng điểm (áp dụng cả tỷ trọng 3 đầu điểm Khóa luận) và tải tệp Đề cương PDF qua API-041; (3) API kiểm tra tổng tỷ trọng == 100%, kiểm tra chưa có lớp đang nhập điểm trong kỳ, kiểm tra chữ ký %PDF- và lưu MON_HOC.
- **Luồng ngoại lệ:** Tổng tỷ trọng != 100% -> ERR-PLAN-004 (422, AC-14). GVK sửa môn của Khoa khác -> ERR-RBAC-003 (403). Đổi đuôi file giả mạo .pdf -> ERR-FILE-001 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-040 GET/POST/PUT/PATCH /api/v1/courses; API-041 POST /api/v1/courses/{maMon}/syllabus
- **Tác động CSDL (ERD v7.1):** Đọc KHOA, LOP_HOC_PHAN, DANG_KY_VA_KET_QUA_HOC_TAP; Ghi MON_HOC.

## 4.5. UC-17: Quản lý & Tra cứu Phiên bản Chương trình khung theo Niên khóa (BR-24)

| Mã Use Case | UC-17 | Mã Màn hình (SCR) | SCR-023 (Quản trị CT Khung), SCR-024 (SV tra cứu CT Khung) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF & Web HTML/JS | **Tác nhân (Actors)** | CV.PĐT (Tạo/Nhân bản khóa mới); Sinh viên (Tra cứu) |
| **Mã quyền (MaQuyen)** | MASTER_CTK_MANAGE, MASTER_VIEW | **Tham chiếu BRD/SRS** | FR-PDT-04, FR-SV-02, PLAN-01, BR-24, BR-22, AC-24 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Danh mục NGANH và MON_HOC đã được thiết lập.
- **Hậu điều kiện:** Phiên bản CT Khung gắn cố định với NienKhoaApDung cùng trọn bộ 5 ngưỡng Tiền tốt nghiệp & Tốt nghiệp của niên khóa đó; phiên bản đang có SV theo học bị khóa sửa trực tiếp (BR-24), mọi cập nhật chỉ tạo phiên bản mới cho khóa tuyển sinh kế tiếp.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-023 (Quản trị CT Khung), SCR-024 (SV tra cứu CT Khung))

***Hình 4.1.*** *Wireframe SCR-023 / SCR-024 – Giao diện Quản lý phiên bản & Tra cứu Chương trình khung (BR-24)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maCTK / phienBan** | Textbox | Có | VARCHAR(20) | maCTK UNIQUE (VD: CTK_CNTT_K23). |
| **maNganh / nienKhoaApDung** | Select / Textbox | Có | VARCHAR(15) / VARCHAR(10) | maNganh tồn tại; cặp (MaNganh, NienKhoaApDung, PhienBan) duy nhất. |
| **tongTinChiChuan** | Number Input | Có | INT | > 0 (nguồn duy nhất cho mốc 100% Xét tốt nghiệp và tính tỷ lệ đạt Tiền tốt nghiệp theo từng niên khóa). |
| **nguongTienTN_TotNghiep (5 cột mới trên CTK)** | 5 Number Inputs | Có | INT / DECIMAL (ERD v7.1) | Cấu hình động theo từng Niên khóa (không gán cứng trong code): TyLeTinChiTienTN (MĐ 80%), SoTinChiNoToiDaTienTN (MĐ 8 TC), CPA_ToiThieuTienTN (MĐ 2.00), CPA_ToiThieuTN (MĐ 2.00), SoNgayCTXH_ToiThieu (MĐ 10.0 ngày). |
| **chiTietMon[] (Grid)** | Editable Table | Có | CT_CHUONG_TRINH_KHUNG | maMonHoc, hocKyDuKien (1–10), loaiHocPhan (Bắt buộc/Tự chọn), coTienQuyetKL (BIT), coMonThayTheTN (BIT); không trùng maMonHoc. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính (Quản trị – SCR-023):** (1) CV.PĐT tạo mới CT Khung (API-042) kèm 5 ngưỡng Tiền TN & Tốt nghiệp của niên khóa, hoặc nhân bản từ phiên bản cũ để tạo bản cho khóa tuyển sinh năm học kế tiếp và điều chỉnh lại các ngưỡng theo quy chế mới (API-043); (2) Với phiên bản đã có ít nhất 01 sinh viên gắn SINH_VIEN.MaCTK, giao diện ẩn nút sửa và API cưỡng chế chặn mọi thay đổi trực tiếp giữa năm học (BR-24, AC-24).
- **Luồng chính (SV tra cứu – SCR-024):** (1) SV gọi API-044 -> hệ thống lấy đúng SINH_VIEN.MaCTK theo phiên đăng nhập, hiển thị lộ trình môn học theo từng học kỳ kèm trạng thái Đạt / Chưa đạt của sinh viên.
- **Luồng ngoại lệ:** Cố sửa trực tiếp phiên bản CT Khung đang có sinh viên theo học -> ERR-PLAN-003 (409 Conflict, AC-24).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-042 GET/POST /api/v1/curricula; API-043 POST /api/v1/curricula/{maCTK}/clone; API-044 GET /api/v1/students/me/curriculum
- **Tác động CSDL (ERD v7.1):** Đọc MON_HOC, SINH_VIEN, DANG_KY_VA_KET_QUA_HOC_TAP; Ghi CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG (Transaction).

## 4.6. UC-18: Quản lý Năm học – Học kỳ (Hạn học phí) & Danh mục Chứng chỉ chuẩn ĐR

| Mã Use Case | UC-18 | Mã Màn hình (SCR) | SCR-025 (2 Tab: Năm học–Học kỳ / DM Chứng chỉ chuẩn đầu ra) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | MASTER_SEMESTER_CC_MANAGE | **Tham chiếu BRD/SRS** | FR-PDT-04, PLAN-01, BR-22, BR-23, NFR-06, VAL-15, AC-23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Danh mục NGANH đã tồn tại khi khai báo chứng chỉ chuẩn đầu ra.
- **Hậu điều kiện:** Học kỳ được tạo với NgayHanChotHocPhi hợp lệ (BR-23); mọi thay đổi NgayHanChotHocPhi sau khi đã chốt sổ đăng ký đều ghi bất biến vào AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-025 (2 Tab: Năm học–Học kỳ / DM Chứng chỉ chuẩn đầu ra))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maHocKy / namHoc / loaiKy** | Text / Select | Có | VARCHAR(10), NVARCHAR(15) | maHocKy UNIQUE thỏa VAL-17 (VD: HK1_2627); loaiKy thuộc {'Chính', 'Hè'} (chỉ kỳ Chính xét học vụ/học bổng). |
| **ngayBatDau / ngayKetThuc** | Date Pickers | Có | DATE | Thỏa VAL-01; ngayBatDau < ngayKetThuc. |
| **ngayChotSoDK / ngayHanChotHocPhi** | DateTime / Date | Có | DATETIME2 / DATE | Thỏa VAL-15: kỳ Chính >= ngayChotSoDK + 14 ngày; kỳ Hè >= ngayChotSoDK + 5 ngày (ERR-PLAN-005). |
| **Chứng chỉ: maLoaiCC, maNganh, nienKhoaApDung, tenChungChi, loaiCapPhat, dieuKienDat, coBatBuoc** | Form Inputs | Có | VARCHAR(20), NVARCHAR, BIT | maLoaiCC UNIQUE; nienKhoaApDung (VD: D23, D24, ALL) cho phép chuẩn đầu ra thay đổi theo từng khóa; không trùng tổ hợp (MaNganh, NienKhoaApDung, TenChungChi); loaiCapPhat thuộc {'Quốc tế', 'Nội bộ'}; xóa mềm qua TrangThai (BR-22). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT tạo mới/cập nhật học kỳ qua API-045 -> kiểm tra VAL-15, khởi tạo TrangThaiDotDK = 'Chưa mở'; (2) Nếu sửa NgayHanChotHocPhi sau khi TrangThaiDotDK == 'Đã khóa sổ đăng ký', màn hình bắt buộc nhập lyDo và API ghi đầy đủ giá trị cũ/mới vào AUDIT_LOG (FR-PDT-04); (3) Tại Tab 2, CV.PĐT quản lý danh mục chứng chỉ chuẩn đầu ra theo Ngành & Niên khóa áp dụng (API-046).
- **Luồng ngoại lệ:** Hạn đóng học phí nhỏ hơn +14 ngày (Chính) hoặc +5 ngày (Hè) sau ngày chốt sổ -> ERR-PLAN-005 (422). Sửa hạn HP sau chốt sổ thiếu lý do -> ERR-VAL-001 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-045 GET/POST/PUT /api/v1/semesters; API-046 GET/POST/PUT/PATCH /api/v1/certificate-types
- **Tác động CSDL (ERD v7.1):** Ghi NAM_HOC_HOC_KY, DANH_MUC_CHUNG_CHI, AUDIT_LOG (khi sửa hạn đóng HP sau chốt sổ).

# CHƯƠNG 5. ĐẶC TẢ PHÂN HỆ 4 – MỞ LỚP, TKB, BÁO NGHỈ – DẠY BÙ & ĐKHP 2 ĐỢT (UC-19 – UC-24)

## 5.1. UC-19: Mở Lớp học phần dự kiến, Xếp phòng học & Thời khóa biểu

| Mã Use Case | UC-19 | Mã Màn hình (SCR) | SCR-026 (Mở Lớp học phần, Xếp phòng & TKB) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | LHP_OPEN_SCHEDULE | **Tham chiếu BRD/SRS** | FR-PDT-01, PLAN-03, BR-07, BR-22, AC-07 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Bản ghi NAM_HOC_HOC_KY, MON_HOC và PHONG_HOC (Đang sử dụng) đã tồn tại.
- **Hậu điều kiện:** Tạo bản ghi LOP_HOC_PHAN ở trạng thái Dự kiến (SiSoHienTai = 0, cột RowVersion tự sinh); đảm bảo không trùng lịch phòng/GV và SiSoToiDa <= PHONG_HOC.SucChuaToiDa.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-026 (Mở Lớp học phần, Xếp phòng & TKB))

***Hình 5.1.*** *Wireframe SCR-026 – Giao diện Mở Lớp học phần, Xếp phòng học & Kiểm tra xung đột TKB*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHP** | Textbox | Có | VARCHAR(20) | Duy nhất trong học kỳ (UNIQUE, ERR-DATA-001). |
| **maHocKy / maMonHoc** | Dropdowns | Có | VARCHAR(10) / VARCHAR(15) | Tồn tại trong NAM_HOC_HOC_KY và MON_HOC (Đang áp dụng). |
| **maPhong** | Select (kèm sức chứa) | Có | VARCHAR(15) | Tồn tại trong PHONG_HOC (Đang sử dụng); không trùng khung Thứ–Tiết–Tuần (BR-07). |
| **thu, tietBatDau, soTiet** | Select / Number | Có | Thu_TietBD_SoTiet VARCHAR(30) | thu trong [2..8]; tietBatDau trong [1..15]; soTiet >= 1 và tietBatDau + soTiet - 1 <= 15. |
| **tuanHoc** | Multi-week Picker | Có | VARCHAR(50) | Chuỗi tuần hoạt động (VD: 1-15); không giao trùng phòng/GV (BR-07). |
| **siSoToiThieu / siSoToiDa** | Number Inputs | Có | INT | 1 <= siSoToiThieu <= siSoToiDa <= PHONG_HOC.SucChuaToiDa (ERR-PLAN-002). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT chọn học kỳ, môn học, phòng học, khung Thứ–Tiết–Tuần, sĩ số min/max và bấm Kiểm tra xung đột (API-048) hoặc Lưu lớp (API-047); (2) Java API truy vấn đối chiếu giao tập (Thứ, Tiết, Tuần) trên LOP_HOC_PHAN (khác Đã hủy), PHIEU_DAY_BU (Đã duyệt dạy bù) và TUI_BAI_THI; (3) Kiểm tra SiSoToiDa <= SucChuaToiDa và lưu LOP_HOC_PHAN (Dự kiến).
- **Luồng rẽ nhánh (Tăng sĩ số Đợt điều chỉnh):** Trong Đợt điều chỉnh bổ sung (UC-22), CV.PĐT được tăng SiSoToiDa của lớp đang Mở đăng ký để tiếp nhận SV chuyển từ lớp bị hủy, nhưng vẫn bắt buộc SiSoToiDaMoi <= PHONG_HOC.SucChuaToiDa (BR-07).
- **Luồng ngoại lệ:** Trùng phòng hoặc lịch GV -> ERR-PLAN-001 (422, chỉ rõ mã lớp/ca thi xung đột). Vượt sức chứa phòng -> ERR-PLAN-002 (422, AC-07). Xóa cứng lớp -> ERR-DATA-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-047 GET/POST/PUT /api/v1/course-sections; API-048 POST /api/v1/course-sections/check-conflict
- **Tác động CSDL (ERD v7.1):** Đọc NAM_HOC_HOC_KY, MON_HOC, PHONG_HOC, PHIEU_DAY_BU, TUI_BAI_THI; Ghi LOP_HOC_PHAN.

## 5.2. UC-20: Phân công Giảng viên giảng dạy Lớp học phần (Chống trùng lịch)

| Mã Use Case | UC-20 | Mã Màn hình (SCR) | SCR-027 (Phân công Giảng viên giảng dạy – Giáo vụ Khoa) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Giáo vụ Khoa (ROLE_GIAOVUKHOA) |
| **Mã quyền (MaQuyen)** | LHP_ASSIGN_GV | **Tham chiếu BRD/SRS** | FR-KHOA-01, PLAN-02, BR-03, BR-07, AC-07 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Lớp học phần thuộc môn của Khoa GVK phụ trách (MON_HOC.MaKhoa == JWT.maKhoa); giảng viên chọn ở trạng thái Đang giảng dạy.
- **Hậu điều kiện:** Cập nhật LOP_HOC_PHAN.MaGV; hiển thị lên TKB dạy của GV và lớp đủ điều kiện chuyển Mở đăng ký.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-027 (Phân công Giảng viên giảng dạy – Giáo vụ Khoa))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHP** | Row Selector | Có | VARCHAR(20) | Thuộc đúng Khoa của GVK, trạng thái thuộc {Dự kiến, Mở đăng ký, Đã chốt lớp, Đang học}. |
| **maGV** | Dropdown | Có | VARCHAR(20) | Thuộc GIANG_VIEN của Khoa, TrangThaiGV = 'Đang giảng dạy' (BR-03), không trùng lịch dạy/coi thi toàn trường (BR-07). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) GVK chọn giảng viên đứng lớp cho các LHP thuộc Khoa và gửi API-049; (2) Java API kiểm tra TrangThaiGV == 'Đang giảng dạy' và quét xung đột lịch toàn trường (lớp khác, phiếu dạy bù đã duyệt, ca coi thi); (3) Cập nhật LOP_HOC_PHAN.MaGV.
- **Luồng ngoại lệ:** Trùng lịch GV -> ERR-PLAN-001 (422, AC-07). Chọn GV Ngừng giảng dạy -> ERR-VAL-001 (400). GVK phân công lớp của Khoa khác -> ERR-RBAC-003 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-049 PUT /api/v1/course-sections/{maLHP}/assign-lecturer
- **Tác động CSDL (ERD v7.1):** Đọc GIANG_VIEN, MON_HOC, LOP_HOC_PHAN, PHIEU_DAY_BU, TUI_BAI_THI; Ghi LOP_HOC_PHAN(MaGV).

## 5.3. UC-21: Lập, Phê duyệt Phiếu Báo nghỉ – Dạy bù & Tra cứu TKB tuần

| Mã Use Case | UC-21 | Mã Màn hình (SCR) | SCR-028 (TKB tuần & Lập Dạy bù), SCR-029 (Duyệt Dạy bù) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (SV/GV) & Admin MVC BFF (CV.PĐT) | **Tác nhân (Actors)** | Giảng viên / CVHT (Lập); CV.PĐT (Duyệt); Sinh viên (Xem TKB) |
| **Mã quyền (MaQuyen)** | DAYBU_REQUEST, DAYBU_APPROVE | **Tham chiếu BRD/SRS** | FR-GV-01, FR-PDT-01, FR-SV-03, PLAN-04, BR-07, AC-07 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Lớp học phần ở trạng thái Đang học; chỉ giảng viên phụ trách lớp được lập phiếu báo nghỉ – dạy bù.
- **Hậu điều kiện:** Lưu PHIEU_DAY_BU (Chờ duyệt dạy bù); khi CV.PĐT duyệt sang Đã duyệt dạy bù, lịch dạy bù tự động cập nhật lên TKB tuần của SV/GV và tính vào khối lượng Tiết thực dạy quyết toán thù lao.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-028 (TKB tuần & Lập Dạy bù), SCR-029 (Duyệt Dạy bù))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHP** | Dropdown | Có | VARCHAR(20) | Lớp đang học có LOP_HOC_PHAN.MaGV == JWT.maTaiKhoan. |
| **buoiNghi / ngayDayBu** | Date Pickers | Có | DATE | Thỏa VAL-01; buoiNghi khớp lịch học TKB; ngayDayBu >= CURRENT_DATE và không rơi vào LichNghiLeJSON. |
| **tietBatDau, soTiet** | Select / Number | Có | TietBD_SoTiet VARCHAR(20) | soTiet khớp số tiết của buổi nghỉ; nằm trong [1..15]. |
| **maPhongBu** | Select (phòng trống) | Có | VARCHAR(15) | Tồn tại trong PHONG_HOC, SucChuaToiDa >= LHP.SiSoHienTai, không trùng phòng/GV (BR-07). |
| **lyDo** | Textarea | Có | NVARCHAR(300) | 5–300 ký tự giải trình lý do báo nghỉ. |
| **action (SCR-029)** | Buttons | Có (P.ĐT) | Enum | {'APPROVE', 'REJECT'} kèm ghi chú nếu từ chối. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) SV/GV xem TKB tuần qua API-050 (tự gộp LOP_HOC_PHAN và PHIEU_DAY_BU đã duyệt, đánh dấu buổi nghỉ); (2) GV lập phiếu báo nghỉ – dạy bù qua API-051 -> kiểm tra tức thời phòng trống & lịch GV -> INSERT PHIEU_DAY_BU (MaGV=JWT.maTK, TrangThai='Chờ duyệt dạy bù'); (3) CV.PĐT mở SCR-029 kiểm tra lại xung đột phòng tại thời điểm duyệt và quyết định qua API-052 (Đã duyệt dạy bù / Từ chối).
- **Luồng ngoại lệ:** Phòng đã bị chiếm hoặc GV trùng lịch/ca thi -> ERR-PLAN-001 (422, AC-07). Phòng bù nhỏ hơn sĩ số hiện tại -> ERR-PLAN-002 (422).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-050 GET /api/v1/timetables/me; API-051 POST /api/v1/makeup-classes; API-052 POST /api/v1/makeup-classes/{id}/decide
- **Tác động CSDL (ERD v7.1):** Đọc LOP_HOC_PHAN, PHONG_HOC, TUI_BAI_THI, DANG_KY_VA_KET_QUA_HOC_TAP; Ghi PHIEU_DAY_BU (giữ trực tiếp MaGV phục vụ quyết toán thù lao).

## 5.4. UC-22: Cấu hình 2 Đợt ĐKHP (Chính / Điều chỉnh) & Chốt sổ Đăng ký học kỳ

| Mã Use Case | UC-22 | Mã Màn hình (SCR) | SCR-030 (Cấu hình 2 Đợt ĐKHP & Chốt sổ HK) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (ROLE_DAOTAO_CV) |
| **Mã quyền (MaQuyen)** | DKHP_PERIOD_CONFIG | **Tham chiếu BRD/SRS** | FR-PDT-01, PLAN-03, REG-01, BR-07, BR-09, AC-08/09 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Học kỳ đã có biểu phí (UC-25) và các lớp học phần đã có đủ GV, phòng học, TKB hợp lệ.
- **Hậu điều kiện:** Mở Đợt 1 chuyển các LHP hợp lệ từ Dự kiến -> Mở đăng ký; khi bấm Chốt sổ ĐKHP học kỳ (Đã khóa sổ đăng ký), chuyển toàn bộ LHP sang Đã chốt lớp, khóa cứng biểu phí (BR-09) và sinh bảng kê CONG_NO_HOC_KY (Chờ thanh toán).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-030 (Cấu hình 2 Đợt ĐKHP & Chốt sổ HK))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maHocKy** | Dropdown | Có | VARCHAR(10) | Học kỳ chưa ở trạng thái Đã khóa sổ đăng ký. |
| **dotChinhStart / dotChinhEnd** | DateTime Pickers | Có | ISO-8601 (+07:00) | Lưu vào MocDKHP_DRL_JSON; hỗ trợ phân khung giờ mở cổng theo khóa học (NFR-05). |
| **dotDieuChinhStart / dotDieuChinhEnd** | DateTime Pickers | Có | ISO-8601 (+07:00) | dotChinhEnd <= dotDieuChinhStart < dotDieuChinhEnd <= NgayChotSoDK. |
| **trangThaiDotDK** | Action Stepper | Có | NVARCHAR(30) | Chưa mở -> Mở đăng ký chính thức -> Mở điều chỉnh bổ sung -> Đã khóa sổ đăng ký. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT cấu hình lịch 2 đợt qua API-053; (2) Mở Đợt 1 chuyển LHP hợp lệ sang Mở đăng ký; (3) Sau Đợt 1 và sau khi TP.ĐT duyệt hủy lớp thiếu sĩ số (UC-24), mở Đợt điều chỉnh bổ sung; (4) Kết thúc Đợt 2, CV.PĐT bấm Chốt sổ ĐKHP học kỳ (API-054) -> Atomic Transaction: kiểm tra không còn LHP ở Chờ duyệt hủy, cập nhật TrangThaiDotDK = 'Đã khóa sổ đăng ký', chuyển toàn bộ LHP -> Đã chốt lớp, khóa biểu phí BR-09 và sinh CONG_NO_HOC_KY (Chờ thanh toán, đã trừ miễn BHYT BR-10, miễn giảm CS và khấu trừ kỳ trước).
- **Luồng ngoại lệ:** Còn lớp kẹt ở trạng thái Chờ duyệt hủy khi bấm Chốt sổ -> 409 Conflict (ERR-VAL-001).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-053 PUT /api/v1/semesters/{maHK}/registration-periods; API-054 POST /api/v1/semesters/{maHK}/lock-registrations
- **Tác động CSDL (ERD v7.1):** Ghi NAM_HOC_HOC_KY, LOP_HOC_PHAN, DANG_KY_VA_KET_QUA_HOC_TAP, CONG_NO_HOC_KY (Atomic Transaction).

## 5.5. UC-23: Đăng ký & Hủy đăng ký Học phần tín chỉ (3 ĐK & RowVersion)

| Mã Use Case | UC-23 | Mã Màn hình (SCR) | SCR-031 (Đăng ký & Hủy đăng ký Học phần tín chỉ – SV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (Mobile / PC) | **Tác nhân (Actors)** | Sinh viên (ROLE_SINHVIEN) |
| **Mã quyền (MaQuyen)** | DKHP_REGISTER_SELF | **Tham chiếu BRD/SRS** | FR-SV-02, REG-01, BR-05, BR-06, BR-22, NFR-04/05, SSD-02, AC-05/06/26 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Thời điểm hiện tại (UTC+07:00) thuộc Đợt ĐK chính thức hoặc Đợt điều chỉnh bổ sung của khóa SV; SV ở trạng thái {Đang học, Cảnh báo học vụ}, CoKhoaCongHocPhi = 0; lớp ở trạng thái Mở đăng ký.
- **Hậu điều kiện:** Đăng ký thành công: tăng SiSoHienTai += 1 (đổi RowVersion), lưu DANG_KY_VA_KET_QUA_HOC_TAP (Đã đăng ký, CoPhanLoai), cập nhật học phí tạm tính. Hủy trong hạn: xóa mềm TrangThaiDK = 'Đã hủy đăng ký' (BR-22), giảm SiSoHienTai -= 1 và trừ học phí tạm tính.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-031 (Đăng ký & Hủy đăng ký Học phần tín chỉ – SV))

***Hình 5.2.*** *Wireframe SCR-031 – Giao diện Đăng ký & Hủy Học phần tín chỉ 2 đợt (Mobile/PC – BR-05/06)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maHocKy** | Auto / Read-only | Có | VARCHAR(10) | Học kỳ đang mở cổng đăng ký. |
| **maLHP** | Nút Đăng ký theo dòng | Có | VARCHAR(20) | Lớp đang ở trạng thái Mở đăng ký. |
| **rowVersion** | Hidden Metadata | Có | Base64 (ROWVERSION) | Thỏa VAL-14, gửi lên để đối chiếu khóa lạc quan chống vượt sĩ số (BR-06). |
| **Cột hiển thị bảng lớp mở** | Responsive Table | Chỉ xem | DTO từ API-055 | MaLHP, Nhóm, TenMonHoc, SoTinChi, GV, Thứ/Tiết/Tuần, Phòng, SiSoHienTai/SiSoToiDa, Nhãn tự động (Học mới/Học lại/Học cải thiện), Tổng TC (../30 hoặc ../15), Học phí tạm tính. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Đăng ký (API-056, khớp SSD-02):** (1) SV tải lớp mở qua API-055 (đọc trên RCSI không khóa chặn); server tự gắn nhãn Học mới / Học lại (F) / Học cải thiện (D, C) và khóa nút nếu đã đạt B/A (>= 7.0); (2) SV bấm Đăng ký gửi {maLHP, rowVersion}; (3) Java API kiểm tra tuần tự đúng 3 điều kiện BR-05 (tuyệt đối KHÔNG xét môn tiên quyết): ĐK1 SiSoHienTai < SiSoToiDa, ĐK2 không trùng TKB tuần & không trùng MaMonHoc trong kỳ, ĐK3 tổng TC <= 30 (thường) hoặc <= 15 (Cảnh báo HV); (4) Mở SQL Transaction thực thi UPDATE LOP_HOC_PHAN SET SiSoHienTai = SiSoHienTai + 1 WHERE MaLHP=? AND RowVersion=? AND SiSoHienTai < SiSoToiDa AND TrangThaiLHP=N'Mở đăng ký'; nếu affected=0 thì ROLLBACK trả 409 ERR-REG-002; nếu affected=1 thì INSERT DANG_KY_VA_KQHT, cập nhật học phí tạm tính, COMMIT và trả 200 OK (P95 < 2.0s, cao điểm < 3.0s).
- **Luồng chính – Hủy đăng ký (API-057):** Trong thời hạn mở cổng, SV bấm Hủy -> Transaction chuyển TrangThaiDK = 'Đã hủy đăng ký' (cấm DELETE theo BR-22), giảm SiSoHienTai đi 1 và trừ lại học phí tạm tính.
- **Luồng ngoại lệ:** Ngoài hạn / sai trạng thái SV -> ERR-REG-001 (422). Đầy chỗ hoặc xung đột RowVersion 2 SV cùng mili-giây -> ERR-REG-002 (409, AC-06). Trùng lịch/môn -> ERR-REG-003 (422). Vượt trần 30/15 TC -> ERR-REG-004 (422). Cải thiện môn B/A -> ERR-REG-005 (422, AC-05).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-055 GET /api/v1/registrations/open-sections; API-056 POST /api/v1/registrations; API-057 PUT /api/v1/registrations/{maDK}/cancel
- **Tác động CSDL (ERD v7.1):** Đọc SINH_VIEN, NAM_HOC_HOC_KY, MON_HOC; Đọc/Ghi LOP_HOC_PHAN(SiSoHienTai, RowVersion), DANG_KY_VA_KET_QUA_HOC_TAP, CONG_NO_HOC_KY (Transaction + RCSI + RowVersion).

| **Mẫu JSON Request & Response – API-056 POST /api/v1/registrations (SSD-02 / AC-06):**<br>/* Request */<br>{ "maLHP": "LHP01", "rowVersion": "AAAAAAAAGho=" }<br><br>/* 200 OK - Thread A thành công */<br>{<br>  "success": true, "code": "OK", "message": "Đăng ký lớp học phần LHP01 thành công.",<br>  "data": { "maDK_KQHT": 102485, "maLHP": "LHP01", "coPhanLoai": "Học mới", "siSo": "60/60", "tongTinChiKy": 18, "hocPhiTamTinh": 11700000 },<br>  "timestamp": "2026-11-20T08:00:01.245+07:00"<br>} |
| --- |

## 5.6. UC-24: Lập & Duyệt Hủy lớp thiếu sĩ số / Mở đặc thù / Hủy sau chốt sổ

| Mã Use Case | UC-24 | Mã Màn hình (SCR) | SCR-032 (Lập & Duyệt Tờ trình Hủy lớp / Mở đặc thù) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Chuyên viên P.ĐT (Lập); Trưởng P.ĐT (Phê duyệt bất kiêm nhiệm) |
| **Mã quyền (MaQuyen)** | LHP_CANCEL_REQUEST, LHP_CANCEL_APPROVE | **Tham chiếu BRD/SRS** | FR-PDT-01, FR-TPDT-01, REG-02, BR-08, BR-22, NFR-06, AC-08 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Trước chốt sổ: Đợt 1 đã đóng và SiSoHienTai < SiSoToiThieu. Hủy bất khả kháng sau chốt sổ: lớp đang ở Đã chốt lớp hoặc Đang học.
- **Hậu điều kiện:** Tuân thủ bất kiêm nhiệm (NguoiDuyet_TPDT != NguoiLap): Duyệt hủy trước chốt -> lớp sang Đã hủy, lượt ĐK sang Hủy do lớp bị hủy, giải phóng phòng/GV; Mở đặc thù -> quay về Mở đăng ký; Hủy sau chốt -> tự động sinh PHIEU_HOAN_PHI chuyển Kế toán và ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-032 (Lập & Duyệt Tờ trình Hủy lớp / Mở đặc thù))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHPList[]** | Checkbox Grid | Có | ARRAY<VARCHAR(20)> | Lớp có SiSoHienTai < SiSoToiThieu (hủy thiếu SS) hoặc đang Đã chốt lớp/Đang học (hủy sau chốt). |
| **loaiDeXuat** | Radio Group | Có | Enum | {'HUY_THIEU_SI_SO', 'MO_DAC_THU', 'HUY_SAU_CHOT_SO'}. |
| **lyDo / fileMinhChung** | Textarea / File | Có / Không | NVARCHAR(500) / .pdf/.jpg | lyDo bắt buộc; minh chứng (nếu có) thỏa VAL-10 (<= 5MB). |
| **action (TP.ĐT duyệt)** | Buttons | Có (TP.ĐT) | Enum | {'APPROVE_CANCEL', 'APPROVE_SPECIAL_OPEN', 'REJECT'} kèm ghi chú. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT lọc lớp thiếu sĩ số (API-058) và lập tờ trình (API-059) -> chuyển lớp sang Chờ duyệt hủy, INSERT TO_TRINH_PHE_DUYET (NguoiLap=JWT.maTK, NguoiDuyet_TPDT=NULL); (2) Trưởng P.ĐT duyệt qua API-077 -> kiểm tra chốt Bất kiêm nhiệm JWT.maTK != TO_TRINH.NguoiLap; (3) Mở Atomic Transaction: nếu APPROVE_CANCEL trước chốt -> Đã hủy + Hủy do lớp bị hủy + giải phóng phòng/GV; nếu APPROVE_SPECIAL_OPEN/REJECT -> quay về Mở đăng ký; nếu APPROVE_CANCEL sau chốt sổ -> Đã hủy + tự tính SoTienHoan theo đơn giá lưu cứng BR-09 + INSERT PHIEU_HOAN_PHI (Chờ Kế toán xử lý) + chuyển CONG_NO_HOC_KY sang Có số dư chờ hoàn; ghi AUDIT_LOG.
- **Luồng ngoại lệ:** Người lập tờ trình tự duyệt -> ERR-RBAC-002 (403, AC-08). CV.PĐT tự hủy thẳng lớp không qua tờ trình -> ERR-RBAC-001 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-058 GET /api/v1/course-sections/under-enrolled; API-059 POST /api/v1/course-sections/cancel-requests; API-077 POST /api/v1/approvals/{maToTrinh}/decide
- **Tác động CSDL (ERD v7.1):** Ghi LOP_HOC_PHAN, DANG_KY_VA_KET_QUA_HOC_TAP, TO_TRINH_PHE_DUYET, PHIEU_HOAN_PHI, CONG_NO_HOC_KY, AUDIT_LOG (Atomic Transaction).

# CHƯƠNG 6. ĐẶC TẢ PHÂN HỆ 5 – TÀI CHÍNH, BHYT, ĐỐI SOÁT VIETQR 24H LV & THÙ LAO (UC-25 – UC-30)

## 6.1. UC-25: Cấu hình Biểu phí tín chỉ, BHYT, BHTN tự nguyện & Định mức thù lao GV

| Mã Use Case | UC-25 | Mã Màn hình (SCR) | SCR-033 (Cấu hình Biểu phí & Định mức thù lao) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Phòng Kế toán (ROLE_KETOAN) |
| **Mã quyền (MaQuyen)** | FIN_FEE_CONFIG | **Tham chiếu BRD/SRS** | FR-KT-01, FIN-01, BR-09, AC-09 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** NAM_HOC_HOC_KY đã được khởi tạo và chưa chốt sổ đăng ký (TrangThaiDotDK != 'Đã khóa sổ đăng ký').
- **Hậu điều kiện:** Lưu đơn giá tín chỉ, mức thu BHYT bắt buộc, định mức BHTN tự nguyện (chỉ tính tiền khi SV đăng ký CoDangKyBHTN = 1) và định mức thù lao theo học vị/ca coi thi vào NAM_HOC_HOC_KY; tự động khóa cứng biểu phí khi học kỳ chốt sổ (BR-09).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-033 (Cấu hình Biểu phí & Định mức thù lao))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maHocKy** | Dropdown | Có | VARCHAR(10) | Chỉ cho phép sửa khi học kỳ chưa chốt sổ công nợ (ERR-FIN-003). |
| **donGiaTinChi** | Currency Input | Có | DECIMAL(18,0) | Thỏa VAL-08 (> 0 VNĐ); hỗ trợ cấu hình hệ số theo ngành/khóa & loại đăng ký (Học mới/Học lại/Cải thiện). |
| **phiBHYT / phiBHTN_TuNguyen** | Currency Inputs | Có | DECIMAL(18,0) (ERD v7.1) | Thỏa VAL-08 (>= 0 VNĐ; BHYT thu bắt buộc đầu năm trừ diện miễn BR-10; BHTN là mức phí tự nguyện chỉ cộng vào công nợ khi SV tích chọn CoDangKyBHTN = 1). |
| **donGiaCoiThi** | Currency Input | Có | DECIMAL(18,0) | Đơn giá 01 ca coi thi (> 0 VNĐ). |
| **dinhMucThuLaoTheoHocVi[]** | Key-Value Grid | Có | DinhMucThuLaoJSON | Đơn giá 01 tiết thực dạy theo Học vị (Cử nhân, Thạc sĩ, Tiến sĩ, PGS, GS), mọi mức > 0. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Kế toán chọn học kỳ, nhập các định mức thu & chi thù lao và lưu qua API-060; (2) API kiểm tra học kỳ chưa chốt sổ -> lưu NAM_HOC_HOC_KY và ghi AUDIT_LOG; (3) Biểu phí học kỳ mới hoàn toàn không làm thay đổi công nợ hay thù lao các học kỳ đã chốt sổ trước đó.
- **Luồng ngoại lệ:** Sửa/xóa biểu phí học kỳ đã chốt sổ -> ERR-FIN-003 (409 Conflict, AC-09). Giá trị tiền âm -> ERR-VAL-001 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-060 GET/PUT /api/v1/finance/semesters/{maHK}/fee-config
- **Tác động CSDL (ERD v7.1):** Đọc/Ghi NAM_HOC_HOC_KY(DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, DonGiaCoiThi, DinhMucThuLaoJSON), AUDIT_LOG.

## 6.2. UC-26: Kê khai thẻ BHYT địa phương & Duyệt Miễn thu / Miễn giảm chính sách

| Mã Use Case | UC-26 | Mã Màn hình (SCR) | SCR-034 (SV kê khai thẻ BHYT), SCR-035 (CTSV duyệt BHYT & Miễn giảm) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (SV) & Admin MVC BFF (CTSV) | **Tác nhân (Actors)** | Sinh viên (Nộp ảnh thẻ); Phòng CTSV (Duyệt miễn thu & chính sách) |
| **Mã quyền (MaQuyen)** | BHYT_SUBMIT_SELF, BHYT_EXEMPT_APPROVE | **Tham chiếu BRD/SRS** | FR-SV-04, FR-CTSV-01, CTSV-02, BR-10, NFR-02, AC-10 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Đã khởi tạo PHIEU_DIEM_REN_LUYEN của học kỳ đầu năm học cho sinh viên.
- **Hậu điều kiện:** Khi CTSV duyệt Hợp lệ – Đã miễn thu hoặc áp diện miễn giảm chính sách: bật CoMienThuBHYT = 1 / cập nhật TienMienGiam và tự động tính trừ trên CONG_NO_HOC_KY.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-034 (SV kê khai thẻ BHYT), SCR-035 (CTSV duyệt BHYT & Miễn giảm))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maSoBHXH (SCR-034)** | Textbox | Có | VARCHAR(20) | Đúng 10 chữ số (^[0-9]{10}$) theo mã BHXH chuẩn. |
| **anhTheBHYT (SCR-034)** | Image Upload | Có | .jpg / .png | Thỏa VAL-10 (<= 5MB, Magic Bytes JPEG/PNG), lưu GUID tại Private File Storage. |
| **decision (SCR-035)** | Buttons | Có (CTSV) | Enum | {'APPROVE', 'REJECT'} kèm lyDoTuChoi (bắt buộc nếu REJECT). |
| **phanTramMienGiam (Chính sách)** | Number Input | Có (CS) | DECIMAL(5,2) | Trong [0..100]% (diện con thương binh/hộ nghèo/chính sách theo FR-CTSV-01). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) SV nộp maSoBHXH + ảnh thẻ BHYT qua API-061 -> lưu GUID ngoài public, chuyển TrangThaiBHYT = 'Chờ CTSV duyệt'; (2) Cán bộ CTSV xem ảnh qua API-017 và duyệt bằng API-062: nếu APPROVE thì Transaction bật CoMienThuBHYT = 1, đặt 'Hợp lệ – Đã miễn thu' và tự trừ khoản BHYT trên CONG_NO_HOC_KY (BR-10, AC-10); nếu REJECT thì giữ nguyên khoản thu BHYT; (3) CTSV nạp danh sách miễn giảm chính sách qua API-063 -> cập nhật CONG_NO_HOC_KY.TienMienGiam và tính lại ConNo.
- **Luồng ngoại lệ:** Ảnh giả mạo / > 5MB -> ERR-FILE-001, ERR-FILE-002. Người khác gọi URL ảnh thẻ BHYT -> ERR-RBAC-003 (403, AC-26).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-061 POST /api/v1/health-insurance/me; API-062 POST /api/v1/health-insurance/{maPhieu}/decide; API-063 POST /api/v1/finance/policy-exemptions
- **Tác động CSDL (ERD v7.1):** Ghi PHIEU_DIEM_REN_LUYEN(MaSoBHXH, AnhTheBHYT, CoMienThuBHYT, TrangThaiBHYT), CONG_NO_HOC_KY (Transaction); Ghi Private File Storage.

## 6.3. UC-27: Xem bảng kê Công nợ, Sinh mã VietQR, Nộp biên lai & Tải Biên lai PDF

| Mã Use Case | UC-27 | Mã Màn hình (SCR) | SCR-036 (Công nợ, Thanh toán VietQR & Tải Biên lai PDF) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (Mobile / PC – Miễn trừ khi CoKhoaCongHocPhi = 1) | **Tác nhân (Actors)** | Sinh viên (ROLE_SINHVIEN), <<external>> Chuẩn VietQR EMVCo |
| **Mã quyền (MaQuyen)** | FIN_DEBT_SELF_VIEW, FIN_VIETQR_SUBMIT | **Tham chiếu BRD/SRS** | FR-SV-04, FIN-02, BR-11, BR-23, NFR-02, BM-FIN-01, AC-11/23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** SV có CONG_NO_HOC_KY trong kỳ; để gửi xác nhận chuyển khoản mới, SV không được có giao dịch nào khác đang Chờ đối soát.
- **Hậu điều kiện:** Sinh mã động VietQR gắn MaThamChieuQR duy nhất; khi SV tải ảnh biên lai, giao dịch sang Chờ đối soát kèm CreatedAt (UTC+07:00, chưa giảm ConNo). Nộp <= 23:59:59 Ngày hạn chót không bị khóa cổng.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-036 (Công nợ, Thanh toán VietQR & Tải Biên lai PDF))

***Hình 6.1.*** *Wireframe SCR-036 – Giao diện Bảng kê Công nợ, Mã động VietQR EMVCo & Tải Biên lai PDF*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maCongNo** | Selector | Có | BIGINT | Thuộc về JWT.maSV và ConNo > 0. |
| **Bảng kê Công nợ** | Summary Card | Chỉ xem | CONG_NO_HOC_KY | HocPhiTC, PhiBHYT (bắt buộc trừ diện miễn BR-10), CoDangKyBHTN (BIT MĐ: 0 – tự chọn theo nhu cầu SV) & PhiBHTN, TienMienGiam, KhauTruKyTruoc, TongPhaiThu, DaThanhToan, ConNo, NgayHanChotHocPhi (<= 23:59:59 UTC+07). |
| **coDangKyBHTN** | Toggle Switch | Không (MĐ: 0) | BIT (CONG_NO_HOC_KY) | Tùy chọn theo nhu cầu SV (0: Không đăng ký = 0đ; 1: Đăng ký = cộng định mức PhiBHTN). Chỉ cho phép thay đổi khi công nợ ở Chờ thanh toán và chưa gửi biên lai Chờ đối soát. |
| **soTienChuyen** | Currency Input | Có | DECIMAL(18,0) | Thỏa VAL-08 (> 0 và <= ConNo); mặc định điền bằng ConNo. |
| **ngayChuyenKhoan** | Date Picker | Có | DATE | Thỏa VAL-01, <= CURRENT_DATE (UTC+07). |
| **anhBienLai** | Image Upload | Có (Nộp) | .jpg / .png | Thỏa VAL-10 (<= 5MB, Magic Bytes JPEG/PNG), lưu GUID tại Private File Storage. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) SV mở SCR-036 gọi API-064 xem bảng kê công nợ, hạn chót đóng HP và lịch sử giao dịch (vẫn mở khi bị khóa cổng); (2) Khi công nợ ở Chờ thanh toán và chưa có GD Chờ đối soát, SV tùy chọn tích/bỏ tích 'Đăng ký Bảo hiểm tai nạn tự nguyện' (cập nhật CONG_NO_HOC_KY.CoDangKyBHTN, mặc định 0 = 0đ; tự động khóa tích khi đã gửi biên lai hoặc đã thanh toán); (3) Bấm Tạo mã VietQR (API-065) -> sinh MaThamChieuQR (VAL-12) & chuỗi EMVCo Napas247 Method 12; (4) Chuyển khoản xong gửi ảnh biên lai qua API-066 vào Chờ đối soát (CreatedAt UTC+07, chưa giảm nợ); (5) Sau khi Kế toán gạch nợ đủ 100%, bấm Tải Biên lai PDF (API-067) mở BM-FIN-01.
- **Luồng ngoại lệ:** Đã có 01 giao dịch đang Chờ đối soát -> ERR-FIN-001 (409). Ảnh biên lai sai định dạng / > 5MB -> ERR-FILE-001, ERR-FILE-002. Tải biên lai của SV khác -> ERR-RBAC-003 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-064 GET/PATCH /api/v1/finance/me/debts (và /debts/{maCongNo}/bhtn); API-065 POST /api/v1/vietqr-transactions/generate; API-066 POST /api/v1/vietqr-transactions/{id}/receipt; API-067 GET /api/v1/finance/debts/{maCongNo}/receipt-pdf
- **Tác động CSDL (ERD v7.1):** Đọc NAM_HOC_HOC_KY; Đọc/Ghi CONG_NO_HOC_KY(CoDangKyBHTN, PhiBHTN, TongPhaiThu, ConNo); Ghi GIAO_DICH_VIETQR; Ghi Private File Storage.

## 6.4. UC-28: Đối soát sao kê VietQR (24h LV), Gạch nợ, Thanh toán 1 phần & Từ chối

| Mã Use Case | UC-28 | Mã Màn hình (SCR) | SCR-037 (Hàng đợi Đối soát sao kê VietQR 24h LV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Phòng Kế toán (ROLE_KETOAN) |
| **Mã quyền (MaQuyen)** | FIN_VIETQR_RECONCILE | **Tham chiếu BRD/SRS** | FR-KT-01, FIN-02, BR-11, BR-23, NFR-04/06, BM-FIN-01, AC-11/23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Giao dịch VietQR đang ở trạng thái Chờ đối soát.
- **Hậu điều kiện:** CONFIRM_FULL: lưu MaGDNganHang UNIQUE, ConNo=0đ, Đã thanh toán đủ, tự mở khóa cổng (CoKhoaCongHocPhi=0), xuất Biên lai PDF (BM-FIN-01). CONFIRM_PARTIAL: sang Thanh toán một phần (ConNo>0đ). REJECT: sang Từ chối đối soát, mở tạo QR mới (nếu sau 00:00 hạn chót lập tức bật CoKhoaCongHocPhi=1). Mọi thao tác ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-037 (Hàng đợi Đối soát sao kê VietQR 24h LV))

***Hình 6.2.*** *Wireframe SCR-037 – Giao diện Hàng đợi Đối soát sao kê VietQR 24h LV (Phòng Kế toán)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **Hàng đợi đối soát** | Priority Table | Chỉ xem | GIAO_DICH_VIETQR | Sắp xếp CoQuaHan24h DESC, CreatedAt ASC (gắn nhãn đỏ 'Quá hạn đối soát' đẩy lên đầu nếu quá 24h LV hành chính). |
| **action** | 3 Action Buttons | Có | Enum | {'CONFIRM_FULL', 'CONFIRM_PARTIAL', 'REJECT'}. |
| **maGDNganHang** | Textbox | Có (Confirm) | VARCHAR(50) | Thỏa VAL-13, bắt buộc UNIQUE toàn bảng chống gạch nợ trùng (ERR-FIN-002). |
| **soTienThucNhan** | Currency Input | Có (Confirm) | DECIMAL(18,0) | Thỏa VAL-08: > 0; CONFIRM_PARTIAL phải < ConNo; CONFIRM_FULL phải == ConNo. |
| **lyDoTuChoi** | Textarea | Có (Reject) | NVARCHAR(300) | Bắt buộc giải trình (sai tiền, biên lai mờ, tiền chưa vào) hiển thị cho SV. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Kế toán mở SCR-037 (API-068), xem ảnh biên lai (API-017) và đối chiếu sao kê ngân hàng theo MaThamChieuQR; (2) Nhập maGDNganHang, soTienThucNhan (hoặc lyDoTuChoi) gửi API-069; (3) Java API mở Atomic Transaction: kiểm tra TrangThai=='Chờ đối soát' và UNIQUE(MaGDNganHang); nếu Confirm -> cập nhật Đã xác nhận, cộng DaThanhToan, tính lại ConNo (nếu ConNo==0 thì chuyển Đã thanh toán đủ, mở khóa CoKhoaCongHocPhi=0 và gọi OpenPDF sinh BM-FIN-01 lưu GUID); nếu Reject -> cập nhật Từ chối đối soát và nếu NOW(UTC+07) >= (NgayHanChotHocPhi + 1d 00:00:00) lập tức bật CoKhoaCongHocPhi = 1 (BR-23); ghi AUDIT_LOG rồi COMMIT.
- **Luồng ngoại lệ:** Trùng MaGDNganHang -> ROLLBACK trả ERR-FIN-002 (409 Conflict, AC-11). Giao dịch đã được kế toán khác xử lý -> 409 Conflict.

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-068 GET /api/v1/vietqr-transactions/pending; API-069 POST /api/v1/vietqr-transactions/{id}/reconcile
- **Tác động CSDL (ERD v7.1):** Ghi GIAO_DICH_VIETQR, CONG_NO_HOC_KY, TAI_KHOAN(CoKhoaCongHocPhi), AUDIT_LOG (Atomic Transaction); Ghi Private File Storage (BM-FIN-01.pdf).

| **Mẫu JSON Request & Response – API-069 POST /api/v1/vietqr-transactions/88412/reconcile:**<br>/* Request */<br>{ "action": "CONFIRM_FULL", "maGDNganHang": "FT2632499182041", "soTienThucNhan": 11700000, "lyDoTuChoi": null }<br><br>/* 200 OK - Gạch nợ đủ 100%, tự mở khóa cổng & sinh Biên lai PDF */<br>{<br>  "success": true, "code": "OK", "message": "Đã xác nhận gạch nợ thành công và xuất Biên lai điện tử.",<br>  "data": { "maGiaoDichQR": 88412, "trangThai": "Đã xác nhận", "conNo": 0, "trangThaiCongNo": "Đã thanh toán đủ", "portalUnlocked": true, "fileBienLaiPDF": "receipt-9f8a21c4-bm-fin-01.pdf" },<br>  "timestamp": "2026-11-21T09:15:30+07:00"<br>} |
| --- |

## 6.5. UC-29: Tự động Quét Khóa cổng quá hạn HP (00:00) & Gắn nhãn Quá hạn 24h LV

| Mã Use Case | UC-29 | Mã Màn hình (SCR) | (Background Scheduler – Không có màn hình nhập liệu) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Java Core API (Background Job – UTC+07:00) | **Tác nhân (Actors)** | <<system>> Scheduler (UTC+07:00) |
| **Mã quyền (MaQuyen)** | Internal System Job | **Tham chiếu BRD/SRS** | FR-SV-04, FR-KT-01, FIN-02, BR-23, AC-23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Máy chủ đồng bộ giờ chuẩn Việt Nam UTC+07:00 (NTP); NAM_HOC_HOC_KY có NgayHanChotHocPhi và LichNghiLeJSON.
- **Hậu điều kiện:** Bật chính xác CoKhoaCongHocPhi = 1 cho SV quá hạn chưa nộp đúng hạn (tuyệt đối không bật CoCamThi); bật CoQuaHan24h = 1 cho giao dịch chờ đối soát quá 24 giờ làm việc hành chính.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu ((Background Scheduler – Không có màn hình nhập liệu))

| Tiến trình nền (Job) | Lịch chạy (UTC+07) | Quy tắc & Điều kiện xử lý bắt buộc |
| --- | --- | --- |
| **Job 1: scanOverdueFeeLock00h()** | 00:00:00 hằng ngày | Quét CONG_NO_HOC_KY có ConNo > 0 thuộc học kỳ có NgayHanChotHocPhi < CURRENT_DATE (trừ SV Đã tốt nghiệp). LOẠI TRỪ SV có giao dịch Chờ đối soát nộp đúng hạn (CreatedAt <= 23:59:59 Ngày hạn chót). Bật TAI_KHOAN.CoKhoaCongHocPhi = 1. KHÔNG chạm vào CoCamThi. |
| **Job 2: markOverdue24hWorkingHours()** | Mỗi 15 phút | Quét GIAO_DICH_VIETQR đang Chờ đối soát (CoQuaHan24h = 0). Tính tổng giờ làm việc hành chính từ CreatedAt đến NOW(UTC+07) loại trừ hoàn toàn Thứ Bảy, Chủ Nhật và các ngày trong LichNghiLeJSON. Nếu > 24.0 giờ thì đặt CoQuaHan24h = 1 đẩy lên đầu SCR-037. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Scheduler kích hoạt đúng giờ chuẩn UTC+07:00 với cơ chế Idempotent/Distributed Lock chống chạy trùng; (2) Cập nhật theo lô 1.000 bản ghi/transaction; (3) Ghi log vận hành tổng số tài khoản bị khóa cổng và giao dịch quá hạn 24h LV.
- **Luồng ngoại lệ:** Nếu Job 1 bị trễ do bảo trì 00:00–04:00, hệ thống tự chạy bù ngay khi dịch vụ khởi động lại. SV Đã tốt nghiệp (ConNo = 0đ) không bao giờ bị khóa.

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-070 Internal Jobs: scanOverdueFeeLock00h() & markOverdue24hWorkingHours()
- **Tác động CSDL (ERD v7.1):** Đọc NAM_HOC_HOC_KY, SINH_VIEN, CONG_NO_HOC_KY; Ghi TAI_KHOAN(CoKhoaCongHocPhi), GIAO_DICH_VIETQR(CoQuaHan24h).

## 6.6. UC-30: Xử lý Phiếu Hoàn phí / Khấu trừ kỳ sau & Quyết toán thù lao GV

| Mã Use Case | UC-30 | Mã Màn hình (SCR) | SCR-038 (2 Tab: Phiếu Hoàn phí / Quyết toán Thù lao GV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF (Kế toán) & Web HTML/JS (SV/GV xem cá nhân) | **Tác nhân (Actors)** | Phòng Kế toán (Xử lý & Xuất quyết toán); GV, SV (Xem cá nhân) |
| **Mã quyền (MaQuyen)** | FIN_REFUND_PROCESS, FIN_PAYROLL_SETTLE | **Tham chiếu BRD/SRS** | FR-KT-01, FIN-03, BR-09, BR-11, BR-22, AC-09/11 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** (Tab 1) Đã có PHIEU_HOAN_PHI (Chờ Kế toán xử lý) sinh tự động từ UC-24; (Tab 2) Học kỳ có biểu phí lưu cứng BR-09, dạy bù đã duyệt và ca coi thi.
- **Hậu điều kiện:** (Tab 1) Chuyển sang Đã khấu trừ kỳ sau (tự cộng số dư khấu trừ kỳ kế tiếp) hoặc Đã chi hoàn tiền, tuyệt đối không xóa biên lai cũ (BR-22); (Tab 2) Xuất bảng quyết toán thù lao .xlsx chuẩn.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-038 (2 Tab: Phiếu Hoàn phí / Quyết toán Thù lao GV))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maPhieuHoan (Tab 1)** | Row Selector | Có | INT | Phiếu đang ở trạng thái Chờ Kế toán xử lý. |
| **hinhThucXuLy (Tab 1)** | Radio Group | Có | Enum | {'KHAU_TRU_KY_SAU', 'CHI_HOAN_TIEN'}. |
| **ghiChuChungTu (Tab 1)** | Textbox | Có | NVARCHAR(255) | Số phiếu chi hoặc ghi chú chuyển khấu trừ (lưu AUDIT_LOG). |
| **maHocKy / maKhoa (Tab 2)** | Dropdowns | Có / Không | VARCHAR(10) | Lọc bảng quyết toán thù lao giảng dạy & coi thi theo học kỳ và Khoa. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Xử lý Hoàn phí (API-071):** (1) Kế toán chọn phiếu, chọn hình thức xử lý và nhập chứng từ; (2) Atomic Transaction cập nhật PHIEU_HOAN_PHI (NguoiXuLy_KT=JWT.maTK, TrangThai='Đã khấu trừ kỳ sau'/'Đã chi hoàn tiền'); nếu khấu trừ kỳ sau tự cộng SoTienHoan vào KhauTruKyTruoc kỳ kế tiếp; ghi AUDIT_LOG.
- **Luồng chính – Quyết toán Thù lao (API-072):** Java API tổng hợp từng GIANG_VIEN: Tổng Tiết thực dạy = tiết lớp đã dạy + tiết PHIEU_DAY_BU Đã duyệt dạy bù gắn trực tiếp MaGV (trừ buổi nghỉ); Tổng Ca coi thi; Thành tiền = (TongTietThucDay × DonGiaTheoHocVi trong DinhMucThuLaoJSON của kỳ) + (TongCaCoiThi × DonGiaCoiThi của kỳ) — dùng 100% đơn giá lưu cứng BR-09; xuất .xlsx.
- **Luồng ngoại lệ:** Xử lý lại phiếu hoàn đã chốt -> 409 Conflict. Thử xóa biên lai cũ -> ERR-DATA-002 (403, AC-11).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-071 GET/POST /api/v1/finance/refunds/{id}/process; API-072 GET /api/v1/finance/payroll/export
- **Tác động CSDL (ERD v7.1):** Đọc NAM_HOC_HOC_KY, GIANG_VIEN, LOP_HOC_PHAN, PHIEU_DAY_BU, TUI_BAI_THI; Ghi PHIEU_HOAN_PHI, CONG_NO_HOC_KY, AUDIT_LOG.

# CHƯƠNG 7. ĐẶC TẢ PHÂN HỆ 6 – ĐIỂM DANH, KHẢO THÍ DỌC PHÁCH, ĐIỂM & PHÚC KHẢO (UC-31 – UC-37)

## 7.1. UC-31: Điểm danh chuyên cần từng buổi (02 trễ = 01 vắng) & Khóa buổi cuối

| Mã Use Case | UC-31 | Mã Màn hình (SCR) | SCR-039 (Điểm danh chuyên cần – Mobile-First & PC) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (Mobile / PC) | **Tác nhân (Actors)** | Giảng viên (ROLE_GIANGVIEN) |
| **Mã quyền (MaQuyen)** | ATTENDANCE_MANAGE | **Tham chiếu BRD/SRS** | FR-GV-02, ACA-01, BR-12, AC-12 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Lớp học phần đang ở trạng thái Đang học và LOP_HOC_PHAN.MaGV == JWT.maTaiKhoan.
- **Hậu điều kiện:** Lưu điểm danh từng buổi vào BUOI_DIEM_DANH, quy đổi 02 đi trễ = 01 buổi vắng KP, cập nhật SoLanTre & TyLeVang trên DANG_KY_VA_KQHT. Khi bấm Khóa điểm danh buổi cuối -> đặt CoKhoaDiemDanhCuoi = 1 và tự động chuyển LOP_HOC_PHAN sang Chờ điểm thi.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-039 (Điểm danh chuyên cần – Mobile-First & PC))

***Hình 7.1.*** *Wireframe SCR-039 – Giao diện Điểm danh chuyên cần Mobile-First (02 trễ = 01 vắng KP)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHP** | Dropdown | Có | VARCHAR(20) | Lớp có MaGV == JWT.maTK và TrangThaiLHP == 'Đang học'. |
| **buoiSo / ngayHoc** | Select / Date | Có | INT / DATE | buoiSo >= 1; ngayHoc thỏa VAL-01 (khớp TKB hoặc phiếu dạy bù đã duyệt). |
| **soTietBuoi** | Read-only Number | Tự động | INT | Số tiết chuẩn của buổi học để tính tỷ lệ vắng theo số tiết. |
| **items[].maDK_KQHT** | Hidden ID | Có | BIGINT | Sinh viên có đăng ký hợp lệ (Đã chốt sổ) thuộc maLHP. |
| **items[].trangThaiChuyenCan** | Segmented Radio | Có | NVARCHAR(30) | Mặc định 'Có mặt'; chọn trong {'Có mặt', 'Vắng không phép', 'Vắng có phép', 'Đi trễ'}. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Điểm danh từng buổi (API-073):** (1) GV chọn lớp & buổi học (tất cả SV mặc định Có mặt); (2) Đánh dấu SV vắng/trễ và bấm Lưu; (3) Transaction Upsert vào BUOI_DIEM_DANH và tính lại cho từng SV: SoBuoiVangQuyDoi = FLOOR(TongSoLanDiTre / 2) (01 đi trễ lẻ không cộng); TongTietVangKP = SUM(SoTiet Vắng KP) + SoBuoiVangQuyDoi × SoTiet1BuoiChuan; TyLeVang = TongTietVangKP / (SoTietLT + SoTietTH) × 100%; tự tô đỏ cảnh báo nếu > 20.0%.
- **Luồng chính – Khóa điểm danh buổi cuối (API-074):** GV bấm Khóa điểm danh cuối -> Transaction bật CoKhoaDiemDanhCuoi = 1, chặn sửa về sau và tự động chuyển LOP_HOC_PHAN từ Đang học -> Chờ điểm thi.
- **Luồng ngoại lệ:** GV không phụ trách lớp gọi API -> ERR-RBAC-003 (403). Điểm danh khi lớp đã khóa -> 409 Conflict (ERR-VAL-001).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-073 GET/POST /api/v1/course-sections/{maLHP}/attendance; API-074 POST /api/v1/course-sections/{maLHP}/attendance/lock
- **Tác động CSDL (ERD v7.1):** Đọc MON_HOC, PHIEU_DAY_BU; Ghi BUOI_DIEM_DANH (chuẩn 3NF nối qua MaDK_KQHT), DANG_KY_VA_KET_QUA_HOC_TAP(SoLanTre, TyLeVang), LOP_HOC_PHAN(TrangThaiLHP).

## 7.2. UC-32: Nhập & Khóa Điểm quá trình, Điểm giữa kỳ trước kỳ thi

| Mã Use Case | UC-32 | Mã Màn hình (SCR) | SCR-040 (Nhập & Khóa Điểm quá trình, Giữa kỳ) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (Mobile / PC) | **Tác nhân (Actors)** | Giảng viên (ROLE_GIANGVIEN) |
| **Mã quyền (MaQuyen)** | GRADE_QTGK_MANAGE | **Tham chiếu BRD/SRS** | FR-GV-03, EXAM-02, BR-14, AC-14 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Lớp học phần ở trạng thái Đang học hoặc Chờ điểm thi, MaGV == JWT.maTK và điểm QT/GK chưa bị khóa.
- **Hậu điều kiện:** Lưu DiemQT, DiemGK vào DANG_KY_VA_KQHT; khi bấm Khóa điểm quá trình, điểm hiển thị ngay trên cổng Sinh viên (SCR-046) và khóa sửa trực tiếp.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-040 (Nhập & Khóa Điểm quá trình, Giữa kỳ))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHP** | Dropdown | Có | VARCHAR(20) | Lớp của GV đang ở {Đang học, Chờ điểm thi}. |
| **grades[].maDK_KQHT** | Row Key | Có | BIGINT | Thuộc đúng maLHP. |
| **grades[].diemQT** | Decimal Input | Có (tỷ trọng QT>0) | DECIMAL(4,2) | Thỏa VAL-05: trong [0.00..10.00]. |
| **grades[].diemGK** | Decimal Input | Có (tỷ trọng GK>0) | DECIMAL(4,2) | Thỏa VAL-05: trong [0.00..10.00]. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) GV nhập trực tiếp hoặc import mẫu Excel lớp và bấm Lưu tạm (API-075); (2) Trước kỳ thi, GV bấm Khóa điểm quá trình (API-076) -> kiểm tra 100% SV trong lớp có đủ điểm thành phần có tỷ trọng > 0, khóa chỉnh sửa trực tiếp và công bố điểm QT/GK lên SCR-046.
- **Luồng ngoại lệ:** Điểm ngoài [0..10] -> ERR-VAL-001 (400). Sửa sau khi đã khóa -> ERR-EXAM-002 (409, bắt buộc lập tờ trình UC-37).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-075 PUT /api/v1/course-sections/{maLHP}/grades/midterm; API-076 POST /api/v1/course-sections/{maLHP}/grades/midterm/lock
- **Tác động CSDL (ERD v7.1):** Đọc LOP_HOC_PHAN, MON_HOC; Ghi DANG_KY_VA_KET_QUA_HOC_TAP(DiemQT, DiemGK).

## 7.3. UC-33: Đề cử Giảng viên coi/chấm thi & Xác nhận bàn giao đề thi

| Mã Use Case | UC-33 | Mã Màn hình (SCR) | SCR-041 (Đề cử GV coi/chấm thi & Bàn giao đề thi – GVK) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | Giáo vụ Khoa (ROLE_GIAOVUKHOA) |
| **Mã quyền (MaQuyen)** | EXAM_NOMINATE_GV | **Tham chiếu BRD/SRS** | FR-KHOA-01, EXAM-01, BR-07, AC-07 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Giảng viên đề cử thuộc Khoa quản lý của GVK (MaKhoa == JWT.maKhoa) và đang ở trạng thái Đang giảng dạy.
- **Hậu điều kiện:** Danh sách GV đề cử coi thi, chấm thi cuối kỳ / chấm phúc khảo sẵn sàng cho P.ĐT phân công tại UC-34 & UC-37; trạng thái bàn giao đề thi của lớp được xác nhận.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-041 (Đề cử GV coi/chấm thi & Bàn giao đề thi – GVK))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maHocKy** | Dropdown | Có | VARCHAR(10) | Học kỳ đang hoạt động. |
| **vaiTroDeCu** | Checkbox Group | Có | Enum | {'COI_THI', 'CHAM_THI_CUOI_KY', 'CHAM_PHUC_KHAO'}. |
| **maGVList[]** | Multi-select | Có | ARRAY<VARCHAR(20)> | Mọi GV thuộc đúng Khoa của GVK và TrangThaiGV = 'Đang giảng dạy'. |
| **maLHP / coBanGiaoDeThi** | Toggle theo lớp | Có (Bàn giao) | VARCHAR(20) / BIT | Môn học thuộc Khoa của GVK; ghi nhận thời điểm xác nhận (UTC+07). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) GVK chọn danh sách giảng viên Khoa đề cử coi thi/chấm thi gửi P.ĐT qua API-078; (2) Sau khi bàn giao đề thi gốc/dự phòng cho P.ĐT, GVK tích xác nhận hoàn tất bàn giao đề thi theo từng LHP (API-079).
- **Luồng ngoại lệ:** Đề cử GV Khoa khác hoặc GV Ngừng giảng dạy -> ERR-RBAC-003 (403) / ERR-VAL-001 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-078 POST /api/v1/exams/nominations; API-079 PATCH /api/v1/exams/{maLHP}/paper-handover
- **Tác động CSDL (ERD v7.1):** Đọc GIANG_VIEN, MON_HOC; Ghi trạng thái đề cử & bàn giao gắn LOP_HOC_PHAN, TUI_BAI_THI.

## 7.4. UC-34: Xét ĐK dự thi (Cấm thi >20% / Cam kết HP), Lập phòng, Dọc phách & Giao túi

| Mã Use Case | UC-34 | Mã Màn hình (SCR) | SCR-042 (Điều phối Khảo thí – P.ĐT), SCR-043 (Lịch thi – SV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF & Web HTML/JS | **Tác nhân (Actors)** | CV.PĐT (Điều phối Khảo thí); Sinh viên (Xem lịch thi & SBD) |
| **Mã quyền (MaQuyen)** | EXAM_ROOM_PHACH_MANAGE | **Tham chiếu BRD/SRS** | FR-PDT-02, FR-SV-03, EXAM-01, BR-12, BR-13, BR-23, BM-EXAM-01/02, AC-12/13/23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Lớp học phần đã chuyển sang Chờ điểm thi (khóa điểm danh buổi cuối); Khoa đã gửi danh sách GV đề cử (UC-33).
- **Hậu điều kiện:** Gán CoCamThi = 1 (chỉ khi vắng KP > 20%) và CoCamKetHocPhi = 1 (nếu ConNo > 0đ – KHÔNG cấm thi); xuất Danh sách phòng thi BM-EXAM-01; sinh SoPhachAnDanh UNIQUE trên BAI_THI_PHACH (Đã dọc phách) và giao MaGVCham (Đã giao chấm).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-042 (Điều phối Khảo thí – P.ĐT), SCR-043 (Lịch thi – SV))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLHP** | Selector | Có | VARCHAR(20) | Lớp đang ở trạng thái Chờ điểm thi. |
| **maPhongThi, ngayThi, caThi** | Select / Date | Có (Lập phòng) | VARCHAR(15), DATE, VARCHAR(20) | Kiểm tra không trùng phòng thi và không trùng lịch 02 Cán bộ coi thi (BR-07). |
| **maTuiBaiThi** | Auto / Textbox | Có (Đóng túi) | VARCHAR(20) | UNIQUE, khởi tạo trạng thái Mới tạo túi. |
| **maGVCham** | Dropdown (từ DS Khoa) | Có (Giao túi) | VARCHAR(20) | Chỉ chọn GV thuộc danh sách Khoa đề cử ở UC-33 và đang Đang giảng dạy. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Xét ĐK dự thi (API-080):** Duyệt SV trong lớp: TyLeVang > 20.0% -> CoCamThi = 1, gán 0.0 / F, không lập SBD; TyLeVang <= 20.0% -> CoCamThi = 0 và nếu CONG_NO_HOC_KY.ConNo > 0đ thì đặt CoCamKetHocPhi = 1 (tuyệt đối KHÔNG cấm thi – BR-12, BR-23).
- **Luồng chính – Lập phòng, Xuất BM-EXAM-01 & Dọc phách (API-081, API-082):** (1) Chia phòng thi, phân công coi thi, xuất BM-EXAM-01 in đậm 'CẦN LÀM BẢN CAM KẾT HỌC PHÍ' cho SV có CoCamKetHocPhi = 1 (hệ thống không tạo form/lưu Bản cam kết giấy); (2) Đóng TUI_BAI_THI (Mới tạo túi), bấm Dọc phách -> xáo trộn bài thi (kể cả bài SV làm bản cam kết), sinh SoPhachAnDanh [UNIQUE] lưu BAI_THI_PHACH (Đã dọc phách) và lưu bản mật BM-EXAM-02 chỉ P.ĐT xem; (3) Giao túi cho MaGVCham chuyển Đã giao chấm; SV mở SCR-043 (API-083) xem lịch thi & SBD.
- **Luồng ngoại lệ:** Trùng phòng thi hoặc lịch GV coi thi -> ERR-PLAN-001 (422). Dọc phách lại túi đã giao chấm -> 409 Conflict.

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-080 POST /api/v1/exams/eligibility/run; API-081 POST /api/v1/exams/bags/generate-phach; API-082 PUT /api/v1/exams/bags/{maTui}/assign-grader; API-083 GET /api/v1/students/me/exam-schedules
- **Tác động CSDL (ERD v7.1):** Đọc CONG_NO_HOC_KY, PHONG_HOC, GIANG_VIEN; Ghi DANG_KY_VA_KET_QUA_HOC_TAP(CoCamThi, CoCamKetHocPhi), TUI_BAI_THI, BAI_THI_PHACH (Transaction).

## 7.5. UC-35: Chấm & Khóa điểm Túi bài thi dọc phách ẩn danh (Số phách)

| Mã Use Case | UC-35 | Mã Màn hình (SCR) | SCR-044 (Chấm điểm Túi bài thi dọc phách ẩn danh – GV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (PC / Mobile) | **Tác nhân (Actors)** | Giảng viên được giao chấm (ROLE_GIANGVIEN) |
| **Mã quyền (MaQuyen)** | EXAM_PHACH_GRADE | **Tham chiếu BRD/SRS** | FR-GV-03, EXAM-02, BR-13, NFR-02, BM-EXAM-02, AC-13 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Túi bài thi ở trạng thái Đã giao chấm và TUI_BAI_THI.MaGVCham == JWT.maTaiKhoan (BR-13).
- **Hậu điều kiện:** Lưu điểm vào BAI_THI_PHACH.DiemThiPhach; khi bấm Khóa điểm túi phách (100% số phách hợp lệ) -> chuyển Đã khóa điểm túi phách, khóa sửa trực tiếp.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-044 (Chấm điểm Túi bài thi dọc phách ẩn danh – GV))

***Hình 7.2.*** *Wireframe SCR-044 – Giao diện Chấm điểm Túi bài thi dọc phách ẩn danh (Chỉ hiện Số phách)*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **Bảng chấm túi phách (UI & Export BM-EXAM-02)** | Blind Grading Grid | Chỉ xem + Nhập | Đúng 5 cột ẩn danh | CHỈ gồm: STT, MaTuiBaiThi, SoPhachAnDanh, DiemThiPhach / Vắng thi, GhiChuBaiThi. CẤM TUYỆT ĐỐI trả MaSV, HoTen, MaLopHC trong JSON, DOM và file Excel. |
| **items[].soPhachAnDanh** | Read-only Key | Có | VARCHAR(20) | Thuộc đúng maTui được giao. |
| **items[].diemThiPhach** | Decimal Input | Có (không vắng) | DECIMAL(4,2) | Thỏa VAL-05: [0.00..10.00]; đánh dấu Vắng thi gán 0.00 + ghi chú 'Vắng thi'. |
| **items[].ghiChuBaiThi** | Textbox | Không | NVARCHAR(255) | Ghi nhận vi phạm quy chế / vắng thi / đình chỉ. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) GV mở SCR-044 gọi API-084 (GET) — Java API kiểm tra TUI_BAI_THI.MaGVCham == JWT.maTK rồi trả DTO ẩn danh 100%; (2) GV nhập điểm trực tiếp hoặc tải/upload mẫu Excel 5 cột BM-EXAM-02 qua API-084 (PUT); (3) GV bấm Khóa điểm túi phách (API-085) -> kiểm tra 100% bài thi trong túi đều có điểm hợp lệ hoặc đánh dấu Vắng thi (không áp dụng Partial Commit khi khóa túi) -> chuyển TrangThaiTui = 'Đã khóa điểm túi phách'.
- **Luồng ngoại lệ:** GV A gọi API túi của GV B -> ERR-RBAC-003 (403 Forbidden, AC-13). Bấm khóa khi còn số phách để trống -> ERR-EXAM-001 (422). Sửa sau khi đã khóa -> ERR-EXAM-002 (409).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-084 GET/PUT /api/v1/exams/bags/{maTui}/grades; API-085 POST /api/v1/exams/bags/{maTui}/lock
- **Tác động CSDL (ERD v7.1):** Đọc/Ghi TUI_BAI_THI, BAI_THI_PHACH.

| **Mẫu JSON Response – API-084 GET /api/v1/exams/bags/TUI_261_CS101_01/grades (Ẩn danh 100% – BR-13):**<br>{<br>  "success": true, "code": "OK", "message": "Tải danh sách phách thành công.",<br>  "data": {<br>    "maTuiBaiThi": "TUI_261_CS101_01", "trangThaiTui": "Đã giao chấm", "tongSoBai": 45,<br>    "items": [<br>      { "stt": 1, "soPhachAnDanh": "PH261-8841A", "diemThiPhach": 8.25, "vangThi": false, "ghiChuBaiThi": "" },<br>      { "stt": 2, "soPhachAnDanh": "PH261-1093C", "diemThiPhach": 0.00, "vangThi": true,  "ghiChuBaiThi": "Vắng thi" }<br>    ]<br>  },<br>  "timestamp": "2026-12-18T14:20:00+07:00"<br>} |
| --- |

## 7.6. UC-36: Ghép phách, Tính Điểm tổng kết (Làm tròn TP2 >= 5), GPA/CPA & Công bố

| Mã Use Case | UC-36 | Mã Màn hình (SCR) | SCR-045 (Ghép phách & Công bố – P.ĐT), SCR-046 (Bảng điểm – SV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF & Web HTML/JS | **Tác nhân (Actors)** | CV.PĐT (Ghép phách & Công bố); Sinh viên (Xem bảng điểm & GPA/CPA) |
| **Mã quyền (MaQuyen)** | EXAM_MERGE_PUBLISH | **Tham chiếu BRD/SRS** | FR-PDT-02, FR-SV-03, EXAM-03, BR-14, BR-23, AC-14/23 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** 100% TUI_BAI_THI thuộc maLHP đã ở trạng thái Đã khóa điểm túi phách và điểm QT/GK đã được khóa.
- **Hậu điều kiện:** Đổ DiemThiPhach về DiemCK, tính DiemTK_He10 (làm tròn TP2 >= 5), DiemChu (5 bậc A/B/C/D/F), DiemHe4, bật CoKhoaDiem = 1, chuyển TUI_BAI_THI -> Đã ghép phách, LOP_HOC_PHAN -> Đã khóa điểm, cập nhật TinChiTichLuy & CPA_ToanKhoa (lấy MAX điểm mỗi môn) và mở công bố (bắt đầu đếm 7 ngày phúc khảo).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-045 (Ghép phách & Công bố – P.ĐT), SCR-046 (Bảng điểm – SV))

| Quy tắc tính toán | Công thức & Mốc biên bắt buộc tại Java Core API (VAL-05, VAL-06, BR-14) |
| --- | --- |
| **Điểm tổng kết hệ 10 & Làm tròn HALF_UP** | DiemChuaLamTron = ((DiemQT×TyTrongQT) + (DiemGK×TyTrongGK) + (DiemCK×TyTrongCK)) / 100. Chỉ làm tròn đến 1 chữ số thập phân khi chữ số thập phân thứ hai >= 5 (4.95 -> 5.0; 4.84 -> 4.8; 4.8 và 4.9 giữ nguyên). |
| **Quy đổi 5 bậc Điểm chữ & Hệ 4** | 8.5–10.0 -> A (4.0, Đạt); 7.0–8.4 -> B (3.0, Đạt); 5.5–6.9 -> C (2.0, Đạt); 4.0–5.4 -> D (1.0, Đạt); < 4.0 / CoCamThi=1 / Vắng thi -> F (0.0, Không đạt). Không dùng dấu cộng (+). |
| **GPA Học kỳ vs CPA Toàn khóa** | GPA kỳ tính trên điểm thực tế các môn học trong kỳ. CPA_ToanKhoa và TinChiTichLuy chỉ lấy điểm cao nhất (MAX) trong mọi lần học của cùng 01 MaMonHoc (học lại/cải thiện không cộng trùng tín chỉ). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Tại SCR-045, CV.PĐT bấm Ghép phách & Công bố điểm (API-086) -> Atomic Transaction đổ DiemThiPhach về DANG_KY_VA_KQHT.DiemCK (kể cả SV làm bản cam kết học phí vẫn ghép lưu bình thường), tính điểm BR-14, bật CoKhoaDiem = 1, chuyển TUI_BAI_THI -> Đã ghép phách, LOP_HOC_PHAN -> Đã khóa điểm, cập nhật TinChiTichLuy & CPA_ToanKhoa và lưu NgayCongBo (UTC+07); (2) SV (có CoKhoaCongHocPhi = 0) mở SCR-046 gọi API-087 xem bảng điểm, GPA, CPA và nút gửi phúc khảo trong 7 ngày.
- **Luồng ngoại lệ:** Còn túi chưa khóa -> ERR-EXAM-001 (409). SV bị khóa cổng học phí (CoKhoaCongHocPhi = 1, kể cả SV làm bản cam kết chưa đóng tiền) gọi API-087 -> ERR-AUTH-006 (403, BR-23, AC-23).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-086 POST /api/v1/exams/course-sections/{maLHP}/merge-publish; API-087 GET /api/v1/students/me/transcript
- **Tác động CSDL (ERD v7.1):** Đọc BAI_THI_PHACH, MON_HOC; Ghi TUI_BAI_THI, LOP_HOC_PHAN, DANG_KY_VA_KET_QUA_HOC_TAP, SINH_VIEN(TinChiTichLuy, CPA_ToanKhoa) (Atomic Transaction).

## 7.7. UC-37: Xử lý Đơn phúc khảo (7 ngày) & Duyệt Mở khóa Sửa điểm bất kiêm nhiệm

| Mã Use Case | UC-37 | Mã Màn hình (SCR) | SCR-047 (Đơn phúc khảo & Phê duyệt Mở khóa Sửa điểm) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (SV/GV) & Admin MVC BFF (GVK, CV.PĐT, TP.ĐT) | **Tác nhân (Actors)** | SV (Gửi PK); GVK (Chấm PK); GV/CV.PĐT (Lập tờ trình); Trưởng P.ĐT (Duyệt BKN) |
| **Mã quyền (MaQuyen)** | APPEAL_SUBMIT_SELF, APPEAL_PROCESS, GRADE_UNLOCK_REQUEST, GRADE_UNLOCK_APPROVE | **Tham chiếu BRD/SRS** | FR-SV-03, FR-GV-03, FR-PDT-02, FR-TPDT-02, EXAM-04/05, BR-14/15/16, SSD-03, AC-15/16 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** (Phúc khảo) Trong vòng 7 ngày từ NgayCongBo và chưa gửi đơn cho MaDK_KQHT đó (UNIQUE). (Sửa điểm sau khóa sổ) CoKhoaDiem = 1 và có ảnh bài thi minh chứng.
- **Hậu điều kiện:** Phúc khảo giữ nguyên -> Hoàn tất – Giữ nguyên điểm. Đổi điểm (từ phúc khảo hoặc tờ trình GV/CV) sau khi TP.ĐT duyệt bất kiêm nhiệm (NguoiDuyet_TPDT != NguoiLap) -> 1 Atomic Transaction cập nhật điểm, tính lại DiemTK & CPA, cập nhật DON_PHUC_KHAO và ghi bất biến AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-047 (Đơn phúc khảo & Phê duyệt Mở khóa Sửa điểm))

***Hình 7.3.*** *Wireframe SCR-047 – Giao diện Đơn phúc khảo & Phê duyệt Mở khóa Sửa điểm bất kiêm nhiệm*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maDK_KQHT** | Selector | Có | BIGINT | Thuộc SV (gửi PK) hoặc dòng điểm đã khóa sổ (CoKhoaDiem = 1). |
| **lyDoPhucKhao (PK)** | Textarea | Có (PK) | NVARCHAR(300) | 5–300 ký tự; kiểm tra NOW <= NgayCongBo + 7 ngày (ERR-EXAM-003) & UNIQUE(MaDK_KQHT) (ERR-EXAM-004). |
| **loaiDiemSua / diemDeXuat** | Select / Decimal | Có (Sửa điểm) | Enum / DECIMAL(4,2) | {'QT', 'GK', 'CK'}; diemDeXuat trong [0.00..10.00] (VAL-05) và khác điểm cũ. |
| **files[] (Ảnh bài thi)** | Multi-file Upload | Có (Sửa điểm) | .jpg / .png / .pdf | Thỏa VAL-10: <= 5MB/tệp, tối đa 5 tệp/tờ trình, lưu GUID tại Private Storage. |
| **lyDoSuaDiem** | Textarea | Có (Sửa điểm) | NVARCHAR(500) | 10–500 ký tự, lưu vào AUDIT_LOG.LyDo. |
| **action (TP.ĐT duyệt)** | Buttons | Có (TP.ĐT) | Enum | {'APPROVE', 'REJECT'} kèm ghi chú (kiểm tra bất kiêm nhiệm NguoiDuyet != NguoiLap). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Nhánh 1 – Đơn phúc khảo (API-088):** (1) SV gửi đơn trong <= 7 ngày (1 lần/môn) -> INSERT DON_PHUC_KHAO (Chờ chấm phúc khảo); (2) CV.PĐT tra bản mật Số phách rút bài giao Khoa chấm; (3) Nếu DiemMoi == DiemCu -> chuyển Hoàn tất – Giữ nguyên điểm hiển thị ngay cho SV; nếu DiemMoi != DiemCu -> bắt buộc chuyển sang Nhánh 2 lập tờ trình (Khoa không tự ghi đè bảng điểm).
- **Nhánh 2 – Mở khóa Sửa điểm Bất kiêm nhiệm (API-089 & API-077 – khớp SSD-03):** (1) GV/CV.PĐT tải ảnh bài thi (kiểm tra chữ ký file, lưu GUID vào Private Storage) và INSERT TO_TRINH_PHE_DUYET (LoaiToTrinh='SUA_DIEM', NguoiLap=JWT.maTK, NguoiDuyet_TPDT=NULL) trả 201 Created; (2) Trưởng P.ĐT xem ảnh bài thi qua API-017 và quyết định qua API-077 (MVC CSRF + JWT); (3) Kiểm tra chốt Bất kiêm nhiệm JWT.maTK != TO_TRINH.NguoiLap (BR-15); (4) Nếu REJECT: giữ nguyên điểm cũ, ghi AUDIT_LOG; nếu APPROVE: chạy 1 Atomic Transaction cập nhật TO_TRINH, cập nhật DANG_KY_VA_KQHT & tính lại DiemTK_He10 (BR-14), cập nhật DON_PHUC_KHAO ('Hoàn tất – Đã điều chỉnh điểm' nếu có), Recalculate CPA_ToanKhoa và INSERT AUDIT_LOG (Append-only).
- **Luồng ngoại lệ:** Gửi PK ngày thứ 8 -> ERR-EXAM-003 (422). Gửi PK lần 2 -> ERR-EXAM-004 (409, AC-16). Người lập tự duyệt -> ERR-RBAC-002 (403, SOD_VIOLATION, AC-15). Quá 5 tệp minh chứng -> ERR-FILE-002 (400).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-088 GET/POST/PATCH /api/v1/grade-appeals; API-089 POST /api/v1/grade-appeals/unlock-requests; API-077 POST /api/v1/approvals/{maToTrinh}/decide
- **Tác động CSDL (ERD v7.1):** Ghi DON_PHUC_KHAO, TO_TRINH_PHE_DUYET, DANG_KY_VA_KET_QUA_HOC_TAP, SINH_VIEN(CPA_ToanKhoa), AUDIT_LOG (Atomic Transaction); Đọc/Ghi Private File Storage.

| **Mẫu JSON Request & Response – API-077 POST /api/v1/approvals/3015/decide (SSD-03 / AC-15):**<br>/* Request */<br>{ "action": "APPROVE", "ghiChu": "Đã đối chiếu ảnh bài thi, chấp thuận điều chỉnh điểm cuối kỳ từ 6.0 lên 7.5." }<br><br>/* 200 OK - Atomic Transaction thành công */<br>{<br>  "success": true, "code": "OK", "message": "Đã phê duyệt mở khóa sửa điểm, tính lại CPA và ghi nhật ký kiểm toán.",<br>  "data": { "maToTrinh": 3015, "trangThai": "Trưởng P.ĐT đã duyệt", "maDK_KQHT": 102485, "diemCu": 6.0, "diemMoi": 7.5, "newDiemTK_He10": 7.8, "newDiemChu": "B", "newCPA_ToanKhoa": 3.24, "auditLogId": 994512 },<br>  "timestamp": "2026-12-26T10:12:08+07:00"<br>} |
| --- |

# CHƯƠNG 8. ĐẶC TẢ PHÂN HỆ 7 – CTSV, ĐRL 3 CẤP, CHỨNG CHỈ, KHÓA LUẬN (N:N), TN 4 ĐK & BI (UC-38 – UC-44)

## 8.1. UC-38: Quản lý Điểm sàn 70đ, Tuần SHCD, Khám SK, Cư trú (VNeID) & Hoạt động CTXH

| Mã Use Case | UC-38 | Mã Màn hình (SCR) | SCR-048 (3 Tab: Nề nếp đầu kỳ / Khai báo Cư trú / Hoạt động CTXH) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF (CTSV) & Web HTML/JS (SV) | **Tác nhân (Actors)** | Phòng CTSV (Khởi tạo, Nạp & Tạo HĐ); Sinh viên (Khai báo cư trú & Xem) |
| **Mã quyền (MaQuyen)** | CTSV_DISCIPLINE_MANAGE, CTSV_RESIDENCE_SUBMIT, CTSV_ACTIVITY_MANAGE | **Tham chiếu BRD/SRS** | FR-CTSV-01, FR-SV-05, CTSV-01, BR-17, BR-19, NFR-02, AC-17/19 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Học kỳ đã tồn tại; CTSV đã cấu hình hạn khai báo cư trú và 3 cấp ĐRL trên MocDKHP_DRL_JSON.
- **Hậu điều kiện:** Khởi tạo PHIEU_DIEM_REN_LUYEN (DiemSan = 70); trừ tự động Mục 2 (-10đ SHCD, -5đ Khám SK, -10đ Cư trú – KHÔNG trừ vì đóng trễ HP/BHYT); cộng Mục 3 tối đa 20đ và cộng dồn TongNgayCTXH không trùng lặp.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-048 (3 Tab: Nề nếp đầu kỳ / Khai báo Cư trú / Hoạt động CTXH))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **excelSHCD_SK (Tab 1)** | File Upload | Có (Import) | .xlsx (OOXML) | Thỏa VAL-11: <= 10MB, <= 5.000 dòng (Partial Commit); cập nhật KqSHCD, KqKhamSK. |
| **loaiCuTru / diaChiCuTru (SV)** | Radio / Textarea | Có | NVARCHAR | {'Nội trú', 'Ngoại trú'}; nộp trong hạn Đợt khai báo cư trú. |
| **anhVNeID (SV)** | Image Upload | Có | .jpg / .png | Thỏa VAL-10 (<= 5MB), lưu tên GUID tại Private File Storage (bảo mật chống truy cập chéo). |
| **maHoatDong, tenHoatDong, diemCongMuc3, soNgayCTXH** | Form Inputs | Có | VARCHAR(20), NVARCHAR(200), INT, DECIMAL(3,1) | maHoatDong UNIQUE; diemCongMuc3 trong [3..5] điểm; soNgayCTXH trong [0.5..2.0] ngày. |
| **excelParticipants (Tab 3)** | File Upload | Có (Import) | .xlsx (OOXML) | Thỏa VAL-11: <= 5MB, <= 2.000 dòng; PK(MaHoatDong, MaSV) tự bỏ qua dòng trùng (BR-19). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Đầu kỳ, CTSV khởi tạo điểm sàn 70đ; (2) CTSV nạp Excel kết quả SHCD & Khám SK (API-090) và SV khai báo cư trú kèm ảnh VNeID (API-091); hết hạn cư trú tự tính DiemTruMuc2 = (KqSHCD==0?10:0) + (KqKhamSK==0?5:0) + (ChuaKhaiBaoCuTru?10:0) (tối đa 25đ, không trừ vì trễ HP/BHYT – AC-17); (3) CTSV tạo hoạt động & nạp danh sách SV tham gia (API-092) -> bỏ qua dòng trùng (MaHoatDong, MaSV), cộng DiemCongMuc3 = MIN(20, DiemCongMuc3 + diemCong) và cộng dồn đầy đủ SINH_VIEN.TongNgayCTXH (AC-19).
- **Luồng ngoại lệ:** Trùng (MaHoatDong, MaSV) -> bỏ qua không cộng nhân đôi. Người khác gọi URL ảnh VNeID -> ERR-RBAC-003 (403, AC-26).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-090 POST /api/v1/ctsv/discipline/import; API-091 POST /api/v1/ctsv/residence/me; API-092 GET/POST /api/v1/ctsv/activities & POST .../participants/import
- **Tác động CSDL (ERD v7.1):** Ghi PHIEU_DIEM_REN_LUYEN, HOAT_DONG_CTSV, THAM_GIA_HOAT_DONG, SINH_VIEN(TongNgayCTXH) (Transaction); Ghi Private File Storage (AnhVNeID).

## 8.2. UC-39: Đánh giá Điểm rèn luyện 3 cấp theo khung 5 tiêu chí (SV -> CVHT -> CTSV)

| Mã Use Case | UC-39 | Mã Màn hình (SCR) | SCR-049 (Phiếu đánh giá Điểm rèn luyện 3 cấp – BM-CTSV-01) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (SV C1 & CVHT C2) & Admin MVC BFF (CTSV C3) | **Tác nhân (Actors)** | Sinh viên (C1); CVHT (C2: Trả về / Duyệt); Phòng CTSV (C3: Chốt) |
| **Mã quyền (MaQuyen)** | DRL_SELF_SUBMIT, DRL_CVHT_APPROVE, DRL_CTSV_LOCK | **Tham chiếu BRD/SRS** | FR-SV-05, FR-CVHT-02, FR-CTSV-01, CTSV-03, BR-17, BR-18, BM-CTSV-01, AC-17/18 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Phiếu ĐRL tuân thủ đúng thứ tự 5 trạng thái: Khởi tạo điểm sàn (70đ) -> SV đang chấm -> Chờ CVHT duyệt -> Chờ CTSV chốt -> Đã chốt cấp Trường.
- **Hậu điều kiện:** Sau Cấp 3 CTSV chốt: lưu DiemCap3_CTSV, gán XepLoaiDRL 6 mức (dùng điểm số làm đầu vào xét Học bổng UC-41) và khóa chỉnh sửa.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-049 (Phiếu đánh giá Điểm rèn luyện 3 cấp – BM-CTSV-01))

***Hình 8.1.*** *Wireframe SCR-049 – Giao diện Phiếu đánh giá Điểm rèn luyện 3 cấp (Khung 5 tiêu chí)*

| Tiêu chí / Trường dữ liệu | Miền điểm | Quy tắc tính & Kiểm tra (VAL-07, BR-17, BR-18) |
| --- | --- | --- |
| **muc1_HocTap (Ý thức học tập)** | 0 – 20đ | SV tự chấm, tuyệt đối KHÔNG quy đổi từ GPA (GPA và ĐRL là 2 cột điểm độc lập). |
| **muc2_NoiQuy (Chấp hành nội quy)** | 0 – 25đ | Mặc định 25 - DiemTruMuc2 (SHCD/SK/Cư trú); đóng HP/BHYT chỉ để SV tự đánh giá, không tự trừ. |
| **muc3_HoatDong (Hoạt động CT-XH)** | 0 – 20đ | Tự động lấy từ DiemCongMuc3 (trần tối đa 20đ, khóa chỉnh tay ở Cấp 1). |
| **muc4_CongDan (Quan hệ cộng đồng)** | 0 – 25đ | SV tự chấm số nguyên INT trong [0..25]. |
| **muc5_CanBoThanhTich (Cán bộ/Thành tích)** | 0 – 10đ | SV tự chấm số nguyên INT trong [0..10], tùy chọn đính kèm minh chứng <= 5MB. |
| **cvhtAction (Cấp 2 CVHT)** | Enum | {'RETURN_TO_STUDENT', 'APPROVE_CLASS'} kèm lyDoTraVe (bắt buộc nếu trả về). |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Cấp 1 SV (API-093):** SV tự chấm trong hạn Cấp 1 và bấm Gửi duyệt -> lưu DiemCap1_SV (CLAMP 0–100), chuyển Chờ CVHT duyệt. Quá hạn Cấp 1: Scheduler tự kết chuyển sang Chờ CVHT duyệt với điểm mặc định CLAMP(70 - DiemTruMuc2 + DiemCongMuc3, 0, 100) (BR-17, AC-17).
- **Luồng chính – Cấp 2 CVHT (API-094):** CVHT mở lớp chủ nhiệm (MaCVHT == JWT.maTK), rà soát và chọn: (a) Trả về sinh viên chấm lại (về Sinh viên đang chấm kèm lý do) hoặc (b) Duyệt cấp Lớp -> lưu DiemCap2_CVHT, chuyển Chờ CTSV chốt.
- **Luồng chính – Cấp 3 CTSV (API-095):** Phòng CTSV rà soát phiếu đã Chờ CTSV chốt và bấm Chốt cấp Trường -> lưu DiemCap3_CTSV, chuyển Đã chốt cấp Trường và xếp loại 6 mức (90–100 Xuất sắc; 80–89 Tốt; 65–79 Khá; 50–64 TB; 35–49 Yếu; <35 Kém).
- **Luồng ngoại lệ:** CTSV cố chốt vượt cấp khi CVHT chưa duyệt -> ERR-CTSV-001 (409, AC-18). Điểm mục vượt khung 20/25/20/25/10 -> ERR-VAL-001 (400). CVHT duyệt lớp khác -> ERR-RBAC-003 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-093 GET/PUT /api/v1/drl/me; API-094 POST /api/v1/drl/{maPhieu}/cvht-decide; API-095 POST /api/v1/drl/semesters/{maHK}/ctsv-lock
- **Tác động CSDL (ERD v7.1):** Đọc/Ghi PHIEU_DIEM_REN_LUYEN.

## 8.3. UC-40: Nộp, Hậu kiểm Chứng chỉ quốc tế & Cấp phát Chứng chỉ nội bộ

| Mã Use Case | UC-40 | Mã Màn hình (SCR) | SCR-050 (Nộp, Hậu kiểm Chứng chỉ QT & Sổ cấp Chứng chỉ nội bộ) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Web HTML/JS (SV) & Admin MVC BFF (P.ĐT, TP.ĐT, BGH) | **Tác nhân (Actors)** | SV (Nộp QT); CV.PĐT (Hậu kiểm / Lập sổ); TP.ĐT & BGH (Duyệt cấp nội bộ) |
| **Mã quyền (MaQuyen)** | CERT_SUBMIT_SELF, CERT_VERIFY_ISSUE, ACAD_EVAL_TPDT_APPROVE, ACAD_EVAL_BGH_DECIDE | **Tham chiếu BRD/SRS** | FR-SV-05, FR-PDT-03, FR-TPDT-02, FR-BGH-01, GRAD-01, BR-21, NFR-02, AC-21 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Danh mục chứng chỉ chuẩn đầu ra theo ngành (DANH_MUC_CHUNG_CHI) đã được cấu hình ở UC-18.
- **Hậu điều kiện:** Chứng chỉ quốc tế duyệt sang Hợp lệ (hoặc Từ chối); chứng chỉ nội bộ qua duyệt 2 cấp (TP.ĐT -> BGH) sang Đã cấp phát kèm SoHieuChungChi để tính đạt Điều kiện 4 tốt nghiệp (BR-21).

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-050 (Nộp, Hậu kiểm Chứng chỉ QT & Sổ cấp Chứng chỉ nội bộ))

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **maLoaiCC** | Dropdown | Có | VARCHAR(20) | Thuộc danh mục chứng chỉ chuẩn đầu ra theo ngành SV. |
| **soHieuChungChi / ngayCap** | Textbox / Date | Có | VARCHAR(50) / DATE | ngayCap thỏa VAL-01, <= CURRENT_DATE; kiểm tra thời hạn hiệu lực nếu quy định. |
| **ketQuaDiemSo** | Textbox | Có | NVARCHAR(50) | Điểm số hoặc xếp loại đạt (VD: 650 TOEIC, Đạt). |
| **fileScan (SV nộp QT)** | File Upload | Có (QT) | .jpg / .png / .pdf | Thỏa VAL-10 (<= 5MB), lưu tên GUID tại Private File Storage. |
| **decision (Hậu kiểm)** | Buttons | Có (P.ĐT) | Enum | {'VALID', 'REJECT'} kèm lý do nếu từ chối. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính – Chứng chỉ quốc tế:** (1) SV nộp thông tin + tệp scan (API-096) -> INSERT CHUNG_CHI_SINH_VIEN (Chờ duyệt); (2) CV.PĐT xem tệp qua API-017, đối chiếu điều kiện đạt và hậu kiểm (API-097) -> Hợp lệ / Từ chối.
- **Luồng chính – Chứng chỉ nội bộ:** (1) CV.PĐT lập danh sách cấp phát nội bộ (API-098) -> tạo TO_TRINH_PHE_DUYET trình 2 cấp (TP.ĐT thẩm định -> BGH ký QĐ BM-GRAD-01 qua API-077); (2) Khi BGH duyệt, tự động chuyển Đã cấp phát và ghi AUDIT_LOG.
- **Luồng ngoại lệ:** Chứng chỉ Chờ duyệt / Từ chối không được tính đạt ở UC-43 (AC-21). Tệp sai định dạng / > 5MB -> ERR-FILE-001, ERR-FILE-002.

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-096 POST /api/v1/certificates/me; API-097 POST /api/v1/certificates/{id}/verify; API-098 POST /api/v1/certificates/internal-issue; API-077 POST /api/v1/approvals/{maToTrinh}/decide
- **Tác động CSDL (ERD v7.1):** Đọc DANH_MUC_CHUNG_CHI; Ghi CHUNG_CHI_SINH_VIEN, TO_TRINH_PHE_DUYET, AUDIT_LOG; Ghi Private File Storage.

## 8.4. UC-41: Chạy tự động Xét Học vụ (Cảnh báo / Thôi học), Học bổng & Tiền tốt nghiệp

| Mã Use Case | UC-41 | Mã Màn hình (SCR) | SCR-051 (Xét tự động Học vụ, Học bổng & Tiền tốt nghiệp) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF | **Tác nhân (Actors)** | CV.PĐT (Chạy & Lập tờ trình); TP.ĐT (Duyệt / Thẩm định); BGH (Ký QĐ) |
| **Mã quyền (MaQuyen)** | ACAD_EVAL_RUN, ACAD_EVAL_TPDT_APPROVE, ACAD_EVAL_BGH_DECIDE | **Tham chiếu BRD/SRS** | FR-PDT-03, FR-TPDT-02, FR-BGH-01, GRAD-02, BR-20, NFR-05, BM-GRAD-01, AC-20 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Cảnh báo HV, Buộc thôi học & Học bổng chỉ chạy trên Học kỳ Chính (LoaiKy = 'Chính'), điểm đã công bố (CoKhoaDiem = 1) và ĐRL đã chốt Cấp 3 (với Học bổng). Riêng nhánh Xét Tiền tốt nghiệp (PRE_GRADUATION) chạy độc lập với học kỳ (thường trước 02 đợt Luận văn Tháng 5 & Tháng 11) và đọc động toàn bộ ngưỡng từ CHUONG_TRINH_KHUNG của từng niên khóa sinh viên.
- **Hậu điều kiện:** Cảnh báo HV & Tiền TN có hiệu lực ngay sau khi Trưởng P.ĐT duyệt (cập nhật TrangThaiHocVu / CoDatTienTN = 1). Học bổng & Buộc thôi học trình 2 cấp TP.ĐT -> BGH ký Quyết định (Thôi học), xuất BM-GRAD-01 và ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-051 (Xét tự động Học vụ, Học bổng & Tiền tốt nghiệp))

| Loại tiến trình xét | Ngưỡng định lượng bắt buộc tại Java Core API (BR-20, AC-20) | Cấp duyệt áp dụng |
| --- | --- | --- |
| **ACADEMIC_WARNING (Cảnh báo HV)** | Chỉ kỳ Chính. Cảnh báo (trần 15 TC kỳ tới) nếu GPA < 1.00 (kỳ 1 năm nhất < 0.80) HOẶC CPA < 1.20 (N1) / < 1.40 (N2) / < 1.60 (N3) / < 1.80 (N4+). Gỡ về Đang học nếu kỳ chính sau GPA >= 2.00 VÀ CPA đạt ngưỡng. | 1 cấp: TP.ĐT duyệt áp dụng ngay. |
| **DISMISSAL (Buộc thôi học)** | Chỉ kỳ Chính. Đạt 1 trong 3 ĐK: (1) CoCanhBaoKyTruoc==1 và bị CB tiếp kỳ này (2 kỳ liền); (2) SoLanCanhBaoLuyKe > 3; (3) Quá ThoiGianDaoTaoToiDa của ngành. | 2 cấp: TP.ĐT thẩm định -> BGH ký QĐ (Thôi học). |
| **SCHOLARSHIP (Học bổng KKHT)** | Chỉ kỳ Chính: ĐK mới >= 15 TC, không môn < C (chỉ tính điểm lần 1), không kỷ luật, so sánh ngưỡng điểm số ĐRL: Xuất sắc (GPA>=3.6 & ĐRL>=90), Giỏi (>=3.2 & >=80), Khá (>=2.5 & >=70). | 2 cấp: TP.ĐT thẩm định -> BGH ký QĐ. |
| **PRE_GRADUATION (Tiền tốt nghiệp)** | Độc lập học kỳ. Đọc động theo CHUONG_TRINH_KHUNG (MaCTK) của từng niên khóa SV (không gán cứng): (1) TinChiTichLuy >= TyLeTinChiTienTN% × TongTinChiChuan (MĐ 80%) VÀ số TC nợ <= SoTinChiNoToiDaTienTN (MĐ 8 TC); (2) CPA >= CPA_ToiThieuTienTN (MĐ 2.00); (3) Không nợ môn có CoTienQuyetKL = 1. | 1 cấp: TP.ĐT duyệt bật ngay CoDatTienTN = 1. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) CV.PĐT chọn evaluationType (và maHocKy bắt buộc đối với CBHV/Thôi học/HB; tùy chọn với Tiền tốt nghiệp) rồi bấm Chạy quét tự động (API-099 – xử lý batch 5.000 SV < 60 giây theo NFR-05); (2) Xem trước danh sách kèm lý do chi tiết và lập TO_TRINH_PHE_DUYET; (3) Trưởng P.ĐT (và BGH với luồng 2 cấp) duyệt qua API-077 (bất kiêm nhiệm NguoiDuyet != NguoiLap), nhập SoQuyetDinh, xuất BM-GRAD-01 và ghi AUDIT_LOG.
- **Luồng ngoại lệ:** Chạy Cảnh báo/Thôi học/Học bổng trên Học kỳ Hè -> ERR-VAL-001 (422). Tự duyệt tờ trình -> ERR-RBAC-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-099 POST /api/v1/evaluations/run; API-077 POST /api/v1/approvals/{maToTrinh}/decide
- **Tác động CSDL (ERD v7.1):** Đọc NAM_HOC_HOC_KY, CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG, DANG_KY_VA_KET_QUA_HOC_TAP, PHIEU_DIEM_REN_LUYEN; Ghi SINH_VIEN, TO_TRINH_PHE_DUYET, AUDIT_LOG.

## 8.5. UC-42: Quản lý Đợt & Đăng ký Khóa luận (N:N), Duyệt bảo vệ & Chấm 3 đầu điểm

| Mã Use Case | UC-42 | Mã Màn hình (SCR) | SCR-052 (Quản lý Đợt, Đăng ký & Chấm Khóa luận Tốt nghiệp) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF (CV.PĐT, GVK) & Web HTML/JS (SV, GVHD) | **Tác nhân (Actors)** | CV.PĐT (Mở/Khóa đợt); GVK (Giao đề tài/HĐ); SV (ĐK); GVHD (Duyệt BV & Chấm) |
| **Mã quyền (MaQuyen)** | THESIS_MANAGE, THESIS_GV_GRADE | **Tham chiếu BRD/SRS** | FR-KHOA-02, FR-GV-04, FR-PDT-03, GRAD-02, BR-14, BR-20, BR-21, AC-20/21 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Đợt Khóa luận mở độc lập với Học kỳ theo 02 đợt mặc định hằng năm (Đợt 1: Tháng 5 '05-01', Đợt 2: Tháng 11 '11-01') và hỗ trợ mở rộng linh hoạt tối đa 12 đợt/năm (DotSo BETWEEN 1 AND 12) khi nhà trường điều chỉnh quy chế; sinh viên bắt buộc có SINH_VIEN.CoDatTienTN == 1 (BR-20).
- **Hậu điều kiện:** Lưu DANG_KY_KHOA_LUAN(MaKhoaLuan, MaSV) hoạt động độc lập học kỳ (MaDK_KQHT NULLABLE 1:0..1, lưu trực tiếp DiemTongKetKL, DiemChu, DiemHe4). Nếu CoChoPhepBaoVe = 0 -> tự gán 0.0 / F (SV đăng ký lại đợt tháng 5/11 kế tiếp theo N:N). Nếu = 1 -> chấm 3 đầu điểm (= 100%), khóa sổ bảo vệ và cập nhật trực tiếp TinChiTichLuy & CPA_ToanKhoa.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-052 (Quản lý Đợt, Đăng ký & Chấm Khóa luận Tốt nghiệp))

***Hình 8.2.*** *Wireframe SCR-052 – Giao diện Quản lý Khóa luận Tốt nghiệp (N:N) & Chấm 3 đầu điểm*

| Trường dữ liệu | Control UI | Bắt buộc | Kiểu & Độ dài (ERD) | Quy tắc kiểm tra (Client & Server) |
| --- | --- | --- | --- | --- |
| **Đợt KL: namToChuc, dotSo, ngayMoMacDinh, dotMoKhoaLuan, ngayMoDKDeTai, hanNopLV, ngayBaoVeDuKien** | Form Inputs | Có (Mở đợt) | KHOA_LUAN_TOT_NGHIEP | Độc lập hoàn toàn với Học kỳ (gỡ FK MaHocKy). Ràng buộc mở rộng CHECK (DotSo BETWEEN 1 AND 12) và UNIQUE(NamToChuc, DotSo), mặc định 02 đợt hằng năm (1: Tháng 5 '05-01', 2: Tháng 11 '11-01'), cho phép P.ĐT mở đợt bổ sung không cần sửa code; ngayMoDKDeTai < hanNopLV < ngayBaoVeDuKien (VAL-01). |
| **Giao đề tài: maKhoaLuan, maSV, tenDeTai, maGVHuongDan, maGVPhanBien, thongTinHoiDong** | Form Inputs (GVK) | Có | DANG_KY_KHOA_LUAN | Bắt buộc CoDatTienTN == 1 (ERR-GRAD-001); maSV thuộc Khoa GVK; PK(MaKhoaLuan, MaSV) chống trùng trong 1 đợt; MaDK_KQHT NULLABLE (1:0..1 tùy chọn); lưu DiemChu & DiemHe4 trực tiếp trên DANG_KY_KHOA_LUAN. |
| **coChoPhepBaoVe / nhanXetTienDo** | Radio / Textarea | Có (GVHD) | BIT / NVARCHAR | Chỉ MaGVHuongDan == JWT.maTK xác nhận (1: Đủ ĐK bảo vệ, 0: Không được bảo vệ). |
| **diemGVHuongDan, diemGVPhanBien, diemHoiDongBV** | 3 Decimal Inputs | Có (Chấm) | DECIMAL(4,2) | CHẶN nhập nếu CoChoPhepBaoVe != 1 (ERR-GRAD-001); miền [0.00..10.00], tính DiemTongKetKL theo tỷ trọng = 100% và làm tròn BR-14. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Scheduler tự mở 02 đợt mặc định (Tháng 5 / Tháng 11) hoặc CV.PĐT khởi tạo đợt bổ sung linh hoạt (API-100, DotSo 1..12); (2) GVK gán đề tài, GVHD, GVPB & Hội đồng cho SV đạt Tiền TN (API-101) -> Đã giao đề tài; (3) GVHD duyệt điều kiện bảo vệ (API-102): nếu CoChoPhepBaoVe = 0 -> Không được bảo vệ, tự gán 0.0 / F (SV đăng ký lại đợt sau theo N:N); nếu = 1 -> Đủ điều kiện bảo vệ; (4) Chấm 3 đầu điểm (API-103), GVK đối chiếu biên bản và CV.PĐT khóa sổ điểm bảo vệ -> tính DiemTongKetKL, DiemChu, DiemHe4 (BR-14), chuyển Đã khóa điểm bảo vệ và tính lại TinChiTichLuy, CPA_ToanKhoa (tổng hợp DANG_KY_VA_KQHT UNION ALL DANG_KY_KHOA_LUAN).
- **Luồng ngoại lệ:** Gán đề tài khi CoDatTienTN = 0 hoặc nhập điểm HĐ khi GVHD chưa duyệt bảo vệ -> ERR-GRAD-001 (422, AC-20, AC-21).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-100 GET/POST /api/v1/theses/batches; API-101 POST /api/v1/theses/registrations; API-102 PATCH /api/v1/theses/registrations/{id}/defense-eligibility; API-103 PUT /api/v1/theses/registrations/{id}/grades
- **Tác động CSDL (ERD v7.1):** Đọc SINH_VIEN, GIANG_VIEN, MON_HOC; Ghi KHOA_LUAN_TOT_NGHIEP (không phụ thuộc NAM_HOC_HOC_KY), DANG_KY_KHOA_LUAN(DiemTongKetKL, DiemChu, DiemHe4), DANG_KY_VA_KET_QUA_HOC_TAP (tùy chọn), SINH_VIEN(TinChiTichLuy, CPA_ToanKhoa) (Transaction).

## 8.6. UC-43: Chạy Xét Công nhận Tốt nghiệp (4 ĐK) & Phê duyệt Quyết định Tốt nghiệp

| Mã Use Case | UC-43 | Mã Màn hình (SCR) | SCR-053 (Xét Công nhận Tốt nghiệp 4 ĐK & Theo dõi Tiến độ SV) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF (P.ĐT & BGH) & Web HTML/JS (SV) | **Tác nhân (Actors)** | CV.PĐT (Chạy); TP.ĐT (Đủ ĐK TN); BGH (Đã TN & Đóng băng); SV (Xem tiến độ) |
| **Mã quyền (MaQuyen)** | GRAD_EVAL_RUN, ACAD_EVAL_TPDT_APPROVE, ACAD_EVAL_BGH_DECIDE | **Tham chiếu BRD/SRS** | FR-PDT-03, FR-TPDT-02, FR-BGH-01, FR-SV-05, GRAD-02, BR-21, NFR-05/06, BM-GRAD-01, AC-21 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Điểm các học phần tích lũy (bao gồm Khóa luận Đã khóa điểm bảo vệ trên DANG_KY_KHOA_LUAN hoặc môn thay thế), ngày CTXH và hậu kiểm chứng chỉ đã chốt. Đợt xét tốt nghiệp chạy độc lập với Học kỳ theo NamXetTN & MaDotXetTN (VD: sau 2 đợt bảo vệ Luận văn Tháng 5 & Tháng 11).
- **Hậu điều kiện:** Lưu ảnh chụp 4 cờ điều kiện và NguongApDungJSON (bộ ngưỡng động theo niên khóa từ CHUONG_TRINH_KHUNG tại thời điểm xét) vào HO_SO_XET_TOT_NGHIEP (UNIQUE(MaSV, MaDotXetTN)). TP.ĐT duyệt -> SINH_VIEN sang Đủ điều kiện tốt nghiệp; BGH ký QĐ -> sang Đã tốt nghiệp, cấp SoHieuVanBang, đóng băng hồ sơ vĩnh viễn và ghi AUDIT_LOG.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-053 (Xét Công nhận Tốt nghiệp 4 ĐK & Theo dõi Tiến độ SV))

***Hình 8.3.*** *Wireframe SCR-053 – Giao diện Xét Công nhận Tốt nghiệp 4 điều kiện & Theo dõi tiến độ SV*

| Cột cờ trên HO_SO_XET_TOT_NGHIEP | Quy tắc đối soát đồng thời 4 điều kiện độc lập (BR-21, AC-21) |
| --- | --- |
| **DatDK1_TinChi (BIT)** | SINH_VIEN.TinChiTichLuy >= CHUONG_TRINH_KHUNG.TongTinChiChuan (đọc động đúng phiên bản MaCTK của niên khóa SV – BR-24). |
| **DatDK2_MonBatBuoc_CPA (BIT)** | Hoàn thành 100% môn Bắt buộc trong CT_CHUONG_TRINH_KHUNG (kể cả Khóa luận đạt trên DANG_KY_KHOA_LUAN hoặc đủ môn CoMonThayTheTN = 1, không nợ môn bắt buộc) VÀ CPA_ToanKhoa >= CHUONG_TRINH_KHUNG.CPA_ToiThieuTN (động theo niên khóa, MĐ 2.00). |
| **DatDK3_CTXH (BIT)** | SINH_VIEN.TongNgayCTXH >= CHUONG_TRINH_KHUNG.SoNgayCTXH_ToiThieu (động theo niên khóa, MĐ 10.0 ngày). |
| **DatDK4_ChungChi (BIT)** | Đạt 100% chứng chỉ có CoBatBuoc = 1 khớp (MaNganh, NienKhoaApDung) trên DANH_MUC_CHUNG_CHI với CHUNG_CHI_SINH_VIEN.TrangThaiCC thuộc {'Hợp lệ', 'Đã cấp phát'}. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính (Chạy xét & Duyệt 2 cấp):** (1) CV.PĐT khởi tạo đợt xét tốt nghiệp (NamXetTN, MaDotXetTN – tách khỏi Học kỳ) và chạy xét qua API-104 (P95 < 60s cho 5.000 SV); (2) Với mỗi SV, hệ thống đọc động bộ ngưỡng từ CHUONG_TRINH_KHUNG(MaCTK) & DANH_MUC_CHUNG_CHI(NienKhoaApDung), lưu chụp NguongApDungJSON và đánh giá đồng thời 4 cờ: thiếu >= 1 ĐK -> KetQuaXet = 'Chưa đủ điều kiện' + LyDoChuaDat (SV được xét lại đợt sau); đạt cả 4 cờ -> 'Đủ điều kiện', xếp loại tốt nghiệp và gom vào TO_TRINH_PHE_DUYET; (3) Trưởng P.ĐT thẩm định (API-077) -> chuyển Đủ điều kiện tốt nghiệp và trình BGH; (4) BGH ký QĐ kèm SoQuyetDinh (API-077) -> Atomic Transaction chuyển Đã tốt nghiệp (đóng băng vĩnh viễn – mọi sửa đổi sau trả ERR-GRAD-002), cấp SoHieuVanBang, xuất BM-GRAD-01 và ghi AUDIT_LOG.
- **Luồng chính (SV xem tiến độ):** SV mở SCR-053 gọi API-105 xem 4 thanh tiến độ xanh/đỏ trực quan cho từng điều kiện tốt nghiệp.
- **Luồng ngoại lệ:** Thiếu dù chỉ 1/4 ĐK (VD: CTXH 9.5, CPA 1.99, chứng chỉ Chờ duyệt) tuyệt đối không lọt vào tờ trình tốt nghiệp (AC-21). Người lập tự duyệt -> ERR-RBAC-002 (403).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-104 POST /api/v1/graduations/batches/{maDotXetTN}/run; API-105 GET /api/v1/students/me/graduation-progress; API-077 POST /api/v1/approvals/{maToTrinh}/decide
- **Tác động CSDL (ERD v7.1):** Đọc SINH_VIEN, CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG, DANG_KY_VA_KET_QUA_HOC_TAP, DANG_KY_KHOA_LUAN, DANH_MUC_CHUNG_CHI, CHUNG_CHI_SINH_VIEN; Ghi HO_SO_XET_TOT_NGHIEP (không phụ thuộc NAM_HOC_HOC_KY), TO_TRINH_PHE_DUYET, SINH_VIEN(TrangThaiHocVu), AUDIT_LOG.

| **Mẫu JSON Response – API-105 GET /api/v1/students/me/graduation-progress (200 OK – Ngưỡng động theo Niên khóa):**<br>{<br>  "success": true, "code": "OK", "message": "Tải tiến độ xét tốt nghiệp thành công.",<br>  "data": {<br>    "maSV": "DH52302228", "nienKhoaApDung": "D23", "maCTK": "CTK_CNTT_K23", "trangThaiHocVu": "Đang học",<br>    "dk1_TinChi":   { "dat": true,  "hienTai": 138, "yeuCauTheoCTK": 135 },<br>    "dk2_MonVaCPA": { "dat": true,  "soMonBatBuocNo": 0, "cpaToanKhoa": 3.24, "yeuCauCPATheoCTK": 2.00 },<br>    "dk3_CTXH":     { "dat": true,  "hienTai": 12.5, "yeuCauCTXHTheoCTK": 10.0 },<br>    "dk4_ChungChi": { "dat": false, "chiTiet": [{ "ten": "TOEIC >= 500 (Khóa D23)", "trangThai": "Chờ duyệt" }] },<br>    "ketLuanTamThoi": "Chưa đủ điều kiện", "lyDoChuaDat": "Chứng chỉ TOEIC >= 500 đang Chờ duyệt."<br>  },<br>  "timestamp": "2027-06-10T09:00:00+07:00"<br>} |
| --- |

## 8.7. UC-44: Xem Dashboard BI thống kê điều hành toàn trường thời gian thực

| Mã Use Case | UC-44 | Mã Màn hình (SCR) | SCR-054 (Dashboard BI Thống kê điều hành toàn trường) |
| --- | --- | --- | --- |
| **Cổng triển khai** | Admin MVC BFF (Desktop PC & Tablet >= 768×1024px) | **Tác nhân (Actors)** | Ban Giám hiệu (Toàn trường); TP.ĐT, CV.PĐT, Kế toán, CTSV (Theo phạm vi) |
| **Mã quyền (MaQuyen)** | DASHBOARD_BI_VIEW | **Tham chiếu BRD/SRS** | FR-BGH-01, EXEC-01, NFR-03, NFR-05, AC-26 |

### 1. Tiền điều kiện & Hậu điều kiện (Preconditions & Postconditions)

- **Tiền điều kiện:** Người dùng sở hữu mã quyền DASHBOARD_BI_VIEW.
- **Hậu điều kiện:** Hiển thị chỉ số KPI và biểu đồ thời gian thực (chỉ đọc), tuân thủ tuyệt đối quy tắc lọc số liệu đã chốt của EXEC-01.

### 2. Đặc tả Giao diện & Bảng Kiểm tra Trường dữ liệu (SCR-054 (Dashboard BI Thống kê điều hành toàn trường))

***Hình 8.4.*** *Wireframe SCR-054 – Giao diện Dashboard BI Thống kê điều hành toàn trường (PC / Tablet)*

| Thành phần BI | Loại hiển thị | Quy tắc lọc & Công thức tổng hợp bắt buộc (EXEC-01, FR-BGH-01) |
| --- | --- | --- |
| **Bộ lọc toàn cục** | Filter Bar | maHocKy (mặc định kỳ hiện hành), maKhoa (tùy chọn), nienKhoa (tùy chọn). |
| **KPI 1 – Quy mô SV & Học vụ** | Stat Cards + Bar Chart | Phân bố SV theo 6 TrangThaiHocVu (Đang học, Cảnh báo, Bảo lưu, Thôi học, Đủ ĐK TN, Đã TN) và tỷ lệ cảnh báo theo Khoa. |
| **KPI 2 – Tiến độ Thu học phí** | Donut + Trend Chart | CHỈ tính doanh thu thực thu từ GIAO_DICH_VIETQR.TrangThai = 'Đã xác nhận' (không cộng Chờ đối soát / Từ chối); đếm số SV CoKhoaCongHocPhi = 1 và số giao dịch CoQuaHan24h = 1. |
| **KPI 3 – Chất lượng & Tốt nghiệp** | Distribution Chart | CHỈ tổng hợp từ các dòng DANG_KY_VA_KQHT có CoKhoaDiem = 1 (EXEC-01): phân bố điểm chữ A/B/C/D/F, tỷ lệ đạt TN 4 ĐK và tỷ lệ ĐRL 6 mức. |
| **Phân quyền phạm vi** | Scope Filter | BGH xem đủ 3 khối toàn trường; Kế toán chỉ thấy KPI Tài chính; CTSV chỉ thấy ĐRL/CTXH/BHYT; P.ĐT thấy Học vụ/Điểm/TN. |

### 3. Luồng xử lý chi tiết & Ngoại lệ (Basic / Alternative Flows & Error Handling)

- **Luồng chính:** (1) Lãnh đạo/Phòng ban mở SCR-054 (responsive xoay ngang/dọc mượt trên Tablet/iPad) gọi API-106; (2) Java API lọc widget theo MaRole[], truy vấn SQL Server trên mức cô lập RCSI (không khóa chặn giao dịch ghi) kết hợp cache ngắn 30–60 giây đảm bảo P95 < 1.5s.
- **Luồng ngoại lệ:** Vai trò ngoài EXEC-01 (SV, GV, CVHT, GVK, IT) gọi API-106 -> ERR-RBAC-001 (403 Forbidden).

### 4. Hợp đồng API & Tác động Cơ sở dữ liệu

- **REST API Endpoints:** API-106 GET /api/v1/analytics/dashboard-bi?maHocKy=&maKhoa=&nienKhoa=
- **Tác động CSDL (ERD v7.1):** Chỉ đọc SINH_VIEN, CONG_NO_HOC_KY, GIAO_DICH_VIETQR, DANG_KY_VA_KET_QUA_HOC_TAP, PHIEU_DIEM_REN_LUYEN, HO_SO_XET_TOT_NGHIEP (RCSI + Index).

# PHỤ LỤC A. DẪN CHIẾU 24 SƠ ĐỒ PHÂN TÍCH (ANALYSIS MODELS)

Theo nguyên tắc Single Source of Truth (không nhân bản trùng lặp hình ảnh), toàn bộ 24 sơ đồ phân tích và thiết kế mức hệ thống đã được hoàn thiện và chèn đầy đủ trong tài liệu SRS_CongThongTinDaoTaoTinChi_v1.2.docx. Đội lập trình và kiểm thử tra cứu chéo theo bảng dẫn chiếu dưới đây:

**Bảng A.1. Danh mục dẫn chiếu 24 Sơ đồ Phân tích (Analysis Models) từ SRS v1.2 phục vụ triển khai FRS**

| Số hình (SRS) | Nhóm & Tên sơ đồ phân tích | Vị trí trong SRS v1.2 | Phạm vi Use Case áp dụng trong FRS |
| --- | --- | --- | --- |
| **Hình 2.1 (SRS)** | Sơ đồ Kiến trúc Tổng thể 4 tầng lai & Dịch vụ ngoài | SRS Chương 2.1 | Toàn hệ thống (UC-01 – UC-44) |
| **Hình 2.2 (SRS)** | Sơ đồ Phân rã Chức năng BFD Toàn hệ thống (7 phân hệ – 25 nhóm – 99 lá) | SRS Chương 2.2 | Toàn hệ thống (UC-01 – UC-44) |
| **Hình 3.1 – 3.8 (SRS)** | Bộ 8 Biểu đồ Use Case UML 2.5 (1 Tổng quát + 7 Phân hệ) | SRS Chương 3.1 | Chương 2 – Chương 8 FRS (UC-01 – UC-44) |
| **Hình 3.9 – 3.14 (SRS)** | Bộ 6 Sơ đồ Hoạt động UML 2.5 dạng Swimlane (0 Deadlock) | SRS Chương 3.2 | UC-01/02, UC-19..24, UC-27..30, UC-31..37, UC-38..43 |
| **Hình 3.15 – 3.18 (SRS)** | Bộ 4 Sơ đồ Máy trạng thái (LHP 8 TT, Túi phách 5 TT, VietQR/Công nợ, Học vụ/KL) | SRS Chương 3.3 | UC-19..24, UC-27..30, UC-34..37, UC-11, UC-41..43 |
| **Hình 3.19 – 3.21 (SRS)** | Bộ 3 Sơ đồ Tuần tự mức Hệ thống (SSD-01 Auth, SSD-02 RowVersion, SSD-03 Sửa điểm) | SRS Chương 3.4 | UC-01, UC-23, UC-37 |
| **Hình 5.1 (SRS)** | Sơ đồ Thực thể Kết hợp ERD v7.1 (37 Bảng – 62 Khóa ngoại – Chuẩn 3NF; tách Khóa luận & Xét TN khỏi Học kỳ, 5 ngưỡng TN động, BHTN tự chọn CoDangKyBHTN) | SRS v1.2 Chương 5.1 (Đã chèn đủ 24 PNG) & ERD_37Bang_BFD_99La_BRDv25_DrawIO-v7.1.xml | Toàn bộ 37 bảng CSDL tác động ở Chương 2 – Chương 8 |

# PHỤ LỤC B. MA TRẬN TRUY VẾT KIỂM THỬ (RTM) & DANH MỤC VẤN ĐỀ MỞ

## B.1. Ma trận Truy vết Yêu cầu & Kiểm thử 5 chiều (RTM – 44 Use Case)

Ma trận dưới đây liên kết trực tiếp 44 Use Case của FRS với mã Màn hình (SCR), mã Endpoint (API), Tiêu chí Nghiệm thu (AC-01 – AC-26) và Phương pháp Kiểm thử (Verification Method) làm đầu vào trực tiếp để đội QA lập Kế hoạch Kiểm thử (Test Plan) và Test Case:

**Bảng B.1. Ma trận Truy vết Kiểm thử 5 chiều cho đủ 44 Use Case (UC-01 – UC-44)**

| Mã UC | Tên Use Case (FRS) | Màn hình (SCR) | Endpoint (API) | Tiêu chí AC | Phương pháp kiểm thử |
| --- | --- | --- | --- | --- | --- |
| **UC-01** | Đăng nhập, Đăng xuất & Đổi mật khẩu | SCR-001, SCR-002 | API-001, API-002, API-003, API-004 | AC-01/23/26 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-02** | Khôi phục mật khẩu bằng OTP qua Email trường (10 phút) | SCR-003 | API-005, API-006 | AC-01 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-03** | Nạp Danh mục CBNV & Khởi tạo tài khoản hàng loạt | SCR-004, SCR-005 | API-007, API-008, API-009, API-010 | AC-01/22 | Unit Test, API Integration & Functional UAT |
| **UC-04** | Quản lý Vai trò, Quyền hạn (RBAC động) & Gán kiêm nhiệm | SCR-006, SCR-007 | API-011, API-012, API-013 | AC-01/22 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-05** | Quản lý & Tra cứu Khung Thông báo PDF 2 cấp (Trường / Khoa) | SCR-008, SCR-009 | API-014, API-015, API-016, API-017 | AC-04/22 | Unit Test, API Integration & Functional UAT |
| **UC-06** | Tra cứu Nhật ký kiểm toán (AUDIT_LOG) & Sao lưu / Phục hồi | SCR-010, SCR-011 | API-018, API-019 | AC-26 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-07** | Chuyển đổi & Nạp dữ liệu lịch sử 6 bước Go-live (Migration) | SCR-012 | API-020, API-021, API-022 | AC-25 | Excel Boundary/Partial Commit Test, API Test & UAT |
| **UC-08** | Quản lý & Import Excel Hồ sơ gốc Sinh viên (Partial Commit & Ràng buộc Mã SV) | SCR-013 | API-009, API-023, API-024, API-025 | AC-02/26 | Excel Boundary/Partial Commit Test, API Test & UAT |
| **UC-09** | Tra cứu Hồ sơ cá nhân Sinh viên (Chỉ đọc 100%, 6 trạng thái) | SCR-014 | API-026 | AC-02 | Unit Test, API Integration & Functional UAT |
| **UC-10** | Theo dõi tiến độ tích lũy, nợ môn & Cảnh báo lớp chủ nhiệm | SCR-015 | API-027, API-028 | AC-20 | Unit Test, API Integration & Functional UAT |
| **UC-11** | Lập & Phê duyệt Yêu cầu sửa tay Trạng thái học vụ SV (Bất kiêm nhiệm) | SCR-016 | API-029, API-030, API-077 | AC-02 | Unit Test, API Integration & Functional UAT |
| **UC-12** | Đồng bộ & Quản lý Danh mục Giảng viên cơ bản từ Nhân sự | SCR-017, SCR-018 | API-009, API-031, API-032, API-033 | AC-03/22 | Excel Boundary/Partial Commit Test, API Test & UAT |
| **UC-13** | Quản lý Khoa, Ngành đào tạo & Lớp hành chính | SCR-019 | API-034, API-035, API-036 | AC-22 | Unit Test, API Integration & Functional UAT |
| **UC-14** | Phân công & Chuyển đổi Cố vấn học tập (Tự động chuyển phiếu ĐRL) | SCR-020 | API-037 | AC-18 | Unit Test, API Integration & Functional UAT |
| **UC-15** | Quản lý Danh mục Phòng học (Sức chứa) & Lịch nghỉ Lễ hằng năm | SCR-021 | API-038, API-039 | AC-07/23 | Unit Test, API Integration & Functional UAT |
| **UC-16** | Quản lý Môn học, Đề cương PDF & Tỷ trọng điểm (= 100%) | SCR-022 | API-040, API-041 | AC-14 | Unit Test, API Integration & Functional UAT |
| **UC-17** | Quản lý & Tra cứu Phiên bản Chương trình khung theo Niên khóa (BR-24) | SCR-023, SCR-024 | API-042, API-043, API-044 | AC-24 | Unit Test, API Integration & Functional UAT |
| **UC-18** | Quản lý Năm học – Học kỳ (Hạn học phí) & Danh mục Chứng chỉ chuẩn ĐR | SCR-025 | API-045, API-046 | AC-23 | Unit Test, API Integration & Functional UAT |
| **UC-19** | Mở Lớp học phần dự kiến, Xếp phòng học & Thời khóa biểu | SCR-026 | API-047, API-048 | AC-07 | Unit Test, API Integration & Functional UAT |
| **UC-20** | Phân công Giảng viên giảng dạy Lớp học phần (Chống trùng lịch) | SCR-027 | API-049 | AC-07 | Unit Test, API Integration & Functional UAT |
| **UC-21** | Lập, Phê duyệt Phiếu Báo nghỉ – Dạy bù & Tra cứu TKB tuần | SCR-028, SCR-029 | API-050, API-051, API-052 | AC-07 | Unit Test, API Integration & Functional UAT |
| **UC-22** | Cấu hình 2 Đợt ĐKHP (Chính / Điều chỉnh) & Chốt sổ Đăng ký học kỳ | SCR-030 | API-053, API-054 | AC-08/09 | Unit Test, API Integration & Functional UAT |
| **UC-23** | Đăng ký & Hủy đăng ký Học phần tín chỉ (3 ĐK & RowVersion) | SCR-031 | API-055, API-056, API-057 | AC-05/06/26 | Unit Test, API Integration, JMeter Load Test (P95) & UAT |
| **UC-24** | Lập & Duyệt Hủy lớp thiếu sĩ số / Mở đặc thù / Hủy sau chốt sổ | SCR-032 | API-058, API-059, API-077 | AC-08 | Unit Test, API Integration & Functional UAT |
| **UC-25** | Cấu hình Biểu phí tín chỉ, BHYT, BHTN tự nguyện & Định mức thù lao GV | SCR-033 | API-060 | AC-09 | Unit Test, API Integration & Functional UAT |
| **UC-26** | Kê khai thẻ BHYT địa phương & Duyệt Miễn thu / Miễn giảm chính sách | SCR-034, SCR-035 | API-061, API-062, API-063 | AC-10 | Unit Test, API Integration & Functional UAT |
| **UC-27** | Xem bảng kê Công nợ, Sinh mã VietQR, Nộp biên lai & Tải Biên lai PDF | SCR-036 | API-064, API-065, API-066, API-067 | AC-11/23 | Unit Test, API Integration & Functional UAT |
| **UC-28** | Đối soát sao kê VietQR (24h LV), Gạch nợ, Thanh toán 1 phần & Từ chối | SCR-037 | API-068, API-069 | AC-11/23 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-29** | Tự động Quét Khóa cổng quá hạn HP (00:00) & Gắn nhãn Quá hạn 24h LV | (Background Job) | API-070 | AC-23 | Scheduler Time-Travel Simulation (UTC+07) & Integration Test |
| **UC-30** | Xử lý Phiếu Hoàn phí / Khấu trừ kỳ sau & Quyết toán thù lao GV | SCR-038 | API-071, API-072 | AC-09/11 | Unit Test, API Integration & Functional UAT |
| **UC-31** | Điểm danh chuyên cần từng buổi (02 trễ = 01 vắng) & Khóa buổi cuối | SCR-039 | API-073, API-074 | AC-12 | Unit Test, API Integration & Functional UAT |
| **UC-32** | Nhập & Khóa Điểm quá trình, Điểm giữa kỳ trước kỳ thi | SCR-040 | API-075, API-076 | AC-14 | Unit Test, API Integration & Functional UAT |
| **UC-33** | Đề cử Giảng viên coi/chấm thi & Xác nhận bàn giao đề thi | SCR-041 | API-078, API-079 | AC-07 | Unit Test, API Integration & Functional UAT |
| **UC-34** | Xét ĐK dự thi (Cấm thi >20% / Cam kết HP), Lập phòng, Dọc phách & Giao túi | SCR-042, SCR-043 | API-080, API-081, API-082, API-083 | AC-12/13/23 | Unit Test, API Integration & Functional UAT |
| **UC-35** | Chấm & Khóa điểm Túi bài thi dọc phách ẩn danh (Số phách) | SCR-044 | API-084, API-085 | AC-13 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-36** | Ghép phách, Tính Điểm tổng kết (Làm tròn TP2 >= 5), GPA/CPA & Công bố | SCR-045, SCR-046 | API-086, API-087 | AC-14/23 | Unit Test, API Integration & Functional UAT |
| **UC-37** | Xử lý Đơn phúc khảo (7 ngày) & Duyệt Mở khóa Sửa điểm bất kiêm nhiệm | SCR-047 | API-077, API-088, API-089 | AC-15/16 | Security/RBAC Test, API Integration, Audit Check & UAT |
| **UC-38** | Quản lý Điểm sàn 70đ, Tuần SHCD, Khám SK, Cư trú (VNeID) & Hoạt động CTXH | SCR-048 | API-090, API-091, API-092 | AC-17/19 | Excel Boundary/Partial Commit Test, API Test & UAT |
| **UC-39** | Đánh giá Điểm rèn luyện 3 cấp theo khung 5 tiêu chí (SV -> CVHT -> CTSV) | SCR-049 | API-093, API-094, API-095 | AC-17/18 | Unit Test, API Integration & Functional UAT |
| **UC-40** | Nộp, Hậu kiểm Chứng chỉ quốc tế & Cấp phát Chứng chỉ nội bộ | SCR-050 | API-077, API-096, API-097, API-098 | AC-21 | Unit Test, API Integration & Functional UAT |
| **UC-41** | Chạy tự động Xét Học vụ (Cảnh báo / Thôi học), Học bổng & Tiền tốt nghiệp | SCR-051 | API-077, API-099 | AC-20 | Unit Test, API Integration, JMeter Load Test (P95) & UAT |
| **UC-42** | Quản lý Đợt & Đăng ký Khóa luận (N:N), Duyệt bảo vệ & Chấm 3 đầu điểm | SCR-052 | API-100, API-101, API-102, API-103 | AC-20/21 | Unit Test, API Integration & Functional UAT |
| **UC-43** | Chạy Xét Công nhận Tốt nghiệp (4 ĐK) & Phê duyệt Quyết định Tốt nghiệp | SCR-053 | API-077, API-104, API-105 | AC-21 | Unit Test, API Integration, JMeter Load Test (P95) & UAT |
| **UC-44** | Xem Dashboard BI thống kê điều hành toàn trường thời gian thực | SCR-054 | API-106 | AC-26 | Unit Test, API Integration, JMeter Load Test (P95) & UAT |

## B.2. Danh mục Vấn đề mở cần chốt trước giai đoạn Coding / Go-live (Issues List)

**Bảng B.2. Danh sách vấn đề mở & hạng mục phối hợp hạ tầng trước triển khai (Issues List)**

| Mã vấn đề | Mô tả chi tiết vấn đề / Hạng mục cần hoàn tất | Trạng thái | Đầu mối phụ trách |
| --- | --- | --- | --- |
| **ISS-01** | Triển khai script DDL SQL Server cho 2 cột MaSoKhoa, KyHieuBacHe (đã cập nhật lên ERD v7.1) cùng ràng buộc CHECK CK_SINHVIEN_MaSV_Format và AFTER INSERT Trigger (VAL-17 cho UC-08 & UC-13). | Đang mở – Triển khai tại giai đoạn DDL/Coding | Backend / DBA |
| **ISS-02** | Chốt cấu hình tài khoản dịch vụ SMTP chính thức (@stu.edu.vn) và bản ghi DNS (SPF/DKIM/DMARC) với Phòng IT nhà trường trước khi kiểm thử UAT UC-02. | Đang mở – Chờ hạ tầng STU | Quản trị viên IT |
| **ISS-03** | Xác nhận BIN ngân hàng và số tài khoản thụ hưởng chính thức của Trường để nạp vào cấu hình sinh chuỗi EMVCo VietQR Napas247 (UC-27). | Đang mở – Chờ Phòng Kế toán cung cấp | Phòng Kế toán |
| **ISS-04** | Phê duyệt mẫu thiết kế đồ họa (Logo, dấu điện tử) cho tệp Biên lai điện tử PDF (BM-FIN-01) xuất bằng thư viện OpenPDF. | Đang mở – Chờ Kế toán duyệt mẫu | BA / Phòng Kế toán |
| **ISS-05** | Tổ chức diễn tập làm sạch và đối soát mẫu dữ liệu lịch sử 6 bước (FR-PDT-05 / UC-07) trên môi trường Staging trước ngày Go-live ít nhất 30 ngày. | Đang mở – Lập kế hoạch Cut-over | P.ĐT, Kế toán, CTSV, IT |
| **ISS-06** | Đồng bộ cập nhật theo ERD v7.1 (37 Bảng – 62 FK) giữa BRD v2.6, SRS v1.2 (đủ 24 sơ đồ PNG) và FRS v1.2 Final (BHTN tự chọn CoDangKyBHTN, DotSo 1..12, luồng yêu cầu cấp TK SV/GV). | Đã hoàn tất – Đồng bộ 100% | BA / System Analyst |

| **Kết thúc Tài liệu Đặc tả Chức năng Chi tiết (FRS-STU-ATP-v1.2 Final):**<br>Tài liệu FRS v1.2 Final đã đặc tả hoàn chỉnh 100% 44 Use Case (UC-01 – UC-44), 54 Màn hình (SCR-001 – SCR-054), 106 REST Endpoint (API-001 – API-106), 68 Mã quyền nguyên tử (MaQuyen), 17 Quy tắc kiểm tra (VAL-01 – VAL-17) và 39 Mã lỗi chuẩn (ERR-*), sẵn sàng bàn giao trực tiếp cho đội ngũ phát triển phần mềm và kiểm thử QA/QC. |
| --- |
