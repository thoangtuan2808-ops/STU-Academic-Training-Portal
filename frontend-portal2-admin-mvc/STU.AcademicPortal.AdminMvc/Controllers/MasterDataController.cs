using System.Text.Json;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// PROF-03 & PLAN-01: Toàn bộ 7 vai trò Admin có quyền Xem; chỉ CV.PĐT (& GVK cho Đề cương) có quyền ghi
[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU,ROLE_KETOAN,ROLE_CTSV,ROLE_ADMIN_IT")]
public class MasterDataController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public MasterDataController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "lecturers")
    {
        var maKhoa = User.IsInRole("ROLE_GIAOVUKHOA") ? User.FindFirst("MaKhoa")?.Value : null;
        var res = await _api.GetMasterDataAsync(maKhoa);
        ViewBag.ActiveTab = tab;
        if (TempData["GvImportResultJson"] is string json)
        {
            ViewBag.GvImportResult = JsonSerializer.Deserialize<ImportPartialResultDto>(json);
            TempData.Keep("GvImportResultJson");
        }
        return View(res.Data ?? new MasterDataViewModel());
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateLecturer(string maGV, string hoTen, string email, string maKhoa, string hocVi)
    {
        var res = await _api.CreateLecturerAsync(User.Identity?.Name ?? "", maGV, hoTen, email, maKhoa, hocVi);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "lecturers" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> UpdateLecturer(LecturerRecordDto dto)
    {
        var res = await _api.UpdateLecturerAsync(User.Identity?.Name ?? "", dto);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "lecturers" });
    }

    // UC-12 / API-032: Import Excel (.xlsx) Giảng viên từ Phòng Nhân sự (Partial Commit + Upsert qua multipart thật)
    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ImportLecturers(IFormFile? xlsxFile)
    {
        if (xlsxFile == null || xlsxFile.Length == 0)
        {
            TempData["Error"] = "Vui lòng chọn tệp Excel (.xlsx) danh sách giảng viên trước khi Import.";
            return RedirectToAction("Index", new { tab = "lecturers" });
        }
        if (!xlsxFile.FileName.EndsWith(".xlsx", StringComparison.OrdinalIgnoreCase))
        {
            TempData["Error"] = "ERR-FILE-001: Hệ thống chỉ chấp nhận tệp Excel chuẩn OOXML (.xlsx).";
            return RedirectToAction("Index", new { tab = "lecturers" });
        }
        if (xlsxFile.Length > 5 * 1024 * 1024)
        {
            TempData["Error"] = "ERR-FILE-002: Tệp Excel Giảng viên vượt quá dung lượng tối đa 5MB.";
            return RedirectToAction("Index", new { tab = "lecturers" });
        }

        var payload = await UploadFilePayload.FromFormFileAsync(xlsxFile);
        var res = await _api.ImportLecturersPartialCommitAsync(User.Identity?.Name ?? "", payload!);
        if (res.Success && res.Data != null)
        {
            TempData["GvImportResultJson"] = JsonSerializer.Serialize(res.Data);
            TempData["Success"] = res.Message;
        }
        else TempData["Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "lecturers" });
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public IActionResult DownloadLecturerTemplate()
    {
        var bytes = SimpleXlsxHelper.CreateXlsxBytes(
            "GiangVien",
            new[] { "MaGV", "MaKhoa", "HoTen", "EmailTruong", "HocVi", "BoMon", "DienThoai", "TrangThaiGV" },
            new[]
            {
                new[] { "GV0325", "CNTT", "TS. Trần Văn Khoa", "khoa.tv@stu.edu.vn", "Tiến sĩ", "Kỹ thuật Phần mềm", "0909123456", "Đang giảng dạy" },
                new[] { "GV0326", "QTKD", "ThS. Lê Thị Hoa", "hoa.lt@stu.edu.vn", "Thạc sĩ", "Quản trị Doanh nghiệp", "0909654321", "Đang giảng dạy" }
            });
        return File(bytes, SimpleXlsxHelper.ContentType, "BieuMau_Import_GiangVien.xlsx");
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> DownloadLecturerErrorReport()
    {
        if (TempData["GvImportResultJson"] is not string json) return RedirectToAction("Index", new { tab = "lecturers" });
        TempData.Keep("GvImportResultJson");
        var data = JsonSerializer.Deserialize<ImportPartialResultDto>(json);
        if (!string.IsNullOrWhiteSpace(data?.ErrorReportFileGuid))
        {
            var bin = await _api.DownloadFileByGuidAsync(data.ErrorReportFileGuid);
            if (bin.Success && bin.Bytes.Length > 0)
                return File(bin.Bytes, SimpleXlsxHelper.ContentType, string.IsNullOrWhiteSpace(bin.FileName) ? "BaoCaoDongLoi_GiangVien.xlsx" : bin.FileName);
        }

        var bytes = SimpleXlsxHelper.CreateXlsxBytes(
            "BaoCaoDongLoi_GV",
            new[] { "DongExcel", "MaGV", "MaKhoa", "MaLoi", "NguyenNhanLoi" },
            (data?.Errors ?? new()).Select(e => new[] { e.RowNumber.ToString(), e.MaSV, e.MaLopHC, e.ErrorCode, e.Reason }));
        return File(bytes, SimpleXlsxHelper.ContentType, "BaoCaoDongLoi_GiangVien.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ToggleLecturerStatus(string maGV)
    {
        var res = await _api.ToggleLecturerStatusAsync(User.Identity?.Name ?? "", maGV);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "lecturers" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RequestLecturerAccounts()
    {
        var res = await _api.SendAccountProvisionRequestAsync(User.Identity?.Name ?? "", "GIANG_VIEN", "Đề nghị cấp tài khoản cho Giảng viên mới đồng bộ từ Phòng Nhân sự.");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "lecturers" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateFaculty(string maKhoa, string maSoKhoa, string tenKhoa, string emailKhoa)
    {
        var res = await _api.CreateFacultyAsync(User.Identity?.Name ?? "", maKhoa, maSoKhoa, tenKhoa, emailKhoa);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ToggleFacultyStatus(string maKhoa)
    {
        var res = await _api.ToggleFacultyStatusAsync(User.Identity?.Name ?? "", maKhoa);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateMajor(string maNganh, string maKhoa, string tenNganh, string bacHeDaoTao, string kyHieuBacHe, decimal thoiGianToiDa)
    {
        var res = await _api.CreateMajorAsync(User.Identity?.Name ?? "", maNganh, maKhoa, tenNganh, bacHeDaoTao, kyHieuBacHe, thoiGianToiDa);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ToggleMajorStatus(string maNganh)
    {
        var res = await _api.ToggleMajorStatusAsync(User.Identity?.Name ?? "", maNganh);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateAdminClass(string maLopHC, string tenLopHC, string maNganh, string nienKhoa, string maCVHT)
    {
        var res = await _api.CreateAdminClassAsync(User.Identity?.Name ?? "", maLopHC, tenLopHC, maNganh, nienKhoa, maCVHT);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ToggleAdminClassStatus(string maLopHC)
    {
        var res = await _api.ToggleAdminClassStatusAsync(User.Identity?.Name ?? "", maLopHC);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ChangeAdvisor(string maLopHC, string maCVHTMoi, string ngayHieuLuc, string lyDo)
    {
        var res = await _api.ChangeClassAdvisorAsync(User.Identity?.Name ?? "", maLopHC, maCVHTMoi, ngayHieuLuc, lyDo);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "org" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateRoom(string maPhong, string tenPhong, int sucChuaToiDa, string loaiPhong)
    {
        var res = await _api.CreateRoomAsync(User.Identity?.Name ?? "", maPhong, tenPhong, sucChuaToiDa, loaiPhong);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "rooms" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> UpdateRoom(string maPhong, int sucChuaToiDa, string trangThai)
    {
        var res = await _api.UpdateRoomAsync(User.Identity?.Name ?? "", maPhong, sucChuaToiDa, trangThai);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "rooms" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateHoliday(string maHocKy, string maKyNghi, string tenNgayLe, string tuNgay, string denNgay)
    {
        var res = await _api.CreateHolidayAsync(User.Identity?.Name ?? "", maHocKy, maKyNghi, tenNgayLe, tuNgay, denNgay);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "rooms" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> DeleteHoliday(string maHocKy, string maKyNghi)
    {
        var res = await _api.DeleteHolidayAsync(User.Identity?.Name ?? "", maHocKy, maKyNghi);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "rooms" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateCourse(CourseDto dto)
    {
        var res = await _api.CreateCourseAsync(User.Identity?.Name ?? "", dto);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "courses" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> UpdateCourseSyllabus(string maMonHoc, int tyTrongQT, int tyTrongGK, int tyTrongCK, IFormFile? syllabusFile)
    {
        UploadFilePayload? pdfPayload = null;
        if (syllabusFile != null && syllabusFile.Length > 0)
        {
            if (syllabusFile.Length > 10 * 1024 * 1024)
            {
                TempData["Error"] = "ERR-FILE-002: Tệp Đề cương PDF vượt quá giới hạn tối đa 10MB.";
                return RedirectToAction("Index", new { tab = "courses" });
            }
            pdfPayload = await UploadFilePayload.FromFormFileAsync(syllabusFile);
        }
        var res = await _api.UpdateCourseSyllabusAsync(User.Identity?.Name ?? "", maMonHoc, tyTrongQT, tyTrongGK, tyTrongCK, pdfPayload);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "courses" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ToggleCourseStatus(string maMonHoc)
    {
        var res = await _api.ToggleCourseStatusAsync(User.Identity?.Name ?? "", maMonHoc);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "courses" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateSemester(SemesterDto dto)
    {
        var res = await _api.CreateSemesterAsync(User.Identity?.Name ?? "", dto);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "semesters" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> UpdateSemesterDeadline(string maHocKy, string ngayHanChot, string lyDo)
    {
        var res = await _api.UpdateSemesterTuitionDeadlineAsync(User.Identity?.Name ?? "", maHocKy, ngayHanChot, lyDo);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "semesters" });
    }
}
