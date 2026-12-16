package com.alberto.treinocalc;

/**
 * Lógica pura da meta de séries (v129): o play conduz série por série
 * ("Série 1 de 4", "Série 2 de 4"...) até completar a meta escolhida
 * na pílula SÉRIES da home. O descanso entre séries é conduzido por
 * SetRest; esta classe conta as séries salvas e a próxima.
 */
public class SeriesTarget {

    public static final int MIN_SETS = 1;
    public static final int MAX_SETS = 20;

    /** Meta total de séries deste exercício (1..20). */
    public final int targetSets;
    /** Séries já salvas nesta condução. */
    public int savedSets;

    public SeriesTarget(int targetSets) {
        this.targetSets = clampSets(targetSets);
        this.savedSets = 0;
    }

    /** Meta válida para a pílula SÉRIES (steppers e persistência). */
    public static int clampSets(int sets) {
        if (sets < MIN_SETS) return MIN_SETS;
        if (sets > MAX_SETS) return MAX_SETS;
        return sets;
    }

    /** Número (1-based) da série em andamento/próxima. */
    public int currentSet() {
        return Math.min(savedSets + 1, targetSets);
    }

    public boolean isComplete() {
        return savedSets >= targetSets;
    }

    public boolean hasNextAfterCurrent() {
        return savedSets + 1 < targetSets;
    }

    public int remainingAfterCurrent() {
        return Math.max(0, targetSets - savedSets - 1);
    }

    /**
     * Registra uma série salva. Retorna true se ainda há próxima
     * série para conduzir; false se a meta foi completada.
     */
    public boolean onSetSaved() {
        if (savedSets < targetSets) savedSets++;
        return !isComplete();
    }

    /** "Série 2 de 4" para títulos do preparo/sessão/resumo. */
    public String progressText() {
        return "Série " + currentSet() + " de " + targetSets;
    }
}
