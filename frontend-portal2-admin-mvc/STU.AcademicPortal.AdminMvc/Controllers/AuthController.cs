using System.Security.Claims;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Authentication.Cookies;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using STU.AcademicPortal.AdminMvc.Models;
using STU.AcademicPortal.AdminMvc.Services;

namespace STU.AcademicPortal.AdminMvc.Controllers;

public class AuthController : Controller
{
    private readonly IJavaCoreApiClient _api;
    public AuthController(IJavaCoreApiClient api) => _api = api;

    private IActionResult RedirectHomeByRoles(IEnumerable<string> roles)
    {
        var r = roles.ToHashSet();
        if (r.Contains("ROLE_KETOAN")) return RedirectToAction("Index", "Finance");
        if (r.Contains("ROLE_CTSV")) return RedirectToAction("Index", "Ctsv");
        if (r.Contains("ROLE_ADMIN_IT")) return RedirectToAction("Index", "SystemAdmin");
        if (r.Contains("ROLE_DAOTAO_TRUONG")) return RedirectToAction("Index", "Approvals");
        if (r.Contains("ROLE_GIAOVUKHOA")) return RedirectToAction("Index", "Exams");
        return RedirectToAction("Index", "Dashboard");
    }

    [HttpGet, AllowAnonymous]
    public IActionResult Login(string? returnUrl = null, string? reason = null)
    {
        if (User.Identity?.IsAuthenticated == true)
            return RedirectHomeByRoles(User.FindAll(ClaimTypes.Role).Select(c => c.Value));
        if (string.Equals(reason, "timeout", StringComparison.OrdinalIgnoreCase) && TempData["Error"] == null)
            ViewBag.ErrorMessage = "Phiên làm việc đã hết hạn hoặc bị thu hồi (ERR-AUTH-007). Vui lòng đăng nhập lại.";
        return View(new AdminLoginRequest { ReturnUrl = returnUrl });
    }

    [HttpPost, AllowAnonymous]
    public async Task<IActionResult> Login(AdminLoginRequest model)
    {
        if (!ModelState.IsValid) return View(model);

        var clientIp = HttpContext.Connection.RemoteIpAddress?.ToString() ?? "127.0.0.1";
        var res = await _api.LoginAsync(model, clientIp);
        if (!res.Success || res.Data == null)
        {
            ViewBag.ErrorMessage = res.Message;
            return View(model);
        }

        HttpContext.Session.SetString("InternalJwt", res.Data.AccessToken);

        var claims = new List<Claim>
        {
            new(ClaimTypes.NameIdentifier, res.Data.MaTaiKhoan),
            new(ClaimTypes.Name, res.Data.MaTaiKhoan),
            new("FullName", res.Data.HoTen),
            new("Department", res.Data.PhongBan),
            new("MaKhoa", res.Data.MaKhoa ?? string.Empty),
            new("InternalJwt", res.Data.AccessToken),
            new(ClaimTypes.Email, res.Data.EmailTruong)
        };
        foreach (var role in res.Data.Roles)
            claims.Add(new Claim(ClaimTypes.Role, role));

        var identity = new ClaimsIdentity(claims, CookieAuthenticationDefaults.AuthenticationScheme);
        await HttpContext.SignInAsync(
            CookieAuthenticationDefaults.AuthenticationScheme,
            new ClaimsPrincipal(identity),
            new AuthenticationProperties { IsPersistent = false, ExpiresUtc = DateTimeOffset.UtcNow.AddHours(8) });

        if (!string.IsNullOrWhiteSpace(model.ReturnUrl) && Url.IsLocalUrl(model.ReturnUrl))
            return Redirect(model.ReturnUrl);

        return RedirectHomeByRoles(res.Data.Roles);
    }

    // SCR-003: Quên mật khẩu & Xác thực OTP Email trường (UC-02)
    [HttpGet, AllowAnonymous]
    public IActionResult ForgotPassword(string? maTaiKhoan = null, bool step2 = false)
    {
        ViewBag.Step2 = step2;
        ViewBag.MaTaiKhoan = maTaiKhoan ?? "";
        return View();
    }

    [HttpPost, AllowAnonymous]
    public async Task<IActionResult> SendOtp(ForgotPasswordOtpRequest request)
    {
        var clientIp = HttpContext.Connection.RemoteIpAddress?.ToString() ?? "127.0.0.1";
        var res = await _api.SendForgotPasswordOtpAsync(request, clientIp);
        if (!res.Success)
        {
            TempData["Error"] = res.Message;
            return RedirectToAction("ForgotPassword", new { maTaiKhoan = request.MaTaiKhoan, step2 = false });
        }
        TempData["Success"] = res.Message;
        return RedirectToAction("ForgotPassword", new { maTaiKhoan = request.MaTaiKhoan.Trim().ToUpperInvariant(), step2 = true });
    }

    [HttpPost, AllowAnonymous]
    public async Task<IActionResult> ResetPassword(ForgotPasswordResetRequest request)
    {
        if (!string.Equals(request.NewPassword, request.ConfirmPassword, StringComparison.Ordinal))
        {
            TempData["Error"] = "Mật khẩu mới và xác nhận mật khẩu không khớp nhau.";
            return RedirectToAction("ForgotPassword", new { maTaiKhoan = request.MaTaiKhoan, step2 = true });
        }
        var res = await _api.ResetPasswordWithOtpAsync(request);
        if (!res.Success)
        {
            TempData["Error"] = res.Message;
            return RedirectToAction("ForgotPassword", new { maTaiKhoan = request.MaTaiKhoan, step2 = true });
        }
        TempData["Success"] = res.Message;
        return RedirectToAction("Login");
    }

    [HttpPost, Authorize]
    public async Task<IActionResult> Logout()
    {
        try { await _api.LogoutAsync(); } catch { /* ignore remote error on logout */ }
        HttpContext.Session.Clear();
        await HttpContext.SignOutAsync(CookieAuthenticationDefaults.AuthenticationScheme);
        return RedirectToAction("Login");
    }

    [HttpPost, Authorize]
    public async Task<IActionResult> ChangePassword(ChangePasswordRequest request)
    {
        var referer = Request.Headers.Referer.ToString();
        if (!string.Equals(request.NewPassword, request.ConfirmPassword, StringComparison.Ordinal))
        {
            TempData["Error"] = "Mật khẩu mới và xác nhận mật khẩu không khớp nhau.";
            return !string.IsNullOrWhiteSpace(referer) ? Redirect(referer) : RedirectHomeByRoles(User.FindAll(ClaimTypes.Role).Select(c => c.Value));
        }
        var actor = User.Identity?.Name ?? "";
        var res = await _api.ChangePasswordAsync(actor, request);
        TempData[res.Success ? "Success" : "Error"] = res.Message;
        return !string.IsNullOrWhiteSpace(referer) ? Redirect(referer) : RedirectHomeByRoles(User.FindAll(ClaimTypes.Role).Select(c => c.Value));
    }

    [HttpGet, AllowAnonymous]
    public IActionResult AccessDenied() => View();
}
