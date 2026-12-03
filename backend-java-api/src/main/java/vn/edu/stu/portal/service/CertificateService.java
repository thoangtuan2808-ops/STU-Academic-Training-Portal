package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.CertificateDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Business service for Module 7 Part B: International Certificate Submission (Private Storage),
 * CV.PĐT Verification (VALID/REJECT), and Internal Certificate 2-Tier Issuance via API-077
 * (UC-40 | API-096..098 | BR-21, NFR-02).
 */
public class CertificateService {

    private static volatile CertificateService instance;

    public static CertificateService getInstance() {
        if (instance == null) {
            synchronized (CertificateService.class) {
                if (instance == null) {
                    instance = new CertificateService();
                }
            }
        }
        return instance;
    }

    public Map<String, Object> listMyCertificates(AuthPrincipal principal) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            Map<String, Object> ctk = MasterDataDao.getInstance().findCurriculumById(conn, String.valueOf(sv.get("maCTK")));
            String maNganh = ctk != null ? String.valueOf(ctk.get("maNganh")) : String.valueOf(sv.get("maNganh"));
            String nienKhoa = ctk != null ? String.valueOf(ctk.get("nienKhoaApDung")) : String.valueOf(sv.get("nienKhoa"));

            List<Map<String, Object>> required = CertificateDao.getInstance()
                    .listCertTypesByMajorAndCohort(conn, maNganh, nienKhoa);
            List<Map<String, Object>> submitted = CertificateDao.getInstance()
                    .listCertificates(conn, maSV, null, null, null, null);

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maSV", maSV);
            out.put("maNganh", maNganh);
            out.put("nienKhoaApDung", nienKhoa);
            out.put("requiredCertificates", required);
            out.put("submittedCertificates", submitted);
            return out;
        }
    }

    public List<Map<String, Object>> listCertificatesAdmin(String maSV, String loaiCapPhat,
                                                           String trangThaiCC, String maLoaiCC, String keyword)
            throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return CertificateDao.getInstance().listCertificates(conn, maSV, loaiCapPhat, trangThaiCC, maLoaiCC, keyword);
        }
    }

    /**
     * API-096: Student submits international certificate + scan file (.jpg/.png/.pdf <= 5MB -> Private Storage).
     */
    public Map<String, Object> submitMyInternationalCertificate(AuthPrincipal principal, String maLoaiCCRaw,
                                                                String soHieuRaw, String ngayCapRaw,
                                                                String ketQuaRaw, String fileName, byte[] fileBytes)
            throws Exception {
        String maSV = principal.getMaTaiKhoan();
        String maLoaiCC = req(maLoaiCCRaw, "maLoaiCC").toUpperCase(Locale.ROOT);
        String soHieu = req(soHieuRaw, "soHieuChungChi");
        if (soHieu.length() > 50) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số hiệu chứng chỉ tối đa 50 ký tự.");
        }
        String ketQua = req(ketQuaRaw, "ketQuaDiemSo");
        if (ketQua.length() > 50) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Kết quả / điểm số chứng chỉ tối đa 50 ký tự.");
        }
        LocalDate ngayCap = (ngayCapRaw == null || ngayCapRaw.isBlank())
                ? TimeUtil.today()
                : ValidationUtil.parseIsoDateOrThrow(ngayCapRaw, "ngayCap");
        if (ngayCap.isAfter(TimeUtil.today())) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày cấp chứng chỉ không được lớn hơn ngày hiện tại (VAL-01).");
        }

        // Enforce VAL-10: Magic Bytes (.jpg/.png/.pdf) <= 5MB -> Private Storage GUID
        if (fileBytes == null || fileBytes.length == 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Bắt buộc tải lên tệp scan chứng chỉ quốc tế (.jpg / .png / .pdf <= 5MB – VAL-10).");
        }
        FileStorageService.StoredFile stored = FileStorageService.getInstance()
                .store(fileName == null ? "certificate.pdf" : fileName,
                        fileBytes, FileStorageService.FileCategory.CERTIFICATE_SCAN);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }

            Map<String, Object> certType = CertificateDao.getInstance().findCertTypeById(conn, maLoaiCC);
            if (certType == null || !"Đang áp dụng".equals(certType.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001,
                        "Loại chứng chỉ [" + maLoaiCC + "] không tồn tại hoặc đã ngừng áp dụng.");
            }
            if (!"Quốc tế".equals(certType.get("loaiCapPhat"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Sinh viên chỉ được tự nộp chứng chỉ diện Quốc tế (chứng chỉ Nội bộ do Phòng Đào tạo cấp phát).");
            }
            String svNganh = String.valueOf(sv.get("maNganh"));
            String certNganh = String.valueOf(certType.get("maNganh"));
            if (!svNganh.equalsIgnoreCase(certNganh)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Chứng chỉ [" + maLoaiCC + "] không thuộc ngành đào tạo [" + svNganh + "] của sinh viên.");
            }

            int maCC = CertificateDao.getInstance().insertCertificate(
                    conn, maSV, maLoaiCC, null, soHieu, ngayCap, ketQua, stored.getGuidFileName(), "Chờ duyệt"
            );
            Map<String, Object> created = CertificateDao.getInstance().findCertificateById(conn, maCC);
            AuditLogDao.getInstance().insert(conn, maSV, null,
                    "Sinh viên nộp minh chứng Chứng chỉ quốc tế", "CHUNG_CHI_SINH_VIEN", String.valueOf(maCC),
                    null, created, "Nộp chứng chỉ quốc tế lưu Private Storage (UC-40 / API-096).");
            return created;
        });
    }

    /**
     * API-097: CV.PĐT verifies international certificate ('VALID' -> Hợp lệ / 'REJECT' -> Từ chối).
     */
    public Map<String, Object> verifyCertificate(AuthPrincipal actor, int maCC_SV,
                                                 String decisionRaw, String lyDoTuChoiRaw) throws Exception {
        String decision = req(decisionRaw, "decision").toUpperCase(Locale.ROOT);
        boolean isValid;
        if ("VALID".equals(decision) || "APPROVE".equals(decision)) {
            isValid = true;
        } else if ("REJECT".equals(decision)) {
            isValid = false;
        } else {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Quyết định hậu kiểm chứng chỉ chỉ nhận VALID hoặc REJECT.");
        }
        String lyDo = lyDoTuChoiRaw == null ? "" : lyDoTuChoiRaw.trim();
        if (!isValid && lyDo.length() < 5) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập lý do từ chối chứng chỉ (tối thiểu 5 ký tự).");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = CertificateDao.getInstance().findCertificateById(conn, maCC_SV);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ chứng chỉ #" + maCC_SV + ".");
            }
            if ("Đã tốt nghiệp".equals(old.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            String curStatus = String.valueOf(old.get("trangThaiCC"));
            if (!"Chờ duyệt".equals(curStatus)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Chứng chỉ #" + maCC_SV + " đã được xử lý ở trạng thái [" + curStatus + "].");
            }

            String nextStatus = isValid ? "Hợp lệ" : "Từ chối";
            CertificateDao.getInstance().updateVerificationDecision(
                    conn, maCC_SV, actor.getMaTaiKhoan(), nextStatus, isValid ? null : lyDo
            );
            Map<String, Object> updated = CertificateDao.getInstance().findCertificateById(conn, maCC_SV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    isValid ? "Hậu kiểm Chứng chỉ QT – Hợp lệ" : "Hậu kiểm Chứng chỉ QT – Từ chối",
                    "CHUNG_CHI_SINH_VIEN", String.valueOf(maCC_SV),
                    Map.of("trangThaiCC", curStatus),
                    Map.of("trangThaiCC", nextStatus, "lyDoTuChoi", isValid ? "" : lyDo),
                    isValid ? "Xác nhận chứng chỉ quốc tế hợp lệ (API-097)." : lyDo);
            return updated;
        });
    }

    /**
     * API-098: CV.PĐT prepares internal certificate issuance list (single or batch) and submits a 2-tier
     * TO_TRINH_PHE_DUYET (TP.ĐT -> BGH via API-077 -> automatically transitions to 'Đã cấp phát').
     */
    public Map<String, Object> createInternalCertificateIssueProposal(AuthPrincipal actor,
                                                                      List<Map<String, Object>> items,
                                                                      String tieuDeRaw, String lyDoRaw)
            throws Exception {
        if (items == null || items.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Danh sách sinh viên đề nghị cấp chứng chỉ nội bộ không được trống.");
        }
        String lyDo = (lyDoRaw == null || lyDoRaw.isBlank())
                ? "Phòng Đào tạo lập danh sách đề nghị cấp phát chứng chỉ nội bộ (GDQP/GDTC) trình TP.ĐT & BGH duyệt."
                : lyDoRaw.trim();

        return DataSourceProvider.inTransaction(conn -> {
            List<Integer> insertedIds = new ArrayList<>();
            List<Map<String, Object>> createdCerts = new ArrayList<>();

            for (int i = 0; i < items.size(); i++) {
                Map<String, Object> it = items.get(i);
                String maSV = req(strVal(it.get("maSV")), "items[" + i + "].maSV").toUpperCase(Locale.ROOT);
                String maLoaiCC = req(strVal(it.get("maLoaiCC")), "items[" + i + "].maLoaiCC").toUpperCase(Locale.ROOT);
                String soHieu = strVal(it.get("soHieuChungChi"));
                if (soHieu == null || soHieu.isBlank()) {
                    soHieu = "NB-" + TimeUtil.today().getYear() + "-" + maSV + "-" + (i + 1);
                }
                if (soHieu.length() > 50) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Số hiệu chứng chỉ tối đa 50 ký tự.");
                }
                String ketQua = strVal(it.get("ketQuaDiemSo"));
                if (ketQua == null || ketQua.isBlank()) ketQua = strVal(it.get("ketQua"));
                if (ketQua == null || ketQua.isBlank()) ketQua = "Đạt";

                String ngayCapRaw = strVal(it.get("ngayCap"));
                LocalDate ngayCap = (ngayCapRaw == null || ngayCapRaw.isBlank())
                        ? TimeUtil.today()
                        : ValidationUtil.parseIsoDateOrThrow(ngayCapRaw, "ngayCap");
                if (ngayCap.isAfter(TimeUtil.today())) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày cấp chứng chỉ không được lớn hơn ngày hiện tại.");
                }

                Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
                if (sv == null) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy sinh viên [" + maSV + "].");
                }
                if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                    throw AppException.of(ErrorCodes.ERR_GRAD_002);
                }
                Map<String, Object> certType = CertificateDao.getInstance().findCertTypeById(conn, maLoaiCC);
                if (certType == null || !"Đang áp dụng".equals(certType.get("trangThai"))) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001,
                            "Loại chứng chỉ [" + maLoaiCC + "] không tồn tại hoặc đã ngừng áp dụng.");
                }
                if (!"Nội bộ".equals(certType.get("loaiCapPhat"))) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Chứng chỉ [" + maLoaiCC + "] không thuộc diện cấp phát Nội bộ.");
                }

                // Keep 'Chờ duyệt' until 2-tier approval (TP.ĐT -> BGH via API-077) completes -> 'Đã cấp phát'
                int maCC = CertificateDao.getInstance().insertCertificate(
                        conn, maSV, maLoaiCC, actor.getMaTaiKhoan(), soHieu, ngayCap, ketQua, null, "Chờ duyệt"
                );
                insertedIds.add(maCC);
                createdCerts.add(CertificateDao.getInstance().findCertificateById(conn, maCC));
            }

            // Build MaThamChieu + optional Private Storage manifest JSON for large batches
            String joinedIds = joinInts(insertedIds);
            String maThamChieu;
            String fileMinhChung = null;
            if (joinedIds.length() <= 50) {
                maThamChieu = joinedIds;
            } else {
                maThamChieu = "CC_NB_" + TimeUtil.today().getYear() + "_" + insertedIds.size() + "SV";
                Map<String, Object> manifest = new LinkedHashMap<>();
                manifest.put("type", "CHUNG_CHI_NOI_BO");
                manifest.put("certificateIds", insertedIds);
                fileMinhChung = FileStorageService.getInstance()
                        .storeProposalManifestJson("cc_noibo", JsonUtil.toJson(manifest));
            }

            String tieuDe = (tieuDeRaw != null && !tieuDeRaw.isBlank())
                    ? tieuDeRaw.trim()
                    : ("Tờ trình cấp phát Chứng chỉ nội bộ (" + insertedIds.size() + " sinh viên)");
            String chiTietDeXuat = "Cấp phát " + insertedIds.size() + " chứng chỉ nội bộ (chuyển trạng thái Đã cấp phát sau QĐ BGH).";

            int maToTrinh = ApprovalDao.getInstance().insertProposal(
                    conn, actor.getMaTaiKhoan(), "CHUNG_CHI_NOI_BO", maThamChieu,
                    tieuDe, "Chờ duyệt (" + insertedIds.size() + " hồ sơ)", chiTietDeXuat,
                    lyDo, fileMinhChung, null, "Chờ Trưởng P.ĐT duyệt"
            );
            Map<String, Object> proposal = ApprovalDao.getInstance().findById(conn, maToTrinh);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Lập tờ trình cấp phát Chứng chỉ nội bộ", "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                    null, Map.of("maToTrinh", maToTrinh, "certificateCount", insertedIds.size(), "certificateIds", insertedIds),
                    lyDo);

            Map<String, Object> out = new LinkedHashMap<>();
            // If single item, also expose top-level fields for Portal 2 InternalCertificateIssueDto compatibility
            if (createdCerts.size() == 1) {
                out.putAll(createdCerts.get(0));
            }
            out.put("maToTrinh", maToTrinh);
            out.put("proposal", proposal);
            out.put("totalCertificates", createdCerts.size());
            out.put("certificates", createdCerts);
            return out;
        });
    }

    private static String joinInts(List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(ids.get(i));
        }
        return sb.toString();
    }

    private static String strVal(Object o) {
        return o == null ? null : String.valueOf(o).trim();
    }

    private static String req(String val, String field) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + field + "] không được để trống.");
        }
        return val.trim();
    }
}
