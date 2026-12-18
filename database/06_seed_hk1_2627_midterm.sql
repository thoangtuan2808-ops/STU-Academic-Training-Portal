/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - HK1_2627 MIDTERM OPERATIONAL DATA SEED (WEEK 8/15)
  File:        database/06_seed_hk1_2627_midterm.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  Schema:      100% compatible with 02_ddl_37tables_62fks.sql (37 tables - 62 FKs - 82 CHECKs)
               & 03_triggers_and_security.sql (ZERO DDL changes; preserves [stu_api_user])

  MỤC ĐÍCH & PHẠM VI:
    - Nạp dữ liệu vận hành giữa học kỳ hiện tại HK1_2627 (Tuần 8/15 — đầu tháng 12/2026:
      NgayBatDau = '2026-10-12', NgayKetThuc = '2027-01-24', Tuần 8 = 30/11/2026 – 06/12/2026)
      cho 800 sinh viên khóa D23 (Khoa CNTT).
    - HOÀN TOÀN IDEMPOTENT: có thể chạy lại nhiều lần không trùng khóa, không nhân đôi
      ngày CTXH, KHÔNG xóa hay làm ảnh hưởng dữ liệu 6 học kỳ lịch sử HK1_2324..HK2_2526.
    - Khớp chính xác 9 lớp học phần mẫu của DH52302228 (Trần Hoàng Tuấn — D23_TH03),
      mở đủ 117 LHP cho toàn bộ 800 SV D23 với 0 xung đột lịch 3D (Phòng / GV / SV),
      tôn trọng trần 15 TC (cảnh báo) và 30 TC (thường), công thức học phí
      SoTinChi * DonGiaTinChi * HeSoHocPhi, 2 phiếu dạy bù đã duyệt, điểm danh 8 buổi,
      điểm QT nháp, công nợ + VietQR (85% đã nộp / 10% chờ đối soát / 5% khóa cổng BR-23),
      ĐRL sàn 70đ + 3 hoạt động CTXH và 3 thông báo mới của HK1_2627.

  CÁCH CHẠY:
    sqlcmd -S localhost -E -f 65001 -i database\06_seed_hk1_2627_midterm.sql
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;
GO

DECLARE @BcryptStu2026 VARCHAR(255) = '$2a$10$YDFaTXeIbf.6tbSDXKxDvuLFBJPL4i.rciAM0.lmVY3diZqEf0DIm';
DECLARE @MaHK          VARCHAR(10)  = 'HK1_2627';
DECLARE @DonGiaTC      DECIMAL(18,0)= 650000;
DECLARE @PhiBHYT_HK    DECIMAL(18,0)= 884520;
DECLARE @PhiBHTN_HK    DECIMAL(18,0)= 150000;

BEGIN TRY
    BEGIN TRANSACTION;

    /*==========================================================================
      PHẦN 1: HỌC KỲ HIỆN TẠI HK1_2627 (TUẦN 8/15: 2026-10-12 -> 2027-01-24)
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 1. Đảm bảo bản ghi học kỳ hiện tại HK1_2627 trong NAM_HOC_HOC_KY...';

    DECLARE @MocJson NVARCHAR(MAX) =
        N'{"dotChinhStart":"2026-09-21T08:00:00+07:00","dotChinhEnd":"2026-09-30T23:59:59+07:00",'
      + N'"dotDieuChinhStart":"2026-10-05T08:00:00+07:00","dotDieuChinhEnd":"2026-10-08T23:59:59+07:00",'
      + N'"hanCuTru":"2026-12-20","hanCap1SV":"2027-01-10","hanCap2CVHT":"2027-01-18","hanCap3CTSV":"2027-01-24"}';

    DECLARE @LichLeJson NVARCHAR(MAX) =
        N'[{"maKyNghi":"TET_DL_2027","tenNgayLe":"Tết Dương lịch 2027","tuNgay":"2027-01-01","denNgay":"2027-01-01"}]';

    DECLARE @ThuLaoJson NVARCHAR(MAX) =
        N'{"CuNhan":140000,"ThacSi":180000,"TienSi":250000,"PGS":320000,"GS":400000}';

    IF NOT EXISTS (SELECT 1 FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = @MaHK)
    BEGIN
        INSERT INTO dbo.NAM_HOC_HOC_KY
            (MaHocKy, NamHoc, NgayBatDau, NgayKetThuc, LoaiKy, MocDKHP_DRL_JSON,
             NgayChotSoDK, NgayHanChotHocPhi, DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen,
             DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON, TrangThaiDotDK)
        VALUES
            (@MaHK, '2026-2027', '2026-10-12', '2027-01-24', N'Chính', @MocJson,
             '2026-10-09 17:00:00', '2026-11-15', @DonGiaTC, @PhiBHYT_HK, @PhiBHTN_HK,
             120000, @ThuLaoJson, @LichLeJson, N'Đã khóa sổ đăng ký');
    END
    ELSE
    BEGIN
        UPDATE dbo.NAM_HOC_HOC_KY
        SET NamHoc            = '2026-2027',
            NgayBatDau        = '2026-10-12',
            NgayKetThuc       = '2027-01-24',
            LoaiKy            = N'Chính',
            MocDKHP_DRL_JSON  = @MocJson,
            NgayChotSoDK      = '2026-10-09 17:00:00',
            NgayHanChotHocPhi = '2026-11-15',
            DonGiaTinChi      = CASE WHEN DonGiaTinChi > 0 THEN DonGiaTinChi ELSE @DonGiaTC END,
            PhiBHYT           = CASE WHEN PhiBHYT > 0 THEN PhiBHYT ELSE @PhiBHYT_HK END,
            PhiBHTN_TuNguyen  = CASE WHEN PhiBHTN_TuNguyen > 0 THEN PhiBHTN_TuNguyen ELSE @PhiBHTN_HK END,
            DonGiaCoiThi      = CASE WHEN DonGiaCoiThi > 0 THEN DonGiaCoiThi ELSE 120000 END,
            DinhMucThuLaoJSON = COALESCE(DinhMucThuLaoJSON, @ThuLaoJson),
            LichNghiLeJSON    = @LichLeJson,
            TrangThaiDotDK    = N'Đã khóa sổ đăng ký'
        WHERE MaHocKy = @MaHK;

        -- Đồng bộ biến @DonGiaTC / @PhiBHYT_HK theo giá trị thực trong DB
        SELECT @DonGiaTC = DonGiaTinChi, @PhiBHYT_HK = PhiBHYT
        FROM dbo.NAM_HOC_HOC_KY
        WHERE MaHocKy = @MaHK;
    END

    /*==========================================================================
      PHẦN 2: PHÒNG HỌC, KHOA/MÔN HỌC DỰ PHÒNG & GIẢNG VIÊN KHOA CNTT
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 2. Đảm bảo đủ phòng học (LT + Phòng máy), 14 môn HK7 và giảng viên CNTT...';

    -- 2A. Phòng học (chỉ INSERT nếu chưa có)
    DECLARE @Rooms TABLE (
        MaPhong      VARCHAR(15)  NOT NULL,
        TenPhong     NVARCHAR(50) NOT NULL,
        SucChuaToiDa INT          NOT NULL,
        LoaiPhong    NVARCHAR(20) NOT NULL
    );
    INSERT INTO @Rooms (MaPhong, TenPhong, SucChuaToiDa, LoaiPhong) VALUES
    -- 8 phòng bắt buộc theo lịch thực tế
    ('C701',      N'Phòng Lý thuyết C701',        70, N'Lý thuyết'),
    ('C703',      N'Phòng Lý thuyết C703',        70, N'Lý thuyết'),
    ('C704',      N'Phòng Lý thuyết C704',        70, N'Lý thuyết'),
    ('C705',      N'Phòng Lý thuyết C705',        70, N'Lý thuyết'),
    ('PM02_B308', N'Phòng Máy tính 02 – B308',    45, N'Thực hành'),
    ('PM03_B306', N'Phòng Máy tính 03 – B306',    45, N'Thực hành'),
    ('PM04_B304', N'Phòng Máy tính 04 – B304',    45, N'Thực hành'),
    ('PM07_B309', N'Phòng Máy tính 07 – B309',    45, N'Thực hành'),
    -- Phòng mở rộng phục vụ xếp lịch 800 SV không trùng 3D + phòng dạy bù dự phòng C604
    ('C601',      N'Phòng Lý thuyết C601',        90, N'Lý thuyết'),
    ('C602',      N'Phòng Lý thuyết C602',        90, N'Lý thuyết'),
    ('C603',      N'Phòng Lý thuyết C603',        90, N'Lý thuyết'),
    ('C604',      N'Phòng Lý thuyết C604',        90, N'Lý thuyết'),
    ('C605',      N'Phòng Lý thuyết C605',        90, N'Lý thuyết'),
    ('C606',      N'Phòng Lý thuyết C606',        90, N'Lý thuyết'),
    ('C702',      N'Phòng Lý thuyết C702',        90, N'Lý thuyết'),
    ('C706',      N'Phòng Lý thuyết C706',        90, N'Lý thuyết'),
    ('C707',      N'Phòng Lý thuyết C707',        90, N'Lý thuyết'),
    ('C708',      N'Phòng Lý thuyết C708',        90, N'Lý thuyết'),
    ('C709',      N'Phòng Lý thuyết C709',        90, N'Lý thuyết'),
    ('PM01_B302', N'Phòng Máy tính 01 – B302',    45, N'Thực hành'),
    ('PM05_B305', N'Phòng Máy tính 05 – B305',    45, N'Thực hành'),
    ('PM06_B307', N'Phòng Máy tính 06 – B307',    45, N'Thực hành'),
    ('PM08_B310', N'Phòng Máy tính 08 – B310',    45, N'Thực hành');

    INSERT INTO dbo.PHONG_HOC (MaPhong, TenPhong, SucChuaToiDa, LoaiPhong, TrangThai)
    SELECT r.MaPhong, r.TenPhong, r.SucChuaToiDa, r.LoaiPhong, N'Đang sử dụng'
    FROM @Rooms AS r
    WHERE NOT EXISTS (SELECT 1 FROM dbo.PHONG_HOC AS ph WHERE ph.MaPhong = r.MaPhong);

    -- 2B. Đảm bảo Khoa CNTT & 14 môn học HK7 khớp CTK_CNTT_D23 (chỉ INSERT nếu DB thiếu)
    IF NOT EXISTS (SELECT 1 FROM dbo.KHOA WHERE MaKhoa = 'CNTT')
    BEGIN
        INSERT INTO dbo.KHOA (MaKhoa, MaSoKhoa, TenKhoa, DienThoai, EmailKhoa, TrangThai)
        VALUES ('CNTT', '5', N'Khoa Công nghệ Thông tin', '028-3850-5520', 'cntt@stu.edu.vn', N'Đang áp dụng');
    END

    DECLARE @Courses TABLE (
        MaMonHoc        VARCHAR(15)   NOT NULL,
        TenMonHoc       NVARCHAR(150) NOT NULL,
        SoTinChi        INT           NOT NULL,
        SoTietLT        INT           NOT NULL,
        SoTietTH        INT           NOT NULL,
        HeSoHocPhi      DECIMAL(3,2)  NOT NULL,
        TyTrongQT_GK_CK VARCHAR(20)   NOT NULL
    );
    INSERT INTO @Courses VALUES
    ('CS09010', N'Phân tích thiết kế hệ thống thông tin',         3, 30,   0, 1.00, '20-30-50'),
    ('CS03030', N'Đồ án Phân tích thiết kế hệ thống thông tin',   2,  0,  90, 1.35, '30-0-70'),
    ('CS03033', N'Phát triển phần mềm nguồn mở',                  3, 30,   0, 1.00, '20-30-50'),
    ('CS03034', N'Thực hành Phát triển phần mềm nguồn mở',        1,  0,  30, 1.25, '30-20-50'),
    ('CS03059', N'Thực tập Chuyên ngành',                         3,  0, 105, 1.35, '30-0-70'),
    ('CS03036', N'Lập trình Web',                                 3, 30,   0, 1.00, '20-30-50'),
    ('CS03039', N'Thực hành Lập trình Web',                       1,  0,  30, 1.25, '30-20-50'),
    ('CS03037', N'Lập trình Windows',                             3, 30,   0, 1.00, '20-30-50'),
    ('CS03040', N'Thực hành Lập trình Windows',                   1,  0,  30, 1.25, '30-20-50'),
    ('CS03038', N'Lập trình cho thiết bị di động',                3, 30,   0, 1.00, '20-30-50'),
    ('CS03041', N'Thực hành Lập trình cho thiết bị di động',      1,  0,  30, 1.25, '30-20-50'),
    ('GS09011', N'Đại cương văn hóa Việt Nam',                    2, 30,   0, 1.00, '20-30-50'),
    ('GS09012', N'Kỹ năng giao tiếp',                             2, 15,   0, 1.00, '20-30-50'),
    ('CS03025', N'Thực tập An ninh máy tính',                     1,  0,  30, 1.35, '30-0-70');

    INSERT INTO dbo.MON_HOC
        (MaMonHoc, MaKhoa, TenMonHoc, SoTinChi, SoTietLT, SoTietTH, HeSoHocPhi, TyTrongQT_GK_CK, TrangThai)
    SELECT c.MaMonHoc, 'CNTT', c.TenMonHoc, c.SoTinChi, c.SoTietLT, c.SoTietTH, c.HeSoHocPhi, c.TyTrongQT_GK_CK, N'Đang áp dụng'
    FROM @Courses AS c
    WHERE NOT EXISTS (SELECT 1 FROM dbo.MON_HOC AS mh WHERE mh.MaMonHoc = c.MaMonHoc);

    -- 2C. Đảm bảo tối thiểu 15 Giảng viên CNTT đang giảng dạy (ưu tiên dùng trực tiếp GV đã có trong DB)
    IF (SELECT COUNT(*) FROM dbo.GIANG_VIEN WHERE MaKhoa = 'CNTT' AND TrangThaiGV = N'Đang giảng dạy') < 15
    BEGIN
        DECLARE @FallbackGVs TABLE (
            MaGV        VARCHAR(20)   NOT NULL,
            HoTen       NVARCHAR(100) NOT NULL,
            EmailTruong VARCHAR(100)  NOT NULL,
            HocVi       NVARCHAR(50)  NOT NULL,
            BoMon       NVARCHAR(100) NOT NULL,
            DienThoai   VARCHAR(20)   NOT NULL
        );
        INSERT INTO @FallbackGVs VALUES
        ('GVCNTT01', N'TS. Nguyễn Minh Tâm',       'gvcntt01@stu.edu.vn', N'Tiến sĩ',     N'Công nghệ Phần mềm',                 '0908112456'),
        ('GVCNTT02', N'ThS. Phạm Minh Đức',        'gvcntt02@stu.edu.vn', N'Thạc sĩ',     N'Hệ thống Thông tin',                 '0909334890'),
        ('GVCNTT03', N'ThS. Lê Hoàng Nam',         'gvcntt03@stu.edu.vn', N'Thạc sĩ',     N'Mạng máy tính & An toàn thông tin',  '0907221334'),
        ('GVCNTT04', N'TS. Trần Thị Thu Hà',       'gvcntt04@stu.edu.vn', N'Tiến sĩ',     N'Khoa học Máy tính',                  '0913445678'),
        ('GVCNTT05', N'ThS. Võ Quốc Huy',          'gvcntt05@stu.edu.vn', N'Thạc sĩ',     N'Công nghệ Phần mềm',                 '0938556789'),
        ('GVCNTT06', N'PGS.TS. Đặng Văn Quang',    'gvcntt06@stu.edu.vn', N'Phó Giáo sư', N'Khoa học Máy tính',                  '0903667890'),
        ('GVCNTT07', N'TS. Huỳnh Ngọc Bích',       'gvcntt07@stu.edu.vn', N'Tiến sĩ',     N'Hệ thống Thông tin',                 '0918778901'),
        ('GVCNTT08', N'TS. Bùi Thanh Tùng',        'gvcntt08@stu.edu.vn', N'Tiến sĩ',     N'Mạng máy tính & An toàn thông tin',  '0906889012'),
        ('GVCNTT09', N'ThS. Ngô Thị Kim Chi',      'gvcntt09@stu.edu.vn', N'Thạc sĩ',     N'Công nghệ Phần mềm',                 '0937990123'),
        ('GVCNTT10', N'ThS. Lý Gia Khánh',         'gvcntt10@stu.edu.vn', N'Thạc sĩ',     N'Kỹ thuật Máy tính',                  '0982101234'),
        ('GVCNTT11', N'TS. Đỗ Hoàng Phúc',         'gvcntt11@stu.edu.vn', N'Tiến sĩ',     N'Khoa học Máy tính',                  '0973212345'),
        ('GVCNTT12', N'ThS. Trương Mỹ Linh',       'gvcntt12@stu.edu.vn', N'Thạc sĩ',     N'Hệ thống Thông tin',                 '0944323456'),
        ('GVCNTT13', N'ThS. Phan Văn Kiệt',        'gvcntt13@stu.edu.vn', N'Thạc sĩ',     N'Mạng máy tính & An toàn thông tin',  '0965434567'),
        ('GVCNTT14', N'TS. Dương Quốc Bảo',        'gvcntt14@stu.edu.vn', N'Tiến sĩ',     N'Công nghệ Phần mềm',                 '0916545678'),
        ('GVCNTT15', N'ThS. Nguyễn Thị Thanh Trúc','gvcntt15@stu.edu.vn', N'Thạc sĩ',     N'Kỹ thuật Máy tính',                  '0905656789');

        INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK)
        SELECT f.MaGV, @BcryptStu2026, f.EmailTruong, 1, 0, N'Đang hoạt động'
        FROM @FallbackGVs AS f
        WHERE NOT EXISTS (SELECT 1 FROM dbo.TAI_KHOAN tk WHERE tk.MaTaiKhoan = f.MaGV OR tk.EmailTruong = f.EmailTruong);

        INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, TrangThai)
        SELECT f.MaGV, 'ROLE_GIANGVIEN', N'Đang áp dụng'
        FROM @FallbackGVs AS f
        WHERE EXISTS (SELECT 1 FROM dbo.TAI_KHOAN tk WHERE tk.MaTaiKhoan = f.MaGV)
          AND NOT EXISTS (SELECT 1 FROM dbo.TAI_KHOAN_VAI_TRO r WHERE r.MaTaiKhoan = f.MaGV AND r.MaRole = 'ROLE_GIANGVIEN');

        INSERT INTO dbo.GIANG_VIEN (MaGV, MaKhoa, HoTen, EmailTruong, HocVi, BoMon, DienThoai, TrangThaiGV)
        SELECT f.MaGV, 'CNTT', f.HoTen, tk.EmailTruong, f.HocVi, f.BoMon, f.DienThoai, N'Đang giảng dạy'
        FROM @FallbackGVs AS f
        INNER JOIN dbo.TAI_KHOAN AS tk ON tk.MaTaiKhoan = f.MaGV
        WHERE NOT EXISTS (SELECT 1 FROM dbo.GIANG_VIEN gv WHERE gv.MaGV = f.MaGV);
    END

    -- Nạp danh sách 15 Giảng viên CNTT đang giảng dạy theo thứ tự ổn định (slot 1..15)
    DECLARE @GvPool TABLE (
        GvIdx INT         NOT NULL PRIMARY KEY,
        MaGV  VARCHAR(20) NOT NULL
    );
    INSERT INTO @GvPool (GvIdx, MaGV)
    SELECT TOP (15)
           ROW_NUMBER() OVER (ORDER BY CASE WHEN MaGV LIKE 'GVCNTT%' THEN 0 ELSE 1 END, MaGV ASC) AS GvIdx,
           MaGV
    FROM dbo.GIANG_VIEN
    WHERE MaKhoa = 'CNTT' AND TrangThaiGV = N'Đang giảng dạy';

    IF (SELECT COUNT(*) FROM @GvPool) < 15
    BEGIN
        THROW 50091, N'[06-HK1_2627] Cần tối thiểu 15 giảng viên Khoa CNTT đang giảng dạy để phân bổ lịch không xung đột 3D.', 1;
    END

    /*==========================================================================
      PHẦN 3: MỞ 117 LỚP HỌC PHẦN HK1_2627 (0 XUNG ĐỘT 3D: PHÒNG / GV / SV)
              VÀ ĐĂNG KÝ HỌC PHẦN CHO TOÀN BỘ 800 SINH VIÊN KHÓA D23
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 3. Mở 117 lớp học phần HK1_2627 (gồm chính xác 9 LHP của DH52302228)...';

    DECLARE @SectionPlan TABLE (
        MaLHP        VARCHAR(20) NOT NULL PRIMARY KEY,
        MaMonHoc     VARCHAR(15) NOT NULL,
        GvIdx        INT         NOT NULL,
        MaPhong      VARCHAR(15) NOT NULL,
        ThuTiet      VARCHAR(30) NOT NULL,
        SiSoToiDa    INT         NOT NULL,
        GrpA         INT         NOT NULL,
        GrpB         INT         NULL,
        WarnIncluded BIT         NOT NULL
    );

    INSERT INTO @SectionPlan (MaLHP, MaMonHoc, GvIdx, MaPhong, ThuTiet, SiSoToiDa, GrpA, GrpB, WarnIncluded) VALUES
    -- -------------------------------------------------------------------------
    -- NHÓM 1 (Grp 1 — gồm DH52302228 Trần Hoàng Tuấn & 39 SV D23_TH03): 9 LHP = 18 TC (Cảnh báo: 6 LHP = 13 TC)
    -- Khớp 100% Thời khóa biểu mẫu Tuần 8 (30/11/2026 – 06/12/2026)
    -- -------------------------------------------------------------------------
    ('261_CS03034_01', 'CS03034',  1, 'PM04_B304', 'T2|1|3',  45,  1, NULL, 1),
    ('261_CS03037_01', 'CS03037',  2, 'C705',      'T2|4|3',  70,  1, NULL, 1),
    ('261_GS09012_01', 'GS09012',  3, 'C703',      'T2|10|3', 70,  1, NULL, 1),
    ('261_CS03038_01', 'CS03038',  4, 'C704',      'T4|10|3', 70,  1, NULL, 0),
    ('261_CS09010_01', 'CS09010',  5, 'C701',      'T5|1|3',  70,  1, NULL, 1),
    ('261_CS03033_01', 'CS03033',  1, 'C701',      'T5|4|3',  70,  1, NULL, 1),
    ('261_CS03041_01', 'CS03041',  4, 'PM02_B308', 'T5|10|3', 45,  1, NULL, 0),
    ('261_CS03040_01', 'CS03040',  2, 'PM07_B309', 'T7|4|3',  45,  1, NULL, 1),
    ('261_CS03025_01', 'CS03025',  6, 'PM03_B306', 'T7|10|3', 45,  1, NULL, 0),

    -- -------------------------------------------------------------------------
    -- TRACK A — CỤM 2..6 (Grp 2..11, 5 cặp ~400 SV): 19 TC thường / 13 TC cảnh báo
    -- -------------------------------------------------------------------------
    -- Cụm 2 (Grp 2, 3) — Phòng LT C601
    ('261_CS09010_02', 'CS09010',  7, 'C601',      'T5|4|3',  85,  2,  3, 1),
    ('261_CS03033_02', 'CS03033',  8, 'C601',      'T2|4|3',  85,  2,  3, 1),
    ('261_CS03037_02', 'CS03037',  9, 'C601',      'T2|7|3',  85,  2,  3, 1),
    ('261_CS03038_02', 'CS03038', 10, 'C601',      'T3|1|3',  85,  2,  3, 0),
    ('261_GS09012_02', 'GS09012',  3, 'C601',      'T3|4|3',  85,  2,  3, 1),
    ('261_CS03030_01', 'CS03030', 11, 'C601',      'T3|7|3',  85,  2,  3, 0),
    ('261_CS03034_02', 'CS03034', 12, 'PM01_B302', 'T4|1|3',  45,  2, NULL, 1),
    ('261_CS03034_03', 'CS03034', 13, 'PM05_B305', 'T4|1|3',  45,  3, NULL, 1),
    ('261_CS03040_02', 'CS03040', 14, 'PM06_B307', 'T4|4|3',  45,  2, NULL, 1),
    ('261_CS03040_03', 'CS03040', 15, 'PM08_B310', 'T4|4|3',  45,  3, NULL, 1),
    ('261_CS03041_02', 'CS03041',  6, 'PM01_B302', 'T4|7|3',  45,  2, NULL, 0),
    ('261_CS03041_03', 'CS03041', 10, 'PM05_B305', 'T4|7|3',  45,  3, NULL, 0),

    -- Cụm 3 (Grp 4, 5) — Phòng LT C602
    ('261_CS09010_03', 'CS09010',  7, 'C602',      'T2|1|3',  85,  4,  5, 1),
    ('261_CS03033_03', 'CS03033',  8, 'C602',      'T2|10|3', 85,  4,  5, 1),
    ('261_CS03037_03', 'CS03037',  9, 'C602',      'T3|7|3',  85,  4,  5, 1),
    ('261_CS03038_03', 'CS03038', 10, 'C602',      'T3|10|3', 85,  4,  5, 0),
    ('261_GS09012_03', 'GS09012',  3, 'C602',      'T4|1|3',  85,  4,  5, 1),
    ('261_CS03030_02', 'CS03030', 11, 'C602',      'T4|4|3',  85,  4,  5, 0),
    ('261_CS03034_04', 'CS03034', 12, 'PM01_B302', 'T5|1|3',  45,  4, NULL, 1),
    ('261_CS03034_05', 'CS03034', 13, 'PM05_B305', 'T5|1|3',  45,  5, NULL, 1),
    ('261_CS03040_04', 'CS03040', 14, 'PM06_B307', 'T5|4|3',  45,  4, NULL, 1),
    ('261_CS03040_05', 'CS03040', 15, 'PM08_B310', 'T5|4|3',  45,  5, NULL, 1),
    ('261_CS03041_04', 'CS03041',  6, 'PM01_B302', 'T5|7|3',  45,  4, NULL, 0),
    ('261_CS03041_05', 'CS03041', 10, 'PM05_B305', 'T5|7|3',  45,  5, NULL, 0),

    -- Cụm 4 (Grp 6, 7) — Phòng LT C603
    ('261_CS09010_04', 'CS09010',  7, 'C603',      'T2|7|3',  85,  6,  7, 1),
    ('261_CS03033_04', 'CS03033',  8, 'C603',      'T3|4|3',  85,  6,  7, 1),
    ('261_CS03037_04', 'CS03037',  9, 'C603',      'T4|7|3',  85,  6,  7, 1),
    ('261_CS03038_04', 'CS03038', 10, 'C603',      'T4|10|3', 85,  6,  7, 0),
    ('261_GS09012_04', 'GS09012',  3, 'C603',      'T5|7|3',  85,  6,  7, 1),
    ('261_CS03030_03', 'CS03030', 11, 'C603',      'T5|10|3', 85,  6,  7, 0),
    ('261_CS03034_06', 'CS03034', 12, 'PM01_B302', 'T6|1|3',  45,  6, NULL, 1),
    ('261_CS03034_07', 'CS03034', 13, 'PM05_B305', 'T6|1|3',  45,  7, NULL, 1),
    ('261_CS03040_06', 'CS03040', 14, 'PM06_B307', 'T6|4|3',  45,  6, NULL, 1),
    ('261_CS03040_07', 'CS03040', 15, 'PM08_B310', 'T6|4|3',  45,  7, NULL, 1),
    ('261_CS03041_06', 'CS03041',  6, 'PM01_B302', 'T6|10|3', 45,  6, NULL, 0),
    ('261_CS03041_07', 'CS03041', 10, 'PM05_B305', 'T6|10|3', 45,  7, NULL, 0),

    -- Cụm 5 (Grp 8, 9) — Phòng LT C605
    ('261_CS09010_05', 'CS09010',  7, 'C605',      'T3|1|3',  85,  8,  9, 1),
    ('261_CS03033_05', 'CS03033',  8, 'C605',      'T3|10|3', 85,  8,  9, 1),
    ('261_CS03037_05', 'CS03037',  9, 'C605',      'T5|1|3',  85,  8,  9, 1),
    ('261_CS03038_05', 'CS03038', 10, 'C605',      'T6|1|3',  85,  8,  9, 0),
    ('261_GS09012_05', 'GS09012',  3, 'C605',      'T6|4|3',  85,  8,  9, 1),
    ('261_CS03030_04', 'CS03030', 11, 'C605',      'T6|10|3', 85,  8,  9, 0),
    ('261_CS03034_08', 'CS03034', 12, 'PM01_B302', 'T7|1|3',  45,  8, NULL, 1),
    ('261_CS03034_09', 'CS03034', 13, 'PM05_B305', 'T7|1|3',  45,  9, NULL, 1),
    ('261_CS03040_08', 'CS03040', 14, 'PM06_B307', 'T7|4|3',  45,  8, NULL, 1),
    ('261_CS03040_09', 'CS03040', 15, 'PM08_B310', 'T7|4|3',  45,  9, NULL, 1),
    ('261_CS03041_08', 'CS03041',  6, 'PM01_B302', 'T7|7|3',  45,  8, NULL, 0),
    ('261_CS03041_09', 'CS03041', 10, 'PM05_B305', 'T7|7|3',  45,  9, NULL, 0),

    -- Cụm 6 (Grp 10, 11) — Phòng LT C606
    ('261_CS09010_06', 'CS09010',  7, 'C606',      'T4|1|3',  85, 10, 11, 1),
    ('261_CS03033_06', 'CS03033',  8, 'C606',      'T4|4|3',  85, 10, 11, 1),
    ('261_CS03037_06', 'CS03037',  9, 'C606',      'T5|10|3', 85, 10, 11, 1),
    ('261_CS03038_06', 'CS03038', 10, 'C606',      'T6|7|3',  85, 10, 11, 0),
    ('261_GS09012_06', 'GS09012',  3, 'C606',      'T7|4|3',  85, 10, 11, 1),
    ('261_CS03030_05', 'CS03030', 11, 'C606',      'T7|7|3',  85, 10, 11, 0),
    ('261_CS03034_10', 'CS03034', 12, 'PM01_B302', 'T2|1|3',  45, 10, NULL, 1),
    ('261_CS03034_11', 'CS03034', 13, 'PM05_B305', 'T2|1|3',  45, 11, NULL, 1),
    ('261_CS03040_10', 'CS03040', 14, 'PM06_B307', 'T2|4|3',  45, 10, NULL, 1),
    ('261_CS03040_11', 'CS03040', 15, 'PM08_B310', 'T2|4|3',  45, 11, NULL, 1),
    ('261_CS03041_10', 'CS03041',  6, 'PM01_B302', 'T2|7|3',  45, 10, NULL, 0),
    ('261_CS03041_11', 'CS03041', 10, 'PM05_B305', 'T2|7|3',  45, 11, NULL, 0),

    -- -------------------------------------------------------------------------
    -- TRACK B — CỤM 7..11 (Grp 12..20, ~360 SV): 18 TC thường / 13 TC cảnh báo
    -- -------------------------------------------------------------------------
    -- Cụm 7 (Grp 12, 13) — Phòng LT C702
    ('261_CS09010_07', 'CS09010',  5, 'C702',      'T2|4|3',  85, 12, 13, 1),
    ('261_CS03033_07', 'CS03033',  1, 'C702',      'T2|7|3',  85, 12, 13, 1),
    ('261_CS03036_01', 'CS03036',  2, 'C702',      'T2|10|3', 85, 12, 13, 1),
    ('261_CS03059_01', 'CS03059',  4, 'C702',      'T3|4|3',  85, 12, 13, 0),
    ('261_CS03030_06', 'CS03030',  7, 'C702',      'T3|10|3', 85, 12, 13, 0),
    ('261_GS09011_01', 'GS09011',  3, 'C702',      'T4|4|3',  85, 12, 13, 1),
    ('261_CS03034_12', 'CS03034', 12, 'PM06_B307', 'T4|10|3', 45, 12, NULL, 1),
    ('261_CS03034_13', 'CS03034', 13, 'PM02_B308', 'T4|10|3', 45, 13, NULL, 1),
    ('261_CS03039_01', 'CS03039', 14, 'PM08_B310', 'T5|7|3',  45, 12, NULL, 1),
    ('261_CS03039_02', 'CS03039', 15, 'PM03_B306', 'T5|7|3',  45, 13, NULL, 1),

    -- Cụm 8 (Grp 14, 15) — Phòng LT C706
    ('261_CS09010_08', 'CS09010',  5, 'C706',      'T3|1|3',  85, 14, 15, 1),
    ('261_CS03033_08', 'CS03033',  1, 'C706',      'T3|4|3',  85, 14, 15, 1),
    ('261_CS03036_02', 'CS03036',  2, 'C706',      'T4|4|3',  85, 14, 15, 1),
    ('261_CS03059_02', 'CS03059',  4, 'C706',      'T4|7|3',  85, 14, 15, 0),
    ('261_CS03030_07', 'CS03030',  7, 'C706',      'T4|10|3', 85, 14, 15, 0),
    ('261_GS09011_02', 'GS09011',  3, 'C706',      'T5|1|3',  85, 14, 15, 1),
    ('261_CS03034_14', 'CS03034', 12, 'PM04_B304', 'T5|4|3',  45, 14, NULL, 1),
    ('261_CS03034_15', 'CS03034', 13, 'PM02_B308', 'T5|4|3',  45, 15, NULL, 1),
    ('261_CS03039_03', 'CS03039', 14, 'PM08_B310', 'T6|1|3',  45, 14, NULL, 1),
    ('261_CS03039_04', 'CS03039', 15, 'PM03_B306', 'T6|1|3',  45, 15, NULL, 1),

    -- Cụm 9 (Grp 16, 17) — Phòng LT C707
    ('261_CS09010_09', 'CS09010',  5, 'C707',      'T5|7|3',  85, 16, 17, 1),
    ('261_CS03033_09', 'CS03033',  1, 'C707',      'T5|10|3', 85, 16, 17, 1),
    ('261_CS03036_03', 'CS03036',  2, 'C707',      'T6|1|3',  85, 16, 17, 1),
    ('261_CS03059_03', 'CS03059',  4, 'C707',      'T6|4|3',  85, 16, 17, 0),
    ('261_CS03030_08', 'CS03030',  7, 'C707',      'T6|7|3',  85, 16, 17, 0),
    ('261_GS09011_03', 'GS09011',  3, 'C707',      'T7|1|3',  85, 16, 17, 1),
    ('261_CS03034_16', 'CS03034', 12, 'PM06_B307', 'T2|10|3', 45, 16, NULL, 1),
    ('261_CS03034_17', 'CS03034', 13, 'PM02_B308', 'T2|10|3', 45, 17, NULL, 1),
    ('261_CS03039_05', 'CS03039', 14, 'PM08_B310', 'T3|1|3',  45, 16, NULL, 1),
    ('261_CS03039_06', 'CS03039', 15, 'PM03_B306', 'T3|1|3',  45, 17, NULL, 1),

    -- Cụm 10 (Grp 18, 19) — Phòng LT C708
    ('261_CS09010_10', 'CS09010',  5, 'C708',      'T6|1|3',  85, 18, 19, 1),
    ('261_CS03033_10', 'CS03033',  1, 'C708',      'T6|4|3',  85, 18, 19, 1),
    ('261_CS03036_04', 'CS03036',  2, 'C708',      'T6|7|3',  85, 18, 19, 1),
    ('261_CS03059_04', 'CS03059',  4, 'C708',      'T7|4|3',  85, 18, 19, 0),
    ('261_CS03030_09', 'CS03030',  7, 'C708',      'T7|7|3',  85, 18, 19, 0),
    ('261_GS09011_04', 'GS09011',  3, 'C708',      'T7|10|3', 85, 18, 19, 1),
    ('261_CS03034_18', 'CS03034', 12, 'PM06_B307', 'T3|4|3',  45, 18, NULL, 1),
    ('261_CS03034_19', 'CS03034', 13, 'PM02_B308', 'T3|4|3',  45, 19, NULL, 1),
    ('261_CS03039_07', 'CS03039', 14, 'PM08_B310', 'T3|7|3',  45, 18, NULL, 1),
    ('261_CS03039_08', 'CS03039', 15, 'PM03_B306', 'T3|7|3',  45, 19, NULL, 1),

    -- Cụm 11 (Grp 20) — Phòng LT C709
    ('261_CS09010_11', 'CS09010',  5, 'C709',      'T2|1|3',  85, 20, NULL, 1),
    ('261_CS03033_11', 'CS03033',  1, 'C709',      'T3|7|3',  85, 20, NULL, 1),
    ('261_CS03036_05', 'CS03036',  2, 'C709',      'T3|10|3', 85, 20, NULL, 1),
    ('261_CS03059_05', 'CS03059',  6, 'C709',      'T6|7|3',  85, 20, NULL, 0),
    ('261_CS03030_10', 'CS03030',  7, 'C709',      'T7|4|3',  85, 20, NULL, 0),
    ('261_GS09011_05', 'GS09011',  3, 'C709',      'T7|7|3',  85, 20, NULL, 1),
    ('261_CS03034_20', 'CS03034',  8, 'PM06_B307', 'T4|1|3',  45, 20, NULL, 1),
    ('261_CS03039_09', 'CS03039', 14, 'PM08_B310', 'T5|1|3',  45, 20, NULL, 1);

    -- Chèn 117 LHP (idempotent, bảo đảm SiSoToiDa <= SucChuaToiDa phòng hiện hữu)
    INSERT INTO dbo.LOP_HOC_PHAN
        (MaLHP, MaMonHoc, MaHocKy, MaGV, MaPhong, Thu_TietBD_SoTiet, TuanHoc,
         SiSoToiThieu, SiSoToiDa, SiSoHienTai, TrangThaiLHP)
    SELECT sp.MaLHP,
           sp.MaMonHoc,
           @MaHK,
           gp.MaGV,
           sp.MaPhong,
           sp.ThuTiet,
           '1-15',
           20,
           CASE WHEN ph.SucChuaToiDa >= sp.SiSoToiDa THEN sp.SiSoToiDa ELSE ph.SucChuaToiDa END,
           0,
           N'Đang học'
    FROM @SectionPlan AS sp
    INNER JOIN @GvPool AS gp ON gp.GvIdx = sp.GvIdx
    INNER JOIN dbo.PHONG_HOC AS ph ON ph.MaPhong = sp.MaPhong
    WHERE NOT EXISTS (SELECT 1 FROM dbo.LOP_HOC_PHAN AS lhp WHERE lhp.MaLHP = sp.MaLHP);

    -- Phân chia 800 sinh viên D23 (Đang học / Cảnh báo học vụ) vào 20 nhóm đều nhau (40 SV/nhóm)
    -- Riêng DH52302228 + 39 SV lớp D23_TH03 vào Nhóm 1 (khớp chính xác 9 LHP mẫu)
    DECLARE @D23Students TABLE (
        MaSV             VARCHAR(20)  NOT NULL PRIMARY KEY,
        MaLopHC          VARCHAR(15)  NOT NULL,
        MaCVHT           VARCHAR(20)  NULL,
        IsWarning        BIT          NOT NULL,
        RN               INT          NOT NULL,
        GrpNo            INT          NOT NULL
    );

    WITH OrderedD23 AS (
        SELECT sv.MaSV,
               sv.MaLopHC,
               lhc.MaCVHT,
               CAST(CASE WHEN sv.CoCanhBaoKyTruoc = 1 OR sv.TrangThaiHocVu = N'Cảnh báo học vụ' THEN 1 ELSE 0 END AS BIT) AS IsWarning,
               ROW_NUMBER() OVER (
                   ORDER BY CASE WHEN sv.MaSV = 'DH52302228' THEN 0
                                 WHEN sv.MaLopHC = 'D23_TH03' THEN 1
                                 ELSE 2 END,
                            sv.MaLopHC ASC, sv.MaSV ASC
               ) AS RN
        FROM dbo.SINH_VIEN AS sv
        INNER JOIN dbo.LOP_HANH_CHINH AS lhc ON lhc.MaLopHC = sv.MaLopHC
        WHERE sv.TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ')
          AND (lhc.NienKhoa = 'D23' OR sv.MaLopHC LIKE 'D23_%')
    )
    INSERT INTO @D23Students (MaSV, MaLopHC, MaCVHT, IsWarning, RN, GrpNo)
    SELECT MaSV,
           MaLopHC,
           MaCVHT,
           IsWarning,
           RN,
           CASE WHEN RN <= 40 THEN 1 ELSE ((RN - 41) % 19) + 2 END AS GrpNo
    FROM OrderedD23;

    -- Đăng ký học phần cho toàn bộ 800 SV D23 (chỉ chèn nếu chưa có cặp (MaSV, MaLHP))
    -- Đảm bảo SV cảnh báo chỉ đăng ký nhóm WarnIncluded = 1 (13 TC <= 15 TC), SV thường 18–19 TC (<= 30 TC)
    INSERT INTO dbo.DANG_KY_VA_KET_QUA_HOC_TAP
        (MaSV, MaLHP, CoPhanLoai, TrangThaiDK, NgayDangKy, SoLanTre, TyLeVang,
         CoCamThi, LyDoCamThi, CoCamKetHocPhi, DiemQT, DiemGK, DiemCK,
         DiemTK_He10, DiemChu, DiemHe4, CoKhoaDiemQTGK, CoKhoaDiem, NgayCongBo)
    SELECT s.MaSV,
           sp.MaLHP,
           N'Học mới',
           N'Đã đăng ký',
           '2026-09-25 09:00:00',
           0, 0.00, 0, NULL, 0,
           NULL, NULL, NULL, NULL, NULL, NULL,
           0, 0, NULL
    FROM @D23Students AS s
    INNER JOIN @SectionPlan AS sp
        ON (sp.GrpA = s.GrpNo OR sp.GrpB = s.GrpNo)
       AND (s.IsWarning = 0 OR sp.WarnIncluded = 1)
    WHERE NOT EXISTS (
        SELECT 1
        FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
        WHERE dk.MaSV = s.MaSV AND dk.MaLHP = sp.MaLHP
    );

    -- Cập nhật chính xác SiSoHienTai trên 117 LHP HK1_2627 (bảo đảm SiSoToiDa >= SiSoHienTai theo CK_LHP_SiSo)
    UPDATE lhp
    SET lhp.SiSoToiDa   = CASE WHEN lhp.SiSoToiDa < cnt.RegCount THEN cnt.RegCount ELSE lhp.SiSoToiDa END,
        lhp.SiSoHienTai = cnt.RegCount
    FROM dbo.LOP_HOC_PHAN AS lhp
    INNER JOIN @SectionPlan AS sp ON sp.MaLHP = lhp.MaLHP
    CROSS APPLY (
        SELECT COUNT(*) AS RegCount
        FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
        WHERE dk.MaLHP = lhp.MaLHP AND dk.TrangThaiDK = N'Đã đăng ký'
    ) AS cnt;

    /*==========================================================================
      PHẦN 4: DỮ LIỆU VẬN HÀNH GIỮA KỲ (TUẦN 1–8: ĐIỂM DANH, ĐIỂM QT NHÁP, DẠY BÙ)
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 4. Tạo 8 buổi điểm danh (Tuần 1–8), điểm QT nháp và 2 phiếu dạy bù đã duyệt...';

    -- 4A. BUOI_DIEM_DANH: 8 buổi (Tuần 1: 12/10/2026 -> Tuần 8: 05/12/2026) cho 9 lớp học phần của DH52302228
    DECLARE @Weeks TABLE (BuoiSo INT NOT NULL PRIMARY KEY);
    INSERT INTO @Weeks (BuoiSo) VALUES (1),(2),(3),(4),(5),(6),(7),(8);

    DECLARE @Target9Lhp TABLE (
        MaLHP      VARCHAR(20) NOT NULL PRIMARY KEY,
        DayOffset  INT         NOT NULL -- 0=T2, 1=T3, 2=T4, 3=T5, 4=T6, 5=T7
    );
    INSERT INTO @Target9Lhp (MaLHP, DayOffset) VALUES
    ('261_CS03034_01', 0), -- Thứ 2
    ('261_CS03037_01', 0), -- Thứ 2
    ('261_GS09012_01', 0), -- Thứ 2
    ('261_CS03038_01', 2), -- Thứ 4
    ('261_CS09010_01', 3), -- Thứ 5
    ('261_CS03033_01', 3), -- Thứ 5
    ('261_CS03041_01', 3), -- Thứ 5
    ('261_CS03040_01', 5), -- Thứ 7
    ('261_CS03025_01', 5); -- Thứ 7

    -- Chèn BUOI_DIEM_DANH idempotent (UNIQUE(MaDK_KQHT, BuoiSo)); bỏ qua buổi Thứ 4 Tuần 8 của CS03038 (đã báo nghỉ có dạy bù)
    INSERT INTO dbo.BUOI_DIEM_DANH
        (MaDK_KQHT, BuoiSo, NgayHoc, SoTietBuoi, TrangThaiChuyenCan, CoKhoaDiemDanhCuoi)
    SELECT dk.MaDK_KQHT,
           w.BuoiSo,
           DATEADD(DAY, (w.BuoiSo - 1) * 7 + t.DayOffset, CAST('2026-10-12' AS DATE)) AS NgayHoc,
           3 AS SoTietBuoi,
           CASE
               -- DH52302228 đi học chuyên cần 100%, không cấm thi
               WHEN dk.MaSV = 'DH52302228' THEN N'Có mặt'
               -- 2 SV cuối danh sách lớp 261_CS03037_01 & 261_CS09010_01 vắng không phép 3 buổi để test BR-12 (>20%)
               WHEN s.RN IN (39, 40) AND t.MaLHP IN ('261_CS03037_01', '261_CS09010_01') AND w.BuoiSo IN (2, 4, 6) THEN N'Vắng không phép'
               -- Một số trường hợp đi trễ / vắng rải rác thực tế
               WHEN ((s.RN + w.BuoiSo + t.DayOffset) % 19 = 0) THEN N'Vắng không phép'
               WHEN ((s.RN + w.BuoiSo * 3) % 13 = 0)           THEN N'Đi trễ'
               WHEN ((s.RN + w.BuoiSo * 5) % 23 = 0)           THEN N'Vắng có phép'
               ELSE N'Có mặt'
           END AS TrangThaiChuyenCan,
           0 AS CoKhoaDiemDanhCuoi
    FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
    INNER JOIN @Target9Lhp AS t ON t.MaLHP = dk.MaLHP
    INNER JOIN @D23Students AS s ON s.MaSV = dk.MaSV
    CROSS JOIN @Weeks AS w
    WHERE dk.TrangThaiDK = N'Đã đăng ký'
      AND NOT (t.MaLHP = '261_CS03038_01' AND w.BuoiSo = 8)
      AND NOT EXISTS (
          SELECT 1
          FROM dbo.BUOI_DIEM_DANH AS bd
          WHERE bd.MaDK_KQHT = dk.MaDK_KQHT AND bd.BuoiSo = w.BuoiSo
      );

    -- Tính lại SoLanTre, TyLeVang, CoCamThi (BR-12: 2 trễ = 1 vắng KP, >20% tổng số tiết môn -> Cấm thi)
    ;WITH AttAgg AS (
        SELECT dk.MaDK_KQHT,
               SUM(CASE WHEN bd.TrangThaiChuyenCan = N'Đi trễ' THEN 1 ELSE 0 END) AS SoLanTre,
               SUM(CASE WHEN bd.TrangThaiChuyenCan = N'Vắng không phép' THEN bd.SoTietBuoi ELSE 0 END)
                 + (SUM(CASE WHEN bd.TrangThaiChuyenCan = N'Đi trễ' THEN 1 ELSE 0 END) / 2) * 3 AS SoTietVangKP,
               CASE WHEN (mh.SoTietLT + mh.SoTietTH) > 0 THEN (mh.SoTietLT + mh.SoTietTH) ELSE 30 END AS TongSoTiet
        FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
        INNER JOIN @Target9Lhp AS t ON t.MaLHP = dk.MaLHP
        INNER JOIN dbo.LOP_HOC_PHAN AS lhp ON lhp.MaLHP = dk.MaLHP
        INNER JOIN dbo.MON_HOC AS mh ON mh.MaMonHoc = lhp.MaMonHoc
        INNER JOIN dbo.BUOI_DIEM_DANH AS bd ON bd.MaDK_KQHT = dk.MaDK_KQHT
        GROUP BY dk.MaDK_KQHT, mh.SoTietLT, mh.SoTietTH
    )
    UPDATE dk
    SET dk.SoLanTre   = a.SoLanTre,
        dk.TyLeVang   = CASE WHEN CAST(a.SoTietVangKP * 100.0 / a.TongSoTiet AS DECIMAL(5,2)) > 100.00
                             THEN 100.00
                             ELSE CAST(a.SoTietVangKP * 100.0 / a.TongSoTiet AS DECIMAL(5,2)) END,
        dk.CoCamThi   = CASE WHEN (a.SoTietVangKP * 100.0 / a.TongSoTiet) > 20.00 THEN 1 ELSE 0 END,
        dk.LyDoCamThi = CASE WHEN (a.SoTietVangKP * 100.0 / a.TongSoTiet) > 20.00
                             THEN N'Vắng không phép vượt 20% tổng số tiết học phần (BR-12).'
                             ELSE NULL END
    FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
    INNER JOIN AttAgg AS a ON a.MaDK_KQHT = dk.MaDK_KQHT;

    -- 4B. Điểm QT nháp cho 3 LHP đang học (CoKhoaDiem = 0, CoKhoaDiemQTGK = 0, chưa có DiemCK)
    UPDATE dk
    SET dk.DiemQT = CASE
                        WHEN dk.MaSV = 'DH52302228' AND dk.MaLHP = '261_CS09010_01' THEN 9.00
                        WHEN dk.MaSV = 'DH52302228' AND dk.MaLHP = '261_CS03033_01' THEN 8.75
                        WHEN dk.MaSV = 'DH52302228' AND dk.MaLHP = '261_CS03037_01' THEN 8.50
                        ELSE CAST(6.50 + ((s.RN % 7) * 0.50) AS DECIMAL(4,2))
                    END
    FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
    INNER JOIN @D23Students AS s ON s.MaSV = dk.MaSV
    WHERE dk.MaLHP IN ('261_CS09010_01', '261_CS03033_01', '261_CS03037_01')
      AND dk.TrangThaiDK = N'Đã đăng ký'
      AND dk.CoKhoaDiem = 0
      AND dk.DiemQT IS NULL;

    -- 4C. PHIEU_DAY_BU: 2 phiếu dạy bù đã duyệt (30/11/2026 – 13/12/2026, 0 xung đột 3D)
    -- Phiếu 1 (thuộc DH52302228, ngay Tuần 8 hiện tại): 261_CS03038_01 nghỉ T4 02/12 -> bù T6 04/12 Tiết 7-9 phòng C604
    DECLARE @GvCS03038 VARCHAR(20) = (SELECT MaGV FROM dbo.LOP_HOC_PHAN WHERE MaLHP = '261_CS03038_01');
    IF @GvCS03038 IS NOT NULL
       AND NOT EXISTS (
           SELECT 1 FROM dbo.PHIEU_DAY_BU
           WHERE MaLHP = '261_CS03038_01' AND BuoiNghi = '2026-12-02' AND NgayDayBu = '2026-12-04'
       )
    BEGIN
        INSERT INTO dbo.PHIEU_DAY_BU
            (MaLHP, MaGV, MaPhongBu, BuoiNghi, NgayDayBu, TietBD_SoTiet, LyDo, GhiChuDuyet, TrangThai)
        VALUES
            ('261_CS03038_01', @GvCS03038, 'C604', '2026-12-02', '2026-12-04', '7|3',
             N'Giảng viên tham gia Hội thảo Phát triển Ứng dụng Di động cấp Thành phố theo công văn Khoa CNTT.',
             N'P.ĐT đã kiểm tra phòng C604 trống lịch 3D (T6 Tiết 7–9), phê duyệt dạy bù.',
             N'Đã duyệt dạy bù');
    END

    -- Phiếu 2 (Tuần 9 kế tiếp): 261_CS09010_02 nghỉ T5 10/12 -> bù T7 12/12 Tiết 1-3 phòng C604
    DECLARE @GvCS09010_02 VARCHAR(20) = (SELECT MaGV FROM dbo.LOP_HOC_PHAN WHERE MaLHP = '261_CS09010_02');
    IF @GvCS09010_02 IS NOT NULL
       AND NOT EXISTS (
           SELECT 1 FROM dbo.PHIEU_DAY_BU
           WHERE MaLHP = '261_CS09010_02' AND BuoiNghi = '2026-12-10' AND NgayDayBu = '2026-12-12'
       )
    BEGIN
        INSERT INTO dbo.PHIEU_DAY_BU
            (MaLHP, MaGV, MaPhongBu, BuoiNghi, NgayDayBu, TietBD_SoTiet, LyDo, GhiChuDuyet, TrangThai)
        VALUES
            ('261_CS09010_02', @GvCS09010_02, 'C604', '2026-12-10', '2026-12-12', '1|3',
             N'Giảng viên tham dự Hội đồng nghiệm thu đề tài NCKH cấp Trường.',
             N'P.ĐT đã kiểm tra phòng C604 trống lịch 3D (T7 Tiết 1–3), phê duyệt dạy bù.',
             N'Đã duyệt dạy bù');
    END

    /*==========================================================================
      PHẦN 5: CTSV, ĐRL SÀN 70Đ, 3 HOẠT ĐỘNG CTXH & THAM GIA (IDEMPOTENT)
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 5. Khởi tạo ĐRL sàn 70đ (HK1_2627), 3 hoạt động CTXH và ghi nhận tham gia...';

    -- 5A. Khởi tạo PHIEU_DIEM_REN_LUYEN sàn 70đ cho 800 SV D23 kỳ HK1_2627
    INSERT INTO dbo.PHIEU_DIEM_REN_LUYEN
        (MaSV, MaHocKy, MaCVHT, DiemSan, KqSHCD, KqKhamSK,
         LoaiCuTru, DiaChiCuTru, TrangThaiCuTru, AnhVNeID,
         DiemTruMuc2, DiemCongMuc3, ChiTietDiemJSON,
         DiemCap1_SV, DiemCap2_CVHT, DiemCap3_CTSV, XepLoaiDRL, GhiChuCVHT, TrangThaiDRL,
         MaSoBHXH, AnhTheBHYT, CoMienThuBHYT, TrangThaiBHYT)
    SELECT s.MaSV,
           @MaHK,
           s.MaCVHT,
           70 AS DiemSan,
           CASE WHEN s.MaSV = 'DH52302228' THEN 1 WHEN s.RN % 29 = 0 THEN 0 ELSE 1 END AS KqSHCD,
           CASE WHEN s.MaSV = 'DH52302228' THEN 1 WHEN s.RN % 37 = 0 THEN 0 ELSE 1 END AS KqKhamSK,
           CASE
               WHEN s.MaSV = 'DH52302228' THEN N'Ngoại trú (Thuê trọ)'
               WHEN s.RN % 3 = 0          THEN N'Nội trú KTX'
               WHEN s.RN % 3 = 1          THEN N'Ngoại trú (Thuê trọ)'
               ELSE N'Ngoại trú (Ở nhà gia đình)'
           END AS LoaiCuTru,
           CASE
               WHEN s.MaSV = 'DH52302228' THEN N'180/12 Cao Lỗ, P.4, Q.8, TP.HCM'
               WHEN s.RN % 3 = 0          THEN N'Ký túc xá STU – 180 Cao Lỗ, Q.8, TP.HCM'
               ELSE N'Quận 8, TP. Hồ Chí Minh'
           END AS DiaChiCuTru,
           CASE WHEN s.MaSV = 'DH52302228' OR s.RN % 5 <> 0 THEN N'Đạt' ELSE N'Chưa khai báo' END AS TrangThaiCuTru,
           CASE WHEN s.MaSV = 'DH52302228' THEN 'vneid_dh52302228_261.png' ELSE NULL END AS AnhVNeID,
           (CASE WHEN s.MaSV <> 'DH52302228' AND s.RN % 29 = 0 THEN 10 ELSE 0 END)
             + (CASE WHEN s.MaSV <> 'DH52302228' AND s.RN % 37 = 0 THEN 5 ELSE 0 END) AS DiemTruMuc2,
           0 AS DiemCongMuc3,
           NULL AS ChiTietDiemJSON,
           NULL, NULL, NULL, NULL, NULL,
           CASE
               WHEN s.MaSV = 'DH52302228' THEN N'Sinh viên đang chấm'
               WHEN s.RN % 2 = 0          THEN N'Sinh viên đang chấm'
               ELSE N'Khởi tạo sàn 70đ'
           END AS TrangThaiDRL,
           CASE WHEN s.MaSV = 'DH52302228' THEN '7923012345' ELSE NULL END AS MaSoBHXH,
           NULL AS AnhTheBHYT,
           CASE WHEN s.MaSV = 'DH52302228' THEN 1 ELSE 0 END AS CoMienThuBHYT,
           CASE WHEN s.MaSV = 'DH52302228' THEN N'Hợp lệ – Đã miễn thu' ELSE N'Chưa kê khai' END AS TrangThaiBHYT
    FROM @D23Students AS s
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.PHIEU_DIEM_REN_LUYEN AS p
        WHERE p.MaSV = s.MaSV AND p.MaHocKy = @MaHK
    );

    -- Bảo đảm riêng DH52302228 mở Cấp 1 để SV có thể test tự chấm ngay (không ghi đè nếu đã chốt cấp Trường)
    UPDATE dbo.PHIEU_DIEM_REN_LUYEN
    SET TrangThaiDRL = N'Sinh viên đang chấm',
        KqSHCD       = 1,
        KqKhamSK     = 1,
        DiemTruMuc2  = 0
    WHERE MaSV = 'DH52302228'
      AND MaHocKy = @MaHK
      AND TrangThaiDRL <> N'Đã chốt cấp Trường';

    -- 5B. 3 Hoạt động CTXH diễn ra tháng 10–12/2026 của HK1_2627 (DiemCongMuc3 in [3..5], SoNgayCTXH in [0.5..2.0])
    DECLARE @Activities TABLE (
        MaHoatDong   VARCHAR(20)   NOT NULL,
        TenHoatDong  NVARCHAR(200) NOT NULL,
        NgayToChuc   DATE          NOT NULL,
        DiemCongMuc3 INT           NOT NULL,
        SoNgayCTXH   DECIMAL(3,1)  NOT NULL
    );
    INSERT INTO @Activities VALUES
    ('HD261_HIENMAU',  N'Ngày hội Hiến máu nhân đạo STU – Giọt hồng yêu thương HK1 2026–2027', '2026-10-22', 4, 1.5),
    ('HD261_CNTT_SEM', N'Hội thảo chuyên đề Kiến trúc Phần mềm & Bảo mật Web – Khoa CNTT',     '2026-11-12', 3, 1.0),
    ('HD261_XANH_Q8',  N'Chiến dịch Chủ nhật Xanh & Tình nguyện cộng đồng Quận 8 (HK1_2627)',  '2026-12-03', 5, 1.5);

    INSERT INTO dbo.HOAT_DONG_CTSV (MaHoatDong, MaHocKy, TenHoatDong, NgayToChuc, DiemCongMuc3, SoNgayCTXH, TrangThai)
    SELECT a.MaHoatDong, @MaHK, a.TenHoatDong, a.NgayToChuc, a.DiemCongMuc3, a.SoNgayCTXH, N'Đang áp dụng'
    FROM @Activities AS a
    WHERE NOT EXISTS (SELECT 1 FROM dbo.HOAT_DONG_CTSV AS hd WHERE hd.MaHoatDong = a.MaHoatDong);

    -- 5C. Ghi nhận THAM_GIA_HOAT_DONG idempotent (OUTPUT inserted để CHỈ cộng TongNgayCTXH cho dòng mới chèn)
    DECLARE @NewlyInsertedParticipations TABLE (
        MaHoatDong VARCHAR(20) NOT NULL,
        MaSV       VARCHAR(20) NOT NULL
    );

    INSERT INTO dbo.THAM_GIA_HOAT_DONG (MaHoatDong, MaSV, NgayGhiNhan)
    OUTPUT inserted.MaHoatDong, inserted.MaSV INTO @NewlyInsertedParticipations (MaHoatDong, MaSV)
    SELECT src.MaHoatDong, src.MaSV, src.NgayGhiNhan
    FROM (
        -- Hoạt động 1: DH52302228 + ~40% SV D23 (~320 SV)
        SELECT 'HD261_HIENMAU' AS MaHoatDong, s.MaSV, CAST('2026-10-23 10:00:00' AS DATETIME2(0)) AS NgayGhiNhan
        FROM @D23Students AS s
        WHERE s.MaSV = 'DH52302228' OR (s.RN % 5 IN (1, 2))
        UNION ALL
        -- Hoạt động 2: DH52302228 + ~35% SV D23 (~280 SV)
        SELECT 'HD261_CNTT_SEM', s.MaSV, CAST('2026-11-13 14:30:00' AS DATETIME2(0))
        FROM @D23Students AS s
        WHERE s.MaSV = 'DH52302228' OR (s.RN % 3 = 1)
        UNION ALL
        -- Hoạt động 3: DH52302228 + ~30% SV D23 (~240 SV)
        SELECT 'HD261_XANH_Q8', s.MaSV, CAST('2026-12-04 09:15:00' AS DATETIME2(0))
        FROM @D23Students AS s
        WHERE s.MaSV = 'DH52302228' OR (s.RN % 10 IN (1, 4, 7))
    ) AS src
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.THAM_GIA_HOAT_DONG AS tg
        WHERE tg.MaHoatDong = src.MaHoatDong AND tg.MaSV = src.MaSV
    );

    -- Cộng TongNgayCTXH không trần CHỈ cho các lượt tham gia vừa mới chèn (BR-19 & idempotent)
    UPDATE sv
    SET sv.TongNgayCTXH = sv.TongNgayCTXH + addAgg.AddDays
    FROM dbo.SINH_VIEN AS sv
    INNER JOIN (
        SELECT n.MaSV, SUM(hd.SoNgayCTXH) AS AddDays
        FROM @NewlyInsertedParticipations AS n
        INNER JOIN dbo.HOAT_DONG_CTSV AS hd ON hd.MaHoatDong = n.MaHoatDong
        GROUP BY n.MaSV
    ) AS addAgg ON addAgg.MaSV = sv.MaSV
    WHERE sv.TrangThaiHocVu <> N'Đã tốt nghiệp';

    -- Đồng bộ DiemCongMuc3 trên PHIEU_DIEM_REN_LUYEN HK1_2627 (trần tối đa 20đ theo BR-19)
    UPDATE p
    SET p.DiemCongMuc3 = CASE WHEN ISNULL(m3Agg.SumM3, 0) > 20 THEN 20 ELSE ISNULL(m3Agg.SumM3, 0) END
    FROM dbo.PHIEU_DIEM_REN_LUYEN AS p
    INNER JOIN @D23Students AS s ON s.MaSV = p.MaSV
    LEFT JOIN (
        SELECT tg.MaSV, SUM(hd.DiemCongMuc3) AS SumM3
        FROM dbo.THAM_GIA_HOAT_DONG AS tg
        INNER JOIN dbo.HOAT_DONG_CTSV AS hd ON hd.MaHoatDong = tg.MaHoatDong
        WHERE hd.MaHocKy = @MaHK
        GROUP BY tg.MaSV
    ) AS m3Agg ON m3Agg.MaSV = p.MaSV
    WHERE p.MaHocKy = @MaHK
      AND p.TrangThaiDRL <> N'Đã chốt cấp Trường';

    -- 5D. Chuyển ~15% SV D23 (trừ DH52302228, phân bổ đều 10 lớp D23_TH01..TH10) sang 'Chờ CVHT duyệt'
    -- để 5 CVHT test quy trình duyệt Cấp 2 ngay trên Cổng 1 (cvht-portal.html)
    UPDATE p
    SET p.DiemCap1_SV =
            CASE WHEN (17 + (CASE WHEN 25 - p.DiemTruMuc2 > 0 THEN 25 - p.DiemTruMuc2 ELSE 0 END) + p.DiemCongMuc3 + 22 + 4) > 100
                 THEN 100
                 ELSE (17 + (CASE WHEN 25 - p.DiemTruMuc2 > 0 THEN 25 - p.DiemTruMuc2 ELSE 0 END) + p.DiemCongMuc3 + 22 + 4) END,
        p.ChiTietDiemJSON =
            N'{"c1":{"m1":17,"m2":'
            + CAST(CASE WHEN 25 - p.DiemTruMuc2 > 0 THEN 25 - p.DiemTruMuc2 ELSE 0 END AS NVARCHAR(10))
            + N',"m3":' + CAST(p.DiemCongMuc3 AS NVARCHAR(10))
            + N',"m4":22,"m5":4,"tong":'
            + CAST(CASE WHEN (17 + (CASE WHEN 25 - p.DiemTruMuc2 > 0 THEN 25 - p.DiemTruMuc2 ELSE 0 END) + p.DiemCongMuc3 + 22 + 4) > 100
                        THEN 100
                        ELSE (17 + (CASE WHEN 25 - p.DiemTruMuc2 > 0 THEN 25 - p.DiemTruMuc2 ELSE 0 END) + p.DiemCongMuc3 + 22 + 4) END AS NVARCHAR(10))
            + N'}}',
        p.TrangThaiDRL = N'Chờ CVHT duyệt'
    FROM dbo.PHIEU_DIEM_REN_LUYEN AS p
    INNER JOIN @D23Students AS s ON s.MaSV = p.MaSV
    WHERE p.MaHocKy = @MaHK
      AND s.MaSV <> 'DH52302228'
      AND s.RN % 7 = 0
      AND p.TrangThaiDRL IN (N'Khởi tạo sàn 70đ', N'Sinh viên đang chấm');

    /*==========================================================================
      PHẦN 6: CÔNG NỢ HỌC KỲ, GIAO DỊCH VIETQR & KHÓA CỔNG QUÁ HẠN (BR-23)
              Công thức bắt buộc: SoTinChi * DonGiaTinChi * HeSoHocPhi
              Phân tầng: ~85% Đã thanh toán đủ | ~10% Chờ đối soát | ~5% Khóa cổng
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 6. Tính công nợ học kỳ HK1_2627 (áp dụng HeSoHocPhi) và phân tầng VietQR 85%/10%/5%...';

    -- Tìm cán bộ Kế toán hợp lệ trong CAN_BO_NHAN_VIEN cho FK_GIAO_DICH_VIETQR_CBNV
    DECLARE @MaKT VARCHAR(20) = (
        SELECT TOP (1) cb.MaCBNV
        FROM dbo.CAN_BO_NHAN_VIEN AS cb
        LEFT JOIN dbo.TAI_KHOAN_VAI_TRO AS r
               ON r.MaTaiKhoan = cb.MaCBNV AND r.MaRole = 'ROLE_KETOAN' AND r.TrangThai = N'Đang áp dụng'
        ORDER BY CASE WHEN cb.MaCBNV = 'KT_HUONGTT' THEN 0
                      WHEN r.MaRole = 'ROLE_KETOAN' THEN 1
                      ELSE 2 END, cb.MaCBNV ASC
    );

    -- Bảng tạm tính công nợ từng SV D23 kỳ HK1_2627
    DECLARE @DebtCalc TABLE (
        MaSV           VARCHAR(20)   NOT NULL PRIMARY KEY,
        RN             INT           NOT NULL,
        Bucket         VARCHAR(10)   NOT NULL, -- 'PAID' (85%), 'PENDING' (10%), 'LOCKED' (5%)
        HocPhiTC       DECIMAL(18,0) NOT NULL,
        PhiBHYT        DECIMAL(18,0) NOT NULL,
        TongPhaiThu    DECIMAL(18,0) NOT NULL
    );

    INSERT INTO @DebtCalc (MaSV, RN, Bucket, HocPhiTC, PhiBHYT, TongPhaiThu)
    SELECT s.MaSV,
           s.RN,
           CASE
               WHEN s.MaSV = 'DH52302228' THEN 'PAID'
               WHEN s.RN % 20 = 0         THEN 'LOCKED'   -- 5% quá hạn chưa nộp -> CoKhoaCongHocPhi = 1
               WHEN s.RN % 20 IN (18, 19) THEN 'PENDING'  -- 10% có VietQR Chờ đối soát -> CoKhoaCongHocPhi = 0
               ELSE 'PAID'                                -- 85% đã thanh toán đủ + gạch nợ VietQR
           END AS Bucket,
           tuition.HocPhiTC,
           CASE WHEN ISNULL(drl.CoMienThuBHYT, 0) = 1 THEN 0 ELSE @PhiBHYT_HK END AS PhiBHYT,
           tuition.HocPhiTC + (CASE WHEN ISNULL(drl.CoMienThuBHYT, 0) = 1 THEN 0 ELSE @PhiBHYT_HK END) AS TongPhaiThu
    FROM @D23Students AS s
    INNER JOIN (
        SELECT dk.MaSV,
               CAST(SUM(ROUND(mh.SoTinChi * @DonGiaTC * mh.HeSoHocPhi, 0)) AS DECIMAL(18,0)) AS HocPhiTC
        FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP AS dk
        INNER JOIN dbo.LOP_HOC_PHAN AS lhp ON lhp.MaLHP = dk.MaLHP
        INNER JOIN dbo.MON_HOC AS mh ON mh.MaMonHoc = lhp.MaMonHoc
        WHERE lhp.MaHocKy = @MaHK
          AND dk.TrangThaiDK = N'Đã đăng ký'
          AND lhp.TrangThaiLHP <> N'Đã hủy'
        GROUP BY dk.MaSV
    ) AS tuition ON tuition.MaSV = s.MaSV
    LEFT JOIN dbo.PHIEU_DIEM_REN_LUYEN AS drl
           ON drl.MaSV = s.MaSV AND drl.MaHocKy = @MaHK;

    -- Chèn CONG_NO_HOC_KY idempotent (UNIQUE(MaSV, MaHocKy))
    INSERT INTO dbo.CONG_NO_HOC_KY
        (MaSV, MaHocKy, HocPhiTC, PhiBHYT, CoDangKyBHTN, PhiBHTN,
         TienMienGiam, KhauTruKyTruoc, TongPhaiThu, DaThanhToan, ConNo,
         FileBienLaiPDF, TrangThaiCongNo)
    SELECT d.MaSV,
           @MaHK,
           d.HocPhiTC,
           d.PhiBHYT,
           0, 0,
           0, 0,
           d.TongPhaiThu,
           CASE WHEN d.Bucket = 'PAID' THEN d.TongPhaiThu ELSE 0 END AS DaThanhToan,
           CASE WHEN d.Bucket = 'PAID' THEN 0 ELSE d.TongPhaiThu END AS ConNo,
           CASE WHEN d.Bucket = 'PAID' THEN 'BL-HK12627-' + d.MaSV + '.pdf' ELSE NULL END AS FileBienLaiPDF,
           CASE WHEN d.Bucket = 'PAID' THEN N'Đã thanh toán đủ' ELSE N'Chờ thanh toán' END AS TrangThaiCongNo
    FROM @DebtCalc AS d
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.CONG_NO_HOC_KY AS cn
        WHERE cn.MaSV = d.MaSV AND cn.MaHocKy = @MaHK
    );

    -- Chèn GIAO_DICH_VIETQR đã xác nhận cho ~85% SV đã thanh toán đủ (bao gồm DH52302228)
    INSERT INTO dbo.GIAO_DICH_VIETQR
        (MaCongNo, NguoiDoiSoat_KT, MaThamChieuQR, SoTien, SoTienThucNhan, AnhBienLai,
         CreatedAt, ThoiGianDoiSoat, MaGDNganHang, CoQuaHan24h, LyDoTuChoi, TrangThai)
    SELECT cn.MaCongNo,
           @MaKT,
           'STU261' + d.MaSV + 'OK',
           cn.TongPhaiThu,
           cn.TongPhaiThu,
           'vietqr_hk12627_' + d.MaSV + '.png',
           DATEADD(MINUTE, d.RN % 480, CAST('2026-11-05 08:00:00' AS DATETIME2(0))),
           DATEADD(MINUTE, (d.RN % 480) + 120, CAST('2026-11-05 08:00:00' AS DATETIME2(0))),
           'FT26310' + RIGHT('000000' + CAST(d.RN AS VARCHAR(6)), 6),
           0,
           NULL,
           N'Đã xác nhận'
    FROM @DebtCalc AS d
    INNER JOIN dbo.CONG_NO_HOC_KY AS cn ON cn.MaSV = d.MaSV AND cn.MaHocKy = @MaHK
    WHERE d.Bucket = 'PAID'
      AND cn.TongPhaiThu > 0
      AND NOT EXISTS (
          SELECT 1 FROM dbo.GIAO_DICH_VIETQR AS q
          WHERE q.MaCongNo = cn.MaCongNo
             OR q.MaThamChieuQR = 'STU261' + d.MaSV + 'OK'
             OR q.MaGDNganHang = 'FT26310' + RIGHT('000000' + CAST(d.RN AS VARCHAR(6)), 6)
      );

    -- Chèn GIAO_DICH_VIETQR 'Chờ đối soát' cho ~10% SV (CreatedAt trước hạn chót 2026-11-15 nên không bị BR-23 khóa)
    INSERT INTO dbo.GIAO_DICH_VIETQR
        (MaCongNo, NguoiDoiSoat_KT, MaThamChieuQR, SoTien, SoTienThucNhan, AnhBienLai,
         CreatedAt, ThoiGianDoiSoat, MaGDNganHang, CoQuaHan24h, LyDoTuChoi, TrangThai)
    SELECT cn.MaCongNo,
           NULL,
           'STU261' + d.MaSV + 'PD',
           cn.TongPhaiThu,
           NULL,
           'vietqr_pending_' + d.MaSV + '.png',
           DATEADD(MINUTE, d.RN % 240, CAST('2026-11-15 14:00:00' AS DATETIME2(0))),
           NULL,
           NULL,
           0,
           NULL,
           N'Chờ đối soát'
    FROM @DebtCalc AS d
    INNER JOIN dbo.CONG_NO_HOC_KY AS cn ON cn.MaSV = d.MaSV AND cn.MaHocKy = @MaHK
    WHERE d.Bucket = 'PENDING'
      AND cn.TongPhaiThu > 0
      AND NOT EXISTS (
          SELECT 1 FROM dbo.GIAO_DICH_VIETQR AS q
          WHERE q.MaCongNo = cn.MaCongNo
             OR q.MaThamChieuQR = 'STU261' + d.MaSV + 'PD'
      );

    -- Đồng bộ cờ khóa cổng học phí CoKhoaCongHocPhi trên TAI_KHOAN (BR-23)
    UPDATE tk
    SET tk.CoKhoaCongHocPhi = CASE WHEN d.Bucket = 'LOCKED' THEN 1 ELSE 0 END
    FROM dbo.TAI_KHOAN AS tk
    INNER JOIN @DebtCalc AS d ON d.MaSV = tk.MaTaiKhoan;

    /*==========================================================================
      PHẦN 7: THÔNG BÁO MỚI CỦA HỌC KỲ HK1_2627 (3 THÔNG BÁO)
    ==========================================================================*/
    PRINT N'[06-HK1_2627] 7. Bổ sung 3 thông báo vận hành giữa kỳ HK1_2627 vào THONG_BAO...';

    DECLARE @NguoiDangTruong VARCHAR(20) = (
        SELECT TOP (1) MaTaiKhoan FROM dbo.TAI_KHOAN
        WHERE MaTaiKhoan IN ('CV_MINHNV', 'IT_ADMIN')
        ORDER BY CASE WHEN MaTaiKhoan = 'CV_MINHNV' THEN 0 ELSE 1 END
    );
    DECLARE @NguoiDangKhoa VARCHAR(20) = (
        SELECT TOP (1) MaTaiKhoan FROM dbo.TAI_KHOAN
        WHERE MaTaiKhoan IN ('GVK_CNTT', 'CV_MINHNV', 'IT_ADMIN')
        ORDER BY CASE WHEN MaTaiKhoan = 'GVK_CNTT' THEN 0 WHEN MaTaiKhoan = 'CV_MINHNV' THEN 1 ELSE 2 END
    );

    IF @NguoiDangTruong IS NOT NULL
    BEGIN
        IF NOT EXISTS (SELECT 1 FROM dbo.THONG_BAO WHERE FilePDF_GUID = 'hk12627-0001-4a5b-8c9d-000000000301.pdf')
        BEGIN
            INSERT INTO dbo.THONG_BAO
                (NguoiDang, MaKhoa, TieuDe, TomTat, FilePDF_GUID, TenFileGoc, KichThuocFile,
                 CapThongBao, CoGhimTin, NgayDang, TrangThai)
            VALUES
                (@NguoiDangTruong, NULL,
                 N'Thông báo Kế hoạch Dự kiến Lịch thi Kết thúc học phần Học kỳ 1 Năm học 2026–2027 (HK1_2627)',
                 N'Kỳ thi kết thúc học phần HK1_2627 dự kiến tổ chức từ 18/01/2027 đến 31/01/2027. Sinh viên lưu ý tỷ lệ vắng không phép không vượt quá 20% để đủ điều kiện dự thi (BR-12).',
                 'hk12627-0001-4a5b-8c9d-000000000301.pdf', N'TB_KeHoachThi_HK1_2627.pdf', '1.2 MB',
                 N'Cấp Trường', 1, '2026-12-01 08:30:00', N'Hiển thị');
        END

        IF NOT EXISTS (SELECT 1 FROM dbo.THONG_BAO WHERE FilePDF_GUID = 'hk12627-0002-4a5b-8c9d-000000000302.pdf')
        BEGIN
            INSERT INTO dbo.THONG_BAO
                (NguoiDang, MaKhoa, TieuDe, TomTat, FilePDF_GUID, TenFileGoc, KichThuocFile,
                 CapThongBao, CoGhimTin, NgayDang, TrangThai)
            VALUES
                (@NguoiDangTruong, NULL,
                 N'Thông báo Tự chấm Điểm rèn luyện Cấp 1 và Khai báo Cư trú VNeID Học kỳ 1 (2026–2027)',
                 N'Phòng CTSV đã khởi tạo điểm sàn 70đ cho sinh viên khóa D23. Hạn khai báo cư trú VNeID đến 20/12/2026; hạn tự chấm ĐRL Cấp 1 đến 10/01/2027 trước khi chuyển CVHT duyệt Cấp 2.',
                 'hk12627-0002-4a5b-8c9d-000000000302.pdf', N'TB_ChamDRL_CuTru_HK1_2627.pdf', '860 KB',
                 N'Cấp Trường', 1, '2026-12-03 09:00:00', N'Hiển thị');
        END
    END

    IF @NguoiDangKhoa IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM dbo.THONG_BAO WHERE FilePDF_GUID = 'hk12627-0003-4a5b-8c9d-000000000303.pdf')
    BEGIN
        INSERT INTO dbo.THONG_BAO
            (NguoiDang, MaKhoa, TieuDe, TomTat, FilePDF_GUID, TenFileGoc, KichThuocFile,
             CapThongBao, CoGhimTin, NgayDang, TrangThai)
        VALUES
            (@NguoiDangKhoa, 'CNTT',
             N'Thông báo Lịch nghỉ Tết Dương lịch 01/01/2027 và điều chỉnh lịch giảng dạy bù – Khoa CNTT',
             N'Toàn trường nghỉ học ngày Thứ 6 (01/01/2027) nhân dịp Tết Dương lịch. Các lớp học phần có lịch dạy bù đã được P.ĐT phê duyệt sẽ tự động cập nhật trên Thời khóa biểu tuần AMIS.',
             'hk12627-0003-4a5b-8c9d-000000000303.pdf', N'TB_NghiTetDuongLich_2027_CNTT.pdf', '640 KB',
             N'Cấp Khoa', 0, '2026-12-05 14:00:00', N'Hiển thị');
    END

    COMMIT TRANSACTION;
    PRINT N'[06-HK1_2627] HOÀN TẤT NẠP DỮ LIỆU GIỮA KỲ HK1_2627 (TUẦN 8/15) THÀNH CÔNG!';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;
    DECLARE @ErrMsg NVARCHAR(4000) = ERROR_MESSAGE();
    DECLARE @ErrNum INT            = ERROR_NUMBER();
    DECLARE @ErrLn  INT            = ERROR_LINE();
    RAISERROR(N'[06-HK1_2627] LỖI (%d) tại dòng %d: %s', 16, 1, @ErrNum, @ErrLn, @ErrMsg);
END CATCH;
GO

/*==============================================================================
  KIỂM TRA NHANH KẾT QUẢ NẠP DỮ LIỆU HK1_2627 & BẢO TOÀN 6 HỌC KỲ LỊCH SỬ
==============================================================================*/
SELECT
    (SELECT COUNT(*) FROM dbo.LOP_HOC_PHAN WHERE MaHocKy = 'HK1_2627')                                         AS LHP_HK1_2627,
    (SELECT COUNT(*) FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk
      INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP
      WHERE lhp.MaHocKy = 'HK1_2627' AND dk.TrangThaiDK = N'Đã đăng ký')                                       AS DKHP_HK1_2627,
    (SELECT COUNT(*) FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk
      INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP
      WHERE lhp.MaHocKy = 'HK1_2627' AND dk.MaSV = 'DH52302228' AND dk.TrangThaiDK = N'Đã đăng ký')            AS DH52302228_Classes_9,
    (SELECT COUNT(*) FROM dbo.BUOI_DIEM_DANH bd
      INNER JOIN dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk ON dk.MaDK_KQHT = bd.MaDK_KQHT
      INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP
      WHERE lhp.MaHocKy = 'HK1_2627')                                                                          AS AttendanceRows_HK1_2627,
    (SELECT COUNT(*) FROM dbo.PHIEU_DAY_BU mk
      INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = mk.MaLHP
      WHERE lhp.MaHocKy = 'HK1_2627' AND mk.TrangThai = N'Đã duyệt dạy bù')                                    AS ApprovedMakeups_HK1_2627,
    (SELECT COUNT(*) FROM dbo.CONG_NO_HOC_KY WHERE MaHocKy = 'HK1_2627')                                       AS Debts_HK1_2627,
    (SELECT COUNT(*) FROM dbo.CONG_NO_HOC_KY WHERE MaHocKy = 'HK1_2627' AND TrangThaiCongNo = N'Đã thanh toán đủ') AS Debts_Paid,
    (SELECT COUNT(*) FROM dbo.GIAO_DICH_VIETQR q
      INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = q.MaCongNo
      WHERE cn.MaHocKy = 'HK1_2627' AND q.TrangThai = N'Chờ đối soát')                                         AS VietQR_Pending,
    (SELECT COUNT(*) FROM dbo.TAI_KHOAN tk
      INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaSV = tk.MaTaiKhoan
      WHERE cn.MaHocKy = 'HK1_2627' AND tk.CoKhoaCongHocPhi = 1)                                               AS FeeLocked_BR23,
    (SELECT COUNT(*) FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaHocKy = 'HK1_2627')                                 AS DRL_HK1_2627,
    (SELECT COUNT(*) FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaHocKy = 'HK1_2627' AND TrangThaiDRL = N'Chờ CVHT duyệt') AS DRL_WaitCVHT,
    (SELECT COUNT(*) FROM dbo.HOAT_DONG_CTSV WHERE MaHocKy = 'HK1_2627')                                       AS Activities_HK1_2627,
    (SELECT COUNT(*) FROM dbo.PHIEU_DIEM_REN_LUYEN
      WHERE MaHocKy IN ('HK1_2324','HK2_2324','HK1_2425','HK2_2425','HK1_2526','HK2_2526'))                    AS HistoricalDRL_Preserved;
GO
