**TRƯỜNG ĐẠI HỌC CÔNG NGHỆ SÀI GÒN (STU)**  
**KHOA CÔNG NGHỆ THÔNG TIN**

━━━━━━━━━━━━━━━ ◆ ━━━━━━━━━━━━━━━

| **TÀI LIỆU ĐẶC TẢ YÊU CẦU NGHIỆP VỤ**<br>**(BUSINESS REQUIREMENTS DOCUMENT – BRD)**<br><br>**ĐỀ TÀI: HỆ THỐNG CỔNG THÔNG TIN ĐÀO TẠO TÍN CHỈ**<br>**(ACADEMIC TRAINING PORTAL)** |
| --- |

## 1. THÔNG TIN DỰ ÁN & KIỂM SOÁT PHIÊN BẢN (TITLE PAGE)

| Hạng mục thông tin | Nội dung chi tiết |
| --- | --- |
| **Tên dự án (Project Name)** | Hệ thống Cổng thông tin Đào tạo Tín chỉ (Academic Training Portal) |
| **Đơn vị áp dụng** | Trường Đại học Công nghệ Sài Gòn (STU) – Khoa Công nghệ Thông tin |
| **Tác giả / Người biên soạn** | Trần Hoàng Tuấn (Mã số sinh viên: DH52302228 – Lớp: D23_TH03) |
| **Ngày ban hành (Date)** | 28/11/2026 |
| **Phiên bản kiểm soát (Version)** | Phiên bản 2.6 (Đồng bộ 100% ERD v7.1 – 37 Bảng, 62 FK, SRS v1.2 & FRS v1.2 Final: tách BHTN sang khoản thu tự nguyện CoDangKyBHTN; mở rộng linh hoạt Đợt Khóa luận DotSo 1..12 mặc định Tháng 5 & Tháng 11; bổ sung luồng P.ĐT gửi yêu cầu cấp TK SV/GV sang Trung tâm CNTT; giữ nguyên 106 API & chuẩn hóa tệp .xlsx) |
| **Nền tảng kỹ thuật chốt** | Web HTML5/CSS3/JS + Bootstrap 5 (SV/GV) \| ASP.NET Core MVC BFF (Admin) \| Java Core API (Single Gateway) \| Microsoft SQL Server (37 Bảng – 62 FK – Chuẩn 3NF), Dịch vụ SMTP gửi mã OTP tự động & Chuẩn VietQR EMVCo |

## BẢNG KIỂM SOÁT PHIÊN BẢN TÀI LIỆU (VERSION CONTROL)

| Phiên bản | Ngày cập nhật | Tác giả | Mô tả nội dung thay đổi | Trạng thái |
| --- | --- | --- | --- | --- |
| **1.0** | 20/10/2026 | Trần Hoàng Tuấn | Khởi tạo khảo sát và liệt kê danh mục chức năng sơ bộ. | Đã thay thế |
| **1.5** | 01/11/2026 | Trần Hoàng Tuấn | Bổ sung luồng nghiệp vụ chi tiết, bảng trạng thái thực thể và quy tắc kiểm tra máy chủ. | Đã thay thế |
| **2.0** | 06/11/2026 | Trần Hoàng Tuấn | Chuẩn hóa theo cấu trúc BRD 10 mục; chốt 3 điều kiện đăng ký tín chỉ, khóa chỉ đọc hồ sơ SV, định lượng ngưỡng học vụ/tốt nghiệp và bỏ khóa tạm 15 phút. | Đã thay thế |
| **2.1** | 07/11/2026 | Trần Hoàng Tuấn | Chốt hạn chót đóng học phí (đối soát 24h, quá hạn Khóa cổng, nợ học phí không cấm thi mà làm bản cam kết); sửa tay trạng thái phải có TP.ĐT duyệt; CTK áp cho khóa mới; bổ sung FR-PDT-04, FR-IT-02, BR-01–BR-24, 5 tiêu chí ĐRL. | Đã thay thế |
| **2.2** | 11/11/2026 | Trần Hoàng Tuấn | Bổ sung định lượng quy mô (15.000–20.000 SV, 2.000–3.000 CCU), SLA/RPO/RTO; Migration 6 bước Go-live (FR-PDT-05, BR-25); 4 trường hợp biên BR-23; Ma trận RBAC CRUD+A. | Đã thay thế |
| **2.3** | 11/11/2026 | Trần Hoàng Tuấn | Bổ sung Đặc tả tích hợp SMTP (Rate-Limit) & VietQR EMVCo, 5 Mẫu biểu xuất bản, Ma trận trình duyệt/thiết bị và Bộ Tiêu chí Nghiệm thu AC-01 – AC-25. | Đã thay thế |
| **2.4** | 12/11/2026 | Trần Hoàng Tuấn | Đồng bộ 24h làm việc hành chính, Phòng học & Lịch nghỉ lễ, hạn ĐRL 3 cấp, công thức Khóa luận, Từ chối đối soát sau hạn, GPA kỳ vs CPA học lại, dòng EXEC-01, bảo mật NFR-01/04 và AC-26. | Đã thay thế |
| **2.5** | 23/11/2026 | Trần Hoàng Tuấn | Cập nhật đồng bộ theo trao đổi giảng viên, ERD v7 (37 Bảng – 62 FK), SRS v1.1 & FRS v1.1: (1) Tách Đợt Khóa luận khỏi Học kỳ, mở cố định 02 đợt/năm (Tháng 5 & Tháng 11); (2) Tách Đợt Xét Tiền TN & Xét Tốt nghiệp khỏi Học kỳ; (3) Cấu hình động 5 ngưỡng Tiền TN & Tốt nghiệp trên Chương trình khung và Niên khóa áp dụng trên Danh mục chứng chỉ; (4) Chuẩn hóa kiểm tra cấu trúc mã SV (DH523xxxxx) lúc nạp mới & chỉnh diễn đạt Glossary RowVersion. | Đã thay thế |
| **2.6** | 28/11/2026 | Trần Hoàng Tuấn | Đồng bộ toàn diện với ERD v7.1 (37 Bảng – 62 FK), SRS v1.2 & FRS v1.2 Final: (1) Tách Bảo hiểm tai nạn sang khoản thu tự nguyện (CoDangKyBHTN BIT DEFAULT 0, mặc định 0đ); (2) Nới linh hoạt Đợt Khóa luận (DotSo 1..12, mặc định 02 đợt T5 & T11); (3) Bổ sung luồng P.ĐT gửi yêu cầu cấp tài khoản SV/GV mới (YEU_CAU_CAP_TK) sang Trung tâm CNTT kích hoạt hàng loạt; (4) Chốt phân quyền CTSV duyệt Miễn giảm chính sách, Kế toán chỉ xem và chuẩn hóa toàn bộ tệp Excel sang .xlsx. | Chính thức |

# 2. MỤC LỤC (TABLE OF CONTENTS)

Mục lục cấu trúc 10 phần chính của Tài liệu Đặc tả Yêu cầu Nghiệp vụ BRD v2.6. (Trong Microsoft Word, có thể vào References -> Table of Contents để sinh bảng đánh số trang tự động).

| Mục | Tên phần nội dung trong tài liệu BRD v2.6 | Vị trí |
| --- | --- | --- |
| **1** | Trang tiêu đề & Kiểm soát phiên bản (Title Page & Version Control) | Mục 1 |
| **2** | Mục lục tài liệu (Table of Contents) | Mục 2 |
| **3** | Tóm tắt điều hành (Executive Summary) | Mục 3 |
| **4** | Phạm vi dự án (Project Scope – 4.1 In-Scope 9 phân hệ & 4.2 Out-of-Scope) | Mục 4 |
| **5** | Mục tiêu nghiệp vụ (Business Objectives – 5.1 Tổng quát & 5.2 Cụ thể) | Mục 5 |
| **6** | Phân tích các bên liên quan (Stakeholder Analysis – 10 Tác nhân) | Mục 6 |
| **7** | Yêu cầu chức năng chi tiết (Functional Requirements & Business Rules) | Mục 7 |
| **7.1 – 7.8** | Đặc tả FR theo 10 nhóm vai trò (Common, SV, GV, CVHT, GVK, CV.PĐT, TP.ĐT, KT, CTSV, BGH, IT) | Mục 7.1 – 7.8 |
| **7.9 – 7.10** | Vòng đời 15 thực thể cốt lõi & Bảng chuyển trạng thái Lớp học phần (8 trạng thái) | Mục 7.9 – 7.10 |
| **7.11 – 7.12** | Danh mục 25 Quy tắc nghiệp vụ (BR-01 – BR-25) & Truy vết yêu cầu | Mục 7.11 – 7.12 |
| **7.13** | Ma trận Phân quyền chi tiết RBAC CRUD+A (30 chức năng × 10 vai trò) | Mục 7.13 |
| **7.14 – 7.15** | Đặc tả Tích hợp Ngoài (SMTP & VietQR EMVCo) & 5 Mẫu biểu xuất bản | Mục 7.14 – 7.15 |
| **7.16** | Bộ 26 Tiêu chí Nghiệm thu Nghiệp vụ & Kỹ thuật (UAT Checklist AC-01 – AC-26) | Mục 7.16 |
| **8** | Yêu cầu phi chức năng (NFR-01 – NFR-08, 8.1 Tệp tải lên, 8.2 Benchmark, 8.3 Thiết bị) | Mục 8 |
| **9** | Giả định và Ràng buộc dự án (Assumptions 1–5 & Constraints 1–4) | Mục 9 |
| **10** | Bảng thuật ngữ chuyên ngành (Glossary) | Mục 10 |

# 3. TÓM TẮT ĐIỀU HÀNH (EXECUTIVE SUMMARY)

Hệ thống Cổng thông tin Đào tạo Tín chỉ là nền tảng phần mềm lõi phục vụ công tác quản lý và vận hành học vụ xuyên suốt vòng đời học tập của sinh viên tại trường Đại học, từ khi nhập học đầu khóa cho đến khi được xét công nhận tốt nghiệp ra trường.

Trong bối cảnh vận hành học chế tín chỉ với quy mô toàn trường từ 15.000 – 20.000 sinh viên đang học (Active), 600 – 800 giảng viên, 100 – 150 cán bộ nhân viên và tải truy cập đồng thời giờ cao điểm mở cổng đăng ký tín chỉ lên tới 2.000 – 3.000 người dùng đồng thời (CCU), việc quản lý rời rạc hoặc thiếu các chốt kiểm soát tự động dễ dẫn đến các rủi ro nghiêm trọng: xung đột phòng học và lịch giảng dạy, đăng ký vượt sĩ số tối đa của lớp học phần, sai lệch công nợ khi hủy lớp thiếu sĩ số, lộ thông tin thí sinh trong quá trình chấm thi cuối kỳ, tự ý chỉnh sửa điểm số sau khi đã khóa sổ mà không lưu dấu vết kiểm toán, hoặc xét sót điều kiện tốt nghiệp.

Dự án xây dựng một hệ thống tập trung trên nền tảng cơ sở dữ liệu quan hệ duy nhất (37 bảng – 62 khóa ngoại chuẩn 3NF), giải quyết triệt để các bài toán trên thông qua 4 trụ cột kiểm soát tự động:

- **1. Quản lý định danh và truyền thông học vụ chuẩn hóa:** Cấp phát tài khoản tập trung, phân quyền động theo vai trò (RBAC 4 bảng hỗ trợ kiêm nhiệm), khôi phục mật khẩu tự động bằng mã OTP qua Email trường và vận hành Khung thông báo 2 cấp (Phòng Đào tạo và Khoa) gắn trực tiếp văn bản .pdf chính thức.
- **2. Tổ chức lớp học phần và Đăng ký tín chỉ an toàn đồng thời:** Kiểm soát tự động đúng 3 điều kiện đăng ký (lớp còn chỗ trống, không trùng lịch học/môn học, không vượt trần tín chỉ theo trạng thái học vụ), tự động phân loại Học mới / Học lại / Học cải thiện và áp dụng cơ chế khóa phiên bản dòng (RowVersion) trong giao dịch cơ sở dữ liệu (Transaction) để chống vượt sĩ số.
- **3. Minh bạch tài chính và Khách quan khảo thí:** Tự động tính công nợ học phí tín chỉ cộng phí BHYT bắt buộc (loại trừ diện miễn thu đã được Phòng CTSV duyệt) và phí BHTN tự nguyện (mặc định 0đ, chỉ thu khi sinh viên tùy chọn đăng ký CoDangKyBHTN = 1), sinh mã động VietQR gắn mã tham chiếu duy nhất và chỉ gạch nợ khi Phòng Kế toán đối chiếu sao kê bấm xác nhận trong vòng 24 giờ làm việc hành chính kể từ khi sinh viên nộp minh chứng (sinh viên nộp <= 23:59:59 Ngày hạn chót được coi là đúng hạn). Trong khảo thí, tự động lọc cấm thi (chỉ khi vắng không phép > 20%; nợ học phí không bị cấm thi mà bị khóa cổng sau hạn chót và làm bản cam kết giấy khi vào phòng thi), dọc phách ẩn danh bài thi, giao túi chấm mù thông tin SV và bắt buộc phê duyệt bất kiêm nhiệm kèm lưu AUDIT_LOG khi sửa điểm sau khóa sổ.
- **4. Định lượng hóa rèn luyện và Tự động hóa xét học vụ / tốt nghiệp động theo Niên khóa:** Kết nối dữ liệu tuân thủ đầu kỳ (Tuần SHCD, khám sức khỏe, khai báo nội/ngoại trú) và hoạt động phong trào vào quy trình chấm Điểm rèn luyện 3 cấp (5 tiêu chí, thang 100 điểm) cùng quỹ ngày CTXH; làm cơ sở chạy tự động xét học vụ, xét học bổng, tổ chức Khóa luận tốt nghiệp mở mặc định 02 đợt định kỳ hằng năm (Đợt 1: Tháng 5, Đợt 2: Tháng 11 – độc lập học kỳ) và hỗ trợ mở rộng linh hoạt tối đa 12 đợt/năm (DotSo 1..12) khi nhà trường mở đợt bổ sung và chạy Xét tiền tốt nghiệp / Xét công nhận tốt nghiệp 4 điều kiện theo bộ ngưỡng định lượng cấu hình động của từng Niên khóa trên Chương trình khung (mặc định: Tiền TN >= 80% TC, nợ <= 08 TC, CPA >= 2.00; Tốt nghiệp 100% TC, CPA >= 2.00, CTXH >= 10.0 ngày, đủ chuẩn chứng chỉ theo khóa) trình Ban Giám hiệu phê duyệt.

# 4. PHẠM VI DỰ ÁN (PROJECT SCOPE)

## 4.1. Trong phạm vi dự án (In-Scope)

Phiên bản cơ sở của dự án bao gồm 9 phân hệ nghiệp vụ liên thông khép kín:

- **Phân hệ 1 – Định danh, Bảo mật & Khung thông báo PDF:** Quản lý tài khoản tập trung (2 trạng thái: Đang hoạt động / Đã vô hiệu hóa), bắt buộc đổi mật khẩu lần đầu, tự đổi mật khẩu và khôi phục mật khẩu bằng mã OTP 6 chữ số gửi tự động qua Email trường (hiệu lực 10 phút). Hiển thị Khung thông báo 2 tab (Phòng Đào tạo và Khoa) mở trực tiếp tệp .pdf. Hồ sơ cán bộ nhân viên các phòng ban do Phòng IT nạp để cấp tài khoản (FR-IT-02).
- **Phân hệ 2 – Quản lý Hồ sơ & Danh mục Đào tạo nền:** Quản lý hồ sơ gốc Sinh viên đầy đủ lý lịch và 6 trạng thái học vụ (khóa chỉ đọc 100% trên cổng SV; kiểm tra quy chuẩn cấu trúc mã SV theo Bậc/Hệ + Khoa + Niên khóa lúc tạo mới/import); tiếp nhận danh mục Giảng viên cơ bản từ Excel Phòng Nhân sự; quản lý Khoa (kèm Mã số Khoa), Ngành (kèm Ký hiệu Bậc/Hệ), Lớp hành chính, Phòng học, Lịch nghỉ lễ hằng năm, Chương trình khung theo phiên bản niên khóa (lưu kèm trọn bộ 5 ngưỡng Tiền TN & Tốt nghiệp động, chỉ áp dụng cho khóa mới – BR-24), Năm học – Học kỳ, phân công CVHT, Đề cương môn học (tỷ trọng điểm = 100%), Danh mục chứng chỉ chuẩn đầu ra gắn Niên khóa áp dụng (FR-PDT-04) và công cụ Migration 6 bước Go-live cho các khóa đang học (FR-PDT-05).
- **Phân hệ 3 – Kế hoạch Mở lớp & Thời khóa biểu:** Khởi tạo học kỳ (kèm Ngày hạn chót đóng học phí học kỳ), mở lớp học phần dự kiến, phân công giảng viên đứng lớp, xếp phòng học và Thời khóa biểu (kiểm tra sức chứa phòng và chống trùng lịch), duyệt phiếu Báo nghỉ – Dạy bù.
- **Phân hệ 4 – Đăng ký Học phần Tín chỉ (2 đợt):** Cấu hình Đợt đăng ký chính thức và Đợt đăng ký điều chỉnh bổ sung; tự động gắn cờ Học mới / Học lại / Học cải thiện; kiểm tra tuần tự đúng 3 điều kiện đăng ký kèm RowVersion; trình Trưởng Phòng Đào tạo phê duyệt hủy lớp thiếu sĩ số tối thiểu (hoặc mở đặc thù) và chốt sổ đăng ký học kỳ.
- **Phân hệ 5 – Tài chính, BHYT & Đối soát VietQR:** Cấu hình đơn giá tín chỉ (theo ngành/khóa, hệ số loại học phần, hệ số đăng ký), mức thu BHYT bắt buộc, mức thu BHTN tự nguyện (PhiBHTN_TuNguyen – chỉ cộng khi SV tích đăng ký) và định mức thù lao tiết thực dạy/ca coi thi; tính công nợ tự động; sinh mã VietQR động; tiếp nhận ảnh biên lai chuyển khoản của sinh viên vào hàng đợi Chờ đối soát; Kế toán đối chiếu sao kê bấm xác nhận gạch nợ và xuất Biên lai điện tử PDF; quản lý Phiếu hoàn phí / Khấu trừ kỳ sau và quyết toán thù lao giảng viên.
- **Phân hệ 6 – Giảng dạy & Điểm danh chuyên cần:** Điểm danh sinh viên từng buổi học trên Điện thoại/PC (mặc định Có mặt, cho phép đổi sang Vắng không phép, Vắng có phép, Đi trễ; quy đổi 02 lần đi trễ = 01 buổi vắng không phép) và khóa điểm danh buổi cuối; nhập và khóa Điểm quá trình / Điểm giữa kỳ trước kỳ thi.
- **Phân hệ 7 – Khảo thí, Dọc phách, Điểm số & Phúc khảo:** Chạy xét điều kiện dự thi tự động; lập phòng thi và phân công coi thi từ danh sách Khoa đề cử; thu bài đóng túi, dọc phách tự động sinh Số phách ẩn danh và giao túi bài thi cho giảng viên chấm; nhập và khóa điểm túi phách; ghép phách, tính điểm tổng kết (làm tròn 1 chữ số thập phân khi chữ số thập phân thứ hai >= 5), quy đổi điểm chữ/hệ 4, tính GPA/CPA và công bố điểm; tiếp nhận và xử lý đơn phúc khảo; phê duyệt mở khóa sửa điểm bất kiêm nhiệm có lưu AUDIT_LOG.
- **Phân hệ 8 – Công tác Sinh viên (CTSV) & Điểm rèn luyện 3 cấp:** Cấp điểm sàn rèn luyện đầu kỳ (70 điểm); quản lý kết quả Tuần SHCD, khám sức khỏe và khai báo nội/ngoại trú (tự động trừ điểm vào Mục 2 nếu vi phạm); quản lý hoạt động phong trào (cộng điểm vào Mục 3 tối đa 20 điểm và cộng dồn ngày CTXH); duyệt ảnh thẻ BHYT địa phương và miễn giảm chính sách; vận hành chấm Điểm rèn luyện 3 cấp (Sinh viên -> Cố vấn học tập -> Phòng CTSV) theo khung 5 tiêu chí.
- **Phân hệ 9 – Chứng chỉ, Khóa luận linh hoạt (mặc định 2 đợt T5/T11, mở rộng 1..12), Xét Học vụ / Tốt nghiệp động theo Niên khóa & Dashboard BI:** Hậu kiểm chứng chỉ quốc tế và cấp phát chứng chỉ nội bộ; chạy tự động xét Cảnh báo học vụ, Buộc thôi học, Học bổng khuyến khích học tập (theo Học kỳ Chính); chạy Xét tiền tốt nghiệp độc lập học kỳ theo ngưỡng động từng niên khóa; tổ chức Khóa luận tốt nghiệp (N:N) mở mặc định 02 đợt định kỳ hằng năm (Tháng 5 & Tháng 11 – độc lập học kỳ) và hỗ trợ mở rộng linh hoạt tối đa 12 đợt/năm (DotSo 1..12); chạy Xét công nhận tốt nghiệp 4 điều kiện theo đợt độc lập học kỳ đối chiếu động theo phiên bản CTK & Chứng chỉ từng niên khóa trình Ban Giám hiệu phê duyệt; cung cấp Dashboard BI thời gian thực.

## 4.2. Ngoài phạm vi dự án (Out-of-Scope)

- **Phân hệ Quản trị Nhân sự (HRM):** Không quản lý hồ sơ gốc, hợp đồng lao động, bậc lương hay bảo hiểm của cán bộ/giảng viên (do Phòng Nhân sự quản lý ngoài hệ thống và xuất Excel bàn giao). Danh mục CBNV trên cổng chỉ lưu hồ sơ tối thiểu để cấp tài khoản và do Phòng IT nạp (FR-IT-02).
- **Hệ thống E-Learning (LMS) và Tuyển sinh đầu vào:** Không bao gồm học trực tuyến video, nộp bài tập e-learning, thi trắc nghiệm trực tuyến hoặc xét tuyển đầu vào đại học.
- **Gạch nợ tự động qua cổng Webhook ngân hàng 24/7:** Phiên bản cơ sở không mở cổng Webhook IPN ngân hàng; mọi giao dịch VietQR phải qua Phòng Kế toán kiểm tra sao kê và bấm xác nhận đối soát (hướng phát triển mở rộng).
- **Tích hợp phần cứng ngoại vi & SMS trả phí:** Không tích hợp máy quét vân tay/thẻ từ điểm danh, USB Token ký số vật lý, và không gửi OTP qua SMS Brandname/Zalo ZNS (chỉ gửi OTP qua SMTP tới Email trường).

# 5. MỤC TIÊU NGHIỆP VỤ (BUSINESS OBJECTIVES)

## 5.1. Mục đích tổng quát (Business Purpose)

Số hóa đồng bộ và chuẩn hóa toàn bộ quy trình quản lý đào tạo tín chỉ giữa các Khoa, Phòng Đào tạo, Phòng Kế toán, Phòng CTSV và Ban Giám hiệu, đảm bảo dữ liệu nhất quán, minh bạch, có khả năng kiểm toán (Auditability) và tra cứu tức thời trên cả thiết bị di động lẫn máy tính.

## 5.2. Các mục tiêu nghiệp vụ cụ thể (Specific Business Objectives)

- **Mục tiêu 1 – Triệt tiêu 100% xung đột lịch và tình trạng vượt sĩ số lớp học phần:** Đảm bảo không xảy ra trường hợp một phòng học hoặc một giảng viên bị xếp trùng 2 lớp cùng thời điểm (Thứ, Tiết, Tuần) và không có lớp học phần nào bị đăng ký vượt quá sĩ số tối đa hay vượt sức chứa phòng học ngay cả khi hàng nghìn sinh viên truy cập đăng ký đồng thời.
- **Mục tiêu 2 – Đảm bảo chính xác 100% nghĩa vụ tài chính trước kỳ thi:** Mọi khoản thu học phí tín chỉ, BHYT bắt buộc và BHTN tự nguyện đều được đối soát khớp với Mã giao dịch ngân hàng duy nhất (UNIQUE); ngăn chặn triệt để việc gạch nợ nhầm hoặc xóa biên lai đã phát hành; tự động sàng lọc 100% sinh viên vắng học không phép quá 20% số tiết khi xét điều kiện dự thi cuối kỳ và gắn cờ Cần làm bản cam kết cho sinh viên còn nợ học phí.
- **Mục tiêu 3 – Bảo mật tuyệt đối quy trình chấm thi và kiểm soát sửa điểm:** Che giấu 100% thông tin cá nhân của thí sinh (MSSV, Họ tên) đối với giảng viên chấm thi cuối kỳ thông qua cơ chế dọc phách ngẫu nhiên theo túi bài thi; đảm bảo 100% thao tác chỉnh sửa điểm sau khi khóa sổ đều phải có tờ trình minh chứng, được Trưởng Phòng Đào tạo phê duyệt bất kiêm nhiệm và lưu vết bất biến vào bảng AUDIT_LOG.
- **Mục tiêu 4 – Tự động hóa 100% khâu rà soát điều kiện học vụ và tốt nghiệp động theo Niên khóa:** Chuẩn hóa bộ ngưỡng định lượng cho phép hệ thống tự động lọc danh sách Cảnh báo học vụ (áp trần 15 TC), Buộc thôi học, Học bổng, Xét tiền tốt nghiệp và Xét công nhận tốt nghiệp chính thức (4 điều kiện độc lập) theo đúng bộ ngưỡng cấu hình động trên phiên bản Chương trình khung & Danh mục chứng chỉ của từng Niên khóa sinh viên (mặc định: Tiền TN >= 80% TC, nợ <= 08 TC, CPA >= 2.00; Tốt nghiệp 100% TC, CPA >= 2.00, CTXH >= 10.0 ngày), loại bỏ hoàn toàn sai sót thủ công.

# 6. PHÂN TÍCH CÁC BÊN LIÊN QUAN (STAKEHOLDER ANALYSIS)

Hệ thống xác định 10 nhóm bên liên quan (Stakeholders / Actors) trực tiếp tham gia vận hành với quyền hạn và thiết bị thao tác cụ thể như sau:

| STT | Bên liên quan (Actor) | Mã Role | Thiết bị / Cổng | Vai trò và Trách nhiệm chính trong hệ thống |
| --- | --- | --- | --- | --- |
| **1** | **Sinh viên** | ROLE_SINHVIEN | Mobile / PC<br>(Web HTML/JS) | Đổi/quên mật khẩu (OTP Email trường); xem Khung thông báo PDF; xem hồ sơ cá nhân (chỉ đọc); đăng ký/hủy học phần tín chỉ (3 điều kiện); xem TKB, lịch thi, bảng điểm và gửi đơn phúc khảo; kê khai thẻ BHYT, tùy chọn đăng ký BHTN tự nguyện (CoDangKyBHTN), tạo mã VietQR và gửi ảnh biên lai; khai báo nội/ngoại trú, tự chấm ĐRL Cấp 1, nộp chứng chỉ quốc tế, đăng ký Khóa luận (mặc định 2 đợt T5/T11, mở rộng 1..12) và theo dõi tiến độ 4 điều kiện tốt nghiệp theo niên khóa. |
| **2** | **Giảng viên bộ môn** | ROLE_GIANGVIEN | Mobile / PC<br>(Web HTML/JS) | Đổi/quên mật khẩu (OTP); xem Khung thông báo PDF, TKB dạy và lịch coi thi; điểm danh chuyên cần trên lớp và khóa điểm danh buổi cuối; gửi phiếu Báo nghỉ – Dạy bù; nhập và khóa Điểm QT/GK; nhập và khóa điểm thi cuối kỳ theo Túi bài thi dọc phách (ẩn thông tin SV); lập tờ trình xin sửa điểm sau khóa sổ; hướng dẫn, duyệt điều kiện bảo vệ và chấm Khóa luận tốt nghiệp. |
| **3** | **Cố vấn học tập (CVHT)** | ROLE_CVHT | Mobile / PC<br>(Web HTML/JS) | Kế thừa quyền Giảng viên bộ môn; theo dõi tiến độ tích lũy tín chỉ, nợ môn, ngày CTXH và trạng thái Cảnh báo học vụ của các Lớp hành chính chủ nhiệm; rà soát, bấm Trả về sinh viên chấm lại hoặc bấm Duyệt cấp Lớp (Cấp 2) đối với Phiếu điểm rèn luyện. |
| **4** | **Giáo vụ Khoa / Bộ môn** | ROLE_GIAOVUKHOA | PC<br>(Admin MVC BFF) | Đăng thông báo PDF cấp Khoa (khóa cứng theo Mã khoa); cập nhật Đề cương môn học và tỷ trọng điểm (= 100%); phân công giảng viên thuộc Khoa đứng lớp; đề cử giảng viên coi/chấm thi & xác nhận bàn giao đề thi; tổ chức Khóa luận mở mặc định 02 đợt định kỳ hằng năm (Tháng 5 & Tháng 11 – độc lập học kỳ, mở rộng linh hoạt DotSo 1..12): gán đề tài, GVHD và lập hội đồng cho SV có cờ Đạt tiền tốt nghiệp. |
| **5** | **Chuyên viên P.Đào tạo** | ROLE_DAOTAO_CV | PC<br>(Admin MVC BFF) | Đăng TB PDF cấp Trường; quản lý hồ sơ gốc SV (6 trạng thái, kiểm tra mã SV VAL-17); đồng bộ GV từ Excel Nhân sự; gửi yêu cầu cấp tài khoản SV/GV mới (YEU_CAU_CAP_TK) sang Trung tâm CNTT; quản lý danh mục đào tạo nền (Khoa/Mã số khoa, Ngành/Ký hiệu bậc hệ, Lớp HC, Phòng học, Lịch lễ, CT Khung kèm 5 ngưỡng TN động theo niên khóa, Học kỳ, DM Chứng chỉ gắn niên khóa, phân công CVHT); mở LHP, cấu hình 2 đợt ĐKHP, xếp TKB, duyệt dạy bù; xét dự thi, lập phòng, dọc/ghép phách, công bố điểm & phúc khảo; hậu kiểm/cấp chứng chỉ; chạy xét học vụ/học bổng (kỳ Chính), chạy xét Tiền TN & Xét Tốt nghiệp 4 ĐK theo đợt độc lập học kỳ (đối chiếu động theo niên khóa), mở đợt Khóa luận (mặc định T5/T11, mở rộng 1..12); nạp Migration 6 bước Go-live. |
| **6** | **Trưởng P.Đào tạo** | ROLE_DAOTAO_TRUONG | PC<br>(Admin MVC BFF) | Phê duyệt bất kiêm nhiệm (Người duyệt khác Người lập): duyệt hủy lớp thiếu sĩ số / mở đặc thù / hủy sau chốt sổ; duyệt mở khóa sửa điểm sau khóa sổ (AUDIT_LOG); duyệt sửa tay trạng thái học vụ SV; quyết định áp dụng ngay danh sách Cảnh báo học vụ & Tiền tốt nghiệp; thẩm định trình BGH danh sách Tốt nghiệp, Chứng chỉ nội bộ, Học bổng, Buộc thôi học; nghiệm thu Migration Go-live (BR-25). |
| **7** | **Phòng Kế toán – Tài chính** | ROLE_KETOAN | PC<br>(Admin MVC BFF) | Cấu hình đơn giá tín chỉ (kèm hệ số loại môn, hệ số đăng ký), mức thu BHYT bắt buộc, mức thu BHTN tự nguyện (PhiBHTN_TuNguyen – chỉ cộng khi SV tích đăng ký) và định mức thù lao tiết thực dạy/ca coi thi; đối soát sao kê VietQR trong 24h LV hành chính, nhập Mã GD ngân hàng UNIQUE gạch nợ & xuất Biên lai PDF (hoặc Từ chối / Thanh toán 1 phần); xử lý Phiếu hoàn phí/Khấu trừ; xuất quyết toán thù lao GV; nạp số dư đầu kỳ Go-live. |
| **8** | **Phòng CTSV** | ROLE_CTSV | PC<br>(Admin MVC BFF) | Khởi tạo điểm sàn 70đ đầu kỳ, cấu hình hạn Cư trú & 3 cấp ĐRL; nạp kết quả SHCD, Khám SK & kiểm tra khai báo cư trú (-10/-5/-10đ); tạo hoạt động phong trào & cộng điểm M3 (trần 20đ) / cộng dồn ngày CTXH; duyệt ảnh thẻ BHYT & miễn giảm chính sách; chốt ĐRL Cấp 3 (6 mức xếp loại); nạp số dư CTXH & ĐRL lịch sử Go-live. |
| **9** | **Ban Giám hiệu** | ROLE_BANGIAMHIEU | PC / Tablet<br>(Admin MVC BFF) | Theo dõi Dashboard BI thống kê điều hành toàn trường thời gian thực; xem tờ trình đã qua thẩm định của Trưởng P.ĐT và bấm Phê duyệt ban hành Quyết định cấp Trường (Công nhận tốt nghiệp -> Đã tốt nghiệp đóng băng hồ sơ, Cấp chứng chỉ nội bộ, Học bổng, Buộc thôi học -> Thôi học). |
| **10** | **Quản trị viên IT** | ROLE_ADMIN_IT | PC<br>(Admin MVC BFF) | Tiếp nhận yêu cầu cấp TK từ P.ĐT (YEU_CAU_CAP_TK) & khởi tạo tài khoản hàng loạt tân SV, GV mới; nạp Danh mục CBNV & quản trị RBAC động 4 bảng hỗ trợ kiêm nhiệm; quản lý 2 trạng thái TK; khóa công cụ Migration sau Go-live; giám sát AUDIT_LOG (chỉ đọc) & vận hành sao lưu/phục hồi CSDL. |

# 7. YÊU CẦU CHỨC NĂNG CHI TIẾT (FUNCTIONAL REQUIREMENTS)

## 7.1. Mô-đun Dùng chung: Đăng nhập, Đổi mật khẩu, OTP Email trường & Khung thông báo PDF

**FR-COMMON-01 (Giới hạn quyền quản lý tài khoản):** Toàn bộ 10 tác nhân đều do Quản trị viên IT cấp sẵn tài khoản (không mở đăng ký tự do). Người dùng chỉ được thực hiện Đổi mật khẩu hoặc Yêu cầu cấp lại mật khẩu khi quên; tuyệt đối không được tự sửa Tên đăng nhập, Email trường hoặc Nhóm quyền (Role). Trạng thái tài khoản gồm 2 giá trị: Đang hoạt động và Đã vô hiệu hóa.

**FR-COMMON-02 (Đổi mật khẩu & Khôi phục mật khẩu bằng OTP qua Email trường):** Khi đổi mật khẩu, máy chủ kiểm tra khớp mật khẩu hiện tại (đối chiếu mã băm BCrypt), mật khẩu mới tối thiểu 8 ký tự (gồm chữ hoa, chữ thường, chữ số) và khác mật khẩu cũ. Khi quên mật khẩu, người dùng nhập Tên đăng nhập và Email trường; nếu khớp tài khoản đang hoạt động, hệ thống tự động sinh mã OTP 6 chữ số (lưu băm, hiệu lực đúng 10 phút, tối đa nhập sai 5 lần) gửi qua SMTP tới Email trường để đặt lại mật khẩu tức thời. Sinh viên đang bị Khóa cổng do quá hạn học phí vẫn đăng nhập được nhưng chỉ truy cập được màn hình Tài chính (BR-23).

**FR-COMMON-03 (Khung thông báo 2 cấp liên kết tệp PDF):** Chuyên viên Phòng Đào tạo đăng thông báo cấp Trường; Giáo vụ Khoa đăng thông báo cấp Khoa (khóa cứng theo Mã khoa của người đăng). Bắt buộc nhập Tiêu đề (<= 250 ký tự) và tải tệp .pdf (<= 10MB, kiểm tra chữ ký định dạng %PDF-), tùy chọn Ghim tin và trạng thái Hiển thị / Đã ẩn (cấm xóa cứng). Trên cổng Sinh viên, Giảng viên và CVHT, Khung thông báo gồm 2 tab (Phòng Đào tạo / Khoa); khi nhấp vào Tiêu đề sẽ mở trực tiếp tệp .pdf ở tab mới.

## 7.2. Yêu cầu chức năng Phân hệ Sinh viên (ROLE_SINHVIEN – Điện thoại / Máy tính)

**FR-SV-01 – Hồ sơ cá nhân Sinh viên (Read-only 100%, 6 trạng thái học vụ):** Hiển thị thông tin lý lịch (MSSV, Email trường, Họ tên, Ngày sinh, Độ tuổi tính động = Năm hiện tại − Năm sinh, Giới tính, Số CCCD, Ảnh thẻ, SĐT, Trạng thái học vụ gồm 6 giá trị: Đang học, Cảnh báo học vụ, Bảo lưu, Thôi học, Đủ điều kiện tốt nghiệp, Đã tốt nghiệp; Nơi sinh, Dân tộc, Tôn giáo, Quốc tịch, Địa chỉ thường trú/tạm trú) và thông tin khóa học (Mã lớp hành chính, Niên khóa, Tên ngành, Tên khoa, Bậc/Hệ đào tạo) ở chế độ chỉ đọc 100% (Read-only). Nếu cần chỉnh sửa thông tin gốc, sinh viên liên hệ Phòng Đào tạo.

**FR-SV-02 – Tra cứu Chương trình khung & Đăng ký học phần tín chỉ (3 ĐK & RowVersion):** Tra cứu Chương trình khung theo đúng phiên bản gắn với Niên khóa của sinh viên (BR-24); đăng ký/hủy học phần tín chỉ trong khung giờ Đợt đăng ký chính thức hoặc Đợt điều chỉnh bổ sung (chỉ SV Đang học / Cảnh báo học vụ). Tự động gắn cờ Học mới (chưa có điểm), Học lại (điểm cao nhất là F < 4.0) hoặc Học cải thiện (đã đạt D/C từ 4.0–6.9; chặn cải thiện B/A >= 7.0). Máy chủ kiểm tra tuần tự đúng 3 điều kiện (KHÔNG kiểm tra môn tiên quyết): (1) Còn chỗ trống (SiSoHienTai < SiSoToiDa); (2) Không trùng lịch TKB tuần & không trùng môn trong kỳ; (3) Không vượt trần tín chỉ (30 TC bình thường / 15 TC Cảnh báo học vụ). Lưu trong Database Transaction kèm khóa lạc quan RowVersion; hủy trong hạn chuyển Đã hủy đăng ký (không xóa cứng), giảm sĩ số và trừ học phí tạm tính.

**FR-SV-03 – Thời khóa biểu, Lịch thi, Kết quả học tập & Theo dõi Phúc khảo:** Xem Thời khóa biểu tuần (chính khóa & dạy bù); xem Lịch thi cuối kỳ (Ngày/Ca/Phòng thi, SBD, trạng thái Đủ ĐK dự thi / Cấm thi kèm lý do, cờ Cần làm bản cam kết nếu còn nợ học phí); xem Bảng điểm (QT/GK hiện ngay sau khi GV khóa; CK/TK hiện sau ghép phách công bố); gửi Đơn phúc khảo trong 7 ngày từ ngày công bố (tối đa 01 đơn/môn) và theo dõi trạng thái xử lý (Chờ chấm phúc khảo / Hoàn tất – Giữ nguyên điểm / Hoàn tất – Đã điều chỉnh điểm).

**FR-SV-04 – Tài chính, BHYT & Thanh toán VietQR (Đối soát 24h LV & Khóa cổng):** Xem bảng kê công nợ học kỳ (TongPhaiThu = Học phí TC + Phí BHYT bắt buộc + Phí BHTN tự nguyện [nếu đăng ký] − Tiền miễn giảm − Số dư khấu trừ kỳ trước; ConNo = TongPhaiThu − Đã thanh toán) kèm Ngày hạn chót đóng học phí; trong đó Bảo hiểm tai nạn (BHTN) là khoản thu tự nguyện (CoDangKyBHTN mặc định 0 = 0đ), sinh viên được tùy chọn bật/tắt đăng ký khi công nợ ở trạng thái Chờ thanh toán và chưa gửi biên lai Chờ đối soát; kê khai Mã số BHXH & tải ảnh thẻ BHYT địa phương; bấm Tạo mã VietQR động EMVCo, gửi xác nhận chuyển khoản kèm ảnh biên lai (.jpg/.png <= 5MB) vào Chờ đối soát (chưa giảm nợ) và tải Biên lai điện tử PDF (BM-FIN-01) sau khi Kế toán gạch nợ. Múi giờ chuẩn UTC+07:00: SV gửi <= 23:59:59 Ngày hạn chót là thanh toán đúng hạn, không bị khóa cổng trong lúc chờ Kế toán đối soát trong 24 giờ làm việc hành chính (trừ T7, CN, ngày Lễ). Hạn chót học kỳ chính >= Ngày chốt sổ + 14 ngày (dùng chung Đợt 1 & Đợt 2), kỳ Hè >= + 05 ngày. Đúng 00:00:00 ngày kế tiếp sau hạn chót (hoặc ngay lập tức nếu Kế toán Từ chối đối soát sau 00:00:00), bật cờ Khóa cổng quá hạn học phí cho SV (Đang học, Cảnh báo, Bảo lưu, Thôi học) còn nợ chưa nộp đúng hạn (chỉ vào được Tài chính & Đăng xuất; SV Đã tốt nghiệp hồ sơ đóng băng ConNo=0đ chỉ đọc lịch sử). Công nợ không gây Cấm thi: SV còn nợ vẫn thi và làm bản cam kết giấy tại phòng thi; bài thi vẫn dọc/ghép phách bình thường nhưng SV bị khóa cổng không xem được điểm và không ĐKHP kỳ kế tiếp cho đến khi đóng đủ (BR-23).

**FR-SV-05 – CTSV, Khung 5 tiêu chí ĐRL, Chứng chỉ & Theo dõi 4 ĐK Tốt nghiệp theo Niên khóa:** Xem Điểm sàn ĐRL đầu kỳ (70đ), kết quả SHCD & Khám SK; khai báo nội/ngoại trú kèm ảnh VNeID; theo dõi hoạt động & Tổng ngày CTXH; tự chấm ĐRL Cấp 1 theo 5 tiêu chí (M1 Học tập 0–20đ độc lập GPA; M2 Nội quy 0–25đ trừ trực tiếp -10đ SHCD, -5đ Khám SK, -10đ Cư trú, không tự trừ vì đóng trễ HP/BHYT; M3 Hoạt động 0–20đ cộng từ sự kiện CTSV; M4 Công dân 0–25đ; M5 Cán bộ/Thành tích 0–10đ; quá hạn C1 tự kết chuyển 70 - M2 + M3 giới hạn 0–100); nộp minh chứng chứng chỉ quốc tế; đăng ký/theo dõi Khóa luận (mặc định 02 đợt T5 & T11, mở rộng linh hoạt 1..12 đợt/năm) và theo dõi tiến độ Xét tiền tốt nghiệp & 4 điều kiện công nhận tốt nghiệp theo đúng bộ ngưỡng động của Niên khóa mình.

## 7.3. Yêu cầu chức năng Phân hệ Giảng viên bộ môn (ROLE_GIANGVIEN – Điện thoại / Máy tính)

**FR-GV-01 – Lịch dạy, Lịch coi thi & Báo nghỉ – Dạy bù:** Xem TKB dạy và lịch coi thi được phân công; xuất danh sách lớp Excel; lập phiếu Báo nghỉ – Dạy bù (Lớp, Buổi nghỉ, Lý do, Ngày/Tiết/Số tiết/Phòng đề xuất). Máy chủ kiểm tra tức thời phòng trống và giảng viên không trùng lịch dạy/coi thi khác, lưu Chờ duyệt dạy bù chuyển Phòng Đào tạo duyệt.

**FR-GV-02 – Điểm danh chuyên cần & Quy đổi đi trễ:** Điểm danh từng buổi trên Mobile/PC (mặc định Có mặt, đổi sang Vắng không phép, Vắng có phép, Đi trễ); quy đổi 02 đi trễ trong cùng môn = 01 buổi vắng không phép (01 lần lẻ không cộng tiết vắng); tính Tỷ lệ vắng = (Tổng tiết vắng KP / Tổng tiết môn) × 100% (tô đỏ cảnh báo > 20%) và bấm Khóa điểm danh buổi học cuối.

**FR-GV-03 – Nhập/Khóa Điểm QT-GK, Chấm túi phách ẩn danh, Làm tròn điểm & Tờ trình sửa điểm:** Nhập & Khóa Điểm QT, GK trước kỳ thi (hiển thị ngay cho SV); mở Túi bài thi dọc phách được giao chấm (ẩn tuyệt đối MSSV/Họ tên – chỉ hiện STT, Số phách, Điểm 0.0–10.0, Ghi chú) và Khóa điểm túi phách (yêu cầu 100% số phách hợp lệ); lập Tờ trình sửa điểm sau khóa sổ kèm ảnh bài thi (<= 5MB/tệp, tối đa 5 tệp). Khi ghép phách tính DiemTK = ((QT×%QT)+(GK×%GK)+(CK×%CK))/100, làm tròn 1 chữ số thập phân khi chữ số thập phân thứ hai >= 5 (4.95->5.0; 4.84->4.8; 4.8/4.9 giữ nguyên). Quy đổi 5 bậc cố định: 8.5–10.0: A (4.0); 7.0–8.4: B (3.0); 5.5–6.9: C (2.0); 4.0–5.4: D (1.0); <4.0 / Cấm thi / Vắng thi: F (0.0). GPA học kỳ tính theo các môn học trong kỳ (học bổng chỉ tính lần 1); CPA toàn khóa luôn lấy điểm cao nhất của cùng 1 môn; tín chỉ đăng ký/học phí/tích lũy lưu độc lập (BR-05, BR-14).

**FR-GV-04 – Hướng dẫn & Chấm Khóa luận tốt nghiệp (Độc lập học kỳ):** Giảng viên hướng dẫn theo dõi sinh viên làm Khóa luận trong từng đợt tổ chức (mặc định Tháng 5 & Tháng 11, mở rộng linh hoạt DotSo 1..12 – độc lập học kỳ), nhập nhận xét tiến độ và tích Cho phép bảo vệ (Đồng ý -> Đủ ĐK bảo vệ; Không đồng ý -> Không được bảo vệ, tự động gán 0.0 / F, chặn nhập điểm hội đồng và SV được đăng ký lại ở đợt kế tiếp theo quan hệ N:N). Với SV Đủ ĐK bảo vệ, tính Điểm tổng kết Khóa luận hệ 10 theo tỷ trọng 3 đầu điểm (= 100%) và làm tròn theo BR-14, lưu trực tiếp DiemTongKetKL, DiemChu, DiemHe4 trên hồ sơ đăng ký Khóa luận; sau khi P.ĐT khóa sổ điểm bảo vệ sẽ tự động đồng bộ tính lại Tín chỉ tích lũy và CPA toàn khóa (độc lập học kỳ) phục vụ chạy Xét tốt nghiệp.

## 7.4. Yêu cầu chức năng Phân hệ Cố vấn học tập (ROLE_CVHT – Điện thoại / Máy tính)

**FR-CVHT-01 – Theo dõi tiến độ học tập & Cảnh báo học vụ lớp chủ nhiệm:** Tra cứu danh sách sinh viên thuộc đúng các Lớp hành chính chủ nhiệm cùng chỉ số: Tín chỉ tích lũy, CPA, Số môn nợ, Tổng ngày CTXH, Trạng thái học vụ và kết quả đăng ký môn trong kỳ.

**FR-CVHT-02 – Rà soát, trả về và duyệt Điểm rèn luyện Cấp 2:** Mở danh sách phiếu ĐRL Chờ CVHT duyệt, đối chiếu 5 tiêu chí, điều chỉnh nếu lệch minh chứng và chọn Trả về sinh viên chấm lại (về Sinh viên đang chấm kèm lý do) hoặc Duyệt cấp Lớp (chuyển Chờ CTSV chốt, khóa quyền sửa SV/CVHT).

## 7.5. Yêu cầu chức năng Phân hệ Giáo vụ Khoa / Bộ môn (ROLE_GIAOVUKHOA – PC)

**FR-KHOA-01 – Quản lý Đề cương, Phân công giảng dạy, Đề cử coi/chấm thi & Bàn giao đề thi:** Thiết lập tỷ trọng điểm Đề cương môn học (tổng = 100%) & tải Đề cương PDF; phân công giảng viên thuộc Khoa (Đang giảng dạy) đứng lớp học phần (kiểm tra không trùng lịch toàn trường); lập danh sách đề cử giảng viên Khoa coi thi/chấm thi cuối kỳ/chấm phúc khảo gửi P.ĐT; tích xác nhận bàn giao đề thi cuối kỳ.

**FR-KHOA-02 – Quản lý Khóa luận tốt nghiệp (mặc định Tháng 5 & Tháng 11, mở rộng linh hoạt 1..12 đợt/năm):** Vận hành mặc định 02 đợt Khóa luận định kỳ hằng năm (Tháng 5 & Tháng 11 – độc lập Học kỳ) và hỗ trợ mở đợt bổ sung linh hoạt (DotSo 1..12): tiếp nhận danh sách sinh viên thuộc Khoa có cờ Đạt tiền tốt nghiệp từ Phòng Đào tạo để gán Tên đề tài Khóa luận, phân công Giảng viên hướng dẫn, Giảng viên phản biện và lập Hội đồng chấm Khóa luận (chặn gán đề tài nếu sinh viên chưa có cờ Đạt tiền tốt nghiệp).

## 7.6. Yêu cầu chức năng Phân hệ Chuyên viên Phòng Đào tạo (ROLE_DAOTAO_CV – PC)

**FR-PDT-01 – Quản lý Hồ sơ SV (VAL-17), Đồng bộ GV & Mở lớp / Cấu hình 2 đợt ĐKHP:** Thêm, sửa, Import Excel hồ sơ gốc Sinh viên (6 trạng thái; kiểm tra không trùng MSSV, Email trường, CCCD 12 số, tồn tại MaLopHC/MaNganh và kiểm tra quy chuẩn cấu trúc mã SV theo Bậc/Hệ + Mã số Khoa + 2 số cuối Niên khóa khi tạo mới/import, VD: DH523xxxxx – miễn trừ khi chuyển lớp bảo lưu/chuyển ngành để giữ nguyên MSSV; xuất BaoCaoDongLoi.xlsx theo Partial Commit). Đồng bộ danh mục Giảng viên cơ bản từ Excel Nhân sự. Sau khi thêm mới hoặc Import Excel (.xlsx) hồ sơ tân sinh viên / đồng bộ danh mục giảng viên mới, hệ thống khởi tạo bản ghi ở trạng thái Chưa cấp TK và cho phép Chuyên viên P.ĐT bấm Gửi yêu cầu cấp tài khoản (TO_TRINH_PHE_DUYET với LoaiToTrinh = 'YEU_CAU_CAP_TK') chuyển sang hàng đợi của Trung tâm CNTT. Mở Lớp học phần dự kiến, xếp Phòng/TKB (kiểm tra Sức chứa >= Sĩ số tối đa, không trùng lịch); cấu hình Đợt ĐK chính thức & Đợt điều chỉnh bổ sung (cho phép tăng sĩ số tối đa <= Sức chứa phòng trong Đợt 2); duyệt Báo nghỉ – Dạy bù và Chốt sổ đăng ký học kỳ. Mọi thao tác sửa tay Trạng thái học vụ SV (gồm Bảo lưu) chỉ tạo Yêu cầu kèm Số QĐ nhập tay & lý do gửi Trưởng P.ĐT duyệt bất kiêm nhiệm (dừng ở TP.ĐT, mọi bước ghi AUDIT_LOG).

**FR-PDT-02 – Xét dự thi, Lập phòng thi, Dọc phách, Giao túi chấm & Phúc khảo:** Chạy Xét điều kiện dự thi sau khi khóa điểm danh cuối (chỉ Cấm thi khi vắng KP > 20%; nợ HP không cấm thi mà gắn cờ Cần làm bản cam kết trên BM-EXAM-01); chia phòng thi, phân công coi thi từ danh sách Khoa đề cử; đóng Túi bài thi, dọc phách sinh Số phách ẩn danh UNIQUE và giao GV chấm; ghép phách & công bố điểm khi 100% túi đã khóa; xử lý đơn phúc khảo (tra Số phách rút bài giao Khoa chấm, cập nhật giữ nguyên hoặc lập tờ trình trình TP.ĐT).

**FR-PDT-03 – Quản lý Chứng chỉ, Mở Đợt Khóa luận linh hoạt & Chạy tự động 4 tiến trình Xét (Ngưỡng động theo Niên khóa):** Hậu kiểm chứng chỉ quốc tế (Hợp lệ / Từ chối), lập sổ cấp chứng chỉ nội bộ (Đã cấp phát), quản lý các đợt Khóa luận mở mặc định 02 đợt/năm (Tháng 5 & Tháng 11 – độc lập học kỳ) và mở rộng linh hoạt tối đa 12 đợt/năm (DotSo 1..12) và chạy tự động 4 tiến trình xét sau:

- **1. Cảnh báo học vụ & Buộc thôi học (chỉ chạy Học kỳ Chính):** Cảnh báo (trần 15 TC kỳ tới) khi GPA < 1.00 (kỳ 1 < 0.80) HOẶC CPA dưới ngưỡng năm học (năm 1 < 1.20; năm 2 < 1.40; năm 3 < 1.60; năm 4+ < 1.80); tự gỡ về Đang học khi kỳ chính sau GPA >= 2.00 và CPA vượt ngưỡng. Buộc thôi học khi cảnh báo 02 kỳ chính liên tiếp, HOẶC > 03 lần toàn khóa, HOẶC hết thời gian đào tạo tối đa.
- **2. Xét Học bổng khuyến khích học tập (chỉ chạy Học kỳ Chính):** Đăng ký học mới >= 15 TC trong kỳ, không môn < C (chỉ tính điểm lần 1), không kỷ luật và so sánh ngưỡng điểm số ĐRL (Xuất sắc: GPA >= 3.60 & ĐRL >= 90; Giỏi: >= 3.20 & >= 80; Khá: >= 2.50 & >= 70).
- **3. Xét Tiền tốt nghiệp (độc lập học kỳ – chạy trước các đợt Luận văn định kỳ Tháng 5 & Tháng 11 hoặc đợt bổ sung DotSo 1..12):** Đọc động toàn bộ ngưỡng từ phiên bản Chương trình khung (MaCTK) gắn với Niên khóa của từng sinh viên (không gán cứng): (1) Tín chỉ tích lũy >= TyLeTinChiTienTN% × TongTinChiChuan (mặc định 80%) VÀ số tín chỉ nợ <= SoTinChiNoToiDaTienTN (mặc định 08 TC); (2) CPA >= CPA_ToiThieuTienTN (mặc định 2.00); (3) Không nợ môn tiên quyết của Khóa luận.
- **4. Xét Công nhận tốt nghiệp chính thức 4 điều kiện (độc lập học kỳ – chạy theo Đợt xét tốt nghiệp trong năm):** Đọc động toàn bộ ngưỡng từ phiên bản Chương trình khung & Danh mục chứng chỉ theo Niên khóa của từng sinh viên và lưu ảnh chụp ngưỡng áp dụng (NguongApDungJSON): (1) Tín chỉ tích lũy >= 100% TongTinChiChuan của MaCTK; (2) Hoàn thành 100% học phần bắt buộc (kể cả Khóa luận đã khóa điểm bảo vệ hoặc môn thay thế tốt nghiệp, không nợ môn) VÀ CPA >= CPA_ToiThieuTN của MaCTK (mặc định 2.00); (3) Tổng ngày CTXH >= SoNgayCTXH_ToiThieu của MaCTK (mặc định 10.0 ngày); (4) Đủ 100% chứng chỉ bắt buộc khớp (Ngành, Niên khóa áp dụng) ở trạng thái Hợp lệ hoặc Đã cấp phát.

**FR-PDT-04 – Quản lý 8 Danh mục Đào tạo nền (Cấu hình động ngưỡng TN theo Niên khóa) & Phân công CVHT:** Thêm, sửa, ngừng áp dụng (xóa mềm BR-22) 8 danh mục nền: (1) Khoa (Mã khoa, Mã số Khoa 1 chữ số UNIQUE phục vụ quy chuẩn MSSV, Tên khoa); (2) Ngành (Mã ngành, Tên ngành, Mã khoa, Bậc/Hệ, Ký hiệu Bậc/Hệ DH/CD/LT, Thời gian đào tạo tối đa); (3) Lớp hành chính (Mã lớp, Niên khóa, Mã ngành, CVHT chủ nhiệm – đổi CVHT lưu ngày hiệu lực, ghi Audit Log và tự chuyển phiếu ĐRL Chờ CVHT duyệt); (4) Phòng học (Mã phòng, Tên phòng, Sức chứa tối đa, Loại phòng); (5) Lịch nghỉ Lễ hằng năm (căn cứ trừ ngày lễ khi đếm 24h LV hành chính của Kế toán); (6) Chương trình khung theo phiên bản Niên khóa (Mã CTK, Mã ngành, Niên khóa áp dụng, Tổng tín chỉ chuẩn, 05 tham số ngưỡng Tiền TN & Tốt nghiệp động theo khóa gồm TyLeTinChiTienTN, SoTinChiNoToiDaTienTN, CPA_ToiThieuTienTN, CPA_ToiThieuTN, SoNgayCTXH_ToiThieu, và danh sách môn Bắt buộc/Tự chọn/Tiên quyết KL/Thay thế TN – chặn sửa phiên bản đang có SV học, chỉ nhân bản tạo bản mới cho khóa mới theo BR-24); (7) Năm học – Học kỳ (Loại kỳ Chính/Hè, Ngày BD–KT, Ngày chốt sổ ĐK, Ngày hạn chót HP – sửa hạn HP sau chốt sổ bắt buộc ghi Audit Log); (8) Danh mục chứng chỉ chuẩn đầu ra gắn (Mã ngành, Niên khóa áp dụng, Tên chứng chỉ, Loại QT/Nội bộ, Điều kiện đạt, Bắt buộc).

**FR-PDT-05 – Chuyển đổi và Nạp dữ liệu lịch sử 6 bước trước Go-live (BR-25):** Cung cấp công cụ Import Excel chạy 01 lần trong giai đoạn Cut-over trước Go-live cho các khóa đang học (năm 2, 3, 4) theo đúng trình tự 6 bước khóa ngoại: (B1) Danh mục nền & toàn bộ phiên bản CT Khung kèm ngưỡng TN của các khóa đang học; (B2) Hồ sơ SV đang học kèm MaCTK, SoLanCanhBaoLuyKe, CoCanhBaoKyTruoc (<= 5.000 dòng/lần); (B3) Điểm tổng kết lịch sử các môn đã học (<= 20.000 dòng/lần, tự động chạy Recalculate GPA/CPA & Tín chỉ tích lũy đối soát khớp 100% phần mềm cũ); (B4) Số dư Ngày CTXH & Lịch sử ĐRL do CTSV nạp; (B5) Chứng chỉ chuẩn đầu ra đã đạt; (B6) Số dư công nợ/khấu trừ kỳ trước do Kế toán nạp. Sau khi 3 đơn vị ký biên bản nghiệm thu khớp 100%, Quản trị viên IT bấm khóa công cụ Migration (ghi AUDIT_LOG).

## 7.7. Yêu cầu chức năng Phân hệ Trưởng Phòng Đào tạo (ROLE_DAOTAO_TRUONG – PC)

**FR-TPDT-01 – Phê duyệt Mở/Hủy lớp thiếu sĩ số & Hủy sau chốt sổ:** Phê duyệt bất kiêm nhiệm (Người duyệt khác Người lập): duyệt hủy lớp thiếu sĩ số trước chốt sổ (giải phóng phòng/lịch GV, mở Đợt 2) hoặc duyệt mở đặc thù kèm lý do; nếu duyệt hủy bất khả kháng sau chốt sổ thì tự động sinh Phiếu hoàn phí / Khấu trừ chuyển Phòng Kế toán.

**FR-TPDT-02 – Phê duyệt Mở khóa sửa điểm (AUDIT_LOG), Đổi trạng thái SV & Thẩm định danh sách:** Kiểm tra tờ trình & ảnh bài thi minh chứng xin sửa điểm: khi Chấp thuận sửa điểm (bất kiêm nhiệm), thực thi Transaction cập nhật điểm mới, tính lại Điểm TK/GPA/CPA, cập nhật đơn phúc khảo (nếu có) và ghi bất biến vào AUDIT_LOG. Thẩm định đạt danh sách Cảnh báo học vụ và Tiền tốt nghiệp áp dụng hiệu lực ngay; thẩm định đạt danh sách Tốt nghiệp (chuyển SV sang Đủ điều kiện tốt nghiệp), Chứng chỉ nội bộ, Học bổng và Buộc thôi học thì chuyển Chờ Ban Giám hiệu phê duyệt. Phê duyệt/từ chối Yêu cầu sửa tay Trạng thái học vụ do CV.PĐT lập (dừng ở TP.ĐT, không chuyển BGH).

## 7.8. Yêu cầu chức năng Phân hệ Phòng Kế toán, Phòng CTSV, Ban Giám hiệu & Phòng IT

**FR-KT-01 (Phòng Kế toán – Biểu phí, Đối soát VietQR 24h LV, Hoàn phí & Quyết toán thù lao):** Cấu hình Đơn giá tín chỉ (kèm hệ số loại môn/hệ số đăng ký), mức thu BHYT bắt buộc, mức thu BHTN tự nguyện (PhiBHTN_TuNguyen – chỉ cộng vào công nợ khi SV tích đăng ký) và định mức thù lao tiết thực dạy/ca coi thi theo 5 học vị (lưu cứng theo kỳ khi chốt sổ – BR-09). Xử lý Hàng đợi Đối soát VietQR trong 24 giờ làm việc hành chính (trừ T7, CN, Lễ – quá hạn gắn nhãn Quá hạn đối soát đẩy lên đầu hàng đợi): nhập Mã GD ngân hàng UNIQUE bấm Xác nhận thu / Gạch nợ (xuất BM-FIN-01.pdf), hoặc Thanh toán một phần, hoặc Từ chối xác nhận. Xử lý Phiếu hoàn phí/Khấu trừ kỳ sau và xuất bảng quyết toán thù lao GV ra Excel.

**FR-CTSV-01 (Phòng CTSV – Điểm sàn 70đ, SHCD, Cư trú, CTXH, BHYT & Chốt ĐRL Cấp 3):** Khởi tạo Điểm sàn 70đ đầu kỳ; cấu hình thời hạn mở/đóng Đợt khai báo cư trú và 3 cấp ĐRL (C1–C2–C3); nạp kết quả SHCD, Khám SK & kiểm tra cư trú (-10/-5/-10đ vào M2); tạo hoạt động phong trào & nạp DS SV hoàn thành (chống trùng PK(MaHoatDong, MaSV), cộng M3 tối đa 20đ với 3–5đ/HĐ và cộng dồn 0.5–2.0 ngày CTXH); duyệt ảnh thẻ BHYT địa phương (bật Miễn thu BHYT) & miễn giảm chính sách; chốt ĐRL Cấp 3 kèm xếp loại 6 mức (90–100 Xuất sắc; 80–89 Tốt; 65–79 Khá; 50–64 TB; 35–49 Yếu; <35 Kém).

**FR-BGH-01 (Ban Giám hiệu – Dashboard BI & Phê duyệt Quyết định cấp Trường):** Theo dõi Dashboard BI thống kê điều hành toàn trường thời gian thực (chỉ tính doanh thu đã đối soát và điểm đã khóa sổ) và phê duyệt ban hành Quyết định cấp Trường cho 4 danh sách đã qua TP.ĐT thẩm định (Công nhận tốt nghiệp -> Đã tốt nghiệp đóng băng hồ sơ vĩnh viễn; Cấp chứng chỉ nội bộ; Học bổng; Buộc thôi học -> Thôi học).

**FR-IT-01 (Quản trị viên IT – Cấp TK hàng loạt, RBAC, Audit Log & Sao lưu):** Tiếp nhận danh sách yêu cầu cấp tài khoản SV/GV từ Phòng Đào tạo (YEU_CAU_CAP_TK) và tự động tổng hợp các hồ sơ mới chưa kích hoạt để chạy Khởi tạo tài khoản hàng loạt (sinh mật khẩu mặc định băm BCrypt, đặt CoDoiMK = 0, gán Role tương ứng, kích hoạt Đang hoạt động và ghi AUDIT_LOG); quản trị RBAC động 4 bảng; quản lý 2 trạng thái tài khoản (Đang hoạt động / Đã vô hiệu hóa); khóa công cụ Migration sau nghiệm thu; tra cứu AUDIT_LOG (chỉ đọc) và vận hành sao lưu/phục hồi CSDL.

**FR-IT-02 (Quản trị viên IT – Nạp Danh mục CBNV & cấp tài khoản nhân viên phòng ban):** Chỉ Phòng IT được nạp (tay hoặc Excel <= 1.000 dòng) Danh mục CBNV không thuộc SV/GV (MaCBNV, HoTen, EmailTruong UNIQUE, PhongBan, ChucDanh, Role thuộc 7 Role nhân viên, MaKhoa bắt buộc với GVK, TrangThaiCongTac: Đang công tác / Đã nghỉ). Đổi Role hoặc Email bắt buộc ghi AUDIT_LOG; CBNV chuyển Đã nghỉ tự động vô hiệu hóa tài khoản. Phòng IT không có quyền sửa điểm, hồ sơ học vụ hay công nợ.

## 7.9. Bảng tổng hợp vòng đời trạng thái của 15 thực thể nghiệp vụ cốt lõi

| Thực thể nghiệp vụ | Tập giá trị trạng thái chuẩn | Quy tắc khóa và chuyển đổi trạng thái |
| --- | --- | --- |
| **1. Tài khoản người dùng** | Đang hoạt động, Đã vô hiệu hóa | Không khóa tạm 15p; quên MK khôi phục duy nhất bằng OTP 6 số qua Email trường (10p). |
| **2. Thông báo PDF** | Hiển thị, Đã ẩn | Không xóa cứng; gắn cứng Cấp Trường hoặc Cấp Khoa theo người đăng; bắt buộc tệp .pdf <= 10MB. |
| **3. Danh mục Giảng viên** | Đang giảng dạy, Ngừng giảng dạy | Đồng bộ từ Excel Nhân sự; Ngừng giảng dạy không gán lớp mới nhưng giữ lịch sử. |
| **4. Đợt đăng ký tín chỉ** | Chưa mở, Mở ĐK chính thức, Mở điều chỉnh bổ sung, Đã khóa sổ đăng ký | Mở Đợt điều chỉnh sau khi duyệt hủy lớp thiếu sĩ số; Khóa sổ phát sinh công nợ. |
| **5. Lớp học phần** | Dự kiến, Mở đăng ký, Chờ duyệt hủy, Đã chốt lớp, Đang học, Chờ điểm thi, Đã khóa điểm, Đã hủy | Chuyển Đã hủy do Trưởng P.ĐT duyệt BKN; chuyển Đã khóa điểm sau khi khóa hết túi phách và ghép phách (xem Mục 7.10). |
| **6. Kết quả đăng ký môn** | Đã đăng ký, Đã hủy đăng ký, Hủy do lớp bị hủy | Tự gắn cờ Học mới / Học lại / Học cải thiện; hủy trong hạn xóa mềm (BR-22). |
| **7. Phiếu Báo nghỉ – Dạy bù** | Chờ duyệt dạy bù, Đã duyệt dạy bù, Từ chối | Chỉ cập nhật TKB sinh viên & tính tiết thực dạy sau khi P.ĐT duyệt phòng trống. |
| **8. Giao dịch VietQR** | Khởi tạo mã QR, Chờ đối soát, Đã xác nhận, Từ chối đối soát | SV tải biên lai -> Chờ đối soát; Kế toán đối chiếu sao kê xử lý trong 24h LV hành chính (BR-23). |
| **9. Công nợ & Phiếu hoàn phí** | Công nợ (5): Tạm tính, Chờ thanh toán, Thanh toán một phần, Đã thanh toán đủ, Có số dư chờ hoàn.<br>Hoàn phí (3): Chờ KT xử lý, Đã khấu trừ kỳ sau, Đã chi hoàn tiền | Quá hạn chót bật Khóa cổng (công nợ không gây Cấm thi, thi làm bản cam kết giấy – BR-23); hoàn phí sinh tự động khi hủy lớp sau chốt sổ. |
| **10. Túi bài thi dọc phách** | Mới tạo túi, Đã dọc phách, Đã giao chấm, Đã khóa điểm túi phách, Đã ghép phách | Chỉ GV được giao chấm truy cập theo Số phách (ẩn danh BR-13); khóa túi yêu cầu 100% bài hợp lệ. |
| **11. Đơn phúc khảo điểm** | Chờ chấm phúc khảo, Hoàn tất – Giữ nguyên điểm, Hoàn tất – Đã điều chỉnh điểm | Đổi điểm sau chấm phúc khảo bắt buộc qua tờ trình TP.ĐT duyệt bất kiêm nhiệm (BR-15). |
| **12. Tờ trình phê duyệt** | Chờ Trưởng P.ĐT duyệt, Trưởng P.ĐT đã duyệt, Chờ BGH phê duyệt, Đã ban hành QĐ, Từ chối / Trả lại | Bất kiêm nhiệm NguoiDuyet != NguoiLap; sửa điểm ghi AUDIT_LOG; đổi trạng thái SV dừng ở TP.ĐT. |
| **13. Phiếu ĐRL & Thẻ BHYT** | ĐRL (5): Khởi tạo sàn 70đ, SV đang chấm, Chờ CVHT duyệt, Chờ CTSV chốt, Đã chốt cấp Trường.<br>BHYT (3): Chờ CTSV duyệt, Hợp lệ – Đã miễn thu, Từ chối | CVHT có quyền Trả về SV chấm lại; quá hạn C1 tự kết chuyển 70 - M2 + M3 (BR-17, BR-18). |
| **14. Chứng chỉ & Khóa luận** | Chứng chỉ (4): Chờ duyệt, Hợp lệ, Đã cấp phát, Từ chối.<br>Khóa luận (4): Đã giao đề tài, Đủ ĐK bảo vệ, Không được bảo vệ, Đã khóa điểm bảo vệ | Khóa luận mở mặc định 02 đợt định kỳ/năm (Tháng 5 & Tháng 11 – độc lập học kỳ) và hỗ trợ mở rộng linh hoạt tối đa 12 đợt/năm (DotSo 1..12); chỉ giao cho SV có cờ Đạt tiền TN; Không được bảo vệ tự nhận 0.0 / F (đăng ký lại đợt sau theo N:N). |
| **15. Hồ sơ học vụ Sinh viên** | Đang học, Cảnh báo học vụ, Bảo lưu, Thôi học, Đủ điều kiện tốt nghiệp, Đã tốt nghiệp | TP.ĐT thẩm định đạt DS TN -> Đủ ĐK tốt nghiệp; BGH ký QĐ TN -> Đã tốt nghiệp (đóng băng vĩnh viễn); sửa tay trạng thái cần TP.ĐT duyệt. |

**Ghi chú:** Danh mục đào tạo nền (Khoa, Ngành, Lớp HC, Phòng học, Lịch lễ, Chương trình khung, Năm học – Học kỳ, DM Chứng chỉ) và Danh mục CBNV là dữ liệu danh mục (không thuộc 15 thực thể trên): danh mục nền có 2 trạng thái Đang áp dụng / Ngừng áp dụng; danh mục CBNV có 2 trạng thái Đang công tác / Đã nghỉ.

## 7.10. Bảng chuyển trạng thái Lớp học phần (8 trạng thái chuẩn)

| Từ trạng thái | Sang trạng thái | Tác nhân và điều kiện kích hoạt |
| --- | --- | --- |
| **Dự kiến** | **Mở đăng ký** | CV.PĐT: lớp đủ giảng viên, phòng học, TKB hợp lệ (BR-07) và Đợt ĐK chính thức mở. |
| **Mở đăng ký** | **Chờ duyệt hủy** | CV.PĐT lập tờ trình sau khi đóng Đợt 1 với SiSoHienTai < SiSoToiThieu (BR-08). |
| **Chờ duyệt hủy** | **Đã hủy** | Trưởng P.ĐT duyệt hủy (BKN); kết quả ĐK chuyển Hủy do lớp bị hủy, mở Đợt điều chỉnh. |
| **Chờ duyệt hủy** | **Mở đăng ký** | Trưởng P.ĐT duyệt mở đặc thù kèm lý do, hoặc trả lại tờ trình (đường chuyển ngược duy nhất). |
| **Mở đăng ký** | **Đã chốt lớp** | CV.PĐT bấm Chốt sổ đăng ký học kỳ -> khóa sổ ĐKHP và sinh công nợ chính thức. |
| **Đã chốt lớp** | **Đang học** | Hệ thống tự động khi đến Tuần bắt đầu của lớp học phần. |
| **Đang học** | **Chờ điểm thi** | Hệ thống tự động khi giảng viên bấm Khóa điểm danh buổi học cuối. |
| **Chờ điểm thi** | **Đã khóa điểm** | CV.PĐT bấm Ghép phách & Công bố điểm khi 100% túi bài thi của lớp đã ở Đã khóa điểm túi phách. |
| **Đã chốt lớp / Đang học** | **Đã hủy** | Trưởng P.ĐT duyệt hủy bất khả kháng sau chốt sổ -> tự động sinh Phiếu hoàn phí chuyển Kế toán. |

## 7.11. Danh mục 25 Quy tắc nghiệp vụ (BR-01 – BR-25)

| Mã | Tên quy tắc | Nội dung bắt buộc kiểm tra ở tầng Backend | FR liên quan |
| --- | --- | --- | --- |
| **BR-01** | **Đổi MK & OTP Email trường** | Chỉ Đổi MK hoặc Quên MK bằng OTP 6 số qua Email trường (10p, <=5 sai); không mở tự đăng ký, không tự sửa Tên đăng nhập/Email/Role. | FR-COMMON-01/02, FR-IT-01/02 |
| **BR-02** | **Khóa chỉ đọc Hồ sơ SV & Quy chuẩn MSSV** | Hồ sơ SV khóa Read-only 100% trên cổng SV; Độ tuổi tính động. Khi thêm mới/Import SV bắt buộc kiểm tra mã SV khớp Bậc/Hệ + Mã số Khoa + 2 số cuối Niên khóa (VD: DH523xxxxx; miễn trừ khi UPDATE lớp bảo lưu/chuyển ngành). Sửa tay trạng thái SV chỉ có hiệu lực sau khi TP.ĐT duyệt BKN + AUDIT_LOG. | FR-SV-01, FR-PDT-01, FR-TPDT-02 |
| **BR-03** | **Ranh giới Hồ sơ Giảng viên** | Phòng Nhân sự quản lý hồ sơ gốc bên ngoài và bàn giao Excel cơ bản cho P.ĐT nạp phục vụ phân công dạy, coi thi, CVHT. | FR-PDT-01 |
| **BR-04** | **Khung thông báo liên kết PDF** | Mọi thông báo bắt buộc Tiêu đề và tệp .pdf chuẩn (%PDF-, <=10MB); Loại thông báo & Mã khoa gán cứng từ phiên đăng nhập. | FR-COMMON-03 |
| **BR-05** | **3 ĐK ĐKHP & Phân loại học lại** | Tự gắn cờ Học mới / Học lại (F) / Cải thiện (D,C; chặn B/A). Kiểm tra tuần tự đúng 3 ĐK (KHÔNG xét tiên quyết): còn chỗ, không trùng lịch/môn, không vượt trần 30/15 TC. Tín chỉ ĐK/HP/tích lũy lưu độc lập. | FR-SV-02 |
| **BR-06** | **Chống vượt sĩ số đồng thời** | Giữ chỗ lớp học phần thực thi trong Database Transaction kèm khóa lạc quan RowVersion trên bảng LOP_HOC_PHAN. | FR-SV-02 |
| **BR-07** | **Không trùng phòng & lịch GV** | Không xếp trùng Thứ–Tiết–Tuần phòng học hoặc GV giữa LHP, dạy bù, ca coi thi; đảm bảo Sức chứa phòng >= Sĩ số tối đa. | FR-GV-01, FR-KHOA-01, FR-PDT-01 |
| **BR-08** | **Phê duyệt hủy lớp thiếu sĩ số** | Lớp có SiSoHienTai < SiSoToiThieu chỉ chuyển Đã hủy khi Trưởng P.ĐT phê duyệt BKN; hủy sau chốt sổ tự sinh Phiếu hoàn phí. | FR-PDT-01, FR-TPDT-01 |
| **BR-09** | **Bảo toàn đơn giá & Thù lao** | Đơn giá TC, mức thu BHYT bắt buộc, mức thu BHTN tự nguyện (PhiBHTN_TuNguyen – mặc định 0đ, chỉ thu khi SV tích đăng ký) và định mức thù lao 5 học vị lưu cứng theo kỳ khi chốt sổ; thay đổi kỳ mới không ảnh hưởng kỳ cũ. | FR-SV-04, FR-KT-01 |
| **BR-10** | **Duyệt thẻ & Miễn thu BHYT** | SV tải ảnh thẻ BHYT địa phương được CTSV duyệt Hợp lệ (hoặc diện miễn chính sách) tự động trừ khoản thu BHYT đầu năm. | FR-SV-04, FR-CTSV-01 |
| **BR-11** | **Đối soát xác nhận VietQR** | SV tải biên lai vào Chờ đối soát; chỉ gạch nợ khi Kế toán xác nhận kèm MaGDNganHang UNIQUE; TongPhaiThu & ConNo tính ở Backend. | FR-SV-04, FR-KT-01 |
| **BR-12** | **Điều kiện dự thi & Đi trễ** | 02 đi trễ = 01 buổi vắng KP; chỉ Cấm thi khi vắng KP > 20%. Công nợ HP không cấm thi mà gắn cờ 'Cần làm bản cam kết'. | FR-SV-03, FR-GV-02, FR-PDT-02 |
| **BR-13** | **Ẩn danh tuyệt đối khi chấm phách** | Chỉ GV được giao chấm truy cập túi phách; UI, Excel và JSON chấm thi tuyệt đối không chứa MSSV và Họ tên. | FR-GV-03, FR-PDT-02 |
| **BR-14** | **Công thức & Làm tròn điểm** | Tổng tỷ trọng môn/Khóa luận = 100%. Làm tròn hệ 10 đến 1 chữ số thập phân khi chữ số thứ 2 >= 5 (4.95->5.0; 4.84->4.8; 4.8/4.9 giữ nguyên). Quy đổi 5 bậc A/B/C/D/F. GPA theo kỳ; CPA lấy MAX điểm mỗi môn (gồm cả Khóa luận). | FR-SV-03, FR-GV-03/04, FR-KHOA-01 |
| **BR-15** | **Bất kiêm nhiệm sửa điểm + Audit** | Bảng điểm đã khóa sổ chỉ sửa qua Tờ trình được Trưởng P.ĐT duyệt (NguoiDuyet != NguoiLap) và bắt buộc ghi AUDIT_LOG. | FR-GV-03, FR-TPDT-02 |
| **BR-16** | **Giới hạn & Quy trình phúc khảo** | Tối đa 01 đơn phúc khảo/môn trong vòng 7 ngày từ ngày công bố; đổi điểm sau chấm phúc khảo đi qua tờ trình TP.ĐT duyệt (BR-15). | FR-SV-03, FR-KHOA-01, FR-PDT-02, FR-TPDT-02 |
| **BR-17** | **Điểm sàn 70đ & Trừ vi phạm đầu kỳ** | Đầu kỳ cấp 70đ sàn; trừ M2 nếu vắng SHCD (-10đ), không khám SK (-5đ), không khai báo cư trú (-10đ); không tự trừ vì trễ HP/BHYT; quá hạn C1 tự kết chuyển 70 - M2 + M3 (0–100). | FR-SV-05, FR-CTSV-01 |
| **BR-18** | **Đánh giá ĐRL 3 cấp (5 tiêu chí)** | Đi đúng thứ tự SV (C1) -> CVHT duyệt/trả về (C2) -> CTSV chốt 6 mức xếp loại (C3). Mục 1 độc lập GPA. Đổi CVHT tự chuyển phiếu Chờ duyệt. | FR-SV-05, FR-CVHT-02, FR-CTSV-01, FR-PDT-04 |
| **BR-19** | **Chống cộng trùng ngày CTXH** | Khóa duy nhất (MaHoatDong, MaSV) chống cộng trùng; điểm cộng M3 tối đa 20đ, ngày CTXH cộng dồn toàn khóa. | FR-CTSV-01 |
| **BR-20** | **Ngưỡng Học vụ, Học bổng & Tiền TN động theo Niên khóa** | Chỉ Học kỳ Chính xét Cảnh báo (GPA<1.0/0.8 hoặc CPA<1.2/1.4/1.6/1.8), Buộc thôi học (2 kỳ liền / >3 lần / quá hạn), Học bổng (>=15 TC lần 1, GPA 2.5/3.2/3.6 & ĐRL >=70/80/90). Xét Tiền tốt nghiệp chạy độc lập học kỳ (trước các đợt Luận văn định kỳ Tháng 5 & Tháng 11 / đợt bổ sung DotSo 1..12), đối chiếu ĐỘNG theo ngưỡng của phiên bản CTK gắn với Niên khóa SV (mặc định >=80% TC, nợ <=8 TC, CPA>=2.00) và đạt môn tiên quyết KL. Tiền TN & CBHV hiệu lực ngay sau TP.ĐT duyệt; HB & Thôi học trình BGH. | FR-CVHT-01, FR-KHOA-02, FR-PDT-03, FR-TPDT-02, FR-BGH-01 |
| **BR-21** | **4 Điều kiện Công nhận tốt nghiệp động theo Niên khóa** | Đợt xét tốt nghiệp chạy độc lập với Học kỳ theo năm/đợt xét, đối chiếu đồng thời 4 điều kiện ĐỘNG theo phiên bản CTK & Danh mục chứng chỉ của Niên khóa SV (lưu chụp NguongApDungJSON): (1) >= 100% TongTinChiChuan của MaCTK, (2) 100% môn bắt buộc (kể cả Khóa luận đạt từ các đợt KL mặc định T5/T11 hoặc đợt bổ sung DotSo 1..12 hoặc môn thay thế) & CPA >= CPA_ToiThieuTN của MaCTK (mặc định 2.00), (3) TongNgayCTXH >= SoNgayCTXH_ToiThieu của MaCTK (mặc định 10.0 ngày), (4) 100% chứng chỉ bắt buộc khớp (Ngành, Niên khóa áp dụng) ở trạng thái Hợp lệ/Đã cấp phát. TP.ĐT duyệt -> Đủ ĐK TN; BGH ký -> Đã TN (đóng băng). | FR-SV-05, FR-GV-04, FR-KHOA-02, FR-PDT-03, FR-TPDT-02, FR-BGH-01 |
| **BR-22** | **Cấm xóa cứng (Soft Delete)** | Cấm xóa vật lý (DELETE) mọi bản ghi đăng ký, học vụ, tài chính, điểm số, danh mục và thông báo PDF. | Toàn bộ FR |
| **BR-23** | **Hạn HP, Khóa cổng & Đối soát 24h LV** | Cố định múi giờ UTC+07:00. Hạn HP kỳ Chính >= chốt sổ + 14 ngày, kỳ Hè >= + 5 ngày. SV nộp <= 23:59:59 không bị khóa cổng. Kế toán đối soát trong 24h làm việc hành chính (trừ T7, CN, Lễ). 00:00:00 sau hạn (hoặc Từ chối sau hạn) bật Khóa cổng; nợ HP không cấm thi mà làm bản cam kết giấy nhưng không xem điểm/ĐKHP kỳ sau đến khi đóng đủ. | FR-COMMON-02, FR-SV-04, FR-PDT-02/04, FR-KT-01 |
| **BR-24** | **Hiệu lực CT Khung, Ngưỡng TN & Chứng chỉ theo Niên khóa** | Chương trình khung (bao gồm danh sách môn và 05 tham số ngưỡng Tiền TN/Tốt nghiệp) cùng Danh mục chứng chỉ chuẩn đầu ra được lưu theo phiên bản gắn Niên khóa áp dụng. Mọi thay đổi chỉ tạo phiên bản mới cho khóa tuyển sinh năm học mới; không sửa trực tiếp phiên bản đang chạy giữa năm học; SV đang học giữ nguyên bộ quy chuẩn của khóa mình đến khi tốt nghiệp. | FR-SV-02, FR-PDT-03, FR-PDT-04 |
| **BR-25** | **Migration & Nghiệm thu 6 bước Go-live** | Nạp đầy đủ 6 nhóm dữ liệu lịch sử cho các khóa đang học (gồm các phiên bản CTK kèm ngưỡng từng khóa), tự Recalculate đối soát khớp 100% CPA cũ trước khi IT khóa công cụ Migration (ghi AUDIT_LOG). | FR-PDT-01/03/04/05, FR-KT-01, FR-CTSV-01 |

## 7.12. Truy vết yêu cầu (FR ↔ BR ↔ NFR ↔ Thực thể)

Ma trận truy vết đầy đủ được quản lý đồng bộ cùng bộ tệp đặc tả (`BangTruyVet_FR_BR_NFR_ThucThe` & Ma trận 4 chiều trong SRS v1.2 / RTM 5 chiều trong FRS v1.2 Final), dùng làm cơ sở lập Kế hoạch kiểm thử và kiểm toán thay đổi.

## 7.13. Ma trận Phân quyền chi tiết RBAC CRUD+A (30 chức năng × 10 vai trò)

Quy ước: V (View), C (Create/Import), U (Update/Lock), A (Approve/Reject – BKN), '-' (403 Forbidden).

| Mã | Nghiệp vụ | SV | GV | CVHT | GVK | CV.ĐT | TP.ĐT | KT | CTSV | BGH | IT | Phạm vi & Bất kiêm nhiệm |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **AUTH-01** | Đổi MK / Quên MK (OTP Email trường) | U | U | U | U | U | U | U | U | U | U | Chỉ thao tác trên tài khoản cá nhân (BR-01). |
| **AUTH-02** | Nạp CBNV, Cấp TK hàng loạt & RBAC | - | - | - | - | - | - | - | - | - | V,C,U | Chỉ IT có quyền cấp & quản trị TK/RBAC (ghi Audit Log khi đổi Role/Email); CV.PĐT được gửi yêu cầu kích hoạt TK SV/GV mới từ màn hình Hồ sơ SV/GV (PROF-01/03) sang hàng đợi IT. |
| **AUTH-03** | Tra cứu AUDIT_LOG & Sao lưu CSDL | - | - | - | - | - | V | - | - | V | V,C | AUDIT_LOG Append-only, cấm sửa/xóa (NFR-06). |
| **NOTI-01** | Khung thông báo PDF cấp Trường | V | V | V | V | V,C,U | V | V | V | V | V | CV.ĐT đăng/ẩn .pdf <= 10MB; cấm xóa cứng. |
| **NOTI-02** | Khung thông báo PDF cấp Khoa | V | V | V | V,C,U | V | V | - | - | V | V | GVK khóa cứng theo MaKhoa (BR-04). |
| **PROF-01** | Hồ sơ gốc Sinh viên (Lý lịch & Khóa) | V | - | V | V | V,C,U | V | V | V | V | - | SV Read-only 100%; CVHT xem lớp CN; kiểm tra VAL-17. |
| **PROF-02** | Yêu cầu sửa tay Trạng thái học vụ SV | - | - | - | - | V,C | V,A | - | - | V | - | CV.ĐT lập kèm Số QĐ -> TP.ĐT duyệt BKN. |
| **PROF-03** | Danh mục Giảng viên (Excel Nhân sự) | - | V | V | V | V,C,U | V | V | - | V | V | CV.ĐT nạp từ Nhân sự; GV xem hồ sơ mình. |
| **PLAN-01** | Danh mục nền (Khoa, Ngành, CTK+Ngưỡng TN, HK...) | V | V | V | V | V,C,U | V | V | V | V | - | CTK & Chứng chỉ theo phiên bản Niên khóa (BR-24). |
| **PLAN-02** | Đề cương môn (Tỷ trọng) & Phân công GV | V | V | V | V,C,U | V | V | - | - | V | - | Tổng tỷ trọng = 100%; khóa sửa khi đã nhập điểm. |
| **PLAN-03** | Mở LHP, Xếp Phòng/TKB & Cấu hình ĐKHP | V | V | V | V | V,C,U | V | - | - | V | - | Sức chứa >= Sĩ số tối đa; chống trùng lịch (BR-07). |
| **PLAN-04** | Phiếu Báo nghỉ – Dạy bù | V | V,C | V,C | V | V,A | V | - | - | V | - | GV lập -> CV.ĐT kiểm tra phòng trống & duyệt. |
| **REG-01** | Đăng ký / Hủy đăng ký Học phần (3 ĐK) | V,C,U | - | V | - | V | V | - | - | - | - | SV Đang học/CB thao tác trong hạn; RowVersion. |
| **REG-02** | Tờ trình Mở đặc thù / Hủy lớp (BR-08) | - | - | - | V | V,C | V,A | - | - | V | - | CV.ĐT lập -> TP.ĐT duyệt bất kiêm nhiệm. |
| **FIN-01** | Biểu phí TC, BHYT, BHTN tự nguyện & Thù lao GV | V | V | - | - | V | V | V,C,U | - | V | - | Khóa sửa/xóa biểu phí khi kỳ đã chốt sổ (BR-09). |
| **FIN-02** | VietQR, Nộp biên lai & Đối soát (24h LV) | V,C | - | - | - | V | V | V,A | - | V | - | SV gửi -> KT xác nhận MaGD UNIQUE (BR-11,23). |
| **FIN-03** | Phiếu Hoàn phí & Quyết toán thù lao GV | V | V | - | - | V | V | V,C,U,A | - | V | - | Tự sinh khi hủy LHP sau chốt; KT xử lý. |
| **ACA-01** | Điểm danh từng buổi & Khóa buổi cuối | V | V,C,U | V | V | V | V | - | - | - | - | Chỉ GV dạy thao tác khi Đang học; 02 trễ=01 vắng. |
| **EXAM-01** | Xét dự thi, Lập phòng, Dọc phách, Giao túi | V | V | V | V,C | V,C,U | V | - | - | - | - | GVK đề cử GV -> CV.ĐT xếp phòng, dọc phách & giao. |
| **EXAM-02** | Nhập & Khóa Điểm QT / Điểm túi phách | V | V,U | V | V | V | V | - | - | - | - | GV chỉ thấy Số phách túi được giao (BR-13). |
| **EXAM-03** | Ghép phách, Tính Điểm TK & Công bố | V | V | V | V | V,U | V | - | - | V | - | Làm tròn 1 số TP khi TP2 >= 5 (BR-14). |
| **EXAM-04** | Đơn phúc khảo điểm thi cuối kỳ | V,C | - | - | V,U | V,U | V | - | - | - | - | SV gửi (1 lần/môn <=7 ngày) -> CV.ĐT giao Khoa. |
| **EXAM-05** | Tờ trình Mở khóa sửa điểm (Audit Log) | - | V,C | - | - | V,C | V,A | - | - | V | - | GV/CV.ĐT lập kèm ảnh bài thi -> TP.ĐT duyệt BKN. |
| **CTSV-01** | Điểm sàn 70đ, SHCD, SK, Cư trú & CTXH | V,C | - | V | - | V | - | - | V,C,U | V | - | SV khai báo cư trú; CTSV nạp SHCD/SK/HĐ CTXH. |
| **CTSV-02** | Duyệt ảnh thẻ BHYT & Miễn giảm CS | V,C | - | - | - | - | - | V | V,C,U,A | - | - | SV tải thẻ BHYT -> CTSV duyệt miễn thu BHYT & thẩm định Miễn giảm chính sách (API-063); Phòng Kế toán chỉ có quyền Xem (V) công nợ sau giảm trừ. |
| **CTSV-03** | Đánh giá ĐRL 3 cấp (5 tiêu chí) | V,C,U | - | V,U,A | - | V | - | - | V,U,A | V | - | C1: SV -> C2: CVHT trả về/duyệt -> C3: CTSV chốt. |
| **GRAD-01** | Chứng chỉ quốc tế & Chứng chỉ nội bộ | V,C | - | V | V | V,C,U,A | V,A | - | - | V,A | - | SV nộp -> CV.ĐT hậu kiểm; nội bộ trình TP.ĐT & BGH. |
| **GRAD-02** | Tiền TN, Khóa luận (T5/T11), Học vụ & TN | V | V,U | V | V,C,U | V,C | V,A | - | - | V,A | - | Tiền TN, KL & TN tách khỏi HK, đọc ngưỡng động theo khóa. |
| **MIG-01** | Nạp dữ liệu lịch sử 6 bước Go-live | - | - | - | - | V,C | V,A | V,C | V,C | V | V,U | Chạy 1 lần; khớp 100% CPA cũ rồi IT khóa. |
| **EXEC-01** | Xem Dashboard BI điều hành toàn trường | - | - | - | - | V | V | V | V | V | - | BGH xem toàn trường (chỉ tính số liệu đã chốt). |

## 7.14. Đặc tả Tích hợp Dịch vụ Ngoài (SMTP Email & Chuẩn VietQR EMVCo)

| Dịch vụ tích hợp | Thông số kỹ thuật & Chuẩn giao thức | Rate-Limit / Quota & Xử lý lỗi |
| --- | --- | --- |
| **1. Dịch vụ SMTP gửi mã OTP qua Email trường (FR-COMMON-02, BR-01)** | Primary: Google Workspace SMTP Relay / Microsoft 365 SMTP (@stu.edu.vn); Failover: Amazon SES / SendGrid. Giao thức cổng 587 (STARTTLS) / 465 (SSL/TLS), noreply-daotao@stu.edu.vn, SPF/DKIM/DMARC. Template tiêu đề '[STU Portal] Mã xác thực OTP khôi phục mật khẩu', mã 6 số, hạn 10 phút UTC+07:00. | Cooldown >= 60 giây giữa 2 lần gửi lại; tối đa 03 yêu cầu/15 phút & 05/24h mỗi tài khoản; tối đa 10/15 phút mỗi IP; hạn ngạch >= 2.000 email/ngày; tự thử lại 02 lần (Exponential Backoff 3s). |
| **2. Chuẩn sinh mã động VietQR EMVCo / Napas247 (FR-SV-04, BR-11)** | Chuỗi EMVCo QR Code chuẩn Napas247 (Method 12 – Mã QR động 1 lần). Payload khóa BIN ngân hàng trường, STK thụ hưởng, Số tiền (= ConNo), Nội dung (= MaThamChieuQR: STU + MaHK + MaSV + 4 ký tự ngẫu nhiên). Hiển thị kèm nút Sao chép nhanh. | Phiên bản cơ sở KHÔNG mở Webhook IPN ngân hàng; mỗi SV tối đa 01 giao dịch Chờ đối soát tại một thời điểm; khi Kế toán Từ chối đối soát hệ thống mở khóa ngay cho SV nộp lại. |

## 7.15. Đặc tả 5 Mẫu biểu Xuất bản cốt lõi

| Mã mẫu | Tên mẫu biểu | Nguồn & Định dạng | Các trường dữ liệu bắt buộc & Quy tắc vận hành |
| --- | --- | --- | --- |
| **BM-FIN-01** | **Biên lai điện tử thu học phí, BHYT & BHTN tự nguyện** | Tự động sinh .pdf (OpenPDF, A5 ngang/A4) khi Kế toán gạch nợ | Tiêu đề trường, Số biên lai duy nhất theo năm, Ngày giờ thu (UTC+07); Thông tin SV; Chi tiết khoản thu (Học phí TC, BHYT bắt buộc, BHTN tự nguyện [nếu ĐK], Miễn giảm, Khấu trừ kỳ trước, Phải thu, Thực thu, Còn nợ); MaThamChieuQR, MaGDNganHang UNIQUE, Tên Kế toán, QR xác thực. Cấm xóa cứng. |
| **BM-EXAM-01** | **Danh sách phòng thi & Quy định Bản cam kết giấy** | Danh sách thi: .pdf/.xlsx; Bản cam kết: mẫu giấy in sẵn tại phòng thi | Quốc hiệu, Môn thi, Mã LHP, Ngày/Ca/Phòng thi; STT, SBD, MSSV, Họ tên, Ngày sinh, Lớp, Cột 'CẦN LÀM BẢN CAM KẾT HỌC PHÍ' (in đậm nếu ConNo > 0đ), Cột Điểm, Chữ ký SV & 2 CBCT. Hệ thống KHÔNG tạo form/lưu Bản cam kết giấy. |
| **BM-GRAD-01** | **Tờ trình thẩm định & Quyết định cấp Trường** | Danh sách đính kèm: .xlsx/.pdf; Văn bản QĐ: đăng .pdf lên Thông báo | Áp dụng cho 4 QĐ: Công nhận TN, Cấp chứng chỉ nội bộ, Học bổng, Xử lý học vụ. Gồm Số QĐ, Ngày ban hành, Căn cứ (kèm ngưỡng niên khóa áp dụng), DS SV & chỉ số, Chữ ký TP.ĐT & BGH. |
| **BM-EXAM-02** | **Danh sách Túi bài thi dọc phách & Mẫu chấm phách** | Bản mật lưu P.ĐT; Mẫu .xlsx ẩn danh giao GV chấm | Bản mật P.ĐT có STT–SBD–MSSV–Họ tên–Số phách. Mẫu giao GV chấm (BR-13) đúng 5 cột: STT, Mã túi, Số phách, Điểm (0.0–10.0)/Vắng, Ghi chú — tuyệt đối không có MSSV/Họ tên. |
| **BM-CTSV-01** | **Phiếu đánh giá Điểm rèn luyện 5 tiêu chí** | Trực tuyến Mobile/PC & xuất .xlsx/.pdf theo Lớp HC | 5 mục (100đ): M1 Học tập (0–20), M2 Nội quy (0–25, trừ tự động SHCD/SK/Cư trú), M3 Hoạt động (0–20), M4 Công dân (0–25), M5 Cán bộ/Thành tích (0–10); 3 cột song song C1–C2–C3 & Xếp loại 6 mức. |

## 7.16. Bộ 26 Tiêu chí Nghiệm thu Nghiệp vụ & Kỹ thuật (UAT Checklist AC-01 – AC-26)

| Mã AC (BR) | FR liên quan | Điều kiện kiểm thử & Kịch bản biên | Kết quả nghiệm thu mong đợi |
| --- | --- | --- | --- |
| **AC-01 (BR-01)** | FR-COMMON-01/02, FR-IT-01/02 | OTP đúng/sai/quá 10p/sai lần 5; gửi lại <60s hoặc >3/15p; gọi API tự ĐK/sửa Role; CBNV chuyển Đã nghỉ. | OTP đúng đổi MK thành công; quá 10p/sai lần 5 vô hiệu hóa; vi phạm Rate-Limit bị chặn (429); tự sửa Role trả 403; CBNV nghỉ tự vô hiệu hóa TK. |
| **AC-02 (BR-02)** | FR-SV-01, FR-PDT-01, FR-TPDT-02 | SV gọi PUT/POST sửa hồ sơ; Import SV mã sai quy chuẩn DH523xxxxx vs chuyển lớp SV bảo lưu; sửa tay TT chưa duyệt; tự duyệt. | SV nhận 403; dòng mã sai quy chuẩn lúc INSERT bị xuất BaoCaoDongLoi.xlsx còn UPDATE lớp SV bảo lưu vẫn cho phép giữ nguyên MSSV; tự duyệt trả 403; ghi AUDIT_LOG. |
| **AC-03 (BR-03)** | FR-PDT-01 | Import GV thiếu Mã GV/Email hoặc sai MaKhoa; trùng Mã GV; chuyển GV Ngừng giảng dạy. | Dòng lỗi xuất BaoCaoDongLoi.xlsx; mã trùng cập nhật thông tin cơ bản; GV ngừng dạy ẩn ở DS phân công mới. |
| **AC-04 (BR-04)** | FR-COMMON-03 | Đổi đuôi .docx/.jpg thành .pdf; tệp 10MB vs 10MB+1B; GVK đăng sang Khoa khác/Cấp Trường. | Chặn file giả bằng %PDF-; >10MB từ chối; CapThongBao & MaKhoa gán cứng từ phiên đăng nhập. |
| **AC-05 (BR-05)** | FR-SV-02 | Sĩ số max-1 vs max; trùng 1 tiết; tổng TC 30/15 vs vượt 1 TC; ĐK lại môn F, D, C vs B/A. | Đạt 3 ĐK cho ĐK; chặn khi đầy/trùng/vượt trần; gắn đúng Học lại/Cải thiện, chặn B/A; không cộng trùng TC tích lũy. |
| **AC-06 (BR-06)** | FR-SV-02 | 2 SV bấm Đăng ký cùng mili-giây vào đúng 01 chỗ trống cuối cùng của LHP (59/60). | Đúng 1 SV thành công (200 OK, 60/60); SV thứ 2 lệch RowVersion rollback nhận 409 Conflict. |
| **AC-07 (BR-07)** | FR-GV-01, FR-KHOA-01, FR-PDT-01 | Xếp phòng/GV trùng Thứ–Tiết–Tuần giữa 2 LHP hoặc dạy bù–coi thi; Sức chứa < Sĩ số tối đa. | Chặn lưu và chỉ rõ mã lớp/ca thi xung đột; cho lưu khi Sức chứa >= Sĩ số tối đa; dạy bù đã duyệt lên TKB & tính thù lao. |
| **AC-08 (BR-08)** | FR-PDT-01, FR-TPDT-01 | Đóng Đợt 1 kiểm tra sĩ số min-1 vs min; tự duyệt hủy; TP.ĐT duyệt hủy trước chốt / mở đặc thù / hủy sau chốt. | SiSo < min vào Chờ duyệt hủy; tự duyệt trả 403; hủy trước chốt giải phóng phòng & mở Đợt 2; hủy sau chốt sinh PHIEU_HOAN_PHI. |
| **AC-09 (BR-09)** | FR-SV-04, FR-KT-01 | Sau khi chốt sổ HK1, Kế toán sửa đơn giá TC, phí BHYT, phí BHTN tự nguyện hoặc định mức thù lao cho HK2; kiểm thử SV mặc định không đăng ký BHTN (CoDangKyBHTN = 0 -> 0đ) vs SV tích đăng ký BHTN (CoDangKyBHTN = 1 -> cộng PhiBHTN_TuNguyen). | Biểu phí HK1 bị khóa sửa/xóa; biểu phí mới HK2 không thay đổi công nợ/thù lao HK1; SV bật/tắt BHTN cập nhật đúng TongPhaiThu và tự khóa sau khi gửi biên lai Chờ đối soát. |
| **AC-10 (BR-10)** | FR-SV-04, FR-CTSV-01 | SV tải thẻ BHYT địa phương: CTSV duyệt Hợp lệ / Từ chối / diện miễn chính sách. | Hợp lệ & miễn chính sách bật CoMienThuBHYT=1 trừ phí BHYT; Từ chối giữ nguyên khoản thu. |
| **AC-11 (BR-11)** | FR-SV-04, FR-KT-01 | SV gửi biên lai; KT nhập trùng MaGDNganHang; chuyển thiếu tiền; xử lý Phiếu hoàn phí. | SV mới gửi ở Chờ đối soát; trùng MaGD bị chặn UNIQUE; thiếu tiền sang Thanh toán 1 phần; đủ 100% xuất BM-FIN-01.pdf. |
| **AC-12 (BR-12)** | FR-SV-03, FR-GV-02, FR-PDT-02 | 01 đi trễ lẻ vs 02 đi trễ; vắng KP 20.0% vs 20.1%; SV còn nợ HP khi chạy xét dự thi. | 02 trễ = 01 vắng KP (01 lẻ không cộng); <=20% được thi, >20% Cấm thi; nợ HP KHÔNG cấm thi mà gắn cờ 'Cần làm bản cam kết'. |
| **AC-13 (BR-13)** | FR-GV-03, FR-PDT-02 | GV A gọi API túi phách giao cho GV B; kiểm tra UI, Excel xuất ra và JSON màn hình chấm phách. | GV không được giao túi nhận 403; UI, Excel và JSON chỉ hiện Số phách, tuyệt đối không có MSSV/Họ tên. |
| **AC-14 (BR-14)** | FR-SV-03, FR-GV-03/04, FR-KHOA-01 | Làm tròn 4.95, 4.84, 4.80, 4.90; biên 8.5/7.0/5.5/4.0; tỷ trọng != 100%; CPA có môn học lại & Khóa luận. | 4.95->5.0; 4.84->4.8; 4.80/4.90 giữ nguyên; đúng 5 bậc A/B/C/D/F; chặn tỷ trọng !=100%; CPA lấy MAX mỗi môn. |
| **AC-15 (BR-15)** | FR-GV-03, FR-TPDT-02 | Sửa điểm trực tiếp sau khóa sổ; người lập tự duyệt; TP.ĐT (khác người lập) duyệt sửa điểm. | Sửa trực tiếp & tự duyệt trả 403; TP.ĐT duyệt cập nhật điểm, tính lại CPA và ghi đầy đủ AUDIT_LOG. |
| **AC-16 (BR-16)** | FR-SV-03, FR-KHOA-01, FR-PDT-02, FR-TPDT-02 | Gửi đơn phúc khảo lần 2 cùng môn; gửi ngày 7 vs ngày 8; chấm giữ nguyên vs đổi điểm. | Chặn lần 2 & chặn từ ngày 8; hiển thị ngay kết quả Giữ nguyên hoặc Đã điều chỉnh (sau duyệt TP.ĐT). |
| **AC-17 (BR-17)** | FR-SV-05, FR-CTSV-01 | Vi phạm cả SHCD (-10), Khám SK (-5), Cư trú (-10); quá hạn C1 không chấm; đóng HP/BHYT trễ. | M2 trừ đúng 25đ; quá hạn C1 tự chuyển CVHT với 70-M2+M3 (0–100); đóng trễ HP/BHYT không bị tự trừ điểm. |
| **AC-18 (BR-18)** | FR-SV-05, FR-CVHT-02, FR-CTSV-01, FR-PDT-04 | CTSV chốt vượt cấp; CVHT Trả về; đổi CVHT khi có phiếu Chờ duyệt; biên 35/50/65/80/90. | Chặn nhảy cóc; Trả về quay lại SV đang chấm; đổi CVHT tự chuyển phiếu sang CVHT mới; đúng 6 mức xếp loại. |
| **AC-19 (BR-19)** | FR-CTSV-01 | Import sự kiện có dòng trùng (MaHoatDong, MaSV); tham gia nhiều HĐ tổng cộng > 20đ. | Dòng trùng bị bỏ qua không nhân đôi; điểm M3 dừng trần 20đ, ngày CTXH cộng dồn đầy đủ toàn khóa. |
| **AC-20 (BR-20)** | FR-CVHT-01, FR-KHOA-02, FR-PDT-03, FR-TPDT-02, FR-BGH-01 | Biên GPA/CPA cảnh báo & học bổng (kỳ Chính); chạy Tiền TN độc lập học kỳ cho 02 niên khóa có ngưỡng CTK khác nhau (VD K23: 80%/8 TC/2.0 vs K25: 85%/6 TC/2.2); gán Khóa luận đợt T5/T11 khi chưa đạt Tiền TN. | Phân loại đúng mọi mốc biên; Tiền TN đọc đúng ngưỡng riêng từng niên khóa & chạy độc lập học kỳ; chặn gán Khóa luận nếu chưa đạt Tiền TN; Tiền TN & CBHV hiệu lực ngay sau TP.ĐT, HB & Thôi học trình BGH. |
| **AC-21 (BR-21)** | FR-SV-05, FR-GV-04, FR-KHOA-02, FR-PDT-03, FR-TPDT-02, FR-BGH-01 | Nhập điểm HĐ Khóa luận đợt T5/T11 khi GVHD chưa duyệt BV; chạy Đợt xét TN độc lập học kỳ cho SV thuộc 02 niên khóa có ngưỡng CPA/CTXH/Chứng chỉ khác nhau (đạt 3/4 vs đủ 4/4 ĐK). | Chặn nhập điểm HĐ nếu chưa duyệt BV (Không được BV nhận 0.0/F, được ĐK lại đợt T5/T11 sau); xét TN đối chiếu đúng bộ ngưỡng CTK & Chứng chỉ theo niên khóa SV và lưu NguongApDungJSON; thiếu >=1 ĐK lưu LyDoChuaDat; đủ 4 ĐK qua TP.ĐT -> Đủ ĐK TN, BGH -> Đã TN (đóng băng). |
| **AC-22 (BR-22)** | Toàn bộ FR | Thử hủy môn, ẩn thông báo, ngừng dạy, hủy LHP hoặc DELETE vật lý trên bảng giao dịch/điểm. | Không có bản ghi nào bị xóa vật lý; toàn bộ chuyển trạng thái và bảo toàn 100% khóa ngoại. |
| **AC-23 (BR-23)** | FR-COMMON-02, FR-SV-04, FR-PDT-02, FR-KT-01 | Nộp VietQR 23:59:00 vs 00:01:00; quét 00:00:00; xử lý 23h59 vs 24h01 LV (trừ T7, CN, Lễ); Từ chối sau hạn; SV làm cam kết vào cổng. | Nộp <=23:59:59 đang chờ không bị khóa; từ chối sau hạn bật khóa ngay; quá 24h LV gắn nhãn quá hạn; SV làm cam kết vẫn dọc/ghép phách nhưng không xem điểm/ĐKHP kỳ sau. |
| **AC-24 (BR-24)** | FR-SV-02, FR-PDT-03/04 | Sửa trực tiếp CT Khung hoặc ngưỡng TN của khóa đang học giữa năm; nhân bản tạo phiên bản CTK + ngưỡng TN + chứng chỉ mới cho khóa tuyển sinh mới. | Chặn sửa phiên bản đang chạy; bản mới chỉ gắn Niên khóa mới; SV khóa cũ luôn tra cứu, xét Tiền TN và xét Tốt nghiệp theo đúng bộ quy chuẩn khóa mình. |
| **AC-25 (BR-25)** | FR-PDT-01/03/04/05 | Chạy Migration 6 bước cho SV năm 2, 3, 4; chạy Recalculate CPA & TC tích lũy; gọi lại Migration sau khi IT khóa. | Nạp đúng thứ tự FK; CPA & TC khớp 100% phần mềm cũ; sau khi IT khóa mọi thao tác nạp đè bị chặn và ghi AUDIT_LOG. |
| **AC-26 (NFR 1–8)** | Toàn bộ NFR | >10 login sai/p/IP; Idle >30p/60p; gọi URL tệp nhạy cảm trái phép; Excel 5 đúng + 2 lỗi; JMeter 2k–3k CCU; diễn tập Backup. | IP bị chặn 60s (không khóa TK); hết phiên ép login lại; tệp nhạy cảm trả 403; Excel Partial Commit; JMeter P95 <3.0s 0 Deadlock; Backup đạt RPO<=15p, RTO<=2h. |

# 8. YÊU CẦU PHI CHỨC NĂNG (NON-FUNCTIONAL REQUIREMENTS)

| Mã NFR | Nhóm yêu cầu | Đặc tả tiêu chuẩn kỹ thuật bắt buộc đáp ứng |
| --- | --- | --- |
| **NFR-01** | **Bảo mật & Xác thực** | Băm mật khẩu & OTP bằng BCrypt/PBKDF2 có Salt; Cookie HttpOnly, Secure, SameSite=Lax. IP Rate-Limit <= 10 lần login sai/phút/IP (tạm chặn 60s, không khóa TK 15p). Idle Timeout 30p (CBNV/GV) / 60p (SV), Absolute Timeout 8h; Middleware kiểm tra Đã vô hiệu hóa & CoKhoaCongHocPhi trên mọi request. Bắt buộc CSRF Token, chống XSS và JDBC PreparedStatement / Java Core API chống SQL Injection; trả 403 nếu ngoài phạm vi sở hữu. |
| **NFR-02** | **An toàn tệp tải lên** | Kiểm tra Magic Bytes thực tế (%PDF-, JPEG/PNG, OOXML cho .xlsx) và giới hạn dung lượng/dòng theo Mục 8.1; đổi tên lưu GUID; tệp nhạy cảm (VNeID, BHYT, biên lai, chứng chỉ, bài thi) lưu ngoài public, chỉ tải qua API có kiểm tra quyền. |
| **NFR-03** | **Khả năng sử dụng & Thiết bị** | Responsive Mobile-First (>= 360px) cho SV, GV, CVHT; tối ưu bảng lớn & Import/Export Excel trên PC (>= 1280×720px) cho Quản trị/Khoa/IT và Tablet (>= 768×1024px) cho BGH theo Mục 8.3. |
| **NFR-04** | **Toàn vẹn & Đồng thời** | Database Transaction liên bảng; SQL Server mức cô lập READ COMMITTED + READ_COMMITTED_SNAPSHOT ON (RCSI); khóa lạc quan RowVersion chống vượt sĩ số; UNIQUE trên MaGDNganHang, SoPhachAnDanh, (MaSV, MaLHP), (MaHoatDong, MaSV). |
| **NFR-05** | **Hiệu năng phản hồi** | Quy mô 15.000–20.000 SV Active, 600–800 GV, 100–150 CBNV; tải 300–500 CCU thường & 2.000–3.000 CCU cao điểm ĐKHP. P95: Tra cứu < 1.5s; ĐKHP < 2.0s (cao điểm < 3.0s); Batch xét học vụ/tốt nghiệp 5.000 SV < 60s (Mục 8.2). |
| **NFR-06** | **Độ tin cậy & Kiểm toán** | Cấm xóa cứng (BR-22). Bảng AUDIT_LOG Append-only lưu Người thực hiện, Người duyệt, Thời điểm UTC+07, Dữ liệu cũ/mới và Lý do. |
| **NFR-07** | **Sao lưu & Phục hồi** | Availability SLA >= 99.5% thường / >= 99.9% cao điểm. RPO <= 15 phút (Full Backup 01:00 hằng ngày + Log Backup mỗi 15p + Snapshot trước mốc nhạy cảm); RTO <= 2 giờ. |
| **NFR-08** | **Bảo trì & Kiểm thử** | Tách bạch UI, API Controller, Business Service và Repository/JDBC để chạy Automated Unit Test độc lập cho 3 ĐK ĐKHP, công thức làm tròn điểm và 4 ĐK xét tốt nghiệp động. |

## 8.1. Chi tiết 13 loại tệp tải lên & Quy tắc nạp Excel (NFR-02)

| STT | Loại tệp | Tác nhân | Định dạng | Giới hạn tối đa | Ghi chú & Quy tắc lưu trữ |
| --- | --- | --- | --- | --- | --- |
| **1** | **Thông báo PDF** | CV.PĐT, GVK | .pdf (%PDF-) | <= 10MB | Lưu GUID; mở Built-in PDF Viewer. |
| **2** | **Đề cương môn học** | Giáo vụ Khoa | .pdf (%PDF-) | <= 10MB | Gắn với MON_HOC.FileDeCuongPDF. |
| **3** | **Ảnh thẻ sinh viên** | Chuyên viên P.ĐT | .jpg / .png | <= 2MB | Lưu GUID; hiển thị trên Hồ sơ SV chỉ đọc. |
| **4** | **Ảnh biên lai VietQR** | Sinh viên | .jpg / .png | <= 5MB | Private Storage; kiểm tra quyền KT/SV. |
| **5** | **Minh chứng chứng chỉ QT** | Sinh viên | .jpg / .png / .pdf | <= 5MB | Private Storage; phục vụ hậu kiểm P.ĐT. |
| **6** | **Ảnh thẻ BHYT địa phương** | Sinh viên | .jpg / .png | <= 5MB | Private Storage; CTSV duyệt miễn thu. |
| **7** | **Ảnh minh chứng cư trú (VNeID)** | Sinh viên | .jpg / .png | <= 5MB | Private Storage; chống truy cập chéo. |
| **8** | **Ảnh bài thi minh chứng sửa điểm** | GV, CV.PĐT | .jpg / .png / .pdf | <= 5MB/tệp, tối đa 5 tệp | Private Storage; gắn Tờ trình sửa điểm. |
| **9** | **Excel hồ sơ Tân sinh viên** | Chuyên viên P.ĐT | .xlsx (OOXML) | <= 10MB, <= 5.000 dòng | Partial Commit + BaoCaoDongLoi.xlsx (gồm check VAL-17). |
| **10** | **Excel danh mục GV / CBNV** | CV.PĐT / IT | .xlsx (OOXML) | <= 5MB, <= 1.000 dòng | Partial Commit; kiểm tra trùng mã & Email. |
| **11** | **Excel KQ Tuần SHCD, Khám SK** | Phòng CTSV | .xlsx (OOXML) | <= 10MB, <= 5.000 dòng | Partial Commit; tự tính điểm trừ M2 ĐRL. |
| **12** | **Excel SV tham gia hoạt động** | Phòng CTSV | .xlsx (OOXML) | <= 5MB, <= 2.000 dòng | Chặn trùng PK(MaHoatDong, MaSV) – BR-19. |
| **13** | **Excel Migration dữ liệu Go-live** | CV.PĐT, CTSV, KT | .xlsx (OOXML) | <= 20MB, <= 20.000 dòng | Chỉ mở giai đoạn Cut-over; IT khóa sau nghiệm thu. |

## 8.2. Chỉ số định lượng Quy mô, Hiệu năng, SLA và RPO / RTO

| Nhóm chỉ số | Thông số định lượng bắt buộc | Căn cứ & Giải thích |
| --- | --- | --- |
| **1. Quy mô dữ liệu & Người dùng** | 15.000–20.000 SV Active (~30.000 cựu SV lưu trữ); 600–800 GV; 100–150 CBNV; 800–1.200 LHP/kỳ chính. | Căn cứ giới hạn nạp Excel 5.000 dòng (SV/SHCD), 1.000 dòng (GV/CBNV) và đánh Index. |
| **2. Tải đồng thời (CCU & RPS)** | Ngày thường: 300–500 CCU. Giờ cao điểm ĐKHP: 2.000–3.000 CCU (chia khung theo khóa), ~300–500 RPS. | Đảm bảo RowVersion + RCSI xử lý 0 Deadlock và 0 vượt sĩ số. |
| **3. Thời gian phản hồi P95** | Tra cứu TKB/Điểm/PDF: < 1.5s; ĐKHP/Hủy: < 2.0s (cao điểm < 3.0s); Batch xét 5.000 SV: < 60s. | Tiêu chí Pass/Fail khi kiểm thử chịu tải JMeter/k6 (AC-26). |
| **4. Độ khả dụng (Availability SLA)** | Kỳ thường: >= 99.5% (bảo trì 00:00–04:00 UTC+07). Cao điểm ĐKHP/công bố điểm: >= 99.9% (cấm bảo trì 06:00–22:00). | Đảm bảo vận hành liên tục trên Mobile và Desktop. |
| **5. Khôi phục thảm họa (RPO/RTO)** | RPO <= 15 phút (Full 01:00 hằng ngày + Log Backup mỗi 15p + Snapshot trước mốc nhạy cảm). RTO <= 2 giờ. | Mất tối đa <= 15p giao dịch và khôi phục hệ thống trong <= 2h. |

## 8.3. Ma trận Trình duyệt và Thiết bị Tối thiểu được Hỗ trợ (NFR-03)

| Nhóm thiết bị | Đối tượng sử dụng | Yêu cầu tối thiểu được hỗ trợ |
| --- | --- | --- |
| **1. Desktop / Laptop** | Toàn bộ 10 tác nhân (bắt buộc cho Khối Quản trị, Khoa, IT) | Windows 10/11 (64-bit), macOS 12+, Ubuntu 20.04+; Chrome/Edge/Firefox 115+, Safari 16+; RAM >= 4GB (KN 8GB); màn hình >= 1280×720 px. |
| **2. Smartphone (Mobile Web)** | Sinh viên, Giảng viên, CVHT | Android 10.0+ (Chrome Mobile/Samsung Internet), iOS 15.0+ (Safari/Chrome iOS); Responsive từ Viewport >= 360 px. |
| **3. Máy tính bảng (Tablet)** | Ban Giám hiệu, Giảng viên / CVHT | iPadOS 15.0+ (Safari), Android Tablet 10.0+ (Chrome); khung nhìn >= 768×1024 px, hỗ trợ xoay ngang/dọc. |
| **4. Mạng & Trình đọc tệp** | Toàn bộ 10 tác nhân | 4G/LTE hoặc Wi-Fi/LAN >= 5 Mbps; bật JavaScript & First-party Cookie; Built-in PDF Viewer; Excel 2016+ / LibreOffice / Google Sheets. |

# 9. GIẢ ĐỊNH VÀ RÀNG BUỘC DỰ ÁN (ASSUMPTIONS AND CONSTRAINTS)

## 9.1. Các giả định của dự án (Assumptions)

- **Giả định 1 – Bàn giao danh mục Giảng viên từ Phòng Nhân sự:** Phòng Nhân sự quản lý hồ sơ nhân sự gốc bên ngoài và định kỳ đầu mỗi học kỳ xuất file Excel chuẩn bàn giao cho Phòng Đào tạo nạp đồng bộ trước khi mở lớp.
- **Giả định 2 – Hạ tầng Email trường sẵn sàng:** Mọi Sinh viên, Giảng viên và CBNV đều được cấp sẵn Email trường (@stu.edu.vn) hợp lệ để nhận mã OTP 6 số khôi phục mật khẩu.
- **Giả định 3 – Văn bản thông báo chuẩn hóa PDF:** Toàn bộ thông báo và quyết định học vụ đều được xuất sang tệp .pdf chính thức trước khi đăng lên Khung thông báo.
- **Giả định 4 – Phối hợp niêm phong vật lý túi bài thi giấy:** Quy trình dọc phách trên phần mềm vận hành đồng bộ với niêm phong túi bài thi giấy tại Phòng Đào tạo để rút bài theo Số phách khi phúc khảo.
- **Giả định 5 – Làm sạch và nghiệm thu dữ liệu lịch sử trước Go-live:** Phòng Đào tạo, CTSV và Kế toán chịu trách nhiệm trích xuất, làm sạch dữ liệu các khóa đang học (năm 2, 3, 4) để nạp theo quy trình 6 bước FR-PDT-05 và ký biên bản nghiệm thu khớp 100% CPA tích lũy.

## 9.2. Các ràng buộc bắt buộc (Constraints)

- **Ràng buộc 1 – Cơ chế tài khoản, Khóa chỉ đọc Hồ sơ SV & Quy chuẩn MSSV:** Không mở tự đăng ký tài khoản và không khóa tạm 15 phút (dùng IP Rate-Limit 10 lỗi/phút/IP). Hồ sơ SV khóa Read-only 100%; mã SV khi tạo mới/import phải khớp quy chuẩn Bậc/Hệ + Mã số Khoa + 2 số cuối Niên khóa (DH523xxxxx).
- **Ràng buộc 2 – Kiểm tra đúng 3 điều kiện khi đăng ký tín chỉ:** Chỉ kiểm tra 3 điều kiện (còn chỗ, không trùng lịch/môn, không vượt trần 30/15 TC) và tuyệt đối không kiểm tra môn tiên quyết ở bước ĐKHP.
- **Ràng buộc 3 – Đối soát 24h LV, Hạn chót theo loại kỳ & Múi giờ UTC+07:00:** Cố định UTC+07:00. Hạn HP kỳ Chính >= chốt sổ + 14 ngày, kỳ Hè >= + 5 ngày. Kế toán đối soát trong 24 giờ làm việc hành chính (trừ T7, CN, Lễ); nộp <= 23:59:59 không bị khóa cổng.
- **Ràng buộc 4 – Bất kiêm nhiệm, Làm tròn điểm & Độc lập học kỳ cho Luận văn / Tốt nghiệp:** Mọi phê duyệt trọng yếu bắt buộc NguoiDuyet != NguoiLap. Điểm hệ 10 chỉ làm tròn 1 số thập phân khi chữ số thứ 2 >= 5. Đợt Khóa luận (mặc định 02 đợt/năm: Tháng 5 & Tháng 11, mở rộng linh hoạt DotSo 1..12) và Đợt Xét Tiền TN / Xét Tốt nghiệp vận hành độc lập với Học kỳ và đọc ngưỡng động theo Niên khóa trên Chương trình khung.

# 10. BẢNG THUẬT NGỮ CHUYÊN NGÀNH (GLOSSARY)

| Thuật ngữ / Từ viết tắt | Định nghĩa chuẩn hóa trong phạm vi tài liệu BRD v2.6 |
| --- | --- |
| **Khung thông báo PDF** | Bảng tin 2 tab (Phòng Đào tạo và Khoa), mỗi thông báo là tiêu đề gắn liên kết mở trực tiếp tệp .pdf chính thức. |
| **Dọc phách / Số phách** | Xáo trộn ngẫu nhiên bài thi trong Túi bài thi và sinh mã ẩn danh (Số phách) che giấu tuyệt đối MSSV và Họ tên với giảng viên chấm thi. |
| **Ghép phách** | Thao tác của CV.PĐT sau khi khóa điểm túi phách để ánh xạ ngược điểm từ Số phách về MSSV, tính điểm tổng kết và công bố. |
| **Đối soát VietQR (24h LV)** | Kế toán đối chiếu MaThamChieuQR và ảnh biên lai với sao kê ngân hàng để bấm xác nhận gạch nợ trong vòng 24 giờ làm việc hành chính (trừ T7, CN, ngày Lễ theo UTC+07:00). |
| **Điểm sàn ĐRL (70 điểm)** | Mức điểm nền đầu kỳ 70đ; quá hạn C1 không tự chấm thì kết chuyển mặc định = CLAMP(70 − M2 + M3, 0, 100). |
| **Ngày CTXH** | Quỹ ngày Công tác xã hội tích lũy cộng dồn toàn khóa; ngưỡng đạt tối thiểu được cấu hình động theo Niên khóa trên Chương trình khung (mặc định >= 10.0 ngày). |
| **Xét tiền tốt nghiệp & Cờ Đạt tiền TN** | Tiến trình chạy độc lập học kỳ (trước các đợt Khóa luận định kỳ Tháng 5 & Tháng 11 hoặc đợt bổ sung DotSo 1..12) lọc SV đạt bộ ngưỡng động trên CTK của niên khóa (mặc định >= 80% TC, nợ <= 08 TC, CPA >= 2.00 và đạt môn tiên quyết KL) để bật Cờ Đạt tiền tốt nghiệp. |
| **Đợt Khóa luận (Mặc định T5/T11 – Linh hoạt 1..12)** | Mở mặc định 02 đợt định kỳ hằng năm (Đợt 1: 01/05, Đợt 2: 01/11) và hỗ trợ mở rộng linh hoạt tối đa 12 đợt/năm (DotSo 1..12) khi có đợt bổ sung, vận hành độc lập hoàn toàn với Học kỳ. |
| **Đợt Xét Tốt nghiệp (Độc lập học kỳ)** | Đợt chạy xét công nhận tốt nghiệp theo năm/mã đợt (VD: DOT_TN_2027_01), không phụ thuộc Học kỳ, đối chiếu động 4 điều kiện theo Niên khóa SV và lưu ảnh chụp NguongApDungJSON. |
| **GPA / CPA** | GPA: Điểm trung bình chung học kỳ (thang 4). CPA: Điểm trung bình tích lũy toàn khóa (thang 4, luôn lấy điểm cao nhất mỗi môn kể cả Khóa luận). |
| **RowVersion** | Cơ chế đánh dấu phiên bản dòng dữ liệu trong SQL Server (kiểm tra qua Java Core API / JDBC) để phát hiện và chặn xung đột khi nhiều sinh viên cùng bấm đăng ký vào chỗ trống cuối cùng của lớp học phần. |
| **Nhật ký kiểm toán (AUDIT_LOG)** | Bảng nhật ký Append-only (chỉ ghi thêm), lưu Người lập, Người duyệt, Thời điểm UTC+07, Dữ liệu cũ, Dữ liệu mới và Lý do. |
| **Tiết thực dạy** | Đơn vị chuẩn tính khối lượng giảng dạy phục vụ quyết toán thù lao theo học vị (không dùng 'giờ giảng', 'giờ dạy'). |
| **Biên lai điện tử (BM-FIN-01)** | Tệp PDF biên lai thu học phí/BHYT/BHTN tự nguyện hệ thống xuất tự động khi Kế toán xác nhận thu (không dùng thuật ngữ E-Invoice). |
| **Mức học bổng vs Xếp loại ĐRL** | Học bổng (Xuất sắc/Giỏi/Khá) so sánh GPA với ngưỡng điểm số ĐRL (>=90/>=80/>=70); Xếp loại ĐRL có 6 mức riêng (Xuất sắc, Tốt, Khá, TB, Yếu, Kém). |
| **Học kỳ chính** | Học kỳ có Loại kỳ là Chính (phân biệt Học kỳ Hè); chỉ kỳ Chính được tính xét Cảnh báo học vụ, Buộc thôi học và Học bổng. |
| **Khóa cổng quá hạn học phí** | Cờ CoKhoaCongHocPhi (không phải trạng thái TK) bật lúc 00:00 sau hạn chót nếu còn nợ chưa nộp đúng hạn (hoặc Từ chối sau hạn); SV chỉ vào được Tài chính và Đăng xuất. |
| **Bản cam kết học phí** | Mẫu giấy in sẵn tại phòng thi do SV còn nợ ký tay nộp CBCT (hệ thống không lưu); công nợ không gây Cấm thi, danh sách thi in đậm cờ 'Cần làm bản cam kết'. |
| **Thanh toán đúng hạn / Quá hạn đối soát** | Đúng hạn: gửi biên lai <= 23:59:59 Ngày hạn chót. Quá hạn đối soát: giao dịch Chờ đối soát quá 24 giờ làm việc hành chính chưa được Kế toán xử lý. |
| **CBNV** | Cán bộ nhân viên phòng ban (7 Role nhân viên) do Phòng IT nạp hồ sơ tối thiểu để cấp tài khoản. |
| **RPO / RTO** | RPO <= 15 phút (mất dữ liệu tối đa nhờ Log Backup 15p). RTO <= 2 giờ (thời gian khôi phục tối đa). |
| **Migration 6 bước (Cut-over)** | Quy trình nạp dữ liệu lịch sử 6 bước trước Go-live (FR-PDT-05, BR-25) cho các khóa đang học và đối soát khớp 100% CPA cũ. |
