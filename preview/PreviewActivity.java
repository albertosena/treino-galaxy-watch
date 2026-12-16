package com.alberto.treinocalc.preview;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Treino Preview: roda a MESMA MainActivity do relógio no celular,
 * dentro de um círculo simulado de 240 dp (aproximação da tela redonda de
 * 44 mm do Galaxy Watch 7), ampliado para caber na tela do celular.
 *
 * O conteúdo interno é medido em 240x240 dp de verdade — ou seja, o que
 * fica abaixo da dobra, o que corta nas bordas curvas e o tamanho
 * relativo dos botões aparecem como no relógio. Só a escala visual muda
 * (toques são transformados pelo Android junto com a escala da View).
 *
 * Pacote próprio (com.alberto.treinocalc.preview): instala ao lado do app
 * companheiro, dados totalmente separados (sandbox de teste). Sensor de
 * FC e servidor Bluetooth são desativados via
 * MainActivity.isPreview(). Coroa giratória não existe no celular.
 */
public class PreviewActivity extends MainActivity {

    private static final int WATCH_DP = 240; // tela 44 mm ≈ 240 dp
    private static final int BG = Color.parseColor("#06080B");
    private static final int TEXT = Color.parseColor("#F4F7FA");
    private static final int MUTED = Color.parseColor("#98A6B8");
    private static final int RING = Color.parseColor("#2B3542");

    @Override
    protected boolean isPreview() { return true; }

    @Override
    protected void attachBaseContext(Context base) {
        // Fonte em escala 1.0, como o padrão do relógio, para o layout
        // não mudar por causa do tamanho de fonte do celular.
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.fontScale = 1.0f;
        super.attachBaseContext(base.createConfigurationContext(cfg));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void setContentView(View content) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int availW = dm.widthPixels - dp(24);
        int availH = dm.heightPixels - dp(190); // cabeçalho + rodapé + folga (v133: círculo nunca corta)
        int circlePx = Math.max(dp(200), Math.min(availW, availH));
        float scale = circlePx / (float) dp(WATCH_DP);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.parseColor("#000000"));
        outer.setClipChildren(false);
        outer.setClipToPadding(false);

        TextView header = new TextView(this);
        header.setText("Treino Preview\nrelógio 44 mm simulado (240 dp)");
        header.setTextColor(TEXT);
        header.setTextSize(15);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(16), dp(18), dp(16), dp(8));
        outer.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        FrameLayout stage = new FrameLayout(this);
        stage.setClipChildren(false);
        stage.setClipToPadding(false);
        outer.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Anel da caixa do relógio, atrás do círculo.
        View ring = new View(this);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(BG);
        ringBg.setStroke(Math.max(2, dp(3)), RING);
        ring.setBackground(ringBg);
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(circlePx, circlePx);
        ringLp.gravity = Gravity.CENTER;
        stage.addView(ring, ringLp);

        // Conteúdo real do app, medido em 240x240 dp e ampliado.
        FrameLayout circle = new FrameLayout(this);
        circle.setBackgroundColor(BG);
        circle.setClipToOutline(true);
        circle.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        content.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        circle.addView(content);
        FrameLayout.LayoutParams circleLp =
                new FrameLayout.LayoutParams(dp(WATCH_DP), dp(WATCH_DP));
        circleLp.gravity = Gravity.CENTER;
        circle.setLayoutParams(circleLp);
        circle.setPivotX(dp(WATCH_DP) / 2f);
        circle.setPivotY(dp(WATCH_DP) / 2f);
        circle.setScaleX(scale);
        circle.setScaleY(scale);
        stage.addView(circle);

        TextView footer = new TextView(this);
        footer.setText("Dados separados do relógio e do app companheiro.\n"
                + "FC, Bluetooth e coroa giratória indisponíveis no preview.");
        footer.setTextColor(MUTED);
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(16), dp(8), dp(16), dp(18));
        outer.addView(footer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        super.setContentView(outer);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }
}
