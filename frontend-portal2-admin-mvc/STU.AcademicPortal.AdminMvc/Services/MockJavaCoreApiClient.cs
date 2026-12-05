using System.Text.Json;
using System.Text.RegularExpressions;
using STU.AcademicPortal.AdminMvc.Models;

namespace STU.AcademicPortal.AdminMvc.Services;

public class MockJavaCoreApiClient : IJavaCoreApiClient
{
    private readonly object _lock = new();
    private long _nextAuditId = 1005;
    private int _nextNotiId = 305;
    private int _nextApprovalId = 3020;
    private int _nextThesisBatchId = 14;
    private int _nextThesisRegId = 910;
    private int _nextBackupId = 502;
    private int _nextExemptionId = 202;
    private int _nextInternalCertId = 805;
    private bool _migrationLocked = false;
    private bool _cpaReconciled = true;
    private bool _tpdtApprovedMigration = false;
    private string? _soBienBanNghiemThu;

    private readonly Dictionary<string, (string Password, AdminLoginResponse Profile)> _accounts = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<string, (int Fails, DateTimeOffset? BlockedUntil)> _ipRateLimit = new();
    private readonly Dictionary<string, (string Code, DateTimeOffset ExpiresAt, DateTimeOffset LastSentAt, int WrongCount)> _otpStore = new(StringComparer.OrdinalIgnoreCase);
    private readonly HashSet<string> _usedBankTxCodes = new(StringComparer.OrdinalIgnoreCase) { "FT261008819201" };
    private readonly HashSet<string> _activityParticipants = new(StringComparer.OrdinalIgnoreCase) { "HD_261_01|DH52302228", "HD_261_02|DH52302228" };

    private readonly List<NotificationItemDto> _notifications = new();
    private readonly List<StudentRecordDto> _students = new();
    private readonly List<LecturerRecordDto> _lecturers = new();
    private readonly List<FacultyDto> _faculties = new();
    private readonly List<MajorDto> _majors = new();
    private readonly List<AdminClassDto> _adminClasses = new();
    private readonly List<RoomDto> _rooms = new();
    private readonly List<HolidayDto> _holidays = new();
    private readonly List<CourseDto> _courses = new();
    private readonly List<SemesterDto> _semesters = new();
    private readonly List<CurriculumVersionDto> _curricula = new();
    private readonly List<CertCatalogDto> _certCatalog = new();
    private readonly List<CourseSectionDto> _sections = new();
    private readonly List<MakeupRequestDto> _makeups = new();
    private readonly List<FeeConfigDto> _feeConfigs = new();
    private readonly List<StudentDebtRecordDto> _debts = new();
    private readonly List<PolicyExemptionDto> _policyExemptions = new();
    private readonly List<VietQrQueueItemDto> _vietQrQueue = new();
    private readonly List<RefundRequestDto> _refunds = new();
    private readonly List<PayrollSummaryDto> _payrolls = new();
    private readonly List<ExamNominationDto> _examNominations = new();
    private readonly List<ExamBagAdminDto> _examBags = new();
    private readonly List<GradeAppealDto> _gradeAppeals = new();
    private readonly List<ApprovalRequestDto> _approvals = new();
    private readonly DrlPeriodConfigDto _drlPeriodConfig = new();
    private readonly List<DisciplineStudentDto> _disciplineList = new();
    private readonly List<BhytQueueDto> _bhytQueue = new();
    private readonly List<DrlLevel3Dto> _drlQueue = new();
    private readonly List<CtsvActivityDto> _ctsvActivities = new();
    private readonly List<ThesisBatchDto> _thesisBatches = new();
    private readonly List<ThesisRegistrationAdminDto> _thesisRegs = new();
    private readonly List<GraduationEvalRowDto> _gradEvals = new();
    private readonly List<PendingCertificateDto> _pendingCerts = new();
    private readonly List<InternalCertificateIssueDto> _internalCerts = new();
    private readonly List<AcademicEvalSummaryDto> _academicEvals = new();
    private readonly List<PendingAccountProvisionDto> _pendingProvisions = new();
    private readonly List<StaffAccountDto> _staffs = new();
    private readonly List<RoleSummaryDto> _roles = new();
    private readonly List<PermissionItemDto> _allPermissions = new();
    private readonly List<AuditLogDto> _auditLogs = new();
    private readonly List<MigrationStepStatusDto> _migrationSteps = new();
    private readonly List<BackupRecordDto> _backups = new();

    public MockJavaCoreApiClient()
    {
        SeedData();
    }

    private static string NowVn() => DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("dd/MM/yyyy HH:mm:ss");

    private void WriteAudit(string actor, string? approver, string action, string table, string oldVal, string newVal, string reason)
    {
        _auditLogs.Insert(0, new AuditLogDto
        {
            MaLog = ++_nextAuditId,
            ThoiGian = NowVn(),
            NguoiThucHien = actor,
            NguoiPheDuyet = approver,
            NghiepVu = action,
            BangTacDong = table,
            DuLieuCu = oldVal,
            DuLieuMoi = newVal,
            LyDo = reason
        });
    }

    private static decimal RoundHalfUp1(decimal val)
    {
        var secondDigit = (int)Math.Floor(Math.Abs(val * 100m)) % 10;
        var truncated = Math.Truncate(val * 10m) / 10m;
        return secondDigit >= 5 ? truncated + (val >= 0 ? 0.1m : -0.1m) : truncated;
    }

    private static (string Chu, decimal He4) ConvertGradeScale(decimal he10) => he10 switch
    {
        >= 8.5m => ("A", 4.0m),
        >= 7.0m => ("B", 3.0m),
        >= 5.5m => ("C", 2.0m),
        >= 4.0m => ("D", 1.0m),
        _ => ("F", 0.0m)
    };

    private void SeedPermissions68()
    {
        void AddGroup(string group, params (string Code, string Name)[] items)
        {
            foreach (var (c, n) in items)
                _allPermissions.Add(new PermissionItemDto { MaQuyen = c, TenQuyen = n, NhomPhanHe = group });
        }

        AddGroup("P1 – Tài khoản, RBAC & Thông báo (12)",
            ("AUTH_SELF_PWD", "Đổi / Quên mật khẩu cá nhân"),
            ("USER_CBNV_MANAGE", "Quản lý danh mục CBNV"),
            ("USER_BULK_CREATE", "Cấp tài khoản hàng loạt SV/GV"),
            ("RBAC_ROLE_MANAGE", "Quản trị Vai trò & Ma trận Quyền"),
            ("AUDIT_VIEW", "Tra cứu Nhật ký kiểm toán (Chỉ đọc)"),
            ("BACKUP_MANAGE", "Sao lưu & Phục hồi CSDL"),
            ("NOTI_VIEW", "Xem Khung thông báo PDF"),
            ("NOTI_SCHOOL_MANAGE", "Đăng / Ẩn Thông báo Cấp Trường"),
            ("NOTI_FACULTY_MANAGE", "Đăng / Ẩn Thông báo Cấp Khoa"),
            ("MIG_IMPORT", "Nạp dữ liệu lịch sử 6 bước"),
            ("MIG_APPROVE", "Nghiệm thu chuyển đổi Go-live"),
            ("MIG_LOCK", "Khóa vĩnh viễn công cụ Migration"));

        AddGroup("P2 – Hồ sơ Sinh viên & Giảng viên (7)",
            ("SV_PROFILE_SELF_VIEW", "SV xem hồ sơ cá nhân (Read-only)"),
            ("SV_PROFILE_VIEW", "Tra cứu hồ sơ Sinh viên"),
            ("SV_PROFILE_MANAGE", "Quản lý & Import Hồ sơ gốc SV"),
            ("SV_STATUS_REQUEST", "Lập yêu cầu sửa tay Trạng thái SV"),
            ("SV_STATUS_APPROVE", "Phê duyệt sửa tay Trạng thái SV (BKN)"),
            ("GV_PROFILE_SELF_VIEW", "GV xem hồ sơ cá nhân"),
            ("GV_PROFILE_MANAGE", "Đồng bộ & Quản lý danh mục GV"));

        AddGroup("P3 – Danh mục Đào tạo nền & CT Khung (8)",
            ("MASTER_VIEW", "Tra cứu danh mục đào tạo nền"),
            ("MASTER_ORG_MANAGE", "Quản lý Khoa, Ngành & Lớp HC"),
            ("MASTER_CVHT_ASSIGN", "Phân công & Chuyển đổi CVHT"),
            ("MASTER_ROOM_HOLIDAY_MANAGE", "Quản lý Phòng học & Lịch nghỉ Lễ"),
            ("MASTER_COURSE_MANAGE", "Quản lý Môn học"),
            ("MASTER_SYLLABUS_MANAGE", "Cập nhật Đề cương PDF & Tỷ trọng"),
            ("MASTER_CTK_MANAGE", "Quản lý Phiên bản Chương trình khung"),
            ("MASTER_SEMESTER_CC_MANAGE", "Quản lý Học kỳ & DM Chứng chỉ ĐR"));

        AddGroup("P4 – Mở lớp, TKB, Dạy bù & ĐKHP (8)",
            ("LHP_OPEN_SCHEDULE", "Mở LHP, Xếp phòng & TKB"),
            ("LHP_ASSIGN_GV", "Phân công GV giảng dạy LHP"),
            ("DAYBU_REQUEST", "Lập phiếu Báo nghỉ – Dạy bù"),
            ("DAYBU_APPROVE", "Phê duyệt phiếu Báo nghỉ – Dạy bù"),
            ("DKHP_PERIOD_CONFIG", "Cấu hình 2 Đợt ĐKHP & Chốt sổ"),
            ("DKHP_REGISTER_SELF", "SV đăng ký & hủy học phần"),
            ("LHP_CANCEL_REQUEST", "Lập tờ trình Hủy lớp / Mở đặc thù"),
            ("LHP_CANCEL_APPROVE", "Phê duyệt Hủy lớp / Mở đặc thù (BKN)"));

        AddGroup("P5 – Tài chính, BHYT, VietQR & Thù lao (8)",
            ("FIN_FEE_CONFIG", "Cấu hình Biểu phí TC, BHYT/BHTN & Thù lao"),
            ("BHYT_SUBMIT_SELF", "SV nộp ảnh thẻ BHYT địa phương"),
            ("BHYT_EXEMPT_APPROVE", "CTSV duyệt thẻ BHYT & Miễn giảm chính sách"),
            ("FIN_DEBT_SELF_VIEW", "SV xem bảng kê công nợ & chọn BHTN"),
            ("FIN_VIETQR_SUBMIT", "SV tạo mã VietQR & gửi biên lai"),
            ("FIN_VIETQR_RECONCILE", "Kế toán đối soát VietQR 24h LV & gạch nợ"),
            ("FIN_REFUND_PROCESS", "Xử lý Phiếu Hoàn phí / Khấu trừ"),
            ("FIN_PAYROLL_SETTLE", "Quyết toán thù lao Giảng viên"));

        AddGroup("P6 – Điểm danh, Khảo thí, Điểm & Phúc khảo (10)",
            ("ATTENDANCE_MANAGE", "Điểm danh chuyên cần & Khóa buổi cuối"),
            ("GRADE_QTGK_MANAGE", "Nhập & Khóa Điểm QT, GK"),
            ("EXAM_NOMINATE_GV", "GVK đề cử coi/chấm thi & Bàn giao đề"),
            ("EXAM_ROOM_PHACH_MANAGE", "Xét dự thi, Lập phòng, Dọc phách & Giao túi"),
            ("EXAM_PHACH_GRADE", "Chấm & Khóa điểm Túi phách ẩn danh"),
            ("EXAM_MERGE_PUBLISH", "Ghép phách, Tính điểm TK & Công bố"),
            ("APPEAL_SUBMIT_SELF", "SV gửi Đơn phúc khảo (7 ngày)"),
            ("APPEAL_PROCESS", "Xử lý & Chấm Đơn phúc khảo"),
            ("GRADE_UNLOCK_REQUEST", "Lập tờ trình Mở khóa Sửa điểm"),
            ("GRADE_UNLOCK_APPROVE", "Phê duyệt Mở khóa Sửa điểm (BKN)"));

        AddGroup("P7 – CTSV, ĐRL, Chứng chỉ, Khóa luận, TN & BI (15)",
            ("CTSV_DISCIPLINE_MANAGE", "Quản lý Điểm sàn 70đ, SHCD & Khám SK"),
            ("CTSV_RESIDENCE_SUBMIT", "Khai báo / Kiểm tra Cư trú VNeID"),
            ("CTSV_ACTIVITY_MANAGE", "Quản lý Hoạt động phong trào & CTXH"),
            ("DRL_SELF_SUBMIT", "SV tự chấm ĐRL Cấp 1"),
            ("DRL_CVHT_APPROVE", "CVHT rà soát / duyệt ĐRL Cấp 2"),
            ("DRL_CTSV_LOCK", "CTSV chốt ĐRL Cấp 3"),
            ("CERT_SUBMIT_SELF", "SV nộp minh chứng Chứng chỉ QT"),
            ("CERT_VERIFY_ISSUE", "Hậu kiểm Chứng chỉ QT & Sổ cấp nội bộ"),
            ("ACAD_EVAL_RUN", "Chạy Xét Học vụ, Học bổng & Tiền TN"),
            ("ACAD_EVAL_TPDT_APPROVE", "TP.ĐT duyệt / thẩm định Học vụ & TN"),
            ("ACAD_EVAL_BGH_DECIDE", "BGH phê duyệt Quyết định cấp Trường"),
            ("THESIS_MANAGE", "Quản lý Đợt & Phân công Khóa luận"),
            ("THESIS_GV_GRADE", "Duyệt bảo vệ & Chấm 3 đầu điểm KL"),
            ("GRAD_EVAL_RUN", "Chạy Xét Công nhận Tốt nghiệp 4 ĐK"),
            ("DASHBOARD_BI_VIEW", "Xem Dashboard BI điều hành toàn trường"));
    }

    private void SeedData()
    {
        SeedPermissions68();

        void AddAcc(string user, string name, string email, string dept, string? maKhoa, params string[] roles)
        {
            _accounts[user] = ("Stu@2026", new AdminLoginResponse
            {
                MaTaiKhoan = user, HoTen = name, EmailTruong = email, PhongBan = dept, MaKhoa = maKhoa,
                Roles = roles.ToList(), Permissions = new List<string> { "ADMIN_PORTAL_ACCESS" }
            });
            _staffs.Add(new StaffAccountDto
            {
                MaCBNV = user, HoTen = name, EmailTruong = email, PhongBan = dept,
                ChucDanh = dept, MaKhoa = maKhoa, Roles = roles.ToList(),
                TrangThaiCongTac = "Đang công tác", TrangThaiTK = "Đang hoạt động"
            });
        }

        AddAcc("CV_MINHNV", "Nguyễn Văn Minh", "minh.nv@stu.edu.vn", "Phòng Đào tạo", null, "ROLE_DAOTAO_CV");
        AddAcc("TP_HAINQ", "TS. Nguyễn Quang Hải", "hai.nq@stu.edu.vn", "Trưởng Phòng Đào tạo", null, "ROLE_DAOTAO_TRUONG");
        AddAcc("KT_HUONGTT", "Trần Thị Hương", "huong.tt@stu.edu.vn", "Phòng Kế toán – Tài chính", null, "ROLE_KETOAN");
        AddAcc("CTSV_LANNT", "Nguyễn Thị Lan", "lan.nt@stu.edu.vn", "Phòng Công tác Sinh viên", null, "ROLE_CTSV");
        AddAcc("GVK_CNTT", "Lê Hoàng Anh", "gvk.cntt@stu.edu.vn", "Giáo vụ Khoa CNTT", "CNTT", "ROLE_GIAOVUKHOA");
        AddAcc("BGH_HIEUTRUONG", "PGS.TS. Cao Hào Thi", "bgh@stu.edu.vn", "Ban Giám hiệu", null, "ROLE_BANGIAMHIEU");
        AddAcc("IT_ADMIN", "Phạm Đức Anh", "it.admin@stu.edu.vn", "Trung tâm CNTT", null, "ROLE_ADMIN_IT");

        void AddRole(string code, string name, string desc, int accCount, params string[] perms)
        {
            _roles.Add(new RoleSummaryDto
            {
                MaRole = code, TenVaiTro = name, MoTa = desc,
                AssignedPermissions = perms.ToList(), SoQuyenGan = perms.Length, SoTaiKhoan = accCount
            });
        }

        AddRole("ROLE_SINHVIEN", "Sinh viên", "Cổng học tập SV (Mobile/PC)", 18420,
            "AUTH_SELF_PWD", "NOTI_VIEW", "SV_PROFILE_SELF_VIEW", "MASTER_VIEW", "DKHP_REGISTER_SELF",
            "BHYT_SUBMIT_SELF", "FIN_DEBT_SELF_VIEW", "FIN_VIETQR_SUBMIT", "APPEAL_SUBMIT_SELF",
            "CTSV_RESIDENCE_SUBMIT", "DRL_SELF_SUBMIT", "CERT_SUBMIT_SELF");

        AddRole("ROLE_GIANGVIEN", "Giảng viên bộ môn", "Giảng dạy, điểm danh & chấm phách ẩn danh", 680,
            "AUTH_SELF_PWD", "NOTI_VIEW", "GV_PROFILE_SELF_VIEW", "MASTER_VIEW", "DAYBU_REQUEST",
            "ATTENDANCE_MANAGE", "GRADE_QTGK_MANAGE", "EXAM_PHACH_GRADE", "GRADE_UNLOCK_REQUEST", "THESIS_GV_GRADE");

        AddRole("ROLE_CVHT", "Cố vấn học tập", "Kế thừa GV, theo dõi lớp CN & duyệt ĐRL C2", 145,
            "AUTH_SELF_PWD", "NOTI_VIEW", "GV_PROFILE_SELF_VIEW", "SV_PROFILE_VIEW", "MASTER_VIEW",
            "DAYBU_REQUEST", "ATTENDANCE_MANAGE", "GRADE_QTGK_MANAGE", "EXAM_PHACH_GRADE", "DRL_CVHT_APPROVE", "THESIS_GV_GRADE");

        AddRole("ROLE_GIAOVUKHOA", "Giáo vụ Khoa / Bộ môn", "Nghiệp vụ học vụ cấp Khoa (khóa MaKhoa)", 16,
            "AUTH_SELF_PWD", "NOTI_VIEW", "NOTI_FACULTY_MANAGE", "SV_PROFILE_VIEW", "MASTER_VIEW",
            "MASTER_SYLLABUS_MANAGE", "LHP_ASSIGN_GV", "EXAM_NOMINATE_GV", "APPEAL_PROCESS", "THESIS_MANAGE");

        AddRole("ROLE_DAOTAO_CV", "Chuyên viên Phòng Đào tạo", "Vận hành học vụ, mở lớp, khảo thí & xét TN", 12,
            "AUTH_SELF_PWD", "NOTI_VIEW", "NOTI_SCHOOL_MANAGE", "MIG_IMPORT", "SV_PROFILE_VIEW", "SV_PROFILE_MANAGE",
            "SV_STATUS_REQUEST", "GV_PROFILE_MANAGE", "MASTER_VIEW", "MASTER_ORG_MANAGE", "MASTER_CVHT_ASSIGN",
            "MASTER_ROOM_HOLIDAY_MANAGE", "MASTER_COURSE_MANAGE", "MASTER_CTK_MANAGE", "MASTER_SEMESTER_CC_MANAGE",
            "LHP_OPEN_SCHEDULE", "DAYBU_APPROVE", "DKHP_PERIOD_CONFIG", "LHP_CANCEL_REQUEST",
            "EXAM_ROOM_PHACH_MANAGE", "EXAM_MERGE_PUBLISH", "APPEAL_PROCESS", "GRADE_UNLOCK_REQUEST",
            "CERT_VERIFY_ISSUE", "ACAD_EVAL_RUN", "THESIS_MANAGE", "GRAD_EVAL_RUN", "DASHBOARD_BI_VIEW");

        AddRole("ROLE_DAOTAO_TRUONG", "Trưởng Phòng Đào tạo", "Phê duyệt bất kiêm nhiệm & thẩm định học vụ", 2,
            "AUTH_SELF_PWD", "NOTI_VIEW", "AUDIT_VIEW", "MIG_APPROVE", "SV_PROFILE_VIEW", "SV_STATUS_APPROVE",
            "MASTER_VIEW", "LHP_CANCEL_APPROVE", "GRADE_UNLOCK_APPROVE", "ACAD_EVAL_TPDT_APPROVE", "DASHBOARD_BI_VIEW");

        AddRole("ROLE_KETOAN", "Phòng Kế toán – Tài chính", "Biểu phí, đối soát VietQR 24h LV, hoàn phí & thù lao", 8,
            "AUTH_SELF_PWD", "NOTI_VIEW", "MIG_IMPORT", "SV_PROFILE_VIEW", "MASTER_VIEW",
            "FIN_FEE_CONFIG", "FIN_VIETQR_RECONCILE", "FIN_REFUND_PROCESS", "FIN_PAYROLL_SETTLE", "DASHBOARD_BI_VIEW");

        AddRole("ROLE_CTSV", "Phòng Công tác Sinh viên", "Điểm sàn 70đ, SHCD, cư trú, CTXH, BHYT, miễn giảm & ĐRL C3", 10,
            "AUTH_SELF_PWD", "NOTI_VIEW", "MIG_IMPORT", "SV_PROFILE_VIEW", "MASTER_VIEW",
            "BHYT_EXEMPT_APPROVE", "CTSV_DISCIPLINE_MANAGE", "CTSV_ACTIVITY_MANAGE", "DRL_CTSV_LOCK", "DASHBOARD_BI_VIEW");

        AddRole("ROLE_BANGIAMHIEU", "Ban Giám hiệu", "Dashboard BI toàn trường & ban hành QĐ cấp Trường", 4,
            "AUTH_SELF_PWD", "NOTI_VIEW", "AUDIT_VIEW", "SV_PROFILE_VIEW", "MASTER_VIEW",
            "ACAD_EVAL_BGH_DECIDE", "DASHBOARD_BI_VIEW");

        AddRole("ROLE_ADMIN_IT", "Quản trị viên Hệ thống (IT)", "Cấp TK hàng loạt, CBNV, RBAC 4 bảng, Audit & Sao lưu", 3,
            "AUTH_SELF_PWD", "NOTI_VIEW", "USER_CBNV_MANAGE", "USER_BULK_CREATE", "RBAC_ROLE_MANAGE",
            "AUDIT_VIEW", "BACKUP_MANAGE", "MIG_LOCK");

        _faculties.AddRange(new[]
        {
            new FacultyDto { MaKhoa = "CNTT", MaSoKhoa = "5", TenKhoa = "Khoa Công nghệ Thông tin", EmailKhoa = "cntt@stu.edu.vn", DienThoai = "028-3850-5520" },
            new FacultyDto { MaKhoa = "QTKD", MaSoKhoa = "7", TenKhoa = "Khoa Quản trị Kinh doanh", EmailKhoa = "qtkd@stu.edu.vn", DienThoai = "028-3850-5521" },
            new FacultyDto { MaKhoa = "DDT",  MaSoKhoa = "3", TenKhoa = "Khoa Điện – Điện tử", EmailKhoa = "ddt@stu.edu.vn", DienThoai = "028-3850-5522" }
        });

        _majors.AddRange(new[]
        {
            new MajorDto { MaNganh = "CNTT", MaKhoa = "CNTT", TenNganh = "Công nghệ Thông tin", BacHeDaoTao = "Đại học chính quy", KyHieuBacHe = "DH", ThoiGianToiDa = 7.0m },
            new MajorDto { MaNganh = "CNTT_CLC", MaKhoa = "CNTT", TenNganh = "Công nghệ Thông tin (Chất lượng cao)", BacHeDaoTao = "Đại học chính quy", KyHieuBacHe = "DH", ThoiGianToiDa = 7.0m },
            new MajorDto { MaNganh = "QTKD", MaKhoa = "QTKD", TenNganh = "Quản trị Kinh doanh", BacHeDaoTao = "Đại học chính quy", KyHieuBacHe = "DH", ThoiGianToiDa = 7.0m }
        });

        _lecturers.AddRange(new[]
        {
            new LecturerRecordDto { MaGV = "GV0142", HoTen = "ThS. Nguyễn Minh Tâm", EmailTruong = "tam.nm@stu.edu.vn", MaKhoa = "CNTT", HocVi = "Thạc sĩ", TrangThaiGV = "Đang giảng dạy", TrangThaiTaiKhoan = "Đang hoạt động" },
            new LecturerRecordDto { MaGV = "GV0089", HoTen = "TS. Phạm Minh Đức", EmailTruong = "duc.pm@stu.edu.vn", MaKhoa = "CNTT", HocVi = "Tiến sĩ", TrangThaiGV = "Đang giảng dạy", TrangThaiTaiKhoan = "Đang hoạt động" },
            new LecturerRecordDto { MaGV = "GV0215", HoTen = "ThS. Lê Hoàng Nam", EmailTruong = "nam.lh@stu.edu.vn", MaKhoa = "CNTT", HocVi = "Thạc sĩ", TrangThaiGV = "Đang giảng dạy", TrangThaiTaiKhoan = "Đang hoạt động" },
            new LecturerRecordDto { MaGV = "GV0310", HoTen = "ThS. Trần Thanh Tùng", EmailTruong = "tung.tt@stu.edu.vn", MaKhoa = "CNTT", HocVi = "Thạc sĩ", TrangThaiGV = "Đang giảng dạy", TrangThaiTaiKhoan = "Chưa cấp TK" }
        });

        _adminClasses.AddRange(new[]
        {
            new AdminClassDto { MaLopHC = "D23_TH03", TenLopHC = "Đại học Tin học D23_TH03", MaNganh = "CNTT", NienKhoa = "2023–2027", MaCVHT = "GV0142", TenCVHT = "ThS. Nguyễn Minh Tâm", NgayHieuLucCVHT = "01/09/2023" },
            new AdminClassDto { MaLopHC = "D25_CLC01", TenLopHC = "Đại học Tin học CLC D25_CLC01", MaNganh = "CNTT_CLC", NienKhoa = "2025–2029", MaCVHT = "GV0089", TenCVHT = "TS. Phạm Minh Đức", NgayHieuLucCVHT = "01/09/2025" },
            new AdminClassDto { MaLopHC = "D26_TH01", TenLopHC = "Đại học Tin học D26_TH01", MaNganh = "CNTT", NienKhoa = "2026–2030", MaCVHT = "GV0215", TenCVHT = "ThS. Lê Hoàng Nam", NgayHieuLucCVHT = "01/09/2026" }
        });

        _rooms.AddRange(new[]
        {
            new RoomDto { MaPhong = "C501", TenPhong = "Phòng Lý thuyết C501", SucChuaToiDa = 60, LoaiPhong = "Lý thuyết" },
            new RoomDto { MaPhong = "C502", TenPhong = "Phòng Lý thuyết C502", SucChuaToiDa = 80, LoaiPhong = "Lý thuyết" },
            new RoomDto { MaPhong = "PM04", TenPhong = "Phòng Máy tính 04", SucChuaToiDa = 45, LoaiPhong = "Thực hành" }
        });

        _holidays.AddRange(new[]
        {
            new HolidayDto { MaKyNghi = "LE_0209", MaHocKy = "HK1_2627", TenNgayLe = "Lễ Quốc khánh 2/9", TuNgay = "01/09/2026", DenNgay = "02/09/2026" },
            new HolidayDto { MaKyNghi = "TET_2027", MaHocKy = "HK1_2627", TenNgayLe = "Tết Dương lịch 2027", TuNgay = "01/01/2027", DenNgay = "01/01/2027" },
            new HolidayDto { MaKyNghi = "TET_AL_27", MaHocKy = "HK2_2627", TenNgayLe = "Tết Nguyên đán Đinh Mùi", TuNgay = "04/02/2027", DenNgay = "14/02/2027" }
        });

        _courses.AddRange(new[]
        {
            new CourseDto { MaMonHoc = "CS315", TenMonHoc = "Lập trình Web Backend", MaKhoa = "CNTT", SoTinChi = 4, SoTietLT = 45, SoTietTH = 15, HeSoHocPhi = 1.00m, TyTrongQT = 20, TyTrongGK = 30, TyTrongCK = 50, FileDeCuong = "DC_CS315.pdf" },
            new CourseDto { MaMonHoc = "CS301", TenMonHoc = "Phân tích Thiết kế Hệ thống Thông tin", MaKhoa = "CNTT", SoTinChi = 3, SoTietLT = 30, SoTietTH = 15, HeSoHocPhi = 1.00m, TyTrongQT = 20, TyTrongGK = 30, TyTrongCK = 50, FileDeCuong = "DC_CS301.pdf" },
            new CourseDto { MaMonHoc = "CS410", TenMonHoc = "An toàn & Bảo mật Ứng dụng Web", MaKhoa = "CNTT", SoTinChi = 3, SoTietLT = 30, SoTietTH = 15, HeSoHocPhi = 1.25m, TyTrongQT = 20, TyTrongGK = 30, TyTrongCK = 50, FileDeCuong = "DC_CS410.pdf" },
            new CourseDto { MaMonHoc = "CS201", TenMonHoc = "Cấu trúc dữ liệu & Giải thuật", MaKhoa = "CNTT", SoTinChi = 3, SoTietLT = 30, SoTietTH = 15, HeSoHocPhi = 1.00m, TyTrongQT = 20, TyTrongGK = 30, TyTrongCK = 50, FileDeCuong = "DC_CS201.pdf" },
            new CourseDto { MaMonHoc = "CS499", TenMonHoc = "Chuyên đề Thay thế Tốt nghiệp CNTT", MaKhoa = "CNTT", SoTinChi = 6, SoTietLT = 60, SoTietTH = 30, HeSoHocPhi = 1.00m, TyTrongQT = 30, TyTrongGK = 20, TyTrongCK = 50, FileDeCuong = "DC_CS499.pdf" }
        });

        _semesters.AddRange(new[]
        {
            new SemesterDto { MaHocKy = "HK1_2627", NamHoc = "2026–2027", LoaiKy = "Chính", NgayBatDau = "07/09/2026", NgayKetThuc = "10/01/2027", NgayChotSoDK = "2026-12-01", NgayHanChotHocPhi = "2026-12-15", TrangThaiDotDK = "Mở đăng ký chính thức" },
            new SemesterDto { MaHocKy = "HK2_2627", NamHoc = "2026–2027", LoaiKy = "Chính", NgayBatDau = "01/02/2027", NgayKetThuc = "15/06/2027", NgayChotSoDK = "2027-02-20", NgayHanChotHocPhi = "2027-03-10", TrangThaiDotDK = "Chưa mở" },
            new SemesterDto { MaHocKy = "HK3_2627", NamHoc = "2026–2027", LoaiKy = "Hè", NgayBatDau = "22/06/2027", NgayKetThuc = "15/08/2027", NgayChotSoDK = "2027-06-28", NgayHanChotHocPhi = "2027-07-05", TrangThaiDotDK = "Chưa mở" },
            new SemesterDto { MaHocKy = "HK2_2526", NamHoc = "2025–2026", LoaiKy = "Chính", NgayBatDau = "02/02/2026", NgayKetThuc = "14/06/2026", NgayChotSoDK = "2026-03-30", NgayHanChotHocPhi = "2026-04-15", TrangThaiDotDK = "Đã khóa sổ đăng ký" }
        });

        _feeConfigs.AddRange(new[]
        {
            new FeeConfigDto { MaHocKy = "HK1_2627", IsLocked = false, DonGiaTinChi = 650000m, PhiBHYT = 884520m, PhiBHTN_TuNguyen = 150000m, DonGiaCoiThi = 120000m, DinhMucCuNhan = 140000m, DinhMucThacSi = 180000m, DinhMucTienSi = 250000m, DinhMucPGS = 320000m, DinhMucGS = 400000m },
            new FeeConfigDto { MaHocKy = "HK2_2627", IsLocked = false, DonGiaTinChi = 680000m, PhiBHYT = 884520m, PhiBHTN_TuNguyen = 150000m, DonGiaCoiThi = 130000m, DinhMucCuNhan = 150000m, DinhMucThacSi = 190000m, DinhMucTienSi = 260000m, DinhMucPGS = 340000m, DinhMucGS = 420000m },
            new FeeConfigDto { MaHocKy = "HK2_2526", IsLocked = true,  DonGiaTinChi = 620000m, PhiBHYT = 884520m, PhiBHTN_TuNguyen = 120000m, DonGiaCoiThi = 110000m, DinhMucCuNhan = 130000m, DinhMucThacSi = 170000m, DinhMucTienSi = 240000m, DinhMucPGS = 300000m, DinhMucGS = 380000m }
        });

        _notifications.AddRange(new[]
        {
            new NotificationItemDto { MaThongBao = 301, TieuDe = "Kế hoạch Đăng ký Học phần HK1 Năm học 2026–2027 (Đợt chính thức & Đợt điều chỉnh)", CapThongBao = "Cấp Trường", NguoiDang = "Nguyễn Văn Minh", FilePdfName = "TB_DKHP_HK1_2627.pdf", FileSizeText = "1.8 MB", CoGhimTin = true, TrangThai = "Hiển thị", NgayDang = "23/11/2026 08:30" },
            new NotificationItemDto { MaThongBao = 302, TieuDe = "Thông báo mở Đợt 2 Khóa luận Tốt nghiệp Tháng 11/2026", CapThongBao = "Cấp Trường", NguoiDang = "Nguyễn Văn Minh", FilePdfName = "QD_KLTN_T11_2026.pdf", FileSizeText = "2.4 MB", CoGhimTin = true, TrangThai = "Hiển thị", NgayDang = "01/11/2026 09:00" },
            new NotificationItemDto { MaThongBao = 303, TieuDe = "Lịch nộp báo cáo tiến độ Khóa luận Khoa CNTT – Đợt 2/2026", CapThongBao = "Cấp Khoa", MaKhoa = "CNTT", NguoiDang = "Lê Hoàng Anh", FilePdfName = "TB_TienDo_KLTN_CNTT.pdf", FileSizeText = "1.1 MB", CoGhimTin = true, TrangThai = "Hiển thị", NgayDang = "22/11/2026 10:00" },
            new NotificationItemDto { MaThongBao = 304, TieuDe = "Thông báo bàn giao đề thi cuối kỳ Học kỳ 1 – Khoa CNTT", CapThongBao = "Cấp Khoa", MaKhoa = "CNTT", NguoiDang = "Lê Hoàng Anh", FilePdfName = "TB_BanGiaoDe_CNTT.pdf", FileSizeText = "0.9 MB", CoGhimTin = false, TrangThai = "Hiển thị", NgayDang = "24/11/2026 14:15" }
        });

        _students.AddRange(new[]
        {
            new StudentRecordDto { MaSV = "DH52302228", HoTen = "Trần Hoàng Tuấn", EmailTruong = "dh52302228@stu.edu.vn", NgaySinh = "2005-05-15", GioiTinh = "Nam", SoDienThoai = "0912345678", SoCCCD = "079205001234", NoiSinh = "TP. Hồ Chí Minh", DiaChiThuongTru = "180 Cao Lỗ, Q.8, TP.HCM", MaLopHC = "D23_TH03", MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = "D23", MaCTK = "CTK_CNTT_K23", TrangThaiHocVu = "Đang học", TrangThaiTaiKhoan = "Đang hoạt động", TinChiTichLuy = 138, CpaToanKhoa = 3.24m, TongNgayCTXH = 12.5m, CoDatTienTN = true, CoKhoaCongHocPhi = false },
            new StudentRecordDto { MaSV = "DH52301845", HoTen = "Lê Minh Khoa", EmailTruong = "dh52301845@stu.edu.vn", NgaySinh = "2005-09-22", GioiTinh = "Nam", SoDienThoai = "0934567890", SoCCCD = "079205008821", NoiSinh = "Đồng Nai", DiaChiThuongTru = "Biên Hòa, Đồng Nai", MaLopHC = "D23_TH03", MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = "D23", MaCTK = "CTK_CNTT_K23", TrangThaiHocVu = "Cảnh báo học vụ", TrangThaiTaiKhoan = "Đang hoạt động", TinChiTichLuy = 78, CpaToanKhoa = 1.68m, TongNgayCTXH = 8.5m, CoDatTienTN = false, CoKhoaCongHocPhi = false },
            new StudentRecordDto { MaSV = "DH52200912", HoTen = "Phạm Thu Hà", EmailTruong = "dh52200912@stu.edu.vn", NgaySinh = "2004-03-04", GioiTinh = "Nữ", SoDienThoai = "0988776655", SoCCCD = "079304005519", NoiSinh = "Long An", DiaChiThuongTru = "Tân An, Long An", MaLopHC = "D22_TH01", MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = "D22", MaCTK = "CTK_CNTT_K22", TrangThaiHocVu = "Đủ điều kiện tốt nghiệp", TrangThaiTaiKhoan = "Đang hoạt động", TinChiTichLuy = 137, CpaToanKhoa = 3.32m, TongNgayCTXH = 14.0m, CoDatTienTN = true, CoKhoaCongHocPhi = false },
            new StudentRecordDto { MaSV = "DH52500412", HoTen = "Võ Thị Mỹ Linh", EmailTruong = "dh52500412@stu.edu.vn", NgaySinh = "2007-02-14", GioiTinh = "Nữ", SoDienThoai = "0977112233", SoCCCD = "079307003311", NoiSinh = "Bến Tre", DiaChiThuongTru = "Q.7, TP.HCM", MaLopHC = "D25_CLC01", MaNganh = "CNTT_CLC", MaKhoa = "CNTT", NienKhoa = "D25", MaCTK = "CTK_CNTT_K25_CLC", TrangThaiHocVu = "Đang học", TrangThaiTaiKhoan = "Đang hoạt động", TinChiTichLuy = 140, CpaToanKhoa = 2.38m, TongNgayCTXH = 10.5m, CoDatTienTN = true, CoKhoaCongHocPhi = true },
            new StudentRecordDto { MaSV = "DH52400119", HoTen = "Nguyễn Quốc Việt", EmailTruong = "dh52400119@stu.edu.vn", NgaySinh = "2006-11-08", GioiTinh = "Nam", SoDienThoai = "0945112233", SoCCCD = "079206004411", NoiSinh = "Tiền Giang", DiaChiThuongTru = "Mỹ Tho, Tiền Giang", MaLopHC = "D23_TH03", MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = "D24", MaCTK = "CTK_CNTT_K23", TrangThaiHocVu = "Bảo lưu", TrangThaiTaiKhoan = "Đang hoạt động", TinChiTichLuy = 42, CpaToanKhoa = 2.15m, TongNgayCTXH = 4.0m, CoDatTienTN = false, CoKhoaCongHocPhi = false },
            new StudentRecordDto { MaSV = "DH52600088", HoTen = "Nguyễn Gia Bảo", EmailTruong = "dh52600088@stu.edu.vn", NgaySinh = "2008-06-12", GioiTinh = "Nam", SoDienThoai = "0909887766", SoCCCD = "079208007766", NoiSinh = "TP. Hồ Chí Minh", DiaChiThuongTru = "Q.5, TP.HCM", MaLopHC = "D26_TH01", MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = "D26", MaCTK = "CTK_CNTT_K23", TrangThaiHocVu = "Đang học", TrangThaiTaiKhoan = "Chưa cấp TK", TinChiTichLuy = 0, CpaToanKhoa = 0.00m, TongNgayCTXH = 0.0m, CoDatTienTN = false, CoKhoaCongHocPhi = false }
        });

        SyncPendingProvisions();

        List<CurriculumCourseItemDto> BuildSampleCourses(string maCtk) => new()
        {
            new() { MaCTK = maCtk, MaMonHoc = "CS201", TenMonHoc = "Cấu trúc dữ liệu & Giải thuật", SoTinChi = 3, HocKyDuKien = 3, LoaiHocPhan = "Bắt buộc", CoTienQuyetKL = true, CoMonThayTheTN = false },
            new() { MaCTK = maCtk, MaMonHoc = "CS301", TenMonHoc = "Phân tích Thiết kế Hệ thống Thông tin", SoTinChi = 3, HocKyDuKien = 5, LoaiHocPhan = "Bắt buộc", CoTienQuyetKL = true, CoMonThayTheTN = false },
            new() { MaCTK = maCtk, MaMonHoc = "CS315", TenMonHoc = "Lập trình Web Backend", SoTinChi = 4, HocKyDuKien = 6, LoaiHocPhan = "Bắt buộc", CoTienQuyetKL = true, CoMonThayTheTN = false },
            new() { MaCTK = maCtk, MaMonHoc = "CS410", TenMonHoc = "An toàn & Bảo mật Ứng dụng Web", SoTinChi = 3, HocKyDuKien = 7, LoaiHocPhan = "Tự chọn", CoTienQuyetKL = false, CoMonThayTheTN = false },
            new() { MaCTK = maCtk, MaMonHoc = "CS499", TenMonHoc = "Chuyên đề Thay thế Tốt nghiệp CNTT", SoTinChi = 6, HocKyDuKien = 8, LoaiHocPhan = "Tự chọn", CoTienQuyetKL = false, CoMonThayTheTN = true }
        };

        _curricula.AddRange(new[]
        {
            new CurriculumVersionDto { MaCTK = "CTK_CNTT_K22", MaNganh = "CNTT", TenNganh = "Công nghệ Thông tin", NienKhoaApDung = "D22", TongTinChiChuan = 135, TyLeTinChiTienTN = 80, SoTinChiNoToiDaTienTN = 8, CPA_ToiThieuTienTN = 2.00m, CPA_ToiThieuTN = 2.00m, SoNgayCTXH_ToiThieu = 10.0m, SoSinhVienDangHoc = 980, Courses = BuildSampleCourses("CTK_CNTT_K22") },
            new CurriculumVersionDto { MaCTK = "CTK_CNTT_K23", MaNganh = "CNTT", TenNganh = "Công nghệ Thông tin", NienKhoaApDung = "D23", TongTinChiChuan = 135, TyLeTinChiTienTN = 80, SoTinChiNoToiDaTienTN = 8, CPA_ToiThieuTienTN = 2.00m, CPA_ToiThieuTN = 2.00m, SoNgayCTXH_ToiThieu = 10.0m, SoSinhVienDangHoc = 1420, Courses = BuildSampleCourses("CTK_CNTT_K23") },
            new CurriculumVersionDto { MaCTK = "CTK_CNTT_K25_CLC", MaNganh = "CNTT_CLC", TenNganh = "Công nghệ Thông tin (CLC)", NienKhoaApDung = "D25", TongTinChiChuan = 140, TyLeTinChiTienTN = 85, SoTinChiNoToiDaTienTN = 6, CPA_ToiThieuTienTN = 2.20m, CPA_ToiThieuTN = 2.50m, SoNgayCTXH_ToiThieu = 12.0m, SoSinhVienDangHoc = 310, Courses = BuildSampleCourses("CTK_CNTT_K25_CLC") },
            new CurriculumVersionDto { MaCTK = "CTK_CNTT_K27_DRAFT", MaNganh = "CNTT", TenNganh = "Công nghệ Thông tin", NienKhoaApDung = "D27", TongTinChiChuan = 135, TyLeTinChiTienTN = 80, SoTinChiNoToiDaTienTN = 6, CPA_ToiThieuTienTN = 2.00m, CPA_ToiThieuTN = 2.00m, SoNgayCTXH_ToiThieu = 10.0m, SoSinhVienDangHoc = 0, Courses = BuildSampleCourses("CTK_CNTT_K27_DRAFT") }
        });

        _certCatalog.AddRange(new[]
        {
            new CertCatalogDto { MaLoaiCC = "CC_GDQP_D23", TenChungChi = "Giáo dục Quốc phòng – An ninh", MaNganh = "CNTT", NienKhoaApDung = "D23", LoaiCapPhat = "Nội bộ", DieuKienDat = "Đạt", BatBuoc = true },
            new CertCatalogDto { MaLoaiCC = "CC_GDTC_D23", TenChungChi = "Giáo dục Thể chất", MaNganh = "CNTT", NienKhoaApDung = "D23", LoaiCapPhat = "Nội bộ", DieuKienDat = "Đạt", BatBuoc = true },
            new CertCatalogDto { MaLoaiCC = "CC_TOEIC_D23", TenChungChi = "Tiếng Anh chuẩn đầu ra TOEIC", MaNganh = "CNTT", NienKhoaApDung = "D23", LoaiCapPhat = "Quốc tế", DieuKienDat = "TOEIC >= 500", BatBuoc = true },
            new CertCatalogDto { MaLoaiCC = "CC_IELTS_D25", TenChungChi = "Tiếng Anh chuẩn đầu ra CLC IELTS", MaNganh = "CNTT_CLC", NienKhoaApDung = "D25", LoaiCapPhat = "Quốc tế", DieuKienDat = "IELTS >= 6.0", BatBuoc = true }
        });

        _sections.AddRange(new[]
        {
            new CourseSectionDto { MaLHP = "LHP_CS315_01", MaHocKy = "HK1_2627", MaMonHoc = "CS315", TenMonHoc = "Lập trình Web Backend", MaKhoa = "CNTT", SoTinChi = 4, MaGV = "GV0142", TenGV = "ThS. Nguyễn Minh Tâm", MaPhong = "C502", SucChuaPhong = 80, Thu = 2, TietBD = 1, SoTiet = 4, TuanHoc = "1-15", SiSoHienTai = 59, SiSoToiThieu = 25, SiSoToiDa = 60, TrangThaiLHP = "Mở đăng ký" },
            new CourseSectionDto { MaLHP = "LHP_CS201_02", MaHocKy = "HK1_2627", MaMonHoc = "CS201", TenMonHoc = "Cấu trúc dữ liệu & Giải thuật", MaKhoa = "CNTT", SoTinChi = 3, MaGV = "GV0089", TenGV = "TS. Phạm Minh Đức", MaPhong = "C501", SucChuaPhong = 60, Thu = 3, TietBD = 1, SoTiet = 3, TuanHoc = "1-15", SiSoHienTai = 60, SiSoToiThieu = 25, SiSoToiDa = 60, TrangThaiLHP = "Mở đăng ký" },
            new CourseSectionDto { MaLHP = "LHP_CS410_01", MaHocKy = "HK1_2627", MaMonHoc = "CS410", TenMonHoc = "An toàn Ứng dụng Web", MaKhoa = "CNTT", SoTinChi = 3, MaGV = "CHUA_PC", TenGV = "Chưa phân công", MaPhong = "PM04", SucChuaPhong = 45, Thu = 5, TietBD = 7, SoTiet = 3, TuanHoc = "1-15", SiSoHienTai = 12, SiSoToiThieu = 20, SiSoToiDa = 45, TrangThaiLHP = "Chờ duyệt hủy" },
            new CourseSectionDto { MaLHP = "LHP_CS301_03", MaHocKy = "HK1_2627", MaMonHoc = "CS301", TenMonHoc = "Phân tích Thiết kế HTTT", MaKhoa = "CNTT", SoTinChi = 3, MaGV = "GV0215", TenGV = "ThS. Lê Hoàng Nam", MaPhong = "C501", SucChuaPhong = 60, Thu = 6, TietBD = 7, SoTiet = 3, TuanHoc = "1-15", SiSoHienTai = 14, SiSoToiThieu = 25, SiSoToiDa = 60, TrangThaiLHP = "Mở đăng ký" }
        });

        _makeups.AddRange(new[]
        {
            new MakeupRequestDto { MaPhieuDayBu = 402, MaLHP = "LHP_CS315_01", TenMonHoc = "Lập trình Web Backend", TenGV = "ThS. Nguyễn Minh Tâm", BuoiNghi = "07/12/2026", NgayDayBu = "12/12/2026", TietHoc = "Tiết 1–4", MaPhongBu = "C502", LyDo = "Tham gia Hội đồng chấm thi Olympic Tin học toàn quốc.", TrangThai = "Chờ duyệt dạy bù" },
            new MakeupRequestDto { MaPhieuDayBu = 401, MaLHP = "LHP_CS201_02", TenMonHoc = "Cấu trúc dữ liệu & Giải thuật", TenGV = "TS. Phạm Minh Đức", BuoiNghi = "24/11/2026", NgayDayBu = "28/11/2026", TietHoc = "Tiết 7–9", MaPhongBu = "C501", LyDo = "Đi công tác Hội thảo khoa học tại ĐHQG.", TrangThai = "Đã duyệt dạy bù" }
        });

        _debts.AddRange(new[]
        {
            new StudentDebtRecordDto { MaCongNo = 50001, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLopHC = "D23_TH03", MaHocKy = "HK1_2627", HocPhiTC = 9750000m, PhiBHYT = 0m, CoDangKyBHTN = false, PhiBHTN = 150000m, TienMienGiam = 0m, KhauTruKyTruoc = 0m, DaThanhToan = 0m, TrangThaiCongNo = "Chờ thanh toán", CoKhoaCongHocPhi = false },
            new StudentDebtRecordDto { MaCongNo = 50002, MaSV = "DH52500412", HoTenSV = "Võ Thị Mỹ Linh", MaLopHC = "D25_CLC01", MaHocKy = "HK1_2627", HocPhiTC = 10400000m, PhiBHYT = 884520m, CoDangKyBHTN = true, PhiBHTN = 150000m, TienMienGiam = 0m, KhauTruKyTruoc = 384520m, DaThanhToan = 0m, TrangThaiCongNo = "Chờ thanh toán", CoKhoaCongHocPhi = true },
            new StudentDebtRecordDto { MaCongNo = 50003, MaSV = "DH52301845", HoTenSV = "Lê Minh Khoa", MaLopHC = "D23_TH03", MaHocKy = "HK1_2627", HocPhiTC = 7800000m, PhiBHYT = 884520m, CoDangKyBHTN = false, PhiBHTN = 150000m, TienMienGiam = 3900000m, KhauTruKyTruoc = 0m, DaThanhToan = 4784520m, TrangThaiCongNo = "Đã thanh toán đủ", CoKhoaCongHocPhi = false }
        });

        _policyExemptions.AddRange(new[]
        {
            new PolicyExemptionDto { Id = 201, MaSV = "DH52301845", HoTenSV = "Lê Minh Khoa", MaLopHC = "D23_TH03", DienChinhSach = "Hộ cận nghèo / Gia đình chính sách", PhanTramMienGiam = 50m, SoTienGiam = 3900000m, LyDo = "Hồ sơ xác nhận địa phương số 112/XN-UBND", NguoiDuyetCTSV = "CTSV_LANNT", NgayDuyet = "10/11/2026" }
        });

        _vietQrQueue.AddRange(new[]
        {
            new VietQrQueueItemDto { MaGiaoDichQR = 88412, MaThamChieuQR = "STU261DH52302228A9F2", MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLopHC = "D23_TH03", CongNoHienTai = 9750000m, SoTienKhaiBao = 9750000m, CreatedAt = "15/12/2026 23:42", NopDungHan = true, CoQuaHan24h = true, ThoiGianChoLV = "25 giờ 15 phút", AnhBienLai = "bienlai_vcb_1512.png", TrangThai = "Chờ đối soát" },
            new VietQrQueueItemDto { MaGiaoDichQR = 88415, MaThamChieuQR = "STU261DH52500412M8P4", MaSV = "DH52500412", HoTenSV = "Võ Thị Mỹ Linh", MaLopHC = "D25_CLC01", CongNoHienTai = 11050000m, SoTienKhaiBao = 11050000m, CreatedAt = "16/12/2026 14:20", NopDungHan = false, CoQuaHan24h = false, ThoiGianChoLV = "10 giờ 35 phút", AnhBienLai = "bienlai_mbbank_1612.png", TrangThai = "Chờ đối soát" }
        });

        _refunds.AddRange(new[]
        {
            new RefundRequestDto { MaPhieuHoan = 701, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLHPBiHuy = "LHP_CS405_02", SoTienHoan = 1950000m, TrangThai = "Chờ Kế toán xử lý" }
        });

        _payrolls.AddRange(new[]
        {
            new PayrollSummaryDto { MaGV = "GV0142", HoTen = "ThS. Nguyễn Minh Tâm", MaKhoa = "CNTT", MaHocKy = "HK1_2627", HocVi = "Thạc sĩ", TongTietThucDay = 105, TongCaCoiThi = 4, DonGiaTiet = 180000m, ThanhTien = 105 * 180000m + 4 * 120000m },
            new PayrollSummaryDto { MaGV = "GV0089", HoTen = "TS. Phạm Minh Đức", MaKhoa = "CNTT", MaHocKy = "HK1_2627", HocVi = "Tiến sĩ", TongTietThucDay = 90, TongCaCoiThi = 3, DonGiaTiet = 250000m, ThanhTien = 90 * 250000m + 3 * 120000m }
        });

        _examNominations.AddRange(new[]
        {
            new ExamNominationDto
            {
                MaLHP = "LHP_CS315_01", TenMonHoc = "Lập trình Web Backend", MaKhoa = "CNTT",
                GvCoiThiDeCu = "ThS. Nguyễn Minh Tâm, ThS. Lê Hoàng Nam",
                GvChamThiDeCu = "TS. Phạm Minh Đức",
                GvPhucKhaoDeCu = "ThS. Nguyễn Minh Tâm",
                NominatedGraderCodes = new() { "GV0089", "GV0142" },
                DaBanGiaoDeThi = true
            },
            new ExamNominationDto
            {
                MaLHP = "LHP_CS301_02", TenMonHoc = "Phân tích Thiết kế HTTT", MaKhoa = "CNTT",
                GvCoiThiDeCu = "TS. Phạm Minh Đức, ThS. Trần Thanh Tùng",
                GvChamThiDeCu = "ThS. Nguyễn Minh Tâm",
                GvPhucKhaoDeCu = "ThS. Lê Hoàng Nam",
                NominatedGraderCodes = new() { "GV0142", "GV0215" },
                DaBanGiaoDeThi = false
            }
        });

        _examBags.AddRange(new[]
        {
            new ExamBagAdminDto { MaTuiBaiThi = "TUI_261_CS315_01", MaLHP = "LHP_CS315_01", TenMonHoc = "Lập trình Web Backend", PhongThi = "C502", NgayCaThi = "28/12/2026 • Ca 1", CanBoCoiThi1 = "ThS. Nguyễn Minh Tâm", CanBoCoiThi2 = "ThS. Lê Hoàng Nam", TongBaiThi = 58, SoSvCamThi = 1, SoSvCamKetHocPhi = 3, MaGVCham = "GV0089", TenGVCham = "TS. Phạm Minh Đức", TrangThaiTui = "Đã khóa điểm túi phách" },
            new ExamBagAdminDto { MaTuiBaiThi = "TUI_261_CS301_01", MaLHP = "LHP_CS301_02", TenMonHoc = "Phân tích Thiết kế HTTT", PhongThi = "C501", NgayCaThi = "22/12/2026 • Ca 1", CanBoCoiThi1 = "TS. Phạm Minh Đức", CanBoCoiThi2 = "ThS. Trần Thanh Tùng", TongBaiThi = 52, SoSvCamThi = 2, SoSvCamKetHocPhi = 1, MaGVCham = "", TenGVCham = "Chưa giao chấm", TrangThaiTui = "Mới tạo túi" }
        });

        _gradeAppeals.AddRange(new[]
        {
            new GradeAppealDto { MaDonPK = 501, MaDK_KQHT = 102485, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLHP = "LHP_CS315_01", TenMonHoc = "Lập trình Web Backend", MaKhoa = "CNTT", SoPhachAnDanh = "PH261-8841A", DiemCu = 6.00m, DiemMoi = 7.50m, LyDoPhucKhao = "Đề nghị rà soát lại phần chấm câu 4b thiết kế REST API.", NgayNop = "21/11/2026 09:15", TrangThaiPK = "Chờ chấm phúc khảo", GhiChuKetQua = "Khoa đề xuất cộng sót 1.5đ -> đã lập tờ trình #3015" },
            new GradeAppealDto { MaDonPK = 502, MaDK_KQHT = 102499, MaSV = "DH52301845", HoTenSV = "Lê Minh Khoa", MaLHP = "LHP_CS301_02", TenMonHoc = "Phân tích Thiết kế HTTT", MaKhoa = "CNTT", SoPhachAnDanh = "PH261-1093C", DiemCu = 4.50m, DiemMoi = null, LyDoPhucKhao = "Xin xem lại tổng điểm các câu phần sơ đồ tuần tự.", NgayNop = "24/11/2026 14:10", TrangThaiPK = "Chờ chấm phúc khảo" },
            new GradeAppealDto { MaDonPK = 503, MaDK_KQHT = 102511, MaSV = "DH52500412", HoTenSV = "Võ Thị Mỹ Linh", MaLHP = "LHP_CS201_02", TenMonHoc = "Cấu trúc dữ liệu & Giải thuật", MaKhoa = "CNTT", SoPhachAnDanh = "PH261-3319B", DiemCu = 7.00m, DiemMoi = 7.00m, LyDoPhucKhao = "Xin kiểm tra lại bài thi cuối kỳ câu cây nhị phân.", NgayNop = "20/11/2026 11:05", TrangThaiPK = "Hoàn tất – Giữ nguyên điểm", GhiChuKetQua = "Điểm chấm lại khớp điểm cũ 7.00." }
        });

        _approvals.AddRange(new[]
        {
            new ApprovalRequestDto { MaToTrinh = 3015, LoaiToTrinh = "Điều chỉnh điểm", TieuDe = "Mở khóa điều chỉnh điểm cuối kỳ sau chấm phúc khảo", DoiTuong = "DH52302228 • CS315", ChiTietCu = "CK: 6.00 (TK: 7.0 – B)", ChiTietDeXuat = "CK: 7.50 (TK: 7.8 – B)", LyDo = "Biên bản chấm phúc khảo Khoa CNTT cộng sót 1.5 điểm câu 4b.", NguoiLap = "CV_MINHNV", MinhChungFiles = new() { "baithi_trang1.jpg", "baithi_cau4b.jpg", "BB_PhucKhao.pdf" }, TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = "22/11/2026 14:30" },
            new ApprovalRequestDto { MaToTrinh = 3016, LoaiToTrinh = "Hủy lớp học phần", TieuDe = "Hủy lớp không đủ sĩ số tối thiểu sau Đợt 1", DoiTuong = "LHP_CS410_01 (12/20 SV)", ChiTietCu = "Chờ duyệt hủy", ChiTietDeXuat = "Đã hủy (Giải phóng phòng PM04)", LyDo = "Kết thúc Đợt 1 sĩ số 12 sinh viên, thấp hơn mức tối thiểu 20.", NguoiLap = "CV_MINHNV", TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = "22/11/2026 16:00" },
            new ApprovalRequestDto { MaToTrinh = 3018, LoaiToTrinh = "Quyết định Tốt nghiệp", TieuDe = "Công nhận Tốt nghiệp Đợt 1/2027 (DOT_TN_2027_01)", DoiTuong = "1.184 sinh viên đủ điều kiện", ChiTietCu = "Đủ điều kiện tốt nghiệp", ChiTietDeXuat = "Đã tốt nghiệp (Cấp số hiệu văn bằng)", LyDo = "Đã qua Trưởng Phòng Đào tạo thẩm định đạt 4/4 điều kiện theo chương trình khung từng khóa.", NguoiLap = "CV_MINHNV", NguoiDuyetTPDT = "TP_HAINQ", TrangThai = "Chờ Ban Giám hiệu phê duyệt", CreatedAt = "23/11/2026 10:15" }
        });

        _disciplineList.AddRange(new[]
        {
            new DisciplineStudentDto { MaPhieuDRL = 44019, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLopHC = "D23_TH03", DiemSan = 70, KqSHCD = true, KqKhamSK = true, DaKhaiBaoCuTru = true, LoaiCuTru = "Ngoại trú", DiaChiCuTru = "180 Cao Lỗ, P.4, Q.8, TP.HCM", AnhVNeID = "vneid_dh52302228.png", DiemCongMuc3 = 16 },
            new DisciplineStudentDto { MaPhieuDRL = 44021, MaSV = "DH52300988", HoTenSV = "Đặng Gia Huy", MaLopHC = "D23_TH03", DiemSan = 70, KqSHCD = true, KqKhamSK = true, DaKhaiBaoCuTru = true, LoaiCuTru = "Nội trú", DiaChiCuTru = "Ký túc xá STU – Phòng B204", AnhVNeID = "vneid_dh52300988.jpg", DiemCongMuc3 = 20 },
            new DisciplineStudentDto { MaPhieuDRL = 44025, MaSV = "DH52301845", HoTenSV = "Lê Minh Khoa", MaLopHC = "D23_TH03", DiemSan = 70, KqSHCD = false, KqKhamSK = true, DaKhaiBaoCuTru = false, LoaiCuTru = "Chưa khai báo", DiaChiCuTru = "—", AnhVNeID = "", DiemCongMuc3 = 8 },
            new DisciplineStudentDto { MaPhieuDRL = 44028, MaSV = "DH52500412", HoTenSV = "Võ Thị Mỹ Linh", MaLopHC = "D25_CLC01", DiemSan = 70, KqSHCD = true, KqKhamSK = false, DaKhaiBaoCuTru = true, LoaiCuTru = "Ngoại trú", DiaChiCuTru = "Đường Phạm Thế Hiển, Q.8", AnhVNeID = "vneid_dh52500412.png", DiemCongMuc3 = 12 }
        });

        _bhytQueue.AddRange(new[]
        {
            new BhytQueueDto { MaHoSoBHYT = 601, MaSV = "DH52301845", HoTenSV = "Lê Minh Khoa", MaLopHC = "D23_TH03", MaSoBHXH = "7923099881", AnhTheBHYT = "bhyt_khoa_2026.jpg", TrangThai = "Chờ CTSV duyệt" },
            new BhytQueueDto { MaHoSoBHYT = 602, MaSV = "DH52500412", HoTenSV = "Võ Thị Mỹ Linh", MaLopHC = "D25_CLC01", MaSoBHXH = "7925011223", AnhTheBHYT = "bhyt_linh_2026.png", TrangThai = "Chờ CTSV duyệt" }
        });

        _drlQueue.AddRange(new[]
        {
            new DrlLevel3Dto { MaPhieuDRL = 44021, MaSV = "DH52300988", HoTenSV = "Đặng Gia Huy", MaLopHC = "D23_TH03", Muc1_HocTap = 20, Muc2_NoiQuy = 25, Muc3_HoatDong = 20, Muc4_CongDan = 25, Muc5_CanBoThanhTich = 8, DiemC1 = 98, DiemC2 = 98, TrangThaiDRL = "Chờ CTSV chốt" },
            new DrlLevel3Dto { MaPhieuDRL = 44019, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLopHC = "D23_TH03", Muc1_HocTap = 18, Muc2_NoiQuy = 25, Muc3_HoatDong = 16, Muc4_CongDan = 22, Muc5_CanBoThanhTich = 5, DiemC1 = 86, DiemC2 = null, TrangThaiDRL = "Chờ CVHT duyệt" },
            new DrlLevel3Dto { MaPhieuDRL = 44025, MaSV = "DH52301845", HoTenSV = "Lê Minh Khoa", MaLopHC = "D23_TH03", Muc1_HocTap = 14, Muc2_NoiQuy = 5, Muc3_HoatDong = 8, Muc4_CongDan = 20, Muc5_CanBoThanhTich = 0, DiemC1 = 47, DiemC2 = 47, TrangThaiDRL = "Chờ CTSV chốt" }
        });

        _ctsvActivities.AddRange(new[]
        {
            new CtsvActivityDto { MaHoatDong = "HD_261_01", TenHoatDong = "Chiến dịch Tình nguyện Mùa Hè Xanh 2026", NgayToChuc = "18/08/2026", DiemCongM3 = 5, SoNgayCTXH = 2.0m, SoSvThamGia = 340 },
            new CtsvActivityDto { MaHoatDong = "HD_261_02", TenHoatDong = "Hiến máu nhân đạo STU – Giọt hồng yêu thương", NgayToChuc = "24/09/2026", DiemCongM3 = 4, SoNgayCTXH = 1.5m, SoSvThamGia = 512 },
            new CtsvActivityDto { MaHoatDong = "HD_261_03", TenHoatDong = "Chương trình Đại sứ Gen G 2026 – Net Zero & STU", NgayToChuc = "16/10/2026", DiemCongM3 = 4, SoNgayCTXH = 1.0m, SoSvThamGia = 280 }
        });

        _thesisBatches.AddRange(new[]
        {
            new ThesisBatchDto { MaKhoaLuan = 12, NamToChuc = 2027, DotSo = 1, NgayMoMacDinh = "05-01", TenDot = "Đợt 1 – Tháng 5/2027", NgayMoDKDeTai = "01/05/2027", HanNopLuanVan = "10/08/2027", NgayBaoVeDuKien = "20/08/2027", TrangThai = "Đang mở" },
            new ThesisBatchDto { MaKhoaLuan = 13, NamToChuc = 2027, DotSo = 2, NgayMoMacDinh = "11-01", TenDot = "Đợt 2 – Tháng 11/2027", NgayMoDKDeTai = "01/11/2027", HanNopLuanVan = "10/02/2028", NgayBaoVeDuKien = "20/02/2028", TrangThai = "Kế hoạch" }
        });

        _thesisRegs.AddRange(new[]
        {
            new ThesisRegistrationAdminDto { Id = 901, MaKhoaLuan = 12, TenDot = "Đợt 1 – Tháng 5/2027", MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", TenDeTai = "Xây dựng Hệ thống Cổng thông tin Đào tạo Tín chỉ", GvHuongDan = "TS. Phạm Minh Đức", GvPhanBien = "ThS. Nguyễn Minh Tâm", HoiDong = "HĐ CNTT-01", CoChoPhepBaoVe = true, DiemGVHD = 9.2m, DiemGVPB = 8.8m, DiemHoiDong = 9.0m, DiemTongKetKL = 9.0m, DiemChu = "A", DiemHe4 = 4.0m, TrangThaiKhoaLuan = "Đã khóa điểm bảo vệ" },
            new ThesisRegistrationAdminDto { Id = 902, MaKhoaLuan = 12, TenDot = "Đợt 1 – Tháng 5/2027", MaSV = "DH52200912", HoTenSV = "Phạm Thu Hà", TenDeTai = "Ứng dụng AI phát hiện tấn công SQL Injection thời gian thực", GvHuongDan = "ThS. Lê Hoàng Nam", GvPhanBien = "TS. Trần Quốc Việt", HoiDong = "HĐ CNTT-02", CoChoPhepBaoVe = true, DiemGVHD = 8.5m, DiemGVPB = 8.0m, DiemHoiDong = 8.4m, DiemTongKetKL = 8.3m, DiemChu = "B", DiemHe4 = 3.0m, TrangThaiKhoaLuan = "Đủ điều kiện bảo vệ" }
        });

        _pendingCerts.AddRange(new[]
        {
            new PendingCertificateDto { MaCC_SV = 702, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", TenChungChi = "Tiếng Anh TOEIC (Khóa D23 ≥ 500)", SoHieu = "IIG-2026-88412", KetQua = "650 TOEIC", FileScan = "TOEIC_650_Scan.pdf", TrangThaiCC = "Chờ duyệt" }
        });

        _internalCerts.AddRange(new[]
        {
            new InternalCertificateIssueDto { MaCC_SV = 801, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLoaiCC = "CC_GDQP_D23", TenChungChi = "Giáo dục Quốc phòng – An ninh", SoHieuChungChi = "GDQP-2025-02228", NgayCap = "15/06/2025", TrangThaiCC = "Đã cấp phát" },
            new InternalCertificateIssueDto { MaCC_SV = 802, MaSV = "DH52200912", HoTenSV = "Phạm Thu Hà", MaLoaiCC = "CC_GDQP_D23", TenChungChi = "Giáo dục Quốc phòng – An ninh", SoHieuChungChi = "GDQP-2024-00912", NgayCap = "12/06/2024", TrangThaiCC = "Đã cấp phát" }
        });

        _academicEvals.AddRange(new[]
        {
            new AcademicEvalSummaryDto
            {
                MaLoai = "ACADEMIC_WARNING", LoaiXet = "Cảnh báo học vụ", PhamVi = "HK1_2627 (Học kỳ Chính)", SoLuongDat = 148,
                CapDuyet = "Trưởng P.ĐT duyệt áp dụng ngay (1 cấp)", LanChayCuoi = "20/11/2026 15:00",
                PreviewStudents = new() { "DH52301845 – Lê Minh Khoa (GPA 0.92 < 1.00, áp trần 15 TC)", "DH52400811 – Trần Văn Nam (CPA 1.35 < 1.40 năm 2)" }
            },
            new AcademicEvalSummaryDto
            {
                MaLoai = "DISMISSAL", LoaiXet = "Buộc thôi học", PhamVi = "HK1_2627 (Học kỳ Chính)", SoLuongDat = 24,
                CapDuyet = "TP.ĐT thẩm định → Ban Giám hiệu ký QĐ (2 cấp)", LanChayCuoi = "20/11/2026 15:05",
                PreviewStudents = new() { "DH52100405 – Ngô Minh Quân (Cảnh báo 2 kỳ chính liên tiếp)", "DH52000118 – Lý Thành Đạt (SoLanCanhBaoLuyKe = 4 > 3)" }
            },
            new AcademicEvalSummaryDto
            {
                MaLoai = "SCHOLARSHIP", LoaiXet = "Học bổng Khuyến khích học tập", PhamVi = "HK1_2627 (Học kỳ Chính)", SoLuongDat = 420,
                CapDuyet = "TP.ĐT thẩm định → Ban Giám hiệu ký QĐ (2 cấp)", LanChayCuoi = "20/11/2026 15:10",
                PreviewStudents = new() { "DH52302228 – Trần Hoàng Tuấn (Loại Giỏi: GPA 3.45, ĐRL 86, 18 TC lần 1)", "DH52300988 – Đặng Gia Huy (Loại Xuất sắc: GPA 3.72, ĐRL 98, 17 TC lần 1)" }
            },
            new AcademicEvalSummaryDto
            {
                MaLoai = "PRE_GRADUATION", LoaiXet = "Xét Tiền tốt nghiệp (Đủ ĐK làm Khóa luận)", PhamVi = "Độc lập học kỳ (Ngưỡng CTK theo Niên khóa)", SoLuongDat = 1330,
                CapDuyet = "Trưởng P.ĐT duyệt bật cờ CoDatTienTN = 1 (1 cấp)", LanChayCuoi = "22/11/2026 09:30",
                PreviewStudents = new() { "DH52302228 – Trần Hoàng Tuấn (138/135 TC >= 80%, Nợ 0 TC, CPA 3.24 >= 2.00)", "DH52500412 – Võ Thị Mỹ Linh (CLC K25: 140/140 TC >= 85%, CPA 2.38 >= 2.20)" }
            }
        });

        _migrationSteps.AddRange(new[]
        {
            new MigrationStepStatusDto { StepNumber = 1, Name = "Danh mục nền & Các phiên bản Chương trình khung (+5 ngưỡng TN)", Owner = "Phòng Đào tạo", OwnerRole = "ROLE_DAOTAO_CV", LoadedRecords = 148, Status = "Hoàn tất – Khớp 100%", LastImportedFile = "B1_DanhMuc_CTK_K22_K26.xlsx" },
            new MigrationStepStatusDto { StepNumber = 2, Name = "Hồ sơ Sinh viên các khóa đang học (K22–K26)", Owner = "Phòng Đào tạo", OwnerRole = "ROLE_DAOTAO_CV", LoadedRecords = 18420, Status = "Hoàn tất – Khớp 100%", LastImportedFile = "B2_HoSoSV_K22_K26.xlsx" },
            new MigrationStepStatusDto { StepNumber = 3, Name = "Điểm tổng kết lịch sử & Đối soát CPA tích lũy", Owner = "Phòng Đào tạo", OwnerRole = "ROLE_DAOTAO_CV", LoadedRecords = 412890, Status = "Hoàn tất – Khớp 100% CPA cũ", LastImportedFile = "B3_DiemLichSu_412k.xlsx" },
            new MigrationStepStatusDto { StepNumber = 4, Name = "Số dư Ngày CTXH & Lịch sử Điểm rèn luyện", Owner = "Phòng CTSV", OwnerRole = "ROLE_CTSV", LoadedRecords = 18420, Status = "Hoàn tất – Khớp 100%", LastImportedFile = "B4_SoDu_CTXH_DRL.xlsx" },
            new MigrationStepStatusDto { StepNumber = 5, Name = "Chứng chỉ chuẩn đầu ra đã hoàn thành", Owner = "Phòng Đào tạo", OwnerRole = "ROLE_DAOTAO_CV", LoadedRecords = 11240, Status = "Hoàn tất – Khớp 100%", LastImportedFile = "B5_ChungChi_DaDat.xlsx" },
            new MigrationStepStatusDto { StepNumber = 6, Name = "Số dư công nợ & Khấu trừ kỳ trước", Owner = "Phòng Kế toán", OwnerRole = "ROLE_KETOAN", LoadedRecords = 342, Status = "Hoàn tất – Khớp 100%", LastImportedFile = "B6_SoDu_CongNo_KhauTru.xlsx" }
        });

        _backups.AddRange(new[]
        {
            new BackupRecordDto { Id = 501, TenBanSaoLuu = "STU_Portal_Full_20261125_0100.bak", LoaiSaoLuu = "Sao lưu tự động hằng ngày (Full)", ThoiGian = "25/11/2026 01:00:00", DungLuong = "4.8 GB", NguoiThucHien = "Hệ thống" },
            new BackupRecordDto { Id = 502, TenBanSaoLuu = "STU_Portal_PreDKHP_20261120_0730.bak", LoaiSaoLuu = "Snapshot trước mở cổng ĐKHP", ThoiGian = "20/11/2026 07:30:00", DungLuong = "4.7 GB", NguoiThucHien = "IT_ADMIN" }
        });

        WriteAudit("IT_ADMIN", "TP_HAINQ", "Nghiệm thu chuyển đổi dữ liệu đầu kỳ", "SINH_VIEN / KQHT", "Hệ thống cũ", "Khớp 100% CPA lịch sử", "Đã hoàn tất đối chiếu 6 bước trước vận hành chính thức.");
        EvaluateGraduationRowsInternal(2027, "DOT_TN_2027_01");
    }

    private void SyncPendingProvisions()
    {
        _pendingProvisions.Clear();
        foreach (var sv in _students.Where(s => s.TrangThaiTaiKhoan != "Đang hoạt động"))
        {
            _pendingProvisions.Add(new PendingAccountProvisionDto
            {
                MaTaiKhoan = sv.MaSV, HoTen = sv.HoTen, EmailTruong = sv.EmailTruong,
                DoiTuong = "Sinh viên", DonViLop = sv.MaLopHC,
                NguonYeuCau = sv.TrangThaiTaiKhoan == "Chờ IT cấp TK" ? "Yêu cầu từ Phòng Đào tạo" : "Hồ sơ mới chưa kích hoạt",
                TrangThai = sv.TrangThaiTaiKhoan
            });
        }
        foreach (var gv in _lecturers.Where(g => g.TrangThaiTaiKhoan != "Đang hoạt động"))
        {
            _pendingProvisions.Add(new PendingAccountProvisionDto
            {
                MaTaiKhoan = gv.MaGV, HoTen = gv.HoTen, EmailTruong = gv.EmailTruong,
                DoiTuong = "Giảng viên", DonViLop = "Khoa " + gv.MaKhoa,
                NguonYeuCau = gv.TrangThaiTaiKhoan == "Chờ IT cấp TK" ? "Yêu cầu từ Phòng Đào tạo" : "Hồ sơ mới chưa kích hoạt",
                TrangThai = gv.TrangThaiTaiKhoan
            });
        }
    }

    private void EvaluateGraduationRowsInternal(int namXetTN, string maDot)
    {
        _gradEvals.Clear();
        int idx = 1;
        foreach (var sv in _students)
        {
            var ctk = _curricula.FirstOrDefault(c => c.MaCTK == sv.MaCTK) ?? _curricula.First();
            bool dk1 = sv.TinChiTichLuy >= ctk.TongTinChiChuan;
            bool dk2 = sv.CpaToanKhoa >= ctk.CPA_ToiThieuTN && sv.TrangThaiHocVu != "Cảnh báo học vụ";
            bool dk3 = sv.TongNgayCTXH >= ctk.SoNgayCTXH_ToiThieu;
            bool certVerified = _pendingCerts.Any(c => c.MaSV == sv.MaSV && c.TrangThaiCC == "Hợp lệ");
            bool dk4 = sv.MaSV == "DH52200912" || sv.MaSV == "DH52500412" || certVerified;

            var reasons = new List<string>();
            if (!dk1) reasons.Add($"Thiếu {ctk.TongTinChiChuan - sv.TinChiTichLuy} tín chỉ");
            if (!dk2) reasons.Add($"CPA {sv.CpaToanKhoa:F2} < {ctk.CPA_ToiThieuTN:F2}");
            if (!dk3) reasons.Add($"CTXH {sv.TongNgayCTXH:F1} < {ctk.SoNgayCTXH_ToiThieu:F1} ngày");
            if (!dk4) reasons.Add("Thiếu / Chờ duyệt chứng chỉ chuẩn đầu ra khóa " + ctk.NienKhoaApDung);

            string xepLoai = reasons.Count > 0 ? "—" :
                sv.CpaToanKhoa >= 3.60m ? "Xuất sắc" :
                sv.CpaToanKhoa >= 3.20m ? "Giỏi" :
                sv.CpaToanKhoa >= 2.50m ? "Khá" : "Trung bình";

            var snap = JsonSerializer.Serialize(new
            {
                maCTK = ctk.MaCTK, nienKhoa = ctk.NienKhoaApDung,
                tongTC = ctk.TongTinChiChuan, cpaMin = ctk.CPA_ToiThieuTN, ctxhMin = ctk.SoNgayCTXH_ToiThieu
            });

            _gradEvals.Add(new GraduationEvalRowDto
            {
                MaHoSoTN = 8000 + idx++, NamXetTN = namXetTN, MaDotXetTN = maDot,
                MaSV = sv.MaSV, HoTenSV = sv.HoTen, MaCTK = ctk.MaCTK, NienKhoa = ctk.NienKhoaApDung,
                DK1_TinChi = dk1, DK1_Text = $"{sv.TinChiTichLuy}/{ctk.TongTinChiChuan} TC",
                DK2_MonVaCPA = dk2, DK2_Text = $"CPA {sv.CpaToanKhoa:F2} (≥ {ctk.CPA_ToiThieuTN:F2})",
                DK3_CTXH = dk3, DK3_Text = $"{sv.TongNgayCTXH:F1} (≥ {ctk.SoNgayCTXH_ToiThieu:F1} ngày)",
                DK4_ChungChi = dk4, DK4_Text = dk4 ? "Đủ chuẩn khóa" : "Chờ hậu kiểm",
                KetLuan = reasons.Count == 0 ? "Đủ 4 điều kiện" : "Chưa đủ điều kiện",
                XepLoaiTN = xepLoai,
                SoHieuVanBang = sv.TrangThaiHocVu == "Đã tốt nghiệp" ? $"VB-{namXetTN}-{sv.MaSV[^5..]}" : null,
                LyDoChuaDat = string.Join("; ", reasons),
                NguongApDungJSON = snap,
                TrangThaiHoSo = sv.TrangThaiHocVu == "Đã tốt nghiệp" ? "Đã tốt nghiệp" : (reasons.Count == 0 ? "Đủ ĐK – Trình TP.ĐT" : "Chưa đủ ĐK")
            });
        }
    }

    // ==================== AUTH & OTP ====================
    public Task<ApiEnvelope<AdminLoginResponse>> LoginAsync(AdminLoginRequest request, string clientIp)
    {
        lock (_lock)
        {
            var keyIp = string.IsNullOrWhiteSpace(clientIp) ? "127.0.0.1" : clientIp;
            if (_ipRateLimit.TryGetValue(keyIp, out var rl) && rl.BlockedUntil.HasValue && DateTimeOffset.UtcNow < rl.BlockedUntil.Value)
            {
                var secs = (int)Math.Ceiling((rl.BlockedUntil.Value - DateTimeOffset.UtcNow).TotalSeconds);
                return Task.FromResult(ApiEnvelope<AdminLoginResponse>.Fail(429, "ERR-AUTH-003", $"Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau {secs} giây."));
            }

            var uname = (request.Username ?? "").Trim().ToUpperInvariant();
            if (!_accounts.TryGetValue(uname, out var found) || found.Password != request.Password)
            {
                var fails = rl.Fails + 1;
                if (fails >= 10)
                {
                    _ipRateLimit[keyIp] = (0, DateTimeOffset.UtcNow.AddSeconds(60));
                    return Task.FromResult(ApiEnvelope<AdminLoginResponse>.Fail(429, "ERR-AUTH-003", "Vượt quá 10 lần đăng nhập sai trong 1 phút. Vui lòng thử lại sau 60 giây."));
                }
                _ipRateLimit[keyIp] = (fails, null);
                return Task.FromResult(ApiEnvelope<AdminLoginResponse>.Fail(401, "ERR-AUTH-001", "Tên đăng nhập hoặc mật khẩu không chính xác."));
            }

            var staff = _staffs.FirstOrDefault(s => s.MaCBNV.Equals(uname, StringComparison.OrdinalIgnoreCase));
            if (staff != null && staff.TrangThaiTK != "Đang hoạt động")
                return Task.FromResult(ApiEnvelope<AdminLoginResponse>.Fail(403, "ERR-AUTH-002", "Tài khoản đã bị vô hiệu hóa. Vui lòng liên hệ Phòng IT."));

            _ipRateLimit[keyIp] = (0, null);
            return Task.FromResult(ApiEnvelope<AdminLoginResponse>.Ok(new AdminLoginResponse
            {
                AccessToken = "jwt." + Convert.ToBase64String(System.Text.Encoding.UTF8.GetBytes($"{uname}:{DateTimeOffset.UtcNow.ToUnixTimeSeconds()}")),
                MaTaiKhoan = found.Profile.MaTaiKhoan, HoTen = found.Profile.HoTen,
                EmailTruong = found.Profile.EmailTruong, PhongBan = found.Profile.PhongBan,
                MaKhoa = found.Profile.MaKhoa, Roles = found.Profile.Roles.ToList(), Permissions = found.Profile.Permissions.ToList()
            }, "Đăng nhập thành công."));
        }
    }

    public Task<ApiEnvelope<object>> ChangePasswordAsync(string actor, ChangePasswordRequest request)
    {
        lock (_lock)
        {
            if (!_accounts.TryGetValue(actor, out var found) || found.Password != request.CurrentPassword)
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-VAL-001", "Mật khẩu hiện tại không chính xác."));
            if (request.NewPassword != request.ConfirmPassword)
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-VAL-001", "Xác nhận mật khẩu mới không trùng khớp."));
            if (request.NewPassword.Length < 8 || !Regex.IsMatch(request.NewPassword, @"[A-Z]") || !Regex.IsMatch(request.NewPassword, @"[a-z]") || !Regex.IsMatch(request.NewPassword, @"[0-9]") || request.NewPassword == request.CurrentPassword)
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-VAL-001", "Mật khẩu mới phải từ 8–64 ký tự, gồm chữ hoa, chữ thường, chữ số và khác mật khẩu cũ."));
            _accounts[actor] = (request.NewPassword, found.Profile);
            WriteAudit(actor, null, "Đổi mật khẩu cá nhân", "TAI_KHOAN", "***", "***", "Người dùng tự đổi mật khẩu.");
            return Task.FromResult(ApiEnvelope<object>.Ok(null, "Đổi mật khẩu thành công."));
        }
    }

    public Task<ApiEnvelope<string>> SendForgotPasswordOtpAsync(ForgotPasswordOtpRequest request, string clientIp)
    {
        lock (_lock)
        {
            var codeUser = (request.MaTaiKhoan ?? "").Trim().ToUpperInvariant();
            var email = (request.EmailTruong ?? "").Trim().ToLowerInvariant();
            if (!email.EndsWith("@stu.edu.vn", StringComparison.OrdinalIgnoreCase))
                return Task.FromResult(ApiEnvelope<string>.Fail(400, "ERR-VAL-001", "Vui lòng nhập đúng Email trường định dạng @stu.edu.vn."));
            if (!_accounts.TryGetValue(codeUser, out var acc) || !acc.Profile.EmailTruong.Equals(email, StringComparison.OrdinalIgnoreCase))
                return Task.FromResult(ApiEnvelope<string>.Fail(400, "ERR-VAL-001", "Mã tài khoản và Email trường không trùng khớp trong hệ thống."));
            var staff = _staffs.FirstOrDefault(s => s.MaCBNV.Equals(codeUser, StringComparison.OrdinalIgnoreCase));
            if (staff != null && staff.TrangThaiTK != "Đang hoạt động")
                return Task.FromResult(ApiEnvelope<string>.Fail(403, "ERR-AUTH-002", "Tài khoản đã bị vô hiệu hóa. Vui lòng liên hệ Phòng IT."));

            if (_otpStore.TryGetValue(codeUser, out var prev) && (DateTimeOffset.UtcNow - prev.LastSentAt).TotalSeconds < 60)
                return Task.FromResult(ApiEnvelope<string>.Fail(429, "ERR-AUTH-005", "Vượt giới hạn gửi mã OTP. Vui lòng chờ đủ 60 giây trước khi yêu cầu cấp mã mới."));

            var otp = Random.Shared.Next(100000, 999999).ToString();
            _otpStore[codeUser] = (otp, DateTimeOffset.UtcNow.AddMinutes(10), DateTimeOffset.UtcNow, 0);
            WriteAudit(codeUser, null, "Yêu cầu mã OTP khôi phục MK", "TAI_KHOAN", "-", $"OTP gửi tới {email} (hạn 10 phút)", "Khôi phục mật khẩu qua Email trường.");
            return Task.FromResult(ApiEnvelope<string>.Ok(otp, $"Đã gửi mã OTP 6 chữ số tới {email} (hiệu lực 10 phút). [Mã mô phỏng: {otp}]"));
        }
    }

    public Task<ApiEnvelope<object>> ResetPasswordWithOtpAsync(ForgotPasswordResetRequest request)
    {
        lock (_lock)
        {
            var codeUser = (request.MaTaiKhoan ?? "").Trim().ToUpperInvariant();
            if (!_accounts.TryGetValue(codeUser, out var acc))
                return Task.FromResult(ApiEnvelope<object>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy tài khoản."));
            if (!_otpStore.TryGetValue(codeUser, out var otpRec) || DateTimeOffset.UtcNow > otpRec.ExpiresAt)
            {
                _otpStore.Remove(codeUser);
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-AUTH-004", "Mã OTP không hợp lệ hoặc đã hết hạn 10 phút. Vui lòng yêu cầu cấp mã mới."));
            }
            if ((request.OtpCode ?? "").Trim() != otpRec.Code)
            {
                int wrong = otpRec.WrongCount + 1;
                if (wrong >= 5)
                {
                    _otpStore.Remove(codeUser);
                    return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-AUTH-004", "Bạn đã nhập sai OTP 5 lần. Mã OTP đã bị vô hiệu hóa, vui lòng yêu cầu mã mới."));
                }
                _otpStore[codeUser] = (otpRec.Code, otpRec.ExpiresAt, otpRec.LastSentAt, wrong);
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-AUTH-004", $"Mã OTP không chính xác (còn {5 - wrong} lần thử)."));
            }
            if (request.NewPassword != request.ConfirmPassword)
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-VAL-001", "Xác nhận mật khẩu mới không trùng khớp."));
            if (request.NewPassword.Length < 8 || !Regex.IsMatch(request.NewPassword, @"[A-Z]") || !Regex.IsMatch(request.NewPassword, @"[a-z]") || !Regex.IsMatch(request.NewPassword, @"[0-9]"))
                return Task.FromResult(ApiEnvelope<object>.Fail(400, "ERR-VAL-001", "Mật khẩu mới phải từ 8–64 ký tự, gồm chữ hoa, chữ thường và chữ số."));

            _accounts[codeUser] = (request.NewPassword, acc.Profile);
            _otpStore.Remove(codeUser);
            WriteAudit(codeUser, null, "Đặt lại mật khẩu bằng OTP", "TAI_KHOAN", "***", "***", "Xác thực OTP thành công.");
            return Task.FromResult(ApiEnvelope<object>.Ok(null, "Khôi phục mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới."));
        }
    }

    // ==================== DASHBOARD BI ====================
    public Task<ApiEnvelope<DashboardBiViewModel>> GetDashboardBiAsync(string semester, string faculty, string cohort, string actor, IEnumerable<string> roles)
    {
        lock (_lock)
        {
            SyncPendingProvisions();
            var roleList = roles.ToList();
            bool isBgh = roleList.Contains("ROLE_BANGIAMHIEU");
            bool isPdt = roleList.Contains("ROLE_DAOTAO_CV") || roleList.Contains("ROLE_DAOTAO_TRUONG");
            bool isKt = roleList.Contains("ROLE_KETOAN");
            bool isCtsv = roleList.Contains("ROLE_CTSV");

            double scale = faculty == "CNTT" ? 0.34 : faculty == "QTKD" ? 0.28 : faculty == "DDT" ? 0.18 : 1.0;
            if (!string.IsNullOrWhiteSpace(cohort) && cohort != "ALL") scale *= 0.25;

            return Task.FromResult(ApiEnvelope<DashboardBiViewModel>.Ok(new DashboardBiViewModel
            {
                SelectedSemester = string.IsNullOrWhiteSpace(semester) ? "HK1_2627" : semester,
                SelectedFaculty = string.IsNullOrWhiteSpace(faculty) ? "ALL" : faculty,
                SelectedCohort = string.IsNullOrWhiteSpace(cohort) ? "ALL" : cohort,
                ShowAcademicBlock = isBgh || isPdt,
                ShowFinanceBlock = isBgh || isKt,
                ShowCtsvBlock = isBgh || isCtsv,
                Semesters = _semesters.ToList(),
                Faculties = _faculties.ToList(),
                TotalActiveStudents = (int)Math.Round(18420 * scale),
                TotalLecturers = (int)Math.Round(680 * (faculty == "ALL" || string.IsNullOrWhiteSpace(faculty) ? 1.0 : scale)),
                TotalOpenSections = (int)Math.Round(1045 * scale),
                ConfirmedRevenueBillion = Math.Round(164.8m * (decimal)scale, 1),
                CollectionPercent = 87.4m,
                FeeLockedStudents = Math.Max(1, (int)Math.Round(312 * scale)),
                Overdue24hTransactions = _vietQrQueue.Count(x => x.TrangThai == "Chờ đối soát" && x.CoQuaHan24h),
                PendingTransactions = _vietQrQueue.Count(x => x.TrangThai == "Chờ đối soát"),
                PendingApprovalsTpdt = _approvals.Count(a => a.TrangThai == "Chờ Trưởng P.ĐT duyệt"),
                PendingDecisionsBgh = _approvals.Count(a => a.TrangThai == "Chờ Ban Giám hiệu phê duyệt"),
                PendingAccountProvisions = _pendingProvisions.Count,
                BhytApprovedCount = (int)Math.Round(4210 * scale),
                PolicyExemptionCount = Math.Max(_policyExemptions.Count, (int)Math.Round(386 * scale)),
                BghPendingDecisions = _approvals.Where(a => a.TrangThai == "Chờ Ban Giám hiệu phê duyệt").ToList(),
                RecentAudits = _auditLogs.Take(6).ToList()
            }));
        }
    }

    // ==================== NOTIFICATIONS ====================
    public Task<ApiEnvelope<List<NotificationItemDto>>> GetNotificationsAsync(string? maKhoaFilter)
    {
        lock (_lock)
        {
            var q = _notifications.AsEnumerable();
            if (!string.IsNullOrWhiteSpace(maKhoaFilter))
                q = q.Where(n => n.CapThongBao == "Cấp Trường" || n.MaKhoa == maKhoaFilter);
            return Task.FromResult(ApiEnvelope<List<NotificationItemDto>>.Ok(q.OrderByDescending(x => x.CoGhimTin).ThenByDescending(x => x.MaThongBao).ToList()));
        }
    }

    public Task<ApiEnvelope<NotificationItemDto>> CreateNotificationAsync(string actor, string capThongBao, string? maKhoa, string tieuDe, bool coGhimTin, string fileName, long fileSize, byte[] headerBytes)
    {
        lock (_lock)
        {
            if (fileSize > 10 * 1024 * 1024)
                return Task.FromResult(ApiEnvelope<NotificationItemDto>.Fail(400, "ERR-FILE-002", "Dung lượng tệp PDF vượt quá giới hạn tối đa 10MB."));
            if (headerBytes.Length >= 5 && !(headerBytes[0] == 0x25 && headerBytes[1] == 0x50 && headerBytes[2] == 0x44 && headerBytes[3] == 0x46 && headerBytes[4] == 0x2D))
                return Task.FromResult(ApiEnvelope<NotificationItemDto>.Fail(400, "ERR-FILE-001", "Tệp tải lên không đúng định dạng PDF hợp lệ (sai Magic Bytes %PDF-)."));

            var item = new NotificationItemDto
            {
                MaThongBao = ++_nextNotiId, TieuDe = tieuDe.Trim(), CapThongBao = capThongBao,
                MaKhoa = capThongBao == "Cấp Khoa" ? maKhoa : null, NguoiDang = actor,
                FilePdfName = fileName, FileSizeText = fileSize > 0 ? $"{Math.Max(0.1, fileSize / 1048576.0):F1} MB" : "1.0 MB",
                CoGhimTin = coGhimTin, TrangThai = "Hiển thị", NgayDang = NowVn()
            };
            _notifications.Insert(0, item);
            WriteAudit(actor, null, "Đăng thông báo PDF", "THONG_BAO", "-", $"{item.CapThongBao}: {item.TieuDe}", "Đăng thông báo mới.");
            return Task.FromResult(ApiEnvelope<NotificationItemDto>.Ok(item, "Đã đăng thông báo PDF thành công.", 201));
        }
    }

    public Task<ApiEnvelope<NotificationItemDto>> UpdateNotificationAsync(string actor, int maThongBao, string tieuDe, bool coGhimTin, string? fileName, long fileSize, byte[]? headerBytes)
    {
        lock (_lock)
        {
            var item = _notifications.FirstOrDefault(n => n.MaThongBao == maThongBao);
            if (item == null) return Task.FromResult(ApiEnvelope<NotificationItemDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy thông báo."));
            if (headerBytes != null && headerBytes.Length >= 5 && !(headerBytes[0] == 0x25 && headerBytes[1] == 0x50 && headerBytes[2] == 0x44 && headerBytes[3] == 0x46 && headerBytes[4] == 0x2D))
                return Task.FromResult(ApiEnvelope<NotificationItemDto>.Fail(400, "ERR-FILE-001", "Tệp PDF thay thế không hợp lệ (sai chữ ký %PDF-)."));
            if (fileSize > 10 * 1024 * 1024)
                return Task.FromResult(ApiEnvelope<NotificationItemDto>.Fail(400, "ERR-FILE-002", "Dung lượng tệp PDF vượt quá 10MB."));

            var old = item.TieuDe;
            item.TieuDe = tieuDe.Trim();
            item.CoGhimTin = coGhimTin;
            if (!string.IsNullOrWhiteSpace(fileName))
            {
                item.FilePdfName = fileName;
                item.FileSizeText = $"{Math.Max(0.1, fileSize / 1048576.0):F1} MB";
            }
            WriteAudit(actor, null, "Cập nhật thông báo PDF", "THONG_BAO", old, item.TieuDe, "Chỉnh sửa thông báo.");
            return Task.FromResult(ApiEnvelope<NotificationItemDto>.Ok(item, "Đã cập nhật thông báo thành công."));
        }
    }

    public Task<ApiEnvelope<NotificationItemDto>> ToggleNotificationStatusAsync(string actor, int maThongBao)
    {
        lock (_lock)
        {
            var item = _notifications.FirstOrDefault(n => n.MaThongBao == maThongBao);
            if (item == null) return Task.FromResult(ApiEnvelope<NotificationItemDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy thông báo."));
            var old = item.TrangThai;
            item.TrangThai = item.TrangThai == "Hiển thị" ? "Đã ẩn" : "Hiển thị";
            WriteAudit(actor, null, "Ẩn/Hiện thông báo", "THONG_BAO", old, item.TrangThai, "Cập nhật hiển thị thông báo (xóa mềm BR-22).");
            return Task.FromResult(ApiEnvelope<NotificationItemDto>.Ok(item, $"Đã chuyển thông báo sang trạng thái \"{item.TrangThai}\"."));
        }
    }

    // ==================== STUDENTS ====================
    public Task<ApiEnvelope<List<StudentRecordDto>>> GetStudentsAsync(string? keyword, string? trangThai)
    {
        lock (_lock)
        {
            var q = _students.AsEnumerable();
            if (!string.IsNullOrWhiteSpace(keyword))
            {
                var kw = keyword.Trim();
                q = q.Where(s => s.MaSV.Contains(kw, StringComparison.OrdinalIgnoreCase) || s.HoTen.Contains(kw, StringComparison.OrdinalIgnoreCase) || s.SoCCCD.Contains(kw));
            }
            if (!string.IsNullOrWhiteSpace(trangThai) && trangThai != "ALL")
                q = q.Where(s => s.TrangThaiHocVu == trangThai);
            return Task.FromResult(ApiEnvelope<List<StudentRecordDto>>.Ok(q.ToList()));
        }
    }

    private (bool Valid, string Code, string Error) ValidateStudentInsert(CreateStudentRequest req)
    {
        var ma = (req.MaSV ?? "").Trim().ToUpperInvariant();
        if (!Regex.IsMatch(ma, @"^(DH|CD|LT)[0-9]{8}$"))
            return (false, "ERR-VAL-002", $"Mã sinh viên \"{ma}\" không đúng cấu trúc quy định (2 ký tự bậc/hệ + 1 số khoa + 2 số niên khóa + 5 số thứ tự).");
        var lopMatch = Regex.Match((req.MaLopHC ?? "").Trim().ToUpperInvariant(), @"^D([0-9]{2})_");
        if (lopMatch.Success)
        {
            var expected = "DH5" + lopMatch.Groups[1].Value;
            if (!ma.StartsWith(expected, StringComparison.Ordinal))
                return (false, "ERR-VAL-002", $"Mã sinh viên \"{ma}\" không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp {req.MaLopHC} (phải bắt đầu bằng {expected}).");
        }
        var cccd = (req.SoCCCD ?? "").Trim();
        if (!Regex.IsMatch(cccd, @"^[0-9]{12}$"))
            return (false, "ERR-VAL-001", "Số CCCD phải gồm đúng 12 chữ số.");
        if (_students.Any(s => s.MaSV.Equals(ma, StringComparison.OrdinalIgnoreCase)))
            return (false, "ERR-DATA-001", $"Mã sinh viên {ma} đã tồn tại.");
        if (_students.Any(s => s.SoCCCD == cccd))
            return (false, "ERR-DATA-001", $"Số CCCD {cccd} đã tồn tại trong hệ thống.");
        return (true, "OK", "");
    }

    public Task<ApiEnvelope<StudentRecordDto>> CreateStudentAsync(string actor, CreateStudentRequest request)
    {
        lock (_lock)
        {
            var (ok, code, err) = ValidateStudentInsert(request);
            if (!ok) return Task.FromResult(ApiEnvelope<StudentRecordDto>.Fail(422, code, err));

            var nk = request.MaLopHC.Length >= 3 ? request.MaLopHC[..3].ToUpperInvariant() : "D26";
            var sv = new StudentRecordDto
            {
                MaSV = request.MaSV.Trim().ToUpperInvariant(), HoTen = request.HoTen.Trim(),
                EmailTruong = request.EmailTruong.Trim().ToLowerInvariant(), NgaySinh = request.NgaySinh,
                GioiTinh = string.IsNullOrWhiteSpace(request.GioiTinh) ? "Nam" : request.GioiTinh,
                SoDienThoai = request.SoDienThoai ?? "", NoiSinh = request.NoiSinh ?? "TP. Hồ Chí Minh",
                DiaChiThuongTru = request.DiaChiThuongTru ?? "",
                SoCCCD = request.SoCCCD.Trim(), MaLopHC = request.MaLopHC.Trim().ToUpperInvariant(),
                MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = nk, MaCTK = "CTK_CNTT_K23",
                TrangThaiHocVu = "Đang học", TrangThaiTaiKhoan = "Chưa cấp TK"
            };
            _students.Insert(0, sv);
            SyncPendingProvisions();
            WriteAudit(actor, null, "Thêm hồ sơ Sinh viên mới", "SINH_VIEN", "-", sv.MaSV, "Khởi tạo hồ sơ sinh viên (chờ Trung tâm CNTT cấp tài khoản).");
            return Task.FromResult(ApiEnvelope<StudentRecordDto>.Ok(sv, $"Đã thêm hồ sơ sinh viên {sv.MaSV}. Vui lòng gửi yêu cầu sang Trung tâm CNTT để kích hoạt tài khoản.", 201));
        }
    }

    public Task<ApiEnvelope<StudentRecordDto>> UpdateStudentAsync(string actor, UpdateStudentRequest request)
    {
        lock (_lock)
        {
            var sv = _students.FirstOrDefault(s => s.MaSV.Equals(request.MaSV, StringComparison.OrdinalIgnoreCase));
            if (sv == null) return Task.FromResult(ApiEnvelope<StudentRecordDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy hồ sơ sinh viên."));
            if (sv.TrangThaiHocVu == "Đã tốt nghiệp")
                return Task.FromResult(ApiEnvelope<StudentRecordDto>.Fail(409, "ERR-GRAD-002", "Hồ sơ sinh viên đã tốt nghiệp và được đóng băng vĩnh viễn, không thể chỉnh sửa."));

            var oldInfo = $"{sv.HoTen} / {sv.MaLopHC}";
            sv.HoTen = request.HoTen.Trim();
            sv.NgaySinh = request.NgaySinh.Trim();
            sv.GioiTinh = request.GioiTinh;
            sv.SoDienThoai = request.SoDienThoai ?? "";
            sv.NoiSinh = request.NoiSinh ?? "";
            sv.DiaChiThuongTru = request.DiaChiThuongTru ?? "";
            // Miễn trừ VAL-17 khi UPDATE MaLopHC để giữ nguyên MaSV gốc khi bảo lưu/chuyển ngành
            sv.MaLopHC = request.MaLopHC.Trim().ToUpperInvariant();
            WriteAudit(actor, null, "Cập nhật hồ sơ Sinh viên", "SINH_VIEN", oldInfo, $"{sv.HoTen} / {sv.MaLopHC}", "Cập nhật thông tin lý lịch / chuyển lớp (giữ nguyên MSSV gốc).");
            return Task.FromResult(ApiEnvelope<StudentRecordDto>.Ok(sv, $"Đã cập nhật hồ sơ sinh viên {sv.MaSV} (Lớp: {sv.MaLopHC})."));
        }
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStudentsPartialCommitAsync(string actor, string fileName, List<CreateStudentRequest> rows)
    {
        lock (_lock)
        {
            var result = new ImportPartialResultDto { FileName = fileName, TotalRows = rows.Count };
            for (int i = 0; i < rows.Count; i++)
            {
                var r = rows[i];
                var (ok, code, err) = ValidateStudentInsert(r);
                if (!ok)
                {
                    result.ErrorRows++;
                    result.Errors.Add(new ImportErrorRowDto { RowNumber = i + 2, MaSV = r.MaSV, MaLopHC = r.MaLopHC, ErrorCode = code, Reason = err });
                }
                else
                {
                    result.SuccessRows++;
                    _students.Insert(0, new StudentRecordDto
                    {
                        MaSV = r.MaSV.Trim().ToUpperInvariant(), HoTen = r.HoTen.Trim(),
                        EmailTruong = r.EmailTruong.Trim().ToLowerInvariant(), NgaySinh = r.NgaySinh,
                        SoCCCD = r.SoCCCD.Trim(), MaLopHC = r.MaLopHC.Trim().ToUpperInvariant(),
                        MaNganh = "CNTT", MaKhoa = "CNTT", NienKhoa = "D26", MaCTK = "CTK_CNTT_K23",
                        TrangThaiHocVu = "Đang học", TrangThaiTaiKhoan = "Chưa cấp TK"
                    });
                }
            }
            SyncPendingProvisions();
            WriteAudit(actor, null, "Import Excel (.xlsx) Sinh viên", "SINH_VIEN", "-", $"Thành công: {result.SuccessRows}, Lỗi: {result.ErrorRows}", fileName);
            return Task.FromResult(ApiEnvelope<ImportPartialResultDto>.Ok(result, $"Đã nạp thành công {result.SuccessRows}/{result.TotalRows} sinh viên hợp lệ; phát hiện {result.ErrorRows} dòng lỗi."));
        }
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> RequestStudentStatusChangeAsync(string actor, string maSV, string newStatus, string soQuyetDinh, string lyDo, string? minhChungFile)
    {
        lock (_lock)
        {
            var sv = _students.FirstOrDefault(s => s.MaSV.Equals(maSV, StringComparison.OrdinalIgnoreCase));
            if (sv == null) return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy sinh viên."));
            if (sv.TrangThaiHocVu == "Đã tốt nghiệp")
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(409, "ERR-GRAD-002", "Hồ sơ sinh viên đã tốt nghiệp (đóng băng vĩnh viễn)."));
            if (string.IsNullOrWhiteSpace(soQuyetDinh) || string.IsNullOrWhiteSpace(lyDo))
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(400, "ERR-VAL-001", "Vui lòng nhập đầy đủ Số quyết định và Lý do điều chỉnh trạng thái học vụ."));

            var req = new ApprovalRequestDto
            {
                MaToTrinh = ++_nextApprovalId, LoaiToTrinh = "Điều chỉnh trạng thái SV",
                TieuDe = $"Đề nghị điều chỉnh trạng thái học vụ sinh viên {sv.MaSV}",
                DoiTuong = $"{sv.MaSV} – {sv.HoTen}", ChiTietCu = sv.TrangThaiHocVu, ChiTietDeXuat = newStatus,
                SoQuyetDinh = soQuyetDinh.Trim(), LyDo = lyDo.Trim(), NguoiLap = actor,
                MinhChungFiles = string.IsNullOrWhiteSpace(minhChungFile) ? new() : new() { minhChungFile },
                TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
            };
            _approvals.Insert(0, req);
            WriteAudit(actor, null, "Lập đề nghị đổi trạng thái SV", "TO_TRINH_PHE_DUYET", sv.TrangThaiHocVu, $"Đề xuất: {newStatus} ({soQuyetDinh})", lyDo);
            return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(req, $"Đã gửi tờ trình #{req.MaToTrinh} tới Trưởng Phòng Đào tạo phê duyệt.", 201));
        }
    }

    public Task<ApiEnvelope<int>> SendAccountProvisionRequestAsync(string actor, string doiTuong, string? ghiChu)
    {
        lock (_lock)
        {
            int count = 0;
            if (doiTuong == "SINH_VIEN" || doiTuong == "ALL")
            {
                foreach (var sv in _students.Where(s => s.TrangThaiTaiKhoan == "Chưa cấp TK")) { sv.TrangThaiTaiKhoan = "Chờ IT cấp TK"; count++; }
            }
            if (doiTuong == "GIANG_VIEN" || doiTuong == "ALL")
            {
                foreach (var gv in _lecturers.Where(g => g.TrangThaiTaiKhoan == "Chưa cấp TK")) { gv.TrangThaiTaiKhoan = "Chờ IT cấp TK"; count++; }
            }
            if (count == 0)
                return Task.FromResult(ApiEnvelope<int>.Fail(400, "ERR-VAL-001", "Hiện không có hồ sơ mới nào chưa gửi yêu cầu cấp tài khoản."));

            SyncPendingProvisions();
            WriteAudit(actor, null, "Gửi yêu cầu cấp tài khoản sang IT", "TO_TRINH_PHE_DUYET", "Chưa cấp TK", $"{count} hồ sơ Chờ IT cấp TK", string.IsNullOrWhiteSpace(ghiChu) ? "Yêu cầu kích hoạt tài khoản mới." : ghiChu);
            return Task.FromResult(ApiEnvelope<int>.Ok(count, $"Đã gửi yêu cầu cấp tài khoản cho {count} hồ sơ mới sang Trung tâm CNTT."));
        }
    }

    // ==================== MASTER DATA ====================
    public Task<ApiEnvelope<MasterDataViewModel>> GetMasterDataAsync(string? maKhoaFilter)
    {
        lock (_lock)
        {
            return Task.FromResult(ApiEnvelope<MasterDataViewModel>.Ok(new MasterDataViewModel
            {
                Lecturers = string.IsNullOrWhiteSpace(maKhoaFilter) ? _lecturers.ToList() : _lecturers.Where(g => g.MaKhoa == maKhoaFilter).ToList(),
                Faculties = _faculties.ToList(),
                Majors = _majors.ToList(),
                AdminClasses = _adminClasses.ToList(),
                Rooms = _rooms.ToList(),
                Holidays = _holidays.ToList(),
                Courses = string.IsNullOrWhiteSpace(maKhoaFilter) ? _courses.ToList() : _courses.Where(c => c.MaKhoa == maKhoaFilter).ToList(),
                Semesters = _semesters.ToList()
            }));
        }
    }

    public Task<ApiEnvelope<LecturerRecordDto>> CreateLecturerAsync(string actor, string maGV, string hoTen, string email, string maKhoa, string hocVi)
    {
        lock (_lock)
        {
            var code = maGV.Trim().ToUpperInvariant();
            if (_lecturers.Any(g => g.MaGV == code || g.EmailTruong.Equals(email.Trim(), StringComparison.OrdinalIgnoreCase)))
                return Task.FromResult(ApiEnvelope<LecturerRecordDto>.Fail(409, "ERR-DATA-001", "Mã giảng viên hoặc Email trường đã tồn tại."));
            var gv = new LecturerRecordDto
            {
                MaGV = code, HoTen = hoTen.Trim(), EmailTruong = email.Trim().ToLowerInvariant(),
                MaKhoa = maKhoa, HocVi = hocVi, TrangThaiGV = "Đang giảng dạy", TrangThaiTaiKhoan = "Chưa cấp TK"
            };
            _lecturers.Insert(0, gv);
            SyncPendingProvisions();
            WriteAudit(actor, null, "Đồng bộ giảng viên mới", "GIANG_VIEN", "-", $"{gv.MaGV} – {gv.HoTen}", "Nạp danh mục từ Phòng Nhân sự.");
            return Task.FromResult(ApiEnvelope<LecturerRecordDto>.Ok(gv, $"Đã thêm giảng viên {gv.HoTen} ({gv.MaGV}).", 201));
        }
    }

    public Task<ApiEnvelope<LecturerRecordDto>> UpdateLecturerAsync(string actor, LecturerRecordDto dto)
    {
        lock (_lock)
        {
            var gv = _lecturers.FirstOrDefault(g => g.MaGV == dto.MaGV);
            if (gv == null) return Task.FromResult(ApiEnvelope<LecturerRecordDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy giảng viên."));
            gv.HoTen = dto.HoTen.Trim();
            gv.MaKhoa = dto.MaKhoa;
            gv.HocVi = dto.HocVi;
            WriteAudit(actor, null, "Cập nhật thông tin Giảng viên", "GIANG_VIEN", gv.MaGV, $"{gv.HoTen} ({gv.HocVi})", "Cập nhật danh mục GV.");
            return Task.FromResult(ApiEnvelope<LecturerRecordDto>.Ok(gv, $"Đã cập nhật thông tin giảng viên {gv.MaGV}."));
        }
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportLecturersPartialCommitAsync(string actor, string fileName, List<LecturerRecordDto> rows)
    {
        lock (_lock)
        {
            var res = new ImportPartialResultDto { FileName = fileName, TotalRows = rows.Count };
            for (int i = 0; i < rows.Count; i++)
            {
                var r = rows[i];
                var code = (r.MaGV ?? "").Trim().ToUpperInvariant();
                if (string.IsNullOrWhiteSpace(code) || string.IsNullOrWhiteSpace(r.HoTen) || !r.EmailTruong.EndsWith("@stu.edu.vn", StringComparison.OrdinalIgnoreCase))
                {
                    res.ErrorRows++;
                    res.Errors.Add(new ImportErrorRowDto { RowNumber = i + 2, MaSV = code, MaLopHC = r.MaKhoa, ErrorCode = "ERR-VAL-001", Reason = "Thiếu Mã GV / Họ tên hoặc Email không đúng định dạng @stu.edu.vn." });
                    continue;
                }
                if (!_faculties.Any(f => f.MaKhoa.Equals(r.MaKhoa, StringComparison.OrdinalIgnoreCase)))
                {
                    res.ErrorRows++;
                    res.Errors.Add(new ImportErrorRowDto { RowNumber = i + 2, MaSV = code, MaLopHC = r.MaKhoa, ErrorCode = "ERR-VAL-001", Reason = $"Mã Khoa \"{r.MaKhoa}\" không tồn tại trong danh mục Khoa." });
                    continue;
                }
                var existing = _lecturers.FirstOrDefault(g => g.MaGV == code);
                if (existing != null)
                {
                    existing.HoTen = r.HoTen.Trim();
                    existing.MaKhoa = r.MaKhoa.Trim().ToUpperInvariant();
                    existing.HocVi = string.IsNullOrWhiteSpace(r.HocVi) ? existing.HocVi : r.HocVi.Trim();
                }
                else
                {
                    _lecturers.Insert(0, new LecturerRecordDto
                    {
                        MaGV = code, HoTen = r.HoTen.Trim(), EmailTruong = r.EmailTruong.Trim().ToLowerInvariant(),
                        MaKhoa = r.MaKhoa.Trim().ToUpperInvariant(), HocVi = string.IsNullOrWhiteSpace(r.HocVi) ? "Thạc sĩ" : r.HocVi.Trim(),
                        TrangThaiGV = "Đang giảng dạy", TrangThaiTaiKhoan = "Chưa cấp TK"
                    });
                }
                res.SuccessRows++;
            }
            SyncPendingProvisions();
            WriteAudit(actor, null, "Import Excel (.xlsx) Giảng viên", "GIANG_VIEN", "-", $"Upsert: {res.SuccessRows}, Lỗi: {res.ErrorRows}", fileName);
            return Task.FromResult(ApiEnvelope<ImportPartialResultDto>.Ok(res, $"Đồng bộ Excel Nhân sự hoàn tất: {res.SuccessRows}/{res.TotalRows} giảng viên hợp lệ, {res.ErrorRows} dòng lỗi."));
        }
    }

    public Task<ApiEnvelope<LecturerRecordDto>> ToggleLecturerStatusAsync(string actor, string maGV)
    {
        lock (_lock)
        {
            var gv = _lecturers.FirstOrDefault(g => g.MaGV == maGV);
            if (gv == null) return Task.FromResult(ApiEnvelope<LecturerRecordDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy giảng viên."));
            gv.TrangThaiGV = gv.TrangThaiGV == "Đang giảng dạy" ? "Ngừng giảng dạy" : "Đang giảng dạy";
            WriteAudit(actor, null, "Cập nhật trạng thái giảng dạy", "GIANG_VIEN", maGV, gv.TrangThaiGV, "Xóa mềm BR-03/BR-22.");
            return Task.FromResult(ApiEnvelope<LecturerRecordDto>.Ok(gv, $"Đã chuyển giảng viên {gv.HoTen} sang trạng thái \"{gv.TrangThaiGV}\"."));
        }
    }

    public Task<ApiEnvelope<AdminClassDto>> ChangeClassAdvisorAsync(string actor, string maLopHC, string maCVHTMoi, string ngayHieuLuc, string lyDo)
    {
        lock (_lock)
        {
            var cls = _adminClasses.FirstOrDefault(c => c.MaLopHC == maLopHC);
            var gv = _lecturers.FirstOrDefault(g => g.MaGV == maCVHTMoi && g.TrangThaiGV == "Đang giảng dạy");
            if (cls == null || gv == null) return Task.FromResult(ApiEnvelope<AdminClassDto>.Fail(400, "ERR-VAL-001", "Lớp hành chính hoặc giảng viên được chọn không hợp lệ."));
            var old = cls.TenCVHT;
            cls.MaCVHT = gv.MaGV;
            cls.TenCVHT = gv.HoTen;
            cls.NgayHieuLucCVHT = string.IsNullOrWhiteSpace(ngayHieuLuc) ? DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("dd/MM/yyyy") : ngayHieuLuc;
            int transferredDrl = _drlQueue.Count(d => d.MaLopHC == maLopHC && d.TrangThaiDRL == "Chờ CVHT duyệt");
            WriteAudit(actor, null, "Chuyển đổi Cố vấn học tập", "LOP_HANH_CHINH / PHIEU_DIEM_REN_LUYEN", old, $"{gv.HoTen} (Hiệu lực: {cls.NgayHieuLucCVHT}, chuyển {transferredDrl} phiếu ĐRL)", string.IsNullOrWhiteSpace(lyDo) ? "Phân công lại CVHT lớp." : lyDo);
            return Task.FromResult(ApiEnvelope<AdminClassDto>.Ok(cls, $"Đã phân công {gv.HoTen} làm CVHT lớp {cls.MaLopHC} (hiệu lực {cls.NgayHieuLucCVHT}) và tự động chuyển {transferredDrl} phiếu ĐRL đang chờ duyệt."));
        }
    }

    public Task<ApiEnvelope<CourseDto>> UpdateCourseSyllabusAsync(string actor, string maMonHoc, int qt, int gk, int ck, string? fileName)
    {
        lock (_lock)
        {
            if (qt + gk + ck != 100)
                return Task.FromResult(ApiEnvelope<CourseDto>.Fail(422, "ERR-PLAN-004", "Tổng tỷ trọng Quá trình + Giữa kỳ + Cuối kỳ phải bằng đúng 100%."));
            var c = _courses.FirstOrDefault(x => x.MaMonHoc == maMonHoc);
            if (c == null) return Task.FromResult(ApiEnvelope<CourseDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy môn học."));
            c.TyTrongQT = qt; c.TyTrongGK = gk; c.TyTrongCK = ck;
            if (!string.IsNullOrWhiteSpace(fileName)) c.FileDeCuong = fileName;
            WriteAudit(actor, null, "Cập nhật Đề cương & Tỷ trọng", "MON_HOC", maMonHoc, $"{qt}-{gk}-{ck}% • {c.FileDeCuong}", "Cập nhật đề cương môn học.");
            return Task.FromResult(ApiEnvelope<CourseDto>.Ok(c, $"Đã cập nhật tỷ trọng ({qt}%–{gk}%–{ck}%) và đề cương cho học phần {c.TenMonHoc}."));
        }
    }

    public Task<ApiEnvelope<CourseDto>> ToggleCourseStatusAsync(string actor, string maMonHoc)
    {
        lock (_lock)
        {
            var c = _courses.FirstOrDefault(x => x.MaMonHoc == maMonHoc);
            if (c == null) return Task.FromResult(ApiEnvelope<CourseDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy môn học."));
            c.TrangThai = c.TrangThai == "Đang áp dụng" ? "Ngừng áp dụng" : "Đang áp dụng";
            WriteAudit(actor, null, "Cập nhật trạng thái Môn học", "MON_HOC", maMonHoc, c.TrangThai, "Xóa mềm BR-22.");
            return Task.FromResult(ApiEnvelope<CourseDto>.Ok(c, $"Đã chuyển môn học {c.MaMonHoc} sang \"{c.TrangThai}\"."));
        }
    }

    public Task<ApiEnvelope<SemesterDto>> UpdateSemesterTuitionDeadlineAsync(string actor, string maHocKy, string ngayHanChot, string lyDo)
    {
        lock (_lock)
        {
            var sem = _semesters.FirstOrDefault(s => s.MaHocKy == maHocKy);
            if (sem == null) return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy học kỳ."));
            if (sem.DaChotSoCongNo && string.IsNullOrWhiteSpace(lyDo))
                return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(400, "ERR-VAL-001", "Học kỳ đã chốt sổ đăng ký: bắt buộc nhập lý do điều chỉnh hạn đóng học phí để ghi AUDIT_LOG."));
            if (DateOnly.TryParse(sem.NgayChotSoDK, out var dChot) && DateOnly.TryParse(ngayHanChot, out var dHan))
            {
                int minDays = sem.LoaiKy == "Chính" ? 14 : 5;
                if (dHan < dChot.AddDays(minDays))
                    return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(422, "ERR-PLAN-005", $"Hạn đóng học phí kỳ {sem.LoaiKy} phải cách ngày chốt sổ đăng ký tối thiểu {minDays} ngày."));
            }
            var old = sem.NgayHanChotHocPhi;
            sem.NgayHanChotHocPhi = ngayHanChot;
            WriteAudit(actor, null, "Điều chỉnh hạn đóng học phí", "NAM_HOC_HOC_KY", old, ngayHanChot, string.IsNullOrWhiteSpace(lyDo) ? "Cập nhật kế hoạch thu học phí." : lyDo);
            return Task.FromResult(ApiEnvelope<SemesterDto>.Ok(sem, $"Đã cập nhật hạn chót đóng học phí học kỳ {maHocKy} thành {ngayHanChot} (đã ghi AUDIT_LOG)."));
        }
    }

    public Task<ApiEnvelope<FacultyDto>> CreateFacultyAsync(string actor, string maKhoa, string maSoKhoa, string tenKhoa, string emailKhoa)
    {
        lock (_lock)
        {
            var code = maKhoa.Trim().ToUpperInvariant();
            var num = maSoKhoa.Trim();
            if (!Regex.IsMatch(num, @"^[0-9]$"))
                return Task.FromResult(ApiEnvelope<FacultyDto>.Fail(400, "ERR-VAL-001", "Mã số Khoa phải là đúng 01 chữ số từ 0 đến 9."));
            if (_faculties.Any(f => f.MaKhoa == code || f.MaSoKhoa == num))
                return Task.FromResult(ApiEnvelope<FacultyDto>.Fail(409, "ERR-DATA-001", "Mã Khoa hoặc Mã số Khoa đã tồn tại."));
            var item = new FacultyDto { MaKhoa = code, MaSoKhoa = num, TenKhoa = tenKhoa.Trim(), EmailKhoa = emailKhoa.Trim().ToLowerInvariant(), TrangThai = "Đang áp dụng" };
            _faculties.Add(item);
            WriteAudit(actor, null, "Thêm Khoa chuyên môn mới", "KHOA", "-", $"{code} (Mã số {num}) – {item.TenKhoa}", "Thêm danh mục Khoa.");
            return Task.FromResult(ApiEnvelope<FacultyDto>.Ok(item, $"Đã thêm Khoa {item.TenKhoa} ({code}) thành công.", 201));
        }
    }

    public Task<ApiEnvelope<FacultyDto>> ToggleFacultyStatusAsync(string actor, string maKhoa)
    {
        lock (_lock)
        {
            var f = _faculties.FirstOrDefault(x => x.MaKhoa == maKhoa);
            if (f == null) return Task.FromResult(ApiEnvelope<FacultyDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy Khoa."));
            f.TrangThai = f.TrangThai == "Đang áp dụng" ? "Ngừng áp dụng" : "Đang áp dụng";
            WriteAudit(actor, null, "Cập nhật trạng thái Khoa", "KHOA", maKhoa, f.TrangThai, "Xóa mềm BR-22.");
            return Task.FromResult(ApiEnvelope<FacultyDto>.Ok(f, $"Đã chuyển Khoa {f.TenKhoa} sang trạng thái \"{f.TrangThai}\"."));
        }
    }

    public Task<ApiEnvelope<MajorDto>> CreateMajorAsync(string actor, string maNganh, string maKhoa, string tenNganh, string bacHe, string kyHieuBacHe, decimal thoiGianToiDa)
    {
        lock (_lock)
        {
            var code = maNganh.Trim().ToUpperInvariant();
            if (_majors.Any(m => m.MaNganh == code))
                return Task.FromResult(ApiEnvelope<MajorDto>.Fail(409, "ERR-DATA-001", "Mã ngành đã tồn tại."));
            var item = new MajorDto
            {
                MaNganh = code, MaKhoa = maKhoa, TenNganh = tenNganh.Trim(),
                BacHeDaoTao = bacHe, KyHieuBacHe = kyHieuBacHe.Trim().ToUpperInvariant(),
                ThoiGianToiDa = thoiGianToiDa > 0 ? thoiGianToiDa : 7.0m, TrangThai = "Đang áp dụng"
            };
            _majors.Add(item);
            WriteAudit(actor, null, "Thêm Ngành đào tạo mới", "NGANH", "-", $"{code} ({item.KyHieuBacHe}) – {item.TenNganh}", "Thêm danh mục Ngành.");
            return Task.FromResult(ApiEnvelope<MajorDto>.Ok(item, $"Đã thêm ngành {item.TenNganh} ({code}) thành công.", 201));
        }
    }

    public Task<ApiEnvelope<MajorDto>> ToggleMajorStatusAsync(string actor, string maNganh)
    {
        lock (_lock)
        {
            var m = _majors.FirstOrDefault(x => x.MaNganh == maNganh);
            if (m == null) return Task.FromResult(ApiEnvelope<MajorDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy Ngành."));
            m.TrangThai = m.TrangThai == "Đang áp dụng" ? "Ngừng áp dụng" : "Đang áp dụng";
            WriteAudit(actor, null, "Cập nhật trạng thái Ngành", "NGANH", maNganh, m.TrangThai, "Xóa mềm BR-22.");
            return Task.FromResult(ApiEnvelope<MajorDto>.Ok(m, $"Đã chuyển ngành {m.TenNganh} sang \"{m.TrangThai}\"."));
        }
    }

    public Task<ApiEnvelope<AdminClassDto>> CreateAdminClassAsync(string actor, string maLopHC, string tenLopHC, string maNganh, string nienKhoa, string maCVHT)
    {
        lock (_lock)
        {
            var code = maLopHC.Trim().ToUpperInvariant();
            if (_adminClasses.Any(c => c.MaLopHC == code))
                return Task.FromResult(ApiEnvelope<AdminClassDto>.Fail(409, "ERR-DATA-001", "Mã lớp hành chính đã tồn tại."));
            var gv = _lecturers.FirstOrDefault(g => g.MaGV == maCVHT && g.TrangThaiGV == "Đang giảng dạy");
            if (gv == null)
                return Task.FromResult(ApiEnvelope<AdminClassDto>.Fail(400, "ERR-VAL-001", "Vui lòng chọn Cố vấn học tập đang giảng dạy."));
            var item = new AdminClassDto
            {
                MaLopHC = code, TenLopHC = string.IsNullOrWhiteSpace(tenLopHC) ? $"Lớp {code}" : tenLopHC.Trim(),
                MaNganh = maNganh, NienKhoa = nienKhoa.Trim(), MaCVHT = gv.MaGV, TenCVHT = gv.HoTen,
                NgayHieuLucCVHT = DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("dd/MM/yyyy"),
                TrangThai = "Đang hoạt động"
            };
            _adminClasses.Insert(0, item);
            WriteAudit(actor, null, "Thêm Lớp hành chính mới", "LOP_HANH_CHINH", "-", $"{code} (CVHT: {gv.HoTen})", "Thêm lớp hành chính.");
            return Task.FromResult(ApiEnvelope<AdminClassDto>.Ok(item, $"Đã tạo lớp hành chính {code} (CVHT: {gv.HoTen}) thành công.", 201));
        }
    }

    public Task<ApiEnvelope<AdminClassDto>> ToggleAdminClassStatusAsync(string actor, string maLopHC)
    {
        lock (_lock)
        {
            var c = _adminClasses.FirstOrDefault(x => x.MaLopHC == maLopHC);
            if (c == null) return Task.FromResult(ApiEnvelope<AdminClassDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy lớp hành chính."));
            c.TrangThai = c.TrangThai == "Đang hoạt động" ? "Đã tốt nghiệp" : "Đang hoạt động";
            WriteAudit(actor, null, "Cập nhật trạng thái Lớp HC", "LOP_HANH_CHINH", maLopHC, c.TrangThai, "Cập nhật lớp hành chính.");
            return Task.FromResult(ApiEnvelope<AdminClassDto>.Ok(c, $"Đã chuyển lớp {maLopHC} sang trạng thái \"{c.TrangThai}\"."));
        }
    }

    public Task<ApiEnvelope<RoomDto>> CreateRoomAsync(string actor, string maPhong, string tenPhong, int sucChua, string loaiPhong)
    {
        lock (_lock)
        {
            var code = maPhong.Trim().ToUpperInvariant();
            if (_rooms.Any(r => r.MaPhong == code))
                return Task.FromResult(ApiEnvelope<RoomDto>.Fail(409, "ERR-DATA-001", "Mã phòng học đã tồn tại."));
            if (sucChua < 10)
                return Task.FromResult(ApiEnvelope<RoomDto>.Fail(400, "ERR-VAL-001", "Sức chứa phòng tối thiểu phải từ 10 chỗ trở lên."));
            var item = new RoomDto { MaPhong = code, TenPhong = tenPhong.Trim(), SucChuaToiDa = sucChua, LoaiPhong = loaiPhong, TrangThai = "Đang sử dụng" };
            _rooms.Add(item);
            WriteAudit(actor, null, "Thêm Phòng học mới", "PHONG_HOC", "-", $"{code} ({sucChua} chỗ)", "Thêm danh mục phòng học.");
            return Task.FromResult(ApiEnvelope<RoomDto>.Ok(item, $"Đã thêm phòng học {code} ({sucChua} chỗ) thành công.", 201));
        }
    }

    public Task<ApiEnvelope<RoomDto>> UpdateRoomAsync(string actor, string maPhong, int sucChua, string trangThai)
    {
        lock (_lock)
        {
            var r = _rooms.FirstOrDefault(x => x.MaPhong == maPhong);
            if (r == null) return Task.FromResult(ApiEnvelope<RoomDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phòng học."));
            int maxInUse = _sections.Where(s => s.MaPhong == maPhong && s.TrangThaiLHP != "Đã hủy").Select(s => s.SiSoToiDa).DefaultIfEmpty(0).Max();
            if (sucChua < maxInUse)
                return Task.FromResult(ApiEnvelope<RoomDto>.Fail(422, "ERR-PLAN-002", $"Không thể giảm sức chứa xuống {sucChua} vì đang có lớp mở sĩ số tối đa {maxInUse} tại phòng này."));
            r.SucChuaToiDa = sucChua;
            r.TrangThai = trangThai;
            WriteAudit(actor, null, "Cập nhật Phòng học", "PHONG_HOC", maPhong, $"{sucChua} chỗ • {trangThai}", "Cập nhật phòng học.");
            return Task.FromResult(ApiEnvelope<RoomDto>.Ok(r, $"Đã cập nhật phòng {maPhong} ({sucChua} chỗ – {trangThai})."));
        }
    }

    public Task<ApiEnvelope<HolidayDto>> CreateHolidayAsync(string actor, string maHocKy, string maKyNghi, string tenNgayLe, string tuNgay, string denNgay)
    {
        lock (_lock)
        {
            var item = new HolidayDto { MaHocKy = string.IsNullOrWhiteSpace(maHocKy) ? "HK1_2627" : maHocKy, MaKyNghi = maKyNghi.Trim().ToUpperInvariant(), TenNgayLe = tenNgayLe.Trim(), TuNgay = tuNgay.Trim(), DenNgay = denNgay.Trim() };
            _holidays.Add(item);
            WriteAudit(actor, null, "Cập nhật Lịch nghỉ Lễ", "NAM_HOC_HOC_KY", item.MaHocKy, $"{item.TenNgayLe} ({item.TuNgay}–{item.DenNgay})", "Cập nhật LichNghiLeJSON.");
            return Task.FromResult(ApiEnvelope<HolidayDto>.Ok(item, $"Đã thêm kỳ nghỉ lễ \"{item.TenNgayLe}\" cho học kỳ {item.MaHocKy}.", 201));
        }
    }

    public Task<ApiEnvelope<bool>> DeleteHolidayAsync(string actor, string maKyNghi)
    {
        lock (_lock)
        {
            var h = _holidays.FirstOrDefault(x => x.MaKyNghi == maKyNghi);
            if (h != null) _holidays.Remove(h);
            WriteAudit(actor, null, "Cập nhật Lịch nghỉ Lễ", "NAM_HOC_HOC_KY", maKyNghi, "Cập nhật LichNghiLeJSON", "Gỡ kỳ nghỉ khỏi cấu hình JSON.");
            return Task.FromResult(ApiEnvelope<bool>.Ok(true, "Đã cập nhật lại danh sách kỳ nghỉ lễ (LichNghiLeJSON)."));
        }
    }

    public Task<ApiEnvelope<CourseDto>> CreateCourseAsync(string actor, CourseDto dto)
    {
        lock (_lock)
        {
            var code = (dto.MaMonHoc ?? "").Trim().ToUpperInvariant();
            if (_courses.Any(c => c.MaMonHoc == code))
                return Task.FromResult(ApiEnvelope<CourseDto>.Fail(409, "ERR-DATA-001", "Mã môn học đã tồn tại."));
            if (dto.TyTrongQT + dto.TyTrongGK + dto.TyTrongCK != 100)
                return Task.FromResult(ApiEnvelope<CourseDto>.Fail(422, "ERR-PLAN-004", "Tổng tỷ trọng Quá trình + Giữa kỳ + Cuối kỳ phải bằng đúng 100%."));
            dto.MaMonHoc = code;
            if (string.IsNullOrWhiteSpace(dto.FileDeCuong)) dto.FileDeCuong = $"DC_{code}.pdf";
            _courses.Insert(0, dto);
            WriteAudit(actor, null, "Thêm Môn học mới", "MON_HOC", "-", $"{code} – {dto.TenMonHoc} ({dto.SoTinChi} TC)", "Thêm danh mục môn học.");
            return Task.FromResult(ApiEnvelope<CourseDto>.Ok(dto, $"Đã thêm học phần {dto.TenMonHoc} ({code}) thành công.", 201));
        }
    }

    public Task<ApiEnvelope<SemesterDto>> CreateSemesterAsync(string actor, SemesterDto dto)
    {
        lock (_lock)
        {
            var code = (dto.MaHocKy ?? "").Trim().ToUpperInvariant();
            if (_semesters.Any(s => s.MaHocKy == code))
                return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(409, "ERR-DATA-001", "Mã học kỳ đã tồn tại."));
            if (DateOnly.TryParse(dto.NgayChotSoDK, out var dChot) && DateOnly.TryParse(dto.NgayHanChotHocPhi, out var dHan))
            {
                int minDays = dto.LoaiKy == "Chính" ? 14 : 5;
                if (dHan < dChot.AddDays(minDays))
                    return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(422, "ERR-PLAN-005", $"Hạn đóng học phí kỳ {dto.LoaiKy} phải cách ngày chốt sổ đăng ký tối thiểu {minDays} ngày."));
            }
            dto.MaHocKy = code;
            dto.TrangThaiDotDK = "Chưa mở";
            _semesters.Insert(0, dto);
            _feeConfigs.Add(new FeeConfigDto { MaHocKy = code, IsLocked = false });
            WriteAudit(actor, null, "Khởi tạo Năm học – Học kỳ mới", "NAM_HOC_HOC_KY", "-", $"{code} ({dto.LoaiKy})", "Tạo học kỳ mới.");
            return Task.FromResult(ApiEnvelope<SemesterDto>.Ok(dto, $"Đã khởi tạo học kỳ {code} ({dto.NamHoc}) thành công.", 201));
        }
    }

    // ==================== CURRICULUM & CERT CATALOG ====================
    public Task<ApiEnvelope<List<CurriculumVersionDto>>> GetCurriculaAsync()
    {
        lock (_lock) return Task.FromResult(ApiEnvelope<List<CurriculumVersionDto>>.Ok(_curricula.ToList()));
    }

    public Task<ApiEnvelope<List<CertCatalogDto>>> GetCertCatalogAsync()
    {
        lock (_lock) return Task.FromResult(ApiEnvelope<List<CertCatalogDto>>.Ok(_certCatalog.ToList()));
    }

    public Task<ApiEnvelope<CurriculumVersionDto>> CreateCurriculumAsync(string actor, CurriculumVersionDto dto)
    {
        lock (_lock)
        {
            var code = (dto.MaCTK ?? "").Trim().ToUpperInvariant();
            if (_curricula.Any(c => c.MaCTK == code))
                return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Fail(409, "ERR-DATA-001", "Mã phiên bản Chương trình khung đã tồn tại."));
            dto.MaCTK = code;
            dto.TenNganh = _majors.FirstOrDefault(m => m.MaNganh == dto.MaNganh)?.TenNganh ?? dto.MaNganh;
            dto.SoSinhVienDangHoc = 0;
            dto.TrangThai = "Đang áp dụng";
            _curricula.Add(dto);
            WriteAudit(actor, null, "Tạo Chương trình khung mới", "CHUONG_TRINH_KHUNG", "-", $"{code} (Khóa {dto.NienKhoaApDung})", "Khởi tạo Chương trình khung.");
            return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Ok(dto, $"Đã tạo mới Chương trình khung {code} thành công.", 201));
        }
    }

    public Task<ApiEnvelope<CurriculumVersionDto>> UpdateCurriculumAsync(string actor, CurriculumVersionDto dto)
    {
        lock (_lock)
        {
            var cur = _curricula.FirstOrDefault(c => c.MaCTK == dto.MaCTK);
            if (cur == null) return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phiên bản Chương trình khung."));
            if (cur.IsLockedByActiveStudents)
                return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Fail(409, "ERR-PLAN-003", $"Phiên bản {cur.MaCTK} đang có {cur.SoSinhVienDangHoc} sinh viên theo học nên không được chỉnh sửa trực tiếp (BR-24)."));
            cur.TongTinChiChuan = dto.TongTinChiChuan;
            cur.TyLeTinChiTienTN = dto.TyLeTinChiTienTN;
            cur.SoTinChiNoToiDaTienTN = dto.SoTinChiNoToiDaTienTN;
            cur.CPA_ToiThieuTienTN = dto.CPA_ToiThieuTienTN;
            cur.CPA_ToiThieuTN = dto.CPA_ToiThieuTN;
            cur.SoNgayCTXH_ToiThieu = dto.SoNgayCTXH_ToiThieu;
            WriteAudit(actor, null, "Cập nhật ngưỡng CT Khung", "CHUONG_TRINH_KHUNG", cur.MaCTK, $"TC={cur.TongTinChiChuan}, CPA TN={cur.CPA_ToiThieuTN}, CTXH={cur.SoNgayCTXH_ToiThieu}", "Cập nhật phiên bản dự thảo.");
            return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Ok(cur, $"Đã cập nhật 5 ngưỡng xét cho phiên bản {cur.MaCTK}."));
        }
    }

    public Task<ApiEnvelope<CurriculumVersionDto>> CloneCurriculumAsync(string actor, CloneCurriculumRequest req)
    {
        lock (_lock)
        {
            var src = _curricula.FirstOrDefault(c => c.MaCTK == req.SourceMaCTK);
            if (src == null) return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phiên bản nguồn."));
            var newCode = req.NewMaCTK.Trim().ToUpperInvariant();
            if (_curricula.Any(c => c.MaCTK.Equals(newCode, StringComparison.OrdinalIgnoreCase)))
                return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Fail(409, "ERR-DATA-001", $"Mã phiên bản {newCode} đã tồn tại."));
            var cloned = new CurriculumVersionDto
            {
                MaCTK = newCode, MaNganh = src.MaNganh, TenNganh = src.TenNganh,
                NienKhoaApDung = req.NewNienKhoa.Trim().ToUpperInvariant(),
                TongTinChiChuan = req.TongTinChiChuan, TyLeTinChiTienTN = req.TyLeTinChiTienTN,
                SoTinChiNoToiDaTienTN = req.SoTinChiNoToiDaTienTN, CPA_ToiThieuTienTN = req.CPA_ToiThieuTienTN,
                CPA_ToiThieuTN = req.CPA_ToiThieuTN, SoNgayCTXH_ToiThieu = req.SoNgayCTXH_ToiThieu,
                SoSinhVienDangHoc = 0, TrangThai = "Đang áp dụng",
                Courses = src.Courses.Select(x => new CurriculumCourseItemDto
                {
                    MaCTK = newCode, MaMonHoc = x.MaMonHoc, TenMonHoc = x.TenMonHoc, SoTinChi = x.SoTinChi,
                    HocKyDuKien = x.HocKyDuKien, LoaiHocPhan = x.LoaiHocPhan, CoTienQuyetKL = x.CoTienQuyetKL, CoMonThayTheTN = x.CoMonThayTheTN
                }).ToList()
            };
            _curricula.Add(cloned);
            WriteAudit(actor, null, "Nhân bản Chương trình khung", "CHUONG_TRINH_KHUNG", src.MaCTK, $"{cloned.MaCTK} (Khóa {cloned.NienKhoaApDung})", "Nhân bản kèm danh sách môn học cho khóa mới.");
            return Task.FromResult(ApiEnvelope<CurriculumVersionDto>.Ok(cloned, $"Đã tạo phiên bản {cloned.MaCTK} áp dụng cho khóa {cloned.NienKhoaApDung} ({cloned.Courses.Count} học phần).", 201));
        }
    }

    public Task<ApiEnvelope<CurriculumCourseItemDto>> AddCourseToCurriculumAsync(string actor, CurriculumCourseItemDto item)
    {
        lock (_lock)
        {
            var cur = _curricula.FirstOrDefault(c => c.MaCTK == item.MaCTK);
            if (cur == null) return Task.FromResult(ApiEnvelope<CurriculumCourseItemDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy Chương trình khung."));
            if (cur.IsLockedByActiveStudents)
                return Task.FromResult(ApiEnvelope<CurriculumCourseItemDto>.Fail(409, "ERR-PLAN-003", $"Phiên bản {cur.MaCTK} đang có sinh viên theo học, không được sửa danh sách môn (BR-24)."));
            if (cur.Courses.Any(x => x.MaMonHoc.Equals(item.MaMonHoc, StringComparison.OrdinalIgnoreCase)))
                return Task.FromResult(ApiEnvelope<CurriculumCourseItemDto>.Fail(409, "ERR-DATA-001", $"Học phần {item.MaMonHoc} đã có trong {cur.MaCTK}."));
            var course = _courses.FirstOrDefault(c => c.MaMonHoc == item.MaMonHoc);
            item.TenMonHoc = course?.TenMonHoc ?? item.MaMonHoc;
            item.SoTinChi = course?.SoTinChi ?? 3;
            cur.Courses.Add(item);
            WriteAudit(actor, null, "Thêm môn vào CT Khung", "CT_CHUONG_TRINH_KHUNG", cur.MaCTK, $"{item.MaMonHoc} (HK{item.HocKyDuKien} • {item.LoaiHocPhan})", "Cấu hình chi tiết CT Khung.");
            return Task.FromResult(ApiEnvelope<CurriculumCourseItemDto>.Ok(item, $"Đã thêm học phần {item.MaMonHoc} vào {cur.MaCTK}.", 201));
        }
    }

    public Task<ApiEnvelope<bool>> RemoveCourseFromCurriculumAsync(string actor, string maCTK, string maMonHoc)
    {
        lock (_lock)
        {
            var cur = _curricula.FirstOrDefault(c => c.MaCTK == maCTK);
            if (cur == null) return Task.FromResult(ApiEnvelope<bool>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy Chương trình khung."));
            if (cur.IsLockedByActiveStudents)
                return Task.FromResult(ApiEnvelope<bool>.Fail(409, "ERR-PLAN-003", "Không thể chỉnh sửa phiên bản Chương trình khung đã có sinh viên theo học (BR-24)."));
            cur.Courses.RemoveAll(x => x.MaMonHoc == maMonHoc);
            WriteAudit(actor, null, "Gỡ môn khỏi bản nháp CT Khung", "CT_CHUONG_TRINH_KHUNG", $"{maCTK}/{maMonHoc}", "Đã gỡ", "Điều chỉnh bản dự thảo.");
            return Task.FromResult(ApiEnvelope<bool>.Ok(true, $"Đã gỡ học phần {maMonHoc} khỏi bản dự thảo {maCTK}."));
        }
    }

    public Task<ApiEnvelope<CertCatalogDto>> CreateCertCatalogAsync(string actor, CertCatalogDto dto)
    {
        lock (_lock)
        {
            var code = (dto.MaLoaiCC ?? "").Trim().ToUpperInvariant();
            if (_certCatalog.Any(c => c.MaLoaiCC == code))
                return Task.FromResult(ApiEnvelope<CertCatalogDto>.Fail(409, "ERR-DATA-001", "Mã loại chứng chỉ đã tồn tại."));
            dto.MaLoaiCC = code;
            dto.TrangThai = "Đang áp dụng";
            _certCatalog.Add(dto);
            WriteAudit(actor, null, "Thêm Chứng chỉ chuẩn đầu ra", "DANH_MUC_CHUNG_CHI", "-", $"{code} – {dto.TenChungChi} ({dto.NienKhoaApDung})", "Cập nhật danh mục chứng chỉ.");
            return Task.FromResult(ApiEnvelope<CertCatalogDto>.Ok(dto, $"Đã thêm chuẩn chứng chỉ {dto.TenChungChi} thành công.", 201));
        }
    }

    public Task<ApiEnvelope<CertCatalogDto>> ToggleCertCatalogStatusAsync(string actor, string maLoaiCC)
    {
        lock (_lock)
        {
            var c = _certCatalog.FirstOrDefault(x => x.MaLoaiCC == maLoaiCC);
            if (c == null) return Task.FromResult(ApiEnvelope<CertCatalogDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy chứng chỉ."));
            c.TrangThai = c.TrangThai == "Đang áp dụng" ? "Ngừng áp dụng" : "Đang áp dụng";
            return Task.FromResult(ApiEnvelope<CertCatalogDto>.Ok(c, $"Đã chuyển chứng chỉ {c.TenChungChi} sang \"{c.TrangThai}\"."));
        }
    }

    // ==================== PLANNING ====================
    public Task<ApiEnvelope<PlanningViewModel>> GetPlanningDataAsync(string? maKhoaFilter)
    {
        lock (_lock)
        {
            return Task.FromResult(ApiEnvelope<PlanningViewModel>.Ok(new PlanningViewModel
            {
                Rooms = _rooms.Where(r => r.TrangThai == "Đang sử dụng").ToList(),
                Lecturers = _lecturers.Where(g => g.TrangThaiGV == "Đang giảng dạy" && (string.IsNullOrWhiteSpace(maKhoaFilter) || g.MaKhoa == maKhoaFilter)).ToList(),
                Courses = _courses.Where(c => c.TrangThai == "Đang áp dụng" && (string.IsNullOrWhiteSpace(maKhoaFilter) || c.MaKhoa == maKhoaFilter)).ToList(),
                Semesters = _semesters.ToList(),
                Sections = string.IsNullOrWhiteSpace(maKhoaFilter) ? _sections.ToList() : _sections.Where(s => s.MaKhoa == maKhoaFilter).ToList(),
                MakeupRequests = _makeups.ToList(),
                CurrentSemester = _semesters.First()
            }));
        }
    }

    public Task<ApiEnvelope<string>> CheckSectionConflictAsync(CreateSectionRequest req)
    {
        lock (_lock)
        {
            var room = _rooms.FirstOrDefault(r => r.MaPhong == req.MaPhong);
            if (room == null) return Task.FromResult(ApiEnvelope<string>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phòng học."));
            if (req.SiSoToiDa > room.SucChuaToiDa)
                return Task.FromResult(ApiEnvelope<string>.Fail(422, "ERR-PLAN-002", $"Xung đột sức chứa: Sĩ số tối đa ({req.SiSoToiDa}) > Sức chứa phòng {room.MaPhong} ({room.SucChuaToiDa} chỗ)."));
            int reqEnd = req.TietBD + req.SoTiet - 1;
            var conflict = _sections.FirstOrDefault(s => s.MaHocKy == req.MaHocKy && s.MaPhong == req.MaPhong && s.Thu == req.Thu && s.TrangThaiLHP != "Đã hủy" && req.TietBD <= (s.TietBD + s.SoTiet - 1) && s.TietBD <= reqEnd);
            if (conflict != null)
                return Task.FromResult(ApiEnvelope<string>.Fail(422, "ERR-PLAN-001", $"Trùng phòng {req.MaPhong} (Thứ {req.Thu}, Tiết {req.TietBD}–{reqEnd}) với lớp {conflict.MaLHP}."));
            return Task.FromResult(ApiEnvelope<string>.Ok("OK", $"Hợp lệ (0 xung đột): Phòng {room.MaPhong} ({room.SucChuaToiDa} chỗ) trống vào Thứ {req.Thu}, Tiết {req.TietBD}–{reqEnd}, Tuần {req.TuanHoc}."));
        }
    }

    public Task<ApiEnvelope<CourseSectionDto>> CreateCourseSectionAsync(string actor, CreateSectionRequest req)
    {
        lock (_lock)
        {
            var chk = CheckSectionConflictAsync(req).Result;
            if (!chk.Success) return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(chk.HttpStatus, chk.Code, chk.Message));
            var code = req.MaLHP.Trim().ToUpperInvariant();
            if (_sections.Any(s => s.MaLHP == code))
                return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(409, "ERR-DATA-001", $"Mã lớp học phần {code} đã tồn tại."));
            var room = _rooms.First(r => r.MaPhong == req.MaPhong);
            var course = _courses.FirstOrDefault(c => c.MaMonHoc == req.MaMonHoc);
            var sec = new CourseSectionDto
            {
                MaLHP = code, MaHocKy = string.IsNullOrWhiteSpace(req.MaHocKy) ? "HK1_2627" : req.MaHocKy,
                MaMonHoc = req.MaMonHoc, TenMonHoc = course?.TenMonHoc ?? req.MaMonHoc, MaKhoa = course?.MaKhoa ?? "CNTT",
                SoTinChi = course?.SoTinChi ?? 3, MaGV = "CHUA_PC", TenGV = "Chưa phân công",
                MaPhong = room.MaPhong, SucChuaPhong = room.SucChuaToiDa,
                Thu = req.Thu, TietBD = req.TietBD, SoTiet = req.SoTiet, TuanHoc = string.IsNullOrWhiteSpace(req.TuanHoc) ? "1-15" : req.TuanHoc,
                SiSoHienTai = 0, SiSoToiThieu = req.SiSoToiThieu, SiSoToiDa = req.SiSoToiDa, TrangThaiLHP = "Dự kiến"
            };
            _sections.Insert(0, sec);
            WriteAudit(actor, null, "Mở Lớp học phần mới", "LOP_HOC_PHAN", "-", $"{sec.MaLHP} ({sec.MaPhong}, Tuần {sec.TuanHoc})", "Mở lớp dự kiến.");
            return Task.FromResult(ApiEnvelope<CourseSectionDto>.Ok(sec, $"Đã mở lớp học phần {sec.MaLHP} tại phòng {sec.MaPhong}.", 201));
        }
    }

    public Task<ApiEnvelope<CourseSectionDto>> UpdateSectionCapacityAndOpenAsync(string actor, string maLHP, int siSoToiDa, bool openNow)
    {
        lock (_lock)
        {
            var sec = _sections.FirstOrDefault(s => s.MaLHP == maLHP);
            if (sec == null) return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần."));
            if (siSoToiDa > sec.SucChuaPhong)
                return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(422, "ERR-PLAN-002", $"Sĩ số tối đa ({siSoToiDa}) vượt quá sức chứa phòng {sec.MaPhong} ({sec.SucChuaPhong} chỗ)."));
            if (openNow && (string.IsNullOrWhiteSpace(sec.MaGV) || sec.MaGV == "CHUA_PC"))
                return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(422, "ERR-VAL-001", "Lớp học phần chưa được phân công giảng viên nên chưa thể mở đăng ký."));
            sec.SiSoToiDa = siSoToiDa;
            if (openNow) sec.TrangThaiLHP = "Mở đăng ký";
            WriteAudit(actor, null, "Cập nhật sĩ số / Mở lớp", "LOP_HOC_PHAN", maLHP, $"Max={siSoToiDa} • {sec.TrangThaiLHP}", "Điều chỉnh kế hoạch lớp học phần.");
            return Task.FromResult(ApiEnvelope<CourseSectionDto>.Ok(sec, $"Đã cập nhật lớp {maLHP} (Sĩ số tối đa: {siSoToiDa}, Trạng thái: {sec.TrangThaiLHP})."));
        }
    }

    public Task<ApiEnvelope<CourseSectionDto>> AssignLecturerToSectionAsync(string actor, string maLHP, string maGV)
    {
        lock (_lock)
        {
            var sec = _sections.FirstOrDefault(s => s.MaLHP == maLHP);
            var gv = _lecturers.FirstOrDefault(g => g.MaGV == maGV && g.TrangThaiGV == "Đang giảng dạy");
            if (sec == null || gv == null) return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(400, "ERR-VAL-001", "Lớp học phần hoặc giảng viên không hợp lệ."));
            int end = sec.TietBD + sec.SoTiet - 1;
            var conflict = _sections.FirstOrDefault(s => s.MaLHP != sec.MaLHP && s.MaGV == gv.MaGV && s.Thu == sec.Thu && s.TrangThaiLHP != "Đã hủy" && sec.TietBD <= (s.TietBD + s.SoTiet - 1) && s.TietBD <= end);
            if (conflict != null)
                return Task.FromResult(ApiEnvelope<CourseSectionDto>.Fail(422, "ERR-PLAN-001", $"Giảng viên {gv.HoTen} bị trùng lịch giảng dạy với lớp {conflict.MaLHP}."));
            sec.MaGV = gv.MaGV;
            sec.TenGV = gv.HoTen;
            WriteAudit(actor, null, "Phân công giảng viên", "LOP_HOC_PHAN", maLHP, gv.HoTen, "Phân công giảng dạy.");
            return Task.FromResult(ApiEnvelope<CourseSectionDto>.Ok(sec, $"Đã phân công {gv.HoTen} giảng dạy lớp {sec.MaLHP}."));
        }
    }

    public Task<ApiEnvelope<MakeupRequestDto>> DecideMakeupRequestAsync(string actor, int maPhieuDayBu, bool approve, string? ghiChu)
    {
        lock (_lock)
        {
            var m = _makeups.FirstOrDefault(x => x.MaPhieuDayBu == maPhieuDayBu);
            if (m == null) return Task.FromResult(ApiEnvelope<MakeupRequestDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phiếu dạy bù."));
            m.TrangThai = approve ? "Đã duyệt dạy bù" : "Từ chối";
            m.GhiChuDuyet = ghiChu;
            WriteAudit(actor, null, "Xử lý phiếu Báo nghỉ – Dạy bù", "PHIEU_DAY_BU", "Chờ duyệt dạy bù", m.TrangThai, string.IsNullOrWhiteSpace(ghiChu) ? $"{m.MaLHP} ngày {m.NgayDayBu}" : ghiChu);
            return Task.FromResult(ApiEnvelope<MakeupRequestDto>.Ok(m, approve ? $"Đã phê duyệt lịch dạy bù cho lớp {m.MaLHP} (tự động cập nhật TKB sinh viên)." : $"Đã từ chối phiếu dạy bù #{maPhieuDayBu}."));
        }
    }

    public Task<ApiEnvelope<SemesterDto>> UpdateRegistrationPhaseAsync(string actor, string maHocKy, string newPhase)
    {
        lock (_lock)
        {
            var sem = _semesters.FirstOrDefault(s => s.MaHocKy == maHocKy);
            if (sem == null) return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy học kỳ."));
            if (newPhase == "Đã khóa sổ đăng ký" && _sections.Any(s => s.MaHocKy == maHocKy && s.TrangThaiLHP == "Chờ duyệt hủy"))
                return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(409, "ERR-VAL-001", "Vẫn còn lớp học phần đang Chờ duyệt hủy. Vui lòng xử lý hết trước khi chốt sổ đăng ký."));
            var old = sem.TrangThaiDotDK;
            sem.TrangThaiDotDK = newPhase;
            if (newPhase == "Đã khóa sổ đăng ký")
            {
                var fc = _feeConfigs.FirstOrDefault(x => x.MaHocKy == maHocKy);
                if (fc != null) fc.IsLocked = true;
                foreach (var s in _sections.Where(x => x.MaHocKy == maHocKy && x.TrangThaiLHP == "Mở đăng ký")) s.TrangThaiLHP = "Đã chốt lớp";
            }
            WriteAudit(actor, null, "Chuyển giai đoạn ĐKHP", "NAM_HOC_HOC_KY", old, newPhase, $"Học kỳ {maHocKy}");
            return Task.FromResult(ApiEnvelope<SemesterDto>.Ok(sem, $"Đã chuyển trạng thái đăng ký học kỳ {maHocKy} sang \"{newPhase}\"."));
        }
    }

    public Task<ApiEnvelope<SemesterDto>> UpdateRegistrationScheduleAsync(string actor, string maHocKy, string dotChinhStart, string dotChinhEnd, string dotDieuChinhStart, string dotDieuChinhEnd)
    {
        lock (_lock)
        {
            var sem = _semesters.FirstOrDefault(s => s.MaHocKy == maHocKy);
            if (sem == null) return Task.FromResult(ApiEnvelope<SemesterDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy học kỳ."));
            sem.DotChinhStart = dotChinhStart;
            sem.DotChinhEnd = dotChinhEnd;
            sem.DotDieuChinhStart = dotDieuChinhStart;
            sem.DotDieuChinhEnd = dotDieuChinhEnd;
            WriteAudit(actor, null, "Cấu hình lịch 2 đợt ĐKHP", "NAM_HOC_HOC_KY", maHocKy, $"Đ1: {dotChinhStart}→{dotChinhEnd} | Đ2: {dotDieuChinhStart}→{dotDieuChinhEnd}", "Cập nhật MocDKHP_DRL_JSON.");
            return Task.FromResult(ApiEnvelope<SemesterDto>.Ok(sem, $"Đã lưu khung thời gian 2 đợt ĐKHP cho học kỳ {maHocKy}."));
        }
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> RequestCancelSectionsAsync(string actor, List<string> maLHPList, string loaiDeXuat, string lyDo, string? fileMinhChung)
    {
        lock (_lock)
        {
            if (maLHPList == null || maLHPList.Count == 0)
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(400, "ERR-VAL-001", "Vui lòng chọn ít nhất 01 lớp học phần để lập tờ trình."));
            var targets = _sections.Where(s => maLHPList.Contains(s.MaLHP)).ToList();
            if (!targets.Any())
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần đã chọn."));
            foreach (var sec in targets) sec.TrangThaiLHP = "Chờ duyệt hủy";

            string loaiLabel = loaiDeXuat == "MO_DAC_THU" ? "Mở lớp đặc thù" : loaiDeXuat == "HUY_SAU_CHOT_SO" ? "Hủy lớp sau chốt sổ" : "Hủy lớp học phần";
            string targetSummary = string.Join(", ", targets.Select(t => $"{t.MaLHP} ({t.SiSoHienTai}/{t.SiSoToiThieu})"));
            var app = new ApprovalRequestDto
            {
                MaToTrinh = ++_nextApprovalId, LoaiToTrinh = loaiLabel,
                TieuDe = $"{loaiLabel}: {string.Join(", ", targets.Select(t => t.MaLHP))}",
                DoiTuong = targetSummary,
                ChiTietCu = "Chờ duyệt hủy",
                ChiTietDeXuat = loaiDeXuat == "MO_DAC_THU" ? "Duyệt mở đặc thù (quay về Mở đăng ký)" : loaiDeXuat == "HUY_SAU_CHOT_SO" ? "Đã hủy + Sinh Phiếu hoàn phí" : "Đã hủy (Giải phóng phòng & GV)",
                LyDo = string.IsNullOrWhiteSpace(lyDo) ? "Lập tờ trình xử lý lớp thiếu sĩ số." : lyDo.Trim(),
                NguoiLap = actor,
                MinhChungFiles = string.IsNullOrWhiteSpace(fileMinhChung) ? new() : new() { fileMinhChung },
                TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
            };
            _approvals.Insert(0, app);
            WriteAudit(actor, null, $"Lập tờ trình {loaiLabel}", "TO_TRINH_PHE_DUYET", targetSummary, app.ChiTietDeXuat, app.LyDo);
            return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã lập tờ trình #{app.MaToTrinh} ({loaiLabel}) cho {targets.Count} lớp gửi Trưởng P.ĐT phê duyệt.", 201));
        }
    }

    // ==================== FINANCE ====================
    public Task<ApiEnvelope<FinanceViewModel>> GetFinanceDataAsync(string? maHocKy = null, string? maKhoa = null)
    {
        lock (_lock)
        {
            var hk = string.IsNullOrWhiteSpace(maHocKy) ? "HK1_2627" : maHocKy;
            var fc = _feeConfigs.FirstOrDefault(x => x.MaHocKy == hk) ?? _feeConfigs.First();
            var sorted = _vietQrQueue
                .OrderByDescending(x => x.TrangThai == "Chờ đối soát")
                .ThenByDescending(x => x.CoQuaHan24h)
                .ThenBy(x => x.MaGiaoDichQR)
                .ToList();
            var payrollQuery = _payrolls.AsEnumerable();
            if (!string.IsNullOrWhiteSpace(maKhoa) && maKhoa != "ALL")
                payrollQuery = payrollQuery.Where(p => p.MaKhoa == maKhoa);
            return Task.FromResult(ApiEnvelope<FinanceViewModel>.Ok(new FinanceViewModel
            {
                VietQrQueue = sorted, FeeConfig = fc, FeeConfigs = _feeConfigs.ToList(),
                Semesters = _semesters.ToList(), Faculties = _faculties.ToList(),
                Debts = _debts.ToList(), PolicyExemptions = _policyExemptions.ToList(),
                Refunds = _refunds.ToList(), Payrolls = payrollQuery.ToList()
            }));
        }
    }

    public Task<ApiEnvelope<VietQrQueueItemDto>> ReconcileVietQrAsync(string actor, ReconcileVietQrRequest req)
    {
        lock (_lock)
        {
            var tx = _vietQrQueue.FirstOrDefault(x => x.MaGiaoDichQR == req.MaGiaoDichQR);
            if (tx == null) return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy giao dịch."));
            if (tx.TrangThai != "Chờ đối soát") return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Fail(409, "ERR-VAL-001", "Giao dịch này đã được xử lý."));
            var sv = _students.FirstOrDefault(s => s.MaSV == tx.MaSV);
            var debt = _debts.FirstOrDefault(d => d.MaSV == tx.MaSV);

            if (req.Action == "REJECT")
            {
                if (string.IsNullOrWhiteSpace(req.LyDo))
                    return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Fail(400, "ERR-VAL-001", "Vui lòng nhập lý do từ chối đối soát."));
                tx.TrangThai = "Từ chối đối soát";
                tx.LyDoTuChoi = req.LyDo.Trim();
                if (sv != null) sv.CoKhoaCongHocPhi = true;
                if (debt != null) debt.CoKhoaCongHocPhi = true;
                WriteAudit(actor, null, "Từ chối đối soát VietQR", "GIAO_DICH_VIETQR", "Chờ đối soát", "Từ chối đối soát", req.LyDo);
                return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Ok(tx, $"Đã từ chối giao dịch #{tx.MaGiaoDichQR} và cập nhật trạng thái công nợ cho sinh viên {tx.MaSV}."));
            }

            var bankCode = (req.MaGDNganHang ?? "").Trim().ToUpperInvariant();
            if (string.IsNullOrWhiteSpace(bankCode))
                return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Fail(400, "ERR-VAL-001", "Vui lòng nhập Mã giao dịch ngân hàng từ sao kê."));
            if (_usedBankTxCodes.Contains(bankCode))
                return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Fail(409, "ERR-FIN-002", $"Mã giao dịch ngân hàng \"{bankCode}\" đã được sử dụng để gạch nợ trước đó."));

            _usedBankTxCodes.Add(bankCode);
            tx.MaGDNganHang = bankCode;

            if (req.Action == "PARTIAL" || req.SoTienThucNhan < tx.CongNoHienTai)
            {
                tx.TrangThai = "Thanh toán một phần";
                tx.CongNoHienTai = Math.Max(0, tx.CongNoHienTai - req.SoTienThucNhan);
                if (debt != null) { debt.DaThanhToan += req.SoTienThucNhan; debt.TrangThaiCongNo = "Thanh toán một phần"; }
                WriteAudit(actor, null, "Đối soát thanh toán 1 phần", "CONG_NO_HOC_KY", "Chờ đối soát", $"Thực nhận: {req.SoTienThucNhan:N0}đ ({bankCode})", "Thanh toán một phần.");
                return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Ok(tx, $"Đã ghi nhận thanh toán một phần ({req.SoTienThucNhan:N0} đ). Công nợ còn lại: {tx.CongNoHienTai:N0} đ."));
            }

            tx.TrangThai = "Đã xác nhận";
            tx.CongNoHienTai = 0;
            tx.SoBienLai = "BL-2026-" + (tx.MaGiaoDichQR % 100000);
            if (sv != null) sv.CoKhoaCongHocPhi = false;
            if (debt != null) { debt.DaThanhToan = debt.TongPhaiThu; debt.TrangThaiCongNo = "Đã thanh toán đủ"; debt.CoKhoaCongHocPhi = false; }
            WriteAudit(actor, null, "Gạch nợ VietQR đủ 100%", "CONG_NO_HOC_KY", "Chờ đối soát", $"Đã thanh toán đủ • {tx.SoBienLai}", $"Mã GD: {bankCode}");
            return Task.FromResult(ApiEnvelope<VietQrQueueItemDto>.Ok(tx, $"Đã xác nhận gạch nợ 100%, phát hành Biên lai {tx.SoBienLai} và mở khóa cổng cho sinh viên {tx.MaSV}."));
        }
    }

    public Task<ApiEnvelope<FeeConfigDto>> SaveFeeConfigAsync(string actor, FeeConfigDto config)
    {
        lock (_lock)
        {
            var fc = _feeConfigs.FirstOrDefault(x => x.MaHocKy == config.MaHocKy) ?? _feeConfigs.First();
            if (fc.IsLocked)
                return Task.FromResult(ApiEnvelope<FeeConfigDto>.Fail(409, "ERR-FIN-003", $"Biểu phí của học kỳ {fc.MaHocKy} đã chốt sổ công nợ bị khóa, không thể chỉnh sửa (BR-09)."));
            fc.DonGiaTinChi = config.DonGiaTinChi;
            fc.PhiBHYT = config.PhiBHYT;
            fc.PhiBHTN_TuNguyen = config.PhiBHTN_TuNguyen;
            fc.DonGiaCoiThi = config.DonGiaCoiThi;
            fc.DinhMucCuNhan = config.DinhMucCuNhan;
            fc.DinhMucThacSi = config.DinhMucThacSi;
            fc.DinhMucTienSi = config.DinhMucTienSi;
            fc.DinhMucPGS = config.DinhMucPGS;
            fc.DinhMucGS = config.DinhMucGS;
            WriteAudit(actor, null, "Cập nhật Biểu phí & Thù lao", "NAM_HOC_HOC_KY", fc.MaHocKy, $"TC={config.DonGiaTinChi:N0}đ, BHYT={config.PhiBHYT:N0}đ, BHTN={config.PhiBHTN_TuNguyen:N0}đ", "Cập nhật định mức tài chính 5 học vị.");
            return Task.FromResult(ApiEnvelope<FeeConfigDto>.Ok(fc, $"Đã lưu cấu hình biểu phí và định mức thù lao (5 học vị) cho học kỳ {fc.MaHocKy}."));
        }
    }

    public Task<ApiEnvelope<RefundRequestDto>> ProcessRefundAsync(string actor, int maPhieuHoan, string hinhThuc, string ghiChu)
    {
        lock (_lock)
        {
            var r = _refunds.FirstOrDefault(x => x.MaPhieuHoan == maPhieuHoan);
            if (r == null) return Task.FromResult(ApiEnvelope<RefundRequestDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phiếu hoàn phí."));
            r.TrangThai = hinhThuc == "KHAU_TRU" ? "Đã khấu trừ kỳ sau" : "Đã chi hoàn tiền";
            r.GhiChu = string.IsNullOrWhiteSpace(ghiChu) ? "Đã xử lý chứng từ hoàn phí." : ghiChu.Trim();
            WriteAudit(actor, null, "Xử lý phiếu hoàn phí", "PHIEU_HOAN_PHI", "Chờ Kế toán xử lý", r.TrangThai, r.GhiChu);
            return Task.FromResult(ApiEnvelope<RefundRequestDto>.Ok(r, $"Đã cập nhật phiếu hoàn phí #{r.MaPhieuHoan} sang \"{r.TrangThai}\"."));
        }
    }

    // ==================== EXAMS & GRADE APPEALS ====================
    public Task<ApiEnvelope<ExamsViewModel>> GetExamsDataAsync(string? maKhoaFilter)
    {
        lock (_lock)
        {
            return Task.FromResult(ApiEnvelope<ExamsViewModel>.Ok(new ExamsViewModel
            {
                Nominations = string.IsNullOrWhiteSpace(maKhoaFilter) ? _examNominations.ToList() : _examNominations.Where(n => n.MaKhoa == maKhoaFilter).ToList(),
                ExamBags = _examBags.ToList(),
                GradeAppeals = string.IsNullOrWhiteSpace(maKhoaFilter) ? _gradeAppeals.ToList() : _gradeAppeals.Where(a => a.MaKhoa == maKhoaFilter).ToList(),
                Sections = string.IsNullOrWhiteSpace(maKhoaFilter) ? _sections.ToList() : _sections.Where(s => s.MaKhoa == maKhoaFilter).ToList(),
                Lecturers = _lecturers.Where(g => g.TrangThaiGV == "Đang giảng dạy").ToList()
            }));
        }
    }

    public Task<ApiEnvelope<ExamNominationDto>> SaveExamNominationsAsync(string actor, string maLHP, List<string> coiThiCodes, List<string> chamThiCodes, List<string> phucKhaoCodes)
    {
        lock (_lock)
        {
            var code = (maLHP ?? "").Trim().ToUpperInvariant();
            if (string.IsNullOrWhiteSpace(code))
                return Task.FromResult(ApiEnvelope<ExamNominationDto>.Fail(400, "ERR-VAL-001", "Vui lòng chọn lớp học phần cần đề cử."));
            if ((coiThiCodes == null || coiThiCodes.Count == 0) && (chamThiCodes == null || chamThiCodes.Count == 0))
                return Task.FromResult(ApiEnvelope<ExamNominationDto>.Fail(400, "ERR-VAL-001", "Vui lòng chọn ít nhất 01 giảng viên coi thi hoặc chấm thi."));

            string ResolveNames(List<string>? codes)
            {
                if (codes == null || codes.Count == 0) return "Chưa đề cử";
                var names = _lecturers.Where(g => codes.Contains(g.MaGV) && g.TrangThaiGV == "Đang giảng dạy").Select(g => g.HoTen).Distinct().ToList();
                return names.Count > 0 ? string.Join(", ", names) : "Chưa đề cử";
            }

            var sec = _sections.FirstOrDefault(s => s.MaLHP == code);
            var existing = _examNominations.FirstOrDefault(x => x.MaLHP == code);
            var coiNames = ResolveNames(coiThiCodes);
            var chamNames = ResolveNames(chamThiCodes);
            var pkNames = ResolveNames(phucKhaoCodes);
            var graderCodes = (chamThiCodes ?? new()).Concat(phucKhaoCodes ?? new()).Distinct().ToList();

            if (existing != null)
            {
                existing.GvCoiThiDeCu = coiNames;
                existing.GvChamThiDeCu = chamNames;
                existing.GvPhucKhaoDeCu = pkNames;
                existing.NominatedGraderCodes = graderCodes;
                WriteAudit(actor, null, "Cập nhật đề cử Coi/Chấm/Phúc khảo", "LOP_HOC_PHAN", code, $"Coi: {coiNames} | Chấm: {chamNames}", "Giáo vụ Khoa cập nhật danh sách đề cử.");
                return Task.FromResult(ApiEnvelope<ExamNominationDto>.Ok(existing, $"Đã cập nhật danh sách giảng viên đề cử cho lớp {code}."));
            }

            var created = new ExamNominationDto
            {
                MaLHP = code, TenMonHoc = sec?.TenMonHoc ?? "Học phần chuyên ngành", MaKhoa = sec?.MaKhoa ?? "CNTT",
                GvCoiThiDeCu = coiNames, GvChamThiDeCu = chamNames, GvPhucKhaoDeCu = pkNames,
                NominatedGraderCodes = graderCodes, DaBanGiaoDeThi = false
            };
            _examNominations.Insert(0, created);
            WriteAudit(actor, null, "Lập danh sách đề cử Coi/Chấm/Phúc khảo", "LOP_HOC_PHAN", "-", $"{code} (Chấm: {chamNames})", "Giáo vụ Khoa gửi danh sách đề cử sang P.ĐT.");
            return Task.FromResult(ApiEnvelope<ExamNominationDto>.Ok(created, $"Đã lưu danh sách giảng viên đề cử cho lớp {code} và gửi Phòng Đào tạo.", 201));
        }
    }

    public Task<ApiEnvelope<ExamNominationDto>> ConfirmPaperHandoverAsync(string actor, string maLHP)
    {
        lock (_lock)
        {
            var n = _examNominations.FirstOrDefault(x => x.MaLHP == maLHP);
            if (n == null) return Task.FromResult(ApiEnvelope<ExamNominationDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần."));
            n.DaBanGiaoDeThi = true;
            WriteAudit(actor, null, "Xác nhận bàn giao đề thi", "LOP_HOC_PHAN", "Chưa bàn giao", "Đã bàn giao đề thi", maLHP);
            return Task.FromResult(ApiEnvelope<ExamNominationDto>.Ok(n, $"Đã xác nhận bàn giao đề thi cho lớp {maLHP}."));
        }
    }

    public Task<ApiEnvelope<ExamBagAdminDto>> RunEligibilityAndCreateBagAsync(string actor, string maLHP, string phongThi, string ngayCaThi, string cbct1, string cbct2)
    {
        lock (_lock)
        {
            var sec = _sections.FirstOrDefault(s => s.MaLHP == maLHP);
            if (sec == null) return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần."));
            var code = $"TUI_261_{sec.MaMonHoc}_{_examBags.Count + 1:D2}";
            var bag = new ExamBagAdminDto
            {
                MaTuiBaiThi = code, MaLHP = sec.MaLHP, TenMonHoc = sec.TenMonHoc,
                PhongThi = phongThi, NgayCaThi = ngayCaThi,
                CanBoCoiThi1 = string.IsNullOrWhiteSpace(cbct1) ? "ThS. Nguyễn Minh Tâm" : cbct1,
                CanBoCoiThi2 = string.IsNullOrWhiteSpace(cbct2) ? "ThS. Lê Hoàng Nam" : cbct2,
                TongBaiThi = Math.Max(30, sec.SiSoHienTai),
                SoSvCamThi = 1, SoSvCamKetHocPhi = 2, MaGVCham = "", TenGVCham = "Chưa giao chấm", TrangThaiTui = "Mới tạo túi"
            };
            _examBags.Insert(0, bag);
            WriteAudit(actor, null, "Xét ĐK dự thi & Lập túi bài thi", "TUI_BAI_THI", sec.MaLHP, $"{code} (CBCT: {bag.CanBoCoiThi1}, {bag.CanBoCoiThi2})", $"Phòng {phongThi} • {ngayCaThi}");
            return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Ok(bag, $"Đã xét ĐK dự thi, phân công 02 CBCT và tạo túi bài thi {code}.", 201));
        }
    }

    public Task<ApiEnvelope<ExamBagAdminDto>> GeneratePhachAndAssignAsync(string actor, string maTui, string maGVCham)
    {
        lock (_lock)
        {
            var bag = _examBags.FirstOrDefault(b => b.MaTuiBaiThi == maTui);
            var gv = _lecturers.FirstOrDefault(g => g.MaGV == maGVCham);
            if (bag == null || gv == null) return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Fail(400, "ERR-VAL-001", "Túi bài thi hoặc giảng viên chấm không hợp lệ."));
            bag.MaGVCham = gv.MaGV;
            bag.TenGVCham = gv.HoTen;
            bag.TrangThaiTui = "Đã giao chấm";
            WriteAudit(actor, null, "Dọc phách ẩn danh & Giao túi chấm", "TUI_BAI_THI", "Mới tạo túi", $"Đã giao chấm ({gv.HoTen})", maTui);
            return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Ok(bag, $"Đã dọc phách ngẫu nhiên và giao túi {maTui} cho {gv.HoTen} chấm ẩn danh."));
        }
    }

    public Task<ApiEnvelope<ExamBagAdminDto>> MergeAndPublishBagAsync(string actor, string maTui)
    {
        lock (_lock)
        {
            var bag = _examBags.FirstOrDefault(b => b.MaTuiBaiThi == maTui);
            if (bag == null) return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy túi bài thi."));
            if (bag.TrangThaiTui != "Đã khóa điểm túi phách")
                return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Fail(409, "ERR-EXAM-001", "Giảng viên chưa khóa điểm túi phách, chưa thể ghép phách công bố."));
            bag.TrangThaiTui = "Đã ghép phách";
            WriteAudit(actor, null, "Ghép phách & Công bố bảng điểm", "TUI_BAI_THI / KQHT", "Đã khóa điểm túi phách", "Đã ghép phách & Công bố", maTui);
            return Task.FromResult(ApiEnvelope<ExamBagAdminDto>.Ok(bag, $"Đã ghép phách, tính điểm tổng kết (BR-14) và công bố bảng điểm cho túi {maTui}."));
        }
    }

    public Task<ApiEnvelope<GradeAppealDto>> ProcessGradeAppealAsync(string actor, int maDonPK, decimal diemMoi, string ghiChu)
    {
        lock (_lock)
        {
            var pk = _gradeAppeals.FirstOrDefault(a => a.MaDonPK == maDonPK);
            if (pk == null) return Task.FromResult(ApiEnvelope<GradeAppealDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy đơn phúc khảo."));
            if (diemMoi < 0m || diemMoi > 10m)
                return Task.FromResult(ApiEnvelope<GradeAppealDto>.Fail(400, "ERR-VAL-001", "Điểm chấm phúc khảo phải nằm trong khoảng [0.00..10.00]."));

            pk.DiemMoi = diemMoi;
            if (diemMoi == pk.DiemCu)
            {
                pk.TrangThaiPK = "Hoàn tất – Giữ nguyên điểm";
                pk.GhiChuKetQua = string.IsNullOrWhiteSpace(ghiChu) ? "Điểm chấm lại trùng khớp điểm cũ." : ghiChu.Trim();
                WriteAudit(actor, null, "Cập nhật kết quả phúc khảo (Giữ nguyên)", "DON_PHUC_KHAO", $"{pk.DiemCu:F2}", $"{diemMoi:F2} (Giữ nguyên)", $"Đơn #{pk.MaDonPK} • {pk.MaSV}");
                return Task.FromResult(ApiEnvelope<GradeAppealDto>.Ok(pk, $"Đã cập nhật đơn phúc khảo #{pk.MaDonPK}: Hoàn tất – Giữ nguyên điểm ({diemMoi:F2})."));
            }

            // Đổi điểm -> tự động lập Tờ trình Mở khóa sửa điểm (BR-15, BR-16)
            pk.GhiChuKetQua = $"Đề xuất đổi {pk.DiemCu:F2} → {diemMoi:F2} (đã lập tờ trình trình TP.ĐT duyệt BKN). {ghiChu}".Trim();
            var unlockApp = new ApprovalRequestDto
            {
                MaToTrinh = ++_nextApprovalId, LoaiToTrinh = "Điều chỉnh điểm",
                TieuDe = $"Mở khóa điều chỉnh điểm từ Đơn phúc khảo #{pk.MaDonPK}",
                DoiTuong = $"{pk.MaSV} • {pk.MaLHP} (Phách {pk.SoPhachAnDanh})",
                ChiTietCu = $"CK: {pk.DiemCu:F2}", ChiTietDeXuat = $"CK: {diemMoi:F2}",
                LyDo = string.IsNullOrWhiteSpace(ghiChu) ? $"Biên bản chấm phúc khảo #{pk.MaDonPK} thay đổi điểm." : ghiChu.Trim(),
                NguoiLap = actor, MinhChungFiles = new() { $"BB_PhucKhao_{pk.MaDonPK}.pdf" },
                TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
            };
            _approvals.Insert(0, unlockApp);
            WriteAudit(actor, null, "Lập tờ trình sửa điểm từ Phúc khảo", "DON_PHUC_KHAO / TO_TRINH", $"{pk.DiemCu:F2}", $"{diemMoi:F2} (Tờ trình #{unlockApp.MaToTrinh})", pk.GhiChuKetQua);
            return Task.FromResult(ApiEnvelope<GradeAppealDto>.Ok(pk, $"Điểm phúc khảo thay đổi ({pk.DiemCu:F2} → {diemMoi:F2}): hệ thống đã tự tạo Tờ trình #{unlockApp.MaToTrinh} gửi Trưởng P.ĐT phê duyệt bất kiêm nhiệm (BR-15)."));
        }
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> CreateGradeUnlockRequestAsync(string actor, CreateGradeUnlockRequest request)
    {
        lock (_lock)
        {
            if (request.DiemDeXuat < 0m || request.DiemDeXuat > 10m || request.DiemDeXuat == request.DiemCu)
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(400, "ERR-VAL-001", "Điểm đề xuất phải trong [0.00..10.00] và khác điểm cũ."));
            if (request.FileNames.Count > 5)
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(400, "ERR-FILE-002", "Tối đa 05 tệp ảnh bài thi minh chứng cho mỗi tờ trình."));
            if (string.IsNullOrWhiteSpace(request.LyDo) || request.LyDo.Trim().Length < 10)
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(400, "ERR-VAL-001", "Vui lòng nhập lý do giải trình sửa điểm tối thiểu 10 ký tự."));

            var app = new ApprovalRequestDto
            {
                MaToTrinh = ++_nextApprovalId, LoaiToTrinh = "Điều chỉnh điểm",
                TieuDe = $"Tờ trình mở khóa sửa điểm {request.LoaiDiemSua} sau khóa sổ ({request.MaSV})",
                DoiTuong = $"{request.MaSV.Trim().ToUpperInvariant()} • {request.MaLHP.Trim().ToUpperInvariant()}",
                ChiTietCu = $"{request.LoaiDiemSua}: {request.DiemCu:F2}",
                ChiTietDeXuat = $"{request.LoaiDiemSua}: {request.DiemDeXuat:F2}",
                LyDo = request.LyDo.Trim(), NguoiLap = actor,
                MinhChungFiles = request.FileNames.Any() ? request.FileNames : new() { "anh_baithi_minhchung.jpg" },
                TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
            };
            _approvals.Insert(0, app);
            WriteAudit(actor, null, "Lập Tờ trình Mở khóa sửa điểm", "TO_TRINH_PHE_DUYET", app.ChiTietCu, app.ChiTietDeXuat, app.LyDo);
            return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã tạo Tờ trình mở khóa sửa điểm #{app.MaToTrinh} gửi Trưởng Phòng Đào tạo duyệt bất kiêm nhiệm.", 201));
        }
    }

    // ==================== APPROVALS ====================
    public Task<ApiEnvelope<List<ApprovalRequestDto>>> GetApprovalsAsync(string? filterStage)
    {
        lock (_lock)
        {
            var q = _approvals.AsEnumerable();
            if (!string.IsNullOrWhiteSpace(filterStage) && filterStage != "ALL")
                q = q.Where(a => a.TrangThai == filterStage);
            return Task.FromResult(ApiEnvelope<List<ApprovalRequestDto>>.Ok(q.ToList()));
        }
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalTpdtAsync(string actor, int maToTrinh, string action, string yKien)
    {
        lock (_lock)
        {
            var app = _approvals.FirstOrDefault(a => a.MaToTrinh == maToTrinh);
            if (app == null) return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy tờ trình."));
            if (app.NguoiLap.Equals(actor, StringComparison.OrdinalIgnoreCase))
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(403, "ERR-RBAC-002", "Người lập tờ trình không được phép tự phê duyệt tờ trình của chính mình (BR-02/08/15)."));

            app.NguoiDuyetTPDT = actor;
            if (action == "REJECT" || action == "RETURN")
            {
                app.TrangThai = action == "RETURN" ? "Trả lại bổ sung" : "Từ chối / Trả lại";
                WriteAudit(app.NguoiLap, actor, $"{(action == "RETURN" ? "Trả lại" : "Từ chối")} tờ trình {app.LoaiToTrinh}", "TO_TRINH_PHE_DUYET", "Chờ duyệt", app.TrangThai, yKien);
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã {(action == "RETURN" ? "trả lại" : "từ chối")} tờ trình #{maToTrinh}."));
            }

            if (action == "APPROVE_SPECIAL_OPEN")
            {
                foreach (var s in _sections.Where(x => app.DoiTuong.Contains(x.MaLHP))) s.TrangThaiLHP = "Mở đăng ký";
                app.TrangThai = "Trưởng P.ĐT đã duyệt (Mở đặc thù)";
                WriteAudit(app.NguoiLap, actor, "Duyệt mở lớp đặc thù", "LOP_HOC_PHAN / TO_TRINH", "Chờ duyệt hủy", "Mở đăng ký (Đặc thù)", string.IsNullOrWhiteSpace(yKien) ? app.LyDo : yKien);
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã phê duyệt Mở đặc thù cho tờ trình #{maToTrinh} (lớp quay về Mở đăng ký)."));
            }

            if (app.LoaiToTrinh == "Điều chỉnh trạng thái SV")
            {
                var sv = _students.FirstOrDefault(s => s.MaSV == app.DoiTuong.Split(' ')[0]);
                if (sv != null) sv.TrangThaiHocVu = app.ChiTietDeXuat;
                app.TrangThai = "Trưởng P.ĐT đã duyệt";
            }
            else if (app.LoaiToTrinh.Contains("Hủy lớp"))
            {
                foreach (var sec in _sections.Where(x => app.DoiTuong.Contains(x.MaLHP)))
                {
                    sec.TrangThaiLHP = "Đã hủy";
                    if (app.LoaiToTrinh == "Hủy lớp sau chốt sổ")
                    {
                        _refunds.Insert(0, new RefundRequestDto { MaPhieuHoan = 700 + _refunds.Count + 1, MaSV = "DH52302228", HoTenSV = "Trần Hoàng Tuấn", MaLHPBiHuy = sec.MaLHP, SoTienHoan = sec.SoTinChi * 650000m, TrangThai = "Chờ Kế toán xử lý" });
                    }
                }
                app.TrangThai = "Trưởng P.ĐT đã duyệt";
            }
            else if (app.LoaiToTrinh == "Điều chỉnh điểm")
            {
                var pk = _gradeAppeals.FirstOrDefault(a => app.TieuDe.Contains($"#{a.MaDonPK}") || app.DoiTuong.Contains(a.MaSV));
                if (pk != null && pk.TrangThaiPK == "Chờ chấm phúc khảo") pk.TrangThaiPK = "Hoàn tất – Đã điều chỉnh điểm";
                app.TrangThai = "Trưởng P.ĐT đã duyệt";
            }
            else if (app.LoaiToTrinh is "Quyết định Tốt nghiệp" or "Cấp Chứng chỉ nội bộ" or "Buộc thôi học" or "Học bổng Khuyến khích học tập")
            {
                if (app.LoaiToTrinh == "Quyết định Tốt nghiệp")
                {
                    foreach (var g in _gradEvals.Where(x => x.DuDieuKien))
                    {
                        var sv = _students.FirstOrDefault(s => s.MaSV == g.MaSV);
                        if (sv != null && sv.TrangThaiHocVu != "Đã tốt nghiệp") sv.TrangThaiHocVu = "Đủ điều kiện tốt nghiệp";
                    }
                }
                app.TrangThai = "Chờ Ban Giám hiệu phê duyệt";
            }
            else
            {
                app.TrangThai = "Trưởng P.ĐT đã duyệt";
            }

            WriteAudit(app.NguoiLap, actor, $"TP.ĐT duyệt: {app.LoaiToTrinh}", "TO_TRINH_PHE_DUYET", app.ChiTietCu, app.ChiTietDeXuat, string.IsNullOrWhiteSpace(yKien) ? app.LyDo : yKien);
            return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã phê duyệt tờ trình #{maToTrinh} (Trạng thái: {app.TrangThai}) và ghi AUDIT_LOG."));
        }
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> DecideApprovalBghAsync(string actor, int maToTrinh, bool approve, string soQuyetDinh, string yKien)
    {
        lock (_lock)
        {
            var app = _approvals.FirstOrDefault(a => a.MaToTrinh == maToTrinh);
            if (app == null) return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy tờ trình."));
            app.NguoiDuyetBGH = actor;
            if (!approve)
            {
                app.TrangThai = "Từ chối / Trả lại";
                WriteAudit(app.NguoiLap, actor, "Ban Giám hiệu trả lại tờ trình", "TO_TRINH_PHE_DUYET", "Chờ BGH duyệt", "Từ chối", yKien);
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã trả lại tờ trình #{maToTrinh}."));
            }
            app.SoQuyetDinh = string.IsNullOrWhiteSpace(soQuyetDinh) ? "QD-STU-2027-01" : soQuyetDinh.Trim();
            app.TrangThai = "Đã ban hành Quyết định";
            if (app.LoaiToTrinh == "Quyết định Tốt nghiệp")
            {
                foreach (var sv in _students.Where(s => s.TrangThaiHocVu == "Đủ điều kiện tốt nghiệp"))
                    sv.TrangThaiHocVu = "Đã tốt nghiệp";
                EvaluateGraduationRowsInternal(2027, "DOT_TN_2027_01");
            }
            else if (app.LoaiToTrinh == "Cấp Chứng chỉ nội bộ")
            {
                foreach (var ic in _internalCerts.Where(c => c.TrangThaiCC != "Đã cấp phát"))
                    ic.TrangThaiCC = "Đã cấp phát";
            }
            WriteAudit(app.NguoiLap, actor, $"Ban Giám hiệu ký {app.SoQuyetDinh}", "TO_TRINH_PHE_DUYET", "Chờ BGH phê duyệt", $"Đã ban hành {app.SoQuyetDinh}", string.IsNullOrWhiteSpace(yKien) ? app.LyDo : yKien);
            return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã ban hành Quyết định {app.SoQuyetDinh} thành công và lưu nhật ký kiểm toán."));
        }
    }

    // ==================== CTSV ====================
    public Task<ApiEnvelope<CtsvViewModel>> GetCtsvDataAsync()
    {
        lock (_lock) return Task.FromResult(ApiEnvelope<CtsvViewModel>.Ok(new CtsvViewModel
        {
            PeriodConfig = _drlPeriodConfig,
            DisciplineList = _disciplineList.ToList(),
            DrlQueue = _drlQueue.ToList(),
            BhytQueue = _bhytQueue.ToList(),
            PolicyExemptions = _policyExemptions.ToList(),
            Activities = _ctsvActivities.ToList()
        }));
    }

    public Task<ApiEnvelope<DrlPeriodConfigDto>> SaveDrlPeriodConfigAsync(string actor, DrlPeriodConfigDto config)
    {
        lock (_lock)
        {
            _drlPeriodConfig.MaHocKy = config.MaHocKy;
            _drlPeriodConfig.HanCuTru = config.HanCuTru;
            _drlPeriodConfig.HanCap1SV = config.HanCap1SV;
            _drlPeriodConfig.HanCap2CVHT = config.HanCap2CVHT;
            _drlPeriodConfig.HanCap3CTSV = config.HanCap3CTSV;
            WriteAudit(actor, null, "Cấu hình hạn Cư trú & 3 cấp ĐRL", "NAM_HOC_HOC_KY", config.MaHocKy, $"Cư trú: {config.HanCuTru} | C1-C2-C3: {config.HanCap1SV}/{config.HanCap2CVHT}/{config.HanCap3CTSV}", "Cập nhật MocDKHP_DRL_JSON.");
            return Task.FromResult(ApiEnvelope<DrlPeriodConfigDto>.Ok(_drlPeriodConfig, $"Đã lưu mốc thời hạn khai báo cư trú và 3 cấp ĐRL cho học kỳ {config.MaHocKy}."));
        }
    }

    public Task<ApiEnvelope<int>> InitFloor70Async(string actor, string maHocKy)
    {
        lock (_lock)
        {
            _drlPeriodConfig.DaKhoiTaoSan70 = true;
            WriteAudit(actor, null, "Khởi tạo Điểm sàn 70đ đầu kỳ", "PHIEU_DIEM_REN_LUYEN", maHocKy, $"Khởi tạo {_students.Count} phiếu (DiemSan = 70)", "BR-17 Điểm sàn đầu kỳ.");
            return Task.FromResult(ApiEnvelope<int>.Ok(_students.Count, $"Đã khởi tạo điểm sàn 70 điểm học kỳ {maHocKy} cho {_students.Count} sinh viên."));
        }
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportDisciplineResultsAsync(string actor, string fileName, List<(string MaSV, bool Shcd, bool KhamSk)> rows)
    {
        lock (_lock)
        {
            var res = new ImportPartialResultDto { FileName = fileName, TotalRows = rows.Count };
            for (int i = 0; i < rows.Count; i++)
            {
                var (maSv, shcd, sk) = rows[i];
                var d = _disciplineList.FirstOrDefault(x => x.MaSV.Equals(maSv, StringComparison.OrdinalIgnoreCase));
                if (d == null)
                {
                    res.ErrorRows++;
                    res.Errors.Add(new ImportErrorRowDto { RowNumber = i + 2, MaSV = maSv, ErrorCode = "ERR-NOTFOUND-001", Reason = $"Không tìm thấy phiếu ĐRL đầu kỳ của sinh viên {maSv}." });
                    continue;
                }
                d.KqSHCD = shcd;
                d.KqKhamSK = sk;
                var drl = _drlQueue.FirstOrDefault(q => q.MaSV.Equals(maSv, StringComparison.OrdinalIgnoreCase));
                if (drl != null) drl.Muc2_NoiQuy = Math.Max(0, 25 - d.DiemTruMuc2);
                res.SuccessRows++;
            }
            WriteAudit(actor, null, "Import Excel (.xlsx) SHCD & Khám SK", "PHIEU_DIEM_REN_LUYEN", "-", $"Cập nhật: {res.SuccessRows}, Lỗi: {res.ErrorRows}", fileName);
            return Task.FromResult(ApiEnvelope<ImportPartialResultDto>.Ok(res, $"Đã nạp kết quả SHCD & Khám sức khỏe ({res.SuccessRows}/{res.TotalRows} hợp lệ) và tự động tính điểm trừ Mục 2."));
        }
    }

    public Task<ApiEnvelope<BhytQueueDto>> DecideBhytAsync(string actor, int maHoSo, bool approve, string? lyDoTuChoi)
    {
        lock (_lock)
        {
            var item = _bhytQueue.FirstOrDefault(b => b.MaHoSoBHYT == maHoSo);
            if (item == null) return Task.FromResult(ApiEnvelope<BhytQueueDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy hồ sơ BHYT."));
            if (!approve && string.IsNullOrWhiteSpace(lyDoTuChoi))
                return Task.FromResult(ApiEnvelope<BhytQueueDto>.Fail(400, "ERR-VAL-001", "Vui lòng nhập lý do từ chối thẻ BHYT."));
            item.TrangThai = approve ? "Hợp lệ – Đã miễn thu" : "Từ chối";
            item.LyDoTuChoi = approve ? null : lyDoTuChoi?.Trim();
            if (approve)
            {
                var debt = _debts.FirstOrDefault(d => d.MaSV == item.MaSV);
                if (debt != null) debt.PhiBHYT = 0m;
            }
            WriteAudit(actor, null, "Duyệt hồ sơ thẻ BHYT", "PHIEU_DIEM_REN_LUYEN / CONG_NO_HOC_KY", "Chờ CTSV duyệt", item.TrangThai, $"Sinh viên {item.MaSV} {(item.LyDoTuChoi != null ? "• " + item.LyDoTuChoi : "")}");
            return Task.FromResult(ApiEnvelope<BhytQueueDto>.Ok(item, approve ? $"Đã duyệt miễn thu BHYT cho sinh viên {item.MaSV} và tự động trừ khoản BHYT trên công nợ." : $"Đã từ chối hồ sơ thẻ BHYT của sinh viên {item.MaSV}."));
        }
    }

    public Task<ApiEnvelope<PolicyExemptionDto>> ApplyPolicyExemptionAsync(string actor, string maSV, string dienChinhSach, decimal phanTramMienGiam, string lyDo)
    {
        lock (_lock)
        {
            var sv = _students.FirstOrDefault(s => s.MaSV.Equals(maSV.Trim(), StringComparison.OrdinalIgnoreCase));
            if (sv == null) return Task.FromResult(ApiEnvelope<PolicyExemptionDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy sinh viên."));
            if (phanTramMienGiam <= 0m || phanTramMienGiam > 100m)
                return Task.FromResult(ApiEnvelope<PolicyExemptionDto>.Fail(400, "ERR-VAL-001", "Tỷ lệ miễn giảm chính sách phải trong khoảng (0..100%]."));

            var debt = _debts.FirstOrDefault(d => d.MaSV == sv.MaSV);
            decimal baseTuition = debt?.HocPhiTC ?? 9750000m;
            decimal amount = Math.Round(baseTuition * phanTramMienGiam / 100m, 0);
            if (debt != null) debt.TienMienGiam = amount;
            var tx = _vietQrQueue.FirstOrDefault(t => t.MaSV == sv.MaSV && t.TrangThai == "Chờ đối soát");
            if (tx != null) tx.CongNoHienTai = Math.Max(0, tx.CongNoHienTai - amount);

            var ex = new PolicyExemptionDto
            {
                Id = ++_nextExemptionId, MaSV = sv.MaSV, HoTenSV = sv.HoTen, MaLopHC = sv.MaLopHC,
                DienChinhSach = string.IsNullOrWhiteSpace(dienChinhSach) ? "Diện chính sách" : dienChinhSach.Trim(),
                PhanTramMienGiam = phanTramMienGiam, SoTienGiam = amount, LyDo = lyDo.Trim(),
                NguoiDuyetCTSV = actor, NgayDuyet = DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("dd/MM/yyyy")
            };
            _policyExemptions.Insert(0, ex);
            WriteAudit(actor, null, "CTSV duyệt Miễn giảm chính sách", "CONG_NO_HOC_KY", sv.MaSV, $"-{phanTramMienGiam:F0}% ({amount:N0} đ)", $"{ex.DienChinhSach} • {lyDo}");
            return Task.FromResult(ApiEnvelope<PolicyExemptionDto>.Ok(ex, $"Phòng CTSV đã duyệt miễn giảm {phanTramMienGiam:F0}% ({amount:N0} đ) cho SV {sv.HoTen} và đồng bộ sang Công nợ học kỳ.", 201));
        }
    }

    public Task<ApiEnvelope<DrlLevel3Dto>> LockDrlLevel3Async(string actor, int maPhieuDRL, int diemChot)
    {
        lock (_lock)
        {
            var item = _drlQueue.FirstOrDefault(d => d.MaPhieuDRL == maPhieuDRL);
            if (item == null) return Task.FromResult(ApiEnvelope<DrlLevel3Dto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy phiếu điểm rèn luyện."));
            if (item.TrangThaiDRL != "Chờ CTSV chốt")
                return Task.FromResult(ApiEnvelope<DrlLevel3Dto>.Fail(409, "ERR-CTSV-001", $"Phiếu #{maPhieuDRL} chưa hoàn tất bước duyệt Cấp 2 của Cố vấn học tập."));
            diemChot = Math.Clamp(diemChot, 0, 100);
            item.DiemC3 = diemChot;
            item.XepLoai = diemChot >= 90 ? "Xuất sắc" : diemChot >= 80 ? "Tốt" : diemChot >= 65 ? "Khá" : diemChot >= 50 ? "Trung bình" : diemChot >= 35 ? "Yếu" : "Kém";
            item.TrangThaiDRL = "Đã chốt cấp Trường";
            WriteAudit(actor, null, "Chốt Điểm rèn luyện cấp Trường", "PHIEU_DIEM_REN_LUYEN", $"C2: {item.DiemC2}", $"C3: {diemChot} ({item.XepLoai})", $"Sinh viên {item.MaSV}");
            return Task.FromResult(ApiEnvelope<DrlLevel3Dto>.Ok(item, $"Đã chốt ĐRL cấp Trường cho {item.HoTenSV}: {diemChot} điểm – {item.XepLoai}."));
        }
    }

    public Task<ApiEnvelope<int>> LockAllDrlLevel3Async(string actor, string maHocKy)
    {
        lock (_lock)
        {
            int count = 0;
            foreach (var item in _drlQueue.Where(d => d.TrangThaiDRL == "Chờ CTSV chốt"))
            {
                int diem = Math.Clamp(item.DiemC2 ?? item.DiemC1, 0, 100);
                item.DiemC3 = diem;
                item.XepLoai = diem >= 90 ? "Xuất sắc" : diem >= 80 ? "Tốt" : diem >= 65 ? "Khá" : diem >= 50 ? "Trung bình" : diem >= 35 ? "Yếu" : "Kém";
                item.TrangThaiDRL = "Đã chốt cấp Trường";
                count++;
            }
            if (count == 0) return Task.FromResult(ApiEnvelope<int>.Fail(409, "ERR-CTSV-001", "Không có phiếu nào đang ở trạng thái Chờ CTSV chốt (các phiếu chưa qua C2 không thể chốt vượt cấp)."));
            WriteAudit(actor, null, "Chốt hàng loạt ĐRL Cấp 3", "PHIEU_DIEM_REN_LUYEN", maHocKy, $"Đã chốt {count} phiếu hợp lệ", "BR-18 đúng thứ tự C1→C2→C3.");
            return Task.FromResult(ApiEnvelope<int>.Ok(count, $"Đã chốt ĐRL cấp Trường hàng loạt cho {count} phiếu đã qua duyệt Cấp 2 CVHT."));
        }
    }

    public Task<ApiEnvelope<CtsvActivityDto>> CreateCtsvActivityAsync(string actor, string maHD, string tenHD, string ngayTC, int diemM3, decimal ngayCTXH)
    {
        lock (_lock)
        {
            var act = new CtsvActivityDto { MaHoatDong = maHD.Trim().ToUpperInvariant(), TenHoatDong = tenHD.Trim(), NgayToChuc = ngayTC, DiemCongM3 = diemM3, SoNgayCTXH = ngayCTXH, SoSvThamGia = 0 };
            _ctsvActivities.Insert(0, act);
            WriteAudit(actor, null, "Tạo hoạt động phong trào", "HOAT_DONG_CTSV", "-", $"{act.MaHoatDong} (+{diemM3}đ, +{ngayCTXH} ngày)", act.TenHoatDong);
            return Task.FromResult(ApiEnvelope<CtsvActivityDto>.Ok(act, $"Đã tạo hoạt động {act.TenHoatDong}.", 201));
        }
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportActivityParticipantsAsync(string actor, string maHoatDong, string fileName, List<string> maSvList)
    {
        lock (_lock)
        {
            var act = _ctsvActivities.FirstOrDefault(a => a.MaHoatDong == maHoatDong);
            if (act == null) return Task.FromResult(ApiEnvelope<ImportPartialResultDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy hoạt động CTXH."));
            var res = new ImportPartialResultDto { FileName = fileName, TotalRows = maSvList.Count };
            for (int i = 0; i < maSvList.Count; i++)
            {
                var maSv = (maSvList[i] ?? "").Trim().ToUpperInvariant();
                var sv = _students.FirstOrDefault(s => s.MaSV.Equals(maSv, StringComparison.OrdinalIgnoreCase));
                if (sv == null)
                {
                    res.ErrorRows++;
                    res.Errors.Add(new ImportErrorRowDto { RowNumber = i + 2, MaSV = maSv, ErrorCode = "ERR-NOTFOUND-001", Reason = "Mã sinh viên không tồn tại." });
                    continue;
                }
                string pk = $"{maHoatDong}|{sv.MaSV}";
                if (!_activityParticipants.Add(pk))
                {
                    res.SkippedDuplicates++;
                    continue;
                }
                sv.TongNgayCTXH += act.SoNgayCTXH;
                var d = _disciplineList.FirstOrDefault(x => x.MaSV == sv.MaSV);
                if (d != null) d.DiemCongMuc3 = Math.Min(20, d.DiemCongMuc3 + act.DiemCongM3);
                act.SoSvThamGia++;
                res.SuccessRows++;
            }
            EvaluateGraduationRowsInternal(2027, "DOT_TN_2027_01");
            WriteAudit(actor, null, "Import Excel (.xlsx) SV tham gia HĐ CTXH", "THAM_GIA_HOAT_DONG", maHoatDong, $"Cộng mới: {res.SuccessRows}, Bỏ qua trùng PK: {res.SkippedDuplicates}, Lỗi: {res.ErrorRows}", fileName);
            return Task.FromResult(ApiEnvelope<ImportPartialResultDto>.Ok(res, $"Đã nạp danh sách tham gia {maHoatDong}: cộng mới {res.SuccessRows} SV (trần M3 20đ), bỏ qua {res.SkippedDuplicates} dòng trùng PK (BR-19), {res.ErrorRows} dòng lỗi."));
        }
    }

    // ==================== GRADUATION, THESIS, CERTS & ACADEMIC EVAL ====================
    public Task<ApiEnvelope<GraduationViewModel>> GetGraduationDataAsync(int namXetTN, string maDotXetTN)
    {
        lock (_lock) return Task.FromResult(ApiEnvelope<GraduationViewModel>.Ok(new GraduationViewModel
        {
            NamXetTN = namXetTN,
            MaDotXetTN = maDotXetTN,
            GradEvals = _gradEvals.ToList(),
            ThesisBatches = _thesisBatches.OrderByDescending(b => b.NamToChuc).ThenBy(b => b.DotSo).ToList(),
            ThesisRegs = _thesisRegs.ToList(),
            PendingCerts = _pendingCerts.ToList(),
            InternalCerts = _internalCerts.ToList(),
            InternalCertTypes = _certCatalog.Where(c => c.LoaiCapPhat == "Nội bộ").ToList(),
            AcademicEvals = _academicEvals.ToList(),
            Semesters = _semesters.ToList()
        }));
    }

    public Task<ApiEnvelope<ThesisBatchDto>> CreateThesisBatchAsync(string actor, int namToChuc, int dotSo, string ngayMoDK, string hanNop, string ngayBaoVe)
    {
        lock (_lock)
        {
            if (dotSo < 1 || dotSo > 12)
                return Task.FromResult(ApiEnvelope<ThesisBatchDto>.Fail(400, "ERR-VAL-001", "Số đợt Khóa luận phải nằm trong khoảng từ 1 đến 12."));
            if (_thesisBatches.Any(b => b.NamToChuc == namToChuc && b.DotSo == dotSo))
                return Task.FromResult(ApiEnvelope<ThesisBatchDto>.Fail(409, "ERR-DATA-001", $"Đợt {dotSo} năm {namToChuc} đã tồn tại."));
            string defMonth = dotSo == 1 ? "05-01" : dotSo == 2 ? "11-01" : $"{dotSo:D2}-01";
            string tenDot = dotSo == 1 ? $"Đợt 1 – Tháng 5/{namToChuc}" : dotSo == 2 ? $"Đợt 2 – Tháng 11/{namToChuc}" : $"Đợt {dotSo} bổ sung/{namToChuc}";
            var batch = new ThesisBatchDto
            {
                MaKhoaLuan = ++_nextThesisBatchId, NamToChuc = namToChuc, DotSo = dotSo,
                NgayMoMacDinh = defMonth, TenDot = tenDot,
                NgayMoDKDeTai = string.IsNullOrWhiteSpace(ngayMoDK) ? $"01/{(dotSo == 1 ? "05" : dotSo == 2 ? "11" : dotSo.ToString("D2"))}/{namToChuc}" : ngayMoDK,
                HanNopLuanVan = hanNop, NgayBaoVeDuKien = ngayBaoVe, TrangThai = "Đang mở"
            };
            _thesisBatches.Insert(0, batch);
            WriteAudit(actor, null, "Mở Đợt Khóa luận Tốt nghiệp", "KHOA_LUAN_TOT_NGHIEP", "-", batch.TenDot, $"Độc lập học kỳ (DotSo={dotSo}).");
            return Task.FromResult(ApiEnvelope<ThesisBatchDto>.Ok(batch, $"Đã khởi tạo {batch.TenDot} thành công.", 201));
        }
    }

    public Task<ApiEnvelope<ThesisRegistrationAdminDto>> AssignThesisTopicAsync(string actor, int maKhoaLuan, string maSV, string tenDeTai, string gvhd, string gvpb, string hoiDong)
    {
        lock (_lock)
        {
            var sv = _students.FirstOrDefault(s => s.MaSV.Equals(maSV.Trim(), StringComparison.OrdinalIgnoreCase));
            if (sv == null) return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy sinh viên."));
            if (!sv.CoDatTienTN)
                return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Fail(422, "ERR-GRAD-001", $"Sinh viên {sv.MaSV} chưa đạt điều kiện Tiền tốt nghiệp, không thể giao đề tài Khóa luận (BR-20)."));
            var batch = _thesisBatches.FirstOrDefault(b => b.MaKhoaLuan == maKhoaLuan);
            if (batch == null) return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy đợt Khóa luận."));
            var reg = new ThesisRegistrationAdminDto
            {
                Id = ++_nextThesisRegId, MaKhoaLuan = maKhoaLuan, TenDot = batch.TenDot,
                MaSV = sv.MaSV, HoTenSV = sv.HoTen, TenDeTai = tenDeTai.Trim(),
                GvHuongDan = gvhd, GvPhanBien = gvpb, HoiDong = string.IsNullOrWhiteSpace(hoiDong) ? "HĐ CNTT-03" : hoiDong.Trim(),
                CoChoPhepBaoVe = true, TrangThaiKhoaLuan = "Đủ điều kiện bảo vệ"
            };
            _thesisRegs.Insert(0, reg);
            WriteAudit(actor, null, "Giao đề tài & Hội đồng Khóa luận", "DANG_KY_KHOA_LUAN", "-", $"{sv.MaSV} • {batch.TenDot} • {reg.HoiDong}", tenDeTai);
            return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Ok(reg, $"Đã gán đề tài Khóa luận và Hội đồng {reg.HoiDong} cho sinh viên {sv.HoTen}.", 201));
        }
    }

    public Task<ApiEnvelope<ThesisRegistrationAdminDto>> GradeAndLockThesisAsync(string actor, int regId, decimal diemGVHD, decimal diemGVPB, decimal diemHoiDong, bool lockNow)
    {
        lock (_lock)
        {
            var reg = _thesisRegs.FirstOrDefault(r => r.Id == regId);
            if (reg == null) return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy hồ sơ đăng ký Khóa luận."));
            if (reg.CoChoPhepBaoVe != true)
                return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Fail(422, "ERR-GRAD-001", "Sinh viên chưa được GVHD xác nhận cho phép bảo vệ (CoChoPhepBaoVe != 1)."));
            if (diemGVHD < 0 || diemGVHD > 10 || diemGVPB < 0 || diemGVPB > 10 || diemHoiDong < 0 || diemHoiDong > 10)
                return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Fail(400, "ERR-VAL-001", "Điểm 3 thành phần phải trong khoảng [0.00..10.00]."));

            // Tỷ trọng mẫu chuẩn = 100%: GVHD 30% + GVPB 30% + Hội đồng 40%
            var raw = (diemGVHD * 30m + diemGVPB * 30m + diemHoiDong * 40m) / 100m;
            var rounded = RoundHalfUp1(raw);
            var (chu, he4) = ConvertGradeScale(rounded);
            reg.DiemGVHD = diemGVHD;
            reg.DiemGVPB = diemGVPB;
            reg.DiemHoiDong = diemHoiDong;
            reg.DiemTongKetKL = rounded;
            reg.DiemChu = chu;
            reg.DiemHe4 = he4;
            if (lockNow) reg.TrangThaiKhoaLuan = "Đã khóa điểm bảo vệ";

            WriteAudit(actor, null, lockNow ? "Khóa sổ điểm bảo vệ Khóa luận" : "Cập nhật 3 đầu điểm Khóa luận", "DANG_KY_KHOA_LUAN", reg.MaSV, $"HD:{diemGVHD}/PB:{diemGVPB}/HĐ:{diemHoiDong} → TK {rounded:F1} ({chu} / {he4:F1})", reg.TrangThaiKhoaLuan);
            return Task.FromResult(ApiEnvelope<ThesisRegistrationAdminDto>.Ok(reg, $"Đã tính điểm Khóa luận (BR-14): {rounded:F1} ({chu}) • Trạng thái: {reg.TrangThaiKhoaLuan}."));
        }
    }

    public Task<ApiEnvelope<List<GraduationEvalRowDto>>> RunGraduationEvaluationBatchAsync(string actor, int namXetTN, string maDotXetTN)
    {
        lock (_lock)
        {
            EvaluateGraduationRowsInternal(namXetTN, maDotXetTN);
            WriteAudit(actor, null, "Chạy Xét Công nhận Tốt nghiệp", "HO_SO_XET_TOT_NGHIEP", "-", $"{maDotXetTN} ({namXetTN}): {_gradEvals.Count(x => x.DuDieuKien)}/{_gradEvals.Count} đạt", "Đối chiếu 4 điều kiện động theo CTK từng niên khóa.");
            return Task.FromResult(ApiEnvelope<List<GraduationEvalRowDto>>.Ok(_gradEvals.ToList(), $"Đã hoàn tất xét tốt nghiệp đợt {maDotXetTN} ({namXetTN}): {_gradEvals.Count(x => x.DuDieuKien)}/{_gradEvals.Count} sinh viên đạt đủ 4 điều kiện."));
        }
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> SubmitGraduationApprovalAsync(string actor, int namXetTN, string maDotXetTN)
    {
        lock (_lock)
        {
            int passCount = _gradEvals.Count(x => x.DuDieuKien);
            if (passCount == 0)
                return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Fail(422, "ERR-VAL-001", "Không có sinh viên nào đạt đủ 4/4 điều kiện để lập Tờ trình Tốt nghiệp."));
            var app = new ApprovalRequestDto
            {
                MaToTrinh = ++_nextApprovalId, LoaiToTrinh = "Quyết định Tốt nghiệp",
                TieuDe = $"Tờ trình Công nhận Tốt nghiệp Đợt {maDotXetTN} (Năm {namXetTN})",
                DoiTuong = $"{passCount} sinh viên đạt đủ 4/4 điều kiện (đối chiếu động theo CTK)",
                ChiTietCu = "Chờ thẩm định tốt nghiệp", ChiTietDeXuat = "Đủ ĐK tốt nghiệp → BGH ký QĐ Đã tốt nghiệp",
                LyDo = $"Tổng hợp kết quả chạy xét tự động đợt {maDotXetTN} (đã lưu chụp NguongApDungJSON).",
                NguoiLap = actor, MinhChungFiles = new() { $"BM-GRAD-01_{maDotXetTN}.xlsx" },
                TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
            };
            _approvals.Insert(0, app);
            WriteAudit(actor, null, "Lập Tờ trình Công nhận Tốt nghiệp", "TO_TRINH_PHE_DUYET", maDotXetTN, $"Tờ trình #{app.MaToTrinh} ({passCount} SV)", "Trình 2 cấp TP.ĐT → BGH.");
            return Task.FromResult(ApiEnvelope<ApprovalRequestDto>.Ok(app, $"Đã lập Tờ trình Công nhận Tốt nghiệp #{app.MaToTrinh} ({passCount} SV đạt 4/4 ĐK) gửi Trưởng P.ĐT thẩm định.", 201));
        }
    }

    public Task<ApiEnvelope<PendingCertificateDto>> VerifyCertificateAsync(string actor, int maCC, bool approve, string? lyDoTuChoi)
    {
        lock (_lock)
        {
            var cc = _pendingCerts.FirstOrDefault(c => c.MaCC_SV == maCC);
            if (cc == null) return Task.FromResult(ApiEnvelope<PendingCertificateDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy hồ sơ chứng chỉ."));
            cc.TrangThaiCC = approve ? "Hợp lệ" : "Từ chối";
            cc.LyDoTuChoi = approve ? null : lyDoTuChoi;
            EvaluateGraduationRowsInternal(2027, "DOT_TN_2027_01");
            WriteAudit(actor, null, "Hậu kiểm chứng chỉ chuẩn đầu ra", "CHUNG_CHI_SINH_VIEN", "Chờ duyệt", cc.TrangThaiCC, $"{cc.MaSV} – {cc.TenChungChi}");
            return Task.FromResult(ApiEnvelope<PendingCertificateDto>.Ok(cc, approve ? $"Đã xác nhận hợp lệ chứng chỉ {cc.TenChungChi} cho sinh viên {cc.MaSV}." : $"Đã từ chối hồ sơ chứng chỉ của sinh viên {cc.MaSV}."));
        }
    }

    public Task<ApiEnvelope<InternalCertificateIssueDto>> IssueInternalCertificateAsync(string actor, string maSV, string maLoaiCC, string soHieuChungChi)
    {
        lock (_lock)
        {
            var sv = _students.FirstOrDefault(s => s.MaSV.Equals(maSV.Trim(), StringComparison.OrdinalIgnoreCase));
            var ccType = _certCatalog.FirstOrDefault(c => c.MaLoaiCC == maLoaiCC && c.LoaiCapPhat == "Nội bộ");
            if (sv == null || ccType == null)
                return Task.FromResult(ApiEnvelope<InternalCertificateIssueDto>.Fail(404, "ERR-NOTFOUND-001", "Sinh viên hoặc loại chứng chỉ nội bộ không hợp lệ."));

            var issued = new InternalCertificateIssueDto
            {
                MaCC_SV = ++_nextInternalCertId, MaSV = sv.MaSV, HoTenSV = sv.HoTen,
                MaLoaiCC = ccType.MaLoaiCC, TenChungChi = ccType.TenChungChi,
                SoHieuChungChi = soHieuChungChi.Trim().ToUpperInvariant(),
                NgayCap = DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)).ToString("dd/MM/yyyy"),
                TrangThaiCC = "Chờ TP.ĐT thẩm định"
            };
            _internalCerts.Insert(0, issued);

            var app = new ApprovalRequestDto
            {
                MaToTrinh = ++_nextApprovalId, LoaiToTrinh = "Cấp Chứng chỉ nội bộ",
                TieuDe = $"Sổ cấp phát chứng chỉ nội bộ {ccType.TenChungChi} ({sv.MaSV})",
                DoiTuong = $"{sv.MaSV} – {sv.HoTen} • Số hiệu {issued.SoHieuChungChi}",
                ChiTietCu = "Chờ duyệt cấp phát", ChiTietDeXuat = "Đã cấp phát (Đạt ĐK4 tốt nghiệp)",
                LyDo = "Lập sổ cấp phát chứng chỉ nội bộ trình 2 cấp TP.ĐT → BGH (UC-40).",
                NguoiLap = actor, TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
            };
            _approvals.Insert(0, app);
            WriteAudit(actor, null, "Lập Sổ cấp phát Chứng chỉ nội bộ", "CHUNG_CHI_SINH_VIEN / TO_TRINH", "-", $"{sv.MaSV} • {issued.SoHieuChungChi}", $"Tờ trình #{app.MaToTrinh}");
            return Task.FromResult(ApiEnvelope<InternalCertificateIssueDto>.Ok(issued, $"Đã lập sổ cấp chứng chỉ nội bộ ({issued.SoHieuChungChi}) và tạo Tờ trình #{app.MaToTrinh} trình 2 cấp TP.ĐT → BGH.", 201));
        }
    }

    public Task<ApiEnvelope<AcademicEvalSummaryDto>> RunAcademicEvaluationAsync(string actor, string maLoai, string? maHocKy, bool createApproval)
    {
        lock (_lock)
        {
            var sem = _semesters.FirstOrDefault(s => s.MaHocKy == maHocKy);
            if (maLoai != "PRE_GRADUATION" && sem != null && sem.LoaiKy == "Hè")
                return Task.FromResult(ApiEnvelope<AcademicEvalSummaryDto>.Fail(422, "ERR-VAL-001", "Cảnh báo học vụ, Buộc thôi học và Học bổng CHỈ được chạy trên Học kỳ Chính (không chạy Học kỳ Hè – BR-20)."));

            var item = _academicEvals.FirstOrDefault(x => x.MaLoai == maLoai || x.LoaiXet == maLoai) ?? _academicEvals.First();
            item.LanChayCuoi = NowVn();
            if (maLoai != "PRE_GRADUATION" && !string.IsNullOrWhiteSpace(maHocKy))
                item.PhamVi = $"{maHocKy} (Học kỳ Chính)";

            if (createApproval)
            {
                var app = new ApprovalRequestDto
                {
                    MaToTrinh = ++_nextApprovalId, LoaiToTrinh = item.LoaiXet,
                    TieuDe = $"Tờ trình phê duyệt danh sách {item.LoaiXet} ({item.PhamVi})",
                    DoiTuong = $"{item.SoLuongDat} sinh viên đủ tiêu chí",
                    ChiTietCu = "Kết quả quét tự động", ChiTietDeXuat = item.CapDuyet,
                    LyDo = $"Chạy xét tự động theo BR-20 ({string.Join("; ", item.PreviewStudents.Take(2))}).",
                    NguoiLap = actor, MinhChungFiles = new() { $"BM-GRAD-01_{item.MaLoai}.xlsx" },
                    TrangThai = "Chờ Trưởng P.ĐT duyệt", CreatedAt = NowVn()
                };
                _approvals.Insert(0, app);
                WriteAudit(actor, null, $"Lập tờ trình {item.LoaiXet}", "TO_TRINH_PHE_DUYET", "-", $"Tờ trình #{app.MaToTrinh} ({item.SoLuongDat} SV)", item.PhamVi);
                return Task.FromResult(ApiEnvelope<AcademicEvalSummaryDto>.Ok(item, $"Đã chạy xét \"{item.LoaiXet}\" ({item.SoLuongDat} SV) và lập Tờ trình #{app.MaToTrinh} gửi Trưởng P.ĐT."));
            }

            WriteAudit(actor, null, $"Chạy xét tự động: {item.LoaiXet}", "SINH_VIEN", "-", $"{item.SoLuongDat} sinh viên", item.PhamVi);
            return Task.FromResult(ApiEnvelope<AcademicEvalSummaryDto>.Ok(item, $"Đã hoàn tất quét \"{item.LoaiXet}\" ({item.PhamVi}): tìm thấy {item.SoLuongDat} sinh viên."));
        }
    }

    // ==================== SYSTEM ADMIN ====================
    public Task<ApiEnvelope<SystemAdminViewModel>> GetSystemAdminDataAsync(string? auditKeyword = null, string? auditAction = null)
    {
        lock (_lock)
        {
            SyncPendingProvisions();
            var logs = _auditLogs.AsEnumerable();
            if (!string.IsNullOrWhiteSpace(auditKeyword))
            {
                var kw = auditKeyword.Trim();
                logs = logs.Where(l => l.NguoiThucHien.Contains(kw, StringComparison.OrdinalIgnoreCase)
                    || (l.NguoiPheDuyet?.Contains(kw, StringComparison.OrdinalIgnoreCase) ?? false)
                    || l.BangTacDong.Contains(kw, StringComparison.OrdinalIgnoreCase)
                    || l.DuLieuMoi.Contains(kw, StringComparison.OrdinalIgnoreCase)
                    || l.LyDo.Contains(kw, StringComparison.OrdinalIgnoreCase));
            }
            if (!string.IsNullOrWhiteSpace(auditAction) && auditAction != "ALL")
                logs = logs.Where(l => l.BangTacDong.Contains(auditAction, StringComparison.OrdinalIgnoreCase) || l.NghiepVu.Contains(auditAction, StringComparison.OrdinalIgnoreCase));

            return Task.FromResult(ApiEnvelope<SystemAdminViewModel>.Ok(new SystemAdminViewModel
            {
                PendingAccounts = _pendingProvisions.ToList(),
                Staffs = _staffs.ToList(),
                Lecturers = _lecturers.ToList(),
                Roles = _roles.ToList(),
                AllPermissions = _allPermissions.ToList(),
                AuditLogs = logs.ToList(),
                MigrationLocked = _migrationLocked,
                CpaReconciled = _cpaReconciled,
                TpdtApprovedMigration = _tpdtApprovedMigration,
                SoBienBanNghiemThu = _soBienBanNghiemThu,
                MigrationSteps = _migrationSteps.ToList(),
                Backups = _backups.ToList()
            }));
        }
    }

    public Task<ApiEnvelope<int>> BulkProvisionAccountsAsync(string actor, string? doiTuongFilter)
    {
        lock (_lock)
        {
            int count = 0;
            if (string.IsNullOrWhiteSpace(doiTuongFilter) || doiTuongFilter == "ALL" || doiTuongFilter == "Sinh viên")
            {
                foreach (var sv in _students.Where(s => s.TrangThaiTaiKhoan != "Đang hoạt động")) { sv.TrangThaiTaiKhoan = "Đang hoạt động"; count++; }
            }
            if (string.IsNullOrWhiteSpace(doiTuongFilter) || doiTuongFilter == "ALL" || doiTuongFilter == "Giảng viên")
            {
                foreach (var gv in _lecturers.Where(g => g.TrangThaiTaiKhoan != "Đang hoạt động")) { gv.TrangThaiTaiKhoan = "Đang hoạt động"; count++; }
            }
            if (count == 0)
                return Task.FromResult(ApiEnvelope<int>.Fail(400, "ERR-VAL-001", "Không còn hồ sơ sinh viên hoặc giảng viên nào đang chờ cấp tài khoản."));
            SyncPendingProvisions();
            WriteAudit(actor, null, "Cấp tài khoản hàng loạt SV & GV", "TAI_KHOAN / TAI_KHOAN_VAI_TRO", "Chờ cấp TK", $"Đã kích hoạt {count} tài khoản", "Sinh mật khẩu BCrypt mặc định (CoDoiMK=0) & gán Role.");
            return Task.FromResult(ApiEnvelope<int>.Ok(count, $"Đã khởi tạo và kích hoạt thành công {count} tài khoản đăng nhập mới!"));
        }
    }

    public Task<ApiEnvelope<StaffAccountDto>> CreateStaffAccountAsync(string actor, string maCBNV, string hoTen, string email, string phongBan, string chucDanh, string role, string? maKhoa)
    {
        lock (_lock)
        {
            var code = maCBNV.Trim().ToUpperInvariant();
            if (_staffs.Any(s => s.MaCBNV.Equals(code, StringComparison.OrdinalIgnoreCase)) || _staffs.Any(s => s.EmailTruong.Equals(email.Trim(), StringComparison.OrdinalIgnoreCase)))
                return Task.FromResult(ApiEnvelope<StaffAccountDto>.Fail(409, "ERR-DATA-001", "Mã cán bộ nhân viên hoặc Email trường đã tồn tại."));
            if (role == "ROLE_GIAOVUKHOA" && string.IsNullOrWhiteSpace(maKhoa))
                return Task.FromResult(ApiEnvelope<StaffAccountDto>.Fail(400, "ERR-VAL-001", "Vui lòng chọn Khoa quản lý đối với vai trò Giáo vụ Khoa."));
            var s = new StaffAccountDto
            {
                MaCBNV = code, HoTen = hoTen.Trim(), EmailTruong = email.Trim().ToLowerInvariant(),
                PhongBan = phongBan.Trim(), ChucDanh = chucDanh.Trim(), MaKhoa = role == "ROLE_GIAOVUKHOA" ? maKhoa : null,
                Roles = new() { role }, TrangThaiCongTac = "Đang công tác", TrangThaiTK = "Đang hoạt động"
            };
            _staffs.Add(s);
            _accounts[code] = ("Stu@2026", new AdminLoginResponse { MaTaiKhoan = code, HoTen = s.HoTen, EmailTruong = s.EmailTruong, PhongBan = s.PhongBan, MaKhoa = s.MaKhoa, Roles = s.Roles });
            WriteAudit(actor, null, "Cấp tài khoản CBNV mới", "CAN_BO_NHAN_VIEN / TAI_KHOAN", "-", $"{code} ({role})", "Tạo tài khoản nhân viên phòng ban.");
            return Task.FromResult(ApiEnvelope<StaffAccountDto>.Ok(s, $"Đã tạo tài khoản cán bộ {code} thành công.", 201));
        }
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStaffPartialCommitAsync(string actor, string fileName, List<StaffAccountDto> rows)
    {
        lock (_lock)
        {
            var res = new ImportPartialResultDto { FileName = fileName, TotalRows = rows.Count };
            for (int i = 0; i < rows.Count; i++)
            {
                var r = rows[i];
                var role = r.Roles.FirstOrDefault() ?? "ROLE_DAOTAO_CV";
                var created = CreateStaffAccountAsync(actor, r.MaCBNV, r.HoTen, r.EmailTruong, r.PhongBan, r.ChucDanh, role, r.MaKhoa).Result;
                if (created.Success) res.SuccessRows++;
                else
                {
                    res.ErrorRows++;
                    res.Errors.Add(new ImportErrorRowDto { RowNumber = i + 2, MaSV = r.MaCBNV, MaLopHC = r.PhongBan, ErrorCode = created.Code, Reason = created.Message });
                }
            }
            return Task.FromResult(ApiEnvelope<ImportPartialResultDto>.Ok(res, $"Import Excel CBNV hoàn tất: {res.SuccessRows}/{res.TotalRows} hợp lệ, {res.ErrorRows} dòng lỗi."));
        }
    }

    public Task<ApiEnvelope<StaffAccountDto>> ToggleStaffWorkStatusAsync(string actor, string maCBNV)
    {
        lock (_lock)
        {
            var s = _staffs.FirstOrDefault(x => x.MaCBNV.Equals(maCBNV, StringComparison.OrdinalIgnoreCase));
            if (s == null) return Task.FromResult(ApiEnvelope<StaffAccountDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy cán bộ nhân viên."));
            var old = $"{s.TrangThaiCongTac}/{s.TrangThaiTK}";
            if (s.TrangThaiCongTac == "Đang công tác") { s.TrangThaiCongTac = "Đã nghỉ"; s.TrangThaiTK = "Đã vô hiệu hóa"; }
            else { s.TrangThaiCongTac = "Đang công tác"; s.TrangThaiTK = "Đang hoạt động"; }
            WriteAudit(actor, null, "Cập nhật trạng thái CBNV", "TAI_KHOAN", old, $"{s.TrangThaiCongTac}/{s.TrangThaiTK}", "Đồng bộ trạng thái tài khoản theo tình trạng công tác.");
            return Task.FromResult(ApiEnvelope<StaffAccountDto>.Ok(s, $"Đã chuyển trạng thái tài khoản {s.MaCBNV} sang \"{s.TrangThaiTK}\"."));
        }
    }

    public Task<ApiEnvelope<StaffAccountDto>> UpdateStaffRolesAsync(string actor, string maTaiKhoan, List<string> roles)
    {
        lock (_lock)
        {
            var clean = roles.Where(r => !string.IsNullOrWhiteSpace(r)).Distinct().ToList();
            if (!clean.Any()) return Task.FromResult(ApiEnvelope<StaffAccountDto>.Fail(400, "ERR-VAL-001", "Tài khoản phải có ít nhất 01 vai trò."));
            var s = _staffs.FirstOrDefault(x => x.MaCBNV.Equals(maTaiKhoan, StringComparison.OrdinalIgnoreCase));
            if (s != null)
            {
                var old = string.Join(", ", s.Roles);
                s.Roles = clean;
                if (_accounts.TryGetValue(s.MaCBNV, out var acc)) acc.Profile.Roles = clean;
                WriteAudit(actor, null, "Gán đa vai trò kiêm nhiệm", "TAI_KHOAN_VAI_TRO", old, string.Join(", ", clean), $"Cập nhật vai trò cho {s.MaCBNV}.");
                return Task.FromResult(ApiEnvelope<StaffAccountDto>.Ok(s, $"Đã cập nhật đa vai trò kiêm nhiệm cho {s.HoTen} ({s.MaCBNV})."));
            }
            var gv = _lecturers.FirstOrDefault(g => g.MaGV.Equals(maTaiKhoan, StringComparison.OrdinalIgnoreCase));
            if (gv != null)
            {
                WriteAudit(actor, null, "Gán đa vai trò kiêm nhiệm (Giảng viên)", "TAI_KHOAN_VAI_TRO", "ROLE_GIANGVIEN", string.Join(", ", clean), $"Giảng viên {gv.HoTen} ({gv.MaGV}).");
                return Task.FromResult(ApiEnvelope<StaffAccountDto>.Ok(new StaffAccountDto { MaCBNV = gv.MaGV, HoTen = gv.HoTen, Roles = clean }, $"Đã gán vai trò kiêm nhiệm ({string.Join(", ", clean)}) cho giảng viên {gv.HoTen}."));
            }
            return Task.FromResult(ApiEnvelope<StaffAccountDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy tài khoản CBNV/Giảng viên."));
        }
    }

    public Task<ApiEnvelope<RoleSummaryDto>> CreateRoleAsync(string actor, string maRole, string tenVaiTro, string moTa)
    {
        lock (_lock)
        {
            var code = maRole.Trim().ToUpperInvariant();
            if (!code.StartsWith("ROLE_")) code = "ROLE_" + code;
            if (_roles.Any(r => r.MaRole == code))
                return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Fail(409, "ERR-DATA-001", $"Mã vai trò {code} đã tồn tại."));
            var role = new RoleSummaryDto { MaRole = code, TenVaiTro = tenVaiTro.Trim(), MoTa = moTa.Trim(), AssignedPermissions = new() { "AUTH_SELF_PWD", "NOTI_VIEW" }, SoQuyenGan = 2, SoTaiKhoan = 0, TrangThai = "Đang áp dụng" };
            _roles.Add(role);
            WriteAudit(actor, null, "Tạo Vai trò RBAC động mới", "VAI_TRO", "-", $"{code} – {role.TenVaiTro}", moTa);
            return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Ok(role, $"Đã tạo vai trò mới {code} ({role.TenVaiTro}). Bạn có thể tick chọn quyền trong Ma trận 68 quyền.", 201));
        }
    }

    public Task<ApiEnvelope<RoleSummaryDto>> ToggleRoleStatusAsync(string actor, string maRole)
    {
        lock (_lock)
        {
            if (maRole == "ROLE_ADMIN_IT")
                return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Fail(400, "ERR-VAL-001", "Không được ngừng áp dụng vai trò Quản trị viên IT."));
            var r = _roles.FirstOrDefault(x => x.MaRole == maRole);
            if (r == null) return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy vai trò."));
            r.TrangThai = r.TrangThai == "Đang áp dụng" ? "Ngừng áp dụng" : "Đang áp dụng";
            WriteAudit(actor, null, "Cập nhật trạng thái Vai trò", "VAI_TRO", maRole, r.TrangThai, "Xóa mềm BR-22.");
            return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Ok(r, $"Đã chuyển vai trò {r.TenVaiTro} sang \"{r.TrangThai}\"."));
        }
    }

    public Task<ApiEnvelope<RoleSummaryDto>> UpdateRolePermissionsListAsync(string actor, string maRole, List<string> permissions)
    {
        lock (_lock)
        {
            var r = _roles.FirstOrDefault(x => x.MaRole == maRole);
            if (r == null) return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy vai trò."));
            var validSet = _allPermissions.Select(p => p.MaQuyen).ToHashSet();
            var clean = permissions.Where(validSet.Contains).Distinct().ToList();
            if (maRole == "ROLE_ADMIN_IT" && !clean.Contains("RBAC_ROLE_MANAGE"))
                return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Fail(400, "ERR-VAL-001", "Không thể thu hồi quyền RBAC_ROLE_MANAGE khỏi vai trò Quản trị viên IT."));

            var oldCount = r.SoQuyenGan;
            r.AssignedPermissions = clean;
            r.SoQuyenGan = clean.Count;
            WriteAudit(actor, null, "Cập nhật Ma trận 68 Quyền (RBAC)", "VAI_TRO_QUYEN_HAN", $"{maRole}: {oldCount} quyền", $"{maRole}: {r.SoQuyenGan} quyền", "Cấu hình quyền nguyên tử động.");
            return Task.FromResult(ApiEnvelope<RoleSummaryDto>.Ok(r, $"Đã cập nhật {r.SoQuyenGan}/68 quyền nguyên tử cho vai trò {r.TenVaiTro} ({maRole})."));
        }
    }

    public Task<ApiEnvelope<MigrationStepStatusDto>> ImportMigrationStepAsync(string actor, int stepNumber, string nienKhoa, string fileName, int rowCount)
    {
        lock (_lock)
        {
            if (_migrationLocked)
                return Task.FromResult(ApiEnvelope<MigrationStepStatusDto>.Fail(403, "ERR-MIG-001", "Công cụ chuyển đổi dữ liệu lịch sử đã bị khóa sau khi nghiệm thu Go-live (BR-25)."));
            var st = _migrationSteps.FirstOrDefault(x => x.StepNumber == stepNumber);
            if (st == null) return Task.FromResult(ApiEnvelope<MigrationStepStatusDto>.Fail(404, "ERR-NOTFOUND-001", "Bước chuyển đổi không hợp lệ (1..6)."));
            st.LoadedRecords += Math.Max(1, rowCount);
            st.LastImportedFile = fileName;
            st.Status = $"Đã nạp ({nienKhoa}) – Hợp lệ";
            if (stepNumber == 3) _cpaReconciled = false;
            WriteAudit(actor, null, $"Nạp dữ liệu Migration Bước {stepNumber}", "MIGRATION_TOOL", st.Name, $"+{rowCount} dòng ({fileName} – {nienKhoa})", "BR-25 Partial Commit.");
            return Task.FromResult(ApiEnvelope<MigrationStepStatusDto>.Ok(st, $"Đã nạp thành công {rowCount} dòng cho Bước {stepNumber} ({st.Name}) từ tệp {fileName}."));
        }
    }

    public Task<ApiEnvelope<string>> RecalculateMigrationCpaAsync(string actor)
    {
        lock (_lock)
        {
            if (_migrationLocked)
                return Task.FromResult(ApiEnvelope<string>.Fail(403, "ERR-MIG-001", "Công cụ chuyển đổi dữ liệu đã bị khóa."));
            _cpaReconciled = true;
            var b3 = _migrationSteps.FirstOrDefault(x => x.StepNumber == 3);
            if (b3 != null) b3.Status = "Hoàn tất – Khớp 100% CPA cũ";
            WriteAudit(actor, null, "Chạy Recalculate & Đối soát CPA", "SINH_VIEN / KQHT", "Chờ đối soát", "Khớp 100% CPA & Tín chỉ tích lũy (18.420 SV)", "BR-25 Recalculate.");
            return Task.FromResult(ApiEnvelope<string>.Ok("MATCH_100", "Recalculate hoàn tất: 18.420/18.420 sinh viên khớp 100% GPA/CPA & Tín chỉ tích lũy so với hệ thống cũ."));
        }
    }

    public Task<ApiEnvelope<bool>> ApproveMigrationTpdtAsync(string actor, string soBienBan)
    {
        lock (_lock)
        {
            if (_migrationLocked)
                return Task.FromResult(ApiEnvelope<bool>.Fail(403, "ERR-MIG-001", "Công cụ chuyển đổi dữ liệu đã bị khóa."));
            if (!_cpaReconciled)
                return Task.FromResult(ApiEnvelope<bool>.Fail(409, "ERR-VAL-001", "Vui lòng chạy Recalculate & Đối soát CPA khớp 100% trước khi xác nhận nghiệm thu."));
            if (string.IsNullOrWhiteSpace(soBienBan))
                return Task.FromResult(ApiEnvelope<bool>.Fail(400, "ERR-VAL-001", "Vui lòng nhập Số biên bản nghiệm thu giữa P.ĐT, Kế toán và CTSV."));
            _tpdtApprovedMigration = true;
            _soBienBanNghiemThu = soBienBan.Trim();
            WriteAudit(actor, actor, "TP.ĐT nghiệm thu Migration 6 bước", "MIGRATION_TOOL", "Chờ nghiệm thu", $"Đã nghiệm thu ({_soBienBanNghiemThu})", "Đủ điều kiện để IT khóa công cụ.");
            return Task.FromResult(ApiEnvelope<bool>.Ok(true, $"Trưởng P.ĐT đã xác nhận nghiệm thu theo biên bản {_soBienBanNghiemThu}. Trung tâm CNTT có thể bấm khóa công cụ."));
        }
    }

    public Task<ApiEnvelope<bool>> LockMigrationToolAsync(string actor, string soBienBan)
    {
        lock (_lock)
        {
            if (_migrationLocked) return Task.FromResult(ApiEnvelope<bool>.Fail(409, "ERR-VAL-001", "Công cụ chuyển đổi dữ liệu đã được khóa trước đó."));
            var bb = string.IsNullOrWhiteSpace(soBienBan) ? _soBienBanNghiemThu : soBienBan.Trim();
            if (string.IsNullOrWhiteSpace(bb))
                return Task.FromResult(ApiEnvelope<bool>.Fail(400, "ERR-VAL-001", "Vui lòng nhập Số biên bản nghiệm thu Go-live trước khi khóa công cụ Migration (UC-07)."));
            _soBienBanNghiemThu = bb;
            _migrationLocked = true;
            WriteAudit(actor, "TP_HAINQ", "Khóa vĩnh viễn công cụ Migration", "MIGRATION_TOOL", "Đang mở", $"Đã khóa ({bb})", "Hoàn tất nghiệm thu chuyển đổi dữ liệu Go-live (BR-25).");
            return Task.FromResult(ApiEnvelope<bool>.Ok(true, $"Đã khóa vĩnh viễn công cụ chuyển đổi dữ liệu Go-live theo biên bản {bb}."));
        }
    }

    public Task<ApiEnvelope<BackupRecordDto>> CreateManualBackupAsync(string actor, string loaiSaoLuu)
    {
        lock (_lock)
        {
            var bk = new BackupRecordDto
            {
                Id = ++_nextBackupId,
                TenBanSaoLuu = $"STU_Portal_{loaiSaoLuu}_{DateTimeOffset.UtcNow.ToOffset(TimeSpan.FromHours(7)):yyyyMMdd_HHmm}.bak",
                LoaiSaoLuu = loaiSaoLuu == "PRE_DKHP" ? "Snapshot trước mở cổng ĐKHP" : loaiSaoLuu == "PRE_MERGE" ? "Snapshot trước ghép phách" : "Sao lưu thủ công toàn bộ (Full)",
                ThoiGian = NowVn(), DungLuong = "4.8 GB", NguoiThucHien = actor
            };
            _backups.Insert(0, bk);
            WriteAudit(actor, null, "Tạo bản sao lưu CSDL", "BACKUP", "-", bk.TenBanSaoLuu, bk.LoaiSaoLuu);
            return Task.FromResult(ApiEnvelope<BackupRecordDto>.Ok(bk, $"Đã tạo bản sao lưu {bk.TenBanSaoLuu} thành công.", 201));
        }
    }

    public Task<ApiEnvelope<string>> RestoreBackupAsync(string actor, int backupId)
    {
        lock (_lock)
        {
            var bk = _backups.FirstOrDefault(b => b.Id == backupId);
            if (bk == null) return Task.FromResult(ApiEnvelope<string>.Fail(404, "ERR-NOTFOUND-001", "Không tìm thấy bản sao lưu."));
            WriteAudit(actor, null, "Diễn tập / Phục hồi CSDL", "BACKUP_RESTORE", "-", $"Phục hồi từ {bk.TenBanSaoLuu}", "Đạt chuẩn RTO <= 2 giờ (NFR-07).");
            return Task.FromResult(ApiEnvelope<string>.Ok(bk.TenBanSaoLuu, $"Đã kiểm tra toàn vẹn & kích hoạt phục hồi CSDL từ bản sao lưu {bk.TenBanSaoLuu} (ước tính RTO ~18 phút)."));
        }
    }

    // ==================== Phase 6 Live-Contract Adapters for Mock Fallback ====================
    public Task<ApiEnvelope<object>> LogoutAsync()
        => Task.FromResult(ApiEnvelope<object>.Ok(null, "Đã đăng xuất thành công."));

    public Task<ApiBinaryResult> DownloadFileByGuidAsync(string guid)
        => Task.FromResult(ApiBinaryResult.Fail(404, "ERR-NOTFOUND-001", $"Mock mode không lưu tệp nhị phân [{guid}]. Vui lòng bật UseMockMode=false để kết nối Java Core API."));

    public Task<ApiBinaryResult> DownloadReceiptPdfAsync(long maCongNo)
        => Task.FromResult(ApiBinaryResult.Fail(404, "ERR-NOTFOUND-001", $"Mock mode không sinh BM-FIN-01.pdf cho công nợ #{maCongNo}. Vui lòng kết nối Java Core API."));

    public Task<ApiBinaryResult> DownloadStudentImportTemplateAsync()
    {
        var bytes = SimpleXlsxHelper.CreateXlsxBytes("TanSinhVien",
            new[] { "MaSV", "HoTen", "NgaySinh", "GioiTinh", "SoCCCD", "EmailTruong", "MaLopHC" },
            new[] { new[] { "DH52600201", "Nguyễn Văn An", "2008-05-10", "Nam", "079208009901", "dh52600201@stu.edu.vn", "D26_TH01" } });
        return Task.FromResult(ApiBinaryResult.Ok(bytes, SimpleXlsxHelper.ContentType, "MauImport_TanSinhVien_STU.xlsx", false));
    }

    public Task<ApiBinaryResult> DownloadPayrollXlsxAsync(string? maHocKy, string? maKhoa)
    {
        var headers = new[] { "MaGV", "HoTen", "MaKhoa", "MaHocKy", "HocVi", "TongTietThucDay", "TongCaCoiThi", "DonGiaTiet", "ThanhTien" };
        var rows = _payrolls.Select(p => new[] { p.MaGV, p.HoTen, p.MaKhoa, p.MaHocKy, p.HocVi, p.TongTietThucDay.ToString(), p.TongCaCoiThi.ToString(), p.DonGiaTiet.ToString("0"), p.ThanhTien.ToString("0") });
        return Task.FromResult(ApiBinaryResult.Ok(SimpleXlsxHelper.CreateXlsxBytes("QuyetToanThuLao", headers, rows), SimpleXlsxHelper.ContentType, "BangQuyetToanThuLao.xlsx", false));
    }

    public Task<ApiBinaryResult> DownloadExamRoomListXlsxAsync(string maTui)
        => Task.FromResult(ApiBinaryResult.Fail(404, "ERR-NOTFOUND-001", "Vui lòng bật UseMockMode=false để xuất BM-EXAM-01.xlsx từ Java Core API."));

    public Task<ApiBinaryResult> DownloadBlindBagGradesXlsxAsync(string maTui)
        => Task.FromResult(ApiBinaryResult.Fail(404, "ERR-NOTFOUND-001", "Vui lòng bật UseMockMode=false để xuất BM-EXAM-02.xlsx từ Java Core API."));

    public Task<ApiBinaryResult> DownloadDrlExportXlsxAsync(string maHocKy)
    {
        var headers = new[] { "MaPhieuDRL", "MaSV", "HoTen", "MaLopHC", "DiemC1", "DiemC2", "DiemC3", "XepLoai", "TrangThai" };
        var rows = _drlQueue.Select(d => new[] { d.MaPhieuDRL.ToString(), d.MaSV, d.HoTenSV, d.MaLopHC, d.DiemC1.ToString(), d.DiemC2?.ToString() ?? "", d.DiemC3?.ToString() ?? "", d.XepLoai, d.TrangThaiDRL });
        return Task.FromResult(ApiBinaryResult.Ok(SimpleXlsxHelper.CreateXlsxBytes("BM-CTSV-01", headers, rows), SimpleXlsxHelper.ContentType, $"BM-CTSV-01_{maHocKy}.xlsx", false));
    }

    public Task<ApiEnvelope<NotificationItemDto>> CreateNotificationAsync(string actor, string capThongBao, string? maKhoa, string tieuDe, bool coGhimTin, UploadFilePayload pdfFile)
        => CreateNotificationAsync(actor, capThongBao, maKhoa, tieuDe, coGhimTin, pdfFile.FileName, pdfFile.Bytes.Length, pdfFile.Bytes.Take(5).ToArray());

    public Task<ApiEnvelope<NotificationItemDto>> UpdateNotificationAsync(string actor, int maThongBao, string tieuDe, bool coGhimTin, UploadFilePayload? pdfFile)
        => UpdateNotificationAsync(actor, maThongBao, tieuDe, coGhimTin, pdfFile?.FileName, pdfFile?.Bytes.Length ?? 0, pdfFile?.Bytes.Take(5).ToArray());

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStudentsPartialCommitAsync(string actor, UploadFilePayload excelFile)
    {
        var parsed = SimpleXlsxHelper.ReadFirstSheetRows(excelFile.Bytes, skipHeader: true);
        var rows = parsed.Where(c => c.Length >= 6).Select(c => new CreateStudentRequest { MaSV = c[0], HoTen = c[1], EmailTruong = c[2], NgaySinh = c[3], SoCCCD = c[4], MaLopHC = c[5] }).ToList();
        return ImportStudentsPartialCommitAsync(actor, excelFile.FileName, rows);
    }

    public Task<ApiEnvelope<ApprovalRequestDto>> RequestStudentStatusChangeAsync(string actor, string maSV, string newStatus, string soQuyetDinh, string lyDo, UploadFilePayload? fileMinhChung)
        => RequestStudentStatusChangeAsync(actor, maSV, newStatus, soQuyetDinh, lyDo, fileMinhChung?.FileName);

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportLecturersPartialCommitAsync(string actor, UploadFilePayload excelFile)
    {
        var parsed = SimpleXlsxHelper.ReadFirstSheetRows(excelFile.Bytes, skipHeader: true);
        var rows = parsed.Where(c => c.Length >= 5).Select(c => new LecturerRecordDto { MaGV = c[0], HoTen = c[1], EmailTruong = c[2], MaKhoa = c[3], HocVi = c[4] }).ToList();
        return ImportLecturersPartialCommitAsync(actor, excelFile.FileName, rows);
    }

    public Task<ApiEnvelope<CourseDto>> UpdateCourseSyllabusAsync(string actor, string maMonHoc, int qt, int gk, int ck, UploadFilePayload? syllabusFile)
        => UpdateCourseSyllabusAsync(actor, maMonHoc, qt, gk, ck, syllabusFile?.FileName);

    public Task<ApiEnvelope<bool>> DeleteHolidayAsync(string actor, string maHocKy, string maKyNghi)
        => DeleteHolidayAsync(actor, maKyNghi);

    public Task<ApiEnvelope<ApprovalRequestDto>> RequestCancelSectionsAsync(string actor, List<string> maLHPList, string loaiDeXuat, string lyDo, UploadFilePayload? fileMinhChung)
        => RequestCancelSectionsAsync(actor, maLHPList, loaiDeXuat, lyDo, fileMinhChung?.FileName);

    public Task<ApiEnvelope<ApprovalRequestDto>> CreateGradeUnlockRequestAsync(string actor, CreateGradeUnlockRequest request, List<UploadFilePayload>? files)
    {
        request.FileNames = files?.Select(f => f.FileName).ToList() ?? new List<string>();
        return CreateGradeUnlockRequestAsync(actor, request);
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportDisciplineResultsAsync(string actor, string maHocKy, UploadFilePayload excelFile)
    {
        var parsed = SimpleXlsxHelper.ReadFirstSheetRows(excelFile.Bytes, skipHeader: true);
        var rows = parsed.Where(c => !string.IsNullOrWhiteSpace(c.ElementAtOrDefault(0)))
            .Select(c => (c[0].Trim(), (c.ElementAtOrDefault(1) ?? "Dat").Trim().ToLowerInvariant() is "dat" or "đạt" or "1" or "true", (c.ElementAtOrDefault(2) ?? "Dat").Trim().ToLowerInvariant() is "dat" or "đạt" or "1" or "true")).ToList();
        return ImportDisciplineResultsAsync(actor, excelFile.FileName, rows);
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportActivityParticipantsAsync(string actor, string maHoatDong, UploadFilePayload excelFile)
    {
        var parsed = SimpleXlsxHelper.ReadFirstSheetRows(excelFile.Bytes, skipHeader: true);
        var maSvList = parsed.Select(c => c.ElementAtOrDefault(0)?.Trim() ?? "").Where(s => !string.IsNullOrWhiteSpace(s)).ToList();
        return ImportActivityParticipantsAsync(actor, maHoatDong, excelFile.FileName, maSvList);
    }

    public Task<ApiEnvelope<ImportPartialResultDto>> ImportStaffPartialCommitAsync(string actor, UploadFilePayload excelFile)
    {
        var parsed = SimpleXlsxHelper.ReadFirstSheetRows(excelFile.Bytes, skipHeader: true);
        var rows = parsed.Where(c => !string.IsNullOrWhiteSpace(c.ElementAtOrDefault(0))).Select(c => new StaffAccountDto
        {
            MaCBNV = c[0].Trim(), HoTen = c.ElementAtOrDefault(1)?.Trim() ?? "", EmailTruong = c.ElementAtOrDefault(2)?.Trim() ?? "",
            PhongBan = c.ElementAtOrDefault(3)?.Trim() ?? "Phòng Đào tạo", ChucDanh = c.ElementAtOrDefault(4)?.Trim() ?? "Chuyên viên",
            Roles = new List<string> { string.IsNullOrWhiteSpace(c.ElementAtOrDefault(5)) ? "ROLE_DAOTAO_CV" : c[5].Trim() },
            MaKhoa = string.IsNullOrWhiteSpace(c.ElementAtOrDefault(6)) ? null : c[6].Trim()
        }).ToList();
        return ImportStaffPartialCommitAsync(actor, excelFile.FileName, rows);
    }

    public Task<ApiEnvelope<MigrationStepStatusDto>> ImportMigrationStepAsync(string actor, int stepNumber, string nienKhoa, UploadFilePayload excelFile)
    {
        var parsed = SimpleXlsxHelper.ReadFirstSheetRows(excelFile.Bytes, skipHeader: true);
        return ImportMigrationStepAsync(actor, stepNumber, nienKhoa, excelFile.FileName, parsed.Count);
    }
}
