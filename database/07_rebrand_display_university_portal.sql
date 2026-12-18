/*==============================================================================
  UNIVERSITY PORTAL (Cổng thông tin Đào tạo Đại học) - LEVEL 1 DISPLAY REBRAND
  File:        database/07_rebrand_display_university_portal.sql
  Target DBMS: Microsoft SQL Server 2019 / 2022
  Database:    STU_AcademicPortalDB (giữ nguyên định danh kỹ thuật CSDL)
  Description:
    Script chạy idempotent (có thể chạy lại nhiều lần an toàn) để thay thế
    các cụm từ thương hiệu hiển thị cũ ("Trường Đại học Công nghệ Sài Gòn",
    "Saigon Technology University", từ viết tắt độc lập "STU") sang
    "University Portal" bên trong bảng dbo.THONG_BAO.

  Lưu ý lược đồ & an toàn dữ liệu:
    - Theo database/02_ddl_37tables_62fks.sql, bảng dbo.THONG_BAO có 2 cột văn bản
      hiển thị là [TieuDe] (NVARCHAR(250)) và [TomTat] (NVARCHAR(1000)).
    - Script tự động kiểm tra nếu tồn tại thêm cột [NoiDung] trên môi trường tùy
      biến thì cũng cập nhật tương tự.
    - Sử dụng đối chiếu phân biệt hoa/thường (COLLATE Vietnamese_CS_AS) khi thay
      từ viết tắt độc lập "STU" nhằm tuyệt đối KHÔNG làm hỏng email (@stu.edu.vn),
      mã tham chiếu VietQR (STU261...), hay từ tiếng Anh (student, status, study).
    - KHÔNG chạm bảng danh mục, KHÔNG chạm SINH_VIEN / GIANG_VIEN / AUDIT_LOG,
      KHÔNG tạo đối tượng lược đồ mới, KHÔNG xóa cứng (BR-22).
==============================================================================*/
USE [STU_AcademicPortalDB];
GO

SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

IF OBJECT_ID(N'dbo.THONG_BAO', N'U') IS NULL
BEGIN
    PRINT N'[07-Rebrand] Bảng dbo.THONG_BAO không tồn tại. Bỏ qua.';
    RETURN;
END

BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @HasNoiDung BIT = CASE WHEN COL_LENGTH(N'dbo.THONG_BAO', N'NoiDung') IS NOT NULL THEN 1 ELSE 0 END;
    DECLARE @UpdatedTieuDeTomTat INT = 0;
    DECLARE @UpdatedNoiDung INT = 0;

    -- Gom danh sách các dòng dbo.THONG_BAO có khả năng chứa chuỗi thương hiệu cũ
    DECLARE @Rows TABLE (
        MaThongBao  INT            NOT NULL PRIMARY KEY,
        TieuDe      NVARCHAR(250)  NOT NULL,
        TomTat      NVARCHAR(1000) NULL
    );

    INSERT INTO @Rows (MaThongBao, TieuDe, TomTat)
    SELECT MaThongBao, TieuDe, TomTat
    FROM dbo.THONG_BAO
    WHERE TieuDe COLLATE Vietnamese_CI_AS LIKE N'%Công nghệ Sài Gòn%'
       OR TieuDe COLLATE Vietnamese_CI_AS LIKE N'%Saigon Technology University%'
       OR TieuDe COLLATE Vietnamese_CI_AS LIKE N'%STU Academic Training Portal%'
       OR TieuDe COLLATE Vietnamese_CI_AS LIKE N'%Đào tạo%STU%'
       OR PATINDEX(N'%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%' COLLATE Vietnamese_CS_AS, N' ' + TieuDe + N' ') > 0
       OR (TomTat IS NOT NULL AND (
              TomTat COLLATE Vietnamese_CI_AS LIKE N'%Công nghệ Sài Gòn%'
           OR TomTat COLLATE Vietnamese_CI_AS LIKE N'%Saigon Technology University%'
           OR TomTat COLLATE Vietnamese_CI_AS LIKE N'%STU Academic Training Portal%'
           OR TomTat COLLATE Vietnamese_CI_AS LIKE N'%Đào tạo%STU%'
           OR PATINDEX(N'%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%' COLLATE Vietnamese_CS_AS, N' ' + TomTat + N' ') > 0
       ));

    DECLARE @MaTB INT;
    DECLARE @OrigTieuDe NVARCHAR(250);
    DECLARE @OrigTomTat NVARCHAR(1000);
    DECLARE @NewTieuDe NVARCHAR(MAX);
    DECLARE @NewTomTat NVARCHAR(MAX);
    DECLARE @Padded NVARCHAR(MAX);
    DECLARE @Pos INT;

    DECLARE cur CURSOR LOCAL FAST_FORWARD FOR
        SELECT MaThongBao, TieuDe, TomTat FROM @Rows;

    OPEN cur;
    FETCH NEXT FROM cur INTO @MaTB, @OrigTieuDe, @OrigTomTat;

    WHILE @@FETCH_STATUS = 0
    BEGIN
        -- 1. Xử lý cột TieuDe
        SET @NewTieuDe = @OrigTieuDe;
        IF @NewTieuDe IS NOT NULL AND DATALENGTH(@NewTieuDe) > 0
        BEGIN
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Trường Đại học Công nghệ Sài Gòn (STU)', N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Trường ĐH Công nghệ Sài Gòn (STU)',       N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Đại học Công nghệ Sài Gòn (STU)',          N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Trường Đại học Công nghệ Sài Gòn',         N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Trường ĐH Công nghệ Sài Gòn',              N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Đại học Công nghệ Sài Gòn',                N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Saigon Technology University',             N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Cổng thông tin Đào tạo Tín chỉ STU',       N'Cổng thông tin Đào tạo Đại học – University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Cổng thông tin Đào tạo STU',               N'Cổng thông tin Đào tạo Đại học – University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'Cổng Đào tạo STU',                         N'University Portal');
            SET @NewTieuDe = REPLACE(@NewTieuDe COLLATE Vietnamese_CI_AS, N'STU Academic Training Portal',             N'University Portal');

            SET @Padded = N' ' + @NewTieuDe + N' ';
            SET @Pos = PATINDEX(N'%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%' COLLATE Vietnamese_CS_AS, @Padded);
            WHILE @Pos > 0
            BEGIN
                SET @Padded = STUFF(@Padded, @Pos + 1, 3, N'University Portal');
                SET @Pos = PATINDEX(N'%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%' COLLATE Vietnamese_CS_AS, @Padded);
            END
            SET @NewTieuDe = LEFT(SUBSTRING(@Padded, 2, (DATALENGTH(@Padded) / 2) - 2), 250);
        END

        -- 2. Xử lý cột TomTat
        SET @NewTomTat = @OrigTomTat;
        IF @NewTomTat IS NOT NULL AND DATALENGTH(@NewTomTat) > 0
        BEGIN
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Trường Đại học Công nghệ Sài Gòn (STU)', N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Trường ĐH Công nghệ Sài Gòn (STU)',       N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Đại học Công nghệ Sài Gòn (STU)',          N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Trường Đại học Công nghệ Sài Gòn',         N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Trường ĐH Công nghệ Sài Gòn',              N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Đại học Công nghệ Sài Gòn',                N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Saigon Technology University',             N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Cổng thông tin Đào tạo Tín chỉ STU',       N'Cổng thông tin Đào tạo Đại học – University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Cổng thông tin Đào tạo STU',               N'Cổng thông tin Đào tạo Đại học – University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'Cổng Đào tạo STU',                         N'University Portal');
            SET @NewTomTat = REPLACE(@NewTomTat COLLATE Vietnamese_CI_AS, N'STU Academic Training Portal',             N'University Portal');

            SET @Padded = N' ' + @NewTomTat + N' ';
            SET @Pos = PATINDEX(N'%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%' COLLATE Vietnamese_CS_AS, @Padded);
            WHILE @Pos > 0
            BEGIN
                SET @Padded = STUFF(@Padded, @Pos + 1, 3, N'University Portal');
                SET @Pos = PATINDEX(N'%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%' COLLATE Vietnamese_CS_AS, @Padded);
            END
            SET @NewTomTat = LEFT(SUBSTRING(@Padded, 2, (DATALENGTH(@Padded) / 2) - 2), 1000);
        END

        IF (@NewTieuDe COLLATE Vietnamese_CS_AS <> @OrigTieuDe COLLATE Vietnamese_CS_AS)
           OR (ISNULL(@NewTomTat, N'') COLLATE Vietnamese_CS_AS <> ISNULL(@OrigTomTat, N'') COLLATE Vietnamese_CS_AS)
        BEGIN
            UPDATE dbo.THONG_BAO
            SET TieuDe = @NewTieuDe,
                TomTat = @NewTomTat
            WHERE MaThongBao = @MaTB;

            SET @UpdatedTieuDeTomTat += @@ROWCOUNT;
        END

        FETCH NEXT FROM cur INTO @MaTB, @OrigTieuDe, @OrigTomTat;
    END

    CLOSE cur;
    DEALLOCATE cur;

    -- 3. Phòng hờ nếu môi trường CSDL có cột mở rộng dbo.THONG_BAO.NoiDung
    IF @HasNoiDung = 1
    BEGIN
        DECLARE @DynSql NVARCHAR(MAX) = N'
            DECLARE @NdRows TABLE (MaThongBao INT NOT NULL PRIMARY KEY, NoiDung NVARCHAR(MAX) NULL);
            INSERT INTO @NdRows (MaThongBao, NoiDung)
            SELECT MaThongBao, NoiDung
            FROM dbo.THONG_BAO
            WHERE NoiDung IS NOT NULL AND (
                   NoiDung COLLATE Vietnamese_CI_AS LIKE N''%Công nghệ Sài Gòn%''
                OR NoiDung COLLATE Vietnamese_CI_AS LIKE N''%Saigon Technology University%''
                OR NoiDung COLLATE Vietnamese_CI_AS LIKE N''%STU Academic Training Portal%''
                OR NoiDung COLLATE Vietnamese_CI_AS LIKE N''%Đào tạo%STU%''
                OR PATINDEX(N''%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%'' COLLATE Vietnamese_CS_AS, N'' '' + NoiDung + N'' '') > 0
            );

            DECLARE @Id INT, @Orig NVARCHAR(MAX), @Val NVARCHAR(MAX), @Pad NVARCHAR(MAX), @P INT;
            DECLARE ndCur CURSOR LOCAL FAST_FORWARD FOR SELECT MaThongBao, NoiDung FROM @NdRows;
            OPEN ndCur;
            FETCH NEXT FROM ndCur INTO @Id, @Orig;
            WHILE @@FETCH_STATUS = 0
            BEGIN
                SET @Val = @Orig;
                IF @Val IS NOT NULL AND DATALENGTH(@Val) > 0
                BEGIN
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Trường Đại học Công nghệ Sài Gòn (STU)'', N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Trường ĐH Công nghệ Sài Gòn (STU)'',       N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Đại học Công nghệ Sài Gòn (STU)'',          N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Trường Đại học Công nghệ Sài Gòn'',         N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Trường ĐH Công nghệ Sài Gòn'',              N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Đại học Công nghệ Sài Gòn'',                N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Saigon Technology University'',             N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Cổng thông tin Đào tạo Tín chỉ STU'',       N''Cổng thông tin Đào tạo Đại học – University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Cổng thông tin Đào tạo STU'',               N''Cổng thông tin Đào tạo Đại học – University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''Cổng Đào tạo STU'',                         N''University Portal'');
                    SET @Val = REPLACE(@Val COLLATE Vietnamese_CI_AS, N''STU Academic Training Portal'',             N''University Portal'');

                    SET @Pad = N'' '' + @Val + N'' '';
                    SET @P = PATINDEX(N''%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%'' COLLATE Vietnamese_CS_AS, @Pad);
                    WHILE @P > 0
                    BEGIN
                        SET @Pad = STUFF(@Pad, @P + 1, 3, N''University Portal'');
                        SET @P = PATINDEX(N''%[^A-Za-z0-9@_]STU[^A-Za-z0-9_]%'' COLLATE Vietnamese_CS_AS, @Pad);
                    END
                    SET @Val = SUBSTRING(@Pad, 2, (DATALENGTH(@Pad) / 2) - 2);
                END

                IF ISNULL(@Val, N'''') COLLATE Vietnamese_CS_AS <> ISNULL(@Orig, N'''') COLLATE Vietnamese_CS_AS
                BEGIN
                    UPDATE dbo.THONG_BAO SET NoiDung = @Val WHERE MaThongBao = @Id;
                    SET @OutCnt += @@ROWCOUNT;
                END
                FETCH NEXT FROM ndCur INTO @Id, @Orig;
            END
            CLOSE ndCur;
            DEALLOCATE ndCur;';

        EXEC sp_executesql @DynSql, N'@OutCnt INT OUTPUT', @OutCnt = @UpdatedNoiDung OUTPUT;
    END

    COMMIT TRANSACTION;

    PRINT N'[07-Rebrand] Hoàn tất cập nhật thương hiệu hiển thị (University Portal) trên dbo.THONG_BAO.';
    PRINT N'  - Số dòng đã cập nhật (TieuDe/TomTat): ' + CAST(@UpdatedTieuDeTomTat AS NVARCHAR(20));
    IF @HasNoiDung = 1
        PRINT N'  - Số dòng đã cập nhật (NoiDung)      : ' + CAST(@UpdatedNoiDung AS NVARCHAR(20));
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;

    DECLARE @ErrMsg NVARCHAR(4000) = ERROR_MESSAGE();
    DECLARE @ErrSev INT = ERROR_SEVERITY();
    DECLARE @ErrState INT = ERROR_STATE();
    RAISERROR(@ErrMsg, @ErrSev, @ErrState);
END CATCH;
GO
