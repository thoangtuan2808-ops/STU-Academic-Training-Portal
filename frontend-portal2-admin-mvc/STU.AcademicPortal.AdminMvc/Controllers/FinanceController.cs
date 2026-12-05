using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// FIN-01..03: Mở quyền Xem cho BGH, TP.ĐT & CV.PĐT; thao tác ghi chỉ dành cho ROLE_KETOAN
// Miễn giảm chính sách (CTSV-02) đã được chuyển hẳn sang CtsvController
[Authorize(Roles = "ROLE_KETOAN,ROLE_BANGIAMHIEU,ROLE_DAOTAO_TRUONG,ROLE_DAOTAO_CV")]
public class FinanceController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public FinanceController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "vietqr", string? maHocKy = null, string? maKhoa = null)
    {
        var res = await _api.GetFinanceDataAsync(maHocKy, maKhoa);
        var vm = res.Data ?? new FinanceViewModel();
        ViewBag.ActiveTab = tab;
        ViewBag.SelectedHocKy = maHocKy ?? vm.FeeConfig.MaHocKy;
        ViewBag.SelectedKhoa = maKhoa ?? "ALL";
        return View(vm);
    }

    [HttpPost, Authorize(Roles = "ROLE_KETOAN")]
    public async Task<IActionResult> Reconcile(ReconcileVietQrRequest request)
    {
        var res = await _api.ReconcileVietQrAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "vietqr" });
    }

    [HttpPost, Authorize(Roles = "ROLE_KETOAN")]
    public async Task<IActionResult> SaveFeeConfig(FeeConfigDto config)
    {
        var res = await _api.SaveFeeConfigAsync(User.Identity?.Name ?? "", config);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "fees", maHocKy = config.MaHocKy });
    }

    [HttpPost, Authorize(Roles = "ROLE_KETOAN")]
    public async Task<IActionResult> ProcessRefund(int maPhieuHoan, string hinhThuc, string ghiChu)
    {
        var res = await _api.ProcessRefundAsync(User.Identity?.Name ?? "", maPhieuHoan, hinhThuc, ghiChu ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "refunds" });
    }

    [HttpGet, Authorize(Roles = "ROLE_KETOAN,ROLE_BANGIAMHIEU,ROLE_DAOTAO_TRUONG")]
    public async Task<IActionResult> ExportPayrollXlsx(string? maHocKy = null, string? maKhoa = null)
    {
        var bin = await _api.DownloadPayrollXlsxAsync(maHocKy, maKhoa);
        if (!bin.Success || bin.Bytes.Length == 0)
        {
            TempData["Error"] = string.IsNullOrWhiteSpace(bin.Message) ? "Không thể xuất bảng quyết toán thù lao." : bin.Message;
            return RedirectToAction("Index", new { tab = "refunds", maHocKy, maKhoa });
        }
        var hkTag = string.IsNullOrWhiteSpace(maHocKy) || maHocKy == "ALL" ? "TatCaHK" : maHocKy;
        return File(bin.Bytes, SimpleXlsxHelper.ContentType,
            string.IsNullOrWhiteSpace(bin.FileName) ? $"BangQuyetToanThuLao_{hkTag}.xlsx" : bin.FileName);
    }
}
