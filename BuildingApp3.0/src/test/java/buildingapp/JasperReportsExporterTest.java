package buildingapp;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JRPrintText;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class JasperReportsExporterTest {
    @BeforeClass public static void setup() {
        Theme.install();
    }

    @Test public void exportFourTemplatesWithoutDatabase() throws Exception {
        Path folder = Files.createDirectories(Path.of("target", "report-checks"));
        for (int kind = 0; kind < 4; kind++) {
            List<Object[]> rows = new ArrayList<>();
            BigDecimal due = new BigDecimal("250.00");
            BigDecimal paid = new BigDecimal("75.00");
            BigDecimal remaining = due.subtract(paid);
            int count = kind == 2 ? 42 : 1;
            for (int i = 0; i < count; i++) {
                rows.add(switch (kind) {
                    case 0 -> new Object[]{"101", due, paid, remaining};
                    case 1 -> new Object[]{"2026-10", due, paid, remaining};
                    case 2 -> new Object[]{"Water " + i, "2026-10-31", due, paid, remaining};
                    default -> new Object[]{"Water", "2026-10-31", due, due, paid, remaining};
                });
            }
            String heading = ReportsPanel.TITLES[kind];
            ReportsPanel.Data data = new ReportsPanel.Data(kind, heading, rows,
                    due.multiply(BigDecimal.valueOf(count)), paid.multiply(BigDecimal.valueOf(count)),
                    new int[]{0, count, 0});
            JasperPrint print = JasperReportsExporter.fill(data);
            assertFalse(print.getPages().isEmpty());
            if (count > 1) assertTrue(print.getPages().size() > 1);
            List<String> text = print.getPages().stream().flatMap(page -> page.getElements().stream())
                    .filter(JRPrintText.class::isInstance).map(JRPrintText.class::cast)
                    .map(JRPrintText::getFullText).toList();
            assertTrue(text.contains(heading));
            assertTrue(text.contains("175.00"));
            if (kind == 2) assertTrue(text.contains("Water 41"));
            Path file = folder.resolve("report-" + kind + ".pdf");
            JasperReportsExporter.write(data, file);
            try (var input = Files.newInputStream(file)) {
                assertArrayEquals(new byte[]{37,80,68,70,45}, input.readNBytes(5));
            }
        }
    }
}
