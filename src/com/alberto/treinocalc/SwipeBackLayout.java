package com.alberto.treinocalc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/**
 * Gestos de navegação arrastando, valendo em TODAS as telas —
 * toda tela passa por presentScreen, que embrulha o conteúdo
 * aqui. Começando em QUALQUER ponto da tela (centro, botão,
 * lista, tecla do anel), com trava de direção após ~10 dp,
 * conteúdo seguindo o dedo, confirmação com ~40 dp ou flick e
 * cancelamento suave se soltar antes. Toque sem movimento é
 * clique normal; long-press parado fica.
 *
 * Fora da home (v147): arrastar para a ESQUERDA volta uma tela,
 * com indicador "›" na borda direita. Esquerda porque o Wear
 * OS reservava a direita p/ sair do app e ganhava a disputa
 * (a v146, direita em qualquer ponto, não resolveu no Galaxy
 * Watch 7 do Alberto).
 *
 * Na home (v149, pedido do Alberto, corrigido por ele):
 * arrastar para CIMA abre Opções e arrastar para a ESQUERDA
 * abre o Menu — as duas telas saíram da rolagem da home e só
 * existem por esses gestos. Arrastar para a direita na home
 * continua sendo sair do app (gesto do sistema, nunca
 * interceptado aqui). Fora da home, esquerda volta; cima e
 * direita não fazem nada. Em Opções (v150), arrastar para
 * BAIXO também volta p/ a home (inverso do cima que abriu).
 * As decisões (limiares/flick/
 * direção) vivem em SwipeLogic, testadas na JVM.
 *
 * Não conflita com a rolagem vertical das listas: só
 * intercepta quando o movimento do gesto domina com folga.
 * Filhos que consomem toque (RingKeypadView em Canvas, botões,
 * ScrollView) não bloqueiam a interceptação: o pai vê cada
 * MOVE antes do filho, e ao interceptar o filho recebe
 * ACTION_CANCEL. O ScrollView pede p/ o pai não interceptar
 * assim que o dedo se move — o pedido é ignorado aqui (v146,
 * causa do "só pega bem no canto"); é seguro porque rolagem
 * vertical dominante nunca é roubada. Não há AlertDialog no
 * relógio; diálogos do sistema usam o voltar do sistema.
 */
public class SwipeBackLayout extends FrameLayout {

    public interface Listener {
        /** true se há tela anterior para onde voltar. */
        boolean canSwipeBack();
        /** Arrasto p/ esquerda confirmado: voltar uma tela. */
        void onSwipeBack();
        /** true só na home: cima abre Opções, esquerda abre Menu. */
        boolean canSwipeHome();
        /** Home, arrasto p/ cima confirmado: abrir Opções. */
        void onSwipeUp();
        /** Home, arrasto p/ esquerda confirmado: abrir o Menu. */
        void onSwipeLeft();
        /** true só em Opções: baixo volta p/ a home (v150). */
        boolean canSwipeDown();
        /** Opções, arrasto p/ baixo confirmado: voltar p/ home. */
        void onSwipeDown();
    }

    // Modos do arrasto travado.
    private static final int MODE_NONE = 0;
    private static final int MODE_BACK = 1;
    private static final int MODE_UP = 2;
    private static final int MODE_LEFT = 3;
    private static final int MODE_DOWN = 4;

    private Listener listener;
    private final float directionSlopPx;
    private final float commitPx;
    private float downX;
    private float downY;
    private long downTime;
    private int mode = MODE_NONE;
    private boolean tracking;
    private boolean animatingOut;
    private float lastMoveX;
    private float lastMoveY;
    private long lastMoveTime;
    private float recentVelocityX;
    private float recentVelocityY;
    private float dragDx;
    private float dragDy;
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chevronPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SwipeBackLayout(Context context) {
        super(context);
        float density = getResources().getDisplayMetrics().density;
        // v146: limiares fixos em dp, iguais em qualquer ponto da
        // tela — o scaledTouchSlop do aparelho + o fator 1,6x fora
        // da borda faziam o gesto só "pegar" bem no canto.
        directionSlopPx = 10 * density; // trava de direção
        commitPx = 40 * density;    // distância para confirmar
        pillPaint.setColor(Color.parseColor("#1D2530"));
        chevronPaint.setColor(Color.parseColor("#22C55E"));
        chevronPaint.setTextSize(22 * density);
        chevronPaint.setTextAlign(Paint.Align.CENTER);
        chevronPaint.setFakeBoldText(true);
        setWillNotDraw(false);
        // Raiz da tela: se nenhum filho consumir o toque inicial
        // (área preta vazia), esta View vira o alvo e continua
        // recebendo os MOVEs — sem alvo, o Android para de chamar
        // onInterceptTouchEvent e o arrasto morre no meio.
        setClickable(true);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * v146 — a causa de o gesto só pegar bem no canto: o
     * ScrollView (e outros filhos) pedem para o pai NÃO
     * interceptar assim que o dedo se move, e o Android então
     * para de chamar onInterceptTouchEvent — no meio da tela o
     * arrasto morria antes de travar a direção; na borda, sem
     * ScrollView embaixo, funcionava. Ignorar o pedido é seguro:
     * este layout só intercepta quando o movimento do gesto é
     * dominante; rolagem vertical continua recebendo todos os
     * MOVEs normalmente (nunca é roubada).
     */
    @Override
    public void requestDisallowInterceptTouchEvent(
            boolean disallowIntercept) {
        // Intencionalmente vazio: ver comentário acima.
    }

    private boolean backEnabled() {
        return listener != null && listener.canSwipeBack();
    }

    private boolean homeEnabled() {
        return listener != null && listener.canSwipeHome();
    }

    private boolean downEnabled() {
        return listener != null && listener.canSwipeDown();
    }

    private boolean enabled() {
        return backEnabled() || homeEnabled() || downEnabled();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        // Durante a animação de saída (140 ms) nenhum toque passa:
        // abrir outra tela agora faria o gesto pendente
        // desempilhar a tela errada.
        if (animatingOut) return true;
        if (!enabled()) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                downTime = ev.getEventTime();
                mode = MODE_NONE;
                tracking = true;
                dragDx = 0;
                dragDy = 0;
                lastMoveX = downX;
                lastMoveY = downY;
                lastMoveTime = downTime;
                recentVelocityX = 0;
                recentVelocityY = 0;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) break;
                trackVelocity(ev);
                float dx = ev.getX() - downX;
                float dy = ev.getY() - downY;
                // Qualquer ponto da tela, mesmo limiar curto: o
                // gesto dominante trava a direção e captura (o
                // filho recebe ACTION_CANCEL — clique e
                // long-press do ⌫ cancelam, como deve ser). Na
                // home valem cima (Opções) e esquerda (Menu);
                // fora dela, esquerda (voltar). Direita nunca:
                // é sair do app, do sistema.
                int locked = MODE_NONE;
                if (homeEnabled()) {
                    int gesture = SwipeLogic.homeGesture(dx, dy,
                            directionSlopPx);
                    if (gesture == SwipeLogic.HOME_UP) {
                        locked = MODE_UP;
                    } else if (gesture == SwipeLogic.HOME_LEFT) {
                        locked = MODE_LEFT;
                    }
                } else if (downEnabled()
                        && SwipeLogic.shouldCommitDown(dx, dy,
                                directionSlopPx)) {
                    // Opções (v150): baixo volta p/ a home.
                    // Dominância vertical — nunca disputa com
                    // o voltar p/ esquerda (horizontal).
                    locked = MODE_DOWN;
                } else if (backEnabled()
                        && SwipeLogic.shouldCommit(dx, dy,
                                directionSlopPx)) {
                    locked = MODE_BACK;
                }
                if (locked != MODE_NONE) {
                    mode = locked;
                    updateDrag(ev);
                    applyDrag();
                    return true;
                }
                if (!homeEnabled() && !downEnabled()
                        && SwipeLogic.isVerticalScroll(
                                dx, dy, directionSlopPx)) {
                    tracking = false; // é rolagem vertical: não interfere
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                // Segundo dedo no meio do gesto: abandona o arrasto
                // em vez de deixar a coordenada pular de dedo.
                tracking = false;
                mode = MODE_NONE;
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                mode = MODE_NONE;
                break;
        }
        return false;
    }

    private void trackVelocity(MotionEvent ev) {
        long dt = ev.getEventTime() - lastMoveTime;
        recentVelocityX = SwipeLogic.recentVelocity(
                ev.getX() - lastMoveX, dt);
        recentVelocityY = SwipeLogic.recentVelocity(
                ev.getY() - lastMoveY, dt);
        lastMoveX = ev.getX();
        lastMoveY = ev.getY();
        lastMoveTime = ev.getEventTime();
    }

    /** Deslocamento preso à direção do gesto travado. */
    private void updateDrag(MotionEvent ev) {
        if (mode == MODE_BACK) {
            dragDx = Math.min(0, ev.getX() - downX);
            dragDy = 0;
        } else if (mode == MODE_LEFT) {
            dragDx = Math.min(0, ev.getX() - downX);
            dragDy = 0;
        } else if (mode == MODE_UP) {
            dragDx = 0;
            dragDy = Math.min(0, ev.getY() - downY);
        } else if (mode == MODE_DOWN) {
            dragDx = 0;
            dragDy = Math.max(0, ev.getY() - downY);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (animatingOut) return true;
        if (mode == MODE_NONE) return super.onTouchEvent(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                trackVelocity(ev);
                updateDrag(ev);
                applyDrag();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                // Segundo dedo durante o arrasto: cancela e restaura.
                cancelDrag();
                return true;
            case MotionEvent.ACTION_UP:
                // Flick pela velocidade RECENTE do dedo (último
                // trecho até soltar), não pela média desde o
                // toque — segurar e soltar rápido confirma.
                long dt = ev.getEventTime() - lastMoveTime;
                float velX = SwipeLogic.recentVelocity(
                        ev.getX() - lastMoveX, dt);
                float velY = SwipeLogic.recentVelocity(
                        ev.getY() - lastMoveY, dt);
                boolean commit;
                if (mode == MODE_BACK) {
                    commit = SwipeLogic.shouldFinish(dragDx,
                            Math.min(recentVelocityX, velX), commitPx);
                } else if (mode == MODE_UP) {
                    commit = SwipeLogic.shouldFinishHome(
                            SwipeLogic.HOME_UP, dragDy,
                            Math.min(recentVelocityY, velY), commitPx);
                } else if (mode == MODE_DOWN) {
                    commit = SwipeLogic.shouldFinishDown(dragDy,
                            Math.max(recentVelocityY, velY), commitPx);
                } else {
                    commit = SwipeLogic.shouldFinishHome(
                            SwipeLogic.HOME_LEFT, dragDx,
                            Math.min(recentVelocityX, velX), commitPx);
                }
                int finishedMode = mode;
                mode = MODE_NONE;
                tracking = false;
                if (commit) {
                    animateOutAndFire(finishedMode);
                } else {
                    content().animate().translationX(0).translationY(0)
                            .alpha(1f).setDuration(160).start();
                    dragDx = 0;
                    dragDy = 0;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelDrag();
                return true;
        }
        return true;
    }

    private void cancelDrag() {
        mode = MODE_NONE;
        tracking = false;
        content().animate().translationX(0).translationY(0).alpha(1f)
                .setDuration(160).start();
        dragDx = 0;
        dragDy = 0;
        invalidate();
    }

    private android.view.View content() {
        return getChildCount() > 0 ? getChildAt(0) : this;
    }

    private void applyDrag() {
        // O conteúdo segue o dedo com leve resistência e desbota um
        // pouco; o indicador fica preso na borda.
        content().setTranslationX(dragDx * 0.65f);
        content().setTranslationY(dragDy * 0.65f);
        float dist = Math.max(Math.abs(dragDx), Math.abs(dragDy));
        float fade = Math.min(0.35f, dist / (commitPx * 4f));
        content().setAlpha(1f - fade);
        invalidate();
    }

    private void resetDrag() {
        content().setTranslationX(0);
        content().setTranslationY(0);
        content().setAlpha(1f);
        dragDx = 0;
        dragDy = 0;
        invalidate();
    }

    private void animateOutAndFire(final int finishedMode) {
        animatingOut = true;
        final Listener l = listener;
        android.view.ViewPropertyAnimator anim = content().animate()
                .alpha(0.55f).setDuration(140);
        if (finishedMode == MODE_BACK || finishedMode == MODE_LEFT) {
            anim.translationX(-getWidth() * 0.55f);
        } else if (finishedMode == MODE_DOWN) {
            anim.translationY(getHeight() * 0.55f);
        } else {
            anim.translationY(-getHeight() * 0.55f);
        }
        anim.withEndAction(new Runnable() {
            public void run() {
                animatingOut = false;
                // Restaura antes de trocar de tela: esta View pode
                // voltar ao cache e ser reusada depois.
                resetDrag();
                if (l == null) return;
                if (finishedMode == MODE_BACK) l.onSwipeBack();
                else if (finishedMode == MODE_UP) l.onSwipeUp();
                else if (finishedMode == MODE_DOWN) l.onSwipeDown();
                else l.onSwipeLeft();
            }
        }).start();
    }

    @Override
    protected void onDetachedFromWindow() {
        // Sair da janela no meio do gesto/animação (troca de tela,
        // preview remontando o círculo): nada fica deslocado nem
        // com toque bloqueado quando a View voltar do cache.
        super.onDetachedFromWindow();
        content().animate().cancel();
        mode = MODE_NONE;
        tracking = false;
        animatingOut = false;
        resetDrag();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mode == MODE_NONE) return;
        float density = getResources().getDisplayMetrics().density;
        float pillH = 56 * density;
        if ((mode == MODE_BACK || mode == MODE_LEFT) && dragDx < 0) {
            // Voltar/Menu: pílula "›" na borda direita crescendo com o
            // arrasto p/ esquerda; cheia ao passar do limiar.
            float progress = Math.min(1f, -dragDx / commitPx);
            float pillW = (10 + 22 * progress) * density;
            float cy = getHeight() / 2f;
            pillPaint.setAlpha(140 + (int) (115 * progress));
            canvas.drawRoundRect(getWidth() - pillW, cy - pillH / 2f,
                    getWidth() + pillW * 0.35f, cy + pillH / 2f,
                    pillH / 2f, pillH / 2f, pillPaint);
            chevronPaint.setAlpha(120 + (int) (135 * progress));
            canvas.drawText("›", getWidth() - pillW * 0.42f,
                    cy + chevronPaint.getTextSize() * 0.36f, chevronPaint);
        } else if (mode == MODE_UP && dragDy < 0) {
            // Opções: pílula "⌄" na borda de baixo.
            float progress = Math.min(1f, -dragDy / commitPx);
            float pillW = 56 * density;
            float pillH2 = (10 + 22 * progress) * density;
            float cx = getWidth() / 2f;
            pillPaint.setAlpha(140 + (int) (115 * progress));
            canvas.drawRoundRect(cx - pillW / 2f, getHeight() - pillH2,
                    cx + pillW / 2f, getHeight() + pillH2 * 0.35f,
                    pillH2 / 2f, pillH2 / 2f, pillPaint);
            chevronPaint.setAlpha(120 + (int) (135 * progress));
            canvas.drawText("⌄", cx,
                    getHeight() - pillH2 * 0.18f, chevronPaint);
        } else if (mode == MODE_DOWN && dragDy > 0) {
            // Opções voltando p/ home: pílula "⌃" na borda de cima.
            float progress = Math.min(1f, dragDy / commitPx);
            float pillW = 56 * density;
            float pillH2 = (10 + 22 * progress) * density;
            float cx = getWidth() / 2f;
            pillPaint.setAlpha(140 + (int) (115 * progress));
            canvas.drawRoundRect(cx - pillW / 2f, -pillH2 * 0.35f,
                    cx + pillW / 2f, pillH2,
                    pillH2 / 2f, pillH2 / 2f, pillPaint);
            chevronPaint.setAlpha(120 + (int) (135 * progress));
            canvas.drawText("⌃", cx,
                    pillH2 * 0.82f, chevronPaint);
        }
    }
}
