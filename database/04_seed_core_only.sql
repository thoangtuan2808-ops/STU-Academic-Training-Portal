/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - CLEAN CORE-ONLY BOOTSTRAP SEED (NO DEMO DATA)
  File:        database/04_seed_core_only.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  References:  ERD v7.1 (37 Tables - 62 FKs), FRS v1.2 Final (Table 1.5 - 68 MaQuyen),
               database/02_ddl_37tables_62fks.sql, database/04_seed_rbac_and_demo_data.sql

  MỤC ĐÍCH:
    Khởi tạo cơ sở dữ liệu tinh khiết (0 dữ liệu demo) để tự nạp dữ liệu thật
    từ đầu qua Cổng 2 Quản trị & chức năng Import Excel.
    Tổng số bản ghi chèn: 199 dòng trên 6 bảng lõi; 31 bảng còn lại = 0 dòng:
      - dbo.VAI_TRO            :  10 bản ghi (100% nguyên bản chuẩn)
      - dbo.QUYEN_HAN          :  68 bản ghi (100% nguyên bản chuẩn)
      - dbo.VAI_TRO_QUYEN_HAN  : 118 bản ghi (100% nguyên bản chuẩn)
      - dbo.TAI_KHOAN          :   1 bản ghi (duy nhất IT_ADMIN)
      - dbo.TAI_KHOAN_VAI_TRO  :   1 bản ghi (IT_ADMIN -> ROLE_ADMIN_IT)
      - dbo.CAN_BO_NHAN_VIEN   :   1 bản ghi (hồ sơ gốc tối thiểu cho IT_ADMIN)

  GIẢI TRÌNH RÀNG BUỘC KHÓA NGOẠI (62 FK) & TƯƠNG THÍCH CỔNG 2 MVC:
    1. Bảng dbo.TAI_KHOAN có 0 FK (là bảng cha gốc).
    2. Bảng dbo.TAI_KHOAN_VAI_TRO có 2 FK bắt buộc tới dbo.TAI_KHOAN và dbo.VAI_TRO.
    3. Bảng dbo.CAN_BO_NHAN_VIEN có 2 FK:
       - MaCBNV -> dbo.TAI_KHOAN(MaTaiKhoan) (NOT NULL)
       - MaKhoa -> dbo.KHOA(MaKhoa) (NULLABLE — chỉ bắt buộc với Giáo vụ Khoa BR-04)
       Lý do chèn đúng 1 bản ghi tối thiểu cho IT_ADMIN (với MaKhoa = NULL):
       - Không cần chèn bất kỳ bản ghi demo nào vào bảng dbo.KHOA.
       - Khi đăng nhập Cổng 2 bằng IT_ADMIN, AuthController chuyển thẳng tới
         SystemAdmin/Index (GET /api/v1/admin/overview): StaffAccountDao.listStaff()
         truy vấn INNER JOIN CAN_BO_NHAN_VIEN <-> TAI_KHOAN để hiển thị danh sách
         CBNV, modal gán đa vai trò (#multiRoleModal), cập nhật hồ sơ IT_ADMIN và
         cơ chế bảo vệ anti-lockout trên giao diện (@if (s.MaCBNV != "IT_ADMIN")).
       - AuthDao.findAccountForAuth() trả về đầy đủ HoTen, PhongBan, TrangThaiCongTac
         thay vì null/fallback.
    4. Không có bất kỳ bảng danh mục nào khác bắt buộc phải có dữ liệu để đăng nhập
       và mở trang chủ Cổng 2 (SystemAdmin/Index) không bị lỗi 500/null.

  THÔNG TIN ĐĂNG NHẬP KHỞI TẠO:
    - Tài khoản : IT_ADMIN
    - Mật khẩu  : Stu@2026
    - Hash      : $2a$10$YDFaTXeIbf.6tbSDXKxDvuLFBJPL4i.rciAM0.lmVY3diZqEf0DIm
                  (BCrypt cost 10, tương thích 100% jBCrypt 0.4)
    - Vai trò   : ROLE_ADMIN_IT (Quản trị viên Hệ thống - IT)

  THỨ TỰ CHẠY SQL (Bằng tài khoản sa / Windows Auth có quyền sysadmin):
    -- (Nếu muốn xóa sạch DB cũ để khởi tạo tinh khiết hoàn toàn)
    -- sqlcmd -S localhost -E -Q "IF DB_ID(N'STU_AcademicPortalDB') IS NOT NULL BEGIN ALTER DATABASE [STU_AcademicPortalDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [STU_AcademicPortalDB]; END"
    sqlcmd -S localhost -E -f 65001 -i database\01_create_database.sql
    sqlcmd -S localhost -E -f 65001 -i database\02_ddl_37tables_62fks.sql
    sqlcmd -S localhost -E -f 65001 -i database\03_triggers_and_security.sql
    sqlcmd -S localhost -E -f 65001 -i database\04_seed_core_only.sql
    (Lưu ý: Script này KHÔNG làm thay đổi quyền của login/user [stu_api_user] đã
    được cấp ở bước 03_triggers_and_security.sql.)

  ==============================================================================
  HƯỚNG DẪN NHANH 3 BƯỚC DỌN KÈM SAU KHI CHẠY SCRIPT SQL NÀY:
  ==============================================================================
    BƯỚC 1 — Dọn sạch tệp vật lý cũ trong thư mục Private Storage (giữ lại thư mục rỗng):
      Chạy lệnh PowerShell sau để xóa toàn bộ tệp PDF/ảnh/báo cáo/backup cũ trong
      7 thư mục con (avatars, backups, imports, notifications, reports, sensitive, syllabi):
        Get-ChildItem -Path "D:\STU-Academic-Training-Portal\private-storage" -File -Recurse | Remove-Item -Force

    BƯỚC 2 — Khởi động lại (Restart) Apache Tomcat 9:
      Khởi động lại Tomcat 9 (<TOMCAT_HOME>\bin\shutdown.bat rồi startup.bat) để:
        - Xả sạch cache bộ nhớ trong Java Core API (AnalyticsService cache 30s,
          SessionSecurityStore JWT/rate-limit, MigrationService.lockedCache,
          FileStorageService.generatedReportOwners) và làm mới pool HikariCP.
      (Lưu ý vận hành: Khi Tomcat 9 chạy lại với scheduler.enabled=true trong
      application.properties, Job 4 của PortalSchedulerListener sau 60 giây sẽ tự
      động tạo tối đa 2 đợt KHOA_LUAN_TOT_NGHIEP mặc định Tháng 5 & Tháng 11 cho
      năm hiện hành nếu chưa tồn tại — đây là hành vi định kỳ chuẩn theo UC-42.)

    BƯỚC 3 — Lưu ý khi cần chạy bộ kiểm thử tích hợp StuPortalIntegrationTests.java
             (hoặc database/05_verify_schema.sql):
      Bộ kiểm thử tích hợp phụ thuộc 16 tài khoản và dữ liệu demo cố định
      (LHP_CS315_01, DH52403110, TUI_261_CS301_01...). Khi cần chạy test tích hợp,
      hãy reset sạch DB (DROP DATABASE -> 01 -> 02 -> 03) rồi nạp lại bằng tệp chuẩn:
        sqlcmd -S localhost -E -f 65001 -i database\04_seed_rbac_and_demo_data.sql
      (TUYỆT ĐỐI giữ nguyên database/04_seed_rbac_and_demo_data.sql cho mục đích này.)
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;
GO

-- Kiểm tra an toàn: Chỉ cho phép chạy trên CSDL sạch (chưa có dữ liệu RBAC/Tài khoản cũ)
-- nhằm tránh trộn lẫn dữ liệu demo cũ với dữ liệu lõi sạch.
IF EXISTS (SELECT 1 FROM dbo.VAI_TRO)
   OR EXISTS (SELECT 1 FROM dbo.QUYEN_HAN)
   OR EXISTS (SELECT 1 FROM dbo.TAI_KHOAN)
BEGIN
    THROW 50090, N'[04-CORE] CSDL STU_AcademicPortalDB đã chứa dữ liệu cũ. Vui lòng chạy lại từ bước DROP DATABASE -> 01_create_database.sql -> 02_ddl_37tables_62fks.sql -> 03_triggers_and_security.sql trước khi thực thi 04_seed_core_only.sql.', 1;
END

DECLARE @BcryptStu2026 VARCHAR(255) = '$2a$10$YDFaTXeIbf.6tbSDXKxDvuLFBJPL4i.rciAM0.lmVY3diZqEf0DIm';

/*------------------------------------------------------------------------------
  CẤU HÌNH CỜ BẮT BUỘC ĐỔI MẬT KHẨU LẦN ĐĂNG NHẬP ĐẦU (CoBatBuocDoiMatKhau):
  - Lưu ý tên cột thực tế trong DDL (02_ddl_37tables_62fks.sql) là [CoDoiMK].
  - Logic trong Java Backend (AuthService.java): forceChangePassword = !CoDoiMK.
      * @CoDoiMK = 1  --> Không ép đổi mật khẩu ngay (forceChangePassword = false).
      * @CoDoiMK = 0  --> Tương đương CoBatBuocDoiMatKhau = 1 (forceChangePassword = true),
                          buộc IT_ADMIN đổi mật khẩu ngay lần đăng nhập đầu tiên.
------------------------------------------------------------------------------*/
DECLARE @CoDoiMK BIT = 1; -- Đổi thành 0 nếu muốn buộc IT_ADMIN đổi mật khẩu ngay lần đăng nhập đầu

BEGIN TRANSACTION;

PRINT N'[04-CORE] 1. Seeding 10 VAI_TRO, 68 QUYEN_HAN & 118 VAI_TRO_QUYEN_HAN (100% RBAC chuẩn)...';

/*------------------------------------------------------------------------------
  1A. 10 VAI_TRO (Y hệt 04_seed_rbac_and_demo_data.sql - SRS v1.2 Table 2.2)
------------------------------------------------------------------------------*/
INSERT INTO dbo.VAI_TRO (MaRole, TenVaiTro, MoTa, TrangThai) VALUES
('ROLE_SINHVIEN',      N'Sinh viên',                     N'Cổng học tập SV (Mobile/PC): ĐKHP, TKB, bảng điểm, VietQR, ĐRL C1, chứng chỉ & KLTN', N'Đang áp dụng'),
('ROLE_GIANGVIEN',     N'Giảng viên bộ môn',             N'Giảng dạy, điểm danh, báo nghỉ - dạy bù, nhập QT/GK, chấm phách ẩn danh & KLTN',    N'Đang áp dụng'),
('ROLE_CVHT',          N'Cố vấn học tập',                N'Kế thừa quyền GV; theo dõi tiến độ lớp chủ nhiệm & rà soát/duyệt ĐRL Cấp 2',        N'Đang áp dụng'),
('ROLE_GIAOVUKHOA',    N'Giáo vụ Khoa / Bộ môn',         N'Thông báo cấp Khoa, đề cương, phân công GV, đề cử khảo thí & tổ chức Khóa luận',    N'Đang áp dụng'),
('ROLE_DAOTAO_CV',     N'Chuyên viên Phòng Đào tạo',     N'Vận hành học vụ, hồ sơ SV/GV, CT Khung, mở lớp, khảo thí, hậu kiểm CC & xét TN',    N'Đang áp dụng'),
('ROLE_DAOTAO_TRUONG', N'Trưởng Phòng Đào tạo',          N'Phê duyệt bất kiêm nhiệm (hủy lớp, sửa điểm, trạng thái SV) & thẩm định học vụ',    N'Đang áp dụng'),
('ROLE_KETOAN',        N'Phòng Kế toán – Tài chính',     N'Cấu hình biểu phí, đối soát VietQR 24h LV, xử lý hoàn phí & quyết toán thù lao',    N'Đang áp dụng'),
('ROLE_CTSV',          N'Phòng Công tác Sinh viên',      N'Điểm sàn 70đ, SHCD/SK/Cư trú, CTXH, duyệt BHYT/miễn giảm CS & chốt ĐRL Cấp 3',      N'Đang áp dụng'),
('ROLE_BANGIAMHIEU',   N'Ban Giám hiệu',                 N'Dashboard BI điều hành toàn trường & phê duyệt ban hành Quyết định cấp Trường',       N'Đang áp dụng'),
('ROLE_ADMIN_IT',      N'Quản trị viên Hệ thống (IT)',   N'Quản trị CBNV, cấp TK hàng loạt, RBAC 4 bảng, khóa Migration, Audit Log & Backup',  N'Đang áp dụng');

/*------------------------------------------------------------------------------
  1B. 68 QUYEN_HAN (Y hệt 04_seed_rbac_and_demo_data.sql - FRS v1.2 Table 1.5)
------------------------------------------------------------------------------*/
INSERT INTO dbo.QUYEN_HAN (MaQuyen, TenQuyen, NhomChucNang, MoTa) VALUES
-- P1 - Tài khoản, RBAC & Thông báo (12)
('AUTH_SELF_PWD',              N'Đổi / Quên mật khẩu cá nhân',                     N'P1 – Tài khoản, RBAC & Thông báo', N'AUTH-01: Đổi mật khẩu & khôi phục OTP qua Email trường'),
('USER_CBNV_MANAGE',           N'Quản lý danh mục CBNV',                           N'P1 – Tài khoản, RBAC & Thông báo', N'AUTH-02: Thêm, sửa, import danh mục CBNV'),
('USER_BULK_CREATE',           N'Cấp tài khoản hàng loạt SV/GV',                   N'P1 – Tài khoản, RBAC & Thông báo', N'AUTH-02: Tiếp nhận YEU_CAU_CAP_TK & kích hoạt tài khoản'),
('RBAC_ROLE_MANAGE',           N'Quản trị Vai trò & Ma trận Quyền',                N'P1 – Tài khoản, RBAC & Thông báo', N'AUTH-02: Cấu hình RBAC 4 bảng & gán vai trò kiêm nhiệm'),
('AUDIT_VIEW',                 N'Tra cứu Nhật ký kiểm toán (Chỉ đọc)',             N'P1 – Tài khoản, RBAC & Thông báo', N'AUTH-03: Xem AUDIT_LOG bất biến'),
('BACKUP_MANAGE',              N'Sao lưu & Phục hồi CSDL',                         N'P1 – Tài khoản, RBAC & Thông báo', N'AUTH-03: Vận hành Snapshot/Full Backup CSDL'),
('NOTI_VIEW',                  N'Xem Khung thông báo PDF',                         N'P1 – Tài khoản, RBAC & Thông báo', N'NOTI-01/02: Tra cứu thông báo cấp Trường & cấp Khoa'),
('NOTI_SCHOOL_MANAGE',         N'Đăng / Ẩn Thông báo Cấp Trường',                  N'P1 – Tài khoản, RBAC & Thông báo', N'NOTI-01: Đăng/cập nhật/ẩn thông báo PDF cấp Trường'),
('NOTI_FACULTY_MANAGE',        N'Đăng / Ẩn Thông báo Cấp Khoa',                    N'P1 – Tài khoản, RBAC & Thông báo', N'NOTI-02: Đăng/ẩn thông báo PDF khóa cứng theo MaKhoa'),
('MIG_IMPORT',                 N'Nạp dữ liệu lịch sử 6 bước',                      N'P1 – Tài khoản, RBAC & Thông báo', N'MIG-01: Import dữ liệu chuyển đổi Go-live 6 bước'),
('MIG_APPROVE',                N'Nghiệm thu chuyển đổi Go-live',                   N'P1 – Tài khoản, RBAC & Thông báo', N'MIG-01: Trưởng P.ĐT đối soát CPA & xác nhận nghiệm thu'),
('MIG_LOCK',                   N'Khóa vĩnh viễn công cụ Migration',                N'P1 – Tài khoản, RBAC & Thông báo', N'MIG-01: IT khóa cứng Migration sau Go-live'),

-- P2 - Hồ sơ Sinh viên & Giảng viên (7)
('SV_PROFILE_SELF_VIEW',       N'SV xem hồ sơ cá nhân (Read-only)',                N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-01: Sinh viên xem lý lịch & khóa học chỉ đọc 100%'),
('SV_PROFILE_VIEW',            N'Tra cứu hồ sơ Sinh viên',                         N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-01: Tra cứu danh sách & tiến độ SV theo phạm vi'),
('SV_PROFILE_MANAGE',          N'Quản lý & Import Hồ sơ gốc SV',                   N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-01: Thêm/sửa/import Excel SV kèm VAL-17'),
('SV_STATUS_REQUEST',          N'Lập yêu cầu sửa tay Trạng thái SV',               N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-02: CV.ĐT lập tờ trình sửa trạng thái học vụ'),
('SV_STATUS_APPROVE',          N'Phê duyệt sửa tay Trạng thái SV (BKN)',           N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-02: TP.ĐT duyệt bất kiêm nhiệm sửa trạng thái SV'),
('GV_PROFILE_SELF_VIEW',       N'GV xem hồ sơ cá nhân',                            N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-03: Giảng viên xem hồ sơ cá nhân'),
('GV_PROFILE_MANAGE',          N'Đồng bộ & Quản lý danh mục GV',                   N'P2 – Hồ sơ Sinh viên & Giảng viên', N'PROF-03: CV.ĐT nạp & đồng bộ danh mục GV từ Nhân sự'),

-- P3 - Danh mục Đào tạo nền & Chương trình khung (8)
('MASTER_VIEW',                N'Tra cứu danh mục đào tạo nền',                    N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: Xem Khoa, Ngành, Môn học, CT Khung, Học kỳ'),
('MASTER_ORG_MANAGE',          N'Quản lý Khoa, Ngành & Lớp HC',                    N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: CRUD mềm Khoa (MaSoKhoa), Ngành, Lớp HC'),
('MASTER_CVHT_ASSIGN',         N'Phân công & Chuyển đổi CVHT',                     N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: Gán/đổi CVHT & chuyển giao phiếu ĐRL C2'),
('MASTER_ROOM_HOLIDAY_MANAGE', N'Quản lý Phòng học & Lịch nghỉ Lễ',                N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: Quản lý phòng học & LichNghiLeJSON'),
('MASTER_COURSE_MANAGE',       N'Quản lý Môn học',                                 N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: Quản lý học phần, tín chỉ & hệ số học phí'),
('MASTER_SYLLABUS_MANAGE',     N'Cập nhật Đề cương PDF & Tỷ trọng',                N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-02: GVK cập nhật đề cương PDF & tỷ trọng =100%'),
('MASTER_CTK_MANAGE',          N'Quản lý Phiên bản Chương trình khung',            N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: Tạo/nhân bản CTK kèm 5 ngưỡng TN (BR-24)'),
('MASTER_SEMESTER_CC_MANAGE',  N'Quản lý Học kỳ & DM Chứng chỉ ĐR',                N'P3 – Danh mục Đào tạo nền & CT Khung', N'PLAN-01: Cấu hình Học kỳ & Chứng chỉ theo Niên khóa'),

-- P4 - Mở lớp, TKB, Dạy bù & ĐKHP (8)
('LHP_OPEN_SCHEDULE',          N'Mở LHP, Xếp phòng & TKB',                         N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'PLAN-03: Mở lớp học phần & kiểm tra xung đột BR-07'),
('LHP_ASSIGN_GV',              N'Phân công GV giảng dạy LHP',                      N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'PLAN-02: Giáo vụ Khoa phân công giảng viên đứng lớp'),
('DAYBU_REQUEST',              N'Lập phiếu Báo nghỉ – Dạy bù',                     N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'PLAN-04: GV lập phiếu báo nghỉ và đề xuất dạy bù'),
('DAYBU_APPROVE',              N'Phê duyệt phiếu Báo nghỉ – Dạy bù',               N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'PLAN-04: CV.ĐT kiểm tra phòng trống & duyệt dạy bù'),
('DKHP_PERIOD_CONFIG',         N'Cấu hình 2 Đợt ĐKHP & Chốt sổ',                   N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'PLAN-03: Cấu hình 2 đợt ĐKHP & chốt sổ công nợ'),
('DKHP_REGISTER_SELF',         N'SV đăng ký & hủy học phần',                       N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'REG-01: Đăng ký/hủy học phần 3 ĐK + RowVersion'),
('LHP_CANCEL_REQUEST',         N'Lập tờ trình Hủy lớp / Mở đặc thù',               N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'REG-02: CV.ĐT lập tờ trình xử lý lớp thiếu sĩ số'),
('LHP_CANCEL_APPROVE',         N'Phê duyệt Hủy lớp / Mở đặc thù (BKN)',            N'P4 – Mở lớp, TKB, Dạy bù & ĐKHP', N'REG-02: TP.ĐT duyệt hủy lớp/mở đặc thù bất kiêm nhiệm'),

-- P5 - Tài chính, BHYT, VietQR & Thù lao (8)
('FIN_FEE_CONFIG',             N'Cấu hình Biểu phí TC, BHYT/BHTN & Thù lao',       N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'FIN-01: Cấu hình đơn giá TC, BHYT, BHTN tự nguyện & thù lao'),
('BHYT_SUBMIT_SELF',           N'SV nộp ảnh thẻ BHYT địa phương',                  N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'CTSV-02: SV kê khai BHXH & tải ảnh thẻ BHYT'),
('BHYT_EXEMPT_APPROVE',        N'CTSV duyệt thẻ BHYT & Miễn giảm chính sách',      N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'CTSV-02: CTSV duyệt miễn thu BHYT & miễn giảm chính sách'),
('FIN_DEBT_SELF_VIEW',         N'SV xem bảng kê công nợ & chọn BHTN',              N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'FIN-02: Xem công nợ, bật/tắt BHTN tự nguyện & tải biên lai PDF'),
('FIN_VIETQR_SUBMIT',          N'SV tạo mã VietQR & gửi biên lai',                 N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'FIN-02: Sinh mã QR EMVCo & tải minh chứng chuyển khoản'),
('FIN_VIETQR_RECONCILE',       N'Kế toán đối soát VietQR 24h LV & gạch nợ',        N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'FIN-02: Xác nhận MaGDNganHang UNIQUE & xuất biên lai PDF'),
('FIN_REFUND_PROCESS',         N'Xử lý Phiếu Hoàn phí / Khấu trừ',                 N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'FIN-03: Khấu trừ kỳ sau hoặc chi hoàn tiền khi hủy lớp sau chốt'),
('FIN_PAYROLL_SETTLE',         N'Quyết toán thù lao Giảng viên',                   N'P5 – Tài chính, BHYT, VietQR & Thù lao', N'FIN-03: Tổng hợp tiết thực dạy + ca coi thi xuất Excel'),

-- P6 - Điểm danh, Khảo thí, Điểm & Phúc khảo (10)
('ATTENDANCE_MANAGE',          N'Điểm danh chuyên cần & Khóa buổi cuối',           N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'ACA-01: Điểm danh từng buổi (2 trễ=1 vắng KP) & khóa sổ'),
('GRADE_QTGK_MANAGE',          N'Nhập & Khóa Điểm QT, GK',                         N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-02: Nhập và khóa điểm quá trình, giữa kỳ'),
('EXAM_NOMINATE_GV',           N'GVK đề cử coi/chấm thi & Bàn giao đề',            N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-01: Đề cử cán bộ coi/chấm thi & xác nhận bàn giao đề'),
('EXAM_ROOM_PHACH_MANAGE',     N'Xét dự thi, Lập phòng, Dọc phách & Giao túi',     N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-01: Xét cấm thi >20%, lập phòng, sinh phách & giao chấm'),
('EXAM_PHACH_GRADE',           N'Chấm & Khóa điểm Túi phách ẩn danh',              N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-02: Chấm điểm theo số phách ẩn danh BR-13'),
('EXAM_MERGE_PUBLISH',         N'Ghép phách, Tính điểm TK & Công bố',              N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-03: Ghép phách, làm tròn HALF_UP & cập nhật CPA'),
('APPEAL_SUBMIT_SELF',         N'SV gửi Đơn phúc khảo (7 ngày)',                   N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-04: Gửi 1 đơn phúc khảo/môn trong 7 ngày'),
('APPEAL_PROCESS',             N'Xử lý & Chấm Đơn phúc khảo',                      N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-04: P.ĐT & Khoa tiếp nhận, chấm phúc khảo'),
('GRADE_UNLOCK_REQUEST',       N'Lập tờ trình Mở khóa Sửa điểm',                   N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-05: GV/CV.ĐT lập tờ trình sửa điểm kèm ảnh bài thi'),
('GRADE_UNLOCK_APPROVE',       N'Phê duyệt Mở khóa Sửa điểm (BKN)',                N'P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo', N'EXAM-05: TP.ĐT phê duyệt sửa điểm & ghi AUDIT_LOG'),

-- P7 - CTSV, ĐRL, Chứng chỉ, Khóa luận, Tốt nghiệp & BI (15)
('CTSV_DISCIPLINE_MANAGE',     N'Quản lý Điểm sàn 70đ, SHCD & Khám SK',            N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'CTSV-01: Khởi tạo điểm sàn 70đ & nạp SHCD/Khám SK/Cư trú'),
('CTSV_RESIDENCE_SUBMIT',      N'Khai báo / Kiểm tra Cư trú VNeID',                N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'CTSV-01: SV khai báo nội/ngoại trú kèm ảnh VNeID'),
('CTSV_ACTIVITY_MANAGE',       N'Quản lý Hoạt động phong trào & CTXH',             N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'CTSV-01: Tạo hoạt động & import DS cộng điểm M3/CTXH'),
('DRL_SELF_SUBMIT',            N'SV tự chấm ĐRL Cấp 1',                            N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'CTSV-03: SV tự đánh giá 5 tiêu chí ĐRL Cấp 1'),
('DRL_CVHT_APPROVE',           N'CVHT rà soát / duyệt ĐRL Cấp 2',                  N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'CTSV-03: CVHT trả về hoặc duyệt ĐRL Cấp 2'),
('DRL_CTSV_LOCK',              N'CTSV chốt ĐRL Cấp 3',                             N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'CTSV-03: CTSV chốt ĐRL Cấp 3 & xếp loại 6 mức'),
('CERT_SUBMIT_SELF',           N'SV nộp minh chứng Chứng chỉ QT',                  N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-01: SV nộp chứng chỉ quốc tế chuẩn đầu ra'),
('CERT_VERIFY_ISSUE',          N'Hậu kiểm Chứng chỉ QT & Sổ cấp nội bộ',           N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-01: CV.ĐT hậu kiểm CC quốc tế & lập sổ cấp CC nội bộ'),
('ACAD_EVAL_RUN',              N'Chạy Xét Học vụ, Học bổng & Tiền TN',             N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-02: Chạy batch CBHV, Thôi học, Học bổng & Tiền TN'),
('ACAD_EVAL_TPDT_APPROVE',     N'TP.ĐT duyệt / thẩm định Học vụ & TN',             N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-01/02: TP.ĐT duyệt CBHV/Tiền TN & thẩm định trình BGH'),
('ACAD_EVAL_BGH_DECIDE',       N'BGH phê duyệt Quyết định cấp Trường',             N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-01/02: BGH ký QĐ TN (đóng băng), CC nội bộ, HB, Thôi học'),
('THESIS_MANAGE',              N'Quản lý Đợt & Phân công Khóa luận',               N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-02: P.ĐT mở đợt KLTN (1..12) & GVK giao đề tài/HĐ'),
('THESIS_GV_GRADE',            N'Duyệt bảo vệ & Chấm 3 đầu điểm KL',               N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-02: GVHD duyệt bảo vệ & chấm 3 đầu điểm KLTN'),
('GRAD_EVAL_RUN',              N'Chạy Xét Công nhận Tốt nghiệp 4 ĐK',              N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'GRAD-02: Chạy batch xét TN 4 ĐK độc lập HK theo ngưỡng CTK'),
('DASHBOARD_BI_VIEW',          N'Xem Dashboard BI điều hành toàn trường',          N'P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI', N'EXEC-01: Theo dõi chỉ số điều hành thời gian thực');

/*------------------------------------------------------------------------------
  1C. VAI_TRO_QUYEN_HAN (118 ánh xạ — y hệt 04_seed_rbac_and_demo_data.sql)
------------------------------------------------------------------------------*/
INSERT INTO dbo.VAI_TRO_QUYEN_HAN (MaRole, MaQuyen) VALUES
-- 1. ROLE_SINHVIEN (12)
('ROLE_SINHVIEN', 'AUTH_SELF_PWD'),
('ROLE_SINHVIEN', 'NOTI_VIEW'),
('ROLE_SINHVIEN', 'SV_PROFILE_SELF_VIEW'),
('ROLE_SINHVIEN', 'MASTER_VIEW'),
('ROLE_SINHVIEN', 'DKHP_REGISTER_SELF'),
('ROLE_SINHVIEN', 'BHYT_SUBMIT_SELF'),
('ROLE_SINHVIEN', 'FIN_DEBT_SELF_VIEW'),
('ROLE_SINHVIEN', 'FIN_VIETQR_SUBMIT'),
('ROLE_SINHVIEN', 'APPEAL_SUBMIT_SELF'),
('ROLE_SINHVIEN', 'CTSV_RESIDENCE_SUBMIT'),
('ROLE_SINHVIEN', 'DRL_SELF_SUBMIT'),
('ROLE_SINHVIEN', 'CERT_SUBMIT_SELF'),

-- 2. ROLE_GIANGVIEN (10)
('ROLE_GIANGVIEN', 'AUTH_SELF_PWD'),
('ROLE_GIANGVIEN', 'NOTI_VIEW'),
('ROLE_GIANGVIEN', 'GV_PROFILE_SELF_VIEW'),
('ROLE_GIANGVIEN', 'MASTER_VIEW'),
('ROLE_GIANGVIEN', 'DAYBU_REQUEST'),
('ROLE_GIANGVIEN', 'ATTENDANCE_MANAGE'),
('ROLE_GIANGVIEN', 'GRADE_QTGK_MANAGE'),
('ROLE_GIANGVIEN', 'EXAM_PHACH_GRADE'),
('ROLE_GIANGVIEN', 'GRADE_UNLOCK_REQUEST'),
('ROLE_GIANGVIEN', 'THESIS_GV_GRADE'),

-- 3. ROLE_CVHT (12 - Generalization of ROLE_GIANGVIEN + SV_PROFILE_VIEW + DRL_CVHT_APPROVE)
('ROLE_CVHT', 'AUTH_SELF_PWD'),
('ROLE_CVHT', 'NOTI_VIEW'),
('ROLE_CVHT', 'GV_PROFILE_SELF_VIEW'),
('ROLE_CVHT', 'SV_PROFILE_VIEW'),
('ROLE_CVHT', 'MASTER_VIEW'),
('ROLE_CVHT', 'DAYBU_REQUEST'),
('ROLE_CVHT', 'ATTENDANCE_MANAGE'),
('ROLE_CVHT', 'GRADE_QTGK_MANAGE'),
('ROLE_CVHT', 'EXAM_PHACH_GRADE'),
('ROLE_CVHT', 'GRADE_UNLOCK_REQUEST'),
('ROLE_CVHT', 'DRL_CVHT_APPROVE'),
('ROLE_CVHT', 'THESIS_GV_GRADE'),

-- 4. ROLE_GIAOVUKHOA (10)
('ROLE_GIAOVUKHOA', 'AUTH_SELF_PWD'),
('ROLE_GIAOVUKHOA', 'NOTI_VIEW'),
('ROLE_GIAOVUKHOA', 'NOTI_FACULTY_MANAGE'),
('ROLE_GIAOVUKHOA', 'SV_PROFILE_VIEW'),
('ROLE_GIAOVUKHOA', 'MASTER_VIEW'),
('ROLE_GIAOVUKHOA', 'MASTER_SYLLABUS_MANAGE'),
('ROLE_GIAOVUKHOA', 'LHP_ASSIGN_GV'),
('ROLE_GIAOVUKHOA', 'EXAM_NOMINATE_GV'),
('ROLE_GIAOVUKHOA', 'APPEAL_PROCESS'),
('ROLE_GIAOVUKHOA', 'THESIS_MANAGE'),

-- 5. ROLE_DAOTAO_CV (28)
('ROLE_DAOTAO_CV', 'AUTH_SELF_PWD'),
('ROLE_DAOTAO_CV', 'NOTI_VIEW'),
('ROLE_DAOTAO_CV', 'NOTI_SCHOOL_MANAGE'),
('ROLE_DAOTAO_CV', 'MIG_IMPORT'),
('ROLE_DAOTAO_CV', 'SV_PROFILE_VIEW'),
('ROLE_DAOTAO_CV', 'SV_PROFILE_MANAGE'),
('ROLE_DAOTAO_CV', 'SV_STATUS_REQUEST'),
('ROLE_DAOTAO_CV', 'GV_PROFILE_MANAGE'),
('ROLE_DAOTAO_CV', 'MASTER_VIEW'),
('ROLE_DAOTAO_CV', 'MASTER_ORG_MANAGE'),
('ROLE_DAOTAO_CV', 'MASTER_CVHT_ASSIGN'),
('ROLE_DAOTAO_CV', 'MASTER_ROOM_HOLIDAY_MANAGE'),
('ROLE_DAOTAO_CV', 'MASTER_COURSE_MANAGE'),
('ROLE_DAOTAO_CV', 'MASTER_CTK_MANAGE'),
('ROLE_DAOTAO_CV', 'MASTER_SEMESTER_CC_MANAGE'),
('ROLE_DAOTAO_CV', 'LHP_OPEN_SCHEDULE'),
('ROLE_DAOTAO_CV', 'DAYBU_APPROVE'),
('ROLE_DAOTAO_CV', 'DKHP_PERIOD_CONFIG'),
('ROLE_DAOTAO_CV', 'LHP_CANCEL_REQUEST'),
('ROLE_DAOTAO_CV', 'EXAM_ROOM_PHACH_MANAGE'),
('ROLE_DAOTAO_CV', 'EXAM_MERGE_PUBLISH'),
('ROLE_DAOTAO_CV', 'APPEAL_PROCESS'),
('ROLE_DAOTAO_CV', 'GRADE_UNLOCK_REQUEST'),
('ROLE_DAOTAO_CV', 'CERT_VERIFY_ISSUE'),
('ROLE_DAOTAO_CV', 'ACAD_EVAL_RUN'),
('ROLE_DAOTAO_CV', 'THESIS_MANAGE'),
('ROLE_DAOTAO_CV', 'GRAD_EVAL_RUN'),
('ROLE_DAOTAO_CV', 'DASHBOARD_BI_VIEW'),

-- 6. ROLE_DAOTAO_TRUONG (11)
('ROLE_DAOTAO_TRUONG', 'AUTH_SELF_PWD'),
('ROLE_DAOTAO_TRUONG', 'NOTI_VIEW'),
('ROLE_DAOTAO_TRUONG', 'AUDIT_VIEW'),
('ROLE_DAOTAO_TRUONG', 'MIG_APPROVE'),
('ROLE_DAOTAO_TRUONG', 'SV_PROFILE_VIEW'),
('ROLE_DAOTAO_TRUONG', 'SV_STATUS_APPROVE'),
('ROLE_DAOTAO_TRUONG', 'MASTER_VIEW'),
('ROLE_DAOTAO_TRUONG', 'LHP_CANCEL_APPROVE'),
('ROLE_DAOTAO_TRUONG', 'GRADE_UNLOCK_APPROVE'),
('ROLE_DAOTAO_TRUONG', 'ACAD_EVAL_TPDT_APPROVE'),
('ROLE_DAOTAO_TRUONG', 'DASHBOARD_BI_VIEW'),

-- 7. ROLE_KETOAN (10)
('ROLE_KETOAN', 'AUTH_SELF_PWD'),
('ROLE_KETOAN', 'NOTI_VIEW'),
('ROLE_KETOAN', 'MIG_IMPORT'),
('ROLE_KETOAN', 'SV_PROFILE_VIEW'),
('ROLE_KETOAN', 'MASTER_VIEW'),
('ROLE_KETOAN', 'FIN_FEE_CONFIG'),
('ROLE_KETOAN', 'FIN_VIETQR_RECONCILE'),
('ROLE_KETOAN', 'FIN_REFUND_PROCESS'),
('ROLE_KETOAN', 'FIN_PAYROLL_SETTLE'),
('ROLE_KETOAN', 'DASHBOARD_BI_VIEW'),

-- 8. ROLE_CTSV (10)
('ROLE_CTSV', 'AUTH_SELF_PWD'),
('ROLE_CTSV', 'NOTI_VIEW'),
('ROLE_CTSV', 'MIG_IMPORT'),
('ROLE_CTSV', 'SV_PROFILE_VIEW'),
('ROLE_CTSV', 'MASTER_VIEW'),
('ROLE_CTSV', 'BHYT_EXEMPT_APPROVE'),
('ROLE_CTSV', 'CTSV_DISCIPLINE_MANAGE'),
('ROLE_CTSV', 'CTSV_ACTIVITY_MANAGE'),
('ROLE_CTSV', 'DRL_CTSV_LOCK'),
('ROLE_CTSV', 'DASHBOARD_BI_VIEW'),

-- 9. ROLE_BANGIAMHIEU (7)
('ROLE_BANGIAMHIEU', 'AUTH_SELF_PWD'),
('ROLE_BANGIAMHIEU', 'NOTI_VIEW'),
('ROLE_BANGIAMHIEU', 'AUDIT_VIEW'),
('ROLE_BANGIAMHIEU', 'SV_PROFILE_VIEW'),
('ROLE_BANGIAMHIEU', 'MASTER_VIEW'),
('ROLE_BANGIAMHIEU', 'ACAD_EVAL_BGH_DECIDE'),
('ROLE_BANGIAMHIEU', 'DASHBOARD_BI_VIEW'),

-- 10. ROLE_ADMIN_IT (8)
('ROLE_ADMIN_IT', 'AUTH_SELF_PWD'),
('ROLE_ADMIN_IT', 'NOTI_VIEW'),
('ROLE_ADMIN_IT', 'USER_CBNV_MANAGE'),
('ROLE_ADMIN_IT', 'USER_BULK_CREATE'),
('ROLE_ADMIN_IT', 'RBAC_ROLE_MANAGE'),
('ROLE_ADMIN_IT', 'AUDIT_VIEW'),
('ROLE_ADMIN_IT', 'BACKUP_MANAGE'),
('ROLE_ADMIN_IT', 'MIG_LOCK');

/*------------------------------------------------------------------------------
  2. DUY NHẤT 01 TÀI KHOẢN KHỞI TẠO HỆ THỐNG: IT_ADMIN (KHÔNG CÓ DỮ LIỆU DEMO)
------------------------------------------------------------------------------*/
PRINT N'[04-CORE] 2. Seeding single bootstrap administrator account [IT_ADMIN]...';

-- 2A. TAI_KHOAN (1 bản ghi duy nhất)
INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK)
VALUES ('IT_ADMIN', @BcryptStu2026, 'it.admin@stu.edu.vn', @CoDoiMK, 0, N'Đang hoạt động');

-- 2B. TAI_KHOAN_VAI_TRO (1 bản ghi: gán vai trò quản trị hệ thống cao nhất ROLE_ADMIN_IT)
INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, TrangThai)
VALUES ('IT_ADMIN', 'ROLE_ADMIN_IT', N'Đang áp dụng');

-- 2C. CAN_BO_NHAN_VIEN (1 bản ghi tối thiểu với MaKhoa = NULL để đăng nhập & mở trang chủ
--     SystemAdmin/Index trên Cổng 2 đầy đủ thông tin, tránh null và giữ anti-lockout UI)
INSERT INTO dbo.CAN_BO_NHAN_VIEN (MaCBNV, MaKhoa, HoTen, EmailTruong, PhongBan, ChucDanh, TrangThaiCongTac)
VALUES ('IT_ADMIN', NULL, N'Quản trị viên Hệ thống', 'it.admin@stu.edu.vn', N'Trung tâm Công nghệ Thông tin', N'Quản trị viên Hệ thống', N'Đang công tác');

COMMIT TRANSACTION;
PRINT N'[04-CORE] Completed 04_seed_core_only.sql successfully (199 core rows; 0 demo rows).';
GO

/*------------------------------------------------------------------------------
  3. KIỂM TRA NHANH SỐ BẢN GHI SAU KHI SEED (Chỉ đọc)
------------------------------------------------------------------------------*/
SELECT
    (SELECT COUNT(*) FROM dbo.VAI_TRO)           AS VaiTro_10,
    (SELECT COUNT(*) FROM dbo.QUYEN_HAN)         AS QuyenHan_68,
    (SELECT COUNT(*) FROM dbo.VAI_TRO_QUYEN_HAN) AS VaiTroQuyenHan_118,
    (SELECT COUNT(*) FROM dbo.TAI_KHOAN)         AS TaiKhoan_1,
    (SELECT COUNT(*) FROM dbo.TAI_KHOAN_VAI_TRO) AS TaiKhoanVaiTro_1,
    (SELECT COUNT(*) FROM dbo.CAN_BO_NHAN_VIEN)  AS CanBoNhanVien_1,
    (
        SELECT ISNULL(SUM(p.rows), 0)
        FROM sys.tables AS t
        INNER JOIN sys.partitions AS p ON p.object_id = t.object_id AND p.index_id IN (0, 1)
        WHERE t.schema_id = SCHEMA_ID(N'dbo')
          AND t.is_ms_shipped = 0
          AND t.name NOT IN (
              N'VAI_TRO', N'QUYEN_HAN', N'VAI_TRO_QUYEN_HAN',
              N'TAI_KHOAN', N'TAI_KHOAN_VAI_TRO', N'CAN_BO_NHAN_VIEN'
          )
    ) AS Other31Tables_0,
    CASE WHEN DATABASE_PRINCIPAL_ID(N'stu_api_user') IS NOT NULL THEN N'OK' ELSE N'MISSING' END AS StuApiUserStatus;
GO
