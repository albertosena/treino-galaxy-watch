package com.alberto.treinocalc;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.view.MotionEvent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.TouchDelegate;
import android.view.ViewOutlineProvider;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;

/**
 * Treino — calculadora/registro de treino para Wear OS (Galaxy Watch).
 * UI programática, sem dependências. Textos em pt-BR.
 */
public class MainActivity extends Activity {

    // Tokens visuais v122/v124 (ver DESIGN.md): fundo preto puro
    // (conceito aprovado pelo Alberto), superfícies slate dessaturadas
    // com borda sutil; verde só para a ação principal e informação
    // positiva. Nada de azul saturado ocupando a tela.
    private static final int BG = Color.parseColor("#000000");
    private static final int CARD = Color.parseColor("#141A22");
    private static final int CARD2 = Color.parseColor("#1D2530");
    private static final int BORDER = Color.parseColor("#2B3542");
    // Acento padrão: verde vivo limpo #22C55E (v127; o esmeralda
    // profundo da v126 não agradou, e o neon #2EE66B era chapado).
    private static final int DEFAULT_ACCENT = Color.parseColor("#22C55E");
    private static final int OLD_ACCENT = Color.parseColor("#2EE66B");
    private int ACCENT = DEFAULT_ACCENT; // tema (v15)
    private float fontScale = 1f; // acessibilidade (v15)
    private static final int ACCENT_DARK = Color.parseColor("#12351F");
    private static final int TEXT = Color.parseColor("#F4F7FA");
    private static final int MUTED = Color.parseColor("#98A6B8");
    private static final int DANGER = Color.parseColor("#FF6B6B");

    private static final int FIELD_MACHINE = 0;
    private static final int FIELD_WEIGHT = 1;
    private static final int FIELD_REPS = 2;

    private SharedPreferences prefs;
    private int machine;
    private double weight;
    private int reps;
    // Meta de séries do exercício (v129, pílula SÉRIES da home):
    // o play conduz série por série até completar a meta.
    private int targetSets = 4;
    private SeriesTarget seriesRun;
    private String exercise = "";
    // Cadastro de máquinas/grupos (v134): mora serializado na pref
    // "registry" (Registry.serialize), viaja no backup completo e
    // é mesclado ao sincronizar. volatile porque a mescla chega
    // pela thread do Bluetooth e a UI lê na thread principal.
    private volatile Registry.Data registry = new Registry.Data();
    // Teclado em anel aberto (v131): coroa ajusta o valor digitado.
    private RingKeypad.Buffer activeRingBuffer;
    private RingKeypadView activeRingView;
    private double activeRingCurrent;
    private double activeRingStep = 1;
    private TextView exerciseValue;
    private ArcTextView machineArcView;
    private TextView setsValue;

    private String lastRecordMsg = "";

    // Descanso apenas entre séries (v130): a série inteira é feita
    // sem toques por repetição; o check salva e inicia o descanso.
    private int restSeconds;
    private SetRest setSession;
    private final Handler setHandler = new Handler(Looper.getMainLooper());
    private final Runnable setTick = new Runnable() {
        public void run() { onSetTick(); }
    };
    private double runVolume;
    // Contexto anterior ao último save, para desfazer a série salva.
    private boolean hasUndoSet;
    private int undoTodaySize;
    private int undoMachine;
    private String undoExercise = "";
    private double undoWeight;
    private int undoReps;
    private double undoRpe;
    private String undoTechnique = "";
    private double undoRunVolume;

    // v6-v15
    private double rpe = 0;
    private String technique = "";
    // Pílula da última vez (v132): peso · séries · reps, sem
    // linha de sugestão ("tente...") — pedido do Alberto.
    private TextView lastPillView;
    private boolean lastFound;
    private double lastWeight;
    private int lastSets;
    private int lastReps;
    private OptionPill muscleView;
    // Nome grande do exercício na tela de Opções (v149, mock
    // aprovado; antes bloco abaixo da dobra da home): toque
    // troca o exercício.
    private TextView optionsExerciseView;
    private SensorManager sensorManager;
    private Sensor hrSensor;
    private boolean hrActive = false;
    private int hrCurrent = 0;
    // Acumulado da condução inteira (v132): não zera a cada série,
    // para FC média/máxima e calorias do resumo. O delta desde a
    // última série salva entra naquela série (hrSavedSum/Samples).
    private long hrSum = 0;
    private int hrSamples = 0;
    private long hrSavedSum = 0;
    private int hrSavedSamples = 0;
    private int hrMaxSeen = 0;        // máxima da série atual
    private int sessionHrMaxSeen = 0; // máxima da condução
    private boolean hrSessionActive = false; // FC automática (v132)
    private boolean hrUnavailable = false;
    private long sessionStartMs = 0;
    private boolean sessionFinished = false;
    private int sessionHrAvg = 0;
    private int sessionHrMax = 0;
    private double sessionKcal = 0;
    private long sessionDurationSec = 0;
    private TextView hrLiveView;
    private final SensorEventListener hrListener = new SensorEventListener() {
        public void onSensorChanged(SensorEvent event) {
            if (event.values == null || event.values.length == 0) return;
            int bpm = Math.round(event.values[0]);
            if (bpm <= 0) return;
            hrCurrent = bpm;
            hrSum += bpm;
            hrSamples++;
            if (bpm > hrMaxSeen) hrMaxSeen = bpm;
            if (bpm > sessionHrMaxSeen) sessionHrMaxSeen = bpm;
            updateHrLiveView();
        }
        public void onAccuracyChanged(Sensor sensor, int accuracy) { }
    };

    private TextView weightValue;
    private TextView repsValue;
    private TextView calcText;

    // Sincronização apenas por Bluetooth (v128): sem servidor de rede.
    // Bluetooth sync (v21-30; robustez v121)
    private volatile boolean btRunning;
    // Geração do servidor Bluetooth: cada start/stop incrementa. Threads
    // de gerações antigas (accept() que acorda tarde ao fechar o socket)
    // NÃO podem desligar o servidor novo — era uma corrida real: abrir a
    // tela de sincronização de novo fechava o servidor velho, o novo
    // subia, e o finally da thread velha fazia btRunning=false, derrubando
    // a conexão do celular ("read failed... read ret: -1" no celular).
    private volatile int btGeneration;
    private BluetoothServerSocket btServerSecure;
    private BluetoothServerSocket btServerInsecure;
    private volatile BluetoothSocket btSocket;
    private final Object btClientLock = new Object();
    private TextView btStatus;
    private String currentScreen = "main";

    // Navegação v123: pilha de telas anteriores + Views em cache.
    // Voltar (arrastar para o lado, botão Voltar, gesto do sistema)
    // desempilha UMA tela e reusa a View guardada: sem reconstruir,
    // sem perder a rolagem. Mudança pequena atualiza só o texto afetado.
    private final NavStack nav = new NavStack();
    private final java.util.List<View> backViews =
            new java.util.ArrayList<View>();
    private View currentRoot;
    private int mainBuiltAccent;
    private float mainBuiltFontScale;
    private OptionPill rpeButton;
    private OptionPill techniqueButton;
    // Direção da animação de entrada da próxima tela (v149:
    // Opções entra de baixo, Menu da esquerda, resto da direita).
    private int presentAnimDir = 1;
    private final java.util.List<Button> restChipButtons =
            new java.util.ArrayList<Button>();
    private final java.util.List<Integer> restChipValues =
            new java.util.ArrayList<Integer>();
    // Sessão de séries em tela única: fazer/descansar alternam no lugar.
    private View setReadyPanel;
    private View setRestPanel;
    private ArcTextView setArcView;
    private TextView setExerciseView;
    private TextView setTargetView;
    private TextView setRepsValue;
    private RingCountdownView restRingView;
    private EdgeRingView edgeRingView;
    private TextView restNextView;
    private Button setUndoButton;
    private Button setEndButton;
    private boolean replaceCurrentOnNextPresent;

    /**
     * true só no Treino Preview (celular, ver build-preview.sh):
     * mesma UI/fluxo do relógio dentro de um círculo simulado, dados
     * separados. Sensor de FC e servidor Bluetooth não
     * fazem sentido no preview e são desativados com aviso.
     */
    protected boolean isPreview() { return false; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("treino", MODE_PRIVATE);
        machine = prefs.getInt("last_machine", 1);
        weight = Double.parseDouble(prefs.getString("last_weight", "20"));
        reps = prefs.getInt("last_reps", 10);
        targetSets = SeriesTarget.clampSets(prefs.getInt("target_sets", 4));
        exercise = prefs.getString("ex_machine_" + machine,
                prefs.getString("last_exercise", ""));
        restSeconds = SetRest.normalizeRestSeconds(prefs.getInt(
                "set_rest_seconds", prefs.getInt("rep_rest_seconds", 60)));
        ACCENT = prefs.getInt("theme_accent", DEFAULT_ACCENT);
        if (ACCENT == OLD_ACCENT) ACCENT = DEFAULT_ACCENT; // migração v126
        fontScale = prefs.getBoolean("font_big", false) ? 1.18f : 1f;
        rpe = Double.parseDouble(prefs.getString("last_rpe", "0"));
        technique = prefs.getString("last_technique", "");
        loadRegistry();
        // Lembrete já ligado em versão anterior continua agendado
        // (v148: a tela que o configurava saiu do relógio; a pref
        // reminder_on é preservada, nunca apagada).
        scheduleReminder();
        // Pedido do Alberto (v130): tela sempre ligada dentro do app.
        // Isso aumenta o consumo de bateria enquanto o app estiver aberto.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        showMain();
        if (getIntent() != null && getIntent().getBooleanExtra("quick", false)) {
            Toast.makeText(this, "Registro rápido: confira e toque no play",
                    Toast.LENGTH_LONG).show();
        }
    }

    // ---------- cadastro de máquinas/grupos (v134) ----------

    private void loadRegistry() {
        if (prefs.contains("registry")) {
            registry = Registry.parse(prefs.getString("registry", ""));
        } else {
            registry = new Registry.Data(
                    new ArrayList<Registry.Machine>(),
                    Registry.defaultGroups());
        }
        // Semente Pratique (v135) embutida: mescla sem sobrescrever
        // cadastro do usuário; vale também p/ instalação existente.
        try {
            java.io.InputStream in =
                    getAssets().open("seed-maquinas.json");
            java.io.ByteArrayOutputStream bos =
                    new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            Registry.Data seed = Registry.parseSeedJson(
                    new String(bos.toByteArray(), "UTF-8"));
            if (seed != null) {
                registry = Registry.mergeSeed(registry, seed);
            }
        } catch (Exception ignored) { }
        if (registry.exercises == null) {
            registry.exercises = new ArrayList<Registry.Exercise>();
        }
        saveRegistry();
    }

    private void saveRegistry() {
        Registry.Data data = registry;
        prefs.edit().putString("registry", Registry.serialize(data)).apply();
    }

    /** Máquina cadastrada com o número atual, ou null. */
    private Registry.Machine registeredMachine() {
        Registry.Data data = registry;
        return data == null ? null
                : Registry.findMachine(data.machines, machine);
    }

    /**
     * Nome da MÁQUINA p/ a home (v150, pedido do Alberto: na
     * home só o nome da máquina, não o do exercício — o
     * exercício continua em Opções e na sessão). Vem do
     * cadastro (Registry.Machine.exercise é o nome do
     * aparelho, ex.: "Banco Romano"); sem cadastro, cai p/
     * "Máquina N".
     */
    private String machineDisplayName() {
        Registry.Machine registered = registeredMachine();
        if (registered != null && registered.exercise != null
                && registered.exercise.trim().length() > 0) {
            return registered.exercise.trim();
        }
        return "Máquina " + machine;
    }

    // ---------- helpers de UI ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        return roundedBorder(color, color, radiusDp);
    }

    private GradientDrawable roundedBorder(int color, int strokeColor,
                                           int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(Math.max(1, dp(1)), strokeColor);
        return d;
    }

    private TextView text(String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp * fontScale);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String s, int bg, int fg, float sizeSp) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(sizeSp * fontScale);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        // Superfícies neutras ganham borda sutil; a ação principal
        // (bg == ACCENT) usa o degradê verde vivo v127.
        if (bg == ACCENT) {
            b.setBackground(primaryGradient(24));
            b.setElevation(dp(3));
        } else {
            b.setBackground(roundedBorder(bg,
                    (bg == CARD || bg == CARD2) ? BORDER : bg, 24));
        }
        b.setMinHeight(dp(48));
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        return b;
    }

    /** Mistura duas cores (t=0 -> a, t=1 -> b), para o degradê. */
    private static int blend(int a, int b, float t) {
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = Math.round(Color.green(a)
                + (Color.green(b) - Color.green(a)) * t);
        int bl = Math.round(Color.blue(a)
                + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    /**
     * Degradê da ação principal (v127, conceito aprovado): verde
     * vivo e limpo no tema padrão — topo #34D95F, centro #22C55E,
     * base #16A34A, contorno #15803D. Substitui o esmeralda profundo
     * da v126 (base #047857), que o Alberto não aprovou no aparelho,
     * sem voltar ao verde-limão neon chapado. Nos outros temas
     * (azul/laranja/roxo), os tons são derivados do acento escolhido.
     */
    private GradientDrawable primaryGradient(int radiusDp) {
        int[] colors;
        int stroke;
        if (ACCENT == DEFAULT_ACCENT) {
            colors = new int[]{Color.parseColor("#34D95F"),
                    Color.parseColor("#22C55E"),
                    Color.parseColor("#16A34A")};
            stroke = Color.parseColor("#15803D");
        } else {
            colors = new int[]{blend(ACCENT, Color.WHITE, 0.18f),
                    ACCENT,
                    blend(ACCENT, Color.BLACK, 0.22f)};
            stroke = blend(ACCENT, Color.BLACK, 0.30f);
        }
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, colors);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    /**
     * Botão de iniciar da home (v127, conceito aprovado): círculo
     * pequeno de 52 dp, só o ícone de play branco — sem texto.
     * Verde vivo limpo com degradê sutil (#3DDC68 -> #22C55E ->
     * #16A34A no tema padrão) e anel claro fino, desenhado em
     * Canvas. A área de toque é ampliada pelo TouchDelegate da
     * linha que o contém (ver showMain), sem aumentar o visual.
     */
    private static class PlayButtonView extends View {
        private final int accent;
        private final boolean defaultTheme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PlayButtonView(Context ctx, int accent, boolean defaultTheme) {
            super(ctx);
            this.accent = accent;
            this.defaultTheme = defaultTheme;
            setClickable(true);
            setFocusable(true);
            setContentDescription("Iniciar série");
            setElevation(6f * ctx.getResources()
                    .getDisplayMetrics().density);
            // Sombra circular (não retangular) via outline oval.
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int inset = Math.round(1f * view.getResources()
                            .getDisplayMetrics().density);
                    outline.setOval(inset, inset,
                            view.getWidth() - inset,
                            view.getHeight() - inset);
                }
            });
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate(); // estado pressionado redesenha na hora
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float density = getResources().getDisplayMetrics().density;
            float r = d / 2f - 1f * density;
            if (isPressed()) {
                canvas.save();
                canvas.scale(0.94f, 0.94f, cx, cy);
            }
            int top = defaultTheme ? Color.parseColor("#3DDC68")
                    : blend(accent, Color.WHITE, 0.22f);
            int mid = defaultTheme ? Color.parseColor("#22C55E") : accent;
            int bottom = defaultTheme ? Color.parseColor("#16A34A")
                    : blend(accent, Color.BLACK, 0.22f);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(cx, cy - r, cx, cy + r,
                    new int[]{top, mid, bottom},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, paint);
            paint.setShader(null);
            if (isPressed()) {
                paint.setColor(Color.argb(36, 0, 0, 0));
                canvas.drawCircle(cx, cy, r, paint);
            }
            // Anel claro fino acompanhando a borda do círculo.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * density);
            paint.setColor(defaultTheme
                    ? Color.argb(200, 134, 239, 172)
                    : blend(accent, Color.WHITE, 0.45f));
            canvas.drawCircle(cx, cy, r - 0.75f * density, paint);
            // Play branco centralizado (deslocamento ótico p/ direita),
            // cantos arredondados pelo traço com junção redonda.
            float tw = d * 0.34f, th = d * 0.38f;
            float left = cx - tw * 0.42f;
            Path tri = new Path();
            tri.moveTo(left, cy - th / 2f);
            tri.lineTo(left + tw, cy);
            tri.lineTo(left, cy + th / 2f);
            tri.close();
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeWidth(3f * density);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(Color.WHITE);
            canvas.drawPath(tri, paint);
            if (isPressed()) canvas.restore();
        }
    }

    /**
     * "MÁQUINA N" curvado acompanhando o topo do círculo (v129,
     * conceito aprovado): texto desenhado sobre um arco concêntrico
     * à tela redonda (Canvas.drawTextOnPath), pequeno e apagado.
     * A View tem a largura da tela (240 dp no relógio/preview) para o
     * arco nascer centrado no círculo; só o texto é desenhado.
     */
    private static class ArcTextView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String label = "";
        private float screenTopDp = 6f;

        ArcTextView(Context ctx, int color, float sizeSp) {
            super(ctx);
            float density = ctx.getResources().getDisplayMetrics().density;
            float scaled = ctx.getResources().getDisplayMetrics().scaledDensity;
            paint.setColor(color);
            paint.setTextSize(sizeSp * scaled);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setLetterSpacing(0.18f);
            paint.setTextAlign(Paint.Align.CENTER);
            setClickable(true);
            setFocusable(true);
            // respiro mínimo para a sombra/anel não cortar o desenho
            setPadding(0, Math.round(1f * density), 0, 0);
        }

        void setScreenTopDp(float value) { screenTopDp = value; }

        void setLabel(String value) {
            setLabel(value, value.toLowerCase(Locale.US)
                    + ", toque para digitar o número da máquina");
        }

        void setLabel(String value, String description) {
            if (!value.equals(label)) {
                label = value;
                setContentDescription(description);
                invalidate();
            } else {
                setContentDescription(description);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            // Círculo da tela: 240 dp de diâmetro, centro no meio da
            // largura e 120 dp abaixo do topo da tela. screenTopDp é
            // a distância desta View até o topo do círculo.
            float cx = getWidth() / 2f;
            float cy = (120f - screenTopDp) * density;
            float radius = 104f * density;
            Path arc = new Path();
            arc.addArc(cx - radius, cy - radius, cx + radius, cy + radius,
                    -160f, 140f);
            // hOffset 0 com Align.CENTER centraliza no meio do caminho.
            canvas.drawTextOnPath(label, arc, 0f, 0f, paint);
        }
    }

    /**
     * Ícone redondo desenhado em Canvas (v130): menu, check, Bluetooth
     * e ações principais sem depender de fontes/emoji. O círculo segue
     * a linguagem da home; primary usa o degradê verde aprovado.
     */
    private static class RoundIconView extends View {
        static final int CHECK = 1;
        static final int BLUETOOTH = 2;
        static final int HISTORY = 3;
        static final int CHART = 4;
        static final int GEAR = 5;
        static final int SYNC = 6;
        static final int CLOSE = 7;
        static final int UNDO = 8;

        private final int type;
        private final boolean primary;
        private final int accent;
        // v149 (mock do Menu): círculo só com contorno, fundo
        // quase preto; primary tinge contorno e ícone de verde
        // (Sincronizar), os outros ficam brancos.
        private boolean outlineOnly;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        RoundIconView(Context ctx, int type, boolean primary, int accent,
                      String description) {
            super(ctx);
            this.type = type;
            this.primary = primary;
            this.accent = accent;
            setClickable(true);
            setFocusable(true);
            setContentDescription(description);
            setElevation(3f * ctx.getResources().getDisplayMetrics().density);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int inset = Math.round(1f * view.getResources()
                            .getDisplayMetrics().density);
                    outline.setOval(inset, inset,
                            view.getWidth() - inset,
                            view.getHeight() - inset);
                }
            });
        }

        void setOutlineOnly(boolean value) {
            outlineOnly = value;
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float d = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = d / 2f - density;
            if (isPressed()) {
                canvas.save();
                canvas.scale(0.94f, 0.94f, cx, cy);
            }
            paint.setStyle(Paint.Style.FILL);
            if (outlineOnly) {
                paint.setShader(null);
                paint.setColor(Color.parseColor("#05080C"));
            } else if (primary) {
                int top = accent == DEFAULT_ACCENT
                        ? Color.parseColor("#3DDC68")
                        : blend(accent, Color.WHITE, 0.22f);
                int bottom = accent == DEFAULT_ACCENT
                        ? Color.parseColor("#16A34A")
                        : blend(accent, Color.BLACK, 0.22f);
                paint.setShader(new LinearGradient(cx, cy - r, cx, cy + r,
                        new int[]{top, accent, bottom},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            } else {
                paint.setShader(null);
                paint.setColor(CARD2);
            }
            canvas.drawCircle(cx, cy, r, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * density);
            paint.setColor(outlineOnly
                    ? (primary ? accent : BORDER)
                    : primary
                            ? Color.argb(190, 134, 239, 172) : BORDER);
            canvas.drawCircle(cx, cy, r - 0.7f * density, paint);

            paint.setColor(outlineOnly && primary ? accent : Color.WHITE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(2f * density, d * 0.055f));
            float u = d / 100f;
            Path path = new Path();
            if (type == CHECK) {
                path.moveTo(cx - 20 * u, cy + 1 * u);
                path.lineTo(cx - 6 * u, cy + 15 * u);
                path.lineTo(cx + 22 * u, cy - 16 * u);
                canvas.drawPath(path, paint);
            } else if (type == BLUETOOTH) {
                path.moveTo(cx - 8 * u, cy - 22 * u);
                path.lineTo(cx + 14 * u, cy - 8 * u);
                path.lineTo(cx - 8 * u, cy + 5 * u);
                path.lineTo(cx - 8 * u, cy - 22 * u);
                path.moveTo(cx - 8 * u, cy + 22 * u);
                path.lineTo(cx + 14 * u, cy + 8 * u);
                path.lineTo(cx - 8 * u, cy - 5 * u);
                path.lineTo(cx - 8 * u, cy + 22 * u);
                canvas.drawPath(path, paint);
            } else if (type == HISTORY) {
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(cx - 20 * u, cy - 20 * u,
                        cx + 20 * u, cy + 20 * u, -35f, 300f, false, paint);
                path.moveTo(cx + 20 * u, cy - 18 * u);
                path.lineTo(cx + 10 * u, cy - 18 * u);
                path.lineTo(cx + 17 * u, cy - 8 * u);
                path.moveTo(cx, cy - 11 * u);
                path.lineTo(cx, cy + 1 * u);
                path.lineTo(cx + 10 * u, cy + 7 * u);
                canvas.drawPath(path, paint);
            } else if (type == CHART) {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(cx - 20 * u, cy - 2 * u,
                        cx - 10 * u, cy + 18 * u, 3 * u, 3 * u, paint);
                canvas.drawRoundRect(cx - 5 * u, cy - 18 * u,
                        cx + 5 * u, cy + 18 * u, 3 * u, 3 * u, paint);
                canvas.drawRoundRect(cx + 10 * u, cy - 9 * u,
                        cx + 20 * u, cy + 18 * u, 3 * u, 3 * u, paint);
            } else if (type == GEAR) {
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    canvas.drawLine(
                            cx + (float) Math.cos(a) * 13 * u,
                            cy + (float) Math.sin(a) * 13 * u,
                            cx + (float) Math.cos(a) * 21 * u,
                            cy + (float) Math.sin(a) * 21 * u, paint);
                }
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy, 12 * u, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, 4 * u, paint);
            } else if (type == SYNC) {
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(cx - 19 * u, cy - 19 * u,
                        cx + 19 * u, cy + 19 * u, -55f, 230f, false, paint);
                canvas.drawArc(cx - 19 * u, cy - 19 * u,
                        cx + 19 * u, cy + 19 * u, 125f, 230f, false, paint);
                path.moveTo(cx + 18 * u, cy - 18 * u);
                path.lineTo(cx + 7 * u, cy - 17 * u);
                path.lineTo(cx + 15 * u, cy - 7 * u);
                path.moveTo(cx - 18 * u, cy + 18 * u);
                path.lineTo(cx - 7 * u, cy + 17 * u);
                path.lineTo(cx - 15 * u, cy + 7 * u);
                canvas.drawPath(path, paint);
            } else if (type == CLOSE) {
                canvas.drawLine(cx - 14 * u, cy - 14 * u,
                        cx + 14 * u, cy + 14 * u, paint);
                canvas.drawLine(cx + 14 * u, cy - 14 * u,
                        cx - 14 * u, cy + 14 * u, paint);
            } else if (type == UNDO) {
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(cx - 18 * u, cy - 16 * u,
                        cx + 18 * u, cy + 20 * u, 35f, 285f, false, paint);
                path.moveTo(cx - 18 * u, cy - 14 * u);
                path.lineTo(cx - 7 * u, cy - 14 * u);
                path.lineTo(cx - 14 * u, cy - 4 * u);
                canvas.drawPath(path, paint);
            }
            if (isPressed()) canvas.restore();
        }
    }

    /**
     * Arco verde fino sob o título em arco (v149, mock de
     * Opções/Menu): curva concêntrica à tela, verde no meio e
     * desbotando nas pontas, como no mock aprovado.
     */
    private static class GreenArcView extends View {
        private final int accent;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        GreenArcView(Context ctx, int accent) {
            super(ctx);
            this.accent = accent;
            setClickable(false);
            setFocusable(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float w = getWidth();
            float h = getHeight();
            float arcW = Math.min(w, 150f * density);
            float left = (w - arcW) / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f * density);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setShader(new LinearGradient(left, 0, left + arcW, 0,
                    new int[]{Color.TRANSPARENT, accent,
                            Color.TRANSPARENT},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            Path path = new Path();
            path.moveTo(left, h - density);
            path.quadTo(w / 2f, -h * 0.9f, left + arcW, h - density);
            canvas.drawPath(path, paint);
            paint.setShader(null);
        }
    }

    /**
     * Divisor fino com centro verde (v149, mock de Opções):
     * linha cinza curta sob o nome do exercício, com o trecho
     * do meio em verde.
     */
    private static class DividerView extends View {
        private final int accent;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DividerView(Context ctx, int accent) {
            super(ctx);
            this.accent = accent;
            setClickable(false);
            setFocusable(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float w = getWidth();
            float cy = getHeight() / 2f;
            float lineW = Math.min(w, 170f * density);
            float left = (w - lineW) / 2f;
            paint.setStrokeWidth(1f * density);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(BORDER);
            canvas.drawLine(left, cy, left + lineW, cy, paint);
            paint.setColor(accent);
            float centerW = 44f * density;
            canvas.drawLine(w / 2f - centerW / 2f, cy,
                    w / 2f + centerW / 2f, cy, paint);
        }
    }

    /** Ícone pequeno das pílulas de Opções (v149, mock). */
    private static class PillIconView extends View {
        static final int GAUGE = 1;
        static final int CHECK = 2;
        static final int PERSON = 3;

        private final int type;
        private int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PillIconView(Context ctx, int type, int color) {
            super(ctx);
            this.type = type;
            this.color = color;
            setClickable(false);
            setFocusable(false);
        }

        void setIconColor(int value) {
            color = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float d = Math.min(getWidth(), getHeight());
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float u = d / 100f;
            paint.setColor(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(1.6f * density, d * 0.09f));
            Path path = new Path();
            if (type == GAUGE) {
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(cx - 34 * u, cy - 30 * u,
                        cx + 34 * u, cy + 38 * u, 180f, 180f,
                        false, paint);
                canvas.drawLine(cx, cy + 4 * u, cx + 20 * u,
                        cy - 16 * u, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy + 4 * u, 6 * u, paint);
            } else if (type == CHECK) {
                paint.setStyle(Paint.Style.STROKE);
                path.moveTo(cx - 30 * u, cy + 2 * u);
                path.lineTo(cx - 9 * u, cy + 24 * u);
                path.lineTo(cx + 32 * u, cy - 24 * u);
                canvas.drawPath(path, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy - 22 * u, 15 * u, paint);
                path.moveTo(cx - 30 * u, cy + 38 * u);
                path.quadTo(cx, cy - 2 * u, cx + 30 * u, cy + 38 * u);
                canvas.drawPath(path, paint);
                canvas.drawLine(cx, cy + 14 * u, cx, cy + 38 * u, paint);
            }
        }
    }

    /**
     * Pílula de Opções (v149, mock): só contorno sobre fundo
     * quase preto, ícone pequeno + texto, como RPE/Normal/Core
     * do mock. accentBorder tinge contorno e ícone de verde;
     * tinted dá o fundo verde-escuro da pílula do grupo.
     */
    private static class OptionPill extends LinearLayout {
        private final int accent;
        private final boolean tinted;
        private final PillIconView icon;
        private final TextView label;
        private boolean accentBorder;

        OptionPill(Context ctx, int iconType, String text, int accent,
                   boolean accentBorder, boolean tinted,
                   float fontScale) {
            super(ctx);
            this.accent = accent;
            this.tinted = tinted;
            this.accentBorder = accentBorder;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            setClickable(true);
            setFocusable(true);
            float density = ctx.getResources().getDisplayMetrics().density;
            icon = new PillIconView(ctx, iconType,
                    accentBorder ? accent : TEXT);
            addView(icon, new LinearLayout.LayoutParams(
                    Math.round(18 * density), Math.round(18 * density)));
            label = new TextView(ctx);
            label.setText(text);
            label.setTextColor(TEXT);
            label.setTextSize(14f * fontScale);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setIncludeFontPadding(false);
            LinearLayout.LayoutParams labelLp =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);
            labelLp.leftMargin = Math.round(6 * density);
            addView(label, labelLp);
            applyStyle();
        }

        private void applyStyle() {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(18f
                    * getResources().getDisplayMetrics().density);
            bg.setColor(tinted
                    ? Color.parseColor("#0A1F12")
                    : Color.parseColor("#05080C"));
            bg.setStroke(Math.max(1, Math.round(1.2f
                    * getResources().getDisplayMetrics().density)),
                    accentBorder ? accent : BORDER);
            setBackground(bg);
            icon.setIconColor(accentBorder ? accent : TEXT);
        }

        void setLabel(String value) {
            CharSequence cur = label.getText();
            if (cur == null || !value.contentEquals(cur)) {
                label.setText(value);
            }
            setContentDescription(value);
        }

        void setAccentBorder(boolean value) {
            if (accentBorder != value) {
                accentBorder = value;
                applyStyle();
            }
        }
    }

    /**
     * Centro do descanso (v133): só "DESCANSO" + segundos gigantes.
     * O anel de progresso mora na extremidade da tela
     * (EdgeRingView), não mais no meio.
     */
    private static class RingCountdownView extends View {
        private final int accent;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float fraction = 1f;
        private int seconds;

        RingCountdownView(Context ctx, int accent) {
            super(ctx);
            this.accent = accent;
            setContentDescription("Descanso entre séries");
        }

        void setProgress(float fraction, int seconds) {
            this.fraction = Math.max(0f, Math.min(1f, fraction));
            this.seconds = Math.max(0, seconds);
            setContentDescription("Descanso, " + this.seconds
                    + " segundos, toque para pular");
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float scaled = getResources().getDisplayMetrics().scaledDensity;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setColor(MUTED);
            paint.setTextSize(11f * scaled);
            paint.setLetterSpacing(0.14f);
            canvas.drawText("DESCANSO", cx, cy - 31f * density, paint);
            paint.setLetterSpacing(0f);
            paint.setColor(TEXT);
            paint.setTextSize((seconds >= 100 ? 48f : 62f) * scaled);
            Paint.FontMetrics fm = paint.getFontMetrics();
            float baseline = cy + 8f * density
                    - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(String.valueOf(seconds), cx, baseline, paint);
        }
    }


    /**
     * Anel de descanso na extremidade da tela (v133, pedido do
     * Alberto): progresso verde abraçando o perímetro dos 240 dp
     * (raio 114 dp, traço 5 dp, borda externa a 116,5 dp do
     * centro — inteiro visível, ver HomeLayout). Overlay fixo
     * sobre a sessão: não rola junto e não recebe toque.
     */
    private static class EdgeRingView extends View {
        private final int accent;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float fraction = 1f;

        EdgeRingView(Context ctx, int accent) {
            super(ctx);
            this.accent = accent;
            setClickable(false);
            setFocusable(false);
            setVisibility(View.GONE);
        }

        void setProgress(float fraction) {
            this.fraction = Math.max(0f, Math.min(1f, fraction));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = HomeLayout.EDGE_RING_RADIUS_DP * density;
            float stroke = HomeLayout.EDGE_RING_STROKE_DP * density;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(stroke);
            paint.setColor(CARD2);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setColor(accent);
            canvas.drawArc(cx - r, cy - r, cx + r, cy + r,
                    -90f, 360f * fraction, false, paint);
        }
    }

    /**
     * Teclado numérico em anel (v131, conceito aprovado): dígitos num
     * círculo ao redor do valor, seguindo a curva da tela de 240 dp.
     * Geometria e buffer puros em RingKeypad (testados na JVM); esta
     * View só desenha (Canvas) e traduz toque em tecla. Confirmar é o
     * check verde no centro, embaixo do valor gigante. Segurar o ⌫
     * limpa tudo; arrastar para voltar cancela (SwipeBackLayout).
     */
    private static class RingKeypadView extends View {
        interface Listener {
            void onKey(char key);
            void onConfirm();
            void onClearAll();
        }

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final char[] keys;
        private final int accent;
        private final float fontScale;
        private Listener listener;
        private String label = "";
        private String value = "";
        private boolean valueIsCurrent = true;
        private int pressedIndex = -2; // -1 = confirmar
        private final Handler longPressHandler =
                new Handler(Looper.getMainLooper());
        private boolean longPressFired;

        RingKeypadView(Context ctx, boolean decimal, int accent,
                       float fontScale) {
            super(ctx);
            this.keys = RingKeypad.keys(decimal);
            this.accent = accent;
            this.fontScale = fontScale;
            setClickable(true);
            setFocusable(true);
            setBackgroundColor(BG);
        }

        void setListener(Listener listener) { this.listener = listener; }

        void setLabel(String label) {
            this.label = label == null ? "" : label;
            updateDescription();
            invalidate();
        }

        void setValue(String value, boolean isCurrent) {
            this.value = value == null ? "" : value;
            this.valueIsCurrent = isCurrent;
            updateDescription();
            invalidate();
        }

        private void updateDescription() {
            setContentDescription("Teclado circular, " + label + ", valor "
                    + value + ". Toque nos números ao redor e no check "
                    + "verde para confirmar. Arraste para a esquerda "
                    + "para voltar e "
                    + "cancelar.");
        }

        /** Escala dp-do-conceito (240) -> px reais da View. */
        private float scale() {
            return Math.min(getWidth(), getHeight())
                    / RingKeypad.SCREEN_DIAMETER_DP;
        }

        private float centerX() { return getWidth() / 2f; }
        private float centerY() { return getHeight() / 2f; }

        private float keyX(int i) {
            return centerX() + (RingKeypad.keyCenterX(i)
                    - RingKeypad.CENTER_DP) * scale();
        }

        private float keyY(int i) {
            return centerY() + (RingKeypad.keyCenterY(i)
                    - RingKeypad.CENTER_DP) * scale();
        }

        private float confirmY() { return centerY() + 40f * scale(); }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float sc = scale();
            float cx = centerX(), cy = centerY();
            float density = getResources().getDisplayMetrics().density;
            float scaled = getResources().getDisplayMetrics().scaledDensity;

            // Anel-guia verde sutil ligando as teclas.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f * density);
            paint.setColor(Color.argb(90, Color.red(accent),
                    Color.green(accent), Color.blue(accent)));
            canvas.drawCircle(cx, cy, RingKeypad.RING_RADIUS_DP * sc, paint);

            // Teclas circulares slate com dígito branco.
            float keyR = RingKeypad.KEY_DIAMETER_DP / 2f * sc;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            for (int i = 0; i < keys.length; i++) {
                float x = keyX(i), y = keyY(i);
                boolean pressed = pressedIndex == i;
                float r = pressed ? keyR * 0.92f : keyR;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(pressed ? CARD2 : CARD);
                canvas.drawCircle(x, y, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f * density);
                paint.setColor(pressed ? accent : BORDER);
                canvas.drawCircle(x, y, r - 0.6f * density, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TEXT);
                paint.setTextSize(17f * scaled * fontScale);
                Paint.FontMetrics fm = paint.getFontMetrics();
                float baseline = y - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(String.valueOf(keys[i]), x, baseline, paint);
            }

            // Centro: rótulo pequeno, valor gigante, confirmar verde.
            paint.setColor(MUTED);
            paint.setTextSize(10f * scaled * fontScale);
            paint.setLetterSpacing(0.16f);
            canvas.drawText(label.toUpperCase(Locale.US),
                    cx, cy - 46f * sc, paint);
            paint.setLetterSpacing(0f);
            paint.setColor(valueIsCurrent ? MUTED : TEXT);
            paint.setTextSize(RingKeypad.centerValueSizeSp(value)
                    * scaled * fontScale);
            Paint.FontMetrics vfm = paint.getFontMetrics();
            float vBaseline = cy - 12f * sc
                    - (vfm.ascent + vfm.descent) / 2f;
            canvas.drawText(value, cx, vBaseline, paint);

            float confirmR = RingKeypad.CONFIRM_DIAMETER_DP / 2f * sc;
            float cyy = confirmY();
            boolean confirmPressed = pressedIndex == -1;
            if (confirmPressed) {
                canvas.save();
                canvas.scale(0.94f, 0.94f, cx, cyy);
            }
            paint.setStyle(Paint.Style.FILL);
            int top = accent == DEFAULT_ACCENT
                    ? Color.parseColor("#3DDC68")
                    : blend(accent, Color.WHITE, 0.22f);
            int bottom = accent == DEFAULT_ACCENT
                    ? Color.parseColor("#16A34A")
                    : blend(accent, Color.BLACK, 0.22f);
            paint.setShader(new LinearGradient(cx, cyy - confirmR,
                    cx, cyy + confirmR,
                    new int[]{top, accent, bottom},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cyy, confirmR, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * density);
            paint.setColor(Color.argb(190, 134, 239, 172));
            canvas.drawCircle(cx, cyy, confirmR - 0.7f * density, paint);
            paint.setColor(Color.WHITE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(2.5f * density, confirmR * 0.14f));
            float u = confirmR / 50f;
            Path check = new Path();
            check.moveTo(cx - 20 * u, cyy + 1 * u);
            check.lineTo(cx - 6 * u, cyy + 15 * u);
            check.lineTo(cx + 22 * u, cyy - 16 * u);
            canvas.drawPath(check, paint);
            if (confirmPressed) canvas.restore();
        }

        /** Índice da tecla tocada, -1 confirmar, -2 nada. */
        private int hitIndex(float x, float y) {
            float sc = scale();
            float confirmR = RingKeypad.CONFIRM_DIAMETER_DP / 2f * sc;
            if (Math.hypot(x - centerX(), y - confirmY())
                    <= confirmR + 6f * sc) {
                return -1;
            }
            float keyR = RingKeypad.KEY_DIAMETER_DP / 2f * sc;
            int best = -2;
            double bestDist = Double.MAX_VALUE;
            for (int i = 0; i < keys.length; i++) {
                double dist = Math.hypot(x - keyX(i), y - keyY(i));
                if (dist <= keyR + 5f * sc && dist < bestDist) {
                    best = i;
                    bestDist = dist;
                }
            }
            return best;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressedIndex = hitIndex(event.getX(), event.getY());
                    longPressFired = false;
                    if (pressedIndex >= 0
                            && keys[pressedIndex] == RingKeypad.BACKSPACE) {
                        longPressHandler.postDelayed(new Runnable() {
                            public void run() {
                                longPressFired = true;
                                if (listener != null) listener.onClearAll();
                            }
                        }, 450);
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (hitIndex(event.getX(), event.getY())
                            != pressedIndex) {
                        longPressHandler.removeCallbacksAndMessages(null);
                        pressedIndex = -2;
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    longPressHandler.removeCallbacksAndMessages(null);
                    int hit = hitIndex(event.getX(), event.getY());
                    int was = pressedIndex;
                    pressedIndex = -2;
                    invalidate();
                    if (!longPressFired && hit == was && listener != null) {
                        if (hit == -1) listener.onConfirm();
                        else if (hit >= 0) listener.onKey(keys[hit]);
                    }
                    performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    longPressHandler.removeCallbacksAndMessages(null);
                    pressedIndex = -2;
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundColor(BG);
        // respiro lateral para a tela redonda: nenhum texto encosta na
        // borda curva (o "Esforço: ..." cortado das fotos da v121).
        // Área segura redonda: mais respiro em cima/embaixo, onde a
        // curva estreita, para nenhum botão/texto encostar na borda.
        l.setPadding(dp(26), dp(8), dp(26), dp(34));
        return l;
    }

    private ScrollView scroll(View content) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.addView(content);
        return sv;
    }

    /** Título curto curvado no topo de qualquer tela (v130). */
    private ArcTextView arcTitle(LinearLayout root, String label) {
        root.setPadding(dp(24), dp(8), dp(24), dp(34));
        ArcTextView arc = new ArcTextView(this, MUTED, 10f * fontScale);
        arc.setScreenTopDp(8f);
        arc.setClickable(false);
        arc.setFocusable(false);
        arc.setLabel(label.toUpperCase(Locale.US), label);
        root.addView(arc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(18)));
        return arc;
    }

    private TextView heroText(String value, float sizeSp, int color) {
        TextView t = text(value, sizeSp, color, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        return t;
    }

    private TextView mutedLabel(String value) {
        TextView t = text(value, 10, MUTED, true);
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(0.14f);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Duas pílulas de estatística, sem frases. */
    private View statPills(String left, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        String[] values = {left, right};
        for (int i = 0; i < values.length; i++) {
            TextView pill = text(values[i], 13, TEXT, true);
            pill.setGravity(Gravity.CENTER);
            pill.setSingleLine(true);
            pill.setEllipsize(android.text.TextUtils.TruncateAt.END);
            pill.setBackground(roundedBorder(CARD, BORDER, 20));
            pill.setPadding(dp(8), dp(7), dp(8), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(88), dp(34));
            if (i == 0) lp.rightMargin = dp(4); else lp.leftMargin = dp(4);
            row.addView(pill, lp);
        }
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                dp(184), dp(34));
        rowLp.gravity = Gravity.CENTER_HORIZONTAL;
        row.setLayoutParams(rowLp);
        return row;
    }

    /** Linha curta: nome à esquerda, valor à direita. */
    private View shortRow(String left, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(roundedBorder(CARD, BORDER, 20));
        row.setPadding(dp(14), dp(8), dp(14), dp(8));
        TextView name = text(left, 14, TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(name, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView value = text(right, 14, MUTED, true);
        value.setSingleLine(true);
        row.addView(value, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private View iconMenuItem(int type, String label, boolean primary,
                              final Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setClickable(true);
        item.setFocusable(true);
        item.setContentDescription(label);
        RoundIconView icon = new RoundIconView(
                this, type, primary, ACCENT, label);
        // Mock do Menu (v149): círculo só com contorno; o
        // primário (Sincronizar) tinge contorno/ícone de verde.
        icon.setOutlineOnly(true);
        icon.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); tick(); }
        });
        item.addView(icon, new LinearLayout.LayoutParams(
                dp(HomeLayout.MENU_ICON), dp(HomeLayout.MENU_ICON)));
        TextView text = text(label, 11, TEXT, true);
        text.setGravity(Gravity.CENTER);
        text.setSingleLine(true);
        text.setIncludeFontPadding(false);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                dp(76), dp(HomeLayout.MENU_LABEL));
        item.addView(text, textLp);
        item.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); tick(); }
        });
        return item;
    }

    /**
     * Diamante do Menu (v149, mock aprovado): Histórico no topo,
     * Resumo à esquerda, Sincronizar à direita em verde e
     * Ajustes embaixo — Ajustes voltou p/ o Menu a pedido do
     * Alberto (na v148 ele tinha ido p/ dentro de Sincronizar).
     * Ícones só com contorno, como no mock.
     */
    private View menuDiamond() {
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER);
        top.addView(iconMenuItem(RoundIconView.HISTORY, "Histórico", false,
                new Runnable() { public void run() { showHistory(); } }),
                new LinearLayout.LayoutParams(dp(76), dp(HomeLayout.MENU_ITEM)));
        menu.addView(top, matchWrap());

        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.HORIZONTAL);
        middle.setGravity(Gravity.CENTER);
        middle.addView(iconMenuItem(RoundIconView.CHART, "Resumo", false,
                new Runnable() { public void run() { showWeekly(); } }),
                new LinearLayout.LayoutParams(dp(76), dp(HomeLayout.MENU_ITEM)));
        View centerSpace = new View(this);
        middle.addView(centerSpace,
                new LinearLayout.LayoutParams(dp(28), dp(HomeLayout.MENU_ITEM)));
        middle.addView(iconMenuItem(RoundIconView.SYNC, "Sincronizar", true,
                new Runnable() { public void run() { showSync(); } }),
                new LinearLayout.LayoutParams(dp(76), dp(HomeLayout.MENU_ITEM)));
        menu.addView(middle, matchWrap());

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER);
        bottom.addView(iconMenuItem(RoundIconView.GEAR, "Ajustes", false,
                new Runnable() { public void run() { showSettings(); } }),
                new LinearLayout.LayoutParams(dp(76), dp(HomeLayout.MENU_ITEM)));
        menu.addView(bottom, matchWrap());

        return menu;
    }

    /** Título em arco + arco verde (mock de Opções/Menu, v149). */
    private void arcHeader(LinearLayout root, String label,
                           int arcHeightDp, int topPadDp) {
        ArcTextView arc = new ArcTextView(this, TEXT, 12f * fontScale);
        arc.setScreenTopDp(topPadDp);
        arc.setClickable(false);
        arc.setFocusable(false);
        arc.setLabel(label, label);
        root.addView(arc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(arcHeightDp)));
        GreenArcView green = new GreenArcView(this, ACCENT);
        LinearLayout.LayoutParams greenLp =
                new LinearLayout.LayoutParams(dp(170), dp(10));
        greenLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(green, greenLp);
    }

    /**
     * Tela de Opções (v149, mock aprovado): só existe arrastando
     * p/ cima na home. Título em arco, arco verde, nome do
     * exercício em duas linhas (toque troca), divisor, volume/
     * 1RM, pílulas RPE/técnica e grupo — tudo dentro do círculo,
     * sem rolagem (orçamento em HomeLayout.optionsDp).
     * Arrastar p/ esquerda volta uma tela e arrastar p/ baixo
     * volta p/ a home (v150).
     */
    private void showOptions() {
        LinearLayout root = column();
        root.setPadding(0, dp(HomeLayout.OPT_TOP_PAD), 0, 0);
        arcHeader(root, "OPÇÕES", HomeLayout.OPT_ARC,
                HomeLayout.OPT_TOP_PAD);
        spacer(root, HomeLayout.OPT_SPACER_1);

        optionsExerciseView = new TextView(this);
        optionsExerciseView.setGravity(Gravity.CENTER);
        optionsExerciseView.setSingleLine(false);
        optionsExerciseView.setMaxLines(2);
        optionsExerciseView.setIncludeFontPadding(false);
        optionsExerciseView.setPadding(dp(4), 0, dp(4), 0);
        optionsExerciseView.setClickable(true);
        optionsExerciseView.setFocusable(true);
        optionsExerciseView.setContentDescription(
                "Exercício, toque para trocar");
        optionsExerciseView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showExercisePicker(); }
        });
        LinearLayout.LayoutParams optionsExLp =
                new LinearLayout.LayoutParams(
                        dp(HomeLayout.OPT_NAME_WIDTH),
                        dp(HomeLayout.OPT_NAME));
        optionsExLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(optionsExerciseView, optionsExLp);

        DividerView divider = new DividerView(this, ACCENT);
        LinearLayout.LayoutParams dividerLp =
                new LinearLayout.LayoutParams(dp(190),
                        dp(HomeLayout.OPT_DIVIDER));
        dividerLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(divider, dividerLp);

        calcText = text("", 13, MUTED, false);
        calcText.setGravity(Gravity.CENTER);
        calcText.setSingleLine(true);
        calcText.setIncludeFontPadding(false);
        calcText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams calcLp =
                new LinearLayout.LayoutParams(
                        dp(HomeLayout.OPT_VOLUME_WIDTH),
                        dp(HomeLayout.OPT_VOLUME));
        calcLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(calcText, calcLp);
        spacer(root, HomeLayout.OPT_SPACER_2);

        root.addView(effortRow());
        spacer(root, HomeLayout.OPT_SPACER_3);

        muscleView = new OptionPill(this, PillIconView.PERSON,
                currentMuscle(), ACCENT, true, true, fontScale);
        muscleView.setContentDescription(
                "Grupo muscular, toque para trocar");
        muscleView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showMusclePicker(); }
        });
        LinearLayout.LayoutParams muscleLp =
                new LinearLayout.LayoutParams(
                        dp(HomeLayout.OPT_GROUP_WIDTH),
                        dp(HomeLayout.OPT_GROUP));
        muscleLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(muscleView, muscleLp);

        presentAnimDir = 2; // entra de baixo, seguindo o gesto
        presentScreen(root, "options");
        refresh();
    }

    /**
     * Tela de Menu (v149, mock aprovado): só existe arrastando
     * p/ esquerda na home (correção do Alberto; p/ direita na
     * home continua saindo do app, gesto do sistema). Título em
     * arco, arco verde e o diamante Histórico/Resumo/
     * Sincronizar/Ajustes dentro do círculo, sem rolagem
     * (orçamento em HomeLayout.menuDp). Arrastar p/ esquerda
     * aqui volta p/ a home, como em toda tela interna.
     */
    private void showMenu() {
        LinearLayout root = column();
        root.setPadding(0, dp(HomeLayout.MENU_TOP_PAD), 0, 0);
        arcHeader(root, "MENU", HomeLayout.MENU_ARC,
                HomeLayout.MENU_TOP_PAD);
        spacer(root, HomeLayout.MENU_SPACER);
        root.addView(menuDiamond(), matchWrap());
        presentAnimDir = 1; // entra da direita, seguindo o gesto
        presentScreen(root, "menu");
    }

    /** Ação principal redonda com uma palavra abaixo. */
    private View roundAction(int type, String label, int sizeDp,
                             final Runnable action) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER);
        RoundIconView icon = new RoundIconView(
                this, type, true, ACCENT, label);
        icon.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                dp(sizeDp), dp(sizeDp));
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        wrap.addView(icon, iconLp);
        if (label != null && label.length() > 0) {
            TextView text = text(label, 12, MUTED, true);
            text.setGravity(Gravity.CENTER);
            text.setIncludeFontPadding(false);
            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                    dp(110), dp(16));
            textLp.gravity = Gravity.CENTER_HORIZONTAL;
            textLp.topMargin = dp(4);
            wrap.addView(text, textLp);
        }
        return wrap;
    }

    // ---------- navegação (v123) ----------

    private int scrollYOf(View root) {
        View content = root instanceof SwipeBackLayout
                && ((SwipeBackLayout) root).getChildCount() > 0
                ? ((SwipeBackLayout) root).getChildAt(0) : root;
        return content instanceof ScrollView
                ? ((ScrollView) content).getScrollY() : 0;
    }

    private void restoreScroll(final View root, final int y) {
        if (y <= 0) return;
        View content = root instanceof SwipeBackLayout
                && ((SwipeBackLayout) root).getChildCount() > 0
                ? ((SwipeBackLayout) root).getChildAt(0) : root;
        if (content instanceof ScrollView) {
            final ScrollView sv = (ScrollView) content;
            sv.post(new Runnable() {
                public void run() { sv.scrollTo(0, y); }
            });
        }
    }

    /** Efeitos de sair de uma tela (servidores/sensores não vazam). */
    private void onLeaveScreen(String screenId) {
        if ("sync".equals(screenId)) {
            stopBtServer();
        } else if ("setSession".equals(screenId)
                || "setDone".equals(screenId)) {
            setHandler.removeCallbacks(setTick);
        }
    }

    private SwipeBackLayout wrapSwipeBack(View content) {
        SwipeBackLayout wrap = new SwipeBackLayout(this);
        wrap.setBackgroundColor(BG);
        wrap.addView(content, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        wrap.setListener(new SwipeBackLayout.Listener() {
            public boolean canSwipeBack() {
                // Pilha vazia fora da principal também volta (para
                // a principal): nenhuma tela fica sem o gesto.
                return SwipeLogic.canGoBack(nav.canGoBack(),
                        currentScreen);
            }
            public void onSwipeBack() { navigateBack(); }
            public boolean canSwipeHome() {
                // Gestos da home (v149) só na home: cima abre
                // Opções, esquerda abre o Menu. Direita na home
                // é sair do app (sistema), nunca interceptada.
                return "main".equals(currentScreen);
            }
            public void onSwipeUp() { showOptions(); }
            public void onSwipeLeft() { showMenu(); }
            public boolean canSwipeDown() {
                // Opções (v150): arrastar p/ baixo volta p/ a
                // home, inverso do cima que abriu Opções.
                return "options".equals(currentScreen);
            }
            public void onSwipeDown() { returnToMain(); }
        });
        return wrap;
    }

    /**
     * Mostra uma tela. Para frente: empilha a atual (com a View em cache).
     * Mesma tela de novo (ex.: alternar opção em Ajustes): substitui no
     * lugar restaurando a rolagem, sem animação e sem empilhar. Tela que
     * é a anterior na pilha (ex.: teclado numérico voltando a Corpo):
     * desempilha e restaura a rolagem dela.
     */
    private void presentScreen(View content, String screenId) {
        SwipeBackLayout wrapped = wrapSwipeBack(content);
        if (currentRoot == null) {
            currentRoot = wrapped;
            currentScreen = screenId;
            setContentView(wrapped);
            return;
        }
        if (screenId.equals(currentScreen)) {
            int y = scrollYOf(currentRoot);
            currentRoot = wrapped;
            setContentView(wrapped);
            restoreScroll(wrapped, y);
            return;
        }
        NavStack.Entry top = nav.peek();
        if (top != null && screenId.equals(top.screenId)) {
            onLeaveScreen(currentScreen);
            nav.pop();
            backViews.remove(backViews.size() - 1);
            currentRoot = wrapped;
            currentScreen = screenId;
            setContentView(wrapped);
            restoreScroll(wrapped, top.scrollY);
            animateIn(wrapped, -1);
            return;
        }
        if (replaceCurrentOnNextPresent) {
            replaceCurrentOnNextPresent = false;
            onLeaveScreen(currentScreen);
        } else {
            resetViewState(currentRoot);
            nav.push(currentScreen, scrollYOf(currentRoot));
            backViews.add(currentRoot);
        }
        currentRoot = wrapped;
        currentScreen = screenId;
        setContentView(wrapped);
        animateIn(wrapped, presentAnimDir);
        presentAnimDir = 1;
    }

    private void resetViewState(View view) {
        View content = view instanceof SwipeBackLayout
                && ((SwipeBackLayout) view).getChildCount() > 0
                ? ((SwipeBackLayout) view).getChildAt(0) : view;
        content.animate().cancel();
        content.setAlpha(1f);
        content.setTranslationX(0);
        content.setTranslationY(0);
    }

    private void animateIn(View view, int direction) {
        View content = view instanceof SwipeBackLayout
                && ((SwipeBackLayout) view).getChildCount() > 0
                ? ((SwipeBackLayout) view).getChildAt(0) : view;
        content.setAlpha(0f);
        if (direction == 2) {
            // Opções entra de baixo (gesto p/ cima na home).
            content.setTranslationY(dp(22));
            content.animate().alpha(1f).translationY(0)
                    .setDuration(170).start();
        } else {
            content.setTranslationX(direction * dp(22));
            content.animate().alpha(1f).translationX(0)
                    .setDuration(170).start();
        }
    }

    /**
     * Prepara uma View em cache para voltar à tela: desanexa do pai
     * antigo (no preview, o pai é o círculo simulado — reusar sem
     * desanexar quebra o addView) e garante o SwipeBackLayout
     * (defensivo: Views em cache já nasceram embrulhadas em
     * presentScreen, mas nenhuma tela pode escapar do gesto).
     */
    private View prepareCachedView(View view) {
        View prepared = view instanceof SwipeBackLayout
                ? view : wrapSwipeBack(view);
        if (prepared.getParent() instanceof ViewGroup) {
            ((ViewGroup) prepared.getParent()).removeView(prepared);
        }
        return prepared;
    }

    /** Volta UMA tela, reusando a View em cache (sem reconstruir). */
    private boolean navigateBack() {
        // Só não há volta na principal com a pilha vazia (sair do
        // app é do sistema). Tela órfã (pilha vazia fora da
        // principal) volta para a principal — inclusive sessão/
        // resumo, com a mesma limpeza de sempre.
        if (!nav.canGoBack() && "main".equals(currentScreen)) {
            return false;
        }
        onLeaveScreen(currentScreen);
        if ("setSession".equals(currentScreen)
                || "setDone".equals(currentScreen)) {
            // Voltar da sessão/resumo abandona a condução; séries já
            // salvas continuam salvas.
            endSetSession();
            seriesRun = null;
            returnToMain();
            return true;
        }
        if (!nav.canGoBack()) {
            returnToMain();
            return true;
        }
        NavStack.Entry entry = nav.pop();
        View view = backViews.remove(backViews.size() - 1);
        // Tela de sessão/resumo em cache sem sessão viva (ex.: voltar
        // do preparo da próxima série) é pulada, nunca exibida morta.
        while (setSession == null && nav.canGoBack()
                && ("setSession".equals(entry.screenId)
                        || "setDone".equals(entry.screenId))) {
            entry = nav.pop();
            view = backViews.remove(backViews.size() - 1);
        }
        if (setSession == null
                && ("setSession".equals(entry.screenId)
                        || "setDone".equals(entry.screenId))) {
            // Sobrou só a sessão morta na pilha: principal, nunca
            // exibir a tela morta.
            returnToMain();
            return true;
        }
        view = prepareCachedView(view);
        resetViewState(view);
        currentRoot = view;
        currentScreen = entry.screenId;
        setContentView(view);
        restoreScroll(view, entry.scrollY);
        if ("main".equals(entry.screenId)
                || "options".equals(entry.screenId)) refresh();
        // Voltar para Sincronizar (ex.: dos Ajustes) religa
        // o servidor Bluetooth que foi parado ao sair dela.
        if ("sync".equals(entry.screenId)) startBtServer();
        tick();
        return true;
    }

    /**
     * Volta à tela principal em cache e atualiza só os textos (refresh),
     * preservando a rolagem. Só reconstrói se tema/fonte mudaram.
     */
    private void returnToMain() {
        if ("main".equals(currentScreen) && currentRoot != null) {
            refresh();
            return;
        }
        onLeaveScreen(currentScreen);
        NavStack.Entry entry = nav.popTo("main");
        if (entry == null) {
            nav.clear();
            backViews.clear();
            currentRoot = null;
            showMain();
            return;
        }
        // Views acima da main saem do cache junto com as entradas.
        while (backViews.size() > nav.size() + 1) {
            backViews.remove(backViews.size() - 1);
        }
        View view = backViews.remove(backViews.size() - 1);
        if (ACCENT != mainBuiltAccent || fontScale != mainBuiltFontScale) {
            nav.clear();
            backViews.clear();
            currentRoot = null;
            showMain();
            return;
        }
        view = prepareCachedView(view);
        resetViewState(view);
        currentRoot = view;
        currentScreen = "main";
        setContentView(view);
        restoreScroll(view, entry.scrollY);
        refresh();
    }

    /** Vibração curtinha de confirmação em ações-chave. */
    private void tick() {
        try {
            Vibrator vib = (Vibrator) getSystemService(
                    Context.VIBRATOR_SERVICE);
            if (vib != null) {
                vib.vibrate(VibrationEffect.createOneShot(12,
                        VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) { }
    }

    /** setText só quando muda: nada de piscar/re-layout à toa. */
    private void setTextIfChanged(TextView view, String value) {
        if (view == null) return;
        CharSequence cur = view.getText();
        if (cur == null || !value.contentEquals(cur)) view.setText(value);
    }

    private void spacer(LinearLayout parent, int hDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(hDp)));
        parent.addView(v);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    // ---------- formatação ----------

    private String fmt(double v) {
        String s;
        if (v == Math.floor(v)) {
            s = String.format(Locale.US, "%.0f", v);
        } else {
            s = String.format(Locale.US, "%.1f", v);
        }
        return s.replace('.', ',');
    }

    private String fmt2(double v) {
        double r = Math.round(v * 10.0) / 10.0;
        return fmt(r);
    }

    // ---------- tela principal ----------

    private void showMain() {
        currentScreen = "main";
        LinearLayout root = column();
        // v129 (conceito aprovado "Perfeito, aprovado"): home
        // redonda nativa, sem grade de cartões e sem título. Cada
        // linha nasce recuada conforme a largura do círculo naquela
        // altura (240 dp, 44 mm), nada encosta na curva:
        //   y   6-22  arco "MÁQUINA N" (texto curvado, raio 104)
        //   y  22-46  exercício (largura útil 132; corda em y=22 é
        //             ~138 dp, margens de ~51 dp de cada lado)
        //   y  46-57  rótulo PESO
        //   y  57-107 peso herói: linha de 192 dp (margem 24),
        //             steppers circulares de 34, valor ~96 livres;
        //             corda em y=57 é ~204 dp (margem mínima 18)
        //   y 110-150 pílulas SÉRIES/REPETIÇÕES de 92 dp (total
        //             192 com respiro, margem 24; corda em y=150
        //             é ~232 dp)
        //   y 149-169 última vez só texto "18,5 kg · 3 × 15"
        //             (v133, sem pílula nem rótulo)
        //   y 175-221 play circular de 46 dp
        // Total 221 dp dos 240 dp, 19 dp de preto até a borda
        // inferior (HomeLayout, testado). A v132 fechava em
        // 233 dp e o play cortava na curva no relógio e no
        // preview; a compressão v133 resolve com folga.
        root.setPadding(0, dp(HomeLayout.TOP_PAD), 0, 0);

        // Topo: máquina em arco + NOME DA MÁQUINA em destaque
        // (v150: na home só a máquina, não o exercício — ele
        // fica em Opções/sessão). Toque em qualquer um dos dois
        // digita o número da máquina e, ao confirmar, escolhe o
        // exercício daquela máquina.
        machineArcView = new ArcTextView(this, MUTED, 10f * fontScale);
        machineArcView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showKeypad(FIELD_MACHINE); }
        });
        root.addView(machineArcView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(HomeLayout.ARC)));

        exerciseValue = new TextView(this);
        exerciseValue.setGravity(Gravity.CENTER);
        exerciseValue.setSingleLine(true);
        exerciseValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        exerciseValue.setIncludeFontPadding(false);
        exerciseValue.setClickable(true);
        exerciseValue.setFocusable(true);
        exerciseValue.setContentDescription(
                "Nome da máquina, toque para digitar o número da máquina");
        exerciseValue.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showKeypad(FIELD_MACHINE); }
        });
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(
                dp(160), dp(HomeLayout.EXERCISE));
        exLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(exerciseValue, exLp);

        // Centro: peso herói gigante com steppers laterais.
        TextView pesoLabel = text("PESO", 10, MUTED, true);
        pesoLabel.setGravity(Gravity.CENTER);
        pesoLabel.setLetterSpacing(0.18f);
        pesoLabel.setIncludeFontPadding(false);
        root.addView(pesoLabel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(HomeLayout.PESO_LABEL)));

        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.CENTER_VERTICAL);
        heroRow.addView(circleStepper("−", 34, new Runnable() {
            public void run() {
                weight = Math.max(0, weight - 2.5); refresh(); tick();
            }
        }, "Diminuir peso"));
        // Valor + "kg" pequeno, tocável para digitar o peso.
        LinearLayout weightBox = new LinearLayout(this);
        weightBox.setOrientation(LinearLayout.HORIZONTAL);
        weightBox.setGravity(Gravity.CENTER);
        weightBox.setClickable(true);
        weightBox.setFocusable(true);
        weightBox.setContentDescription("Peso em quilos, toque para digitar");
        weightBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showKeypad(FIELD_WEIGHT); }
        });
        weightValue = new TextView(this);
        weightValue.setTextColor(TEXT);
        weightValue.setTypeface(Typeface.DEFAULT_BOLD);
        weightValue.setGravity(Gravity.CENTER);
        weightValue.setSingleLine(true);
        weightValue.setIncludeFontPadding(false);
        weightBox.addView(weightValue, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView kgLabel = text(" kg", 14, MUTED, false);
        kgLabel.setIncludeFontPadding(false);
        weightBox.addView(kgLabel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        heroRow.addView(weightBox, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        heroRow.addView(circleStepper("+", 34, new Runnable() {
            public void run() { weight = weight + 2.5; refresh(); tick(); }
        }, "Aumentar peso"));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                dp(192), dp(HomeLayout.HERO));
        heroLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(heroRow, heroLp);
        spacer(root, HomeLayout.SPACER_1);

        // Pílulas SÉRIES (meta) e REPETIÇÕES (meta por série).
        LinearLayout pillsRow = new LinearLayout(this);
        pillsRow.setOrientation(LinearLayout.HORIZONTAL);
        setsValue = new TextView(this);
        pillsRow.addView(valuePill("SÉRIES", setsValue, new Runnable() {
            public void run() {
                targetSets = SeriesTarget.clampSets(targetSets - 1);
                refresh(); tick();
            }
        }, new Runnable() {
            public void run() {
                targetSets = SeriesTarget.clampSets(targetSets + 1);
                refresh(); tick();
            }
        }, null, "Séries, meta deste exercício"), pillLp(true));
        repsValue = new TextView(this);
        pillsRow.addView(valuePill("REPETIÇÕES", repsValue, new Runnable() {
            public void run() {
                reps = Math.max(0, reps - 1); refresh(); tick();
            }
        }, new Runnable() {
            public void run() { reps = reps + 1; refresh(); tick(); }
        }, new Runnable() {
            public void run() { showKeypad(FIELD_REPS); }
        }, "Repetições por série, toque para digitar"), pillLp(false));
        LinearLayout.LayoutParams pillsLp = new LinearLayout.LayoutParams(
                dp(192), dp(HomeLayout.PILLS));
        pillsLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(pillsRow, pillsLp);
        spacer(root, HomeLayout.SPACER_2);

        // Última vez só texto (v133): "18,5 kg · 3 × 15" — sem
        // pílula, sem rótulo, sem sugestão. Toque aplica os três
        // valores.
        lastPillView = text("", 14, MUTED, true);
        lastPillView.setGravity(Gravity.CENTER);
        lastPillView.setSingleLine(true);
        lastPillView.setIncludeFontPadding(false);
        lastPillView.setPadding(dp(6), 0, dp(6), 0);
        lastPillView.setClickable(true);
        lastPillView.setFocusable(true);
        lastPillView.setContentDescription(
                "Última vez neste exercício, toque para aplicar");
        lastPillView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { applyLastExercise(); }
        });
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                dp(196), dp(HomeLayout.LAST_TEXT));
        pillLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(lastPillView, pillLp);

        spacer(root, HomeLayout.SPACER_3);

        // Único botão de ação principal: círculo pequeno só com o
        // ícone de play, centralizado na curva inferior com preto
        // generoso em volta. Área de toque ampliada via
        // TouchDelegate, sem aumentar o visual.
        final LinearLayout startRow = new LinearLayout(this);
        startRow.setOrientation(LinearLayout.HORIZONTAL);
        startRow.setGravity(Gravity.CENTER);
        final PlayButtonView startSet = new PlayButtonView(
                this, ACCENT, ACCENT == DEFAULT_ACCENT);
        startSet.setContentDescription("Iniciar séries");
        startSet.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startSeriesRun(); }
        });
        startRow.addView(startSet, new LinearLayout.LayoutParams(
                dp(HomeLayout.PLAY), dp(HomeLayout.PLAY)));
        startRow.post(new Runnable() {
            public void run() {
                Rect touch = new Rect();
                startSet.getHitRect(touch);
                touch.left -= dp(14);
                touch.right += dp(14);
                touch.top -= dp(6);
                touch.bottom += dp(6);
                startRow.setTouchDelegate(
                        new TouchDelegate(touch, startSet));
            }
        });
        root.addView(startRow, matchWrap());

        // v149: Opções e Menu saíram da rolagem da home — são
        // telas próprias, só pelos gestos (cima = Opções,
        // esquerda = Menu; direita = sair do app, do sistema).
        // A home é uma tela só, sem rolagem.

        mainBuiltAccent = ACCENT;
        mainBuiltFontScale = fontScale;
        presentScreen(root, "main");
        refresh();
    }

    private LinearLayout.LayoutParams pillLp(boolean first) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(92), dp(40));
        if (first) lp.rightMargin = dp(4); else lp.leftMargin = dp(4);
        return lp;
    }

    /**
     * Pílula compacta da home redonda (v129): rótulo pequeno em cima,
     * − valor + embaixo. Steppers circulares de 22 dp nas pontas e
     * ~42 dp livres para o número, que encolhe por comprimento
     * (ValueText) — nunca some depois do 9, nunca sobrepõe.
     */
    private View valuePill(String label, TextView valueView,
                           final Runnable onMinus, final Runnable onPlus,
                           final Runnable onTap, String description) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(roundedBorder(CARD, BORDER, 20));
        pill.setPadding(dp(3), dp(3), dp(3), dp(3));
        pill.setContentDescription(description);
        if (onTap != null) {
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onTap.run(); }
            });
        }
        TextView l = text(label, 9, MUTED, true);
        l.setGravity(Gravity.CENTER);
        l.setLetterSpacing(0.08f);
        l.setSingleLine(true);
        l.setIncludeFontPadding(false);
        pill.addView(l, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(11)));
        LinearLayout valueRow = new LinearLayout(this);
        valueRow.setOrientation(LinearLayout.HORIZONTAL);
        valueRow.setGravity(Gravity.CENTER_VERTICAL);
        valueRow.addView(circleStepper("−", 22, onMinus,
                "Diminuir " + label.toLowerCase(Locale.US)));
        valueView.setTextColor(TEXT);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setGravity(Gravity.CENTER);
        valueView.setSingleLine(true);
        valueView.setIncludeFontPadding(false);
        valueView.setPadding(0, 0, 0, 0);
        valueRow.addView(valueView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        valueRow.addView(circleStepper("+", 22, onPlus,
                "Aumentar " + label.toLowerCase(Locale.US)));
        pill.addView(valueRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(23)));
        return pill;
    }

    /** Stepper circular (peso herói 34 dp; pílulas 22 dp). */
    private Button circleStepper(String label, int sizeDp,
                                 final Runnable action, String description) {
        Button b = button(label, CARD2, TEXT, sizeDp >= 30 ? 20 : 15);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(CARD2);
        circle.setStroke(Math.max(1, dp(1)), BORDER);
        b.setBackground(circle);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, dp(2));
        b.setContentDescription(description);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        b.setLayoutParams(new LinearLayout.LayoutParams(
                dp(sizeDp), dp(sizeDp)));
        return b;
    }

    /** Toque na pílula aplica peso, séries e reps da última vez. */
    private void applyLastExercise() {
        if (!lastFound) return;
        if (weight == lastWeight && reps == lastReps
                && targetSets == lastSets) {
            Toast.makeText(this, "Já está aplicado",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        weight = lastWeight;
        reps = lastReps;
        targetSets = SeriesTarget.clampSets(lastSets);
        refresh();
        tick();
        Toast.makeText(this, fmt(weight) + " kg · " + targetSets
                + " × " + reps, Toast.LENGTH_SHORT).show();
    }

    /** Última vez só texto (v133): "18,5 kg · 3 × 15". */
    private void setLastPillText(Features.LastExercise last) {
        if (lastPillView == null) return;
        if (!last.found) {
            lastPillView.setTextColor(MUTED);
            setTextIfChanged(lastPillView, "—");
            return;
        }
        lastPillView.setTextColor(MUTED);
        setTextIfChanged(lastPillView, fmt(last.weight) + " kg · "
                + last.sets + " × " + last.reps);
    }

    private void refresh() {
        if (weightValue == null) return;
        // Atualização parcial (v123): só texto/tamanho do que mudou.
        if (machineArcView != null) {
            machineArcView.setLabel("MÁQUINA " + machine);
        }
        if (exerciseValue != null) {
            // v150: home mostra só o nome da MÁQUINA (cadastro),
            // nunca o do exercício. Sem cadastro: "Máquina N"
            // apagado. Nome longo encolhe por faixas (ValueText)
            // em vez de cortar na curva; reticências só como
            // último recurso.
            Registry.Machine registered = registeredMachine();
            boolean hasMachineName = registered != null
                    && registered.exercise != null
                    && registered.exercise.trim().length() > 0;
            String machineName = machineDisplayName();
            float exSize = ValueText.exerciseNameSizeSp(machineName);
            if (Math.abs(exerciseValue.getTextSize()
                    / getResources().getDisplayMetrics().scaledDensity
                    - exSize * fontScale) > 0.1f) {
                exerciseValue.setTextSize(exSize * fontScale);
            }
            exerciseValue.setTextColor(hasMachineName ? TEXT : MUTED);
            exerciseValue.setTypeface(Typeface.DEFAULT_BOLD);
            exerciseValue.setContentDescription(machineName
                    + ", toque para digitar o número da máquina");
            setTextIfChanged(exerciseValue, machineName);
        }
        String weightText = fmt(weight);
        weightValue.setTextSize(
                ValueText.heroValueSizeSp(weightText) * fontScale);
        setTextIfChanged(weightValue, weightText);
        if (setsValue != null) {
            String setsText = String.valueOf(targetSets);
            setsValue.setTextSize(
                    ValueText.pillValueSizeSp(setsText) * fontScale);
            setTextIfChanged(setsValue, setsText);
        }
        String repsText = String.valueOf(reps);
        repsValue.setTextSize(
                ValueText.pillValueSizeSp(repsText) * fontScale);
        setTextIfChanged(repsValue, repsText);

        // Nome grande de Opções (v149): o exercício (na home,
        // desde a v150, só aparece o nome da máquina),
        // atualizado no lugar, sem reconstruir a tela.
        if (optionsExerciseView != null) {
            String exName = exercise == null || exercise.length() == 0
                    ? "Sem nome" : exercise;
            optionsExerciseView.setTextSize(
                    ValueText.optionsExerciseSizeSp(exName) * fontScale);
            optionsExerciseView.setTextColor(
                    exercise == null || exercise.length() == 0
                            ? MUTED : TEXT);
            setTextIfChanged(optionsExerciseView, exName);
        }
        double volume = weight * reps;
        double oneRm = (reps <= 1) ? weight : weight * (1.0 + reps / 30.0);
        // Volume/1RM em uma linha só (v148 sem "est.", fonte pelo
        // comprimento): cabe na largura útil do círculo.
        String volumeLine = "Volume " + fmt2(volume)
                + " kg · 1RM " + fmt2(oneRm) + " kg";
        if (calcText != null) {
            calcText.setTextSize(
                    ValueText.volumeLineSizeSp(volumeLine) * fontScale);
        }
        setTextIfChanged(calcText, volumeLine);

        if (lastPillView != null) {
            try {
                Features.LastExercise last = Features.lastExercise(
                        ExportData.parse(prefs.getAll()), machine, exercise);
                lastFound = last.found;
                lastWeight = last.weight;
                lastSets = last.sets;
                lastReps = last.reps;
                setLastPillText(last);
            } catch (Exception e) {
                lastFound = false;
                setTextIfChanged(lastPillView, "—");
            }
        }
        if (rpeButton != null) {
            rpeButton.setLabel(rpe > 0 ? "RPE " + fmt(rpe) : "RPE");
            // Contorno/ícone verdes só com RPE escolhido (mock).
            rpeButton.setAccentBorder(rpe > 0);
        }
        if (techniqueButton != null) {
            techniqueButton.setLabel(
                    technique.length() > 0 ? technique : "Normal");
        }
        if (muscleView != null) {
            muscleView.setLabel(currentMuscle());
        }

        prefs.edit()
                .putString("last_rpe", String.valueOf(rpe))
                .putString("last_technique", technique)
                .putInt("last_machine", machine)
                .putString("last_weight", String.valueOf(weight))
                .putInt("last_reps", reps)
                .putInt("target_sets", targetSets)
                .putString("last_exercise", exercise == null ? "" : exercise)
                .putString("ex_machine_" + machine, exercise == null ? "" : exercise)
                .apply();
    }

    // ---------- teclado numérico em anel (v131) ----------

    private interface RingConfirm {
        /** raw == null: nada digitado, manter o valor atual. */
        void onConfirm(String raw);
    }

    /**
     * Mostra o teclado em anel em tela cheia (240 dp, sem rolagem):
     * dígitos ao redor, valor gigante no centro, check verde para
     * confirmar. Arrastar para voltar cancela sem mudar nada.
     */
    private void showRingKeypad(String label, final String currentDisplay,
                                double currentValue, boolean decimal,
                                double crownStep, String screenId,
                                final RingConfirm confirm) {
        final RingKeypad.Buffer buffer = new RingKeypad.Buffer(decimal);
        final RingKeypadView view = new RingKeypadView(
                this, decimal, ACCENT, fontScale);
        view.setLabel(label);
        view.setValue(currentDisplay, true);
        activeRingBuffer = buffer;
        activeRingView = view;
        activeRingCurrent = currentValue;
        activeRingStep = crownStep;

        final Runnable update = new Runnable() {
            public void run() {
                if (buffer.isEmpty()) {
                    view.setValue(currentDisplay, true);
                } else {
                    view.setValue(buffer.display(), false);
                }
            }
        };
        view.setListener(new RingKeypadView.Listener() {
            public void onKey(char key) {
                if (buffer.press(key)) {
                    tick();
                    update.run();
                }
            }
            public void onConfirm() {
                tick();
                confirm.onConfirm(buffer.isEmpty() ? null : buffer.raw());
            }
            public void onClearAll() {
                buffer.clear();
                tick();
                update.run();
            }
        });

        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(BG);
        android.widget.FrameLayout.LayoutParams lp =
                new android.widget.FrameLayout.LayoutParams(dp(240), dp(240));
        lp.gravity = Gravity.CENTER;
        root.addView(view, lp);
        presentScreen(root, screenId);
    }

    private void showKeypad(final int field) {
        final String label;
        final String current;
        final double currentValue;
        final double crownStep;
        final boolean allowDecimal = (field == FIELD_WEIGHT);
        if (field == FIELD_MACHINE) {
            label = "Máquina";
            current = String.valueOf(machine);
            currentValue = machine;
            crownStep = 1;
        } else if (field == FIELD_WEIGHT) {
            label = "Peso";
            current = fmt(weight);
            currentValue = weight;
            crownStep = 2.5;
        } else {
            label = "Repetições";
            current = String.valueOf(reps);
            currentValue = reps;
            crownStep = 1;
        }
        showRingKeypad(label, current, currentValue, allowDecimal,
                crownStep, "keypad", new RingConfirm() {
            public void onConfirm(String raw) {
                if (raw != null) {
                    try {
                        if (field == FIELD_MACHINE) {
                            machine = Integer.parseInt(raw);
                            // Cadastro (v134) manda: máquina
                            // cadastrada traz exercício e grupo
                            // dela automaticamente (grupo vira o
                            // override muscular do exercício).
                            Registry.Machine registered =
                                    registeredMachine();
                            java.util.List<Registry.Exercise> linked =
                                    registry == null
                                            ? new ArrayList<Registry.Exercise>()
                                            : Registry.exercisesForMachine(
                                                    registry.exercises,
                                                    machine);
                            if (linked.size() > 1) {
                                // Vários exercícios na máquina
                                // (ex.: Cross Over 04): escolher.
                                refresh();
                                showExercisePicker();
                                return;
                            } else if (linked.size() == 1) {
                                exercise = linked.get(0).name;
                                if (linked.get(0).group.length() > 0) {
                                    prefs.edit().putString(
                                            "muscle_" + exercise,
                                            linked.get(0).group).apply();
                                }
                            } else if (registered != null
                                    && registered.exercise.length() > 0) {
                                exercise = registered.exercise;
                            } else {
                                exercise = prefs.getString(
                                        "ex_machine_" + machine, "");
                            }
                            if (registered != null
                                    && registered.group.length() > 0
                                    && exercise != null
                                    && exercise.length() > 0) {
                                prefs.edit().putString(
                                        "muscle_" + exercise,
                                        registered.group).apply();
                            }
                            if (exercise == null
                                    || exercise.length() == 0) {
                                // Máquina sem exercício lembrado:
                                // escolher o nome agora.
                                refresh();
                                showExercisePicker();
                                return;
                            }
                            // Peso/reps/séries são do exercício
                            // (v144), não da máquina.
                            applyExerciseLast();
                        } else if (field == FIELD_WEIGHT) {
                            weight = Double.parseDouble(raw);
                        } else {
                            reps = Integer.parseInt(raw);
                        }
                    } catch (NumberFormatException ignored) {
                        // mantém valor anterior
                    }
                }
                returnToMain();
            }
        });
    }

    // ---------- registro / histórico ----------

    private String todayKey() {
        return "log_" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private List<String> loadToday() {
        String raw = prefs.getString(todayKey(), "");
        List<String> out = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
            for (String line : raw.split("\n")) {
                if (line.trim().length() > 0) out.add(line);
            }
        }
        return out;
    }

    private void storeToday(List<String> entries) {
        StringBuilder sb = new StringBuilder();
        for (String e : entries) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e);
        }
        prefs.edit().putString(todayKey(), sb.toString()).apply();
    }

    private void saveSet() {
        if (weight <= 0 || reps <= 0) {
            Toast.makeText(this, "Informe peso e repetições", Toast.LENGTH_SHORT).show();
            return;
        }
        String time = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        double volume = weight * reps;
        lastRecordMsg = recordMessageBeforeSave(volume);
        // formato v8+: hora|maquina|peso|reps|volume|exercicio|rpe|tecnica|grupo|fcmedia|fcmax
        String ex = ExportData.csvSafe(exercise);
        // FC desta série = delta desde a última salva; o acumulado
        // da condução segue vivo para média/máxima/kcal do resumo.
        int setSamples = hrSamples - hrSavedSamples;
        int hrAvg = setSamples > 0 ? (int) Math.round(
                (double) (hrSum - hrSavedSum) / setSamples) : 0;
        String entry = time + "|" + machine + "|" + weight + "|" + reps + "|" + volume
                + "|" + ex + "|" + rpe + "|" + ExportData.csvSafe(technique)
                + "|" + ExportData.csvSafe(currentMuscle())
                + "|" + hrAvg + "|" + hrMaxSeen + "|0|0";
        hrSavedSum = hrSum; hrSavedSamples = hrSamples; hrMaxSeen = 0;
        snapshotLogsForUndo();
        List<String> today = loadToday();
        today.add(entry);
        storeToday(today);
        refresh();
        Toast.makeText(this,
                "Série salva: máquina " + machine + ", " + fmt(weight) + " kg × " + reps
                        + (lastRecordMsg.length() > 0 ? "\n" + lastRecordMsg : ""),
                Toast.LENGTH_LONG).show();
        // O descanso entre séries é conduzido pela sessão (v130).
    }

    private void showHistory() {
        final List<String> today = loadToday();
        double totalVolume = 0;
        long firstMinute = -1;
        long lastMinute = -1;
        for (String line : today) {
            String[] p = line.split("\\|");
            if (p.length < 5) continue;
            totalVolume += parseSafe(p[4]);
            try {
                String[] hm = p[0].split(":");
                long minute = Long.parseLong(hm[0]) * 60
                        + Long.parseLong(hm[1]);
                if (firstMinute < 0) firstMinute = minute;
                lastMinute = minute;
            } catch (Exception ignored) { }
        }
        long minutes = firstMinute >= 0 && lastMinute >= firstMinute
                ? lastMinute - firstMinute : 0;

        LinearLayout root = column();
        arcTitle(root, "Hoje");
        root.addView(heroText(String.valueOf(today.size()), 58, TEXT),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(58)));
        root.addView(mutedLabel(today.size() == 1 ? "SÉRIE" : "SÉRIES"),
                matchWrap());
        spacer(root, 10);
        root.addView(statPills(fmt2(totalVolume) + " kg", minutes + " min"),
                matchWrap());
        spacer(root, 12);

        if (today.isEmpty()) {
            TextView empty = text("Nenhuma série", 15, MUTED, true);
            empty.setGravity(Gravity.CENTER);
            root.addView(empty, matchWrap());
            spacer(root, 12);
        } else {
            // Mais recentes primeiro; linhas curtas exercício + peso×reps.
            for (int i = today.size() - 1; i >= 0; i--) {
                String[] p = today.get(i).split("\\|");
                if (p.length < 5) continue;
                String exName = p.length >= 6 && p[5].length() > 0
                        ? p[5] : "Máquina " + p[1];
                root.addView(shortRow(exName,
                        fmt(parseSafe(p[2])) + "×" + p[3]), matchWrap());
                spacer(root, 6);
            }
            spacer(root, 4);
            Button deleteLast = button("Apagar última", CARD2, TEXT, 15);
            deleteLast.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    List<String> list = loadToday();
                    if (!list.isEmpty()) {
                        list.remove(list.size() - 1);
                        storeToday(list);
                    }
                    showHistory();
                }
            });
            root.addView(deleteLast, matchWrap());
            spacer(root, 8);

            final Button clear = button("Limpar dia", CARD2, DANGER, 15);
            final boolean[] armed = {false};
            clear.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!armed[0]) {
                        armed[0] = true;
                        clear.setText("Confirmar?");
                    } else {
                        storeToday(new ArrayList<String>());
                        showHistory();
                    }
                }
            });
            root.addView(clear, matchWrap());
            spacer(root, 8);
        }

        Button days = button("Dias", CARD2, TEXT, 15);
        days.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showDays(); }
        });
        root.addView(days, matchWrap());
        spacer(root, 10);
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "history");
    }

    private double parseSafe(String s) {
        try {
            return Double.parseDouble(s);
        } catch (Exception e) {
            return 0;
        }
    }

    // ---------- exercício (v3) ----------

    /**
     * Preenche peso/reps/séries com a última vez DESTE exercício
     * (v144). Sem histórico dele, mantém os valores atuais — nunca
     * herda o peso de outro exercício da mesma máquina.
     */
    private void applyExerciseLast() {
        try {
            Features.LastExercise last = Features.lastExercise(
                    ExportData.parse(prefs.getAll()), machine, exercise);
            if (last.found) {
                weight = last.weight;
                reps = last.reps;
                targetSets = SeriesTarget.clampSets(last.sets);
            }
        } catch (Exception ignored) { }
    }

    private void pickExercise(String name) {
        exercise = name == null ? "" : name.trim();
        if (exercise.length() > 0 && registry != null) {
            // Exercício escolhido/digitado nesta máquina entra no
            // cadastro dela (v144) e sincroniza p/ o celular.
            if (registry.exercises == null) {
                registry.exercises =
                        new ArrayList<Registry.Exercise>();
            }
            String group = "";
            Registry.Machine registered = registeredMachine();
            if (registered != null) group = registered.group;
            Registry.addExerciseIfAbsent(registry.exercises,
                    new Registry.Exercise(machine, exercise, group));
            saveRegistry();
        }
        applyExerciseLast();
        returnToMain();
    }

    private void showExercisePicker() {
        LinearLayout root = column();
        arcTitle(root, "Exercício");
        spacer(root, 4);
        TextView sub = text("Máquina " + machine, 13, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, matchWrap());
        spacer(root, 10);
        java.util.List<Registry.Exercise> linked = registry == null
                ? new ArrayList<Registry.Exercise>()
                : Registry.exercisesForMachine(registry.exercises, machine);
        for (final Registry.Exercise linkedEx : linked) {
            Button b = button(linkedEx.name, CARD, TEXT, 14);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (linkedEx.group.length() > 0) {
                        prefs.edit().putString(
                                "muscle_" + linkedEx.name,
                                linkedEx.group).apply();
                    }
                    pickExercise(linkedEx.name);
                }
            });
            root.addView(b, matchWrap());
            spacer(root, 6);
        }
        if (linked.isEmpty()) {
            TextView empty = text("Sem exercícios nesta máquina",
                    14, MUTED, false);
            empty.setGravity(Gravity.CENTER);
            root.addView(empty, matchWrap());
            spacer(root, 10);
        }
        Button custom = button("Digitar", CARD2, ACCENT, 16);
        custom.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showExerciseCustom(); }
        });
        root.addView(custom, matchWrap());
        spacer(root, 6);
        Button none = button("Sem nome", CARD2, MUTED, 15);
        none.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickExercise(""); }
        });
        root.addView(none, matchWrap());
        spacer(root, 8);
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "exercisePicker");
    }

    private void showExerciseCustom() {
        LinearLayout root = column();
        arcTitle(root, "Exercício");
        spacer(root, 10);
        final EditText input = new EditText(this);
        input.setText(exercise);
        input.setHint("Ex.: Supino inclinado");
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setTextSize(17);
        input.setSingleLine(true);
        input.setBackground(roundedBorder(CARD, BORDER, 22));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        root.addView(input, matchWrap());
        spacer(root, 12);
        Button ok = button("OK", ACCENT, Color.BLACK, 17);
        ok.setMinHeight(dp(52));
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickExercise(input.getText().toString());
            }
        });
        root.addView(ok, matchWrap());
        spacer(root, 8);
        Button cancel = button("Cancelar", CARD2, TEXT, 15);
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { navigateBack(); }
        });
        root.addView(cancel, matchWrap());
        presentScreen(scroll(root), "exerciseCustom");
        input.requestFocus();
    }

    private void vibrateDone() {
        try {
            Vibrator vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null) {
                vib.vibrate(VibrationEffect.createWaveform(
                        new long[]{0, 400, 200, 400, 200, 600}, -1));
            }
        } catch (Exception ignored) {
            // sem vibração: o aviso visual continua valendo
        }
    }

    // ---------- descanso apenas entre séries (v130) ----------
    // A série inteira é feita sem toques por repetição. O check salva
    // a série e inicia o descanso; depois da última não há descanso.

    /** Chips curtos do descanso entre séries. */
    private View restChipsRow(int[] options) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < options.length; i++) {
            final int value = options[i];
            Button b = button("", CARD, TEXT, 13);
            b.setMinHeight(dp(36));
            b.setMinimumHeight(dp(36));
            b.setPadding(dp(1), dp(4), dp(1), dp(4));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    restSeconds = value;
                    if (setSession != null) {
                        setSession.setRestSeconds(value,
                                System.currentTimeMillis());
                    }
                    prefs.edit()
                            .putInt("set_rest_seconds", value)
                            .putInt("rep_rest_seconds", value)
                            .apply();
                    refreshRestChips();
                    updateSetSessionUi();
                    tick();
                }
            });
            restChipButtons.add(b);
            restChipValues.add(value);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, dp(36), 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            row.addView(b, lp);
        }
        refreshRestChips();
        return row;
    }

    private void refreshRestChips() {
        for (int i = 0; i < restChipButtons.size(); i++) {
            int value = restChipValues.get(i);
            boolean selected = (restSeconds == value);
            Button b = restChipButtons.get(i);
            setTextIfChanged(b, value + "s");
            b.setTextColor(selected ? Color.BLACK : TEXT);
            b.setBackground(roundedBorder(selected ? ACCENT : CARD,
                    selected ? ACCENT : BORDER, 18));
            b.setSelected(selected);
        }
    }

    /** Meta de séries que o play vai conduzir (pílula SÉRIES). */
    private int effectiveTargetSets() {
        return SeriesTarget.clampSets(targetSets);
    }

    /** Play da home: direto para a primeira série, sem preparo longo. */
    private void startSeriesRun() {
        if (weight <= 0) {
            Toast.makeText(this, "Informe o peso", Toast.LENGTH_SHORT).show();
            return;
        }
        if (reps <= 0) reps = 10;
        seriesRun = new SeriesTarget(effectiveTargetSets());
        setSession = new SetRest(seriesRun.targetSets, restSeconds);
        runVolume = 0;
        hasUndoSet = false;
        // FC automática (v132): liga no play, desliga no resumo.
        // Permissão pedida uma única vez (ver startHeartRateAuto).
        hrSum = 0; hrSamples = 0; hrSavedSum = 0; hrSavedSamples = 0;
        hrMaxSeen = 0; sessionHrMaxSeen = 0; hrCurrent = 0;
        sessionHrAvg = 0; sessionHrMax = 0; sessionKcal = 0;
        sessionDurationSec = 0; sessionFinished = false;
        sessionStartMs = System.currentTimeMillis();
        hrSessionActive = true;
        hrUnavailable = false;
        showSetSession();
        startHeartRateAuto(false);
    }

    private String seriesProgressText() {
        return setSession == null ? "" : setSession.progressText();
    }

    private void endSetSession() {
        setHandler.removeCallbacks(setTick);
        // Abandonar/encerrar desliga o sensor (v132).
        hrSessionActive = false;
        sessionStartMs = 0;
        stopHeartRate();
        hrLiveView = null;
        setSession = null;
        setReadyPanel = null;
        setRestPanel = null;
        setArcView = null;
        restRingView = null;
        edgeRingView = null;
        hasUndoSet = false;
    }

    /**
     * Sessão em tela única e redonda:
     * arco Série N de M (y8–26), exercício (26–44), alvo gigante
     * peso×reps (44–104), reps ajustáveis (104–144), check redondo
     * (150–206) e descanso/encerrar abaixo. No descanso, o anel de
     * 132dp ocupa o centro e o próximo alvo fica em uma linha curta.
     */
    private void showSetSession() {
        if (setSession == null) { returnToMain(); return; }
        if (setSession.state == SetRest.DONE) {
            showSetDone();
            return;
        }
        if ("setSession".equals(currentScreen) && setReadyPanel != null) {
            updateSetSessionUi();
            return;
        }

        LinearLayout root = column();
        setArcView = arcTitle(root, seriesProgressText());
        setExerciseView = heroText("", 19, TEXT);
        setExerciseView.setEllipsize(
                android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(
                dp(156), dp(20));
        exLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(setExerciseView, exLp);
        // FC ao vivo, uma linha curta (v132). Altura fixa: a tela
        // não pula quando a leitura chega ou some.
        hrLiveView = text("", 13, ACCENT, true);
        hrLiveView.setGravity(Gravity.CENTER);
        hrLiveView.setSingleLine(true);
        hrLiveView.setIncludeFontPadding(false);
        root.addView(hrLiveView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(16)));
        updateHrLiveView();

        // Painel READY: fazer a série inteira, sem cronômetro.
        LinearLayout ready = new LinearLayout(this);
        ready.setOrientation(LinearLayout.VERTICAL);
        ready.setGravity(Gravity.CENTER_HORIZONTAL);
        setTargetView = heroText("", 50, TEXT);
        ready.addView(setTargetView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54)));
        ready.addView(mutedLabel("KG × REPS"), matchWrap());
        spacer(ready, 6);

        LinearLayout repsRow = new LinearLayout(this);
        repsRow.setOrientation(LinearLayout.HORIZONTAL);
        repsRow.setGravity(Gravity.CENTER);
        repsRow.addView(circleStepper("−", 30, new Runnable() {
            public void run() {
                reps = Math.max(1, reps - 1);
                updateSetSessionUi();
                tick();
            }
        }, "Diminuir repetições"));
        setRepsValue = heroText("", 24, TEXT);
        LinearLayout.LayoutParams repsLp = new LinearLayout.LayoutParams(
                dp(64), dp(32));
        repsLp.setMargins(dp(8), 0, dp(8), 0);
        repsRow.addView(setRepsValue, repsLp);
        repsRow.addView(circleStepper("+", 30, new Runnable() {
            public void run() {
                reps = reps + 1;
                updateSetSessionUi();
                tick();
            }
        }, "Aumentar repetições"));
        ready.addView(repsRow, matchWrap());
        spacer(ready, 8);
        ready.addView(roundAction(RoundIconView.CHECK, "Feita", 52,
                new Runnable() {
                    public void run() { completeCurrentSet(); }
                }), matchWrap());
        setReadyPanel = ready;
        root.addView(ready, matchWrap());

        // Painel RESTING: anel regressivo seguindo a curva.
        LinearLayout resting = new LinearLayout(this);
        resting.setOrientation(LinearLayout.VERTICAL);
        resting.setGravity(Gravity.CENTER_HORIZONTAL);
        restRingView = new RingCountdownView(this, ACCENT);
        restRingView.setClickable(true);
        restRingView.setFocusable(true);
        restRingView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { skipSetRest(); }
        });
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(
                dp(116), dp(116));
        ringLp.gravity = Gravity.CENTER_HORIZONTAL;
        resting.addView(restRingView, ringLp);
        spacer(resting, 4);
        restNextView = text("", 14, MUTED, true);
        restNextView.setGravity(Gravity.CENTER);
        restNextView.setSingleLine(true);
        restNextView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        resting.addView(restNextView, matchWrap());
        spacer(resting, 6);
        Button skip = button("Pular", ACCENT_DARK, ACCENT, 16);
        skip.setMinHeight(dp(44));
        skip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { skipSetRest(); }
        });
        LinearLayout.LayoutParams skipLp = new LinearLayout.LayoutParams(
                dp(112), dp(44));
        skipLp.gravity = Gravity.CENTER_HORIZONTAL;
        resting.addView(skip, skipLp);
        setRestPanel = resting;
        root.addView(resting, matchWrap());

        spacer(root, 12);
        root.addView(mutedLabel("DESCANSO"), matchWrap());
        spacer(root, 5);
        restChipButtons.clear();
        restChipValues.clear();
        root.addView(restChipsRow(SetRest.REST_OPTIONS), matchWrap());
        spacer(root, 10);

        setUndoButton = button("Desfazer série", CARD, TEXT, 14);
        setUndoButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { undoLastSavedSet(); }
        });
        root.addView(setUndoButton, matchWrap());
        spacer(root, 8);
        setEndButton = button("Encerrar", CARD2, DANGER, 15);
        setEndButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { endRunEarly(); }
        });
        root.addView(setEndButton, matchWrap());

        // Anel na extremidade como overlay fixo sobre a sessão.
        android.widget.FrameLayout frame =
                new android.widget.FrameLayout(this);
        frame.setBackgroundColor(BG);
        frame.addView(scroll(root), new android.widget.FrameLayout
                .LayoutParams(android.widget.FrameLayout.LayoutParams
                        .MATCH_PARENT,
                        android.widget.FrameLayout.LayoutParams
                                .MATCH_PARENT));
        edgeRingView = new EdgeRingView(this, ACCENT);
        frame.addView(edgeRingView, new android.widget.FrameLayout
                .LayoutParams(android.widget.FrameLayout.LayoutParams
                        .MATCH_PARENT,
                        android.widget.FrameLayout.LayoutParams
                                .MATCH_PARENT));
        presentScreen(frame, "setSession");
        updateSetSessionUi();
    }

    /** Atualização parcial: só painel/textos/anel que mudaram. */
    private void updateSetSessionUi() {
        if (setSession == null || setReadyPanel == null) return;
        boolean ready = setSession.state == SetRest.READY;
        setReadyPanel.setVisibility(ready ? View.VISIBLE : View.GONE);
        setRestPanel.setVisibility(ready ? View.GONE : View.VISIBLE);
        if (setArcView != null) {
            setArcView.setLabel(seriesProgressText().toUpperCase(Locale.US),
                    seriesProgressText());
        }
        if (setExerciseView != null) {
            String exName = exercise != null && exercise.length() > 0
                    ? exercise : "Máquina " + machine;
            setExerciseView.setTextSize(
                    ValueText.exerciseNameSizeSp(exName) * fontScale);
            setTextIfChanged(setExerciseView, exName);
        }
        if (setTargetView != null) {
            String target = fmt(weight) + "×" + reps;
            setTargetView.setTextSize(
                    (target.length() > 7 ? 40f : 50f) * fontScale);
            setTextIfChanged(setTargetView, target);
        }
        if (setRepsValue != null) {
            setTextIfChanged(setRepsValue, String.valueOf(reps));
        }
        if (edgeRingView != null) {
            edgeRingView.setVisibility(
                    ready ? View.GONE : View.VISIBLE);
        }
        if (!ready && restRingView != null) {
            long now = System.currentTimeMillis();
            int seconds = (int) ((setSession.remainingMs(now) + 999) / 1000);
            restRingView.setProgress(
                    setSession.remainingFraction(now), seconds);
            if (edgeRingView != null) {
                edgeRingView.setProgress(
                        setSession.remainingFraction(now));
            }
            if (restNextView != null) {
                setTextIfChanged(restNextView, "Próxima: "
                        + fmt(weight) + "×" + reps);
            }
        }
        if (setUndoButton != null) {
            setUndoButton.setVisibility(
                    hasUndoSet ? View.VISIBLE : View.GONE);
        }
        if (setEndButton != null) {
            setTextIfChanged(setEndButton,
                    setSession.completedSets > 0 ? "Encerrar" : "Cancelar");
        }
    }

    private void snapshotBeforeSave() {
        hasUndoSet = true;
        undoTodaySize = loadToday().size();
        undoMachine = machine;
        undoExercise = exercise == null ? "" : exercise;
        undoWeight = weight;
        undoReps = reps;
        undoRpe = rpe;
        undoTechnique = technique == null ? "" : technique;
        undoRunVolume = runVolume;
    }

    /** Check: salva a série e descansa só se ainda houver próxima. */
    private void completeCurrentSet() {
        if (setSession == null || setSession.state != SetRest.READY) return;
        if (weight <= 0 || reps <= 0) {
            Toast.makeText(this, "Informe peso e repetições",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        snapshotBeforeSave();
        int runMachine = machine;
        String runExercise = exercise;
        double runWeight = weight;
        int runReps = reps;
        saveSet();
        runVolume += runWeight * runReps;
        if (seriesRun != null) seriesRun.onSetSaved();
        boolean finished = setSession.completeSet(System.currentTimeMillis());

        // A condução mantém o contexto do exercício até terminar.
        machine = runMachine;
        exercise = runExercise;
        weight = runWeight;
        reps = runReps;
        refresh();

        if (finished) {
            setHandler.removeCallbacks(setTick);
            vibrateSetDone();
            showSetDone();
        } else {
            updateSetSessionUi();
            setHandler.removeCallbacks(setTick);
            setHandler.postDelayed(setTick, 100);
            tick();
        }
    }

    private void undoLastSavedSet() {
        if (setSession == null || !hasUndoSet) return;
        List<String> today = loadToday();
        if (today.size() > undoTodaySize) {
            today.remove(today.size() - 1);
            storeToday(today);
        }
        setHandler.removeCallbacks(setTick);
        if (!setSession.undoLastSet()) return;
        if (seriesRun != null && seriesRun.savedSets > 0) {
            seriesRun.savedSets--;
        }
        machine = undoMachine;
        exercise = undoExercise;
        weight = undoWeight;
        reps = undoReps;
        rpe = undoRpe;
        technique = undoTechnique;
        runVolume = undoRunVolume;
        hasUndoSet = false;
        refresh();
        if ("setDone".equals(currentScreen)) {
            // Desfez no resumo: a condução continua, FC religa.
            sessionFinished = false;
            hrSessionActive = true;
            replaceCurrentOnNextPresent = true;
            setReadyPanel = null;
            setRestPanel = null;
            showSetSession();
            startHeartRateAuto(false);
        } else {
            updateSetSessionUi();
        }
        tick();
    }

    private void skipSetRest() {
        if (setSession == null || setSession.state != SetRest.RESTING) return;
        setHandler.removeCallbacks(setTick);
        setSession.skipRest();
        updateSetSessionUi();
        tick();
    }

    private void onSetTick() {
        if (setSession == null || setSession.state != SetRest.RESTING) return;
        long now = System.currentTimeMillis();
        if (setSession.tick(now)) {
            vibrateNextSet();
            Toast.makeText(this, "Próxima série", Toast.LENGTH_SHORT).show();
            updateSetSessionUi();
            return;
        }
        updateSetSessionUi();
        setHandler.postDelayed(setTick, 100);
    }

    private void endRunEarly() {
        setHandler.removeCallbacks(setTick);
        if (setSession != null && setSession.completedSets > 0) {
            showSetDone();
        } else {
            endSetSession();
            seriesRun = null;
            returnToMain();
        }
    }

    /** Resumo curto: total gigante, pílulas e check para voltar. */
    private void showSetDone() {
        if (setSession == null) { returnToMain(); return; }
        setHandler.removeCallbacks(setTick);
        // Fim da condução: desliga o sensor e calcula as calorias.
        finishHrSession();
        int completed = setSession.completedSets;
        LinearLayout root = column();
        arcTitle(root, "Pronto");
        root.addView(heroText(String.valueOf(completed), 62, TEXT),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(62)));
        root.addView(mutedLabel(completed == 1 ? "SÉRIE" : "SÉRIES"),
                matchWrap());
        spacer(root, 10);
        root.addView(statPills(fmt2(runVolume) + " kg",
                exercise != null && exercise.length() > 0
                        ? exercise : "Máq. " + machine), matchWrap());
        spacer(root, 8);
        // Calorias + tempo da condução (v132).
        root.addView(statPills(
                sessionKcal > 0 ? "≈ " + Math.round(sessionKcal) + " kcal"
                        : "Sem FC",
                fmtDuration(sessionDurationSec)), matchWrap());
        if (sessionHrAvg > 0) {
            spacer(root, 8);
            TextView fc = text("FC média " + sessionHrAvg
                    + " · máx " + sessionHrMax + " bpm",
                    13, MUTED, true);
            fc.setGravity(Gravity.CENTER);
            fc.setSingleLine(true);
            fc.setIncludeFontPadding(false);
            root.addView(fc, matchWrap());
        }
        spacer(root, 14);
        root.addView(roundAction(RoundIconView.CHECK, "Voltar", 56,
                new Runnable() {
                    public void run() {
                        int total = seriesRun == null
                                ? completed : seriesRun.targetSets;
                        boolean finishedAll = setSession != null
                                && setSession.isComplete();
                        endSetSession();
                        seriesRun = null;
                        if (finishedAll && total > 1) {
                            Toast.makeText(MainActivity.this,
                                    total + " séries completas",
                                    Toast.LENGTH_LONG).show();
                        }
                        returnToMain();
                    }
                }), matchWrap());
        if (hasUndoSet) {
            spacer(root, 10);
            Button undo = button("Desfazer série", CARD, TEXT, 14);
            undo.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { undoLastSavedSet(); }
            });
            root.addView(undo, matchWrap());
        }
        presentScreen(scroll(root), "setDone");
    }

    /** Vibração curta dupla: hora da próxima série. */
    private void vibrateNextSet() {
        try {
            Vibrator vib = (Vibrator) getSystemService(
                    Context.VIBRATOR_SERVICE);
            if (vib != null) {
                vib.vibrate(VibrationEffect.createWaveform(
                        new long[]{0, 180, 120, 180}, -1));
            }
        } catch (Exception ignored) { }
    }

    /** Vibração longa: meta de séries completa. */
    private void vibrateSetDone() {
        vibrateDone();
    }

    /** Recorde pessoal (v4): compara com o histórico antes de salvar. */
    private String recordMessageBeforeSave(double volume) {
        return Stats.recordMessage(
                ExportData.parse(prefs.getAll()), machine, weight, volume);
    }

    // ---------- resumo semanal / dias (v4) ----------

    private TextView cardText(String txt, float size, int color, boolean bold) {
        TextView t = text(txt, size, color, bold);
        t.setBackground(roundedBorder(CARD, BORDER, 20));
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        return t;
    }

    private void showWeekly() {
        List<ExportData.Entry> entries = ExportData.parse(prefs.getAll());
        Stats.WeekSummary w = Stats.weekSummary(entries, LocalDate.now());

        LinearLayout root = column();
        arcTitle(root, "Semana");
        root.addView(heroText(String.valueOf(w.totalSets), 58, TEXT),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(58)));
        root.addView(mutedLabel(w.totalSets == 1 ? "SÉRIE" : "SÉRIES"),
                matchWrap());
        spacer(root, 10);
        double pct = Stats.percentChange(w.totalVolume, w.prevTotalVolume);
        String compare = Double.isNaN(pct) ? "—"
                : (pct >= 0 ? "▲ +" : "▼ ") + fmt2(Math.abs(pct)) + "%";
        root.addView(statPills(fmt2(w.totalVolume) + " kg", compare),
                matchWrap());
        spacer(root, 12);

        String[] dayNames = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};
        for (int i = 0; i < 7; i++) {
            root.addView(shortRow(dayNames[i],
                    w.setsPerDay[i] + " · " + fmt2(w.volumePerDay[i]) + " kg"),
                    matchWrap());
            spacer(root, 6);
        }
        if (!w.volumeByMachine.isEmpty()) {
            spacer(root, 6);
            root.addView(mutedLabel("MÁQUINAS"), matchWrap());
            spacer(root, 6);
            for (Map.Entry<String, Double> e : w.volumeByMachine.entrySet()) {
                root.addView(shortRow(e.getKey(),
                        fmt2(e.getValue()) + " kg"), matchWrap());
                spacer(root, 6);
            }
        }
        spacer(root, 4);
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "weekly");
    }

    private void showDays() {
        List<ExportData.Entry> entries = ExportData.parse(prefs.getAll());
        List<Stats.DayTotal> days = Stats.dayTotals(entries);

        LinearLayout root = column();
        arcTitle(root, "Dias");
        spacer(root, 10);

        if (days.isEmpty()) {
            TextView empty = text("Sem treinos", 15, MUTED, false);
            empty.setGravity(Gravity.CENTER);
            root.addView(empty, matchWrap());
            spacer(root, 10);
        } else {
            for (final Stats.DayTotal d : days) {
                Button b = button(ExportData.fmtDateBr(d.date) + "\n"
                        + d.sets + (d.sets == 1 ? " série" : " séries")
                        + " · " + fmt2(d.volume) + " kg", CARD, TEXT, 15);
                b.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { showDayDetail(d.date); }
                });
                root.addView(b, matchWrap());
                spacer(root, 6);
            }
        }
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "days");
    }

    private void showDayDetail(String date) {
        List<ExportData.Entry> entries = ExportData.parse(prefs.getAll());

        LinearLayout root = column();
        arcTitle(root, ExportData.fmtDateBr(date));
        spacer(root, 10);

        double total = 0;
        int count = 0;
        for (ExportData.Entry e : entries) {
            if (!e.date.equals(date)) continue;
            count++;
            total += e.volume;
            root.addView(cardText(count + ". " + e.time + " · Máq. " + e.machine
                    + (e.exercise.length() > 0 ? " · " + e.exercise : "")
                    + "\n" + fmt(e.weight) + " kg × " + e.reps
                    + " = " + fmt2(e.volume) + " kg", 15, TEXT, false), matchWrap());
            spacer(root, 6);
        }
        TextView summary = text(count + " séries · " + fmt2(total) + " kg", 16, ACCENT, true);
        summary.setGravity(Gravity.CENTER);
        root.addView(summary, matchWrap());
        spacer(root, 12);

        Button backDays = button("Dias", CARD2, TEXT, 15);
        backDays.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { navigateBack(); }
        });
        root.addView(backDays, matchWrap());
        spacer(root, 8);
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "day");
    }

    // ---------- esforço e grupo muscular ----------

    private java.util.Map<String, String> muscleOverrides() {
        java.util.Map<String, String> map = new java.util.HashMap<String, String>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (e.getKey().startsWith("muscle_") && e.getValue() instanceof String) {
                map.put(e.getKey().substring(7), (String) e.getValue());
            }
        }
        return map;
    }

    private String currentMuscle() {
        java.util.Map<String, String> overrides = muscleOverrides();
        // Correção manual do usuário (seletor de grupo) continua
        // mandando; sem ela, o grupo da máquina cadastrada (v134)
        // vale antes da inferência por palavra-chave — é o que
        // faz o cadastro recém-sincronizado aparecer na hora.
        // Só vale se o exercício atual é o da máquina cadastrada
        // (trocar o exercício na mão não herda grupo errado).
        boolean hasOverride = false;
        if (exercise != null && exercise.length() > 0) {
            for (String key : overrides.keySet()) {
                if (key != null && key.trim().equalsIgnoreCase(
                        exercise.trim())) {
                    hasOverride = true;
                    break;
                }
            }
        }
        if (!hasOverride) {
            Registry.Machine registered = registeredMachine();
            if (registered != null
                    && registered.group.length() > 0
                    && (registered.exercise.length() == 0
                            || exercise == null
                            || exercise.length() == 0
                            || Registry.norm(registered.exercise)
                                    .equals(Registry.norm(exercise)))) {
                return registered.group;
            }
        }
        return Features.muscleFor(exercise, overrides);
    }

    /**
     * RPE + técnica como duas pílulas lado a lado (v149, mock
     * aprovado): só contorno, ícone pequeno (medidor/check) +
     * texto, 86×36 dp cada. A técnica leva o contorno verde do
     * mock e o RPE ganha contorno verde quando escolhido
     * (refresh). Toque no RPE abre o seletor; toque na técnica
     * alterna Normal/Drop set/Bi-set/Até a falha, no lugar.
     */
    private View effortRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        OptionPill rpeBtn = new OptionPill(this, PillIconView.GAUGE,
                rpe > 0 ? "RPE " + fmt(rpe) : "RPE",
                ACCENT, rpe > 0, false, fontScale);
        rpeButton = rpeBtn;
        rpeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showRpePicker(); }
        });
        final String[] techs = {"", "Drop set", "Bi-set", "Até a falha"};
        OptionPill techBtn = new OptionPill(this, PillIconView.CHECK,
                technique.length() > 0 ? technique : "Normal",
                ACCENT, true, false, fontScale);
        techniqueButton = techBtn;
        techBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int idx = 0;
                for (int i = 0; i < techs.length; i++) {
                    if (techs[i].equals(technique)) idx = i;
                }
                technique = techs[(idx + 1) % techs.length];
                // Só a pílula muda, no lugar (refresh atualiza).
                refresh();
                tick();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(86), dp(HomeLayout.OPT_PILLS));
        lp.rightMargin = dp(4);
        row.addView(rpeBtn, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                dp(86), dp(HomeLayout.OPT_PILLS));
        lp2.leftMargin = dp(4);
        row.addView(techBtn, lp2);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                dp(HomeLayout.OPT_PILLS_WIDTH), dp(HomeLayout.OPT_PILLS));
        rowLp.gravity = Gravity.CENTER_HORIZONTAL;
        row.setLayoutParams(rowLp);
        return row;
    }

    private void showRpePicker() {
        LinearLayout root = column();
        arcTitle(root, "RPE");
        spacer(root, 4);
        TextView sub = text("6 leve · 10 máximo",
                13, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, matchWrap());
        spacer(root, 10);
        final double[] values = {0, 6, 7, 8, 8.5, 9, 9.5, 10};
        for (final double v : values) {
            Button b = button(v == 0 ? "Sem RPE" : "RPE " + fmt(v)
                    + " (RIR " + fmt(10 - v) + ")", CARD, TEXT, 16);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View view) {
                    rpe = v;
                    navigateBack(); // volta p/ Opções
                }
            });
            root.addView(b, matchWrap());
            spacer(root, 6);
        }
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "rpe");
    }

    private void showMusclePicker() {
        LinearLayout root = column();
        arcTitle(root, "Grupo");
        spacer(root, 4);
        TextView sub = text(exercise.length() > 0 ? exercise : "Sem exercício",
                13, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, matchWrap());
        spacer(root, 10);
        for (final String m : Features.MUSCLES) {
            Button b = button(m, CARD, TEXT, 16);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (exercise.length() > 0) {
                        prefs.edit().putString("muscle_" + exercise, m).apply();
                    } else {
                        Toast.makeText(MainActivity.this,
                                "Escolha um exercício primeiro", Toast.LENGTH_SHORT).show();
                    }
                    navigateBack(); // volta p/ Opções
                }
            });
            root.addView(b, matchWrap());
            spacer(root, 6);
        }
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "muscle");
    }

    // ---------- dados antigos de treino guiado (só sincronização) ----------
    // v148: as telas saíram do relógio a pedido do Alberto, mas os
    // dados guardados (pref "plans") NÃO são apagados e continuam
    // viajando no backup Bluetooth nos dois sentidos, para o
    // celular e para uma eventual volta da função.

    private List<Features.Plan> loadPlans() {
        String raw = prefs.getString("plans", "");
        if (raw == null || raw.length() == 0) {
            List<Features.Plan> def = Features.defaultPlans();
            savePlans(def);
            return def;
        }
        return Features.parsePlans(raw);
    }

    private void savePlans(List<Features.Plan> plans) {
        prefs.edit().putString("plans", Features.serializePlans(plans)).apply();
    }

    // ---------- frequência cardíaca automática (v11/v132) ----------

    /** Peso corporal registrado mais recente, ou 80 kg (estimativa). */
    private double bodyWeightKg() {
        List<Features.BodyEntry> body = Features.parseBody(prefs.getAll());
        for (int i = body.size() - 1; i >= 0; i--) {
            if (body.get(i).weightKg > 0) return body.get(i).weightKg;
        }
        return 80;
    }

    /**
     * FC automática (v132): liga ao iniciar a condução e desliga no
     * resumo/abandono. A permissão BODY_SENSORS é pedida UMA vez:
     * concedida, nunca mais pergunta; negada, fica lembrada e a
     * sessão segue sem FC (ativar depois em Ajustes, toque
     * explícito). No preview não pede nada.
     */
    private void startHeartRateAuto(boolean explicit) {
        if (isPreview()) {
            hrUnavailable = true;
            updateHrLiveView();
            if (explicit) {
                Toast.makeText(this, "FC indisponível no preview",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        boolean granted = checkSelfPermission(
                "android.permission.BODY_SENSORS")
                == PackageManager.PERMISSION_GRANTED;
        boolean asked = prefs.getBoolean("hr_permission_asked", false);
        int action = Features.hrPermissionAction(granted, asked, explicit);
        if (action == Features.HR_ASK) {
            prefs.edit().putBoolean("hr_permission_asked", true).apply();
            requestPermissions(
                    new String[]{"android.permission.BODY_SENSORS"}, 42);
            return;
        }
        if (action == Features.HR_SKIP) {
            hrUnavailable = true;
            updateHrLiveView();
            return;
        }
        startHeartSensor();
    }

    private void startHeartSensor() {
        if (hrActive) return;
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) {
            hrUnavailable = true;
            updateHrLiveView();
            return;
        }
        hrSensor = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE);
        if (hrSensor == null) {
            hrUnavailable = true;
            updateHrLiveView();
            return;
        }
        boolean ok = sensorManager.registerListener(hrListener, hrSensor,
                SensorManager.SENSOR_DELAY_NORMAL);
        hrActive = ok;
        hrUnavailable = !ok;
        updateHrLiveView();
    }

    private void stopHeartRate() {
        if (sensorManager != null && hrActive) {
            try { sensorManager.unregisterListener(hrListener); }
            catch (Exception ignored) { }
        }
        hrActive = false;
        hrCurrent = 0;
        updateHrLiveView();
    }

    /** Linha curta de FC na sessão/descanso (v132). */
    private void updateHrLiveView() {
        if (hrLiveView == null) return;
        String txt;
        if (isPreview()) {
            txt = "♥ FC no relógio";
        } else if (hrActive && hrCurrent > 0) {
            txt = "♥ " + hrCurrent + " bpm";
        } else if (hrActive) {
            txt = "♥ procurando…";
        } else if (hrUnavailable) {
            txt = "";
        } else {
            txt = "";
        }
        setTextIfChanged(hrLiveView, txt);
    }

    private String fmtDuration(long sec) {
        if (sec < 60) return sec + " s";
        long min = sec / 60;
        long rest = sec % 60;
        return rest == 0 ? min + " min" : min + " min " + rest + " s";
    }

    /**
     * Fim da condução (v132): desliga o sensor, calcula duração,
     * FC média/máxima e calorias (Keytel na FC média × minutos,
     * peso corporal registrado ou 80 kg) e grava kcal/duração na
     * última série salva — assim sincroniza por Bluetooth e aparece
     * no celular. Sem amostras de FC, kcal fica 0 ("Sem FC").
     */
    private void finishHrSession() {
        if (sessionFinished) return;
        sessionFinished = true;
        hrSessionActive = false;
        if (sessionStartMs > 0) {
            sessionDurationSec = Math.max(0,
                    (System.currentTimeMillis() - sessionStartMs) / 1000);
        }
        sessionHrAvg = hrSamples > 0
                ? (int) Math.round((double) hrSum / hrSamples) : 0;
        sessionHrMax = sessionHrMaxSeen;
        sessionKcal = Features.caloriesTotal(
                sessionHrAvg, bodyWeightKg(), sessionDurationSec);
        stopHeartRate();
        attachSessionStatsToLastSet();
    }

    private void attachSessionStatsToLastSet() {
        if (sessionDurationSec <= 0 && sessionKcal <= 0) return;
        List<String> today = loadToday();
        if (today.isEmpty()) return;
        String[] parts = today.get(today.size() - 1).split("\\|", -1);
        if (parts.length < 11) return;
        String[] out = new String[13];
        for (int i = 0; i < out.length; i++) {
            out[i] = i < parts.length ? parts[i] : "0";
        }
        if (sessionHrAvg > 0) out[9] = String.valueOf(sessionHrAvg);
        if (sessionHrMax > 0) out[10] = String.valueOf(sessionHrMax);
        out[11] = String.valueOf(Math.round(sessionKcal * 10.0) / 10.0);
        out[12] = String.valueOf(sessionDurationSec);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < out.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(out[i]);
        }
        today.set(today.size() - 1, sb.toString());
        storeToday(today);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 77 && btPermissionOk()
                && "sync".equals(currentScreen)) {
            startBtServer();
        }
        if (requestCode == 42) {
            // Pedida uma vez só (v132): o resultado fica lembrado.
            prefs.edit().putBoolean("hr_permission_asked", true).apply();
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                hrUnavailable = false;
                if (hrSessionActive) {
                    startHeartSensor();
                }
            } else {
                hrUnavailable = true;
                updateHrLiveView();
                Toast.makeText(this,
                        "FC desligada. Ative em Ajustes quando quiser.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    /**
     * Lembrete de treino já configurado (v13): a tela de metas
     * saiu do relógio na v148, mas um lembrete ligado continua
     * agendado ao abrir o app e a pref é preservada.
     */
    private void scheduleReminder() {
        try {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            Intent intent = new Intent(this, ReminderReceiver.class);
            intent.setAction("com.alberto.treinocalc.LEMBRETE");
            PendingIntent pi = PendingIntent.getBroadcast(this, 7, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            if (am == null) return;
            if (!prefs.getBoolean("reminder_on", false)) {
                am.cancel(pi);
                return;
            }
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(java.util.Calendar.HOUR_OF_DAY, prefs.getInt("reminder_hour", 18));
            cal.set(java.util.Calendar.MINUTE, 0);
            cal.set(java.util.Calendar.SECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                cal.add(java.util.Calendar.DAY_OF_YEAR, 1);
            }
            am.setRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, pi);
        } catch (Exception ignored) {
            // lembrete é opcional; nunca derruba o app
        }
    }

    // ---------- ajustes / polimento (v15) ----------

    private void showSettings() {
        LinearLayout root = column();
        arcTitle(root, "Ajustes");
        root.addView(mutedLabel("COR"), matchWrap());
        spacer(root, 6);
        final String[] names = {"Verde", "Azul", "Laranja", "Roxo"};
        final int[] colors = {DEFAULT_ACCENT,
                Color.parseColor("#38BDF8"), Color.parseColor("#FB923C"),
                Color.parseColor("#C084FC")};
        for (int i = 0; i < names.length; i++) {
            final int color = colors[i];
            Button b = button((ACCENT == color ? "✓ " : "") + names[i],
                    CARD, color, 16);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    ACCENT = color;
                    prefs.edit().putInt("theme_accent", color).apply();
                    showSettings();
                }
            });
            root.addView(b, matchWrap());
            spacer(root, 6);
        }
        spacer(root, 6);
        root.addView(mutedLabel("DESCANSO"), matchWrap());
        spacer(root, 5);
        restChipButtons.clear();
        restChipValues.clear();
        root.addView(restChipsRow(SetRest.REST_OPTIONS), matchWrap());
        spacer(root, 12);

        final boolean big = prefs.getBoolean("font_big", false);
        Button font = button("Fonte grande: " + (big ? "ligada" : "desligada"),
                CARD2, TEXT, 15);
        font.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !big;
                prefs.edit().putBoolean("font_big", now).apply();
                fontScale = now ? 1.18f : 1f;
                showSettings();
            }
        });
        root.addView(font, matchWrap());
        spacer(root, 8);
        Button goalBtn = button("Objetivo: " + Advanced.goalLabel(currentGoal()),
                CARD2, TEXT, 15);
        goalBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String[] goals = {"hipertrofia", "força", "resistência", "emagrecimento"};
                String cur = prefs.getString("goal", "hipertrofia");
                int idx = 0;
                for (int i = 0; i < goals.length; i++) if (goals[i].equals(cur)) idx = i;
                prefs.edit().putString("goal", goals[(idx + 1) % goals.length]).apply();
                showSettings();
            }
        });
        root.addView(goalBtn, matchWrap());
        spacer(root, 8);
        Button langBtn = button("Idioma: " + prefs.getString("lang", "pt"),
                CARD2, TEXT, 15);
        langBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String cur = prefs.getString("lang", "pt");
                String next = "pt".equals(cur) ? "en" : "en".equals(cur) ? "es" : "pt";
                prefs.edit().putString("lang", next).apply();
                showSettings();
            }
        });
        root.addView(langBtn, matchWrap());
        spacer(root, 8);
        // FC automática (v132): estado + ativar sem ficar pedindo.
        boolean hrGranted = !isPreview() && checkSelfPermission(
                "android.permission.BODY_SENSORS")
                == PackageManager.PERMISSION_GRANTED;
        Button hrBtn = button(isPreview() ? "FC automática: preview"
                : hrGranted ? "FC automática: ligada"
                : "FC automática: ativar", CARD2, TEXT, 15);
        hrBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (isPreview()) {
                    Toast.makeText(MainActivity.this,
                            "FC indisponível no preview",
                            Toast.LENGTH_SHORT).show();
                } else if (checkSelfPermission(
                        "android.permission.BODY_SENSORS")
                        == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(MainActivity.this,
                            "FC liga sozinha ao iniciar a série",
                            Toast.LENGTH_SHORT).show();
                } else {
                    startHeartRateAuto(true);
                }
            }
        });
        root.addView(hrBtn, matchWrap());
        spacer(root, 12);
        TextView about = text("Treino " + appVersionName()
                + "\nTela sempre ligada no app: usa mais bateria.",
                12, MUTED, false);
        about.setGravity(Gravity.CENTER);
        root.addView(about, matchWrap());
        spacer(root, 10);
        root.addView(backButton(), matchWrap());
        presentScreen(scroll(root), "settings");
    }

    // ---------- sincronização (apenas Bluetooth) ----------

    private void showSync() {
        stopBtServer();
        LinearLayout root = column();
        arcTitle(root, "Sincronizar");
        spacer(root, 4);
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        RoundIconView bluetooth = new RoundIconView(this,
                RoundIconView.BLUETOOTH, false, ACCENT, "Bluetooth");
        bluetooth.setClickable(false);
        bluetooth.setFocusable(false);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                dp(64), dp(64));
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        hero.addView(bluetooth, iconLp);
        spacer(hero, 6);
        hero.addView(heroText("Bluetooth", 24, TEXT), matchWrap());
        root.addView(hero, matchWrap());
        spacer(root, 6);

        btStatus = text(isPreview() ? "Preview" : "Preparando", 15, ACCENT, true);
        btStatus.setGravity(Gravity.CENTER);
        btStatus.setSingleLine(false);
        root.addView(btStatus, matchWrap());
        String lastSync = prefs.getString("bt_last_sync", "");
        if (lastSync.length() > 0) {
            spacer(root, 4);
            TextView last = text(lastSync, 12, MUTED, false);
            last.setGravity(Gravity.CENTER);
            last.setSingleLine(true);
            last.setEllipsize(android.text.TextUtils.TruncateAt.END);
            root.addView(last, matchWrap());
        }
        spacer(root, 10);
        root.addView(roundAction(RoundIconView.CLOSE, "Parar", 52,
                new Runnable() {
                    public void run() {
                        stopBtServer();
                        navigateBack();
                    }
                }), matchWrap());
        // v149: Ajustes voltou p/ o Menu (diamante); a pílula
        // que morava aqui na v148 saiu.
        presentScreen(scroll(root), "sync");
        startBtServer();
    }

    private Button backButton() {
        Button back = button("‹ Voltar", ACCENT_DARK, ACCENT, 16);
        back.setMinHeight(dp(52));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { navigateBack(); }
        });
        return back;
    }

    private Advanced.Goal currentGoal() {
        return Advanced.parseGoal(prefs.getString("goal", "hipertrofia"));
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        // Coroa no teclado em anel (v131): ajusta o valor no centro.
        if (event.getAction() == MotionEvent.ACTION_SCROLL
                && "keypad".equals(currentScreen)
                && activeRingBuffer != null && activeRingView != null) {
            float scroll = event.getAxisValue(MotionEvent.AXIS_SCROLL);
            if (scroll != 0) {
                activeRingBuffer.adjustBy(activeRingCurrent,
                        (scroll > 0 ? -1 : 1) * activeRingStep);
                activeRingView.setValue(activeRingBuffer.display(), false);
                tick();
                return true;
            }
        }
        // Coroa giratória (v34): ajusta peso na tela principal.
        if (event.getAction() == MotionEvent.ACTION_SCROLL
                && "main".equals(currentScreen)) {
            float scroll = event.getAxisValue(MotionEvent.AXIS_SCROLL);
            if (scroll != 0) {
                weight = Math.max(0, weight + (scroll > 0 ? -2.5 : 2.5));
                refresh();
                return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    // ---------- Bluetooth sync (v21-30) ----------
    private void setBtStatus(final String msg) {
        runOnUiThread(new Runnable() {
            public void run() {
                if (btStatus != null) btStatus.setText(msg);
            }
        });
    }

    private boolean btPermissionOk() {
        if (Build.VERSION.SDK_INT < 31) return true;
        return checkSelfPermission("android.permission.BLUETOOTH_CONNECT")
                == PackageManager.PERMISSION_GRANTED;
    }

    private void startBtServer() {
        if (isPreview()) {
            setBtStatus("Preview");
            return;
        }
        if (btRunning) return;
        if (!btPermissionOk()) {
            setBtStatus("Permitir Bluetooth");
            // Só CONNECT: SCAN não é necessário para escutar/conectar em
            // aparelho já pareado, e pedir os dois só cria chance de
            // negação parcial confundir o fluxo.
            requestPermissions(new String[]{
                    "android.permission.BLUETOOTH_CONNECT"}, 77);
            return;
        }
        final BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            setBtStatus("Indisponível");
            return;
        }
        if (!adapter.isEnabled()) {
            setBtStatus("Bluetooth desligado");
            return;
        }
        final int gen = ++btGeneration;
        btRunning = true;
        setBtStatus("Preparando");
        // Dois canais ao mesmo tempo (v121): seguro e inseguro, UUIDs
        // diferentes. Relógio pareado pelo app Wearable pode recusar o
        // canal seguro de um app comum; o celular tenta o seguro e cai
        // para o inseguro automaticamente.
        startBtListener(adapter, gen, true);
        startBtListener(adapter, gen, false);
        // Trava de segurança: a tela de sincronização não fica escutando
        // para sempre se o Alberto esquecer ela aberta (bateria/privacidade).
        final Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            public void run() {
                if (gen == btGeneration && btRunning
                        && "sync".equals(currentScreen)) {
                    stopBtServer();
                    returnToMain();
                    Toast.makeText(MainActivity.this,
                            "Sincronização encerrada após 10 minutos.",
                            Toast.LENGTH_LONG).show();
                }
            }
        }, 10 * 60 * 1000L);
    }

    private void startBtListener(final BluetoothAdapter adapter,
                                 final int gen, final boolean secure) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                BluetoothServerSocket server = null;
                try {
                    server = secure
                            ? adapter.listenUsingRfcommWithServiceRecord(
                                    "TreinoCalc",
                                    java.util.UUID.fromString(
                                            BtProtocol.SERVICE_UUID))
                            : adapter.listenUsingInsecureRfcommWithServiceRecord(
                                    "TreinoCalc",
                                    java.util.UUID.fromString(
                                            BtProtocol.SERVICE_UUID_INSECURE));
                    if (gen != btGeneration || !btRunning) {
                        try { server.close(); } catch (Exception ignored) { }
                        return;
                    }
                    if (secure) btServerSecure = server;
                    else btServerInsecure = server;
                    if (btSocket == null) {
                        setBtStatus("Pronto");
                    }
                    while (btRunning && gen == btGeneration) {
                        BluetoothSocket socket = server.accept();
                        // Um cliente por vez: se o celular tentar os dois
                        // canais, o segundo espera o primeiro terminar.
                        synchronized (btClientLock) {
                            if (!btRunning || gen != btGeneration) {
                                try { socket.close(); }
                                catch (Exception ignored) { }
                                break;
                            }
                            btSocket = socket;
                            try {
                                handleBtClient(socket, gen, secure);
                            } finally {
                                try { socket.close(); }
                                catch (Exception ignored) { }
                                if (btSocket == socket) btSocket = null;
                            }
                        }
                        if (btRunning && gen == btGeneration) {
                            setBtStatus("Pronto");
                        }
                    }
                } catch (Exception e) {
                    // Só a geração atual pode mexer no estado/status.
                    // Thread velha acordando do accept() fechado não
                    // derruba o servidor novo (corrida da v120).
                    if (gen == btGeneration && btRunning) {
                        setBtStatus("Tentando outro canal");
                    }
                } finally {
                    if (server != null) {
                        try { server.close(); } catch (Exception ignored) { }
                    }
                    if (btServerSecure == server) btServerSecure = null;
                    if (btServerInsecure == server) btServerInsecure = null;
                }
            }
        }, secure ? "treino-bt-seguro" : "treino-bt-reserva");
        t.setDaemon(true);
        t.start();
    }

    private void stopBtServer() {
        btGeneration++; // invalida threads de gerações anteriores
        btRunning = false;
        BluetoothSocket socket = btSocket;
        btSocket = null;
        if (socket != null) {
            try { socket.close(); } catch (Exception ignored) { }
        }
        BluetoothServerSocket secure = btServerSecure;
        btServerSecure = null;
        if (secure != null) {
            try { secure.close(); } catch (Exception ignored) { }
        }
        BluetoothServerSocket insecure = btServerInsecure;
        btServerInsecure = null;
        if (insecure != null) {
            try { insecure.close(); } catch (Exception ignored) { }
        }
    }

    private String backupFullText() {
        Registry.Data data = registry;
        return Features.backupFull(ExportData.parse(prefs.getAll()),
                Features.parseBody(prefs.getAll()),
                Features.parseCardio(prefs.getAll()), loadPlans(),
                data == null ? null : Registry.serialize(data));
    }

    /** Mescla backup recebido; retorna mensagem ou null se inválido. */
    private String applyBackupMerge(String backupText) {
        Features.BackupFull full = Features.parseBackupFull(backupText);
        if (full == null || full.entries == null) return null;
        snapshotLogsForUndo();
        List<ExportData.Entry> existing = ExportData.parse(prefs.getAll());
        ExportData.MergeResult result = ExportData.merge(existing, full.entries);
        java.util.Map<String, StringBuilder> byDay =
                new java.util.TreeMap<String, StringBuilder>();
        for (ExportData.Entry e : result.merged) {
            StringBuilder day = byDay.get(e.date);
            if (day == null) {
                day = new StringBuilder();
                byDay.put(e.date, day);
            }
            if (day.length() > 0) day.append('\n');
            day.append(ExportData.storageLine(e));
        }
        SharedPreferences.Editor editor = prefs.edit();
        for (Map.Entry<String, StringBuilder> e : byDay.entrySet()) {
            editor.putString("log_" + e.getKey(), e.getValue().toString());
        }
        for (Features.BodyEntry b : Features.mergeBody(
                Features.parseBody(prefs.getAll()), full.body)) {
            editor.putString("body_" + b.date,
                    b.weightKg + "|" + b.waistCm + "|" + b.armCm);
        }
        StringBuilder cardioSb = new StringBuilder();
        for (Features.CardioEntry c : Features.mergeCardio(
                Features.parseCardio(prefs.getAll()), full.cardio)) {
            if (cardioSb.length() > 0) cardioSb.append('\n');
            cardioSb.append(c.date).append('|').append(c.time).append('|')
                    .append(ExportData.csvSafe(c.type)).append('|')
                    .append(c.minutes).append('|').append(c.km).append('|')
                    .append(c.kcal);
        }
        if (cardioSb.length() > 0) editor.putString("cardio_log", cardioSb.toString());
        if (full.plans != null && !full.plans.isEmpty()) {
            editor.putString("plans", Features.serializePlans(full.plans));
        }
        // Cadastro de máquinas/grupos (v134): mescla com o daqui
        // (quem chega vence por número, grupos em união) e salva
        // no mesmo editor. Backup antigo sem cadastro não apaga
        // o cadastro local.
        boolean registryChanged = false;
        if (full.registryText != null
                && full.registryText.trim().length() > 0) {
            Registry.Data mergedRegistry = Registry.merge(registry,
                    Registry.parse(full.registryText));
            registry = mergedRegistry;
            editor.putString("registry", Registry.serialize(mergedRegistry));
            registryChanged = true;
        }
        editor.putString("last_sync", new SimpleDateFormat(
                "dd/MM/yyyy HH:mm", Locale.US).format(new Date()));
        editor.apply();
        if (registryChanged) {
            // Chegou pela thread do Bluetooth: o rótulo de grupo
            // da home (currentMuscle) atualiza na thread da UI.
            runOnUiThread(new Runnable() {
                public void run() {
                    if ("main".equals(currentScreen)) refresh();
                }
            });
        }
        return result.added + " série(s) nova(s), " + result.duplicates
                + " já existiam. Total: " + result.merged.size() + ".";
    }

    private void snapshotLogsForUndo() {
        try {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                if (e.getKey().startsWith("log_")
                        && e.getValue() instanceof String) {
                    sb.append(e.getKey()).append('\t')
                            .append(((String) e.getValue()).replace('\n', '\u0001'))
                            .append('\n');
                }
            }
            prefs.edit().putString("undo_logs", sb.toString()).apply();
        } catch (Exception ignored) { }
    }

    private boolean undoLastChange() {
        String raw = prefs.getString("undo_logs", "");
        if (raw.length() == 0) return false;
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : new ArrayList<String>(prefs.getAll().keySet())) {
            if (key.startsWith("log_")) editor.remove(key);
        }
        for (String line : raw.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0) {
                editor.putString(line.substring(0, tab),
                        line.substring(tab + 1).replace('\u0001', '\n'));
            }
        }
        editor.remove("undo_logs");
        editor.apply();
        return true;
    }

    private void handleBtClient(BluetoothSocket socket, final int gen,
                                boolean secure) {
        String peer = "celular";
        try {
            if (btPermissionOk() && socket.getRemoteDevice() != null
                    && socket.getRemoteDevice().getName() != null) {
                peer = socket.getRemoteDevice().getName();
            }
        } catch (Exception ignored) { }
        String etapa = "conectado, aguardando identificação do celular";
        setBtStatus("Conectado");
        try {
            BtProtocol.FrameReader reader =
                    new BtProtocol.FrameReader(socket.getInputStream());
            OutputStream out = socket.getOutputStream();
            BtProtocol.Reassembler reassembler = new BtProtocol.Reassembler();
            byte[] lastSentData = null;
            int lastTransferId = 0;
            int seq = 1;
            BtProtocol.Frame f;
            while (btRunning && gen == btGeneration
                    && (f = reader.readFrame()) != null) {
                if (f.type == BtProtocol.HELLO) {
                    etapa = "identificação do celular";
                    BtProtocol.Hello hello = BtProtocol.parseHello(f.payload);
                    if (!hello.isProtocolCompatible()) {
                        BtProtocol.writeTextFrame(out, BtProtocol.ERROR,
                                seq++, "Versão de protocolo incompatível");
                        setBtStatus("Atualize os apps");
                        return;
                    }
                    List<ExportData.Entry> entries =
                            ExportData.parse(prefs.getAll());
                    String last = entries.isEmpty() ? ""
                            : entries.get(entries.size() - 1).date + " "
                            + entries.get(entries.size() - 1).exercise;
                    BtProtocol.writeFrame(out, BtProtocol.HELLO_ACK, seq++,
                            BtProtocol.buildHelloPayload(
                                    appVersionName(), "watch", Build.MODEL,
                                    entries.size(), last));
                    etapa = "identificado, aguardando pedido de dados";
                    setBtStatus("Sincronizando");
                } else if (f.type == BtProtocol.PING) {
                    BtProtocol.writeTextFrame(out, BtProtocol.PONG, seq++,
                            "ok");
                } else if (f.type == BtProtocol.REQUEST_DATA) {
                    etapa = "enviando dados ao celular";
                    setBtStatus("Enviando");
                    lastSentData = backupFullText().getBytes("UTF-8");
                    lastTransferId =
                            (int) (System.currentTimeMillis() & 0x7fffffff);
                    for (byte[] chunk : BtProtocol.splitChunks(
                            lastTransferId, lastSentData)) {
                        BtProtocol.writeFrame(out, BtProtocol.DATA_CHUNK,
                                seq++, chunk);
                    }
                    BtProtocol.writeFrame(out, BtProtocol.DATA_END, seq++,
                            BtProtocol.buildDataEnd(
                                    lastTransferId, lastSentData));
                    etapa = "dados enviados, aguardando confirmação";
                    setBtStatus("Confirmando");
                } else if (f.type == BtProtocol.NACK) {
                    etapa = "re-enviando pedaços que faltaram";
                    if (lastSentData != null) {
                        for (Integer idx : BtProtocol.parseMissingList(
                                f.payloadText())) {
                            BtProtocol.writeFrame(out, BtProtocol.DATA_CHUNK,
                                    seq++, BtProtocol.chunkPayload(
                                            lastTransferId, lastSentData,
                                            idx.intValue()));
                        }
                        BtProtocol.writeFrame(out, BtProtocol.DATA_END, seq++,
                                BtProtocol.buildDataEnd(
                                        lastTransferId, lastSentData));
                    }
                } else if (f.type == BtProtocol.ACK) {
                    prefs.edit().putString("last_sync",
                            new SimpleDateFormat("dd/MM/yyyy HH:mm",
                                    Locale.US).format(new Date())).apply();
                    etapa = "sincronizado";
                    setBtStatus("Concluído ✓");
                } else if (f.type == BtProtocol.PUSH_DATA) {
                    etapa = "recebendo dados do celular";
                    reassembler.reset();
                    setBtStatus("Recebendo");
                } else if (f.type == BtProtocol.DATA_CHUNK) {
                    etapa = "recebendo dados do celular";
                    reassembler.accept(f.payload);
                } else if (f.type == BtProtocol.DATA_END) {
                    etapa = "conferindo dados recebidos";
                    if (reassembler.isComplete()) {
                        String text = new String(reassembler.assemble(),
                                "UTF-8");
                        String msg = applyBackupMerge(text);
                        BtProtocol.writeTextFrame(out, BtProtocol.RESULT,
                                seq++, msg == null
                                        ? "ERRO: backup inválido, nada mudou."
                                        : "OK: " + msg);
                        setBtStatus(msg == null ? "Recusado" : "Recebido ✓");
                        reassembler.reset();
                        etapa = "sincronizado";
                    } else {
                        BtProtocol.writeTextFrame(out, BtProtocol.NACK, seq++,
                                BtProtocol.buildMissingList(
                                        reassembler.missingIndexes()));
                    }
                } else if (f.type == BtProtocol.BYE) {
                    return;
                }
            }
        } catch (Exception e) {
            if (btRunning && gen == btGeneration) {
                setBtStatus("Tente de novo");
            }
        }
        // Streams/socket são fechados por quem chamou (loop do listener).
    }

    private String appVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "11.2";
        }
    }


    @Override
    protected void onResume() {
        super.onResume();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (setSession != null && setSession.state == SetRest.RESTING) {
            setHandler.removeCallbacks(setTick);
            setHandler.post(setTick);
        }
        // Voltou para a tela de sincronização: garante o Bluetooth de pé
        // (ex.: depois do diálogo de permissão).
        // Voltou do diálogo de permissão/ambient no meio da condução:
        // religa o sensor sem pedir permissão de novo.
        if (hrSessionActive && !hrActive && !isPreview()
                && checkSelfPermission("android.permission.BODY_SENSORS")
                        == PackageManager.PERMISSION_GRANTED) {
            startHeartSensor();
        }
        if ("sync".equals(currentScreen) && btPermissionOk()) {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            startBtServer();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Na tela de sincronização, NÃO derruba os servidores só porque a
        // tela apagou/ambient ou um diálogo apareceu (v121): era outro
        // jeito de o celular encontrar o canal fechado. Quem encerra é
        // Parar/Voltar, sair da tela, ou o limite de 10 minutos.
        if (!"sync".equals(currentScreen)) {
            stopBtServer();
        }
        // No meio da condução, pausar (diálogo/ambient) não desliga
        // a FC; quem desliga é o resumo/abandono (v132).
        if (!hrSessionActive) stopHeartRate();
        setHandler.removeCallbacks(setTick);
    }

    @Override
    protected void onDestroy() {
        setHandler.removeCallbacks(setTick);
        hrSessionActive = false;
        stopHeartRate();
        stopBtServer();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // Mesmo caminho do arrastar para o lado: uma tela por vez.
        // Na raiz, o voltar do sistema sai do app.
        if (!navigateBack()) super.onBackPressed();
    }
}
