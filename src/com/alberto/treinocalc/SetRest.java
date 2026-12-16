package com.alberto.treinocalc;

/**
 * Lógica pura do descanso ENTRE SÉRIES (v130).
 *
 * Regra atual pedida pelo Alberto: não há pausa dentro da série.
 * Ele faz a série inteira, toca no check e só então o descanso começa,
 * antes da próxima série. Depois da última série não há descanso.
 */
public class SetRest {

    public static final int READY = 0;    // fazendo a série
    public static final int RESTING = 1;  // descansando entre séries
    public static final int DONE = 2;     // meta de séries completa

    public static final int DEFAULT_REST_SECONDS = 60;
    public static final int[] REST_OPTIONS = {30, 45, 60, 90, 120};

    public int state = READY;
    public final int targetSets;
    public int completedSets;
    public int restSeconds;
    public long restEndMs;
    public long restStartMs;

    public SetRest(int targetSets, int restSeconds) {
        this.targetSets = SeriesTarget.clampSets(targetSets);
        this.restSeconds = normalizeRestSeconds(restSeconds);
        this.completedSets = 0;
        this.state = READY;
        this.restEndMs = 0;
        this.restStartMs = 0;
    }

    /**
     * Migração do valor antigo: escolhas válidas de descanso entre
     * séries são mantidas; valores curtos da regra anterior viram 60s.
     */
    public static int normalizeRestSeconds(int seconds) {
        for (int option : REST_OPTIONS) {
            if (seconds == option) return seconds;
        }
        if (seconds > 120) return 120;
        if (seconds >= 30) {
            int best = REST_OPTIONS[0];
            for (int option : REST_OPTIONS) {
                if (Math.abs(option - seconds) < Math.abs(best - seconds)) {
                    best = option;
                }
            }
            return best;
        }
        return DEFAULT_REST_SECONDS;
    }

    public int currentSet() {
        return Math.min(completedSets + 1, targetSets);
    }

    public boolean hasNextAfterCurrent() {
        return completedSets + 1 < targetSets;
    }

    public boolean isComplete() {
        return completedSets >= targetSets;
    }

    /**
     * Check da série atual. Salvar é responsabilidade da UI; aqui só
     * avança o estado. Retorna true quando a meta foi completada e,
     * portanto, nenhum descanso deve começar.
     */
    public boolean completeSet(long nowMs) {
        if (state != READY || isComplete()) return isComplete();
        completedSets++;
        if (isComplete()) {
            state = DONE;
            restStartMs = 0;
            restEndMs = 0;
            return true;
        }
        state = RESTING;
        restStartMs = nowMs;
        restEndMs = nowMs + restSeconds * 1000L;
        return false;
    }

    /** Retorna true exatamente quando o descanso termina. */
    public boolean tick(long nowMs) {
        if (state == RESTING && nowMs >= restEndMs) {
            state = READY;
            restStartMs = 0;
            restEndMs = 0;
            return true;
        }
        return false;
    }

    public long remainingMs(long nowMs) {
        if (state != RESTING) return 0;
        return Math.max(0, restEndMs - nowMs);
    }

    /** Fração restante do anel: 1 no início, 0 no fim. */
    public float remainingFraction(long nowMs) {
        if (state != RESTING) return state == READY ? 1f : 0f;
        long total = Math.max(1L, restEndMs - restStartMs);
        float f = remainingMs(nowMs) / (float) total;
        if (f < 0f) return 0f;
        if (f > 1f) return 1f;
        return f;
    }

    public void skipRest() {
        if (state == RESTING) {
            state = READY;
            restStartMs = 0;
            restEndMs = 0;
        }
    }

    /** Troca o descanso; se já descansando, recalcula a partir de agora. */
    public void setRestSeconds(int seconds, long nowMs) {
        restSeconds = normalizeRestSeconds(seconds);
        if (state == RESTING) {
            restStartMs = nowMs;
            restEndMs = nowMs + restSeconds * 1000L;
        }
    }

    /**
     * Desfaz a última série salva durante o descanso ou no resumo.
     * A UI remove o registro persistido e restaura o contexto.
     */
    public boolean undoLastSet() {
        if (completedSets <= 0) return false;
        completedSets--;
        state = READY;
        restStartMs = 0;
        restEndMs = 0;
        return true;
    }

    public String progressText() {
        return "Série " + currentSet() + " de " + targetSets;
    }
}
