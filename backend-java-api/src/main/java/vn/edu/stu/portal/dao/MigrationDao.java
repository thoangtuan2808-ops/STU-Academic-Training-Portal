package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JDBC DAO for 6-step Go-live Historical Data Migration & BR-14 CPA/Credit Recalculation (UC-07 | API-020..022).
 */
public class MigrationDao {

    private static volatile MigrationDao instance;

    public static MigrationDao getInstance() {
        if (instance == null) {
            synchronized (MigrationDao.class) {
                if (instance == null) {
                    instance = new MigrationDao();
                }
            }
        }
        return instance;
    }

    // ==================== STEP 1: Master Data & Curricula ====================
    public void upsertStep1CurriculumItem(Connection conn, String maCTK, String maNganh, String nienKhoa,
                                          String maMonHoc, int soTinChi, String tenMonHoc) throws SQLException {
        int safeCredits = Math.max(1, soTinChi);
        upsertStep1CurriculumItem(
                conn,
                maCTK,
                maNganh,
                nienKhoa,
                maMonHoc,
                safeCredits,
                tenMonHoc,
                1,
                "Bắt buộc",
                safeCredits * 15,
                0,
                new BigDecimal("1.00"),
                "20-30-50",
                false,
                false
        );
    }

    public void upsertStep1CurriculumItem(Connection conn, String maCTK, String maNganh, String nienKhoa,
                                          String maMonHoc, int soTinChi, String tenMonHoc,
                                          int hocKyDuKien, String loaiHocPhan,
                                          int soTietLT, int soTietTH,
                                          BigDecimal heSoHocPhi, String tyTrongQtGkCk,
                                          boolean coTienQuyetKL, boolean coMonThayTheTN) throws SQLException {
        // Verify NGANH exists and fetch MaKhoa
        String maKhoa = null;
        try (PreparedStatement ps = conn.prepareStatement("SELECT MaKhoa FROM dbo.NGANH WHERE MaNganh = ?")) {
            ps.setString(1, maNganh);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    maKhoa = rs.getString("MaKhoa");
                }
            }
        }
        if (maKhoa == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngành đào tạo [" + maNganh + "] chưa tồn tại trong danh mục NGANH.");
        }

        int safeCredits = Math.max(1, soTinChi);
        int safeLt = Math.max(0, soTietLT);
        int safeTh = Math.max(0, soTietTH);
        if (safeLt + safeTh <= 0) {
            safeLt = safeCredits * 15;
            safeTh = 0;
        }
        BigDecimal safeHeSo = (heSoHocPhi == null || heSoHocPhi.compareTo(BigDecimal.ONE) < 0)
                ? new BigDecimal("1.00")
                : heSoHocPhi.setScale(2, RoundingMode.HALF_UP);
        String safeTyTrong = (tyTrongQtGkCk == null || tyTrongQtGkCk.isBlank()) ? "20-30-50" : tyTrongQtGkCk.trim();
        int safeHocKy = (hocKyDuKien >= 1 && hocKyDuKien <= 12) ? hocKyDuKien : 1;
        String safeLoaiHp = "Tự chọn".equals(loaiHocPhan) ? "Tự chọn" : "Bắt buộc";
        boolean hasTenMon = tenMonHoc != null && !tenMonHoc.isBlank();

        // Ensure CHUONG_TRINH_KHUNG exists
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.CHUONG_TRINH_KHUNG WHERE MaCTK = ?", maCTK)) {
            String insCtk = "INSERT INTO dbo.CHUONG_TRINH_KHUNG "
                    + "(MaCTK, MaNganh, NienKhoaApDung, PhienBan, TongTinChiChuan, TrangThai) "
                    + "VALUES (?, ?, ?, 'v1.0', 135, N'Đang áp dụng')";
            try (PreparedStatement ps = conn.prepareStatement(insCtk)) {
                ps.setString(1, maCTK);
                ps.setString(2, maNganh);
                ps.setString(3, nienKhoa);
                ps.executeUpdate();
            }
        }

        // Idempotent Upsert MON_HOC
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.MON_HOC WHERE MaMonHoc = ?", maMonHoc)) {
            String insMh = "INSERT INTO dbo.MON_HOC "
                    + "(MaMonHoc, MaKhoa, TenMonHoc, SoTinChi, SoTietLT, SoTietTH, HeSoHocPhi, TyTrongQT_GK_CK, TrangThai) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, N'Đang áp dụng')";
            try (PreparedStatement ps = conn.prepareStatement(insMh)) {
                ps.setString(1, maMonHoc);
                ps.setString(2, maKhoa);
                ps.setNString(3, hasTenMon ? tenMonHoc.trim() : ("Học phần " + maMonHoc));
                ps.setInt(4, safeCredits);
                ps.setInt(5, safeLt);
                ps.setInt(6, safeTh);
                ps.setBigDecimal(7, safeHeSo);
                ps.setString(8, safeTyTrong);
                ps.executeUpdate();
            }
        } else if (hasTenMon) {
            String updMh = "UPDATE dbo.MON_HOC "
                    + "SET TenMonHoc = ?, SoTinChi = ?, SoTietLT = ?, SoTietTH = ?, HeSoHocPhi = ?, TyTrongQT_GK_CK = ? "
                    + "WHERE MaMonHoc = ?";
            try (PreparedStatement ps = conn.prepareStatement(updMh)) {
                ps.setNString(1, tenMonHoc.trim());
                ps.setInt(2, safeCredits);
                ps.setInt(3, safeLt);
                ps.setInt(4, safeTh);
                ps.setBigDecimal(5, safeHeSo);
                ps.setString(6, safeTyTrong);
                ps.setString(7, maMonHoc);
                ps.executeUpdate();
            }
        } else {
            String updMhNoName = "UPDATE dbo.MON_HOC "
                    + "SET SoTinChi = ?, SoTietLT = ?, SoTietTH = ?, HeSoHocPhi = ?, TyTrongQT_GK_CK = ? "
                    + "WHERE MaMonHoc = ?";
            try (PreparedStatement ps = conn.prepareStatement(updMhNoName)) {
                ps.setInt(1, safeCredits);
                ps.setInt(2, safeLt);
                ps.setInt(3, safeTh);
                ps.setBigDecimal(4, safeHeSo);
                ps.setString(5, safeTyTrong);
                ps.setString(6, maMonHoc);
                ps.executeUpdate();
            }
        }

        // Idempotent Upsert CT_CHUONG_TRINH_KHUNG
        boolean ctExists;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.CT_CHUONG_TRINH_KHUNG WHERE MaCTK = ? AND MaMonHoc = ?")) {
            ps.setString(1, maCTK);
            ps.setString(2, maMonHoc);
            try (ResultSet rs = ps.executeQuery()) {
                ctExists = rs.next();
            }
        }
        if (!ctExists) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO dbo.CT_CHUONG_TRINH_KHUNG (MaCTK, MaMonHoc, HocKyDuKien, LoaiHocPhan, CoTienQuyetKL, CoMonThayTheTN) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, maCTK);
                ps.setString(2, maMonHoc);
                ps.setInt(3, safeHocKy);
                ps.setNString(4, safeLoaiHp);
                ps.setBoolean(5, coTienQuyetKL);
                ps.setBoolean(6, coMonThayTheTN);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE dbo.CT_CHUONG_TRINH_KHUNG "
                            + "SET HocKyDuKien = ?, LoaiHocPhan = ?, CoTienQuyetKL = ?, CoMonThayTheTN = ? "
                            + "WHERE MaCTK = ? AND MaMonHoc = ?")) {
                ps.setInt(1, safeHocKy);
                ps.setNString(2, safeLoaiHp);
                ps.setBoolean(3, coTienQuyetKL);
                ps.setBoolean(4, coMonThayTheTN);
                ps.setString(5, maCTK);
                ps.setString(6, maMonHoc);
                ps.executeUpdate();
            }
        }
    }

    // ==================== STEP 2: Historical Student Profiles (VAL-17 enforced on INSERT) ====================
    public void upsertStep2Student(Connection conn, String maSV, String hoTen, String emailTruong,
                                   String maLopHC, String maCTK, String trangThaiHocVu,
                                   LocalDate ngaySinh, String soCCCD, int soLanCanhBao, boolean coCanhBaoKyTruoc)
            throws SQLException {
        // Validate LOP_HANH_CHINH -> NGANH -> KHOA for VAL-17 cross-check on INSERT
        String kyHieuBacHe = null;
        String maSoKhoa = null;
        String nienKhoa = null;
        String sqlLop = "SELECT lhc.NienKhoa, n.KyHieuBacHe, k.MaSoKhoa "
                + "FROM dbo.LOP_HANH_CHINH lhc "
                + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                + "INNER JOIN dbo.KHOA k ON k.MaKhoa = n.MaKhoa "
                + "WHERE lhc.MaLopHC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlLop)) {
            ps.setString(1, maLopHC);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    nienKhoa = rs.getString("NienKhoa");
                    kyHieuBacHe = rs.getString("KyHieuBacHe");
                    maSoKhoa = rs.getString("MaSoKhoa");
                }
            }
        }
        if (kyHieuBacHe == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Lớp hành chính [" + maLopHC + "] chưa tồn tại.");
        }
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.CHUONG_TRINH_KHUNG WHERE MaCTK = ?", maCTK)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Chương trình khung [" + maCTK + "] chưa tồn tại.");
        }

        boolean svExists = exists(conn, "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE MaSV = ?", maSV);
        if (!svExists) {
            // VAL-17 strictly enforced on INSERT
            if (!ValidationUtil.matchesMaSVPrefix(maSV, kyHieuBacHe, maSoKhoa, nienKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_002,
                        "Mã sinh viên [" + maSV + "] không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp hành chính [" + maLopHC + "].");
            }
            if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.TAI_KHOAN WHERE MaTaiKhoan = ?", maSV)) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK) "
                                + "VALUES (?, NULL, ?, 0, 0, N'Đã vô hiệu hóa')")) {
                    ps.setString(1, maSV);
                    ps.setString(2, emailTruong);
                    ps.executeUpdate();
                }
            }
            String insSv = "INSERT INTO dbo.SINH_VIEN "
                    + "(MaSV, MaLopHC, MaCTK, HoTen, NgaySinh, SoCCCD, EmailTruong, SoLanCanhBaoLuyKe, CoCanhBaoKyTruoc, TrangThaiHocVu) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insSv)) {
                ps.setString(1, maSV);
                ps.setString(2, maLopHC);
                ps.setString(3, maCTK);
                ps.setNString(4, hoTen);
                ps.setDate(5, Date.valueOf(ngaySinh));
                ps.setString(6, soCCCD);
                ps.setString(7, emailTruong);
                ps.setInt(8, Math.max(0, soLanCanhBao));
                ps.setBoolean(9, coCanhBaoKyTruoc);
                ps.setNString(10, trangThaiHocVu);
                ps.executeUpdate();
            }
        } else {
            // UPDATE preserves original MaSV (VAL-17 UPDATE exemption)
            String updSv = "UPDATE dbo.SINH_VIEN "
                    + "SET HoTen = ?, MaLopHC = ?, MaCTK = ?, SoLanCanhBaoLuyKe = ?, CoCanhBaoKyTruoc = ?, TrangThaiHocVu = ? "
                    + "WHERE MaSV = ?";
            try (PreparedStatement ps = conn.prepareStatement(updSv)) {
                ps.setNString(1, hoTen);
                ps.setString(2, maLopHC);
                ps.setString(3, maCTK);
                ps.setInt(4, Math.max(0, soLanCanhBao));
                ps.setBoolean(5, coCanhBaoKyTruoc);
                ps.setNString(6, trangThaiHocVu);
                ps.setString(7, maSV);
                ps.executeUpdate();
            }
        }
    }

    // ==================== STEP 3: Historical Grades ====================
    public void upsertStep3HistoricalGrade(Connection conn, String maSV, String maHocKy, String maMonHoc,
                                           BigDecimal diemQT, BigDecimal diemGK, BigDecimal diemCK,
                                           BigDecimal diemTKInput) throws SQLException {
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE MaSV = ?", maSV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Sinh viên [" + maSV + "] chưa tồn tại (chưa nạp Bước 2).");
        }
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?", maHocKy)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Học kỳ [" + maHocKy + "] chưa tồn tại trong NAM_HOC_HOC_KY.");
        }
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.MON_HOC WHERE MaMonHoc = ?", maMonHoc)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Môn học [" + maMonHoc + "] chưa tồn tại trong MON_HOC.");
        }

        // Resolve or create a locked historical LOP_HOC_PHAN for (MaHocKy, MaMonHoc)
        String maLHP = findOrCreateHistoricalLhp(conn, maHocKy, maMonHoc);

        BigDecimal diemTK = diemTKInput != null
                ? ValidationUtil.roundGradeHalfUp1(diemTKInput)
                : computeWeightedScore(diemQT, diemGK, diemCK);
        ValidationUtil.GradeConversion conv = ValidationUtil.convertGradeScale(diemTK, false, false);

        Long existingId = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaDK_KQHT FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP WHERE MaSV = ? AND MaLHP = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maLHP);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingId = rs.getLong(1);
                }
            }
        }

        if (existingId == null) {
            String ins = "INSERT INTO dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                    + "(MaSV, MaLHP, CoPhanLoai, TrangThaiDK, DiemQT, DiemGK, DiemCK, DiemTK_He10, DiemChu, DiemHe4, "
                    + " CoKhoaDiemQTGK, CoKhoaDiem, NgayCongBo) "
                    + "VALUES (?, ?, N'Học mới', N'Đã đăng ký', ?, ?, ?, ?, ?, ?, 1, 1, ?)";
            try (PreparedStatement ps = conn.prepareStatement(ins)) {
                ps.setString(1, maSV);
                ps.setString(2, maLHP);
                ps.setBigDecimal(3, diemQT);
                ps.setBigDecimal(4, diemGK);
                ps.setBigDecimal(5, diemCK);
                ps.setBigDecimal(6, diemTK);
                ps.setString(7, conv.getDiemChu());
                ps.setBigDecimal(8, conv.getDiemHe4());
                ps.setTimestamp(9, TimeUtil.nowTimestamp());
                ps.executeUpdate();
            }
        } else {
            String upd = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                    + "SET DiemQT = ?, DiemGK = ?, DiemCK = ?, DiemTK_He10 = ?, DiemChu = ?, DiemHe4 = ?, "
                    + "    CoKhoaDiemQTGK = 1, CoKhoaDiem = 1, NgayCongBo = COALESCE(NgayCongBo, ?) "
                    + "WHERE MaDK_KQHT = ?";
            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                ps.setBigDecimal(1, diemQT);
                ps.setBigDecimal(2, diemGK);
                ps.setBigDecimal(3, diemCK);
                ps.setBigDecimal(4, diemTK);
                ps.setString(5, conv.getDiemChu());
                ps.setBigDecimal(6, conv.getDiemHe4());
                ps.setTimestamp(7, TimeUtil.nowTimestamp());
                ps.setLong(8, existingId);
                ps.executeUpdate();
            }
        }
    }

    // ==================== STEP 4: Historical DRL & CTXH Balance ====================
    public void upsertStep4DrlAndCtxh(Connection conn, String maSV, String maHocKy,
                                      int diemDrlChot, BigDecimal tongNgayCtxh) throws SQLException {
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE MaSV = ?", maSV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Sinh viên [" + maSV + "] chưa tồn tại.");
        }
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?", maHocKy)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Học kỳ [" + maHocKy + "] chưa tồn tại.");
        }
        int clamped = ValidationUtil.clampDrlTotal(diemDrlChot);
        String xepLoai = ValidationUtil.classifyDrl(clamped);

        Long existingDrl = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaPhieuDRL FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaSV = ? AND MaHocKy = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingDrl = rs.getLong(1);
                }
            }
        }

        if (existingDrl == null) {
            String ins = "INSERT INTO dbo.PHIEU_DIEM_REN_LUYEN "
                    + "(MaSV, MaHocKy, DiemSan, DiemCap1_SV, DiemCap2_CVHT, DiemCap3_CTSV, XepLoaiDRL, TrangThaiDRL) "
                    + "VALUES (?, ?, 70, ?, ?, ?, ?, N'Đã chốt cấp Trường')";
            try (PreparedStatement ps = conn.prepareStatement(ins)) {
                ps.setString(1, maSV);
                ps.setString(2, maHocKy);
                ps.setInt(3, clamped);
                ps.setInt(4, clamped);
                ps.setInt(5, clamped);
                ps.setNString(6, xepLoai);
                ps.executeUpdate();
            }
        } else {
            String upd = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                    + "SET DiemCap3_CTSV = ?, XepLoaiDRL = ?, TrangThaiDRL = N'Đã chốt cấp Trường' "
                    + "WHERE MaPhieuDRL = ?";
            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                ps.setInt(1, clamped);
                ps.setNString(2, xepLoai);
                ps.setLong(3, existingDrl);
                ps.executeUpdate();
            }
        }

        if (tongNgayCtxh != null && tongNgayCtxh.compareTo(BigDecimal.ZERO) >= 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE dbo.SINH_VIEN SET TongNgayCTXH = ? WHERE MaSV = ?")) {
                ps.setBigDecimal(1, tongNgayCtxh.setScale(1, RoundingMode.HALF_UP));
                ps.setString(2, maSV);
                ps.executeUpdate();
            }
        }
    }

    // ==================== STEP 5: Historical Achieved Certificates ====================
    public void insertStep5Certificate(Connection conn, String maSV, String maLoaiCC, String soHieu,
                                       String ketQua, String trangThaiCC, LocalDate ngayCap) throws SQLException {
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE MaSV = ?", maSV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Sinh viên [" + maSV + "] chưa tồn tại.");
        }
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.DANH_MUC_CHUNG_CHI WHERE MaLoaiCC = ?", maLoaiCC)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại chứng chỉ [" + maLoaiCC + "] chưa tồn tại.");
        }

        String normalizedStatus = ("Đã cấp phát".equals(trangThaiCC)) ? "Đã cấp phát" : "Hợp lệ";
        boolean dup;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.CHUNG_CHI_SINH_VIEN WHERE MaSV = ? AND MaLoaiCC = ? AND SoHieuChungChi = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maLoaiCC);
            ps.setString(3, soHieu);
            try (ResultSet rs = ps.executeQuery()) {
                dup = rs.next();
            }
        }
        if (dup) {
            return; // Idempotent skip on duplicate migrated cert
        }

        String ins = "INSERT INTO dbo.CHUNG_CHI_SINH_VIEN "
                + "(MaSV, MaLoaiCC, SoHieuChungChi, NgayCap, KetQua_DiemSo, TrangThaiCC) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(ins)) {
            ps.setString(1, maSV);
            ps.setString(2, maLoaiCC);
            ps.setString(3, soHieu);
            ps.setDate(4, Date.valueOf(ngayCap != null ? ngayCap : TimeUtil.today()));
            ps.setNString(5, (ketQua == null || ketQua.isBlank()) ? "Đạt" : ketQua);
            ps.setNString(6, normalizedStatus);
            ps.executeUpdate();
        }
    }

    // ==================== STEP 6: Opening Debt / Carryover Credit ====================
    public void upsertStep6DebtBalance(Connection conn, String maSV, String maHocKy,
                                       BigDecimal soTienNoTon, BigDecimal khauTruKyTruoc) throws SQLException {
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.SINH_VIEN WHERE MaSV = ?", maSV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Sinh viên [" + maSV + "] chưa tồn tại.");
        }
        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?", maHocKy)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Học kỳ [" + maHocKy + "] chưa tồn tại.");
        }
        BigDecimal noTon = soTienNoTon == null ? BigDecimal.ZERO : soTienNoTon.setScale(0, RoundingMode.HALF_UP);
        BigDecimal khauTru = khauTruKyTruoc == null ? BigDecimal.ZERO : khauTruKyTruoc.setScale(0, RoundingMode.HALF_UP);
        if (!ValidationUtil.isValidVndAmount(noTon) || !ValidationUtil.isValidVndAmount(khauTru)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tiền công nợ / khấu trừ phải là số nguyên VNĐ >= 0 (VAL-08).");
        }

        BigDecimal tongPhaiThu = noTon.subtract(khauTru).max(BigDecimal.ZERO);
        String trangThai = tongPhaiThu.compareTo(BigDecimal.ZERO) > 0 ? "Chờ thanh toán" : "Đã thanh toán đủ";

        Long existingCn = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaCongNo FROM dbo.CONG_NO_HOC_KY WHERE MaSV = ? AND MaHocKy = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingCn = rs.getLong(1);
                }
            }
        }

        if (existingCn == null) {
            String ins = "INSERT INTO dbo.CONG_NO_HOC_KY "
                    + "(MaSV, MaHocKy, HocPhiTC, PhiBHYT, CoDangKyBHTN, PhiBHTN, TienMienGiam, KhauTruKyTruoc, "
                    + " TongPhaiThu, DaThanhToan, ConNo, TrangThaiCongNo) "
                    + "VALUES (?, ?, ?, 0, 0, 0, 0, ?, ?, 0, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(ins)) {
                ps.setString(1, maSV);
                ps.setString(2, maHocKy);
                ps.setBigDecimal(3, noTon);
                ps.setBigDecimal(4, khauTru);
                ps.setBigDecimal(5, tongPhaiThu);
                ps.setBigDecimal(6, tongPhaiThu);
                ps.setNString(7, trangThai);
                ps.executeUpdate();
            }
        } else {
            String upd = "UPDATE dbo.CONG_NO_HOC_KY "
                    + "SET HocPhiTC = ?, KhauTruKyTruoc = ?, TongPhaiThu = ?, ConNo = CASE WHEN ? > DaThanhToan THEN ? - DaThanhToan ELSE 0 END, "
                    + "    TrangThaiCongNo = ? "
                    + "WHERE MaCongNo = ?";
            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                ps.setBigDecimal(1, noTon);
                ps.setBigDecimal(2, khauTru);
                ps.setBigDecimal(3, tongPhaiThu);
                ps.setBigDecimal(4, tongPhaiThu);
                ps.setBigDecimal(5, tongPhaiThu);
                ps.setNString(6, trangThai);
                ps.setLong(7, existingCn);
                ps.executeUpdate();
            }
        }
    }

    // ==================== API-021: Recalculate CPA & TinChiTichLuy (BR-14) ====================
    public Map<String, Object> recalculateAllStudentsCpa(Connection conn) throws SQLException {
        // 1. Load all students' current snapshots
        Map<String, Integer> oldCreditsMap = new LinkedHashMap<>();
        Map<String, BigDecimal> oldCpaMap = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaSV, TinChiTichLuy, CPA_ToanKhoa FROM dbo.SINH_VIEN ORDER BY MaSV");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String maSV = rs.getString("MaSV");
                oldCreditsMap.put(maSV, rs.getInt("TinChiTichLuy"));
                oldCpaMap.put(maSV, rs.getBigDecimal("CPA_ToanKhoa"));
            }
        }

        // 2. Best DiemHe4 per (MaSV, MaMonHoc) from locked course registrations (BR-14)
        // Map<MaSV, Map<MaMonHoc, BestCourseGrade>>
        Map<String, Map<String, CourseGradeEntry>> bestByStudent = new HashMap<>();

        String sqlCourseGrades = "SELECT dk.MaSV, lhp.MaMonHoc, mh.SoTinChi, MAX(dk.DiemHe4) AS BestHe4 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 1 AND dk.DiemHe4 IS NOT NULL "
                + "GROUP BY dk.MaSV, lhp.MaMonHoc, mh.SoTinChi";
        try (PreparedStatement ps = conn.prepareStatement(sqlCourseGrades);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String maSV = rs.getString("MaSV");
                String maMon = rs.getString("MaMonHoc");
                int credits = rs.getInt("SoTinChi");
                BigDecimal he4 = rs.getBigDecimal("BestHe4");
                bestByStudent.computeIfAbsent(maSV, k -> new LinkedHashMap<>())
                        .put(maMon, new CourseGradeEntry(credits, he4));
            }
        }

        // 3. Union locked thesis grades from DANG_KY_KHOA_LUAN (ERD v7.1 independent of HK)
        int thesisCredits = loadThesisDefaultCredits(conn);
        String sqlThesisGrades = "SELECT MaSV, MAX(DiemHe4) AS BestHe4 "
                + "FROM dbo.DANG_KY_KHOA_LUAN "
                + "WHERE TrangThaiKhoaLuan = N'Đã khóa điểm bảo vệ' AND DiemHe4 IS NOT NULL "
                + "GROUP BY MaSV";
        try (PreparedStatement ps = conn.prepareStatement(sqlThesisGrades);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String maSV = rs.getString("MaSV");
                BigDecimal he4 = rs.getBigDecimal("BestHe4");
                Map<String, CourseGradeEntry> m = bestByStudent.computeIfAbsent(maSV, k -> new LinkedHashMap<>());
                CourseGradeEntry existing = m.get("CS499");
                if (existing == null || he4.compareTo(existing.bestHe4) > 0) {
                    m.put("CS499", new CourseGradeEntry(thesisCredits, he4));
                }
            }
        }

        // 4. Update SINH_VIEN.TinChiTichLuy & CPA_ToanKhoa for every student with locked grades
        int updatedStudents = 0;
        List<Map<String, Object>> details = new ArrayList<>();
        String updSql = "UPDATE dbo.SINH_VIEN SET TinChiTichLuy = ?, CPA_ToanKhoa = ? WHERE MaSV = ?";
        try (PreparedStatement ps = conn.prepareStatement(updSql)) {
            for (Map.Entry<String, Map<String, CourseGradeEntry>> entry : bestByStudent.entrySet()) {
                String maSV = entry.getKey();
                if (!oldCreditsMap.containsKey(maSV)) {
                    continue;
                }
                int earnedCredits = 0;
                int totalAttemptedCredits = 0;
                BigDecimal weightedSum = BigDecimal.ZERO;

                for (CourseGradeEntry cg : entry.getValue().values()) {
                    totalAttemptedCredits += cg.credits;
                    weightedSum = weightedSum.add(cg.bestHe4.multiply(BigDecimal.valueOf(cg.credits)));
                    if (cg.bestHe4.compareTo(BigDecimal.ONE) >= 0) {
                        earnedCredits += cg.credits;
                    }
                }

                BigDecimal newCpa = totalAttemptedCredits > 0
                        ? ValidationUtil.roundCpaHalfUp2(weightedSum.divide(BigDecimal.valueOf(totalAttemptedCredits), 6, RoundingMode.HALF_UP))
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

                ps.setInt(1, earnedCredits);
                ps.setBigDecimal(2, newCpa);
                ps.setString(3, maSV);
                ps.addBatch();
                updatedStudents++;

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("maSV", maSV);
                item.put("oldTinChiTichLuy", oldCreditsMap.get(maSV));
                item.put("newTinChiTichLuy", earnedCredits);
                item.put("oldCpa", oldCpaMap.get(maSV));
                item.put("newCpa", newCpa);
                item.put("coursesEvaluated", entry.getValue().size());
                details.add(item);
            }
            if (updatedStudents > 0) {
                ps.executeBatch();
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalStudentsInDb", oldCreditsMap.size());
        summary.put("recalculatedStudents", updatedStudents);
        summary.put("reconciledAt", TimeUtil.nowIso());
        summary.put("details", details);
        return summary;
    }

    private static final class CourseGradeEntry {
        final int credits;
        final BigDecimal bestHe4;

        CourseGradeEntry(int credits, BigDecimal bestHe4) {
            this.credits = credits;
            this.bestHe4 = bestHe4;
        }
    }

    private int loadThesisDefaultCredits(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT TOP (1) SoTinChi FROM dbo.MON_HOC WHERE MaMonHoc = 'CS499'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 10;
        }
    }

    private String findOrCreateHistoricalLhp(Connection conn, String maHocKy, String maMonHoc) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) MaLHP FROM dbo.LOP_HOC_PHAN WHERE MaHocKy = ? AND MaMonHoc = ? ORDER BY MaLHP")) {
            ps.setString(1, maHocKy);
            ps.setString(2, maMonHoc);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("MaLHP");
                }
            }
        }
        String room = "C301";
        try (PreparedStatement ps = conn.prepareStatement("SELECT TOP (1) MaPhong FROM dbo.PHONG_HOC ORDER BY MaPhong");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                room = rs.getString("MaPhong");
            }
        }
        String hkShort = maHocKy.replace("HK", "").replace("_", "");
        String rawCode = ("MIG_" + hkShort + "_" + maMonHoc).toUpperCase(Locale.ROOT);
        String maLHP = rawCode.length() <= 20 ? rawCode : rawCode.substring(0, 20);

        if (!exists(conn, "SELECT TOP (1) 1 FROM dbo.LOP_HOC_PHAN WHERE MaLHP = ?", maLHP)) {
            String ins = "INSERT INTO dbo.LOP_HOC_PHAN "
                    + "(MaLHP, MaMonHoc, MaHocKy, MaGV, MaPhong, Thu_TietBD_SoTiet, TuanHoc, SiSoToiThieu, SiSoToiDa, SiSoHienTai, TrangThaiLHP) "
                    + "VALUES (?, ?, ?, NULL, ?, 'T2|1|3', '1-15', 1, 200, 1, N'Đã khóa điểm')";
            try (PreparedStatement ps = conn.prepareStatement(ins)) {
                ps.setString(1, maLHP);
                ps.setString(2, maMonHoc);
                ps.setString(3, maHocKy);
                ps.setString(4, room);
                ps.executeUpdate();
            }
        }
        return maLHP;
    }

    private static BigDecimal computeWeightedScore(BigDecimal qt, BigDecimal gk, BigDecimal ck) {
        BigDecimal q = qt == null ? BigDecimal.ZERO : qt;
        BigDecimal g = gk == null ? BigDecimal.ZERO : gk;
        BigDecimal c = ck == null ? BigDecimal.ZERO : ck;
        BigDecimal raw = q.multiply(new BigDecimal("0.20"))
                .add(g.multiply(new BigDecimal("0.30")))
                .add(c.multiply(new BigDecimal("0.50")));
        return ValidationUtil.roundGradeHalfUp1(raw);
    }

    private static boolean exists(Connection conn, String sql, String param) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}
