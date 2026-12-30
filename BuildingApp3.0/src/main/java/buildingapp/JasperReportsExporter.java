package buildingapp;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;

/** JasperReports owns document layout, pagination and PDF export.
 * Reuse the results shown in the window so export never queries a different snapshot.
 */
final class JasperReportsExporter {
    private static final String[] TEMPLATES = {
        "apartment_balances", "monthly_expenses", "apartment_statement", "expense_collections"
    };
    private static final String[][] FIELDS = {
        {"apartment", "due", "paid", "remaining"},
        {"month", "expenses", "collected", "remaining"},
        {"expense", "date", "due", "paid", "remaining"},
        {"expense", "date", "total", "assigned", "collected", "remaining"}
    };
    private static final Map<String, JasperReport> CACHE = new HashMap<>();

    private static synchronized JasperReport template(int kind) throws Exception {
        String resource = "/reports/" + TEMPLATES[kind] + ".jrxml";
        JasperReport report = CACHE.get(resource);
        if (report == null) {
            try (InputStream in = JasperReportsExporter.class.getResourceAsStream(resource)) {
                if (in == null) throw new FileNotFoundException(resource);
                report = JasperCompileManager.compileReport(in);
                CACHE.put(resource, report);
            }
        }
        return report;
    }

    // Only the graph area is an image. Titles, totals and rows are Jasper text fields.
    private static BufferedImage charts(ReportsPanel.Data data) {
        BufferedImage image = new BufferedImage(1572, 336, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.scale(2, 2);
            g.translate(0, -70);
            ReportsPanel.drawCharts(g, data, 786, 238);
        } finally {
            g.dispose();
        }
        return image;
    }

    static JasperPrint fill(ReportsPanel.Data data) throws Exception {
        String[] columns = FIELDS[data.kind()];
        List<Map<String, ?>> rows = new ArrayList<>();
        for (Object[] source : data.rows()) {
            if (source.length != columns.length) throw new IllegalArgumentException("Unexpected report columns");
            Map<String, Object> row = new HashMap<>();
            for (int i = 0; i < columns.length; i++) {
                Object value = source[i];
                row.put(columns[i], value instanceof Number ? value : String.valueOf(value));
            }
            rows.add(row);
        }
        Map<String, Object> params = new HashMap<>();
        params.put(JRParameter.REPORT_LOCALE, Locale.US);
        params.put("Heading", data.title());
        params.put("ReportDate", LocalDate.now().toString());
        params.put("Note", ReportsPanel.NOTES[data.kind()]);
        params.put("Total", data.total());
        params.put("Paid", data.paid());
        params.put("Balance", data.total().subtract(data.paid()));
        params.put("Charts", charts(data));
        return JasperFillManager.fillReport(template(data.kind()), params, new JRMapCollectionDataSource(rows));
    }

    static void write(ReportsPanel.Data data, Path destination) throws Exception {
        JasperPrint report = fill(data);
        if (report.getPages().isEmpty()) throw new IllegalStateException("This report has no pages.");
        Path target = destination.toAbsolutePath();
        Path temp = Files.createTempFile(target.getParent(), ".building-report-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                JasperExportManager.exportReportToPdfStream(report, out);
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}

