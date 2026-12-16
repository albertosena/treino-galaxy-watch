package com.alberto.treinocalc;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Cadastro de máquinas e grupos musculares (v134), lógica pura
 * (sem Android) compartilhada entre relógio e celular.
 *
 * Formato em texto (uma linha por item, viaja no backup completo
 * junto das séries — ver Features.backupFull):
 *   GROUP|&lt;grupo&gt;
 *   MACHINE|&lt;número&gt;|&lt;exercício&gt;|&lt;grupo&gt;|&lt;notas&gt;|&lt;foto&gt;
 * Campos escapam %, |, \n e \r como %25, %7C, %0A e %0D, então
 * notas com "|" ou quebra de linha sobrevivem ao roundtrip.
 *
 * A semente inicial (seed) vem em JSON:
 *   {"groups":["Peito"],"machines":[{"number":1,
 *     "exercise":"Abdômen","group":"Core","notes":"",
 *     "photo":"maquina-1.jpg"}]}
 * parseSeedJson lê isso com um parser mínimo e tolerante.
 *
 * Somente Java 8, testável na JVM do desktop (tests/RegistryTest).
 */
public final class Registry {

    /** Grupos padrão do cadastro (ordem de exibição). */
    public static final String[] DEFAULT_GROUPS = {
            "Peito", "Costas", "Pernas", "Ombros", "Braços", "Core",
            "Glúteos", "Panturrilha", "Cardio"
    };

    private Registry() {
    }

    /** Uma máquina cadastrada. Campos nunca null ("" = vazio). */
    public static class Machine {
        public int number;
        public String exercise;
        public String group;
        public String notes;
        public String photo;

        public Machine() {
            this(0, "", "", "", "");
        }

        public Machine(int number, String exercise, String group,
                       String notes, String photo) {
            this.number = number;
            this.exercise = safe(exercise);
            this.group = safe(group);
            this.notes = safe(notes);
            this.photo = safe(photo);
        }
    }

    /** Exercício da biblioteca; machine 0 = sem número (v135). */
    public static class Exercise {
        public int machine;
        public String name;
        public String group;
        public Exercise() { this(0, "", ""); }
        public Exercise(int machine, String name, String group) {
            this.machine = machine;
            this.name = safe(name);
            this.group = safe(group);
        }
    }

    public static Exercise copyExercise(Exercise e) {
        return e == null ? new Exercise()
                : new Exercise(e.machine, e.name, e.group);
    }

    /** Cadastro inteiro: máquinas + grupos + exercícios (v135). */
    public static class Data {
        public List<Machine> machines = new ArrayList<Machine>();
        public List<String> groups = new ArrayList<String>();
        public List<Exercise> exercises = new ArrayList<Exercise>();

        public Data() {
        }

        public Data(List<Machine> machines, List<String> groups) {
            if (machines != null) this.machines = machines;
            if (groups != null) this.groups = groups;
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    /** Cópia independente de uma máquina (null vira máquina vazia). */
    public static Machine copy(Machine m) {
        if (m == null) return new Machine();
        return new Machine(m.number, m.exercise, m.group, m.notes,
                m.photo);
    }

    /** Grupos padrão como lista nova (editável sem afetar a constante). */
    public static List<String> defaultGroups() {
        List<String> out = new ArrayList<String>();
        for (String g : DEFAULT_GROUPS) out.add(g);
        return out;
    }

    /** Minúsculas e sem acentos, para busca/comparação tolerante. */
    public static String norm(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                continue;
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().trim();
    }

    // ---------- serialização em linhas ----------

    private static String enc(String s) {
        return safe(s).replace("%", "%25").replace("|", "%7C")
                .replace("\n", "%0A").replace("\r", "%0D");
    }

    private static String dec(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                String code = s.substring(i + 1, i + 3);
                if (code.equalsIgnoreCase("25")) {
                    sb.append('%'); i += 2; continue;
                }
                if (code.equalsIgnoreCase("7C")) {
                    sb.append('|'); i += 2; continue;
                }
                if (code.equalsIgnoreCase("0A")) {
                    sb.append('\n'); i += 2; continue;
                }
                if (code.equalsIgnoreCase("0D")) {
                    sb.append('\r'); i += 2; continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static final Comparator<Machine> BY_NUMBER =
            new Comparator<Machine>() {
                public int compare(Machine a, Machine b) {
                    return a.number < b.number ? -1
                            : (a.number == b.number ? 0 : 1);
                }
            };

    private static void sortMachines(List<Machine> machines) {
        Collections.sort(machines, BY_NUMBER);
    }

    /**
     * Linhas GROUP|... seguidas de MACHINE|... (máquinas ordenadas
     * por número; grupos sem duplicar, ignorando maiúsculas).
     * Listas null/vazias geram "".
     */
    /** Serializa o cadastro inteiro, incluindo exercícios. */
    public static String serialize(Data data) {
        if (data == null) return "";
        StringBuilder sb = new StringBuilder(
                serialize(data.machines, data.groups));
        if (data.exercises != null) {
            for (Exercise e : data.exercises) {
                if (e == null || e.name.trim().length() == 0) continue;
                sb.append("EXERCISE|").append(e.machine)
                        .append('|').append(enc(e.name))
                        .append('|').append(enc(e.group)).append('\n');
            }
        }
        return sb.toString();
    }

    public static String serialize(List<Machine> machines,
                                   List<String> groups) {
        StringBuilder sb = new StringBuilder();
        List<String> seen = new ArrayList<String>();
        if (groups != null) {
            for (String g : groups) {
                if (g == null || g.trim().length() == 0) continue;
                String name = g.trim();
                if (containsGroup(seen, name)) continue;
                seen.add(name);
                sb.append("GROUP|").append(enc(name)).append('\n');
            }
        }
        if (machines != null) {
            List<Machine> sorted = new ArrayList<Machine>();
            for (Machine m : machines) {
                if (m != null) sorted.add(m);
            }
            sortMachines(sorted);
            for (Machine m : sorted) {
                sb.append("MACHINE|").append(m.number)
                        .append('|').append(enc(m.exercise))
                        .append('|').append(enc(m.group))
                        .append('|').append(enc(m.notes))
                        .append('|').append(enc(m.photo))
                        .append('\n');
            }
        }
        return sb.toString();
    }

    /**
     * Lê as linhas GROUP|/MACHINE| de um texto qualquer (ex.: o
     * backup completo inteiro). Linhas estranhas/malformadas são
     * ignoradas; máquinas saem ordenadas por número (número
     * repetido: a última linha vence); grupos sem duplicar
     * (case-insensitive, vale a primeira grafia). Nunca null.
     */
    public static Data parse(String text) {
        Data data = new Data();
        if (text == null) return data;
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n')
                .split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("GROUP|")) {
                String name = dec(line.substring(6)).trim();
                if (name.length() > 0
                        && !containsGroup(data.groups, name)) {
                    data.groups.add(name);
                }
            } else if (line.startsWith("MACHINE|")) {
                Machine m = parseMachineLine(line);
                if (m != null) upsertMachine(data.machines, m);
            } else if (line.startsWith("EXERCISE|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 3) {
                    try {
                        int num = Integer.parseInt(p[1].trim());
                        String name = dec(p[2]).trim();
                        String grp = p.length >= 4 ? dec(p[3]).trim() : "";
                        if (name.length() > 0) {
                            upsertExercise(data.exercises,
                                    new Exercise(num, name, grp));
                        }
                    } catch (NumberFormatException ignored) { }
                }
            }
            // qualquer outra linha: ignora (compat. com o backup)
        }
        sortMachines(data.machines);
        return data;
    }

    private static Machine parseMachineLine(String line) {
        String[] p = line.split("\\|", -1);
        if (p.length < 2) return null;
        final int number;
        try {
            number = Integer.parseInt(p[1].trim());
        } catch (NumberFormatException e) {
            return null;
        }
        String exercise = p.length >= 3 ? dec(p[2]).trim() : "";
        String group = p.length >= 4 ? dec(p[3]).trim() : "";
        String notes = p.length >= 5 ? dec(p[4]) : "";
        String photo = "";
        if (p.length >= 6) {
            // Campos a mais (foto com "|" sem escape de fonte
            // externa) ficam juntos no último campo.
            StringBuilder sb = new StringBuilder(dec(p[5]));
            for (int i = 6; i < p.length; i++) {
                sb.append('|').append(dec(p[i]));
            }
            photo = sb.toString();
        }
        return new Machine(number, exercise, group, notes, photo);
    }

    // ---------- mescla (sincronização) ----------

    /**
     * Mescla dois cadastros sem mutar as entradas: em máquina de
     * mesmo número, a que chega (incoming) vence; grupos são a
     * união (ordem do existente, depois os novos do incoming, sem
     * duplicar case-insensitive). Resultado com cópias novas.
     * Atenção: por ser união, apagar grupo/máquina num aparelho
     * não apaga no outro ao sincronizar (limitação conhecida).
     */
    public static Data merge(Data existing, Data incoming) {
        Data out = new Data();
        if (existing != null) {
            if (existing.groups != null) {
                for (String g : existing.groups) {
                    upsertGroupKeep(out.groups, g);
                }
            }
            if (existing.machines != null) {
                for (Machine m : existing.machines) {
                    if (m != null) {
                        upsertMachine(out.machines, copy(m));
                    }
                }
            }
        }
        if (incoming != null) {
            if (incoming.groups != null) {
                for (String g : incoming.groups) {
                    upsertGroupKeep(out.groups, g);
                }
            }
            if (incoming.machines != null) {
                for (Machine m : incoming.machines) {
                    if (m != null) {
                        upsertMachine(out.machines, copy(m));
                    }
                }
            }
        }
        if (existing != null && existing.exercises != null) {
            for (Exercise e : existing.exercises) {
                if (e != null) addExerciseIfAbsent(out.exercises, e);
            }
        }
        if (incoming != null && incoming.exercises != null) {
            // v144: exercício que chega vence no grupo (edição no
            // celular propaga); união continua sem apagar.
            for (Exercise e : incoming.exercises) {
                if (e != null && e.name.trim().length() > 0) {
                    upsertExercise(out.exercises, e);
                }
            }
        }
        sortMachines(out.machines);
        return out;
    }

    /**
     * Mescla a semente (v135) sem nunca sobrescrever cadastro do
     * usuário: máquina só entra se o número estiver livre,
     * exercício só se (máquina+nome) não existir, grupos em união.
     */
    public static Data mergeSeed(Data existing, Data seed) {
        Data out = merge(existing, null);
        if (seed == null) return out;
        if (seed.groups != null) {
            for (String g : seed.groups) upsertGroupKeep(out.groups, g);
        }
        if (seed.machines != null) {
            for (Machine m : seed.machines) {
                if (m != null && findMachine(out.machines, m.number) == null) {
                    upsertMachine(out.machines, copy(m));
                }
            }
        }
        if (seed.exercises != null) {
            for (Exercise e : seed.exercises) {
                if (e != null) addExerciseIfAbsent(out.exercises, e);
            }
        }
        sortMachines(out.machines);
        return out;
    }

    private static boolean sameExercise(Exercise a, Exercise b) {
        return a.machine == b.machine
                && norm(a.name).equals(norm(b.name));
    }

    public static void addExerciseIfAbsent(List<Exercise> list,
                                           Exercise e) {
        if (list == null || e == null
                || e.name.trim().length() == 0) return;
        for (Exercise cur : list) {
            if (cur != null && sameExercise(cur, e)) return;
        }
        list.add(copyExercise(e));
    }

    /** Insere ou substitui exercício de mesma máquina+nome. */
    public static List<Exercise> upsertExercise(List<Exercise> list,
                                                Exercise e) {
        if (list == null || e == null) return list;
        for (int i = 0; i < list.size(); i++) {
            Exercise cur = list.get(i);
            if (cur != null && sameExercise(cur, e)) {
                list.set(i, copyExercise(e));
                return list;
            }
        }
        list.add(copyExercise(e));
        return list;
    }

    /** Remove exercício (máquina+nome normalizado). Devolve a lista. */
    public static List<Exercise> deleteExercise(List<Exercise> list,
                                                int machine,
                                                String name) {
        if (list == null) return list;
        String wanted = norm(name);
        for (int i = list.size() - 1; i >= 0; i--) {
            Exercise cur = list.get(i);
            if (cur != null && cur.machine == machine
                    && norm(cur.name).equals(wanted)) {
                list.remove(i);
            }
        }
        return list;
    }

    /** Exercícios vinculados ao número da máquina, na ordem da lista. */
    public static List<Exercise> exercisesForMachine(
            List<Exercise> exercises, int number) {
        List<Exercise> out = new ArrayList<Exercise>();
        if (exercises != null) {
            for (Exercise e : exercises) {
                if (e != null && e.machine == number) out.add(e);
            }
        }
        return out;
    }

    /** Busca exercícios por nome/grupo/número, sem acento. */
    public static List<Exercise> searchExercises(
            List<Exercise> exercises, String query) {
        List<Exercise> out = new ArrayList<Exercise>();
        if (exercises == null) return out;
        String q = norm(query);
        String[] tokens = q.length() == 0
                ? new String[0] : q.split("\\s+");
        for (Exercise e : exercises) {
            if (e == null) continue;
            String hay = e.machine + " " + norm(e.name)
                    + " " + norm(e.group);
            boolean ok = true;
            for (String t : tokens) {
                if (!hay.contains(t)) { ok = false; break; }
            }
            if (ok) out.add(e);
        }
        return out;
    }

    // ---------- CRUD de máquinas ----------

    /** Máquina pelo número, ou null se não cadastrada. */
    public static Machine findMachine(List<Machine> machines,
                                      int number) {
        if (machines == null) return null;
        for (Machine m : machines) {
            if (m != null && m.number == number) return m;
        }
        return null;
    }

    /**
     * Insere ou substitui (mesmo número) na lista, mantendo a
     * ordem por número. Guarda uma cópia, para edições posteriores
     * no objeto passado não vazarem para a lista. Devolve a lista.
     */
    public static List<Machine> upsertMachine(List<Machine> machines,
                                              Machine machine) {
        if (machines == null || machine == null) return machines;
        Machine stored = copy(machine);
        for (int i = 0; i < machines.size(); i++) {
            Machine cur = machines.get(i);
            if (cur != null && cur.number == stored.number) {
                machines.set(i, stored);
                sortMachines(machines);
                return machines;
            }
        }
        machines.add(stored);
        sortMachines(machines);
        return machines;
    }

    /** Remove a máquina do número (se existir). Devolve a lista. */
    public static List<Machine> deleteMachine(List<Machine> machines,
                                              int number) {
        if (machines == null) return machines;
        for (int i = machines.size() - 1; i >= 0; i--) {
            Machine cur = machines.get(i);
            if (cur != null && cur.number == number) {
                machines.remove(i);
            }
        }
        return machines;
    }

    /**
     * Busca por número, exercício ou grupo, sem acento nem
     * maiúsculas. Consulta vazia devolve todas (ordenadas).
     * Várias palavras: todas precisam casar em algum campo.
     */
    public static List<Machine> searchMachines(List<Machine> machines,
                                               String query) {
        List<Machine> out = new ArrayList<Machine>();
        if (machines == null) return out;
        String q = norm(query);
        String[] tokens = q.length() == 0
                ? new String[0] : q.split("\\s+");
        for (Machine m : machines) {
            if (m == null) continue;
            String hay = m.number + " " + norm(m.exercise)
                    + " " + norm(m.group);
            boolean ok = true;
            for (String token : tokens) {
                if (!hay.contains(token)) { ok = false; break; }
            }
            if (ok) out.add(m);
        }
        sortMachines(out);
        return out;
    }

    // ---------- CRUD de grupos ----------

    private static boolean containsGroup(List<String> groups,
                                         String name) {
        String n = norm(name);
        for (String g : groups) {
            if (g != null && norm(g).equals(n)) return true;
        }
        return false;
    }

    /** União: adiciona só se ainda não existe (mantém a grafia). */
    private static void upsertGroupKeep(List<String> groups,
                                        String name) {
        if (name == null || name.trim().length() == 0) return;
        String trimmed = name.trim();
        if (!containsGroup(groups, trimmed)) groups.add(trimmed);
    }

    /**
     * Adiciona o grupo se novo; se já existe com outra grafia
     * (maiúsculas/acentos), atualiza a grafia no lugar, sem
     * duplicar. Nome vazio é ignorado. Devolve a lista.
     */
    public static List<String> upsertGroup(List<String> groups,
                                           String name) {
        if (groups == null || name == null
                || name.trim().length() == 0) {
            return groups;
        }
        String trimmed = name.trim();
        String n = norm(trimmed);
        for (int i = 0; i < groups.size(); i++) {
            String cur = groups.get(i);
            if (cur != null && norm(cur).equals(n)) {
                groups.set(i, trimmed);
                return groups;
            }
        }
        groups.add(trimmed);
        return groups;
    }

    /** Remove o grupo (sem diferenciar maiúsculas/acentos). */
    public static List<String> deleteGroup(List<String> groups,
                                           String name) {
        if (groups == null || name == null) return groups;
        String n = norm(name);
        for (int i = groups.size() - 1; i >= 0; i--) {
            String cur = groups.get(i);
            if (cur != null && norm(cur).equals(n)) groups.remove(i);
        }
        return groups;
    }

    // ---------- estatísticas por grupo ----------

    /**
     * Séries e volume por grupo a partir das séries registradas
     * (entry.muscle) com date &gt;= fromIso (null/vazio = tudo).
     * Devolve LinkedHashMap na ordem de {@code groups}, com todos
     * os grupos presentes ([séries, volume], zero se sem séries).
     *
     * Casamento do muscle com o grupo: primeiro exato (sem acento/
     * maiúsculas); depois apelidos — "Braços" aceita Bíceps e
     * Tríceps, "Core" aceita Abdômen. Sem grupo correspondente,
     * cai em "Outro" se ele estiver na lista; senão a série é
     * ignorada nesta estatística.
     */
    public static LinkedHashMap<String, double[]> groupStats(
            List<ExportData.Entry> entries, List<String> groups,
            String fromIso) {
        LinkedHashMap<String, double[]> out =
                new LinkedHashMap<String, double[]>();
        List<String> names = new ArrayList<String>();
        if (groups != null) {
            for (String g : groups) {
                if (g == null || g.trim().length() == 0) continue;
                String name = g.trim();
                if (!containsGroup(names, name)) {
                    names.add(name);
                    out.put(name, new double[]{0, 0});
                }
            }
        }
        if (entries == null || names.isEmpty()) return out;
        String from = fromIso == null ? "" : fromIso.trim();
        for (ExportData.Entry e : entries) {
            if (e == null || e.date == null) continue;
            if (from.length() > 0 && e.date.compareTo(from) < 0) {
                continue;
            }
            String target = matchGroup(names, e.muscle);
            if (target == null) continue;
            double[] acc = out.get(target);
            acc[0] += 1;
            acc[1] += e.volume;
        }
        return out;
    }

    private static String matchGroup(List<String> groups,
                                     String muscle) {
        String m = norm(muscle);
        if (m.length() > 0) {
            for (String g : groups) {
                if (norm(g).equals(m)) return g;
            }
            if (m.equals("biceps") || m.equals("triceps")) {
                for (String g : groups) {
                    if (norm(g).equals("bracos")) return g;
                }
            }
            if (m.equals("abdomen") || m.startsWith("abdominal")) {
                for (String g : groups) {
                    if (norm(g).equals("core")) return g;
                }
            }
        }
        for (String g : groups) {
            if (norm(g).equals("outro")) return g;
        }
        return null;
    }

    // ---------- semente JSON ----------

    /**
     * Lê a semente {"groups":[...],"machines":[{...}]} com um
     * parser JSON mínimo: tolera espaços, ordem de campos,
     * campos desconhecidos e escapes básicos (\" \\ \/ \n \r \t
     * \b \f e escape unicode). Número pode vir como número ou texto.
     * Entrada inválida/vazia devolve Data vazio (nunca null).
     */
    public static Data parseSeedJson(String json) {
        Data data = new Data();
        if (json == null || json.trim().length() == 0) return data;
        Object root;
        try {
            JsonParser parser = new JsonParser(json);
            root = parser.parseValue();
            parser.skipWs();
            if (!parser.atEnd()) return data; // lixo depois do objeto
        } catch (RuntimeException e) {
            return data;
        }
        if (!(root instanceof java.util.Map)) return data;
        java.util.Map<?, ?> map = (java.util.Map<?, ?>) root;

        Object groups = map.get("groups");
        if (groups instanceof List) {
            for (Object g : (List<?>) groups) {
                if (g instanceof String) {
                    upsertGroupKeep(data.groups, (String) g);
                }
            }
        }
        Object machines = map.get("machines");
        if (machines instanceof List) {
            for (Object item : (List<?>) machines) {
                if (!(item instanceof java.util.Map)) continue;
                java.util.Map<?, ?> mm = (java.util.Map<?, ?>) item;
                Integer number = jsonInt(mm.get("number"));
                if (number == null) continue;
                upsertMachine(data.machines, new Machine(
                        number.intValue(),
                        jsonString(mm.get("exercise")),
                        jsonString(mm.get("group")),
                        jsonString(mm.get("notes")),
                        jsonString(mm.get("photo"))));
            }
        }
        Object exercises = map.get("exercises");
        if (exercises instanceof List) {
            for (Object item : (List<?>) exercises) {
                if (!(item instanceof java.util.Map)) continue;
                java.util.Map<?, ?> mm = (java.util.Map<?, ?>) item;
                Integer num = jsonInt(mm.get("machine"));
                String name = jsonString(mm.get("name"));
                if (name.length() == 0) continue;
                upsertExercise(data.exercises, new Exercise(
                        num == null ? 0 : num.intValue(), name,
                        jsonString(mm.get("group"))));
            }
        }
        sortMachines(data.machines);
        return data;
    }

    private static String jsonString(Object v) {
        return v instanceof String ? ((String) v).trim() : "";
    }

    private static Integer jsonInt(Object v) {
        if (v instanceof Number) {
            return Integer.valueOf(((Number) v).intValue());
        }
        if (v instanceof String) {
            try {
                return Integer.valueOf(
                        Integer.parseInt(((String) v).trim()));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /** Parser JSON recursivo mínimo (objeto/array/texto/número/bool/null). */
    private static final class JsonParser {
        private final String s;
        private int pos;

        JsonParser(String s) { this.s = s; }

        boolean atEnd() { return pos >= s.length(); }

        void skipWs() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        Object parseValue() {
            skipWs();
            if (atEnd()) throw new IllegalArgumentException("fim");
            char c = s.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') { expect("true"); return Boolean.TRUE; }
            if (c == 'f') { expect("false"); return Boolean.FALSE; }
            if (c == 'n') { expect("null"); return null; }
            return parseNumber();
        }

        private void expect(String literal) {
            if (!s.startsWith(literal, pos)) {
                throw new IllegalArgumentException(literal);
            }
            pos += literal.length();
        }

        private java.util.Map<String, Object> parseObject() {
            java.util.Map<String, Object> map =
                    new LinkedHashMap<String, Object>();
            pos++; // {
            skipWs();
            if (!atEnd() && s.charAt(pos) == '}') { pos++; return map; }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                if (atEnd() || s.charAt(pos) != ':') {
                    throw new IllegalArgumentException(":");
                }
                pos++;
                map.put(key, parseValue());
                skipWs();
                if (atEnd()) throw new IllegalArgumentException("}");
                char c = s.charAt(pos++);
                if (c == '}') return map;
                if (c != ',') throw new IllegalArgumentException(",");
            }
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<Object>();
            pos++; // [
            skipWs();
            if (!atEnd() && s.charAt(pos) == ']') { pos++; return list; }
            while (true) {
                list.add(parseValue());
                skipWs();
                if (atEnd()) throw new IllegalArgumentException("]");
                char c = s.charAt(pos++);
                if (c == ']') return list;
                if (c != ',') throw new IllegalArgumentException(",");
            }
        }

        private String parseString() {
            if (atEnd() || s.charAt(pos) != '"') {
                throw new IllegalArgumentException("aspas");
            }
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                if (pos >= s.length()) break;
                char e = s.charAt(pos++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > s.length()) {
                            throw new IllegalArgumentException("\\u");
                        }
                        sb.append((char) Integer.parseInt(
                                s.substring(pos, pos + 4), 16));
                        pos += 4;
                        break;
                    default:
                        sb.append(e);
                        break;
                }
            }
            throw new IllegalArgumentException("texto sem fechar");
        }

        private Double parseNumber() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+'
                        || c == '.' || c == 'e' || c == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            if (start == pos) {
                throw new IllegalArgumentException("número");
            }
            return Double.valueOf(s.substring(start, pos));
        }
    }
}
