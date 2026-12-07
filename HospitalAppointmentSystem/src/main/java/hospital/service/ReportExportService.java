package hospital.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import hospital.service.contracts.ReportGenerator;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Provides Strategy-pattern report exporters (PDFBox, Apache POI Excel, CSV) and ZXing QR generation.
 */
public class ReportExportService {

    public static ReportGenerator forFormat(String format) {
        if ("PDF".equalsIgnoreCase(format)) return new PdfReportGenerator();
        if ("EXCEL".equalsIgnoreCase(format) || "XLSX".equalsIgnoreCase(format)) return new ExcelReportGenerator();
        return new CsvReportGenerator();
    }

    public static BufferedImage generateQrImage(String text, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size);
            return MatrixToImageWriter.toBufferedImage(matrix);
        } catch (Exception e) {
            return new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        }
    }

    public static class PdfReportGenerator implements ReportGenerator {
        @Override
        public String getFormatName() { return "PDF"; }

        @Override
        public File exportTable(String title, String subtitle, List<String> headers,
                                List<List<String>> rows, File targetFile) throws Exception {
            try (PDDocument doc = new PDDocument()) {
                PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                PDPageContentStream cs = new PDPageContentStream(doc, page);

                float y = 790;
                cs.beginText();
                cs.setFont(bold, 15);
                cs.newLineAtOffset(40, y);
                cs.showText(sanitize(title));
                cs.endText();
                y -= 18;

                cs.beginText();
                cs.setFont(regular, 10);
                cs.newLineAtOffset(40, y);
                cs.showText(sanitize(subtitle));
                cs.endText();
                y -= 24;

                String headerLine = String.join(" | ", headers);
                cs.beginText();
                cs.setFont(bold, 8);
                cs.newLineAtOffset(40, y);
                cs.showText(truncate(sanitize(headerLine), 110));
                cs.endText();
                y -= 14;

                for (List<String> row : rows) {
                    if (y < 50) {
                        cs.close();
                        page = new PDPage(PDRectangle.A4);
                        doc.addPage(page);
                        cs = new PDPageContentStream(doc, page);
                        y = 790;
                    }
                    String line = String.join(" | ", row);
                    cs.beginText();
                    cs.setFont(regular, 8);
                    cs.newLineAtOffset(40, y);
                    cs.showText(truncate(sanitize(line), 115));
                    cs.endText();
                    y -= 13;
                }
                cs.close();
                doc.save(targetFile);
            }
            return targetFile;
        }

        private String sanitize(String s) {
            if (s == null) return "";
            return s.replaceAll("[^\\x20-\\x7E]", " ");
        }

        private String truncate(String s, int max) {
            return s.length() <= max ? s : s.substring(0, max - 3) + "...";
        }
    }

    public static class ExcelReportGenerator implements ReportGenerator {
        @Override
        public String getFormatName() { return "Excel"; }

        @Override
        public File exportTable(String title, String subtitle, List<String> headers,
                                List<List<String>> rows, File targetFile) throws Exception {
            try (Workbook wb = new XSSFWorkbook()) {
                Sheet sheet = wb.createSheet("Report");
                Font boldFont = wb.createFont();
                boldFont.setBold(true);
                CellStyle headerStyle = wb.createCellStyle();
                headerStyle.setFont(boldFont);

                Row r0 = sheet.createRow(0);
                Cell c0 = r0.createCell(0);
                c0.setCellValue(title);
                c0.setCellStyle(headerStyle);
                sheet.createRow(1).createCell(0).setCellValue(subtitle);

                Row hRow = sheet.createRow(3);
                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = hRow.createCell(i);
                    cell.setCellValue(headers.get(i));
                    cell.setCellStyle(headerStyle);
                }

                int rowIdx = 4;
                for (List<String> row : rows) {
                    Row xr = sheet.createRow(rowIdx++);
                    for (int i = 0; i < row.size(); i++) {
                        xr.createCell(i).setCellValue(row.get(i) != null ? row.get(i) : "");
                    }
                }
                for (int i = 0; i < headers.size(); i++) {
                    sheet.autoSizeColumn(i);
                }
                try (FileOutputStream fos = new FileOutputStream(targetFile)) {
                    wb.write(fos);
                }
            }
            return targetFile;
        }
    }

    public static class CsvReportGenerator implements ReportGenerator {
        @Override
        public String getFormatName() { return "CSV"; }

        @Override
        public File exportTable(String title, String subtitle, List<String> headers,
                                List<List<String>> rows, File targetFile) throws Exception {
            try (BufferedWriter bw = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(targetFile), StandardCharsets.UTF_8))) {
                bw.write(csvLine(headers));
                bw.newLine();
                for (List<String> row : rows) {
                    bw.write(csvLine(row));
                    bw.newLine();
                }
            }
            return targetFile;
        }

        private String csvLine(List<String> cols) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cols.size(); i++) {
                if (i > 0) sb.append(",");
                String v = cols.get(i) == null ? "" : cols.get(i).replace("\"", "\"\"");
                sb.append("\"").append(v).append("\"");
            }
            return sb.toString();
        }
    }
}
