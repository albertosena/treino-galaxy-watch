import com.alberto.treinocalc.ExportData;
import com.alberto.treinocalc.Features;
import com.alberto.treinocalc.PhoneImport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Testes desktop (JVM) da sincronização apenas por Bluetooth (v128):
 * a mescla sem duplicar e o backup que viaja pelo Bluetooth.
 * (A descoberta Wi-Fi/IP foi removida na v128.)
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/ExportData.java \
 *   src/com/alberto/treinocalc/Stats.java \
 *   src/com/alberto/treinocalc/Features.java \
 *   phone/src/com/alberto/treinocalc/PhoneImport.java \
 *   tests/SyncTest.java && java -cp /tmp/tc-test SyncTest
 */
public class SyncTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    private static void eq(Object expected, Object actual, String msg) {
        count++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    public static void main(String[] args) {
        List<ExportData.Entry> entries = new ArrayList<ExportData.Entry>();
        entries.add(new ExportData.Entry("2026-12-14", "19:05", 3, 42.5, 10, 425,
                "Supino", 8, "", "peito", 0, 0));
        entries.add(new ExportData.Entry("2026-12-15", "07:30", 5, 100, 8, 800,
                "Leg press", 9, "", "pernas", 0, 0));

        // mescla da sincronização: novas entram, duplicadas não
        List<ExportData.Entry> incoming = Arrays.asList(
                new ExportData.Entry("2026-12-15", "07:30", 5, 100, 8, 800),
                new ExportData.Entry("2026-12-16", "18:00", 3, 45, 8, 360));
        ExportData.MergeResult merge = ExportData.merge(entries, incoming);
        eq(1, merge.added, "merge adiciona só a nova");
        eq(1, merge.duplicates, "merge conta duplicada");
        eq(3, merge.merged.size(), "merge total");

        // backup do celular (envio de volta por Bluetooth) é aceito
        String backup = ExportData.toBackup(merge.merged);
        List<ExportData.Entry> roundtrip = ExportData.parseBackup(backup);
        check(roundtrip != null && roundtrip.size() == 3,
                "backup de volta faz roundtrip");
        Features.BackupFull full = Features.parseBackupFull(backup);
        check(full != null && full.entries.size() == 3,
                "relógio aceita backup do celular");

        // importar CSV compartilhado por arquivo continua funcionando
        String csv = ExportData.toCsv(merge.merged);
        List<ExportData.Entry> fromCsv = PhoneImport.parseCsv(csv);
        check(fromCsv != null && fromCsv.size() == 3,
                "CSV compartilhado é importável");
        check(PhoneImport.parseCsv("lixo") == null,
                "CSV inválido é recusado");

        System.out.println(count + " verificações — OK");
    }
}
