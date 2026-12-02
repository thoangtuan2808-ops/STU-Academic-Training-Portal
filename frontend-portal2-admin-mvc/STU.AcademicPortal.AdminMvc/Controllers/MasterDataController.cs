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

    // UC-12 / API-032: Import Excel (.xlsx) Giảng viên từ Phòng Nhân sự (Partial Commit + Upsert)
    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ImportLecturers(IFormFile? xlsxFile)
    {
        var rows = new List<LecturerRecordDto>();
        string fileName = xlsxFile?.FileName ?? "DanhMuc_GiangVien_PhongNhanSu.xlsx";

        if (xlsxFile != null && xlsxFile.Length > 0)
        {
            if (xlsxFile.Length > 5 * 1024 * 1024)
            {
                TempData["Error"] = "ERR-FILE-002: Tệp Excel Giảng viên vượt quá dung lượng tối đa 5MB.";
                return RedirectToAction("Index", new { tab = "lecturers" });
            }
            using var ms = new MemoryStream();
            await xlsxFile.CopyToAsync(ms);
            try
            {
                var parsed = SimpleXlsxHelper.ReadFirstSheetRows(ms.ToArray(), skipHeader: true);
                if (parsed.Count > 1000)
                {
                    TempData["Error"] = "ERR-FILE-002: Tệp Excel Giảng viên vượt quá 1.000 dòng/lần nạp.";
                    return RedirectToAction("Index", new { tab = "lecturers" });
                }
                foreach (var cols in parsed)
                {
                    if (cols.Length >= 5)
                        rows.Add(new LecturerRecordDto { MaGV = cols[0], HoTen = cols[1], EmailTruong = cols[2], MaKhoa = cols[3], HocVi = cols[4] });
                }
            }
            catch (InvalidDataException ex)
            {
                TempData["Error"] = "ERR-FILE-001: " + ex.Message;
                return RedirectToAction("Index", new { tab = "lecturers" });
            }
        }
        else
        {
            rows.AddRange(new[]
            {
                new LecturerRecordDto { MaGV = "GV0321", HoTen = "TS. Nguyễn Hoàng Long", EmailTruong = "long.nh@stu.edu.vn", MaKhoa = "CNTT", HocVi = "Tiến sĩ" },
                new LecturerRecordDto { MaGV = "GV0322", HoTen = "ThS. Võ Minh Trí", EmailTruong = "tri.vm@gmail.com", MaKhoa = "CNTT", HocVi = "Thạc sĩ" },
                new LecturerRecordDto { MaGV = "GV0142", HoTen = "TS. Nguyễn Minh Tâm", EmailTruong = "tam.nm@stu.edu.vn", MaKhoa = "CNTT", HocVi = "Tiến sĩ" }
            });
        }

        var res = await _api.ImportLecturersPartialCommitAsync(User.Identity?.Name ?? "", fileName, rows);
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
            new[] { "MaGV", "HoTen", "EmailTruong", "MaKhoa", "HocVi" },
            new[]
            {
                new[] { "GV0325", "TS. Trần Văn Khoa", "khoa.tv@stu.edu.vn", "CNTT", "Tiến sĩ" },
                new[] { "GV0326", "ThS. Lê Thị Hoa", "hoa.lt@stu.edu.vn", "QTKD", "Thạc sĩ" }
            });
        return File(bytes, SimpleXlsxHelper.ContentType, "BieuMau_Import_GiangVien.xlsx");
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public IActionResult DownloadLecturerErrorReport()
    {
        if (TempData["GvImportResultJson"] is not string json) return RedirectToAction("Index", new { tab = "lecturers" });
        TempData.Keep("GvImportResultJson");
        var data = JsonSerializer.Deserialize<ImportPartialResultDto>(json);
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
    public async Task<IActionResult> DeleteHoliday(string maKyNghi)
    {
        var res = await _api.DeleteHolidayAsync(User.Identity?.Name ?? "", maKyNghi);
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
        if (syllabusFile != null && syllabusFile.Length > 0)
        {
            if (syllabusFile.Length > 10 * 1024 * 1024)
            {
                TempData["Error"] = "ERR-FILE-002: Tệp Đề cương PDF vượt quá giới hạn tối đa 10MB.";
                return RedirectToAction("Index", new { tab = "courses" });
            }
            var header = new byte[5];
            using var s = syllabusFile.OpenReadStream();
            _ = await s.ReadAsync(header.AsMemory(0, 5));
            if (!(header[0] == 0x25 && header[1] == 0x50 && header[2] == 0x44 && header[3] == 0x46 && header[4] == 0x2D))
            {
                TempData["Error"] = "ERR-FILE-001: Tệp Đề cương không đúng định dạng .pdf hợp lệ (sai Magic Bytes %PDF-).";
                return RedirectToAction("Index", new { tab = "courses" });
            }
        }
        var res = await _api.UpdateCourseSyllabusAsync(User.Identity?.Name ?? "", maMonHoc, tyTrongQT, tyTrongGK, tyTrongCK, syllabusFile?.FileName);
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
