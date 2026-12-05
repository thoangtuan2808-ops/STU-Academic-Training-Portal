using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// EXAM-01..04: Mở quyền Xem cho Ban Giám hiệu theo Ma trận RBAC
[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU")]
public class ExamsController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public ExamsController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "bags")
    {
        bool isGvk = User.IsInRole("ROLE_GIAOVUKHOA");
        var maKhoa = isGvk ? User.FindFirst("MaKhoa")?.Value : null;
        var res = await _api.GetExamsDataAsync(maKhoa);

        // Giáo vụ Khoa chỉ vào tab Đề cử và tab Phúc khảo (ẩn tab Dọc phách bảo mật)
        if (isGvk && tab == "bags") tab = "nominations";
        ViewBag.ActiveTab = tab;
        return View(res.Data ?? new ExamsViewModel());
    }

    [HttpPost, Authorize(Roles = "ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> SaveNominations(string maLHP, List<string> coiThiCodes, List<string> chamThiCodes, List<string> phucKhaoCodes)
    {
        var res = await _api.SaveExamNominationsAsync(User.Identity?.Name ?? "", maLHP, coiThiCodes, chamThiCodes, phucKhaoCodes);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "nominations" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateBagFromEligibility(string maLHP, string phongThi, string ngayCaThi, string cbct1, string cbct2)
    {
        var res = await _api.RunEligibilityAndCreateBagAsync(User.Identity?.Name ?? "", maLHP, phongThi, ngayCaThi, cbct1 ?? "", cbct2 ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "bags" });
    }

    [HttpPost, Authorize(Roles = "ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> ConfirmPaperHandover(string maLHP)
    {
        var res = await _api.ConfirmPaperHandoverAsync(User.Identity?.Name ?? "", maLHP);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "nominations" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> GeneratePhachAndAssign(string maTui, string maGVCham)
    {
        var res = await _api.GeneratePhachAndAssignAsync(User.Identity?.Name ?? "", maTui, maGVCham);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "bags" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> MergeAndPublish(string maTui)
    {
        var res = await _api.MergeAndPublishBagAsync(User.Identity?.Name ?? "", maTui);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "bags" });
    }

    // BM-EXAM-01: Xuất Danh sách Phòng thi & Ghi chú Cam kết học phí thật từ Java Core API (.xlsx)
    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_BANGIAMHIEU")]
    public async Task<IActionResult> ExportExamRoomList(string maTui)
    {
        var bin = await _api.DownloadExamRoomListXlsxAsync(maTui);
        if (!bin.Success || bin.Bytes.Length == 0)
        {
            TempData["Error"] = string.IsNullOrWhiteSpace(bin.Message) ? $"Không thể xuất BM-EXAM-01 cho túi {maTui}." : bin.Message;
            return RedirectToAction("Index", new { tab = "bags" });
        }
        return File(bin.Bytes, SimpleXlsxHelper.ContentType,
            string.IsNullOrWhiteSpace(bin.FileName) ? $"BM-EXAM-01_{maTui}.xlsx" : bin.FileName);
    }

    // BM-EXAM-02: Xuất Phiếu chấm túi phách 5 cột ẩn danh thật từ Java Core API (.xlsx)
    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG")]
    public async Task<IActionResult> ExportBlindBagGrades(string maTui)
    {
        var bin = await _api.DownloadBlindBagGradesXlsxAsync(maTui);
        if (!bin.Success || bin.Bytes.Length == 0)
        {
            TempData["Error"] = string.IsNullOrWhiteSpace(bin.Message) ? $"Không thể xuất BM-EXAM-02 cho túi {maTui}." : bin.Message;
            return RedirectToAction("Index", new { tab = "bags" });
        }
        return File(bin.Bytes, SimpleXlsxHelper.ContentType,
            string.IsNullOrWhiteSpace(bin.FileName) ? $"BM-EXAM-02_{maTui}.xlsx" : bin.FileName);
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_GIAOVUKHOA")]
    public async Task<IActionResult> ProcessAppeal(int maDonPK, decimal diemMoi, string ghiChu)
    {
        var res = await _api.ProcessGradeAppealAsync(User.Identity?.Name ?? "", maDonPK, diemMoi, ghiChu ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "appeals" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateGradeUnlock(CreateGradeUnlockRequest request, List<IFormFile>? files)
    {
        if (files != null && files.Count > 5)
        {
            TempData["Error"] = "Mỗi tờ trình mở khóa sửa điểm chỉ được đính kèm tối đa 05 tệp minh chứng.";
            return RedirectToAction("Index", new { tab = "appeals" });
        }

        var payloads = new List<UploadFilePayload>();
        if (files != null)
        {
            foreach (var f in files.Where(x => x.Length > 0))
            {
                var p = await UploadFilePayload.FromFormFileAsync(f);
                if (p != null) payloads.Add(p);
            }
        }
        request.FileNames = payloads.Select(p => p.FileName).ToList();

        var res = await _api.CreateGradeUnlockRequestAsync(User.Identity?.Name ?? "", request, payloads);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "appeals" });
    }
}
