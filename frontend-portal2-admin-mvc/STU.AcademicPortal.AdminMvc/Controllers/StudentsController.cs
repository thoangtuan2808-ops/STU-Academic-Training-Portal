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

    private const long MaxAvatarBytes = 2L * 1024 * 1024;
    private static readonly HashSet<string> AllowedAvatarExtensions = new(StringComparer.OrdinalIgnoreCase)
    {
        ".jpg", ".jpeg", ".png"
    };

    private static async Task<(bool Ok, string? Error, string? Base64, string? FileName)> TryReadAvatarAsync(IFormFile? anhTheFile)
    {
        if (anhTheFile == null || anhTheFile.Length == 0)
            return (true, null, null, null);

        var ext = Path.GetExtension(anhTheFile.FileName ?? string.Empty);
        if (!AllowedAvatarExtensions.Contains(ext))
            return (false, "ERR-FILE-001: Ảnh thẻ sinh viên chỉ chấp nhận định dạng ảnh .jpg, .jpeg hoặc .png.", null, null);

        if (anhTheFile.Length > MaxAvatarBytes)
            return (false, "ERR-FILE-002: Ảnh thẻ sinh viên vượt quá dung lượng tối đa 2MB.", null, null);

        var payload = await UploadFilePayload.FromFormFileAsync(anhTheFile);
        if (payload == null || payload.Bytes.Length < 4)
            return (false, "ERR-FILE-001: Tệp ảnh thẻ sinh viên không hợp lệ hoặc bị rỗng.", null, null);

        var b = payload.Bytes;
        bool isJpeg = b[0] == 0xFF && b[1] == 0xD8 && b[2] == 0xFF;
        bool isPng = b.Length >= 8 && b[0] == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47
                     && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A;
        if ((ext.Equals(".png", StringComparison.OrdinalIgnoreCase) && !isPng)
            || (!ext.Equals(".png", StringComparison.OrdinalIgnoreCase) && !isJpeg))
        {
            return (false, "ERR-FILE-001: Tệp ảnh thẻ không đúng định dạng JPEG/PNG thật (sai chữ ký Magic Bytes).", null, null);
        }

        return (true, null, Convert.ToBase64String(payload.Bytes), Path.GetFileName(payload.FileName));
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Create(CreateStudentRequest request, IFormFile? anhTheFile)
    {
        var avatar = await TryReadAvatarAsync(anhTheFile);
        if (!avatar.Ok)
        {
            TempData["Error"] = avatar.Error;
            return RedirectToAction("Index");
        }
        request.AnhTheBase64 = avatar.Base64;
        request.AnhTheFileName = avatar.FileName;

        var res = await _api.CreateStudentAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Update(UpdateStudentRequest request, IFormFile? anhTheFile)
    {
        var avatar = await TryReadAvatarAsync(anhTheFile);
        if (!avatar.Ok)
        {
            TempData["Error"] = avatar.Error;
            return RedirectToAction("Index");
        }
        request.AnhTheBase64 = avatar.Base64;
        request.AnhTheFileName = avatar.FileName;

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
