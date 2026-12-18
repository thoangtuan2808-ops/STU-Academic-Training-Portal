# Hệ thống Cổng thông tin Đào tạo Đại học (University Portal) — Danh mục Kiểm tra Nhanh 106 API (`API-001` – `API-106`)

Tài liệu đối chiếu 1-1 giữa đặc tả **FRS v1.2 Final** (44 Use Case `UC-01` – `UC-44`, 106 REST Endpoint & Background Jobs `API-001` – `API-106`) với mã nguồn triển khai thực tế tại `backend-java-api/` (Java 17 · Servlet 4.0 `javax.servlet.*` · Tomcat 9.0.x · SQL Server 37 bảng – 62 FK).

- **Trạng thái biên dịch & kiểm thử**: `mvn clean package` → **`BUILD SUCCESS`** (`97` lớp nguồn chính, `23` Servlet + `1` Scheduler Listener `4` job nền, `40/40` JUnit 5 test pass, gói xuất `target/ROOT.war`).
- **Quy ước chung**: Timezone cố định `Asia/Ho_Chi_Minh (UTC+07:00)`, ISO-8601, JSON Envelope chuẩn, RBAC động theo 68 mã quyền (`QUYEN_HAN.MaQuyen`), bất kiêm nhiệm SoD (`403 ERR-RBAC-002`), không xóa cứng dữ liệu nghiệp vụ (`BR-22`), `AUDIT_LOG` chỉ chèn mới (`INSERT`).

---

## Tổng quan 7 Phân hệ

| Phân hệ | Chương FRS | Use Case | Khoảng API | Số API | Servlet / Thành phần chính | Trạng thái |
| :--- | :---: | :---: | :---: | :---: | :--- | :---: |
| **Phân hệ 1**: Tài khoản, RBAC động, Thông báo PDF & Migration | Ch. 2 | `UC-01` – `UC-07` | `API-001` – `API-022` | 22 | `AuthServlet`, `AdminAccountServlet`, `RbacServlet`, `NotificationAndFileServlet`, `AuditAndBackupServlet`, `MigrationServlet` | ✅ Hoàn thành |
| **Phân hệ 2**: Hồ sơ Sinh viên, CVHT & Giảng viên | Ch. 3 | `UC-08` – `UC-12` | `API-023` – `API-033` | 11 | `StudentServlet`, `AdvisorServlet`, `StudentStatusServlet`, `AppealAndApprovalServlet`, `LecturerServlet` | ✅ Hoàn thành |
| **Phân hệ 3**: Danh mục Master Data & Chương trình khung | Ch. 4 | `UC-13` – `UC-18` | `API-034` – `API-046` | 13 | `MasterDataServlet`, `StudentServlet` (`API-044`) | ✅ Hoàn thành |
| **Phân hệ 4**: Kế hoạch Mở lớp, TKB, Dạy bù & ĐKHP | Ch. 5 | `UC-19` – `UC-24` | `API-047` – `API-059` | 13 | `PlanningServlet`, `MasterDataServlet` (`API-053/054`), `RegistrationServlet` | ✅ Hoàn thành |
| **Phân hệ 5**: Tài chính, BHYT, VietQR, Khóa 00h & Thù lao | Ch. 6 | `UC-25` – `UC-30` | `API-060` – `API-072` | 13 | `FinanceServlet`, `PortalSchedulerListener` (`API-070`) | ✅ Hoàn thành |
| **Phân hệ 6**: Điểm danh, QT/GK, Phách ẩn danh & Phúc khảo | Ch. 7 | `UC-31` – `UC-37` | `API-073` – `API-089` | 17 | `AttendanceAndMidtermServlet`, `ExamServlet`, `AppealAndApprovalServlet` | ✅ Hoàn thành |
| **Phân hệ 7**: CTSV, ĐRL 3 cấp, Chứng chỉ, Xét HV, KL, TN & BI | Ch. 8 | `UC-38` – `UC-44` | `API-090` – `API-106` | 17 | `CtsvServlet`, `CertificateServlet`, `EvaluationServlet`, `ThesisServlet`, `GraduationServlet`, `AnalyticsServlet`, `PortalSchedulerListener` | ✅ Hoàn thành |
| **TỔNG CỘNG** | **Ch. 2–8** | **44 UC** | **`API-001` – `API-106`** | **106** | **23 Servlet + 1 Scheduler Listener (4 Jobs)** | **106/106 ✅** |

---

## Phân hệ 1 — Tài khoản, RBAC động, Thông báo PDF & Migration (`UC-01` – `UC-07` | `API-001` – `API-022`)

| Mã API | UC | HTTP & Endpoint | Servlet | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-001` | UC-01 | `POST /api/v1/auth/login` | `AuthServlet` | Công khai | BCrypt, rate-limit 5 lần/60s (`429 ERR-AUTH-003`), phát JWT HS256 (`AUTH-01`, `BR-01`) | ✅ |
| `API-002` | UC-01 | `POST /api/v1/auth/logout` | `AuthServlet` | Đã đăng nhập | Thu hồi JTI vào blacklist, ghi `AUDIT_LOG` | ✅ |
| `API-003` | UC-01 | `PUT /api/v1/auth/change-password` | `AuthServlet` | `AUTH_SELF_PWD` | Chính sách mật khẩu (`VAL-03`), đổi `BatBuocDoiMK = 0` | ✅ |
| `API-004` | UC-01 | `GET /api/v1/auth/me` | `AuthServlet` | Đã đăng nhập | Trả hồ sơ, danh sách vai trò, quyền hiệu lực & cờ `coKhoaCongHocPhi` | ✅ |
| `API-005` | UC-02 | `POST /api/v1/auth/forgot-password/otp` | `AuthServlet` | Công khai | Sinh OTP 6 số, hiệu lực 5 phút, giới hạn 3 lần/15 phút (`429 ERR-AUTH-005`) | ✅ |
| `API-006` | UC-02 | `POST /api/v1/auth/forgot-password/reset` | `AuthServlet` | Công khai | Xác thực OTP (`400 ERR-AUTH-004`), đặt lại mật khẩu BCrypt | ✅ |
| `API-007` | UC-03 | `GET/POST/PUT /api/v1/admin/staff[/{maCBNV}]` | `AdminAccountServlet` | `USER_CBNV_MANAGE` | Quản lý danh mục CBNV, chống trùng mã/email (`409 ERR-DATA-001`) | ✅ |
| `API-008` | UC-03 | `POST /api/v1/admin/staff/import` | `AdminAccountServlet` | `USER_CBNV_MANAGE` | Import Excel `.xlsx` CBNV (Partial Commit, kiểm tra magic bytes `VAL-11`) | ✅ |
| `API-009` | UC-03 | `POST /api/v1/admin/accounts/provision-requests` & `/bulk-provision` | `AdminAccountServlet` | `USER_BULK_CREATE` | Yêu cầu & cấp phát tài khoản hàng loạt (SV/GV/CBNV), gửi email MK tạm | ✅ |
| `API-010` | UC-03 | `PATCH /api/v1/admin/accounts/{maTK}/status` | `AdminAccountServlet` | `USER_CBNV_MANAGE` / `USER_BULK_CREATE` | Khóa / mở khóa tài khoản mềm (`BR-22`), ghi `AUDIT_LOG` | ✅ |
| `API-011` | UC-04 | `GET/POST/PUT/PATCH /api/v1/admin/roles[/{maRole}[/status]]` | `RbacServlet` | `RBAC_ROLE_MANAGE` | CRUD mềm Vai trò động (`VAI_TRO`), cấm xóa cứng (`BR-22`) | ✅ |
| `API-012` | UC-04 | `PUT /api/v1/admin/roles/{maRole}/permissions` | `RbacServlet` | `RBAC_ROLE_MANAGE` | Cập nhật ma trận quyền `VAI_TRO_QUYEN_HAN` (68 quyền nguyên tử) | ✅ |
| `API-013` | UC-04 | `PUT /api/v1/admin/accounts/{maTK}/roles` | `AdminAccountServlet` → `RbacService` | `RBAC_ROLE_MANAGE` | Gán đa vai trò kiêm nhiệm (`TAI_KHOAN_VAI_TRO`), hiệu lực tức thì | ✅ |
| `API-014` | UC-05 | `GET /api/v1/notifications` | `NotificationAndFileServlet` | `NOTI_VIEW` | Danh sách thông báo 2 cấp (Toàn trường / Theo Khoa), bỏ qua khóa cổng HP (`BR-23`) | ✅ |
| `API-015` | UC-05 | `POST/PUT /api/v1/notifications[/{id}]` | `NotificationAndFileServlet` | `NOTI_MANAGE_SCHOOL` / `NOTI_MANAGE_FACULTY` | Đăng/sửa thông báo kèm tệp PDF đính kèm (Private Storage, `VAL-09`) | ✅ |
| `API-016` | UC-05 | `PATCH /api/v1/notifications/{id}/visibility` | `NotificationAndFileServlet` | `NOTI_MANAGE_SCHOOL` / `NOTI_MANAGE_FACULTY` | Ẩn/hiện mềm thông báo (`BR-22`), chống sửa chéo Khoa (`403 ERR-RBAC-003`) | ✅ |
| `API-017` | UC-05 | `GET /api/v1/files/{guid}` | `NotificationAndFileServlet` | Đã đăng nhập + kiểm tra sở hữu | Stream Private Storage (PDF/JPG/PNG/XLSX), khóa chặt VNeID/BHYT/CC (`403 ERR-RBAC-003`) | ✅ |
| `API-018` | UC-06 | `GET /api/v1/admin/audit-logs` | `AuditAndBackupServlet` | `AUDIT_VIEW` | Tra cứu `AUDIT_LOG` chỉ đọc (append-only, cấm `UPDATE`/`DELETE`) | ✅ |
| `API-019` | UC-06 | `GET/POST /api/v1/admin/backups` | `AuditAndBackupServlet` | `BACKUP_MANAGE` | Lịch sử & kích hoạt sao lưu SQL Server an toàn | ✅ |
| `API-020` | UC-07 | `POST /api/v1/migration/step/{1..6}/import` | `MigrationServlet` | `MIG_IMPORT` | Import chuyển đổi Go-live 6 bước đúng thứ tự, Partial Commit, chặn khi đã khóa (`403 ERR-MIG-001`) | ✅ |
| `API-021` | UC-07 | `POST /api/v1/migration/recalculate-cpa` | `MigrationServlet` | `MIG_IMPORT` / `MIG_APPROVE` | Tính lại hàng loạt `TinChiTichLuy` & `CPA_ToanKhoa` theo chuẩn `BR-14` | ✅ |
| `API-022` | UC-07 | `POST /api/v1/migration/lock` | `MigrationServlet` | `MIG_LOCK` | Khóa vĩnh viễn cổng Migration sau nghiệm thu (`403 ERR-MIG-001`) | ✅ |

---

## Phân hệ 2 — Hồ sơ Sinh viên, CVHT & Giảng viên (`UC-08` – `UC-12` | `API-023` – `API-033`)

| Mã API | UC | HTTP & Endpoint | Servlet | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-023` | UC-08 | `GET/POST/PUT /api/v1/students[/{maSV}]` | `StudentServlet` | `SV_PROFILE_VIEW` / `SV_PROFILE_MANAGE` | Kiểm tra `VAL-04`, `VAL-17` khi `INSERT` (`422 ERR-VAL-002`), miễn khi `UPDATE`; chặn SV `Đã tốt nghiệp` (`409 ERR-GRAD-002`) | ✅ |
| `API-024` | UC-08 | `POST /api/v1/students/import` | `StudentServlet` | `SV_PROFILE_MANAGE` | Import Excel `.xlsx` ≤ 10MB / 5.000 dòng (Partial Commit), kiểm tra `VAL-17` từng dòng | ✅ |
| `API-025` | UC-08 | `GET /api/v1/students/import-template` | `StudentServlet` | `SV_PROFILE_MANAGE` | Xuất tệp mẫu `.xlsx` import hồ sơ sinh viên | ✅ |
| `API-026` | UC-09 | `GET /api/v1/students/me/profile` | `StudentServlet` | `SV_PROFILE_SELF_VIEW` | Ghim chặt theo `JWT.maTaiKhoan` (100% chỉ đọc), tính động `doTuoi` | ✅ |
| `API-027` | UC-10 | `GET /api/v1/advisors/me/classes` | `AdvisorServlet` | `SV_PROFILE_VIEW` | Danh sách lớp hành chính mà CVHT đang chủ nhiệm | ✅ |
| `API-028` | UC-10 | `GET /api/v1/advisors/classes/{maLopHC}/students` | `AdvisorServlet` | `SV_PROFILE_VIEW` | Tiến độ học tập lớp chủ nhiệm; chặn xem chéo lớp (`MaCVHT != JWT` → `403 ERR-RBAC-003`) | ✅ |
| `API-029` | UC-11 | `POST /api/v1/student-status-requests` | `StudentStatusServlet` | `SV_STATUS_REQUEST` | Lập tờ trình `DOI_TRANG_THAI_SV` bắt buộc `soQuyetDinh` & `lyDo` | ✅ |
| `API-030` | UC-11 | `GET /api/v1/approvals[/{maToTrinh}]` | `AppealAndApprovalServlet` | Đã đăng nhập (theo quyền tờ trình) | Hàng đợi tờ trình hợp nhất (lọc `type`, `stage`, `status`) phục vụ TP.ĐT & BGH | ✅ |
| `API-031` | UC-12 | `GET/POST/PUT/PATCH /api/v1/lecturers[/{maGV}[/status]]` | `LecturerServlet` | `GV_PROFILE_VIEW` / `GV_PROFILE_MANAGE` | Quản lý hồ sơ Giảng viên, bật/tắt mềm (`BR-03`, `BR-22`) | ✅ |
| `API-032` | UC-12 | `POST /api/v1/lecturers/import` | `LecturerServlet` | `GV_PROFILE_MANAGE` | Import Excel `.xlsx` ≤ 5MB / 1.000 dòng Giảng viên (Upsert + Partial Commit) | ✅ |
| `API-033` | UC-12 | `GET /api/v1/lecturers/me/profile` | `LecturerServlet` | `GV_PROFILE_SELF_VIEW` | Hồ sơ cá nhân Giảng viên ghim chặt theo `JWT.maTaiKhoan` | ✅ |

---

## Phân hệ 3 — Danh mục Master Data & Chương trình khung (`UC-13` – `UC-18` | `API-034` – `API-046`)

| Mã API | UC | HTTP & Endpoint | Servlet | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-034` | UC-13 | `GET/POST/PUT/PATCH /api/v1/faculties[/{maKhoa}[/status]]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_ORG_MANAGE` | Quản lý Khoa, chống trùng `MaSoKhoa` (`409 ERR-DATA-001`), ẩn mềm (`BR-22`) | ✅ |
| `API-035` | UC-13 | `GET/POST/PUT/PATCH /api/v1/majors[/{maNganh}[/status]]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_ORG_MANAGE` | Quản lý Ngành, `KyHieuBacHe`, `ThoiGianDaoTaoToiDa` | ✅ |
| `API-036` | UC-13 | `GET/POST/PUT/PATCH /api/v1/admin-classes[/{maLopHC}[/status]]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_ORG_MANAGE` | Quản lý Lớp hành chính gắn Ngành, Niên khóa, CVHT | ✅ |
| `API-037` | UC-14 | `PUT /api/v1/admin-classes/{maLopHC}/advisor` | `MasterDataServlet` | `MASTER_CVHT_ASSIGN` | Chuyển đổi CVHT nguyên tử (thu hồi/cấp vai trò `ROLE_CVHT` theo số lớp phụ trách) | ✅ |
| `API-038` | UC-15 | `GET/POST/PUT/PATCH /api/v1/rooms[/{maPhong}[/status]]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_ROOM_HOLIDAY_MANAGE` | Danh mục Phòng học, sức chứa (`SucChua`), loại phòng | ✅ |
| `API-039` | UC-15 | `GET/PUT /api/v1/semesters/{maHK}/holidays` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_ROOM_HOLIDAY_MANAGE` | Cấu hình `LichNghiLeJSON` phục vụ TKB & bộ đếm 24h ngày làm việc | ✅ |
| `API-040` | UC-16 | `GET/POST/PUT/PATCH /api/v1/courses[/{maMon}[/status]]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_COURSE_MANAGE` | Danh mục Môn học, `HeSoHocPhi`, `TyTrongQT_GK_CK` (= 100%) | ✅ |
| `API-041` | UC-16 | `POST /api/v1/courses/{maMon}/syllabus` | `MasterDataServlet` | `MASTER_SYLLABUS_MANAGE` / `MASTER_COURSE_MANAGE` | Upload Đề cương PDF (Private Storage) & kiểm tra tỷ trọng `QT+GK+CK = 100%` (`422 ERR-PLAN-004`) | ✅ |
| `API-042` | UC-17 | `GET/POST/PUT /api/v1/curricula[/{maCTK}[/courses]]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_CTK_MANAGE` | Quản trị CTK & ngưỡng động Tiền TN / TN; khóa sửa CTK đang áp dụng (`409 ERR-PLAN-003`, `BR-24`) | ✅ |
| `API-043` | UC-17 | `POST /api/v1/curricula/{maCTK}/clone` | `MasterDataServlet` | `MASTER_CTK_MANAGE` | Nhân bản phiên bản CTK cho niên khóa kế tiếp (`BR-24`) | ✅ |
| `API-044` | UC-17 | `GET /api/v1/students/me/curriculum` | `StudentServlet` → `MasterDataService` | `SV_PROFILE_SELF_VIEW` / `MASTER_VIEW` | SV tra cứu CTK cá nhân kèm trạng thái Đạt / Chưa học / Đang học từng học phần | ✅ |
| `API-045` | UC-18 | `GET/POST/PUT /api/v1/semesters[/{maHK}]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_SEMESTER_CC_MANAGE` | Quản lý Năm học – Học kỳ (`LoaiKy`: `Chính` / `Hè`), kiểm tra `VAL-15` | ✅ |
| `API-046` | UC-18 | `GET/POST/PUT/PATCH /api/v1/certificate-types[/{maLoaiCC}]` | `MasterDataServlet` | `MASTER_VIEW` / `MASTER_SEMESTER_CC_MANAGE` | Danh mục Chứng chỉ đầu ra theo `(MaNganh, NienKhoaApDung)` | ✅ |

---

## Phân hệ 4 — Kế hoạch Mở lớp, TKB, Dạy bù & ĐKHP (`UC-19` – `UC-24` | `API-047` – `API-059`)

| Mã API | UC | HTTP & Endpoint | Servlet | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-047` | UC-19 | `GET/POST/PUT /api/v1/course-sections[/{maLHP}]` & `PATCH .../capacity` | `PlanningServlet` | `LHP_OPEN_SCHEDULE` | Mở LHP, kiểm tra `SiSoToiDa <= SucChua` (`422 ERR-PLAN-002`) & trùng lịch 3D (`422 ERR-PLAN-001`) | ✅ |
| `API-048` | UC-19 | `POST /api/v1/course-sections/check-conflict` | `PlanningServlet` | `LHP_OPEN_SCHEDULE` | Kiểm tra trùng lịch 3 chiều (Phòng · Giảng viên · Tuần/Thứ/Tiết) (`BR-07`) | ✅ |
| `API-049` | UC-20 | `PUT /api/v1/course-sections/{maLHP}/assign-lecturer` | `PlanningServlet` | `LHP_ASSIGN_GV` | GVK phân công Giảng viên giảng dạy (chặn gán chéo Khoa `403 ERR-RBAC-003` & trùng lịch GV) | ✅ |
| `API-050` | UC-21 | `GET /api/v1/timetables/me` (alias `/api/v1/students/me/timetable`) | `PlanningServlet` / `StudentServlet` | Đã đăng nhập | Thời khóa biểu hợp nhất (Lịch chuẩn + Dạy bù đã duyệt − Ngày nghỉ lễ `LichNghiLeJSON`) | ✅ |
| `API-051` | UC-21 | `GET/POST /api/v1/makeup-classes` | `PlanningServlet` | `DAYBU_REQUEST` | GV gửi phiếu xin dạy bù/chuyển lịch kèm kiểm tra trùng phòng/GV | ✅ |
| `API-052` | UC-21 | `POST /api/v1/makeup-classes/{id}/decide` | `PlanningServlet` | `DAYBU_APPROVE` | P.ĐT phê duyệt/từ chối dạy bù, cập nhật TKB tức thì | ✅ |
| `API-053` | UC-22 | `PUT /api/v1/semesters/{maHK}/registration-periods` | `MasterDataServlet` → `PlanningService` | `DKHP_PERIOD_CONFIG` | Cấu hình 2 đợt ĐKHP & hạn đóng HP (`VAL-15`, `422 ERR-PLAN-005`) | ✅ |
| `API-054` | UC-22 | `POST /api/v1/semesters/{maHK}/lock-registrations` | `MasterDataServlet` → `PlanningService` | `DKHP_PERIOD_CONFIG` | Chốt sổ ĐKHP, tự động tính công nợ học phí (`SoTinChi * DonGia * HeSo`) | ✅ |
| `API-055` | UC-23 | `GET /api/v1/registrations/open-sections` | `RegistrationServlet` | `DKHP_REGISTER_SELF` | Đọc RCSI danh sách LHP đang mở, tự gán nhãn `Học mới` / `Học lại` / `Học cải thiện` | ✅ |
| `API-056` | UC-23 | `POST /api/v1/registrations` | `RegistrationServlet` | `DKHP_REGISTER_SELF` | 3 điều kiện `BR-05`, giới hạn tín chỉ (`ERR-REG-004`), chặn cải thiện ≥ B (`ERR-REG-005`), khóa lạc quan `RowVersion` (`409 ERR-REG-002`, `SSD-02`) | ✅ |
| `API-057` | UC-23 | `PUT /api/v1/registrations/{maDK}/cancel` | `RegistrationServlet` | `DKHP_REGISTER_SELF` | Hủy mềm đăng ký (`Đã hủy đăng ký`, `BR-22`) & trả sĩ số nguyên tử | ✅ |
| `API-058` | UC-24 | `GET /api/v1/course-sections/under-enrolled` | `PlanningServlet` | `LHP_CANCEL_REQUEST` | Lọc danh sách LHP dưới sĩ số tối thiểu để đề xuất hủy / mở đặc thù | ✅ |
| `API-059` | UC-24 | `POST /api/v1/course-sections/cancel-requests` | `PlanningServlet` | `LHP_CANCEL_REQUEST` | Lập tờ trình Hủy lớp / Mở đặc thù trình TP.ĐT (`API-077`), tự sinh phiếu hoàn phí khi hủy | ✅ |

---

## Phân hệ 5 — Tài chính, BHYT, VietQR, Khóa 00h & Thù lao (`UC-25` – `UC-30` | `API-060` – `API-072`)

| Mã API | UC | HTTP & Endpoint | Servlet / Class | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-060` | UC-25 | `GET/PUT /api/v1/finance/semesters/{maHK}/fee-config` | `FinanceServlet` | `FIN_FEE_CONFIG` | Biểu phí tín chỉ, BHYT, BHTN, thù lao GV; khóa sửa khi đã chốt công nợ (`409 ERR-FIN-003`) | ✅ |
| `API-061` | UC-26 | `POST /api/v1/health-insurance/me` | `FinanceServlet` | `BHYT_SUBMIT_SELF` | SV nộp thẻ BHYT tự túc kèm ảnh (Private Storage, `VAL-10`) | ✅ |
| `API-062` | UC-26 | `POST /api/v1/health-insurance/{maPhieu}/decide` | `FinanceServlet` | `BHYT_EXEMPT_APPROVE` | CTSV duyệt/từ chối thẻ BHYT, tự động cập nhật `PhiBHYT` trên `CONG_NO_SINH_VIEN` | ✅ |
| `API-063` | UC-26 | `POST /api/v1/finance/policy-exemptions` | `FinanceServlet` | `BHYT_EXEMPT_APPROVE` | Ghi nhận miễn giảm học phí diện chính sách & khấu trừ công nợ | ✅ |
| `API-064` | UC-27 | `GET /api/v1/finance/me/debts` & `PATCH/PUT .../debts/{maCongNo}/bhtn` | `FinanceServlet` | `FIN_DEBT_SELF_VIEW` | Xem công nợ cá nhân & bật/tắt BHTN tự nguyện (bỏ qua khóa cổng HP `BR-23`) | ✅ |
| `API-065` | UC-27 | `POST /api/v1/vietqr-transactions/generate` | `FinanceServlet` | `FIN_VIETQR_SUBMIT` | Sinh mã VietQR EMVCo Napas247 Method 12 + CRC16 & `MaThamChieuQR` (`VAL-12`); chặn tạo khi còn GD chờ đối soát (`409 ERR-FIN-001`) | ✅ |
| `API-066` | UC-27 | `POST /api/v1/vietqr-transactions/{id}/receipt` | `FinanceServlet` | `FIN_VIETQR_SUBMIT` | SV tải ảnh biên lai chuyển khoản (Private Storage) chuyển `Chờ đối soát` | ✅ |
| `API-067` | UC-27 | `GET /api/v1/finance/debts/{maCongNo}/receipt-pdf` | `FinanceServlet` | `FIN_DEBT_SELF_VIEW` / `FIN_VIETQR_RECONCILE` | Xuất biên lai điện tử `BM-FIN-01.pdf` (OpenPDF, Unicode tiếng Việt) | ✅ |
| `API-068` | UC-28 | `GET /api/v1/vietqr-transactions/pending` | `FinanceServlet` | `FIN_VIETQR_RECONCILE` | Hàng đợi đối soát sao kê VietQR, gắn cờ quá hạn 24h ngày làm việc | ✅ |
| `API-069` | UC-28 | `POST /api/v1/vietqr-transactions/{id}/reconcile` | `FinanceServlet` | `FIN_VIETQR_RECONCILE` | Đối soát gạch nợ: chống trùng `MaGDNganHang` (`409 ERR-FIN-002`), mở khóa `CoKhoaCongHocPhi = 0` khi hết nợ (`BR-23`) | ✅ |
| `API-070` | UC-29 | **Internal Scheduler Jobs**: `scanOverdueFeeLock00h()` & `markOverdue24hWorkingHours()` | `PortalSchedulerListener` | Background Job | Job 1 (00:00 hằng ngày): khóa `CoKhoaCongHocPhi = 1` (tuyệt đối không sửa `CoCamThi`); Job 2 (15 phút): gắn `CoQuaHan24h = 1` sau 24h làm việc (trừ T7/CN & Lễ) | ✅ |
| `API-071` | UC-30 | `GET /api/v1/finance/refunds` & `POST /api/v1/finance/refunds/{id}/process` | `FinanceServlet` | `FIN_REFUND_PROCESS` | Xử lý hoàn phí / khấu trừ kỳ sau cho lớp bị hủy | ✅ |
| `API-072` | UC-30 | `GET /api/v1/finance/payroll[/export]` | `FinanceServlet` | `FIN_PAYROLL_EXPORT` | Quyết toán thù lao giảng dạy & xuất bảng thanh toán `.xlsx` | ✅ |

---

## Phân hệ 6 — Điểm danh, QT/GK, Phách ẩn danh & Phúc khảo (`UC-31` – `UC-37` | `API-073` – `API-089`)

| Mã API | UC | HTTP & Endpoint | Servlet | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-073` | UC-31 | `GET/POST /api/v1/course-sections/{maLHP}/attendance` | `PlanningServlet` → `AttendanceAndMidtermServlet` | `ATTENDANCE_MANAGE` | Điểm danh từng buổi; quy đổi `FLOOR(SoLanTre / 2)` (`BR-12`), cảnh báo `TyLeVang > 20.0%` | ✅ |
| `API-074` | UC-31 | `POST /api/v1/course-sections/{maLHP}/attendance/lock` | `PlanningServlet` → `AttendanceAndMidtermServlet` | `ATTENDANCE_MANAGE` | Khóa sổ điểm danh buổi cuối & chốt cờ `CoCamThi = 1` (chỉ do chuyên cần `BR-12`) | ✅ |
| `API-075` | UC-32 | `GET/PUT /api/v1/course-sections/{maLHP}/grades/midterm` | `PlanningServlet` → `AttendanceAndMidtermServlet` | `GRADE_QTGK_MANAGE` | Nhập điểm `DiemQT`, `DiemGK` (chặn sửa sau khi khóa `409 ERR-EXAM-002`) | ✅ |
| `API-076` | UC-32 | `POST /api/v1/course-sections/{maLHP}/grades/midterm/lock` | `PlanningServlet` → `AttendanceAndMidtermServlet` | `GRADE_QTGK_MANAGE` | Khóa sổ điểm QT/GK bắt buộc đầy đủ 100% SV | ✅ |
| `API-077` | UC-37* | `POST /api/v1/approvals/{maToTrinh}/decide` | `AppealAndApprovalServlet` | Theo `LoaiToTrinh` (`*APPROVE` / `*DECIDE`) | **Động cơ phê duyệt hợp nhất 2 cấp (TP.ĐT → BGH)**: Bắt buộc bất kiêm nhiệm `JWT != NguoiLap` (`403 ERR-RBAC-002`, `SSD-03`), hỗ trợ manifest JSON Private Storage tới 5.000 dòng | ✅ |
| `API-078` | UC-33 | `POST /api/v1/exams/nominations` | `ExamServlet` | `EXAM_NOMINATE_GV` | GVK đề cử GV coi thi & chấm thi trong phạm vi Khoa | ✅ |
| `API-079` | UC-33 | `PATCH /api/v1/exams/{maLHP}/paper-handover` | `ExamServlet` | `EXAM_NOMINATE_GV` | Xác nhận bàn giao đề thi niêm phong cho Khảo thí | ✅ |
| `API-080` | UC-34 | `POST /api/v1/exams/eligibility/run` & `GET .../bm-exam-01` | `ExamServlet` | `EXAM_ROOM_PHACH_MANAGE` | Rà soát điều kiện dự thi, chia phòng thi/SBD & xuất `BM-EXAM-01.xlsx` | ✅ |
| `API-081` | UC-34 | `POST /api/v1/exams/bags/generate-phach` | `ExamServlet` | `EXAM_ROOM_PHACH_MANAGE` | Sinh túi bài thi & số phách ẩn danh ngẫu nhiên (`PH...`) | ✅ |
| `API-082` | UC-34 | `PUT /api/v1/exams/bags/{maTui}/assign-grader` | `ExamServlet` | `EXAM_ROOM_PHACH_MANAGE` | Phân công GV chấm túi phách ẩn danh | ✅ |
| `API-083` | UC-34 | `GET /api/v1/students/me/exam-schedules` | `ExamServlet` | `EXAM_SCHEDULE_SELF_VIEW` | SV xem lịch thi, phòng thi, SBD cá nhân (exact-path override) | ✅ |
| `API-084` | UC-35 | `GET/PUT /api/v1/exams/bags/{maTui}/grades` & `/export` | `ExamServlet` | `EXAM_PHACH_GRADE` | **Ẩn danh tuyệt đối 5 cột** (`STT`, `MaTui`, `SoPhach`, `Diem/Vang`, `GhiChu` — zero `MaSV`/`HoTen`, `BR-13`), hỗ trợ JSON & `BM-EXAM-02.xlsx` | ✅ |
| `API-085` | UC-35 | `POST /api/v1/exams/bags/{maTui}/lock` | `ExamServlet` | `EXAM_PHACH_GRADE` | Khóa túi bài thi; chặn nếu chưa nhập đủ 100% phách (`422 ERR-EXAM-001`) | ✅ |
| `API-086` | UC-36 | `POST /api/v1/exams/course-sections/{maLHP}/merge-publish` | `ExamServlet` | `EXAM_MERGE_PUBLISH` | Ghép phách, làm tròn `HALF_UP` 1 số thập phân (`BR-14`), quy đổi 5 mức A/B/C/D/F (`VAL-06`), khóa `CoKhoaDiem = 1`, tính lại `TinChiTichLuy` & `CPA_ToanKhoa` | ✅ |
| `API-087` | UC-36 | `GET /api/v1/students/me/transcript` | `ExamServlet` | `TRANSCRIPT_SELF_VIEW` | SV xem bảng điểm cá nhân (chỉ điểm đã `CoKhoaDiem = 1`) & GPA/CPA | ✅ |
| `API-088` | UC-37 | `GET/POST/PATCH /api/v1/grade-appeals[/{maDonPK}]` | `AppealAndApprovalServlet` | `APPEAL_SUBMIT_SELF` / `APPEAL_PROCESS` | Phúc khảo trong ≤ 07 ngày (`422 ERR-EXAM-003`), tối đa 1 lần/học phần (`409 ERR-EXAM-004`) | ✅ |
| `API-089` | UC-37 | `POST /api/v1/grade-appeals/unlock-requests` | `AppealAndApprovalServlet` | `GRADE_UNLOCK_REQUEST` | Lập tờ trình Mở khóa Sửa điểm kèm ≤ 5 minh chứng (≤ 5MB/tệp → Private Storage) trình `API-077` | ✅ |

---

## Phân hệ 7 — CTSV, ĐRL 3 cấp, Chứng chỉ, Xét HV, Khóa luận, Tốt nghiệp & BI (`UC-38` – `UC-44` | `API-090` – `API-106`)

| Mã API | UC | HTTP & Endpoint | Servlet | Quyền (`MaQuyen`) | Quy tắc nghiệp vụ & Mã lỗi chính | TT |
| :---: | :---: | :--- | :--- | :--- | :--- | :---: |
| `API-090` | UC-38 | `POST /api/v1/ctsv/discipline/import` *(+ `POST /api/v1/ctsv/drl/init`, `PUT /api/v1/ctsv/semesters/{maHK}/deadlines`)* | `CtsvServlet` | `CTSV_DISCIPLINE_MANAGE` | Khởi tạo lô sàn 70đ (chống trùng `UNIQUE(MaSV,MaHocKy)`), cấu hình `MocDKHP_DRL_JSON`, Import `.xlsx` SHCD (-10đ) & Khám SK (-5đ) Partial Commit; không trừ do HP/BHYT (`BR-17`) | ✅ |
| `API-091` | UC-38 | `GET/POST /api/v1/ctsv/residence/me` *(alias `POST /api/v1/students/me/residence`)* | `CtsvServlet` | `CTSV_RESIDENCE_SUBMIT` | SV khai báo Nội/Ngoại trú + ảnh VNeID (Private Storage, chống xem chéo `403 ERR-RBAC-003`) | ✅ |
| `API-092` | UC-38 | `GET/POST/PUT/PATCH /api/v1/ctsv/activities[/{maHD}[/status]]` & `POST .../participants/import` | `CtsvServlet` | `CTSV_ACTIVITY_MANAGE` | Quản lý `HOAT_DONG_CTSV` & Import `.xlsx` SV tham gia (bỏ qua dòng trùng `PK(MaHoatDong,MaSV)`, `DiemCongMuc3 = MIN(20,...)`, cộng dồn đầy đủ `TongNgayCTXH` — `BR-19`) | ✅ |
| `API-093` | UC-39 | `GET/PUT /api/v1/drl/me` *(alias `POST /api/v1/drl/me/submit`)* | `CtsvServlet` | `DRL_SELF_SUBMIT` | SV chấm ĐRL Cấp 1 theo 5 tiêu chí (`VAL-07`: M1 0–20 độc lập GPA, M2 ≤ 25−TrừM2, M3 khóa theo cộng M3, M4 0–25, M5 0–10, `CLAMP 0–100`) | ✅ |
| `API-094` | UC-39 | `POST /api/v1/drl/{maPhieu}/cvht-decide` *(+ `GET /api/v1/drl/advisor/pending`)* | `CtsvServlet` | `DRL_CVHT_APPROVE` | CVHT duyệt/trả về Cấp 2 (chỉ lớp mình chủ nhiệm → ngoài lớp trả `403 ERR-RBAC-003`) | ✅ |
| `API-095` | UC-39 | `POST /api/v1/drl/semesters/{maHK}/ctsv-lock` *(+ `POST /api/v1/drl/{maPhieu}/ctsv-lock`, `GET .../export`)* | `CtsvServlet` | `DRL_CTSV_LOCK` | CTSV chốt Cấp 3 + 6 mức xếp loại; chặn chốt vượt cấp chưa qua C2 (`409 ERR-CTSV-001` — `BR-18`); xuất `BM-CTSV-01.xlsx` | ✅ |
| `API-096` | UC-40 | `POST /api/v1/certificates/me` *(+ `GET /api/v1/certificates`)* | `CertificateServlet` | `CERT_SUBMIT_SELF` | SV nộp chứng chỉ quốc tế kèm tệp scan (Private Storage `certificates/`) | ✅ |
| `API-097` | UC-40 | `POST /api/v1/certificates/{id}/verify` | `CertificateServlet` | `CERT_VERIFY_ISSUE` | CV.PĐT hậu kiểm `VALID` (`Hợp lệ`) / `REJECT` (`Từ chối` kèm lý do) | ✅ |
| `API-098` | UC-40 | `POST /api/v1/certificates/internal-issue` | `CertificateServlet` | `CERT_VERIFY_ISSUE` | Lập danh sách cấp phát chứng chỉ nội bộ (GDQP-AN, GDTC) → `TO_TRINH_PHE_DUYET` trình 2 cấp TP.ĐT → BGH (`API-077`) | ✅ |
| `API-099` | UC-41 | `POST /api/v1/evaluations/run` *(+ `GET /api/v1/evaluations`)* | `EvaluationServlet` | `ACAD_EVAL_RUN` | `ACADEMIC_WARNING`, `DISMISSAL`, `SCHOLARSHIP`: bắt buộc Học kỳ Chính (Kỳ Hè → `422 ERR-VAL-001`, đúng ngưỡng `BR-20`); `PRE_GRADUATION`: độc lập HK, đọc động CTK & `CoTienQuyetKL = 1`; xử lý set-based/batch `< 60s / 5.000 SV` (`NFR-05`) | ✅ |
| `API-100` | UC-42 | `GET/POST/PUT/PATCH /api/v1/theses/batches[/{maKhoaLuan}]` | `ThesisServlet` | `THESIS_MANAGE` | Quản lý Đợt Khóa luận độc lập học kỳ (`DotSo BETWEEN 1 AND 12`, mặc định Đợt 1 Tháng 5 `05-01`, Đợt 2 Tháng 11 `11-01`, mở rộng đợt bổ sung) | ✅ |
| `API-101` | UC-42 | `GET/POST /api/v1/theses/registrations` | `ThesisServlet` | `THESIS_MANAGE` | GVK gán đề tài, GVHD, GVPB, Hội đồng: bắt buộc `CoDatTienTN == 1` (`422 ERR-GRAD-001`) & SV thuộc Khoa GVK (`403 ERR-RBAC-003`) | ✅ |
| `API-102` | UC-42 | `PATCH /api/v1/theses/registrations/{id}/defense-eligibility` | `ThesisServlet` | `THESIS_GV_GRADE` | GVHD duyệt bảo vệ (`0` → `Không được bảo vệ`, tự gán `0.0 / F`; `1` → `Đủ điều kiện bảo vệ`) | ✅ |
| `API-103` | UC-42 | `PUT /api/v1/theses/registrations/{id}/grades` | `ThesisServlet` | `THESIS_GV_GRADE` / `THESIS_MANAGE` | Chấm 3 đầu điểm (`= 100%`, `422 ERR-PLAN-004`) & khóa sổ bảo vệ: chặn nếu `CoChoPhepBaoVe != 1` (`422 ERR-GRAD-001`), làm tròn `BR-14`, lưu trực tiếp trên `DANG_KY_KHOA_LUAN` & tính lại `TinChiTichLuy`, `CPA_ToanKhoa` (`UNION ALL`) | ✅ |
| `API-104` | UC-43 | `POST /api/v1/graduations/batches/{maDotXetTN}/run` *(+ `GET /api/v1/graduations/overview`)* | `GraduationServlet` | `GRAD_EVAL_RUN` | Chạy độc lập học kỳ theo `(NamXetTN, MaDotXetTN)`, đọc động 4 ĐK từ `CHUONG_TRINH_KHUNG` & `DANH_MUC_CHUNG_CHI`, chụp `NguongApDungJSON` + `DatDK1..DatDK4`, gom SV đạt 4/4 lập `TO_TRINH_PHE_DUYET` (TP.ĐT → `Đủ điều kiện tốt nghiệp`; BGH → `Đã tốt nghiệp`, cấp `SoHieuVanBang`, đóng băng `ERR-GRAD-002`) | ✅ |
| `API-105` | UC-43 | `GET /api/v1/students/me/graduation-progress` | `GraduationServlet` | `SV_PROFILE_SELF_VIEW` | Trả JSON 4 thanh tiến độ tốt nghiệp khớp mẫu FRS v1.2 Final (Mục 8.6) | ✅ |
| `API-106` | UC-44 | `GET /api/v1/analytics/dashboard-bi?maHocKy=&maKhoa=&nienKhoa=` | `AnalyticsServlet` | `DASHBOARD_BI_VIEW` | Chỉ tổng hợp VietQR `TrangThai = N'Đã xác nhận'` & điểm `CoKhoaDiem = 1` (`EXEC-01`); lọc widget theo Vai trò; cache bộ nhớ TTL 30 giây (`P95 < 1.5s`) | ✅ |

---

## Danh sách 4 Job nền trong `PortalSchedulerListener` (Timezone `Asia/Ho_Chi_Minh`)

| STT | Phương thức | Lịch chạy | Phạm vi nghiệp vụ | Quy tắc đảm bảo |
| :---: | :--- | :--- | :--- | :--- |
| **Job 1** | `scanOverdueFeeLock00h()` (`API-070`) | `00:00:00` hằng ngày (+30s startup catch-up) | Quét công nợ quá `HanChotDongHP` → bật `TAI_KHOAN.CoKhoaCongHocPhi = 1` | Idempotent; tuyệt đối không chạm `CoCamThi` (`BR-23`) |
| **Job 2** | `markOverdue24hWorkingHours()` (`API-070`) | Mỗi `15 phút` | Quét giao dịch VietQR `Chờ đối soát` quá `24.0` giờ làm việc (trừ T7/CN & `LichNghiLeJSON`) → bật `CoQuaHan24h = 1` | Idempotent (`BR-11`) |
| **Job 3** | `autoTransitionExpiredDrlLevel1()` (`UC-39`) | `00:05:00` hằng ngày (+45s startup catch-up) | Áp `-10đ` nếu quá `hanCuTru`; tự kết chuyển phiếu ĐRL quá `hanCap1SV` sang `Chờ CVHT duyệt` với điểm `CLAMP(70 - DiemTruMuc2 + DiemCongMuc3, 0, 100)` | Idempotent (`BR-17`) |
| **Job 4** | `autoOpenDefaultThesisBatches()` (`UC-42`) | `00:10:00` hằng ngày (+60s startup catch-up) | Tự tạo & mở 2 đợt Khóa luận mặc định hằng năm (Đợt 1 Tháng 5 `05-01`, Đợt 2 Tháng 11 `11-01`) | Idempotent (`CHECK DotSo BETWEEN 1 AND 12`) |

---

## Cổng tương thích bổ sung cho Portal 1 (HTML/JS) & Portal 2 (ASP.NET Core MVC)

- `GET /api/v1/admin/overview`, `GET /api/v1/master-data`, `GET /api/v1/planning`, `GET /api/v1/finance`, `GET /api/v1/exams`, `GET /api/v1/ctsv`, `GET /api/v1/graduations/overview` — tổng hợp ViewModel cho các màn hình quản trị Portal 2 mà không gây xung đột route RESTful chuẩn.
- `GET /api/v1/students/me/ctsv`, `POST /api/v1/students/me/residence`, `POST /api/v1/drl/me/submit`, `GET /api/v1/students/me/timetable`, `PUT /api/v1/finance/me/debts/{maCongNo}/bhtn` — tương thích 100% với `portal1-web/js/apiClient.js`.
- Tất cả 23 `@WebServlet` đã kiểm chứng không chồng lấn `urlPatterns` trên Apache Tomcat 9.0.x (áp dụng cơ chế exact-match precedence của Servlet 4.0 cho `/api/v1/students/me/*`).
