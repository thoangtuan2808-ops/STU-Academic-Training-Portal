using System.Text;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// NOTI-01: Toàn bộ 7 vai trò Admin đều có quyền Xem Thông báo PDF Cấp Trường
[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU,ROLE_ADMIN_IT,ROLE_KETOAN,ROLE_CTSV")]
public class NotificationsController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public NotificationsController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "school")
    {
        var isGvk = User.IsInRole("ROLE_GIAOVUKHOA");
        var maKhoa = isGvk ? User.FindFirst("MaKhoa")?.Value : null;
        var res = await _api.GetNotificationsAsync(maKhoa);
        ViewBag.ActiveTab = tab;
        ViewBag.CapThongBaoLocked = isGvk ? "Cấp Khoa" : "Cấp Trường";
        ViewBag.MaKhoaLocked = maKhoa;
        return View(res.Data ?? new List<NotificationItemDto>());
    }

    [HttpPost]
    [Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> Create(CreateNotificationRequest model)
    {
        var isGvk = User.IsInRole("ROLE_GIAOVUKHOA");
        if (!ModelState.IsValid)
        {
            TempData["Error"] = "Vui lòng nhập tiêu đề thông báo hợp lệ.";
            return RedirectToAction("Index", new { tab = isGvk ? "faculty" : "school" });
        }

        if (model.PdfFile == null || model.PdfFile.Length == 0)
        {
            TempData["Error"] = "Vui lòng đính kèm tệp văn bản thông báo định dạng .pdf (<= 10MB).";
            return RedirectToAction("Index", new { tab = isGvk ? "faculty" : "school" });
        }

        var pdfPayload = await UploadFilePayload.FromFormFileAsync(model.PdfFile);
        if (pdfPayload == null)
        {
            TempData["Error"] = "Tệp PDF đính kèm không hợp lệ.";
            return RedirectToAction("Index", new { tab = isGvk ? "faculty" : "school" });
        }

        var cap = isGvk ? "Cấp Khoa" : "Cấp Trường";
        var maKhoa = isGvk ? User.FindFirst("MaKhoa")?.Value : null;
        var actor = User.Identity?.Name ?? "";

        var res = await _api.CreateNotificationAsync(actor, cap, maKhoa, model.TieuDe, model.CoGhimTin, pdfPayload);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = isGvk ? "faculty" : "school" });
    }

    [HttpPost]
    [Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> Update(EditNotificationRequest model, string tab = "school")
    {
        var pdfPayload = await UploadFilePayload.FromFormFileAsync(model.PdfFile);
        var res = await _api.UpdateNotificationAsync(User.Identity?.Name ?? "", model.MaThongBao, model.TieuDe, model.CoGhimTin, pdfPayload);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab });
    }

    [HttpPost]
    [Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> ToggleVisibility(int id, string tab = "school")
    {
        var res = await _api.ToggleNotificationStatusAsync(User.Identity?.Name ?? "", id);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab });
    }

    // API-017: Mở trực tiếp tệp văn bản PDF thật từ Private Storage qua Java Core API
    [HttpGet]
    public async Task<IActionResult> ViewPdf(string? guid = null, string? fileName = null)
    {
        var target = !string.IsNullOrWhiteSpace(guid) ? guid.Trim() : fileName?.Trim();
        if (string.IsNullOrWhiteSpace(target))
        {
            TempData["Error"] = "Không xác định được tệp PDF cần xem.";
            return RedirectToAction("Index");
        }

        var res = await _api.DownloadFileByGuidAsync(target);
        if (!res.Success || res.Bytes.Length == 0)
        {
            if (res.HttpStatus == 401)
                return RedirectToAction("Login", "Auth", new { reason = "timeout" });
            TempData["Error"] = string.IsNullOrWhiteSpace(res.Message) ? "Không thể tải tệp PDF từ kho lưu trữ." : res.Message;
            return RedirectToAction("Index");
        }

        var downloadName = string.IsNullOrWhiteSpace(res.FileName) ? (fileName ?? target) : res.FileName;
        Response.Headers["Content-Disposition"] = $"inline; filename=\"{downloadName.Replace("\"", "")}\"";
        Response.Headers["X-Content-Type-Options"] = "nosniff";
        return File(res.Bytes, string.IsNullOrWhiteSpace(res.ContentType) ? "application/pdf" : res.ContentType);
    }
}
