using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using STU.AcademicPortal.AdminMvc.Models;

namespace STU.AcademicPortal.AdminMvc.Services;

public class JavaCoreApiClient : IJavaCoreApiClient
{
    private readonly HttpClient _http;
    private readonly IHttpContextAccessor _httpContext;
    private static readonly JsonSerializerOptions JsonOpts = new() { PropertyNameCaseInsensitive = true };

    public JavaCoreApiClient(HttpClient http, IHttpContextAccessor httpContext)
    {
        _http = http;
        _httpContext = httpContext;
    }

    private void AttachBffHeaders(HttpRequestMessage req, string? clientIp = null)
    {
        var ctx = _httpContext.HttpContext;
        var jwt = ctx?.Session.GetString("InternalJwt");
        if (!string.IsNullOrWhiteSpace(jwt))
            req.Headers.Authorization = new AuthenticationHeaderValue("Bearer", jwt);
        var ip = clientIp ?? ctx?.Connection.RemoteIpAddress?.ToString() ?? "127.0.0.1";
        req.Headers.TryAddWithoutValidation("X-Forwarded-For", ip);
    }

    private async Task<ApiEnvelope<T>> SendAsync<T>(HttpMethod method, string relativeUrl, object? body = null, string? clientIp = null)
    {
        using var req = new HttpRequestMessage(method, relativeUrl);
        AttachBffHeaders(req, clientIp);
        if (body != null) req.Content = JsonContent.Create(body);

        try
        {
            using var res = await _http.SendAsync(req);
            var env = await res.Content.ReadFromJsonAsync<ApiEnvelope<T>>(JsonOpts);
            if (env != null)
            {
                env.HttpStatus = (int)res.StatusCode;
                return env;
            }
            return ApiEnvelope<T>.Fail((int)res.StatusCode, "ERR-SYS-001", $"Máy chủ trả về mã trạng thái {(int)res.StatusCode}.");
        }
        catch (Exception ex)
        {
            return ApiEnvelope<T>.Fail(503, "ERR-SYS-503", $"Không thể kết nối máy chủ nghiệp vụ: {ex.Message}");
        }
    }

    // Auth & OTP (API-001..006)
    public Task<ApiEnvelope<AdminLoginResponse>> LoginAsync(AdminLoginRequest request, string clientIp)
        => SendAsync<AdminLoginResponse>(HttpMethod.Post, "auth/login", new { username = request.Username, password = request.Password }, clientIp);
    public Task<ApiEnvelope<object>> ChangePasswordAsync(string actor, ChangePasswordRequest request)
        => SendAsync<object>(HttpMethod.Put, "auth/change-password", new { currentPassword = request.CurrentPassword, newPassword = request.NewPassword });
    public Task<ApiEnvelope<string>> SendForgotPasswordOtpAsync(ForgotPasswordOtpRequest request, string clientIp)
        => SendAsync<string>(HttpMethod.Post, "auth/forgot-password/otp", new { maTaiKhoan = request.MaTaiKhoan, emailTruong = request.EmailTruong }, clientIp);
    public Task<ApiEnvelope<object>> ResetPasswordWithOtpAsync(ForgotPasswordResetRequest request)
        => SendAsync<object>(HttpMethod.Post, "auth/forgot-password/reset", new { maTaiKhoan = request.MaTaiKhoan, otpCode = request.OtpCode, newPassword = request.NewPassword });

    // Dashboard BI (API-106)
    public Task<ApiEnvelope<DashboardBiViewModel>> GetDashboardBiAsync(string semester, string faculty, string cohort, string actor, IEnumerable<string> roles)
        => SendAsync<DashboardBiViewModel>(HttpMethod.Get, $"analytics/dashboard-bi?maHocKy={Uri.EscapeDataString(semester)}&maKhoa={Uri.EscapeDataString(faculty)}&nienKhoa={Uri.EscapeDataString(cohort)}");

    // Notifications (API-014..017)
    public Task<ApiEnvelope<List<NotificationItemDto>>> GetNotificationsAsync(string? maKhoaFilter)
        => SendAsync<List<NotificationItemDto>>(HttpMethod.Get, $"notifications?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");
    public Task<ApiEnvelope<NotificationItemDto>> CreateNotificationAsync(string actor, string capThongBao, string? maKhoa, string tieuDe, bool coGhimTin, string fileName, long fileSize, byte[] headerBytes)
        => SendAsync<NotificationItemDto>(HttpMethod.Post, "notifications", new { tieuDe, coGhimTin, fileName, fileSize });
    public Task<ApiEnvelope<NotificationItemDto>> UpdateNotificationAsync(string actor, int maThongBao, string tieuDe, bool coGhimTin, string? fileName, long fileSize, byte[]? headerBytes)
        => SendAsync<NotificationItemDto>(HttpMethod.Put, $"notifications/{maThongBao}", new { tieuDe, coGhimTin, fileName, fileSize });
    public Task<ApiEnvelope<NotificationItemDto>> ToggleNotificationStatusAsync(string actor, int maThongBao)
        => SendAsync<NotificationItemDto>(HttpMethod.Patch, $"notifications/{maThongBao}/visibility");

    // Students & Provision Request (API-009, API-023..025, API-029)
    public Task<ApiEnvelope<List<StudentRecordDto>>> GetStudentsAsync(string? keyword, string? trangThai)
        => SendAsync<List<StudentRecordDto>>(HttpMethod.Get, $"students?keyword={Uri.EscapeDataString(keyword ?? "")}&trangThai={Uri.EscapeDataString(trangThai ?? "")}");
    public Task<ApiEnvelope<StudentRecordDto>> CreateStudentAsync(string actor, CreateStudentRequest request)
        => SendAsync<StudentRecordDto>(HttpMethod.Post, "students", request);
    public Task<ApiEnvelope<StudentRecordDto>> UpdateStudentAsync(string actor, UpdateStudentRequest request)
        => SendAsync<StudentRecordDto>(HttpMethod.Put, $"students/{Uri.EscapeDataString(request.MaSV)}", request);
    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStudentsPartialCommitAsync(string actor, string fileName, List<CreateStudentRequest> rows)
        => SendAsync<ImportPartialResultDto>(HttpMethod.Post, "students/import", new { fileName, rows });
    public Task<ApiEnvelope<ApprovalRequestDto>> RequestStudentStatusChangeAsync(string actor, string maSV, string newStatus, string soQuyetDinh, string lyDo, string? minhChungFile)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, "student-status-requests", new { maSV, newStatus, soQuyetDinh, lyDo, minhChungFile });
    public Task<ApiEnvelope<int>> SendAccountProvisionRequestAsync(string actor, string doiTuong, string? ghiChu)
        => SendAsync<int>(HttpMethod.Post, "admin/accounts/provision-requests", new { doiTuong, ghiChu });

    // Master Data (API-031..046)
    public Task<ApiEnvelope<MasterDataViewModel>> GetMasterDataAsync(string? maKhoaFilter)
        => SendAsync<MasterDataViewModel>(HttpMethod.Get, $"master-data?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");
    public Task<ApiEnvelope<LecturerRecordDto>> CreateLecturerAsync(string actor, string maGV, string hoTen, string email, string maKhoa, string hocVi)
        => SendAsync<LecturerRecordDto>(HttpMethod.Post, "lecturers", new { maGV, hoTen, emailTruong = email, maKhoa, hocVi });
    public Task<ApiEnvelope<LecturerRecordDto>> UpdateLecturerAsync(string actor, LecturerRecordDto dto)
        => SendAsync<LecturerRecordDto>(HttpMethod.Put, $"lecturers/{Uri.EscapeDataString(dto.MaGV)}", dto);
    public Task<ApiEnvelope<ImportPartialResultDto>> ImportLecturersPartialCommitAsync(string actor, string fileName, List<LecturerRecordDto> rows)
        => SendAsync<ImportPartialResultDto>(HttpMethod.Post, "lecturers/import", new { fileName, rows });
    public Task<ApiEnvelope<LecturerRecordDto>> ToggleLecturerStatusAsync(string actor, string maGV)
        => SendAsync<LecturerRecordDto>(HttpMethod.Patch, $"lecturers/{Uri.EscapeDataString(maGV)}/toggle-status");
    public Task<ApiEnvelope<AdminClassDto>> ChangeClassAdvisorAsync(string actor, string maLopHC, string maCVHTMoi, string ngayHieuLuc, string lyDo)
        => SendAsync<AdminClassDto>(HttpMethod.Put, $"admin-classes/{Uri.EscapeDataString(maLopHC)}/advisor", new { maCVHTMoi, ngayHieuLuc, lyDo });
    public Task<ApiEnvelope<CourseDto>> UpdateCourseSyllabusAsync(string actor, string maMonHoc, int qt, int gk, int ck, string? fileName)
        => SendAsync<CourseDto>(HttpMethod.Post, $"courses/{Uri.EscapeDataString(maMonHoc)}/syllabus", new { tyTrongQT = qt, tyTrongGK = gk, tyTrongCK = ck, fileName });
    public Task<ApiEnvelope<CourseDto>> ToggleCourseStatusAsync(string actor, string maMonHoc)
        => SendAsync<CourseDto>(HttpMethod.Patch, $"courses/{Uri.EscapeDataString(maMonHoc)}/status");
    public Task<ApiEnvelope<SemesterDto>> UpdateSemesterTuitionDeadlineAsync(string actor, string maHocKy, string ngayHanChot, string lyDo)
        => SendAsync<SemesterDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}", new { ngayHanChotHocPhi = ngayHanChot, lyDo });
    public Task<ApiEnvelope<FacultyDto>> CreateFacultyAsync(string actor, string maKhoa, string maSoKhoa, string tenKhoa, string emailKhoa)
        => SendAsync<FacultyDto>(HttpMethod.Post, "faculties", new { maKhoa, maSoKhoa, tenKhoa, emailKhoa });
    public Task<ApiEnvelope<FacultyDto>> ToggleFacultyStatusAsync(string actor, string maKhoa)
        => SendAsync<FacultyDto>(HttpMethod.Patch, $"faculties/{Uri.EscapeDataString(maKhoa)}/status");
    public Task<ApiEnvelope<MajorDto>> CreateMajorAsync(string actor, string maNganh, string maKhoa, string tenNganh, string bacHe, string kyHieuBacHe, decimal thoiGianToiDa)
        => SendAsync<MajorDto>(HttpMethod.Post, "majors", new { maNganh, maKhoa, tenNganh, bacHeDaoTao = bacHe, kyHieuBacHe, thoiGianToiDa });
    public Task<ApiEnvelope<MajorDto>> ToggleMajorStatusAsync(string actor, string maNganh)
        => SendAsync<MajorDto>(HttpMethod.Patch, $"majors/{Uri.EscapeDataString(maNganh)}/status");
    public Task<ApiEnvelope<AdminClassDto>> CreateAdminClassAsync(string actor, string maLopHC, string tenLopHC, string maNganh, string nienKhoa, string maCVHT)
        => SendAsync<AdminClassDto>(HttpMethod.Post, "admin-classes", new { maLopHC, tenLopHC, maNganh, nienKhoa, maCVHT });
    public Task<ApiEnvelope<AdminClassDto>> ToggleAdminClassStatusAsync(string actor, string maLopHC)
        => SendAsync<AdminClassDto>(HttpMethod.Patch, $"admin-classes/{Uri.EscapeDataString(maLopHC)}/status");
    public Task<ApiEnvelope<RoomDto>> CreateRoomAsync(string actor, string maPhong, string tenPhong, int sucChua, string loaiPhong)
        => SendAsync<RoomDto>(HttpMethod.Post, "rooms", new { maPhong, tenPhong, sucChuaToiDa = sucChua, loaiPhong });
    public Task<ApiEnvelope<RoomDto>> UpdateRoomAsync(string actor, string maPhong, int sucChua, string trangThai)
        => SendAsync<RoomDto>(HttpMethod.Put, $"rooms/{Uri.EscapeDataString(maPhong)}", new { sucChuaToiDa = sucChua, trangThai });
    public Task<ApiEnvelope<HolidayDto>> CreateHolidayAsync(string actor, string maHocKy, string maKyNghi, string tenNgayLe, string tuNgay, string denNgay)
        => SendAsync<HolidayDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}/holidays", new { maKyNghi, tenNgayLe, tuNgay, denNgay });
    public Task<ApiEnvelope<bool>> DeleteHolidayAsync(string actor, string maKyNghi)
        => SendAsync<bool>(HttpMethod.Put, $"semesters/HK1_2627/holidays", new { removeMaKyNghi = maKyNghi });
    public Task<ApiEnvelope<CourseDto>> CreateCourseAsync(string actor, CourseDto dto)
        => SendAsync<CourseDto>(HttpMethod.Post, "courses", dto);
    public Task<ApiEnvelope<SemesterDto>> CreateSemesterAsync(string actor, SemesterDto dto)
        => SendAsync<SemesterDto>(HttpMethod.Post, "semesters", dto);

    // Curriculum & Cert Catalog (API-042..046)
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
    public Task<ApiEnvelope<bool>> RemoveCourseFromCurriculumAsync(string actor, string maCTK, string maMonHoc)
        => SendAsync<bool>(HttpMethod.Patch, $"curricula/{Uri.EscapeDataString(maCTK)}/courses/{Uri.EscapeDataString(maMonHoc)}/remove");
    public Task<ApiEnvelope<CertCatalogDto>> CreateCertCatalogAsync(string actor, CertCatalogDto dto)
        => SendAsync<CertCatalogDto>(HttpMethod.Post, "certificate-types", dto);
    public Task<ApiEnvelope<CertCatalogDto>> ToggleCertCatalogStatusAsync(string actor, string maLoaiCC)
        => SendAsync<CertCatalogDto>(HttpMethod.Patch, $"certificate-types/{Uri.EscapeDataString(maLoaiCC)}/status");

    // Planning (API-047..059)
    public Task<ApiEnvelope<PlanningViewModel>> GetPlanningDataAsync(string? maKhoaFilter)
        => SendAsync<PlanningViewModel>(HttpMethod.Get, $"planning?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");
    public Task<ApiEnvelope<string>> CheckSectionConflictAsync(CreateSectionRequest request)
        => SendAsync<string>(HttpMethod.Post, "course-sections/check-conflict", request);
    public Task<ApiEnvelope<CourseSectionDto>> CreateCourseSectionAsync(string actor, CreateSectionRequest request)
        => SendAsync<CourseSectionDto>(HttpMethod.Post, "course-sections", request);
    public Task<ApiEnvelope<CourseSectionDto>> UpdateSectionCapacityAndOpenAsync(string actor, string maLHP, int siSoToiDa, bool openNow)
        => SendAsync<CourseSectionDto>(HttpMethod.Patch, $"course-sections/{Uri.EscapeDataString(maLHP)}/capacity", new { siSoToiDa, openNow });
    public Task<ApiEnvelope<CourseSectionDto>> AssignLecturerToSectionAsync(string actor, string maLHP, string maGV)
        => SendAsync<CourseSectionDto>(HttpMethod.Put, $"course-sections/{Uri.EscapeDataString(maLHP)}/assign-lecturer", new { maGV });
    public Task<ApiEnvelope<MakeupRequestDto>> DecideMakeupRequestAsync(string actor, int maPhieuDayBu, bool approve, string? ghiChu)
        => SendAsync<MakeupRequestDto>(HttpMethod.Post, $"makeup-classes/{maPhieuDayBu}/decide", new { action = approve ? "APPROVE" : "REJECT", ghiChu });
    public Task<ApiEnvelope<SemesterDto>> UpdateRegistrationPhaseAsync(string actor, string maHocKy, string newPhase)
        => SendAsync<SemesterDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}/registration-periods", new { trangThaiDotDK = newPhase });
    public Task<ApiEnvelope<SemesterDto>> UpdateRegistrationScheduleAsync(string actor, string maHocKy, string dotChinhStart, string dotChinhEnd, string dotDieuChinhStart, string dotDieuChinhEnd)
        => SendAsync<SemesterDto>(HttpMethod.Put, $"semesters/{Uri.EscapeDataString(maHocKy)}/registration-periods", new { dotChinhStart, dotChinhEnd, dotDieuChinhStart, dotDieuChinhEnd });
    public Task<ApiEnvelope<ApprovalRequestDto>> RequestCancelSectionsAsync(string actor, List<string> maLHPList, string loaiDeXuat, string lyDo, string? fileMinhChung)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, "course-sections/cancel-requests", new { maLHPList, loaiDeXuat, lyDo, fileMinhChung });

    // Finance (API-060, API-068..072)
    public Task<ApiEnvelope<FinanceViewModel>> GetFinanceDataAsync(string? maHocKy = null, string? maKhoa = null)
        => SendAsync<FinanceViewModel>(HttpMethod.Get, $"finance/overview?maHocKy={Uri.EscapeDataString(maHocKy ?? "")}&maKhoa={Uri.EscapeDataString(maKhoa ?? "")}");
    public Task<ApiEnvelope<VietQrQueueItemDto>> ReconcileVietQrAsync(string actor, ReconcileVietQrRequest request)
        => SendAsync<VietQrQueueItemDto>(HttpMethod.Post, $"vietqr-transactions/{request.MaGiaoDichQR}/reconcile", request);
    public Task<ApiEnvelope<FeeConfigDto>> SaveFeeConfigAsync(string actor, FeeConfigDto config)
        => SendAsync<FeeConfigDto>(HttpMethod.Put, $"finance/semesters/{Uri.EscapeDataString(config.MaHocKy)}/fee-config", config);
    public Task<ApiEnvelope<RefundRequestDto>> ProcessRefundAsync(string actor, int maPhieuHoan, string hinhThuc, string ghiChu)
        => SendAsync<RefundRequestDto>(HttpMethod.Post, $"finance/refunds/{maPhieuHoan}/process", new { hinhThucXuLy = hinhThuc, ghiChuChungTu = ghiChu });

    // Exams & Grade Appeals (API-078..089)
    public Task<ApiEnvelope<ExamsViewModel>> GetExamsDataAsync(string? maKhoaFilter)
        => SendAsync<ExamsViewModel>(HttpMethod.Get, $"exams/overview?maKhoa={Uri.EscapeDataString(maKhoaFilter ?? "")}");
    public Task<ApiEnvelope<ExamNominationDto>> SaveExamNominationsAsync(string actor, string maLHP, List<string> coiThiCodes, List<string> chamThiCodes, List<string> phucKhaoCodes)
        => SendAsync<ExamNominationDto>(HttpMethod.Post, "exams/nominations", new { maLHP, coiThiCodes, chamThiCodes, phucKhaoCodes });
    public Task<ApiEnvelope<ExamNominationDto>> ConfirmPaperHandoverAsync(string actor, string maLHP)
        => SendAsync<ExamNominationDto>(HttpMethod.Patch, $"exams/{Uri.EscapeDataString(maLHP)}/paper-handover");
    public Task<ApiEnvelope<ExamBagAdminDto>> RunEligibilityAndCreateBagAsync(string actor, string maLHP, string phongThi, string ngayCaThi, string cbct1, string cbct2)
        => SendAsync<ExamBagAdminDto>(HttpMethod.Post, "exams/eligibility/run", new { maLHP, phongThi, ngayCaThi, cbct1, cbct2 });
    public Task<ApiEnvelope<ExamBagAdminDto>> GeneratePhachAndAssignAsync(string actor, string maTui, string maGVCham)
        => SendAsync<ExamBagAdminDto>(HttpMethod.Put, $"exams/bags/{Uri.EscapeDataString(maTui)}/assign-grader", new { maGVCham });
    public Task<ApiEnvelope<ExamBagAdminDto>> MergeAndPublishBagAsync(string actor, string maTui)
        => SendAsync<ExamBagAdminDto>(HttpMethod.Post, $"exams/course-sections/{Uri.EscapeDataString(maTui)}/merge-publish");
    public Task<ApiEnvelope<GradeAppealDto>> ProcessGradeAppealAsync(string actor, int maDonPK, decimal diemMoi, string ghiChu)
        => SendAsync<GradeAppealDto>(HttpMethod.Patch, $"grade-appeals/{maDonPK}", new { diemMoi, ghiChu });
    public Task<ApiEnvelope<ApprovalRequestDto>> CreateGradeUnlockRequestAsync(string actor, CreateGradeUnlockRequest request)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, "grade-appeals/unlock-requests", request);

    // Approvals (API-030, API-077)
    public Task<ApiEnvelope<List<ApprovalRequestDto>>> GetApprovalsAsync(string? filterStage)
        => SendAsync<List<ApprovalRequestDto>>(HttpMethod.Get, $"approvals?stage={Uri.EscapeDataString(filterStage ?? "")}");
    public Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalTpdtAsync(string actor, int maToTrinh, string action, string yKien)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, $"approvals/{maToTrinh}/decide", new { action, ghiChu = yKien });
    public Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalBghAsync(string actor, int maToTrinh, bool approve, string soQuyetDinh, string yKien)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, $"approvals/{maToTrinh}/decide", new { action = approve ? "APPROVE" : "REJECT", soQuyetDinh, ghiChu = yKien });

    // CTSV (API-062..063, API-090..095)
    public Task<ApiEnvelope<CtsvViewModel>> GetCtsvDataAsync()
        => SendAsync<CtsvViewModel>(HttpMethod.Get, "ctsv/overview");
    public Task<ApiEnvelope<DrlPeriodConfigDto>> SaveDrlPeriodConfigAsync(string actor, DrlPeriodConfigDto config)
        => SendAsync<DrlPeriodConfigDto>(HttpMethod.Put, $"ctsv/drl-config/{Uri.EscapeDataString(config.MaHocKy)}", config);
    public Task<ApiEnvelope<int>> InitFloor70Async(string actor, string maHocKy)
        => SendAsync<int>(HttpMethod.Post, "ctsv/discipline/init-floor", new { maHocKy });
    public Task<ApiEnvelope<ImportPartialResultDto>> ImportDisciplineResultsAsync(string actor, string fileName, List<(string MaSV, bool Shcd, bool KhamSk)> rows)
        => SendAsync<ImportPartialResultDto>(HttpMethod.Post, "ctsv/discipline/import", new { fileName, rows });
    public Task<ApiEnvelope<BhytQueueDto>> DecideBhytAsync(string actor, int maHoSo, bool approve, string? lyDoTuChoi)
        => SendAsync<BhytQueueDto>(HttpMethod.Post, $"health-insurance/{maHoSo}/decide", new { decision = approve ? "APPROVE" : "REJECT", lyDoTuChoi });
    public Task<ApiEnvelope<PolicyExemptionDto>> ApplyPolicyExemptionAsync(string actor, string maSV, string dienChinhSach, decimal phanTramMienGiam, string lyDo)
        => SendAsync<PolicyExemptionDto>(HttpMethod.Post, "finance/policy-exemptions", new { maSV, dienChinhSach, phanTramMienGiam, lyDo });
    public Task<ApiEnvelope<DrlLevel3Dto>> LockDrlLevel3Async(string actor, int maPhieuDRL, int diemChot)
        => SendAsync<DrlLevel3Dto>(HttpMethod.Post, $"drl/{maPhieuDRL}/ctsv-lock", new { diemChot });
    public Task<ApiEnvelope<int>> LockAllDrlLevel3Async(string actor, string maHocKy)
        => SendAsync<int>(HttpMethod.Post, $"drl/semesters/{Uri.EscapeDataString(maHocKy)}/ctsv-lock");
    public Task<ApiEnvelope<CtsvActivityDto>> CreateCtsvActivityAsync(string actor, string maHD, string tenHD, string ngayTC, int diemM3, decimal ngayCTXH)
        => SendAsync<CtsvActivityDto>(HttpMethod.Post, "ctsv/activities", new { maHoatDong = maHD, tenHoatDong = tenHD, ngayToChuc = ngayTC, diemCongMuc3 = diemM3, soNgayCTXH = ngayCTXH });
    public Task<ApiEnvelope<ImportPartialResultDto>> ImportActivityParticipantsAsync(string actor, string maHoatDong, string fileName, List<string> maSvList)
        => SendAsync<ImportPartialResultDto>(HttpMethod.Post, $"ctsv/activities/{Uri.EscapeDataString(maHoatDong)}/participants/import", new { fileName, maSvList });

    // Graduation, Thesis, Certs & Academic Eval (API-097..104)
    public Task<ApiEnvelope<GraduationViewModel>> GetGraduationDataAsync(int namXetTN, string maDotXetTN)
        => SendAsync<GraduationViewModel>(HttpMethod.Get, $"graduations/overview?namXetTN={namXetTN}&maDotXetTN={Uri.EscapeDataString(maDotXetTN)}");
    public Task<ApiEnvelope<ThesisBatchDto>> CreateThesisBatchAsync(string actor, int namToChuc, int dotSo, string ngayMoDK, string hanNop, string ngayBaoVe)
        => SendAsync<ThesisBatchDto>(HttpMethod.Post, "theses/batches", new { namToChuc, dotSo, ngayMoDK, hanNop, ngayBaoVe });
    public Task<ApiEnvelope<ThesisRegistrationAdminDto>> AssignThesisTopicAsync(string actor, int maKhoaLuan, string maSV, string tenDeTai, string gvhd, string gvpb, string hoiDong)
        => SendAsync<ThesisRegistrationAdminDto>(HttpMethod.Post, "theses/registrations", new { maKhoaLuan, maSV, tenDeTai, gvhd, gvpb, hoiDong });
    public Task<ApiEnvelope<ThesisRegistrationAdminDto>> GradeAndLockThesisAsync(string actor, int regId, decimal diemGVHD, decimal diemGVPB, decimal diemHoiDong, bool lockNow)
        => SendAsync<ThesisRegistrationAdminDto>(HttpMethod.Put, $"theses/registrations/{regId}/grades", new { diemGVHD, diemGVPB, diemHoiDong, lockNow });
    public Task<ApiEnvelope<List<GraduationEvalRowDto>>> RunGraduationEvaluationBatchAsync(string actor, int namXetTN, string maDotXetTN)
        => SendAsync<List<GraduationEvalRowDto>>(HttpMethod.Post, $"graduations/batches/{Uri.EscapeDataString(maDotXetTN)}/run", new { namXetTN });
    public Task<ApiEnvelope<ApprovalRequestDto>> SubmitGraduationApprovalAsync(string actor, int namXetTN, string maDotXetTN)
        => SendAsync<ApprovalRequestDto>(HttpMethod.Post, $"graduations/batches/{Uri.EscapeDataString(maDotXetTN)}/submit", new { namXetTN });
    public Task<ApiEnvelope<PendingCertificateDto>> VerifyCertificateAsync(string actor, int maCC, bool approve, string? lyDoTuChoi)
        => SendAsync<PendingCertificateDto>(HttpMethod.Post, $"certificates/{maCC}/verify", new { decision = approve ? "VALID" : "REJECT", lyDoTuChoi });
    public Task<ApiEnvelope<InternalCertificateIssueDto>> IssueInternalCertificateAsync(string actor, string maSV, string maLoaiCC, string soHieuChungChi)
        => SendAsync<InternalCertificateIssueDto>(HttpMethod.Post, "certificates/internal-issue", new { maSV, maLoaiCC, soHieuChungChi });
    public Task<ApiEnvelope<AcademicEvalSummaryDto>> RunAcademicEvaluationAsync(string actor, string maLoai, string? maHocKy, bool createApproval)
        => SendAsync<AcademicEvalSummaryDto>(HttpMethod.Post, "evaluations/run", new { evaluationType = maLoai, maHocKy, createApproval });

    // System Admin (API-007..013, API-018..022)
    public Task<ApiEnvelope<SystemAdminViewModel>> GetSystemAdminDataAsync(string? auditKeyword = null, string? auditAction = null)
        => SendAsync<SystemAdminViewModel>(HttpMethod.Get, $"admin/overview?keyword={Uri.EscapeDataString(auditKeyword ?? "")}&action={Uri.EscapeDataString(auditAction ?? "")}");
    public Task<ApiEnvelope<int>> BulkProvisionAccountsAsync(string actor, string? doiTuongFilter)
        => SendAsync<int>(HttpMethod.Post, "admin/accounts/bulk-provision", new { doiTuongFilter });
    public Task<ApiEnvelope<StaffAccountDto>> CreateStaffAccountAsync(string actor, string maCBNV, string hoTen, string email, string phongBan, string chucDanh, string role, string? maKhoa)
        => SendAsync<StaffAccountDto>(HttpMethod.Post, "admin/staff", new { maCBNV, hoTen, emailTruong = email, phongBan, chucDanh, maRole = role, maKhoa });
    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStaffPartialCommitAsync(string actor, string fileName, List<StaffAccountDto> rows)
        => SendAsync<ImportPartialResultDto>(HttpMethod.Post, "admin/staff/import", new { fileName, rows });
    public Task<ApiEnvelope<StaffAccountDto>> ToggleStaffWorkStatusAsync(string actor, string maCBNV)
        => SendAsync<StaffAccountDto>(HttpMethod.Patch, $"admin/accounts/{Uri.EscapeDataString(maCBNV)}/status");
    public Task<ApiEnvelope<StaffAccountDto>> UpdateStaffRolesAsync(string actor, string maTaiKhoan, List<string> roles)
        => SendAsync<StaffAccountDto>(HttpMethod.Put, $"admin/accounts/{Uri.EscapeDataString(maTaiKhoan)}/roles", new { roles });
    public Task<ApiEnvelope<RoleSummaryDto>> CreateRoleAsync(string actor, string maRole, string tenVaiTro, string moTa)
        => SendAsync<RoleSummaryDto>(HttpMethod.Post, "admin/roles", new { maRole, tenVaiTro, moTa });
    public Task<ApiEnvelope<RoleSummaryDto>> ToggleRoleStatusAsync(string actor, string maRole)
        => SendAsync<RoleSummaryDto>(HttpMethod.Patch, $"admin/roles/{Uri.EscapeDataString(maRole)}/status");
    public Task<ApiEnvelope<RoleSummaryDto>> UpdateRolePermissionsListAsync(string actor, string maRole, List<string> permissions)
        => SendAsync<RoleSummaryDto>(HttpMethod.Put, $"admin/roles/{Uri.EscapeDataString(maRole)}/permissions", new { maQuyenList = permissions });
    public Task<ApiEnvelope<MigrationStepStatusDto>> ImportMigrationStepAsync(string actor, int stepNumber, string nienKhoa, string fileName, int rowCount)
        => SendAsync<MigrationStepStatusDto>(HttpMethod.Post, $"migration/step/{stepNumber}/import", new { nienKhoa, fileName, rowCount });
    public Task<ApiEnvelope<string>> RecalculateMigrationCpaAsync(string actor)
        => SendAsync<string>(HttpMethod.Post, "migration/recalculate-cpa");
    public Task<ApiEnvelope<bool>> ApproveMigrationTpdtAsync(string actor, string soBienBan)
        => SendAsync<bool>(HttpMethod.Post, "migration/approve", new { soBienBan });
    public Task<ApiEnvelope<bool>> LockMigrationToolAsync(string actor, string soBienBan)
        => SendAsync<bool>(HttpMethod.Post, "migration/lock", new { soBienBan });
    public Task<ApiEnvelope<BackupRecordDto>> CreateManualBackupAsync(string actor, string loaiSaoLuu)
        => SendAsync<BackupRecordDto>(HttpMethod.Post, "admin/backups", new { backupType = loaiSaoLuu });
    public Task<ApiEnvelope<string>> RestoreBackupAsync(string actor, int backupId)
        => SendAsync<string>(HttpMethod.Post, $"admin/backups/{backupId}/restore");
}
