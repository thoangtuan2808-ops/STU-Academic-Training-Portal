using System.Text.Json;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

[Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_GIAOVUKHOA,ROLE_BANGIAMHIEU")]
public class GraduationController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public GraduationController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(int namXetTN = 2027, string maDotXetTN = "DOT_TN_2027_01", string tab = "grad")
    {
        var res = await _api.GetGraduationDataAsync(namXetTN, maDotXetTN);
        var vm = res.Data ?? new GraduationViewModel { NamXetTN = namXetTN, MaDotXetTN = maDotXetTN };
        if (vm.Lecturers.Count == 0)
        {
            var maKhoa = User.IsInRole("ROLE_GIAOVUKHOA") ? User.FindFirst("MaKhoa")?.Value : null;
            var md = await _api.GetMasterDataAsync(maKhoa);
            if (md.Success && md.Data?.Lecturers != null)
                vm.Lecturers = md.Data.Lecturers.Where(g => g.TrangThaiGV == "Đang giảng dạy").ToList();
        }
        if (TempData["LastAcademicEvalJson"] is string lastEvalJson && !string.IsNullOrWhiteSpace(lastEvalJson))
        {
            try
            {
                var lastEval = JsonSerializer.Deserialize<AcademicEvalSummaryDto>(lastEvalJson);
                if (lastEval != null)
                {
                    var row = vm.AcademicEvals.FirstOrDefault(e =>
                        string.Equals(e.MaLoai, lastEval.MaLoai, StringComparison.OrdinalIgnoreCase));
                    if (row != null)
                    {
                        row.SoLuongDat = lastEval.SoLuongDat;
                        if (!string.IsNullOrWhiteSpace(lastEval.LanChayCuoi)) row.LanChayCuoi = lastEval.LanChayCuoi;
                        if (!string.IsNullOrWhiteSpace(lastEval.PhamVi)) row.PhamVi = lastEval.PhamVi;
                        if (lastEval.PreviewStudents.Count > 0) row.PreviewStudents = lastEval.PreviewStudents;
                    }
                }
            }
            catch (JsonException) { }
        }
        // Giáo vụ Khoa chỉ được thao tác tab Đợt Khóa luận Tốt nghiệp (ẩn Xét TN & Xét Học vụ)
        ViewBag.ActiveTab = User.IsInRole("ROLE_GIAOVUKHOA") ? "thesis" : tab;
        return View(vm);
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> CreateThesisBatch(int namToChuc, int dotSo, string ngayMoDK, string hanNop, string ngayBaoVe)
    {
        var res = await _api.CreateThesisBatchAsync(User.Identity?.Name ?? "", namToChuc, dotSo, ngayMoDK ?? "", hanNop, ngayBaoVe);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "thesis" });
    }

    [HttpPost, Authorize(Roles = "ROLE_GIAOVUKHOA,ROLE_DAOTAO_CV")]
    public async Task<IActionResult> AssignThesis(int maKhoaLuan, string maSV, string tenDeTai, string gvhd, string gvpb, string hoiDong)
    {
        var res = await _api.AssignThesisTopicAsync(User.Identity?.Name ?? "", maKhoaLuan, maSV, tenDeTai, gvhd, gvpb, hoiDong ?? "Hội đồng 01");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "thesis" });
    }

    [HttpPost, Authorize(Roles = "ROLE_GIAOVUKHOA,ROLE_DAOTAO_CV")]
    public async Task<IActionResult> GradeAndLockThesis(int regId, decimal diemGVHD, decimal diemGVPB, decimal diemHoiDong, bool lockNow)
    {
        var res = await _api.GradeAndLockThesisAsync(User.Identity?.Name ?? "", regId, diemGVHD, diemGVPB, diemHoiDong, lockNow);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "thesis" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RunGraduationBatch(int namXetTN, string maDotXetTN)
    {
        var res = await _api.RunGraduationEvaluationBatchAsync(User.Identity?.Name ?? "", namXetTN, maDotXetTN);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { namXetTN, maDotXetTN, tab = "grad" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> SubmitGraduationApproval(int namXetTN, string maDotXetTN)
    {
        var res = await _api.SubmitGraduationApprovalAsync(User.Identity?.Name ?? "", namXetTN, maDotXetTN);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { namXetTN, maDotXetTN, tab = "grad" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> VerifyCertificate(int maCC, bool approve, string? lyDoTuChoi)
    {
        var res = await _api.VerifyCertificateAsync(User.Identity?.Name ?? "", maCC, approve, lyDoTuChoi);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "evals" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> IssueInternalCert(string maSV, string maLoaiCC, string soHieuChungChi)
    {
        var res = await _api.IssueInternalCertificateAsync(User.Identity?.Name ?? "", maSV, maLoaiCC, soHieuChungChi);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "evals" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RunAcademicEval(string maLoai, string? maHocKy, bool createApproval = false)
    {
        var res = await _api.RunAcademicEvaluationAsync(User.Identity?.Name ?? "", maLoai, maHocKy, createApproval);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        if (res.Success && res.Data != null)
            TempData["LastAcademicEvalJson"] = JsonSerializer.Serialize(res.Data);
        return RedirectToAction("Index", new { tab = "evals" });
    }
}
