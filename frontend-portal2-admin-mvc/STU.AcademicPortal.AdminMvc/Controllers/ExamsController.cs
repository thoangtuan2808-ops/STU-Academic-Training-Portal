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

    // BM-EXAM-01: Xuất Danh sách Phòng thi & Ghi chú Cam kết học phí (.xlsx)
    [HttpGet, Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_DAOTAO_TRUONG,ROLE_BANGIAMHIEU")]
    public async Task<IActionResult> ExportExamRoomList(string maTui)
    {
        var res = await _api.GetExamsDataAsync(null);
        var bag = res.Data?.ExamBags.FirstOrDefault(x => x.MaTuiBaiThi == maTui);
        if (bag == null)
        {
            TempData["Error"] = $"Không tìm thấy túi bài thi {maTui}.";
            return RedirectToAction("Index", new { tab = "bags" });
        }

        var headers = new[] { "STT", "Số báo danh", "MSSV", "Họ và tên", "Mã túi", "Phòng thi", "Ngày & Ca thi", "CBCT 1", "CBCT 2", "Điều kiện dự thi", "Ghi chú tài chính" };
        var rows = new List<string[]>
        {
            new[] { "1", "SBD001", "DH52300001", "Nguyễn Minh Khôi", bag.MaTuiBaiThi, bag.PhongThi, bag.NgayCaThi, bag.CanBoCoiThi1, bag.CanBoCoiThi2, "Đủ điều kiện", "Đã hoàn tất học phí" },
            new[] { "2", "SBD002", "DH52300015", "Trần Thảo Vy", bag.MaTuiBaiThi, bag.PhongThi, bag.NgayCaThi, bag.CanBoCoiThi1, bag.CanBoCoiThi2, "Đủ điều kiện", "Đã hoàn tất học phí" },
            new[] { "3", "SBD003", "DH52300048", "Lê Hoàng Gia Bảo", bag.MaTuiBaiThi, bag.PhongThi, bag.NgayCaThi, bag.CanBoCoiThi1, bag.CanBoCoiThi2, "Đủ điều kiện (Kèm cam kết)", "CẦN LÀM BẢN CAM KẾT HỌC PHÍ" },
            new[] { "4", "—", "DH52300112", "Phạm Nhật Hào", bag.MaTuiBaiThi, bag.PhongThi, bag.NgayCaThi, bag.CanBoCoiThi1, bag.CanBoCoiThi2, "CẤM THI (Vắng >20%)", "Không được vào phòng thi" }
        };

        var bytes = SimpleXlsxHelper.CreateXlsxBytes("BM-EXAM-01", headers, rows);
        return File(bytes, SimpleXlsxHelper.ContentType, $"BM-EXAM-01_{bag.MaTuiBaiThi}.xlsx");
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

        request.FileNames = files?.Where(f => f.Length > 0).Select(f => f.FileName).ToList() ?? new List<string>();
        var res = await _api.CreateGradeUnlockRequestAsync(User.Identity?.Name ?? "", request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "appeals" });
    }
}
