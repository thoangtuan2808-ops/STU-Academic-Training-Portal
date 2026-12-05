using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// PLAN-01..04: Mở quyền xem cho Ban Giám hiệu & Trưởng P.ĐT theo Ma trận RBAC
[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU")]
public class PlanningController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public PlanningController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "sections")
    {
        var maKhoa = User.IsInRole("ROLE_GIAOVUKHOA") ? User.FindFirst("MaKhoa")?.Value : null;
        var res = await _api.GetPlanningDataAsync(maKhoa);
        ViewBag.ActiveTab = tab;
        return View(res.Data ?? new PlanningViewModel());
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CheckConflict(CreateSectionRequest request)
    {
        var res = await _api.CheckSectionConflictAsync(request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "sections" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateSection(CreateSectionRequest request)
    {
        var res = await _api.CreateCourseSectionAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "sections" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> UpdateCapacityAndOpen(string maLHP, int siSoToiDa, bool openNow)
    {
        var res = await _api.UpdateSectionCapacityAndOpenAsync(User.Identity?.Name ?? "", maLHP, siSoToiDa, openNow);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "sections" });
    }

    [HttpPost, Authorize(Roles = "ROLE_GIAOVUKHOA,ROLE_DAOTAO_CV")]
    public async Task<IActionResult> AssignLecturer(string maLHP, string maGV)
    {
        var res = await _api.AssignLecturerToSectionAsync(User.Identity?.Name ?? "", maLHP, maGV);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "assign" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RequestCancelBatch(List<string> maLHPList, string loaiDeXuat, string lyDo, IFormFile? fileMinhChung)
    {
        if (maLHPList == null || !maLHPList.Any())
        {
            TempData["Error"] = "Vui lòng chọn ít nhất 01 lớp học phần để lập Tờ trình.";
            return RedirectToAction("Index", new { tab = "under" });
        }
        if (string.IsNullOrWhiteSpace(lyDo))
        {
            TempData["Error"] = "Vui lòng nhập lý do đề xuất hủy hoặc mở đặc thù lớp học phần.";
            return RedirectToAction("Index", new { tab = "under" });
        }

        UploadFilePayload? evidence = null;
        if (fileMinhChung != null && fileMinhChung.Length > 0)
        {
            if (!fileMinhChung.FileName.EndsWith(".pdf", StringComparison.OrdinalIgnoreCase))
            {
                TempData["Error"] = "Tệp minh chứng đính kèm phải có định dạng PDF (.pdf).";
                return RedirectToAction("Index", new { tab = "under" });
            }
            evidence = await UploadFilePayload.FromFormFileAsync(fileMinhChung);
        }

        var res = await _api.RequestCancelSectionsAsync(User.Identity?.Name ?? "", maLHPList, loaiDeXuat, lyDo, evidence);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "under" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> DecideMakeup(int maPhieuDayBu, bool approve, string? ghiChu)
    {
        var res = await _api.DecideMakeupRequestAsync(User.Identity?.Name ?? "", maPhieuDayBu, approve, ghiChu);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "makeup" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> UpdateRegistrationSchedule(string maHocKy, string dotChinhStart, string dotChinhEnd, string dotDieuChinhStart, string dotDieuChinhEnd)
    {
        var res = await _api.UpdateRegistrationScheduleAsync(User.Identity?.Name ?? "", maHocKy, dotChinhStart, dotChinhEnd, dotDieuChinhStart, dotDieuChinhEnd);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "phases" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> UpdateRegistrationPhase(string maHocKy, string newPhase)
    {
        var res = await _api.UpdateRegistrationPhaseAsync(User.Identity?.Name ?? "", maHocKy, newPhase);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "phases" });
    }
}
