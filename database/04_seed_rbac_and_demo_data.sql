/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - PHASE 1: RBAC & DEMO DATA SEEDING
  File:        database/04_seed_rbac_and_demo_data.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  References:  FRS v1.2 Final (Table 1.5 - 68 MaQuyen), SRS v1.2 (Table 2.2/2.3),
               Portal 1 (mockDb.js) & Portal 2 (MockJavaCoreApiClient.cs)
  Credentials:
    - Common demo password for all active demo accounts: Stu@2026
    - Verified BCrypt cost 10 ($2a$10$, jBCrypt 0.4 compatible):
      $2a$10$YDFaTXeIbf.6tbSDXKxDvuLFBJPL4i.rciAM0.lmVY3diZqEf0DIm
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;
GO

DECLARE @BcryptStu2026 VARCHAR(255) = '$2a$10$YDFaTXeIbf.6tbSDXKxDvuLFBJPL4i.rciAM0.lmVY3diZqEf0DIm';
DECLARE @NowVN         DATETIME2(0) = DATEADD(HOUR, 7, SYSUTCDATETIME());

BEGIN TRANSACTION;

PRINT N'[04] 1. Seeding 10 VAI_TRO & 68 QUYEN_HAN + VAI_TRO_QUYEN_HAN (RBAC Matrix)...';

/*------------------------------------------------------------------------------
  1A. 10 VAI_TRO (SRS v1.2 Table 2.2)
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
  1B. 68 QUYEN_HAN (Exact match to FRS v1.2 Final - Table 1.5: 12+7+8+8+8+10+15)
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
  1C. VAI_TRO_QUYEN_HAN (Full mapping for 30-row CRUD+A RBAC Matrix)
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
  2. MASTER DATA: KHOA, NGANH, CHUONG_TRINH_KHUNG, MON_HOC, CT_CTK, DANH_MUC_CC
------------------------------------------------------------------------------*/
PRINT N'[04] 2. Seeding KHOA, NGANH, CHUONG_TRINH_KHUNG, MON_HOC, CT_CTK & DANH_MUC_CHUNG_CHI...';

INSERT INTO dbo.KHOA (MaKhoa, MaSoKhoa, TenKhoa, DienThoai, EmailKhoa, TrangThai) VALUES
('CNTT', '5', N'Khoa Công nghệ Thông tin',   '028-3850-5520', 'cntt@stu.edu.vn', N'Đang áp dụng'),
('QTKD', '7', N'Khoa Quản trị Kinh doanh',   '028-3850-5521', 'qtkd@stu.edu.vn', N'Đang áp dụng'),
('DDT',  '3', N'Khoa Điện – Điện tử',        '028-3850-5522', 'ddt@stu.edu.vn',  N'Đang áp dụng');

INSERT INTO dbo.NGANH (MaNganh, MaKhoa, TenNganh, BacHeDaoTao, KyHieuBacHe, ThoiGianDaoTaoToiDa, TrangThai) VALUES
('CNTT',     'CNTT', N'Công nghệ Thông tin',                    N'Đại học chính quy', 'DH', 7.0, N'Đang áp dụng'),
('CNTT_CLC', 'CNTT', N'Công nghệ Thông tin (Chất lượng cao)',   N'Đại học chính quy', 'DH', 7.0, N'Đang áp dụng'),
('QTKD',     'QTKD', N'Quản trị Kinh doanh',                    N'Đại học chính quy', 'DH', 7.0, N'Đang áp dụng'),
('DDT',      'DDT',  N'Kỹ thuật Điện – Điện tử',                N'Đại học chính quy', 'DH', 7.0, N'Đang áp dụng');

INSERT INTO dbo.CHUONG_TRINH_KHUNG
    (MaCTK, MaNganh, NienKhoaApDung, PhienBan, TongTinChiChuan, TyLeTinChiTienTN, SoTinChiNoToiDaTienTN, CPA_ToiThieuTienTN, CPA_ToiThieuTN, SoNgayCTXH_ToiThieu, TrangThai)
VALUES
('CTK_CNTT_K22',       'CNTT',     'D22', 'v2022.1', 135, 80, 8, 2.00, 2.00, 10.0, N'Đang áp dụng'),
('CTK_CNTT_K23',       'CNTT',     'D23', 'v2023.1', 135, 80, 8, 2.00, 2.00, 10.0, N'Đang áp dụng'),
('CTK_CNTT_K24_CLC',   'CNTT_CLC', 'D24', 'v2024.1', 140, 85, 6, 2.20, 2.50, 12.0, N'Đang áp dụng'),
('CTK_CNTT_K25_CLC',   'CNTT_CLC', 'D25', 'v2025.1', 140, 85, 6, 2.20, 2.50, 12.0, N'Đang áp dụng'),
('CTK_CNTT_K27_DRAFT', 'CNTT',     'D27', 'v2027.0', 135, 80, 6, 2.00, 2.00, 10.0, N'Bản nháp');

INSERT INTO dbo.MON_HOC (MaMonHoc, MaKhoa, TenMonHoc, SoTinChi, SoTietLT, SoTietTH, HeSoHocPhi, TyTrongQT_GK_CK, FileDeCuongPDF, TrangThai) VALUES
('CS101', 'CNTT', N'Nhập môn Lập trình',                        3, 30, 15, 1.00, '20-30-50', 'DC_CS101.pdf',       N'Đang áp dụng'),
('CS201', 'CNTT', N'Cấu trúc dữ liệu & Giải thuật',             3, 30, 15, 1.00, '20-30-50', 'DC_CS201.pdf',       N'Đang áp dụng'),
('CS205', 'CNTT', N'Mạng máy tính',                             3, 30, 15, 1.00, '20-20-60', 'DC_CS205.pdf',       N'Đang áp dụng'),
('CS210', 'CNTT', N'Hệ điều hành',                              3, 30, 15, 1.00, '20-30-50', 'DC_CS210.pdf',       N'Đang áp dụng'),
('CS301', 'CNTT', N'Phân tích Thiết kế Hệ thống Thông tin',     3, 30, 15, 1.00, '20-30-50', 'DC_CS301.pdf',       N'Đang áp dụng'),
('CS315', 'CNTT', N'Lập trình Web Backend (Java / .NET)',       4, 45, 15, 1.00, '20-30-50', 'DC_CS315.pdf',       N'Đang áp dụng'),
('CS402', 'CNTT', N'Quản trị Cơ sở dữ liệu SQL Server',         3, 30, 15, 1.00, '20-30-50', 'DC_CS402.pdf',       N'Đang áp dụng'),
('CS405', 'CNTT', N'Phát triển Ứng dụng Di động Đa nền tảng',   3, 30, 15, 1.00, '20-30-50', 'DC_CS405.pdf',       N'Đang áp dụng'),
('CS410', 'CNTT', N'An toàn & Bảo mật Ứng dụng Web',            3, 30, 15, 1.25, '20-30-50', 'DC_CS410.pdf',       N'Đang áp dụng'),
('CS420', 'CNTT', N'Kiến trúc Phần mềm & Microservices',        3, 30, 15, 1.00, '20-30-50', 'DC_CS420.pdf',       N'Đang áp dụng'),
('CS499', 'CNTT', N'Khóa luận Tốt nghiệp / Chuyên đề thay thế', 10, 0, 150, 1.00, '30-30-40', 'DC_CS499_KLTN.pdf', N'Đang áp dụng'),
('QT101', 'QTKD', N'Kinh tế học Vi mô',                         3, 45, 0,  1.00, '20-30-50', 'DC_QT101.pdf',       N'Đang áp dụng'),
('DD101', 'DDT',  N'Kỹ thuật Mạch điện tử cơ bản',              3, 30, 15, 1.00, '20-30-50', 'DC_DD101.pdf',       N'Đang áp dụng');

-- CT_CHUONG_TRINH_KHUNG for K23 (full 10 core courses from Portal 1)
INSERT INTO dbo.CT_CHUONG_TRINH_KHUNG (MaCTK, MaMonHoc, HocKyDuKien, LoaiHocPhan, CoTienQuyetKL, CoMonThayTheTN) VALUES
('CTK_CNTT_K23', 'CS101', 1, N'Bắt buộc', 0, 0),
('CTK_CNTT_K23', 'CS201', 3, N'Bắt buộc', 1, 0),
('CTK_CNTT_K23', 'CS205', 4, N'Bắt buộc', 0, 0),
('CTK_CNTT_K23', 'CS210', 4, N'Bắt buộc', 0, 0),
('CTK_CNTT_K23', 'CS301', 5, N'Bắt buộc', 1, 0),
('CTK_CNTT_K23', 'CS315', 6, N'Bắt buộc', 1, 0),
('CTK_CNTT_K23', 'CS402', 7, N'Bắt buộc', 0, 0),
('CTK_CNTT_K23', 'CS410', 7, N'Tự chọn',  0, 1),
('CTK_CNTT_K23', 'CS420', 7, N'Tự chọn',  0, 1),
('CTK_CNTT_K23', 'CS499', 8, N'Bắt buộc', 0, 0),
-- K22
('CTK_CNTT_K22', 'CS101', 1, N'Bắt buộc', 0, 0),
('CTK_CNTT_K22', 'CS201', 3, N'Bắt buộc', 1, 0),
('CTK_CNTT_K22', 'CS301', 5, N'Bắt buộc', 1, 0),
('CTK_CNTT_K22', 'CS315', 6, N'Bắt buộc', 1, 0),
('CTK_CNTT_K22', 'CS410', 7, N'Tự chọn',  0, 1),
('CTK_CNTT_K22', 'CS499', 8, N'Bắt buộc', 0, 0),
-- K24 CLC
('CTK_CNTT_K24_CLC', 'CS101', 1, N'Bắt buộc', 0, 0),
('CTK_CNTT_K24_CLC', 'CS201', 3, N'Bắt buộc', 1, 0),
('CTK_CNTT_K24_CLC', 'CS315', 5, N'Bắt buộc', 1, 0),
('CTK_CNTT_K24_CLC', 'CS402', 6, N'Bắt buộc', 0, 0),
('CTK_CNTT_K24_CLC', 'CS499', 8, N'Bắt buộc', 0, 0),
-- K25 CLC
('CTK_CNTT_K25_CLC', 'CS101', 1, N'Bắt buộc', 0, 0),
('CTK_CNTT_K25_CLC', 'CS201', 3, N'Bắt buộc', 1, 0),
('CTK_CNTT_K25_CLC', 'CS301', 5, N'Bắt buộc', 1, 0),
('CTK_CNTT_K25_CLC', 'CS315', 6, N'Bắt buộc', 1, 0),
('CTK_CNTT_K25_CLC', 'CS410', 7, N'Tự chọn',  0, 1),
('CTK_CNTT_K25_CLC', 'CS499', 8, N'Bắt buộc', 0, 0),
-- K27 DRAFT
('CTK_CNTT_K27_DRAFT', 'CS101', 1, N'Bắt buộc', 0, 0),
('CTK_CNTT_K27_DRAFT', 'CS201', 3, N'Bắt buộc', 1, 0),
('CTK_CNTT_K27_DRAFT', 'CS301', 5, N'Bắt buộc', 1, 0),
('CTK_CNTT_K27_DRAFT', 'CS315', 6, N'Bắt buộc', 1, 0),
('CTK_CNTT_K27_DRAFT', 'CS410', 7, N'Tự chọn',  0, 1),
('CTK_CNTT_K27_DRAFT', 'CS499', 8, N'Bắt buộc', 0, 0);

INSERT INTO dbo.DANH_MUC_CHUNG_CHI (MaLoaiCC, MaNganh, NienKhoaApDung, TenChungChi, LoaiCapPhat, DieuKienDat, CoBatBuoc, TrangThai) VALUES
('CC_GDQP_D22',  'CNTT',     'D22', N'Chứng chỉ Giáo dục Quốc phòng – An ninh',           N'Nội bộ',  N'Đạt',          1, N'Đang áp dụng'),
('CC_TOEIC_D22', 'CNTT',     'D22', N'Chứng chỉ Tiếng Anh TOEIC ≥ 450 (Khóa D22)',        N'Quốc tế', N'TOEIC >= 450', 1, N'Đang áp dụng'),
('CC_GDQP_D23',  'CNTT',     'D23', N'Chứng chỉ Giáo dục Quốc phòng – An ninh',           N'Nội bộ',  N'Đạt',          1, N'Đang áp dụng'),
('CC_GDTC_D23',  'CNTT',     'D23', N'Chứng chỉ Giáo dục Thể chất',                       N'Nội bộ',  N'Đạt',          1, N'Đang áp dụng'),
('CC_TOEIC_D23', 'CNTT',     'D23', N'Chứng chỉ Tiếng Anh TOEIC ≥ 500 (Khóa D23)',        N'Quốc tế', N'TOEIC >= 500', 1, N'Đang áp dụng'),
('CC_GDQP_D24',  'CNTT_CLC', 'D24', N'Chứng chỉ Giáo dục Quốc phòng – An ninh',           N'Nội bộ',  N'Đạt',          1, N'Đang áp dụng'),
('CC_IELTS_D24', 'CNTT_CLC', 'D24', N'Chứng chỉ Tiếng Anh IELTS ≥ 6.0 (Khóa D24 CLC)',    N'Quốc tế', N'IELTS >= 6.0', 1, N'Đang áp dụng'),
('CC_IELTS_D25', 'CNTT_CLC', 'D25', N'Chứng chỉ Tiếng Anh IELTS ≥ 6.0 (Khóa D25 CLC)',    N'Quốc tế', N'IELTS >= 6.0', 1, N'Đang áp dụng');

/*------------------------------------------------------------------------------
  3. ACCOUNTS, STAFF, LECTURERS, ADMIN CLASSES & STUDENTS (VAL-17 COMPLIANT)
------------------------------------------------------------------------------*/
PRINT N'[04] 3. Seeding TAI_KHOAN, CAN_BO_NHAN_VIEN, GIANG_VIEN, LOP_HANH_CHINH & SINH_VIEN...';

-- 3A. TAI_KHOAN (All 16 required demo accounts + Portal 1/2 extended accounts + 2 pending provisioning records)
INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK) VALUES
-- 7 Admin/Staff accounts
('CV_MINHNV',      @BcryptStu2026, 'minh.nv@stu.edu.vn',     1, 0, N'Đang hoạt động'),
('TP_HAINQ',       @BcryptStu2026, 'hai.nq@stu.edu.vn',      1, 0, N'Đang hoạt động'),
('KT_HUONGTT',     @BcryptStu2026, 'huong.tt@stu.edu.vn',    1, 0, N'Đang hoạt động'),
('CTSV_LANNT',     @BcryptStu2026, 'lan.nt@stu.edu.vn',      1, 0, N'Đang hoạt động'),
('GVK_CNTT',       @BcryptStu2026, 'gvk.cntt@stu.edu.vn',    1, 0, N'Đang hoạt động'),
('BGH_HIEUTRUONG', @BcryptStu2026, 'bgh@stu.edu.vn',         1, 0, N'Đang hoạt động'),
('IT_ADMIN',       @BcryptStu2026, 'it.admin@stu.edu.vn',    1, 0, N'Đang hoạt động'),
-- 4 Active Lecturers (+ 1 pending provisioning)
('GV0142',         @BcryptStu2026, 'tam.nm@stu.edu.vn',      1, 0, N'Đang hoạt động'),
('GV0089',         @BcryptStu2026, 'duc.pm@stu.edu.vn',      1, 0, N'Đang hoạt động'),
('GV0215',         @BcryptStu2026, 'nam.lh@stu.edu.vn',      1, 0, N'Đang hoạt động'),
('GV0310',         @BcryptStu2026, 'tung.tt@stu.edu.vn',     1, 0, N'Đang hoạt động'),
('GV0311',         NULL,           'hung.vt@stu.edu.vn',     0, 0, N'Đã vô hiệu hóa'),
-- 9 Active Students (+ 1 pending provisioning)
('DH52302228',     @BcryptStu2026, 'dh52302228@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52301845',     @BcryptStu2026, 'dh52301845@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52200912',     @BcryptStu2026, 'dh52200912@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52500412',     @BcryptStu2026, 'dh52500412@stu.edu.vn',  1, 1, N'Đang hoạt động'), -- Fee-locked (BR-23)
('DH52600088',     @BcryptStu2026, 'dh52600088@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52403110',     @BcryptStu2026, 'dh52403110@stu.edu.vn',  1, 1, N'Đang hoạt động'), -- Fee-locked (Portal 1 test)
('DH52300988',     @BcryptStu2026, 'dh52300988@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52301104',     @BcryptStu2026, 'dh52301104@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52400119',     @BcryptStu2026, 'dh52400119@stu.edu.vn',  1, 0, N'Đang hoạt động'),
('DH52600089',     NULL,           'dh52600089@stu.edu.vn',  0, 0, N'Đã vô hiệu hóa');

-- 3B. TAI_KHOAN_VAI_TRO (Multi-role concurrent assignment supported: GV0142 holds ROLE_GIANGVIEN + ROLE_CVHT)
INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, TrangThai) VALUES
('CV_MINHNV',      'ROLE_DAOTAO_CV',     N'Đang áp dụng'),
('TP_HAINQ',       'ROLE_DAOTAO_TRUONG', N'Đang áp dụng'),
('KT_HUONGTT',     'ROLE_KETOAN',        N'Đang áp dụng'),
('CTSV_LANNT',     'ROLE_CTSV',          N'Đang áp dụng'),
('GVK_CNTT',       'ROLE_GIAOVUKHOA',    N'Đang áp dụng'),
('BGH_HIEUTRUONG', 'ROLE_BANGIAMHIEU',   N'Đang áp dụng'),
('IT_ADMIN',       'ROLE_ADMIN_IT',      N'Đang áp dụng'),
('GV0142',         'ROLE_GIANGVIEN',     N'Đang áp dụng'),
('GV0142',         'ROLE_CVHT',          N'Đang áp dụng'),
('GV0089',         'ROLE_GIANGVIEN',     N'Đang áp dụng'),
('GV0089',         'ROLE_CVHT',          N'Đang áp dụng'),
('GV0215',         'ROLE_GIANGVIEN',     N'Đang áp dụng'),
('GV0215',         'ROLE_CVHT',          N'Đang áp dụng'),
('GV0310',         'ROLE_GIANGVIEN',     N'Đang áp dụng'),
('DH52302228',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52301845',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52200912',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52500412',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52600088',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52403110',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52300988',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52301104',     'ROLE_SINHVIEN',      N'Đang áp dụng'),
('DH52400119',     'ROLE_SINHVIEN',      N'Đang áp dụng');

-- 3C. CAN_BO_NHAN_VIEN
INSERT INTO dbo.CAN_BO_NHAN_VIEN (MaCBNV, MaKhoa, HoTen, EmailTruong, PhongBan, ChucDanh, TrangThaiCongTac) VALUES
('CV_MINHNV',      NULL,   N'Nguyễn Văn Minh',      'minh.nv@stu.edu.vn',  N'Phòng Đào tạo',               N'Chuyên viên Đào tạo',  N'Đang công tác'),
('TP_HAINQ',       NULL,   N'TS. Nguyễn Quang Hải', 'hai.nq@stu.edu.vn',   N'Phòng Đào tạo',               N'Trưởng Phòng Đào tạo', N'Đang công tác'),
('KT_HUONGTT',     NULL,   N'Trần Thị Hương',       'huong.tt@stu.edu.vn', N'Phòng Kế toán – Tài chính',   N'Chuyên viên Kế toán',  N'Đang công tác'),
('CTSV_LANNT',     NULL,   N'Nguyễn Thị Lan',       'lan.nt@stu.edu.vn',   N'Phòng Công tác Sinh viên',    N'Chuyên viên CTSV',     N'Đang công tác'),
('GVK_CNTT',       'CNTT', N'Lê Hoàng Anh',         'gvk.cntt@stu.edu.vn', N'Khoa Công nghệ Thông tin',    N'Giáo vụ Khoa CNTT',    N'Đang công tác'),
('BGH_HIEUTRUONG', NULL,   N'PGS.TS. Cao Hào Thi',  'bgh@stu.edu.vn',      N'Ban Giám hiệu',               N'Hiệu trưởng',          N'Đang công tác'),
('IT_ADMIN',       NULL,   N'Phạm Đức Anh',         'it.admin@stu.edu.vn', N'Trung tâm Công nghệ Thông tin', N'Quản trị viên Hệ thống', N'Đang công tác');

-- 3D. GIANG_VIEN
INSERT INTO dbo.GIANG_VIEN (MaGV, MaKhoa, HoTen, EmailTruong, HocVi, BoMon, DienThoai, TrangThaiGV) VALUES
('GV0142', 'CNTT', N'ThS. Nguyễn Minh Tâm', 'tam.nm@stu.edu.vn',  N'Thạc sĩ', N'Công nghệ Phần mềm',     '0908112456', N'Đang giảng dạy'),
('GV0089', 'CNTT', N'TS. Phạm Minh Đức',    'duc.pm@stu.edu.vn',  N'Tiến sĩ', N'Hệ thống Thông tin',     '0909334890', N'Đang giảng dạy'),
('GV0215', 'CNTT', N'ThS. Lê Hoàng Nam',    'nam.lh@stu.edu.vn',  N'Thạc sĩ', N'An toàn Thông tin',      '0907221334', N'Đang giảng dạy'),
('GV0310', 'CNTT', N'ThS. Trần Thanh Tùng', 'tung.tt@stu.edu.vn', N'Thạc sĩ', N'Mạng máy tính',          '0906445566', N'Đang giảng dạy'),
('GV0311', 'CNTT', N'ThS. Võ Thanh Hùng',   'hung.vt@stu.edu.vn', N'Thạc sĩ', N'Khoa học Máy tính',      '0905778899', N'Đang giảng dạy');

-- 3E. LOP_HANH_CHINH (NienKhoa uses 'D22'..'D26' so RIGHT(NienKhoa, 2) = '22'..'26' per VAL-17)
INSERT INTO dbo.LOP_HANH_CHINH (MaLopHC, MaNganh, MaCVHT, TenLopHC, NienKhoa, NgayHieuLucCVHT, TrangThai) VALUES
('D22_TH01',  'CNTT',     'GV0089', N'Đại học Tin học D22_TH01',     'D22', '2022-09-01', N'Đang hoạt động'),
('D23_TH03',  'CNTT',     'GV0142', N'Đại học Tin học D23_TH03',     'D23', '2023-09-01', N'Đang hoạt động'),
('D24_TH02',  'CNTT_CLC', 'GV0089', N'Đại học Tin học CLC D24_TH02', 'D24', '2024-09-01', N'Đang hoạt động'),
('D25_CLC01', 'CNTT_CLC', 'GV0089', N'Đại học Tin học CLC D25_CLC01','D25', '2025-09-01', N'Đang hoạt động'),
('D26_TH01',  'CNTT',     'GV0215', N'Đại học Tin học D26_TH01',     'D26', '2026-09-01', N'Đang hoạt động');

-- 3F. SINH_VIEN (Every INSERT strictly passes TRG_SINHVIEN_ValidateMaSV_Insert VAL-17)
INSERT INTO dbo.SINH_VIEN
    (MaSV, MaLopHC, MaCTK, HoTen, NgaySinh, GioiTinh, SoCCCD, EmailTruong, DienThoai, NoiSinh, DanToc, TonGiao, DiaChiThuongTru, DiaChiTamTru,
     TinChiTichLuy, CPA_ToanKhoa, TongNgayCTXH, SoLanCanhBaoLuyKe, CoCanhBaoKyTruoc, CoDatTienTN, TrangThaiHocVu)
VALUES
('DH52302228', 'D23_TH03',  'CTK_CNTT_K23',     N'Trần Hoàng Tuấn',  '2005-05-15', N'Nam', '079205001234', 'dh52302228@stu.edu.vn', '0901234567', N'Đồng Tháp',     N'Kinh', N'Không', N'TP. Sa Đéc, Tỉnh Đồng Tháp',      N'180 Cao Lỗ, P.4, Q.8, TP.HCM', 138, 3.24, 12.5, 0, 0, 1, N'Đang học'),
('DH52301845', 'D23_TH03',  'CTK_CNTT_K23',     N'Lê Minh Khoa',     '2005-09-22', N'Nam', '079205008821', 'dh52301845@stu.edu.vn', '0912889432', N'TP. Hồ Chí Minh', N'Kinh', N'Không', N'Quận 8, TP. Hồ Chí Minh',         N'Quận 8, TP. Hồ Chí Minh',       78, 1.68,  8.5, 1, 1, 0, N'Cảnh báo học vụ'),
('DH52200912', 'D22_TH01',  'CTK_CNTT_K22',     N'Phạm Thu Hà',      '2004-03-04', N'Nữ',  '079304005519', 'dh52200912@stu.edu.vn', '0988776655', N'Long An',       N'Kinh', N'Không', N'TP. Tân An, Tỉnh Long An',        N'Quận 8, TP. Hồ Chí Minh',      137, 3.32, 14.0, 0, 0, 1, N'Đủ điều kiện tốt nghiệp'),
('DH52500412', 'D25_CLC01', 'CTK_CNTT_K25_CLC', N'Võ Thị Mỹ Linh',   '2007-02-14', N'Nữ',  '079307003311', 'dh52500412@stu.edu.vn', '0977112233', N'Bến Tre',       N'Kinh', N'Không', N'Quận 7, TP. Hồ Chí Minh',         N'Phạm Thế Hiển, Q.8, TP.HCM',   140, 2.38, 10.5, 0, 0, 1, N'Đang học'),
('DH52600088', 'D26_TH01',  'CTK_CNTT_K23',     N'Nguyễn Gia Bảo',   '2008-06-12', N'Nam', '079208007766', 'dh52600088@stu.edu.vn', '0909887766', N'TP. Hồ Chí Minh', N'Kinh', N'Không', N'Quận 5, TP. Hồ Chí Minh',         N'Quận 5, TP. Hồ Chí Minh',        0, 0.00,  0.0, 0, 0, 0, N'Đang học'),
('DH52403110', 'D24_TH02',  'CTK_CNTT_K24_CLC', N'Nguyễn Quốc Bảo',  '2006-11-11', N'Nam', '079206009940', 'dh52403110@stu.edu.vn', '0938411205', N'Long An',       N'Kinh', N'Không', N'TP. Tân An, Tỉnh Long An',        N'Phòng B304 – KTX STU',          64, 2.85,  6.0, 0, 0, 0, N'Đang học'),
('DH52300988', 'D23_TH03',  'CTK_CNTT_K23',     N'Đặng Gia Huy',     '2005-01-19', N'Nam', '079205004422', 'dh52300988@stu.edu.vn', '0918442211', N'TP. Hồ Chí Minh', N'Kinh', N'Không', N'Quận 10, TP. Hồ Chí Minh',        N'Phòng B204 – KTX STU',         118, 3.65, 11.5, 0, 0, 1, N'Đang học'),
('DH52301104', 'D23_TH03',  'CTK_CNTT_K23',     N'Võ Thị Mỹ Hạnh',   '2005-08-27', N'Nữ',  '079305006611', 'dh52301104@stu.edu.vn', '0902661188', N'Vĩnh Long',     N'Kinh', N'Không', N'TP. Vĩnh Long, Tỉnh Vĩnh Long',   N'Quận 8, TP. Hồ Chí Minh',      109, 3.12, 10.0, 0, 0, 0, N'Đang học'),
('DH52400119', 'D24_TH02',  'CTK_CNTT_K23',     N'Nguyễn Quốc Việt', '2006-11-08', N'Nam', '079206004411', 'dh52400119@stu.edu.vn', '0945112233', N'Tiền Giang',    N'Kinh', N'Không', N'TP. Mỹ Tho, Tỉnh Tiền Giang',     N'Quận 8, TP. Hồ Chí Minh',       42, 2.15,  4.0, 0, 0, 0, N'Bảo lưu'),
('DH52600089', 'D26_TH01',  'CTK_CNTT_K23',     N'Trần Minh Khôi',   '2008-03-21', N'Nam', '079208008899', 'dh52600089@stu.edu.vn', '0903889900', N'Bình Dương',    N'Kinh', N'Không', N'TP. Thủ Dầu Một, Bình Dương',     N'Quận 8, TP. Hồ Chí Minh',        0, 0.00,  0.0, 0, 0, 0, N'Đang học');

-- Demonstrate VAL-17 UPDATE exemption: student DH52400119 (Bao luu) transferred to D23_TH03 keeping original MaSV!
UPDATE dbo.SINH_VIEN
SET MaLopHC = 'D23_TH03'
WHERE MaSV = 'DH52400119';

/*------------------------------------------------------------------------------
  4. SEMESTERS, ROOMS, COURSE SECTIONS, MAKEUP, REGISTRATIONS & ATTENDANCE
------------------------------------------------------------------------------*/
PRINT N'[04] 4. Seeding NAM_HOC_HOC_KY, PHONG_HOC, LOP_HOC_PHAN, PHIEU_DAY_BU, DKKQHT & BUOI_DIEM_DANH...';

INSERT INTO dbo.NAM_HOC_HOC_KY
    (MaHocKy, NamHoc, NgayBatDau, NgayKetThuc, LoaiKy, MocDKHP_DRL_JSON, NgayChotSoDK, NgayHanChotHocPhi,
     DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON, TrangThaiDotDK)
VALUES
('HK1_2324', '2023-2024', '2023-09-04', '2024-01-14', N'Chính',
 N'{"dotChinhStart":"2023-08-15T08:00:00+07:00","dotChinhEnd":"2023-08-25T23:59:59+07:00"}',
 '2023-09-01 17:00:00', '2023-09-20', 580000, 680400, 120000, 100000,
 N'{"CuNhan":120000,"ThacSi":160000,"TienSi":220000,"PGS":280000,"GS":350000}',
 N'[]', N'Đã khóa sổ đăng ký'),

('HK1_2425', '2024-2025', '2024-09-02', '2025-01-12', N'Chính',
 N'{"dotChinhStart":"2024-08-15T08:00:00+07:00","dotChinhEnd":"2024-08-25T23:59:59+07:00"}',
 '2024-08-30 17:00:00', '2024-09-20', 600000, 884520, 120000, 110000,
 N'{"CuNhan":130000,"ThacSi":170000,"TienSi":230000,"PGS":290000,"GS":360000}',
 N'[]', N'Đã khóa sổ đăng ký'),

('HK2_2425', '2024-2025', '2025-02-03', '2025-06-15', N'Chính',
 N'{"dotChinhStart":"2025-01-10T08:00:00+07:00","dotChinhEnd":"2025-01-20T23:59:59+07:00"}',
 '2025-01-28 17:00:00', '2025-02-20', 600000, 0, 120000, 110000,
 N'{"CuNhan":130000,"ThacSi":170000,"TienSi":230000,"PGS":290000,"GS":360000}',
 N'[{"maKyNghi":"LE_3004","tenNgayLe":"Giải phóng Miền Nam 30/4 - 1/5","tuNgay":"2025-04-30","denNgay":"2025-05-01"}]',
 N'Đã khóa sổ đăng ký'),

('HK2_2526', '2025-2026', '2026-02-02', '2026-06-14', N'Chính',
 N'{"dotChinhStart":"2026-01-12T08:00:00+07:00","dotChinhEnd":"2026-01-22T23:59:59+07:00","hanCuTru":"2026-03-15","hanCap1SV":"2026-05-15","hanCap2CVHT":"2026-05-25","hanCap3CTSV":"2026-06-05"}',
 '2026-03-30 17:00:00', '2026-04-15', 620000, 884520, 120000, 110000,
 N'{"CuNhan":130000,"ThacSi":170000,"TienSi":240000,"PGS":300000,"GS":380000}',
 N'[{"maKyNghi":"LE_3004_26","tenNgayLe":"Lễ 30/4 - 1/5","tuNgay":"2026-04-30","denNgay":"2026-05-01"}]',
 N'Đã khóa sổ đăng ký'),

('HK1_2627', '2026-2027', '2026-09-07', '2027-01-10', N'Chính',
 N'{"dotChinhStart":"2026-11-20T08:00:00+07:00","dotChinhEnd":"2026-11-30T23:59:59+07:00","dotDieuChinhStart":"2026-12-03T08:00:00+07:00","dotDieuChinhEnd":"2026-12-05T23:59:59+07:00","hanCuTru":"2026-12-05","hanCap1SV":"2026-12-10","hanCap2CVHT":"2026-12-20","hanCap3CTSV":"2026-12-30"}',
 '2026-12-01 17:00:00', '2026-12-15', 650000, 884520, 150000, 120000,
 N'{"CuNhan":140000,"ThacSi":180000,"TienSi":250000,"PGS":320000,"GS":400000}',
 N'[{"maKyNghi":"LE_0209","tenNgayLe":"Lễ Quốc khánh 2/9","tuNgay":"2026-09-01","denNgay":"2026-09-02"},{"maKyNghi":"TET_2027","tenNgayLe":"Tết Dương lịch 2027","tuNgay":"2027-01-01","denNgay":"2027-01-01"}]',
 N'Mở đăng ký chính thức'),

('HK2_2627', '2026-2027', '2027-02-01', '2027-06-15', N'Chính',
 N'{"dotChinhStart":"2027-01-12T08:00:00+07:00","dotChinhEnd":"2027-01-22T23:59:59+07:00"}',
 '2027-02-20 17:00:00', '2027-03-10', 680000, 884520, 150000, 130000,
 N'{"CuNhan":150000,"ThacSi":190000,"TienSi":260000,"PGS":340000,"GS":420000}',
 N'[{"maKyNghi":"TET_AL_27","tenNgayLe":"Tết Nguyên đán Đinh Mùi","tuNgay":"2027-02-04","denNgay":"2027-02-14"}]',
 N'Chưa mở'),

('HK3_2627', '2026-2027', '2027-06-22', '2027-08-15', N'Hè',
 N'{"dotChinhStart":"2027-06-08T08:00:00+07:00","dotChinhEnd":"2027-06-14T23:59:59+07:00"}',
 '2027-06-28 17:00:00', '2027-07-05', 680000, 0, 0, 130000,
 N'{"CuNhan":150000,"ThacSi":190000,"TienSi":260000,"PGS":340000,"GS":420000}',
 N'[]', N'Chưa mở');

INSERT INTO dbo.PHONG_HOC (MaPhong, TenPhong, SucChuaToiDa, LoaiPhong, TrangThai) VALUES
('C301', N'Phòng Lý thuyết C301', 60, N'Lý thuyết', N'Đang sử dụng'),
('C401', N'Phòng Lý thuyết C401', 60, N'Lý thuyết', N'Đang sử dụng'),
('C402', N'Phòng Lý thuyết C402', 60, N'Lý thuyết', N'Đang sử dụng'),
('C501', N'Phòng Lý thuyết C501', 60, N'Lý thuyết', N'Đang sử dụng'),
('C502', N'Phòng Lý thuyết C502', 80, N'Lý thuyết', N'Đang sử dụng'),
('C503', N'Phòng Lý thuyết C503', 70, N'Lý thuyết', N'Đang sử dụng'),
('PM02', N'Phòng Máy tính 02',    45, N'Thực hành', N'Đang sử dụng'),
('PM03', N'Phòng Máy tính 03',    45, N'Thực hành', N'Đang sử dụng'),
('PM04', N'Phòng Máy tính 04',    45, N'Thực hành', N'Đang sử dụng');

-- Current HK1_2627 & Historical Course Sections
INSERT INTO dbo.LOP_HOC_PHAN
    (MaLHP, MaMonHoc, MaHocKy, MaGV, MaPhong, Thu_TietBD_SoTiet, TuanHoc, SiSoToiThieu, SiSoToiDa, SiSoHienTai, TrangThaiLHP)
VALUES
-- HK1_2627 active sections (consistent with Portal 1 & Portal 2)
('LHP_CS315_01',     'CS315', 'HK1_2627', 'GV0142', 'C502', 'T2|1|4', '1-15', 25, 60, 59, N'Mở đăng ký'),     -- 59/60 for RowVersion concurrency test (AC-06)
('LHP_CS315_02',     'CS315', 'HK1_2627', 'GV0089', 'C503', 'T4|1|4', '1-15', 25, 60, 35, N'Mở đăng ký'),
('LHP_CS210_02',     'CS210', 'HK1_2627', 'GV0310', 'C402', 'T4|7|3', '1-15', 25, 60, 42, N'Mở đăng ký'),
('LHP_CS205_01',     'CS205', 'HK1_2627', 'GV0310', 'C301', 'T5|1|3', '1-15', 25, 60, 38, N'Mở đăng ký'),
('LHP_CS402_01',     'CS402', 'HK1_2627', 'GV0215', 'PM03', 'T3|7|3', '1-15', 20, 45, 41, N'Mở đăng ký'),
('LHP_CS410_01',     'CS410', 'HK1_2627', NULL,     'PM04', 'T5|7|3', '1-15', 20, 45, 12, N'Chờ duyệt hủy'),  -- Unassigned GV + under-enrolled (BR-08)
('LHP_CS410_02',     'CS410', 'HK1_2627', 'GV0215', 'PM04', 'T5|7|3', '1-15', 20, 45, 31, N'Mở đăng ký'),
('LHP_CS420_01',     'CS420', 'HK1_2627', 'GV0089', 'C401', 'T3|7|3', '1-15', 20, 60, 28, N'Mở đăng ký'),     -- Intentional T3|7|3 clash with LHP_CS402_01 (BR-05 test)
('LHP_CS201_02',     'CS201', 'HK1_2627', 'GV0089', 'C501', 'T3|1|3', '1-15', 25, 60, 60, N'Mở đăng ký'),     -- Full 60/60
('LHP_CS301_02',     'CS301', 'HK1_2627', 'GV0142', 'C503', 'T4|1|3', '1-15', 25, 60, 52, N'Chờ điểm thi'),
('LHP_CS301_03',     'CS301', 'HK1_2627', 'GV0215', 'C501', 'T6|7|3', '1-15', 25, 60, 14, N'Mở đăng ký'),
('LHP_CS101_01',     'CS101', 'HK1_2627', 'GV0310', 'PM02', 'T6|7|3', '1-15', 20, 45, 40, N'Mở đăng ký'),
('LHP_CS405_02',     'CS405', 'HK1_2627', 'GV0215', 'PM02', 'T7|1|3', '1-15', 20, 45,  0, N'Đã hủy'),         -- Cancelled after lock (triggers PHIEU_HOAN_PHI)
-- Historical locked sections for real transcript FK integrity
('LHP_231_CS101_01', 'CS101', 'HK1_2324', 'GV0142', 'PM02', 'T2|1|3', '1-15', 20, 45, 42, N'Đã khóa điểm'),
('LHP_241_CS101_01', 'CS101', 'HK1_2425', 'GV0142', 'PM02', 'T2|7|3', '1-15', 20, 45, 44, N'Đã khóa điểm'),
('LHP_241_CS201_01', 'CS201', 'HK1_2425', 'GV0089', 'C501', 'T3|1|3', '1-15', 25, 60, 55, N'Đã khóa điểm'),
('LHP_242_CS205_01', 'CS205', 'HK2_2425', 'GV0310', 'C301', 'T4|1|3', '1-15', 25, 60, 50, N'Đã khóa điểm'),
('LHP_242_CS210_01', 'CS210', 'HK2_2425', 'GV0310', 'C402', 'T5|1|3', '1-15', 25, 60, 48, N'Đã khóa điểm'),
('LHP_252_CS301_01', 'CS301', 'HK2_2526', 'GV0142', 'C503', 'T2|7|3', '1-15', 25, 60, 54, N'Đã khóa điểm'),
('LHP_252_CS315_01', 'CS315', 'HK2_2526', 'GV0142', 'C502', 'T3|1|4', '1-15', 25, 60, 58, N'Đã khóa điểm'),
('LHP_252_CS210_02', 'CS210', 'HK2_2526', 'GV0310', 'C402', 'T5|7|3', '1-15', 25, 60, 46, N'Đã khóa điểm'),
('LHP_252_CS205_02', 'CS205', 'HK2_2526', 'GV0310', 'C301', 'T6|1|3', '1-15', 25, 60, 49, N'Đã khóa điểm'),
('LHP_252_CS201_02', 'CS201', 'HK2_2526', 'GV0089', 'C501', 'T4|7|3', '1-15', 25, 60, 51, N'Đã khóa điểm');

INSERT INTO dbo.PHIEU_DAY_BU (MaLHP, MaGV, MaPhongBu, BuoiNghi, NgayDayBu, TietBD_SoTiet, LyDo, GhiChuDuyet, TrangThai) VALUES
('LHP_CS315_01', 'GV0142', 'C503', '2026-11-30', '2026-12-05', '1|4', N'Tham gia Hội thảo Khoa học cấp Trường theo công văn P.QLKH.', N'Đã kiểm tra phòng C503 trống, duyệt dạy bù.', N'Đã duyệt dạy bù'),
('LHP_CS315_01', 'GV0142', 'C502', '2026-12-07', '2026-12-12', '1|4', N'Tham gia Hội đồng chấm thi Olympic Tin học toàn quốc.',       NULL,                                          N'Chờ duyệt dạy bù'),
('LHP_CS201_02', 'GV0089', 'C501', '2026-11-24', '2026-11-28', '7|3', N'Đi công tác Hội thảo khoa học tại ĐHQG TP.HCM.',              N'Đã duyệt phòng C501.',                       N'Đã duyệt dạy bù');

-- Registrations & Grades (Current HK1_2627 + Historical locked grades for transcript & 7-day appeal tests)
INSERT INTO dbo.DANG_KY_VA_KET_QUA_HOC_TAP
    (MaSV, MaLHP, CoPhanLoai, TrangThaiDK, SoLanTre, TyLeVang, CoCamThi, LyDoCamThi, CoCamKetHocPhi,
     DiemQT, DiemGK, DiemCK, DiemTK_He10, DiemChu, DiemHe4, CoKhoaDiemQTGK, CoKhoaDiem, NgayCongBo)
VALUES
-- Current HK1_2627 registrations
('DH52302228', 'LHP_CS402_01', N'Học mới',       N'Đã đăng ký', 0,  0.00, 0, NULL, 0,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52302228', 'LHP_CS410_02', N'Học mới',       N'Đã đăng ký', 0,  6.67, 0, NULL, 0,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52302228', 'LHP_CS315_01', N'Học mới',       N'Đã đăng ký', 1,  0.00, 0, NULL, 0,  9.00, 8.50, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52302228', 'LHP_CS301_02', N'Học mới',       N'Đã đăng ký', 0,  0.00, 0, NULL, 0,  9.00, 8.50, NULL, NULL, NULL, NULL, 1, 0, NULL),
('DH52302228', 'LHP_CS405_02', N'Học mới',       N'Hủy do lớp bị hủy', 0, 0.00, 0, NULL, 0, NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),

('DH52301845', 'LHP_CS402_01', N'Học mới',       N'Đã đăng ký', 0, 13.33, 0, NULL, 0,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52301845', 'LHP_CS410_02', N'Học mới',       N'Đã đăng ký', 0,  0.00, 0, NULL, 0,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52301845', 'LHP_CS210_02', N'Học lại',       N'Đã đăng ký', 0, 20.00, 0, NULL, 0,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52301845', 'LHP_CS205_01', N'Học cải thiện', N'Đã đăng ký', 0,  0.00, 0, NULL, 0,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52301845', 'LHP_CS315_01', N'Học mới',       N'Đã đăng ký', 0, 26.67, 1, N'Vắng không phép 16/60 tiết (26.7% > 20%)', 0, 6.00, 5.50, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52301845', 'LHP_CS301_02', N'Học mới',       N'Đã đăng ký', 1,  6.67, 0, NULL, 0,  6.50, 6.00, NULL, NULL, NULL, NULL, 1, 0, NULL),

('DH52403110', 'LHP_CS402_01', N'Học mới',       N'Đã đăng ký', 0,  6.67, 0, NULL, 1,  NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, NULL), -- CoCamKetHocPhi=1 (BR-23)
('DH52403110', 'LHP_CS315_01', N'Học mới',       N'Đã đăng ký', 2, 13.33, 0, NULL, 1,  7.50, 7.00, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52200912', 'LHP_CS315_01', N'Học mới',       N'Đã đăng ký', 0,  6.67, 0, NULL, 0,  8.50, 8.00, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52300988', 'LHP_CS315_01', N'Học mới',       N'Đã đăng ký', 2,  6.67, 0, NULL, 0,  8.00, 9.00, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52301104', 'LHP_CS315_01', N'Học mới',       N'Đã đăng ký', 0,  0.00, 0, NULL, 0,  9.50, 9.00, NULL, NULL, NULL, NULL, 0, 0, NULL),
('DH52300988', 'LHP_CS301_02', N'Học mới',       N'Đã đăng ký', 0,  0.00, 0, NULL, 0,  8.50, 8.00, NULL, NULL, NULL, NULL, 1, 0, NULL),
('DH52301104', 'LHP_CS301_02', N'Học mới',       N'Đã đăng ký', 0,  6.67, 0, NULL, 0,  8.00, 8.50, NULL, NULL, NULL, NULL, 1, 0, NULL),
('DH52500412', 'LHP_CS201_02', N'Học mới',       N'Đã đăng ký', 0,  0.00, 0, NULL, 1,  8.00, 7.50, NULL, NULL, NULL, NULL, 0, 0, NULL),

-- Historical published transcript rows (with recent NgayCongBo within 7 days & >7 days for Appeal BR-16 tests)
('DH52302228', 'LHP_231_CS101_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 9.00, 8.50, 9.20, 9.0, 'A', 4.0, 1, 1, '2024-01-20 10:00:00'),
('DH52302228', 'LHP_241_CS201_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 7.50, 8.00, 8.40, 8.1, 'B', 3.0, 1, 1, '2025-01-18 10:00:00'),
('DH52302228', 'LHP_242_CS205_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 5.00, 4.50, 5.00, 4.9, 'D', 1.0, 1, 1, '2025-06-20 10:00:00'),
('DH52302228', 'LHP_242_CS210_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 4.00, 3.50, 3.00, 3.4, 'F', 0.0, 1, 1, '2025-06-20 10:00:00'),
('DH52302228', 'LHP_252_CS301_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 9.00, 8.50, 8.80, 8.8, 'A', 4.0, 1, 1, DATEADD(DAY, -3,  @NowVN)),
('DH52302228', 'LHP_252_CS315_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 8.00, 8.00, 6.00, 7.0, 'B', 3.0, 1, 1, DATEADD(DAY, -2,  @NowVN)),
('DH52302228', 'LHP_252_CS210_02', N'Học lại', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 8.00, 7.50, 7.80, 7.8, 'B', 3.0, 1, 1, DATEADD(DAY, -12, @NowVN)),

('DH52301845', 'LHP_231_CS101_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 6.00, 5.50, 5.00, 5.4, 'D', 1.0, 1, 1, '2024-01-20 10:00:00'),
('DH52301845', 'LHP_252_CS210_02', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 3.50, 3.00, 2.50, 2.9, 'F', 0.0, 1, 1, DATEADD(DAY, -4,  @NowVN)),
('DH52301845', 'LHP_252_CS205_02', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 5.00, 5.00, 4.50, 4.8, 'D', 1.0, 1, 1, DATEADD(DAY, -4,  @NowVN)),
('DH52301845', 'LHP_252_CS301_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 6.00, 5.50, 4.50, 5.1, 'D', 1.0, 1, 1, DATEADD(DAY, -3,  @NowVN)),

('DH52403110', 'LHP_241_CS101_01', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 8.00, 8.00, 8.20, 8.1, 'B', 3.0, 1, 1, '2025-01-18 10:00:00'),
('DH52500412', 'LHP_252_CS201_02', N'Học mới', N'Đã đăng ký', 0, 0.00, 0, NULL, 0, 7.50, 7.00, 7.00, 7.1, 'B', 3.0, 1, 1, DATEADD(DAY, -5,  @NowVN));

-- Capture MaDK_KQHT IDs for downstream tables (BUOI_DIEM_DANH, BAI_THI_PHACH, DON_PHUC_KHAO)
DECLARE @DK_Tuan_CS315_Now   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52302228' AND MaLHP = 'LHP_CS315_01');
DECLARE @DK_Khoa_CS315_Now   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52301845' AND MaLHP = 'LHP_CS315_01');
DECLARE @DK_Bao_CS315_Now    BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52403110' AND MaLHP = 'LHP_CS315_01');
DECLARE @DK_Ha_CS315_Now     BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52200912' AND MaLHP = 'LHP_CS315_01');
DECLARE @DK_Huy_CS315_Now    BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52300988' AND MaLHP = 'LHP_CS315_01');
DECLARE @DK_Hanh_CS315_Now   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52301104' AND MaLHP = 'LHP_CS315_01');

DECLARE @DK_Tuan_CS301_Now   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52302228' AND MaLHP = 'LHP_CS301_02');
DECLARE @DK_Khoa_CS301_Now   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52301845' AND MaLHP = 'LHP_CS301_02');
DECLARE @DK_Huy_CS301_Now    BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52300988' AND MaLHP = 'LHP_CS301_02');
DECLARE @DK_Hanh_CS301_Now   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52301104' AND MaLHP = 'LHP_CS301_02');

DECLARE @DK_Tuan_CS315_252   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52302228' AND MaLHP = 'LHP_252_CS315_01');
DECLARE @DK_Khoa_CS301_252   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52301845' AND MaLHP = 'LHP_252_CS301_01');
DECLARE @DK_Linh_CS201_252   BIGINT = (SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = 'DH52500412' AND MaLHP = 'LHP_252_CS201_02');

-- Sample Attendance rows (BUOI_DIEM_DANH)
INSERT INTO dbo.BUOI_DIEM_DANH (MaDK_KQHT, BuoiSo, NgayHoc, SoTietBuoi, TrangThaiChuyenCan, CoKhoaDiemDanhCuoi) VALUES
(@DK_Tuan_CS315_Now, 1, '2026-09-14', 4, N'Có mặt',          0),
(@DK_Tuan_CS315_Now, 2, '2026-09-21', 4, N'Đi trễ',          0),
(@DK_Khoa_CS315_Now, 1, '2026-09-14', 4, N'Vắng không phép', 0),
(@DK_Khoa_CS315_Now, 2, '2026-09-21', 4, N'Vắng không phép', 0),
(@DK_Bao_CS315_Now,  1, '2026-09-14', 4, N'Đi trễ',          0),
(@DK_Bao_CS315_Now,  2, '2026-09-21', 4, N'Đi trễ',          0),
(@DK_Tuan_CS301_Now, 1, '2026-09-16', 3, N'Có mặt',          1),
(@DK_Khoa_CS301_Now, 1, '2026-09-16', 3, N'Đi trễ',          1);

/*------------------------------------------------------------------------------
  5. EXAMS (BLIND GRADING), APPEALS & APPROVAL PROPOSALS
------------------------------------------------------------------------------*/
PRINT N'[04] 5. Seeding TUI_BAI_THI, BAI_THI_PHACH, DON_PHUC_KHAO & TO_TRINH_PHE_DUYET...';

INSERT INTO dbo.TUI_BAI_THI
    (MaTuiBaiThi, MaLHP, MaGVCham, MaPhongThi, NgayThi, CaThi, CanBoCoiThi1, CanBoCoiThi2, DaBanGiaoDeThi, TrangThaiTui)
VALUES
('TUI_261_CS315_01', 'LHP_CS315_01', 'GV0089', 'C502', '2026-12-16', 'Ca 1 (07:30)', N'ThS. Nguyễn Minh Tâm', N'ThS. Lê Hoàng Nam',    1, N'Đã giao chấm'),
('TUI_261_CS301_01', 'LHP_CS301_02', 'GV0142', 'C501', '2026-12-17', 'Ca 2 (09:45)', N'TS. Phạm Minh Đức',    N'ThS. Trần Thanh Tùng', 1, N'Đã giao chấm'),
('TUI_252_CS315_01', 'LHP_252_CS315_01', 'GV0089', 'C502', '2026-06-05', 'Ca 1 (07:30)', N'ThS. Nguyễn Minh Tâm', N'ThS. Lê Hoàng Nam', 1, N'Đã ghép phách');

-- Blind-grading exam scripts (BAI_THI_PHACH - UNIQUE SoPhachAnDanh)
INSERT INTO dbo.BAI_THI_PHACH (MaTuiBaiThi, MaDK_KQHT, SoBaoDanh, SoPhachAnDanh, DiemThiPhach, CoVangThi, GhiChuBaiThi) VALUES
('TUI_261_CS315_01', @DK_Tuan_CS315_Now, 'SBD-261-0302', 'PH261-8841A', 8.25, 0, NULL),
('TUI_261_CS315_01', @DK_Bao_CS315_Now,  'SBD-261-0303', 'PH261-1093C', 0.00, 1, N'Vắng thi'),
('TUI_261_CS315_01', @DK_Ha_CS315_Now,   'SBD-261-0304', 'PH261-4420F', 7.50, 0, NULL),
('TUI_261_CS315_01', @DK_Huy_CS315_Now,  'SBD-261-0305', 'PH261-7719B', 9.00, 0, N'Trình bày sạch đẹp'),
('TUI_261_CS315_01', @DK_Hanh_CS315_Now, 'SBD-261-0306', 'PH261-9902K', NULL, 0, NULL), -- Unscored to test ERR-EXAM-001 on bag lock

('TUI_261_CS301_01', @DK_Tuan_CS301_Now, 'SBD-261-0401', 'PH261-5510E', 8.50, 0, NULL),
('TUI_261_CS301_01', @DK_Khoa_CS301_Now, 'SBD-261-0402', 'PH261-5511G', 7.00, 0, NULL),
('TUI_261_CS301_01', @DK_Huy_CS301_Now,  'SBD-261-0403', 'PH261-5512H', 9.25, 0, NULL),
('TUI_261_CS301_01', @DK_Hanh_CS301_Now, 'SBD-261-0404', 'PH261-5513J', NULL, 0, NULL),

('TUI_252_CS315_01', @DK_Tuan_CS315_252, 'SBD-252-0101', 'PH252-7701A', 6.00, 0, NULL);

-- Grade Appeals (DON_PHUC_KHAO - UNIQUE MaDK_KQHT)
INSERT INTO dbo.DON_PHUC_KHAO (MaDK_KQHT, MaGVChamPK, NgayGui, DiemCu, DiemMoi, LyDoPhucKhao, GhiChuKetQua, TrangThai) VALUES
(@DK_Tuan_CS315_252, 'GV0142', DATEADD(DAY, -1, @NowVN), 6.00, 7.50, N'Đề nghị rà soát lại phần chấm câu 4b thiết kế REST API.', N'Khoa đề xuất cộng sót 1.5đ -> đã lập tờ trình mở khóa sửa điểm.', N'Chờ chấm phúc khảo'),
(@DK_Khoa_CS301_252, 'GV0215', DATEADD(DAY, -1, @NowVN), 4.50, NULL, N'Xin xem lại tổng điểm các câu phần sơ đồ tuần tự.',        NULL,                                                              N'Chờ chấm phúc khảo'),
(@DK_Linh_CS201_252, 'GV0089', DATEADD(DAY, -3, @NowVN), 7.00, 7.00, N'Xin kiểm tra lại bài thi cuối kỳ câu cây nhị phân.',       N'Điểm chấm lại khớp điểm cũ 7.00.',                               N'Hoàn tất – Giữ nguyên điểm');

-- Approval Proposals (TO_TRINH_PHE_DUYET - SoD compliant: NguoiDuyet != NguoiLap)
INSERT INTO dbo.TO_TRINH_PHE_DUYET
    (NguoiLap, NguoiDuyet_TPDT, NguoiDuyet_BGH, LoaiToTrinh, MaThamChieu, TieuDe, ChiTietCu, ChiTietDeXuat, LyDo, FileMinhChung, SoQuyetDinh, NgayLap, NgayDuyet_TPDT, TrangThai)
VALUES
('CV_MINHNV', NULL,       NULL, N'Điều chỉnh điểm',      CAST(@DK_Tuan_CS315_252 AS VARCHAR(50)),
 N'Mở khóa điều chỉnh điểm cuối kỳ sau chấm phúc khảo', N'CK: 6.00 (TK: 7.0 – B)', N'CK: 7.50 (TK: 7.8 – B)',
 N'Biên bản chấm phúc khảo Khoa CNTT cộng sót 1.5 điểm câu 4b.', N'["baithi_trang1.jpg","baithi_cau4b.jpg","BB_PhucKhao.pdf"]', NULL,
 '2026-11-22 14:30:00', NULL, N'Chờ Trưởng P.ĐT duyệt'),

('CV_MINHNV', NULL,       NULL, N'Hủy lớp học phần',     'LHP_CS410_01',
 N'Hủy lớp không đủ sĩ số tối thiểu sau Đợt 1', N'Chờ duyệt hủy (12/20 SV)', N'Đã hủy (Giải phóng phòng PM04)',
 N'Kết thúc Đợt 1 sĩ số 12 sinh viên, thấp hơn mức tối thiểu 20.', NULL, NULL,
 '2026-11-22 16:00:00', NULL, N'Chờ Trưởng P.ĐT duyệt'),

('CV_MINHNV', 'TP_HAINQ', NULL, N'Quyết định Tốt nghiệp', 'DOT_TN_2027_01',
 N'Công nhận Tốt nghiệp Đợt 1/2027 (DOT_TN_2027_01)', N'Đủ điều kiện tốt nghiệp', N'Đã tốt nghiệp (Cấp số hiệu văn bằng)',
 N'Đã qua Trưởng Phòng Đào tạo thẩm định đạt 4/4 điều kiện theo chương trình khung từng khóa.', N'["DS_DeNghi_TN_2027_01.pdf"]', NULL,
 '2026-11-23 10:15:00', '2026-11-24 09:00:00', N'Chờ Ban Giám hiệu phê duyệt'),

('CV_MINHNV', NULL,       NULL, N'YEU_CAU_CAP_TK',        'DH52600089,GV0311',
 N'Yêu cầu kích hoạt tài khoản tân sinh viên & giảng viên mới', N'Chưa cấp TK', N'Kích hoạt tài khoản Đang hoạt động',
 N'Phòng Đào tạo đã hoàn tất nạp hồ sơ gốc tân SV DH52600089 và GV GV0311, đề nghị Trung tâm CNTT cấp tài khoản.', NULL, NULL,
 '2026-11-25 08:45:00', NULL, N'Chờ IT cấp tài khoản');

DECLARE @TT_TotNghiep INT = (SELECT TOP (1) MaToTrinh FROM dbo.TO_TRINH_PHE_DUYET WHERE MaThamChieu = 'DOT_TN_2027_01');

/*------------------------------------------------------------------------------
  6. FINANCE: CONG_NO_HOC_KY, GIAO_DICH_VIETQR & PHIEU_HOAN_PHI
------------------------------------------------------------------------------*/
PRINT N'[04] 6. Seeding CONG_NO_HOC_KY, GIAO_DICH_VIETQR & PHIEU_HOAN_PHI...';

INSERT INTO dbo.CONG_NO_HOC_KY
    (MaSV, MaHocKy, HocPhiTC, PhiBHYT, CoDangKyBHTN, PhiBHTN, TienMienGiam, KhauTruKyTruoc, TongPhaiThu, DaThanhToan, ConNo, FileBienLaiPDF, TrangThaiCongNo)
VALUES
('DH52302228', 'HK1_2627', 11700000,      0, 0,      0,       0, 1950000,  9750000,        0,  9750000, NULL,                N'Chờ thanh toán'),
('DH52302228', 'HK2_2526', 10400000,      0, 0,      0,       0,       0, 10400000, 10400000,        0, 'BL-2026-008412.pdf', N'Đã thanh toán đủ'),
('DH52500412', 'HK1_2627', 10400000, 884520, 1, 150000,       0,  384520, 11050000,        0, 11050000, NULL,                N'Chờ thanh toán'),
('DH52301845', 'HK1_2627',  7800000, 884520, 0,      0, 3900000,       0,  4784520,  4784520,        0, 'BL-2026-009102.pdf', N'Đã thanh toán đủ'),
('DH52403110', 'HK1_2627',  9750000, 884520, 0,      0,       0,       0, 10634520,        0, 10634520, NULL,                N'Chờ thanh toán');

DECLARE @CN_Tuan_261 BIGINT = (SELECT MaCongNo FROM dbo.CONG_NO_HOC_KY WHERE MaSV = 'DH52302228' AND MaHocKy = 'HK1_2627');
DECLARE @CN_Tuan_252 BIGINT = (SELECT MaCongNo FROM dbo.CONG_NO_HOC_KY WHERE MaSV = 'DH52302228' AND MaHocKy = 'HK2_2526');
DECLARE @CN_Linh_261 BIGINT = (SELECT MaCongNo FROM dbo.CONG_NO_HOC_KY WHERE MaSV = 'DH52500412' AND MaHocKy = 'HK1_2627');

-- VietQR transactions (1 confirmed with non-NULL MaGDNganHang, 2 pending with NULL MaGDNganHang verifying filtered UNIQUE index)
INSERT INTO dbo.GIAO_DICH_VIETQR
    (MaCongNo, NguoiDoiSoat_KT, MaThamChieuQR, SoTien, SoTienThucNhan, AnhBienLai, CreatedAt, ThoiGianDoiSoat, MaGDNganHang, CoQuaHan24h, TrangThai)
VALUES
(@CN_Tuan_252, 'KT_HUONGTT', 'STU252DH52302228K4B1', 10400000, 10400000, 'bienlai_hk2_2526.png',   '2026-04-09 15:10:00', '2026-04-10 10:25:00', 'FT261008819201', 0, N'Đã xác nhận'),
(@CN_Tuan_261, NULL,         'STU261DH52302228A9F2',  9750000, NULL,     'bienlai_vcb_1512.png',   '2026-12-15 23:42:00', NULL,                  NULL,             1, N'Chờ đối soát'),
(@CN_Linh_261, NULL,         'STU261DH52500412M8P4', 11050000, NULL,     'bienlai_mbbank_1612.png','2026-12-16 14:20:00', NULL,                  NULL,             0, N'Chờ đối soát');

INSERT INTO dbo.PHIEU_HOAN_PHI (MaCongNo, MaLHP_BiHuy, NguoiXuLy_KT, SoTienHoan, GhiChu, TrangThai) VALUES
(@CN_Tuan_261, 'LHP_CS405_02', NULL, 1950000, N'Tự động sinh do hủy lớp LHP_CS405_02 sau chốt sổ.', N'Chờ Kế toán xử lý');

/*------------------------------------------------------------------------------
  7. CTSV, DRL, ACTIVITIES, CERTIFICATES, THESIS (T5/T11) & GRADUATION
------------------------------------------------------------------------------*/
PRINT N'[04] 7. Seeding PHIEU_DRL, HOAT_DONG_CTSV, THAM_GIA, CHUNG_CHI_SV, KHOA_LUAN & HO_SO_TN...';

INSERT INTO dbo.PHIEU_DIEM_REN_LUYEN
    (MaSV, MaHocKy, MaCVHT, DiemSan, KqSHCD, KqKhamSK, LoaiCuTru, DiaChiCuTru, TrangThaiCuTru, AnhVNeID,
     DiemTruMuc2, DiemCongMuc3, ChiTietDiemJSON, DiemCap1_SV, DiemCap2_CVHT, DiemCap3_CTSV, XepLoaiDRL, GhiChuCVHT, TrangThaiDRL,
     MaSoBHXH, AnhTheBHYT, CoMienThuBHYT, TrangThaiBHYT)
VALUES
('DH52302228', 'HK1_2627', 'GV0142', 70, 1, 1, N'Ngoại trú (Thuê trọ)', N'180/12 Cao Lỗ, P.4, Q.8, TP.HCM', N'Đạt', 'vneid_dh52302228.png',
 0, 16, N'{"c1":{"m1":18,"m2":25,"m3":16,"m4":22,"m5":5}}', 86, NULL, NULL, NULL, NULL, N'Chờ CVHT duyệt',
 '7923012345', 'bhyt_tuan_2026.jpg', 1, N'Hợp lệ – Đã miễn thu'),

('DH52301845', 'HK1_2627', 'GV0142', 70, 0, 1, N'Chưa khai báo', NULL, N'Chưa khai báo', NULL,
 20, 8, N'{"c1":{"m1":14,"m2":5,"m3":8,"m4":20,"m5":0},"c2":{"m1":14,"m2":5,"m3":8,"m4":20,"m5":0}}', 47, 47, NULL, NULL,
 N'Tự kết chuyển điểm sàn do vi phạm SHCD/Cư trú.', N'Chờ CTSV chốt',
 '7923099881', 'bhyt_khoa_2026.jpg', 0, N'Chờ CTSV duyệt'),

('DH52300988', 'HK1_2627', 'GV0142', 70, 1, 1, N'Nội trú KTX', N'Ký túc xá STU – Phòng B204', N'Đạt', 'vneid_dh52300988.jpg',
 0, 20, N'{"c1":{"m1":20,"m2":25,"m3":20,"m4":25,"m5":8},"c2":{"m1":20,"m2":25,"m3":20,"m4":25,"m5":8}}', 98, 98, NULL, NULL,
 N'Đã duyệt Cấp Lớp, chuyển Phòng CTSV chốt.', N'Chờ CTSV chốt',
 '7923055667', 'bhyt_huy_2026.jpg', 1, N'Hợp lệ – Đã miễn thu'),

('DH52301104', 'HK1_2627', 'GV0142', 70, 1, 1, N'Ngoại trú', N'Quận 8, TP.HCM', N'Đạt', 'vneid_dh52301104.png',
 0, 14, N'{"c1":{"m1":18,"m2":25,"m3":14,"m4":23,"m5":6}}', 86, NULL, NULL, NULL, NULL, N'Chờ CVHT duyệt',
 NULL, NULL, 0, N'Chưa kê khai'),

('DH52500412', 'HK1_2627', 'GV0089', 70, 1, 0, N'Ngoại trú', N'Đường Phạm Thế Hiển, Q.8, TP.HCM', N'Đạt', 'vneid_dh52500412.png',
 5, 12, N'{"c1":{"m1":17,"m2":20,"m3":12,"m4":22,"m5":4}}', 75, NULL, NULL, NULL, NULL, N'Sinh viên đang chấm',
 '7925011223', 'bhyt_linh_2026.png', 0, N'Chờ CTSV duyệt'),

('DH52403110', 'HK1_2627', 'GV0089', 70, 1, 1, N'Nội trú KTX', N'Phòng B304 – KTX STU', N'Đạt', 'vneid_dh52403110.png',
 0, 8, N'{"c1":{"m1":16,"m2":25,"m3":8,"m4":20,"m5":0}}', 69, NULL, NULL, NULL, NULL, N'Sinh viên đang chấm',
 NULL, NULL, 0, N'Chưa kê khai');

INSERT INTO dbo.HOAT_DONG_CTSV (MaHoatDong, MaHocKy, TenHoatDong, NgayToChuc, DiemCongMuc3, SoNgayCTXH, TrangThai) VALUES
('HD_261_01', 'HK1_2627', N'Chiến dịch Tình nguyện Mùa Hè Xanh 2026 (Mặt trận TP.HCM)',       '2026-08-18', 5, 2.0, N'Đang áp dụng'),
('HD_261_02', 'HK1_2627', N'Hiến máu nhân đạo STU – Giọt hồng yêu thương Đợt 1',             '2026-09-24', 4, 1.5, N'Đang áp dụng'),
('HD_261_03', 'HK1_2627', N'Chương trình Đại sứ Gen G 2026 – Webinar Net Zero & STU',        '2026-10-16', 4, 1.0, N'Đang áp dụng'),
('HD_261_04', 'HK1_2627', N'Hội thảo chuyên đề Java Core API & Bảo mật OWASP – Khoa CNTT',   '2026-11-18', 3, 1.0, N'Đang áp dụng');

INSERT INTO dbo.THAM_GIA_HOAT_DONG (MaHoatDong, MaSV, NgayGhiNhan) VALUES
('HD_261_01', 'DH52302228', '2026-08-20 09:00:00'),
('HD_261_02', 'DH52302228', '2026-09-25 10:00:00'),
('HD_261_03', 'DH52302228', '2026-10-17 14:00:00'),
('HD_261_04', 'DH52302228', '2026-11-19 15:00:00'),
('HD_261_02', 'DH52301845', '2026-09-25 10:05:00'),
('HD_261_03', 'DH52403110', '2026-10-17 14:10:00'),
('HD_261_04', 'DH52403110', '2026-11-19 15:10:00'),
('HD_261_01', 'DH52300988', '2026-08-20 09:15:00'),
('HD_261_02', 'DH52300988', '2026-09-25 10:15:00');

INSERT INTO dbo.CHUNG_CHI_SINH_VIEN (MaSV, MaLoaiCC, NguoiDuyet, SoHieuChungChi, NgayCap, KetQua_DiemSo, FileScan, TrangThaiCC) VALUES
('DH52302228', 'CC_GDQP_D23',  'CV_MINHNV', 'GDQP-2025-02228', '2025-07-15', N'Khá (7.8)',   'GDQP_DH52302228.pdf',  N'Đã cấp phát'),
('DH52302228', 'CC_GDTC_D23',  'CV_MINHNV', 'GDTC-2025-02228', '2025-08-10', N'Đạt',         'GDTC_DH52302228.pdf',  N'Đã cấp phát'),
('DH52302228', 'CC_TOEIC_D23', NULL,        'IIG-2026-88412',  '2026-10-12', N'650 TOEIC',   'TOEIC_650_Scan.pdf',   N'Chờ duyệt'),
('DH52301845', 'CC_GDQP_D23',  'CV_MINHNV', 'GDQP-2025-01845', '2025-07-15', N'Đạt (7.0)',   'GDQP_DH52301845.pdf',  N'Đã cấp phát'),
('DH52200912', 'CC_GDQP_D22',  'CV_MINHNV', 'GDQP-2024-00912', '2024-06-12', N'Giỏi (8.6)',  'GDQP_DH52200912.pdf',  N'Đã cấp phát'),
('DH52200912', 'CC_TOEIC_D22', 'CV_MINHNV', 'IIG-2025-44109',  '2025-09-20', N'710 TOEIC',   'TOEIC_DH52200912.pdf', N'Hợp lệ'),
('DH52500412', 'CC_IELTS_D25', 'CV_MINHNV', 'BC-2026-99014',   '2026-08-05', N'6.5 IELTS',   'IELTS_DH52500412.pdf', N'Hợp lệ');

-- Thesis Batches (Independent of NAM_HOC_HOC_KY - Default T5 '05-01' & T11 '11-01', DotSo 1..12)
INSERT INTO dbo.KHOA_LUAN_TOT_NGHIEP
    (NamToChuc, DotSo, NgayMoMacDinh, DotMoKhoaLuan, NgayMoDKDeTai, HanNopLV, NgayBaoVeDuKien, TrangThaiDot)
VALUES
(2026, 2, '11-01', N'Đợt 2 – Tháng 11/2026 (Độc lập Học kỳ)', '2026-11-01', '2027-02-10', '2027-02-20', N'Đang mở'),
(2027, 1, '05-01', N'Đợt 1 – Tháng 5/2027 (Độc lập Học kỳ)',  '2027-05-01', '2027-08-10', '2027-08-20', N'Đang mở'),
(2027, 2, '11-01', N'Đợt 2 – Tháng 11/2027 (Độc lập Học kỳ)', '2027-11-01', '2028-02-10', '2028-02-20', N'Kế hoạch');

DECLARE @KL_2027_D1 INT = (SELECT MaKhoaLuan FROM dbo.KHOA_LUAN_TOT_NGHIEP WHERE NamToChuc = 2027 AND DotSo = 1);

-- Thesis Registrations (MaDK_KQHT NULL allowed for multiple rows via filtered UNIQUE index)
INSERT INTO dbo.DANG_KY_KHOA_LUAN
    (MaKhoaLuan, MaSV, MaDK_KQHT, MaGVHuongDan, MaGVPhanBien, TenDeTai, ThongTinHoiDong, NhanXetTienDo,
     CoChoPhepBaoVe, DiemGVHuongDan, DiemGVPhanBien, DiemHoiDongBV, DiemTongKetKL, DiemChu, DiemHe4, TrangThaiKhoaLuan)
VALUES
(@KL_2027_D1, 'DH52302228', NULL, 'GV0089', 'GV0142',
 N'Xây dựng Hệ thống Cổng thông tin Đào tạo Tín chỉ (STU Academic Training Portal)',
 N'Hội đồng CNTT-01 (P.C501)', N'Hoàn thành 100% tài liệu BRD/SRS/FRS, CSDL 37 bảng và mã nguồn.',
 1, 9.20, 8.80, 9.00, 9.0, 'A', 4.0, N'Đã khóa điểm bảo vệ'),

(@KL_2027_D1, 'DH52200912', NULL, 'GV0215', 'GV0089',
 N'Ứng dụng AI phát hiện bất thường SQL Injection thời gian thực trên Java API Gateway',
 N'Hội đồng CNTT-02 (P.C502)', N'Sản phẩm demo chạy ổn định, đủ điều kiện ra Hội đồng bảo vệ.',
 1, 8.50, 8.00, 8.40, 8.3, 'B', 3.0, N'Đủ điều kiện bảo vệ'),

(@KL_2027_D1, 'DH52300988', NULL, 'GV0142', 'GV0089',
 N'Ứng dụng nhắn tin & gọi video thời gian thực đa nền tảng bằng .NET MAUI',
 N'Hội đồng CNTT-02 (P.C502)', N'Đang hoàn thiện tính năng gọi video WebRTC, dự kiến nộp quyển đúng hạn.',
 NULL, NULL, NULL, NULL, NULL, NULL, NULL, N'Đã giao đề tài');

-- Graduation Evaluation Records (Independent of NAM_HOC_HOC_KY - stores NguongApDungJSON snapshot & 4 flags)
INSERT INTO dbo.HO_SO_XET_TOT_NGHIEP
    (MaSV, MaToTrinh, NamXetTN, MaDotXetTN, NgayChayXet, NguongApDungJSON,
     DatDK1_TinChi, DatDK2_MonBatBuoc_CPA, DatDK3_CTXH, DatDK4_ChungChi, KetQuaXet, LyDoChuaDat, XepLoaiTN, SoHieuVanBang)
VALUES
('DH52200912', @TT_TotNghiep, 2027, 'DOT_TN_2027_01', '2026-11-23 09:30:00',
 N'{"maCTK":"CTK_CNTT_K22","nienKhoa":"D22","tongTC":135,"cpaMin":2.00,"ctxhMin":10.0}',
 1, 1, 1, 1, N'Đủ điều kiện', NULL, N'Giỏi', NULL),

('DH52302228', NULL, 2027, 'DOT_TN_2027_01', '2026-11-23 09:30:00',
 N'{"maCTK":"CTK_CNTT_K23","nienKhoa":"D23","tongTC":135,"cpaMin":2.00,"ctxhMin":10.0}',
 1, 1, 1, 0, N'Chưa đủ điều kiện', N'Chứng chỉ TOEIC >= 500 (Khóa D23) đang Chờ duyệt hậu kiểm.', NULL, NULL),

('DH52500412', NULL, 2027, 'DOT_TN_2027_01', '2026-11-23 09:30:00',
 N'{"maCTK":"CTK_CNTT_K25_CLC","nienKhoa":"D25","tongTC":140,"cpaMin":2.50,"ctxhMin":12.0}',
 1, 0, 0, 1, N'Chưa đủ điều kiện', N'CPA 2.38 < 2.50 và CTXH 10.5 < 12.0 ngày (Ngưỡng CLC D25).', NULL, NULL);

/*------------------------------------------------------------------------------
  8. NOTIFICATIONS (PDF) & AUDIT LOG
------------------------------------------------------------------------------*/
PRINT N'[04] 8. Seeding THONG_BAO (PDF) & AUDIT_LOG...';

INSERT INTO dbo.THONG_BAO
    (NguoiDang, MaKhoa, TieuDe, TomTat, FilePDF_GUID, TenFileGoc, KichThuocFile, CapThongBao, CoGhimTin, NgayDang, TrangThai)
VALUES
('CV_MINHNV', NULL,
 N'Thông báo Kế hoạch Đăng ký Học phần HK1 Năm học 2026–2027 (Đợt chính thức & Đợt điều chỉnh)',
 N'Lịch mở cổng ĐKHP Đợt 1 (20/11–30/11/2026) và Đợt điều chỉnh (03/12–05/12/2026). Áp dụng đúng 3 điều kiện BR-05 và khóa lạc quan RowVersion BR-06.',
 'a1b2c3d4-0001-4a5b-8c9d-000000000101.pdf', N'TB_DKHP_HK1_2627.pdf', '1.8 MB', N'Cấp Trường', 1, '2026-11-23 08:30:00', N'Hiển thị'),

('CV_MINHNV', NULL,
 N'Thông báo Hạn chót đóng Học phí & BHYT HK1 2026–2027 và Quy định Khóa cổng quá hạn',
 N'Hạn chót đóng học phí HK1_2627 là 23:59:59 ngày 15/12/2026 (+07:00). Nộp minh chứng VietQR đúng hạn không bị khóa cổng trong 24h làm việc hành chính.',
 'a1b2c3d4-0002-4a5b-8c9d-000000000102.pdf', N'TB_HanChotHocPhi_HK1_2627.pdf', '920 KB', N'Cấp Trường', 1, '2026-11-20 14:15:00', N'Hiển thị'),

('CV_MINHNV', NULL,
 N'Quyết định mở Đợt 2 Khóa luận Tốt nghiệp cố định Tháng 11/2026',
 N'Khóa luận Tốt nghiệp vận hành độc lập học kỳ theo các đợt định kỳ Tháng 5 & Tháng 11 (mở rộng linh hoạt DotSo 1..12).',
 'a1b2c3d4-0003-4a5b-8c9d-000000000103.pdf', N'QD_KhoaLuan_Dot2_T11_2026.pdf', '2.4 MB', N'Cấp Trường', 0, '2026-11-01 09:00:00', N'Hiển thị'),

('GVK_CNTT', 'CNTT',
 N'Thông báo lịch nộp báo cáo tiến độ Khóa luận Tốt nghiệp Đợt 2 (Tháng 11/2026) – Khoa CNTT',
 N'Sinh viên Khoa CNTT nộp báo cáo tiến độ cho GVHD trước ngày 10/12/2026 để xác nhận điều kiện bảo vệ trên hệ thống.',
 'a1b2c3d4-0004-4a5b-8c9d-000000000201.pdf', N'TB_TienDo_KLTN_CNTT.pdf', '2.1 MB', N'Cấp Khoa', 1, '2026-11-22 10:00:00', N'Hiển thị'),

('GVK_CNTT', 'CNTT',
 N'Thông báo bàn giao đề thi cuối kỳ Học kỳ 1 Năm học 2026–2027 – Khoa CNTT',
 N'Các bộ môn Khoa CNTT hoàn tất đề cử cán bộ coi/chấm thi và bàn giao đề thi đúng quy định khảo thí.',
 'a1b2c3d4-0005-4a5b-8c9d-000000000202.pdf', N'TB_BanGiaoDe_CNTT.pdf', '900 KB', N'Cấp Khoa', 0, '2026-11-24 14:15:00', N'Hiển thị');

INSERT INTO dbo.AUDIT_LOG
    (NguoiThucHien, NguoiPheDuyet, LoaiNghiepVu, TenBang, MaBanGhi, DuLieuCu, DuLieuMoi, LyDo, ThoiGian)
VALUES
('IT_ADMIN', 'TP_HAINQ', N'Nghiệm thu chuyển đổi dữ liệu đầu kỳ', 'SINH_VIEN', 'MIGRATION_GOLIVE_2026',
 N'{"source":"Legacy_DB"}', N'{"status":"RECONCILED_100_PERCENT_CPA","stepsCompleted":6}',
 N'Hoàn tất nạp và đối chiếu 6 bước chuyển đổi dữ liệu lịch sử trước Go-live (BR-25).', '2026-11-25 10:00:00'),

('CV_MINHNV', 'TP_HAINQ', N'Chuyển lớp sinh viên Bảo lưu (VAL-17)', 'SINH_VIEN', 'DH52400119',
 N'{"MaLopHC":"D24_TH02","TrangThaiHocVu":"Đang học"}', N'{"MaLopHC":"D23_TH03","TrangThaiHocVu":"Bảo lưu"}',
 N'Cập nhật lớp hành chính khi bảo lưu, bảo toàn nguyên trạng MSSV gốc DH52400119.', '2026-11-25 11:30:00');

COMMIT TRANSACTION;
PRINT N'[04] Completed 04_seed_rbac_and_demo_data.sql successfully.';
GO
