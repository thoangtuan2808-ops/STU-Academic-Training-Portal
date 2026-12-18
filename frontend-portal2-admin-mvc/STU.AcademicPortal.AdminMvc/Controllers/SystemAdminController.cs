using System.Text.Json;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

// MIG-01: Mở tab Migration 6 bước cho P.ĐT (CV/TP), Kế toán, CTSV, BGH và Admin IT
[Authorize(Roles = "ROLE_ADMIN_IT,ROLE_DAOTAO_TRUONG,ROLE_BANGIAMHIEU,ROLE_DAOTAO_CV,ROLE_KETOAN,ROLE_CTSV")]
public class SystemAdminController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public SystemAdminController(IJavaCoreApiClient api) => _api = api;

    [HttpGet]
    public async Task<IActionResult> Index(string? tab = null, string? selectedRole = null, string? auditKeyword = null, string? auditAction = null)
    {
        bool isIt = User.IsInRole("ROLE_ADMIN_IT");
        bool canAudit = isIt || User.IsInRole("ROLE_DAOTAO_TRUONG") || User.IsInRole("ROLE_BANGIAMHIEU");

        string resolvedTab;
        if (isIt)
        {
            resolvedTab = string.IsNullOrWhiteSpace(tab) ? "provision" : tab;
        }
        else if (canAudit)
        {
            resolvedTab = tab == "migration" ? "migration" : "audit";
        }
        else
        {
            resolvedTab = "migration";
        }

        var res = await _api.GetSystemAdminDataAsync(auditKeyword, auditAction);
        var vm = res.Data ?? new SystemAdminViewModel();

        ViewBag.ActiveTab = resolvedTab;
        ViewBag.SelectedRole = string.IsNullOrWhiteSpace(selectedRole)
            ? vm.Roles.FirstOrDefault()?.MaRole
            : selectedRole;
        ViewBag.AuditKeyword = auditKeyword ?? "";
        ViewBag.AuditAction = auditAction ?? "ALL";
        if (TempData["StaffImportResultJson"] is string staffImportJson)
        {
            ViewBag.StaffImportResult = JsonSerializer.Deserialize<ImportPartialResultDto>(staffImportJson);
        }
        return View(vm);
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> BulkProvision(string? doiTuongFilter)
    {
        var res = await _api.BulkProvisionAccountsAsync(User.Identity?.Name ?? "", doiTuongFilter);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "provision" });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> CreateStaff(string maCBNV, string hoTen, string email, string phongBan, string chucDanh, string role, string? maKhoa)
    {
        var res = await _api.CreateStaffAccountAsync(User.Identity?.Name ?? "", maCBNV, hoTen, email, phongBan, chucDanh, role, maKhoa);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "staff" });
    }

    [HttpGet, Authorize(Roles = "ROLE_ADMIN_IT")]
    public IActionResult DownloadStaffTemplate()
    {
        var headers = new[] { "MaCBNV", "HoTen", "EmailTruong", "PhongBan", "ChucDanh", "MaRole", "MaKhoa" };
        var rows = new[]
        {
            new[] { "GVK_XD", "Nguyễn Thị Bích Ngọc", "ngoc.ntb@stu.edu.vn", "Khoa Kỹ thuật Công trình", "Giáo vụ Khoa", "ROLE_GIAOVUKHOA", "XD" },
            new[] { "KT_MINH", "Trần Quốc Minh", "minh.tq@stu.edu.vn", "Phòng Kế toán – Tài chính", "Kế toán viên", "ROLE_KETOAN", "" }
        };
        var bytes = SimpleXlsxHelper.CreateXlsxBytes("CBNV_Import", headers, rows);
        return File(bytes, SimpleXlsxHelper.ContentType, "Mau_Import_CBNV.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> ImportStaff(IFormFile? xlsxFile)
    {
        if (xlsxFile == null || xlsxFile.Length == 0)
        {
            TempData["Error"] = "Vui lòng chọn tệp Excel (.xlsx) danh sách Cán bộ nhân viên.";
            return RedirectToAction("Index", new { tab = "staff" });
        }
        if (!xlsxFile.FileName.EndsWith(".xlsx", StringComparison.OrdinalIgnoreCase))
        {
            TempData["Error"] = "Hệ thống chỉ chấp nhận tệp Excel chuẩn OOXML (.xlsx).";
            return RedirectToAction("Index", new { tab = "staff" });
        }

        var payload = await UploadFilePayload.FromFormFileAsync(xlsxFile);
        var res = await _api.ImportStaffPartialCommitAsync(User.Identity?.Name ?? "", payload!);
        if (res.Success && res.Data != null)
        {
            TempData["StaffImportResultJson"] = JsonSerializer.Serialize(res.Data);
            if (res.Data.SuccessRows == 0 && res.Data.ErrorRows > 0)
                TempData["Error"] = res.Message;
            else
                TempData["Success"] = res.Message;
        }
        else
        {
            TempData["Error"] = res.Message;
        }
        return RedirectToAction("Index", new { tab = "staff" });
        
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> ToggleStaffStatus(string maCBNV)
    {
        var res = await _api.ToggleStaffWorkStatusAsync(User.Identity?.Name ?? "", maCBNV);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "staff" });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> UpdateStaffRoles(string maTaiKhoan, List<string> roles)
    {
        var res = await _api.UpdateStaffRolesAsync(User.Identity?.Name ?? "", maTaiKhoan, roles);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "staff" });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> CreateRole(string maRole, string tenVaiTro, string moTa)
    {
        var res = await _api.CreateRoleAsync(User.Identity?.Name ?? "", maRole, tenVaiTro, moTa ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "roles", selectedRole = maRole });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> ToggleRoleStatus(string maRole)
    {
        var res = await _api.ToggleRoleStatusAsync(User.Identity?.Name ?? "", maRole);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "roles", selectedRole = maRole });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> SaveRolePermissions(string maRole, List<string>? permissions)
    {
        var res = await _api.UpdateRolePermissionsListAsync(User.Identity?.Name ?? "", maRole, permissions ?? new List<string>());
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "roles", selectedRole = maRole });
    }

    [HttpGet]
    public IActionResult DownloadMigrationTemplate(int stepNumber)
    {
        var (sheet, headers, rows) = stepNumber switch
        {
            1 => (
                "B1_DanhMuc_CTK",
                new[]
                {
                    "MaCTK", "MaNganh", "NienKhoa", "MaMonHoc", "SoTinChi", "TenMonHoc",
                    "HocKyDuKien", "LoaiHocPhan", "SoTietLT", "SoTietTH", "HeSoHocPhi",
                    "TyTrongQT_GK_CK", "CoTienQuyetKL", "CoMonThayTheTN"
                },
                new[]
                {
                    new[] { "CTK_CNTT_K23", "CNTT", "D23", "CS301", "3", "Phân tích Thiết kế Hệ thống Thông tin", "5", "Bắt buộc", "30", "15", "1.00", "20-30-50", "1", "0" },
                    new[] { "CTK_CNTT_K23", "CNTT", "D23", "CS410", "3", "An toàn & Bảo mật Ứng dụng Web", "7", "Tự chọn", "30", "15", "1.25", "30-0-70", "0", "1" },
                    new[] { "CTK_CNTT_K23", "CNTT", "D23", "CS450", "4", "Đồ án Chuyên ngành CNTT", "7", "Bắt buộc", "0", "60", "1.35", "20-30-50", "1", "0" },
                    new[] { "CTK_CNTT_K23", "CNTT", "D23", "CS499", "10", "Khóa luận Tốt nghiệp", "8", "Bắt buộc", "0", "150", "1.50", "30-30-40", "0", "0" }
                }
            ),
            2 => ("B2_HoSo_SV", new[] { "MaSV", "HoTen", "EmailTruong", "MaLopHC", "MaCTK", "TrangThaiHocVu" }, new[] { new[] { "DH52309901", "Nguyễn Văn Mẫu", "dh52309901@student.stu.edu.vn", "D23_TH01", "CTK_CNTT_K23", "Đang học" } }),
            3 => ("B3_LichSu_Diem", new[] { "MaSV", "MaHocKy", "MaMonHoc", "DiemQT", "DiemGK", "DiemCK", "DiemTongKet" }, new[] { new[] { "DH52309901", "HK1_2324", "CS101", "8.5", "8.0", "8.5", "8.4" } }),
            4 => ("B4_DRL_CTXH", new[] { "MaSV", "MaHocKy", "DiemDRL_Chot", "SoNgayCTXH_TichLuy" }, new[] { new[] { "DH52309901", "HK2_2526", "88", "8.5" } }),
            5 => ("B5_ChungChi_KL", new[] { "MaSV", "MaLoaiCC", "SoHieu", "KetQua", "TrangThai" }, new[] { new[] { "DH52309901", "CC_TOEIC_D23", "ETS-2026-0991", "680 điểm", "Hợp lệ" } }),
            _ => ("B6_CongNo_TonDong", new[] { "MaSV", "MaHocKy", "SoTienNoTon", "GhiChu" }, new[] { new[] { "DH52309901", "HK2_2526", "3250000", "Nợ học phí chuyển kỳ Go-live" } })
        };
        var bytes = SimpleXlsxHelper.CreateXlsxBytes(sheet, headers, rows);
        return File(bytes, SimpleXlsxHelper.ContentType, $"Mau_Migration_Buoc{stepNumber}.xlsx");
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV,ROLE_KETOAN,ROLE_CTSV")]
    public async Task<IActionResult> ImportMigrationStep(int stepNumber, string nienKhoa, IFormFile? xlsxFile)
    {
        bool allowed = stepNumber switch
        {
            1 or 2 or 3 or 5 => User.IsInRole("ROLE_DAOTAO_CV"),
            4 => User.IsInRole("ROLE_CTSV"),
            6 => User.IsInRole("ROLE_KETOAN"),
            _ => false
        };
        if (!allowed)
        {
            TempData["Error"] = $"Vai trò hiện tại không có quyền nạp dữ liệu cho Bước {stepNumber} của quy trình Migration 6 bước.";
            return RedirectToAction("Index", new { tab = "migration" });
        }
        if (xlsxFile == null || xlsxFile.Length == 0 || !xlsxFile.FileName.EndsWith(".xlsx", StringComparison.OrdinalIgnoreCase))
        {
            TempData["Error"] = "Vui lòng chọn đúng tệp dữ liệu chuẩn Excel OOXML (.xlsx).";
            return RedirectToAction("Index", new { tab = "migration" });
        }

        var payload = await UploadFilePayload.FromFormFileAsync(xlsxFile);
        var res = await _api.ImportMigrationStepAsync(User.Identity?.Name ?? "", stepNumber, nienKhoa, payload!);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "migration" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_CV")]
    public async Task<IActionResult> RecalculateCpa()
    {
        var res = await _api.RecalculateMigrationCpaAsync(User.Identity?.Name ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "migration" });
    }

    [HttpPost, Authorize(Roles = "ROLE_DAOTAO_TRUONG")]
    public async Task<IActionResult> ApproveMigrationTpdt(string soBienBan)
    {
        var res = await _api.ApproveMigrationTpdtAsync(User.Identity?.Name ?? "", soBienBan ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "migration" });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> LockMigration(string soBienBan)
    {
        var res = await _api.LockMigrationToolAsync(User.Identity?.Name ?? "", soBienBan ?? "");
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "migration" });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> CreateBackup(string loaiSaoLuu)
    {
        var res = await _api.CreateManualBackupAsync(User.Identity?.Name ?? "", loaiSaoLuu);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "backups" });
    }

    [HttpPost, Authorize(Roles = "ROLE_ADMIN_IT")]
    public async Task<IActionResult> RestoreBackup(int backupId)
    {
        var res = await _api.RestoreBackupAsync(User.Identity?.Name ?? "", backupId);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return RedirectToAction("Index", new { tab = "backups" });
    }
}
