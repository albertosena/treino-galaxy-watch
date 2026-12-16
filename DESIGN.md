# Treino — plano visual (v122; renomeado de Treino Calc na v125)

Baseado nas fotos reais do Galaxy Watch 7 do Alberto (2026-12-16, v121).
Problemas vistos nas fotos: o botão **▶ Iniciar série** só aparecia depois
de uma rolagem longa; cada campo era um cartão azul saturado de ~1/3 da
tela; a sugestão de progressão dominava um cartão inteiro; e o texto
"Esforço: sem RPE · Normal" era cortado pelas bordas da tela redonda.

## Princípios

1. **A ação principal não rola.** A primeira tela é campos + Iniciar
   série. Todo o resto (RPE, técnica, grupo, navegação) fica abaixo da
   dobra, acessível rolando — nada foi removido.
2. **Um acento só.** Verde apenas para a ação principal e informação
   positiva (sugestão, ficha ativa). Superfícies são slate dessaturadas
   com borda sutil sobre fundo quase preto; nada de azul saturado.
3. **Hierarquia por tamanho, não por cor.** Rótulo pequeno e apagado,
   valor grande e branco. Informação secundária em linhas únicas
   discretas, nunca em cartões gigantes.
4. **Área segura redonda.** Nenhum texto encosta na curva: respiro
   lateral generoso, linhas únicas com reticências quando longas, e o
   botão principal com margens que acompanham a curva inferior.
5. **Toque grande onde importa.** Iniciar série 50 dp de altura; campos
   da grade 50 dp; steppers −/+ integrados ao campo (25×30 dp) para
   ajuste rápido sem linhas extras; coroa giratória segue ajustando o
   peso; tocar no campo abre a edição completa (teclado/escolha).

## Tokens

| Token | Valor | Uso |
|---|---|---|
| Fundo | `#06080B` | tela |
| Superfície | `#141A22` | campos da grade, cartões, sugestão |
| Superfície 2 | `#1D2530` | botões de navegação, mini-steppers |
| Borda | `#2B3542` | contorno sutil de superfícies |
| Texto | `#F4F7FA` | valores e títulos |
| Apagado | `#98A6B8` | rótulos e informação secundária |
| Acento | `#22C55E` (tema; degradê esmeralda v126) | Iniciar, sugestão, ficha ativa |
| Acento escuro | `#12351F` | fundo da linha de ficha ativa |
| Raio | 16 dp campos, 18 dp botões, 12 dp linhas | cantos consistentes |
| Grade | 2×2, campos de 50 dp, respiro de 4–6 dp | tela principal |

## Tela principal (primeira tela, sem rolar)

Orçamento vertical numa tela de 44 mm (≈240 dp): topo 10 + cabeçalho 16
+ grade 50+4+50 + sugestão 20 + volume 15 + botão 50 + respiros ≈
**229 dp** — o botão termina visível, com folga.

```
        Treino Calc        3 séries hoje
   ┌──────────────┐  ┌──────────────┐
   │   MÁQUINA    │  │   PESO · KG  │
   │      1       │  │  −   20   +  │
   └──────────────┘  └──────────────┘
   ┌──────────────┐  ┌──────────────┐
   │  REPETIÇÕES  │  │  EXERCÍCIO   │
   │  −    3   +  │  │   Abdômen    │
   └──────────────┘  └──────────────┘
   💡 Última 20×3 · tente 22,5×3     ← toque aplica a sugestão
        Volume 60 kg · 1RM est. 22 kg
        ┌──────────────────────┐
        │    ▶ Iniciar série   │
        └──────────────────────┘
   ─────────── rolando ───────────
        MAIS OPÇÕES
        Esforço: sem RPE · Normal
        [ RPE ]        [ Normal ]
        Grupo: Abdômen · toque para trocar
        Histórico de hoje / Favoritos e recentes /
        Resumo semanal / Recordes / Fichas A/B/C /
        Mais funções / Sincronizar / Exportar
```

Com ficha guiada ativa, a linha da ficha ("Ficha A · item 2/5: …") toma
o lugar da linha de volume, para o botão continuar visível.

## O que mudou e por quê

- **Cards gigantes → grade 2×2 compacta.** Máquina, peso, repetições e
  exercício cabem em duas linhas de 50 dp; os steppers −2,5/+2,5 e −1/+1
  viraram mini-botões dentro dos campos de peso/reps.
- **Sugestão-cartão → linha tocável.** "💡 Última 20×3 · tente 22,5×3"
  em uma linha; tocar aplica peso/reps sugeridos (antes era só texto).
- **Volume/1RM em duas linhas verdes → uma linha discreta** apagada.
- **"Esforço" cortado → abaixo da dobra com respiro lateral** de 20 dp,
  e o grupo muscular virou um botão-cartão com padding interno.
- **Azul saturado → slate + borda.** Os mesmos tokens foram aplicados
  ao preparo da série, à sessão entre repetições e ao resumo de série
  completa (cartões de resumo em todo o app ganharam a borda sutil).

## Próximos passos visuais (futuro, não nesta versão)

- Conferir nas fotos do Alberto se o botão aparece sem rolar e se
  nenhum texto corta; ajustar o orçamento de dp se a densidade real
  do relógio diferir do estimado.
- Aplicar a grade/tokens às telas restantes (histórico, fichas,
  mais funções) e ao teclado numérico.
- Ícones desenhados para navegação em vez de só texto, se fizer falta.
- Estados de foco/pressionado mais visíveis nos campos da grade.

## Navegação e atualização parcial (v123)

Pedido do Alberto (prints do preview, 2026-12-16): layout redondo,
voltar arrastando para o lado e nada de recarregar a tela toda ao
mudar alguma coisa.

6. **Voltar é arrastar.** Da borda esquerda para a direita (ou arrasto
   horizontal dominante em qualquer ponto): a tela segue o dedo com
   leve resistência, um indicador "‹" cresce na borda e soltar antes
   do limiar cancela. Rolagem vertical nunca é roubada. Botão
   "‹ Voltar" e gesto do sistema são o mesmo caminho: **uma tela por
   vez**, hierarquia previsível (principal → seção → detalhe).
7. **Tela anterior não se reconstrói.** A pilha de navegação guarda a
   View e a rolagem de cada tela; voltar reusa o cache. Escolher num
   seletor, digitar no teclado ou salvar a série volta à principal em
   cache e só atualiza os textos — a rolagem fica onde estava.
8. **Mudança pequena, update pequeno.** Peso, reps, sugestão, técnica,
   RPE, grupo, chips/stepper de descanso: só o texto/estado afetado
   muda (`setTextIfChanged`), com vibração curtinha. A sessão entre
   repetições é uma tela só com painéis READY/RESTING alternando no
   lugar. Animação (deslizar/desbotar 170 ms) só ao navegar de verdade.
9. **Área segura segue a curva.** Telas roláveis com respiro de
   30 dp em cima, 36 dp embaixo e 28–30 dp nas laterais: onde o
   círculo estreita, o conteúdo já nasceu recuado. O preview no
   celular (círculo de 240 dp) é o teste oficial disso — e do gesto
   de voltar — antes de instalar no relógio.

## Home do conceito aprovado (v124)

Conceito gerado em imagem e aprovado pelo Alberto ("Faça isso",
2026-12-16): `~/workspace/imagine_media/media-generation-create-a-premium-product-desig-0-a671d871-5903-45c2-aeb2-8f2e39ada0e4.webp`.
O print do preview v123 mostrava o cabeçalho cortado ("reino Calc",
"0 séries ho…") e a linha de volume cortada ("1RM est. 2…") — causa:
cabeçalho dividido em duas metades estreitas com respiro interno
extra, e conteúdo de só 188 dp. Correções da v124:

10. **Cabeçalho centralizado, nunca dividido.** Ponto verde + "Treino
    Calc" em negrito, "N séries hoje" apagado logo abaixo, os dois
    centralizados em largura cheia.
11. **Conteúdo mais largo, respiro onde a curva pede.** Lateral de
    20 dp (conteúdo de 200 dp nos 240 dp do círculo); tiles 2×2 com
    raio 18 dp, steppers −/+ **circulares** de 28 dp dentro do tile,
    valores maiores (24/22/22/17 sp) e nome de exercício longo
    encolhendo por faixas (17→15→13→11 sp) antes de reticências.
12. **Pílula de sugestão fina** (raio total, 20 dp) e **volume/1RM**
    em 11 sp centralizado em largura cheia — a linha inteira cabe.
13. **Fundo preto puro** (`#000000`) e botão "▶ Iniciar série" verde
    com raio 23 dp e margens laterais de 18 dp, dentro da curva
    inferior. Orçamento: topo 8 + cabeçalho 31 + respiro 3 + grade
    48+4+48 + respiro 5 + pílula 20 + respiro 3 + volume 13 +
    respiro 4 + botão 45 = **232 dp** dos 240 dp, 8 dp de folga.
    Com ficha ativa, a faixa da ficha (15 dp) substitui o volume
    (13 dp): 234 dp, botão continua visível sem rolar.

## Rebrand TREINO e home comercial (v125)

Conceito final aprovado pelo Alberto ("Treino é lindo"):
`~/workspace/imagine_media/media-generation-edit-this-smartwatch-app-home-0-d4a2eb32-fad6-406b-9a58-ecdf7a31eb51.webp`.
Nome óbvio, uma palavra. Iterações: título e botão em nível
comercial → botão só "Iniciar" → botão menor, nada quebrando no
layout redondo → nome TREINO.

14. **Marca, não texto solto.** Halter branco desenhado em Canvas
    dentro de anel verde + "TREINO" em caixa alta com espaçamento;
    subtítulo "N SÉRIES HOJE" pequeno, apagado e espaçado.
15. **Botão menor e seguro.** Pílula de 132×42 dp (~55% dos 240 dp),
    centralizada, degradê verde com brilho, play branco em círculo
    verde-escuro, texto preto "Iniciar", sombra suave. Respiro de
    54 dp até cada borda do círculo: o botão nunca encosta na curva.
    Orçamento da primeira tela: 230 dp dos 240 dp.
16. **Nome muda, identidade não.** Rótulos e textos viram "Treino";
    pacote, chave, UUIDs e formatos de dados ficam os mesmos para
    instalar por cima preservando tudo.

## Botão esmeralda (v126)

Conceito aprovado pelo Alberto ("O botão ainda poderia ser melhor,
as cores" / "Pode fazer"):
`~/workspace/imagine_media/media-generation-edit-this-smartwatch-app-home-0-debe1e72-3483-4798-bb12-b2f2bc907fb3.webp`.

17. **Esmeralda, não neon.** A ação principal troca o verde-limão
    chapado `#2EE66B` por degradê vertical rico: topo `#22C55E`,
    centro `#16A34A`, base `#047857`, contorno `#065F46`, círculo do
    play em verde-floresta `#064E3B`, texto quase-preto `#04150C`
    (contraste ~6,4:1 sobre o centro do degradê). Vale para o
    "Iniciar" da home, demais botões primários do relógio e o botão
    principal do celular. Acento padrão vira `#22C55E` (preferência
    antiga `#2EE66B` migra automaticamente); temas azul/laranja/roxo
    derivam o degradê do acento escolhido. Tamanho, posição e layout
    redondo inalterados.

## Botão circular de play (v127)

Conceito aprovado pelo Alberto ("Perfeito, pode fazer"), depois de
não aprovar as cores/tamanho da pílula no preview v126 — o relógio
dele tem 44 mm e o botão tinha que ser pequeno, um ícone de play:
`~/workspace/imagine_media/media-generation-edit-this-smartwatch-app-home-0-c053ee7a-1b56-4774-abc8-8339e465810d.webp`.

18. **Play pequeno, só ícone.** Sai a pílula larga "Iniciar" de
    132×42 dp; entra um círculo de **52 dp** centralizado abaixo da
    linha de volume, só com o triângulo de play branco (desenhado em
    Canvas, cantos arredondados, deslocamento ótico), sem texto —
    descrição acessível "Iniciar série". Preto generoso em volta:
    94 dp até cada borda lateral do círculo de 240 dp. Área de
    toque ampliada para ~76×52 dp via TouchDelegate, sem aumentar o
    visual; estado pressionado encolhe 6% e escurece; sombra
    circular por elevação com outline oval.
19. **Verde vivo limpo, não esmeralda.** O degradê profundo da v126
    (base `#047857`) foi reprovado no aparelho. O círculo usa
    `#3DDC68` → `#22C55E` → `#16A34A` com anel claro fino
    (`#86EFAC` translúcido); os demais botões primários do relógio e
    o principal do celular seguem a mesma família
    (`#34D95F` → `#22C55E` → `#16A34A`, contorno `#15803D`), sem
    voltar ao neon chapado `#2EE66B`. Temas azul/laranja/roxo
    derivam do acento.
20. **Orçamento da primeira tela:** topo 6 + cabeçalho 19+12 +
    respiro 2 + grade 48+4+48 + respiro 4 + pílula 20 + respiro 3 +
    volume 13 + respiro 3 + botão 52 = **234 dp** dos 240 dp, 6 dp
    de folga até a borda inferior (com ficha ativa, a faixa de
    15 dp substitui o volume: 236 dp, botão continua visível). Nada encosta na curva; título
    TREINO, grade 2×2, pílula de sugestão, volume, voltar
    arrastando e atualização parcial inalterados.

## Home sem título e número sempre visível (v128)

Conceito aprovado pelo Alberto ("Aprovado") a partir da foto real do
relógio de 44 mm, pedindo tirar o título, perfeição no layout
redondo, correção do número que sumia depois do 9 e sincronização
apenas por Bluetooth:
`~/workspace/imagine_media/media-generation-edit-this-real-smartwatch-phot-0-88356f36-9774-4d6e-a9cf-f8926f031fe0.webp`.

21. **Sem título na home.** O cabeçalho TREINO + subtítulo sai; o
    espaço vira respiro no topo (18 dp) e tiles de 52 dp. Orçamento
    da primeira tela: topo 18 + grade 52+5+52 + respiro 5 + pílula
    21 + respiro 4 + volume 13 + respiro 5 + play 52 = **227 dp**
    dos 240 dp (ficha ativa: 229 dp), lateral de 18 dp. O nome do
    app continua no rótulo/ajuda; a home é só treino.
22. **Número nunca some.** Valor entre steppers tem ~45 dp livres
    (tile de ~99 dp, respiro lateral de 3 dp, steppers de 24 dp) e
    fonte que encolhe por comprimento (`ValueText`): 22 sp até 2
    caracteres, 19 para 3, 17 para "22,5", 15 para "100,5". Sem
    ellipsize em número: ou cabe inteiro, ou encolhe. A causa do bug
    era ~31 dp livres para 22 sp em negrito com ellipsize.
23. **Sincronização só Bluetooth.** Sem botão Wi-Fi, sem IP manual,
    sem servidor HTTP no relógio, sem permissão de internet. A tela
    é "Sincronizar" e só fala Bluetooth com o celular pareado;
    CSV/backup seguem por arquivo no celular.

## Home redonda nativa e meta de séries (v129)

Conceito aprovado pelo Alberto ("Perfeito, aprovado") depois de
pedir mudar completamente o layout para ficar perfeito no relógio
redondo de 44 mm, com máquina mostrando o exercício, séries,
repetições e peso:
`~/workspace/imagine_media/media-generation-create-a-completely-redesigned-0-d367568e-e543-4105-952d-d2a3f2404a5a.webp`.

24. **Sem grade, sem cartões retangulares.** Cada linha nasce
    recuada conforme a largura do círculo naquela altura (240 dp):
    arco "MÁQUINA N" curvado no topo (y 6–22, texto sobre arco de
    raio 104 dp via `drawTextOnPath`), exercício em destaque
    (y 22–46, largura útil 132 dp, nome longo encolhe por faixas),
    rótulo PESO (y 46–57), peso herói gigante com steppers
    circulares de 34 dp (y 57–107, linha de 192 dp, ~96 dp livres
    para o valor, fonte 54→28 sp por comprimento), pílulas
    SÉRIES/REPETIÇÕES de 92×40 dp (y 110–150, steppers de 22 dp,
    ~42 dp livres, número nunca some depois do 9), sugestão verde
    em linha única (y 153–167, largura 170 dp; ficha ativa toma
    esta faixa com o progresso) e play circular de 48 dp
    (y 170–218). Total **218 dp** dos 240 dp, 22 dp de preto até a
    borda inferior; nada encosta na curva. Volume/1RM desceu para
    abaixo da dobra.
25. **Máquina mostra o exercício.** Toque no arco ou no nome digita
    o número da máquina e confirma; o nome lembrado daquela
    máquina aparece. Máquina sem exercício lembrado abre a escolha
    do exercício na hora; "Trocar exercício" também fica abaixo da
    dobra. Toque no peso digita o peso; coroa segue ajustando.
26. **Séries é meta conduzida.** A pílula SÉRIES (1–20, persistida)
    é a meta do exercício; o play conduz série por série
    ("Série 1 de 4" no preparo, na sessão e no resumo), cada série
    é a sessão de descanso só entre repetições, salvando uma a uma
    com "Salvar e próxima série", "Salvar e encerrar" (pula as
    restantes) ou descartar. Com ficha guiada ativa, a ficha manda:
    conduz as séries que faltam do item atual e a pílula reflete a
    meta do item; se o item completa no meio da condução, a troca
    para o próximo item espera a condução terminar.

## Redesign completo e descanso entre séries (v130)

Conceito aprovado pelo Alberto ("Ficou perfeito. Parabéns. Agora faça
esse redesign em todas as partes do app. Remova o excesso de texto,
quero algo pensado na usabilidade. Quero que a tela nunca desligue
também quando eu estiver no app"), com a correção seguinte:
"não precisa de um descanso entre as repetições, apenas entre as
séries".
`~/workspace/imagine_media/media-generation-create-a-premium-commercial-de-0-3e2e3188-8b35-4395-9198-b470c25e9371.webp`.

27. **Mesma linguagem em tudo.** Título curto curvado no topo
    (`ArcTextView`), número gigante no centro, pílulas de estatística,
    linhas curtas nome + valor, botões-pílula e ícones redondos
    desenhados em Canvas. Home v129 inalterada; sessão, histórico,
    resumo, sincronizar, menu e telas secundárias seguem o padrão.
    Textos viram uma palavra ou uma linha curta; ajuda cabe em
    cinco linhas.
28. **Menu em losango.** Abaixo da dobra da home: Histórico no topo,
    Resumo e Sincronizar nas laterais, Ajustes embaixo — ícones
    redondos de 50 dp com uma palavra. Fichas, Favoritos, Recordes
    e Mais continuam em pílulas abaixo, sem perder função.
29. **Sessão sem toque por repetição.** Arco "SÉRIE N DE M",
    exercício, alvo gigante peso×reps, ajuste de reps e check
    redondo "Feita". O check salva a série e abre o descanso:
    anel verde regressivo de 116 dp seguindo a curva, segundos
    gigantes, próxima série em uma linha e botão Pular. Depois da
    última série não há descanso: resumo com total gigante,
    pílulas e check para voltar. Desfazer remove a última série
    salva e restaura o contexto (inclusive ficha); Encerrar pula
    as restantes. Descanso configurável em chips
    30/45/60/90/120s na sessão e em Ajustes (padrão/migração 60s).
30. **Histórico e resumo herói.** Total de séries gigante, pílulas
    volume/tempo ou volume/variação e linhas curtas
    exercício + `60×10` / dia + séries·volume.
31. **Sincronizar só ícone e status.** Bluetooth em anel, palavra
    "Bluetooth", status de uma palavra (Preparando/Pronto/
    Sincronizando/Concluído) e botão redondo Parar. Continua apenas
    Bluetooth.
32. **Tela sempre ligada no app.** `FLAG_KEEP_SCREEN_ON` desde a
    abertura, em todas as telas (preview incluído), sem nenhum
    `clearFlags`. Aviso de uma linha em Ajustes/Ajuda: usa mais
    bateria enquanto o app estiver aberto.
33. **Orçamentos-chave (240 dp).** Sessão pronta: arco y8–26,
    exercício y26–46, alvo y46–100, rótulo y100–112, reps
    y118–150, check y158–210 e palavra até ~230. Descanso: arco
    y8–26, exercício y26–46, anel de 116 dp y46–162, próxima
    y166–182, Pular y188–232. Histórico: arco y8–26, total
    y26–84, rótulo y84–98, pílulas y108–142, linhas a partir de
    y154. Menu: três faixas de 68 dp = 204 dp. Sincronizar: arco
    y8–26, ícone y30–94, palavra y100–128, status y134–152,
    Parar y162–234 (última sincronização pode rolar). Nenhuma
    linha encosta na curva; conteúdo longo rola com respiro
    lateral de 24–26 dp.

## Teclado em anel (v131)

Conceito aprovado ("Genial, faz o preview"): teclado numérico
circular de verdade, sem grade. 12 teclas redondas de 38 dp num
anel de raio 88 dp ao redor do centro dos 240 dp, ordem horária
1–9, 0, ⌫, vírgula/C; anel-guia verde sutil; borda externa das
teclas a 107 dp do centro (13 dp de preto até a curva). Centro com
rótulo pequeno, valor gigante e check verde de 44 dp. Miolo livre
de 138 dp. Vale para máquina, peso, repetições e corpo/cardio;
segurar ⌫ limpa, arrastar volta/cancela, coroa ajusta.

## Última vez, FC automática e calorias (v132)

Conceito aprovado com a correção "Não precisa do tente tantos
kilos": a home mostra só a pílula da última vez, sem sugestão.
`~/workspace/imagine_media/media-generation-edit-this-real-smartwatch-phot-0-7a698aa0-e17a-4505-9d90-1905d1135336.webp`
(menos a linha verde "Tente...").

34. **Pílula da última vez.** 196×28 dp na faixa y152–180
    (corda em y=180 ≈ 221 dp), `ÚLTIMA` apagado e pequeno +
    `20 kg · 3 séries · 15 reps` em destaque, valores separados
    por pontos. Toque aplica peso/séries/reps. Sem histórico:
    "Sem histórico" apagado, mesma altura. Ficha ativa ocupa a
    mesma faixa. Play desce para y184–232; primeira tela fecha
    em 232/240 dp.
35. **Voltar para a direita em tudo.** `SwipeBackLayout` embrulha
    toda tela via `presentScreen`; limiar de confirmação 52 dp,
    conteúdo segue o dedo, indicador "‹" na borda, rolagem
    vertical nunca é roubada.
36. **FC sem fricção.** Sensor liga no play, desliga no
    resumo/abandono; permissão pedida uma vez só e lembrada.
    Linha curta "♥ N bpm" na sessão/descanso com altura fixa
    (tela não pula). Resumo ganha pílulas `≈ N kcal` + tempo e
    linha "FC média · máx"; sem FC, "Sem FC" + tempo.

## Play inteiro, texto puro e anel na extremidade (v133)

37. **Orçamento com folga de verdade.** Primeira tela ≤230 dp
    por teste (`HomeLayout`): fecha em 221/240 dp, play de
    46 dp com 19 dp de preto abaixo. Orçamento de 233 dp
    (v132) cortava o play na curva no relógio e no preview —
    nunca mais fechar a primeira tela a menos de 10 dp da
    borda inferior.
38. **Última vez é só texto.** `18,5 kg · 3 × 15` apagado e
    centrado, sem fundo, sem rótulo, sem reticências; toque
    aplica. Sem histórico, "—" na mesma altura.
39. **Descanso abraça a borda.** Anel de progresso no perímetro
    (raio 114 dp, traço 5 dp), overlay fixo sem toque; centro
    livre só para os segundos gigantes.

## v134 — celular profissional + voltar garantido

Celular: 4 abas (Início/Máquinas/Grupos/Histórico), cards 20dp,
chips, FAB verde, placeholders desenhados (inicial do exercício),
gráficos Canvas (barras da semana, linha de progresso). Cadastro
de máquinas/grupos é a fonte da verdade no celular e sincroniza
ao relógio (Registry). Relógio: swipe-right back auditado nas 28
telas, lógica em SwipeLogic, sem exceções além de diálogos do
sistema e rolagem vertical já iniciada.

## v135 — Pratique pré-cadastrada

Semente `seed-maquinas.json` nos três APKs: 40 máquinas +
294 exercícios (125 vinculados, 169 sem número), nomes fiéis
com `...`, grupo inferido e editável, foto pendente (campo
pronto). `Registry.mergeSeed` só adiciona o que falta, nunca
sobrescreve o usuário. Celular busca em máquinas + exercícios;
relógio: número da máquina traz exercício/grupo, vários
exercícios abrem seletor rolável (swipe-back). Linhas EXERCISE
no backup/Bluetooth, retrocompatível.

## v136 — celular com o visual do mockup (imagens)

Paridade visual com o mockup aprovado: 42 imagens geradas
recortadas de folhas de contato (`phone/assets/img/maquina-NN.webp`,
360px, ~383 KB no total, só no APK do celular — relógio/preview
recebem apenas o seed). Mapa puro em `MachineImages`: 40 máquinas
numeradas + halteres (hero/grupo genérico) + esteira (Cardio).
Foto escolhida pelo Alberto sempre vence a imagem embutida.
Máquinas/exercícios/último treino/recorde/sessões usam a imagem da
máquina; grupos têm header com imagem representativa + degradê;
Início ganha hero com imagem. Emojis removidos: ícones vetoriais
desenhados em Canvas (`IconView`: casa, haltere, grade, relógio,
engrenagem, busca, chama, gráfico, troféu, coração). Cards 22dp,
tab bar/FAB/busca refinados, padding dos gráficos corrigido
(rótulos não cortam nas bordas).

## v137 — fidelidade ao mockup (celular)

Correções a partir das capturas reais do Alberto vs mockup:
chips sempre em uma linha (`setSingleLine`, fonte 11sp, padding
menor) — nunca mais "1 exer/cício" ou "45 ex/ercícios"; card de
máquina rebalanceado (miniatura 80dp, título 17sp). FAB de
62→52dp com margem 16dp e respiro inferior de rolagem, sem
cobrir último peso nem cards de grupo. Cartão de sincronização
enxuto no Início (só pílula de status + botões); modelo do
relógio, última sincronização e contagens técnicas foram para
Ajustes → Relógio. Passe de proporções nas 4 abas: títulos
28/29sp, cards 20dp, stats/hero/gráficos/tab bar mais compactos
e próximos do mockup, sem excesso de texto. Funcionalidade,
dados, imagens e sincronização intactos; relógio só bump.

## Home do celular igual ao mockup (v138)

Alberto mandou lado a lado a Home v137 e o mockup: "vamos começar
com a home, quero exatamente igual essa". A Home virou só o mockup:

- **Topo:** T verde itálico + TREINO à esquerda; avatar circular
  escuro com "A" à direita (toque abre Ajustes, como a engrenagem).
- **Data apagada, "Treino de hoje" grande, saudação por hora**
  ("Bom dia/Boa tarde/Boa noite, Alberto", sem emoji).
- **Pílula de sincronização** pequena e escura, alinhada à direita
  logo abaixo da saudação: ícone Bluetooth desenhado + estado curto
  ("Relógio sincronizado" em verde / "Sincronizando…" /
  "Relógio não encontrado" em tom avermelhado /
  "Relógio não sincronizado"). Toque sincroniza; **segurar** abre o
  menu Sincronizar / **Enviar ao relógio**. Nada de parágrafo de
  erro na Home — o detalhe continua em Ajustes → Relógio.
- **Removidos:** hero com imagem ("Sua academia, no pulso e no
  bolso"), cartão grande de sincronização com botões e a linha de
  chips (Sequência / séries no total / máquinas).
- **3 estatísticas** em cartões slate `#141A22` raio 16dp: ícone
  desenhado (barras / haltere / chama laranja), valor grande
  (milhares pt-BR, ex. 4.280) e rótulo apagado
  (séries / kg volume / kcal) — só o dia de hoje.
- **Esta semana:** título + faixa "14 — 20 dez" à direita, 7 barras
  arredondadas seg–dom (hoje verde vivo, dias com treino verde
  apagado, vazios tocos cinza curtos), iniciais S T Q Q S S D.
  Sem grade, sem valores e sem "máx.".
- **Último treino:** título + "Ver tudo ›" (Histórico), miniatura
  arredondada da máquina sem badge, "Exercício · Máquina N" em
  negrito, "18,5 kg · 3 × 15" apagado (agregado do último dia na
  máquina/exercício) e chevron verde; toque abre o Histórico.
  Sem histórico, o mesmo cartão mostra o estado vazio e o toque
  sincroniza.
- **Tab bar do mockup:** fundo preto, separador fino, aba ativa em
  verde com **sublinhado** curto (sem pílula cheia atrás), demais
  em cinza. Lógica pura em `HomeLogic` (saudação, milhares, faixa
  e barras da semana, estado da pílula, último treino), testada.
- Máquinas/Grupos/Histórico/Ajustes inalterados da v137; relógio e
  preview só bump de versão.

## v139 — detalhe da máquina, grupos anatômicos, home chamativa

A partir das capturas da v138: tocar num card de máquina abre o
**detalhe da máquina** (header com imagem grande, badge, grupo,
último peso e a lista de exercícios vinculados com grupo e último
registro; tocar num exercício abre o detalhe dele com séries/
recorde/volume e histórico). Editar continua a um toque: **lápis**
desenhado no card e no header do detalhe abre o formulário. Chips
do card foram para linha própria de largura total — "45 exercícios"
nunca mais trunca. Grupos ganharam **imagens anatômicas**
(`img/grupo-*.webp`, 9 tiles recortados de folha 3×3: músculo do
grupo em verde sobre corpo escuro; fallback halteres) em header
mais alto. Home mantém a estrutura exata da v138, mais chamativa
como o mockup: degradês verdes nos cartões de estatística/semana/
último treino, ícones em círculo com degradê (barras/haltere/chama),
logo com degradê, pílula sincronizada em verde tintado, barras da
semana mais estreitas com degradê e linha de base (dias vazios são
tocos retangulares, não círculos), miniatura do último treino
maior e ícones da tab bar maiores. Dados/cadastro/sincronização
intactos; relógio/preview só bump.

## v140 — Histórico/Progresso igual ao mockup

Alberto comparou o Histórico v139 com o mockup: "melhore
drasticamente a tela de histórico, quero algo exatamente igual ao
mock com todos os detalhes". A aba virou o mockup: título
**Progresso** + subtítulo + **calendário** em círculo no canto
(abre histórico detalhado, gráficos, relatórios, conquistas e
backup — o cartão "Detalhes e relatórios" saiu do fluxo).
**Seletor de exercício** com miniatura, nome e ⌄ (padrão: mais
treinado, ex. Pulldown; opções Todos + exercícios reais com nº de
séries) e **segmentado 4S/12S/1A** à direita. Gráfico **Volume
por semana** (kg) com eixo Y rotulado (0/2k/4k..., teto redondo),
grade, linha verde com brilho, pontos, área em degradê e eixo X
S1..Sn, filtrado por exercício+período com dados reais. **Recorde**
com troféu em círculo verde, "60 kg ↑ +10 kg" (delta vs maior peso
anterior) e data à direita. **Sessões recentes** (3) com tile de
ícone (haltere/coração/gráfico), "16 dez 2026",
"Pulldown · 4 × 8", kcal e ♥ bpm à direita (volume como reserva
sem kcal); toque abre o detalhe da sessão. Lógica pura nova
`ProgressLogic` (filtro/período/eixo/recorde/sessões), testada
(62 verificações novas; 1.990 no total).
Relógio/preview só bump.

## v141 — Máquinas igual ao mockup, pessoa treinando nas fotos

Alberto lado a lado: Máquinas v140 vs mockup. A aba virou o
mockup: título 32sp + "40 cadastradas · 294 exercícios", **⋯**
em círculo escuro de 40dp no canto (menu com cadastrar
máquina/grupo, importar CSV/backup/seed e ver grupos). Busca
em barra slate raio 16 com **lupa dentro** à esquerda, hint
"Buscar máquina..." e **sliders desenhados** à direita abrindo
o **filtro por grupo** (lista com "Todos os grupos"; combina
com a busca, chip "Grupo: X ✕" limpa, sliders verdes quando
filtrado; a tela de um grupo em Grupos não herda busca/filtro
da aba e voltar do card respeita a origem). Card raio 22,
padding 12, respiro lateral da página 16: **foto 96dp** raio
16 com badge verde do número (15sp), nome 18sp, **um chip**
de grupo (contagem de exercícios só no detalhe, onde já
estava), peso 17sp em negrito + "último peso" apagado +
chevron à direita, alinhados à base da foto como no mockup.
**Lápis** continua (v139), pequeno e discreto: ícone apagado
de 16dp sem círculo, no canto superior direito. FAB 56dp com
respiro de 18dp (compartilhado com Grupos); tab bar do mockup
desde a v138, sem mudança.

Imagens: as 40 máquinas + halteres + esteira ganharam **foto
realista com pessoa treinando** (folhas de contato 5×2 novas,
recorte 4:5 centrado no atleta, 480×600 WebP q72, ~19 KB
cada; 51 arquivos com os grupos anatômicos = 957 KB, só no
celular). Mapa conferido tile a tile em
`crop-imagens-v141.py`: folha 1 = 01–11, folha 2 = 12–16 +
18/19/20/22/23, folha 3 = 24–28 + 30–34, folha 4 = 35–38 +
40/43/44/45 + halteres/esteira. Sem tile próprio, **17**
espelha a 15 e **21** espelha a 20 (precedente da v136, que
já duplicava 15/17 e 19/20). Foto do Alberto segue vencendo.
Dados/sincronização intactos; relógio/preview só bump.

## v142 — imagens só do aparelho, chip/peso visíveis

Alberto sobre a v141: "não ficaram boas as imagens. antes estava
até melhor. mas o layout ficou bacana. só faça outras imagens que
foque bem no aparelho. talvez até sem alguém nele. mas deixe o
aparelho realista". As 40 máquinas + halteres + esteira ganharam
**foto realista só do aparelho, sem pessoa**, aparelho grande e
centralizado (folhas de contato 5×2 novas, mesmo mapa da v141,
recorte 4:5 apertado no aparelho, 480×600 WebP q72, script
`crop-imagens-v142.py`; 51 imagens com os grupos = 886 KB, só no
celular). 17/21 seguem espelho de 15/20. Foto do Alberto vence.

Correção do print dele: no card de máquina o chip do grupo e o
"último peso" ficavam cortados/invisíveis — a coluna do texto tinha
altura fixa de 96dp e, com título de 2 linhas, a linha de baixo
estourava. Agora a coluna tem altura livre (mínimo 96dp), chip
13sp, peso 18sp e rótulo 12sp, sempre visíveis como no mockup.
Layout da v141 mantido; relógio/preview só bump.

## v143 — fotos reais dos aparelhos

Imagens geradas alucinavam (Alberto, 2026-12-16). As 40 máquinas +
halteres + esteira agora usam **fotos reais de produto** obtidas via
busca de imagens (script `buscar-fotos-reais-v143.py`), recortadas
4:5 480×600 WebP q72, aparelho centrado, sem pessoa. Proveniência
em `phone/assets/img/FONTES.md` (uso pessoal). Foto do Alberto
continua vencendo a embutida. Grupos anatômicos seguem gerados.

## v144 — peso por exercício

Última vez/sugestão/progressão são do exercício (máquina+nome),
nunca da máquina inteira. No relógio, o seletor de exercício
lista só os exercícios da máquina selecionada (+ Digitar, que
cadastra nela) e escolher preenche peso/reps/séries dele. No
celular, o peso do card/detalhe vem rotulado com o exercício
("último · Pulldown") e o detalhe da máquina permite cadastrar/
editar exercício (nome/grupo) com lápis por linha. Exercícios
sincronizam nos dois sentidos via linhas EXERCISE| no backup
Bluetooth (correção: o parser as rejeitava).

## v145 — reauditoria do voltar arrastando (todas as telas)

Pedido do Alberto: "revise novamente se todas as telas estão com
a função de voltar ao arrastar". Auditoria exaustiva do código:
toda tela nasce em `presentScreen`, que embrulha o conteúdo em
`SwipeBackLayout`; `setContentView` só existe em
`presentScreen`/`navigateBack`/`returnToMain`, sempre com View
já embrulhada (cache reusado passa por `prepareCachedView`, que
reembrulha se preciso). Não há `AlertDialog` no relógio; os
únicos diálogos são do sistema (permissão Bluetooth/FC, voz,
teclado do EditText em exercício personalizado/ficha/diário),
onde o voltar é do próprio sistema. Inventário em
`SwipeLogic.SCREENS`, conferido por teste que lê o
`MainActivity.java` e falha se surgir tela fora da lista.

| Tela (id) | Arrastar p/ voltar |
|---|---|
| Home (`main`) | raiz — não sai do app |
| Teclado em anel máquina/peso/reps (`keypad`) | sim, cancela |
| Teclado em anel corpo/cardio (`numberInput`) | sim, cancela |
| Histórico de hoje (`history`) | sim |
| Exercícios da máquina (`exercisePicker`) | sim |
| Exercício personalizado (`exerciseCustom`) | sim |
| Série/descanso (`setSession`) | sim, abandona condução |
| Resumo da série (`setDone`) | sim |
| Resumo semanal (`weekly`) | sim |
| Dias anteriores (`days`) / detalhe do dia (`day`) | sim |
| Recordes (`records`) | sim |
| RPE (`rpe`) / grupo muscular (`muscle`) | sim |
| Fichas (`plans`) / nova ficha (`newPlan`) / detalhe (`planDetail`) | sim |
| Mais funções (`more`) / músculos (`muscles`) | sim |
| Corpo e cardio (`body`) / coração (`heart`) | sim |
| Metas (`goals`) / mensal (`monthly`) | sim |
| Ajustes (`settings`) / sincronizar (`sync`) | sim |
| Relatórios/Inteligência/Conquistas/Saúde/Plano/Ajuda (`report`) | sim |
| Favoritos e recentes (`favorites`) / diário (`diary`) | sim |

28 telas: 27 com voltar arrastando + home raiz. Gesto: borda
esquerda (30 dp) com limiar curto ou arrasto horizontal
dominante em qualquer ponto; confirma com 52 dp ou flick;
rolagem vertical nunca é roubada (ScrollView); segundo dedo
cancela; conteúdo segue o dedo com indicador "‹".

Correções da reauditoria: (1) flick usa a velocidade recente
do dedo, não a média desde o toque — segurar, pensar e soltar
rápido agora confirma; (2) começo diagonal sem dominância
vertical clara não mata mais o gesto em telas roláveis;
(3) toque durante a animação de saída é bloqueado, para não
abrir tela nova que o voltar pendente desempilharia;
(4) sair da janela cancela/restaura arrasto e animação, para a
View em cache nunca voltar deslocada ou bloqueada. Celular:
voltar do sistema consistente (tela secundária volta um nível
pelo mesmo caminho do botão na tela; aba raiz sai pelo
sistema; diálogos são do sistema). Sem mudança de dados.

## v146 — voltar arrastando de qualquer ponto da tela

Pedido do Alberto: o gesto funcionava, mas ele tinha que clicar
bem no canto; queria arrastar em qualquer lugar e já voltar.
Causa: o ScrollView pede `requestDisallowInterceptTouchEvent`
assim que o dedo se move e o Android para de chamar o
`onInterceptTouchEvent` do pai — no meio da tela (sobre lista/
botão) o arrasto morria antes de travar; na borda, sem
ScrollView embaixo, pegava. Somava-se o limiar maior fora da
borda (1,6× o touchSlop do aparelho).

Correção: `SwipeBackLayout` ignora o pedido de não-interceptar
(seguro: só intercepta com movimento horizontal dominante;
rolagem vertical recebe todos os MOVEs e nunca é roubada) e os
limiares viraram fixos e iguais em qualquer ponto — trava de
direção com 10 dp (dx > 1,2×|dy|), confirmação com 40 dp ou
flick, conteúdo seguindo o dedo desde a trava. Toque sem
movimento continua clique; long-press parado (⌫) continua;
arrastar a partir de uma tecla do anel volta/cancela. Home
raiz: arrastar não faz nada. Sem mudança de dados.

## v147 — voltar arrastando para a esquerda

O Wear OS reserva o arrastar para a direita como gesto do
sistema para sair do app; no relógio do Alberto ele ganhava a
disputa e a v146 não resolveu. Escolha dele: voltar arrastando
para a **esquerda**, de qualquer ponto da tela, mesmos limiares
da v146 (trava 10 dp com dominância 1,2×, confirma 40 dp ou
flick pela velocidade recente, agora com sinal negativo).
Conteúdo segue o dedo para a esquerda, indicador "›" na borda
direita, animação de saída para a esquerda. Direita não faz nada
no app; rolagem vertical/toque/long-press intactos; home raiz
não reage. Decisões em `SwipeLogic` (dx negativo), testes
espelhados em `SwipeLogicTest`.

## v148 — opções redondas, menos telas, ajustes fora da home

Pedido do Alberto a partir de dois prints da v147 (abaixo da
dobra cortado na curva — "Volume 277,5 kg · 1RM est. 27,8" —
botão azul Exercício, linha redundante "Sem RPE · Normal" e a
lista azul Fichas/Favoritos/Recordes/Mais): "refazer essa tela
boa para o layout circular", remover Fichas, Favoritos,
Recordes e Mais com tudo dentro deles, e tirar os Ajustes da
home (ele associava o arrastar na home à tela de ajustes).
Conceito de opções aprovado por imagem; ao aprovar, ele pediu
"legal colocar o volume também".

### Opções (abaixo da dobra, conceito aprovado)

Bloco desenhado para o círculo, larguras por linha como a home
(sem respiro lateral fixo), preto generoso, verde só nos
detalhes:

```
          O P Ç Õ E S        (arco, ArcTextView)
              ─              (tracinho verde)
           Abdômen           (nome grande, toque troca)
   Volume 277,5 kg · 1RM 27,8 kg
              ─
      [   RPE   ] [ Normal ] (pílulas finas 88×40)
           [  Core  ]        (pílula fina 132×40)
```

- Título **OPÇÕES** em arco (`ArcTextView`, 12 sp, branco),
  tracinhos verdes acima/abaixo como no conceito.
- **Nome do exercício grande e centrado** (34 sp p/ nome curto,
  encolhe por faixas via `ValueText.optionsExerciseSizeSp`,
  largura útil 204 dp): o próprio nome é o alvo de toque e
  abre o seletor de exercício — saiu o botão azul "Exercício".
  Atualizado no lugar pelo `refresh()`, sem reconstruir a tela.
- **Volume logo abaixo do nome** (pedido dele): linha curta
  "Volume X kg · 1RM Y kg" (sem "est.") com fonte pelo
  comprimento (`ValueText.volumeLineSizeSp`): nunca corta na
  curva como no print da v147.
- **RPE + técnica** em duas pílulas finas lado a lado
  (88×40 dp, fundo escuro, contorno sutil; técnica com o
  contorno verde do conceito, RPE ganha contorno verde quando
  escolhido). Mesmas ações de antes (seletor de RPE; técnica
  alterna Normal/Drop set/Bi-set/Até a falha no lugar).
- **Grupo** numa pílula fina centrada (132×40 dp, toque troca).
- Saíram a linha redundante "Sem RPE · Normal" e todo o visual
  de botão de lista azul desta seção.

### Remoções no relógio (dados preservados)

Saíram da navegação e do código do relógio: **Fichas** (lista,
nova ficha, detalhe e condução guiada — inclusive o banner da
home e o avanço automático entre itens), **Favoritos**,
**Recordes** e **Mais** com tudo dentro dele (Inteligência,
Conquistas, Relatórios, Saúde, Diário, Plano gerado, voz,
Corpo e cardio, Coração, Músculos, Metas e calendário,
Relatório mensal e Ajuda). O teclado numérico genérico
(`numberInput`, só usado por Corpo) saiu junto; o teclado em
anel da home fica.

Nada de dados foi apagado: séries, corpo/cardio, diário,
metas, lembrete e a pref `plans` continuam guardados e
viajando no backup Bluetooth nos dois sentidos
(`loadPlans`/`savePlans` ficam só para a sincronização;
`Features`/`Advanced`/`Stats` intactos, o celular continua
com Recordes etc.). A ficha guiada ativa era estado só em
memória (nunca persistido): ao atualizar, ela simplesmente
não existe mais — home e sessão não quebram, e a meta de
séries volta a ser só a pílula SÉRIES. A FC automática da
sessão (liga no play, desliga no resumo, calorias) fica; só a
tela Coração saiu. Um lembrete de treino já ligado continua
agendado ao abrir o app (a tela de metas saiu; a pref é
preservada). O aviso de recorde pessoal ao salvar a série
fica (não é a tela Recordes).

### Ajustes fora da home

O item **Ajustes** saiu do menu da home (o losango vira
Histórico no topo + Resumo/Sincronizar no meio, equilibrado
para o círculo) e a home continua raiz: arrastar para a
esquerda nela não faz nada (v147). Ajustes continua acessível
**fora da home**: Menu → **Sincronizar** → pílula discreta
**Ajustes** embaixo do Parar. Ao abrir Ajustes o servidor
Bluetooth para; voltar para Sincronizar religa o servidor
(`navigateBack`). Escolha documentada aqui: Sincronizar é a
tela "de sistema" que restou no menu, então ela abriga os
Ajustes sem poluir a home.

### Inventário de telas (14)

| Tela (id) | Arrastar p/ voltar |
|---|---|
| Home (`main`) | raiz — não sai do app, não abre nada |
| Teclado em anel máquina/peso/reps (`keypad`) | sim, cancela |
| Histórico de hoje (`history`) | sim |
| Exercícios da máquina (`exercisePicker`) | sim |
| Exercício personalizado (`exerciseCustom`) | sim |
| Série/descanso (`setSession`) | sim, abandona condução |
| Resumo da série (`setDone`) | sim |
| Resumo semanal (`weekly`) | sim |
| Dias anteriores (`days`) / detalhe do dia (`day`) | sim |
| RPE (`rpe`) / grupo muscular (`muscle`) | sim |
| Ajustes (`settings`, via Sincronizar) / sincronizar (`sync`) | sim |

`SwipeLogic.SCREENS` atualizado e o `SwipeLogicTest` agora
também falha se alguma tela/método/rótulo removido voltar, se
Ajustes voltar ao menu da home, ou se a home deixar de ser
raiz. Descanso só entre séries, tela sempre ligada e
sincronização só por Bluetooth intactos. Celular: só bump de
versão (Recordes etc. continuam lá). Testes JVM: **2.130
verificações** (SwipeLogic 143, ValueText 49).

## v149 — Opções e Menu por gesto, exatamente como o mock

A partir das fotos da v148 (nome cortado com reticências,
pílulas encostando na curva, menu desequilibrado sem Ajustes),
Alberto aprovou um mock novo das duas telas e pediu a
navegação por gestos — com correção dele no meio do caminho:
na **home, arrastar para cima abre Opções e arrastar para a
esquerda abre o Menu**; arrastar para a **direita na home
continua sendo sair do app** (gesto do sistema, nunca
interceptado). Nas telas internas (Opções, Menu e todas as
outras), arrastar para a esquerda continua voltando uma tela.
Opções e Menu **só existem por esses gestos**: saíram da
rolagem da home, que virou uma tela só, sem rolagem.

### Opções (mock)

Título **OPÇÕES** em arco branco com **arco verde fino**
embaixo, **nome do exercício em duas linhas** centradas
(toque troca; nome longo encolhe por faixas, sem reticências
— "EXTENSAO DE TRONCO NO BANCO ROMANO" da foto cabe inteiro),
**divisor fino com centro verde**, linha **Volume · 1RM**,
pílulas **RPE** (ícone medidor) e **Normal**/técnica (ícone
check) só com contorno sobre fundo quase preto — técnica com
contorno verde, RPE ganha contorno verde quando escolhido — e
pílula do **grupo** com ícone de pessoa, contorno verde e
fundo verde-escuro. Orçamento fechado em 198 dp
(`HomeLayout.optionsDp`, testado contra a corda do círculo):
nada corta na curva e sobra preto embaixo, como no mock.
Seletores de RPE/grupo voltam para Opções (não mais p/ home).

### Menu (mock)

Título **MENU** em arco com arco verde e o **diamante** de
ícones só com contorno: **Histórico** no topo, **Resumo** à
esquerda, **Sincronizar** à direita com contorno e ícone
verdes (ícone de sincronizar do mock, não mais Bluetooth
preenchido) e **Ajustes** embaixo — Ajustes **voltou ao Menu**
a pedido do Alberto ("ele é importante"); a pílula de Ajustes
dentro de Sincronizar (v148) saiu. Orçamento 213 dp
(`HomeLayout.menuDp`, testado), sem rolagem.

### Gestos

`SwipeBackLayout` generalizado: fora da home, esquerda volta
(v147); na home, cima abre Opções e esquerda abre o Menu,
com o conteúdo seguindo o dedo, indicador na borda e entrada
animada seguindo a direção do gesto (Opções de baixo, Menu da
direita). Mesmos limiares (trava 10 dp, confirma 40 dp ou
flick), de qualquer ponto da tela, toque continua clique.
Decisões puras em `SwipeLogic.homeGesture/shouldFinishHome`.
Sem `windowSwipeToDismiss`: o gesto de sair do sistema fica
intacto. Inventário: **16 telas** (`options` e `menu` novas),
todas nascendo em `presentScreen`. Testes JVM: **2.169
verificações** (SwipeLogic 170, HomeLayout 22, ValueText 50).
Celular: só bump de versão.

## v150 — Nome da máquina na home; Opções volta arrastando p/ baixo

Dois ajustes do Alberto sobre a v149 ("ficou top!"):

- **Home só com o nome da máquina.** Abaixo do arco
  "MÁQUINA N", a home mostrava o nome do exercício; agora
  mostra o **nome da máquina do cadastro**
  (`Registry.Machine.exercise`, ex.: "Banco Romano" na
  máquina 3), sem cadastro cai p/ "Máquina N" apagado. O
  exercício continua em Opções e na sessão, e o toque no
  topo segue digitando o número da máquina (com escolha do
  exercício ao confirmar). Largura do nome 132→160 dp (a
  corda do círculo naquela altura é ~167 dp), fonte encolhe
  por faixas como antes.
- **Opções: arrastar p/ baixo volta p/ a home** — inverso do
  gesto que abriu Opções (cima na home). Qualquer ponto da
  tela, trava 10 dp, confirma 40 dp ou flick, conteúdo
  seguindo o dedo p/ baixo com indicador "⌃" na borda de
  cima; Opções não rola, sem conflito. Arrastar p/ esquerda
  continua voltando uma tela; Menu segue só com esquerda
  (direita é sair do app, do sistema). Decisões puras em
  `SwipeLogic.shouldCommitDown/shouldFinishDown`.

Testes JVM: **2.190 verificações** (SwipeLogic 191).
Celular: só bump de versão.
