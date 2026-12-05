using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Authentication.Cookies;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;
using Microsoft.AspNetCore.Mvc.ViewFeatures;

namespace STU.AcademicPortal.AdminMvc.Services;

/// <summary>
/// Global BFF filter: whenever Java Core API returns HTTP 401 (ERR-AUTH-007) during a controller action,
/// clears the server-side session & cookie and redirects cleanly to /Auth/Login?reason=timeout.
/// </summary>
public class ApiUnauthorizedFilter : IAsyncActionFilter
{
    public const string ContextFlagKey = "ApiUnauthorized";
    public const string ContextMessageKey = "ApiUnauthorizedMessage";

    private readonly ITempDataDictionaryFactory _tempDataFactory;

    public ApiUnauthorizedFilter(ITempDataDictionaryFactory tempDataFactory)
    {
        _tempDataFactory = tempDataFactory;
    }

    public async Task OnActionExecutionAsync(ActionExecutingContext context, ActionExecutionDelegate next)
    {
        var executed = await next();
        var httpContext = context.HttpContext;

        if (httpContext.Items.TryGetValue(ContextFlagKey, out var flag) && flag is true)
        {
            var controllerName = context.RouteData.Values["controller"]?.ToString();
            if (!string.Equals(controllerName, "Auth", StringComparison.OrdinalIgnoreCase))
            {
                var msg = httpContext.Items[ContextMessageKey]?.ToString()
                          ?? "Phiên làm việc đã hết hạn hoặc không hợp lệ (ERR-AUTH-007). Vui lòng đăng nhập lại.";

                httpContext.Session.Clear();
                await httpContext.SignOutAsync(CookieAuthenticationDefaults.AuthenticationScheme);

                var tempData = _tempDataFactory.GetTempData(httpContext);
                tempData["Error"] = msg;

                executed.Result = new RedirectToActionResult("Login", "Auth", new { reason = "timeout" });
            }
        }
    }
}
