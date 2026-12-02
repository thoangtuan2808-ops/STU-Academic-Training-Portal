/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - PHASE 1: FULL DDL SCHEMA (37 TABLES - 62 FKs)
  File:        database/02_ddl_37tables_62fks.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  References:  ERD v7.1 (37 Tables - 62 FKs - 3NF), SRS v1.2, FRS v1.2 Final
  Table Groups (37 Tables total):
    - Group 1A (RBAC):                     4 tables (VAI_TRO, QUYEN_HAN, VAI_TRO_QUYEN_HAN, TAI_KHOAN_VAI_TRO)
    - Group 1B (Identity / Noti / Audit):  4 tables (TAI_KHOAN, CAN_BO_NHAN_VIEN, THONG_BAO, AUDIT_LOG)
    - Group 2  (Master Data & Profiles):   9 tables (KHOA, NGANH, CHUONG_TRINH_KHUNG, MON_HOC,
                                                     CT_CHUONG_TRINH_KHUNG, DANH_MUC_CHUNG_CHI,
                                                     GIANG_VIEN, LOP_HANH_CHINH, SINH_VIEN)
    - Group 3  (Semesters / LHP / Reg):    6 tables (NAM_HOC_HOC_KY, PHONG_HOC, LOP_HOC_PHAN, PHIEU_DAY_BU,
                                                     DANG_KY_VA_KET_QUA_HOC_TAP, BUOI_DIEM_DANH)
    - Group 4  (Exams / Appeals / Appr):   4 tables (TUI_BAI_THI, BAI_THI_PHACH, DON_PHUC_KHAO, TO_TRINH_PHE_DUYET)
    - Group 5  (Finance & VietQR):         3 tables (CONG_NO_HOC_KY, GIAO_DICH_VIETQR, PHIEU_HOAN_PHI)
    - Group 6  (CTSV / DRL / CC / KL / TN):7 tables (PHIEU_DIEM_REN_LUYEN, HOAT_DONG_CTSV, THAM_GIA_HOAT_DONG,
                                                     CHUNG_CHI_SINH_VIEN, HO_SO_XET_TOT_NGHIEP,
                                                     KHOA_LUAN_TOT_NGHIEP, DANG_KY_KHOA_LUAN)
  Note on 62 FKs (ERD v7.1 1-to-1 match):
    All 62 unique Parent->Child relationships on ERD v7.1 are enforced via
    physical FOREIGN KEY constraints (ON DELETE NO ACTION ON UPDATE NO ACTION).
    The 4 nullable secondary role-playing columns (AUDIT_LOG.NguoiPheDuyet,
    TO_TRINH_PHE_DUYET.NguoiDuyet_TPDT, TO_TRINH_PHE_DUYET.NguoiDuyet_BGH,
    DANG_KY_KHOA_LUAN.MaGVPhanBien) are additionally enforced for referential
    integrity & Segregation of Duties (SoD) by triggers in 03_triggers_and_security.sql.
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

PRINT N'[02] Creating 37 3NF tables and 62 FOREIGN KEY constraints in topological order...';
GO

/*==============================================================================
  SECTION A: GROUP 1A (RBAC - Part 1) & GROUP 1B (Identity Root)
==============================================================================*/

-- [01/37] Group 1A: VAI_TRO (0 FK)
CREATE TABLE dbo.VAI_TRO (
    MaRole          VARCHAR(30)     NOT NULL,
    TenVaiTro       NVARCHAR(100)   NOT NULL,
    MoTa            NVARCHAR(255)   NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_VAI_TRO_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_VAI_TRO PRIMARY KEY CLUSTERED (MaRole),
    CONSTRAINT CK_VAI_TRO_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [02/37] Group 1A: QUYEN_HAN (0 FK)
CREATE TABLE dbo.QUYEN_HAN (
    MaQuyen         VARCHAR(50)     NOT NULL,
    TenQuyen        NVARCHAR(150)   NOT NULL,
    NhomChucNang    NVARCHAR(100)   NOT NULL,
    MoTa            NVARCHAR(255)   NULL,
    CONSTRAINT PK_QUYEN_HAN PRIMARY KEY CLUSTERED (MaQuyen)
);
GO

-- [03/37] Group 1A: VAI_TRO_QUYEN_HAN (2 FKs: #1, #2)
CREATE TABLE dbo.VAI_TRO_QUYEN_HAN (
    MaRole          VARCHAR(30)     NOT NULL,
    MaQuyen         VARCHAR(50)     NOT NULL,
    NgayCapQuyen    DATETIME2(0)    NOT NULL CONSTRAINT DF_VTQH_NgayCapQuyen DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    CONSTRAINT PK_VAI_TRO_QUYEN_HAN PRIMARY KEY CLUSTERED (MaRole, MaQuyen),
    CONSTRAINT FK_VAI_TRO_QUYEN_HAN_VAI_TRO
        FOREIGN KEY (MaRole) REFERENCES dbo.VAI_TRO (MaRole),
    CONSTRAINT FK_VAI_TRO_QUYEN_HAN_QUYEN_HAN
        FOREIGN KEY (MaQuyen) REFERENCES dbo.QUYEN_HAN (MaQuyen)
);
GO

-- [04/37] Group 1B: TAI_KHOAN (0 FK)
CREATE TABLE dbo.TAI_KHOAN (
    MaTaiKhoan          VARCHAR(20)     NOT NULL,
    MatKhauHash         VARCHAR(255)    NULL,       -- NULL when awaiting IT provisioning (UC-03/UC-08/UC-12)
    EmailTruong         VARCHAR(100)    NOT NULL,
    CoDoiMK             BIT             NOT NULL CONSTRAINT DF_TAI_KHOAN_CoDoiMK DEFAULT (0),
    MaOTPHash           VARCHAR(255)    NULL,
    HanOTP              DATETIME2(0)    NULL,
    SoLanSaiOTP         INT             NOT NULL CONSTRAINT DF_TAI_KHOAN_SoLanSaiOTP DEFAULT (0),
    CoKhoaCongHocPhi    BIT             NOT NULL CONSTRAINT DF_TAI_KHOAN_CoKhoaCongHP DEFAULT (0),
    TrangThaiTK         NVARCHAR(30)    NOT NULL CONSTRAINT DF_TAI_KHOAN_TrangThaiTK DEFAULT (N'Đang hoạt động'),
    CONSTRAINT PK_TAI_KHOAN PRIMARY KEY CLUSTERED (MaTaiKhoan),
    CONSTRAINT UQ_TAI_KHOAN_EmailTruong UNIQUE (EmailTruong),
    CONSTRAINT CK_TAI_KHOAN_SoLanSaiOTP CHECK (SoLanSaiOTP BETWEEN 0 AND 5),
    CONSTRAINT CK_TAI_KHOAN_TrangThaiTK CHECK (TrangThaiTK IN (N'Đang hoạt động', N'Đã vô hiệu hóa'))
);
GO

-- [05/37] Group 1A: TAI_KHOAN_VAI_TRO (2 FKs: #3, #4)
CREATE TABLE dbo.TAI_KHOAN_VAI_TRO (
    MaTaiKhoan      VARCHAR(20)     NOT NULL,
    MaRole          VARCHAR(30)     NOT NULL,
    NgayGanVaiTro   DATETIME2(0)    NOT NULL CONSTRAINT DF_TKVT_NgayGan DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_TKVT_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_TAI_KHOAN_VAI_TRO PRIMARY KEY CLUSTERED (MaTaiKhoan, MaRole),
    CONSTRAINT FK_TAI_KHOAN_VAI_TRO_TAI_KHOAN
        FOREIGN KEY (MaTaiKhoan) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan),
    CONSTRAINT FK_TAI_KHOAN_VAI_TRO_VAI_TRO
        FOREIGN KEY (MaRole) REFERENCES dbo.VAI_TRO (MaRole),
    CONSTRAINT CK_TKVT_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

/*==============================================================================
  SECTION B: GROUP 2 ROOT (KHOA) & GROUP 1B REMAINING (CBNV, THONG_BAO, AUDIT_LOG)
==============================================================================*/

-- [06/37] Group 2: KHOA (0 FK) - Mandatory VAL-17 MaSoKhoa CHAR(1) NOT NULL UNIQUE
CREATE TABLE dbo.KHOA (
    MaKhoa          VARCHAR(10)     NOT NULL,
    MaSoKhoa        CHAR(1)         NOT NULL,
    TenKhoa         NVARCHAR(100)   NOT NULL,
    DienThoai       VARCHAR(20)     NULL,
    EmailKhoa       VARCHAR(100)    NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_KHOA_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_KHOA PRIMARY KEY CLUSTERED (MaKhoa),
    CONSTRAINT UQ_KHOA_MaSoKhoa UNIQUE (MaSoKhoa),
    CONSTRAINT CK_KHOA_MaSoKhoa_Digit CHECK (MaSoKhoa LIKE '[0-9]'),
    CONSTRAINT CK_KHOA_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [07/37] Group 1B: CAN_BO_NHAN_VIEN (2 FKs: #5, #6)
CREATE TABLE dbo.CAN_BO_NHAN_VIEN (
    MaCBNV              VARCHAR(20)     NOT NULL,
    MaKhoa              VARCHAR(10)     NULL,       -- Only populated for Giao vu Khoa (BR-04)
    HoTen               NVARCHAR(100)   NOT NULL,
    EmailTruong         VARCHAR(100)    NOT NULL,
    PhongBan            NVARCHAR(100)   NOT NULL,
    ChucDanh            NVARCHAR(50)    NULL,
    TrangThaiCongTac    NVARCHAR(30)    NOT NULL CONSTRAINT DF_CBNV_TrangThai DEFAULT (N'Đang công tác'),
    CONSTRAINT PK_CAN_BO_NHAN_VIEN PRIMARY KEY CLUSTERED (MaCBNV),
    CONSTRAINT UQ_CBNV_EmailTruong UNIQUE (EmailTruong),
    CONSTRAINT FK_CAN_BO_NHAN_VIEN_TAI_KHOAN
        FOREIGN KEY (MaCBNV) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan),
    CONSTRAINT FK_CAN_BO_NHAN_VIEN_KHOA
        FOREIGN KEY (MaKhoa) REFERENCES dbo.KHOA (MaKhoa),
    CONSTRAINT CK_CBNV_TrangThai CHECK (TrangThaiCongTac IN (N'Đang công tác', N'Đã nghỉ'))
);
GO

-- [08/37] Group 1B: THONG_BAO (2 FKs: #7, #8)
CREATE TABLE dbo.THONG_BAO (
    MaThongBao      INT IDENTITY(1,1) NOT NULL,
    NguoiDang       VARCHAR(20)     NOT NULL,
    MaKhoa          VARCHAR(10)     NULL,           -- NULL for Cap Truong, non-NULL for Cap Khoa
    TieuDe          NVARCHAR(250)   NOT NULL,
    TomTat          NVARCHAR(1000)  NULL,
    FilePDF_GUID    VARCHAR(255)    NOT NULL,
    TenFileGoc      NVARCHAR(255)   NULL,
    KichThuocFile   VARCHAR(30)     NULL,
    CapThongBao     NVARCHAR(20)    NOT NULL,
    CoGhimTin       BIT             NOT NULL CONSTRAINT DF_THONG_BAO_CoGhimTin DEFAULT (0),
    NgayDang        DATETIME2(0)    NOT NULL CONSTRAINT DF_THONG_BAO_NgayDang DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    TrangThai       NVARCHAR(20)    NOT NULL CONSTRAINT DF_THONG_BAO_TrangThai DEFAULT (N'Hiển thị'),
    CONSTRAINT PK_THONG_BAO PRIMARY KEY CLUSTERED (MaThongBao),
    CONSTRAINT FK_THONG_BAO_TAI_KHOAN
        FOREIGN KEY (NguoiDang) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan),
    CONSTRAINT FK_THONG_BAO_KHOA
        FOREIGN KEY (MaKhoa) REFERENCES dbo.KHOA (MaKhoa),
    CONSTRAINT CK_THONG_BAO_CapThongBao CHECK (CapThongBao IN (N'Cấp Trường', N'Cấp Khoa')),
    CONSTRAINT CK_THONG_BAO_CapKhoa_Consistency CHECK (
        (CapThongBao = N'Cấp Trường' AND MaKhoa IS NULL)
        OR (CapThongBao = N'Cấp Khoa' AND MaKhoa IS NOT NULL)
    ),
    CONSTRAINT CK_THONG_BAO_TrangThai CHECK (TrangThai IN (N'Hiển thị', N'Đã ẩn'))
);
GO

-- [09/37] Group 1B: AUDIT_LOG (1 FK: #9; NguoiPheDuyet validated via Trigger in 03)
CREATE TABLE dbo.AUDIT_LOG (
    MaLog           BIGINT IDENTITY(1,1) NOT NULL,
    NguoiThucHien   VARCHAR(20)     NOT NULL,
    NguoiPheDuyet   VARCHAR(20)     NULL,
    LoaiNghiepVu    NVARCHAR(50)    NOT NULL,
    TenBang         VARCHAR(50)     NOT NULL,
    MaBanGhi        VARCHAR(50)     NOT NULL,
    DuLieuCu        NVARCHAR(MAX)   NULL,
    DuLieuMoi       NVARCHAR(MAX)   NULL,
    LyDo            NVARCHAR(500)   NULL,
    ThoiGian        DATETIME2(0)    NOT NULL CONSTRAINT DF_AUDIT_LOG_ThoiGian DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    CONSTRAINT PK_AUDIT_LOG PRIMARY KEY CLUSTERED (MaLog),
    CONSTRAINT FK_AUDIT_LOG_TAI_KHOAN
        FOREIGN KEY (NguoiThucHien) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan)
);
GO

/*==============================================================================
  SECTION C: GROUP 2 REMAINING (Master Data & Academic Profiles - 8 tables)
==============================================================================*/

-- [10/37] Group 2: NGANH (1 FK: #10) - Mandatory VAL-17 KyHieuBacHe VARCHAR(4) NOT NULL
CREATE TABLE dbo.NGANH (
    MaNganh             VARCHAR(15)     NOT NULL,
    MaKhoa              VARCHAR(10)     NOT NULL,
    TenNganh            NVARCHAR(100)   NOT NULL,
    BacHeDaoTao         NVARCHAR(50)    NOT NULL,
    KyHieuBacHe         VARCHAR(4)      NOT NULL,
    ThoiGianDaoTaoToiDa DECIMAL(3,1)    NOT NULL CONSTRAINT DF_NGANH_TGTD DEFAULT (7.0),
    TrangThai           NVARCHAR(30)    NOT NULL CONSTRAINT DF_NGANH_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_NGANH PRIMARY KEY CLUSTERED (MaNganh),
    CONSTRAINT FK_NGANH_KHOA
        FOREIGN KEY (MaKhoa) REFERENCES dbo.KHOA (MaKhoa),
    CONSTRAINT CK_NGANH_KyHieuBacHe CHECK (LEN(KyHieuBacHe) >= 2 AND KyHieuBacHe NOT LIKE '%[^A-Z]%'),
    CONSTRAINT CK_NGANH_ThoiGian CHECK (ThoiGianDaoTaoToiDa > 0),
    CONSTRAINT CK_NGANH_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [11/37] Group 2: CHUONG_TRINH_KHUNG (1 FK: #11) - 5 dynamic graduation thresholds (BR-20/21/24)
CREATE TABLE dbo.CHUONG_TRINH_KHUNG (
    MaCTK                   VARCHAR(20)     NOT NULL,
    MaNganh                 VARCHAR(15)     NOT NULL,
    NienKhoaApDung          VARCHAR(10)     NOT NULL,
    PhienBan                VARCHAR(20)     NOT NULL CONSTRAINT DF_CTK_PhienBan DEFAULT ('v1.0'),
    TongTinChiChuan         INT             NOT NULL,
    TyLeTinChiTienTN        INT             NOT NULL CONSTRAINT DF_CTK_TyLeTienTN DEFAULT (80),
    SoTinChiNoToiDaTienTN   INT             NOT NULL CONSTRAINT DF_CTK_TCNoTienTN DEFAULT (8),
    CPA_ToiThieuTienTN      DECIMAL(3,2)    NOT NULL CONSTRAINT DF_CTK_CPATienTN DEFAULT (2.00),
    CPA_ToiThieuTN          DECIMAL(3,2)    NOT NULL CONSTRAINT DF_CTK_CPATN DEFAULT (2.00),
    SoNgayCTXH_ToiThieu     DECIMAL(4,1)    NOT NULL CONSTRAINT DF_CTK_CTXH DEFAULT (10.0),
    TrangThai               NVARCHAR(30)    NOT NULL CONSTRAINT DF_CTK_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_CHUONG_TRINH_KHUNG PRIMARY KEY CLUSTERED (MaCTK),
    CONSTRAINT FK_CHUONG_TRINH_KHUNG_NGANH
        FOREIGN KEY (MaNganh) REFERENCES dbo.NGANH (MaNganh),
    CONSTRAINT CK_CTK_TongTinChi CHECK (TongTinChiChuan > 0),
    CONSTRAINT CK_CTK_TyLeTienTN CHECK (TyLeTinChiTienTN BETWEEN 1 AND 100),
    CONSTRAINT CK_CTK_TCNoTienTN CHECK (SoTinChiNoToiDaTienTN >= 0),
    CONSTRAINT CK_CTK_CPATienTN CHECK (CPA_ToiThieuTienTN BETWEEN 0.00 AND 4.00),
    CONSTRAINT CK_CTK_CPATN CHECK (CPA_ToiThieuTN BETWEEN 0.00 AND 4.00),
    CONSTRAINT CK_CTK_CTXH CHECK (SoNgayCTXH_ToiThieu >= 0.0),
    CONSTRAINT CK_CTK_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Bản nháp', N'Ngừng áp dụng'))
);
GO

-- [12/37] Group 2: MON_HOC (1 FK: #12)
CREATE TABLE dbo.MON_HOC (
    MaMonHoc        VARCHAR(15)     NOT NULL,
    MaKhoa          VARCHAR(10)     NOT NULL,
    TenMonHoc       NVARCHAR(150)   NOT NULL,
    SoTinChi        INT             NOT NULL,
    SoTietLT        INT             NOT NULL CONSTRAINT DF_MON_HOC_SoTietLT DEFAULT (30),
    SoTietTH        INT             NOT NULL CONSTRAINT DF_MON_HOC_SoTietTH DEFAULT (15),
    HeSoHocPhi      DECIMAL(3,2)    NOT NULL CONSTRAINT DF_MON_HOC_HeSoHP DEFAULT (1.00),
    TyTrongQT_GK_CK VARCHAR(20)     NOT NULL CONSTRAINT DF_MON_HOC_TyTrong DEFAULT ('20-30-50'),
    FileDeCuongPDF  VARCHAR(255)    NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_MON_HOC_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_MON_HOC PRIMARY KEY CLUSTERED (MaMonHoc),
    CONSTRAINT FK_MON_HOC_KHOA
        FOREIGN KEY (MaKhoa) REFERENCES dbo.KHOA (MaKhoa),
    CONSTRAINT CK_MON_HOC_SoTinChi CHECK (SoTinChi > 0),
    CONSTRAINT CK_MON_HOC_SoTiet CHECK (SoTietLT >= 0 AND SoTietTH >= 0 AND (SoTietLT + SoTietTH) > 0),
    CONSTRAINT CK_MON_HOC_HeSoHP CHECK (HeSoHocPhi > 0),
    CONSTRAINT CK_MON_HOC_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [13/37] Group 2: CT_CHUONG_TRINH_KHUNG (2 FKs: #13, #14)
CREATE TABLE dbo.CT_CHUONG_TRINH_KHUNG (
    MaCTK           VARCHAR(20)     NOT NULL,
    MaMonHoc        VARCHAR(15)     NOT NULL,
    HocKyDuKien     INT             NOT NULL,
    LoaiHocPhan     NVARCHAR(20)    NOT NULL CONSTRAINT DF_CTCTK_LoaiHP DEFAULT (N'Bắt buộc'),
    CoTienQuyetKL   BIT             NOT NULL CONSTRAINT DF_CTCTK_TienQuyetKL DEFAULT (0),
    CoMonThayTheTN  BIT             NOT NULL CONSTRAINT DF_CTCTK_ThayTheTN DEFAULT (0),
    CONSTRAINT PK_CT_CHUONG_TRINH_KHUNG PRIMARY KEY CLUSTERED (MaCTK, MaMonHoc),
    CONSTRAINT FK_CT_CHUONG_TRINH_KHUNG_CTK
        FOREIGN KEY (MaCTK) REFERENCES dbo.CHUONG_TRINH_KHUNG (MaCTK),
    CONSTRAINT FK_CT_CHUONG_TRINH_KHUNG_MON_HOC
        FOREIGN KEY (MaMonHoc) REFERENCES dbo.MON_HOC (MaMonHoc),
    CONSTRAINT CK_CTCTK_HocKyDuKien CHECK (HocKyDuKien BETWEEN 1 AND 12),
    CONSTRAINT CK_CTCTK_LoaiHP CHECK (LoaiHocPhan IN (N'Bắt buộc', N'Tự chọn'))
);
GO

-- [14/37] Group 2: DANH_MUC_CHUNG_CHI (1 FK: #15) - Has NienKhoaApDung (BR-24)
CREATE TABLE dbo.DANH_MUC_CHUNG_CHI (
    MaLoaiCC        VARCHAR(20)     NOT NULL,
    MaNganh         VARCHAR(15)     NOT NULL,
    NienKhoaApDung  VARCHAR(10)     NOT NULL,
    TenChungChi     NVARCHAR(150)   NOT NULL,
    LoaiCapPhat     NVARCHAR(20)    NOT NULL,
    DieuKienDat     NVARCHAR(100)   NOT NULL,
    CoBatBuoc       BIT             NOT NULL CONSTRAINT DF_DMCC_CoBatBuoc DEFAULT (1),
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_DMCC_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_DANH_MUC_CHUNG_CHI PRIMARY KEY CLUSTERED (MaLoaiCC),
    CONSTRAINT FK_DANH_MUC_CHUNG_CHI_NGANH
        FOREIGN KEY (MaNganh) REFERENCES dbo.NGANH (MaNganh),
    CONSTRAINT CK_DMCC_LoaiCapPhat CHECK (LoaiCapPhat IN (N'Quốc tế', N'Nội bộ')),
    CONSTRAINT CK_DMCC_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [15/37] Group 2: GIANG_VIEN (2 FKs: #16, #17)
CREATE TABLE dbo.GIANG_VIEN (
    MaGV            VARCHAR(20)     NOT NULL,
    MaKhoa          VARCHAR(10)     NOT NULL,
    HoTen           NVARCHAR(100)   NOT NULL,
    EmailTruong     VARCHAR(100)    NOT NULL,
    HocVi           NVARCHAR(50)    NOT NULL,
    BoMon           NVARCHAR(100)   NULL,
    DienThoai       VARCHAR(20)     NULL,
    TrangThaiGV     NVARCHAR(30)    NOT NULL CONSTRAINT DF_GV_TrangThai DEFAULT (N'Đang giảng dạy'),
    CONSTRAINT PK_GIANG_VIEN PRIMARY KEY CLUSTERED (MaGV),
    CONSTRAINT UQ_GIANG_VIEN_EmailTruong UNIQUE (EmailTruong),
    CONSTRAINT FK_GIANG_VIEN_TAI_KHOAN
        FOREIGN KEY (MaGV) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan),
    CONSTRAINT FK_GIANG_VIEN_KHOA
        FOREIGN KEY (MaKhoa) REFERENCES dbo.KHOA (MaKhoa),
    CONSTRAINT CK_GV_TrangThai CHECK (TrangThaiGV IN (N'Đang giảng dạy', N'Ngừng giảng dạy'))
);
GO

-- [16/37] Group 2: LOP_HANH_CHINH (2 FKs: #18, #19)
CREATE TABLE dbo.LOP_HANH_CHINH (
    MaLopHC         VARCHAR(15)     NOT NULL,
    MaNganh         VARCHAR(15)     NOT NULL,
    MaCVHT          VARCHAR(20)     NULL,
    TenLopHC        NVARCHAR(50)    NOT NULL,
    NienKhoa        VARCHAR(10)     NOT NULL,       -- Format e.g. 'D23' so RIGHT(NienKhoa, 2) = '23' (VAL-17)
    NgayHieuLucCVHT DATE            NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_LHC_TrangThai DEFAULT (N'Đang hoạt động'),
    CONSTRAINT PK_LOP_HANH_CHINH PRIMARY KEY CLUSTERED (MaLopHC),
    CONSTRAINT FK_LOP_HANH_CHINH_NGANH
        FOREIGN KEY (MaNganh) REFERENCES dbo.NGANH (MaNganh),
    CONSTRAINT FK_LOP_HANH_CHINH_GIANG_VIEN
        FOREIGN KEY (MaCVHT) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT CK_LHC_MaLopHC_Format CHECK (MaLopHC LIKE '[A-Z][0-9][0-9]_%'),
    CONSTRAINT CK_LHC_TrangThai CHECK (TrangThai IN (N'Đang hoạt động', N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [17/37] Group 2: SINH_VIEN (3 FKs: #20, #21, #22) - Mandatory CK_SINHVIEN_MaSV_Format (VAL-17)
CREATE TABLE dbo.SINH_VIEN (
    MaSV                VARCHAR(20)     NOT NULL,
    MaLopHC             VARCHAR(15)     NOT NULL,
    MaCTK               VARCHAR(20)     NOT NULL,
    HoTen               NVARCHAR(100)   NOT NULL,
    NgaySinh            DATE            NOT NULL,
    GioiTinh            NVARCHAR(10)    NULL,
    SoCCCD              CHAR(12)        NOT NULL,
    EmailTruong         VARCHAR(100)    NOT NULL,
    DienThoai           VARCHAR(20)     NULL,
    NoiSinh             NVARCHAR(100)   NULL,
    DanToc              NVARCHAR(50)    NULL,
    TonGiao             NVARCHAR(50)    NULL,
    QuocTich            NVARCHAR(50)    NULL CONSTRAINT DF_SV_QuocTich DEFAULT (N'Việt Nam'),
    DiaChiThuongTru     NVARCHAR(250)   NULL,
    DiaChiTamTru        NVARCHAR(250)   NULL,
    AnhThe_GUID         VARCHAR(255)    NULL,
    TinChiTichLuy       INT             NOT NULL CONSTRAINT DF_SV_TinChiTichLuy DEFAULT (0),
    CPA_ToanKhoa        DECIMAL(3,2)    NOT NULL CONSTRAINT DF_SV_CPA DEFAULT (0.00),
    TongNgayCTXH        DECIMAL(4,1)    NOT NULL CONSTRAINT DF_SV_CTXH DEFAULT (0.0),
    SoLanCanhBaoLuyKe   INT             NOT NULL CONSTRAINT DF_SV_SoLanCB DEFAULT (0),
    CoCanhBaoKyTruoc    BIT             NOT NULL CONSTRAINT DF_SV_CoCBKyTruoc DEFAULT (0),
    CoDatTienTN         BIT             NOT NULL CONSTRAINT DF_SV_CoDatTienTN DEFAULT (0),
    TrangThaiHocVu      NVARCHAR(30)    NOT NULL CONSTRAINT DF_SV_TrangThaiHV DEFAULT (N'Đang học'),
    CONSTRAINT PK_SINH_VIEN PRIMARY KEY CLUSTERED (MaSV),
    CONSTRAINT UQ_SINH_VIEN_SoCCCD UNIQUE (SoCCCD),
    CONSTRAINT UQ_SINH_VIEN_EmailTruong UNIQUE (EmailTruong),
    CONSTRAINT FK_SINH_VIEN_TAI_KHOAN
        FOREIGN KEY (MaSV) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan),
    CONSTRAINT FK_SINH_VIEN_LOP_HANH_CHINH
        FOREIGN KEY (MaLopHC) REFERENCES dbo.LOP_HANH_CHINH (MaLopHC),
    CONSTRAINT FK_SINH_VIEN_CHUONG_TRINH_KHUNG
        FOREIGN KEY (MaCTK) REFERENCES dbo.CHUONG_TRINH_KHUNG (MaCTK),
    CONSTRAINT CK_SINHVIEN_MaSV_Format
        CHECK (MaSV LIKE '[A-Z][A-Z][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'),
    CONSTRAINT CK_SINHVIEN_SoCCCD_Digits
        CHECK (SoCCCD LIKE '[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'),
    CONSTRAINT CK_SINHVIEN_Metrics
        CHECK (TinChiTichLuy >= 0 AND CPA_ToanKhoa BETWEEN 0.00 AND 4.00 AND TongNgayCTXH >= 0.0 AND SoLanCanhBaoLuyKe >= 0),
    CONSTRAINT CK_SINHVIEN_TrangThaiHV
        CHECK (TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ', N'Bảo lưu', N'Thôi học', N'Đủ điều kiện tốt nghiệp', N'Đã tốt nghiệp'))
);
GO

/*==============================================================================
  SECTION D: GROUP 3 (Semesters, Rooms, Course Sections, Makeup, Reg & Attendance - 6 tables)
==============================================================================*/

-- [18/37] Group 3: NAM_HOC_HOC_KY (0 FK) - Explicit Fee/BHYT/BHTN_TuNguyen/Payroll/JSON columns
CREATE TABLE dbo.NAM_HOC_HOC_KY (
    MaHocKy             VARCHAR(10)     NOT NULL,
    NamHoc              VARCHAR(20)     NOT NULL,
    NgayBatDau          DATE            NOT NULL,
    NgayKetThuc         DATE            NOT NULL,
    LoaiKy              NVARCHAR(15)    NOT NULL,
    MocDKHP_DRL_JSON    NVARCHAR(MAX)   NULL,
    NgayChotSoDK        DATETIME2(0)    NULL,
    NgayHanChotHocPhi   DATE            NULL,
    DonGiaTinChi        DECIMAL(18,0)   NOT NULL CONSTRAINT DF_HK_DonGiaTC DEFAULT (0),
    PhiBHYT             DECIMAL(18,0)   NOT NULL CONSTRAINT DF_HK_PhiBHYT DEFAULT (0),
    PhiBHTN_TuNguyen    DECIMAL(18,0)   NOT NULL CONSTRAINT DF_HK_PhiBHTN DEFAULT (0),
    DonGiaCoiThi        DECIMAL(18,0)   NOT NULL CONSTRAINT DF_HK_DonGiaCoiThi DEFAULT (0),
    DinhMucThuLaoJSON   NVARCHAR(MAX)   NULL,
    LichNghiLeJSON      NVARCHAR(MAX)   NULL,
    TrangThaiDotDK      NVARCHAR(30)    NOT NULL CONSTRAINT DF_HK_TrangThaiDotDK DEFAULT (N'Chưa mở'),
    CONSTRAINT PK_NAM_HOC_HOC_KY PRIMARY KEY CLUSTERED (MaHocKy),
    CONSTRAINT CK_HK_MaHocKy_Format CHECK (MaHocKy LIKE 'HK[1-3]_[0-9][0-9][0-9][0-9]'),
    CONSTRAINT CK_HK_Dates CHECK (NgayKetThuc >= NgayBatDau),
    CONSTRAINT CK_HK_LoaiKy CHECK (LoaiKy IN (N'Chính', N'Hè')),
    CONSTRAINT CK_HK_Fees CHECK (DonGiaTinChi >= 0 AND PhiBHYT >= 0 AND PhiBHTN_TuNguyen >= 0 AND DonGiaCoiThi >= 0),
    CONSTRAINT CK_HK_TrangThaiDotDK CHECK (
        TrangThaiDotDK IN (N'Chưa mở', N'Mở ĐK chính thức', N'Mở đăng ký chính thức', N'Mở điều chỉnh bổ sung', N'Đã khóa sổ đăng ký')
    )
);
GO

-- [19/37] Group 3: PHONG_HOC (0 FK)
CREATE TABLE dbo.PHONG_HOC (
    MaPhong         VARCHAR(15)     NOT NULL,
    TenPhong        NVARCHAR(50)    NOT NULL,
    SucChuaToiDa    INT             NOT NULL,
    LoaiPhong       NVARCHAR(20)    NOT NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_PHONG_TrangThai DEFAULT (N'Đang sử dụng'),
    CONSTRAINT PK_PHONG_HOC PRIMARY KEY CLUSTERED (MaPhong),
    CONSTRAINT CK_PHONG_SucChua CHECK (SucChuaToiDa > 0),
    CONSTRAINT CK_PHONG_LoaiPhong CHECK (LoaiPhong IN (N'Lý thuyết', N'Thực hành', N'Hội trường')),
    CONSTRAINT CK_PHONG_TrangThai CHECK (TrangThai IN (N'Đang sử dụng', N'Đang áp dụng', N'Bảo trì', N'Ngừng áp dụng'))
);
GO

-- [20/37] Group 3: LOP_HOC_PHAN (4 FKs: #23, #24, #25, #26) - Mandatory RowVersion (BR-06)
CREATE TABLE dbo.LOP_HOC_PHAN (
    MaLHP               VARCHAR(20)     NOT NULL,
    MaMonHoc            VARCHAR(15)     NOT NULL,
    MaHocKy             VARCHAR(10)     NOT NULL,
    MaGV                VARCHAR(20)     NULL,       -- NULL until GVK assigns lecturer (UC-20)
    MaPhong             VARCHAR(15)     NOT NULL,
    Thu_TietBD_SoTiet   VARCHAR(30)     NOT NULL,   -- e.g. 'T2|1|4'
    TuanHoc             VARCHAR(50)     NOT NULL,   -- e.g. '1-15'
    SiSoToiThieu        INT             NOT NULL CONSTRAINT DF_LHP_SiSoMin DEFAULT (20),
    SiSoToiDa           INT             NOT NULL,
    SiSoHienTai         INT             NOT NULL CONSTRAINT DF_LHP_SiSoNow DEFAULT (0),
    RowVersion          ROWVERSION      NOT NULL,   -- Optimistic Concurrency Control (BR-06, AC-06)
    TrangThaiLHP        NVARCHAR(30)    NOT NULL CONSTRAINT DF_LHP_TrangThai DEFAULT (N'Dự kiến'),
    CONSTRAINT PK_LOP_HOC_PHAN PRIMARY KEY CLUSTERED (MaLHP),
    CONSTRAINT FK_LOP_HOC_PHAN_MON_HOC
        FOREIGN KEY (MaMonHoc) REFERENCES dbo.MON_HOC (MaMonHoc),
    CONSTRAINT FK_LOP_HOC_PHAN_NAM_HOC_HOC_KY
        FOREIGN KEY (MaHocKy) REFERENCES dbo.NAM_HOC_HOC_KY (MaHocKy),
    CONSTRAINT FK_LOP_HOC_PHAN_GIANG_VIEN
        FOREIGN KEY (MaGV) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT FK_LOP_HOC_PHAN_PHONG_HOC
        FOREIGN KEY (MaPhong) REFERENCES dbo.PHONG_HOC (MaPhong),
    CONSTRAINT CK_LHP_SiSo CHECK (SiSoToiThieu >= 0 AND SiSoToiDa > 0 AND SiSoHienTai >= 0 AND SiSoHienTai <= SiSoToiDa),
    CONSTRAINT CK_LHP_TrangThai CHECK (
        TrangThaiLHP IN (N'Dự kiến', N'Mở đăng ký', N'Chờ duyệt hủy', N'Đã chốt lớp', N'Đang học', N'Chờ điểm thi', N'Đã khóa điểm', N'Đã hủy')
    )
);
GO

-- [21/37] Group 3: PHIEU_DAY_BU (3 FKs: #27, #28, #29) - Keeps direct FK MaGV for payroll (SRS 5.2)
CREATE TABLE dbo.PHIEU_DAY_BU (
    MaPhieuDayBu    INT IDENTITY(1,1) NOT NULL,
    MaLHP           VARCHAR(20)     NOT NULL,
    MaGV            VARCHAR(20)     NOT NULL,
    MaPhongBu       VARCHAR(15)     NOT NULL,
    BuoiNghi        DATE            NOT NULL,
    NgayDayBu       DATE            NOT NULL,
    TietBD_SoTiet   VARCHAR(20)     NOT NULL,       -- e.g. '1|4'
    LyDo            NVARCHAR(300)   NULL,
    GhiChuDuyet     NVARCHAR(300)   NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_DAYBU_TrangThai DEFAULT (N'Chờ duyệt dạy bù'),
    CONSTRAINT PK_PHIEU_DAY_BU PRIMARY KEY CLUSTERED (MaPhieuDayBu),
    CONSTRAINT FK_PHIEU_DAY_BU_LOP_HOC_PHAN
        FOREIGN KEY (MaLHP) REFERENCES dbo.LOP_HOC_PHAN (MaLHP),
    CONSTRAINT FK_PHIEU_DAY_BU_GIANG_VIEN
        FOREIGN KEY (MaGV) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT FK_PHIEU_DAY_BU_PHONG_HOC
        FOREIGN KEY (MaPhongBu) REFERENCES dbo.PHONG_HOC (MaPhong),
    CONSTRAINT CK_DAYBU_TrangThai CHECK (TrangThai IN (N'Chờ duyệt dạy bù', N'Đã duyệt dạy bù', N'Từ chối'))
);
GO

-- [22/37] Group 3: DANG_KY_VA_KET_QUA_HOC_TAP (2 FKs: #30, #31) - UNIQUE(MaSV, MaLHP)
CREATE TABLE dbo.DANG_KY_VA_KET_QUA_HOC_TAP (
    MaDK_KQHT       BIGINT IDENTITY(1,1) NOT NULL,
    MaSV            VARCHAR(20)     NOT NULL,
    MaLHP           VARCHAR(20)     NOT NULL,
    CoPhanLoai      NVARCHAR(20)    NOT NULL CONSTRAINT DF_DKKQHT_PhanLoai DEFAULT (N'Học mới'),
    TrangThaiDK     NVARCHAR(30)    NOT NULL CONSTRAINT DF_DKKQHT_TrangThai DEFAULT (N'Đã đăng ký'),
    NgayDangKy      DATETIME2(0)    NOT NULL CONSTRAINT DF_DKKQHT_NgayDK DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    SoLanTre        INT             NOT NULL CONSTRAINT DF_DKKQHT_SoLanTre DEFAULT (0),
    TyLeVang        DECIMAL(5,2)    NOT NULL CONSTRAINT DF_DKKQHT_TyLeVang DEFAULT (0.00),
    CoCamThi        BIT             NOT NULL CONSTRAINT DF_DKKQHT_CoCamThi DEFAULT (0),
    LyDoCamThi      NVARCHAR(255)   NULL,
    CoCamKetHocPhi  BIT             NOT NULL CONSTRAINT DF_DKKQHT_CoCamKetHP DEFAULT (0),
    DiemQT          DECIMAL(4,2)    NULL,
    DiemGK          DECIMAL(4,2)    NULL,
    DiemCK          DECIMAL(4,2)    NULL,
    DiemTK_He10     DECIMAL(3,1)    NULL,
    DiemChu         VARCHAR(2)      NULL,
    DiemHe4         DECIMAL(3,1)    NULL,
    CoKhoaDiemQTGK  BIT             NOT NULL CONSTRAINT DF_DKKQHT_KhoaQTGK DEFAULT (0),
    CoKhoaDiem      BIT             NOT NULL CONSTRAINT DF_DKKQHT_KhoaDiem DEFAULT (0),
    NgayCongBo      DATETIME2(0)    NULL,           -- Reference timestamp for 7-day appeal rule (BR-16)
    CONSTRAINT PK_DANG_KY_VA_KET_QUA_HOC_TAP PRIMARY KEY CLUSTERED (MaDK_KQHT),
    CONSTRAINT UQ_DKKQHT_MaSV_MaLHP UNIQUE (MaSV, MaLHP),
    CONSTRAINT FK_DKKQHT_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV),
    CONSTRAINT FK_DKKQHT_LOP_HOC_PHAN
        FOREIGN KEY (MaLHP) REFERENCES dbo.LOP_HOC_PHAN (MaLHP),
    CONSTRAINT CK_DKKQHT_PhanLoai CHECK (CoPhanLoai IN (N'Học mới', N'Học lại', N'Học cải thiện')),
    CONSTRAINT CK_DKKQHT_TrangThai CHECK (TrangThaiDK IN (N'Đã đăng ký', N'Đã hủy đăng ký', N'Hủy do lớp bị hủy')),
    CONSTRAINT CK_DKKQHT_ChuyenCan CHECK (SoLanTre >= 0 AND TyLeVang BETWEEN 0.00 AND 100.00),
    CONSTRAINT CK_DKKQHT_Scores CHECK (
        (DiemQT IS NULL OR DiemQT BETWEEN 0.00 AND 10.00)
        AND (DiemGK IS NULL OR DiemGK BETWEEN 0.00 AND 10.00)
        AND (DiemCK IS NULL OR DiemCK BETWEEN 0.00 AND 10.00)
        AND (DiemTK_He10 IS NULL OR DiemTK_He10 BETWEEN 0.0 AND 10.0)
        AND (DiemChu IS NULL OR DiemChu IN ('A', 'B', 'C', 'D', 'F'))
        AND (DiemHe4 IS NULL OR DiemHe4 IN (0.0, 1.0, 2.0, 3.0, 4.0))
    )
);
GO

-- [23/37] Group 3: BUOI_DIEM_DANH (1 FK: #32) - Strict 3NF via MaDK_KQHT only
CREATE TABLE dbo.BUOI_DIEM_DANH (
    MaDiemDanh          BIGINT IDENTITY(1,1) NOT NULL,
    MaDK_KQHT           BIGINT          NOT NULL,
    BuoiSo              INT             NOT NULL,
    NgayHoc             DATE            NOT NULL,
    SoTietBuoi          INT             NOT NULL,
    TrangThaiChuyenCan  NVARCHAR(30)    NOT NULL CONSTRAINT DF_DIEMDANH_TT DEFAULT (N'Có mặt'),
    CoKhoaDiemDanhCuoi  BIT             NOT NULL CONSTRAINT DF_DIEMDANH_KhoaCuoi DEFAULT (0),
    CONSTRAINT PK_BUOI_DIEM_DANH PRIMARY KEY CLUSTERED (MaDiemDanh),
    CONSTRAINT UQ_BUOI_DIEM_DANH_DK_Buoi UNIQUE (MaDK_KQHT, BuoiSo),
    CONSTRAINT FK_BUOI_DIEM_DANH_DKKQHT
        FOREIGN KEY (MaDK_KQHT) REFERENCES dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaDK_KQHT),
    CONSTRAINT CK_DIEMDANH_Buoi CHECK (BuoiSo > 0 AND SoTietBuoi > 0),
    CONSTRAINT CK_DIEMDANH_TrangThai CHECK (
        TrangThaiChuyenCan IN (N'Có mặt', N'Đi trễ', N'Vắng có phép', N'Vắng không phép')
    )
);
GO

/*==============================================================================
  SECTION E: GROUP 4 (Blind Grading, Appeals & Approvals - 4 tables)
==============================================================================*/

-- [24/37] Group 4: TUI_BAI_THI (3 FKs: #33, #34, #35)
CREATE TABLE dbo.TUI_BAI_THI (
    MaTuiBaiThi     VARCHAR(20)     NOT NULL,
    MaLHP           VARCHAR(20)     NOT NULL,
    MaGVCham        VARCHAR(20)     NULL,           -- Assigned grader (BR-13), NULL when newly created
    MaPhongThi      VARCHAR(15)     NOT NULL,
    NgayThi         DATE            NOT NULL,
    CaThi           VARCHAR(30)     NOT NULL,
    CanBoCoiThi1    NVARCHAR(100)   NULL,
    CanBoCoiThi2    NVARCHAR(100)   NULL,
    DaBanGiaoDeThi  BIT             NOT NULL CONSTRAINT DF_TUI_BanGiaoDe DEFAULT (0),
    TrangThaiTui    NVARCHAR(30)    NOT NULL CONSTRAINT DF_TUI_TrangThai DEFAULT (N'Mới tạo túi'),
    CONSTRAINT PK_TUI_BAI_THI PRIMARY KEY CLUSTERED (MaTuiBaiThi),
    CONSTRAINT FK_TUI_BAI_THI_LOP_HOC_PHAN
        FOREIGN KEY (MaLHP) REFERENCES dbo.LOP_HOC_PHAN (MaLHP),
    CONSTRAINT FK_TUI_BAI_THI_GIANG_VIEN
        FOREIGN KEY (MaGVCham) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT FK_TUI_BAI_THI_PHONG_HOC
        FOREIGN KEY (MaPhongThi) REFERENCES dbo.PHONG_HOC (MaPhong),
    CONSTRAINT CK_TUI_TrangThai CHECK (
        TrangThaiTui IN (N'Mới tạo túi', N'Đã dọc phách', N'Đã giao chấm', N'Đã khóa điểm túi phách', N'Đã ghép phách')
    )
);
GO

-- [25/37] Group 4: BAI_THI_PHACH (2 FKs: #36, #37) - UNIQUE(SoPhachAnDanh) & 1:0..1 MaDK_KQHT
CREATE TABLE dbo.BAI_THI_PHACH (
    MaBaiThiPhach   BIGINT IDENTITY(1,1) NOT NULL,
    MaTuiBaiThi     VARCHAR(20)     NOT NULL,
    MaDK_KQHT       BIGINT          NOT NULL,       -- Hidden from grader DTO/Excel (BR-13)
    SoBaoDanh       VARCHAR(15)     NOT NULL,
    SoPhachAnDanh   VARCHAR(20)     NOT NULL,
    DiemThiPhach    DECIMAL(4,2)    NULL,
    CoVangThi       BIT             NOT NULL CONSTRAINT DF_PHACH_VangThi DEFAULT (0),
    GhiChuBaiThi    NVARCHAR(255)   NULL,
    CONSTRAINT PK_BAI_THI_PHACH PRIMARY KEY CLUSTERED (MaBaiThiPhach),
    CONSTRAINT UQ_BAI_THI_PHACH_SoPhachAnDanh UNIQUE (SoPhachAnDanh),
    CONSTRAINT UQ_BAI_THI_PHACH_MaDK_KQHT UNIQUE (MaDK_KQHT),
    CONSTRAINT FK_BAI_THI_PHACH_TUI_BAI_THI
        FOREIGN KEY (MaTuiBaiThi) REFERENCES dbo.TUI_BAI_THI (MaTuiBaiThi),
    CONSTRAINT FK_BAI_THI_PHACH_DKKQHT
        FOREIGN KEY (MaDK_KQHT) REFERENCES dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaDK_KQHT),
    CONSTRAINT CK_PHACH_Diem CHECK (DiemThiPhach IS NULL OR DiemThiPhach BETWEEN 0.00 AND 10.00)
);
GO

-- [26/37] Group 4: DON_PHUC_KHAO (2 FKs: #38, #39) - UNIQUE(MaDK_KQHT) (BR-16)
CREATE TABLE dbo.DON_PHUC_KHAO (
    MaDonPK         INT IDENTITY(1,1) NOT NULL,
    MaDK_KQHT       BIGINT          NOT NULL,
    MaGVChamPK      VARCHAR(20)     NULL,
    NgayGui         DATETIME2(0)    NOT NULL CONSTRAINT DF_PK_NgayGui DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    DiemCu          DECIMAL(4,2)    NOT NULL,
    DiemMoi         DECIMAL(4,2)    NULL,
    LyDoPhucKhao    NVARCHAR(300)   NULL,
    GhiChuKetQua    NVARCHAR(300)   NULL,
    TrangThai       NVARCHAR(40)    NOT NULL CONSTRAINT DF_PK_TrangThai DEFAULT (N'Chờ chấm phúc khảo'),
    CONSTRAINT PK_DON_PHUC_KHAO PRIMARY KEY CLUSTERED (MaDonPK),
    CONSTRAINT UQ_DON_PHUC_KHAO_MaDK_KQHT UNIQUE (MaDK_KQHT),
    CONSTRAINT FK_DON_PHUC_KHAO_DKKQHT
        FOREIGN KEY (MaDK_KQHT) REFERENCES dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaDK_KQHT),
    CONSTRAINT FK_DON_PHUC_KHAO_GIANG_VIEN
        FOREIGN KEY (MaGVChamPK) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT CK_PK_Diem CHECK (
        DiemCu BETWEEN 0.00 AND 10.00
        AND (DiemMoi IS NULL OR DiemMoi BETWEEN 0.00 AND 10.00)
    ),
    CONSTRAINT CK_PK_TrangThai CHECK (
        TrangThai IN (N'Chờ chấm phúc khảo', N'Hoàn tất – Giữ nguyên điểm', N'Hoàn tất – Đã điều chỉnh điểm')
    )
);
GO

-- [27/37] Group 4: TO_TRINH_PHE_DUYET (1 FK: #40; NguoiDuyet_TPDT & BGH validated + SoD via Trigger in 03)
CREATE TABLE dbo.TO_TRINH_PHE_DUYET (
    MaToTrinh       INT IDENTITY(1,1) NOT NULL,
    NguoiLap        VARCHAR(20)     NOT NULL,
    NguoiDuyet_TPDT VARCHAR(20)     NULL,
    NguoiDuyet_BGH  VARCHAR(20)     NULL,
    LoaiToTrinh     NVARCHAR(50)    NOT NULL,       -- e.g. Điều chỉnh điểm, Hủy lớp học phần, Quyết định Tốt nghiệp, YEU_CAU_CAP_TK...
    MaThamChieu     VARCHAR(50)     NOT NULL,
    TieuDe          NVARCHAR(250)   NULL,
    ChiTietCu       NVARCHAR(500)   NULL,
    ChiTietDeXuat   NVARCHAR(500)   NULL,
    LyDo            NVARCHAR(500)   NULL,
    FileMinhChung   NVARCHAR(1000)  NULL,           -- GUID or JSON array of <=5 evidence files (VAL-10)
    SoQuyetDinh     VARCHAR(50)     NULL,
    NgayLap         DATETIME2(0)    NOT NULL CONSTRAINT DF_TOTRINH_NgayLap DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    NgayDuyet_TPDT  DATETIME2(0)    NULL,
    NgayDuyet_BGH   DATETIME2(0)    NULL,
    TrangThai       NVARCHAR(40)    NOT NULL CONSTRAINT DF_TOTRINH_TrangThai DEFAULT (N'Chờ Trưởng P.ĐT duyệt'),
    CONSTRAINT PK_TO_TRINH_PHE_DUYET PRIMARY KEY CLUSTERED (MaToTrinh),
    CONSTRAINT FK_TO_TRINH_PHE_DUYET_TAI_KHOAN
        FOREIGN KEY (NguoiLap) REFERENCES dbo.TAI_KHOAN (MaTaiKhoan),
    CONSTRAINT CK_TOTRINH_SoD_TPDT CHECK (NguoiDuyet_TPDT IS NULL OR NguoiDuyet_TPDT <> NguoiLap),
    CONSTRAINT CK_TOTRINH_SoD_BGH  CHECK (NguoiDuyet_BGH  IS NULL OR NguoiDuyet_BGH  <> NguoiLap),
    CONSTRAINT CK_TOTRINH_TrangThai CHECK (
        TrangThai IN (
            N'Chờ Trưởng P.ĐT duyệt',
            N'Trưởng P.ĐT đã duyệt',
            N'Chờ BGH phê duyệt',
            N'Chờ Ban Giám hiệu phê duyệt',
            N'Chờ IT cấp tài khoản',
            N'Đã ban hành QĐ',
            N'Đã hoàn tất',
            N'Từ chối / Trả lại'
        )
    )
);
GO

/*==============================================================================
  SECTION F: GROUP 5 (Finance, VietQR Reconciliation & Refunds - 3 tables)
==============================================================================*/

-- [28/37] Group 5: CONG_NO_HOC_KY (2 FKs: #41, #42) - Optional BHTN & UNIQUE(MaSV, MaHocKy)
CREATE TABLE dbo.CONG_NO_HOC_KY (
    MaCongNo        BIGINT IDENTITY(1,1) NOT NULL,
    MaSV            VARCHAR(20)     NOT NULL,
    MaHocKy         VARCHAR(10)     NOT NULL,
    HocPhiTC        DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_HocPhiTC DEFAULT (0),
    PhiBHYT         DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_PhiBHYT DEFAULT (0),
    CoDangKyBHTN    BIT             NOT NULL CONSTRAINT DF_CONGNO_CoDKBHTN DEFAULT (0),
    PhiBHTN         DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_PhiBHTN DEFAULT (0),
    TienMienGiam    DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_MienGiam DEFAULT (0),
    KhauTruKyTruoc  DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_KhauTru DEFAULT (0),
    TongPhaiThu     DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_TongPhaiThu DEFAULT (0),
    DaThanhToan     DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_DaThanhToan DEFAULT (0),
    ConNo           DECIMAL(18,0)   NOT NULL CONSTRAINT DF_CONGNO_ConNo DEFAULT (0),
    FileBienLaiPDF  VARCHAR(255)    NULL,
    TrangThaiCongNo NVARCHAR(30)    NOT NULL CONSTRAINT DF_CONGNO_TrangThai DEFAULT (N'Tạm tính'),
    CONSTRAINT PK_CONG_NO_HOC_KY PRIMARY KEY CLUSTERED (MaCongNo),
    CONSTRAINT UQ_CONG_NO_MaSV_MaHocKy UNIQUE (MaSV, MaHocKy),
    CONSTRAINT FK_CONG_NO_HOC_KY_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV),
    CONSTRAINT FK_CONG_NO_HOC_KY_NAM_HOC_HOC_KY
        FOREIGN KEY (MaHocKy) REFERENCES dbo.NAM_HOC_HOC_KY (MaHocKy),
    CONSTRAINT CK_CONGNO_Amounts CHECK (
        HocPhiTC >= 0 AND PhiBHYT >= 0 AND PhiBHTN >= 0
        AND TienMienGiam >= 0 AND KhauTruKyTruoc >= 0
        AND TongPhaiThu >= 0 AND DaThanhToan >= 0 AND ConNo >= 0
    ),
    CONSTRAINT CK_CONGNO_BHTN_Consistency CHECK (
        (CoDangKyBHTN = 0 AND PhiBHTN = 0) OR (CoDangKyBHTN = 1 AND PhiBHTN >= 0)
    ),
    CONSTRAINT CK_CONGNO_TrangThai CHECK (
        TrangThaiCongNo IN (N'Tạm tính', N'Chờ thanh toán', N'Thanh toán một phần', N'Đã thanh toán đủ', N'Có số dư chờ hoàn')
    )
);
GO

-- [29/37] Group 5: GIAO_DICH_VIETQR (2 FKs: #43, #44) - UNIQUE MaThamChieuQR + Filtered UNIQUE MaGDNganHang (BR-11)
CREATE TABLE dbo.GIAO_DICH_VIETQR (
    MaGiaoDichQR    BIGINT IDENTITY(1,1) NOT NULL,
    MaCongNo        BIGINT          NOT NULL,
    NguoiDoiSoat_KT VARCHAR(20)     NULL,
    MaThamChieuQR   VARCHAR(30)     NOT NULL,
    SoTien          DECIMAL(18,0)   NOT NULL,
    SoTienThucNhan  DECIMAL(18,0)   NULL,
    AnhBienLai      VARCHAR(255)    NULL,
    CreatedAt       DATETIME2(0)    NOT NULL CONSTRAINT DF_VIETQR_CreatedAt DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    ThoiGianDoiSoat DATETIME2(0)    NULL,
    MaGDNganHang    VARCHAR(50)     NULL,
    CoQuaHan24h     BIT             NOT NULL CONSTRAINT DF_VIETQR_QuaHan24h DEFAULT (0),
    LyDoTuChoi      NVARCHAR(300)   NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_VIETQR_TrangThai DEFAULT (N'Khởi tạo mã QR'),
    CONSTRAINT PK_GIAO_DICH_VIETQR PRIMARY KEY CLUSTERED (MaGiaoDichQR),
    CONSTRAINT UQ_GIAO_DICH_VIETQR_MaThamChieuQR UNIQUE (MaThamChieuQR),
    CONSTRAINT FK_GIAO_DICH_VIETQR_CONG_NO
        FOREIGN KEY (MaCongNo) REFERENCES dbo.CONG_NO_HOC_KY (MaCongNo),
    CONSTRAINT FK_GIAO_DICH_VIETQR_CBNV
        FOREIGN KEY (NguoiDoiSoat_KT) REFERENCES dbo.CAN_BO_NHAN_VIEN (MaCBNV),
    CONSTRAINT CK_VIETQR_SoTien CHECK (SoTien > 0 AND (SoTienThucNhan IS NULL OR SoTienThucNhan >= 0)),
    CONSTRAINT CK_VIETQR_TrangThai CHECK (
        TrangThai IN (N'Khởi tạo mã QR', N'Chờ đối soát', N'Đã xác nhận', N'Từ chối đối soát')
    )
);
GO

-- Filtered UNIQUE index for MaGDNganHang (BR-11: allows multiple NULLs while pending, blocks duplicate bank statement refs)
CREATE UNIQUE NONCLUSTERED INDEX UX_GIAO_DICH_VIETQR_MaGDNganHang
    ON dbo.GIAO_DICH_VIETQR (MaGDNganHang)
    WHERE MaGDNganHang IS NOT NULL;
GO

-- [30/37] Group 5: PHIEU_HOAN_PHI (3 FKs: #45, #46, #47)
CREATE TABLE dbo.PHIEU_HOAN_PHI (
    MaPhieuHoan     INT IDENTITY(1,1) NOT NULL,
    MaCongNo        BIGINT          NOT NULL,
    MaLHP_BiHuy     VARCHAR(20)     NOT NULL,
    NguoiXuLy_KT    VARCHAR(20)     NULL,
    SoTienHoan      DECIMAL(18,0)   NOT NULL,
    GhiChu          NVARCHAR(300)   NULL,
    NgayTao         DATETIME2(0)    NOT NULL CONSTRAINT DF_HOANPHI_NgayTao DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    NgayXuLy        DATETIME2(0)    NULL,
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_HOANPHI_TrangThai DEFAULT (N'Chờ KT xử lý'),
    CONSTRAINT PK_PHIEU_HOAN_PHI PRIMARY KEY CLUSTERED (MaPhieuHoan),
    CONSTRAINT FK_PHIEU_HOAN_PHI_CONG_NO
        FOREIGN KEY (MaCongNo) REFERENCES dbo.CONG_NO_HOC_KY (MaCongNo),
    CONSTRAINT FK_PHIEU_HOAN_PHI_LOP_HOC_PHAN
        FOREIGN KEY (MaLHP_BiHuy) REFERENCES dbo.LOP_HOC_PHAN (MaLHP),
    CONSTRAINT FK_PHIEU_HOAN_PHI_CBNV
        FOREIGN KEY (NguoiXuLy_KT) REFERENCES dbo.CAN_BO_NHAN_VIEN (MaCBNV),
    CONSTRAINT CK_HOANPHI_SoTien CHECK (SoTienHoan >= 0),
    CONSTRAINT CK_HOANPHI_TrangThai CHECK (
        TrangThai IN (N'Chờ KT xử lý', N'Chờ Kế toán xử lý', N'Đã khấu trừ kỳ sau', N'Đã chi hoàn tiền')
    )
);
GO

/*==============================================================================
  SECTION G: GROUP 6 (CTSV, DRL, Certificates, Thesis & Graduation - 7 tables)
==============================================================================*/

-- [31/37] Group 6: PHIEU_DIEM_REN_LUYEN (3 FKs: #48, #49, #50) - UNIQUE(MaSV, MaHocKy)
CREATE TABLE dbo.PHIEU_DIEM_REN_LUYEN (
    MaPhieuDRL      BIGINT IDENTITY(1,1) NOT NULL,
    MaSV            VARCHAR(20)     NOT NULL,
    MaHocKy         VARCHAR(10)     NOT NULL,
    MaCVHT          VARCHAR(20)     NULL,
    DiemSan         INT             NOT NULL CONSTRAINT DF_DRL_DiemSan DEFAULT (70),
    KqSHCD          BIT             NOT NULL CONSTRAINT DF_DRL_KqSHCD DEFAULT (1),
    KqKhamSK        BIT             NOT NULL CONSTRAINT DF_DRL_KqKhamSK DEFAULT (1),
    LoaiCuTru       NVARCHAR(50)    NULL,
    DiaChiCuTru     NVARCHAR(250)   NULL,
    TrangThaiCuTru  NVARCHAR(30)    NOT NULL CONSTRAINT DF_DRL_TTCuTru DEFAULT (N'Chưa khai báo'),
    AnhVNeID        VARCHAR(255)    NULL,
    DiemTruMuc2     INT             NOT NULL CONSTRAINT DF_DRL_TruM2 DEFAULT (0),
    DiemCongMuc3    INT             NOT NULL CONSTRAINT DF_DRL_CongM3 DEFAULT (0),
    ChiTietDiemJSON NVARCHAR(MAX)   NULL,           -- 5-criteria breakdown (M1..M5) for C1/C2/C3 (BM-CTSV-01)
    DiemCap1_SV     INT             NULL,
    DiemCap2_CVHT   INT             NULL,
    DiemCap3_CTSV   INT             NULL,
    XepLoaiDRL      NVARCHAR(30)    NULL,
    GhiChuCVHT      NVARCHAR(300)   NULL,
    TrangThaiDRL    NVARCHAR(30)    NOT NULL CONSTRAINT DF_DRL_TrangThai DEFAULT (N'Khởi tạo sàn 70đ'),
    MaSoBHXH        VARCHAR(30)     NULL,
    AnhTheBHYT      VARCHAR(255)    NULL,
    CoMienThuBHYT   BIT             NOT NULL CONSTRAINT DF_DRL_MienBHYT DEFAULT (0),
    TrangThaiBHYT   NVARCHAR(30)    NOT NULL CONSTRAINT DF_DRL_TTBHYT DEFAULT (N'Chưa kê khai'),
    CONSTRAINT PK_PHIEU_DIEM_REN_LUYEN PRIMARY KEY CLUSTERED (MaPhieuDRL),
    CONSTRAINT UQ_PHIEU_DRL_MaSV_MaHocKy UNIQUE (MaSV, MaHocKy),
    CONSTRAINT FK_PHIEU_DRL_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV),
    CONSTRAINT FK_PHIEU_DRL_NAM_HOC_HOC_KY
        FOREIGN KEY (MaHocKy) REFERENCES dbo.NAM_HOC_HOC_KY (MaHocKy),
    CONSTRAINT FK_PHIEU_DRL_GIANG_VIEN
        FOREIGN KEY (MaCVHT) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT CK_DRL_Scores CHECK (
        DiemSan BETWEEN 0 AND 100
        AND DiemTruMuc2 >= 0 AND DiemCongMuc3 BETWEEN 0 AND 20
        AND (DiemCap1_SV IS NULL OR DiemCap1_SV BETWEEN 0 AND 100)
        AND (DiemCap2_CVHT IS NULL OR DiemCap2_CVHT BETWEEN 0 AND 100)
        AND (DiemCap3_CTSV IS NULL OR DiemCap3_CTSV BETWEEN 0 AND 100)
    ),
    CONSTRAINT CK_DRL_TrangThai CHECK (
        TrangThaiDRL IN (N'Khởi tạo sàn 70đ', N'SV đang chấm', N'Sinh viên đang chấm', N'Chờ CVHT duyệt', N'Chờ CTSV chốt', N'Đã chốt cấp Trường')
    ),
    CONSTRAINT CK_DRL_TrangThaiBHYT CHECK (
        TrangThaiBHYT IN (N'Chưa kê khai', N'Chờ CTSV duyệt', N'Hợp lệ – Đã miễn thu', N'Từ chối')
    )
);
GO

-- [32/37] Group 6: HOAT_DONG_CTSV (1 FK: #51)
CREATE TABLE dbo.HOAT_DONG_CTSV (
    MaHoatDong      VARCHAR(20)     NOT NULL,
    MaHocKy         VARCHAR(10)     NOT NULL,
    TenHoatDong     NVARCHAR(200)   NOT NULL,
    NgayToChuc      DATE            NULL,
    DiemCongMuc3    INT             NOT NULL CONSTRAINT DF_HDCTSV_DiemM3 DEFAULT (3),
    SoNgayCTXH      DECIMAL(3,1)    NOT NULL CONSTRAINT DF_HDCTSV_NgayCTXH DEFAULT (1.0),
    TrangThai       NVARCHAR(30)    NOT NULL CONSTRAINT DF_HDCTSV_TrangThai DEFAULT (N'Đang áp dụng'),
    CONSTRAINT PK_HOAT_DONG_CTSV PRIMARY KEY CLUSTERED (MaHoatDong),
    CONSTRAINT FK_HOAT_DONG_CTSV_NAM_HOC_HOC_KY
        FOREIGN KEY (MaHocKy) REFERENCES dbo.NAM_HOC_HOC_KY (MaHocKy),
    CONSTRAINT CK_HDCTSV_Values CHECK (DiemCongMuc3 BETWEEN 0 AND 20 AND SoNgayCTXH >= 0.0),
    CONSTRAINT CK_HDCTSV_TrangThai CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);
GO

-- [33/37] Group 6: THAM_GIA_HOAT_DONG (2 FKs: #52, #53) - Composite PK(MaHoatDong, MaSV) (BR-19)
CREATE TABLE dbo.THAM_GIA_HOAT_DONG (
    MaHoatDong      VARCHAR(20)     NOT NULL,
    MaSV            VARCHAR(20)     NOT NULL,
    NgayGhiNhan     DATETIME2(0)    NOT NULL CONSTRAINT DF_TGHD_NgayGhiNhan DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    CONSTRAINT PK_THAM_GIA_HOAT_DONG PRIMARY KEY CLUSTERED (MaHoatDong, MaSV),
    CONSTRAINT FK_THAM_GIA_HOAT_DONG_HOAT_DONG
        FOREIGN KEY (MaHoatDong) REFERENCES dbo.HOAT_DONG_CTSV (MaHoatDong),
    CONSTRAINT FK_THAM_GIA_HOAT_DONG_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV)
);
GO

-- [34/37] Group 6: CHUNG_CHI_SINH_VIEN (3 FKs: #54, #55, #56)
CREATE TABLE dbo.CHUNG_CHI_SINH_VIEN (
    MaCC_SV         INT IDENTITY(1,1) NOT NULL,
    MaSV            VARCHAR(20)     NOT NULL,
    MaLoaiCC        VARCHAR(20)     NOT NULL,
    NguoiDuyet      VARCHAR(20)     NULL,
    SoHieuChungChi  VARCHAR(50)     NOT NULL,
    NgayCap         DATE            NOT NULL,
    KetQua_DiemSo   NVARCHAR(50)    NOT NULL,
    FileScan        VARCHAR(255)    NULL,
    LyDoTuChoi      NVARCHAR(300)   NULL,
    TrangThaiCC     NVARCHAR(30)    NOT NULL CONSTRAINT DF_CCSV_TrangThai DEFAULT (N'Chờ duyệt'),
    CONSTRAINT PK_CHUNG_CHI_SINH_VIEN PRIMARY KEY CLUSTERED (MaCC_SV),
    CONSTRAINT FK_CHUNG_CHI_SV_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV),
    CONSTRAINT FK_CHUNG_CHI_SV_DANH_MUC_CC
        FOREIGN KEY (MaLoaiCC) REFERENCES dbo.DANH_MUC_CHUNG_CHI (MaLoaiCC),
    CONSTRAINT FK_CHUNG_CHI_SV_CBNV
        FOREIGN KEY (NguoiDuyet) REFERENCES dbo.CAN_BO_NHAN_VIEN (MaCBNV),
    CONSTRAINT CK_CCSV_TrangThai CHECK (TrangThaiCC IN (N'Chờ duyệt', N'Hợp lệ', N'Đã cấp phát', N'Từ chối'))
);
GO

-- [35/37] Group 6: HO_SO_XET_TOT_NGHIEP (2 FKs: #57, #58) - Detached from NAM_HOC_HOC_KY (ERD v7.1)
CREATE TABLE dbo.HO_SO_XET_TOT_NGHIEP (
    MaHoSoTN                INT IDENTITY(1,1) NOT NULL,
    MaSV                    VARCHAR(20)     NOT NULL,
    MaToTrinh               INT             NULL,
    NamXetTN                INT             NOT NULL,
    MaDotXetTN              VARCHAR(20)     NOT NULL,
    NgayChayXet             DATETIME2(0)    NOT NULL CONSTRAINT DF_HSTN_NgayChay DEFAULT (DATEADD(HOUR, 7, SYSUTCDATETIME())),
    NguongApDungJSON        NVARCHAR(MAX)   NOT NULL,
    DatDK1_TinChi           BIT             NOT NULL CONSTRAINT DF_HSTN_DK1 DEFAULT (0),
    DatDK2_MonBatBuoc_CPA   BIT             NOT NULL CONSTRAINT DF_HSTN_DK2 DEFAULT (0),
    DatDK3_CTXH             BIT             NOT NULL CONSTRAINT DF_HSTN_DK3 DEFAULT (0),
    DatDK4_ChungChi         BIT             NOT NULL CONSTRAINT DF_HSTN_DK4 DEFAULT (0),
    KetQuaXet               NVARCHAR(30)    NOT NULL,
    LyDoChuaDat             NVARCHAR(300)   NULL,
    XepLoaiTN               NVARCHAR(30)    NULL,
    SoHieuVanBang           VARCHAR(50)     NULL,
    CONSTRAINT PK_HO_SO_XET_TOT_NGHIEP PRIMARY KEY CLUSTERED (MaHoSoTN),
    CONSTRAINT UQ_HO_SO_TN_MaSV_MaDot UNIQUE (MaSV, MaDotXetTN),
    CONSTRAINT FK_HO_SO_TN_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV),
    CONSTRAINT FK_HO_SO_TN_TO_TRINH
        FOREIGN KEY (MaToTrinh) REFERENCES dbo.TO_TRINH_PHE_DUYET (MaToTrinh),
    CONSTRAINT CK_HSTN_NamXetTN CHECK (NamXetTN BETWEEN 2000 AND 2100),
    CONSTRAINT CK_HSTN_KetQua CHECK (
        KetQuaXet IN (N'Đủ điều kiện', N'Chưa đủ điều kiện', N'Đủ ĐK – Trình TP.ĐT', N'Chưa đủ ĐK', N'Đã tốt nghiệp')
    )
);
GO

-- Filtered UNIQUE index for SoHieuVanBang when issued
CREATE UNIQUE NONCLUSTERED INDEX UX_HO_SO_XET_TOT_NGHIEP_SoHieuVanBang
    ON dbo.HO_SO_XET_TOT_NGHIEP (SoHieuVanBang)
    WHERE SoHieuVanBang IS NOT NULL;
GO

-- [36/37] Group 6: KHOA_LUAN_TOT_NGHIEP (0 FK) - Detached from NAM_HOC_HOC_KY; DotSo 1..12 (ERD v7.1)
CREATE TABLE dbo.KHOA_LUAN_TOT_NGHIEP (
    MaKhoaLuan      INT IDENTITY(1,1) NOT NULL,
    NamToChuc       INT             NOT NULL,
    DotSo           TINYINT         NOT NULL,
    NgayMoMacDinh   VARCHAR(5)      NOT NULL,       -- Default '05-01' (T5) & '11-01' (T11)
    DotMoKhoaLuan   NVARCHAR(100)   NOT NULL,
    NgayMoDKDeTai   DATE            NOT NULL,
    HanNopLV        DATE            NOT NULL,
    NgayBaoVeDuKien DATE            NOT NULL,
    TrangThaiDot    NVARCHAR(30)    NOT NULL CONSTRAINT DF_KLTN_TrangThai DEFAULT (N'Kế hoạch'),
    CONSTRAINT PK_KHOA_LUAN_TOT_NGHIEP PRIMARY KEY CLUSTERED (MaKhoaLuan),
    CONSTRAINT UQ_KHOA_LUAN_Nam_DotSo UNIQUE (NamToChuc, DotSo),
    CONSTRAINT CK_KLTN_NamToChuc CHECK (NamToChuc BETWEEN 2000 AND 2100),
    CONSTRAINT CK_KLTN_DotSo CHECK (DotSo BETWEEN 1 AND 12),
    CONSTRAINT CK_KLTN_NgayMoMacDinh CHECK (NgayMoMacDinh LIKE '[0-1][0-9]-[0-3][0-9]'),
    CONSTRAINT CK_KLTN_Dates CHECK (HanNopLV >= NgayMoDKDeTai AND NgayBaoVeDuKien >= HanNopLV),
    CONSTRAINT CK_KLTN_TrangThai CHECK (TrangThaiDot IN (N'Kế hoạch', N'Đang mở', N'Đã khóa đăng ký', N'Đã hoàn tất'))
);
GO

-- [37/37] Group 6: DANG_KY_KHOA_LUAN (4 FKs: #59, #60, #61, #62; MaGVPhanBien validated + SoD via Trigger in 03)
CREATE TABLE dbo.DANG_KY_KHOA_LUAN (
    MaKhoaLuan          INT             NOT NULL,
    MaSV                VARCHAR(20)     NOT NULL,
    MaDK_KQHT           BIGINT          NULL,       -- Optional 1:0..1 link (filtered UNIQUE below)
    MaGVHuongDan        VARCHAR(20)     NOT NULL,
    MaGVPhanBien        VARCHAR(20)     NULL,
    TenDeTai            NVARCHAR(300)   NOT NULL,
    ThongTinHoiDong     NVARCHAR(500)   NULL,
    NhanXetTienDo       NVARCHAR(500)   NULL,
    CoChoPhepBaoVe      BIT             NULL,       -- NULL: pending, 1: approved, 0: denied -> 0.0 / F
    DiemGVHuongDan      DECIMAL(4,2)    NULL,
    DiemGVPhanBien      DECIMAL(4,2)    NULL,
    DiemHoiDongBV       DECIMAL(4,2)    NULL,
    DiemTongKetKL       DECIMAL(3,1)    NULL,
    DiemChu             VARCHAR(2)      NULL,
    DiemHe4             DECIMAL(3,1)    NULL,
    TrangThaiKhoaLuan   NVARCHAR(30)    NOT NULL CONSTRAINT DF_DKKL_TrangThai DEFAULT (N'Đã giao đề tài'),
    CONSTRAINT PK_DANG_KY_KHOA_LUAN PRIMARY KEY CLUSTERED (MaKhoaLuan, MaSV),
    CONSTRAINT FK_DANG_KY_KL_KHOA_LUAN
        FOREIGN KEY (MaKhoaLuan) REFERENCES dbo.KHOA_LUAN_TOT_NGHIEP (MaKhoaLuan),
    CONSTRAINT FK_DANG_KY_KL_SINH_VIEN
        FOREIGN KEY (MaSV) REFERENCES dbo.SINH_VIEN (MaSV),
    CONSTRAINT FK_DANG_KY_KL_DKKQHT
        FOREIGN KEY (MaDK_KQHT) REFERENCES dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaDK_KQHT),
    CONSTRAINT FK_DANG_KY_KL_GIANG_VIEN
        FOREIGN KEY (MaGVHuongDan) REFERENCES dbo.GIANG_VIEN (MaGV),
    CONSTRAINT CK_DKKL_SoD_GVPB CHECK (MaGVPhanBien IS NULL OR MaGVPhanBien <> MaGVHuongDan),
    CONSTRAINT CK_DKKL_Scores CHECK (
        (DiemGVHuongDan IS NULL OR DiemGVHuongDan BETWEEN 0.00 AND 10.00)
        AND (DiemGVPhanBien IS NULL OR DiemGVPhanBien BETWEEN 0.00 AND 10.00)
        AND (DiemHoiDongBV IS NULL OR DiemHoiDongBV BETWEEN 0.00 AND 10.00)
        AND (DiemTongKetKL IS NULL OR DiemTongKetKL BETWEEN 0.0 AND 10.0)
        AND (DiemChu IS NULL OR DiemChu IN ('A', 'B', 'C', 'D', 'F'))
        AND (DiemHe4 IS NULL OR DiemHe4 IN (0.0, 1.0, 2.0, 3.0, 4.0))
    ),
    CONSTRAINT CK_DKKL_TrangThai CHECK (
        TrangThaiKhoaLuan IN (N'Đã giao đề tài', N'Đủ ĐK bảo vệ', N'Đủ điều kiện bảo vệ', N'Không được bảo vệ', N'Đã khóa điểm bảo vệ')
    )
);
GO

-- Filtered UNIQUE index for DANG_KY_KHOA_LUAN.MaDK_KQHT (1:0..1 when linked, allows multiple NULLs)
CREATE UNIQUE NONCLUSTERED INDEX UX_DANG_KY_KHOA_LUAN_MaDK_KQHT
    ON dbo.DANG_KY_KHOA_LUAN (MaDK_KQHT)
    WHERE MaDK_KQHT IS NOT NULL;
GO

/*==============================================================================
  SECTION H: NON-CLUSTERED PERFORMANCE INDEXES (2,000 - 3,000 CCU PEAK LOAD)
==============================================================================*/
PRINT N'[02] Creating Non-Clustered Indexes for peak load (DKHP, Finance/VietQR, Transcript, Audit)...';
GO

-- 1. DKHP & Timetable Conflict Checks (BR-05, BR-06, BR-07)
CREATE NONCLUSTERED INDEX IX_LOP_HOC_PHAN_HocKy_TrangThai
    ON dbo.LOP_HOC_PHAN (MaHocKy, TrangThaiLHP)
    INCLUDE (MaMonHoc, MaGV, MaPhong, Thu_TietBD_SoTiet, TuanHoc, SiSoHienTai, SiSoToiDa, RowVersion);

CREATE NONCLUSTERED INDEX IX_LOP_HOC_PHAN_Phong_HocKy
    ON dbo.LOP_HOC_PHAN (MaPhong, MaHocKy, TrangThaiLHP)
    INCLUDE (Thu_TietBD_SoTiet, TuanHoc);

CREATE NONCLUSTERED INDEX IX_LOP_HOC_PHAN_GV_HocKy
    ON dbo.LOP_HOC_PHAN (MaGV, MaHocKy, TrangThaiLHP)
    INCLUDE (MaMonHoc, MaPhong, Thu_TietBD_SoTiet, TuanHoc)
    WHERE MaGV IS NOT NULL;

CREATE NONCLUSTERED INDEX IX_PHIEU_DAY_BU_Phong_Ngay
    ON dbo.PHIEU_DAY_BU (MaPhongBu, NgayDayBu, TrangThai)
    INCLUDE (MaLHP, MaGV, TietBD_SoTiet);

-- 2. Course Registrations, Transcript & CPA Recalculation (BR-05, BR-14, BR-16)
CREATE NONCLUSTERED INDEX IX_DKKQHT_LHP_TrangThai
    ON dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaLHP, TrangThaiDK)
    INCLUDE (MaSV, CoCamThi, CoCamKetHocPhi, DiemQT, DiemGK, DiemCK, DiemTK_He10, CoKhoaDiem);

CREATE NONCLUSTERED INDEX IX_DKKQHT_SV_KhoaDiem
    ON dbo.DANG_KY_VA_KET_QUA_HOC_TAP (MaSV, CoKhoaDiem, TrangThaiDK)
    INCLUDE (MaLHP, CoPhanLoai, DiemTK_He10, DiemChu, DiemHe4, NgayCongBo);

CREATE NONCLUSTERED INDEX IX_BUOI_DIEM_DANH_MaDKKQHT
    ON dbo.BUOI_DIEM_DANH (MaDK_KQHT)
    INCLUDE (BuoiSo, NgayHoc, SoTietBuoi, TrangThaiChuyenCan, CoKhoaDiemDanhCuoi);

-- 3. Finance, Debt Overdue Lock (00:00 Job) & VietQR 24h Working-Hours Queue (BR-11, BR-23)
CREATE NONCLUSTERED INDEX IX_CONG_NO_HocKy_TrangThai
    ON dbo.CONG_NO_HOC_KY (MaHocKy, TrangThaiCongNo)
    INCLUDE (MaSV, TongPhaiThu, DaThanhToan, ConNo, CoDangKyBHTN);

CREATE NONCLUSTERED INDEX IX_VIETQR_TrangThai_CreatedAt
    ON dbo.GIAO_DICH_VIETQR (TrangThai, CreatedAt ASC)
    INCLUDE (MaCongNo, MaThamChieuQR, SoTien, CoQuaHan24h);

CREATE NONCLUSTERED INDEX IX_VIETQR_CongNo_TrangThai
    ON dbo.GIAO_DICH_VIETQR (MaCongNo, TrangThai)
    INCLUDE (MaThamChieuQR, SoTien, CreatedAt, MaGDNganHang);

CREATE NONCLUSTERED INDEX IX_PHIEU_HOAN_PHI_TrangThai
    ON dbo.PHIEU_HOAN_PHI (TrangThai, MaCongNo)
    INCLUDE (MaLHP_BiHuy, SoTienHoan);

-- 4. Exams, Blind Grading & Approvals (BR-13, BR-15)
CREATE NONCLUSTERED INDEX IX_TUI_BAI_THI_GVCham_TrangThai
    ON dbo.TUI_BAI_THI (MaGVCham, TrangThaiTui)
    INCLUDE (MaLHP, MaPhongThi, NgayThi, CaThi)
    WHERE MaGVCham IS NOT NULL;

CREATE NONCLUSTERED INDEX IX_BAI_THI_PHACH_Tui
    ON dbo.BAI_THI_PHACH (MaTuiBaiThi)
    INCLUDE (SoPhachAnDanh, DiemThiPhach, CoVangThi, GhiChuBaiThi);

CREATE NONCLUSTERED INDEX IX_TO_TRINH_TrangThai_Loai
    ON dbo.TO_TRINH_PHE_DUYET (TrangThai, LoaiToTrinh)
    INCLUDE (NguoiLap, NguoiDuyet_TPDT, NguoiDuyet_BGH, MaThamChieu, NgayLap);

-- 5. Profiles, CTSV, DRL, Certificates, Thesis, Graduation & Notifications
CREATE NONCLUSTERED INDEX IX_SINH_VIEN_LopHC_TrangThai
    ON dbo.SINH_VIEN (MaLopHC, TrangThaiHocVu)
    INCLUDE (MaCTK, HoTen, TinChiTichLuy, CPA_ToanKhoa, TongNgayCTXH, CoDatTienTN);

CREATE NONCLUSTERED INDEX IX_SINH_VIEN_CTK
    ON dbo.SINH_VIEN (MaCTK)
    INCLUDE (TrangThaiHocVu, CoDatTienTN);

CREATE NONCLUSTERED INDEX IX_PHIEU_DRL_HocKy_CVHT_TrangThai
    ON dbo.PHIEU_DIEM_REN_LUYEN (MaHocKy, MaCVHT, TrangThaiDRL)
    INCLUDE (MaSV, DiemCap1_SV, DiemCap2_CVHT, DiemCap3_CTSV, TrangThaiBHYT);

CREATE NONCLUSTERED INDEX IX_CHUNG_CHI_SV_SV_TrangThai
    ON dbo.CHUNG_CHI_SINH_VIEN (MaSV, TrangThaiCC)
    INCLUDE (MaLoaiCC, SoHieuChungChi, NgayCap);

CREATE NONCLUSTERED INDEX IX_DANG_KY_KL_GVHD
    ON dbo.DANG_KY_KHOA_LUAN (MaGVHuongDan, MaKhoaLuan)
    INCLUDE (MaSV, CoChoPhepBaoVe, TrangThaiKhoaLuan);

CREATE NONCLUSTERED INDEX IX_HO_SO_TN_Dot_KetQua
    ON dbo.HO_SO_XET_TOT_NGHIEP (MaDotXetTN, KetQuaXet)
    INCLUDE (MaSV, DatDK1_TinChi, DatDK2_MonBatBuoc_CPA, DatDK3_CTXH, DatDK4_ChungChi);

CREATE NONCLUSTERED INDEX IX_THONG_BAO_Cap_TrangThai_NgayDang
    ON dbo.THONG_BAO (CapThongBao, TrangThai, CoGhimTin DESC, NgayDang DESC)
    INCLUDE (MaKhoa, TieuDe, FilePDF_GUID);

-- 6. Audit Log & RBAC Auth Lookup (NFR-06, SSD-01)
CREATE NONCLUSTERED INDEX IX_AUDIT_LOG_ThoiGian_Bang
    ON dbo.AUDIT_LOG (ThoiGian DESC, TenBang)
    INCLUDE (NguoiThucHien, NguoiPheDuyet, LoaiNghiepVu, MaBanGhi);

CREATE NONCLUSTERED INDEX IX_AUDIT_LOG_NguoiThucHien
    ON dbo.AUDIT_LOG (NguoiThucHien, ThoiGian DESC);

CREATE NONCLUSTERED INDEX IX_TAI_KHOAN_KhoaCongHP
    ON dbo.TAI_KHOAN (CoKhoaCongHocPhi, TrangThaiTK)
    WHERE CoKhoaCongHocPhi = 1;
GO

PRINT N'[02] Completed 02_ddl_37tables_62fks.sql successfully (37 tables, 62 FKs, performance indexes).';
GO
