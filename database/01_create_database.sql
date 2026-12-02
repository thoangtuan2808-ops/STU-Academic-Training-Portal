/*==============================================================================
  STU ACADEMIC TRAINING PORTAL - PHASE 1: DATABASE INITIALIZATION
  File:        database/01_create_database.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  References:  SRS v1.2 (NFR-04), FRS v1.2 Final, ERD v7.1 (37 Tables - 62 FKs)
  Description:
    1. Creates database [STU_AcademicPortalDB] with collation Vietnamese_CI_AS.
    2. Enables ALLOW_SNAPSHOT_ISOLATION ON and READ_COMMITTED_SNAPSHOT ON (RCSI)
       to eliminate reader/writer blocking and deadlocks under 2,000-3,000 CCU.
==============================================================================*/
USE master;
GO

SET NOCOUNT ON;
GO

IF DB_ID(N'STU_AcademicPortalDB') IS NULL
BEGIN
    PRINT N'[01] Creating database [STU_AcademicPortalDB] with collation Vietnamese_CI_AS...';
    CREATE DATABASE [STU_AcademicPortalDB]
        COLLATE Vietnamese_CI_AS;
END
ELSE
BEGIN
    PRINT N'[01] Database [STU_AcademicPortalDB] already exists. Verifying collation & isolation settings...';
END
GO

-- Ensure collation is Vietnamese_CI_AS if database already existed with another collation
IF CAST(DATABASEPROPERTYEX(N'STU_AcademicPortalDB', N'Collation') AS NVARCHAR(128)) <> N'Vietnamese_CI_AS'
BEGIN
    ALTER DATABASE [STU_AcademicPortalDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    ALTER DATABASE [STU_AcademicPortalDB] COLLATE Vietnamese_CI_AS;
    ALTER DATABASE [STU_AcademicPortalDB] SET MULTI_USER;
END
GO

-- Enable Snapshot Isolation & Read Committed Snapshot Isolation (RCSI - NFR-04)
PRINT N'[01] Enabling ALLOW_SNAPSHOT_ISOLATION ON and READ_COMMITTED_SNAPSHOT ON (RCSI)...';
ALTER DATABASE [STU_AcademicPortalDB]
    SET ALLOW_SNAPSHOT_ISOLATION ON;
GO

ALTER DATABASE [STU_AcademicPortalDB]
    SET READ_COMMITTED_SNAPSHOT ON
    WITH ROLLBACK IMMEDIATE;
GO

-- Recommended operational settings for SQL Server 2019/2022
ALTER DATABASE [STU_AcademicPortalDB]
    SET RECOVERY FULL,
        AUTO_CLOSE OFF,
        AUTO_SHRINK OFF,
        PAGE_VERIFY CHECKSUM;
GO

-- Quick confirmation printout
SELECT
    d.name                              AS DatabaseName,
    d.collation_name                    AS CollationName,
    d.snapshot_isolation_state_desc     AS SnapshotIsolation,
    d.is_read_committed_snapshot_on     AS IsRCSIEnabled,
    d.recovery_model_desc               AS RecoveryModel
FROM sys.databases AS d
WHERE d.name = N'STU_AcademicPortalDB';
GO

PRINT N'[01] Completed 01_create_database.sql successfully.';
GO
