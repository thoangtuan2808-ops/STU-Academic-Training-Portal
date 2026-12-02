using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// CTK-01 / CTK-02: Mở quyền Xem cho các phòng ban liên quan; chỉ CV P.ĐT có quyền ghi
[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU,ROLE_CTSV,ROLE_KETOAN")]
public class CurriculumController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public CurriculumController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string tab = "versions", string? selectedCtk = null)
    {
        var ctkRes = await _api.GetCurriculaAsync();
        var certRes = await _api.GetCertCatalogAsync();
        var masterRes = await _api.GetMasterDataAsync(null);

        var curricula = ctkRes.Data ?? new List<CurriculumVersionDto>();
        ViewBag.ActiveTab = tab;
        ViewBag.CertCatalog = certRes.Data ?? new List<CertCatalogDto>();
        ViewBag.AllCourses = masterRes.Data?.Courses ?? new List<CourseDto>();
        ViewBag.AllMajors = masterRes.Data?.Majors ?? new List<MajorDto>();
        ViewBag.SelectedCtk = string.IsNullOrWhiteSpace(selectedCtk)
            ? curricula.FirstOrDefault()?.MaCTK
            : selectedCtk;

        return View(curricula);
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Create(CurriculumVersionDto dto)
    {
        var res = await _api.CreateCurriculumAsync(User.Identity?.Name ?? "", dto);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "versions", selectedCtk = dto.MaCTK });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Update(CurriculumVersionDto dto)
    {
        var res = await _api.UpdateCurriculumAsync(User.Identity?.Name ?? "", dto);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "versions", selectedCtk = dto.MaCTK });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> Clone(CloneCurriculumRequest request)
    {
        var res = await _api.CloneCurriculumAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "versions", selectedCtk = request.NewMaCTK });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> AddCourse(CurriculumCourseItemDto item)
    {
        var res = await _api.AddCourseToCurriculumAsync(User.Identity?.Name ?? "", item);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "versions", selectedCtk = item.MaCTK });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RemoveCourse(string maCTK, string maMonHoc)
    {
        var res = await _api.RemoveCourseFromCurriculumAsync(User.Identity?.Name ?? "", maCTK, maMonHoc);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "versions", selectedCtk = maCTK });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateCert(CertCatalogDto dto)
    {
        var res = await _api.CreateCertCatalogAsync(User.Identity?.Name ?? "", dto);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "certs" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> ToggleCertStatus(string maLoaiCC)
    {
        var res = await _api.ToggleCertCatalogStatusAsync(User.Identity?.Name ?? "", maLoaiCC);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "certs" });
    }
}
