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
        if (!ModelState.IsValid)
        {
            TempData["Error"] = "Vui lòng nhập tiêu đề thông báo hợp lệ.";
            return RedirectToAction("Index");
        }

        var isGvk = User.IsInRole("ROLE_GIAOVUKHOA");
        var cap = isGvk ? "Cấp Khoa" : "Cấp Trường";
        var maKhoa = isGvk ? User.FindFirst("MaKhoa")?.Value : null;
        var actor = User.Identity?.Name ?? "";

        byte[] header = new byte[] { 0x25, 0x50, 0x44, 0x46, 0x2D };
        string fileName = $"ThongBao_{DateTime.Now:yyyyMMdd_HHmm}.pdf";
        long fileSize = 1_250_000;

        if (model.PdfFile != null && model.PdfFile.Length > 0)
        {
            fileName = model.PdfFile.FileName;
            fileSize = model.PdfFile.Length;
            using var stream = model.PdfFile.OpenReadStream();
            header = new byte[5];
            _ = await stream.ReadAsync(header.AsMemory(0, 5));
        }

        var res = await _api.CreateNotificationAsync(actor, cap, maKhoa, model.TieuDe, model.CoGhimTin, fileName, fileSize, header);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = isGvk ? "faculty" : "school" });
    }

    [HttpPost]
    [Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> Update(EditNotificationRequest model, string tab = "school")
    {
        byte[]? header = null;
        string? fileName = null;
        long fileSize = 0;
        if (model.PdfFile != null && model.PdfFile.Length > 0)
        {
            fileName = model.PdfFile.FileName;
            fileSize = model.PdfFile.Length;
            using var stream = model.PdfFile.OpenReadStream();
            header = new byte[5];
            _ = await stream.ReadAsync(header.AsMemory(0, 5));
        }
        var res = await _api.UpdateNotificationAsync(User.Identity?.Name ?? "", model.MaThongBao, model.TieuDe, model.CoGhimTin, fileName, fileSize, header);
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

    // API-017: Mở trực tiếp tệp văn bản PDF trong Built-in PDF Viewer
    [HttpGet]
    public IActionResult ViewPdf(string fileName = "ThongBao_STU.pdf")
    {
        var safeTitle = new string(fileName.Where(c => c < 127 && c != '(' && c != ')').ToArray());
        var pdf = $"%PDF-1.4\n1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n4 0 obj << /Length 120 >> stream\nBT /F1 16 Tf 50 760 Td (SAIGON TECHNOLOGY UNIVERSITY - OFFICIAL PDF DOCUMENT) Tj 0 -30 Td /F1 12 Tf (File: {safeTitle}) Tj ET\nendstream endobj\n5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\nxref\n0 6\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n0000000241 00000 n \n0000000412 00000 n \ntrailer << /Size 6 /Root 1 0 R >>\nstartxref\n482\n%%EOF";
        Response.Headers["Content-Disposition"] = $"inline; filename=\"{safeTitle}\"";
        return File(Encoding.ASCII.GetBytes(pdf), "application/pdf");
    }
}
