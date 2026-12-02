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
        var res = await _api.GetFinanceDataAsync(maHocKy, maKhoa);
        var headers = new[] { "MaGV", "HoTen", "MaKhoa", "MaHocKy", "HocVi", "TongTietThucDay", "TongCaCoiThi", "DonGiaTiet(VND)", "ThanhTien(VND)" };
        var rows = (res.Data?.Payrolls ?? new()).Select(p => new[]
        {
            p.MaGV, p.HoTen, p.MaKhoa, p.MaHocKy, p.HocVi,
            p.TongTietThucDay.ToString(), p.TongCaCoiThi.ToString(),
            p.DonGiaTiet.ToString("0"), p.ThanhTien.ToString("0")
        });
        var bytes = SimpleXlsxHelper.CreateXlsxBytes("QuyetToanThuLao", headers, rows);
        var hkTag = string.IsNullOrWhiteSpace(maHocKy) || maHocKy == "ALL" ? "TatCaHK" : maHocKy;
        return File(bytes, SimpleXlsxHelper.ContentType, $"BangQuyetToanThuLao_{hkTag}.xlsx");
    }
}
