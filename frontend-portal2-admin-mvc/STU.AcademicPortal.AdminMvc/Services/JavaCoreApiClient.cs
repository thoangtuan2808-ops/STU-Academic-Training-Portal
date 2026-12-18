using System.Globalization;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text;
using System.Text.Json;
using STU.AcademicPortal.AdminMvc.Models;

namespace STU.AcademicPortal.AdminMvc.Services;

public class JavaCoreApiClient : IJavaCoreApiClient
{
    private readonly HttpClient _http;
    private readonly IHttpContextAccessor _httpContext;
    private static readonly JsonSerializerOptions JsonOpts = new()
    {
        PropertyNameCaseInsensitive = true,
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    public JavaCoreApiClient(HttpClient http, IHttpContextAccessor httpContext)
    {
        _http = http;
        _httpContext = httpContext;
    }

    private sealed class RawApiEnvelope
    {
        public bool Success { get; set; }
        public int HttpStatus { get; set; }
        public string Code { get; set; } = "ERR-SYS-001";
        public string Message { get; set; } = string.Empty;
        public List<string>? Errors { get; set; }
        public string? DataRawJson { get; set; }
        public string Timestamp { get; set; } = DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("O");
    }

    private void AttachBffHeaders(HttpRequestMessage req, string? clientIp = null)
    {
        var ctx = _httpContext.HttpContext;
        var jwt = ctx?.Session.GetString("InternalJwt") ?? ctx?.User?.FindFirst("InternalJwt")?.Value;
        if (!string.IsNullOrWhiteSpace(jwt))
            req.Headers.Authorization = new AuthenticationHeaderValue("Bearer", jwt);

        var ip = clientIp ?? ctx?.Connection.RemoteIpAddress?.ToString() ?? "127.0.0.1";
        req.Headers.TryAddWithoutValidation("X-Forwarded-For", ip);
    }

    private void FlagUnauthorizedIfNeeded(HttpStatusCode status, string relativeUrl, string? message)
    {
        if (status == HttpStatusCode.Unauthorized
            && !relativeUrl.StartsWith("auth/login", StringComparison.OrdinalIgnoreCase)
            && !relativeUrl.StartsWith("auth/forgot-password", StringComparison.OrdinalIgnoreCase))
        {
            var ctx = _httpContext.HttpContext;
            if (ctx != null)
            {
                ctx.Items[ApiUnauthorizedFilter.ContextFlagKey] = true;
                ctx.Items[ApiUnauthorizedFilter.ContextMessageKey] = string.IsNullOrWhiteSpace(message)
                    ? "Phiên làm việc đã hết hạn hoặc bị thu hồi (ERR-AUTH-007). Vui lòng đăng nhập lại."
                    : message;
            }
        }
    }

    private async Task<RawApiEnvelope> SendRawAsync(HttpMethod method, string relativeUrl, HttpContent? content = null, string? clientIp = null)
    {
        using var req = new HttpRequestMessage(method, relativeUrl);
        AttachBffHeaders(req, clientIp);
        if (content != null) req.Content = content;

        try
        {
            using var res = await _http.SendAsync(req);
            var statusInt = (int)res.StatusCode;
            var rawText = await res.Content.ReadAsStringAsync();

            if (string.IsNullOrWhiteSpace(rawText))
            {
                var emptyMsg = res.IsSuccessStatusCode
                    ? "Thao tác thành công."
                    : $"Máy chủ nghiệp vụ trả về mã HTTP {statusInt}.";
                FlagUnauthorizedIfNeeded(res.StatusCode, relativeUrl, emptyMsg);
                return new RawApiEnvelope
                {
                    Success = res.IsSuccessStatusCode,
                    HttpStatus = statusInt,
                    Code = res.IsSuccessStatusCode ? "OK" : $"HTTP-{statusInt}",
                    Message = emptyMsg
                };
            }

            try
            {
                using var doc = JsonDocument.Parse(rawText);
                var root = doc.RootElement;
                if (root.ValueKind != JsonValueKind.Object)
                {
                    FlagUnauthorizedIfNeeded(res.StatusCode, relativeUrl, null);
                    return new RawApiEnvelope
                    {
                        Success = res.IsSuccessStatusCode,
                        HttpStatus = statusInt,
                        Code = res.IsSuccessStatusCode ? "OK" : $"HTTP-{statusInt}",
                        Message = res.IsSuccessStatusCode ? "Thao tác thành công." : $"Phản hồi không hợp lệ (HTTP {statusInt}).",
                        DataRawJson = rawText
                    };
                }

                bool success = TryGetBool(root, "success", res.IsSuccessStatusCode);
                string code = TryGetString(root, "code") ?? (success ? "OK" : $"HTTP-{statusInt}");
                string message = TryGetString(root, "message")
                                 ?? (success ? "Thao tác thành công." : $"Máy chủ nghiệp vụ trả về lỗi ({code}).");
                string timestamp = TryGetString(root, "timestamp")
                                   ?? DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("O");

                List<string>? errors = null;
                if (TryGetPropertyIgnoreCase(root, "errors", out var errEl) && errEl.ValueKind == JsonValueKind.Array)
                {
                    errors = new List<string>();
                    foreach (var item in errEl.EnumerateArray())
                    {
                        var text = item.ValueKind == JsonValueKind.String ? item.GetString() : item.GetRawText();
                        if (!string.IsNullOrWhiteSpace(text)) errors.Add(text);
                    }
                }

                string? dataRawJson = null;
                if (TryGetPropertyIgnoreCase(root, "data", out var dataEl) && dataEl.ValueKind != JsonValueKind.Null && dataEl.ValueKind != JsonValueKind.Undefined)
                {
                    dataRawJson = dataEl.GetRawText();
                }

                FlagUnauthorizedIfNeeded(res.StatusCode, relativeUrl, message);

                return new RawApiEnvelope
                {
                    Success = success && res.IsSuccessStatusCode,
                    HttpStatus = statusInt,
                    Code = code,
                    Message = message,
                    Errors = errors,
                    DataRawJson = dataRawJson,
                    Timestamp = timestamp
                };
            }
            catch (JsonException)
            {
                var msg = $"Máy chủ trả về dữ liệu không đúng chuẩn JSON (HTTP {statusInt}).";
                FlagUnauthorizedIfNeeded(res.StatusCode, relativeUrl, msg);
                return new RawApiEnvelope
                {
                    Success = false,
                    HttpStatus = statusInt,
                    Code = $"HTTP-{statusInt}",
                    Message = msg
                };
            }
        }
        catch (TaskCanceledException)
        {
            return new RawApiEnvelope
            {
                Success = false,
                HttpStatus = 504,
                Code = "ERR-SYS-504",
                Message = "Quá thời gian chờ phản hồi từ máy chủ Java Core API (http://localhost:8080/api/v1)."
            };
        }
        catch (Exception ex)
        {
            return new RawApiEnvelope
            {
                Success = false,
                HttpStatus = 503,
                Code = "ERR-SYS-503",
                Message = $"Không thể kết nối máy chủ nghiệp vụ Java Core API: {ex.Message}"
            };
        }
    }

    private async Task<ApiEnvelope<T>> SendAsync<T>(HttpMethod method, string relativeUrl, object? body = null, string? clientIp = null)
    {
        HttpContent? content = body != null ? JsonContent.Create(body, options: JsonOpts) : null;
        var raw = await SendRawAsync(method, relativeUrl, content, clientIp);
        return ConvertEnvelope<T>(raw);
    }

    private async Task<ApiEnvelope<T>> SendMultipartAsync<T>(HttpMethod method, string relativeUrl, MultipartFormDataContent form, string? clientIp = null)
    {
        using (form)
        {
            var raw = await SendRawAsync(method, relativeUrl, form, clientIp);
            return ConvertEnvelope<T>(raw);
        }
    }

    private static ApiEnvelope<T> ConvertEnvelope<T>(RawApiEnvelope raw)
    {
        if (!raw.Success)
        {
            return new ApiEnvelope<T>
            {
                Success = false,
                HttpStatus = raw.HttpStatus,
                Code = raw.Code,
                Message = raw.Message,
                Errors = raw.Errors,
                Timestamp = raw.Timestamp
            };
        }

        T? data = default;
        if (!string.IsNullOrWhiteSpace(raw.DataRawJson))
        {
            try
            {
                data = JsonSerializer.Deserialize<T>(raw.DataRawJson, JsonOpts);
            }
            catch (JsonException)
            {
                // If caller asked for object/string on an unexpected shape, fallback safely
                if (typeof(T) == typeof(string))
                    data = (T)(object)raw.DataRawJson;
            }
        }

        return new ApiEnvelope<T>
        {
            Success = true,
            HttpStatus = raw.HttpStatus,
            Code = raw.Code,
            Message = raw.Message,
            Data = data,
            Errors = raw.Errors,
            Timestamp = raw.Timestamp
        };
    }

    private async Task<ApiBinaryResult> GetBinaryAsync(string relativeUrl, string fallbackFileName, bool defaultInline = false)
    {
        using var req = new HttpRequestMessage(HttpMethod.Get, relativeUrl);
        AttachBffHeaders(req);

        try
        {
            using var res = await _http.SendAsync(req);
            var statusInt = (int)res.StatusCode;

            if (!res.IsSuccessStatusCode)
            {
                var errText = await res.Content.ReadAsStringAsync();
                string code = $"HTTP-{statusInt}";
                string msg = $"Không thể tải tệp từ máy chủ nghiệp vụ (HTTP {statusInt}).";
                if (!string.IsNullOrWhiteSpace(errText))
                {
                    try
                    {
                        using var doc = JsonDocument.Parse(errText);
                        code = TryGetString(doc.RootElement, "code") ?? code;
                        msg = TryGetString(doc.RootElement, "message") ?? msg;
                    }
                    catch (JsonException) { }
                }
                FlagUnauthorizedIfNeeded(res.StatusCode, relativeUrl, msg);
                return ApiBinaryResult.Fail(statusInt, code, msg);
            }

            var bytes = await res.Content.ReadAsByteArrayAsync();
            var contentType = res.Content.Headers.ContentType?.MediaType ?? "application/octet-stream";
            var cd = res.Content.Headers.ContentDisposition;
            var fileName = cd?.FileNameStar ?? cd?.FileName?.Trim('"') ?? fallbackFileName;
            var inline = cd?.DispositionType != null
                ? cd.DispositionType.Equals("inline", StringComparison.OrdinalIgnoreCase)
                : defaultInline;

            return ApiBinaryResult.Ok(bytes, contentType, fileName, inline);
        }
        catch (Exception ex)
        {
            return ApiBinaryResult.Fail(503, "ERR-SYS-503", $"Không thể tải tệp từ Java Core API: {ex.Message}");
        }
    }

    private static void AddFilePart(MultipartFormDataContent form, string fieldName, UploadFilePayload file)
    {
        var byteContent = new ByteArrayContent(file.Bytes);
        byteContent.Headers.ContentType = new MediaTypeHeaderValue(
            string.IsNullOrWhiteSpace(file.ContentType) ? "application/octet-stream" : file.ContentType);
        form.Add(byteContent, fieldName, string.IsNullOrWhiteSpace(file.FileName) ? "upload.bin" : file.FileName);
    }

    private static void AddTextPart(MultipartFormDataContent form, string name, string? value)
    {
        if (value != null)
            form.Add(new StringContent(value, Encoding.UTF8), name);
    }

    private static string NormalizeIsoDate(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        var s = raw.Trim();
        if (DateTime.TryParseExact(s, new[] { "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "yyyy-MM-dd" },
                CultureInfo.InvariantCulture, DateTimeStyles.None, out var dt))
            return dt.ToString("yyyy-MM-dd");
        return s;
    }

    private static string NormalizeIsoDateTime(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        var s = raw.Trim();
        if (s.Length == 16 && s[10] == 'T')
            return s + ":00+07:00";
        if (s.Length == 19 && s[10] == 'T')
            return s + "+07:00";
        return s;
    }

    private static bool TryGetPropertyIgnoreCase(JsonElement obj, string name, out JsonElement value)
    {
        if (obj.ValueKind == JsonValueKind.Object)
        {
            if (obj.TryGetProperty(name, out value)) return true;
            foreach (var prop in obj.EnumerateObject())
            {
                if (prop.Name.Equals(name, StringComparison.OrdinalIgnoreCase))
                {
                    value = prop.Value;
                    return true;
                }
            }
        }
        value = default;
        return false;
    }

    private static string? TryGetString(JsonElement obj, string name)
    {
        if (!TryGetPropertyIgnoreCase(obj, name, out var el)) return null;
        return el.ValueKind == JsonValueKind.String ? el.GetString() : (el.ValueKind == JsonValueKind.Null ? null : el.GetRawText());
    }

    private static bool TryGetBool(JsonElement obj, string name, bool fallback)
    {
        if (!TryGetPropertyIgnoreCase(obj, name, out var el)) return fallback;
        return el.ValueKind switch
        {
            JsonValueKind.True => true,
            JsonValueKind.False => false,
            _ => fallback
        };
    }

    private static int ExtractIntField(RawApiEnvelope raw, params string[] fieldNames)
    {
        if (string.IsNullOrWhiteSpace(raw.DataRawJson)) return 0;
        try
        {
            using var doc = JsonDocument.Parse(raw.DataRawJson);
            var root = doc.RootElement;
            if (root.ValueKind == JsonValueKind.Number && root.TryGetInt32(out var direct)) return direct;
            if (root.ValueKind == JsonValueKind.Object)
            {
                foreach (var name in fieldNames)
                {
                    if (TryGetPropertyIgnoreCase(root, name, out var el) && el.ValueKind == JsonValueKind.Number && el.TryGetInt32(out var v))
                        return v;
                }
            }
        }
        catch (JsonException) { }
        return 0;
    }

    private static bool ExtractBoolField(RawApiEnvelope raw, params string[] fieldNames)
    {
        if (string.IsNullOrWhiteSpace(raw.DataRawJson)) return raw.Success;
        try
        {
            using var doc = JsonDocument.Parse(raw.DataRawJson);
            var root = doc.RootElement;
            if (root.ValueKind == JsonValueKind.True) return true;
            if (root.ValueKind == JsonValueKind.False) return false;
            if (root.ValueKind == JsonValueKind.Object)
            {
                foreach (var name in fieldNames)
                {
                    if (TryGetPropertyIgnoreCase(root, name, out var el) && (el.ValueKind == JsonValueKind.True || el.ValueKind == JsonValueKind.False))
                        return el.GetBoolean();
                }
            }
        }
        catch (JsonException) { }
        return raw.Success;
    }

    // ==================== Auth & OTP (API-001..006) ====================
    public Task<ApiEnvelope<AdminLoginResponse>> LoginAsync(AdminLoginRequest request, string clientIp)
        => SendAsync<AdminLoginResponse>(HttpMethod.Post, "auth/login", new { username = request.Username, password = request.Password }, clientIp);

    public Task<ApiEnvelope<object>> LogoutAsync()
        => SendAsync<object>(HttpMethod.Post, "auth/logout");

    public Task<ApiEnvelope<object>> ChangePasswordAsync(string actor, ChangePasswordRequest request)
        => SendAsync<object>(HttpMethod.Put, "auth/change-password", new { currentPassword = request.CurrentPassword, newPassword = request.NewPassword });

    public async Task<ApiEnvelope<string>> SendForgotPasswordOtpAsync(ForgotPasswordOtpRequest request, string clientIp)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "auth/forgot-password/otp",
            JsonContent.Create(new { maTaiKhoan = request.MaTaiKhoan, emailTruong = request.EmailTruong }, options: JsonOpts), clientIp);
        if (!raw.Success) return ApiEnvelope<string>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<string>.Ok(raw.Message, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<object>> ResetPasswordWithOtpAsync(ForgotPasswordResetRequest request)
        => SendAsync<object>(HttpMethod.Post, "auth/forgot-password/reset", new { maTaiKhoan = request.MaTaiKhoan, otpCode = request.OtpCode, newPassword = request.NewPassword });

    // ==================== Binary Files & Official Reports ====================
    public Task<ApiBinaryResult> DownloadFileByGuidAsync(string guid)
        => GetBinaryAsync($"files/{Uri.EscapeDataString(guid)}", guid, defaultInline: true);

    public Task<ApiBinaryResult> DownloadReceiptPdfAsync(long maCongNo)
        => GetBinaryAsync($"finance/debts/{maCongNo}/receipt-pdf", $"BM-FIN-01_{maCongNo}.pdf", defaultInline: true);

    public Task<ApiBinaryResult> DownloadStudentImportTemplateAsync()
        => GetBinaryAsync("students/import-template", "MauImport_TanSinhVien_STU.xlsx", defaultInline: false);

    public Task<ApiBinaryResult> DownloadPayrollXlsxAsync(string? maHocKy, string? maKhoa)
        => GetBinaryAsync($"finance/payroll/export?maHocKy={Uri.EscapeDataString(maHocKy ?? "")}&maKhoa={Uri.EscapeDataString(maKhoa ?? "")}",
            $"BangQuyetToanThuLao_{(string.IsNullOrWhiteSpace(maHocKy) ? "HienHanh" : maHocKy)}.xlsx", defaultInline: false);

    public Task<ApiBinaryResult> DownloadExamRoomListXlsxAsync(string maTui)
        => GetBinaryAsync($"exams/bags/{Uri.EscapeDataString(maTui)}/bm-exam-01", $"BM-EXAM-01_{maTui}.xlsx", defaultInline: false);

    public Task<ApiBinaryResult> DownloadBlindBagGradesXlsxAsync(string maTui)
        => GetBinaryAsync($"exams/bags/{Uri.EscapeDataString(maTui)}/grades/export", $"BM-EXAM-02_{maTui}.xlsx", defaultInline: false);

    public Task<ApiBinaryResult> DownloadDrlExportXlsxAsync(string maHocKy)
        => GetBinaryAsync($"drl/semesters/{Uri.EscapeDataString(maHocKy)}/export", $"BM-CTSV-01_{maHocKy}.xlsx", defaultInline: false);

    // ==================== Dashboard BI (API-106) ====================
    public Task<ApiEnvelope<DashboardBiViewModel>> GetDashboardBiAsync(string semester, string faculty, string cohort, string actor, IEnumerable<string> roles, bool refresh = false)
        => SendAsync<DashboardBiViewModel>(HttpMethod.Get,
            $"analytics/dashboard-bi?maHocKy={Uri.EscapeDataString(semester)}&maKhoa={Uri.EscapeDataString(faculty)}&nienKhoa={Uri.EscapeDataString(cohort)}{(refresh ? "&refresh=true" : "")}");

    // ==================== Notifications (API-014..017) ====================
    public Task<ApiEnvelope<List<NotificationItemDto>>> GetNotificationsAsync(string? maKhoaFilter)
        => SendAsync<List<NotificationItemDto>>(HttpMethod.Get, $"notifications?includeHidden=true&maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");

    public Task<ApiEnvelope<NotificationItemDto>> CreateNotificationAsync(string actor, string capThongBao, string? maKhoa, string tieuDe, bool coGhimTin, UploadFilePayload pdfFile)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "tieuDe", tieuDe);
        AddTextPart(form, "coGhimTin", coGhimTin ? "true" : "false");
        AddTextPart(form, "capThongBao", capThongBao);
        if (!string.IsNullOrWhiteSpace(maKhoa)) AddTextPart(form, "maKhoa", maKhoa);
        AddFilePart(form, "pdfFile", pdfFile);
        return SendMultipartAsync<NotificationItemDto>(HttpMethod.Post, "notifications", form);
    }

    public Task<ApiEnvelope<NotificationItemDto>> UpdateNotificationAsync(string actor, int maThongBao, string tieuDe, bool coGhimTin, UploadFilePayload? pdfFile)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "tieuDe", tieuDe);
        AddTextPart(form, "coGhimTin", coGhimTin ? "true" : "false");
        if (pdfFile != null) AddFilePart(form, "pdfFile", pdfFile);
        return SendMultipartAsync<NotificationItemDto>(HttpMethod.Put, $"notifications/{maThongBao}", form);
    }

    public Task<ApiEnvelope<NotificationItemDto>> ToggleNotificationStatusAsync(string actor, int maThongBao)
        => SendAsync<NotificationItemDto>(HttpMethod.Patch, $"notifications/{maThongBao}/visibility", new { });

    // ==================== Students & Provision Request (API-009, API-023..025, API-029) ====================
    public Task<ApiEnvelope<List<StudentRecordDto>>> GetStudentsAsync(string? keyword, string? trangThai)
        => SendAsync<List<StudentRecordDto>>(HttpMethod.Get, $"students?keyword={Uri.EscapeDataString(keyword ?? "")}&trangThai={Uri.EscapeDataString(trangThai ?? "")}");

    public Task<ApiEnvelope<StudentRecordDto>> CreateStudentAsync(string actor, CreateStudentRequest request)
    {
        request.NgaySinh = NormalizeIsoDate(request.NgaySinh);
        return SendAsync<StudentRecordDto>(HttpMethod.Post, "students", request);
    }

    public Task<ApiEnvelope<StudentRecordDto>> UpdateStudentAsync(string actor, UpdateStudentRequest request)
    {
        request.NgaySinh = NormalizeIsoDate(request.NgaySinh);
        return SendAsync<StudentRecordDto>(HttpMethod.Put, $"students/{Uri.EscapeDataString(request.MaSV)}", request);
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStudentsPartialCommitAsync(string actor, UploadFilePayload excelFile)
    {
        var form = new MultipartFormDataContent();
        AddFilePart(form, "excelFile", excelFile);
        return SendMultipartAsync<ImportPartialResultDto>(HttpMethod.Post, "students/import", form);
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> RequestStudentStatusChangeAsync(string actor, string maSV, string newStatus, string soQuyetDinh, string lyDo, UploadFilePayload? fileMinhChung)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "maSV", maSV);
        AddTextPart(form, "trangThaiMoi", newStatus);
        AddTextPart(form, "soQuyetDinh", soQuyetDinh);
        AddTextPart(form, "lyDo", lyDo);
        if (fileMinhChung != null) AddFilePart(form, "fileMinhChung", fileMinhChung);
        return SendMultipartAsync<ApprovalRequestDto>(HttpMethod.Post, "student-status-requests", form);
    }

    public async Task<ApiEnvelope<int>> SendAccountProvisionRequestAsync(string actor, string doiTuong, string? ghiChu)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "admin/accounts/provision-requests",
            JsonContent.Create(new { doiTuong, ghiChu }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<int>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        int count = ExtractIntField(raw, "pendingCount", "count", "maToTrinh");
        return ApiEnvelope<int>.Ok(count, raw.Message, raw.HttpStatus);
    }

    // ==================== Master Data (API-031..046) ====================
    public Task<ApiEnvelope<MasterDataViewModel>> GetMasterDataAsync(string? maKhoaFilter)
        => SendAsync<MasterDataViewModel>(HttpMethod.Get, $"master-data?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");

    public Task<ApiEnvelope<LecturerRecordDto>> CreateLecturerAsync(string actor, string maGV, string hoTen, string email, string maKhoa, string hocVi)
        => SendAsync<LecturerRecordDto>(HttpMethod.Post, "lecturers", new { maGV, hoTen, emailTruong = email, maKhoa, hocVi });

    public Task<ApiEnvelope<LecturerRecordDto>> UpdateLecturerAsync(string actor, LecturerRecordDto dto)
        => SendAsync<LecturerRecordDto>(HttpMethod.Put, $"lecturers/{Uri.EscapeDataString(dto.MaGV)}", dto);

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportLecturersPartialCommitAsync(string actor, UploadFilePayload excelFile)
    {
        var form = new MultipartFormDataContent();
        AddFilePart(form, "excelFile", excelFile);
        return SendMultipartAsync<ImportPartialResultDto>(HttpMethod.Post, "lecturers/import", form);
    }

    public Task<ApiEnvelope<LecturerRecordDto>> ToggleLecturerStatusAsync(string actor, string maGV)
        => SendAsync<LecturerRecordDto>(HttpMethod.Patch, $"lecturers/{Uri.EscapeDataString(maGV)}/toggle-status", new { });

    public Task<ApiEnvelope<AdminClassDto>> ChangeClassAdvisorAsync(string actor, string maLopHC, string maCVHTMoi, string ngayHieuLuc, string lyDo)
        => SendAsync<AdminClassDto>(HttpMethod.Put, $"admin-classes/{Uri.EscapeDataString(maLopHC)}/advisor",
            new { maCVHTMoi, ngayHieuLuc = NormalizeIsoDate(ngayHieuLuc), lyDo });

    public Task<ApiEnvelope<CourseDto>> UpdateCourseSyllabusAsync(string actor, string maMonHoc, int qt, int gk, int ck, UploadFilePayload? syllabusFile)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "tyTrongQT", qt.ToString(CultureInfo.InvariantCulture));
        AddTextPart(form, "tyTrongGK", gk.ToString(CultureInfo.InvariantCulture));
        AddTextPart(form, "tyTrongCK", ck.ToString(CultureInfo.InvariantCulture));
        if (syllabusFile != null) AddFilePart(form, "fileDeCuongPDF", syllabusFile);
        return SendMultipartAsync<CourseDto>(HttpMethod.Post, $"courses/{Uri.EscapeDataString(maMonHoc)}/syllabus", form);
    }

    public Task<ApiEnvelope<CourseDto>> ToggleCourseStatusAsync(string actor, string maMonHoc)
        => SendAsync<CourseDto>(HttpMethod.Patch, $"courses/{Uri.EscapeDataString(maMonHoc)}/status", new { });

    public Task<ApiEnvelope<SemesterDto>> UpdateSemesterTuitionDeadlineAsync(string actor, string maHocKy, string ngayHanChot, string lyDo)
        => SendAsync<SemesterDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}",
            new { ngayHanChotHocPhi = NormalizeIsoDate(ngayHanChot), lyDo });

    public Task<ApiEnvelope<FacultyDto>> CreateFacultyAsync(string actor, string maKhoa, string maSoKhoa, string tenKhoa, string emailKhoa)
        => SendAsync<FacultyDto>(HttpMethod.Post, "faculties", new { maKhoa, maSoKhoa, tenKhoa, emailKhoa });

    public Task<ApiEnvelope<FacultyDto>> ToggleFacultyStatusAsync(string actor, string maKhoa)
        => SendAsync<FacultyDto>(HttpMethod.Patch, $"faculties/{Uri.EscapeDataString(maKhoa)}/status", new { });

    public Task<ApiEnvelope<MajorDto>> CreateMajorAsync(string actor, string maNganh, string maKhoa, string tenNganh, string bacHe, string kyHieuBacHe, decimal thoiGianToiDa)
        => SendAsync<MajorDto>(HttpMethod.Post, "majors", new { maNganh, maKhoa, tenNganh, bacHeDaoTao = bacHe, kyHieuBacHe, thoiGianToiDa });

    public Task<ApiEnvelope<MajorDto>> ToggleMajorStatusAsync(string actor, string maNganh)
        => SendAsync<MajorDto>(HttpMethod.Patch, $"majors/{Uri.EscapeDataString(maNganh)}/status", new { });

    public Task<ApiEnvelope<AdminClassDto>> CreateAdminClassAsync(string actor, string maLopHC, string tenLopHC, string maNganh, string nienKhoa, string maCVHT)
        => SendAsync<AdminClassDto>(HttpMethod.Post, "admin-classes", new { maLopHC, tenLopHC, maNganh, nienKhoa, maCVHT });

    public Task<ApiEnvelope<AdminClassDto>> ToggleAdminClassStatusAsync(string actor, string maLopHC)
        => SendAsync<AdminClassDto>(HttpMethod.Patch, $"admin-classes/{Uri.EscapeDataString(maLopHC)}/status", new { });

    public Task<ApiEnvelope<RoomDto>> CreateRoomAsync(string actor, string maPhong, string tenPhong, int sucChua, string loaiPhong)
        => SendAsync<RoomDto>(HttpMethod.Post, "rooms", new { maPhong, tenPhong, sucChuaToiDa = sucChua, loaiPhong });

    public Task<ApiEnvelope<RoomDto>> UpdateRoomAsync(string actor, string maPhong, int sucChua, string trangThai)
        => SendAsync<RoomDto>(HttpMethod.Put, $"rooms/{Uri.EscapeDataString(maPhong)}", new { sucChuaToiDa = sucChua, trangThai });

    public Task<ApiEnvelope<HolidayDto>> CreateHolidayAsync(string actor, string maHocKy, string maKyNghi, string tenNgayLe, string tuNgay, string denNgay)
        => SendAsync<HolidayDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}/holidays",
            new { maKyNghi, tenNgayLe, tuNgay = NormalizeIsoDate(tuNgay), denNgay = NormalizeIsoDate(denNgay) });

    public async Task<ApiEnvelope<bool>> DeleteHolidayAsync(string actor, string maHocKy, string maKyNghi)
    {
        var hk = string.IsNullOrWhiteSpace(maHocKy) ? "HK1_2627" : maHocKy.Trim();
        var raw = await SendRawAsync(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(hk)}/holidays",
            JsonContent.Create(new { removeMaKyNghi = maKyNghi }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<bool>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<bool>.Ok(true, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<CourseDto>> CreateCourseAsync(string actor, CourseDto dto)
        => SendAsync<CourseDto>(HttpMethod.Post, "courses", dto);

    public Task<ApiEnvelope<SemesterDto>> CreateSemesterAsync(string actor, SemesterDto dto)
    {
        dto.NgayBatDau = NormalizeIsoDate(dto.NgayBatDau);
        dto.NgayKetThuc = NormalizeIsoDate(dto.NgayKetThuc);
        dto.NgayChotSoDK = NormalizeIsoDate(dto.NgayChotSoDK);
        dto.NgayHanChotHocPhi = NormalizeIsoDate(dto.NgayHanChotHocPhi);
        return SendAsync<SemesterDto>(HttpMethod.Post, "semesters", dto);
    }

    // ==================== Curriculum & Cert Catalog (API-042..046) ====================
    public Task<ApiEnvelope<List<CurriculumVersionDto>>> GetCurriculaAsync()
        => SendAsync<List<CurriculumVersionDto>>(HttpMethod.Get, "curricula");

    public Task<ApiEnvelope<List<CertCatalogDto>>> GetCertCatalogAsync()
        => SendAsync<List<CertCatalogDto>>(HttpMethod.Get, "certificate-types");

    public Task<ApiEnvelope<CurriculumVersionDto>> CreateCurriculumAsync(string actor, CurriculumVersionDto dto)
        => SendAsync<CurriculumVersionDto>(HttpMethod.Post, "curricula", dto);

    public Task<ApiEnvelope<CurriculumVersionDto>> UpdateCurriculumAsync(string actor, CurriculumVersionDto dto)
        => SendAsync<CurriculumVersionDto>(HttpMethod.Put, $"curricula/{Uri.EscapeDataString(dto.MaCTK)}", dto);

    public Task<ApiEnvelope<CurriculumVersionDto>> CloneCurriculumAsync(string actor, CloneCurriculumRequest request)
        => SendAsync<CurriculumVersionDto>(HttpMethod.Post, $"curricula/{Uri.EscapeDataString(request.SourceMaCTK)}/clone", request);

    public Task<ApiEnvelope<CurriculumCourseItemDto>> AddCourseToCurriculumAsync(string actor, CurriculumCourseItemDto item)
        => SendAsync<CurriculumCourseItemDto>(HttpMethod.Post, $"curricula/{Uri.EscapeDataString(item.MaCTK)}/courses", item);

    public async Task<ApiEnvelope<bool>> RemoveCourseFromCurriculumAsync(string actor, string maCTK, string maMonHoc)
    {
        var raw = await SendRawAsync(HttpMethod.Patch, $"curricula/{Uri.EscapeDataString(maCTK)}/courses/{Uri.EscapeDataString(maMonHoc)}/remove",
            JsonContent.Create(new { }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<bool>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<bool>.Ok(true, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<CertCatalogDto>> CreateCertCatalogAsync(string actor, CertCatalogDto dto)
        => SendAsync<CertCatalogDto>(HttpMethod.Post, "certificate-types", dto);

    public Task<ApiEnvelope<CertCatalogDto>> ToggleCertCatalogStatusAsync(string actor, string maLoaiCC)
        => SendAsync<CertCatalogDto>(HttpMethod.Patch, $"certificate-types/{Uri.EscapeDataString(maLoaiCC)}/status", new { });

    // ==================== Planning (API-047..059) ====================
    public Task<ApiEnvelope<PlanningViewModel>> GetPlanningDataAsync(string? maKhoaFilter)
        => SendAsync<PlanningViewModel>(HttpMethod.Get, $"planning?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");

    public async Task<ApiEnvelope<string>> CheckSectionConflictAsync(CreateSectionRequest request)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "course-sections/check-conflict", JsonContent.Create(request, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<string>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<string>.Ok(raw.Message, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<CourseSectionDto>> CreateCourseSectionAsync(string actor, CreateSectionRequest request)
        => SendAsync<CourseSectionDto>(HttpMethod.Post, "course-sections", request);

    public Task<ApiEnvelope<CourseSectionDto>> UpdateSectionCapacityAndOpenAsync(string actor, string maLHP, int siSoToiDa, bool openNow)
        => SendAsync<CourseSectionDto>(HttpMethod.Patch, $"course-sections/{Uri.EscapeDataString(maLHP)}/capacity", new { siSoToiDa, openNow });

    public Task<ApiEnvelope<CourseSectionDto>> AssignLecturerToSectionAsync(string actor, string maLHP, string maGV)
        => SendAsync<CourseSectionDto>(HttpMethod.Put, $"course-sections/{Uri.EscapeDataString(maLHP)}/assign-lecturer", new { maGV });

    public Task<ApiEnvelope<MakeupRequestDto>> DecideMakeupRequestAsync(string actor, int maPhieuDayBu, bool approve, string? ghiChu)
        => SendAsync<MakeupRequestDto>(HttpMethod.Post, $"makeup-classes/{maPhieuDayBu}/decide", new { action = approve ? "APPROVE" : "REJECT", ghiChu });

    public Task<ApiEnvelope<SemesterDto>> UpdateRegistrationPhaseAsync(string actor, string maHocKy, string newPhase)
    {
        if (string.Equals(newPhase, "Đã khóa sổ đăng ký", StringComparison.OrdinalIgnoreCase))
            return SendAsync<SemesterDto>(HttpMethod.Post, $"semesters/{Uri.EscapeDataString(maHocKy)}/lock-registrations", new { });

        return SendAsync<SemesterDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}/registration-periods", new { trangThaiDotDK = newPhase });
    }

    public Task<ApiEnvelope<SemesterDto>> UpdateRegistrationScheduleAsync(string actor, string maHocKy, string dotChinhStart, string dotChinhEnd, string dotDieuChinhStart, string dotDieuChinhEnd)
        => SendAsync<SemesterDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}/registration-periods", new
        {
            dotChinhStart = NormalizeIsoDateTime(dotChinhStart),
            dotChinhEnd = NormalizeIsoDateTime(dotChinhEnd),
            dotDieuChinhStart = NormalizeIsoDateTime(dotDieuChinhStart),
            dotDieuChinhEnd = NormalizeIsoDateTime(dotDieuChinhEnd)
        });

    public Task<ApiEnvelope<ApprovalRequestDto>> RequestCancelSectionsAsync(string actor, List<string> maLHPList, string loaiDeXuat, string lyDo, UploadFilePayload? fileMinhChung)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "maLHPList", string.Join(",", maLHPList));
        AddTextPart(form, "loaiDeXuat", loaiDeXuat);
        AddTextPart(form, "lyDo", lyDo);
        if (fileMinhChung != null) AddFilePart(form, "fileMinhChung", fileMinhChung);
        return SendMultipartAsync<ApprovalRequestDto>(HttpMethod.Post, "course-sections/cancel-requests", form);
    }

    // ==================== Finance (API-060, API-068..072) ====================
    public Task<ApiEnvelope<FinanceViewModel>> GetFinanceDataAsync(string? maHocKy = null, string? maKhoa = null)
        => SendAsync<FinanceViewModel>(HttpMethod.Get, $"finance/overview?maHocKy={Uri.EscapeDataString(maHocKy ?? "")}&maKhoa={Uri.EscapeDataString(maKhoa ?? "")}");

    public Task<ApiEnvelope<VietQrQueueItemDto>> ReconcileVietQrAsync(string actor, ReconcileVietQrRequest request)
    {
        var normalizedAction = string.Equals(request.Action, "PARTIAL", StringComparison.OrdinalIgnoreCase)
            ? "CONFIRM_PARTIAL"
            : request.Action;

        return SendAsync<VietQrQueueItemDto>(HttpMethod.Post, $"vietqr-transactions/{request.MaGiaoDichQR}/reconcile", new
        {
            action = normalizedAction,
            maGDNganHang = request.MaGDNganHang,
            soTienThucNhan = request.SoTienThucNhan,
            lyDoTuChoi = request.LyDo,
            lyDo = request.LyDo
        });
    }

    public Task<ApiEnvelope<FeeConfigDto>> SaveFeeConfigAsync(string actor, FeeConfigDto config)
        => SendAsync<FeeConfigDto>(HttpMethod.Put, $"finance/semesters/{Uri.EscapeDataString(config.MaHocKy)}/fee-config", config);

    public Task<ApiEnvelope<RefundRequestDto>> ProcessRefundAsync(string actor, int maPhieuHoan, string hinhThuc, string ghiChu)
    {
        var normalized = hinhThuc?.Trim().ToUpperInvariant() switch
        {
            "KHAU_TRU" => "KHAU_TRU_KY_SAU",
            "HOAN_TIEN" => "CHI_HOAN_TIEN",
            _ => hinhThuc
        };
        return SendAsync<RefundRequestDto>(HttpMethod.Post, $"finance/refunds/{maPhieuHoan}/process",
            new { hinhThucXuLy = normalized, ghiChuChungTu = ghiChu });
    }

    // ==================== Exams & Grade Appeals (API-078..089) ====================
    public Task<ApiEnvelope<ExamsViewModel>> GetExamsDataAsync(string? maKhoaFilter)
        => SendAsync<ExamsViewModel>(HttpMethod.Get, $"exams/overview?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");

    public Task<ApiEnvelope<ExamNominationDto>> SaveExamNominationsAsync(string actor, string maLHP, List<string> coiThiCodes, List<string> chamThiCodes, List<string> phucKhaoCodes)
        => SendAsync<ExamNominationDto>(HttpMethod.Post, "exams/nominations", new { maLHP, coiThiCodes, chamThiCodes, phucKhaoCodes });

    public Task<ApiEnvelope<ExamNominationDto>> ConfirmPaperHandoverAsync(string actor, string maLHP)
        => SendAsync<ExamNominationDto>(HttpMethod.Patch, $"exams/{Uri.EscapeDataString(maLHP)}/paper-handover", new { daBanGiaoDeThi = true });

    public Task<ApiEnvelope<ExamBagAdminDto>> RunEligibilityAndCreateBagAsync(string actor, string maLHP, string phongThi, string ngayCaThi, string cbct1, string cbct2)
        => SendAsync<ExamBagAdminDto>(HttpMethod.Post, "exams/eligibility/run", new { maLHP, phongThi, ngayCaThi, cbct1, cbct2 });

    public Task<ApiEnvelope<ExamBagAdminDto>> GeneratePhachAndAssignAsync(string actor, string maTui, string maGVCham)
        => SendAsync<ExamBagAdminDto>(HttpMethod.Put, $"exams/bags/{Uri.EscapeDataString(maTui)}/assign-grader", new { maGVCham });

    public Task<ApiEnvelope<ExamBagAdminDto>> MergeAndPublishBagAsync(string actor, string maTui)
        => SendAsync<ExamBagAdminDto>(HttpMethod.Post, $"exams/course-sections/{Uri.EscapeDataString(maTui)}/merge-publish", new { });

    public Task<ApiEnvelope<GradeAppealDto>> ProcessGradeAppealAsync(string actor, int maDonPK, decimal diemMoi, string ghiChu)
        => SendAsync<GradeAppealDto>(HttpMethod.Patch, $"grade-appeals/{maDonPK}", new { diemMoi, ghiChu });

    public Task<ApiEnvelope<ApprovalRequestDto>> CreateGradeUnlockRequestAsync(string actor, CreateGradeUnlockRequest request, List<UploadFilePayload>? files)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "maSV", request.MaSV);
        AddTextPart(form, "maLHP", request.MaLHP);
        AddTextPart(form, "loaiDiemSua", request.LoaiDiemSua);
        AddTextPart(form, "diemCu", request.DiemCu.ToString(CultureInfo.InvariantCulture));
        AddTextPart(form, "diemDeXuat", request.DiemDeXuat.ToString(CultureInfo.InvariantCulture));
        AddTextPart(form, "lyDoSuaDiem", request.LyDo);
        AddTextPart(form, "lyDo", request.LyDo);
        if (request.MaDonPK.HasValue) AddTextPart(form, "maDonPK", request.MaDonPK.Value.ToString(CultureInfo.InvariantCulture));
        if (files != null)
        {
            foreach (var f in files)
                AddFilePart(form, "files", f);
        }
        return SendMultipartAsync<ApprovalRequestDto>(HttpMethod.Post, "grade-appeals/unlock-requests", form);
    }

    // ==================== Approvals (API-030, API-077) ====================
    public Task<ApiEnvelope<List<ApprovalRequestDto>>> GetApprovalsAsync(string? filterStage)
        => SendAsync<List<ApprovalRequestDto>>(HttpMethod.Get, $"approvals?stage={Uri.EscapeDataString(filterStage ?? "")}");

    public Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalTpdtAsync(string actor, int maToTrinh, string action, string yKien)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, $"approvals/{maToTrinh}/decide", new { action, ghiChu = yKien });

    public Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalBghAsync(string actor, int maToTrinh, bool approve, string soQuyetDinh, string yKien)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, $"approvals/{maToTrinh}/decide", new { action = approve ? "APPROVE" : "REJECT", soQuyetDinh, ghiChu = yKien });

    // ==================== CTSV (API-062..063, API-090..095) ====================
    public Task<ApiEnvelope<CtsvViewModel>> GetCtsvDataAsync()
        => SendAsync<CtsvViewModel>(HttpMethod.Get, "ctsv/overview");

    public Task<ApiEnvelope<DrlPeriodConfigDto>> SaveDrlPeriodConfigAsync(string actor, DrlPeriodConfigDto config)
    {
        config.HanCuTru = NormalizeIsoDate(config.HanCuTru);
        config.HanCap1SV = NormalizeIsoDate(config.HanCap1SV);
        config.HanCap2CVHT = NormalizeIsoDate(config.HanCap2CVHT);
        config.HanCap3CTSV = NormalizeIsoDate(config.HanCap3CTSV);
        return SendAsync<DrlPeriodConfigDto>(HttpMethod.Put, $"ctsv/drl-config/{Uri.EscapeDataString(config.MaHocKy)}", config);
    }

    public async Task<ApiEnvelope<int>> InitFloor70Async(string actor, string maHocKy)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "ctsv/discipline/init-floor",
            JsonContent.Create(new { maHocKy }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<int>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        int inserted = ExtractIntField(raw, "insertedCount", "createdCount", "count");
        return ApiEnvelope<int>.Ok(inserted, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportDisciplineResultsAsync(string actor, string maHocKy, UploadFilePayload excelFile)
    {
        var form = new MultipartFormDataContent();
        if (!string.IsNullOrWhiteSpace(maHocKy)) AddTextPart(form, "maHocKy", maHocKy);
        AddFilePart(form, "excelSHCD_SK", excelFile);
        return SendMultipartAsync<ImportPartialResultDto>(HttpMethod.Post, "ctsv/discipline/import", form);
    }

    public Task<ApiEnvelope<BhytQueueDto>> DecideBhytAsync(string actor, int maHoSo, bool approve, string? lyDoTuChoi)
        => SendAsync<BhytQueueDto>(HttpMethod.Post, $"health-insurance/{maHoSo}/decide", new { decision = approve ? "APPROVE" : "REJECT", lyDoTuChoi });

    public Task<ApiEnvelope<PolicyExemptionDto>> ApplyPolicyExemptionAsync(string actor, string maSV, string dienChinhSach, decimal phanTramMienGiam, string lyDo)
        => SendAsync<PolicyExemptionDto>(HttpMethod.Post, "finance/policy-exemptions", new { maSV, dienChinhSach, phanTramMienGiam, lyDo });

    public Task<ApiEnvelope<DrlLevel3Dto>> LockDrlLevel3Async(string actor, int maPhieuDRL, int diemChot)
        => SendAsync<DrlLevel3Dto>(HttpMethod.Post, $"drl/{maPhieuDRL}/ctsv-lock", new { diemChot });

    public async Task<ApiEnvelope<int>> LockAllDrlLevel3Async(string actor, string maHocKy)
    {
        var raw = await SendRawAsync(HttpMethod.Post, $"drl/semesters/{Uri.EscapeDataString(maHocKy)}/ctsv-lock",
            JsonContent.Create(new { }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<int>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        int locked = ExtractIntField(raw, "lockedCount", "count");
        return ApiEnvelope<int>.Ok(locked, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<CtsvActivityDto>> CreateCtsvActivityAsync(string actor, string maHD, string tenHD, string ngayTC, int diemM3, decimal ngayCTXH)
        => SendAsync<CtsvActivityDto>(HttpMethod.Post, "ctsv/activities", new
        {
            maHoatDong = maHD,
            tenHoatDong = tenHD,
            ngayToChuc = NormalizeIsoDate(ngayTC),
            diemCongMuc3 = diemM3,
            soNgayCTXH = ngayCTXH
        });

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportActivityParticipantsAsync(string actor, string maHoatDong, UploadFilePayload excelFile)
    {
        var form = new MultipartFormDataContent();
        AddFilePart(form, "excelParticipants", excelFile);
        return SendMultipartAsync<ImportPartialResultDto>(HttpMethod.Post, $"ctsv/activities/{Uri.EscapeDataString(maHoatDong)}/participants/import", form);
    }

    // ==================== Graduation, Thesis, Certs & Academic Eval (API-097..104) ====================
    public Task<ApiEnvelope<GraduationViewModel>> GetGraduationDataAsync(int namXetTN, string maDotXetTN)
        => SendAsync<GraduationViewModel>(HttpMethod.Get, $"graduations/overview?namXetTN={namXetTN}&maDotXetTN={Uri.EscapeDataString(maDotXetTN)}");

    public Task<ApiEnvelope<ThesisBatchDto>> CreateThesisBatchAsync(string actor, int namToChuc, int dotSo, string ngayMoDK, string hanNop, string ngayBaoVe)
        => SendAsync<ThesisBatchDto>(HttpMethod.Post, "theses/batches", new
        {
            namToChuc,
            dotSo,
            ngayMoDK = NormalizeIsoDate(ngayMoDK),
            hanNop = NormalizeIsoDate(hanNop),
            ngayBaoVe = NormalizeIsoDate(ngayBaoVe)
        });

    public Task<ApiEnvelope<ThesisRegistrationAdminDto>> AssignThesisTopicAsync(string actor, int maKhoaLuan, string maSV, string tenDeTai, string gvhd, string gvpb, string hoiDong)
        => SendAsync<ThesisRegistrationAdminDto>(HttpMethod.Post, "theses/registrations", new { maKhoaLuan, maSV, tenDeTai, gvhd, gvpb, hoiDong });

    public Task<ApiEnvelope<ThesisRegistrationAdminDto>> GradeAndLockThesisAsync(string actor, int regId, decimal diemGVHD, decimal diemGVPB, decimal diemHoiDong, bool lockNow)
        => SendAsync<ThesisRegistrationAdminDto>(HttpMethod.Put, $"theses/registrations/{regId}/grades", new { diemGVHD, diemGVPB, diemHoiDong, lockNow });

    public async Task<ApiEnvelope<List<GraduationEvalRowDto>>> RunGraduationEvaluationBatchAsync(string actor, int namXetTN, string maDotXetTN)
    {
        var raw = await SendRawAsync(HttpMethod.Post, $"graduations/batches/{Uri.EscapeDataString(maDotXetTN)}/run",
            JsonContent.Create(new { namXetTN }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<List<GraduationEvalRowDto>>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);

        List<GraduationEvalRowDto> items = new();
        if (!string.IsNullOrWhiteSpace(raw.DataRawJson))
        {
            try
            {
                using var doc = JsonDocument.Parse(raw.DataRawJson);
                if (doc.RootElement.ValueKind == JsonValueKind.Array)
                {
                    items = JsonSerializer.Deserialize<List<GraduationEvalRowDto>>(raw.DataRawJson, JsonOpts) ?? new();
                }
                else if (doc.RootElement.ValueKind == JsonValueKind.Object && TryGetPropertyIgnoreCase(doc.RootElement, "items", out var itemsEl))
                {
                    items = JsonSerializer.Deserialize<List<GraduationEvalRowDto>>(itemsEl.GetRawText(), JsonOpts) ?? new();
                }
            }
            catch (JsonException) { }
        }
        return ApiEnvelope<List<GraduationEvalRowDto>>.Ok(items, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> SubmitGraduationApprovalAsync(string actor, int namXetTN, string maDotXetTN)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, $"graduations/batches/{Uri.EscapeDataString(maDotXetTN)}/submit", new { namXetTN });

    public Task<ApiEnvelope<PendingCertificateDto>> VerifyCertificateAsync(string actor, int maCC, bool approve, string? lyDoTuChoi)
        => SendAsync<PendingCertificateDto>(HttpMethod.Post, $"certificates/{maCC}/verify", new { decision = approve ? "VALID" : "REJECT", lyDoTuChoi });

    public Task<ApiEnvelope<InternalCertificateIssueDto>> IssueInternalCertificateAsync(string actor, string maSV, string maLoaiCC, string soHieuChungChi)
        => SendAsync<InternalCertificateIssueDto>(HttpMethod.Post, "certificates/internal-issue", new { maSV, maLoaiCC, soHieuChungChi });

    public Task<ApiEnvelope<AcademicEvalSummaryDto>> RunAcademicEvaluationAsync(string actor, string maLoai, string? maHocKy, bool createApproval)
        => SendAsync<AcademicEvalSummaryDto>(HttpMethod.Post, "evaluations/run", new { evaluationType = maLoai, maHocKy, createApproval });

    // ==================== System Admin (API-007..013, API-018..022) ====================
    public Task<ApiEnvelope<SystemAdminViewModel>> GetSystemAdminDataAsync(string? auditKeyword = null, string? auditAction = null)
        => SendAsync<SystemAdminViewModel>(HttpMethod.Get, $"admin/overview?keyword={Uri.EscapeDataString(auditKeyword ?? "")}&action={Uri.EscapeDataString(auditAction ?? "")}");

    public async Task<ApiEnvelope<int>> BulkProvisionAccountsAsync(string actor, string? doiTuongFilter)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "admin/accounts/bulk-provision",
            JsonContent.Create(new { doiTuongFilter }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<int>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        int count = ExtractIntField(raw, "provisionedCount", "count");
        return ApiEnvelope<int>.Ok(count, raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<StaffAccountDto>> CreateStaffAccountAsync(string actor, string maCBNV, string hoTen, string email, string phongBan, string chucDanh, string role, string? maKhoa)
        => SendAsync<StaffAccountDto>(HttpMethod.Post, "admin/staff", new { maCBNV, hoTen, emailTruong = email, phongBan, chucDanh, maRole = role, maKhoa });

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStaffPartialCommitAsync(string actor, UploadFilePayload excelFile)
    {
        var form = new MultipartFormDataContent();
        AddFilePart(form, "excelFile", excelFile);
        return SendMultipartAsync<ImportPartialResultDto>(HttpMethod.Post, "admin/staff/import", form);
    }

    public Task<ApiEnvelope<StaffAccountDto>> ToggleStaffWorkStatusAsync(string actor, string maCBNV)
        => SendAsync<StaffAccountDto>(HttpMethod.Patch, $"admin/accounts/{Uri.EscapeDataString(maCBNV)}/status", new { });

    public Task<ApiEnvelope<StaffAccountDto>> UpdateStaffRolesAsync(string actor, string maTaiKhoan, List<string> roles)
        => SendAsync<StaffAccountDto>(HttpMethod.Put, $"admin/accounts/{Uri.EscapeDataString(maTaiKhoan)}/roles", new { roles });

    public Task<ApiEnvelope<RoleSummaryDto>> CreateRoleAsync(string actor, string maRole, string tenVaiTro, string moTa)
        => SendAsync<RoleSummaryDto>(HttpMethod.Post, "admin/roles", new { maRole, tenVaiTro, moTa });

    public Task<ApiEnvelope<RoleSummaryDto>> ToggleRoleStatusAsync(string actor, string maRole)
        => SendAsync<RoleSummaryDto>(HttpMethod.Patch, $"admin/roles/{Uri.EscapeDataString(maRole)}/status", new { });

    public Task<ApiEnvelope<RoleSummaryDto>> UpdateRolePermissionsListAsync(string actor, string maRole, List<string> permissions)
        => SendAsync<RoleSummaryDto>(HttpMethod.Put, $"admin/roles/{Uri.EscapeDataString(maRole)}/permissions", new { maQuyenList = permissions });

    public Task<ApiEnvelope<MigrationStepStatusDto>> ImportMigrationStepAsync(string actor, int stepNumber, string nienKhoa, UploadFilePayload excelFile)
    {
        var form = new MultipartFormDataContent();
        AddTextPart(form, "nienKhoa", nienKhoa);
        AddFilePart(form, "excelFile", excelFile);
        return SendMultipartAsync<MigrationStepStatusDto>(HttpMethod.Post, $"migration/step/{stepNumber}/import", form);
    }

    public async Task<ApiEnvelope<string>> RecalculateMigrationCpaAsync(string actor)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "migration/recalculate-cpa", JsonContent.Create(new { }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<string>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<string>.Ok(raw.Message, raw.Message, raw.HttpStatus);
    }

    public async Task<ApiEnvelope<bool>> ApproveMigrationTpdtAsync(string actor, string soBienBan)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "migration/approve", JsonContent.Create(new { soBienBan }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<bool>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<bool>.Ok(ExtractBoolField(raw, "approved"), raw.Message, raw.HttpStatus);
    }

    public async Task<ApiEnvelope<bool>> LockMigrationToolAsync(string actor, string soBienBan)
    {
        var raw = await SendRawAsync(HttpMethod.Post, "migration/lock", JsonContent.Create(new { soBienBan }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<bool>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<bool>.Ok(ExtractBoolField(raw, "migrationLocked"), raw.Message, raw.HttpStatus);
    }

    public Task<ApiEnvelope<BackupRecordDto>> CreateManualBackupAsync(string actor, string loaiSaoLuu)
        => SendAsync<BackupRecordDto>(HttpMethod.Post, "admin/backups", new { backupType = loaiSaoLuu });

    public async Task<ApiEnvelope<string>> RestoreBackupAsync(string actor, int backupId)
    {
        var raw = await SendRawAsync(HttpMethod.Post, $"admin/backups/{backupId}/restore", JsonContent.Create(new { }, options: JsonOpts));
        if (!raw.Success) return ApiEnvelope<string>.Fail(raw.HttpStatus, raw.Code, raw.Message, raw.Errors);
        return ApiEnvelope<string>.Ok(raw.Message, raw.Message, raw.HttpStatus);
    }
}
