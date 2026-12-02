using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// CTSV-01..03: Mở quyền Xem cho BGH & P.ĐT; toàn bộ thao tác ghi chỉ dành cho ROLE_CTSV
[Authorize(Roles = "ROLE_CTSV,ROLE_BANGIAMHIEU,ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG")]
public class CtsvController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public CtsvController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "discipline")
    {
        var res = await _api.GetCtsvDataAsync();
        ViewBag.ActiveTab = tab;
        return View(res.Data ?? new CtsvViewModel());
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> SavePeriodConfig(DrlPeriodConfigDto config)
    {
        var res = await _api.SaveDrlPeriodConfigAsync(User.Identity?.Name ?? "", config);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "discipline" });
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> InitFloor70(string maHocKy)
    {
        var res = await _api.InitFloor70Async(User.Identity?.Name ?? "", maHocKy);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "discipline" });
    }

    [HttpGet, Authorize(Roles = "ROLE_CTSV")]
    public IActionResult DownloadDisciplineTemplate()
    {
        var headers = new[] { "MaSV", "KetQua_SHCD (Dat/KhongDat)", "KetQua_KhamSK (Dat/KhongDat)" };
        var sampleRows = new[]
        {
            new[] { "DH52300001", "Dat", "Dat" },
            new[] { "DH52300048", "KhongDat", "Dat" },
            new[] { "DH52302228", "Dat", "KhongDat" }
        };
        var bytes = SimpleXlsxHelper.CreateXlsxBytes("SHCD_KhamSK", headers, sampleRows);
        return File(bytes, SimpleXlsxHelper.ContentType, "Mau_Import_SHCD_KhamSK.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> ImportDiscipline(IFormFile? xlsxFile)
    {
        if (xlsxFile == null || xlsxFile.Length == 0)
        {
            TempData["Error"] = "Vui lòng chọn tệp Excel (.xlsx) chứa kết quả Sinh hoạt công dân & Khám sức khỏe.";
            return RedirectToAction("Index", new { tab = "discipline" });
        }
        if (!xlsxFile.FileName.EndsWith(".xlsx", StringComparison.OrdinalIgnoreCase))
        {
            TempData["Error"] = "Hệ thống chỉ chấp nhận tệp Excel chuẩn OOXML (.xlsx).";
            return RedirectToAction("Index", new { tab = "discipline" });
        }

        using var ms = new MemoryStream();
        await xlsxFile.CopyToAsync(ms);
        List<string[]> rawRows;
        try
        {
            rawRows = SimpleXlsxHelper.ReadFirstSheetRows(ms.ToArray(), skipHeader: true);
        }
        catch (Exception ex)
        {
            TempData["Error"] = ex.Message;
            return RedirectToAction("Index", new { tab = "discipline" });
        }

        var parsed = new List<(string MaSV, bool Shcd, bool KhamSk)>();
        foreach (var cols in rawRows)
        {
            var msv = cols.ElementAtOrDefault(0)?.Trim() ?? "";
            if (string.IsNullOrWhiteSpace(msv)) continue;
            var shcdRaw = (cols.ElementAtOrDefault(1) ?? "Dat").Trim().ToLowerInvariant();
            var skRaw = (cols.ElementAtOrDefault(2) ?? "Dat").Trim().ToLowerInvariant();
            bool shcd = shcdRaw is "dat" or "đạt" or "1" or "true" or "co" or "có";
            bool sk = skRaw is "dat" or "đạt" or "1" or "true" or "co" or "có";
            parsed.Add((msv, shcd, sk));
        }

        var res = await _api.ImportDisciplineResultsAsync(User.Identity?.Name ?? "", xlsxFile.FileName, parsed);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "discipline" });
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> DecideBhyt(int maHoSo, bool approve, string? lyDoTuChoi)
    {
        var res = await _api.DecideBhytAsync(User.Identity?.Name ?? "", maHoSo, approve, lyDoTuChoi);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "bhyt" });
    }

    // CTSV-02 / API-063: Xét duyệt Miễn giảm học phí diện Chính sách (đã chuyển từ Tài chính sang CTSV)
    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> ApplyPolicyExemption(string maSV, string dienChinhSach, decimal phanTramMienGiam, string lyDo)
    {
        var res = await _api.ApplyPolicyExemptionAsync(User.Identity?.Name ?? "", maSV, dienChinhSach, phanTramMienGiam, lyDo);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "bhyt" });
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> LockDrlLevel3(int maPhieuDRL, int diemChot)
    {
        var res = await _api.LockDrlLevel3Async(User.Identity?.Name ?? "", maPhieuDRL, diemChot);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "drl" });
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> LockAllDrlLevel3(string maHocKy)
    {
        var res = await _api.LockAllDrlLevel3Async(User.Identity?.Name ?? "", maHocKy);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "drl" });
    }

    [HttpGet]
    public async Task<IActionResult> ExportDrlXlsx()
    {
        var res = await _api.GetCtsvDataAsync();
        var headers = new[] { "MaPhieuDRL", "MaSV", "HoTen", "MaLopHC", "M1_HocTap(0-20)", "M2_NoiQuy(0-25)", "M3_HoatDong(0-20)", "M4_CongDan(0-25)", "M5_CanBo(0-10)", "DiemC1", "DiemC2", "DiemC3", "XepLoai", "TrangThai" };
        var rows = (res.Data?.DrlQueue ?? new()).Select(d => new[]
        {
            d.MaPhieuDRL.ToString(), d.MaSV, d.HoTenSV, d.MaLopHC,
            d.Muc1_HocTap.ToString(), d.Muc2_NoiQuy.ToString(), d.Muc3_HoatDong.ToString(), d.Muc4_CongDan.ToString(), d.Muc5_CanBoThanhTich.ToString(),
            d.DiemC1.ToString(), d.DiemC2?.ToString() ?? "", d.DiemC3?.ToString() ?? "", d.XepLoai, d.TrangThaiDRL
        });
        var bytes = SimpleXlsxHelper.CreateXlsxBytes("BM-CTSV-01", headers, rows);
        return File(bytes, SimpleXlsxHelper.ContentType, "BM-CTSV-01_BangDiemRenLuyen_HK1_2627.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> CreateActivity(string maHoatDong, string tenHoatDong, string ngayToChuc, int diemCongM3, decimal soNgayCTXH)
    {
        var res = await _api.CreateCtsvActivityAsync(User.Identity?.Name ?? "", maHoatDong, tenHoatDong, ngayToChuc, diemCongM3, soNgayCTXH);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "activities" });
    }

    [HttpGet, Authorize(Roles = "ROLE_CTSV")]
    public IActionResult DownloadActivityTemplate()
    {
        var headers = new[] { "MaSV", "GhiChu" };
        var sampleRows = new[]
        {
            new[] { "DH52300001", "Tham gia đầy đủ" },
            new[] { "DH52300015", "Tham gia đầy đủ" },
            new[] { "DH52300048", "Tình nguyện viên" }
        };
        var bytes = SimpleXlsxHelper.CreateXlsxBytes("SV_ThamGia_HD", headers, sampleRows);
        return File(bytes, SimpleXlsxHelper.ContentType, "Mau_Import_SV_HoatDong.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_CTSV")]
    public async Task<IActionResult> ImportActivityParticipants(string maHoatDong, IFormFile? xlsxFile)
    {
        if (xlsxFile == null || xlsxFile.Length == 0)
        {
            TempData["Error"] = "Vui lòng chọn tệp Excel (.xlsx) danh sách sinh viên tham gia hoạt động.";
            return RedirectToAction("Index", new { tab = "activities" });
        }
        if (!xlsxFile.FileName.EndsWith(".xlsx", StringComparison.OrdinalIgnoreCase))
        {
            TempData["Error"] = "Hệ thống chỉ chấp nhận tệp Excel chuẩn OOXML (.xlsx).";
            return RedirectToAction("Index", new { tab = "activities" });
        }

        using var ms = new MemoryStream();
        await xlsxFile.CopyToAsync(ms);
        List<string[]> rawRows;
        try
        {
            rawRows = SimpleXlsxHelper.ReadFirstSheetRows(ms.ToArray(), skipHeader: true);
        }
        catch (Exception ex)
        {
            TempData["Error"] = ex.Message;
            return RedirectToAction("Index", new { tab = "activities" });
        }

        var maSvList = rawRows.Select(r => r.ElementAtOrDefault(0)?.Trim() ?? "").Where(s => !string.IsNullOrWhiteSpace(s)).ToList();
        var res = await _api.ImportActivityParticipantsAsync(User.Identity?.Name ?? "", maHoatDong, xlsxFile.FileName, maSvList);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "activities" });
    }
}
