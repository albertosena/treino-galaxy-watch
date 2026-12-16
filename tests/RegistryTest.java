import com.alberto.treinocalc.ExportData;
import com.alberto.treinocalc.Registry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Testes desktop (JVM) do cadastro de máquinas/grupos (v134).
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/ExportData.java \
 *   src/com/alberto/treinocalc/Stats.java \
 *   src/com/alberto/treinocalc/Registry.java \
 *   tests/RegistryTest.java && java -cp /tmp/tc-test RegistryTest
 */
public class RegistryTest {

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

    private static void eqDouble(double expected, double actual, String msg) {
        count++;
        if (Math.abs(expected - actual) > 1e-9) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    private static ExportData.Entry entry(String date, String muscle,
                                          double volume) {
        return new ExportData.Entry(date, "10:00", 1, volume / 10, 10,
                volume, "Exercício", 0, "", muscle, 0, 0);
    }

    public static void main(String[] args) {
        testDefaultsAndCrud();
        testSerializeParseRoundtrip();
        testParseTolerante();
        testMerge();
        testSearch();
        testGroupStats();
        testSeedJson();
        testPratiqueSeed();
        System.out.println("RegistryTest OK (" + count + " verificações)");
    }

    // ---------- semente Pratique (v135) ----------

    private static void testPratiqueSeed() {
        String json;
        try {
            json = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get(
                            "phone/assets/seed-maquinas.json")),
                    "UTF-8");
        } catch (Exception e) {
            throw new AssertionError("seed não lido: " + e);
        }
        Registry.Data seed = Registry.parseSeedJson(json);
        eq(40, seed.machines.size(), "40 máquinas Pratique");
        eq(294, seed.exercises.size(), "294 exercícios Pratique");
        int linked = 0, unnumbered = 0;
        for (Registry.Exercise e : seed.exercises) {
            if (e.machine > 0) linked++; else unnumbered++;
            check(e.group.length() > 0, "grupo inferido: " + e.name);
        }
        eq(125, linked, "125 vinculados");
        eq(169, unnumbered, "169 sem número");
        eq(45, Registry.exercisesForMachine(seed.exercises, 4).size(),
                "Cross Over 04 com 45");
        check(Registry.findMachine(seed.machines, 10) == null,
                "sem máquina 10");
        check(Registry.findMachine(seed.machines, 25) != null,
                "máquina 25 existe");
        // mergeSeed nunca sobrescreve cadastro do usuário
        Registry.Data user = new Registry.Data();
        user.machines.add(new Registry.Machine(
                1, "Meu Abdômen", "Core", "nota", "foto.jpg"));
        Registry.Data merged = Registry.mergeSeed(user, seed);
        eq(40, merged.machines.size(), "mergeSeed total máquinas");
        eq("Meu Abdômen",
                Registry.findMachine(merged.machines, 1).exercise,
                "mergeSeed preserva usuário");
        eq(294, merged.exercises.size(), "mergeSeed exercícios");
        Registry.Data again = Registry.mergeSeed(merged, seed);
        eq(294, again.exercises.size(), "mergeSeed idempotente");
        // roundtrip com exercícios
        Registry.Data back = Registry.parse(Registry.serialize(seed));
        eq(40, back.machines.size(), "roundtrip máquinas");
        eq(294, back.exercises.size(), "roundtrip exercícios");
        check(Registry.searchExercises(seed.exercises, "pulldown")
                .size() >= 3, "busca pulldown");
    }

    // ---------- padrões e CRUD ----------

    private static void testDefaultsAndCrud() {
        eq(9, Registry.DEFAULT_GROUPS.length, "9 grupos padrão");
        eq("Peito", Registry.DEFAULT_GROUPS[0], "padrão[0]");
        eq("Braços", Registry.DEFAULT_GROUPS[4], "padrão[4]");
        eq("Core", Registry.DEFAULT_GROUPS[5], "padrão[5]");
        List<String> defaults = Registry.defaultGroups();
        defaults.add("Extra");
        eq(9, Registry.DEFAULT_GROUPS.length,
                "defaultGroups não altera a constante");

        Registry.Machine empty = new Registry.Machine();
        eq(0, empty.number, "máquina vazia número");
        eq("", empty.exercise, "máquina vazia exercício");
        Registry.Machine nulls = new Registry.Machine(7, null, null,
                null, null);
        eq("", nulls.notes, "null vira vazio");
        eq("", nulls.photo, "foto null vira vazio");

        List<Registry.Machine> machines = new ArrayList<Registry.Machine>();
        Registry.upsertMachine(machines,
                new Registry.Machine(25, "Supino reto", "Peito", "", ""));
        Registry.upsertMachine(machines,
                new Registry.Machine(1, "Abdômen", "Core", "", "m1.jpg"));
        Registry.upsertMachine(machines,
                new Registry.Machine(10, "Leg press", "Pernas", "", ""));
        eq(3, machines.size(), "upsert insere 3");
        eq(1, machines.get(0).number, "ordenado por número [0]");
        eq(10, machines.get(1).number, "ordenado por número [1]");
        eq(25, machines.get(2).number, "ordenado por número [2]");

        Registry.upsertMachine(machines,
                new Registry.Machine(10, "Leg press 45", "Pernas",
                        "pé alto", ""));
        eq(3, machines.size(), "upsert mesmo número substitui");
        eq("Leg press 45", Registry.findMachine(machines, 10).exercise,
                "findMachine acha a atualizada");
        eq("pé alto", Registry.findMachine(machines, 10).notes,
                "notas atualizadas");
        check(Registry.findMachine(machines, 99) == null,
                "findMachine inexistente é null");
        check(Registry.findMachine(null, 1) == null,
                "findMachine lista null é null");

        // Cópia guardada: editar o objeto depois não vaza p/ a lista.
        Registry.Machine edit = new Registry.Machine(2, "Remada",
                "Costas", "", "");
        Registry.upsertMachine(machines, edit);
        edit.exercise = "Mudou fora";
        eq("Remada", Registry.findMachine(machines, 2).exercise,
                "upsert guarda cópia");

        Registry.deleteMachine(machines, 10);
        eq(3, machines.size(), "deleteMachine remove");
        check(Registry.findMachine(machines, 10) == null,
                "removida não é achada");
        Registry.deleteMachine(machines, 12345);
        eq(3, machines.size(), "deleteMachine inexistente é no-op");

        List<String> groups = Registry.defaultGroups();
        Registry.upsertGroup(groups, "Antebraço");
        eq(10, groups.size(), "upsertGroup adiciona novo");
        Registry.upsertGroup(groups, "peito");
        eq(10, groups.size(), "upsertGroup não duplica case-insensitive");
        eq("peito", groups.get(0), "upsertGroup atualiza a grafia");
        Registry.upsertGroup(groups, "  ");
        eq(10, groups.size(), "upsertGroup vazio ignorado");
        Registry.deleteGroup(groups, "ANTEBRAÇO");
        eq(9, groups.size(), "deleteGroup sem diferenciar caixa");
        Registry.deleteGroup(groups, "Não existe");
        eq(9, groups.size(), "deleteGroup inexistente é no-op");
    }

    // ---------- serialize/parse ----------

    private static void testSerializeParseRoundtrip() {
        List<Registry.Machine> machines = Arrays.asList(
                new Registry.Machine(25, "Supino | inclinado", "Peito",
                        "banco 30° | pegada aberta\nsegunda linha",
                        "foto|25.jpg"),
                new Registry.Machine(1, "Abdômen", "Core",
                        "100% foco", "maquina-1.jpg"),
                new Registry.Machine(3, "Elevação lateral", "Ombros",
                        "", ""));
        List<String> groups = Arrays.asList("Peito", "Core", "Ombros",
                "peito");
        String text = Registry.serialize(machines, groups);
        check(text.contains("GROUP|Peito\n"), "linha GROUP");
        check(!text.contains("GROUP|peito"), "grupo duplicado fora");
        check(text.contains("MACHINE|1|Abdômen|Core|100%25 foco"
                + "|maquina-1.jpg"), "escape de % na linha");
        check(text.contains("Supino %7C inclinado"), "escape de |");
        check(text.contains("%0A"), "escape de quebra de linha");
        check(text.indexOf("MACHINE|1|") < text.indexOf("MACHINE|3|")
                && text.indexOf("MACHINE|3|")
                        < text.indexOf("MACHINE|25|"),
                "máquinas serializadas em ordem");

        Registry.Data back = Registry.parse(text);
        eq(3, back.groups.size(), "roundtrip grupos");
        eq(3, back.machines.size(), "roundtrip máquinas");
        eq(1, back.machines.get(0).number, "roundtrip ordem [0]");
        eq("Abdômen", back.machines.get(0).exercise,
                "roundtrip acento");
        eq("100% foco", back.machines.get(0).notes,
                "roundtrip % literal");
        Registry.Machine m25 = Registry.findMachine(back.machines, 25);
        eq("Supino | inclinado", m25.exercise, "roundtrip | exercício");
        eq("banco 30° | pegada aberta\nsegunda linha", m25.notes,
                "roundtrip notas com | e quebra");
        eq("foto|25.jpg", m25.photo, "roundtrip foto com |");

        eq("", Registry.serialize(null, null), "serialize null é vazio");
        Registry.Data empty = Registry.parse("");
        check(empty.machines.isEmpty() && empty.groups.isEmpty(),
                "parse vazio é Data vazio");
        check(Registry.parse(null).machines.isEmpty(),
                "parse null é Data vazio, nunca null");
    }

    private static void testParseTolerante() {
        String text = "TREINOCALC-BACKUP v2\n"
                + "# comentário\n"
                + "2026-12-01|10:00|1|Supino|60|10|600\n"
                + "GROUP|Peito\n"
                + "GROUP|peito\n"
                + "GROUP|  Pernas  \n"
                + "MACHINE|10|Leg press|Pernas||leg.jpg\n"
                + "MACHINE|abc|Quebrada|Peito||\n"
                + "MACHINE|2|Remada\n"
                + "MACHINE|10|Leg press 45|Pernas|atualizada|leg45.jpg\n"
                + "BODY|2026-12-01|82.5|93|36\n"
                + "linha qualquer\n";
        Registry.Data data = Registry.parse(text);
        eq(2, data.groups.size(), "parse ignora duplicado de grupo");
        eq("Peito", data.groups.get(0), "primeira grafia do grupo");
        eq("Pernas", data.groups.get(1), "grupo com espaços aparado");
        eq(2, data.machines.size(),
                "parse ignora linha estranha/quebrada");
        eq(2, data.machines.get(0).number, "ordenado [0]");
        eq("Remada", data.machines.get(0).exercise,
                "campos faltando viram vazio");
        eq("", data.machines.get(0).group, "grupo faltando é vazio");
        eq("Leg press 45", data.machines.get(1).exercise,
                "número repetido: última linha vence");
    }

    // ---------- merge ----------

    private static void testMerge() {
        Registry.Data existing = new Registry.Data(
                new ArrayList<Registry.Machine>(Arrays.asList(
                        new Registry.Machine(1, "Abdômen", "Core",
                                "velha", ""),
                        new Registry.Machine(2, "Remada", "Costas",
                                "", ""))),
                new ArrayList<String>(Arrays.asList("Peito", "Core")));
        Registry.Data incoming = new Registry.Data(
                new ArrayList<Registry.Machine>(Arrays.asList(
                        new Registry.Machine(1, "Abdômen infra",
                                "Core", "nova", "m1.jpg"),
                        new Registry.Machine(3, "Supino", "Peito",
                                "", ""))),
                new ArrayList<String>(Arrays.asList("peito", "Pernas")));

        Registry.Data merged = Registry.merge(existing, incoming);
        eq(3, merged.machines.size(), "merge união de máquinas");
        eq("Abdômen infra",
                Registry.findMachine(merged.machines, 1).exercise,
                "merge: incoming vence por número");
        eq("m1.jpg", Registry.findMachine(merged.machines, 1).photo,
                "merge: foto do incoming");
        eq(3, merged.groups.size(), "merge união de grupos");
        eq("Peito", merged.groups.get(0),
                "merge mantém grafia existente");
        eq("Pernas", merged.groups.get(2), "merge grupo novo no fim");

        // Entradas não são mutadas nem aliasadas.
        eq(2, existing.machines.size(), "merge não muta existing");
        eq("Abdômen", existing.machines.get(0).exercise,
                "merge não altera máquina existente");
        merged.machines.get(0).exercise = "Editado depois";
        eq("Abdômen infra", incoming.machines.get(0).exercise,
                "merge devolve cópias");

        // v144: exercícios em união, incoming vence no grupo,
        // sem duplicar (máquina+nome normalizado).
        existing.exercises.add(new Registry.Exercise(
                4, "Crucifixo", "Peito"));
        existing.exercises.add(new Registry.Exercise(
                4, "Tríceps corda", "Braços"));
        incoming.exercises.add(new Registry.Exercise(
                4, "crucifixo", "Ombros"));
        incoming.exercises.add(new Registry.Exercise(
                25, "Pulldown", "Costas"));
        Registry.Data mergedEx = Registry.merge(existing, incoming);
        eq(3, mergedEx.exercises.size(),
                "merge exercícios união sem duplicar");
        eq(2, Registry.exercisesForMachine(
                mergedEx.exercises, 4).size(),
                "exercisesForMachine só os da máquina");
        eq("Ombros", Registry.exercisesForMachine(
                mergedEx.exercises, 4).get(0).group,
                "merge exercício: grupo do incoming vence");
        eq(1, Registry.exercisesForMachine(
                mergedEx.exercises, 25).size(),
                "exercício novo do outro aparelho entra");
        Registry.deleteExercise(mergedEx.exercises, 4, "TRICEPS CORDA");
        eq(1, Registry.exercisesForMachine(
                mergedEx.exercises, 4).size(),
                "deleteExercise normaliza nome");

        Registry.Data fromNull = Registry.merge(null, incoming);
        eq(2, fromNull.machines.size(), "merge com existing null");
        Registry.Data toNull = Registry.merge(existing, null);
        eq(2, toNull.machines.size(), "merge com incoming null");
        check(Registry.merge(null, null).machines.isEmpty(),
                "merge null/null é vazio");
    }

    // ---------- busca ----------

    private static void testSearch() {
        List<Registry.Machine> machines = Arrays.asList(
                new Registry.Machine(25, "Supino reto", "Peito", "", ""),
                new Registry.Machine(1, "Abdômen", "Core", "", ""),
                new Registry.Machine(10, "Elevação lateral", "Ombros",
                        "", ""),
                new Registry.Machine(12, "Rosca direta", "Braços",
                        "", ""));
        eq(4, Registry.searchMachines(machines, "").size(),
                "busca vazia devolve todas");
        eq(4, Registry.searchMachines(machines, null).size(),
                "busca null devolve todas");
        eq(1, Registry.searchMachines(machines, "abdomen").size(),
                "busca sem acento acha Abdômen");
        eq(1, Registry.searchMachines(machines, "ELEVACAO").size(),
                "busca maiúscula sem acento");
        eq(1, Registry.searchMachines(machines, "peito").size(),
                "busca por grupo");
        eq(1, Registry.searchMachines(machines, "bracos").size(),
                "busca grupo sem acento");
        List<Registry.Machine> byNumber =
                Registry.searchMachines(machines, "1");
        eq(3, byNumber.size(), "busca por dígito: 1, 10 e 12");
        eq(1, byNumber.get(0).number, "busca ordenada [0]");
        eq(12, byNumber.get(2).number, "busca ordenada [2]");
        eq(1, Registry.searchMachines(machines, "supino peito").size(),
                "busca duas palavras exercício+grupo");
        eq(0, Registry.searchMachines(machines, "supino pernas").size(),
                "busca duas palavras sem casar");
        eq(0, Registry.searchMachines(machines, "inexistente").size(),
                "busca sem resultado");
        check(Registry.searchMachines(null, "x").isEmpty(),
                "busca lista null é vazia");
    }

    // ---------- estatísticas por grupo ----------

    private static void testGroupStats() {
        List<ExportData.Entry> entries = Arrays.asList(
                entry("2026-12-01", "Peito", 600),
                entry("2026-12-10", "Peito", 500),
                entry("2026-12-10", "Bíceps", 200),
                entry("2026-12-11", "Tríceps", 300),
                entry("2026-12-11", "Abdômen", 100),
                entry("2026-12-12", "Panturrilha", 400),
                entry("2026-12-12", "", 50),
                entry("2026-11-30", "Costas", 700));
        List<String> groups = Registry.defaultGroups();
        LinkedHashMap<String, double[]> stats =
                Registry.groupStats(entries, groups, "2026-12-01");
        eq(9, stats.size(), "stats com todos os grupos");
        eq("Peito", stats.keySet().iterator().next(),
                "stats na ordem dos grupos");
        eqDouble(2, stats.get("Peito")[0], "peito séries");
        eqDouble(1100, stats.get("Peito")[1], "peito volume");
        eqDouble(2, stats.get("Braços")[0],
                "Braços aceita Bíceps+Tríceps (séries)");
        eqDouble(500, stats.get("Braços")[1],
                "Braços aceita Bíceps+Tríceps (volume)");
        eqDouble(1, stats.get("Core")[0], "Core aceita Abdômen");
        eqDouble(100, stats.get("Core")[1], "Core volume");
        eqDouble(0, stats.get("Costas")[0],
                "fromIso corta série antiga");
        eqDouble(0, stats.get("Pernas")[0],
                "grupo sem série fica zerado, presente");

        // Sem "Outro" na lista, Panturrilha/vazio são ignorados;
        // com "Outro", caem nele.
        List<String> withOutro = new ArrayList<String>(groups);
        withOutro.add("Outro");
        LinkedHashMap<String, double[]> stats2 =
                Registry.groupStats(entries, withOutro, null);
        eqDouble(1, stats2.get("Outro")[0],
                "sem grupo cai em Outro (séries)");
        eqDouble(50, stats2.get("Outro")[1],
                "sem grupo cai em Outro (volume)");
        eqDouble(1, stats2.get("Costas")[0],
                "fromIso null inclui tudo");

        // Grupo exato vence o apelido: Bíceps próprio não vai p/ Braços.
        LinkedHashMap<String, double[]> stats3 = Registry.groupStats(
                entries, Arrays.asList("Bíceps", "Braços"), "2026-12-01");
        eqDouble(1, stats3.get("Bíceps")[0], "exato vence apelido");
        eqDouble(1, stats3.get("Braços")[0],
                "só Tríceps sobra para Braços");

        check(Registry.groupStats(null, groups, null).size() == 9,
                "stats sem séries mantém grupos");
        check(Registry.groupStats(entries, null, null).isEmpty(),
                "stats sem grupos é vazio");
    }

    // ---------- semente JSON ----------

    private static void testSeedJson() {
        String seed = "{\"groups\":[\"Peito\",\"Core\"],\"machines\":["
                + "{\"number\":1,\"exercise\":\"Abdômen\","
                + "\"group\":\"Core\",\"notes\":\"\","
                + "\"photo\":\"maquina-1.jpg\"}]}";
        Registry.Data data = Registry.parseSeedJson(seed);
        eq(2, data.groups.size(), "seed grupos");
        eq(1, data.machines.size(), "seed máquinas");
        eq(1, data.machines.get(0).number, "seed número");
        eq("Abdômen", data.machines.get(0).exercise, "seed exercício");
        eq("Core", data.machines.get(0).group, "seed grupo");
        eq("maquina-1.jpg", data.machines.get(0).photo, "seed foto");

        // Espaços, ordem trocada, campos extras, escapes, número texto.
        String messy = " { \"machines\" : [ "
                + "{ \"photo\" : \"m25.jpg\", \"extra\" : {\"x\": [1,2]}, "
                + "\"exercise\" : \"Supino \\\"reto\\\"\", "
                + "\"number\" : \"25\", \"group\" : \"Peito\", "
                + "\"notes\" : \"linha1\\nlinha2 \\u00e7\" }, "
                + "{ \"number\" : 3, \"exercise\" : \"Eleva\\u00e7\\u00e3o\","
                + " \"group\" : \"Ombros\" } ], "
                + "\"groups\" : [ \"Peito\" , \"peito\" , \"Ombros\" ], "
                + "\"versao\" : 1 } ";
        Registry.Data messyData = Registry.parseSeedJson(messy);
        eq(2, messyData.groups.size(), "seed bagunçada grupos sem dup");
        eq(2, messyData.machines.size(), "seed bagunçada máquinas");
        eq(3, messyData.machines.get(0).number, "seed ordenada [0]");
        eq("Elevação", messyData.machines.get(0).exercise,
                "seed escape \\u");
        eq("", messyData.machines.get(0).notes,
                "seed campo faltando é vazio");
        Registry.Machine m25 =
                Registry.findMachine(messyData.machines, 25);
        eq("Supino \"reto\"", m25.exercise, "seed escape de aspas");
        eq("linha1\nlinha2 ç", m25.notes, "seed escapes \\n e \\u");
        eq("m25.jpg", m25.photo, "seed foto fora de ordem");

        check(Registry.parseSeedJson(null).machines.isEmpty(),
                "seed null é vazia");
        check(Registry.parseSeedJson("").groups.isEmpty(),
                "seed vazia é vazia");
        check(Registry.parseSeedJson("não é json").machines.isEmpty(),
                "seed inválida é vazia, sem exceção");
        check(Registry.parseSeedJson("{\"machines\":[{\"exercise\":"
                + "\"Sem número\"}]}").machines.isEmpty(),
                "seed máquina sem número é ignorada");
        check(Registry.parseSeedJson(seed + " lixo").machines.isEmpty(),
                "seed com lixo depois é rejeitada");
    }
}
