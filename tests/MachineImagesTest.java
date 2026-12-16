import com.alberto.treinocalc.MachineImages;

import java.io.File;

/**
 * Testes desktop (JVM) do mapa de imagens embutidas (v136).
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   phone/src/com/alberto/treinocalc/MachineImages.java \
 *   tests/MachineImagesTest.java && java -cp /tmp/tc-test MachineImagesTest
 * (a partir da raiz do projeto, para conferir os assets em disco)
 */
public class MachineImagesTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    public static void main(String[] args) {
        check(MachineImages.MACHINE_NUMBERS.length == 40,
                "40 máquinas numeradas");
        int[] missing = {10, 29, 39, 41, 42, 0, -1, 46, 99};
        for (int n : missing) {
            check(!MachineImages.hasMachineImage(n),
                    "sem imagem embutida p/ " + n);
            check(MachineImages.assetForMachine(n) == null,
                    "asset null p/ " + n);
        }
        for (int n : MachineImages.MACHINE_NUMBERS) {
            String asset = MachineImages.assetForMachine(n);
            check(asset != null && asset.startsWith("img/maquina-")
                    && asset.endsWith(".webp"), "asset da máquina " + n);
            File f = new File("phone/assets", asset);
            check(f.isFile() && f.length() > 2000 && f.length() < 60000,
                    "arquivo da máquina " + n + " (" + f.length() + " bytes)");
        }
        String[] groups = {"Peito", "Costas", "Pernas", "Ombros", "Braços",
                "Core", "Glúteos", "Panturrilha", "Cardio", "Outro", "", null};
        for (String g : groups) {
            String asset = MachineImages.assetForGroup(g);
            check(asset != null, "asset do grupo " + g);
            if (g != null && g.length() > 0 && !"Outro".equals(g)) {
                check(asset.startsWith("img/grupo-"),
                        "grupo anatômico " + g + ": " + asset);
            }
            File f = new File("phone/assets", asset);
            check(f.isFile() && f.length() > 2000,
                    "arquivo do grupo " + g);
        }
        check(new File("phone/assets", MachineImages.heroAsset()).isFile(),
                "hero existe");
        File dir = new File("phone/assets/img");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".webp"));
        check(files != null && files.length == 51,
                "51 imagens (40 máquinas + 9 grupos + halteres + esteira)");
        check(new File(dir, "FONTES.md").isFile(),
                "FONTES.md com a proveniência das fotos reais");
        long total = 0;
        if (files != null) for (File f : files) total += f.length();
        check(total < 1024 * 1024, "imagens somam < 1 MB (" + total + ")");
        System.out.println("MachineImagesTest OK: " + count
                + " verificações, imagens=" + total + " bytes");
    }
}
