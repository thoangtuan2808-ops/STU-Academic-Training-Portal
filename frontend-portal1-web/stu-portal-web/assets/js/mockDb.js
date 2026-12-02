/**
 * Mock Database chuẩn cấu trúc ERD v7 (37 Bảng – 62 FK) & FRS v1.1.
 * Lưu bền vững trên localStorage để người dùng trải nghiệm tương tác thật
 * trước khi kết nối Java Core API.
 */
window.STU = window.STU || {};

window.STU.MockDb = (function () {
  const STORAGE_KEY = window.STU.CONFIG.STORAGE_KEYS.MOCK_DB;

  function createSeedData() {
    const today = new Date();
    const fmtDate = (offsetDays) => {
      const d = new Date(today.getTime() + offsetDays * 86400000);
      const p = (n) => String(n).padStart(2, "0");
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
    };

    return {
      semester: {
        maHocKy: "HK1_2627",
        tenHocKy: "Học kỳ 1 – Năm học 2026–2027",
        loaiKy: "Chính",
        trangThaiDotDK: "Mở đăng ký chính thức",
        dotDKMoTa: "08:00 20/11/2026 – 23:59 30/11/2026 (+07:00)",
        ngayHanChotHocPhi: "2026-12-15",
        donGiaTinChi: 650000
      },

      accounts: {
        GV0142: {
          maTaiKhoan: "GV0142",
          passwordPlain: "Stu@2026",
          emailTruong: "tam.nm@stu.edu.vn",
          coDoiMK: true,
          coKhoaCongHocPhi: false,
          trangThaiTK: "Đang hoạt động",
          roles: ["ROLE_GIANGVIEN", "ROLE_CVHT"], // Kiêm nhiệm Giảng viên + CVHT (RBAC 4 bảng)
          permissions: [
            "AUTH_SELF_PWD", "NOTI_VIEW", "GV_PROFILE_SELF_VIEW", "SV_PROFILE_VIEW",
            "DAYBU_REQUEST", "ATTENDANCE_MANAGE", "GRADE_QTGK_MANAGE",
            "EXAM_PHACH_GRADE", "GRADE_UNLOCK_REQUEST", "THESIS_GV_GRADE", "DRL_CVHT_APPROVE"
          ]
        },
        GV0089: {
          maTaiKhoan: "GV0089",
          passwordPlain: "Stu@2026",
          emailTruong: "duc.pm@stu.edu.vn",
          coDoiMK: true,
          coKhoaCongHocPhi: false,
          trangThaiTK: "Đang hoạt động",
          roles: ["ROLE_GIANGVIEN"],
          permissions: [
            "AUTH_SELF_PWD", "NOTI_VIEW", "GV_PROFILE_SELF_VIEW",
            "DAYBU_REQUEST", "ATTENDANCE_MANAGE", "GRADE_QTGK_MANAGE",
            "EXAM_PHACH_GRADE", "GRADE_UNLOCK_REQUEST", "THESIS_GV_GRADE"
          ]
        },
        DH52302228: {
          maTaiKhoan: "DH52302228",
          passwordPlain: "Stu@2026", // Chỉ dùng trong Mock Mode; Live API dùng BCrypt
          emailTruong: "dh52302228@stu.edu.vn",
          coDoiMK: true,
          coKhoaCongHocPhi: false,
          trangThaiTK: "Đang hoạt động",
          roles: ["ROLE_SINHVIEN"],
          permissions: [
            "AUTH_SELF_PWD", "NOTI_VIEW", "SV_PROFILE_SELF_VIEW", "MASTER_VIEW",
            "DKHP_REGISTER_SELF", "FIN_DEBT_SELF_VIEW", "FIN_VIETQR_SUBMIT",
            "BHYT_SUBMIT_SELF", "APPEAL_SUBMIT_SELF", "CERT_SUBMIT_SELF", "DRL_SELF_SUBMIT"
          ]
        },
        DH52301845: {
          maTaiKhoan: "DH52301845",
          passwordPlain: "Stu@2026",
          emailTruong: "dh52301845@stu.edu.vn",
          coDoiMK: true,
          coKhoaCongHocPhi: false,
          trangThaiTK: "Đang hoạt động",
          roles: ["ROLE_SINHVIEN"],
          permissions: [
            "AUTH_SELF_PWD", "NOTI_VIEW", "SV_PROFILE_SELF_VIEW", "MASTER_VIEW",
            "DKHP_REGISTER_SELF", "FIN_DEBT_SELF_VIEW", "FIN_VIETQR_SUBMIT",
            "BHYT_SUBMIT_SELF", "APPEAL_SUBMIT_SELF", "CERT_SUBMIT_SELF", "DRL_SELF_SUBMIT"
          ]
        },
        DH52403110: {
          maTaiKhoan: "DH52403110",
          passwordPlain: "Stu@2026",
          emailTruong: "dh52403110@stu.edu.vn",
          coDoiMK: true,
          coKhoaCongHocPhi: true, // Đang bị Khóa cổng quá hạn học phí
          trangThaiTK: "Đang hoạt động",
          roles: ["ROLE_SINHVIEN"],
          permissions: [
            "AUTH_SELF_PWD", "NOTI_VIEW", "SV_PROFILE_SELF_VIEW", "MASTER_VIEW",
            "DKHP_REGISTER_SELF", "FIN_DEBT_SELF_VIEW", "FIN_VIETQR_SUBMIT",
            "BHYT_SUBMIT_SELF", "APPEAL_SUBMIT_SELF", "CERT_SUBMIT_SELF", "DRL_SELF_SUBMIT"
          ]
        }
      },

      students: {
        DH52302228: {
          maSV: "DH52302228", hoTen: "Trần Hoàng Tuấn", ngaySinh: "2005-05-15", gioiTinh: "Nam",
          soCCCD: "079205001234", emailTruong: "dh52302228@stu.edu.vn", dienThoai: "0901 234 567",
          noiSinh: "Đồng Tháp", danToc: "Kinh", tonGiao: "Không", quocTich: "Việt Nam",
          diaChiThuongTru: "TP. Sa Đéc, Tỉnh Đồng Tháp",
          diaChiTamTru: "180 Cao Lỗ, Phường 4, Quận 8, TP. Hồ Chí Minh",
          maLopHC: "D23_TH03", nienKhoa: "D23", nienKhoaHienThi: "2023 – 2027 (D23)",
          tenNganh: "Công nghệ Thông tin", maNganh: "CNTT", tenKhoa: "Khoa Công nghệ Thông tin", maKhoa: "CNTT",
          bacHeDaoTao: "Đại học chính quy", maCTK: "CTK_CNTT_K23", cvhtHoTen: "ThS. Nguyễn Minh Tâm",
          trangThaiHocVu: "Đang học", tinChiTichLuy: 112, cpaToanKhoa: 3.24, tongNgayCTXH: 12.5,
          soLanCanhBaoLuyKe: 0, coCanhBaoKyTruoc: false, coDatTienTN: true
        },
        DH52301845: {
          maSV: "DH52301845", hoTen: "Lê Minh Khoa", ngaySinh: "2005-09-22", gioiTinh: "Nam",
          soCCCD: "079205008821", emailTruong: "dh52301845@stu.edu.vn", dienThoai: "0912 889 432",
          noiSinh: "TP. Hồ Chí Minh", danToc: "Kinh", tonGiao: "Không", quocTich: "Việt Nam",
          diaChiThuongTru: "Quận 8, TP. Hồ Chí Minh", diaChiTamTru: "Quận 8, TP. Hồ Chí Minh",
          maLopHC: "D23_TH03", nienKhoa: "D23", nienKhoaHienThi: "2023 – 2027 (D23)",
          tenNganh: "Công nghệ Thông tin", maNganh: "CNTT", tenKhoa: "Khoa Công nghệ Thông tin", maKhoa: "CNTT",
          bacHeDaoTao: "Đại học chính quy", maCTK: "CTK_CNTT_K23", cvhtHoTen: "ThS. Nguyễn Minh Tâm",
          trangThaiHocVu: "Cảnh báo học vụ", tinChiTichLuy: 78, cpaToanKhoa: 1.68, tongNgayCTXH: 8.5,
          soLanCanhBaoLuyKe: 1, coCanhBaoKyTruoc: true, coDatTienTN: false
        },
        DH52403110: {
          maSV: "DH52403110", hoTen: "Nguyễn Quốc Bảo", ngaySinh: "2006-11-11", gioiTinh: "Nam",
          soCCCD: "079206009940", emailTruong: "dh52403110@stu.edu.vn", dienThoai: "0938 411 205",
          noiSinh: "Long An", danToc: "Kinh", tonGiao: "Không", quocTich: "Việt Nam",
          diaChiThuongTru: "TP. Tân An, Tỉnh Long An", diaChiTamTru: "Quận 8, TP. Hồ Chí Minh",
          maLopHC: "D24_TH02", nienKhoa: "D24", nienKhoaHienThi: "2024 – 2028 (D24)",
          tenNganh: "Công nghệ Thông tin (CLC)", maNganh: "CNTT_CLC", tenKhoa: "Khoa Công nghệ Thông tin", maKhoa: "CNTT",
          bacHeDaoTao: "Đại học chính quy (CLC)", maCTK: "CTK_CNTT_K24_CLC", cvhtHoTen: "TS. Phạm Minh Đức",
          trangThaiHocVu: "Đang học", tinChiTichLuy: 64, cpaToanKhoa: 2.85, tongNgayCTXH: 6.0,
          soLanCanhBaoLuyKe: 0, coCanhBaoKyTruoc: false, coDatTienTN: false
        }
      },

      // ERD v7: CHUONG_TRINH_KHUNG kèm 5 cột ngưỡng động theo Niên khóa (BR-24)
      curricula: {
        CTK_CNTT_K23: {
          maCTK: "CTK_CNTT_K23", maNganh: "CNTT", nienKhoaApDung: "D23", phienBan: "v2023.1",
          tongTinChiChuan: 135,
          tyLeTinChiTienTN: 80,
          soTinChiNoToiDaTienTN: 8,
          cpaToiThieuTienTN: 2.00,
          cpaToiThieuTN: 2.00,
          soNgayCTXHToiThieu: 10.0,
          trangThai: "Đang áp dụng",
          courses: [
            { maMonHoc: "CS101", tenMonHoc: "Nhập môn Lập trình", soTinChi: 3, hocKyDuKien: 1, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS101.pdf" },
            { maMonHoc: "CS201", tenMonHoc: "Cấu trúc dữ liệu & Giải thuật", soTinChi: 3, hocKyDuKien: 3, loaiHocPhan: "Bắt buộc", coTienQuyetKL: true, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS201.pdf" },
            { maMonHoc: "CS205", tenMonHoc: "Mạng máy tính", soTinChi: 3, hocKyDuKien: 4, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "20-20-60", fileDeCuong: "DC_CS205.pdf" },
            { maMonHoc: "CS210", tenMonHoc: "Hệ điều hành", soTinChi: 3, hocKyDuKien: 4, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS210.pdf" },
            { maMonHoc: "CS301", tenMonHoc: "Phân tích Thiết kế Hệ thống Thông tin", soTinChi: 3, hocKyDuKien: 5, loaiHocPhan: "Bắt buộc", coTienQuyetKL: true, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS301.pdf" },
            { maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", soTinChi: 4, hocKyDuKien: 6, loaiHocPhan: "Bắt buộc", coTienQuyetKL: true, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS315.pdf" },
            { maMonHoc: "CS402", tenMonHoc: "Quản trị Cơ sở dữ liệu SQL Server", soTinChi: 3, hocKyDuKien: 7, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS402.pdf" },
            { maMonHoc: "CS410", tenMonHoc: "An toàn & Bảo mật Ứng dụng Web", soTinChi: 3, hocKyDuKien: 7, loaiHocPhan: "Tự chọn", coTienQuyetKL: false, coMonThayTheTN: true, tyTrong: "20-30-50", fileDeCuong: "DC_CS410.pdf" },
            { maMonHoc: "CS420", tenMonHoc: "Kiến trúc Phần mềm & Microservices", soTinChi: 3, hocKyDuKien: 7, loaiHocPhan: "Tự chọn", coTienQuyetKL: false, coMonThayTheTN: true, tyTrong: "20-30-50", fileDeCuong: "DC_CS420.pdf" },
            { maMonHoc: "CS499", tenMonHoc: "Khóa luận Tốt nghiệp", soTinChi: 10, hocKyDuKien: 8, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "30-30-40", fileDeCuong: "DC_CS499_KLTN.pdf" }
          ]
        },
        CTK_CNTT_K24_CLC: {
          maCTK: "CTK_CNTT_K24_CLC", maNganh: "CNTT_CLC", nienKhoaApDung: "D24", phienBan: "v2024.1",
          tongTinChiChuan: 140,
          tyLeTinChiTienTN: 85,
          soTinChiNoToiDaTienTN: 6,
          cpaToiThieuTienTN: 2.20,
          cpaToiThieuTN: 2.50,
          soNgayCTXHToiThieu: 12.0,
          trangThai: "Đang áp dụng",
          courses: [
            { maMonHoc: "CS101", tenMonHoc: "Nhập môn Lập trình", soTinChi: 3, hocKyDuKien: 1, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS101.pdf" },
            { maMonHoc: "CS201", tenMonHoc: "Cấu trúc dữ liệu & Giải thuật", soTinChi: 3, hocKyDuKien: 3, loaiHocPhan: "Bắt buộc", coTienQuyetKL: true, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS201.pdf" },
            { maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", soTinChi: 4, hocKyDuKien: 5, loaiHocPhan: "Bắt buộc", coTienQuyetKL: true, coMonThayTheTN: false, tyTrong: "20-30-50", fileDeCuong: "DC_CS315.pdf" },
            { maMonHoc: "CS499", tenMonHoc: "Khóa luận Tốt nghiệp", soTinChi: 10, hocKyDuKien: 8, loaiHocPhan: "Bắt buộc", coTienQuyetKL: false, coMonThayTheTN: false, tyTrong: "30-30-40", fileDeCuong: "DC_CS499_KLTN.pdf" }
          ]
        }
      },

      notifications: [
        {
          id: 101, capThongBao: "Cấp Trường", maKhoa: null, nguoiDang: "Phòng Đào tạo",
          tieuDe: "Thông báo Kế hoạch Đăng ký Học phần HK1 Năm học 2026–2027 (Đợt chính thức & Đợt điều chỉnh)",
          fileName: "TB_DKHP_HK1_2627.pdf", fileSize: "1.8 MB", coGhimTin: true,
          ngayDang: "2026-11-23T08:30:00+07:00", trangThai: "Hiển thị",
          summary: "Phòng Đào tạo thông báo lịch mở cổng Đăng ký học phần Đợt 1 (20/11 – 30/11/2026) và Đợt điều chỉnh bổ sung (03/12 – 05/12/2026). Hệ thống kiểm tra tuần tự đúng 3 điều kiện (còn chỗ & RowVersion, không trùng TKB/môn, trần 30 TC / 15 TC cảnh báo)."
        },
        {
          id: 102, capThongBao: "Cấp Trường", maKhoa: null, nguoiDang: "Phòng Đào tạo",
          tieuDe: "Thông báo Hạn chót đóng Học phí & BHYT HK1 2026–2027 và Quy định Khóa cổng quá hạn",
          fileName: "TB_HanChotHocPhi_HK1_2627.pdf", fileSize: "920 KB", coGhimTin: true,
          ngayDang: "2026-11-20T14:15:00+07:00", trangThai: "Hiển thị",
          summary: "Hạn chót đóng học phí HK1_2627 là 23:59:59 ngày 15/12/2026 (UTC+07:00). Sinh viên nộp minh chứng VietQR đúng hạn không bị khóa cổng trong lúc Phòng Kế toán đối soát trong 24 giờ làm việc hành chính. Lưu ý: Công nợ học phí không gây Cấm thi."
        },
        {
          id: 103, capThongBao: "Cấp Trường", maKhoa: null, nguoiDang: "Phòng Đào tạo",
          tieuDe: "Quyết định mở Đợt 2 Khóa luận Tốt nghiệp cố định Tháng 11/2026",
          fileName: "QD_KhoaLuan_Dot2_T11_2026.pdf", fileSize: "2.4 MB", coGhimTin: false,
          ngayDang: "2026-11-01T09:00:00+07:00", trangThai: "Hiển thị",
          summary: "Căn cứ quy chế mới, Khóa luận Tốt nghiệp tổ chức cố định 02 đợt hằng năm (Đợt 1: Tháng 5; Đợt 2: Tháng 11), độc lập với Học kỳ. Sinh viên đã có cờ Đạt tiền tốt nghiệp liên hệ Giáo vụ Khoa để nhận đề tài và GVHD."
        },
        {
          id: 104, capThongBao: "Cấp Trường", maKhoa: null, nguoiDang: "Phòng Đào tạo",
          tieuDe: "Hướng dẫn kiểm tra 4 điều kiện Xét Công nhận Tốt nghiệp theo phiên bản CT Khung từng Niên khóa",
          fileName: "HD_XetTotNghiep_NienKhoa.pdf", fileSize: "1.3 MB", coGhimTin: false,
          ngayDang: "2026-10-28T16:40:00+07:00", trangThai: "Hiển thị",
          summary: "Đợt Xét Công nhận Tốt nghiệp chạy độc lập với học kỳ và đối chiếu động 4 điều kiện (Tín chỉ chuẩn, Môn bắt buộc & CPA, Ngày CTXH, Chứng chỉ chuẩn đầu ra) theo đúng phiên bản CT Khung gắn với Niên khóa của sinh viên."
        },
        {
          id: 201, capThongBao: "Cấp Khoa", maKhoa: "CNTT", nguoiDang: "Giáo vụ Khoa CNTT",
          tieuDe: "Thông báo lịch nộp báo cáo tiến độ Khóa luận Tốt nghiệp Đợt 2 (Tháng 11/2026) – Khoa CNTT",
          fileName: "TB_TienDo_KLTN_CNTT.pdf", fileSize: "2.1 MB", coGhimTin: true,
          ngayDang: "2026-11-22T10:00:00+07:00", trangThai: "Hiển thị",
          summary: "Sinh viên Khoa CNTT tham gia Đợt 2/2026 nộp quyển báo cáo tiến độ cho Giảng viên hướng dẫn trước ngày 10/12/2026 để GVHD xác nhận điều kiện bảo vệ trên hệ thống."
        },
        {
          id: 202, capThongBao: "Cấp Khoa", maKhoa: "CNTT", nguoiDang: "Giáo vụ Khoa CNTT",
          tieuDe: "Lịch hội thảo chuyên đề Java Core API & Bảo mật OWASP cho sinh viên năm 3, năm 4",
          fileName: "TB_HoiThao_Backend_CNTT.pdf", fileSize: "840 KB", coGhimTin: false,
          ngayDang: "2026-11-18T15:20:00+07:00", trangThai: "Hiển thị",
          summary: "Sinh viên tham gia đầy đủ và quét mã điểm danh được Phòng CTSV cộng 4 điểm Mục 3 ĐRL và quy đổi 1.0 ngày Công tác xã hội."
        }
      ],

      // Lớp học phần đang mở trong HK1_2627 (có RowVersion để test BR-06 / AC-06)
      openSections: [
        { maLHP: "LHP_CS315_01", maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", soTinChi: 4, heSoHocPhi: 1.00, giangVien: "ThS. Nguyễn Minh Tâm", thu: 2, tietBD: 1, soTiet: 4, tuanHoc: "1-15", maPhong: "C502", siSoHienTai: 59, siSoToiDa: 60, rowVersion: "RV-001A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS315_02", maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", soTinChi: 4, heSoHocPhi: 1.00, giangVien: "TS. Phạm Minh Đức", thu: 4, tietBD: 1, soTiet: 4, tuanHoc: "1-15", maPhong: "C503", siSoHienTai: 35, siSoToiDa: 60, rowVersion: "RV-002A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS210_02", maMonHoc: "CS210", tenMonHoc: "Hệ điều hành", soTinChi: 3, heSoHocPhi: 1.00, giangVien: "TS. Trần Quốc Việt", thu: 4, tietBD: 7, soTiet: 3, tuanHoc: "1-15", maPhong: "C402", siSoHienTai: 42, siSoToiDa: 60, rowVersion: "RV-003A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS205_01", maMonHoc: "CS205", tenMonHoc: "Mạng máy tính", soTinChi: 3, heSoHocPhi: 1.00, giangVien: "ThS. Võ Thanh Hùng", thu: 5, tietBD: 1, soTiet: 3, tuanHoc: "1-15", maPhong: "C301", siSoHienTai: 38, siSoToiDa: 60, rowVersion: "RV-004A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS402_01", maMonHoc: "CS402", tenMonHoc: "Quản trị Cơ sở dữ liệu SQL Server", soTinChi: 3, heSoHocPhi: 1.00, giangVien: "ThS. Lê Hoàng Nam", thu: 3, tietBD: 7, soTiet: 3, tuanHoc: "1-15", maPhong: "PM03", siSoHienTai: 41, siSoToiDa: 45, rowVersion: "RV-005A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS410_02", maMonHoc: "CS410", tenMonHoc: "An toàn & Bảo mật Ứng dụng Web", soTinChi: 3, heSoHocPhi: 1.25, giangVien: "ThS. Lê Hoàng Nam", thu: 5, tietBD: 7, soTiet: 3, tuanHoc: "1-15", maPhong: "PM04", siSoHienTai: 31, siSoToiDa: 45, rowVersion: "RV-006A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS420_01", maMonHoc: "CS420", tenMonHoc: "Kiến trúc Phần mềm & Microservices", soTinChi: 3, heSoHocPhi: 1.00, giangVien: "TS. Nguyễn Quang Hải", thu: 3, tietBD: 7, soTiet: 3, tuanHoc: "1-15", maPhong: "C401", siSoHienTai: 28, siSoToiDa: 60, rowVersion: "RV-007A", trangThaiLHP: "Mở đăng ký" }, // Cố tình trùng lịch T3 Tiết 7-9 với LHP_CS402_01 để test BR-05 ĐK2!
        { maLHP: "LHP_CS201_02", maMonHoc: "CS201", tenMonHoc: "Cấu trúc dữ liệu & Giải thuật", soTinChi: 3, heSoHocPhi: 1.00, giangVien: "TS. Phạm Minh Đức", thu: 6, tietBD: 1, soTiet: 3, tuanHoc: "1-15", maPhong: "C501", siSoHienTai: 60, siSoToiDa: 60, rowVersion: "RV-008A", trangThaiLHP: "Mở đăng ký" },
        { maLHP: "LHP_CS101_01", maMonHoc: "CS101", tenMonHoc: "Nhập môn Lập trình", soTinChi: 3, heSoHocPhi: 1.00, giangVien: "ThS. Đỗ Lan Anh", thu: 6, tietBD: 7, soTiet: 3, tuanHoc: "1-15", maPhong: "PM02", siSoHienTai: 40, siSoToiDa: 45, rowVersion: "RV-009A", trangThaiLHP: "Mở đăng ký" }
      ],

      // Đăng ký hiện tại trong HK1_2627 (gồm cả xóa mềm Đã hủy đăng ký)
      registrations: {
        DH52302228: [
          { maDK_KQHT: 102401, maHocKy: "HK1_2627", maLHP: "LHP_CS402_01", maMonHoc: "CS402", coPhanLoai: "Học mới", trangThaiDK: "Đã đăng ký", hocPhiMon: 1950000 },
          { maDK_KQHT: 102402, maHocKy: "HK1_2627", maLHP: "LHP_CS410_02", maMonHoc: "CS410", coPhanLoai: "Học mới", trangThaiDK: "Đã đăng ký", hocPhiMon: 2437500 }
        ],
        DH52301845: [
          { maDK_KQHT: 102411, maHocKy: "HK1_2627", maLHP: "LHP_CS402_01", maMonHoc: "CS402", coPhanLoai: "Học mới", trangThaiDK: "Đã đăng ký", hocPhiMon: 1950000 },
          { maDK_KQHT: 102412, maHocKy: "HK1_2627", maLHP: "LHP_CS410_02", maMonHoc: "CS410", coPhanLoai: "Học mới", trangThaiDK: "Đã đăng ký", hocPhiMon: 2437500 },
          { maDK_KQHT: 102413, maHocKy: "HK1_2627", maLHP: "LHP_CS210_02", maMonHoc: "CS210", coPhanLoai: "Học lại", trangThaiDK: "Đã đăng ký", hocPhiMon: 1950000 },
          { maDK_KQHT: 102414, maHocKy: "HK1_2627", maLHP: "LHP_CS205_01", maMonHoc: "CS205", coPhanLoai: "Học cải thiện", trangThaiDK: "Đã đăng ký", hocPhiMon: 1950000 }
        ], // 12 TC (còn 3 TC trước khi đụng trần 15 TC cảnh báo!)
        DH52403110: [
          { maDK_KQHT: 102421, maHocKy: "HK1_2627", maLHP: "LHP_CS402_01", maMonHoc: "CS402", coPhanLoai: "Học mới", trangThaiDK: "Đã đăng ký", hocPhiMon: 1950000 }
        ]
      },

      // Lịch sử bảng điểm đã công bố (có môn vừa công bố trong 7 ngày để test Phúc khảo BR-16)
      transcripts: {
        DH52302228: [
          { maDK_KQHT: 90101, maHocKy: "HK1_2324", maMonHoc: "CS101", tenMonHoc: "Nhập môn Lập trình", soTinChi: 3, lanHoc: 1, diemQT: 9.0, diemGK: 8.5, diemCK: 9.2, diemTK: 9.0, diemChu: "A", diemHe4: 4.0, ngayCongBo: "2024-01-20", appeal: null },
          { maDK_KQHT: 90205, maHocKy: "HK1_2425", maMonHoc: "CS201", tenMonHoc: "Cấu trúc dữ liệu & Giải thuật", soTinChi: 3, lanHoc: 1, diemQT: 7.5, diemGK: 8.0, diemCK: 8.4, diemTK: 8.1, diemChu: "B", diemHe4: 3.0, ngayCongBo: "2025-01-18", appeal: null },
          { maDK_KQHT: 90311, maHocKy: "HK2_2425", maMonHoc: "CS205", tenMonHoc: "Mạng máy tính", soTinChi: 3, lanHoc: 1, diemQT: 5.0, diemGK: 4.5, diemCK: 5.0, diemTK: 4.9, diemChu: "D", diemHe4: 1.0, ngayCongBo: "2025-06-20", appeal: null }, // D -> được Học cải thiện
          { maDK_KQHT: 90312, maHocKy: "HK2_2425", maMonHoc: "CS210", tenMonHoc: "Hệ điều hành", soTinChi: 3, lanHoc: 1, diemQT: 4.0, diemGK: 3.5, diemCK: 3.0, diemTK: 3.4, diemChu: "F", diemHe4: 0.0, ngayCongBo: "2025-06-20", appeal: null }, // F -> Học lại
          { maDK_KQHT: 90401, maHocKy: "HK2_2526", maMonHoc: "CS301", tenMonHoc: "Phân tích Thiết kế Hệ thống Thông tin", soTinChi: 3, lanHoc: 1, diemQT: 9.0, diemGK: 8.5, diemCK: 8.8, diemTK: 8.8, diemChu: "A", diemHe4: 4.0, ngayCongBo: fmtDate(-3), appeal: null }, // Công bố cách đây 3 ngày -> ĐƯỢC gửi phúc khảo!
          { maDK_KQHT: 90402, maHocKy: "HK2_2526", maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", soTinChi: 4, lanHoc: 1, diemQT: 8.0, diemGK: 8.0, diemCK: 6.0, diemTK: 7.0, diemChu: "B", diemHe4: 3.0, ngayCongBo: fmtDate(-2), appeal: { maDonPK: 501, ngayGui: fmtDate(-1), lyDo: "Đề nghị kiểm tra cộng điểm câu 4b.", trangThai: "Chờ chấm phúc khảo" } },
          { maDK_KQHT: 90403, maHocKy: "HK2_2526", maMonHoc: "CS210", tenMonHoc: "Hệ điều hành (Học lại)", soTinChi: 3, lanHoc: 2, diemQT: 8.0, diemGK: 7.5, diemCK: 7.8, diemTK: 7.8, diemChu: "B", diemHe4: 3.0, ngayCongBo: fmtDate(-12), appeal: null } // Công bố cách đây 12 ngày -> QUÁ HẠN 7 ngày (test ERR-EXAM-003)!
        ],
        DH52301845: [
          { maDK_KQHT: 91101, maHocKy: "HK1_2324", maMonHoc: "CS101", tenMonHoc: "Nhập môn Lập trình", soTinChi: 3, lanHoc: 1, diemQT: 6.0, diemGK: 5.5, diemCK: 5.0, diemTK: 5.4, diemChu: "D", diemHe4: 1.0, ngayCongBo: "2024-01-20", appeal: null },
          { maDK_KQHT: 91312, maHocKy: "HK2_2526", maMonHoc: "CS210", tenMonHoc: "Hệ điều hành", soTinChi: 3, lanHoc: 1, diemQT: 3.5, diemGK: 3.0, diemCK: 2.5, diemTK: 2.9, diemChu: "F", diemHe4: 0.0, ngayCongBo: fmtDate(-4), appeal: null },
          { maDK_KQHT: 91313, maHocKy: "HK2_2526", maMonHoc: "CS205", tenMonHoc: "Mạng máy tính", soTinChi: 3, lanHoc: 1, diemQT: 5.0, diemGK: 5.0, diemCK: 4.5, diemTK: 4.8, diemChu: "D", diemHe4: 1.0, ngayCongBo: fmtDate(-4), appeal: null }
        ],
        DH52403110: [
          { maDK_KQHT: 92101, maHocKy: "HK1_2425", maMonHoc: "CS101", tenMonHoc: "Nhập môn Lập trình", soTinChi: 3, lanHoc: 1, diemQT: 8.0, diemGK: 8.0, diemCK: 8.2, diemTK: 8.1, diemChu: "B", diemHe4: 3.0, ngayCongBo: "2025-01-18", appeal: null }
        ]
      },

      // Công nợ & Giao dịch VietQR
      debts: {
        DH52302228: [
          {
            maCongNo: 55001, maHocKy: "HK1_2627", ngayHanChot: "2026-12-15",
            hocPhiTC: 11700000, phiBHYT: 0, coDangKyBHTN: false, mucPhiBHTN: 150000, phiBHTN: 0, coMienThuBHYT: true, trangThaiBHYT: "Hợp lệ – Đã miễn thu", maSoBHXH: "7923012345",
            tienMienGiam: 0, khauTruKyTruoc: 1950000, daThanhToan: 0,
            trangThaiCongNo: "Chờ thanh toán", soBienLai: null, ngayThu: null, maGDNganHang: null, nguoiDoiSoat: null
          },
          {
            maCongNo: 54012, maHocKy: "HK2_2526", ngayHanChot: "2026-04-15",
            hocPhiTC: 10400000, phiBHYT: 0, coDangKyBHTN: false, mucPhiBHTN: 150000, phiBHTN: 0, coMienThuBHYT: true, trangThaiBHYT: "Hợp lệ – Đã miễn thu", maSoBHXH: "7923012345",
            tienMienGiam: 0, khauTruKyTruoc: 0, daThanhToan: 10400000,
            trangThaiCongNo: "Đã thanh toán đủ", soBienLai: "BL-2026-008412", ngayThu: "2026-04-10T10:25:00+07:00", maGDNganHang: "FT261008819201", nguoiDoiSoat: "Trần Thị Hương (KT)"
          }
        ],
        DH52301845: [
          {
            maCongNo: 55002, maHocKy: "HK1_2627", ngayHanChot: "2026-12-15",
            hocPhiTC: 8287500, phiBHYT: 884520, coDangKyBHTN: false, mucPhiBHTN: 150000, phiBHTN: 0, coMienThuBHYT: false, trangThaiBHYT: "Chưa kê khai", maSoBHXH: "",
            tienMienGiam: 0, khauTruKyTruoc: 0, daThanhToan: 0,
            trangThaiCongNo: "Chờ thanh toán", soBienLai: null, ngayThu: null, maGDNganHang: null, nguoiDoiSoat: null
          }
        ],
        DH52403110: [
          {
            maCongNo: 55003, maHocKy: "HK1_2627", ngayHanChot: "2026-11-15", // Đã quá hạn -> CoKhoaCongHocPhi = true
            hocPhiTC: 9750000, phiBHYT: 884520, coDangKyBHTN: false, mucPhiBHTN: 150000, phiBHTN: 0, coMienThuBHYT: false, trangThaiBHYT: "Chưa kê khai", maSoBHXH: "",
            tienMienGiam: 0, khauTruKyTruoc: 0, daThanhToan: 0,
            trangThaiCongNo: "Chờ thanh toán", soBienLai: null, ngayThu: null, maGDNganHang: null, nguoiDoiSoat: null
          }
        ]
      },

      vietqrTransactions: {
        DH52302228: [
          { maGiaoDichQR: 88101, maCongNo: 54012, maHocKy: "HK2_2526", maThamChieuQR: "STU252DH52302228K4B1", soTien: 10400000, createdAt: "2026-04-09T15:10:00+07:00", maGDNganHang: "FT261008819201", trangThai: "Đã xác nhận", anhBienLai: "bienlai_hk2_2526.png" }
        ],
        DH52301845: [],
        DH52403110: []
      },

      // Chứng chỉ chuẩn đầu ra gắn (MaNganh, NienKhoaApDung) theo ERD v7
      requiredCertificates: {
        CTK_CNTT_K23: [
          { maLoaiCC: "CC_GDQP_D23", tenChungChi: "Chứng chỉ Giáo dục Quốc phòng – An ninh", loaiCapPhat: "Nội bộ", dieuKienDat: "Đạt", nienKhoaApDung: "D23" },
          { maLoaiCC: "CC_TOEIC_D23", tenChungChi: "Chứng chỉ Tiếng Anh TOEIC ≥ 500 (Khóa D23)", loaiCapPhat: "Quốc tế", dieuKienDat: "TOEIC >= 500", nienKhoaApDung: "D23" }
        ],
        CTK_CNTT_K24_CLC: [
          { maLoaiCC: "CC_GDQP_D24", tenChungChi: "Chứng chỉ Giáo dục Quốc phòng – An ninh", loaiCapPhat: "Nội bộ", dieuKienDat: "Đạt", nienKhoaApDung: "D24" },
          { maLoaiCC: "CC_IELTS_D24", tenChungChi: "Chứng chỉ IELTS ≥ 6.0 (Khóa D24 CLC)", loaiCapPhat: "Quốc tế", dieuKienDat: "IELTS >= 6.0", nienKhoaApDung: "D24" }
        ]
      },

      studentCertificates: {
        DH52302228: [
          { maCC_SV: 701, maLoaiCC: "CC_GDQP_D23", tenChungChi: "Chứng chỉ Giáo dục Quốc phòng – An ninh", soHieu: "GDQP-2025-1182", ngayCap: "2025-07-15", ketQua: "Khá (7.8)", fileScan: "GDQP_DH52302228.pdf", trangThaiCC: "Đã cấp phát" },
          { maCC_SV: 702, maLoaiCC: "CC_TOEIC_D23", tenChungChi: "Chứng chỉ Tiếng Anh TOEIC ≥ 500 (Khóa D23)", soHieu: "IIG-2026-88412", ngayCap: "2026-10-12", ketQua: "650 TOEIC", fileScan: "TOEIC_650_Scan.pdf", trangThaiCC: "Chờ duyệt" }
        ],
        DH52301845: [
          { maCC_SV: 711, maLoaiCC: "CC_GDQP_D23", tenChungChi: "Chứng chỉ Giáo dục Quốc phòng – An ninh", soHieu: "GDQP-2025-1190", ngayCap: "2025-07-15", ketQua: "Đạt (7.0)", fileScan: "GDQP_DH52301845.pdf", trangThaiCC: "Đã cấp phát" }
        ],
        DH52403110: []
      },

      // Khóa luận Tốt nghiệp (ERD v7: 02 đợt cố định Tháng 5 & Tháng 11 – độc lập Học kỳ)
      studentTheses: {
        DH52302228: [
          {
            maKhoaLuan: 12, namToChuc: 2027, dotSo: 1, ngayMoMacDinh: "05-01",
            dotMoKhoaLuan: "Đợt 1 – Tháng 5/2027 (Độc lập Học kỳ)",
            tenDeTai: "Xây dựng Hệ thống Cổng thông tin Đào tạo Tín chỉ",
            gvHuongDan: "TS. Phạm Minh Đức", gvPhanBien: "ThS. Nguyễn Minh Tâm", hoiDong: "Hội đồng CNTT-01",
            coChoPhepBaoVe: true, diemGVHD: 9.2, diemGVPB: 8.8, diemHD: 9.0,
            diemTongKetKL: 9.0, diemChu: "A", diemHe4: 4.0,
            trangThaiKhoaLuan: "Đã khóa điểm bảo vệ"
          }
        ],
        DH52301845: [],
        DH52403110: []
      },

      // ==================== DỮ LIỆU GIẢNG VIÊN & CVHT (ERD v7) ====================
      lecturers: {
        GV0142: {
          maGV: "GV0142", hoTen: "ThS. Nguyễn Minh Tâm", emailTruong: "tam.nm@stu.edu.vn",
          maKhoa: "CNTT", tenKhoa: "Khoa Công nghệ Thông tin", hocVi: "Thạc sĩ",
          boMon: "Công nghệ Phần mềm", dienThoai: "0908 112 456",
          trangThaiGV: "Đang giảng dạy",
          vaiTroHienTai: ["Giảng viên bộ môn (ROLE_GIANGVIEN)", "Cố vấn học tập (ROLE_CVHT – Lớp D23_TH03)"]
        },
        GV0089: {
          maGV: "GV0089", hoTen: "TS. Phạm Minh Đức", emailTruong: "duc.pm@stu.edu.vn",
          maKhoa: "CNTT", tenKhoa: "Khoa Công nghệ Thông tin", hocVi: "Tiến sĩ",
          boMon: "Hệ thống Thông tin", dienThoai: "0909 334 890",
          trangThaiGV: "Đang giảng dạy",
          vaiTroHienTai: ["Giảng viên bộ môn (ROLE_GIANGVIEN)"]
        }
      },

      rooms: [
        { maPhong: "C501", tenPhong: "Phòng Lý thuyết C501", sucChuaToiDa: 60, loaiPhong: "Lý thuyết" },
        { maPhong: "C502", tenPhong: "Phòng Lý thuyết C502", sucChuaToiDa: 80, loaiPhong: "Lý thuyết" },
        { maPhong: "C503", tenPhong: "Phòng Lý thuyết C503", sucChuaToiDa: 70, loaiPhong: "Lý thuyết" },
        { maPhong: "PM04", tenPhong: "Phòng Máy tính 04", sucChuaToiDa: 45, loaiPhong: "Thực hành" }
      ],

      // Các lớp học phần Giảng viên đang giảng dạy (UC-21, UC-31, UC-32)
      teachingClasses: [
        {
          maLHP: "LHP_CS315_01", maHocKy: "HK1_2627", maMonHoc: "CS315",
          tenMonHoc: "Lập trình Web Backend (Java / .NET)", soTinChi: 4, tongSoTiet: 60, soTietBuoi: 4,
          maGV: "GV0142", maPhong: "C502", thu: 2, tietBD: 1, soTiet: 4, tuanHoc: "1-15",
          siSoHienTai: 6, trangThaiLHP: "Đang học", coKhoaDiemDanhCuoi: false, coKhoaDiemQTGK: false,
          tyTrongQT: 20, tyTrongGK: 30, tyTrongCK: 50,
          roster: [
            { maDK_KQHT: 20101, maSV: "DH52302228", hoTen: "Trần Hoàng Tuấn", maLopHC: "D23_TH03", priorLate: 1, priorAbsentUnexcusedTiet: 0, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 9.0, diemGK: 8.5 },
            { maDK_KQHT: 20102, maSV: "DH52403110", hoTen: "Nguyễn Quốc Bảo", maLopHC: "D24_TH02", priorLate: 1, priorAbsentUnexcusedTiet: 8, priorAbsentExcused: 0, currentStatus: "Đi trễ", diemQT: 7.5, diemGK: 7.0 },
            { maDK_KQHT: 20103, maSV: "DH52301845", hoTen: "Lê Minh Khoa", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 12, priorAbsentExcused: 0, currentStatus: "Vắng không phép", diemQT: 6.0, diemGK: 5.5 },
            { maDK_KQHT: 20104, maSV: "DH52200912", hoTen: "Phạm Thu Hà", maLopHC: "D22_TH01", priorLate: 0, priorAbsentUnexcusedTiet: 4, priorAbsentExcused: 1, currentStatus: "Vắng có phép", diemQT: 8.5, diemGK: 8.0 },
            { maDK_KQHT: 20105, maSV: "DH52300988", hoTen: "Đặng Gia Huy", maLopHC: "D23_TH03", priorLate: 2, priorAbsentUnexcusedTiet: 4, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 8.0, diemGK: 9.0 },
            { maDK_KQHT: 20106, maSV: "DH52301104", hoTen: "Võ Thị Mỹ Linh", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 0, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 9.5, diemGK: 9.0 }
          ]
        },
        {
          maLHP: "LHP_CS301_02", maHocKy: "HK1_2627", maMonHoc: "CS301",
          tenMonHoc: "Phân tích Thiết kế Hệ thống Thông tin", soTinChi: 3, tongSoTiet: 45, soTietBuoi: 3,
          maGV: "GV0142", maPhong: "C503", thu: 4, tietBD: 1, soTiet: 3, tuanHoc: "1-15",
          siSoHienTai: 4, trangThaiLHP: "Chờ điểm thi", coKhoaDiemDanhCuoi: true, coKhoaDiemQTGK: true,
          tyTrongQT: 20, tyTrongGK: 30, tyTrongCK: 50,
          roster: [
            { maDK_KQHT: 20201, maSV: "DH52302228", hoTen: "Trần Hoàng Tuấn", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 0, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 9.0, diemGK: 8.5 },
            { maDK_KQHT: 20202, maSV: "DH52301845", hoTen: "Lê Minh Khoa", maLopHC: "D23_TH03", priorLate: 1, priorAbsentUnexcusedTiet: 3, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 6.5, diemGK: 6.0 },
            { maDK_KQHT: 20203, maSV: "DH52300988", hoTen: "Đặng Gia Huy", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 0, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 8.5, diemGK: 8.0 },
            { maDK_KQHT: 20204, maSV: "DH52301104", hoTen: "Võ Thị Mỹ Linh", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 3, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 8.0, diemGK: 8.5 }
          ]
        },
        {
          maLHP: "LHP_CS201_02", maHocKy: "HK1_2627", maMonHoc: "CS201",
          tenMonHoc: "Cấu trúc dữ liệu & Giải thuật", soTinChi: 3, tongSoTiet: 45, soTietBuoi: 3,
          maGV: "GV0089", maPhong: "C501", thu: 3, tietBD: 1, soTiet: 3, tuanHoc: "1-15",
          siSoHienTai: 4, trangThaiLHP: "Đang học", coKhoaDiemDanhCuoi: false, coKhoaDiemQTGK: false,
          tyTrongQT: 20, tyTrongGK: 30, tyTrongCK: 50,
          roster: [
            { maDK_KQHT: 20301, maSV: "DH52302228", hoTen: "Trần Hoàng Tuấn", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 0, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 8.5, diemGK: 8.0 },
            { maDK_KQHT: 20302, maSV: "DH52403110", hoTen: "Nguyễn Quốc Bảo", maLopHC: "D24_TH02", priorLate: 0, priorAbsentUnexcusedTiet: 3, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 7.0, diemGK: 7.5 },
            { maDK_KQHT: 20303, maSV: "DH52301845", hoTen: "Lê Minh Khoa", maLopHC: "D23_TH03", priorLate: 2, priorAbsentUnexcusedTiet: 6, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 5.5, diemGK: 5.0 },
            { maDK_KQHT: 20304, maSV: "DH52300988", hoTen: "Đặng Gia Huy", maLopHC: "D23_TH03", priorLate: 0, priorAbsentUnexcusedTiet: 0, priorAbsentExcused: 0, currentStatus: "Có mặt", diemQT: 9.0, diemGK: 9.0 }
          ]
        }
      ],

      // Lịch coi thi phân công cho Giảng viên (BR-07: kiểm tra trùng khi lập Dạy bù)
      proctoringSchedules: [
        { maCaThi: "CA_261_01", maGV: "GV0142", tenMonThi: "Mạng máy tính (CS205)", ngayThi: "2026-12-18", thu: 6, tietBD: 1, soTiet: 3, maPhong: "C501", vaiTro: "Cán bộ coi thi 1" },
        { maCaThi: "CA_261_02", maGV: "GV0089", tenMonThi: "Hệ điều hành (CS210)", ngayThi: "2026-12-19", thu: 7, tietBD: 7, soTiet: 3, maPhong: "C502", vaiTro: "Cán bộ coi thi 1" }
      ],

      // Phiếu Báo nghỉ – Dạy bù (PHIEU_DAY_BU)
      makeupRequests: [
        {
          maPhieuDayBu: 401, maLHP: "LHP_CS315_01", tenMonHoc: "Lập trình Web Backend", maGV: "GV0142",
          buoiNghi: "2026-11-30", ngayDayBu: "2026-12-05", tietBD: 1, soTiet: 4, maPhongBu: "C503",
          lyDo: "Tham gia Hội thảo Khoa học cấp Trường theo công văn P.QLKH.", trangThai: "Đã duyệt dạy bù"
        }
      ],

      // Túi bài thi dọc phách ẩn danh (BR-13: TUYỆT ĐỐI KHÔNG TRẢ MaSV/HoTen TRONG API-084)
      examBags: [
        {
          maTuiBaiThi: "TUI_261_CS315_01", maLHP: "LHP_CS315_01", tenMonHoc: "Lập trình Web Backend (CS315)",
          maGVCham: "GV0089", ngayThi: "2026-12-16", caThi: "Ca 1 (07:30)", trangThaiTui: "Đã giao chấm",
          papers: [
            { stt: 1, soPhachAnDanh: "PH261-8841A", diemThiPhach: 8.25, vangThi: false, ghiChuBaiThi: "" },
            { stt: 2, soPhachAnDanh: "PH261-1093C", diemThiPhach: 0.00, vangThi: true,  ghiChuBaiThi: "Vắng thi" },
            { stt: 3, soPhachAnDanh: "PH261-4420F", diemThiPhach: 7.50, vangThi: false, ghiChuBaiThi: "" },
            { stt: 4, soPhachAnDanh: "PH261-7719B", diemThiPhach: 9.00, vangThi: false, ghiChuBaiThi: "Trình bày sạch đẹp" },
            { stt: 5, soPhachAnDanh: "PH261-9902K", diemThiPhach: null, vangThi: false, ghiChuBaiThi: "" }, // Chưa nhập -> test ERR-EXAM-001 khi bấm khóa!
            { stt: 6, soPhachAnDanh: "PH261-3185D", diemThiPhach: 6.75, vangThi: false, ghiChuBaiThi: "" }
          ]
        },
        {
          maTuiBaiThi: "TUI_261_CS301_01", maLHP: "LHP_CS301_02", tenMonHoc: "Phân tích Thiết kế HTTT (CS301)",
          maGVCham: "GV0142", ngayThi: "2026-12-17", caThi: "Ca 2 (09:45)", trangThaiTui: "Đã giao chấm",
          papers: [
            { stt: 1, soPhachAnDanh: "PH261-5510E", diemThiPhach: 8.50, vangThi: false, ghiChuBaiThi: "" },
            { stt: 2, soPhachAnDanh: "PH261-5511G", diemThiPhach: 7.00, vangThi: false, ghiChuBaiThi: "" },
            { stt: 3, soPhachAnDanh: "PH261-5512H", diemThiPhach: 9.25, vangThi: false, ghiChuBaiThi: "" },
            { stt: 4, soPhachAnDanh: "PH261-5513J", diemThiPhach: null, vangThi: false, ghiChuBaiThi: "" }
          ]
        },
        {
          maTuiBaiThi: "TUI_261_CS201_02", maLHP: "LHP_CS201_02", tenMonHoc: "Cấu trúc dữ liệu & GT (CS201)",
          maGVCham: "GV0089", ngayThi: "2026-12-12", caThi: "Ca 1 (07:30)", trangThaiTui: "Đã khóa điểm túi phách",
          papers: [
            { stt: 1, soPhachAnDanh: "PH261-2001M", diemThiPhach: 8.00, vangThi: false, ghiChuBaiThi: "" },
            { stt: 2, soPhachAnDanh: "PH261-2002N", diemThiPhach: 6.50, vangThi: false, ghiChuBaiThi: "" }
          ]
        }
      ],

      // Tờ trình Mở khóa Sửa điểm (UC-37 / API-089)
      gradeUnlockRequests: [
        {
          maToTrinh: 3015, maDK_KQHT: 20202, maLHP: "LHP_CS301_02", maSV: "DH52301845",
          loaiDiemSua: "GK", diemCu: 6.0, diemDeXuat: 7.0, nguoiLap: "GV0142",
          lyDo: "Cộng sót điểm câu 2b bài kiểm tra giữa kỳ (đính kèm ảnh bài làm).",
          files: ["baithi_gk_cau2b.jpg"], trangThai: "Chờ Trưởng P.ĐT duyệt", createdAt: "2026-11-22T14:30:00+07:00"
        }
      ],

      // Danh sách hướng dẫn Khóa luận của Giảng viên (ERD v7: 02 đợt cố định T5 & T11 – độc lập HK)
      gvThesisSupervisions: [
        {
          id: 901, maKhoaLuan: 12, namToChuc: 2027, dotSo: 1, dotMoKhoaLuan: "Đợt 1 – Tháng 5/2027",
          maSV: "DH52302228", hoTenSV: "Trần Hoàng Tuấn", maLopHC: "D23_TH03", maGVHuongDan: "GV0089",
          tenDeTai: "Xây dựng Hệ thống Cổng thông tin Đào tạo Tín chỉ",
          gvPhanBien: "ThS. Nguyễn Minh Tâm", hoiDong: "Hội đồng CNTT-01",
          nhanXetTienDo: "Hoàn thành 100% tài liệu BRD/SRS/FRS, CSDL 37 bảng và mã nguồn giao diện.",
          coChoPhepBaoVe: true, diemGVHD: 9.2, diemGVPB: 8.8, diemHD: 9.0,
          diemTongKetKL: 9.0, diemChu: "A", diemHe4: 4.0, trangThaiKhoaLuan: "Đủ điều kiện bảo vệ"
        },
        {
          id: 902, maKhoaLuan: 12, namToChuc: 2027, dotSo: 1, dotMoKhoaLuan: "Đợt 1 – Tháng 5/2027",
          maSV: "DH52300988", hoTenSV: "Đặng Gia Huy", maLopHC: "D23_TH03", maGVHuongDan: "GV0142",
          tenDeTai: "Ứng dụng nhắn tin & gọi video thời gian thực đa nền tảng bằng .NET MAUI",
          gvPhanBien: "TS. Phạm Minh Đức", hoiDong: "Hội đồng CNTT-02",
          nhanXetTienDo: "Đang hoàn thiện tính năng gọi video WebRTC, dự kiến nộp quyển đúng hạn.",
          coChoPhepBaoVe: null, diemGVHD: null, diemGVPB: null, diemHD: null,
          diemTongKetKL: null, diemChu: null, diemHe4: null, trangThaiKhoaLuan: "Đã giao đề tài"
        },
        {
          id: 903, maKhoaLuan: 12, namToChuc: 2027, dotSo: 1, dotMoKhoaLuan: "Đợt 1 – Tháng 5/2027",
          maSV: "DH52200912", hoTenSV: "Phạm Thu Hà", maLopHC: "D22_TH01", maGVHuongDan: "GV0142",
          tenDeTai: "Hệ thống phát hiện bất thường SQL Injection thời gian thực trên Java API Gateway",
          gvPhanBien: "TS. Trần Quốc Việt", hoiDong: "Hội đồng CNTT-02",
          nhanXetTienDo: "Sản phẩm demo chạy ổn định, đủ điều kiện ra Hội đồng bảo vệ.",
          coChoPhepBaoVe: true, diemGVHD: 8.5, diemGVPB: 8.0, diemHD: 8.4,
          diemTongKetKL: 8.3, diemChu: "B", diemHe4: 3.0, trangThaiKhoaLuan: "Đủ điều kiện bảo vệ"
        },
        {
          id: 904, maKhoaLuan: 12, namToChuc: 2027, dotSo: 1, dotMoKhoaLuan: "Đợt 1 – Tháng 5/2027",
          maSV: "DH52301845", hoTenSV: "Lê Minh Khoa", maLopHC: "D23_TH03", maGVHuongDan: "GV0089",
          tenDeTai: "Quản lý kho xuất khẩu thanh long ứng dụng mã QR",
          gvPhanBien: "ThS. Võ Thanh Hùng", hoiDong: "Chưa xếp",
          nhanXetTienDo: "Chưa hoàn thiện báo cáo và phần mềm demo trước hạn kiểm tra tiến độ.",
          coChoPhepBaoVe: false, diemGVHD: null, diemGVPB: null, diemHD: null,
          diemTongKetKL: 0.0, diemChu: "F", diemHe4: 0.0, trangThaiKhoaLuan: "Không được bảo vệ"
        }
      ],

      // Lớp hành chính CVHT chủ nhiệm (UC-10 / API-027, API-028)
      advisorClasses: [
        {
          maLopHC: "D23_TH03", tenLopHC: "Đại học Tin học D23_TH03", nienKhoa: "2023 – 2027",
          maCVHT: "GV0142", tongTinChiChuan: 135,
          students: [
            { maSV: "DH52302228", hoTen: "Trần Hoàng Tuấn", tinChiTichLuy: 112, cpa: 3.24, soMonNo: 0, tongNgayCTXH: 12.5, trangThaiHocVu: "Đang học", tcKyNay: 18 },
            { maSV: "DH52301845", hoTen: "Lê Minh Khoa", tinChiTichLuy: 78, cpa: 1.68, soMonNo: 3, tongNgayCTXH: 8.5, trangThaiHocVu: "Cảnh báo học vụ", tcKyNay: 12 },
            { maSV: "DH52300988", hoTen: "Đặng Gia Huy", tinChiTichLuy: 118, cpa: 3.65, soMonNo: 0, tongNgayCTXH: 11.5, trangThaiHocVu: "Đang học", tcKyNay: 16 },
            { maSV: "DH52301104", hoTen: "Võ Thị Mỹ Linh", tinChiTichLuy: 109, cpa: 3.12, soMonNo: 1, tongNgayCTXH: 10.0, trangThaiHocVu: "Đang học", tcKyNay: 19 }
          ]
        }
      ],

      // Phiếu Điểm rèn luyện 3 cấp liên thông SV (C1) <-> CVHT (C2) <-> CTSV (C3) (UC-39, BM-CTSV-01)
      drlForms: [
        {
          maPhieuDRL: 44019, maHocKy: "HK1_2627", maLopHC: "D23_TH03", maCVHT: "GV0142",
          maSV: "DH52302228", hoTen: "Trần Hoàng Tuấn", gpaKy: 3.45,
          diemSan: 70, kqSHCD: true, kqKhamSK: false, trangThaiCuTru: "Chưa khai báo", diemTruMuc2: 15, diemCongMuc3: 16,
          c1: { m1: 18, m2: 10, m3: 16, m4: 24, m5: 8, tong: 76 },
          c2: { m1: 18, m2: 10, m3: 16, m4: 24, m5: 8, tong: 76 },
          minhChungM5: "giaykhen_lophoc_2026.pdf",
          ghiChuCVHT: "", trangThaiDRL: "Sinh viên đang chấm"
        },
        {
          maPhieuDRL: 44022, maHocKy: "HK1_2627", maLopHC: "D23_TH03", maCVHT: "GV0142",
          maSV: "DH52301104", hoTen: "Võ Thị Mỹ Linh", gpaKy: 3.30,
          diemSan: 70, kqSHCD: true, kqKhamSK: true, trangThaiCuTru: "Đạt", diemTruMuc2: 0, diemCongMuc3: 14,
          c1: { m1: 18, m2: 25, m3: 14, m4: 23, m5: 6, tong: 86 },
          c2: { m1: 18, m2: 25, m3: 14, m4: 23, m5: 6, tong: 86 },
          minhChungM5: "giaykhen_clb_2026.pdf",
          ghiChuCVHT: "", trangThaiDRL: "Chờ CVHT duyệt"
        },
        {
          maPhieuDRL: 44023, maHocKy: "HK1_2627", maLopHC: "D24_TH02", maCVHT: "GV0089",
          maSV: "DH52403110", hoTen: "Nguyễn Quốc Bảo", gpaKy: 2.85,
          diemSan: 70, kqSHCD: true, kqKhamSK: true, trangThaiCuTru: "Đạt", diemTruMuc2: 0, diemCongMuc3: 8,
          c1: { m1: 16, m2: 25, m3: 8, m4: 20, m5: 0, tong: 69 },
          c2: { m1: 16, m2: 25, m3: 8, m4: 20, m5: 0, tong: 69 },
          minhChungM5: "",
          ghiChuCVHT: "", trangThaiDRL: "Sinh viên đang chấm"
        },
        {
          maPhieuDRL: 44020, maHocKy: "HK1_2627", maLopHC: "D23_TH03", maCVHT: "GV0142",
          maSV: "DH52301845", hoTen: "Lê Minh Khoa", gpaKy: 1.55,
          diemSan: 70, kqSHCD: false, kqKhamSK: false, trangThaiCuTru: "Chưa khai báo", diemTruMuc2: 25, diemCongMuc3: 4,
          c1: { m1: 12, m2: 0, m3: 4, m4: 18, m5: 0, tong: 49 }, // Tự kết chuyển quá hạn C1: 70 - 25 + 4 = 49
          c2: { m1: 12, m2: 0, m3: 4, m4: 18, m5: 0, tong: 49 },
          minhChungM5: "",
          ghiChuCVHT: "Tự động kết chuyển điểm sàn 70 - 25 (vi phạm SHCD/SK/Cư trú) + 4 = 49đ do quá hạn C1.", trangThaiDRL: "Chờ CVHT duyệt"
        },
        {
          maPhieuDRL: 44021, maHocKy: "HK1_2627", maLopHC: "D23_TH03", maCVHT: "GV0142",
          maSV: "DH52300988", hoTen: "Đặng Gia Huy", gpaKy: 3.72,
          diemSan: 70, kqSHCD: true, kqKhamSK: true, trangThaiCuTru: "Đạt", diemTruMuc2: 0, diemCongMuc3: 20,
          c1: { m1: 20, m2: 25, m3: 20, m4: 24, m5: 9, tong: 98 },
          c2: { m1: 20, m2: 25, m3: 20, m4: 24, m5: 9, tong: 98 },
          minhChungM5: "bang_khen_sv5tot.pdf",
          ghiChuCVHT: "Đã duyệt Cấp Lớp, chuyển Phòng CTSV chốt.", trangThaiDRL: "Chờ CTSV chốt"
        }
      ],

      // ==================== DỮ LIỆU LỊCH THI & CTSV SINH VIÊN (FR-SV-03, FR-SV-05) ====================
      studentExamSchedules: {
        DH52302228: [
          { maLHP: "LHP_CS402_01", maMonHoc: "CS402", tenMonHoc: "Quản trị Cơ sở dữ liệu SQL Server", ngayThi: "2026-12-22", caThi: "Ca 1 (07:30 – 09:00)", phongThi: "C501", soBaoDanh: "SBD-261-0118", tyLeVangKP: 0.0, coCamThi: false, lyDoCamThi: "" },
          { maLHP: "LHP_CS410_02", maMonHoc: "CS410", tenMonHoc: "An toàn & Bảo mật Ứng dụng Web", ngayThi: "2026-12-25", caThi: "Ca 2 (09:45 – 11:15)", phongThi: "PM04", soBaoDanh: "SBD-261-0245", tyLeVangKP: 6.7, coCamThi: false, lyDoCamThi: "" },
          { maLHP: "LHP_CS315_01", maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", ngayThi: "2026-12-28", caThi: "Ca 1 (07:30 – 09:00)", phongThi: "C502", soBaoDanh: "SBD-261-0302", tyLeVangKP: 0.0, coCamThi: false, lyDoCamThi: "" }
        ],
        DH52301845: [
          { maLHP: "LHP_CS402_01", maMonHoc: "CS402", tenMonHoc: "Quản trị Cơ sở dữ liệu SQL Server", ngayThi: "2026-12-22", caThi: "Ca 1 (07:30 – 09:00)", phongThi: "C501", soBaoDanh: "SBD-261-0119", tyLeVangKP: 13.3, coCamThi: false, lyDoCamThi: "" },
          { maLHP: "LHP_CS315_01", maMonHoc: "CS315", tenMonHoc: "Lập trình Web Backend (Java / .NET)", ngayThi: "2026-12-28", caThi: "Ca 1 (07:30 – 09:00)", phongThi: "—", soBaoDanh: "—", tyLeVangKP: 26.7, coCamThi: true, lyDoCamThi: "Vắng không phép 16/60 tiết (26.7% > 20%)" },
          { maLHP: "LHP_CS210_02", maMonHoc: "CS210", tenMonHoc: "Hệ điều hành", ngayThi: "2026-12-30", caThi: "Ca 3 (13:30 – 15:00)", phongThi: "C402", soBaoDanh: "SBD-261-0411", tyLeVangKP: 20.0, coCamThi: false, lyDoCamThi: "" }
        ],
        DH52403110: [
          { maLHP: "LHP_CS402_01", maMonHoc: "CS402", tenMonHoc: "Quản trị Cơ sở dữ liệu SQL Server", ngayThi: "2026-12-22", caThi: "Ca 1 (07:30 – 09:00)", phongThi: "C501", soBaoDanh: "SBD-261-0125", tyLeVangKP: 6.7, coCamThi: false, lyDoCamThi: "" }
        ]
      },

      studentResidences: {
        DH52302228: {
          hanKhaiBao: "2026-12-05",
          loaiCuTru: "Ngoại trú (Thuê trọ)",
          diaChiCuTru: "180/12 Cao Lỗ, Phường 4, Quận 8, TP. Hồ Chí Minh",
          chuNhaHoTen: "Nguyễn Văn Hùng",
          chuNhaSDT: "0903 555 812",
          anhVNeID: "",
          trangThai: "Chưa khai báo",
          updatedAt: null
        },
        DH52301845: {
          hanKhaiBao: "2026-12-05",
          loaiCuTru: "Ngoại trú (Ở nhà gia đình)",
          diaChiCuTru: "Quận 8, TP. Hồ Chí Minh",
          chuNhaHoTen: "Lê Văn Thành",
          chuNhaSDT: "0912 345 999",
          anhVNeID: "",
          trangThai: "Chưa khai báo",
          updatedAt: null
        },
        DH52403110: {
          hanKhaiBao: "2026-12-05",
          loaiCuTru: "Nội trú KTX",
          diaChiCuTru: "Phòng B304 – KTX STU",
          chuNhaHoTen: "Ban Quản lý KTX",
          chuNhaSDT: "028 3850 5520",
          anhVNeID: "vneid_dh52403110.png",
          trangThai: "Đạt",
          updatedAt: "2026-10-05T09:15:00+07:00"
        }
      },

      studentCtsvActivities: {
        DH52302228: [
          { maHoatDong: "HD_261_01", maHocKy: "HK1_2627", tenHoatDong: "Chiến dịch Tình nguyện Mùa Hè Xanh 2026 (Mặt trận TP.HCM)", ngayToChuc: "2026-08-18", diemCongM3: 5, ngayCTXH: 2.0, trangThai: "Đã ghi nhận" },
          { maHoatDong: "HD_261_02", maHocKy: "HK1_2627", tenHoatDong: "Hiến máu nhân đạo STU – Giọt hồng yêu thương Đợt 1", ngayToChuc: "2026-09-24", diemCongM3: 4, ngayCTXH: 1.5, trangThai: "Đã ghi nhận" },
          { maHoatDong: "HD_261_03", maHocKy: "HK1_2627", tenHoatDong: "Chương trình Đại sứ Gen G 2026 – Webinar Net Zero & STU", ngayToChuc: "2026-10-16", diemCongM3: 4, ngayCTXH: 1.0, trangThai: "Đã ghi nhận" },
          { maHoatDong: "HD_261_04", maHocKy: "HK1_2627", tenHoatDong: "Hội thảo chuyên đề Java Core API & Bảo mật OWASP – Khoa CNTT", ngayToChuc: "2026-11-18", diemCongM3: 3, ngayCTXH: 1.0, trangThai: "Đã ghi nhận" }
        ],
        DH52301845: [
          { maHoatDong: "HD_261_02", maHocKy: "HK1_2627", tenHoatDong: "Hiến máu nhân đạo STU – Giọt hồng yêu thương Đợt 1", ngayToChuc: "2026-09-24", diemCongM3: 4, ngayCTXH: 1.5, trangThai: "Đã ghi nhận" }
        ],
        DH52403110: [
          { maHoatDong: "HD_261_03", maHocKy: "HK1_2627", tenHoatDong: "Chương trình Đại sứ Gen G 2026 – Webinar Net Zero & STU", ngayToChuc: "2026-10-16", diemCongM3: 4, ngayCTXH: 1.0, trangThai: "Đã ghi nhận" },
          { maHoatDong: "HD_261_04", maHocKy: "HK1_2627", tenHoatDong: "Hội thảo chuyên đề Java Core API & Bảo mật OWASP – Khoa CNTT", ngayToChuc: "2026-11-18", diemCongM3: 4, ngayCTXH: 1.0, trangThai: "Đã ghi nhận" }
        ]
      }
    };
  }

  function load() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) {
        const seed = createSeedData();
        save(seed);
        return seed;
      }
      return JSON.parse(raw);
    } catch (e) {
      const seed = createSeedData();
      save(seed);
      return seed;
    }
  }

  function save(db) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(db));
  }

  function reset() {
    const seed = createSeedData();
    save(seed);
    return seed;
  }

  return { load, save, reset };
})();
