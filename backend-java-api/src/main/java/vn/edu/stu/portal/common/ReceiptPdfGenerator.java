package vn.edu.stu.portal.common;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.util.Locale;

/**
 * OpenPDF generator for Electronic Tuition Receipt BM-FIN-01.pdf (UC-27, UC-28 | API-067, API-069).
 * Uses Unicode TTF font (Vietnamese diacritics) when available on Windows/Linux, with safe Helvetica fallback.
 */
public final class ReceiptPdfGenerator {

    private static final String[] CANDIDATE_UNICODE_FONTS = {
            "C:/Windows/Fonts/arial.ttf",
            "C:/Windows/Fonts/tahoma.ttf",
            "C:/Windows/Fonts/times.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
            "/System/Library/Fonts/Supplemental/Arial.ttf"
    };

    private static final String[] CANDIDATE_UNICODE_BOLD_FONTS = {
            "C:/Windows/Fonts/arialbd.ttf",
            "C:/Windows/Fonts/tahomabd.ttf",
            "C:/Windows/Fonts/timesbd.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
            "/System/Library/Fonts/Supplemental/Arial Bold.ttf"
    };

    private ReceiptPdfGenerator() {
    }

    public static final class ReceiptData {
        public String soBienLai;
        public long maCongNo;
        public String maSV;
        public String hoTenSV;
        public String maLopHC;
        public String maHocKy;
        public String namHoc;
        public String maThamChieuQR;
        public String maGDNganHang;
        public String thoiGianDoiSoat;
        public String nguoiDoiSoat;
        public BigDecimal hocPhiTC;
        public BigDecimal phiBHYT;
        public boolean coDangKyBHTN;
        public BigDecimal phiBHTN;
        public BigDecimal tienMienGiam;
        public BigDecimal khauTruKyTruoc;
        public BigDecimal tongPhaiThu;
        public BigDecimal daThanhToan;
        public BigDecimal conNo;
    }

    private static final class FontBundle {
        final Font title;
        final Font subtitle;
        final Font header;
        final Font bold;
        final Font normal;
        final Font small;
        final boolean unicodeSupported;

        FontBundle(BaseFont regular, BaseFont boldBase, boolean unicodeSupported) {
            this.unicodeSupported = unicodeSupported;
            Color stuNavy = new Color(15, 44, 89);
            Color muted = new Color(90, 100, 115);
            this.title = new Font(boldBase, 15, Font.NORMAL, stuNavy);
            this.subtitle = new Font(boldBase, 11, Font.NORMAL, stuNavy);
            this.header = new Font(boldBase, 10, Font.NORMAL, Color.WHITE);
            this.bold = new Font(boldBase, 10, Font.NORMAL, Color.BLACK);
            this.normal = new Font(regular, 10, Font.NORMAL, Color.BLACK);
            this.small = new Font(regular, 8.5f, Font.NORMAL, muted);
        }

        String text(String s) {
            String v = s == null ? "" : s;
            if (unicodeSupported) {
                return v;
            }
            String norm = Normalizer.normalize(v, Normalizer.Form.NFD)
                    .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                    .replace('Đ', 'D').replace('đ', 'd');
            return norm.replaceAll("[^\\x20-\\x7E]", " ");
        }
    }

    /**
     * Generates a valid PDF byte array (%PDF-) conforming to Electronic Tuition Receipt BM-FIN-01.
     */
    public static byte[] generateReceiptPdf(ReceiptData d) {
        FontBundle f = loadFonts();
        Document doc = new Document(PageSize.A4, 42, 42, 38, 38);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Color stuNavy = new Color(15, 44, 89);
            Color softBg = new Color(241, 245, 249);
            Color borderCol = new Color(203, 213, 225);

            // Header Block
            Paragraph org = new Paragraph(f.text("UNIVERSITY PORTAL – HỆ THỐNG ĐÀO TẠO ĐẠI HỌC"), f.subtitle);
            org.setAlignment(Element.ALIGN_CENTER);
            doc.add(org);

            Paragraph dept = new Paragraph(f.text("PHÒNG KẾ TOÁN – TÀI CHÍNH  |  MẪU BIỂU ĐIỆN TỬ BM-FIN-01"), f.small);
            dept.setAlignment(Element.ALIGN_CENTER);
            dept.setSpacingAfter(12f);
            doc.add(dept);

            Paragraph title = new Paragraph(f.text("BIÊN LAI THU HỌC PHÍ & CÁC KHOẢN THU ĐIỆN TỬ"), f.title);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(4f);
            doc.add(title);

            String receiptNo = (d.soBienLai == null || d.soBienLai.isBlank())
                    ? ("BL-FIN-" + d.maCongNo) : d.soBienLai;
            Paragraph meta = new Paragraph(f.text("Số biên lai: " + receiptNo + "   |   Thời gian xác nhận (UTC+07:00): "
                    + safe(d.thoiGianDoiSoat)), f.small);
            meta.setAlignment(Element.ALIGN_CENTER);
            meta.setSpacingAfter(14f);
            doc.add(meta);

            // Student & Transaction Info Table
            PdfPTable infoTable = new PdfPTable(new float[]{1.4f, 2.2f, 1.4f, 2.2f});
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingAfter(14f);
            addInfoRow(infoTable, f, "Mã sinh viên:", safe(d.maSV), "Học kỳ / Năm học:",
                    safe(d.maHocKy) + (d.namHoc != null && !d.namHoc.isBlank() ? " (" + d.namHoc + ")" : ""), borderCol);
            addInfoRow(infoTable, f, "Họ và tên:", safe(d.hoTenSV), "Lớp hành chính:", safe(d.maLopHC), borderCol);
            addInfoRow(infoTable, f, "Mã tham chiếu QR:", safe(d.maThamChieuQR), "Mã GD Ngân hàng:", safe(d.maGDNganHang), borderCol);
            addInfoRow(infoTable, f, "Mã công nợ:", "#" + d.maCongNo, "Trạng thái:", "Đã thanh toán đủ (100%)", borderCol);
            doc.add(infoTable);

            // Fee Breakdown Table
            PdfPTable feeTable = new PdfPTable(new float[]{0.6f, 3.6f, 1.8f});
            feeTable.setWidthPercentage(100);
            feeTable.setSpacingAfter(14f);

            addHeaderCell(feeTable, f.text("STT"), f.header, stuNavy, Element.ALIGN_CENTER);
            addHeaderCell(feeTable, f.text("Nội dung khoản thu / khấu trừ"), f.header, stuNavy, Element.ALIGN_LEFT);
            addHeaderCell(feeTable, f.text("Số tiền (VNĐ)"), f.header, stuNavy, Element.ALIGN_RIGHT);

            addFeeRow(feeTable, f, "1", "Học phí tín chỉ (SoTinChi × DonGiaTinChi × HeSoHocPhi)", formatVnd(d.hocPhiTC), borderCol, null);
            addFeeRow(feeTable, f, "2", "Bảo hiểm Y tế sinh viên (BHYT bắt buộc / miễn thu BR-10)", formatVnd(d.phiBHYT), borderCol, null);
            addFeeRow(feeTable, f, "3", d.coDangKyBHTN ? "Bảo hiểm Tai nạn tự nguyện (SV đã đăng ký)" : "Bảo hiểm Tai nạn tự nguyện (Không đăng ký)",
                    formatVnd(d.phiBHTN), borderCol, null);
            addFeeRow(feeTable, f, "4", "Miễn giảm học phí diện chính sách (Phòng CTSV)", "-" + formatVnd(d.tienMienGiam), borderCol, null);
            addFeeRow(feeTable, f, "5", "Khấu trừ số dư hoàn phí từ kỳ trước", "-" + formatVnd(d.khauTruKyTruoc), borderCol, null);
            addFeeRow(feeTable, f, "", "TỔNG PHẢI THU HỌC KỲ", formatVnd(d.tongPhaiThu), borderCol, softBg);
            addFeeRow(feeTable, f, "", "ĐÃ THANH TOÁN (ĐÃ ĐỐI SOÁT SAO KÊ NGÂN HÀNG)", formatVnd(d.daThanhToan), borderCol, softBg);
            addFeeRow(feeTable, f, "", "SỐ DƯ CÒN NỢ", formatVnd(d.conNo), borderCol, null);
            doc.add(feeTable);

            // Signature Footer
            PdfPTable sigTable = new PdfPTable(new float[]{1f, 1f});
            sigTable.setWidthPercentage(100);
            sigTable.setSpacingBefore(10f);

            PdfPCell leftSig = new PdfPCell();
            leftSig.setBorder(Rectangle.NO_BORDER);
            leftSig.addElement(new Paragraph(f.text("Người nộp tiền (Sinh viên)"), f.bold));
            leftSig.addElement(new Paragraph(f.text("(Chuyển khoản điện tử VietQR EMVCo)"), f.small));
            Paragraph svName = new Paragraph(f.text(safe(d.hoTenSV) + " (" + safe(d.maSV) + ")"), f.normal);
            svName.setSpacingBefore(18f);
            leftSig.addElement(svName);

            PdfPCell rightSig = new PdfPCell();
            rightSig.setBorder(Rectangle.NO_BORDER);
            Paragraph pRight1 = new Paragraph(f.text("Kế toán xác nhận gạch nợ"), f.bold);
            pRight1.setAlignment(Element.ALIGN_RIGHT);
            rightSig.addElement(pRight1);
            Paragraph pRight2 = new Paragraph(f.text("(Đã đối chiếu sao kê ngân hàng & ghi AUDIT_LOG)"), f.small);
            pRight2.setAlignment(Element.ALIGN_RIGHT);
            rightSig.addElement(pRight2);
            Paragraph ktName = new Paragraph(f.text(safe(d.nguoiDoiSoat)), f.normal);
            ktName.setAlignment(Element.ALIGN_RIGHT);
            ktName.setSpacingBefore(18f);
            rightSig.addElement(ktName);

            sigTable.addCell(leftSig);
            sigTable.addCell(rightSig);
            doc.add(sigTable);

            Paragraph footerNote = new Paragraph(
                    f.text("Ghi chú: Biên lai điện tử được khởi tạo tự động bởi Hệ thống Cổng thông tin Đào tạo Đại học – University Portal "
                            + "và lưu trữ bảo mật bất biến (BR-22). Mã đối chiếu sao kê: " + safe(d.maGDNganHang) + "."),
                    f.small);
            footerNote.setSpacingBefore(18f);
            doc.add(footerNote);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new AppException(500, "ERR-SYS-500", "Không thể khởi tạo Biên lai điện tử BM-FIN-01.pdf: " + e.getMessage());
        }
    }

    private static void addInfoRow(PdfPTable table, FontBundle f,
                                   String l1, String v1, String l2, String v2, Color borderCol) {
        table.addCell(styledCell(f.text(l1), f.bold, Element.ALIGN_LEFT, borderCol, new Color(248, 250, 252)));
        table.addCell(styledCell(f.text(v1), f.normal, Element.ALIGN_LEFT, borderCol, Color.WHITE));
        table.addCell(styledCell(f.text(l2), f.bold, Element.ALIGN_LEFT, borderCol, new Color(248, 250, 252)));
        table.addCell(styledCell(f.text(v2), f.normal, Element.ALIGN_LEFT, borderCol, Color.WHITE));
    }

    private static void addHeaderCell(PdfPTable table, String text, Font font, Color bg, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setHorizontalAlignment(align);
        cell.setPadding(7f);
        cell.setBorderColor(bg);
        table.addCell(cell);
    }

    private static void addFeeRow(PdfPTable table, FontBundle f, String stt, String label,
                                  String amount, Color borderCol, Color bg) {
        Font rowFont = stt.isEmpty() ? f.bold : f.normal;
        table.addCell(styledCell(f.text(stt), rowFont, Element.ALIGN_CENTER, borderCol, bg));
        table.addCell(styledCell(f.text(label), rowFont, Element.ALIGN_LEFT, borderCol, bg));
        table.addCell(styledCell(f.text(amount), rowFont, Element.ALIGN_RIGHT, borderCol, bg));
    }

    private static PdfPCell styledCell(String text, Font font, int align, Color borderCol, Color bg) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(6f);
        cell.setBorderColor(borderCol);
        if (bg != null) {
            cell.setBackgroundColor(bg);
        }
        return cell;
    }

    private static FontBundle loadFonts() {
        try {
            String regularPath = findFirstExistingFont(CANDIDATE_UNICODE_FONTS);
            if (regularPath != null) {
                String boldPath = findFirstExistingFont(CANDIDATE_UNICODE_BOLD_FONTS);
                BaseFont regular = BaseFont.createFont(regularPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                BaseFont bold = boldPath != null
                        ? BaseFont.createFont(boldPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED)
                        : regular;
                return new FontBundle(regular, bold, true);
            }
        } catch (Exception ignored) {
            // Fall back safely to built-in PDF Helvetica
        }
        try {
            BaseFont regular = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            BaseFont bold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            return new FontBundle(regular, bold, false);
        } catch (Exception e) {
            throw new AppException(500, "ERR-SYS-500", "Không thể khởi tạo phông chữ OpenPDF.");
        }
    }

    private static String findFirstExistingFont(String[] candidates) {
        for (String p : candidates) {
            Path path = Paths.get(p);
            if (Files.isRegularFile(path)) {
                return path.toAbsolutePath().toString();
            }
        }
        return null;
    }

    private static String formatVnd(BigDecimal amount) {
        BigDecimal v = amount == null ? BigDecimal.ZERO : amount;
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", sym);
        return df.format(v) + " VNĐ";
    }

    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "—" : s.trim();
    }
}
