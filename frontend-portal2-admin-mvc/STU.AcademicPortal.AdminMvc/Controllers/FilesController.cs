using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

/// <summary>
/// Authorized BFF proxy for Private Storage files (/api/v1/files/{guid}) and Electronic Receipt PDFs (BM-FIN-01.pdf).
/// Attaches the server-side Bearer JWT via JavaCoreApiClient so browser links never expose raw JWTs.
/// </summary>
[Authorize]
public class FilesController : Controller
{
    private readonly IJavaCoreApiClient _api;

    public FilesController(IJavaCoreApiClient api) => _api = api;

    [HttpGet("/Files/Get/{*guid}")]
    public async Task<IActionResult> Get(string guid)
    {
        if (string.IsNullOrWhiteSpace(guid))
            return BadRequest("Thiếu định danh tệp cần tải.");

        var res = await _api.DownloadFileByGuidAsync(guid.Trim());
        if (!res.Success || res.Bytes.Length == 0)
        {
            if (res.HttpStatus == 401)
                return RedirectToAction("Login", "Auth", new { reason = "timeout" });
            return StatusCode(res.HttpStatus >= 400 ? res.HttpStatus : 404,
                string.IsNullOrWhiteSpace(res.Message) ? "Không tìm thấy hoặc không có quyền truy cập tệp này." : res.Message);
        }

        var safeName = string.IsNullOrWhiteSpace(res.FileName) ? Path.GetFileName(guid) : res.FileName;
        var disposition = res.Inline ? "inline" : "attachment";
        Response.Headers["Content-Disposition"] = $"{disposition}; filename=\"{safeName.Replace("\"", "")}\"";
        Response.Headers["X-Content-Type-Options"] = "nosniff";
        return File(res.Bytes, string.IsNullOrWhiteSpace(res.ContentType) ? "application/octet-stream" : res.ContentType);
    }

    [HttpGet("/Files/ReceiptPdf/{maCongNo:long}")]
    public async Task<IActionResult> ReceiptPdf(long maCongNo)
    {
        var res = await _api.DownloadReceiptPdfAsync(maCongNo);
        if (!res.Success || res.Bytes.Length == 0)
        {
            if (res.HttpStatus == 401)
                return RedirectToAction("Login", "Auth", new { reason = "timeout" });
            TempData["Error"] = string.IsNullOrWhiteSpace(res.Message)
                ? $"Chưa có biên lai điện tử BM-FIN-01.pdf cho mã công nợ #{maCongNo}."
                : res.Message;
            return RedirectToAction("Index", "Finance");
        }

        var fileName = string.IsNullOrWhiteSpace(res.FileName) ? $"BM-FIN-01_{maCongNo}.pdf" : res.FileName;
        Response.Headers["Content-Disposition"] = $"inline; filename=\"{fileName.Replace("\"", "")}\"";
        Response.Headers["X-Content-Type-Options"] = "nosniff";
        return File(res.Bytes, "application/pdf");
    }
}
