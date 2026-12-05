using System.ComponentModel.DataAnnotations;
using System.Text.Json.Serialization;

namespace STU.AcademicPortal.AdminMvc.Models;

public class JavaCoreApiOptions
{
    public bool UseMockMode { get; set; } = false;
    public string BaseUrl { get; set; } = "http://localhost:8080/api/v1";
    public int TimeoutSeconds { get; set; } = 60;
}

public class ApiEnvelope<T>
{
    public bool Success { get; set; }
    public int HttpStatus { get; set; } = 200;
    public string Code { get; set; } = "OK";
    public string Message { get; set; } = string.Empty;
    public T? Data { get; set; }
    public List<string>? Errors { get; set; }
    public string Timestamp { get; set; } = DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("O");

    public static ApiEnvelope<T> Ok(T? data, string message = "Thao tác thành công.", int status = 200) => new()
    {
        Success = true, HttpStatus = status, Code = "OK", Message = message, Data = data
    };

    public static ApiEnvelope<T> Fail(int status, string code, string message, List<string>? errors = null) => new()
    {
        Success = false, HttpStatus = status, Code = code, Message = message, Errors = errors
    };
}

public class ApiBinaryResult
{
    public bool Success { get; set; }
    public int HttpStatus { get; set; } = 200;
    public string Code { get; set; } = "OK";
    public string Message { get; set; } = string.Empty;
    public byte[] Bytes { get; set; } = Array.Empty<byte>();
    public string ContentType { get; set; } = "application/octet-stream";
    public string FileName { get; set; } = "download.bin";
    public bool Inline { get; set; }

    public static ApiBinaryResult Ok(byte[] bytes, string contentType, string fileName, bool inline = false) => new()
    {
        Success = true, HttpStatus = 200, Code = "OK", Bytes = bytes, ContentType = contentType, FileName = fileName, Inline = inline
    };

    public static ApiBinaryResult Fail(int status, string code, string message) => new()
    {
        Success = false, HttpStatus = status, Code = code, Message = message
    };
}

public class UploadFilePayload
{
    public string FileName { get; set; } = string.Empty;
    public string ContentType { get; set; } = "application/octet-stream";
    public byte[] Bytes { get; set; } = Array.Empty<byte>();

    public static async Task<UploadFilePayload?> FromFormFileAsync(IFormFile? file)
    {
        if (file == null || file.Length == 0) return null;
        using var ms = new MemoryStream();
        await file.CopyToAsync(ms);
        return new UploadFilePayload
        {
            FileName = file.FileName,
            ContentType = string.IsNullOrWhiteSpace(file.ContentType) ? "application/octet-stream" : file.ContentType,
            Bytes = ms.ToArray()
        };
    }
}

// ==================== AUTH, OTP & RBAC (UC-01, UC-02) ====================
public class AdminLoginRequest
{
    [Required(ErrorMessage = "Vui lòng nhập tên đăng nhập.")]
    public string Username { get; set; } = string.Empty;

    [Required(ErrorMessage = "Vui lòng nhập mật khẩu.")]
    [DataType(DataType.Password)]
    public string Password { get; set; } = string.Empty;

    public string? ReturnUrl { get; set; }
}

public class AdminLoginResponse
{
    public string AccessToken { get; set; } = string.Empty;
    public string MaTaiKhoan { get; set; } = string.Empty;
    public string HoTen { get; set; } = string.Empty;
    public string EmailTruong { get; set; } = string.Empty;
    public string PhongBan { get; set; } = string.Empty;
    public string? MaKhoa { get; set; }
    public List<string> Roles { get; set; } = new();
    public List<string> Permissions { get; set; } = new();
}

public class ChangePasswordRequest
{
    [Required] public string CurrentPassword { get; set; } = string.Empty;
    [Required] public string NewPassword { get; set; } = string.Empty;
    [Required] public string ConfirmPassword { get; set; } = string.Empty;
}

public class ForgotPasswordOtpRequest
{
    [Required(ErrorMessage = "Vui lòng nhập mã tài khoản.")]
    public string MaTaiKhoan { get; set; } = string.Empty;

    [Required(ErrorMessage = "Vui lòng nhập email trường (@stu.edu.vn).")]
    [EmailAddress]
    public string EmailTruong { get; set; } = string.Empty;
}

public class ForgotPasswordResetRequest
{
    [Required] public string MaTaiKhoan { get; set; } = string.Empty;
    [Required] public string OtpCode { get; set; } = string.Empty;
    [Required] public string NewPassword { get; set; } = string.Empty;
    [Required] public string ConfirmPassword { get; set; } = string.Empty;
}

// ==================== NOTIFICATIONS PDF (UC-05) ====================
public class NotificationItemDto
{
    public int MaThongBao { get; set; }
    public string TieuDe { get; set; } = string.Empty;
    public string CapThongBao { get; set; } = "Cấp Trường";
    public string? MaKhoa { get; set; }
    public string NguoiDang { get; set; } = string.Empty;
    public string FilePdfGuid { get; set; } = string.Empty;
    public string FileUrl { get; set; } = string.Empty;
    public string FilePdfName { get; set; } = string.Empty;
    public string FileSizeText { get; set; } = "1.2 MB";
    public bool CoGhimTin { get; set; }
    public string TrangThai { get; set; } = "Hiển thị";
    public string NgayDang { get; set; } = string.Empty;
}

public class CreateNotificationRequest
{
    [Required(ErrorMessage = "Vui lòng nhập tiêu đề thông báo.")]
    [MaxLength(250)]
    public string TieuDe { get; set; } = string.Empty;
    public bool CoGhimTin { get; set; }
    public IFormFile? PdfFile { get; set; }
}

public class EditNotificationRequest
{
    public int MaThongBao { get; set; }
    [Required, MaxLength(250)] public string TieuDe { get; set; } = string.Empty;
    public bool CoGhimTin { get; set; }
    public IFormFile? PdfFile { get; set; }
}

// ==================== STUDENTS & PARTIAL COMMIT (UC-08, UC-11) ====================
public class StudentRecordDto
{
    public string MaSV { get; set; } = string.Empty;
    public string HoTen { get; set; } = string.Empty;
    public string EmailTruong { get; set; } = string.Empty;
    public string NgaySinh { get; set; } = string.Empty;
    public string GioiTinh { get; set; } = "Nam";
    public string SoDienThoai { get; set; } = "0901234567";
    public string SoCCCD { get; set; } = string.Empty;
    public string NoiSinh { get; set; } = "TP. Hồ Chí Minh";
    public string DiaChiThuongTru { get; set; } = "180 Cao Lỗ, P.4, Q.8, TP.HCM";
    public string? AnhTheGuid { get; set; }
    public string? AnhTheUrl { get; set; }
    public string MaLopHC { get; set; } = string.Empty;
    public string MaNganh { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = string.Empty;
    public string NienKhoa { get; set; } = string.Empty;
    public string MaCTK { get; set; } = string.Empty;
    public string TrangThaiHocVu { get; set; } = "Đang học";
    public string TrangThaiTaiKhoan { get; set; } = "Đang hoạt động"; // Chưa cấp TK | Chờ IT cấp TK | Đang hoạt động
    public int TinChiTichLuy { get; set; }
    public decimal CpaToanKhoa { get; set; }
    public decimal TongNgayCTXH { get; set; }
    public bool CoDatTienTN { get; set; }
    public bool CoKhoaCongHocPhi { get; set; }
}

public class CreateStudentRequest
{
    [Required] public string MaSV { get; set; } = string.Empty;
    [Required] public string HoTen { get; set; } = string.Empty;
    [Required] public string EmailTruong { get; set; } = string.Empty;
    [Required] public string NgaySinh { get; set; } = "2006-05-15";
    [Required] public string SoCCCD { get; set; } = string.Empty;
    [Required] public string MaLopHC { get; set; } = "D26_TH01";
    public string GioiTinh { get; set; } = "Nam";
    public string SoDienThoai { get; set; } = string.Empty;
    public string NoiSinh { get; set; } = "TP. Hồ Chí Minh";
    public string DiaChiThuongTru { get; set; } = string.Empty;
    public string? AnhTheBase64 { get; set; }
    public string? AnhTheFileName { get; set; }
}

public class UpdateStudentRequest
{
    [Required] public string MaSV { get; set; } = string.Empty;
    [Required] public string HoTen { get; set; } = string.Empty;
    [Required] public string NgaySinh { get; set; } = string.Empty;
    public string GioiTinh { get; set; } = "Nam";
    public string SoDienThoai { get; set; } = string.Empty;
    [Required] public string MaLopHC { get; set; } = string.Empty;
    public string NoiSinh { get; set; } = string.Empty;
    public string DiaChiThuongTru { get; set; } = string.Empty;
    public string? AnhTheBase64 { get; set; }
    public string? AnhTheFileName { get; set; }
}

public class ImportErrorRowDto
{
    public int RowNumber { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public string ErrorCode { get; set; } = string.Empty;
    public string Reason { get; set; } = string.Empty;
}

public class ImportPartialResultDto
{
    public string FileName { get; set; } = string.Empty;
    public int TotalRows { get; set; }
    public int SuccessRows { get; set; }
    public int ErrorRows { get; set; }
    public int SkippedDuplicates { get; set; }
    public string? ErrorReportFileGuid { get; set; }
    public string? ErrorReportFileUrl { get; set; }
    public List<ImportErrorRowDto> Errors { get; set; } = new();
}

// ==================== MASTER DATA (UC-12 – UC-18) ====================
public class LecturerRecordDto
{
    public string MaGV { get; set; } = string.Empty;
    public string HoTen { get; set; } = string.Empty;
    public string EmailTruong { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = "CNTT";
    public string HocVi { get; set; } = "Thạc sĩ";
    public string TrangThaiGV { get; set; } = "Đang giảng dạy";
    public string TrangThaiTaiKhoan { get; set; } = "Đang hoạt động"; // Chưa cấp TK | Chờ IT cấp TK | Đang hoạt động
}

public class FacultyDto
{
    public string MaKhoa { get; set; } = string.Empty;
    public string MaSoKhoa { get; set; } = string.Empty;
    public string TenKhoa { get; set; } = string.Empty;
    public string EmailKhoa { get; set; } = string.Empty;
    public string DienThoai { get; set; } = "028-3850-5520";
    public string TrangThai { get; set; } = "Đang áp dụng";
}

public class MajorDto
{
    public string MaNganh { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = string.Empty;
    public string TenNganh { get; set; } = string.Empty;
    public string BacHeDaoTao { get; set; } = "Đại học chính quy";
    public string KyHieuBacHe { get; set; } = "DH";
    public decimal ThoiGianToiDa { get; set; } = 7.0m;
    public string TrangThai { get; set; } = "Đang áp dụng";
}

public class AdminClassDto
{
    public string MaLopHC { get; set; } = string.Empty;
    public string TenLopHC { get; set; } = string.Empty;
    public string MaNganh { get; set; } = string.Empty;
    public string NienKhoa { get; set; } = string.Empty;
    public string MaCVHT { get; set; } = string.Empty;
    public string TenCVHT { get; set; } = string.Empty;
    public string NgayHieuLucCVHT { get; set; } = string.Empty;
    public string TrangThai { get; set; } = "Đang hoạt động";
}

public class RoomDto
{
    public string MaPhong { get; set; } = string.Empty;
    public string TenPhong { get; set; } = string.Empty;
    public int SucChuaToiDa { get; set; }
    public string LoaiPhong { get; set; } = "Lý thuyết";
    public string TrangThai { get; set; } = "Đang sử dụng";
}

public class HolidayDto
{
    public string MaKyNghi { get; set; } = string.Empty;
    public string MaHocKy { get; set; } = "HK1_2627";
    public string TenNgayLe { get; set; } = string.Empty;
    public string TuNgay { get; set; } = string.Empty;
    public string DenNgay { get; set; } = string.Empty;
}

public class CourseDto
{
    public string MaMonHoc { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = "CNTT";
    public int SoTinChi { get; set; } = 3;
    public int SoTietLT { get; set; } = 30;
    public int SoTietTH { get; set; } = 15;
    public decimal HeSoHocPhi { get; set; } = 1.00m;
    public int TyTrongQT { get; set; } = 20;
    public int TyTrongGK { get; set; } = 30;
    public int TyTrongCK { get; set; } = 50;
    public string FileDeCuong { get; set; } = string.Empty;
    public string? FileDeCuongPDF { get; set; }
    public string? FileDeCuongUrl { get; set; }
    public string TrangThai { get; set; } = "Đang áp dụng";
}

public class SemesterDto
{
    public string MaHocKy { get; set; } = string.Empty;
    public string NamHoc { get; set; } = string.Empty;
    public string LoaiKy { get; set; } = "Chính";
    public string NgayBatDau { get; set; } = string.Empty;
    public string NgayKetThuc { get; set; } = string.Empty;
    public string NgayChotSoDK { get; set; } = string.Empty;
    public string NgayHanChotHocPhi { get; set; } = string.Empty;
    public string DotChinhStart { get; set; } = "2026-11-10T08:00";
    public string DotChinhEnd { get; set; } = "2026-11-20T17:00";
    public string DotDieuChinhStart { get; set; } = "2026-11-24T08:00";
    public string DotDieuChinhEnd { get; set; } = "2026-11-30T17:00";
    public string TrangThaiDotDK { get; set; } = "Mở đăng ký chính thức";
    public bool DaChotSoCongNo => TrangThaiDotDK == "Đã khóa sổ đăng ký";
}

public class MasterDataViewModel
{
    public List<LecturerRecordDto> Lecturers { get; set; } = new();
    public List<FacultyDto> Faculties { get; set; } = new();
    public List<MajorDto> Majors { get; set; } = new();
    public List<AdminClassDto> AdminClasses { get; set; } = new();
    public List<RoomDto> Rooms { get; set; } = new();
    public List<HolidayDto> Holidays { get; set; } = new();
    public List<CourseDto> Courses { get; set; } = new();
    public List<SemesterDto> Semesters { get; set; } = new();
}

// ==================== CURRICULUM & CERT CATALOG (UC-17, UC-18) ====================
public class CurriculumCourseItemDto
{
    public string MaCTK { get; set; } = string.Empty;
    public string MaMonHoc { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public int SoTinChi { get; set; } = 3;
    public int HocKyDuKien { get; set; } = 1;
    public string LoaiHocPhan { get; set; } = "Bắt buộc"; // Bắt buộc | Tự chọn
    public bool CoTienQuyetKL { get; set; }
    public bool CoMonThayTheTN { get; set; }
}

public class CurriculumVersionDto
{
    public string MaCTK { get; set; } = string.Empty;
    public string MaNganh { get; set; } = string.Empty;
    public string TenNganh { get; set; } = string.Empty;
    public string NienKhoaApDung { get; set; } = string.Empty;
    public int TongTinChiChuan { get; set; } = 135;
    public int TyLeTinChiTienTN { get; set; } = 80;
    public int SoTinChiNoToiDaTienTN { get; set; } = 8;
    [JsonPropertyName("cpaToiThieuTienTN")]
    public decimal CPA_ToiThieuTienTN { get; set; } = 2.00m;
    [JsonPropertyName("cpaToiThieuTN")]
    public decimal CPA_ToiThieuTN { get; set; } = 2.00m;
    [JsonPropertyName("soNgayCTXHToiThieu")]
    public decimal SoNgayCTXH_ToiThieu { get; set; } = 10.0m;
    public int SoSinhVienDangHoc { get; set; }
    public bool IsLockedByActiveStudents => SoSinhVienDangHoc > 0;
    public string TrangThai { get; set; } = "Đang áp dụng";
    public List<CurriculumCourseItemDto> Courses { get; set; } = new();
}

public class CloneCurriculumRequest
{
    [Required] public string SourceMaCTK { get; set; } = string.Empty;
    [Required] public string NewMaCTK { get; set; } = string.Empty;
    [Required] public string NewNienKhoa { get; set; } = string.Empty;
    public int TongTinChiChuan { get; set; } = 135;
    public int TyLeTinChiTienTN { get; set; } = 80;
    public int SoTinChiNoToiDaTienTN { get; set; } = 8;
    [JsonPropertyName("cpaToiThieuTienTN")]
    public decimal CPA_ToiThieuTienTN { get; set; } = 2.00m;
    [JsonPropertyName("cpaToiThieuTN")]
    public decimal CPA_ToiThieuTN { get; set; } = 2.00m;
    [JsonPropertyName("soNgayCTXHToiThieu")]
    public decimal SoNgayCTXH_ToiThieu { get; set; } = 10.0m;
}

public class CertCatalogDto
{
    public string MaLoaiCC { get; set; } = string.Empty;
    public string TenChungChi { get; set; } = string.Empty;
    public string MaNganh { get; set; } = string.Empty;
    public string NienKhoaApDung { get; set; } = string.Empty;
    public string LoaiCapPhat { get; set; } = "Quốc tế";
    public string DieuKienDat { get; set; } = string.Empty;
    public bool BatBuoc { get; set; } = true;
    public string TrangThai { get; set; } = "Đang áp dụng";
}

// ==================== PLANNING, MAKEUP & 2-PHASE REGISTRATION (UC-19 – UC-24) ====================
public class CourseSectionDto
{
    public string MaLHP { get; set; } = string.Empty;
    public string MaHocKy { get; set; } = "HK1_2627";
    public string MaMonHoc { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = "CNTT";
    public int SoTinChi { get; set; }
    public string MaGV { get; set; } = string.Empty;
    public string TenGV { get; set; } = string.Empty;
    public string MaPhong { get; set; } = string.Empty;
    public int SucChuaPhong { get; set; }
    public int Thu { get; set; }
    public int TietBD { get; set; }
    public int SoTiet { get; set; }
    public string TuanHoc { get; set; } = "1-15";
    public int SiSoHienTai { get; set; }
    public int SiSoToiThieu { get; set; } = 20;
    public int SiSoToiDa { get; set; } = 60;
    public string TrangThaiLHP { get; set; } = "Dự kiến";
}

public class CreateSectionRequest
{
    [Required] public string MaLHP { get; set; } = string.Empty;
    public string MaHocKy { get; set; } = "HK1_2627";
    [Required] public string MaMonHoc { get; set; } = "CS315";
    [Required] public string MaPhong { get; set; } = "C502";
    public int Thu { get; set; } = 4;
    public int TietBD { get; set; } = 7;
    public int SoTiet { get; set; } = 3;
    public string TuanHoc { get; set; } = "1-15";
    public int SiSoToiThieu { get; set; } = 20;
    public int SiSoToiDa { get; set; } = 50;
}

public class MakeupRequestDto
{
    public int MaPhieuDayBu { get; set; }
    public string MaLHP { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public string TenGV { get; set; } = string.Empty;
    public string BuoiNghi { get; set; } = string.Empty;
    public string NgayDayBu { get; set; } = string.Empty;
    public string TietHoc { get; set; } = string.Empty;
    public string MaPhongBu { get; set; } = string.Empty;
    public string LyDo { get; set; } = string.Empty;
    public string TrangThai { get; set; } = "Chờ duyệt dạy bù";
    public string? GhiChuDuyet { get; set; }
}

public class PlanningViewModel
{
    public List<RoomDto> Rooms { get; set; } = new();
    public List<LecturerRecordDto> Lecturers { get; set; } = new();
    public List<CourseDto> Courses { get; set; } = new();
    public List<SemesterDto> Semesters { get; set; } = new();
    public List<CourseSectionDto> Sections { get; set; } = new();
    public List<MakeupRequestDto> MakeupRequests { get; set; } = new();
    public SemesterDto CurrentSemester { get; set; } = new();
}

// ==================== FINANCE: VIETQR, FEE CONFIG (OPTIONAL BHTN), DEBTS, REFUNDS & PAYROLL ====================
public class FeeConfigDto
{
    public string MaHocKy { get; set; } = "HK1_2627";
    public bool IsLocked { get; set; }
    public decimal DonGiaTinChi { get; set; } = 650000m;
    public decimal PhiBHYT { get; set; } = 884520m;
    [JsonPropertyName("phiBHTN_TuNguyen")]
    public decimal PhiBHTN_TuNguyen { get; set; } = 150000m;
    public decimal DonGiaCoiThi { get; set; } = 120000m;
    public decimal DinhMucCuNhan { get; set; } = 140000m;
    public decimal DinhMucThacSi { get; set; } = 180000m;
    public decimal DinhMucTienSi { get; set; } = 250000m;
    public decimal DinhMucPGS { get; set; } = 320000m;
    public decimal DinhMucGS { get; set; } = 400000m;
}

public class VietQrQueueItemDto
{
    public long MaGiaoDichQR { get; set; }
    public long MaCongNo { get; set; }
    public string MaThamChieuQR { get; set; } = string.Empty;
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public string MaHocKy { get; set; } = "HK1_2627";
    public decimal CongNoHienTai { get; set; }
    public decimal SoTienKhaiBao { get; set; }
    public string CreatedAt { get; set; } = string.Empty;
    public bool NopDungHan { get; set; }
    public bool CoQuaHan24h { get; set; }
    public string ThoiGianChoLV { get; set; } = string.Empty;
    public string AnhBienLai { get; set; } = string.Empty;
    public string TrangThai { get; set; } = "Chờ đối soát";
    public string? MaGDNganHang { get; set; }
    public string? SoBienLai { get; set; }
    public string? LyDoTuChoi { get; set; }
}

public class ReconcileVietQrRequest
{
    public long MaGiaoDichQR { get; set; }
    public string Action { get; set; } = "CONFIRM_FULL";
    public string? MaGDNganHang { get; set; }
    public decimal SoTienThucNhan { get; set; }
    public string? LyDo { get; set; }
}

public class StudentDebtRecordDto
{
    public long MaCongNo { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public string MaHocKy { get; set; } = "HK1_2627";
    public decimal HocPhiTC { get; set; }
    public decimal PhiBHYT { get; set; }
    public bool CoDangKyBHTN { get; set; }
    public decimal PhiBHTN { get; set; }
    public decimal TienMienGiam { get; set; }
    public decimal KhauTruKyTruoc { get; set; }
    public decimal TongPhaiThu => Math.Max(0, HocPhiTC + PhiBHYT + (CoDangKyBHTN ? PhiBHTN : 0) - TienMienGiam - KhauTruKyTruoc);
    public decimal DaThanhToan { get; set; }
    public decimal ConNo => Math.Max(0, TongPhaiThu - DaThanhToan);
    public string TrangThaiCongNo { get; set; } = "Chờ thanh toán";
    public bool CoKhoaCongHocPhi { get; set; }
}

public class PolicyExemptionDto
{
    public int Id { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public string DienChinhSach { get; set; } = string.Empty;
    public decimal PhanTramMienGiam { get; set; }
    public decimal SoTienGiam { get; set; }
    public string LyDo { get; set; } = string.Empty;
    public string NguoiDuyetCTSV { get; set; } = string.Empty;
    public string NgayDuyet { get; set; } = string.Empty;
}

public class RefundRequestDto
{
    public int MaPhieuHoan { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLHPBiHuy { get; set; } = string.Empty;
    public decimal SoTienHoan { get; set; }
    public string TrangThai { get; set; } = "Chờ Kế toán xử lý";
    public string? GhiChu { get; set; }
}

public class PayrollSummaryDto
{
    public string MaGV { get; set; } = string.Empty;
    public string HoTen { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = "CNTT";
    public string MaHocKy { get; set; } = "HK1_2627";
    public string HocVi { get; set; } = string.Empty;
    public int TongTietThucDay { get; set; }
    public int TongCaCoiThi { get; set; }
    public decimal DonGiaTiet { get; set; }
    public decimal ThanhTien { get; set; }
}

public class FinanceViewModel
{
    public List<VietQrQueueItemDto> VietQrQueue { get; set; } = new();
    public FeeConfigDto FeeConfig { get; set; } = new();
    public List<FeeConfigDto> FeeConfigs { get; set; } = new();
    public List<SemesterDto> Semesters { get; set; } = new();
    public List<FacultyDto> Faculties { get; set; } = new();
    public List<StudentDebtRecordDto> Debts { get; set; } = new();
    public List<PolicyExemptionDto> PolicyExemptions { get; set; } = new();
    public List<RefundRequestDto> Refunds { get; set; } = new();
    public List<PayrollSummaryDto> Payrolls { get; set; } = new();
}

// ==================== EXAMS COORDINATION & GRADE APPEALS (UC-33 – UC-37) ====================
public class ExamNominationDto
{
    public string MaLHP { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = "CNTT";
    public string GvCoiThiDeCu { get; set; } = string.Empty;
    public string GvChamThiDeCu { get; set; } = string.Empty;
    public string GvPhucKhaoDeCu { get; set; } = string.Empty;
    public List<string> NominatedGraderCodes { get; set; } = new();
    public bool DaBanGiaoDeThi { get; set; }
}

public class ExamBagAdminDto
{
    public string MaTuiBaiThi { get; set; } = string.Empty;
    public string MaLHP { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public string PhongThi { get; set; } = string.Empty;
    public string NgayCaThi { get; set; } = string.Empty;
    public string CanBoCoiThi1 { get; set; } = "ThS. Nguyễn Minh Tâm";
    public string CanBoCoiThi2 { get; set; } = "ThS. Lê Hoàng Nam";
    public int TongBaiThi { get; set; }
    public int SoSvCamThi { get; set; }
    public int SoSvCamKetHocPhi { get; set; }
    public string MaGVCham { get; set; } = string.Empty;
    public string TenGVCham { get; set; } = string.Empty;
    public string TrangThaiTui { get; set; } = "Mới tạo túi";
}

public class GradeAppealDto
{
    public int MaDonPK { get; set; }
    public long MaDK_KQHT { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLHP { get; set; } = string.Empty;
    public string TenMonHoc { get; set; } = string.Empty;
    public string MaKhoa { get; set; } = "CNTT";
    public string SoPhachAnDanh { get; set; } = string.Empty;
    public decimal DiemCu { get; set; }
    public decimal? DiemMoi { get; set; }
    public string LyDoPhucKhao { get; set; } = string.Empty;
    public string NgayNop { get; set; } = string.Empty;
    public string TrangThaiPK { get; set; } = "Chờ chấm phúc khảo";
    public string? GhiChuKetQua { get; set; }
}

public class CreateGradeUnlockRequest
{
    [Required] public string MaSV { get; set; } = string.Empty;
    [Required] public string MaLHP { get; set; } = string.Empty;
    [Required] public string LoaiDiemSua { get; set; } = "CK"; // QT | GK | CK
    public decimal DiemCu { get; set; }
    public decimal DiemDeXuat { get; set; }
    [Required] public string LyDo { get; set; } = string.Empty;
    public int? MaDonPK { get; set; }
    public List<string> FileNames { get; set; } = new();
}

public class ExamsViewModel
{
    public List<ExamNominationDto> Nominations { get; set; } = new();
    public List<ExamBagAdminDto> ExamBags { get; set; } = new();
    public List<GradeAppealDto> GradeAppeals { get; set; } = new();
    public List<CourseSectionDto> Sections { get; set; } = new();
    public List<LecturerRecordDto> Lecturers { get; set; } = new();
}

// ==================== APPROVALS (SoD) ====================
public class ApprovalRequestDto
{
    public int MaToTrinh { get; set; }
    public string LoaiToTrinh { get; set; } = string.Empty;
    public string TieuDe { get; set; } = string.Empty;
    public string DoiTuong { get; set; } = string.Empty;
    public string ChiTietCu { get; set; } = string.Empty;
    public string ChiTietDeXuat { get; set; } = string.Empty;
    public string LyDo { get; set; } = string.Empty;
    public string? SoQuyetDinh { get; set; }
    public string NguoiLap { get; set; } = string.Empty;
    public string? NguoiDuyetTPDT { get; set; }
    public string? NguoiDuyetBGH { get; set; }
    public List<string> MinhChungFiles { get; set; } = new();
    public string TrangThai { get; set; } = "Chờ Trưởng P.ĐT duyệt";
    public string CreatedAt { get; set; } = string.Empty;
}

// ==================== CTSV (UC-26, UC-38, UC-39) ====================
public class DrlPeriodConfigDto
{
    public string MaHocKy { get; set; } = "HK1_2627";
    public bool DaKhoiTaoSan70 { get; set; } = true;
    public string HanCuTru { get; set; } = "2026-10-15";
    public string HanCap1SV { get; set; } = "2026-12-10";
    public string HanCap2CVHT { get; set; } = "2026-12-20";
    public string HanCap3CTSV { get; set; } = "2026-12-30";
}

public class DisciplineStudentDto
{
    public int MaPhieuDRL { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public int DiemSan { get; set; } = 70;
    public bool KqSHCD { get; set; } = true;
    public bool KqKhamSK { get; set; } = true;
    public bool DaKhaiBaoCuTru { get; set; } = true;
    public string LoaiCuTru { get; set; } = "Ngoại trú";
    public string DiaChiCuTru { get; set; } = string.Empty;
    public string AnhVNeID { get; set; } = string.Empty;
    public int DiemTruMuc2 => (KqSHCD ? 0 : 10) + (KqKhamSK ? 0 : 5) + (DaKhaiBaoCuTru ? 0 : 10);
    public int DiemCongMuc3 { get; set; }
}

public class BhytQueueDto
{
    public int MaHoSoBHYT { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public string MaSoBHXH { get; set; } = string.Empty;
    public string AnhTheBHYT { get; set; } = string.Empty;
    public string TrangThai { get; set; } = "Chờ CTSV duyệt";
    public string? LyDoTuChoi { get; set; }
}

public class DrlLevel3Dto
{
    public int MaPhieuDRL { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLopHC { get; set; } = string.Empty;
    public int Muc1_HocTap { get; set; } = 18;
    public int Muc2_NoiQuy { get; set; } = 25;
    public int Muc3_HoatDong { get; set; } = 16;
    public int Muc4_CongDan { get; set; } = 22;
    public int Muc5_CanBoThanhTich { get; set; } = 5;
    public int DiemC1 { get; set; }
    public int? DiemC2 { get; set; }
    public int? DiemC3 { get; set; }
    public string XepLoai { get; set; } = "—";
    public string TrangThaiDRL { get; set; } = "Chờ CTSV chốt";
}

public class CtsvActivityDto
{
    public string MaHoatDong { get; set; } = string.Empty;
    public string TenHoatDong { get; set; } = string.Empty;
    public string NgayToChuc { get; set; } = string.Empty;
    public int DiemCongM3 { get; set; } = 4;
    public decimal SoNgayCTXH { get; set; } = 1.0m;
    public int SoSvThamGia { get; set; }
}

public class CtsvViewModel
{
    public DrlPeriodConfigDto PeriodConfig { get; set; } = new();
    public List<DisciplineStudentDto> DisciplineList { get; set; } = new();
    public List<DrlLevel3Dto> DrlQueue { get; set; } = new();
    public List<BhytQueueDto> BhytQueue { get; set; } = new();
    public List<PolicyExemptionDto> PolicyExemptions { get; set; } = new();
    public List<CtsvActivityDto> Activities { get; set; } = new();
}

// ==================== GRADUATION, THESIS, CERTS & ACADEMIC EVAL (UC-40 – UC-43) ====================
public class ThesisBatchDto
{
    public int MaKhoaLuan { get; set; }
    public int NamToChuc { get; set; }
    public int DotSo { get; set; } // 1..12 (mặc định T5 & T11)
    public string NgayMoMacDinh { get; set; } = "05-01";
    public string TenDot { get; set; } = string.Empty;
    public string NgayMoDKDeTai { get; set; } = string.Empty;
    public string HanNopLuanVan { get; set; } = string.Empty;
    public string NgayBaoVeDuKien { get; set; } = string.Empty;
    public string TrangThai { get; set; } = "Đang mở";
}

public class ThesisRegistrationAdminDto
{
    public int Id { get; set; }
    public int MaKhoaLuan { get; set; }
    public string TenDot { get; set; } = string.Empty;
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string TenDeTai { get; set; } = string.Empty;
    public string GvHuongDan { get; set; } = string.Empty;
    public string GvPhanBien { get; set; } = string.Empty;
    public string HoiDong { get; set; } = string.Empty;
    public bool? CoChoPhepBaoVe { get; set; }
    public decimal? DiemGVHD { get; set; }
    public decimal? DiemGVPB { get; set; }
    public decimal? DiemHoiDong { get; set; }
    public decimal? DiemTongKetKL { get; set; }
    public string? DiemChu { get; set; }
    public decimal? DiemHe4 { get; set; }
    public string TrangThaiKhoaLuan { get; set; } = "Đã giao đề tài";
}

public class GraduationEvalRowDto
{
    public int MaHoSoTN { get; set; }
    public int NamXetTN { get; set; }
    public string MaDotXetTN { get; set; } = "DOT_TN_2027_01";
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaCTK { get; set; } = string.Empty;
    public string NienKhoa { get; set; } = string.Empty;
    public bool DK1_TinChi { get; set; }
    public string DK1_Text { get; set; } = string.Empty;
    public bool DK2_MonVaCPA { get; set; }
    public string DK2_Text { get; set; } = string.Empty;
    public bool DK3_CTXH { get; set; }
    public string DK3_Text { get; set; } = string.Empty;
    public bool DK4_ChungChi { get; set; }
    public string DK4_Text { get; set; } = string.Empty;
    public bool DuDieuKien => DK1_TinChi && DK2_MonVaCPA && DK3_CTXH && DK4_ChungChi;
    public string KetLuan { get; set; } = string.Empty;
    public string XepLoaiTN { get; set; } = "—";
    public string? SoHieuVanBang { get; set; }
    public string LyDoChuaDat { get; set; } = string.Empty;
    public string NguongApDungJSON { get; set; } = string.Empty;
    public string TrangThaiHoSo { get; set; } = "Chờ TP.ĐT thẩm định";
}

public class PendingCertificateDto
{
    public int MaCC_SV { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string TenChungChi { get; set; } = string.Empty;
    public string SoHieu { get; set; } = string.Empty;
    public string KetQua { get; set; } = string.Empty;
    public string FileScan { get; set; } = string.Empty;
    public string TrangThaiCC { get; set; } = "Chờ duyệt";
    public string? LyDoTuChoi { get; set; }
}

public class InternalCertificateIssueDto
{
    public int MaCC_SV { get; set; }
    public string MaSV { get; set; } = string.Empty;
    public string HoTenSV { get; set; } = string.Empty;
    public string MaLoaiCC { get; set; } = string.Empty;
    public string TenChungChi { get; set; } = string.Empty;
    public string SoHieuChungChi { get; set; } = string.Empty;
    public string NgayCap { get; set; } = string.Empty;
    public string TrangThaiCC { get; set; } = "Đã cấp phát";
}

public class AcademicEvalSummaryDto
{
    public string MaLoai { get; set; } = string.Empty; // ACADEMIC_WARNING | DISMISSAL | SCHOLARSHIP | PRE_GRADUATION
    public string LoaiXet { get; set; } = string.Empty;
    public string PhamVi { get; set; } = string.Empty;
    public int SoLuongDat { get; set; }
    public string CapDuyet { get; set; } = string.Empty;
    public string LanChayCuoi { get; set; } = string.Empty;
    public List<string> PreviewStudents { get; set; } = new();
}

public class GraduationViewModel
{
    public int NamXetTN { get; set; } = 2027;
    public string MaDotXetTN { get; set; } = "DOT_TN_2027_01";
    public List<GraduationEvalRowDto> GradEvals { get; set; } = new();
    public List<ThesisBatchDto> ThesisBatches { get; set; } = new();
    public List<ThesisRegistrationAdminDto> ThesisRegs { get; set; } = new();
    public List<PendingCertificateDto> PendingCerts { get; set; } = new();
    public List<InternalCertificateIssueDto> InternalCerts { get; set; } = new();
    public List<CertCatalogDto> InternalCertTypes { get; set; } = new();
    public List<AcademicEvalSummaryDto> AcademicEvals { get; set; } = new();
    public List<SemesterDto> Semesters { get; set; } = new();
    public List<LecturerRecordDto> Lecturers { get; set; } = new();
}

// ==================== SYSTEM ADMIN (UC-03, UC-04, UC-06, UC-07) ====================
public class PendingAccountProvisionDto
{
    public string MaTaiKhoan { get; set; } = string.Empty;
    public string HoTen { get; set; } = string.Empty;
    public string EmailTruong { get; set; } = string.Empty;
    public string DoiTuong { get; set; } = "Sinh viên";
    public string DonViLop { get; set; } = string.Empty;
    public string NguonYeuCau { get; set; } = "Tự động phát hiện";
    public string TrangThai { get; set; } = "Chờ cấp tài khoản";
}

public class StaffAccountDto
{
    public string MaCBNV { get; set; } = string.Empty;
    public string HoTen { get; set; } = string.Empty;
    public string EmailTruong { get; set; } = string.Empty;
    public string PhongBan { get; set; } = string.Empty;
    public string ChucDanh { get; set; } = string.Empty;
    public string? MaKhoa { get; set; }
    public List<string> Roles { get; set; } = new();
    public string TrangThaiCongTac { get; set; } = "Đang công tác";
    public string TrangThaiTK { get; set; } = "Đang hoạt động";
}

public class PermissionItemDto
{
    public string MaQuyen { get; set; } = string.Empty;
    public string TenQuyen { get; set; } = string.Empty;
    public string NhomPhanHe { get; set; } = string.Empty;
}

public class RoleSummaryDto
{
    public string MaRole { get; set; } = string.Empty;
    public string TenVaiTro { get; set; } = string.Empty;
    public string MoTa { get; set; } = string.Empty;
    public int SoQuyenGan { get; set; }
    public int SoTaiKhoan { get; set; }
    public string TrangThai { get; set; } = "Đang áp dụng";
    public List<string> AssignedPermissions { get; set; } = new();
}

public class AuditLogDto
{
    public long MaLog { get; set; }
    public string ThoiGian { get; set; } = string.Empty;
    public string NguoiThucHien { get; set; } = string.Empty;
    public string? NguoiPheDuyet { get; set; }
    public string NghiepVu { get; set; } = string.Empty;
    public string BangTacDong { get; set; } = string.Empty;
    public string DuLieuCu { get; set; } = string.Empty;
    public string DuLieuMoi { get; set; } = string.Empty;
    public string LyDo { get; set; } = string.Empty;
}

public class MigrationStepStatusDto
{
    public int StepNumber { get; set; }
    public string Name { get; set; } = string.Empty;
    public string Owner { get; set; } = string.Empty;
    public string OwnerRole { get; set; } = "ROLE_DAOTAO_CV";
    public int LoadedRecords { get; set; }
    public string Status { get; set; } = "Hoàn tất – Khớp 100%";
    public string LastImportedFile { get; set; } = string.Empty;
}

public class BackupRecordDto
{
    public int Id { get; set; }
    public string TenBanSaoLuu { get; set; } = string.Empty;
    public string LoaiSaoLuu { get; set; } = string.Empty;
    public string ThoiGian { get; set; } = string.Empty;
    public string DungLuong { get; set; } = string.Empty;
    public string NguoiThucHien { get; set; } = string.Empty;
}

public class SystemAdminViewModel
{
    public List<PendingAccountProvisionDto> PendingAccounts { get; set; } = new();
    public List<StaffAccountDto> Staffs { get; set; } = new();
    public List<LecturerRecordDto> Lecturers { get; set; } = new();
    public List<RoleSummaryDto> Roles { get; set; } = new();
    public List<PermissionItemDto> AllPermissions { get; set; } = new();
    public List<AuditLogDto> AuditLogs { get; set; } = new();
    public bool MigrationLocked { get; set; }
    public bool CpaReconciled { get; set; } = true;
    public bool TpdtApprovedMigration { get; set; }
    public string? SoBienBanNghiemThu { get; set; }
    public List<MigrationStepStatusDto> MigrationSteps { get; set; } = new();
    public List<BackupRecordDto> Backups { get; set; } = new();
}

// ==================== EXECUTIVE BI DASHBOARD (UC-44) ====================
public class Kpi1AcademicDto
{
    public int TotalStudents { get; set; }
    public int TotalActiveStudents { get; set; }
    public int TotalLecturers { get; set; }
    public int TotalOpenSections { get; set; }
    public Dictionary<string, int> StudentStatusDistribution { get; set; } = new();
    public Dictionary<string, int> LockedGradeDistribution { get; set; } = new();
    public int TotalLockedGrades { get; set; }
    public int GraduationTotalEvaluated { get; set; }
    public int GraduationPassedCount { get; set; }
    public decimal GraduationPassRate { get; set; }
}

public class Kpi2FinanceDto
{
    public decimal ConfirmedRevenueVnd { get; set; }
    public decimal ConfirmedRevenueBillion { get; set; }
    public int ConfirmedTransactionsCount { get; set; }
    public decimal TotalReceivableVnd { get; set; }
    public decimal TotalRemainingDebtVnd { get; set; }
    public decimal CollectionPercent { get; set; }
    public int FeeLockedStudents { get; set; }
    public int PendingTransactions { get; set; }
    public int Overdue24hTransactions { get; set; }
}

public class Kpi3CtsvDto
{
    public Dictionary<string, int> Drl6LevelDistribution { get; set; } = new();
    public int TotalLockedDrl { get; set; }
    public int BhytApprovedCount { get; set; }
    public int BhytPendingCount { get; set; }
    public int PolicyExemptionCount { get; set; }
    public decimal AverageCtxhDays { get; set; }
}

public class DashboardBiViewModel
{
    public string SelectedSemester { get; set; } = "HK1_2627";
    public string SelectedFaculty { get; set; } = "ALL";
    public string SelectedCohort { get; set; } = "ALL";
    public bool ShowAcademicBlock { get; set; } = true;
    public bool ShowFinanceBlock { get; set; } = true;
    public bool ShowCtsvBlock { get; set; } = true;
    public List<SemesterDto> Semesters { get; set; } = new();
    public List<FacultyDto> Faculties { get; set; } = new();
    public Kpi1AcademicDto? Kpi1Academic { get; set; }
    public Kpi2FinanceDto? Kpi2Finance { get; set; }
    public Kpi3CtsvDto? Kpi3Ctsv { get; set; }
    public int TotalActiveStudents { get; set; }
    public int TotalLecturers { get; set; }
    public int TotalOpenSections { get; set; }
    public decimal ConfirmedRevenueBillion { get; set; }
    public decimal CollectionPercent { get; set; }
    public int FeeLockedStudents { get; set; }
    public int Overdue24hTransactions { get; set; }
    public int PendingTransactions { get; set; }
    public int PendingApprovalsTpdt { get; set; }
    public int PendingDecisionsBgh { get; set; }
    public int PendingAccountProvisions { get; set; }
    public decimal GraduationPassRate { get; set; }
    public int BhytApprovedCount { get; set; }
    public int PolicyExemptionCount { get; set; }
    public List<ApprovalRequestDto> BghPendingDecisions { get; set; } = new();
    public List<AuditLogDto> RecentAudits { get; set; } = new();
}
