package hospital.service.contracts;

import java.io.File;
import java.util.List;

/**
 * Strategy interface for exporting hospital reports to PDF, Excel, or CSV.
 */
public interface ReportGenerator {
    String getFormatName();
    File exportTable(String title, String subtitle, List<String> headers, List<List<String>> rows, File targetFile)
            throws Exception;
}
