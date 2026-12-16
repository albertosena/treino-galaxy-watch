package com.alberto.treinocalc;

import java.util.ArrayList;
import java.util.List;

/**
 * Pilha de navegação (v123), lógica pura e testável na JVM.
 *
 * Guarda as telas ANTERIORES à atual (id + posição de rolagem). A tela
 * atual vive na MainActivity. Voltar (arrastando para o lado, botão
 * Voltar ou gesto do sistema) desempilha uma tela por vez — nunca pula
 * direto para a principal, exceto quando a ação pede explicitamente
 * voltar à raiz (ex.: salvar a série, escolher no seletor).
 *
 * A MainActivity mantém, em paralelo, as Views em cache de cada entrada:
 * voltar reusa a View guardada, sem reconstruir a tela e sem perder a
 * rolagem. Mudanças pequenas (peso, reps, técnica...) atualizam só os
 * textos afetados na tela principal em cache.
 */
public final class NavStack {

    public static final class Entry {
        public final String screenId;
        public int scrollY;

        public Entry(String screenId, int scrollY) {
            this.screenId = screenId;
            this.scrollY = scrollY;
        }
    }

    private final List<Entry> entries = new ArrayList<Entry>();

    public int size() { return entries.size(); }

    public boolean canGoBack() { return !entries.isEmpty(); }

    /** Empilha a tela que está sendo deixada ao navegar para frente. */
    public void push(String screenId, int scrollY) {
        entries.add(new Entry(screenId, scrollY));
    }

    /** Tela anterior (topo), ou null se já está na raiz. */
    public Entry peek() {
        return entries.isEmpty() ? null : entries.get(entries.size() - 1);
    }

    /** Remove e devolve a tela anterior, ou null na raiz. */
    public Entry pop() {
        if (entries.isEmpty()) return null;
        return entries.remove(entries.size() - 1);
    }

    public boolean contains(String screenId) {
        for (Entry e : entries) {
            if (e.screenId.equals(screenId)) return true;
        }
        return false;
    }

    /**
     * Desempilha até a tela indicada (inclusive as acima dela) e devolve
     * a entrada dela; null se não estiver na pilha. Usado para voltar à
     * tela principal em cache sem reconstruí-la.
     */
    public Entry popTo(String screenId) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).screenId.equals(screenId)) {
                Entry found = entries.get(i);
                while (entries.size() > i) {
                    entries.remove(entries.size() - 1);
                }
                return found;
            }
        }
        return null;
    }

    public void clear() { entries.clear(); }

    /** Ids da base ao topo, para diagnóstico/testes. */
    public List<String> ids() {
        List<String> out = new ArrayList<String>();
        for (Entry e : entries) out.add(e.screenId);
        return out;
    }
}
