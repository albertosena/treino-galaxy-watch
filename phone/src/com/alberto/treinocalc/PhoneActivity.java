package com.alberto.treinocalc;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Treino no celular (v142): redesign profissional em 4 abas
 * (Início / Máquinas / Grupos / Histórico), cadastro de máquinas e
 * grupos (Registry), fotos das máquinas, sincronização apenas por
 * Bluetooth e cópia local dos dados. Sem dependências externas:
 * Views programáticas, pt-BR, tema escuro/verde do conceito aprovado.
 */
public class PhoneActivity extends Activity {

    private static final int REQ_IMPORT = 42;
    private static final int REQ_PHOTO = 43;
    private static final long AUTO_SYNC_COOLDOWN_MS = 5 * 60 * 1000L;
    private static final double GROUP_WEEK_GOAL_SETS = 10.0;

    private static final int BG = 0xFF05080C;
    private static final int CARD = 0xFF121A24;
    private static final int CARD2 = 0xFF1A2534;
    private static final int BORDER = 0xFF24344A;
    private static final int ACCENT = 0xFF8BE82E;
    private static final int ACCENT2 = 0xFF22C55E;
    private static final int ACCENT_DARK = 0xFF1A2E12;
    private static final int TEXT = 0xFFF2F6FA;
    private static final int MUTED = 0xFF9FB0C3;
    private static final int DANGER = 0xFFFF8A80;
    // Home v138 (mockup): cartão slate e borda mais neutros que o resto
    private static final int HOME_CARD = 0xFF141A22;
    private static final int HOME_BORDER = 0xFF232D3A;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static final int TAB_HOME = 0;
    private static final int TAB_MACHINES = 1;
    private static final int TAB_GROUPS = 2;
    private static final int TAB_HISTORY = 3;

    private SharedPreferences prefs;
    private List<ExportData.Entry> entries = new ArrayList<ExportData.Entry>();
    private Registry.Data registry;

    private FrameLayout content;
    private LinearLayout navBar;
    private int currentTab = TAB_HOME;
    private String searchQuery = "";
    private String machineQuery = "";
    private String machineGroupFilter = null; // filtro dos sliders (v141)
    private int progressWeeks = 4;
    private String progressKey = null; // null = padrão (mais treinado)

    /** Tela secundária aberta sobre a aba (formulário, detalhe, ajustes). */
    private interface ViewFactory { View create(); }
    private ViewFactory secondaryFactory;
    private boolean secondaryForm = false;
    private Runnable secondaryBack;

    private boolean syncing = false;
    private String statusMessage = "";
    private boolean statusError = false;

    // estado do formulário de máquina (foto escolhida antes de salvar)
    private String formPhoto = "";
    private Registry.Machine formExisting;
    private LinearLayout formPhotoBox;
    private EditText formNumberInput;
    private EditText formGroupInput;

    private final Map<String, Bitmap> photoCache = new HashMap<String, Bitmap>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("treinocalc_celular", MODE_PRIVATE);
        loadLocal();
        loadRegistry();
        if (prefs.getString("pin_record", "").length() > 0) {
            showPinLock();
        } else {
            setContentView(buildShell());
            showTab(TAB_HOME);
            maybeAutoSync();
        }
    }

    @Override
    public void onBackPressed() {
        if (secondaryFactory != null) {
            Runnable back = secondaryBack;
            if (back != null) back.run();
            else showTab(currentTab);
        } else {
            super.onBackPressed();
        }
    }

    private void showPinLock() {
        LinearLayout root = column();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView logo = text("T", 44, ACCENT, true);
        logo.setGravity(Gravity.CENTER);
        root.addView(logo);
        TextView title = text("TREINO", 28, TEXT, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = text("Digite seu PIN para abrir.", 15, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);
        final EditText pin = input("PIN", true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setGravity(Gravity.CENTER);
        root.addView(pin);
        final TextView err = text("", 14, DANGER, false);
        err.setGravity(Gravity.CENTER);
        Button unlock = button("Abrir", true);
        unlock.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                PinLock lock = PinLock.parse(prefs.getString("pin_state", ""));
                long now = System.currentTimeMillis();
                if (lock != null && lock.isLocked(now)) {
                    err.setText("Muitas tentativas. Aguarde "
                            + (lock.remainingLockMs(now) / 1000 + 1) + "s.");
                    return;
                }
                if (PinLock.verify(pin.getText().toString(),
                        prefs.getString("pin_record", ""))) {
                    prefs.edit().remove("pin_state").apply();
                    setContentView(buildShell());
                    showTab(TAB_HOME);
                    maybeAutoSync();
                } else {
                    if (lock == null) lock = new PinLock();
                    lock.recordFailure(now);
                    prefs.edit().putString("pin_state", lock.serialize()).apply();
                    err.setText("PIN incorreto.");
                }
            }
        });
        root.addView(unlock);
        root.addView(err);
        setContentView(page(root));
    }

    // ---------------- dados locais ----------------

    private void loadLocal() {
        String backup = prefs.getString("backup", "");
        List<ExportData.Entry> parsed = backup.length() == 0
                ? null : ExportData.parseBackup(backup);
        entries = parsed != null ? parsed : new ArrayList<ExportData.Entry>();
    }

    private void persist() {
        prefs.edit().putString("backup", ExportData.toBackup(entries)).apply();
        try { TreinoWidgetProvider.updateAll(this); } catch (Exception ignored) { }
    }

    private static List<String> defaultGroups() {
        return new ArrayList<String>(Arrays.asList(
                "Peito", "Costas", "Pernas", "Ombros", "Braços", "Core"));
    }

    /** Data vazia obtida pela própria API do Registry (sem assumir construtor). */
    private Registry.Data emptyRegistry() {
        Registry.Data d = null;
        try { d = Registry.parse(""); } catch (Exception ignored) { }
        if (d == null) {
            try { d = Registry.parseSeedJson("{}"); } catch (Exception ignored) { }
        }
        if (d != null) {
            if (d.machines == null) d.machines = new ArrayList<Registry.Machine>();
            if (d.groups == null) d.groups = new ArrayList<String>();
            if (d.exercises == null) d.exercises = new ArrayList<Registry.Exercise>();
        }
        return d;
    }

    private void normalizeRegistry() {
        if (registry == null) registry = emptyRegistry();
        if (registry == null) return;
        if (registry.machines == null) {
            registry.machines = new ArrayList<Registry.Machine>();
        }
        if (registry.groups == null) registry.groups = new ArrayList<String>();
        if (registry.exercises == null) {
            registry.exercises = new ArrayList<Registry.Exercise>();
        }
        Collections.sort(registry.machines,
                new Comparator<Registry.Machine>() {
                    public int compare(Registry.Machine a, Registry.Machine b) {
                        return a.number - b.number;
                    }
                });
    }

    /**
     * Cadastro de máquinas/grupos em prefs "registry" (Registry.serialize).
     * Na primeira vez (chave ausente), carrega o seed dos assets
     * (seed-maquinas.json); se o seed falhar, usa os grupos padrão.
     */
    private void loadRegistry() {
        registry = null;
        if (prefs.contains("registry")) {
            try {
                registry = Registry.parse(prefs.getString("registry", ""));
            } catch (Exception ignored) {
                registry = null;
            }
        }
        normalizeRegistry();
        // Semente Pratique (v135): mescla sempre, sem sobrescrever
        // cadastro do usuário (mergeSeed só adiciona o que falta),
        // para instalações existentes receberem máquinas/exercícios.
        try {
            InputStream in = getAssets().open("seed-maquinas.json");
            String json = readAll(in, 4 * 1024 * 1024);
            Registry.Data seed = Registry.parseSeedJson(json);
            if (seed != null) {
                registry = Registry.mergeSeed(registry, seed);
            }
        } catch (Exception ignored) { }
        normalizeRegistry();
        if (registry != null && registry.groups.isEmpty()
                && registry.machines.isEmpty()) {
            registry.groups = defaultGroups();
        }
        persistRegistry();
    }

    private void persistRegistry() {
        normalizeRegistry();
        if (registry == null) return;
        prefs.edit().putString("registry", registryText()).apply();
    }

    private String registryText() {
        if (registry == null) return "";
        String text = Registry.serialize(registry);
        return text == null ? "" : text;
    }

    /** Cópia do cadastro (round-trip serialize/parse) p/ uso em thread. */
    private Registry.Data registrySnapshot() {
        try {
            Registry.Data copy = Registry.parse(registryText());
            if (copy != null) {
                if (copy.machines == null) {
                    copy.machines = new ArrayList<Registry.Machine>();
                }
                if (copy.groups == null) copy.groups = new ArrayList<String>();
                return copy;
            }
        } catch (Exception ignored) { }
        return registry;
    }

    /**
     * Mescla um cadastro recebido (relógio/importação) sem apagar o
     * cadastro local: Registry.merge(local, recebido).
     */
    private void mergeRegistryText(String incomingText) {
        if (incomingText == null || incomingText.trim().length() == 0) return;
        try {
            Registry.Data incoming = Registry.parse(incomingText);
            if (incoming == null) return;
            Registry.Data merged = Registry.merge(registrySnapshot(), incoming);
            if (merged != null) {
                registry = merged;
                normalizeRegistry();
                persistRegistry();
            }
        } catch (Exception ignored) { }
    }

    // ---------------- utilidades de UI ----------------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) d.setStroke(Math.max(1, dp(1)), strokeColor);
        return d;
    }

    private GradientDrawable oval(int color, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        if (strokeColor != 0) d.setStroke(Math.max(1, dp(1)), strokeColor);
        return d;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }


    // ---------------- ícones desenhados (sem emoji, v136) ----------------

    private static final int ICON_HOME = 0;
    private static final int ICON_DUMBBELL = 1;
    private static final int ICON_GRID = 2;
    private static final int ICON_CLOCK = 3;
    private static final int ICON_GEAR = 4;
    private static final int ICON_SEARCH = 5;
    private static final int ICON_FLAME = 6;
    private static final int ICON_CHART = 7;
    private static final int ICON_TROPHY = 8;
    private static final int ICON_HEART = 9;
    private static final int ICON_BLUETOOTH = 10;
    private static final int ICON_BARS = 11;
    private static final int ICON_PENCIL = 12;
    private static final int ICON_CALENDAR = 13;
    private static final int ICON_SLIDERS = 14;

    private View iconView(int kind, int sizeDp, int color) {
        IconView v = new IconView(this, kind, color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return v;
    }

    /** Bitmap de asset embutido (img/...), com cache. */
    private Bitmap loadAssetBitmap(String asset) {
        if (asset == null) return null;
        Bitmap cached = photoCache.get(asset);
        if (cached != null) return cached;
        Bitmap bmp = null;
        try {
            bmp = decodeSampled(getAssets().open(asset));
        } catch (Exception ignored) { }
        if (bmp != null) photoCache.put(asset, bmp);
        return bmp;
    }

    /** ImageView recortada com cantos arredondados (imagem de asset). */
    private ImageView assetImage(String asset, int radiusDp) {
        ImageView iv = new ImageView(this);
        Bitmap bmp = loadAssetBitmap(asset);
        if (bmp != null) iv.setImageBitmap(bmp);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        final int radius = dp(radiusDp);
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(),
                        view.getHeight(), radius);
            }
        });
        iv.setClipToOutline(true);
        iv.setBackground(rounded(CARD2, radiusDp, BORDER));
        return iv;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, 20, BORDER));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        return c;
    }

    private TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.12f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView sectionTitle(String s) {
        TextView t = text(s, 16, TEXT, true);
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    private Button button(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? 0xFF0B1A05 : ACCENT);
        if (primary) {
            GradientDrawable g = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFFA3E635, ACCENT, ACCENT2});
            g.setCornerRadius(dp(16));
            g.setStroke(Math.max(1, dp(1)), 0xFF3F6212);
            b.setBackground(g);
            b.setElevation(dp(3));
        } else {
            b.setBackground(rounded(CARD2, 16, BORDER));
        }
        b.setMinHeight(dp(48));
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private EditText input(String hint, boolean singleLine) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(TEXT);
        e.setTextSize(15);
        e.setSingleLine(singleLine);
        e.setBackground(rounded(CARD, 18, BORDER));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setMinHeight(dp(50));
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(0, dp(5), 0, dp(5));
        e.setLayoutParams(lp);
        return e;
    }

    private TextView chip(String label) {
        TextView t = text("● " + label, 11, ACCENT, true);
        t.setSingleLine(true);
        t.setMaxLines(1);
        t.setEllipsize(null);
        t.setIncludeFontPadding(false);
        t.setBackground(rounded(ACCENT_DARK, 20, 0));
        t.setPadding(dp(8), dp(5), dp(8), dp(5));
        LinearLayout.LayoutParams lp = wrapWrap();
        lp.setMargins(0, dp(4), dp(6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.setMargins(0, dp(10), 0, dp(10));
        v.setLayoutParams(lp);
        return v;
    }

    private ScrollView page(LinearLayout root) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        root.setPadding(dp(18), dp(16), dp(18), dp(24));
        scroll.addView(root);
        return scroll;
    }

    /** Página rolável + botão flutuante verde (+) no canto inferior. */
    private View pageWithFab(LinearLayout root, View.OnClickListener fabClick) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(16), dp(18), dp(92));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);
        frame.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        Button fab = new Button(this);
        fab.setText("+");
        fab.setTextSize(28);
        fab.setTypeface(Typeface.DEFAULT_BOLD);
        fab.setTextColor(0xFF0B1A05);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFA3E635, ACCENT, ACCENT2});
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(Math.max(1, dp(1)), 0xFF3F6212);
        fab.setBackground(g);
        fab.setElevation(dp(6));
        fab.setContentDescription("Adicionar");
        // FAB do mockup (v141): 56dp, respiro de 18dp da borda/tab bar
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(56), dp(56));
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        lp.setMargins(0, 0, dp(18), dp(18));
        fab.setLayoutParams(lp);
        fab.setOnClickListener(fabClick);
        frame.addView(fab);
        return frame;
    }

    private LinearLayout column() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        return root;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    /** Botão redondo de ícone (engrenagem, voltar, ⋯). */
    private TextView iconButton(String glyph, String description,
                                View.OnClickListener click) {
        TextView t = text(glyph, 20, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(oval(CARD2, BORDER));
        t.setContentDescription(description);
        t.setClickable(true);
        t.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMargins(dp(8), 0, 0, 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(click);
        return t;
    }

    /** Botão redondo com ícone desenhado em Canvas. */
    private View drawnIconButton(int kind, String description,
                                 View.OnClickListener click) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(oval(CARD2, BORDER));
        box.setContentDescription(description);
        box.setClickable(true);
        box.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMargins(dp(8), 0, 0, 0);
        box.setLayoutParams(lp);
        View icon = iconView(kind, 22, TEXT);
        FrameLayout.LayoutParams iLp = new FrameLayout.LayoutParams(dp(22), dp(22));
        iLp.gravity = Gravity.CENTER;
        icon.setLayoutParams(iLp);
        box.addView(icon);
        box.setOnClickListener(click);
        return box;
    }

    /** Cabeçalho de aba: título grande + subtítulo + ação opcional à direita. */
    private View tabHeader(String title, String subtitle, View rightAction) {
        LinearLayout head = row();
        head.setPadding(0, 0, 0, dp(10));
        LinearLayout texts = column();
        texts.addView(text(title, 28, TEXT, true));
        if (subtitle != null && subtitle.length() > 0) {
            TextView sub = text(subtitle, 14, MUTED, false);
            sub.setPadding(0, dp(2), 0, 0);
            texts.addView(sub);
        }
        head.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rightAction != null) head.addView(rightAction);
        return head;
    }

    /** Cabeçalho de tela secundária com voltar. */
    private View backHeader(String title, String subtitle, final Runnable back) {
        LinearLayout head = row();
        head.setPadding(0, 0, 0, dp(10));
        TextView backBtn = iconButton("‹", "Voltar", new View.OnClickListener() {
            public void onClick(View v) { back.run(); }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(44));
        blp.setMargins(0, 0, dp(12), 0);
        backBtn.setLayoutParams(blp);
        head.addView(backBtn);
        LinearLayout texts = column();
        texts.addView(text(title, 26, TEXT, true));
        if (subtitle != null && subtitle.length() > 0) {
            TextView sub = text(subtitle, 14, MUTED, false);
            sub.setPadding(0, dp(2), 0, 0);
            texts.addView(sub);
        }
        head.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return head;
    }

    /** Estado vazio bonito: ícone em círculo, título, texto e ação opcional. */
    private LinearLayout emptyState(int iconKind, String title, String body,
                                    String actionLabel,
                                    View.OnClickListener action) {
        LinearLayout c = card();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(22), dp(26), dp(22), dp(26));
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(oval(ACCENT_DARK, 0));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(72), dp(72));
        ilp.setMargins(0, 0, 0, dp(12));
        iconBox.setLayoutParams(ilp);
        View icon = iconView(iconKind, 34, ACCENT);
        FrameLayout.LayoutParams iLp = new FrameLayout.LayoutParams(dp(34), dp(34));
        iLp.gravity = Gravity.CENTER;
        icon.setLayoutParams(iLp);
        iconBox.addView(icon);
        c.addView(iconBox);
        TextView t = text(title, 19, TEXT, true);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        TextView b = text(body, 14, MUTED, false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, dp(6), 0, dp(6));
        c.addView(b);
        if (actionLabel != null && action != null) {
            Button btn = button(actionLabel, true);
            btn.setOnClickListener(action);
            c.addView(btn);
        }
        return c;
    }

    /** Barra de progresso fina arredondada (meta de séries do grupo). */
    private View progressTrack(final double fraction) {
        View v = new View(this) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                float h = getHeight();
                float w = getWidth();
                p.setColor(CARD2);
                canvas.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, p);
                double f = Math.max(0, Math.min(1, fraction));
                if (f > 0) {
                    p.setColor(ACCENT);
                    float fw = Math.max(h, (float) (w * f));
                    canvas.drawRoundRect(new RectF(0, 0, fw, h),
                            h / 2f, h / 2f, p);
                }
            }
        };
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(8), 1f);
        lp.setMargins(0, dp(8), dp(10), 0);
        v.setLayoutParams(lp);
        return v;
    }

    // ---------------- casca + navegação inferior ----------------

    private View buildShell() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        content = new FrameLayout(this);
        shell.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View navDivider = new View(this);
        navDivider.setBackgroundColor(HOME_BORDER);
        shell.addView(navDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(0xFF05080C);
        navBar.setPadding(dp(10), dp(6), dp(10), dp(7));
        shell.addView(navBar, matchWrap());
        return shell;
    }

    private void buildNav() {
        navBar.removeAllViews();
        String[] tabs = {"Início", "Máquinas", "Grupos", "Histórico"};
        int[] tabIcons = {ICON_HOME, ICON_DUMBBELL, ICON_GRID, ICON_CLOCK};
        for (int i = 0; i < tabs.length; i++) {
            final int tab = i;
            boolean selected = currentTab == i && secondaryFactory == null;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(4), dp(4), dp(4), dp(2));
            item.setMinimumHeight(dp(56));
            item.setClickable(true);
            item.setFocusable(true);
            item.setContentDescription(tabs[i]);
            View icon = iconView(tabIcons[i], 25,
                    selected ? ACCENT : 0xFF8A97A8);
            TextView label = text(tabs[i], 12,
                    selected ? ACCENT : 0xFF8A97A8, selected);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(2), 0, dp(4));
            item.addView(icon);
            item.addView(label);
            // sublinhado verde da aba ativa (mockup), sem pílula cheia;
            // espaço reservado em todas para a barra não pular
            View underline = new View(this);
            underline.setBackground(selected ? rounded(ACCENT, 2, 0) : null);
            item.addView(underline, new LinearLayout.LayoutParams(dp(28), dp(3)));
            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showTab(tab); }
            });
            navBar.addView(item, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private void showTab(int tab) {
        currentTab = tab;
        secondaryFactory = null;
        secondaryForm = false;
        secondaryBack = null;
        buildNav();
        content.removeAllViews();
        View screen;
        if (tab == TAB_MACHINES) screen = buildMachines();
        else if (tab == TAB_GROUPS) screen = buildGroups();
        else if (tab == TAB_HISTORY) screen = buildProgress();
        else screen = buildHome();
        content.addView(screen);
    }

    /**
     * Abre uma tela secundária dentro da casca (barra inferior continua
     * visível). Formulários não são reconstruídos em refresh() para não
     * perder o que foi digitado durante uma sincronização.
     */
    private void showSecondary(ViewFactory factory, boolean form, Runnable back) {
        secondaryFactory = factory;
        secondaryForm = form;
        secondaryBack = back;
        buildNav();
        content.removeAllViews();
        content.addView(factory.create());
    }

    private Runnable backToTab(final int tab) {
        return new Runnable() {
            public void run() { showTab(tab); }
        };
    }

    private void refresh() {
        if (secondaryFactory != null) {
            if (!secondaryForm) {
                content.removeAllViews();
                content.addView(secondaryFactory.create());
            }
            return;
        }
        showTab(currentTab);
    }

    private void setStatus(String msg, boolean error) {
        statusMessage = msg;
        statusError = error;
        if (currentTab == TAB_HOME && secondaryFactory == null) refresh();
    }

    private void openSettings() {
        showSecondary(new ViewFactory() {
            public View create() { return buildSettings(); }
        }, false, backToTab(currentTab));
    }

    // ---------------- tela: Início ----------------

    /** Cartão de estatística da Home (mockup): ícone, valor, rótulo. */
    private LinearLayout statCard(int iconKind, int iconColor,
                                  String value, String label) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cellBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF18251F, HOME_CARD, 0xFF0D141C});
        cellBg.setCornerRadius(dp(18));
        cellBg.setStroke(Math.max(1, dp(1)), 0xFF2A4234);
        cell.setBackground(cellBg);
        cell.setElevation(dp(3));
        cell.setPadding(dp(14), dp(14), dp(10), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(6), dp(4), dp(6), dp(4));
        cell.setLayoutParams(lp);
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(oval(0xFF1C2E1B, 0xFF35543A));
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        View statIcon = iconView(iconKind, 26, iconColor);
        FrameLayout.LayoutParams siLp = new FrameLayout.LayoutParams(dp(26), dp(26));
        siLp.gravity = Gravity.CENTER;
        statIcon.setLayoutParams(siLp);
        iconBox.addView(statIcon);
        cell.addView(iconBox);
        TextView v = text(value, 29, TEXT, true);
        v.setSingleLine(true);
        v.setPadding(0, dp(8), 0, 0);
        cell.addView(v);
        cell.addView(text(label, 13, MUTED, false));
        return cell;
    }

    /** Cartão da Home v138: slate do mockup, raio 18dp, sem elevação. */
    private LinearLayout homeCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable homeBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF16211C, HOME_CARD, 0xFF0C1219});
        homeBg.setCornerRadius(dp(20));
        homeBg.setStroke(Math.max(1, dp(1)), 0xFF2A4234);
        c.setBackground(homeBg);
        c.setElevation(dp(3));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        return c;
    }

    /**
     * Pílula de sincronização da Home (mockup): ícone Bluetooth +
     * estado curto, alinhada à direita. Toque sincroniza; segurar
     * abre o menu com "Enviar ao relógio" (a ação que antes era o
     * botão do cartão grande). Detalhe do erro fica em
     * Ajustes → Relógio.
     */
    private View syncPill() {
        String last = prefs.getString("ultima_sincronizacao", "");
        int state = HomeLogic.syncPillState(syncing, statusError,
                statusMessage, last.length() > 0);
        int color = state == HomeLogic.PILL_SYNCED ? ACCENT
                : state == HomeLogic.PILL_NOT_FOUND ? 0xFFE8A598 : MUTED;
        LinearLayout pill = row();
        boolean synced = state == HomeLogic.PILL_SYNCED;
        pill.setBackground(rounded(synced ? 0xFF1A2E12 : 0xFF10161F, 20,
                synced ? 0xFF4D7C0F : HOME_BORDER));
        pill.setElevation(dp(2));
        pill.setPadding(dp(12), dp(7), dp(14), dp(7));
        pill.addView(iconView(ICON_BLUETOOTH, 15, color));
        TextView label = text(HomeLogic.syncPillLabel(state), 13, color, synced);
        label.setSingleLine(true);
        label.setPadding(dp(6), 0, 0, 0);
        pill.addView(label);
        pill.setClickable(true);
        pill.setLongClickable(true);
        pill.setFocusable(true);
        pill.setContentDescription("Sincronizar com o relógio. "
                + "Segure para mais opções, incluindo enviar ao relógio.");
        pill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!syncing) startBtSync(false, true);
            }
        });
        pill.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                if (syncing) return true;
                new AlertDialog.Builder(PhoneActivity.this)
                        .setTitle("Relógio")
                        .setItems(new String[]{"Sincronizar",
                                "Enviar ao relógio"},
                                new DialogInterface.OnClickListener() {
                                    public void onClick(
                                            DialogInterface dialog, int which) {
                                        // Os dois caminhos mesclam sem
                                        // duplicar e devolvem o resultado
                                        // ao relógio (pushBack), como na
                                        // v137; "Enviar" é a ação explícita
                                        // de mandar os dados deste celular.
                                        startBtSync(false, true);
                                    }
                                })
                        .show();
                return true;
            }
        });
        LinearLayout pillRow = row();
        pillRow.setPadding(0, dp(10), 0, dp(4));
        View spacer = new View(this);
        pillRow.addView(spacer, new LinearLayout.LayoutParams(0, dp(1), 1f));
        pillRow.addView(pill);
        return pillRow;
    }

    private View buildHome() {
        LinearLayout root = column();
        LocalDate today = LocalDate.now();

        // marca + avatar (Ajustes), como no mockup
        LinearLayout brand = row();
        TextView logoT = text("T", 29, ACCENT, true);
        logoT.getPaint().setShader(new LinearGradient(0, 0, 0, dp(34),
                0xFFC6F135, ACCENT2, Shader.TileMode.CLAMP));
        logoT.setTypeface(Typeface.create(Typeface.DEFAULT_BOLD,
                Typeface.BOLD_ITALIC));
        logoT.setPadding(0, 0, dp(7), 0);
        brand.addView(logoT);
        TextView logoName = text("TREINO", 20, TEXT, true);
        logoName.setLetterSpacing(0.04f);
        brand.addView(logoName);
        View brandSpacer = new View(this);
        brand.addView(brandSpacer,
                new LinearLayout.LayoutParams(0, dp(1), 1f));
        TextView avatar = text("A", 18, TEXT, true);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable avatarBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF24344A, 0xFF14251B});
        avatarBg.setShape(GradientDrawable.OVAL);
        avatarBg.setStroke(Math.max(1, dp(1)), 0xFF4D7C0F);
        avatar.setBackground(avatarBg);
        avatar.setContentDescription("Ajustes");
        avatar.setClickable(true);
        avatar.setFocusable(true);
        avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        avatar.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openSettings(); }
        });
        brand.addView(avatar);
        root.addView(brand);

        String dateLine = new SimpleDateFormat("EEEE, d 'de' MMMM",
                new Locale("pt", "BR")).format(new Date());
        if (dateLine.length() > 0) {
            dateLine = Character.toUpperCase(dateLine.charAt(0))
                    + dateLine.substring(1);
        }
        TextView dateTv = text(dateLine, 14, MUTED, false);
        dateTv.setPadding(0, dp(14), 0, dp(2));
        root.addView(dateTv);
        root.addView(text("Treino de hoje", 33, TEXT, true));
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        TextView greet = text(HomeLogic.greeting(hour) + ", Alberto",
                15, MUTED, false);
        greet.setPadding(0, dp(3), 0, 0);
        root.addView(greet);

        // pílula de sincronização à direita (toque sincroniza,
        // segurar abre Sincronizar / Enviar ao relógio)
        root.addView(syncPill());

        // estatísticas de hoje: séries / kg volume / kcal
        int todaySets = 0;
        double todayVolume = 0;
        double todayKcal = 0;
        String todayIso = today.toString();
        for (ExportData.Entry e : entries) {
            if (todayIso.equals(e.date)) {
                todaySets++;
                todayVolume += e.volume;
                todayKcal += e.kcal;
            }
        }
        LinearLayout statsRow = row();
        LinearLayout.LayoutParams statsLp = matchWrap();
        statsLp.setMargins(-dp(6), dp(2), -dp(6), dp(2));
        statsRow.setLayoutParams(statsLp);
        statsRow.addView(statCard(ICON_BARS, ACCENT,
                HomeLogic.formatThousands(todaySets), "séries"));
        statsRow.addView(statCard(ICON_DUMBBELL, ACCENT,
                HomeLogic.formatThousands(Math.round(todayVolume)),
                "kg volume"));
        statsRow.addView(statCard(ICON_FLAME, 0xFFF97316,
                HomeLogic.formatThousands(Math.round(todayKcal)), "kcal"));
        root.addView(statsRow);

        // esta semana: 7 barras arredondadas, hoje em verde vivo
        Stats.WeekSummary week = Stats.weekSummary(entries, today);
        LinearLayout weekCard = homeCard();
        LinearLayout weekHead = row();
        TextView weekTitle = text("Esta semana", 17, TEXT, true);
        weekHead.addView(weekTitle);
        View wSpacer = new View(this);
        weekHead.addView(wSpacer,
                new LinearLayout.LayoutParams(0, dp(1), 1f));
        weekHead.addView(text(HomeLogic.weekRangeLabel(week.start, week.end),
                13, MUTED, false));
        weekCard.addView(weekHead);
        boolean[] hasVolume = new boolean[7];
        for (int i = 0; i < 7; i++) {
            hasVolume[i] = HomeLogic.weekDayHasVolume(week.volumePerDay, i);
        }
        WeekBarsView bars = new WeekBarsView(this,
                HomeLogic.weekBarFractions(week.volumePerDay), hasVolume,
                today.getDayOfWeek().getValue() - 1);
        LinearLayout.LayoutParams barsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(168));
        barsLp.setMargins(0, dp(8), 0, 0);
        bars.setLayoutParams(barsLp);
        weekCard.addView(bars);
        root.addView(weekCard);

        // último treino (mesmo cartão, com ou sem histórico)
        LinearLayout lastCard = homeCard();
        LinearLayout lastHead = row();
        lastHead.addView(text("Último treino", 17, TEXT, true));
        View lSpacer = new View(this);
        lastHead.addView(lSpacer,
                new LinearLayout.LayoutParams(0, dp(1), 1f));
        TextView seeAll = text("Ver tudo ›", 13, MUTED, false);
        seeAll.setClickable(true);
        seeAll.setFocusable(true);
        seeAll.setContentDescription("Ver todo o histórico");
        seeAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(TAB_HISTORY); }
        });
        lastHead.addView(seeAll);
        lastCard.addView(lastHead);

        ExportData.Entry lastEntry = HomeLogic.latestEntry(entries);
        LinearLayout lastRow = row();
        LinearLayout.LayoutParams lastRowLp = matchWrap();
        lastRowLp.setMargins(0, dp(12), 0, 0);
        lastRow.setLayoutParams(lastRowLp);
        if (lastEntry == null) {
            ImageView thumb = assetImage(MachineImages.heroAsset(), 16);
            thumb.setLayoutParams(new LinearLayout.LayoutParams(dp(76), dp(76)));
            lastRow.addView(thumb);
            LinearLayout lastTexts = column();
            lastTexts.addView(text("Nenhum treino ainda", 16, TEXT, true));
            lastTexts.addView(text("Sincronize com o relógio para começar",
                    14, MUTED, false));
            LinearLayout.LayoutParams ltLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ltLp.setMargins(dp(14), 0, dp(8), 0);
            lastTexts.setLayoutParams(ltLp);
            lastRow.addView(lastTexts);
            lastRow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!syncing) startBtSync(false, true);
                }
            });
        } else {
            Registry.Machine machine = findMachine(lastEntry.machine);
            lastRow.addView(machineThumb(machine, lastEntry.exercise,
                    lastEntry.machine, 76, false));
            LinearLayout lastTexts = column();
            String title = lastEntry.exercise != null
                    && lastEntry.exercise.trim().length() > 0
                    ? lastEntry.exercise.trim() + " · Máquina "
                            + lastEntry.machine
                    : "Máquina " + lastEntry.machine;
            TextView titleTv = text(title, 16, TEXT, true);
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            lastTexts.addView(titleTv);
            Features.LastExercise last = Features.lastExercise(entries,
                    lastEntry.machine, lastEntry.exercise);
            String line = HomeLogic.lastWorkoutLine(last);
            if (line.length() == 0) {
                line = ExportData.fmtCsv(lastEntry.weight) + " kg · 1 × "
                        + lastEntry.reps;
            }
            lastTexts.addView(text(line, 14, MUTED, false));
            LinearLayout.LayoutParams ltLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ltLp.setMargins(dp(14), 0, dp(8), 0);
            lastTexts.setLayoutParams(ltLp);
            lastRow.addView(lastTexts);
            lastRow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showTab(TAB_HISTORY); }
            });
        }
        lastRow.addView(text("›", 24, ACCENT, true));
        lastRow.setClickable(true);
        lastRow.setFocusable(true);
        lastCard.addView(lastRow);
        root.addView(lastCard);

        ScrollView scroll = page(root);
        // respiro do mockup; a Home cabe numa tela alta sem rolar
        root.setPadding(dp(20), dp(10), dp(20), dp(14));
        return scroll;
    }

    private String shortDate(LocalDate d) {
        String br = ExportData.fmtDateBr(d.toString());
        return br.length() >= 5 ? br.substring(0, 5) : br;
    }

    private String fmtKg(double v) {
        return ExportData.fmtCsv(Math.round(v)) + " kg";
    }

    private Registry.Machine findMachine(int number) {
        if (registry == null) return null;
        for (Registry.Machine m : registry.machines) {
            if (m.number == number) return m;
        }
        return null;
    }

    /**
     * Série mais recente numa máquina (v144): o peso exibido é
     * sempre o do EXERCÍCIO dela, rotulado com o nome — nunca um
     * "peso da máquina" solto. Null se nunca treinou nela.
     */
    private ExportData.Entry latestEntryOnMachine(int machineNumber) {
        ExportData.Entry best = null;
        for (ExportData.Entry e : entries) {
            if (e.machine != machineNumber) continue;
            if (best == null
                    || e.date.compareTo(best.date) > 0
                    || (e.date.equals(best.date)
                            && e.time.compareTo(best.time) >= 0)) {
                best = e;
            }
        }
        return best;
    }

    /** Peso da última vez do exercício da série dada (modal do dia). */
    private Double lastExerciseWeight(ExportData.Entry latest) {
        if (latest == null) return null;
        Features.LastExercise last = Features.lastExercise(
                entries, latest.machine, latest.exercise);
        return last.found ? Double.valueOf(last.weight)
                : Double.valueOf(latest.weight);
    }

    // ---------------- fotos das máquinas ----------------

    private File photosDir() {
        File dir = new File(getFilesDir(), "fotos");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /**
     * Foto da máquina: primeiro o armazenamento interno (foto escolhida
     * no celular), depois assets/fotos/<photo> (foto do seed). Sem foto
     * ou arquivo ilegível, retorna null e a UI mostra o placeholder.
     */
    private Bitmap loadPhotoBitmap(String photo) {
        if (photo == null || photo.trim().length() == 0) return null;
        String name = new File(photo.trim()).getName();
        Bitmap cached = photoCache.get(name);
        if (cached != null) return cached;
        Bitmap bmp = null;
        try {
            File internal = new File(photosDir(), name);
            if (internal.exists()) {
                bmp = decodeSampled(new FileInputStream(internal));
            }
        } catch (Exception ignored) { }
        if (bmp == null) {
            try {
                bmp = decodeSampled(getAssets().open("fotos/" + name));
            } catch (Exception ignored) { }
        }
        if (bmp != null) photoCache.put(name, bmp);
        return bmp;
    }

    private Bitmap decodeSampled(InputStream in) throws Exception {
        byte[] bytes = readBytes(in, 20 * 1024 * 1024);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= 320
                && bounds.outHeight / (sample * 2) >= 320) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
    }

    private static byte[] readBytes(InputStream in, int maxBytes) throws Exception {
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > maxBytes) throw new Exception("arquivo grande");
            }
            return out.toByteArray();
        } finally {
            try { in.close(); } catch (Exception ignored) { }
        }
    }

    /**
     * Miniatura da máquina com badge do número: foto real se houver;
     * senão placeholder desenhado (inicial do exercício em degradê verde).
     */
    private View machineThumb(Registry.Machine machine, String fallbackExercise,
                              int number, int sizeDp) {
        return machineThumb(machine, fallbackExercise, number, sizeDp, true);
    }

    private View machineThumb(Registry.Machine machine, String fallbackExercise,
                              int number, int sizeDp, boolean showBadge) {
        FrameLayout frame = new FrameLayout(this);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                dp(sizeDp), dp(sizeDp));
        frame.setLayoutParams(flp);
        String exercise = machine != null && machine.exercise != null
                && machine.exercise.trim().length() > 0
                ? machine.exercise.trim()
                : (fallbackExercise == null ? "" : fallbackExercise.trim());
        Bitmap bmp = machine == null ? null : loadPhotoBitmap(machine.photo);
        if (bmp == null) {
            // imagem embutida da máquina (v136); foto do Alberto vence
            bmp = loadAssetBitmap(MachineImages.assetForMachine(number));
        }
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(),
                            view.getHeight(), dp(16));
                }
            });
            iv.setClipToOutline(true);
            frame.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            GradientDrawable g = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF1E3320, 0xFF14251B, CARD2});
            g.setCornerRadius(dp(16));
            g.setStroke(Math.max(1, dp(1)), BORDER);
            TextView initial = text(exercise.length() > 0
                    ? exercise.substring(0, 1).toUpperCase(new Locale("pt", "BR"))
                    : "T", Math.max(20, sizeDp / 3), ACCENT, true);
            initial.setGravity(Gravity.CENTER);
            initial.setBackground(g);
            frame.addView(initial, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (showBadge && number > 0) {
            boolean big = sizeDp >= 90; // card de máquina do mockup (v141)
            TextView badge = text(String.valueOf(number),
                    big ? 15 : 13, 0xFF0B1A05, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(oval(ACCENT, 0));
            badge.setMinWidth(dp(big ? 32 : 28));
            badge.setPadding(dp(6), dp(3), dp(6), dp(3));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.gravity = Gravity.TOP | Gravity.START;
            blp.setMargins(dp(6), dp(6), 0, 0);
            badge.setLayoutParams(blp);
            frame.addView(badge);
        }
        return frame;
    }

    // ---------------- tela: Máquinas ----------------

    /**
     * Aba Máquinas fiel ao mockup (v141): título grande + contagem,
     * menu "⋯" em círculo no canto, busca com lupa dentro e sliders
     * à direita (filtro por grupo), cards com foto grande.
     */
    private View buildMachines() {
        LinearLayout root = column();
        int count = registry.machines.size();

        LinearLayout head = row();
        head.setPadding(0, dp(2), 0, dp(12));
        LinearLayout headTexts = column();
        headTexts.addView(text("Máquinas", 32, TEXT, true));
        TextView sub = text(count + (count == 1 ? " cadastrada" : " cadastradas")
                + " · " + registry.exercises.size() + " exercícios",
                14, MUTED, false);
        sub.setPadding(0, dp(2), 0, 0);
        headTexts.addView(sub);
        head.addView(headTexts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView menu = iconButton("⋯", "Opções de máquinas",
                new View.OnClickListener() {
                    public void onClick(View v) { machinesMenu(); }
                });
        menu.setTextSize(18);
        menu.setBackground(oval(HOME_CARD, HOME_BORDER));
        LinearLayout.LayoutParams menuLp =
                new LinearLayout.LayoutParams(dp(40), dp(40));
        menu.setLayoutParams(menuLp);
        head.addView(menu);
        root.addView(head);

        // busca do mockup: lupa dentro à esquerda, sliders à direita
        FrameLayout searchBox = new FrameLayout(this);
        LinearLayout.LayoutParams sbLp = matchWrap();
        sbLp.setMargins(0, 0, 0, dp(10));
        searchBox.setLayoutParams(sbLp);
        final EditText search = input("Buscar máquina...", true);
        search.setBackground(rounded(HOME_CARD, 16, HOME_BORDER));
        search.setPadding(dp(44), dp(12), dp(52), dp(12));
        search.setMinHeight(dp(48));
        LinearLayout.LayoutParams searchLp = matchWrap();
        searchLp.setMargins(0, 0, 0, 0);
        search.setLayoutParams(searchLp);
        search.setText(machineQuery);
        search.setSelection(machineQuery.length());
        searchBox.addView(search, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        View magnifier = iconView(ICON_SEARCH, 20, MUTED);
        FrameLayout.LayoutParams magLp = new FrameLayout.LayoutParams(dp(20), dp(20));
        magLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        magLp.setMargins(dp(14), 0, 0, 0);
        magnifier.setLayoutParams(magLp);
        searchBox.addView(magnifier);
        FrameLayout sliders = new FrameLayout(this);
        sliders.setContentDescription("Filtrar por grupo");
        sliders.setClickable(true);
        sliders.setFocusable(true);
        View slidersIcon = iconView(ICON_SLIDERS, 22,
                machineGroupFilter == null ? TEXT : ACCENT);
        FrameLayout.LayoutParams siLp = new FrameLayout.LayoutParams(dp(22), dp(22));
        siLp.gravity = Gravity.CENTER;
        slidersIcon.setLayoutParams(siLp);
        sliders.addView(slidersIcon);
        FrameLayout.LayoutParams slidersLp =
                new FrameLayout.LayoutParams(dp(44), dp(44));
        slidersLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        slidersLp.setMargins(0, 0, dp(4), 0);
        sliders.setLayoutParams(slidersLp);
        sliders.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { machineGroupFilterDialog(); }
        });
        searchBox.addView(sliders);
        root.addView(searchBox);

        // filtro ativo (só aparece filtrado; toque limpa)
        if (machineGroupFilter != null) {
            TextView active = text("Grupo: " + machineGroupFilter + "  ✕",
                    12, ACCENT, true);
            active.setSingleLine(true);
            active.setBackground(rounded(ACCENT_DARK, 20, 0));
            active.setPadding(dp(10), dp(6), dp(10), dp(6));
            active.setContentDescription(
                    "Filtro de grupo " + machineGroupFilter + ". Toque para limpar.");
            active.setClickable(true);
            active.setFocusable(true);
            LinearLayout.LayoutParams activeLp = wrapWrap();
            activeLp.setMargins(0, 0, 0, dp(8));
            active.setLayoutParams(activeLp);
            active.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    machineGroupFilter = null;
                    showTab(TAB_MACHINES);
                }
            });
            root.addView(active);
        }

        final LinearLayout listBox = column();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                machineQuery = s.toString();
                fillMachineList(listBox, machineGroupFilter, true);
            }
        });
        root.addView(listBox);
        fillMachineList(listBox, machineGroupFilter, true);

        View page = pageWithFab(root, new View.OnClickListener() {
            public void onClick(View v) { openMachineForm(null, "", backToTab(TAB_MACHINES)); }
        });
        root.setPadding(dp(16), dp(14), dp(16), dp(96)); // respiro do mockup
        return page;
    }

    /** Menu "⋯" da aba Máquinas: ações que já existiam (v141). */
    private void machinesMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Máquinas")
                .setItems(new String[]{"Cadastrar máquina",
                                "Cadastrar grupo",
                                "Importar CSV, backup ou seed",
                                "Ver grupos"},
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                if (which == 0) {
                                    openMachineForm(null, "",
                                            backToTab(TAB_MACHINES));
                                } else if (which == 1) {
                                    groupDialog(null);
                                } else if (which == 2) {
                                    pickImportFile();
                                } else {
                                    showTab(TAB_GROUPS);
                                }
                            }
                        })
                .show();
    }

    /** Sliders da busca: filtrar máquinas por grupo (v141). */
    private void machineGroupFilterDialog() {
        final List<String> options = new ArrayList<String>();
        options.add("Todos os grupos");
        options.addAll(registry.groups);
        int checked = 0;
        for (int i = 1; i < options.size(); i++) {
            if (options.get(i).equals(machineGroupFilter)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Filtrar por grupo")
                .setSingleChoiceItems(
                        options.toArray(new String[options.size()]), checked,
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                machineGroupFilter = which == 0
                                        ? null : options.get(which);
                                d.dismiss();
                                showTab(TAB_MACHINES);
                            }
                        })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /**
     * Lista de máquinas; groupFilter != null limita ao grupo.
     * applySearch (aba Máquinas) combina busca + filtro de grupo;
     * a tela de um grupo (Grupos) não herda a busca da aba.
     */
    private void fillMachineList(LinearLayout listBox, String groupFilter,
                                 boolean applySearch) {
        listBox.removeAllViews();
        List<Registry.Machine> machines;
        if (groupFilter != null) {
            machines = new ArrayList<Registry.Machine>();
            for (Registry.Machine m : registry.machines) {
                if (groupFilter.equalsIgnoreCase(
                        m.group == null ? "" : m.group.trim())) {
                    machines.add(m);
                }
            }
        } else {
            machines = registry.machines;
        }
        boolean searching = applySearch && machineQuery.trim().length() > 0;
        if (searching) {
            machines = Registry.searchMachines(machines, machineQuery);
            if (machines == null) machines = new ArrayList<Registry.Machine>();
        }

        // busca sem máquina mas com exercício: cai na biblioteca abaixo
        boolean exerciseHits = searching && groupFilter == null
                && !Registry.searchExercises(
                        registry.exercises, machineQuery).isEmpty();
        if (machines.isEmpty() && !exerciseHits) {
            if (searching) {
                listBox.addView(emptyState(ICON_SEARCH, "Nada encontrado",
                        "Nenhuma máquina para “" + machineQuery.trim()
                                + "”. Tente outro nome ou número.",
                        null, null));
            } else if (groupFilter != null) {
                listBox.addView(emptyState(ICON_GRID, "Nenhuma máquina neste grupo",
                        "Cadastre uma máquina do grupo " + groupFilter
                                + " tocando no botão +.",
                        applySearch ? "Ver todas" : null,
                        applySearch ? new View.OnClickListener() {
                            public void onClick(View v) {
                                machineGroupFilter = null;
                                showTab(TAB_MACHINES);
                            }
                        } : null));
            } else {
                listBox.addView(emptyState(ICON_DUMBBELL, "Nenhuma máquina cadastrada",
                        "Cadastre as máquinas da sua academia com número, "
                                + "exercício, grupo e foto. O cadastro sincroniza "
                                + "com o relógio por Bluetooth.",
                        "Cadastrar máquina", new View.OnClickListener() {
                            public void onClick(View v) {
                                openMachineForm(null, "", backToTab(TAB_MACHINES));
                            }
                        }));
            }
            return;
        }
        for (final Registry.Machine m : machines) {
            listBox.addView(machineCard(m, groupFilter, !applySearch));
        }
        // Biblioteca de exercícios (v135): busca cobre os 294;
        // sem busca, mostra os sem número após as máquinas.
        if (groupFilter == null) {
            java.util.List<Registry.Exercise> found =
                    searching
                            ? Registry.searchExercises(
                                    registry.exercises, machineQuery)
                            : Registry.exercisesForMachine(
                                    registry.exercises, 0);
            if (found != null && !found.isEmpty()) {
                listBox.addView(sectionTitle(searching
                        ? "Exercícios (" + found.size() + ")"
                        : "Exercícios sem número (" + found.size() + ")"));
                int shown = 0;
                for (Registry.Exercise e : found) {
                    if (shown++ >= 80) {
                        listBox.addView(text("… refine a busca para ver "
                                + "os demais.", 13, MUTED, false));
                        break;
                    }
                    listBox.addView(exerciseRow(e));
                }
            }
        }
    }

    private View exerciseRow(Registry.Exercise e) {
        LinearLayout card = card();
        card.setPadding(dp(12), dp(10), dp(14), dp(10));
        LinearLayout rowView = row();
        Registry.Machine m = e.machine > 0 ? findMachine(e.machine) : null;
        if (m != null) {
            rowView.addView(machineThumb(m, e.name, e.machine, 52));
        } else {
            ImageView img = assetImage(
                    MachineImages.assetForGroup(e.group), 14);
            img.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
            rowView.addView(img);
        }
        LinearLayout texts = column();
        String prefix = e.machine > 0
                ? String.format("%02d · ", e.machine) : "";
        texts.addView(text(prefix + e.name, 15, TEXT, true));
        if (e.group != null && e.group.trim().length() > 0) {
            LinearLayout chips = row();
            chips.addView(chip(e.group.trim()));
            texts.addView(chips);
        }
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(dp(12), 0, 0, 0);
        texts.setLayoutParams(tLp);
        rowView.addView(texts);
        card.addView(rowView);
        final Registry.Exercise ex = e;
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ex.machine > 0 && findMachine(ex.machine) != null) {
                    openMachineDetail(findMachine(ex.machine),
                            backToTab(TAB_MACHINES));
                } else {
                    openExerciseDetail(ex, null, backToTab(TAB_MACHINES));
                }
            }
        });
        return card;
    }

    /**
     * Card de máquina do mockup (v141): foto grande à esquerda com
     * badge do número, nome, UM chip de grupo (a contagem de
     * exercícios fica no detalhe) e, à direita, último peso em
     * negrito + "último peso" + chevron. Lápis pequeno e discreto
     * no canto superior direito (pedido do Alberto, v139) edita;
     * toque no card abre a lista de exercícios (v139).
     * fromGroupScreen: veio de Grupos (voltar p/ o grupo); na aba
     * Máquinas, mesmo com filtro de grupo, voltar é p/ a aba.
     */
    private View machineCard(final Registry.Machine m,
                             final String groupFilter,
                             final boolean fromGroupScreen) {
        LinearLayout card = card();
        card.setBackground(rounded(0xFF151D29, 22, HOME_BORDER));
        card.setPadding(dp(12), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cardLp = matchWrap();
        cardLp.setMargins(0, dp(7), 0, dp(7));
        card.setLayoutParams(cardLp);
        LinearLayout rowView = row();
        rowView.setGravity(Gravity.CENTER_VERTICAL);
        rowView.addView(machineThumb(m, "", m.number, 96));

        final Runnable back = fromGroupScreen && groupFilter != null
                ? new Runnable() {
                    public void run() { openGroupMachines(groupFilter); }
                }
                : backToTab(TAB_MACHINES);
        String exercise = m.exercise == null || m.exercise.trim().length() == 0
                ? "Máquina " + m.number : m.exercise.trim();

        LinearLayout side = column();
        // v142: altura livre (mín. da foto), nunca fixa em 96dp —
        // com título de 2 linhas/fonte grande a linha de baixo
        // (chip do grupo + último peso) era cortada no card.
        side.setMinimumHeight(dp(96));
        LinearLayout.LayoutParams sideLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sideLp.setMargins(dp(14), 0, 0, 0);
        side.setLayoutParams(sideLp);

        LinearLayout titleRow = row();
        titleRow.setGravity(Gravity.TOP);
        TextView title = text(exercise, 18, TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleRow.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // lápis discreto: sem círculo cheio, ícone apagado (v141)
        FrameLayout pencil = new FrameLayout(this);
        pencil.setContentDescription("Editar máquina " + m.number);
        pencil.setClickable(true);
        pencil.setFocusable(true);
        View pencilIcon = iconView(ICON_PENCIL, 16, MUTED);
        FrameLayout.LayoutParams piLp =
                new FrameLayout.LayoutParams(dp(16), dp(16));
        piLp.gravity = Gravity.CENTER;
        pencilIcon.setLayoutParams(piLp);
        pencil.addView(pencilIcon);
        LinearLayout.LayoutParams pencilLp =
                new LinearLayout.LayoutParams(dp(32), dp(32));
        pencilLp.setMargins(dp(4), dp(-4), dp(-6), 0);
        pencil.setLayoutParams(pencilLp);
        pencil.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openMachineForm(m, "", back); }
        });
        titleRow.addView(pencil);
        side.addView(titleRow);
        if (m.notes != null && m.notes.trim().length() > 0) {
            TextView notes = text(m.notes.trim(), 12, MUTED, false);
            notes.setMaxLines(1);
            notes.setEllipsize(android.text.TextUtils.TruncateAt.END);
            notes.setPadding(0, dp(3), 0, 0);
            side.addView(notes);
        }

        View spacer = new View(this);
        side.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottomRow = row();
        bottomRow.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams bottomLp = matchWrap();
        bottomLp.setMargins(0, dp(10), 0, 0);
        bottomRow.setLayoutParams(bottomLp);
        String group = m.group == null || m.group.trim().length() == 0
                ? "Sem grupo" : m.group.trim();
        TextView groupChip = text("● " + group, 13, ACCENT, true);
        groupChip.setSingleLine(true);
        groupChip.setIncludeFontPadding(false);
        groupChip.setBackground(rounded(ACCENT_DARK, 20, 0xFF2A4A1A));
        groupChip.setPadding(dp(11), dp(7), dp(11), dp(7));
        bottomRow.addView(groupChip, wrapWrap());
        View bottomSpacer = new View(this);
        bottomRow.addView(bottomSpacer, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout weightBox = column();
        weightBox.setGravity(Gravity.END);
        LinearLayout weightRow = row();
        ExportData.Entry latest = latestEntryOnMachine(m.number);
        Double lastWeight = lastExerciseWeight(latest);
        TextView weight = text(lastWeight == null ? "—"
                : ExportData.fmtCsv(lastWeight.doubleValue()) + " kg",
                18, TEXT, true);
        weight.setSingleLine(true);
        weight.setIncludeFontPadding(false);
        weightRow.addView(weight);
        TextView chevron = text("›", 18, MUTED, false);
        chevron.setIncludeFontPadding(false);
        chevron.setPadding(dp(4), 0, 0, 0);
        weightRow.addView(chevron);
        weightBox.addView(weightRow);
        String latestName = latest == null || latest.exercise == null
                ? "" : latest.exercise.trim();
        TextView weightLabel = text(latestName.length() == 0
                ? "último peso" : "último · " + latestName,
                12, MUTED, false);
        weightLabel.setGravity(Gravity.END);
        weightLabel.setSingleLine(true);
        weightLabel.setMaxWidth(dp(120));
        weightLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        weightLabel.setPadding(0, dp(2), dp(14), 0);
        weightBox.addView(weightLabel);
        bottomRow.addView(weightBox);
        side.addView(bottomRow);

        rowView.addView(side);
        card.addView(rowView);

        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription("Máquina " + m.number + ", " + exercise
                + ". Toque para ver os exercícios.");
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openMachineDetail(m, back); }
        });
        return card;
    }

    // ---------------- detalhe da máquina / exercício (v139) ----------------

    private void openMachineDetail(final Registry.Machine machine,
                                   final Runnable back) {
        showSecondary(new ViewFactory() {
            public View create() { return buildMachineDetail(machine, back); }
        }, false, back);
    }

    private void openExerciseDetail(final Registry.Exercise exercise,
                                    final Registry.Machine machine,
                                    final Runnable back) {
        showSecondary(new ViewFactory() {
            public View create() {
                return buildExerciseDetail(exercise, machine, back);
            }
        }, false, back);
    }

    /**
     * Entradas de um exercício (v144): máquina + nome normalizado
     * exato — peso/histórico são do exercício, sem misturar outro
     * exercício da mesma máquina nem série legada sem nome.
     * machineNumber <= 0 = exercício solto (casa só pelo nome).
     */
    private List<ExportData.Entry> entriesForExercise(int machineNumber,
                                                      String exerciseName) {
        if (machineNumber > 0) {
            return Features.entriesForExercise(
                    entries, machineNumber, exerciseName);
        }
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        String wanted = Registry.norm(exerciseName);
        for (ExportData.Entry e : entries) {
            if (Registry.norm(e.exercise).equals(wanted)) out.add(e);
        }
        return out;
    }

    private String lastDataLine(List<ExportData.Entry> list) {
        if (list == null || list.isEmpty()) return "Sem registro ainda";
        ExportData.Entry last = list.get(list.size() - 1);
        return ExportData.fmtCsv(last.weight) + " kg × " + last.reps
                + " · " + ExportData.fmtDateBr(last.date);
    }

    private View buildMachineDetail(final Registry.Machine machine,
                                    final Runnable back) {
        LinearLayout root = column();
        String exercise = machine.exercise == null
                || machine.exercise.trim().length() == 0
                ? "Máquina " + machine.number : machine.exercise.trim();
        List<Registry.Exercise> exercises = Registry.exercisesForMachine(
                registry.exercises, machine.number);
        root.addView(backHeader(exercise,
                "Máquina " + machine.number + " · " + exercises.size()
                        + (exercises.size() == 1
                                ? " exercício" : " exercícios"), back));

        // header com imagem grande + lápis de editar
        FrameLayout header = new FrameLayout(this);
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));
        Bitmap bmp = loadPhotoBitmap(machine.photo);
        ImageView headerImg;
        if (bmp != null) {
            headerImg = new ImageView(this);
            headerImg.setImageBitmap(bmp);
            headerImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            headerImg = assetImage(
                    MachineImages.assetForMachine(machine.number), 20);
        }
        header.addView(headerImg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        View shade = new View(this);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x0005080C, 0xD905080C}));
        header.addView(shade, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        TextView badge = text(String.valueOf(machine.number), 15,
                0xFF0B1A05, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(oval(ACCENT, 0));
        badge.setMinWidth(dp(34));
        badge.setPadding(dp(8), dp(5), dp(8), dp(5));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.TOP | Gravity.START;
        badgeLp.setMargins(dp(14), dp(14), 0, 0);
        header.addView(badge, badgeLp);
        View pencil = drawnIconButton(ICON_PENCIL,
                "Editar máquina " + machine.number,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        openMachineForm(machine, "", new Runnable() {
                            public void run() {
                                Registry.Machine fresh =
                                        findMachine(machine.number);
                                if (fresh != null) {
                                    openMachineDetail(fresh, back);
                                } else {
                                    back.run();
                                }
                            }
                        });
                    }
                });
        FrameLayout.LayoutParams pencilLp =
                new FrameLayout.LayoutParams(dp(46), dp(46));
        pencilLp.gravity = Gravity.TOP | Gravity.END;
        pencilLp.setMargins(0, dp(12), dp(12), 0);
        pencil.setLayoutParams(pencilLp);
        header.addView(pencil);
        LinearLayout headerTexts = column();
        headerTexts.setPadding(dp(16), 0, dp(16), dp(14));
        FrameLayout.LayoutParams htLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        htLp.gravity = Gravity.BOTTOM;
        headerTexts.setLayoutParams(htLp);
        headerTexts.addView(text(exercise, 22, TEXT, true));
        LinearLayout headerChips = row();
        String group = machine.group == null
                || machine.group.trim().length() == 0
                ? "Sem grupo" : machine.group.trim();
        headerChips.addView(chip(group));
        ExportData.Entry latest = latestEntryOnMachine(machine.number);
        Double lastWeight = lastExerciseWeight(latest);
        String latestName = latest == null || latest.exercise == null
                ? "" : latest.exercise.trim();
        headerChips.addView(chip(lastWeight == null
                ? "sem registro" : "último "
                        + (latestName.length() == 0 ? ""
                                : latestName + " ")
                        + ExportData.fmtCsv(lastWeight.doubleValue())
                        + " kg"));
        headerTexts.addView(headerChips);
        header.addView(headerTexts);
        root.addView(header);

        if (machine.notes != null && machine.notes.trim().length() > 0) {
            TextView notes = text(machine.notes.trim(), 14, MUTED, false);
            notes.setPadding(dp(4), dp(12), dp(4), 0);
            root.addView(notes);
        }

        TextView section = sectionTitle("Exercícios (" + exercises.size() + ")");
        section.setPadding(dp(4), dp(16), 0, dp(2));
        root.addView(section);
        if (exercises.isEmpty()) {
            root.addView(emptyState(ICON_DUMBBELL,
                    "Nenhum exercício vinculado",
                    "Esta máquina ainda não tem exercícios na lista. "
                            + "Cadastre abaixo ou pelo relógio ao "
                            + "treinar nela — sincroniza nos dois.",
                    null, null));
        }
        for (final Registry.Exercise e : exercises) {
            LinearLayout card = card();
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout rowView = row();
            ImageView img = assetImage(
                    MachineImages.assetForGroup(e.group), 14);
            img.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
            rowView.addView(img);
            LinearLayout texts = column();
            TextView name = text(e.name, 15, TEXT, true);
            texts.addView(name);
            LinearLayout chips = row();
            if (e.group != null && e.group.trim().length() > 0) {
                chips.addView(chip(e.group.trim()));
            }
            texts.addView(chips);
            TextView last = text(lastDataLine(
                    entriesForExercise(machine.number, e.name)),
                    13, MUTED, false);
            last.setPadding(0, dp(4), 0, 0);
            texts.addView(last);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMargins(dp(12), 0, dp(6), 0);
            texts.setLayoutParams(tLp);
            rowView.addView(texts);
            View editEx = drawnIconButton(ICON_PENCIL,
                    "Editar exercício " + e.name,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            openExerciseForm(machine, e, back);
                        }
                    });
            LinearLayout.LayoutParams editLp =
                    new LinearLayout.LayoutParams(dp(40), dp(40));
            editLp.setMargins(0, 0, dp(4), 0);
            editEx.setLayoutParams(editLp);
            rowView.addView(editEx);
            rowView.addView(text("›", 22, ACCENT, true));
            card.addView(rowView);
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openExerciseDetail(e, machine, new Runnable() {
                        public void run() { openMachineDetail(machine, back); }
                    });
                }
            });
            root.addView(card);
        }
        Button addExercise = button("+ Novo exercício nesta máquina", true);
        addExercise.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openExerciseForm(machine, null, back);
            }
        });
        root.addView(addExercise);
        return page(root);
    }

    /**
     * Cadastro/edição de exercício dentro da máquina (v144):
     * nome + grupo editáveis; salva no cadastro e sincroniza
     * p/ o relógio. Renomear não reescreve o histórico (as
     * séries antigas mantêm o nome gravado).
     */
    private void openExerciseForm(final Registry.Machine machine,
                                  final Registry.Exercise existing,
                                  final Runnable back) {
        showSecondary(new ViewFactory() {
            public View create() {
                return buildExerciseForm(machine, existing, back);
            }
        }, true, new Runnable() {
            public void run() { openMachineDetail(machine, back); }
        });
    }

    private View buildExerciseForm(final Registry.Machine machine,
                                   final Registry.Exercise existing,
                                   final Runnable back) {
        final Runnable toDetail = new Runnable() {
            public void run() { openMachineDetail(machine, back); }
        };
        LinearLayout root = column();
        root.addView(backHeader(existing == null
                        ? "Novo exercício" : "Editar exercício",
                "Máquina " + machine.number + " · " + machine.exercise,
                toDetail));
        LinearLayout form = card();
        form.addView(text("Nome do exercício", 13, MUTED, true));
        final EditText nameInput = input("Ex.: Puxada aberta", true);
        if (existing != null) nameInput.setText(existing.name);
        form.addView(nameInput);
        form.addView(text("Grupo muscular", 13, MUTED, true));
        final EditText groupInput = input("Escolha abaixo ou digite", true);
        if (existing != null && existing.group != null
                && existing.group.trim().length() > 0) {
            groupInput.setText(existing.group.trim());
        } else if (machine.group != null) {
            groupInput.setText(machine.group.trim());
        }
        form.addView(groupInput);
        LinearLayout chipRow = row();
        chipRow.setPadding(0, dp(2), 0, dp(4));
        for (final String group : registry.groups) {
            TextView c = chip(group);
            c.setClickable(true);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    groupInput.setText(group);
                    groupInput.setSelection(group.length());
                }
            });
            chipRow.addView(c);
        }
        android.widget.HorizontalScrollView chipScroll =
                new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.addView(chipRow);
        form.addView(chipScroll);
        final TextView error = text("", 14, DANGER, false);
        error.setPadding(0, dp(6), 0, 0);
        form.addView(error);
        Button save = button(existing == null
                ? "Cadastrar exercício" : "Salvar", true);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String name = nameInput.getText().toString().trim();
                if (name.length() == 0) {
                    error.setText("Informe o nome do exercício.");
                    return;
                }
                for (Registry.Exercise other
                        : Registry.exercisesForMachine(
                                registry.exercises, machine.number)) {
                    if (Registry.norm(other.name)
                            .equals(Registry.norm(name))
                            && (existing == null
                                    || !Registry.norm(other.name).equals(
                                            Registry.norm(existing.name)))) {
                        error.setText("Já existe “" + other.name
                                + "” nesta máquina.");
                        return;
                    }
                }
                String group = groupInput.getText().toString().trim();
                if (existing != null) {
                    Registry.deleteExercise(registry.exercises,
                            machine.number, existing.name);
                }
                Registry.upsertExercise(registry.exercises,
                        new Registry.Exercise(
                                machine.number, name, group));
                if (group.length() > 0 && !containsGroup(group)) {
                    registry.groups.add(group);
                }
                persistRegistry();
                Toast.makeText(PhoneActivity.this,
                        "Exercício salvo ✓ Sincronize p/ o relógio.",
                        Toast.LENGTH_SHORT).show();
                toDetail.run();
            }
        });
        form.addView(save);
        root.addView(form);
        if (existing != null) {
            Button delete = button("Excluir exercício", false);
            delete.setTextColor(DANGER);
            delete.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(PhoneActivity.this)
                            .setTitle("Excluir “" + existing.name + "”?")
                            .setMessage("Sai da lista da máquina "
                                    + machine.number
                                    + ". O histórico não é apagado. "
                                    + "Como a sincronização é por união, "
                                    + "ele pode voltar se ainda estiver "
                                    + "no relógio.")
                            .setNegativeButton("Cancelar", null)
                            .setPositiveButton("Excluir",
                                    new DialogInterface.OnClickListener() {
                                        public void onClick(
                                                DialogInterface d, int w) {
                                            Registry.deleteExercise(
                                                    registry.exercises,
                                                    machine.number,
                                                    existing.name);
                                            persistRegistry();
                                            toDetail.run();
                                        }
                                    })
                            .show();
                }
            });
            root.addView(delete);
        }
        return page(root);
    }

    private View buildExerciseDetail(final Registry.Exercise exercise,
                                     final Registry.Machine machine,
                                     final Runnable back) {
        LinearLayout root = column();
        root.addView(backHeader(exercise.name,
                (machine != null ? "Máquina " + machine.number + " · " : "")
                        + (exercise.group == null ? "" : exercise.group.trim()),
                back));
        FrameLayout header = new FrameLayout(this);
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(170)));
        ImageView headerImg = assetImage(machine != null
                ? MachineImages.assetForMachine(machine.number)
                : MachineImages.assetForGroup(exercise.group), 20);
        header.addView(headerImg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        View shade = new View(this);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x0005080C, 0xD905080C}));
        header.addView(shade, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(header);

        List<ExportData.Entry> list = entriesForExercise(
                machine != null ? machine.number : exercise.machine,
                exercise.name);
        double record = 0;
        double volume = 0;
        for (ExportData.Entry e : list) {
            record = Math.max(record, e.weight);
            volume += e.volume;
        }
        LinearLayout statsRow = row();
        LinearLayout.LayoutParams statsLp = matchWrap();
        statsLp.setMargins(-dp(6), dp(10), -dp(6), dp(2));
        statsRow.setLayoutParams(statsLp);
        statsRow.addView(statCard(ICON_BARS, ACCENT,
                HomeLogic.formatThousands(list.size()), "séries"));
        statsRow.addView(statCard(ICON_TROPHY, ACCENT,
                list.isEmpty() ? "—" : ExportData.fmtCsv(record), "recorde kg"));
        statsRow.addView(statCard(ICON_DUMBBELL, ACCENT,
                HomeLogic.formatThousands(Math.round(volume)), "kg volume"));
        root.addView(statsRow);

        TextView section = sectionTitle("Histórico");
        section.setPadding(dp(4), dp(14), 0, dp(2));
        root.addView(section);
        if (list.isEmpty()) {
            root.addView(emptyState(ICON_CLOCK, "Sem registro ainda",
                    "Quando treinar este exercício no relógio e "
                            + "sincronizar, as séries aparecem aqui.",
                    null, null));
        } else {
            int shown = 0;
            for (int i = list.size() - 1; i >= 0 && shown < 30; i--, shown++) {
                ExportData.Entry e = list.get(i);
                LinearLayout card = card();
                card.setPadding(dp(14), dp(10), dp(14), dp(10));
                LinearLayout rowView = row();
                LinearLayout texts = column();
                texts.addView(text(ExportData.fmtCsv(e.weight) + " kg × "
                        + e.reps, 16, TEXT, true));
                texts.addView(text(ExportData.fmtDateBr(e.date)
                        + (e.time != null && e.time.length() > 0
                                ? " · " + e.time : ""), 13, MUTED, false));
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                texts.setLayoutParams(tLp);
                rowView.addView(texts);
                if (e.kcal > 0) {
                    rowView.addView(text(Math.round(e.kcal) + " kcal",
                            13, ACCENT, true));
                }
                card.addView(rowView);
                root.addView(card);
            }
        }
        return page(root);
    }

    // ---------------- formulário de máquina ----------------

    private void openMachineForm(final Registry.Machine existing,
                                 final String presetGroup,
                                 final Runnable back) {
        formPhoto = existing != null && existing.photo != null
                ? existing.photo : "";
        formExisting = existing;
        showSecondary(new ViewFactory() {
            public View create() {
                return buildMachineForm(existing, presetGroup, back);
            }
        }, true, back);
    }

    private View buildMachineForm(final Registry.Machine existing,
                                  String presetGroup, final Runnable back) {
        LinearLayout root = column();
        root.addView(backHeader(existing == null ? "Nova máquina" : "Editar máquina",
                existing == null ? "Cadastre a máquina da academia"
                        : "Máquina " + existing.number, back));

        LinearLayout form = card();
        form.addView(text("Número da máquina", 13, MUTED, true));
        final EditText numberInput = input("Ex.: 1", true);
        numberInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (existing != null) numberInput.setText(String.valueOf(existing.number));
        formNumberInput = numberInput;
        form.addView(numberInput);

        form.addView(text("Exercício", 13, MUTED, true));
        final EditText exerciseInput = input("Ex.: Abdômen", true);
        if (existing != null && existing.exercise != null) {
            exerciseInput.setText(existing.exercise);
        }
        form.addView(exerciseInput);

        form.addView(text("Grupo muscular", 13, MUTED, true));
        final EditText groupInput = input("Escolha abaixo ou digite", true);
        if (existing != null && existing.group != null) {
            groupInput.setText(existing.group);
        } else if (presetGroup != null && presetGroup.length() > 0) {
            groupInput.setText(presetGroup);
        }
        formGroupInput = groupInput;
        form.addView(groupInput);
        // chips de grupos cadastrados (toque preenche o campo)
        LinearLayout chipRow = row();
        chipRow.setPadding(0, dp(2), 0, dp(4));
        for (final String group : registry.groups) {
            TextView c = chip(group);
            c.setClickable(true);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    groupInput.setText(group);
                    groupInput.setSelection(group.length());
                }
            });
            chipRow.addView(c);
        }
        // quebra simples: chips em rolagem horizontal
        android.widget.HorizontalScrollView chipScroll =
                new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.addView(chipRow);
        form.addView(chipScroll);

        form.addView(text("Observações", 13, MUTED, true));
        final EditText notesInput = input("Ex.: banco no furo 3, pegada aberta", false);
        notesInput.setMinLines(2);
        notesInput.setGravity(Gravity.TOP);
        if (existing != null && existing.notes != null) {
            notesInput.setText(existing.notes);
        }
        form.addView(notesInput);

        form.addView(text("Foto da máquina (opcional)", 13, MUTED, true));
        formPhotoBox = column();
        formPhotoBox.setPadding(0, dp(6), 0, dp(2));
        form.addView(formPhotoBox);
        refreshFormPhotoPreview(existing);
        LinearLayout photoButtons = row();
        Button pick = button(formPhoto.length() > 0 ? "Trocar foto" : "Escolher foto",
                false);
        pick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickMachinePhoto(); }
        });
        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pickLp.setMargins(0, dp(6), dp(6), 0);
        pick.setLayoutParams(pickLp);
        photoButtons.addView(pick);
        Button removePhoto = button("Remover foto", false);
        removePhoto.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                formPhoto = "";
                refreshFormPhotoPreview(existing);
            }
        });
        LinearLayout.LayoutParams removeLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        removeLp.setMargins(dp(6), dp(6), 0, 0);
        removePhoto.setLayoutParams(removeLp);
        photoButtons.addView(removePhoto);
        form.addView(photoButtons);

        final TextView error = text("", 14, DANGER, false);
        error.setPadding(0, dp(6), 0, 0);
        form.addView(error);

        Button save = button(existing == null ? "Cadastrar máquina" : "Salvar",
                true);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int number;
                try {
                    number = Integer.parseInt(
                            numberInput.getText().toString().trim());
                } catch (Exception e) {
                    error.setText("Informe o número da máquina.");
                    return;
                }
                String exercise = exerciseInput.getText().toString().trim();
                if (number <= 0) {
                    error.setText("O número da máquina deve ser maior que zero.");
                    return;
                }
                if (exercise.length() == 0) {
                    error.setText("Informe o exercício.");
                    return;
                }
                Registry.Machine clash = findMachine(number);
                if (clash != null && (existing == null
                        || clash.number != existing.number)) {
                    error.setText("Já existe uma máquina com o número "
                            + number + " (" + clash.exercise + ").");
                    return;
                }
                String group = groupInput.getText().toString().trim();
                String notes = notesInput.getText().toString().trim();
                String oldPhoto = existing == null ? "" : existing.photo;
                Registry.Machine saved = new Registry.Machine(
                        number, exercise, group, notes, formPhoto);
                if (existing != null) {
                    registry.machines.remove(existing);
                }
                registry.machines.add(saved);
                if (group.length() > 0 && !containsGroup(group)) {
                    registry.groups.add(group);
                }
                persistRegistry();
                if (oldPhoto != null && oldPhoto.length() > 0
                        && !oldPhoto.equals(formPhoto)) {
                    deletePhotoFileIfUnused(oldPhoto);
                }
                Toast.makeText(PhoneActivity.this,
                        "Máquina " + number + " salva ✓",
                        Toast.LENGTH_SHORT).show();
                back.run();
            }
        });
        form.addView(save);
        root.addView(form);

        if (existing != null) {
            Button delete = button("Excluir máquina", false);
            delete.setTextColor(DANGER);
            delete.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(PhoneActivity.this)
                            .setTitle("Excluir máquina " + existing.number + "?")
                            .setMessage("O cadastro de “" + existing.exercise
                                    + "” será removido. O histórico de treinos "
                                    + "não é apagado.")
                            .setNegativeButton("Cancelar", null)
                            .setPositiveButton("Excluir",
                                    new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface d, int w) {
                                            registry.machines.remove(existing);
                                            persistRegistry();
                                            if (existing.photo != null
                                                    && existing.photo.length() > 0) {
                                                deletePhotoFileIfUnused(existing.photo);
                                            }
                                            Toast.makeText(PhoneActivity.this,
                                                    "Máquina excluída.",
                                                    Toast.LENGTH_SHORT).show();
                                            back.run();
                                        }
                                    })
                            .show();
                }
            });
            root.addView(delete);
        }
        return page(root);
    }

    private boolean containsGroup(String group) {
        for (String g : registry.groups) {
            if (g.equalsIgnoreCase(group)) return true;
        }
        return false;
    }

    private void refreshFormPhotoPreview(Registry.Machine existing) {
        if (formPhotoBox == null) return;
        formPhotoBox.removeAllViews();
        Registry.Machine preview = new Registry.Machine(
                existing == null ? 0 : existing.number,
                existing == null ? "" : existing.exercise,
                "", "", formPhoto);
        LinearLayout rowView = row();
        rowView.addView(machineThumb(preview, "", preview.number, 84));
        TextView hint = text(formPhoto.length() > 0
                ? "Foto: " + formPhoto
                : "Sem foto sua: o app mostra a imagem da máquina.",
                13, MUTED, false);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hLp.setMargins(dp(14), 0, 0, 0);
        hint.setLayoutParams(hLp);
        rowView.addView(hint);
        formPhotoBox.addView(rowView);
    }

    private void pickMachinePhoto() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_PHOTO);
        } catch (Exception e) {
            Toast.makeText(this, "Não encontrei um app de fotos neste celular.",
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Copia a foto escolhida p/ o armazenamento interno e guarda o nome. */
    private void handlePickedPhoto(final Uri uri) {
        final String mime = getContentResolver().getType(uri);
        final String ext = mime != null && mime.contains("png") ? ".png"
                : mime != null && mime.contains("webp") ? ".webp" : ".jpg";
        int number = 0;
        if (formNumberInput != null) {
            try {
                number = Integer.parseInt(
                        formNumberInput.getText().toString().trim());
            } catch (Exception ignored) { }
        }
        final String fileName = "maquina-" + (number > 0 ? number : "nova")
                + "-" + System.currentTimeMillis() + ext;
        new Thread(new Runnable() {
            public void run() {
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in == null) throw new Exception("sem leitura");
                    byte[] bytes = readBytes(in, 20 * 1024 * 1024);
                    File out = new File(photosDir(), fileName);
                    FileOutputStream fos = new FileOutputStream(out);
                    fos.write(bytes);
                    fos.close();
                    runOnUiThread(new Runnable() {
                        public void run() {
                            formPhoto = fileName;
                            photoCache.remove(fileName);
                            refreshFormPhotoPreview(formExisting);
                            Toast.makeText(PhoneActivity.this,
                                    "Foto adicionada ✓ Toque em Salvar.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            Toast.makeText(PhoneActivity.this,
                                    "Não consegui copiar essa foto.",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    /** Apaga o arquivo interno da foto se nenhuma máquina mais a usa. */
    private void deletePhotoFileIfUnused(String photo) {
        if (photo == null || photo.length() == 0) return;
        String name = new File(photo).getName();
        for (Registry.Machine m : registry.machines) {
            if (m.photo != null && name.equals(new File(m.photo).getName())) {
                return;
            }
        }
        photoCache.remove(name);
        try {
            File f = new File(photosDir(), name);
            if (f.exists()) f.delete();
        } catch (Exception ignored) { }
    }

    // ---------------- tela: Grupos ----------------

    private View buildGroups() {
        LinearLayout root = column();
        root.addView(tabHeader("Grupos", "Volume e séries desta semana", null));

        if (registry.groups.isEmpty()) {
            root.addView(emptyState(ICON_GRID, "Nenhum grupo cadastrado",
                    "Crie grupos musculares (Peito, Costas, Pernas…) para "
                            + "organizar suas máquinas e acompanhar a semana.",
                    "Cadastrar grupo", new View.OnClickListener() {
                        public void onClick(View v) { groupDialog(null); }
                    }));
        } else {
            LocalDate weekStart = Stats.weekStart(LocalDate.now());
            LinkedHashMap<String, double[]> stats = Registry.groupStats(
                    entriesWithMachineGroup(), registry.groups,
                    weekStart.toString());
            if (stats == null) stats = new LinkedHashMap<String, double[]>();

            LinearLayout gridRow = null;
            for (int i = 0; i < registry.groups.size(); i++) {
                if (i % 2 == 0) {
                    gridRow = row();
                    gridRow.setGravity(Gravity.TOP);
                    root.addView(gridRow);
                }
                final String group = registry.groups.get(i);
                double[] values = stats.get(group);
                double sets = values != null && values.length > 0 ? values[0] : 0;
                double volume = values != null && values.length > 1 ? values[1] : 0;
                gridRow.addView(groupCard(group, sets, volume));
                if (i == registry.groups.size() - 1 && i % 2 == 0) {
                    View filler = new View(this);
                    LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    fLp.setMargins(dp(4), dp(4), dp(4), dp(4));
                    filler.setLayoutParams(fLp);
                    gridRow.addView(filler);
                }
            }
            TextView goal = text("Meta da semana: "
                    + (int) GROUP_WEEK_GOAL_SETS + " séries por grupo.",
                    12, MUTED, false);
            goal.setPadding(dp(4), dp(8), 0, 0);
            root.addView(goal);
        }

        return pageWithFab(root, new View.OnClickListener() {
            public void onClick(View v) { groupDialog(null); }
        });
    }


    /**
     * Séries com o grupo muscular preenchido a partir do cadastro
     * quando o registro não traz muscle (Registry.groupStats casa
     * pelo entry.muscle). Não altera a lista original.
     */
    private List<ExportData.Entry> entriesWithMachineGroup() {
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>(entries.size());
        for (ExportData.Entry e : entries) {
            if (e.muscle.length() == 0) {
                Registry.Machine m = findMachine(e.machine);
                if (m != null && m.group != null
                        && m.group.trim().length() > 0) {
                    out.add(new ExportData.Entry(e.date, e.time, e.machine,
                            e.weight, e.reps, e.volume, e.exercise, e.rpe,
                            e.technique, m.group.trim(), e.hrAvg, e.hrMax,
                            e.kcal, e.durationSec));
                    continue;
                }
            }
            out.add(e);
        }
        return out;
    }

    private View groupCard(final String group, double sets, double volume) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        boolean goalDone = sets >= GROUP_WEEK_GOAL_SETS;
        card.setBackground(rounded(CARD, 22, goalDone ? ACCENT2 : BORDER));
        card.setElevation(dp(2));
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(),
                        view.getHeight(), dp(22));
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        card.setLayoutParams(lp);

        // header com imagem representativa do grupo (mockup, v136)
        FrameLayout header = new FrameLayout(this);
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(112)));
        ImageView img = assetImage(MachineImages.assetForGroup(group), 0);
        header.addView(img, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        View shade = new View(this);
        GradientDrawable shadeG = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x3305080C, 0xE6121A24});
        shade.setBackground(shadeG);
        header.addView(shade, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        TextView menu = text("⋯", 22, TEXT, true);
        menu.setGravity(Gravity.CENTER);
        menu.setBackground(oval(0x9905080C, 0));
        menu.setContentDescription("Opções do grupo " + group);
        menu.setClickable(true);
        FrameLayout.LayoutParams menuLp = new FrameLayout.LayoutParams(dp(36), dp(36));
        menuLp.gravity = Gravity.TOP | Gravity.END;
        menuLp.setMargins(0, dp(8), dp(8), 0);
        menu.setLayoutParams(menuLp);
        menu.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { groupOptions(group); }
        });
        header.addView(menu);
        card.addView(header);

        LinearLayout body = column();
        body.setPadding(dp(14), dp(9), dp(14), dp(12));
        body.addView(text(group, 17, TEXT, true));
        int machineCount = 0;
        for (Registry.Machine m : registry.machines) {
            if (group.equalsIgnoreCase(m.group == null ? "" : m.group.trim())) {
                machineCount++;
            }
        }
        body.addView(text((int) sets + (sets == 1 ? " série" : " séries")
                + " · " + fmtKg(volume), 13, MUTED, false));
        body.addView(text(machineCount
                + (machineCount == 1 ? " máquina" : " máquinas"), 12, MUTED, false));

        LinearLayout progressRow = row();
        progressRow.addView(progressTrack(sets / GROUP_WEEK_GOAL_SETS));
        int pct = (int) Math.min(100, Math.round(
                sets / GROUP_WEEK_GOAL_SETS * 100));
        TextView pctTv = text(pct + "%", 12, ACCENT, true);
        LinearLayout.LayoutParams pctLp = wrapWrap();
        pctLp.setMargins(0, dp(8), 0, 0);
        pctTv.setLayoutParams(pctLp);
        progressRow.addView(pctTv);
        body.addView(progressRow);
        card.addView(body);

        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openGroupMachines(group); }
        });
        return card;
    }

    private void groupOptions(final String group) {
        new AlertDialog.Builder(this)
                .setTitle(group)
                .setItems(new String[]{"Ver máquinas", "Editar grupo",
                                "Excluir grupo"},
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                if (which == 0) openGroupMachines(group);
                                else if (which == 1) groupDialog(group);
                                else confirmDeleteGroup(group);
                            }
                        })
                .show();
    }

    /** Cadastrar (existing == null) ou renomear grupo. */
    private void groupDialog(final String existing) {
        final EditText nameInput = input("Nome do grupo", true);
        if (existing != null) {
            nameInput.setText(existing);
            nameInput.setSelection(existing.length());
        }
        LinearLayout box = column();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(nameInput);
        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Novo grupo" : "Editar grupo")
                .setView(box)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(existing == null ? "Cadastrar" : "Salvar",
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                String name = nameInput.getText()
                                        .toString().trim();
                                if (name.length() == 0) {
                                    Toast.makeText(PhoneActivity.this,
                                            "Informe o nome do grupo.",
                                            Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                if (existing == null) {
                                    if (containsGroup(name)) {
                                        Toast.makeText(PhoneActivity.this,
                                                "Esse grupo já existe.",
                                                Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    registry.groups.add(name);
                                } else if (!existing.equals(name)) {
                                    if (containsGroup(name)
                                            && !existing.equalsIgnoreCase(name)) {
                                        Toast.makeText(PhoneActivity.this,
                                                "Esse grupo já existe.",
                                                Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    int idx = registry.groups.indexOf(existing);
                                    if (idx >= 0) registry.groups.set(idx, name);
                                    for (Registry.Machine m : registry.machines) {
                                        if (existing.equalsIgnoreCase(
                                                m.group == null ? ""
                                                        : m.group.trim())) {
                                            m.group = name;
                                        }
                                    }
                                }
                                persistRegistry();
                                refresh();
                            }
                        })
                .show();
    }

    private void confirmDeleteGroup(final String group) {
        int machineCount = 0;
        for (Registry.Machine m : registry.machines) {
            if (group.equalsIgnoreCase(m.group == null ? "" : m.group.trim())) {
                machineCount++;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Excluir grupo " + group + "?")
                .setMessage(machineCount == 0
                        ? "O grupo será removido do cadastro."
                        : machineCount + (machineCount == 1
                                ? " máquina ficará" : " máquinas ficarão")
                                + " sem grupo. O histórico de treinos "
                                + "não é apagado.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir",
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                registry.groups.remove(group);
                                for (Registry.Machine m : registry.machines) {
                                    if (group.equalsIgnoreCase(
                                            m.group == null ? ""
                                                    : m.group.trim())) {
                                        m.group = "";
                                    }
                                }
                                persistRegistry();
                                refresh();
                            }
                        })
                .show();
    }

    private void openGroupMachines(final String group) {
        showSecondary(new ViewFactory() {
            public View create() { return buildGroupMachines(group); }
        }, false, backToTab(TAB_GROUPS));
    }

    private View buildGroupMachines(final String group) {
        LinearLayout root = column();
        int count = 0;
        for (Registry.Machine m : registry.machines) {
            if (group.equalsIgnoreCase(m.group == null ? "" : m.group.trim())) {
                count++;
            }
        }
        root.addView(backHeader(group,
                count + (count == 1 ? " máquina" : " máquinas"),
                backToTab(TAB_GROUPS)));
        LinearLayout listBox = column();
        root.addView(listBox);
        fillMachineList(listBox, group, false);
        return pageWithFab(root, new View.OnClickListener() {
            public void onClick(View v) {
                openMachineForm(null, group, new Runnable() {
                    public void run() { openGroupMachines(group); }
                });
            }
        });
    }

    // ---------------- tela: Histórico (Progresso, v140) ----------------
    // Fiel ao mockup aprovado: título + calendário, seletor de
    // exercício com 4S/12S/1A, gráfico com eixo, recorde com delta e
    // sessões recentes. Detalhes/relatórios pelo calendário/Ver tudo.

    private View buildProgress() {
        LinearLayout root = column();
        root.addView(tabHeader("Progresso", "Evolução de volume",
                drawnIconButton(ICON_CALENDAR,
                        "Histórico detalhado e relatórios",
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                openProgressMenu();
                            }
                        })));

        if (entries.isEmpty()) {
            root.addView(emptyState(ICON_CLOCK, "Sem treinos ainda",
                    "Sincronize com o relógio ou importe um arquivo em "
                            + "Ajustes para ver sua evolução aqui.",
                    "Abrir Ajustes", new View.OnClickListener() {
                        public void onClick(View v) { openSettings(); }
                    }));
            return page(root);
        }

        final List<ProgressLogic.Option> options =
                ProgressLogic.options(entries);
        if (progressKey == null) {
            progressKey = ProgressLogic.defaultKey(entries);
        }
        ProgressLogic.Option selected = options.get(0);
        for (ProgressLogic.Option o : options) {
            if (o.key.equals(progressKey)) { selected = o; break; }
        }
        final List<ExportData.Entry> filtered =
                ProgressLogic.filter(entries, selected.key);

        root.addView(progressSelectorBar(options, selected));

        // gráfico: volume por semana do filtro/período
        double[] volumes = ProgressLogic.weeklyVolumes(filtered,
                progressWeeks, LocalDate.now());
        List<Double> weekValues = new ArrayList<Double>();
        for (double v : volumes) weekValues.add(Double.valueOf(v));
        LinearLayout chartCard = card();
        chartCard.setBackground(rounded(HOME_CARD, 20, HOME_BORDER));
        LinearLayout chartHead = row();
        TextView chartTitle = text("Volume por semana", 16, TEXT, true);
        chartHead.addView(chartTitle);
        View cSpacer = new View(this);
        chartHead.addView(cSpacer, new LinearLayout.LayoutParams(0, dp(1), 1f));
        chartHead.addView(text("kg", 12, MUTED, false));
        chartCard.addView(chartHead);
        ProgressChartView chart = new ProgressChartView(this,
                ProgressLogic.weekLabels(progressWeeks), weekValues,
                ProgressLogic.labelStep(progressWeeks));
        chart.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(196)));
        chartCard.addView(chart);
        root.addView(chartCard);

        // recorde com delta (mockup: troféu, 70 kg ↑ +10 kg, data)
        ProgressLogic.Record record = ProgressLogic.record(filtered);
        if (record != null) {
            root.addView(progressRecordCard(record));
        }

        // sessões recentes (3, como no mockup)
        LinearLayout sessionsHead = row();
        sessionsHead.setPadding(dp(2), dp(12), dp(2), dp(2));
        sessionsHead.addView(text("Sessões recentes", 17, TEXT, true));
        View sSpacer = new View(this);
        sessionsHead.addView(sSpacer, new LinearLayout.LayoutParams(0, dp(1), 1f));
        TextView seeAll = text("Ver tudo ›", 13, MUTED, false);
        seeAll.setClickable(true);
        seeAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openHistoryDetail(); }
        });
        sessionsHead.addView(seeAll);
        root.addView(sessionsHead);

        List<ProgressLogic.Session> recent =
                ProgressLogic.recentSessions(filtered, 3);
        if (recent.isEmpty()) {
            root.addView(emptyState(ICON_CLOCK, "Sem sessões neste filtro",
                    "Escolha outro exercício no seletor acima.",
                    null, null));
        } else {
            LinearLayout sessions = card();
            sessions.setBackground(rounded(HOME_CARD, 20, HOME_BORDER));
            sessions.setPadding(dp(14), dp(6), dp(14), dp(6));
            int[] tileIcons = {ICON_DUMBBELL, ICON_HEART, ICON_CHART};
            for (int i = 0; i < recent.size(); i++) {
                if (i > 0) sessions.addView(divider());
                sessions.addView(progressSessionRow(recent.get(i),
                        tileIcons[i % tileIcons.length]));
            }
            root.addView(sessions);
        }

        ScrollView scroll = page(root);
        root.setPadding(dp(20), dp(14), dp(20), dp(20));
        return scroll;
    }

    /** Barra do seletor: miniatura + exercício + ⌄ | 4S 12S 1A. */
    private View progressSelectorBar(
            final List<ProgressLogic.Option> options,
            final ProgressLogic.Option selected) {
        LinearLayout bar = row();
        bar.setBackground(rounded(HOME_CARD, 16, HOME_BORDER));
        bar.setPadding(dp(8), dp(7), dp(8), dp(7));
        LinearLayout.LayoutParams barLp = matchWrap();
        barLp.setMargins(0, dp(2), 0, dp(8));
        bar.setLayoutParams(barLp);

        LinearLayout pick = row();
        pick.setClickable(true);
        pick.setFocusable(true);
        pick.setContentDescription("Escolher exercício: " + selected.label);
        pick.addView(machineThumb(findMachine(selected.machine),
                selected.label, selected.machine, 42, false));
        TextView name = text(selected.label, 15, TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameLp.setMargins(dp(10), 0, dp(2), 0);
        name.setLayoutParams(nameLp);
        pick.addView(name);
        TextView chevron = text("⌄", 16, MUTED, true);
        chevron.setPadding(0, 0, dp(6), dp(4));
        pick.addView(chevron);
        pick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openProgressPicker(options); }
        });
        bar.addView(pick, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout segmented = row();
        segmented.setBackground(rounded(0xFF0B1119, 12, HOME_BORDER));
        segmented.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < ProgressLogic.PERIOD_WEEKS.length; i++) {
            final int weeks = ProgressLogic.PERIOD_WEEKS[i];
            boolean active = progressWeeks == weeks;
            TextView seg = text(ProgressLogic.PERIOD_LABELS[i], 13,
                    active ? 0xFF0B1A05 : MUTED, true);
            seg.setGravity(Gravity.CENTER);
            seg.setSingleLine(true);
            seg.setPadding(dp(11), dp(6), dp(11), dp(6));
            if (active) seg.setBackground(rounded(ACCENT, 10, 0));
            seg.setClickable(true);
            seg.setFocusable(true);
            seg.setContentDescription("Período " + weeks + " semanas");
            seg.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    progressWeeks = weeks;
                    refresh();
                }
            });
            segmented.addView(seg);
        }
        bar.addView(segmented);
        return bar;
    }

    private void openProgressPicker(
            final List<ProgressLogic.Option> options) {
        String[] labels = new String[options.size()];
        int checked = 0;
        for (int i = 0; i < options.size(); i++) {
            ProgressLogic.Option o = options.get(i);
            labels[i] = o.label + "  ·  " + o.sets
                    + (o.sets == 1 ? " série" : " séries");
            if (o.key.equals(progressKey)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Exercício")
                .setSingleChoiceItems(labels, checked,
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                progressKey = options.get(which).key;
                                d.dismiss();
                                refresh();
                            }
                        })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Menu do calendário: detalhe, gráficos, relatórios, backup. */
    private void openProgressMenu() {
        final String[] labels = {"Histórico detalhado (busca)", "Gráficos",
                "Relatórios avançados", "Conquistas e desafios",
                "Backup e arquivos (Ajustes)"};
        new AlertDialog.Builder(this)
                .setTitle("Histórico e relatórios")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) openHistoryDetail();
                        else if (which == 1) openCharts();
                        else if (which == 2) {
                            showPhoneReport("Relatórios avançados",
                                    phoneReports(), backToTab(TAB_HISTORY));
                        } else if (which == 3) {
                            showPhoneReport("Conquistas e desafios",
                                    phoneAchievements(),
                                    backToTab(TAB_HISTORY));
                        } else openSettings();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private View progressRecordCard(ProgressLogic.Record record) {
        LinearLayout recordCard = card();
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF16240F, HOME_CARD});
        g.setCornerRadius(dp(20));
        g.setStroke(Math.max(1, dp(1)), ACCENT2);
        recordCard.setBackground(g);
        recordCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout recordRow = row();
        FrameLayout trophyBox = new FrameLayout(this);
        trophyBox.setBackground(oval(ACCENT_DARK, ACCENT2));
        trophyBox.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        View trophy = iconView(ICON_TROPHY, 30, ACCENT);
        FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(dp(30), dp(30));
        tLp.gravity = Gravity.CENTER;
        trophy.setLayoutParams(tLp);
        trophyBox.addView(trophy);
        recordRow.addView(trophyBox);

        LinearLayout texts = column();
        LinearLayout.LayoutParams txLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        txLp.setMargins(dp(14), 0, 0, 0);
        texts.setLayoutParams(txLp);
        texts.addView(text("Recorde", 13, MUTED, true));
        LinearLayout valueRow = row();
        valueRow.addView(text(ExportData.fmtCsv(record.entry.weight)
                + " kg", 24, TEXT, true));
        if (record.delta > 0) {
            TextView delta = text("  ↑ +" + ExportData.fmtCsv(record.delta)
                    + " kg", 14, ACCENT, true);
            valueRow.addView(delta);
        }
        texts.addView(valueRow);
        String detail = (record.entry.exercise.length() > 0
                ? record.entry.exercise + " · " : "")
                + "Máquina " + record.entry.machine;
        texts.addView(text(detail, 12, MUTED, false));
        recordRow.addView(texts);

        TextView date = text(
                ProgressLogic.sessionDateLabel(record.entry.date),
                12, MUTED, false);
        date.setGravity(Gravity.END | Gravity.BOTTOM);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(56));
        date.setLayoutParams(dLp);
        recordRow.addView(date);
        recordCard.addView(recordRow);
        return recordCard;
    }

    private View progressSessionRow(final ProgressLogic.Session session,
                                    int iconKind) {
        LinearLayout sessionRow = row();
        sessionRow.setPadding(0, dp(8), 0, dp(8));
        sessionRow.setClickable(true);
        sessionRow.setFocusable(true);
        sessionRow.setContentDescription("Sessão de "
                + ProgressLogic.sessionDateLabel(session.date));

        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(rounded(CARD2, 12, HOME_BORDER));
        tile.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        View icon = iconView(iconKind, 24,
                iconKind == ICON_HEART ? 0xFFF87171 : TEXT);
        FrameLayout.LayoutParams iLp = new FrameLayout.LayoutParams(dp(24), dp(24));
        iLp.gravity = Gravity.CENTER;
        icon.setLayoutParams(iLp);
        tile.addView(icon);
        sessionRow.addView(tile);

        LinearLayout texts = column();
        LinearLayout.LayoutParams txLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        txLp.setMargins(dp(12), 0, dp(8), 0);
        texts.setLayoutParams(txLp);
        texts.addView(text(ProgressLogic.sessionDateLabel(session.date),
                15, TEXT, true));
        TextView detail = text(session.detailLine(), 13, MUTED, false);
        detail.setSingleLine(true);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(detail);
        sessionRow.addView(texts);

        LinearLayout right = column();
        right.setGravity(Gravity.END);
        String main = session.kcal > 0
                ? Math.round(session.kcal) + " kcal"
                : fmtKg(session.volume);
        TextView mainTv = text(main, 15, TEXT, true);
        mainTv.setGravity(Gravity.END);
        right.addView(mainTv);
        if (session.hrAvg > 0) {
            LinearLayout hrRow = row();
            hrRow.setGravity(Gravity.END);
            hrRow.addView(iconView(ICON_HEART, 13, 0xFFF87171));
            TextView hrTv = text(" " + session.hrAvg + " bpm", 13,
                    0xFFF87171, false);
            hrTv.setGravity(Gravity.END);
            hrRow.addView(hrTv);
            right.addView(hrRow);
        }
        sessionRow.addView(right);
        sessionRow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openSessionDetail(session); }
        });
        return sessionRow;
    }

    /** Detalhe de uma sessão (dia) tocada em Sessões recentes. */
    private void openSessionDetail(final ProgressLogic.Session session) {
        showSecondary(new ViewFactory() {
            public View create() {
                LinearLayout root = column();
                root.addView(backHeader(
                        ProgressLogic.sessionDateLabel(session.date),
                        session.detailLine() + " · " + fmtKg(session.volume)
                                + (session.kcal > 0
                                        ? " · " + Math.round(session.kcal)
                                                + " kcal" : "")
                                + (session.hrAvg > 0
                                        ? " · " + session.hrAvg + " bpm" : ""),
                        backToTab(TAB_HISTORY)));
                LinearLayout list = card();
                list.setBackground(rounded(HOME_CARD, 20, HOME_BORDER));
                for (int i = 0; i < session.sets.size(); i++) {
                    if (i > 0) list.addView(divider());
                    ExportData.Entry e = session.sets.get(i);
                    LinearLayout r = row();
                    r.setPadding(0, dp(6), 0, dp(6));
                    r.addView(machineThumb(findMachine(e.machine),
                            e.exercise, e.machine, 48, false));
                    LinearLayout tx = column();
                    LinearLayout.LayoutParams txLp =
                            new LinearLayout.LayoutParams(0,
                                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    txLp.setMargins(dp(12), 0, 0, 0);
                    tx.setLayoutParams(txLp);
                    tx.addView(text(ProgressLogic.entryLabel(e)
                            + " · Máquina " + e.machine, 15, TEXT, true));
                    tx.addView(text(ExportData.fmtCsv(e.weight) + " kg × "
                            + e.reps + " reps"
                            + (e.time.length() > 0 ? " · " + e.time : ""),
                            13, MUTED, false));
                    r.addView(tx);
                    list.addView(r);
                }
                root.addView(list);
                return page(root);
            }
        }, false, backToTab(TAB_HISTORY));
    }

    private void openHistoryDetail() {
        showSecondary(new ViewFactory() {
            public View create() { return buildHistory(); }
        }, false, backToTab(TAB_HISTORY));
    }

    private void openCharts() {
        showSecondary(new ViewFactory() {
            public View create() { return buildCharts(); }
        }, false, backToTab(TAB_HISTORY));
    }

    // ---------------- histórico detalhado ----------------

    private View buildHistory() {
        LinearLayout root = column();
        root.addView(backHeader("Histórico",
                entries.size() + (entries.size() == 1
                        ? " série em " : " séries em ")
                        + ExportData.dayCount(entries)
                        + (ExportData.dayCount(entries) == 1 ? " dia" : " dias"),
                backToTab(TAB_HISTORY)));

        if (entries.isEmpty()) {
            root.addView(emptyState(ICON_CLOCK, "Nada por aqui ainda",
                    "Sincronize com o relógio na aba Início ou importe "
                            + "um arquivo em Ajustes.", null, null));
            return page(root);
        }

        EditText search = input("Buscar exercício, máquina ou grupo…", true);
        search.setText(searchQuery);
        search.setSelection(searchQuery.length());
        final LinearLayout listBox = column();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                searchQuery = s.toString();
                fillHistory(listBox);
            }
        });
        root.addView(search);
        root.addView(listBox);
        fillHistory(listBox);
        return page(root);
    }

    private void fillHistory(LinearLayout listBox) {
        listBox.removeAllViews();
        String q = searchQuery.trim().toLowerCase(Locale.US);
        Map<String, List<ExportData.Entry>> byDay =
                new LinkedHashMap<String, List<ExportData.Entry>>();
        int matched = 0;
        for (int i = entries.size() - 1; i >= 0; i--) {
            ExportData.Entry e = entries.get(i);
            if (q.length() > 0) {
                String hay = (e.exercise + " máquina " + e.machine + " "
                        + e.muscle + " " + e.technique)
                        .toLowerCase(Locale.US);
                if (!hay.contains(q)) continue;
            }
            List<ExportData.Entry> day = byDay.get(e.date);
            if (day == null) {
                day = new ArrayList<ExportData.Entry>();
                byDay.put(e.date, day);
            }
            day.add(e);
            matched++;
        }
        if (matched == 0) {
            listBox.addView(emptyState(ICON_SEARCH, "Nenhuma série encontrada",
                    "Nada para “" + searchQuery.trim() + "”.", null, null));
            return;
        }
        int shown = 0;
        for (Map.Entry<String, List<ExportData.Entry>> day : byDay.entrySet()) {
            if (shown >= 300) break;
            double volume = 0;
            for (ExportData.Entry e : day.getValue()) volume += e.volume;
            LinearLayout dayCard = card();
            TextView head = text(ExportData.fmtDateBr(day.getKey())
                    + "  ·  " + day.getValue().size()
                    + (day.getValue().size() == 1 ? " série · " : " séries · ")
                    + fmtKg(volume), 16, ACCENT, true);
            dayCard.addView(head);
            boolean first = true;
            for (ExportData.Entry e : day.getValue()) {
                if (shown >= 300) break;
                if (!first) dayCard.addView(divider());
                first = false;
                dayCard.addView(entryRow(e, false));
                shown++;
            }
            listBox.addView(dayCard);
        }
        if (matched > shown) {
            TextView more = text("Mostrando " + shown + " de " + matched
                    + " séries. Use a busca para filtrar.", 13, MUTED, false);
            more.setPadding(dp(4), dp(8), dp(4), 0);
            listBox.addView(more);
        }
    }

    private View entryRow(ExportData.Entry e, boolean showDate) {
        LinearLayout rowView = column();
        rowView.setPadding(0, dp(4), 0, dp(4));

        String title = e.exercise.length() > 0
                ? e.exercise : "Máquina " + e.machine;
        rowView.addView(text(title, 16, TEXT, true));

        StringBuilder detail = new StringBuilder();
        if (showDate) detail.append(ExportData.fmtDateBr(e.date)).append(" · ");
        detail.append(e.time).append(" · Máq. ").append(e.machine)
                .append(" · ").append(ExportData.fmtCsv(e.weight))
                .append(" kg × ").append(e.reps)
                .append(" = ").append(ExportData.fmtCsv(e.volume)).append(" kg");
        rowView.addView(text(detail.toString(), 14, MUTED, false));

        LinearLayout chips = row();
        boolean hasChip = false;
        if (e.muscle.length() > 0) { chips.addView(chip(e.muscle)); hasChip = true; }
        if (e.rpe > 0) {
            chips.addView(chip("RPE " + ExportData.fmtCsv(e.rpe)));
            hasChip = true;
        }
        if (e.technique.length() > 0) {
            chips.addView(chip(e.technique));
            hasChip = true;
        }
        if (e.hrAvg > 0) {
            chips.addView(chip("FC " + e.hrAvg
                    + (e.hrMax > 0 ? "/" + e.hrMax : "") + " bpm"));
            hasChip = true;
        }
        if (e.kcal > 0) {
            chips.addView(chip("≈ " + Math.round(e.kcal) + " kcal"
                    + (e.durationSec > 0
                            ? " · " + Math.max(1, Math.round(e.durationSec / 60.0))
                                    + " min"
                            : "")));
            hasChip = true;
        }
        if (hasChip) rowView.addView(chips);
        return rowView;
    }

    // ---------------- gráficos (tela secundária) ----------------

    private View buildCharts() {
        LinearLayout root = column();
        root.addView(backHeader("Gráficos",
                "Sua evolução a partir dos dados deste celular",
                backToTab(TAB_HISTORY)));

        if (entries.isEmpty()) {
            root.addView(emptyState(ICON_CHART, "Sem dados para graficar",
                    "Sincronize com o relógio e volte aqui: volume por dia, "
                            + "por semana e maior peso por exercício aparecem "
                            + "automaticamente.", null, null));
            return page(root);
        }

        // volume por dia (últimos 14 dias com treino, ordem cronológica)
        List<Stats.DayTotal> days = Stats.dayTotals(entries);
        List<Stats.DayTotal> lastDays = new ArrayList<Stats.DayTotal>();
        for (int i = Math.min(days.size(), 14) - 1; i >= 0; i--) {
            lastDays.add(days.get(i));
        }
        List<String> dayLabels = new ArrayList<String>();
        List<Double> dayValues = new ArrayList<Double>();
        for (Stats.DayTotal d : lastDays) {
            String br = ExportData.fmtDateBr(d.date);
            dayLabels.add(br.length() >= 5 ? br.substring(0, 5) : br);
            dayValues.add(Double.valueOf(d.volume));
        }
        root.addView(chartCard("Volume por dia (kg)",
                new BarChartView(this, dayLabels, dayValues, false, -1)));

        // volume por semana (últimas 8 semanas)
        List<String> weekLabels = new ArrayList<String>();
        List<Double> weekValues = new ArrayList<Double>();
        LocalDate thisWeek = Stats.weekStart(LocalDate.now());
        for (int i = 7; i >= 0; i--) {
            LocalDate start = thisWeek.minusWeeks(i);
            double v = 0;
            for (ExportData.Entry e : Stats.inRange(entries, start,
                    start.plusDays(6))) v += e.volume;
            weekLabels.add(shortDate(start));
            weekValues.add(Double.valueOf(v));
        }
        root.addView(chartCard("Volume por semana (kg)",
                new LineChartView(this, weekLabels, weekValues)));

        // maior peso por exercício (top exercícios por carga)
        Map<String, Double> maxByExercise = new LinkedHashMap<String, Double>();
        for (ExportData.Entry e : entries) {
            String key = e.exercise.length() > 0
                    ? e.exercise : "Máquina " + e.machine;
            Double cur = maxByExercise.get(key);
            if (cur == null || e.weight > cur.doubleValue()) {
                maxByExercise.put(key, Double.valueOf(e.weight));
            }
        }
        List<Map.Entry<String, Double>> sorted =
                new ArrayList<Map.Entry<String, Double>>(maxByExercise.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<String, Double>>() {
            public int compare(Map.Entry<String, Double> a,
                               Map.Entry<String, Double> b) {
                return Double.compare(b.getValue(), a.getValue());
            }
        });
        List<String> exLabels = new ArrayList<String>();
        List<Double> exValues = new ArrayList<Double>();
        for (int i = 0; i < Math.min(sorted.size(), 8); i++) {
            String label = sorted.get(i).getKey();
            exLabels.add(label.length() > 10 ? label.substring(0, 10) : label);
            exValues.add(sorted.get(i).getValue());
        }
        root.addView(chartCard("Maior peso por exercício (kg)",
                new BarChartView(this, exLabels, exValues, true, -1)));

        // recordes em texto
        List<Stats.Record> records = Stats.records(entries);
        if (!records.isEmpty()) {
            LinearLayout recCard = card();
            recCard.addView(sectionTitle("Recordes por máquina"));
            StringBuilder sb = new StringBuilder();
            for (Stats.Record r : records) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("Máq. ").append(r.machine);
                if (r.exercise != null && r.exercise.length() > 0) {
                    sb.append(" · ").append(r.exercise);
                }
                sb.append(": ").append(ExportData.fmtCsv(r.maxWeight))
                        .append(" kg · volume ").append(fmtKg(r.maxVolume));
            }
            recCard.addView(text(sb.toString(), 14, TEXT, false));
            root.addView(recCard);
        }

        return page(root);
    }

    private LinearLayout chartCard(String title, View chart) {
        LinearLayout c = card();
        c.addView(sectionTitle(title));
        chart.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        c.addView(chart);
        return c;
    }


    /** Ícone vetorial desenhado em Canvas (sem emoji, v136). */
    private static class IconView extends View {
        private final int kind;
        private final int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(android.content.Context ctx, int kind, int color) {
            super(ctx);
            this.kind = kind;
            this.color = color;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float u = Math.min(w, h) / 24f;
            paint.setColor(color);
            if (kind == ICON_BARS || kind == ICON_DUMBBELL) {
                paint.setShader(new LinearGradient(0, 0, 0, h,
                        0xFFC6F135, ACCENT2, Shader.TileMode.CLAMP));
            } else if (kind == ICON_FLAME) {
                paint.setShader(new LinearGradient(0, 0, 0, h,
                        0xFFFBBF24, 0xFFEA580C, Shader.TileMode.CLAMP));
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.9f * u);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            Path path = new Path();
            switch (kind) {
                case ICON_HOME:
                    path.moveTo(4 * u, 11 * u);
                    path.lineTo(12 * u, 4 * u);
                    path.lineTo(20 * u, 11 * u);
                    path.moveTo(6 * u, 9.5f * u);
                    path.lineTo(6 * u, 20 * u);
                    path.lineTo(18 * u, 20 * u);
                    path.lineTo(18 * u, 9.5f * u);
                    canvas.drawPath(path, paint);
                    break;
                case ICON_DUMBBELL:
                    canvas.drawLine(7 * u, 12 * u, 17 * u, 12 * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawRoundRect(new RectF(2.5f * u, 8 * u, 5 * u, 16 * u), u, u, paint);
                    canvas.drawRoundRect(new RectF(5.5f * u, 6.5f * u, 7.5f * u, 17.5f * u), u, u, paint);
                    canvas.drawRoundRect(new RectF(16.5f * u, 6.5f * u, 18.5f * u, 17.5f * u), u, u, paint);
                    canvas.drawRoundRect(new RectF(19 * u, 8 * u, 21.5f * u, 16 * u), u, u, paint);
                    break;
                case ICON_GRID:
                    paint.setStyle(Paint.Style.FILL);
                    float[] gx = {4 * u, 13.5f * u};
                    float[] gy = {4 * u, 13.5f * u};
                    for (float x : gx) for (float y : gy) {
                        canvas.drawRoundRect(new RectF(x, y, x + 6.5f * u, y + 6.5f * u),
                                1.6f * u, 1.6f * u, paint);
                    }
                    break;
                case ICON_CLOCK:
                    canvas.drawCircle(12 * u, 12 * u, 8.5f * u, paint);
                    canvas.drawLine(12 * u, 7.5f * u, 12 * u, 12 * u, paint);
                    canvas.drawLine(12 * u, 12 * u, 15.5f * u, 14 * u, paint);
                    break;
                case ICON_GEAR:
                    canvas.drawCircle(12 * u, 12 * u, 3.2f * u, paint);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4;
                        canvas.drawLine(
                                12 * u + (float) Math.cos(a) * 5.6f * u,
                                12 * u + (float) Math.sin(a) * 5.6f * u,
                                12 * u + (float) Math.cos(a) * 8.6f * u,
                                12 * u + (float) Math.sin(a) * 8.6f * u, paint);
                    }
                    break;
                case ICON_SEARCH:
                    canvas.drawCircle(10.5f * u, 10.5f * u, 6.5f * u, paint);
                    canvas.drawLine(15.5f * u, 15.5f * u, 20.5f * u, 20.5f * u, paint);
                    break;
                case ICON_BLUETOOTH:
                    // runa Bluetooth clássica
                    path.moveTo(7 * u, 7 * u);
                    path.lineTo(17 * u, 17 * u);
                    path.lineTo(12 * u, 22 * u);
                    path.lineTo(12 * u, 2 * u);
                    path.lineTo(17 * u, 7 * u);
                    path.lineTo(7 * u, 17 * u);
                    canvas.drawPath(path, paint);
                    break;
                case ICON_BARS:
                    // três barras verticais (estatística de séries)
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawRoundRect(new RectF(3.5f * u, 13 * u, 7.5f * u, 21 * u), 1.6f * u, 1.6f * u, paint);
                    canvas.drawRoundRect(new RectF(10 * u, 8 * u, 14 * u, 21 * u), 1.6f * u, 1.6f * u, paint);
                    canvas.drawRoundRect(new RectF(16.5f * u, 4 * u, 20.5f * u, 21 * u), 1.6f * u, 1.6f * u, paint);
                    break;
                case ICON_FLAME:
                    path.moveTo(12 * u, 3 * u);
                    path.cubicTo(13 * u, 7 * u, 18 * u, 9 * u, 18 * u, 14 * u);
                    path.cubicTo(18 * u, 18 * u, 15.5f * u, 21 * u, 12 * u, 21 * u);
                    path.cubicTo(8.5f * u, 21 * u, 6 * u, 18 * u, 6 * u, 14 * u);
                    path.cubicTo(6 * u, 10.5f * u, 8 * u, 8.5f * u, 9.5f * u, 6.5f * u);
                    path.cubicTo(10 * u, 8.5f * u, 11 * u, 9.5f * u, 12 * u, 10 * u);
                    path.cubicTo(11.5f * u, 7.5f * u, 11.5f * u, 5 * u, 12 * u, 3 * u);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawPath(path, paint);
                    break;
                case ICON_CHART:
                    canvas.drawLine(4 * u, 4 * u, 4 * u, 20 * u, paint);
                    canvas.drawLine(4 * u, 20 * u, 20 * u, 20 * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawRoundRect(new RectF(7 * u, 13 * u, 10 * u, 19 * u), u, u, paint);
                    canvas.drawRoundRect(new RectF(11.5f * u, 9 * u, 14.5f * u, 19 * u), u, u, paint);
                    canvas.drawRoundRect(new RectF(16 * u, 5.5f * u, 19 * u, 19 * u), u, u, paint);
                    break;
                case ICON_TROPHY:
                    path.moveTo(7 * u, 4 * u);
                    path.lineTo(17 * u, 4 * u);
                    path.lineTo(17 * u, 9 * u);
                    path.cubicTo(17 * u, 13 * u, 14.5f * u, 15 * u, 12 * u, 15 * u);
                    path.cubicTo(9.5f * u, 15 * u, 7 * u, 13 * u, 7 * u, 9 * u);
                    path.close();
                    canvas.drawPath(path, paint);
                    canvas.drawLine(12 * u, 15 * u, 12 * u, 18 * u, paint);
                    canvas.drawLine(8 * u, 20.5f * u, 16 * u, 20.5f * u, paint);
                    break;
                case ICON_HEART:
                    path.moveTo(12 * u, 20 * u);
                    path.cubicTo(5 * u, 15 * u, 3.5f * u, 11 * u, 5.5f * u, 7.5f * u);
                    path.cubicTo(7 * u, 5 * u, 10.5f * u, 5 * u, 12 * u, 7.5f * u);
                    path.cubicTo(13.5f * u, 5 * u, 17 * u, 5 * u, 18.5f * u, 7.5f * u);
                    path.cubicTo(20.5f * u, 11 * u, 19 * u, 15 * u, 12 * u, 20 * u);
                    canvas.drawPath(path, paint);
                    break;
                case ICON_PENCIL:
                    // lápis diagonal (editar máquina, v139)
                    path.moveTo(4.5f * u, 19.5f * u);
                    path.lineTo(5.6f * u, 15.2f * u);
                    path.lineTo(16.8f * u, 4 * u);
                    path.lineTo(20 * u, 7.2f * u);
                    path.lineTo(8.8f * u, 18.4f * u);
                    path.close();
                    canvas.drawPath(path, paint);
                    canvas.drawLine(14.6f * u, 6.2f * u, 17.8f * u, 9.4f * u, paint);
                    canvas.drawLine(4.5f * u, 19.5f * u, 8.8f * u, 18.4f * u, paint);
                    break;
                case ICON_CALENDAR:
                    canvas.drawRoundRect(new RectF(4 * u, 5.5f * u,
                            20 * u, 20 * u), 2.4f * u, 2.4f * u, paint);
                    canvas.drawLine(4 * u, 10 * u, 20 * u, 10 * u, paint);
                    canvas.drawLine(8 * u, 3.5f * u, 8 * u, 7.5f * u, paint);
                    canvas.drawLine(16 * u, 3.5f * u, 16 * u, 7.5f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(8.5f * u, 14 * u, 1.1f * u, paint);
                    canvas.drawCircle(12 * u, 14 * u, 1.1f * u, paint);
                    canvas.drawCircle(15.5f * u, 14 * u, 1.1f * u, paint);
                    canvas.drawCircle(8.5f * u, 17.5f * u, 1.1f * u, paint);
                    canvas.drawCircle(12 * u, 17.5f * u, 1.1f * u, paint);
                    break;
                case ICON_SLIDERS:
                    // dois sliders horizontais (filtro da busca, mockup v141)
                    canvas.drawLine(3.5f * u, 8.5f * u, 20.5f * u, 8.5f * u, paint);
                    canvas.drawLine(3.5f * u, 15.5f * u, 20.5f * u, 15.5f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(15.5f * u, 8.5f * u, 2.6f * u, paint);
                    canvas.drawCircle(8.5f * u, 15.5f * u, 2.6f * u, paint);
                    break;
                default:
                    canvas.drawCircle(12 * u, 12 * u, 7 * u, paint);
                    break;
            }
        }
    }

    /**
     * Barras da semana da Home (mockup v138): 7 barras arredondadas
     * seg–dom, hoje em verde vivo, dias com treino em verde apagado,
     * dias vazios como tocos cinza curtos, iniciais embaixo.
     * Sem grade, sem valores, sem "máx.".
     */
    private static class WeekBarsView extends View {
        private final double[] fractions;
        private final boolean[] hasVolume;
        private final int todayIndex;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private static final String[] DAYS = {"S", "T", "Q", "Q", "S", "S", "D"};

        WeekBarsView(android.content.Context ctx, double[] fractions,
                     boolean[] hasVolume, int todayIndex) {
            super(ctx);
            this.fractions = fractions;
            this.hasVolume = hasVolume;
            this.todayIndex = todayIndex;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float padX = 2 * density;
            float labelH = 24 * density;
            float w = getWidth() - padX * 2;
            float h = getHeight() - labelH;
            if (w <= 0 || h <= 0) return;
            float slot = w / 7f;
            float barW = Math.min(slot * 0.52f, 30 * density);
            float radius = 9 * density;
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(0xFF232D3A);
            canvas.drawRoundRect(new RectF(padX, h - 2 * density,
                    padX + w, h), density, density, paint);
            for (int i = 0; i < 7; i++) {
                double f = fractions != null && i < fractions.length
                        ? fractions[i] : HomeLogic.EMPTY_BAR_FRACTION;
                float barH = (float) (h * Math.max(0.05, Math.min(1, f)));
                float cx = padX + slot * i + slot / 2f;
                boolean today = i == todayIndex;
                boolean active = hasVolume != null && i < hasVolume.length
                        && hasVolume[i];
                // hoje sempre verde vivo (mesmo como toco, se ainda
                // não treinou); demais dias com treino em verde
                // apagado e vazios em cinza
                if (today) {
                    paint.setShader(new LinearGradient(0, h - barH, 0, h,
                            0xFFC6F135, ACCENT2, Shader.TileMode.CLAMP));
                } else if (active) {
                    paint.setShader(new LinearGradient(0, h - barH, 0, h,
                            0xFF65A30D, 0xFF365314, Shader.TileMode.CLAMP));
                } else {
                    paint.setShader(null);
                    paint.setColor(0xFF2B3542);
                }
                canvas.drawRoundRect(new RectF(cx - barW / 2f, h - barH,
                        cx + barW / 2f, h), radius, radius, paint);
                paint.setShader(null);
                paint.setColor(today ? ACCENT : MUTED);
                paint.setTextSize(11 * density);
                paint.setFakeBoldText(today);
                canvas.drawText(DAYS[i], cx, h + 17 * density, paint);
            }
            paint.setFakeBoldText(false);
        }
    }

    /** Gráfico de barras desenhado em Canvas, sem dependências. */
    private static class BarChartView extends View {
        private final List<String> labels;
        private final List<Double> values;
        private final boolean line;
        private final int highlightIndex;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BarChartView(android.content.Context ctx, List<String> labels,
                     List<Double> values, boolean line, int highlightIndex) {
            super(ctx);
            this.labels = labels;
            this.values = values;
            this.line = line;
            this.highlightIndex = highlightIndex;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float padL = 18 * density, padR = 18 * density;
            float padT = 22 * density, padB = 30 * density;
            float w = getWidth() - padL - padR;
            float h = getHeight() - padT - padB;
            if (w <= 0 || h <= 0 || values.isEmpty()) return;
            double max = 0;
            for (Double v : values) max = Math.max(max, v.doubleValue());
            if (max <= 0) max = 1;

            paint.setColor(BORDER);
            paint.setStrokeWidth(Math.max(1, density));
            for (int i = 0; i <= 3; i++) {
                float y = padT + h - h * i / 3f;
                canvas.drawLine(padL, y, padL + w, y, paint);
            }
            paint.setColor(MUTED);
            paint.setTextSize(11 * density);
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("máx. " + ExportData.fmtCsv(Math.round(max)) + " kg",
                    padL, 14 * density, paint);

            int n = values.size();
            float slot = w / n;
            paint.setTextAlign(Paint.Align.CENTER);
            float prevX = -1, prevY = -1;
            for (int i = 0; i < n; i++) {
                double v = values.get(i).doubleValue();
                float cx = padL + slot * i + slot / 2f;
                float barH = (float) (h * v / max);
                float top = padT + h - barH;
                if (line) {
                    paint.setColor(ACCENT);
                    paint.setStrokeWidth(2.5f * density);
                    if (prevX >= 0) canvas.drawLine(prevX, prevY, cx, top, paint);
                    canvas.drawCircle(cx, top, 4 * density, paint);
                    prevX = cx;
                    prevY = top;
                } else {
                    boolean highlighted = highlightIndex < 0 || i == highlightIndex;
                    paint.setColor(highlighted ? ACCENT : 0xFF3E5C46);
                    float barW = Math.min(slot * 0.62f, 34 * density);
                    float barTop = v > 0 ? top : padT + h - 4 * density;
                    RectF rect = new RectF(cx - barW / 2f, barTop,
                            cx + barW / 2f, padT + h);
                    canvas.drawRoundRect(rect, 5 * density, 5 * density, paint);
                }
                if (v > 0) {
                    paint.setColor(TEXT);
                    paint.setTextSize(10 * density);
                    canvas.drawText(ExportData.fmtCsv(Math.round(v)),
                            cx, top - 5 * density, paint);
                }
                paint.setColor(i == highlightIndex ? ACCENT : MUTED);
                paint.setTextSize(10 * density);
                String label = i < labels.size() ? labels.get(i) : "";
                canvas.drawText(label, cx, padT + h + 18 * density, paint);
            }
        }
    }


    /**
     * Gráfico do Progresso (v140, mockup): eixo Y com rótulos
     * (0/2k/4k...), grade, linha verde com brilho, pontos e área
     * em degradê; eixo X S1..Sn com passo para não embolar.
     */
    private static class ProgressChartView extends View {
        private final List<String> labels;
        private final List<Double> values;
        private final int labelStep;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ProgressChartView(android.content.Context ctx, List<String> labels,
                          List<Double> values, int labelStep) {
            super(ctx);
            this.labels = labels;
            this.values = values;
            this.labelStep = Math.max(1, labelStep);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float padL = 34 * density, padR = 10 * density;
            float padT = 14 * density, padB = 26 * density;
            float w = getWidth() - padL - padR;
            float h = getHeight() - padT - padB;
            if (w <= 0 || h <= 0 || values.isEmpty()) return;
            double max = 0;
            for (Double v : values) max = Math.max(max, v.doubleValue());
            double axisMax = ProgressLogic.axisMax(max);

            // grade + rótulos do eixo Y (0, 1/4, 1/2, 3/4, teto)
            paint.setTextSize(10.5f * density);
            for (int i = 0; i <= 4; i++) {
                float y = padT + h - h * i / 4f;
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(0xFF1E2938);
                paint.setStrokeWidth(Math.max(1, density * 0.8f));
                canvas.drawLine(padL, y, padL + w, y, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(MUTED);
                paint.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText(ProgressLogic.axisLabel(axisMax * i / 4.0),
                        padL - 6 * density, y + 3.5f * density, paint);
            }

            int n = values.size();
            float[] xs = new float[n];
            float[] ys = new float[n];
            for (int i = 0; i < n; i++) {
                xs[i] = n == 1 ? padL + w / 2f : padL + w * i / (n - 1f);
                ys[i] = padT + h - (float) (h * values.get(i).doubleValue()
                        / axisMax);
            }

            Path area = new Path();
            area.moveTo(xs[0], padT + h);
            for (int i = 0; i < n; i++) area.lineTo(xs[i], ys[i]);
            area.lineTo(xs[n - 1], padT + h);
            area.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, padT, 0, padT + h,
                    0x558BE82E, 0x008BE82E, Shader.TileMode.CLAMP));
            canvas.drawPath(area, paint);
            paint.setShader(null);

            Path linePath = new Path();
            linePath.moveTo(xs[0], ys[0]);
            for (int i = 1; i < n; i++) linePath.lineTo(xs[i], ys[i]);
            // brilho sob a linha
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0x338BE82E);
            paint.setStrokeWidth(7 * density);
            canvas.drawPath(linePath, paint);
            paint.setColor(ACCENT);
            paint.setStrokeWidth(2.6f * density);
            canvas.drawPath(linePath, paint);

            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < n; i++) {
                if (n > 14 && i % labelStep != 0 && i != n - 1) continue;
                paint.setColor(0xFF0B1119);
                canvas.drawCircle(xs[i], ys[i], 4.6f * density, paint);
                paint.setColor(ACCENT);
                canvas.drawCircle(xs[i], ys[i], 3.2f * density, paint);
            }

            paint.setColor(MUTED);
            paint.setTextSize(10.5f * density);
            paint.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < n; i++) {
                if (i % labelStep != 0 && i != n - 1) continue;
                String label = i < labels.size() ? labels.get(i) : "";
                float x = Math.max(padL + 8 * density,
                        Math.min(padL + w - 8 * density, xs[i]));
                canvas.drawText(label, x, padT + h + 18 * density, paint);
            }
        }
    }

    /** Gráfico de linha com área degradê (volume por semana). */
    private static class LineChartView extends View {
        private final List<String> labels;
        private final List<Double> values;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        LineChartView(android.content.Context ctx, List<String> labels,
                      List<Double> values) {
            super(ctx);
            this.labels = labels;
            this.values = values;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float padL = 26 * density, padR = 26 * density;
            float padT = 24 * density, padB = 30 * density;
            float w = getWidth() - padL - padR;
            float h = getHeight() - padT - padB;
            if (w <= 0 || h <= 0 || values.isEmpty()) return;
            double max = 0;
            for (Double v : values) max = Math.max(max, v.doubleValue());
            if (max <= 0) max = 1;

            paint.setColor(BORDER);
            paint.setStrokeWidth(Math.max(1, density));
            paint.setStyle(Paint.Style.STROKE);
            for (int i = 0; i <= 3; i++) {
                float y = padT + h - h * i / 3f;
                canvas.drawLine(padL, y, padL + w, y, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(MUTED);
            paint.setTextSize(11 * density);
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("máx. " + ExportData.fmtCsv(Math.round(max)) + " kg",
                    padL, 14 * density, paint);

            int n = values.size();
            float[] xs = new float[n];
            float[] ys = new float[n];
            for (int i = 0; i < n; i++) {
                xs[i] = n == 1 ? padL + w / 2f : padL + w * i / (n - 1f);
                ys[i] = padT + h - (float) (h * values.get(i).doubleValue() / max);
            }

            // área sob a linha com degradê verde
            Path area = new Path();
            area.moveTo(xs[0], padT + h);
            for (int i = 0; i < n; i++) area.lineTo(xs[i], ys[i]);
            area.lineTo(xs[n - 1], padT + h);
            area.close();
            paint.setShader(new LinearGradient(0, padT, 0, padT + h,
                    0x668BE82E, 0x008BE82E, Shader.TileMode.CLAMP));
            canvas.drawPath(area, paint);
            paint.setShader(null);

            Path linePath = new Path();
            linePath.moveTo(xs[0], ys[0]);
            for (int i = 1; i < n; i++) linePath.lineTo(xs[i], ys[i]);
            paint.setColor(ACCENT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * density);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawPath(linePath, paint);
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < n; i++) {
                paint.setColor(BG);
                canvas.drawCircle(xs[i], ys[i], 5 * density, paint);
                paint.setColor(ACCENT);
                canvas.drawCircle(xs[i], ys[i], 3.5f * density, paint);
            }

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(10 * density);
            for (int i = 0; i < n; i++) {
                double v = values.get(i).doubleValue();
                if (v > 0 && (n <= 8 || i % 2 == 0 || i == n - 1)) {
                    paint.setColor(TEXT);
                    canvas.drawText(ExportData.fmtCsv(Math.round(v)),
                            xs[i], ys[i] - 9 * density, paint);
                }
                paint.setColor(MUTED);
                String label = i < labels.size() ? labels.get(i) : "";
                canvas.drawText(label, xs[i], padT + h + 18 * density, paint);
            }
        }
    }

    // ---------------- tela: Ajustes (secundária) ----------------

    /** Último backup completo recebido do relógio (corpo/cardio/fichas). */
    private Features.BackupFull storedFull() {
        String text = prefs.getString("backup_full", "");
        if (text.length() > 0) {
            try {
                Features.BackupFull full = Features.parseBackupFull(text);
                if (full != null) return full;
            } catch (Exception ignored) { }
        }
        return new Features.BackupFull();
    }

    /** Backup completo p/ compartilhar/enviar, incluindo o cadastro. */
    private String fullBackupText() {
        Features.BackupFull full = storedFull();
        return Features.backupFull(entries, full.body, full.cardio,
                full.plans, registryText());
    }

    private View buildSettings() {
        LinearLayout root = column();
        root.addView(backHeader("Ajustes", "Arquivos, cadastro e sobre o app",
                backToTab(currentTab)));

        if (statusMessage.length() > 0) {
            LinearLayout statusCard = card();
            statusCard.addView(text(statusMessage, 14,
                    statusError ? DANGER : ACCENT, false));
            root.addView(statusCard);
        }

        // sincronização (detalhes fora do cartão principal do Início)
        LinearLayout syncDetails = card();
        syncDetails.addView(sectionTitle("Relógio"));
        String lastSync = prefs.getString("ultima_sincronizacao", "");
        String watchName = prefs.getString("relogio_nome", "");
        String extras = prefs.getString("ultimos_extras", "");
        StringBuilder syncInfo = new StringBuilder();
        if (watchName.length() > 0) syncInfo.append(watchName).append("\n");
        syncInfo.append(lastSync.length() == 0
                ? "Ainda não sincronizado."
                : "Última sincronização: " + lastSync);
        if (extras.length() > 0) syncInfo.append("\n").append(extras);
        syncDetails.addView(text(syncInfo.toString(), 13, MUTED, false));
        root.addView(syncDetails);

        // cadastro
        LinearLayout registryCard = card();
        registryCard.addView(sectionTitle("Cadastro"));
        registryCard.addView(text(registry.machines.size()
                + (registry.machines.size() == 1 ? " máquina" : " máquinas")
                + " · " + registry.groups.size()
                + (registry.groups.size() == 1 ? " grupo" : " grupos")
                + ". O cadastro vai junto na sincronização Bluetooth "
                + "e no backup.", 14, MUTED, false));
        Button btnMachines = button("Ver máquinas", false);
        btnMachines.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(TAB_MACHINES); }
        });
        registryCard.addView(btnMachines);
        Button btnGroups = button("Ver grupos", false);
        btnGroups.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(TAB_GROUPS); }
        });
        registryCard.addView(btnGroups);
        root.addView(registryCard);

        // arquivos
        LinearLayout files = card();
        files.addView(sectionTitle("Arquivos"));
        Button btnImport = button("Importar CSV ou backup", false);
        btnImport.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickImportFile(); }
        });
        files.addView(btnImport);
        Button btnShareCsv = button("Compartilhar CSV", false);
        btnShareCsv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                shareText("treino.csv", ExportData.toCsv(entries), "text/csv",
                        false);
            }
        });
        files.addView(btnShareCsv);
        Button btnShareBackup = button("Compartilhar backup", false);
        btnShareBackup.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                shareText("treino-backup.txt", fullBackupText(), "text/plain",
                        true);
            }
        });
        files.addView(btnShareBackup);
        files.addView(text("O backup inclui séries, corpo, cardio, fichas "
                + "e o cadastro de máquinas/grupos (fotos não vão no backup). "
                + "Os dados ficam salvos neste celular: compartilhe um backup "
                + "de vez em quando, pois desinstalar o app apaga esta cópia.",
                12, MUTED, false));
        root.addView(files);

        // avançado v31-v120
        LinearLayout advanced = card();
        advanced.addView(sectionTitle("Treino avançado"));
        String[] advLabels = {"Personal local (perguntas)", "Conquistas e desafios",
                "Relatórios avançados", "Compartilhar imagem do treino",
                "Backups automáticos", "PIN do app",
                "Idioma: " + prefs.getString("lang", "pt"),
                "Apagar dados deste celular"};
        for (int i = 0; i < advLabels.length; i++) {
            final int idx = i;
            Button b = button(advLabels[i], false);
            if (idx == advLabels.length - 1) b.setTextColor(DANGER);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (idx == 0) showTrainer();
                    else if (idx == 1) {
                        showPhoneReport("Conquistas e desafios",
                                phoneAchievements(), backToSettings());
                    } else if (idx == 2) {
                        showPhoneReport("Relatórios avançados", phoneReports(),
                                backToSettings());
                    } else if (idx == 3) shareWorkoutImage();
                    else if (idx == 4) showBackupHistory();
                    else if (idx == 5) showPinSetup();
                    else if (idx == 6) {
                        String cur = prefs.getString("lang", "pt");
                        String next = "pt".equals(cur) ? "en"
                                : "en".equals(cur) ? "es" : "pt";
                        prefs.edit().putString("lang", next).apply();
                        setStatus("Idioma: " + next + " — "
                                + Advanced.label("sync", next) + " / "
                                + Advanced.label("start_set", next), false);
                        refresh();
                    } else {
                        confirmDeleteLocalData();
                    }
                }
            });
            advanced.addView(b);
        }
        root.addView(advanced);

        // sobre
        LinearLayout about = card();
        about.addView(sectionTitle("Sobre"));
        about.addView(text("Treino " + appVersionName() + "\n"
                + "Companheiro do Galaxy Watch 7.\n\n"
                + "Sincronização apenas por Bluetooth. O relógio "
                + "responde com a tela Sincronizar "
                + "aberta. Nada é apagado na mescla, nem aqui nem no relógio.",
                14, MUTED, false));
        root.addView(about);

        return page(root);
    }

    private Runnable backToSettings() {
        return new Runnable() {
            public void run() { openSettings(); }
        };
    }

    private void confirmDeleteLocalData() {
        new AlertDialog.Builder(this)
                .setTitle("Apagar dados deste celular?")
                .setMessage("As séries salvas neste celular serão apagadas. "
                        + "O cadastro de máquinas/grupos é mantido e o "
                        + "relógio não é alterado.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Apagar",
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                entries = new ArrayList<ExportData.Entry>();
                                persist();
                                setStatus("Dados apagados deste celular. "
                                        + "O relógio não foi alterado.", false);
                                refresh();
                            }
                        })
                .show();
    }

    // ---------------- telas avançadas do celular ----------------

    private void showPhoneReport(final String title, final String body,
                                 final Runnable back) {
        showSecondary(new ViewFactory() {
            public View create() {
                LinearLayout root = column();
                root.addView(backHeader(title, "", back));
                LinearLayout c = card();
                c.addView(text(body == null || body.length() == 0
                        ? "Sem dados ainda." : body, 15, TEXT, false));
                root.addView(c);
                Button share = button("Compartilhar texto", false);
                share.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        shareText("treino.txt", title + "\n\n" + body,
                                "text/plain", true);
                    }
                });
                root.addView(share);
                return page(root);
            }
        }, false, back);
    }

    private String phoneAchievements() {
        StringBuilder sb = new StringBuilder("Conquistas\n");
        for (Advanced.Achievement a : Advanced.achievements(
                entries, LocalDate.now())) {
            sb.append(a.unlocked ? "[x] " : "[ ] ").append(a.title).append(" — ")
                    .append(a.description).append("\n");
        }
        sb.append("\nDesafios da semana\n");
        for (Advanced.Challenge c : Advanced.weeklyChallenges(
                entries, LocalDate.now())) {
            sb.append(c.done ? "[x] " : "[ ] ").append(c.title).append(": ")
                    .append(c.percent).append("%\n");
        }
        return sb.toString();
    }

    private String phoneReports() {
        StringBuilder sb = new StringBuilder();
        sb.append(Advanced.evolutionReport(entries, null,
                LocalDate.now())).append("\n\n");
        sb.append(Advanced.compareMonths(entries, java.time.YearMonth.now(),
                java.time.YearMonth.now().minusMonths(1)).text).append("\n\n");
        sb.append(Advanced.yearlyRetrospective(entries,
                LocalDate.now().getYear())).append("\n\n");
        sb.append("Fantasma: ").append(Advanced.ghostMode(entries,
                LocalDate.now()).text).append("\n\n");
        sb.append("Integridade: ").append(Advanced.integrityCheck(entries).ok()
                ? "OK" : Advanced.integrityCheck(entries).issues.toString());
        return sb.toString();
    }

    private void showTrainer() {
        showSecondary(new ViewFactory() {
            public View create() {
                LinearLayout root = column();
                root.addView(backHeader("Personal local",
                        "Responde com regras sobre o seu histórico, sem nuvem",
                        backToSettings()));
                root.addView(text("Ex.: \"qual meu recorde?\", "
                        + "\"estou em platô?\", \"quanto descansar?\", "
                        + "\"como foi a semana?\"", 14, MUTED, false));
                final EditText q = input("Sua pergunta", true);
                root.addView(q);
                final TextView answer = text("", 15, TEXT, false);
                Button ask = button("Perguntar", true);
                ask.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        answer.setText(Advanced.trainerAnswer(entries,
                                q.getText().toString(), LocalDate.now()));
                    }
                });
                root.addView(ask);
                LinearLayout c = card();
                c.addView(answer);
                root.addView(c);
                return page(root);
            }
        }, true, backToSettings());
    }

    private void shareWorkoutImage() {
        try {
            Stats.WeekSummary week = Stats.weekSummary(entries, LocalDate.now());
            String[] lines = new String[]{
                    "Séries na semana: " + week.totalSets,
                    "Volume da semana: " + fmtKg(week.totalVolume),
                    "Sequência: " + Features.streakDays(entries,
                            LocalDate.now()) + " dia(s)",
                    "Total: " + entries.size() + " séries"};
            Bitmap bmp = ShareImage.render("Meu treino", lines);
            Uri uri = ShareImage.saveToGallery(this, bmp, "treino.png");
            startActivity(ShareImage.shareIntent(this, uri,
                    "Meu treino no Treino"));
        } catch (Exception e) {
            setStatus("Não consegui gerar a imagem: " + e.getMessage(), true);
            refresh();
        }
    }

    private void showBackupHistory() {
        final String hist = prefs.getString("backup_history", "");
        if (hist.length() == 0) {
            showPhoneReport("Backups automáticos",
                    "Nenhum backup automático ainda. Eles são criados "
                            + "após cada sincronização Bluetooth.",
                    backToSettings());
            return;
        }
        showSecondary(new ViewFactory() {
            public View create() {
                LinearLayout root = column();
                root.addView(backHeader("Backups automáticos",
                        "Criados após cada sincronização", backToSettings()));
                for (final String line : hist.split("\n")) {
                    int tabIdx = line.indexOf('\t');
                    if (tabIdx < 0) continue;
                    final String stamp = line.substring(0, tabIdx);
                    final String backup = line.substring(tabIdx + 1)
                            .replace('\u0001', '\n');
                    Button b = button("Restaurar backup de " + stamp, false);
                    b.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            Features.BackupFull full =
                                    Features.parseBackupFull(backup);
                            List<ExportData.Entry> restored = full != null
                                    ? full.entries
                                    : ExportData.parseBackup(backup);
                            entries = ExportData.merge(entries, restored).merged;
                            persist();
                            if (full != null) {
                                mergeRegistryText(full.registryText);
                            }
                            setStatus("Backup de " + stamp + " mesclado ✓ Total: "
                                    + entries.size() + " séries.", false);
                            showTab(TAB_HOME);
                        }
                    });
                    root.addView(b);
                }
                return page(root);
            }
        }, false, backToSettings());
    }

    private void showPinSetup() {
        showSecondary(new ViewFactory() {
            public View create() {
                LinearLayout root = column();
                root.addView(backHeader("PIN do app", "", backToSettings()));
                boolean has = prefs.getString("pin_record", "").length() > 0;
                root.addView(text(has
                        ? "PIN ativo. Digite um novo PIN para trocar, "
                                + "ou apague para remover."
                        : "Proteja a abertura do app com PIN de 4 a 8 dígitos. "
                                + "Proteção contra acesso casual, "
                                + "não contra perícia.",
                        14, MUTED, false));
                final EditText pin = input("PIN (4 a 8 dígitos)", true);
                pin.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
                root.addView(pin);
                Button save = button("Salvar PIN", true);
                save.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        String value = pin.getText().toString();
                        if (!PinLock.isValidPinFormat(value)) {
                            Toast.makeText(PhoneActivity.this,
                                    "PIN inválido: use 4 a 8 dígitos.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        prefs.edit().putString("pin_record",
                                PinLock.createRecord(value)).apply();
                        Toast.makeText(PhoneActivity.this, "PIN salvo ✓",
                                Toast.LENGTH_SHORT).show();
                        openSettings();
                    }
                });
                root.addView(save);
                if (has) {
                    Button remove = button("Remover PIN", false);
                    remove.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            prefs.edit().remove("pin_record").apply();
                            Toast.makeText(PhoneActivity.this, "PIN removido.",
                                    Toast.LENGTH_SHORT).show();
                            openSettings();
                        }
                    });
                    root.addView(remove);
                }
                return page(root);
            }
        }, true, backToSettings());
    }

    // ---------------- sincronização com o relógio ----------------

    // ---------------- Bluetooth sync (v21-30) ----------------
    private boolean btPermissionOk() {
        if (android.os.Build.VERSION.SDK_INT < 31) return true;
        return checkSelfPermission("android.permission.BLUETOOTH_CONNECT")
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void startBtSync(final boolean quiet, final boolean pushBack) {
        if (syncing) return;
        if (!btPermissionOk()) {
            requestPermissions(new String[]{
                    "android.permission.BLUETOOTH_CONNECT"}, 78);
            setStatus("Permita o Bluetooth para sincronizar.", true);
            refresh();
            return;
        }
        syncing = true;
        statusError = false;
        statusMessage = "Procurando relógio por Bluetooth…";
        refresh();
        final List<ExportData.Entry> snapshot =
                new ArrayList<ExportData.Entry>(entries);
        final Registry.Data registrySnapshot = registrySnapshot();
        new Thread(new Runnable() {
            public void run() {
                try {
                    final String result = btSyncOnce(snapshot, registrySnapshot, pushBack, quiet);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            syncing = false;
                            statusError = false;
                            statusMessage = result;
                            refresh();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            syncing = false;
                            if (quiet) {
                                statusError = false;
                                statusMessage = "Relógio não encontrado por "
                                        + "Bluetooth agora. Abra Sincronizar "
                                        + "no relógio e toque em Sincronizar.";
                                refresh();
                            } else {
                                statusError = true;
                                statusMessage = "Bluetooth: " + btErrorText(e)
                                        + " Confira nesta ordem: 1) no "
                                        + "relógio, abra Sincronizar e "
                                        + "espere \"Bluetooth "
                                        + "pronto\"; 2) Bluetooth ligado "
                                        + "nos dois; 3) toque em "
                                        + "Sincronizar por Bluetooth aqui.";
                                refresh();
                            }
                        }
                    });
                }
            }
        }).start();
    }

    /** Erro de sincronização Bluetooth com a etapa em que falhou. */
    private static class BtSyncException extends Exception {
        final String etapa;
        final String aparelho;
        BtSyncException(String etapa, String aparelho, String detalhe) {
            super(detalhe);
            this.etapa = etapa;
            this.aparelho = aparelho == null ? "" : aparelho;
        }
    }

    private String btErrorText(Exception e) {
        if (e instanceof BtSyncException) {
            BtSyncException b = (BtSyncException) e;
            String onde = b.aparelho.length() > 0
                    ? " (" + b.aparelho + ")" : "";
            return "falhou na etapa \"" + b.etapa + "\"" + onde + ". "
                    + "Detalhe técnico: " + b.getMessage();
        }
        String m = e.getMessage();
        if (m == null || m.length() == 0) m = e.getClass().getSimpleName();
        if ("BT_SEM_PAREADO".equals(m)) {
            return "nenhum relógio pareado encontrado neste celular.";
        }
        if ("BT_DESLIGADO".equals(m)) return "Bluetooth desligado neste celular.";
        return m;
    }

    /**
     * Aparelhos pareados que podem ser o relógio, do mais provável ao
     * menos provável (v121). Antes pegava o primeiro nome com "galaxy"
     * (podia ser um Galaxy Buds!) e desistia na primeira falha. Agora:
     * endereço salvo primeiro, depois pontuação por nome, fones/caixas
     * fora; se nada parecer relógio, tenta os pareados mesmo assim.
     */
    private List<android.bluetooth.BluetoothDevice> bondedWatchCandidates() {
        List<android.bluetooth.BluetoothDevice> out =
                new ArrayList<android.bluetooth.BluetoothDevice>();
        android.bluetooth.BluetoothAdapter adapter =
                android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) return out;
        java.util.Set<android.bluetooth.BluetoothDevice> bonded;
        try {
            bonded = adapter.getBondedDevices();
        } catch (SecurityException e) {
            return out;
        }
        if (bonded == null || bonded.isEmpty()) return out;
        final String saved = prefs.getString("bt_watch_address", "");
        List<android.bluetooth.BluetoothDevice> scored =
                new ArrayList<android.bluetooth.BluetoothDevice>();
        List<android.bluetooth.BluetoothDevice> rest =
                new ArrayList<android.bluetooth.BluetoothDevice>();
        for (android.bluetooth.BluetoothDevice d : bonded) {
            try {
                if (saved.length() > 0 && saved.equals(d.getAddress())) {
                    out.add(d);
                    continue;
                }
                int score = BtProtocol.watchCandidateScore(d.getName());
                if (score > 0) scored.add(d);
                else if (score == 0) rest.add(d);
                // score < 0: fone/caixa/TV, nem tenta
            } catch (SecurityException ignored) { }
        }
        Collections.sort(scored,
                new Comparator<android.bluetooth.BluetoothDevice>() {
                    public int compare(android.bluetooth.BluetoothDevice a,
                                       android.bluetooth.BluetoothDevice b) {
                        int sa = 0, sb = 0;
                        try { sa = BtProtocol.watchCandidateScore(a.getName()); }
                        catch (SecurityException ignored) { }
                        try { sb = BtProtocol.watchCandidateScore(b.getName()); }
                        catch (SecurityException ignored) { }
                        return sb - sa;
                    }
                });
        out.addAll(scored);
        if (out.isEmpty()) out.addAll(rest);
        return out;
    }

    private void btProgress(final String msg) {
        runOnUiThread(new Runnable() {
            public void run() {
                statusError = false;
                statusMessage = msg;
                refresh();
            }
        });
    }

    /**
     * Tenta sincronizar: para cada aparelho candidato, canal seguro e
     * depois canal de reserva (inseguro, UUID próprio — v121). Falha
     * antes de receber os dados passa para a próxima tentativa; o erro
     * final nomeia a etapa (conectar/identificar/receber/enviar).
     */
    private String btSyncOnce(List<ExportData.Entry> snapshot,
                              Registry.Data registrySnapshot,
                              boolean pushBack, boolean quiet)
            throws Exception {
        android.bluetooth.BluetoothAdapter adapter =
                android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            throw new Exception("BT_DESLIGADO");
        }
        List<android.bluetooth.BluetoothDevice> candidates =
                bondedWatchCandidates();
        if (candidates.isEmpty()) throw new Exception("BT_SEM_PAREADO");
        // Tentativa automática silenciosa: só o candidato mais provável,
        // para não ficar minutos tentando aparelhos errados ao abrir.
        if (quiet && candidates.size() > 1) {
            candidates = candidates.subList(0, 1);
        }
        BtSyncException lastError = null;
        for (android.bluetooth.BluetoothDevice device : candidates) {
            String name = "relógio";
            try {
                if (device.getName() != null) name = device.getName();
            } catch (SecurityException ignored) { }
            for (int mode = 0; mode < 2; mode++) {
                boolean secure = mode == 0;
                try {
                    return btSyncAttempt(adapter, device, name, secure,
                            snapshot, registrySnapshot, pushBack);
                } catch (BtSyncException e) {
                    lastError = e;
                    // Se já recebemos/mesclamos dados, não repete em
                    // outro canal/aparelho (evita bagunça); só tenta de
                    // novo quando falhou conectando/identificando.
                    if (!"conectar".equals(e.etapa)
                            && !"identificar o relógio".equals(e.etapa)) {
                        throw e;
                    }
                }
            }
        }
        throw lastError != null ? lastError
                : new BtSyncException("conectar", "",
                        "nenhuma tentativa funcionou");
    }

    private String btSyncAttempt(android.bluetooth.BluetoothAdapter adapter,
            final android.bluetooth.BluetoothDevice device,
            final String deviceName, boolean secure,
            List<ExportData.Entry> snapshot,
            Registry.Data registrySnapshot, boolean pushBack)
            throws BtSyncException {
        String etapa = "conectar";
        try { adapter.cancelDiscovery(); } catch (Exception ignored) { }
        btProgress("Conectando no relógio (" + deviceName + ", canal "
                + (secure ? "seguro" : "de reserva") + ")…");
        final android.bluetooth.BluetoothSocket socket;
        try {
            socket = secure
                    ? device.createRfcommSocketToServiceRecord(
                            java.util.UUID.fromString(BtProtocol.SERVICE_UUID))
                    : device.createInsecureRfcommSocketToServiceRecord(
                            java.util.UUID.fromString(
                                    BtProtocol.SERVICE_UUID_INSECURE));
        } catch (Exception e) {
            throw new BtSyncException(etapa, deviceName, detail(e));
        }
        // BluetoothSocket não tem timeout próprio: um vigia fecha o
        // socket se a etapa atual passar do prazo, destravando o
        // connect()/read() bloqueado com erro tratável.
        final long[] deadline = new long[]{
                System.currentTimeMillis() + 15000};
        final boolean[] done = new boolean[]{false};
        Thread watchdog = new Thread(new Runnable() {
            public void run() {
                while (!done[0]) {
                    try { Thread.sleep(500); }
                    catch (InterruptedException e) { return; }
                    if (!done[0]
                            && System.currentTimeMillis() > deadline[0]) {
                        try { socket.close(); } catch (Exception ignored) { }
                        return;
                    }
                }
            }
        }, "treino-bt-vigia");
        watchdog.setDaemon(true);
        watchdog.start();
        try {
            socket.connect();
            deadline[0] = System.currentTimeMillis() + 15000;
            etapa = "identificar o relógio";
            btProgress("Conectado. Identificando o relógio…");
            BtProtocol.FrameReader reader =
                    new BtProtocol.FrameReader(socket.getInputStream());
            OutputStream out = socket.getOutputStream();
            int seq = 1;
            BtProtocol.writeFrame(out, BtProtocol.HELLO, seq++,
                    BtProtocol.buildHelloPayload(appVersionName(), "phone",
                            android.os.Build.MODEL, snapshot.size(), ""));
            String watchName = "";
            BtProtocol.Frame f;
            boolean identified = false;
            while (!identified && (f = reader.readFrame()) != null) {
                deadline[0] = System.currentTimeMillis() + 15000;
                if (f.type == BtProtocol.HELLO_ACK) {
                    BtProtocol.Hello hello = BtProtocol.parseHello(f.payload);
                    if (!hello.isProtocolCompatible()) {
                        throw new BtSyncException(etapa, deviceName,
                                "protocolo incompatível (atualize os dois apps)");
                    }
                    watchName = hello.deviceName;
                    identified = true;
                } else if (f.type == BtProtocol.PING) {
                    BtProtocol.writeTextFrame(out, BtProtocol.PONG, seq++,
                            "ok");
                } else if (f.type == BtProtocol.ERROR) {
                    throw new BtSyncException(etapa, deviceName,
                            f.payloadText());
                }
            }
            if (!identified) {
                throw new BtSyncException(etapa, deviceName,
                        "o relógio fechou a conexão sem se identificar "
                                + "(tela Sincronizar aberta no relógio?)");
            }
            etapa = "receber os dados do relógio";
            btProgress("Relógio identificado ✓ Recebendo dados…");
            BtProtocol.writeTextFrame(out, BtProtocol.REQUEST_DATA, seq++,
                    "backup");
            deadline[0] = System.currentTimeMillis() + 60000;
            BtProtocol.Reassembler reassembler = new BtProtocol.Reassembler();
            String text = null;
            int nackRounds = 0;
            while (text == null && (f = reader.readFrame()) != null) {
                deadline[0] = System.currentTimeMillis() + 60000;
                if (f.type == BtProtocol.DATA_CHUNK) {
                    reassembler.accept(f.payload);
                } else if (f.type == BtProtocol.DATA_END) {
                    if (!reassembler.isComplete()) {
                        if (++nackRounds > 5) {
                            throw new BtSyncException(etapa, deviceName,
                                    "faltaram pedaços dos dados após "
                                            + "várias tentativas");
                        }
                        BtProtocol.writeTextFrame(out, BtProtocol.NACK,
                                seq++, BtProtocol.buildMissingList(
                                        reassembler.missingIndexes()));
                        continue;
                    }
                    text = new String(reassembler.assemble(), "UTF-8");
                } else if (f.type == BtProtocol.PING) {
                    BtProtocol.writeTextFrame(out, BtProtocol.PONG, seq++,
                            "ok");
                } else if (f.type == BtProtocol.ERROR) {
                    throw new BtSyncException(etapa, deviceName,
                            f.payloadText());
                }
            }
            if (text == null) {
                throw new BtSyncException(etapa, deviceName,
                        "conexão encerrada antes de receber os dados");
            }
            Features.BackupFull full = Features.parseBackupFull(text);
            if (full == null || full.entries == null) {
                throw new BtSyncException(etapa, deviceName,
                        "dados recebidos do relógio inválidos");
            }
            ExportData.MergeResult merge =
                    ExportData.merge(snapshot, full.entries);
            final List<ExportData.Entry> merged = merge.merged;
            // Cadastro: união dos dois lados, mas em conflito (mesmo
            // número) o cadastro do celular vence — é aqui que ele é
            // editado (formulário/foto); o relógio só adiciona o que
            // o celular ainda não tem. Por isso merge(relógio, celular):
            // no Registry.merge o segundo argumento (incoming) vence.
            Registry.Data mergedRegistry = registrySnapshot;
            if (full.registryText != null
                    && full.registryText.trim().length() > 0) {
                try {
                    Registry.Data incomingRegistry =
                            Registry.parse(full.registryText);
                    if (incomingRegistry != null) {
                        Registry.Data m = Registry.merge(
                                incomingRegistry, registrySnapshot);
                        if (m != null) mergedRegistry = m;
                    }
                } catch (Exception ignored) { }
            }
            final Registry.Data finalRegistry = mergedRegistry;
            final String mergedRegistryText = finalRegistry == null ? ""
                    : Registry.serialize(finalRegistry);
            final String extras = "Recebido: " + full.body.size()
                    + " medições, " + full.cardio.size()
                    + " cardio, " + full.plans.size() + " fichas.";
            final String wname = watchName;
            final String address = device.getAddress();
            final int added = merge.added;
            final int dup = merge.duplicates;
            final String fullText = text;
            runOnUiThread(new Runnable() {
                public void run() {
                    entries = merged;
                    persist();
                    if (finalRegistry != null) {
                        registry = finalRegistry;
                        normalizeRegistry();
                        persistRegistry();
                    }
                    autoBackupAfterSync();
                    String now = new SimpleDateFormat(
                            "dd/MM/yyyy 'às' HH:mm", Locale.US)
                            .format(new Date());
                    prefs.edit()
                            .putString("ultima_sincronizacao", now)
                            .putString("ultimos_extras", extras)
                            .putString("backup_full", fullText)
                            .putString("bt_watch_address", address)
                            .putString("relogio_nome",
                                    wname.length() > 0 ? wname
                                            : "Galaxy Watch")
                            .apply();
                    TreinoWidgetProvider.updateAll(PhoneActivity.this);
                }
            });
            BtProtocol.writeTextFrame(out, BtProtocol.ACK, seq++, "ok");
            String resultMsg = "Sincronizado por Bluetooth ✓ " + added
                    + " série(s) nova(s), " + dup
                    + " já existiam. Total: " + merged.size() + ".";
            if (pushBack) {
                etapa = "enviar os dados de volta ao relógio";
                btProgress("Dados recebidos ✓ Enviando de volta ao relógio…");
                deadline[0] = System.currentTimeMillis() + 60000;
                byte[] data = Features.backupFull(merged, full.body,
                        full.cardio, full.plans,
                        mergedRegistryText == null ? ""
                                : mergedRegistryText).getBytes("UTF-8");
                int transferId = (int) (System.currentTimeMillis()
                        & 0x7fffffff);
                BtProtocol.writeTextFrame(out, BtProtocol.PUSH_DATA, seq++,
                        "backup");
                for (byte[] chunk : BtProtocol.splitChunks(transferId, data)) {
                    BtProtocol.writeFrame(out, BtProtocol.DATA_CHUNK, seq++,
                            chunk);
                }
                BtProtocol.writeFrame(out, BtProtocol.DATA_END, seq++,
                        BtProtocol.buildDataEnd(transferId, data));
                // Espera RESULT (ou NACK pedindo pedaços) com limite.
                int pushNackRounds = 0;
                boolean answered = false;
                while (!answered && (f = reader.readFrame()) != null) {
                    deadline[0] = System.currentTimeMillis() + 60000;
                    if (f.type == BtProtocol.RESULT) {
                        resultMsg += " Relógio: " + f.payloadText();
                        answered = true;
                    } else if (f.type == BtProtocol.NACK) {
                        if (++pushNackRounds > 5) break;
                        for (Integer idx : BtProtocol.parseMissingList(
                                f.payloadText())) {
                            BtProtocol.writeFrame(out, BtProtocol.DATA_CHUNK,
                                    seq++, BtProtocol.chunkPayload(
                                            transferId, data, idx.intValue()));
                        }
                        BtProtocol.writeFrame(out, BtProtocol.DATA_END, seq++,
                                BtProtocol.buildDataEnd(transferId, data));
                    } else if (f.type == BtProtocol.PING) {
                        BtProtocol.writeTextFrame(out, BtProtocol.PONG,
                                seq++, "ok");
                    } else if (f.type == BtProtocol.ERROR) {
                        throw new BtSyncException(etapa, deviceName,
                                f.payloadText());
                    }
                }
                if (!answered) {
                    resultMsg += " (o relógio não confirmou o envio de volta)";
                }
            }
            try {
                BtProtocol.writeTextFrame(out, BtProtocol.BYE, seq++, "");
            } catch (Exception ignored) { }
            return resultMsg;
        } catch (BtSyncException e) {
            throw e;
        } catch (Exception e) {
            throw new BtSyncException(etapa, deviceName, detail(e));
        } finally {
            done[0] = true;
            try { socket.close(); } catch (Exception ignored) { }
        }
    }

    private String detail(Exception e) {
        String m = e.getMessage();
        return (m == null || m.length() == 0)
                ? e.getClass().getSimpleName() : m;
    }

    private String appVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "10.8";
        }
    }

    private void autoBackupAfterSync() {
        try {
            String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm",
                    Locale.US).format(new Date());
            String hist = prefs.getString("backup_history", "");
            String entry = stamp + "\t" + fullBackupText()
                    .replace('\n', '\u0001');
            String[] lines = hist.length() == 0 ? new String[0] : hist.split("\n");
            StringBuilder sb = new StringBuilder(entry);
            int kept = 0;
            for (String line : lines) {
                if (kept >= 9) break;
                sb.append('\n').append(line);
                kept++;
            }
            prefs.edit().putString("backup_history", sb.toString()).apply();
        } catch (Exception ignored) { }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 78 && btPermissionOk()) {
            startBtSync(false, true);
        }
    }

    private void maybeAutoSync() {
        long lastAttempt = prefs.getLong("ultima_tentativa_auto", 0);
        long now = System.currentTimeMillis();
        if (now - lastAttempt < AUTO_SYNC_COOLDOWN_MS) return;
        prefs.edit().putLong("ultima_tentativa_auto", now).apply();
        startBtSync(true, true);
    }

    // ---------------- importar arquivo ----------------

    private void pickImportFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/*");
        try {
            startActivityForResult(intent, REQ_IMPORT);
        } catch (Exception e) {
            setStatus("Não encontrei um app de arquivos para abrir o "
                    + "documento neste celular.", true);
            refresh();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode == REQ_PHOTO) {
            handlePickedPhoto(data.getData());
            return;
        }
        if (requestCode != REQ_IMPORT) return;
        final Uri uri = data.getData();
        final List<ExportData.Entry> snapshot =
                new ArrayList<ExportData.Entry>(entries);
        setStatus("Lendo o arquivo…", false);
        refresh();
        new Thread(new Runnable() {
            public void run() {
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in == null) throw new Exception("sem leitura");
                    String content = readAll(in, 10 * 1024 * 1024);
                    String trimmed = content.trim();
                    if (trimmed.startsWith("\uFEFF")) trimmed = trimmed.substring(1);
                    content = trimmed;

                    // seed JSON de máquinas/grupos (mesmo formato dos assets)
                    if (trimmed.startsWith("{")) {
                        final Registry.Data seed = Registry.parseSeedJson(content);
                        if (seed == null || (seed.machines.isEmpty()
                                && seed.groups.isEmpty())) {
                            postImportError();
                            return;
                        }
                        final String seedText = Registry.serialize(seed);
                        runOnUiThread(new Runnable() {
                            public void run() {
                                mergeRegistryText(seedText);
                                setStatus("Cadastro importado ✓ "
                                        + registry.machines.size()
                                        + " máquinas, " + registry.groups.size()
                                        + " grupos neste celular.", false);
                                refresh();
                            }
                        });
                        return;
                    }

                    List<ExportData.Entry> incoming;
                    String incomingRegistry = "";
                    if (trimmed.startsWith(ExportData.BACKUP_HEADER)
                            || trimmed.startsWith(ExportData.BACKUP_HEADER_V1)) {
                        Features.BackupFull full =
                                Features.parseBackupFull(content);
                        incoming = full == null ? null : full.entries;
                        if (full != null && full.registryText != null) {
                            incomingRegistry = full.registryText;
                        }
                    } else {
                        incoming = PhoneImport.parseCsv(content);
                    }
                    if (incoming == null) {
                        postImportError();
                        return;
                    }
                    final ExportData.MergeResult merge =
                            ExportData.merge(snapshot, incoming);
                    final String registryToMerge = incomingRegistry;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            entries = merge.merged;
                            persist();
                            mergeRegistryText(registryToMerge);
                            setStatus("Arquivo importado ✓ " + merge.added
                                    + (merge.added == 1
                                            ? " série nova, " : " séries novas, ")
                                    + merge.duplicates + " já existiam. Total: "
                                    + entries.size() + " séries neste celular.",
                                    false);
                            refresh();
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            setStatus("Não consegui ler esse arquivo. "
                                    + "Nada foi alterado.", true);
                            refresh();
                        }
                    });
                }
            }
        }).start();
    }

    private void postImportError() {
        runOnUiThread(new Runnable() {
            public void run() {
                setStatus("Arquivo inválido: não parece um CSV, um backup "
                        + "nem um cadastro do Treino. Nada foi alterado.", true);
                refresh();
            }
        });
    }

    // ---------------- compartilhar ----------------

    private void shareText(String name, String content, String type,
                           boolean allowEmpty) {
        if (!allowEmpty && entries.isEmpty()) {
            Toast.makeText(this, "Ainda não há treinos para compartilhar. "
                    + "Sincronize com o relógio ou importe um arquivo.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(type);
        intent.putExtra(Intent.EXTRA_SUBJECT, name);
        intent.putExtra(Intent.EXTRA_TITLE, name);
        intent.putExtra(Intent.EXTRA_TEXT, content);
        try {
            startActivity(Intent.createChooser(intent, "Compartilhar " + name));
        } catch (Exception e) {
            Toast.makeText(this, "Não encontrei um app para compartilhar.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private static String readAll(InputStream in, int maxChars) throws Exception {
        try {
            BufferedReader reader =
                    new BufferedReader(new InputStreamReader(in, UTF8));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = reader.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > maxChars) throw new Exception("FORMATO grande");
            }
            return sb.toString();
        } finally {
            try { in.close(); } catch (Exception ignored) { }
        }
    }
}
