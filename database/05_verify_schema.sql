/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - PHASE 1: SCHEMA & RUNTIME VERIFICATION
  File:        database/05_verify_schema.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  Checks:
    1. Collation = Vietnamese_CI_AS, RCSI = 1, Snapshot Isolation = 1
    2. User table count = 37
    3. Foreign key count = 62 (62 unique ERD v7.1 relationships)
    4. VAI_TRO count = 10, QUYEN_HAN count = 68 (100% mapped in VAI_TRO_QUYEN_HAN)
    5. Key constraints: RowVersion, Filtered UNIQUE indexes, detached KLTN/TN,
       16 required demo accounts with $2a$10$ BCrypt & GV0142 dual-role
    6. Trigger VAL-17 live tests:
       - INSERT wrong prefix (DH72399999 into D23_TH03) -> MUST FAIL (50017)
       - INSERT wrong syntax (1234567890)               -> MUST FAIL (547 CHECK)
       - UPDATE MaLopHC on existing student             -> MUST SUCCEED (rolled back)
    7. Trigger TRG_AUDIT_LOG_Immutable live tests (UPDATE & DELETE -> MUST FAIL)
    8. BR-22 security test as [stu_api_user] (DENY DELETE & AUDIT_LOG UPDATE)
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

DECLARE @Results TABLE (
    CheckNo     INT IDENTITY(1,1) NOT NULL,
    CheckName   NVARCHAR(120)     NOT NULL,
    Expected    NVARCHAR(80)      NOT NULL,
    Actual      NVARCHAR(200)     NOT NULL,
    Status      VARCHAR(10)       NOT NULL
);

/*------------------------------------------------------------------------------
  1. DATABASE COLLATION & RCSI / SNAPSHOT ISOLATION (NFR-04)
------------------------------------------------------------------------------*/
DECLARE @Collation NVARCHAR(128), @RCSI BIT, @SnapState TINYINT;
SELECT
    @Collation = collation_name,
    @RCSI      = is_read_committed_snapshot_on,
    @SnapState = snapshot_isolation_state
FROM sys.databases
WHERE name = N'STU_AcademicPortalDB';

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES
(N'Database Collation',               N'Vietnamese_CI_AS', ISNULL(@Collation, N'NULL'), CASE WHEN @Collation = N'Vietnamese_CI_AS' THEN 'PASS' ELSE 'FAIL' END),
(N'READ_COMMITTED_SNAPSHOT (RCSI)',   N'1',                CAST(@RCSI AS NVARCHAR(10)), CASE WHEN @RCSI = 1 THEN 'PASS' ELSE 'FAIL' END),
(N'ALLOW_SNAPSHOT_ISOLATION',         N'1 (ON)',           CAST(@SnapState AS NVARCHAR(10)), CASE WHEN @SnapState = 1 THEN 'PASS' ELSE 'FAIL' END);

/*------------------------------------------------------------------------------
  2. TABLE COUNT (= 37) & FOREIGN KEY COUNT (= 62)
------------------------------------------------------------------------------*/
DECLARE @TableCount INT = (
    SELECT COUNT(*)
    FROM sys.tables
    WHERE schema_id = SCHEMA_ID(N'dbo') AND is_ms_shipped = 0
);

DECLARE @FkCount INT = (
    SELECT COUNT(*)
    FROM sys.foreign_keys
    WHERE schema_id = SCHEMA_ID(N'dbo')
);

DECLARE @DistinctFkPairs INT = (
    SELECT COUNT(*)
    FROM (
        SELECT DISTINCT parent_object_id, referenced_object_id
        FROM sys.foreign_keys
        WHERE schema_id = SCHEMA_ID(N'dbo')
    ) AS p
);

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES
(N'Total Tables (ERD v7.1 3NF)',      N'37', CAST(@TableCount AS NVARCHAR(20)),      CASE WHEN @TableCount = 37 THEN 'PASS' ELSE 'FAIL' END),
(N'Total Foreign Keys (ERD v7.1)',    N'62', CAST(@FkCount AS NVARCHAR(20)),         CASE WHEN @FkCount = 62 THEN 'PASS' ELSE 'FAIL' END),
(N'Distinct Parent->Child FK Pairs',  N'62', CAST(@DistinctFkPairs AS NVARCHAR(20)), CASE WHEN @DistinctFkPairs = 62 THEN 'PASS' ELSE 'FAIL' END);

/*------------------------------------------------------------------------------
  3. RBAC COUNTS (10 ROLES, 68 PERMISSIONS, 0 UNMAPPED) & DEMO ACCOUNTS
------------------------------------------------------------------------------*/
DECLARE @RoleCount INT = (SELECT COUNT(*) FROM dbo.VAI_TRO);
DECLARE @PermCount INT = (SELECT COUNT(*) FROM dbo.QUYEN_HAN);
DECLARE @UnmappedPermCount INT = (
    SELECT COUNT(*)
    FROM dbo.QUYEN_HAN AS q
    WHERE NOT EXISTS (SELECT 1 FROM dbo.VAI_TRO_QUYEN_HAN AS vrq WHERE vrq.MaQuyen = q.MaQuyen)
);

DECLARE @RequiredAccountsFound INT = (
    SELECT COUNT(*)
    FROM dbo.TAI_KHOAN
    WHERE MaTaiKhoan IN (
        'DH52302228','DH52301845','DH52200912','DH52500412','DH52600088',
        'GV0142','GV0089','GV0215','GV0310',
        'CV_MINHNV','TP_HAINQ','KT_HUONGTT','CTSV_LANNT','GVK_CNTT','BGH_HIEUTRUONG','IT_ADMIN'
    )
    AND LEFT(MatKhauHash, 7) = '$2a$10$'
    AND LEN(MatKhauHash) = 60
);

DECLARE @Gv0142Roles INT = (
    SELECT COUNT(*)
    FROM dbo.TAI_KHOAN_VAI_TRO
    WHERE MaTaiKhoan = 'GV0142'
      AND MaRole IN ('ROLE_GIANGVIEN', 'ROLE_CVHT')
      AND TrangThai = N'Đang áp dụng'
);

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES
(N'RBAC VAI_TRO Count',                     N'10',    CAST(@RoleCount AS NVARCHAR(20)),           CASE WHEN @RoleCount = 10 THEN 'PASS' ELSE 'FAIL' END),
(N'RBAC QUYEN_HAN Count (FRS Table 1.5)',   N'68',    CAST(@PermCount AS NVARCHAR(20)),           CASE WHEN @PermCount = 68 THEN 'PASS' ELSE 'FAIL' END),
(N'Unmapped QUYEN_HAN in VAI_TRO_QUYEN_HAN',N'0',     CAST(@UnmappedPermCount AS NVARCHAR(20)),   CASE WHEN @UnmappedPermCount = 0 THEN 'PASS' ELSE 'FAIL' END),
(N'16 Required Demo Accounts ($2a$10$)',    N'16',    CAST(@RequiredAccountsFound AS NVARCHAR(20)), CASE WHEN @RequiredAccountsFound = 16 THEN 'PASS' ELSE 'FAIL' END),
(N'GV0142 Dual-Role (GIANGVIEN + CVHT)',    N'2',     CAST(@Gv0142Roles AS NVARCHAR(20)),         CASE WHEN @Gv0142Roles = 2 THEN 'PASS' ELSE 'FAIL' END);

/*------------------------------------------------------------------------------
  4. KEY ERD v7.1 STRUCTURAL CHECKS
------------------------------------------------------------------------------*/
DECLARE @HasRowVersion INT = (
    SELECT COUNT(*)
    FROM sys.columns AS c
    INNER JOIN sys.types AS t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.LOP_HOC_PHAN')
      AND c.name = N'RowVersion'
      AND t.name = N'timestamp'
);

DECLARE @HasVietQrFilteredUQ INT = (
    SELECT COUNT(*)
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.GIAO_DICH_VIETQR')
      AND name = N'UX_GIAO_DICH_VIETQR_MaGDNganHang'
      AND is_unique = 1
      AND has_filter = 1
);

DECLARE @HasDkklFilteredUQ INT = (
    SELECT COUNT(*)
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.DANG_KY_KHOA_LUAN')
      AND name = N'UX_DANG_KY_KHOA_LUAN_MaDK_KQHT'
      AND is_unique = 1
      AND has_filter = 1
);

DECLARE @DetachedFromSemester INT = (
    SELECT COUNT(*)
    FROM sys.foreign_keys
    WHERE parent_object_id IN (OBJECT_ID(N'dbo.KHOA_LUAN_TOT_NGHIEP'), OBJECT_ID(N'dbo.HO_SO_XET_TOT_NGHIEP'))
      AND referenced_object_id = OBJECT_ID(N'dbo.NAM_HOC_HOC_KY')
);

DECLARE @HasCkMaSV INT = (
    SELECT COUNT(*)
    FROM sys.check_constraints
    WHERE parent_object_id = OBJECT_ID(N'dbo.SINH_VIEN')
      AND name = N'CK_SINHVIEN_MaSV_Format'
);

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES
(N'LOP_HOC_PHAN.RowVersion (ROWVERSION)',         N'1', CAST(@HasRowVersion AS NVARCHAR(10)),       CASE WHEN @HasRowVersion = 1 THEN 'PASS' ELSE 'FAIL' END),
(N'Filtered UNIQUE GIAO_DICH_VIETQR.MaGDNganHang',N'1', CAST(@HasVietQrFilteredUQ AS NVARCHAR(10)), CASE WHEN @HasVietQrFilteredUQ = 1 THEN 'PASS' ELSE 'FAIL' END),
(N'Filtered UNIQUE DANG_KY_KHOA_LUAN.MaDK_KQHT',  N'1', CAST(@HasDkklFilteredUQ AS NVARCHAR(10)),   CASE WHEN @HasDkklFilteredUQ = 1 THEN 'PASS' ELSE 'FAIL' END),
(N'KLTN & HO_SO_TN detached from NAM_HOC_HOC_KY', N'0', CAST(@DetachedFromSemester AS NVARCHAR(10)),CASE WHEN @DetachedFromSemester = 0 THEN 'PASS' ELSE 'FAIL' END),
(N'CHECK CK_SINHVIEN_MaSV_Format exists',         N'1', CAST(@HasCkMaSV AS NVARCHAR(10)),           CASE WHEN @HasCkMaSV = 1 THEN 'PASS' ELSE 'FAIL' END);

/*------------------------------------------------------------------------------
  5. LIVE TEST: TRIGGER VAL-17 (INSERT INVALID MUST FAIL; UPDATE MaLopHC MUST PASS)
------------------------------------------------------------------------------*/
-- 5A. INSERT invalid faculty digit (DH72399999 into D23_TH03 where CNTT MaSoKhoa='5') -> MUST FAIL (50017)
DECLARE @Val17InsertErr INT = 0, @Val17InsertMsg NVARCHAR(400) = N'';
INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, TrangThaiTK)
VALUES ('DH72399999', NULL, 'test.val17.bad@stu.edu.vn', 0, N'Đã vô hiệu hóa');

BEGIN TRY
    INSERT INTO dbo.SINH_VIEN (MaSV, MaLopHC, MaCTK, HoTen, NgaySinh, SoCCCD, EmailTruong)
    VALUES ('DH72399999', 'D23_TH03', 'CTK_CNTT_K23', N'Test Sai Mã Khoa', '2005-01-01', '079205999991', 'test.val17.bad@stu.edu.vn');
END TRY
BEGIN CATCH
    SET @Val17InsertErr = ERROR_NUMBER();
    SET @Val17InsertMsg = ERROR_MESSAGE();
END CATCH;

-- Clean up temporary test account (and any accidental row if trigger failed)
DELETE FROM dbo.SINH_VIEN WHERE MaSV = 'DH72399999';
DELETE FROM dbo.TAI_KHOAN WHERE MaTaiKhoan = 'DH72399999';

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES (
    N'VAL-17 Test 1: INSERT wrong prefix (DH72399999 -> D23_TH03)',
    N'Blocked (Err 50017)',
    CASE WHEN @Val17InsertErr = 50017 THEN N'Blocked (Err 50017): ' + LEFT(@Val17InsertMsg, 80) ELSE N'Unexpected Err=' + CAST(@Val17InsertErr AS NVARCHAR(20)) END,
    CASE WHEN @Val17InsertErr = 50017 THEN 'PASS' ELSE 'FAIL' END
);

-- 5B. INSERT invalid format (1234567890) -> MUST FAIL (CHECK constraint 547)
DECLARE @Val17FormatErr INT = 0;
INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, TrangThaiTK)
VALUES ('1234567890', NULL, 'test.val17.fmt@stu.edu.vn', 0, N'Đã vô hiệu hóa');

BEGIN TRY
    INSERT INTO dbo.SINH_VIEN (MaSV, MaLopHC, MaCTK, HoTen, NgaySinh, SoCCCD, EmailTruong)
    VALUES ('1234567890', 'D23_TH03', 'CTK_CNTT_K23', N'Test Sai Cú Pháp', '2005-01-01', '079205999992', 'test.val17.fmt@stu.edu.vn');
END TRY
BEGIN CATCH
    SET @Val17FormatErr = ERROR_NUMBER();
END CATCH;

DELETE FROM dbo.SINH_VIEN WHERE MaSV = '1234567890';
DELETE FROM dbo.TAI_KHOAN WHERE MaTaiKhoan = '1234567890';

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES (
    N'VAL-17 Test 2: INSERT wrong format (1234567890)',
    N'Blocked (Err 547 CHECK)',
    N'Err ' + CAST(@Val17FormatErr AS NVARCHAR(20)),
    CASE WHEN @Val17FormatErr = 547 THEN 'PASS' ELSE 'FAIL' END
);

-- 5C. UPDATE MaLopHC on existing student (DH52302228 -> D25_CLC01) -> MUST SUCCEED, then ROLLBACK
DECLARE @Val17UpdateOk BIT = 0, @Val17UpdateErr NVARCHAR(200) = N'';
BEGIN TRY
    BEGIN TRANSACTION;
        UPDATE dbo.SINH_VIEN
        SET MaLopHC = 'D25_CLC01'
        WHERE MaSV = 'DH52302228';

        IF EXISTS (SELECT 1 FROM dbo.SINH_VIEN WHERE MaSV = 'DH52302228' AND MaLopHC = 'D25_CLC01')
            SET @Val17UpdateOk = 1;
    ROLLBACK TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    SET @Val17UpdateErr = ERROR_MESSAGE();
END CATCH;

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES (
    N'VAL-17 Test 3: UPDATE MaLopHC keeps MaSV unchanged',
    N'Allowed (PASS)',
    CASE WHEN @Val17UpdateOk = 1 THEN N'UPDATE succeeded (rolled back cleanly)' ELSE N'Failed: ' + @Val17UpdateErr END,
    CASE WHEN @Val17UpdateOk = 1 THEN 'PASS' ELSE 'FAIL' END
);

/*------------------------------------------------------------------------------
  6. LIVE TEST: TRG_AUDIT_LOG_Immutable (UPDATE & DELETE MUST FAIL - Err 50022)
------------------------------------------------------------------------------*/
DECLARE @AuditUpdErr INT = 0, @AuditDelErr INT = 0;

BEGIN TRY
    UPDATE dbo.AUDIT_LOG SET LyDo = N'Attempted tamper' WHERE MaLog = 1;
END TRY
BEGIN CATCH
    SET @AuditUpdErr = ERROR_NUMBER();
END CATCH;

BEGIN TRY
    DELETE FROM dbo.AUDIT_LOG WHERE MaLog = 1;
END TRY
BEGIN CATCH
    SET @AuditDelErr = ERROR_NUMBER();
END CATCH;

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES
(N'AUDIT_LOG Immutability: UPDATE blocked', N'Blocked (Err 50022)', N'Err ' + CAST(@AuditUpdErr AS NVARCHAR(20)), CASE WHEN @AuditUpdErr = 50022 THEN 'PASS' ELSE 'FAIL' END),
(N'AUDIT_LOG Immutability: DELETE blocked', N'Blocked (Err 50022)', N'Err ' + CAST(@AuditDelErr AS NVARCHAR(20)), CASE WHEN @AuditDelErr = 50022 THEN 'PASS' ELSE 'FAIL' END);

/*------------------------------------------------------------------------------
  7. LIVE TEST: BR-22 SECURITY ON [stu_api_user] (DENY DELETE & AUDIT_LOG UPDATE)
------------------------------------------------------------------------------*/
DECLARE @ApiSelectOk INT = 0, @ApiDenyDeleteErr INT = 0, @ApiDenyAuditUpdErr INT = 0;

EXECUTE AS USER = 'stu_api_user';
BEGIN TRY
    SELECT @ApiSelectOk = COUNT(*) FROM dbo.TAI_KHOAN;
END TRY
BEGIN CATCH
    SET @ApiSelectOk = -ERROR_NUMBER();
END CATCH;

BEGIN TRY
    DELETE FROM dbo.KHOA WHERE MaKhoa = 'DDT';
END TRY
BEGIN CATCH
    SET @ApiDenyDeleteErr = ERROR_NUMBER();
END CATCH;

BEGIN TRY
    UPDATE dbo.AUDIT_LOG SET LyDo = N'Unauthorized' WHERE MaLog = 1;
END TRY
BEGIN CATCH
    SET @ApiDenyAuditUpdErr = ERROR_NUMBER();
END CATCH;
REVERT;

INSERT INTO @Results (CheckName, Expected, Actual, Status)
VALUES
(N'DML Access: stu_api_user SELECT on dbo.TAI_KHOAN',       N'Count > 0',       CAST(@ApiSelectOk AS NVARCHAR(20)) + N' rows', CASE WHEN @ApiSelectOk > 0 THEN 'PASS' ELSE 'FAIL' END),
(N'BR-22 Security: stu_api_user DENY DELETE on dbo.KHOA',   N'Denied (Err 229)', N'Err ' + CAST(@ApiDenyDeleteErr AS NVARCHAR(20)),   CASE WHEN @ApiDenyDeleteErr = 229 THEN 'PASS' ELSE 'FAIL' END),
(N'NFR-06 Security: stu_api_user DENY UPDATE on AUDIT_LOG',N'Denied (Err 229)', N'Err ' + CAST(@ApiDenyAuditUpdErr AS NVARCHAR(20)), CASE WHEN @ApiDenyAuditUpdErr = 229 THEN 'PASS' ELSE 'FAIL' END);

/*------------------------------------------------------------------------------
  8. SUMMARY REPORT & FINAL GATE
------------------------------------------------------------------------------*/
SELECT CheckNo, CheckName, Expected, Actual, Status
FROM @Results
ORDER BY CheckNo;

DECLARE @FailCount INT = (SELECT COUNT(*) FROM @Results WHERE Status <> 'PASS');
DECLARE @PassCount INT = (SELECT COUNT(*) FROM @Results WHERE Status = 'PASS');

PRINT N'======================================================================';
PRINT N'VERIFICATION SUMMARY: PASS = ' + CAST(@PassCount AS NVARCHAR(10)) + N' | FAIL = ' + CAST(@FailCount AS NVARCHAR(10));
PRINT N'======================================================================';

IF @FailCount > 0
BEGIN
    THROW 50999, N'[05] Schema verification FAILED. Review FAIL rows above.', 1;
END
ELSE
BEGIN
    PRINT N'[05] ALL VERIFICATION CHECKS PASSED 100% (37 Tables, 62 FKs, 10 Roles, 68 Permissions, RCSI=1, VAL-17, Audit Immutable, BR-22).';
END
GO
