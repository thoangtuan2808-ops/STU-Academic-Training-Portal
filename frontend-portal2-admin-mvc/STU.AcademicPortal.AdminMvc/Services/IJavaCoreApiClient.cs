using STU.AcademicPortal.AdminMvc.Models;

namespace STU.AcademicPortal.AdminMvc.Services;

public interface IJavaCoreApiClient
{
    // Auth & OTP (UC-01, UC-02: API-001..006)
    Task<ApiEnvelope<AdminLoginResponse>> LoginAsync(AdminLoginRequest request, string clientIp);
    Task<ApiEnvelope<object>> LogoutAsync();
    Task<ApiEnvelope<object>> ChangePasswordAsync(string actor, ChangePasswordRequest request);
    Task<ApiEnvelope<string>> SendForgotPasswordOtpAsync(ForgotPasswordOtpRequest request, string clientIp);
    Task<ApiEnvelope<object>> ResetPasswordWithOtpAsync(ForgotPasswordResetRequest request);

    // Private Storage & Binary Report Downloads (API-017, API-025, API-067, API-072, API-080, API-084, API-095)
    Task<ApiBinaryResult> DownloadFileByGuidAsync(string guid);
    Task<ApiBinaryResult> DownloadReceiptPdfAsync(long maCongNo);
    Task<ApiBinaryResult> DownloadStudentImportTemplateAsync();
    Task<ApiBinaryResult> DownloadPayrollXlsxAsync(string? maHocKy, string? maKhoa);
    Task<ApiBinaryResult> DownloadExamRoomListXlsxAsync(string maTui);
    Task<ApiBinaryResult> DownloadBlindBagGradesXlsxAsync(string maTui);
    Task<ApiBinaryResult> DownloadDrlExportXlsxAsync(string maHocKy);

    // Dashboard BI (UC-44: API-106)
    Task<ApiEnvelope<DashboardBiViewModel>> GetDashboardBiAsync(string semester, string faculty, string cohort, string actor, IEnumerable<string> roles, bool refresh = false);

    // Notifications (UC-05: API-014..017)
    Task<ApiEnvelope<List<NotificationItemDto>>> GetNotificationsAsync(string? maKhoaFilter);
    Task<ApiEnvelope<NotificationItemDto>> CreateNotificationAsync(string actor, string capThongBao, string? maKhoa, string tieuDe, bool coGhimTin, UploadFilePayload pdfFile);
    Task<ApiEnvelope<NotificationItemDto>> UpdateNotificationAsync(string actor, int maThongBao, string tieuDe, bool coGhimTin, UploadFilePayload? pdfFile);
    Task<ApiEnvelope<NotificationItemDto>> ToggleNotificationStatusAsync(string actor, int maThongBao);

    // Students & Provision Request to IT (UC-08, UC-11: API-009, API-023..025, API-029)
    Task<ApiEnvelope<List<StudentRecordDto>>> GetStudentsAsync(string? keyword, string? trangThai);
    Task<ApiEnvelope<StudentRecordDto>> CreateStudentAsync(string actor, CreateStudentRequest request);
    Task<ApiEnvelope<StudentRecordDto>> UpdateStudentAsync(string actor, UpdateStudentRequest request);
    Task<ApiEnvelope<ImportPartialResultDto>> ImportStudentsPartialCommitAsync(string actor, UploadFilePayload excelFile);
    Task<ApiEnvelope<ApprovalRequestDto>> RequestStudentStatusChangeAsync(string actor, string maSV, string newStatus, string soQuyetDinh, string lyDo, UploadFilePayload? fileMinhChung);
    Task<ApiEnvelope<int>> SendAccountProvisionRequestAsync(string actor, string doiTuong, string? ghiChu);

    // Master Data (UC-12..18: API-031..046)
    Task<ApiEnvelope<MasterDataViewModel>> GetMasterDataAsync(string? maKhoaFilter);
    Task<ApiEnvelope<LecturerRecordDto>> CreateLecturerAsync(string actor, string maGV, string hoTen, string email, string maKhoa, string hocVi);
    Task<ApiEnvelope<LecturerRecordDto>> UpdateLecturerAsync(string actor, LecturerRecordDto dto);
    Task<ApiEnvelope<ImportPartialResultDto>> ImportLecturersPartialCommitAsync(string actor, UploadFilePayload excelFile);
    Task<ApiEnvelope<LecturerRecordDto>> ToggleLecturerStatusAsync(string actor, string maGV);
    Task<ApiEnvelope<AdminClassDto>> ChangeClassAdvisorAsync(string actor, string maLopHC, string maCVHTMoi, string ngayHieuLuc, string lyDo);
    Task<ApiEnvelope<CourseDto>> UpdateCourseSyllabusAsync(string actor, string maMonHoc, int qt, int gk, int ck, UploadFilePayload? syllabusFile);
    Task<ApiEnvelope<CourseDto>> ToggleCourseStatusAsync(string actor, string maMonHoc);
    Task<ApiEnvelope<SemesterDto>> UpdateSemesterTuitionDeadlineAsync(string actor, string maHocKy, string ngayHanChot, string lyDo);
    Task<ApiEnvelope<FacultyDto>> CreateFacultyAsync(string actor, string maKhoa, string maSoKhoa, string tenKhoa, string emailKhoa);
    Task<ApiEnvelope<FacultyDto>> ToggleFacultyStatusAsync(string actor, string maKhoa);
    Task<ApiEnvelope<MajorDto>> CreateMajorAsync(string actor, string maNganh, string maKhoa, string tenNganh, string bacHe, string kyHieuBacHe, decimal thoiGianToiDa);
    Task<ApiEnvelope<MajorDto>> ToggleMajorStatusAsync(string actor, string maNganh);
    Task<ApiEnvelope<AdminClassDto>> CreateAdminClassAsync(string actor, string maLopHC, string tenLopHC, string maNganh, string nienKhoa, string maCVHT);
    Task<ApiEnvelope<AdminClassDto>> ToggleAdminClassStatusAsync(string actor, string maLopHC);
    Task<ApiEnvelope<RoomDto>> CreateRoomAsync(string actor, string maPhong, string tenPhong, int sucChua, string loaiPhong);
    Task<ApiEnvelope<RoomDto>> UpdateRoomAsync(string actor, string maPhong, int sucChua, string trangThai);
    Task<ApiEnvelope<HolidayDto>> CreateHolidayAsync(string actor, string maHocKy, string maKyNghi, string tenNgayLe, string tuNgay, string denNgay);
    Task<ApiEnvelope<bool>> DeleteHolidayAsync(string actor, string maHocKy, string maKyNghi);
    Task<ApiEnvelope<CourseDto>> CreateCourseAsync(string actor, CourseDto dto);
    Task<ApiEnvelope<SemesterDto>> CreateSemesterAsync(string actor, SemesterDto dto);

    // Curriculum & Cert Catalog (UC-17, UC-18: API-042..046)
    Task<ApiEnvelope<List<CurriculumVersionDto>>> GetCurriculaAsync();
    Task<ApiEnvelope<List<CertCatalogDto>>> GetCertCatalogAsync();
    Task<ApiEnvelope<CurriculumVersionDto>> CreateCurriculumAsync(string actor, CurriculumVersionDto dto);
    Task<ApiEnvelope<CurriculumVersionDto>> UpdateCurriculumAsync(string actor, CurriculumVersionDto dto);
    Task<ApiEnvelope<CurriculumVersionDto>> CloneCurriculumAsync(string actor, CloneCurriculumRequest request);
    Task<ApiEnvelope<CurriculumCourseItemDto>> AddCourseToCurriculumAsync(string actor, CurriculumCourseItemDto item);
    Task<ApiEnvelope<bool>> RemoveCourseFromCurriculumAsync(string actor, string maCTK, string maMonHoc);
    Task<ApiEnvelope<CertCatalogDto>> CreateCertCatalogAsync(string actor, CertCatalogDto dto);
    Task<ApiEnvelope<CertCatalogDto>> ToggleCertCatalogStatusAsync(string actor, string maLoaiCC);

    // Planning (UC-19..24: API-047..059)
    Task<ApiEnvelope<PlanningViewModel>> GetPlanningDataAsync(string? maKhoaFilter);
    Task<ApiEnvelope<string>> CheckSectionConflictAsync(CreateSectionRequest request);
    Task<ApiEnvelope<CourseSectionDto>> CreateCourseSectionAsync(string actor, CreateSectionRequest request);
    Task<ApiEnvelope<CourseSectionDto>> UpdateSectionCapacityAndOpenAsync(string actor, string maLHP, int siSoToiDa, bool openNow);
    Task<ApiEnvelope<CourseSectionDto>> AssignLecturerToSectionAsync(string actor, string maLHP, string maGV);
    Task<ApiEnvelope<MakeupRequestDto>> DecideMakeupRequestAsync(string actor, int maPhieuDayBu, bool approve, string? ghiChu);
    Task<ApiEnvelope<SemesterDto>> UpdateRegistrationPhaseAsync(string actor, string maHocKy, string newPhase);
    Task<ApiEnvelope<SemesterDto>> UpdateRegistrationScheduleAsync(string actor, string maHocKy, string dotChinhStart, string dotChinhEnd, string dotDieuChinhStart, string dotDieuChinhEnd);
    Task<ApiEnvelope<ApprovalRequestDto>> RequestCancelSectionsAsync(string actor, List<string> maLHPList, string loaiDeXuat, string lyDo, UploadFilePayload? fileMinhChung);

    // Finance (UC-25, UC-28, UC-30: API-060, API-068..072)
    Task<ApiEnvelope<FinanceViewModel>> GetFinanceDataAsync(string? maHocKy = null, string? maKhoa = null);
    Task<ApiEnvelope<VietQrQueueItemDto>> ReconcileVietQrAsync(string actor, ReconcileVietQrRequest request);
    Task<ApiEnvelope<FeeConfigDto>> SaveFeeConfigAsync(string actor, FeeConfigDto config);
    Task<ApiEnvelope<RefundRequestDto>> ProcessRefundAsync(string actor, int maPhieuHoan, string hinhThuc, string ghiChu);

    // Exams & Grade Appeals (UC-33..37: API-078..089)
    Task<ApiEnvelope<ExamsViewModel>> GetExamsDataAsync(string? maKhoaFilter);
    Task<ApiEnvelope<ExamNominationDto>> SaveExamNominationsAsync(string actor, string maLHP, List<string> coiThiCodes, List<string> chamThiCodes, List<string> phucKhaoCodes);
    Task<ApiEnvelope<ExamNominationDto>> ConfirmPaperHandoverAsync(string actor, string maLHP);
    Task<ApiEnvelope<ExamBagAdminDto>> RunEligibilityAndCreateBagAsync(string actor, string maLHP, string phongThi, string ngayCaThi, string cbct1, string cbct2);
    Task<ApiEnvelope<ExamBagAdminDto>> GeneratePhachAndAssignAsync(string actor, string maTui, string maGVCham);
    Task<ApiEnvelope<ExamBagAdminDto>> MergeAndPublishBagAsync(string actor, string maTui);
    Task<ApiEnvelope<GradeAppealDto>> ProcessGradeAppealAsync(string actor, int maDonPK, decimal diemMoi, string ghiChu);
    Task<ApiEnvelope<ApprovalRequestDto>> CreateGradeUnlockRequestAsync(string actor, CreateGradeUnlockRequest request, List<UploadFilePayload>? files);

    // Approvals SoD (API-030, API-077)
    Task<ApiEnvelope<List<ApprovalRequestDto>>> GetApprovalsAsync(string? filterStage);
    Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalTpdtAsync(string actor, int maToTrinh, string action, string yKien);
    Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalBghAsync(string actor, int maToTrinh, bool approve, string soQuyetDinh, string yKien);

    // CTSV (UC-26, UC-38, UC-39: API-062..063, API-090..095)
    Task<ApiEnvelope<CtsvViewModel>> GetCtsvDataAsync();
    Task<ApiEnvelope<DrlPeriodConfigDto>> SaveDrlPeriodConfigAsync(string actor, DrlPeriodConfigDto config);
    Task<ApiEnvelope<int>> InitFloor70Async(string actor, string maHocKy);
    Task<ApiEnvelope<ImportPartialResultDto>> ImportDisciplineResultsAsync(string actor, string maHocKy, UploadFilePayload excelFile);
    Task<ApiEnvelope<BhytQueueDto>> DecideBhytAsync(string actor, int maHoSo, bool approve, string? lyDoTuChoi);
    Task<ApiEnvelope<PolicyExemptionDto>> ApplyPolicyExemptionAsync(string actor, string maSV, string dienChinhSach, decimal phanTramMienGiam, string lyDo);
    Task<ApiEnvelope<DrlLevel3Dto>> LockDrlLevel3Async(string actor, int maPhieuDRL, int diemChot);
    Task<ApiEnvelope<int>> LockAllDrlLevel3Async(string actor, string maHocKy);
    Task<ApiEnvelope<CtsvActivityDto>> CreateCtsvActivityAsync(string actor, string maHD, string tenHD, string ngayTC, int diemM3, decimal ngayCTXH);
    Task<ApiEnvelope<ImportPartialResultDto>> ImportActivityParticipantsAsync(string actor, string maHoatDong, UploadFilePayload excelFile);

    // Graduation, Thesis, Certs & Academic Eval (UC-40..43: API-097..104)
    Task<ApiEnvelope<GraduationViewModel>> GetGraduationDataAsync(int namXetTN, string maDotXetTN);
    Task<ApiEnvelope<ThesisBatchDto>> CreateThesisBatchAsync(string actor, int namToChuc, int dotSo, string ngayMoDK, string hanNop, string ngayBaoVe);
    Task<ApiEnvelope<ThesisRegistrationAdminDto>> AssignThesisTopicAsync(string actor, int maKhoaLuan, string maSV, string tenDeTai, string gvhd, string gvpb, string hoiDong);
    Task<ApiEnvelope<ThesisRegistrationAdminDto>> GradeAndLockThesisAsync(string actor, int regId, decimal diemGVHD, decimal diemGVPB, decimal diemHoiDong, bool lockNow);
    Task<ApiEnvelope<List<GraduationEvalRowDto>>> RunGraduationEvaluationBatchAsync(string actor, int namXetTN, string maDotXetTN);
    Task<ApiEnvelope<ApprovalRequestDto>> SubmitGraduationApprovalAsync(string actor, int namXetTN, string maDotXetTN);
    Task<ApiEnvelope<PendingCertificateDto>> VerifyCertificateAsync(string actor, int maCC, bool approve, string? lyDoTuChoi);
    Task<ApiEnvelope<InternalCertificateIssueDto>> IssueInternalCertificateAsync(string actor, string maSV, string maLoaiCC, string soHieuChungChi);
    Task<ApiEnvelope<AcademicEvalSummaryDto>> RunAcademicEvaluationAsync(string actor, string maLoai, string? maHocKy, bool createApproval);

    // System Admin (UC-03, UC-04, UC-06, UC-07: API-007..013, API-018..022)
    Task<ApiEnvelope<SystemAdminViewModel>> GetSystemAdminDataAsync(string? auditKeyword = null, string? auditAction = null);
    Task<ApiEnvelope<int>> BulkProvisionAccountsAsync(string actor, string? doiTuongFilter);
    Task<ApiEnvelope<StaffAccountDto>> CreateStaffAccountAsync(string actor, string maCBNV, string hoTen, string email, string phongBan, string chucDanh, string role, string? maKhoa);
    Task<ApiEnvelope<ImportPartialResultDto>> ImportStaffPartialCommitAsync(string actor, UploadFilePayload excelFile);
    Task<ApiEnvelope<StaffAccountDto>> ToggleStaffWorkStatusAsync(string actor, string maCBNV);
    Task<ApiEnvelope<StaffAccountDto>> UpdateStaffRolesAsync(string actor, string maTaiKhoan, List<string> roles);
    Task<ApiEnvelope<RoleSummaryDto>> CreateRoleAsync(string actor, string maRole, string tenVaiTro, string moTa);
    Task<ApiEnvelope<RoleSummaryDto>> ToggleRoleStatusAsync(string actor, string maRole);
    Task<ApiEnvelope<RoleSummaryDto>> UpdateRolePermissionsListAsync(string actor, string maRole, List<string> permissions);
    Task<ApiEnvelope<MigrationStepStatusDto>> ImportMigrationStepAsync(string actor, int stepNumber, string nienKhoa, UploadFilePayload excelFile);
    Task<ApiEnvelope<string>> RecalculateMigrationCpaAsync(string actor);
    Task<ApiEnvelope<bool>> ApproveMigrationTpdtAsync(string actor, string soBienBan);
    Task<ApiEnvelope<bool>> LockMigrationToolAsync(string actor, string soBienBan);
    Task<ApiEnvelope<BackupRecordDto>> CreateManualBackupAsync(string actor, string loaiSaoLuu);
    Task<ApiEnvelope<string>> RestoreBackupAsync(string actor, int backupId);
}
