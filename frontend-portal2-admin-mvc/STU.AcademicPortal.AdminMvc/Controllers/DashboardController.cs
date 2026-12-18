using System.Security.Claims;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

[Authorize]
public class DashboardController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public DashboardController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string semester = "HK1_2627", string faculty = "ALL", string cohort = "ALL", bool refresh = false)
    {
        var roles = User.FindAll(ClaimTypes.Role).Select(c => c.Value).ToList();
        bool allowedBi = roles.Any(r => r is "ROLE_BANGIAMHIEU" or "ROLE_DAOTAO_TRUONG" or "ROLE_DAOTAO_CV" or "ROLE_KETOAN" or "ROLE_CTSV");
        if (!allowedBi)
        {
            // EXEC-01: Giáo vụ Khoa & Quản trị viên IT không có quyền Dashboard BI -> chuyển về phân hệ làm việc chính
            if (roles.Contains("ROLE_ADMIN_IT")) return RedirectToAction("Index", "SystemAdmin");
            if (roles.Contains("ROLE_GIAOVUKHOA")) return RedirectToAction("Index", "Exams");
            return Forbid();
        }

        var actor = User.Identity?.Name ?? "";
        var res = await _api.GetDashboardBiAsync(semester, faculty, cohort, actor, roles, refresh);
        if (!res.Success && !string.IsNullOrWhiteSpace(res.Message))
            TempData["Error"] = res.Message;

        var vm = res.Data ?? new Models.DashboardBiViewModel
        {
            SelectedSemester = semester,
            SelectedFaculty = faculty,
            SelectedCohort = cohort
        };
        return View(vm);
    }
}
