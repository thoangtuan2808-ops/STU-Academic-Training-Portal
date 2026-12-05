/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - PHASE 1: TRIGGERS & DATABASE SECURITY
  File:        database/03_triggers_and_security.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  References:  FRS v1.2 Final (VAL-17, ERR-VAL-002, BR-15, BR-22, NFR-06)
  Contents:
    1. TRG_SINHVIEN_ValidateMaSV_Insert (AFTER INSERT ONLY - VAL-17):
       Validates LEFT(MaSV, 5) = NGANH.KyHieuBacHe + KHOA.MaSoKhoa + RIGHT(LOP_HANH_CHINH.NienKhoa, 2).
       Deliberately NOT applied to UPDATE so students keep their original MaSV
       when transferring classes/majors or returning from academic leave (Bao luu).
    2. TRG_AUDIT_LOG_Immutable (AFTER UPDATE, DELETE - NFR-06):
       Strictly forbids any UPDATE or DELETE on dbo.AUDIT_LOG (Append-only).
    3. Referential integrity triggers for the 4 nullable secondary role-playing
       columns (keeping physical sys.foreign_keys = 62 matching ERD v7.1):
       - TRG_AUDIT_LOG_ValidateApprover        (AUDIT_LOG.NguoiPheDuyet -> TAI_KHOAN)
       - TRG_TOTRINH_ValidateApprovers         (TO_TRINH_PHE_DUYET.NguoiDuyet_TPDT/BGH -> TAI_KHOAN)
       - TRG_DANG_KY_KHOA_LUAN_ValidateGVPB    (DANG_KY_KHOA_LUAN.MaGVPhanBien -> GIANG_VIEN)
    4. Application SQL Login & DB User [stu_api_user]:
       Grants SELECT, INSERT, UPDATE on dbo; DENY DELETE on all tables (BR-22)
       and DENY UPDATE, DELETE on dbo.AUDIT_LOG (NFR-06).
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

/*==============================================================================
  1. TRIGGER VAL-17: VALIDATE SINH_VIEN.MaSV ON INSERT ONLY
==============================================================================*/
PRINT N'[03] Creating AFTER INSERT Trigger TRG_SINHVIEN_ValidateMaSV_Insert (VAL-17)...';
GO

CREATE OR ALTER TRIGGER dbo.TRG_SINHVIEN_ValidateMaSV_Insert
ON dbo.SINH_VIEN
AFTER INSERT
AS
BEGIN
    SET NOCOUNT ON;

    IF NOT EXISTS (SELECT 1 FROM inserted)
        RETURN;

    DECLARE @BadMaSV    VARCHAR(20);
    DECLARE @BadMaLopHC VARCHAR(15);
    DECLARE @Expected   VARCHAR(10);

    SELECT TOP (1)
        @BadMaSV    = i.MaSV,
        @BadMaLopHC = i.MaLopHC,
        @Expected   = (n.KyHieuBacHe + k.MaSoKhoa + RIGHT(lhc.NienKhoa, 2))
    FROM inserted AS i
    INNER JOIN dbo.LOP_HANH_CHINH AS lhc ON lhc.MaLopHC = i.MaLopHC
    INNER JOIN dbo.NGANH          AS n   ON n.MaNganh   = lhc.MaNganh
    INNER JOIN dbo.KHOA           AS k   ON k.MaKhoa    = n.MaKhoa
    WHERE LEFT(i.MaSV, 5) <> (n.KyHieuBacHe + k.MaSoKhoa + RIGHT(lhc.NienKhoa, 2));

    IF @BadMaSV IS NOT NULL
    BEGIN
        DECLARE @ErrMsg NVARCHAR(400) =
            N'[ERR-VAL-002] Mã sinh viên ' + @BadMaSV
            + N' không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp hành chính ' + @BadMaLopHC
            + N' (tiền tố yêu cầu: ' + @Expected + N').';

        IF @@TRANCOUNT > 0
            ROLLBACK TRANSACTION;

        THROW 50017, @ErrMsg, 1;
    END
END;
GO

/*==============================================================================
  2. TRIGGER NFR-06: AUDIT_LOG IMMUTABLE (APPEND-ONLY)
==============================================================================*/
PRINT N'[03] Creating AFTER UPDATE, DELETE Trigger TRG_AUDIT_LOG_Immutable (NFR-06)...';
GO

CREATE OR ALTER TRIGGER dbo.TRG_AUDIT_LOG_Immutable
ON dbo.AUDIT_LOG
AFTER UPDATE, DELETE
AS
BEGIN
    SET NOCOUNT ON;

    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;

    THROW 50022, N'[ERR-DATA-002] Bảng AUDIT_LOG là nhật ký kiểm toán bất biến (Append-only). Nghiêm cấm thao tác UPDATE hoặc DELETE.', 1;
END;
GO

/*==============================================================================
  3. REFERENTIAL INTEGRITY TRIGGERS FOR 4 NULLABLE ROLE-PLAYING COLUMNS
     (Maintains 100% RI while preserving exact 62 physical FKs per ERD v7.1)
==============================================================================*/
PRINT N'[03] Creating secondary referential integrity triggers (AUDIT_LOG, TO_TRINH_PHE_DUYET, DANG_KY_KHOA_LUAN)...';
GO

CREATE OR ALTER TRIGGER dbo.TRG_AUDIT_LOG_ValidateApprover
ON dbo.AUDIT_LOG
AFTER INSERT
AS
BEGIN
    SET NOCOUNT ON;

    IF EXISTS (
        SELECT 1
        FROM inserted AS i
        WHERE i.NguoiPheDuyet IS NOT NULL
          AND NOT EXISTS (
              SELECT 1
              FROM dbo.TAI_KHOAN AS tk
              WHERE tk.MaTaiKhoan = i.NguoiPheDuyet
          )
    )
    BEGIN
        IF @@TRANCOUNT > 0
            ROLLBACK TRANSACTION;

        THROW 50023, N'[ERR-DATA-001] NguoiPheDuyet trong AUDIT_LOG không tồn tại trong bảng TAI_KHOAN.', 1;
    END
END;
GO

CREATE OR ALTER TRIGGER dbo.TRG_TOTRINH_ValidateApprovers
ON dbo.TO_TRINH_PHE_DUYET
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    IF EXISTS (
        SELECT 1
        FROM inserted AS i
        WHERE (i.NguoiDuyet_TPDT IS NOT NULL
               AND NOT EXISTS (SELECT 1 FROM dbo.TAI_KHOAN AS tk WHERE tk.MaTaiKhoan = i.NguoiDuyet_TPDT))
           OR (i.NguoiDuyet_BGH IS NOT NULL
               AND NOT EXISTS (SELECT 1 FROM dbo.TAI_KHOAN AS tk WHERE tk.MaTaiKhoan = i.NguoiDuyet_BGH))
    )
    BEGIN
        IF @@TRANCOUNT > 0
            ROLLBACK TRANSACTION;

        THROW 50024, N'[ERR-DATA-001] Tài khoản người phê duyệt (TP.ĐT hoặc BGH) trong TO_TRINH_PHE_DUYET không tồn tại trong TAI_KHOAN.', 1;
    END
END;
GO

CREATE OR ALTER TRIGGER dbo.TRG_DANG_KY_KHOA_LUAN_ValidateGVPB
ON dbo.DANG_KY_KHOA_LUAN
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    IF EXISTS (
        SELECT 1
        FROM inserted AS i
        WHERE i.MaGVPhanBien IS NOT NULL
          AND NOT EXISTS (
              SELECT 1
              FROM dbo.GIANG_VIEN AS gv
              WHERE gv.MaGV = i.MaGVPhanBien
          )
    )
    BEGIN
        IF @@TRANCOUNT > 0
            ROLLBACK TRANSACTION;

        THROW 50025, N'[ERR-DATA-001] MaGVPhanBien trong DANG_KY_KHOA_LUAN không tồn tại trong bảng GIANG_VIEN.', 1;
    END
END;
GO

/*==============================================================================
  4. APPLICATION SQL LOGIN & LEAST-PRIVILEGE DATABASE USER (BR-22 & NFR-06)
     NOTE: Replace sample password via environment / vault before Production!
==============================================================================*/
PRINT N'[03] Configuring least-privilege SQL Login & DB User [stu_api_user] (BR-22)...';
GO

USE master;
GO

IF SUSER_ID(N'stu_api_user') IS NULL
BEGIN
    CREATE LOGIN [stu_api_user]
        WITH PASSWORD = N'StuApi@2026#ChangeMe!',
             DEFAULT_DATABASE = [STU_AcademicPortalDB],
             CHECK_POLICY = ON,
             CHECK_EXPIRATION = OFF;
END
GO

USE [STU_AcademicPortalDB];
GO

IF DATABASE_PRINCIPAL_ID(N'stu_api_user') IS NULL
BEGIN
    CREATE USER [stu_api_user] FOR LOGIN [stu_api_user] WITH DEFAULT_SCHEMA = [dbo];
END
ELSE
BEGIN
    ALTER USER [stu_api_user] WITH LOGIN = [stu_api_user], DEFAULT_SCHEMA = [dbo];
END
GO

-- Grant only DML needed by Java Core API (SELECT, INSERT, UPDATE)
GRANT SELECT, INSERT, UPDATE ON SCHEMA::[dbo] TO [stu_api_user];
GO

-- BR-22: Explicitly DENY physical DELETE across every business & master table
DENY DELETE ON SCHEMA::[dbo] TO [stu_api_user];
GO

-- NFR-06: AUDIT_LOG is strictly Append-only (SELECT & INSERT only; DENY UPDATE & DELETE)
DENY UPDATE, DELETE ON OBJECT::dbo.AUDIT_LOG TO [stu_api_user];
GO

-- Defense-in-depth: prevent schema/trigger tampering by application account
-- NOTE: Do NOT use DENY CONTROL on SCHEMA::[dbo] in SQL Server because CONTROL implies SELECT/INSERT/UPDATE
-- and DENY CONTROL cascades down to block all DML! DENY ALTER + TAKE OWNERSHIP blocks DDL/tampering safely.
REVOKE CONTROL ON SCHEMA::[dbo] FROM [stu_api_user];
DENY ALTER, TAKE OWNERSHIP ON SCHEMA::[dbo] TO [stu_api_user];
GO

PRINT N'[03] Completed 03_triggers_and_security.sql successfully.';
GO
