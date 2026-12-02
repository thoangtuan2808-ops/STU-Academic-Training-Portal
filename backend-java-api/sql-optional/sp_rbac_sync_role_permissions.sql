/*==============================================================================
  OPTIONAL HELPER FOR LEAST-PRIVILEGE SQL USER [stu_api_user] (API-012)
  Because database/03_triggers_and_security.sql applies DENY DELETE ON SCHEMA::[dbo]
  and VAI_TRO_QUYEN_HAN has no TrangThai column in ERD v7.1 (37 tables),
  this ownership-chained stored procedure lets [stu_api_user] sync RBAC role
  permissions without granting DELETE on any business table.
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

CREATE OR ALTER PROCEDURE dbo.sp_RbacSyncRolePermissions
    @MaRole VARCHAR(30),
    @PermissionsCsv NVARCHAR(MAX)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @Target TABLE (MaQuyen VARCHAR(50) PRIMARY KEY);

    IF @PermissionsCsv IS NOT NULL AND LEN(LTRIM(RTRIM(@PermissionsCsv))) > 0
    BEGIN
        INSERT INTO @Target (MaQuyen)
        SELECT DISTINCT LTRIM(RTRIM(value))
        FROM STRING_SPLIT(@PermissionsCsv, ',')
        WHERE LTRIM(RTRIM(value)) <> '';
    END

    DELETE vtqh
    FROM dbo.VAI_TRO_QUYEN_HAN AS vtqh
    WHERE vtqh.MaRole = @MaRole
      AND NOT EXISTS (SELECT 1 FROM @Target AS t WHERE t.MaQuyen = vtqh.MaQuyen);

    INSERT INTO dbo.VAI_TRO_QUYEN_HAN (MaRole, MaQuyen, NgayCapQuyen)
    SELECT @MaRole, t.MaQuyen, DATEADD(HOUR, 7, SYSUTCDATETIME())
    FROM @Target AS t
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.VAI_TRO_QUYEN_HAN AS vtqh
        WHERE vtqh.MaRole = @MaRole AND vtqh.MaQuyen = t.MaQuyen
    );
END;
GO

GRANT EXECUTE ON OBJECT::dbo.sp_RbacSyncRolePermissions TO [stu_api_user];
GO
