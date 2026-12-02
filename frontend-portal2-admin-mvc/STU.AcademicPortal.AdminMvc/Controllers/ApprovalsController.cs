using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

[Authorize(Roles = "ROLE_DAOTAO_TRUONG,ROLE_BANGIAMHIEU,ROLE_DAOTAO_CV")]
public class ApprovalsController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public ApprovalsController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string stage = "ALL")
    {
        var res = await _api.GetApprovalsAsync(stage);
        ViewBag.Stage = stage;
        return View(res.Data ?? new List<ApprovalRequestDto>());
    }

    // action: APPROVE | APPROVE_SPECIAL_OPEN | RETURN | REJECT
    [HttpPost]
    [Authorize(Roles = "ROLE_DAOTAO_TRUONG")]
    public async Task<IActionResult> DecideTpdt(int maToTrinh, string action, string yKien)
    {
        var res = await _api.DecideApprovalTpdtAsync(User.Identity?.Name ?? "", maToTrinh, action, yKien ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }

    [HttpPost]
    [Authorize(Roles = "ROLE_BANGIAMHIEU")]
    public async Task<IActionResult> DecideBgh(int maToTrinh, bool approve, string soQuyetDinh, string yKien)
    {
        var res = await _api.DecideApprovalBghAsync(User.Identity?.Name ?? "", maToTrinh, approve, soQuyetDinh ?? "", yKien ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index");
    }
}
