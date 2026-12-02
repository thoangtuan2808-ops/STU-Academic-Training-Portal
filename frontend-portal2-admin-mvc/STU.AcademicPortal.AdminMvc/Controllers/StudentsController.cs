using System.Text.Json;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU,ROLE_CTSV,ROLE_KETOAN")]
public class StudentsController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public StudentsController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string? keyword = null, string? trangThai = "ALL")
    {
        var res = await _api.GetStudentsAsync(keyword, trangThai);
        var list = res.Data ?? new List<StudentRecordDto>();
        ViewBag.Keyword = keyword;
        ViewBag.TrangThai = trangThai;
        ViewBag.PendingAccountCount = list.Count(s => s.TrangThaiTaiKhoan == "Chưa cấp TK");
        if (TempData["ImportResultJson"] is string json)
        {
            ViewBag.ImportResult = JsonSerializer.Deserialize<ImportPartialResultDto>(json);
            TempData.Keep("ImportResultJson");
        }
        return View(list);
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Create(CreateStudentRequest request)
    {
        var res = await _api.CreateStudentAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Update(UpdateStudentRequest request)
    {
        var res = await _api.UpdateStudentAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }

    // VAL-11: Import Excel chuẩn .xlsx (OOXML) + Partial Commit
    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ImportPartialCommit(IFormFile? xlsxFile)
    {
        var actor = User.Identity?.Name ?? "";
        var rows = new List<CreateStudentRequest>();
        string fileName = xlsxFile?.FileName ?? "DanhSach_TanSinhVien_K26_CNTT.xlsx";

        if (xlsxFile != null && xlsxFile.Length > 0)
        {
            if (xlsxFile.Length > 10 * 1024 * 1024)
            {
                TempData["Error"] = "ERR-FILE-002: Tệp Excel vượt quá dung lượng tối đa 10MB.";
                return RedirectToAction("Index");
            }
            using var ms = new MemoryStream();
            await xlsxFile.CopyToAsync(ms);
            try
            {
                var parsed = SimpleXlsxHelper.ReadFirstSheetRows(ms.ToArray(), skipHeader: true);
                if (parsed.Count > 5000)
                {
                    TempData["Error"] = "ERR-FILE-002: Tệp Excel vượt quá giới hạn tối đa 5.000 dòng/lần nạp.";
                    return RedirectToAction("Index");
                }
                foreach (var cols in parsed)
                {
                    if (cols.Length >= 6)
                    {
                        rows.Add(new CreateStudentRequest
                        {
                            MaSV = cols[0], HoTen = cols[1], EmailTruong = cols[2],
                            NgaySinh = cols[3], SoCCCD = cols[4], MaLopHC = cols[5]
                        });
                    }
                }
            }
            catch (InvalidDataException ex)
            {
                TempData["Error"] = "ERR-FILE-001: " + ex.Message;
                return RedirectToAction("Index");
            }
        }
        else
        {
            // Mẫu dữ liệu thử nhanh khi bấm nút Import không đính kèm tệp
            rows.AddRange(new[]
            {
                new CreateStudentRequest { MaSV = "DH52600101", HoTen = "Trần Minh Quân", EmailTruong = "dh52600101@stu.edu.vn", NgaySinh = "2008-04-10", SoCCCD = "079208001122", MaLopHC = "D26_TH01" },
                new CreateStudentRequest { MaSV = "DH42600102", HoTen = "Nguyễn Hải Nam", EmailTruong = "dh42600102@stu.edu.vn", NgaySinh = "2008-06-20", SoCCCD = "079208001133", MaLopHC = "D26_TH01" },
                new CreateStudentRequest { MaSV = "DH52600103", HoTen = "Lê Ngọc Trâm", EmailTruong = "dh52600103@stu.edu.vn", NgaySinh = "2008-08-12", SoCCCD = "079308001144", MaLopHC = "D26_TH01" },
                new CreateStudentRequest { MaSV = "DH52600104", HoTen = "Phạm Văn Hoàng", EmailTruong = "dh52600104@stu.edu.vn", NgaySinh = "2008-09-01", SoCCCD = "079205001234", MaLopHC = "D26_TH01" }
            });
        }

        var res = await _api.ImportStudentsPartialCommitAsync(actor, fileName, rows);
        if (res.Success && res.Data != null)
        {
            TempData["ImportResultJson"] = JsonSerializer.Serialize(res.Data);
            TempData["Success"] = res.Message;
        }
        else TempData["Error"] = res.Message;
        return RedirectToAction("Index");
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public IActionResult DownloadErrorReport()
    {
        if (TempData["ImportResultJson"] is not string json) return RedirectToAction("Index");
        TempData.Keep("ImportResultJson");
        var data = JsonSerializer.Deserialize<ImportPartialResultDto>(json);
        var bytes = SimpleXlsxHelper.CreateXlsxBytes(
            "BaoCaoDongLoi",
            new[] { "DongExcel", "MaSV", "MaLopHC", "MaLoi", "NguyenNhanLoi" },
            (data?.Errors ?? new()).Select(e => new[] { e.RowNumber.ToString(), e.MaSV, e.MaLopHC, e.ErrorCode, e.Reason }));
        return File(bytes, SimpleXlsxHelper.ContentType, "BaoCaoDongLoi.xlsx");
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public IActionResult DownloadTemplate()
    {
        var bytes = SimpleXlsxHelper.CreateXlsxBytes(
            "TanSinhVien",
            new[] { "MaSV", "HoTen", "EmailTruong", "NgaySinh", "SoCCCD", "MaLopHC" },
            new[]
            {
                new[] { "DH52600201", "Nguyễn Văn An", "dh52600201@stu.edu.vn", "2008-05-10", "079208009901", "D26_TH01" },
                new[] { "DH52600202", "Trần Thị Bình", "dh52600202@stu.edu.vn", "2008-07-15", "079308009902", "D26_TH01" }
            });
        return File(bytes, SimpleXlsxHelper.ContentType, "BieuMau_Import_TanSinhVien.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RequestStatusChange(string maSV, string newStatus, string soQuyetDinh, string lyDo, IFormFile? fileMinhChung)
    {
        var res = await _api.RequestStudentStatusChangeAsync(User.Identity?.Name ?? "", maSV, newStatus, soQuyetDinh, lyDo, fileMinhChung?.FileName);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> SendAccountProvisionRequest(string? ghiChu)
    {
        var res = await _api.SendAccountProvisionRequestAsync(User.Identity?.Name ?? "", "SINH_VIEN", ghiChu);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }
}
