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

    // VAL-11: Import Excel chuẩn .xlsx (OOXML) + Partial Commit qua multipart/form-data thật tới Java Core API
    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ImportPartialCommit(IFormFile? xlsxFile)
    {
        if (xlsxFile == null || xlsxFile.Length == 0)
        {
            TempData["Error"] = "Vui lòng chọn tệp Excel (.xlsx) danh sách tân sinh viên trước khi Import.";
            return RedirectToAction("Index");
        }
        if (!xlsxFile.FileName.EndsWith(".xlsx", StringComparison.OrdinalIgnoreCase))
        {
            TempData["Error"] = "ERR-FILE-001: Hệ thống chỉ chấp nhận tệp Excel chuẩn OOXML (.xlsx).";
            return RedirectToAction("Index");
        }
        if (xlsxFile.Length > 10 * 1024 * 1024)
        {
            TempData["Error"] = "ERR-FILE-002: Tệp Excel vượt quá dung lượng tối đa 10MB.";
            return RedirectToAction("Index");
        }

        var payload = await UploadFilePayload.FromFormFileAsync(xlsxFile);
        var res = await _api.ImportStudentsPartialCommitAsync(User.Identity?.Name ?? "", payload!);
        if (res.Success && res.Data != null)
        {
            TempData["ImportResultJson"] = JsonSerializer.Serialize(res.Data);
            TempData["Success"] = res.Message;
        }
        else TempData["Error"] = res.Message;
        return RedirectToAction("Index");
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> DownloadErrorReport()
    {
        if (TempData["ImportResultJson"] is not string json) return RedirectToAction("Index");
        TempData.Keep("ImportResultJson");
        var data = JsonSerializer.Deserialize<ImportPartialResultDto>(json);
        if (!string.IsNullOrWhiteSpace(data?.ErrorReportFileGuid))
        {
            var bin = await _api.DownloadFileByGuidAsync(data.ErrorReportFileGuid);
            if (bin.Success && bin.Bytes.Length > 0)
                return File(bin.Bytes, SimpleXlsxHelper.ContentType, string.IsNullOrWhiteSpace(bin.FileName) ? "BaoCaoDongLoi.xlsx" : bin.FileName);
        }

        var bytes = SimpleXlsxHelper.CreateXlsxBytes(
            "BaoCaoDongLoi",
            new[] { "DongExcel", "MaSV", "MaLopHC", "MaLoi", "NguyenNhanLoi" },
            (data?.Errors ?? new()).Select(e => new[] { e.RowNumber.ToString(), e.MaSV, e.MaLopHC, e.ErrorCode, e.Reason }));
        return File(bytes, SimpleXlsxHelper.ContentType, "BaoCaoDongLoi.xlsx");
    }

    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> DownloadTemplate()
    {
        var bin = await _api.DownloadStudentImportTemplateAsync();
        if (!bin.Success || bin.Bytes.Length == 0)
        {
            TempData["Error"] = string.IsNullOrWhiteSpace(bin.Message) ? "Không thể tải tệp biểu mẫu từ máy chủ." : bin.Message;
            return RedirectToAction("Index");
        }
        return File(bin.Bytes, SimpleXlsxHelper.ContentType, string.IsNullOrWhiteSpace(bin.FileName) ? "MauImport_TanSinhVien_STU.xlsx" : bin.FileName);
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RequestStatusChange(string maSV, string newStatus, string soQuyetDinh, string lyDo, IFormFile? fileMinhChung)
    {
        var evidence = await UploadFilePayload.FromFormFileAsync(fileMinhChung);
        var res = await _api.RequestStudentStatusChangeAsync(User.Identity?.Name ?? "", maSV, newStatus, soQuyetDinh, lyDo, evidence);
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
