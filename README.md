# Treino — Galaxy Watch 7 + celular

> **v125: o projeto foi renomeado de Treino Calc para Treino**
> (nome óbvio, pedido do Alberto). Pacote, chave, UUIDs de Bluetooth e
> formatos de dados NÃO mudaram — instala por cima preservando tudo.
> Seções históricas abaixo mantêm os nomes de arquivo da época.

Calculadora/registro de treino para Wear OS, em português, com app
companheiro para o celular. Pacote `com.alberto.treinocalc`, standalone no
relógio, sem dependências externas (build manual, sem Gradle).

## Arquivos

| Arquivo | versionCode | versionName | Conteúdo |
|---|---|---|---|
| `TreinoCalc-v3.apk` | 3 | 2.0 | Versão 3 (exercício + timer) |
| `TreinoCalc-v4.apk` | 4 | 2.5 | Versões 3 + 4 |
| `TreinoCalc-v5.apk` | 5 | 3.0 | Versões 3 + 4 + 5 (painel/backup) |
| `TreinoCalc-relogio-v20.apk` | 20 | 6.5 | **Final relógio: versões 6–20** |
| `TreinoCalc-celular-v20.apk` | 20 | 6.5 | **App do celular (v12+v16, bump v20)** |

Mapeamento: as versões 6–15 do roteiro foram implementadas de uma vez num
APK final `versionCode 15 / versionName 6.0`; a versão 16
(sincronização automática + nova UI do celular) subiu para
`versionCode 16 / versionName 6.1`; a v17 foi só bump de versão
(6.2, mesmo código da v16); e a v18 (descanso entre repetições) é
`versionCode 18 / versionName 6.3` nos dois APKs; a v19 (só descanso
entre repetições — timer entre séries removido) é
`versionCode 19 / versionName 6.4` nos dois APKs; e a v20 (botão único
"Iniciar série" + seletor de descanso corrigido) é
`versionCode 20 / versionName 6.5` nos dois APKs. Não há APKs
intermediários v6–v14 separados; o `TreinoCalc-v5.apk` ficou guardado
como ponto de retorno. Os builds geram automaticamente as cópias com
versão no nome (`TreinoCalc-relogio-vNN.apk` /
`TreinoCalc-celular-vNN.apk`) — entregue sempre esses arquivos.

Todos assinados com a mesma chave (`debug.keystore`, mesmo certificado das
versões já instaladas): o APK do relógio instala por cima **preservando os
dados**, e formatos antigos (v1–v5) continuam carregando e exportando.

## Funções por versão

### Base (v1–v5)
- Máquina, peso (kg) e repetições com teclado estilo calculadora e
  steppers; volume da série e 1RM estimado (Epley) ao vivo.
- Exercício (lista rápida + digitar outro, lembrado por máquina),
  resumo semanal, dias anteriores, recordes. (O timer de descanso
  entre séries das versões antigas foi removido na v19.)
- Exportar p/ celular pelo Wi-Fi: painel com gráficos, CSV, backup e
  restauração com mescla sem duplicar.

### Versão 6 — fichas de treino
- **Fichas A / B / C** prontas (editáveis) e **Nova ficha**.
- Na ficha: adicionar o exercício atual da tela principal (com séries ×
  reps de meta), apagar item, excluir ficha.
- **Iniciar ficha guiada**: preenche máquina/exercício/reps (e peso pela
  sugestão), mostra item e série atual na tela principal e avança sozinho
  ao salvar as séries da meta, até concluir a ficha.

### Versão 7 — progressão inteligente
- Sugestão na tela principal com base no último treino da máquina/exercício:
  bateu a meta de reps → **+2,5 kg**; não bateu → repetir o peso mirando
  **+1 rep**; RPE ≥ 9,5 → consolidar o mesmo peso/reps. Regras simples e
  transparentes, testadas na JVM.

### Versão 8 — esforço e técnicas
- **RPE** 6–10 (com RIR equivalente) opcional por série.
- **Técnica**: Normal, Drop set, Bi-set ou Até a falha (toque para trocar).
- Gravado na série e exportado no CSV/backup/JSON. Séries antigas ficam
  com esses campos vazios.

### Versão 9 — grupos musculares
- Grupo automático pelo exercício (peito, costas, pernas, ombros, bíceps,
  tríceps, panturrilha, abdômen, outro), trocável tocando em
  **Grupo muscular** na tela principal (fica lembrado por exercício).
- **Mais funções → Músculos da semana**: volume e % por grupo.
- Grupo também vai no CSV, no painel e no JSON.

### Versão 10 — corpo e cardio
- **Mais funções → Corpo e cardio**: peso corporal, cintura e braço por dia.
- Cardio: tipo (esteira, bike, caminhada, corrida, elíptico, outro),
  minutos, distância km e kcal opcionais.
- Exportação: `corpo-cardio.csv` no painel, seções no backup e no JSON.

### Versão 11 — coração
- **Mais funções → Coração (FC)**: sensor de frequência cardíaca do relógio
  (permissão de sensores pedida na hora; se negar ou o sensor não estiver
  disponível, o resto do app funciona normal).
- Mostra bpm atual, zona, média/máxima e kcal/min **estimado** (fórmula
  documentada no código, usando seu peso corporal registrado ou 80 kg).
- Com o sensor ligado, FC média/máxima entram na próxima série salva.
  Sensor desliga ao sair da tela/app (bateria).

### Versão 12 — app companheiro no celular
- `TreinoCalc-celular.apk`: instala direto no S25 Ultra (permitir
  instalação pelo navegador/arquivos). Mesmo pacote e mesma chave do
  relógio — são aparelhos diferentes, então não conflita.
- **Sincronizar**: abra **Exportar p/ celular** no relógio, digite o IP no
  app do celular (mesmo Wi-Fi) e toque em sincronizar. Ele busca
  `/dados.json` do relógio e mescla sem duplicar.
- Importar CSV/backup por arquivo, painel com gráficos offline, resumo
  semanal, histórico e compartilhar CSV/backup.
- Limitação honesta: sincronização **manual por IP** (sem Data Layer
  automático, porque o build é manual e sem dependências do Google).
  Detalhes em `phone/README-celular.md`.

### Versão 13 — metas e constância
- **Mais funções → Metas e calendário**: meta de dias/semana e de
  séries/semana, progresso da semana, sequência de dias e calendário do
  mês (● = treinou).
- Lembrete opcional por notificação nos dias/hora escolhidos (permissão de
  notificações pedida ao ligar; reagenda após reiniciar o relógio).

### Versão 14 — relatórios
- **Mais funções → Relatório mensal**: volume/séries/dias do mês,
  comparação com o mês anterior e maior peso por exercício.
- No painel de exportação: **Baixar relatório PDF** (PDF gerado no próprio
  relógio, sem internet) e seção mensal no painel.

### Versão 15 — polimento
- **Registro rápido**: atalho do app (pressionar o ícone / atalhos do
  sistema, onde o Wear OS mostrar) abre direto pronto para salvar.
- **Ajustes**: cor de destaque (verde/azul/laranja/roxo) e fonte grande.
- Bateria: tela acesa só na sessão entre reps/exportação; sensor e
  servidor param ao sair.
- **Tile/complicação**: não implementado. A API oficial de Tiles exige
  várias bibliotecas AndroidX (tiles + protolayout + transitivas
  Kotlin/Guava/protobuf e mescla de recursos), incompatível com este build
  manual sem dependências sem risco de quebrar o app. O fallback entregue é
  o atalho de registro rápido. Nada foi fingido.

### Versão 16 — sincronização automática + nova UI do celular
- **Relógio**: tela renomeada para **Sincronizar / Exportar**, com passo a
  passo e status ("Aguardando celular...", "Celular encontrou o relógio ✓",
  "Sincronizado ✓"). Novo endpoint leve `GET /ping` (também
  `/treinocalc.json`) com identificação do app, versão, modelo, nº de
  séries/dias e última série — é ele que permite ao celular reconhecer o
  relógio na rede. `POST /restaurar.json` aceita o backup em corpo puro e
  responde em JSON (envio de volta a partir do app do celular). O servidor
  continua ativo só com essa tela aberta (bateria).
- **Celular**: um toque em **Sincronizar** procura o relógio sozinho —
  primeiro o último IP conhecido, depois varredura paralela da sub-rede
  local (porta 8765, `/ping`), com uma nova tentativa se não achar.
  Também tenta sincronizar ao abrir o app (no máximo a cada 5 minutos,
  sem erro chamativo se o relógio não estiver com a tela aberta).
  O IP encontrado fica lembrado; digitar IP virou só fallback em
  **Ajustes → Conexão manual (avançado)**.
- **Enviar de volta ao relógio**: mescla os dados do celular no relógio
  pelo `/restaurar.json`, sem apagar nem duplicar.
- **Nova UI do celular** em abas — **Início** (cartão do relógio com
  status/última sincronização, estatísticas, resumo da semana, séries
  recentes), **Histórico** (agrupado por dia, com busca e chips de
  grupo/RPE/técnica/FC), **Gráficos** (barras nativas em Canvas: volume
  por dia/semana, maior peso por exercício, recordes) e **Ajustes**
  (IP manual, importar/compartilhar, sobre). Tema escuro com cartões
  arredondados, estados vazios e feedback de progresso/erro em pt-BR.
  Dados salvos no celular continuam no mesmo formato (nada se perde).

### Versão 18 — descanso entre repetições
Pedido do Alberto: contar **apenas o descanso entre uma repetição e
outra**, tocando após cada rep. O tempo de execução da repetição
**não** é cronometrado.
- Botão **Descanso entre repetições** na tela principal. Na tela de preparo:
  meta de reps (padrão = última meta / campo Repetições) e descanso
  por rep de **5/10/15/20/30s** (escolha lembrada).
- Fluxo: tela "Rep X de Y — Faça a repetição (sem cronômetro)" com
  botão gigante **Fiz 1 rep ✓**. Ao tocar, conta só o descanso com
  números grandes; no fim vibra curto (duas vezes) e volta para a
  próxima rep. **Pular descanso** (botão ou tocar no número),
  **Desfazer última rep**, **Encerrar série** (falha antes da meta) e
  **Cancelar** estão na tela.
- Na última rep não há descanso: vai direto para "Série completa!"
  (vibração longa), com **Salvar série** (usa máquina/exercício/peso/
  RPE/técnica/FC atuais e reps = reps feitas), **Continuar reps**
  (além da meta, sem meta)
  e **Descartar sem salvar**.
- Tela acesa só durante a sessão; sair/voltar encerra a contagem.
  Nenhuma mudança no formato dos dados.

### Versão 19 — só descanso entre repetições
Pedido do Alberto: "Eu só quero descanso entre repetições".
- O timer de descanso **entre séries foi removido por completo**:
  sem seletor Off/60/90/120s na tela principal, sem banner, sem tela
  de contagem entre séries e sem notificação de descanso.
- Salvar uma série (normal ou ao fim da sessão entre reps) **não
  inicia timer nenhum**.
- O único descanso do app é o **Descanso entre repetições** da v18,
  inalterado: 5/10/15/20/30s, toque "Fiz 1 rep", estado pronto sem
  cronômetro, vibração, pular/desfazer/encerrar/continuar/salvar/descartar.
- Lembretes de treino (v13) continuam — eles não são timer de descanso.
- Celular: só bump de versão (19 / 6.4), sem mudança funcional.

### Versão 20 — botão único "Iniciar série" + seletor de descanso corrigido
Pedido do Alberto: remover os botões "Salvar série" e "Descanso entre
repetições" da tela principal e deixar apenas um de iniciar série;
dentro da série, resolver o erro de UI dos botões de tempo de descanso.
- **Tela principal**: um único botão de ação, **▶ Iniciar série**, que
  abre a sessão com máquina/exercício/peso/reps atuais. Salvar acontece
  dentro da sessão: ao completar a meta ou encerrar antes (falha), a
  tela "Série completa!" oferece **Salvar série** com as reps realmente
  feitas, **Continuar reps** e **Descartar sem salvar**. Não há outro
  caminho de salvar na tela principal. A ficha guiada continua avançando
  ao salvar pela sessão.
- **Seletor de tempos corrigido**: antes os 5 tempos (5/10/15/20/30s)
  ficavam numa linha só e eram cortados/espremidos nas bordas da tela
  redonda. Agora são chips grandes em 2 linhas (3 + 2), altura de 60dp,
  fonte maior, selecionado em destaque com ✓ e respiro seguro das
  bordas. A meta de reps mantém steppers grandes −1/+1.
- **Durante a série** (estado pronto, entre reps) dá para trocar o
  descanso com stepper grande "− descanso / + descanso" (5–30s), sem
  sair da sessão; vale já para o próximo descanso e fica lembrado.
- Fluxo entre reps inalterado: READY sem cronômetro, "Fiz 1 rep",
  contagem só do descanso, vibração, pular/desfazer/encerrar/continuar.
- Celular: só bump de versão (20 / 6.5), sem mudança funcional.

## Permissões (relógio)

- `INTERNET` + `ACCESS_NETWORK_STATE`: servidor local de exportação, só com
  a tela de exportação aberta.
- `VIBRATE`: fim do descanso entre repetições e série completa.
- `BODY_SENSORS`: frequência cardíaca (v11), pedida em tempo de execução.
- `POST_NOTIFICATIONS`: lembrete de treino (v13).
- `RECEIVE_BOOT_COMPLETED`: reagendar o lembrete após reiniciar.

## Instalar / atualizar o relógio (Bugjaeger)

1. Baixe o `TreinoCalc-relogio-v20.apk` novo para o celular.
2. Relógio e celular no **mesmo Wi-Fi**; no relógio, ative **Depuração ADB**
   e **Depuração sem fio** (pareamento com o Bugjaeger já feito).
3. No Bugjaeger, conecte com IP + **porta de conexão** da tela de depuração
   sem fio (diferente da porta de pareamento).
4. Aba **Packages** → `+` → **Select APK File** → APK novo. Instala por
   cima, **dados preservados**.
5. Desligue a depuração no relógio depois (bateria/segurança).

## Instalar o app do celular

Baixe `TreinoCalc-celular-v20.apk` no S25 Ultra, abra o arquivo e permita a
instalação quando o Android perguntar (instala por cima da versão
anterior, dados preservados). Para sincronizar: mesmo Wi-Fi,
**Sincronizar / Exportar** aberto no relógio e um toque em
**Sincronizar com o relógio** no celular — ele procura o relógio sozinho.

## Exportar / painel / backup / sincronizar

1. Mesmo Wi-Fi, Wi-Fi do relógio ligado.
2. No relógio: **Sincronizar / Exportar** e deixe a tela aberta.
3. No app do celular: **Sincronizar com o relógio**. Ele encontra o
   relógio na rede (`/ping`), baixa `/dados.json` e mescla sem duplicar.
   Abrir o app também tenta sincronizar (cooldown de 5 min).
4. Opcional: **Enviar de volta ao relógio** mescla os dados do celular
   no relógio (`POST /restaurar.json`).
5. Pelo endereço `http://IP:8765/` no navegador continua o painel com
   gráficos e downloads (`treino.csv`, `corpo-cardio.csv`,
   `relatorio.pdf`, backup e restauração).
6. Toque em **Parar** no relógio ao terminar.

CSV de séries:
`data;hora;maquina;exercicio;grupo_muscular;peso_kg;repeticoes;volume_kg;rpe;tecnica;fc_media;fc_maxima`
(ponto e vírgula + vírgula decimal, Excel brasileiro).

Backup v2 inclui séries (com RPE/técnica/grupo/FC), corpo, cardio e fichas;
backups antigos v1 continuam sendo aceitos na restauração.

> Segurança: enquanto a tela de exportação estiver aberta, qualquer aparelho
> na mesma rede que abrir o endereço vê o painel e pode baixar/restaurar.
> Exporte na rede de casa e toque em **Parar** logo depois.

## Checklist de teste

- [ ] Atualizar pelo Bugjaeger e confirmar séries antigas (Histórico/Dias).
- [ ] Ficha A guiada: iniciar, salvar séries e ver avançar de item; editar
      uma ficha (adicionar exercício atual, apagar item).
- [ ] Sugestão 💡 na tela principal faz sentido para a máquina escolhida.
- [ ] Salvar série com RPE e técnica; conferir no histórico e no CSV.
- [ ] Grupo muscular automático e troca manual; Músculos da semana.
- [ ] Registrar peso corporal e um cardio; conferir no painel/CSV.
- [ ] Coração: ligar sensor, ver bpm/zona, salvar série e conferir FC no
      histórico. Testar negar a permissão (app deve seguir normal).
- [ ] Instalar o app do celular e sincronizar pelo IP; importar o CSV.
- [ ] v16: atualizar os dois APKs e confirmar dados preservados.
- [ ] v16: sincronizar SEM digitar IP (tela aberta no relógio, mesmo
      Wi-Fi); conferir status nos dois aparelhos e o resumo de séries novas.
- [ ] v16: fechar a tela no relógio e sincronizar — o erro deve orientar
      (mesmo Wi-Fi + tela aberta), sem travar.
- [ ] v16: abrir o app do celular com a tela do relógio aberta e ver a
      sincronização automática; navegar Início/Histórico/Gráficos/Ajustes,
      buscar no histórico e conferir os gráficos.
- [ ] v16: Enviar de volta ao relógio e conferir contagens sem duplicar.
- [ ] Metas: ajustar meta, ver calendário/sequência; ligar lembrete.
- [ ] Relatório mensal no relógio e PDF baixado pelo painel abre no celular.
- [ ] Ajustes: trocar cor e fonte grande; atalho de registro rápido.
- [ ] Restaurar o backup antigo (v1/v2) — deve mesclar sem duplicar.
- [ ] v18/v19: Descanso entre repetições — escolher meta/descanso, tocar
      "Fiz 1 rep" a cada rep, conferir contagem só do descanso, vibração
      curta no fim, pular/desfazer/encerrar e salvar série.
- [ ] v19: confirmar que NÃO existe descanso entre séries — sem seletor
      Off/60/90/120s, sem banner/tela/notificação, e salvar série (normal
      ou após a sessão entre reps) não inicia timer nenhum.
- [ ] v20: tela principal tem SÓ o botão "▶ Iniciar série" (sem
      "Salvar série" e sem "Descanso entre repetições"); iniciar, fazer
      reps com descanso, encerrar antes da meta e salvar parcial;
      completar a meta e salvar; ficha guiada avança ao salvar.
- [ ] v20: chips de descanso 5/10/15/20/30s inteiros e tocáveis nas
      2 linhas (nada cortado nas bordas); trocar o descanso durante a
      série pelo stepper e conferir o próximo descanso.
- [ ] Algum botão/texto apertado na tela redonda? Anotar a tela.

## Compilar

Sem Gradle: `aapt2 + javac + d8 + zipalign + apksigner`, toolchain em
`~/workspace/tools` (JDK 17 + Android SDK 34).

```bash
./build.sh        # relógio -> TreinoCalc.apk + TreinoCalc-relogio-vNN.apk
./build-phone.sh  # celular -> TreinoCalc-celular.apk + TreinoCalc-celular-vNN.apk
```

Código do relógio em `src/com/alberto/treinocalc/`:
`MainActivity.java` (UI/descanso entre reps/servidor/sensor), `ExportData.java`
(CSV/painel/backup), `Stats.java` (semana/dias/recordes),
`Features.java` (fichas/sugestão/músculos/corpo/cardio/metas/mensal/PDF/JSON)
e `ReminderReceiver.java` e `RepRest.java` (máquina de estados do descanso
entre reps). `ExportData`, `Stats`, `Features` e `RepRest` são lógica
pura, testável na JVM (`tests/`: 302 + 41 + 53 verificações). Celular em `phone/`.

> Assinatura de debug: instalação direta (sideload), não loja.
> Nada aqui foi testado num aparelho real nesta entrega — compilação,
> assinatura, inspeção dos APKs e testes de lógica na JVM.

## v21–v120 (10.0) — entregue 2026-12-16

Checkpoints compilados: v30, v40, v50, v60, v70, v80, v90, v100, v110,
v120 (`TreinoCalc-relogio-vNN.apk` / `TreinoCalc-celular-vNN.apk`).
Final: versionCode 120, versionName 10.0, mesmo pacote
`com.alberto.treinocalc`, mesma chave de assinatura das versões
anteriores (instala por cima, dados preservados).

- **Bluetooth (principal):** RFCOMM/SPP entre relógio e celular
  pareados, UUID fixo do app, protocolo com HELLO/versão, transferência
  em pedaços com tamanho + CRC32, ACK/NACK com reenvio dos pedaços
  faltantes, envio de volta ao relógio e mescla sem duplicar/apagar.
  No relógio: abrir **Sincronizar / Exportar**. No celular: tocar em
  **Sincronizar por Bluetooth**. Wi-Fi continua como reserva.
- **Relógio:** favoritos/recentes tocáveis, inteligência do treino
  (progressão, platô, periodização, fadiga, alertas de músculo, 1RM,
  fantasma, lembrete inteligente), conquistas/desafios, relatórios
  avançados, saúde avançada (zonas de FC, tendência de peso,
  integridade), diário texto/voz, plano gerado do histórico, registro
  por voz, desfazer última alteração, coroa giratória ajusta peso na
  tela principal, objetivo/idioma pt-en-es (rótulos principais) e
  contagem de reps por sensor experimental (desligada por padrão).
  Regra mantida: descanso só entre repetições, toque após cada rep,
  nenhum timer entre séries, um botão principal "Iniciar série".
- **Celular:** sincronização Bluetooth + reserva Wi-Fi, widget de tela
  inicial, personal local por regras (sem nuvem), conquistas/desafios,
  relatórios avançados, compartilhar imagem do treino, backups
  automáticos após sync Bluetooth (últimos 10, restaurar mesclando),
  PIN opcional com bloqueio por tentativas, idioma pt/en/es (rótulos
  principais) e apagar dados do celular.
- **Testes JVM:** 1.118 verificações (Features 302, Sync 41, RepRest 53,
  BtProtocol 299, Advanced 348, PinLock 75).
- **Não implementado / simplificado:** ver seção de status no
  `ROADMAP-100-versoes.md` (watch face/tile próprios, nuvem/Drive sem
  GMS, AR de postura, equipamentos BLE de academia, outros
  ecossistemas, IA em nuvem, Gradle/AndroidX, testes de UI/emulador).
- **Não testado em aparelho real nesta entrega.** Testar: pareamento e
  permissão Bluetooth nos dois, sync nos dois sentidos, widget, PIN,
  voz, sensor experimental e layouts na tela redonda.

## v121 (10.1) — correção da sincronização Bluetooth, 2026-12-16

A v120 falhou no aparelho real do Alberto com "read failed, socket
might closed or timeout, read ret: -1" no celular. Correções:

- **Relógio escuta dois canais** ao mesmo tempo: seguro
  (`SERVICE_UUID`) e de reserva inseguro (`SERVICE_UUID_INSECURE`,
  UUID próprio para o SDP não ficar ambíguo). Relógio pareado pelo
  app Wearable pode recusar canal clássico seguro de app comum.
- **Corrida de threads corrigida**: cada servidor Bluetooth tem uma
  geração; thread antiga acordando do `accept()` fechado não derruba
  mais o servidor novo (`btRunning=false` no `finally`).
- **Tela de sincronização não morre no `onPause`**: apagar a tela,
  ambient ou diálogo de permissão não fecham mais os servidores;
  quem encerra é Parar/Voltar ou o limite de 10 minutos.
- **Celular escolhe o aparelho certo**: candidatos pareados pontuados
  por nome (Watch/SM-L acima de Galaxy genérico; Buds/fones fora),
  endereço salvo primeiro, e tenta **cada candidato** nos dois
  canais antes de desistir. Antes pegava o primeiro "galaxy" e
  desistia na primeira falha.
- **Timeouts de verdade**: vigia fecha o socket se conectar/
  identificar passar de 15s ou a transferência ficar 60s parada
  (BluetoothSocket não tem timeout próprio).
- **Erros nomeiam a etapa** em pt-BR (conectar / identificar o
  relógio / receber / enviar), com o detalhe técnico no fim, e os
  dois aparelhos mostram o progresso etapa a etapa.
- Leitura/escrita de frames unificadas em `BtProtocol.FrameReader`/
  `writeFrame`, usadas pelos dois apps e pelo teste de troca
  completa sobre pipes (HELLO, chunks, NACK/reenvio, PUSH, RESULT,
  BYE). Testes JVM: 1.142 verificações (BtProtocol 323).

**Instalar os DOIS** APKs v121 (relógio e celular), por cima,
dados preservados, mesma assinatura. Teste, nesta ordem:
1. No relógio, abrir **Sincronizar / Exportar**, aceitar a permissão
   Bluetooth se pedir, e esperar aparecer **"Bluetooth pronto ✓
   Aguardando o celular..."**.
2. No celular, aceitar a permissão Bluetooth se pedir e tocar em
   **Sincronizar por Bluetooth**.
3. Observar as etapas: celular mostra "Conectando no relógio
   (..., canal seguro)" — se esse canal falhar, ele tenta sozinho o
   "canal de reserva"; depois "Identificando", "Recebendo dados",
   "Enviando de volta" e o resultado. O relógio mostra
   "conectado", "identificado", "enviando", "sincronizado ✓".
4. Se falhar, a mensagem diz a etapa; mandar print dos dois
   aparelhos (celular e relógio) para diagnosticar.

## v122 (10.2) — redesign visual da tela principal, 2026-12-16

A partir das fotos reais do Galaxy Watch 7 do Alberto (v121): o botão
**▶ Iniciar série** ficava no fim de uma rolagem longa, os campos eram
cartões azuis saturados de ~1/3 da tela, a sugestão dominava um cartão
inteiro e "Esforço: sem RPE · Normal" cortava nas bordas redondas.
Plano visual completo em `DESIGN.md`. Resumo:

- **Primeira tela sem rolar:** cabeçalho compacto (nome + séries de
  hoje), grade 2×2 de campos de 50 dp (Máquina, Peso, Repetições,
  Exercício; toque edita, mini −/+ dentro de peso/reps, coroa segue
  ajustando o peso), sugestão em uma linha tocável ("💡 Última 20×3 ·
  tente 22,5×3", toque aplica), volume/1RM em uma linha discreta e o
  botão **▶ Iniciar série** visível (≈229 dp de orçamento numa tela de
  44 mm). Com ficha ativa, a linha da ficha substitui a de volume.
- **Abaixo da dobra (rolando):** "MAIS OPÇÕES" com esforço/RPE/técnica,
  grupo muscular (com respiro lateral, sem cortar) e a navegação —
  Histórico, Favoritos e recentes (novo atalho direto), Resumo,
  Recordes, Fichas, Mais funções, Sincronizar/Exportar. Nada removido.
- **Tokens:** fundo `#06080B`, superfícies slate `#141A22`/`#1D2530`
  com borda `#2B3542`, texto `#F4F7FA`, apagado `#98A6B8`, verde só
  para ação principal e informação positiva. Mesmos tokens no preparo
  da série, na sessão entre repetições e no resumo de série completa.
- **Celular:** só bump de versão (122/10.2); o Bluetooth da v121 não
  foi tocado — Alberto ainda não testou a sincronização v121.

Instalar o APK do relógio v122 por cima (dados preservados, mesma
assinatura); o do celular pode pular. Checklist visual no aparelho:
Iniciar série visível sem rolar; nenhum texto cortado nas bordas;
toque na sugestão aplica peso/reps; −/+ de peso e reps respondem;
rolando aparecem RPE/técnica/grupo e a navegação.

## Preview no celular (testar antes de instalar no relógio)

`TreinoCalc-preview-celular-v122.apk` — o app **do relógio** rodando no
celular, para conferir visual e fluxo sem instalar no Galaxy Watch a
cada versão. Gerar de novo a qualquer momento com `./build-preview.sh`
(lê a versão do manifest do relógio; ou `./build-preview.sh 123 10.3`).

- **Como simula:** mesmo código-fonte do relógio (`src/`), com a
  `PreviewActivity` envolvendo cada tela num círculo de **240×240 dp**
  (aproximação da tela redonda de 44 mm), ampliado para caber na tela do
  celular e recortado em círculo de verdade. O que fica abaixo da
  dobra, o que corta nas bordas curvas e o tamanho relativo dos botões
  aparecem como no relógio; toque, rolagem, teclado, série, descanso
  entre repetições, salvar e histórico funcionam.
- **Pacote separado** `com.alberto.treinocalc.preview`, rótulo
  "Treino Calc Preview": instala **ao lado** do app companheiro, nunca
  sobrescreve nada, e os dados são só dele (sandbox de teste — séries
  salvas no preview não vão para o relógio nem para o companheiro).
  Pode desinstalar quando quiser, sem perder nada.
- **O que o preview prova:** layout na tela redonda, textos cortados,
  botão abaixo da dobra, navegação e fluxo completo da série.
- **O que NÃO prova:** vibração no pulso (o celular vibra no lugar),
  coroa giratória (não existe no celular), sensor de FC, sincronização
  Bluetooth/Wi-Fi (desativados no preview, com aviso na tela) e
  bateria. Isso continua precisando do relógio de verdade.
- **Instalar/testar:** baixar o APK no celular, tocar para instalar
  (permitir instalação de fontes desconhecidas se o Android pedir),
  abrir "Treino Calc Preview" e usar como usaria no relógio. A cada
  versão nova do relógio, gerar o preview da mesma versão e instalar
  por cima do preview anterior (dados do sandbox preservados).
- **Alternativa:** emulador Wear OS no computador (Android Studio →
  Device Manager → Wear OS 44 mm). Mais fiel em sensores/coroa
  simulada, mas exige instalar o Android Studio e uma imagem de
  sistema; para conferir visual/fluxo, o preview no celular basta.

## v123 (10.3) — navegação e atualização parcial, 2026-12-16

Pedido do Alberto a partir dos prints do preview: layout redondo,
melhor UI/UX principalmente na navegação, **voltar arrastando para o
lado** e **não recarregar a tela toda ao mudar alguma coisa**.

- **Voltar arrastando:** arrastar para a direita a partir da borda
  esquerda (ou arrasto horizontal claro em qualquer ponto) volta uma
  tela, com a tela seguindo o dedo, indicador "‹" na borda e
  cancelamento se soltar antes do limiar. Não conflita com a rolagem
  vertical (só intercepta quando o horizontal domina). Botão
  "‹ Voltar" e gesto/botão do sistema fazem o mesmo: **uma tela por
  vez** (ex.: Mais funções → Ajustes → voltar cai em Mais funções, não
  na principal). Na tela principal, o voltar do sistema sai do app.
- **Pilha com telas em cache** (`NavStack` + Views guardadas): voltar
  reusa a tela anterior sem reconstruir e com a rolagem onde estava.
  Escolher em seletor/teclado/favoritos ou salvar a série volta à tela
  principal em cache atualizando só os textos — rolagem preservada.
  Só reconstrói a principal se tema/fonte mudaram em Ajustes.
- **Atualização parcial:** peso/reps (mini −/+, coroa), sugestão
  aplicada, técnica (antes reconstruía a principal e perdia a
  rolagem!), RPE/grupo ao voltar do seletor, chips de descanso no
  preparo da série e stepper de descanso durante a série mudam só os
  textos/estados afetados (`setTextIfChanged`), com vibração curtinha
  de confirmação. A sessão entre repetições virou **tela única**:
  painéis READY/RESTING alternam no lugar ao tocar "Fiz 1 rep", pular,
  desfazer ou trocar o descanso; "Continuar reps" volta à sessão em
  cache. Telas que se redesenham ao alternar opção (Ajustes, Metas,
  Corpo e cardio, Histórico ao apagar) restauram a rolagem e não
  animam — sem salto de tela.
- **Transições:** navegar para frente desliza/desbota de leve (170 ms);
  voltar idem no sentido contrário. Mudança pequena não anima nada.
- **Layout redondo auditado:** respiro maior em cima/embaixo nas telas
  roláveis (30/36 dp) e laterais de 28–30 dp, onde a curva estreita;
  cabeçalho da principal com respiro interno; Iniciar série continua
  visível na primeira tela. Preview segue simulando o círculo de
  240 dp — agora também serve para testar o arrastar-para-voltar.
- **Bluetooth v121 intocado** funcionalmente (sair da tela de
  sincronização por qualquer caminho encerra os servidores).
- **Testes JVM:** 1.159 verificações (302 Features + 41 Sync + 53
  RepRest + 323 BtProtocol + 348 Advanced + 75 PinLock + 17 NavStack).

APKs: `TreinoCalc-relogio-v123.apk` (instalar por cima, dados
preservados), `TreinoCalc-celular-v123.apk` (só bump, pode pular) e
`TreinoCalc-preview-celular-v123.apk` (testar no celular primeiro).
Checklist no preview: arrastar para voltar de cada tela (borda e meio
da tela; soltar cedo cancela); rolar a principal até RPE/técnica,
trocar a técnica e confirmar que a tela não pula; mudar peso/reps e
aplicar a sugestão sem recarregar; abrir Histórico/Mais funções e
voltar com a rolagem no mesmo lugar; nada cortado nas bordas curvas.

## v124 (10.4) — home do conceito aprovado, 2026-12-16

Alberto aprovou a imagem de conceito da home ("Faça isso") e pediu a
implementação fiel. O print do preview v123 tinha cabeçalho e linha
de volume cortados nas bordas; os dois foram corrigidos.

- **Cabeçalho centralizado:** ponto verde + "Treino Calc" em negrito,
  "N séries hoje" apagado abaixo — nada dividido em metades estreitas.
- **Grade 2×2 mais larga** (conteúdo de 200 dp, lateral de 20 dp):
  tiles slate com borda sutil e raio 18 dp, rótulos pequenos em
  caixa alta, valores grandes (Máquina 24, Peso/Reps 22, Exercício
  17 sp), steppers −/+ **circulares** de 28 dp dentro dos tiles de
  peso/reps, toque no tile edita como antes, coroa ajusta o peso.
  Nome de exercício longo encolhe por faixas antes de usar
  reticências — nunca corta na curva.
- **Pílula de sugestão fina** ("💡 Última 20×3 · tente 22,5×3",
  toque aplica; "Sem histórico nesta máquina" cabe inteiro) e linha
  **"Volume 200 kg · 1RM est. 27 kg"** em 11 sp centralizada em
  largura cheia, sempre inteira.
- **Fundo preto puro** e botão **▶ Iniciar série** verde, texto preto
  em negrito, raio 23 dp, margens laterais de 18 dp dentro da curva
  inferior, visível sem rolar. Orçamento vertical de 232 dp nos
  240 dp do círculo (234 dp com ficha ativa).
- Abaixo da dobra inalterado (Mais opções RPE/técnica/grupo +
  navegação). Voltar arrastando, pilha de navegação e atualização
  parcial da v123 preservados; Bluetooth intocado.

APKs: `TreinoCalc-preview-celular-v124.apk` (testar no celular
primeiro, comparando com a imagem de conceito),
`TreinoCalc-relogio-v124.apk` (instalar por cima, dados preservados)
e `TreinoCalc-celular-v124.apk` (só bump, pode pular). Checklist no
preview: cabeçalho inteiro e centralizado; grade sem cortes; pílula
e linha de volume inteiras; botão dentro da curva sem rolar; mudar
peso/reps sem recarregar a tela; arrastar para voltar segue
funcionando.

## v125 (10.5) — rebrand TREINO + home comercial, 2026-12-16

Conceito aprovado pelo Alberto ("Treino é lindo" / "Pode fazer"):
`~/workspace/imagine_media/media-generation-edit-this-smartwatch-app-home-0-d4a2eb32-fad6-406b-9a58-ecdf7a31eb51.webp`.

- **Nome novo em tudo que o usuário vê:** rótulo do app "Treino" no
  relógio e no celular, "Treino Preview" no preview, cabeçalhos,
  sobre/ajuda, sincronização, notificações, widget, imagem/texto de
  compartilhamento, painel HTML de exportação e relatório mensal.
  Arquivos compartilhados viram `treino.txt`/`treino.png` e a pasta da
  galeria `Pictures/Treino`. **Interno inalterado de propósito:**
  pacote `com.alberto.treinocalc` (+ `.preview`), chave de assinatura,
  UUIDs/serviço Bluetooth, `app:"treinocalc"` do ping/JSON, cabeçalho
  de backup `TREINOCALC-BACKUP v1/v2` e nomes de prefs — trocar
  qualquer um quebraria dados/sincronização. Importação é por
  conteúdo (não por nome de arquivo) e continua aceitando backups e
  CSVs antigos.
- **Cabeçalho comercial:** marca desenhada em Canvas (halter branco em
  anel verde) + **TREINO** em caixa alta espaçada, subtítulo
  "N SÉRIES HOJE" pequeno e espaçado, centralizados, longe da curva.
- **Botão só "Iniciar", menor:** pílula compacta de 132×42 dp (~55%
  da largura dos 240 dp), centralizada, 54 dp de respiro até cada
  borda do círculo e folga embaixo — nada encosta na curva. Degradê
  verde, play branco em círculo verde-escuro, texto preto em
  negrito, sombra suave por elevação. Continua sendo a única ação
  principal, visível na primeira tela (orçamento de 230 dp).
- **APKs com nome novo daqui em diante** (build scripts atualizados):
  `Treino-relogio-v125.apk`, `Treino-celular-v125.apk` (celular também
  renomeado no cabeçalho/rótulo, sem redesign) e
  `Treino-preview-celular-v125.apk` (testar no celular primeiro).
- Grade 2×2, pílula de sugestão, linha de volume, voltar
  arrastando, atualização parcial, pilha de navegação, Bluetooth e
  descanso só entre repetições preservados.

Checklist no preview, comparando com a imagem de conceito: marca +
TREINO + "0 SÉRIES HOJE" inteiros e centralizados; botão menor só
"Iniciar" com respiro de todos os lados, nada cortado na curva;
grade/pílula/volume iguais ao conceito; mudar peso/reps sem
recarregar; arrastar para voltar segue funcionando.

## v126 (10.6) — botão esmeralda, 2026-12-16

Conceito aprovado pelo Alberto ("O botão ainda poderia ser melhor,
as cores" / "Pode fazer"):
`~/workspace/imagine_media/media-generation-edit-this-smartwatch-app-home-0-debe1e72-3483-4798-bb12-b2f2bc907fb3.webp`.

- **Só a cor do botão principal muda:** sai o verde-limão neon
  chapado `#2EE66B`, entra degradê vertical esmeralda — topo
  `#22C55E`, centro `#16A34A`, base `#047857`, contorno `#065F46`,
  círculo do play `#064E3B`, texto quase-preto `#04150C`. Aplicado
  ao "Iniciar" da home, aos demais botões primários do relógio e ao
  botão principal do celular (sincronizar). Acento padrão passa a
  `#22C55E`, com migração automática da preferência antiga; temas
  azul/laranja/roxo derivam o degradê do acento.
- Tamanho (132×42 dp), posição, layout redondo, título TREINO,
  grade, pílula, volume, voltar arrastando, atualização parcial e
  Bluetooth inalterados.
- APKs: `Treino-preview-celular-v126.apk` (testar no celular
  primeiro, comparando com a imagem de conceito),
  `Treino-relogio-v126.apk` e `Treino-celular-v126.apk`, todos
  instalando por cima com dados preservados.

## v127 (10.7) — botão circular de play, 2026-12-16

Conceito aprovado pelo Alberto ("Perfeito, pode fazer"), após não
aprovar as cores da pílula no preview v126 ("meu relógio tem 44mm
quero que botão de iniciar pequeno, um ícone de play"):
`~/workspace/imagine_media/media-generation-edit-this-smartwatch-app-home-0-c053ee7a-1b56-4774-abc8-8339e465810d.webp`.

- **Botão de iniciar pequeno e circular:** sai a pílula larga
  "Iniciar" de 132×42 dp; entra um círculo de **52 dp** só com o
  ícone de play branco, centralizado abaixo da linha de volume,
  com preto generoso em volta (94 dp até cada borda lateral do
  círculo de 240 dp) e nada encostando na curva do relógio de
  44 mm. Sem texto; descrição acessível "Iniciar série". Área de
  toque ampliada para ~76×52 dp sem aumentar o visual; pressionar
  encolhe e escurece levemente.
- **Cores refeitas:** o esmeralda profundo da v126 sai; o círculo
  usa verde vivo limpo `#3DDC68` → `#22C55E` → `#16A34A` com anel
  claro fino, e os demais botões primários (relógio e celular)
  seguem `#34D95F` → `#22C55E` → `#16A34A`, contorno `#15803D`.
- Orçamento da primeira tela: **234 dp** dos 240 dp (6 dp de folga
  até a borda inferior; com ficha ativa, 236 dp). Título TREINO, grade 2×2, pílula de
  sugestão, volume, voltar arrastando, atualização parcial,
  Bluetooth e descanso só entre repetições inalterados.
- APKs: `Treino-preview-celular-v127.apk` (testar no celular
  primeiro, simulando os 44 mm e comparando com a imagem de
  conceito), `Treino-relogio-v127.apk` e `Treino-celular-v127.apk`,
  todos instalando por cima com dados preservados (mesmo pacote e
  mesma chave).

Checklist no preview: botão circular pequeno só com play, com
preto em volta e nada cortado na curva; toque no círculo e ao
redor dele (área ampliada) abre o preparo da série; título, grade,
pílula e volume iguais ao conceito; mudar peso/reps sem
recarregar; arrastar para voltar segue funcionando.

## v128 (10.8) — home sem título, número visível, só Bluetooth, 2026-12-16

Conceito aprovado pelo Alberto ("Aprovado"), a partir da foto real do
relógio de 44 mm: "Eu quero a sincronização apenas por Bluetooth. A
tela ainda não está perfeita. Pode tirar esse título para aproveitar
melhor o espaço. Quero que fique perfeito no layout redondo. Quando
incremento depois de 9 o número está desaparecendo."
`~/workspace/imagine_media/media-generation-edit-this-real-smartwatch-phot-0-88356f36-9774-4d6e-a9cf-f8926f031fe0.webp`.

- **Home sem título:** sai o cabeçalho TREINO + "N SÉRIES HOJE". O
  espaço livre vira respiro e tiles mais altos (52 dp): orçamento da
  primeira tela de **227 dp** dos 240 dp (topo 18 + grade 52+5+52 +
  respiro 5 + pílula 21 + respiro 4 + volume 13 + respiro 5 + play
  52), 13 dp de folga até a borda inferior; com ficha ativa, 229 dp.
  Lateral de 18 dp (conteúdo de 204 dp, tiles de ~99 dp). Nada corta
  na curva; sugestão, volume e play circular de 52 dp visíveis sem
  rolar. A contagem de séries do dia continua no histórico/resumo.
- **Bug do número que sumia depois do 9:** a causa era largura. O
  tile tinha ~97 dp; descontados respiro lateral (10 dp) e dois
  steppers de 28 dp (56 dp), sobravam ~31 dp para um valor em negrito
  de 22 sp — dois dígitos não cabiam e o ellipsize apagava o texto
  (na foto real, peso e repetições apareciam vazios). Correção:
  steppers de 24 dp, respiro lateral do tile de 3 dp, ~45 dp livres
  para o valor, fonte que encolhe por comprimento (`ValueText`: até
  2 caracteres 22 sp, 3 → 19, "22,5" → 17, "100,5" → 15) e sem
  ellipsize nos números. Máquina também encolhe por comprimento;
  exercício mantém a redução por tamanho do nome. Atualização
  parcial preservada (só o texto/tamanho do valor muda).
- **Sincronização apenas por Bluetooth:** removidos o botão
  "Sincronizar por Wi-Fi (reserva)", a conexão manual por IP, a
  descoberta na rede, o fallback automático e o servidor HTTP de
  exportação do relógio (painel/ping/rotas). A tela do relógio vira
  **Sincronizar** (só Bluetooth, mesmo RFCOMM confirmado na v127);
  "Enviar de volta ao relógio" no celular agora usa o mesmo
  Bluetooth. CSV/backup por arquivo (importar/compartilhar no
  celular) continuam. Permissões `INTERNET` e
  `ACCESS_NETWORK_STATE` removidas dos dois apps (e o tráfego HTTP
  liberado do celular). Ajuda e textos atualizados.
- Voltar arrastando, pilha de navegação, descanso só entre
  repetições e todas as funções abaixo da dobra preservados.
- APKs: `Treino-preview-celular-v128.apk` (testar no celular
  primeiro), `Treino-relogio-v128.apk` e `Treino-celular-v128.apk`,
  todos instalando por cima com dados preservados (mesmo pacote e
  mesma chave).

Checklist no preview: home sem título, grade mais alta com respiro,
nada cortado na curva; incrementar peso/repetições passando de 9
(9 → 10), de 99 → 100 e decimal (22,5) com o número sempre inteiro
entre − e +; tela Sincronizar só Bluetooth (no preview, aviso de
Bluetooth desativado); arrastar para voltar segue funcionando.

## v129 (10.9) — home redonda nativa e meta de séries, 2026-12-16

Conceito aprovado pelo Alberto ("Perfeito, aprovado") depois de
pedir mudar completamente o layout para ficar perfeito no relógio
redondo: máquina mostrando o nome do exercício, séries, repetições
e peso. `~/workspace/imagine_media/media-generation-create-a-completely-redesigned-0-d367568e-e543-4105-952d-d2a3f2404a5a.webp`.

- **Home sem grade:** sai a grade 2×2 de cartões. Topo com
  "MÁQUINA N" curvado acompanhando o círculo e o exercício em
  destaque (toque digita o número da máquina e confirma; máquina
  sem exercício lembrado abre a escolha do nome; "Trocar
  exercício" abaixo da dobra). Centro com peso herói gigante
  (steppers circulares laterais, toque digita, coroa ajusta,
  valor sempre inteiro: 60/100/22,5/100,5 encolhem por
  comprimento). Pílulas SÉRIES e REPETIÇÕES com −/+ (número
  sempre visível depois do 9). Sugestão verde em linha única,
  toque aplica; ficha ativa mostra o progresso na mesma faixa.
  Play circular pequeno embaixo. Orçamento: **218 dp** dos 240 dp
  do círculo de 44 mm, cada linha recuada conforme a corda do
  círculo naquela altura — nada cortado, nada encostando na curva.
  Volume/1RM foi para abaixo da dobra.
- **Meta de séries conduzida:** SÉRIES (1–20, persistida) é a meta
  do exercício. O play conduz série por série ("Série 1 de 4" →
  "Série 4 de 4"), cada uma com descanso só entre repetições,
  salvando uma a uma: "Salvar e próxima série", "Salvar e
  encerrar" (pula as restantes), continuar reps ou descartar.
  Voltar do preparo/sessão/resumo abandona a condução (séries já
  salvas ficam). Com ficha guiada ativa, a ficha manda: conduz as
  séries que faltam do item, a pílula reflete a meta do item e a
  troca para o próximo item espera a condução terminar.
- Sincronização apenas por Bluetooth, voltar arrastando, pilha de
  navegação, atualização parcial e funções abaixo da dobra
  inalterados.
- **Testes JVM: 1.192 verificações** (Features 302, Sync 7,
  RepRest 53, BtProtocol 323, Advanced 348, PinLock 75, NavStack
  17, ValueText 39, SeriesTarget 28 novo).
- APKs: `Treino-preview-celular-v129.apk` (testar no celular
  primeiro), `Treino-relogio-v129.apk` e `Treino-celular-v129.apk`
  (bump), todos instalando por cima com dados preservados (mesmo
  pacote e mesma chave).

Checklist no preview: home igual ao conceito (arco MÁQUINA,
exercício, peso gigante, pílulas, sugestão, play, preto em volta,
nada cortado); incrementar peso/séries/repetições passando de 9
com número sempre inteiro; tocar no topo, digitar máquina,
confirmar e ver o exercício (máquina nova pede o nome); play
conduz Série 1 de N até o fim salvando cada uma; arrastar para
voltar segue funcionando.

## v130 (11.0) — redesign completo, tela ligada, descanso entre séries, 2026-12-16

Conceito aprovado pelo Alberto ("Ficou perfeito. Parabéns. Agora faça
esse redesign em todas as partes do app. Remova o excesso de texto,
quero algo pensado na usabilidade. Quero que a tela nunca desligue
também quando eu estiver no app"), com a correção: "não precisa de
um descanso entre as repetições, apenas entre as séries".
`~/workspace/imagine_media/media-generation-create-a-premium-commercial-de-0-3e2e3188-8b35-4395-9198-b470c25e9371.webp`.

- **Redesign redondo em todas as telas do relógio:** título curto
  curvado, número gigante, pílulas, linhas curtas e ícones redondos
  em Canvas. Sessão com anel de descanso; histórico/resumo com total
  gigante e linhas `exercício 60×10`; sincronizar com ícone
  Bluetooth, status de uma palavra e botão redondo Parar; menu em
  losango (Histórico/Resumo/Sincronizar/Ajustes) abaixo da dobra da
  home. Telas secundárias (fichas, favoritos, corpo, coração, metas,
  mês, diário, relatórios, ajuda, ajustes, teclado) com o mesmo
  padrão e textos drasticamente encurtados, sem perder funções.
  Home v129 inalterada. Celular com textos principais encurtados.
- **Descanso apenas entre séries:** play vai direto à série
  (alvo gigante peso×reps, ajuste de reps, check redondo "Feita").
  Sem toque por repetição e sem pausa dentro da série. O check
  salva a série e inicia o descanso com anel regressivo, segundos
  gigantes, próxima série, Pular e vibração no fim. Depois da
  última série não há descanso: resumo curto. Desfazer remove a
  última série salva e restaura o contexto; Encerrar pula as
  restantes. Ficha guiada segue a mesma regra. Descanso em chips
  30/45/60/90/120s na sessão e em Ajustes; padrão/migração de
  valores curtos antigos para 60s, escolha válida mantida.
  `RepRest` foi substituído por `SetRest` (lógica pura testada);
  dados antigos continuam carregando/exportando sem mudança de
  formato. Contagem de reps por sensor foi removida junto com o
  fluxo por repetição.
- **Tela sempre ligada dentro do app:** `FLAG_KEEP_SCREEN_ON` em
  todas as telas do relógio e do preview, sem desligar ao trocar de
  tela. Usa mais bateria enquanto o app estiver aberto; ao sair do
  app, o relógio volta ao comportamento normal.
- Sincronização continua apenas por Bluetooth; voltar arrastando,
  pilha de navegação e atualização parcial preservados.
- **Testes JVM: 1.179 verificações** (Features 302, Sync 7,
  SetRest 40, BtProtocol 323, Advanced 348, PinLock 75,
  NavStack 17, ValueText 39, SeriesTarget 28).
- APKs: `Treino-preview-celular-v130.apk` (testar no celular
  primeiro), `Treino-relogio-v130.apk` e `Treino-celular-v130.apk`,
  todos instalando por cima com dados preservados (mesmo pacote e
  mesma chave).

Checklist no preview: menu em losango; histórico/resumo com total
gigante; sincronizar só ícone/status; play → série → check →
descanso com anel → próxima série → última sem descanso → resumo;
desfazer durante o descanso e no resumo; tela não apaga dentro do
app; arrastar para voltar segue funcionando.

## v131 (11.1) — teclado numérico em anel, 2026-12-16

Conceito aprovado pelo Alberto ("Genial, faz o preview") depois de
pedir algo ainda melhor no layout circular para o teclado: os
dígitos moram num anel ao redor do valor, seguindo a curva da tela.
`~/workspace/imagine_media/media-generation-create-a-premium-commercial-mo-0-0796886b-8060-4d31-bd45-d4e4d8de1da9.webp`
(a imagem duplicou o 9 e esqueceu o 8; a ordem implementada é a
correta).

- **Anel de 12 teclas** em ordem horária a partir do superior
  esquerdo: 1, 2, 3, 4, 5, 6, 7, 8, 9, 0, ⌫ e vírgula (campo
  decimal) ou C/limpar (campo inteiro), mantendo a simetria.
  Geometria nos 240 dp: raio do anel 88 dp, tecla circular de
  38 dp, borda externa a 107 dp do centro (13 dp de preto até a
  curva), vizinhas a ~45,5 dp (vão de ~7,5 dp, sem sobreposição),
  anel-guia verde sutil ligando as teclas. Tudo numa tela só, sem
  rolagem — o teclado antigo só mostrava até o 6 na foto real.
- **Centro:** rótulo pequeno (MÁQUINA/PESO/REPETIÇÕES/…), valor
  gigante sempre visível (atual apagado até digitar; fonte encolhe
  por comprimento) e check verde redondo de 44 dp para confirmar.
  Toque com feedback visual e vibração curtinha; valor atualiza no
  lugar. Segurar o ⌫ limpa tudo; arrastar para voltar cancela sem
  mudar nada; coroa ajusta o valor (peso ±2,5, máquina/reps ±1,
  corpo/cardio decimal ±0,5).
- Vale para **toda entrada numérica do relógio**: máquina, peso e
  repetições da home e corpo/cardio (antes usava o teclado do
  sistema). Séries/descanso continuam em pílulas/chips. Tela sempre
  ligada, sincronização só Bluetooth e descanso só entre séries
  inalterados.
- Lógica pura nova `RingKeypad` (geometria + buffer) testada.
- **Testes JVM: 1.252 verificações** (Features 302, Sync 7,
  SetRest 40, BtProtocol 323, Advanced 348, PinLock 75, NavStack
  17, ValueText 39, SeriesTarget 28, RingKeypad 73 novo).
- APKs: `Treino-preview-celular-v131.apk` (testar no celular
  primeiro), `Treino-relogio-v131.apk` e `Treino-celular-v131.apk`
  (bump), todos instalando por cima com dados preservados (mesmo
  pacote e mesma chave).

Checklist no preview: tocar no topo (máquina) → anel abre → digitar
25 → check verde → exercício aparece; peso decimal 22,5 com a
vírgula do anel; ⌫ apaga um, segurar limpa tudo; arrastar para
voltar cancela; nenhum dígito cortado ou encostando na curva.

## v132 (11.2) — última vez clara, FC automática e calorias, 2026-12-16

Pedido do Alberto a partir da foto real da home (Máquina 1, Abdômen,
18,5 kg, 3 séries, 15 reps): melhorar a parte do último exercício
mostrando peso, séries e repetições; voltar arrastando para a
direita em todas as telas; ao iniciar a série ligar o sensor de FC
sem ficar pedindo autorização; ao acabar desligar e calcular as
calorias. Correção dele sobre o conceito: "Não precisa do tente
tantos kilos" — a linha de sugestão saiu por completo.
Conceito (menos a linha "Tente..."):
`~/workspace/imagine_media/media-generation-edit-this-real-smartwatch-phot-0-7a698aa0-e17a-4505-9d90-1905d1135336.webp`.

- **Pílula da última vez** na home: `ÚLTIMA 20 kg · 3 séries ·
  15 reps` (196×28 dp), sem nenhuma linha "tente/mantenha".
  Agregação do último dia na máquina/exercício
  (`Features.lastExercise`, testada): peso mais frequente do dia
  (aquecimento não manda), nº de séries do dia, reps mais
  frequentes no peso modal; empate vence o último. Toque aplica
  peso + séries + reps. Sem histórico: pílula "Sem histórico",
  layout estável. Ficha ativa continua tomando o lugar da pílula.
  A sugestão de progressão interna segue só preenchendo o peso ao
  iniciar ficha guiada; não aparece na home.
- **Voltar arrastando para a direita em todas as telas**: toda
  tela passa por `presentScreen`, que embrulha em
  `SwipeBackLayout` (27 telas auditadas: home, teclado em anel,
  sessão, descanso, resumo, histórico, menu, sincronizar, ajustes
  e secundárias). Reforço v132: limiar de confirmação 64→52 dp e
  arrasto horizontal dominante mais fácil de reconhecer, sem
  roubar a rolagem vertical. Conteúdo segue o dedo com indicador
  "‹"; soltar antes cancela.
- **FC automática**: o play liga o sensor de frequência cardíaca;
  resumo, abandono (arrastar para voltar) e sair do app desligam.
  Permissão `BODY_SENSORS` pedida **uma única vez**
  (`hr_permission_asked` + decisão pura
  `Features.hrPermissionAction`, testada): concedida, nunca mais
  pergunta; negada, fica lembrada, a sessão segue sem FC e dá
  para ativar em Ajustes ("FC automática: ativar") ou na tela
  Coração (toque explícito pode pedir de novo). Pausar no meio da
  condução (diálogo/ambient) não desliga; ao voltar religa sem
  pedir. FC ao vivo em uma linha curta na sessão/descanso
  ("♥ 128 bpm"). Preview: "♥ FC no relógio", sem pedir permissão.
- **Calorias**: ao terminar, duração da condução + FC média/máxima
  + kcal estimadas no resumo (pílulas `≈ N kcal` e tempo, linha
  "FC média · máx"). Fórmula: Keytel (homens, idade fixa 30) na
  FC média × minutos, peso corporal registrado ou 80 kg
  (`Features.caloriesTotal`, testada) — estimativa grosseira.
  Sem amostras de FC: "Sem FC" e só o tempo. Kcal/duração são
  gravadas na última série (campos novos no fim da linha, formato
  antigo continua lendo), sincronizam por Bluetooth, entram no
  CSV/backup e aparecem como chip no histórico do celular.
  Mescla de duplicada com mais dados (FC/kcal) substitui a pobre.
- Tela sempre ligada, sincronização só Bluetooth, descanso só
  entre séries e teclado em anel inalterados.
- **Testes JVM: 1.278 verificações** (Features 328, Sync 7,
  SetRest 40, BtProtocol 323, Advanced 348, PinLock 75,
  NavStack 17, ValueText 39, SeriesTarget 28, RingKeypad 73).
- APKs: `Treino-preview-celular-v132.apk`,
  `Treino-relogio-v132.apk` e `Treino-celular-v132.apk`, mesmo
  pacote e mesma chave, dados preservados.

Checklist no preview: pílula "ÚLTIMA … kg · … séries · … reps"
sem linha "tente"; toque aplica os três; arrastar para a direita
volta em teclado/sessão/descanso/resumo/histórico/menu/
sincronizar/ajustes; play mostra "♥ FC no relógio" e o resumo
mostra "Sem FC" + tempo (preview não tem sensor).
No relógio: play pede a permissão de sensores só na primeira vez;
nas próximas, FC liga sozinha, aparece ao vivo, desliga no resumo
e o resumo mostra kcal/tempo/FC média/máxima; sincronizar e ver o
chip de kcal no histórico do celular.

## v133 (11.3) — play inteiro, última vez só texto, anel na borda, 2026-12-16

Pedido do Alberto a partir das fotos reais: "Eu quero apenas o
texto, algo como 18,5kg 3 x 15. E o botão voltou a ficar
quebrado. No timer do descanso quero o círculo na extremidade da
tela, não no meio" + "Mesmo no preview o botão está cortado,
resolva isso. Depois que resolver pode desenvolver a nova
versão". Conceito:
`~/workspace/imagine_media/media-generation-create-a-premium-commercial-de-0-f0030a92-673c-4868-8743-0e4079bc3578.webp`.

- **Causa do play cortado:** a primeira tela da v132 somava
  233 dp dos 240 dp, sobrando só ~7 dp abaixo do botão; na curva
  inferior, arredondamento de dp/inset/sombra empurrava o
  círculo para fora — no relógio e no preview (mesmo orçamento).
  Correção: primeira tela comprimida para **221 dp**
  (`HomeLayout`, alturas fixas referenciadas no código), play de
  46 dp com **19 dp de preto abaixo**, orçamento travado em
  teste JVM (≤230 dp, margem ≥10 dp, play inteiro no círculo).
  Preview também reserva mais altura (190 dp) para o círculo
  escalado nunca cortar na janela do celular.
- **Última vez só texto:** `18,5 kg · 3 × 15`, sem pílula, sem
  rótulo "ÚLTIMA", sem reticências. Toque aplica peso/séries/
  reps. Sem histórico: "—" apagado, mesma altura. Ficha ativa
  ocupa a mesma faixa de 20 dp.
- **Descanso com anel na extremidade:** overlay fixo abraçando o
  perímetro (raio 114 dp, traço 5 dp, borda externa a 116,5 dp
  do centro, inteiro visível), esvaziando ao redor da borda.
  Centro só com "DESCANSO" + segundos gigantes; série/exercício/
  FC/próxima/Pular seguem dentro, com respiro. Atualiza no
  lugar, sem receber toque (arrastar para voltar segue livre).
- Preservado: voltar arrastando para a direita em todas as
  telas, FC automática com permissão uma vez, calorias, teclado
  em anel, sincronização só Bluetooth, tela sempre ligada,
  descanso só entre séries.
- **Testes JVM: 1.289 verificações** (Features 328, Sync 7,
  SetRest 40, BtProtocol 323, Advanced 348, PinLock 75,
  NavStack 17, ValueText 39, SeriesTarget 28, RingKeypad 73,
  HomeLayout 11 novo).
- APKs: `Treino-preview-celular-v133.apk`,
  `Treino-relogio-v133.apk` e `Treino-celular-v133.apk` (bump),
  mesmo pacote e mesma chave, dados preservados.

Checklist no preview: play inteiro com preto embaixo; linha
"18,5 kg · 3 × 15" sem pílula; play → série → check → anel
verde na extremidade esvaziando → próxima série.

## v134 (11.4) — voltar em todas as telas + celular profissional, 2026-12-16

Pedido do Alberto: "Eu quero que todas as telas funcionem o voltar
arrastando. Refaça o app do celular completamente, quero algo
avançado, onde eu posso cadastrar as máquinas, os grupos
musculares. Deixe o app realmente profissional" + pré-cadastrar
as máquinas da Pratique com foto a partir de capturas do app dele
(mecanismo pronto; dados entram na v135, nada inventado).
Conceito: `~/workspace/imagine_media/media-generation-create-a-premium-commercial-de-0-eb8c67fc-d427-4892-a92f-4290903302ff.webp`.

- **Voltar arrastando para a direita em TODAS as telas do relógio**:
  28 telas auditadas (main, keypad, numberInput, history,
  exercisePicker, exerciseCustom, setSession, setDone, weekly,
  days, day, records, rpe, muscle, plans, newPlan, planDetail,
  more, muscles, body, heart, goals, monthly, settings, sync,
  report, favorites, diary), todas via `presentScreen` +
  `SwipeBackLayout`. Escapes corrigidos: tela órfã (pilha vazia,
  não-main) volta à main com limpeza de sessão; voltar não pousa
  em sessão/resumo morto; View em cache desanexada/re-embrulhada
  (`prepareCachedView`); área preta sem filho clicável não mata
  mais o gesto; segundo dedo cancela o arrasto. Sem
  `AlertDialog` no relógio; diálogos do sistema (permissão, voz,
  teclado) voltam pelo sistema. Lógica pura `SwipeLogic`
  testada. Rolagem vertical nunca é roubada.
- **Celular refeito**: abas Início / Máquinas / Grupos /
  Histórico (+ Ajustes na engrenagem). Início: treino de hoje
  (séries/volume/kcal), gráfico da semana, último treino, status
  e botão de sincronização Bluetooth. Histórico: progresso em
  linha (4/8/12 semanas), recorde, sessões recentes com
  kcal/FC, acessos ao histórico detalhado/gráficos/relatórios/
  backup existentes. PIN, widget e import/export preservados.
- **Cadastro de máquinas** (número, exercício, grupo muscular,
  observações, foto opcional do aparelho copiada p/ armazenamento
  interno) com busca, editar e excluir com confirmação; cards com
  badge do número, chip de grupo e último peso. **Grupos
  musculares** cadastráveis (padrão Peito/Costas/Pernas/Ombros/
  Braços/Core) com séries/volume da semana e barra de progresso
  (meta 10 séries); tocar grupo lista suas máquinas.
- **Cadastro sincroniza por Bluetooth** (linhas GROUP/MACHINE no
  backup completo, `Registry` puro testado): cadastrar no celular
  e sincronizar faz o relógio mostrar exercício + grupo ao
  digitar o número da máquina. Conflito de número: cadastro do
  celular vence. Fotos não sincronizam (só o nome do arquivo).
  Excluir num aparelho não propaga (mescla em união).
- **Seed p/ pré-cadastro**: `phone/assets/seed-maquinas.json`
  carregado na 1ª vez se não houver cadastro; formato
  `{"groups":[...],"machines":[{"number":1,"exercise":"Abdômen","group":"Core","notes":"","photo":"maquina-1.jpg"}]}`,
  fotos em `phone/assets/fotos/<photo>`. Hoje: grupos padrão,
  nenhuma máquina inventada — aguardando capturas da Pratique.
- **Testes JVM: 1.435 verificações** (Features 336, Sync 7,
  SetRest 40, BtProtocol 323, Advanced 348, PinLock 75,
  NavStack 17, ValueText 39, SeriesTarget 28, RingKeypad 73,
  HomeLayout 11, Registry 114 novo, SwipeLogic 24 novo).
- APKs: `Treino-preview-celular-v134.apk`,
  `Treino-relogio-v134.apk`, `Treino-celular-v134.apk`, mesmo
  pacote/chave, dados preservados.

Checklist: preview/relógio — arrastar p/ direita volta em
teclado/sessão/descanso/resumo/histórico/menu/sincronizar/
ajustes; celular — cadastrar máquina com foto e grupo, criar
grupo, sincronizar e conferir no relógio ao digitar o número.

## v135 (11.5) — máquinas e exercícios da Pratique pré-cadastrados, 2026-12-16

Lista fornecida pelo Alberto (menu Treino Livre do app Pratique),
salva em `pratique-maquinas-exercicios.md` e embutida como
semente em `phone/assets/seed-maquinas.json` (celular, relógio e
preview): **40 máquinas numeradas** (01–45, faltam 10/29/39/41/42)
e **294 exercícios** (125 vinculados + 169 sem número; Cross
Over 04 sozinho tem 45). Nomes fiéis, inclusive cortados com
`...` e marcadores de variação. Grupo muscular inferido por
palavra-chave (Peito 28, Costas 58, Pernas 58, Ombros 38,
Braços 59, Core 25, Glúteos 22, Panturrilha 4, Cardio 2),
editável; foto ainda não (campo pronto).

- **Mescla segura** (`Registry.mergeSeed`): a semente só adiciona
  o que falta — máquina só se o número estiver livre, exercício
  só se (máquina+nome) não existir. Cadastro e dados do Alberto
  nunca são sobrescritos nem apagados; instalações existentes
  recebem a semente ao abrir a v135, nos dois aparelhos.
- **Celular**: aba Máquinas mostra as 40 máquinas (card com
  contagem de exercícios) e a biblioteca de exercícios; a busca
  cobre máquinas e os 294 exercícios.
- **Relógio**: digitar o número da máquina traz o exercício e o
  grupo; máquina com vários exercícios (ex.: 04) abre o seletor
  rolável com voltar arrastando para a direita.
- **Sincronização Bluetooth** compatível: linhas
  GROUP/MACHINE/EXERCISE no backup completo; versão antiga ignora
  EXERCISE sem quebrar.
- **Testes JVM: 1.743 verificações** (Registry 422, incluindo
  contagens 40/294/125/169/45, mergeSeed preservando usuário e
  idempotente, roundtrip com exercícios).
- APKs: `Treino-preview-celular-v135.apk`,
  `Treino-relogio-v135.apk`, `Treino-celular-v135.apk`, mesmo
  pacote/chave, dados preservados.

## v136 — celular igual ao mockup, com imagens

- **Imagens em todas as máquinas**: 40 imagens geradas (uma por
  máquina numerada) + halteres + esteira, recortadas e comprimidas
  em `phone/assets/img/` (~383 KB; APK do celular ~512 KB).
  Relógio e preview não carregam as imagens (só o seed).
- **Onde aparecem**: cards de máquinas (88dp, badge do número),
  exercícios da biblioteca, último treino, recorde, sessões
  recentes, header dos grupos (imagem representativa do grupo) e
  hero do Início. **Foto escolhida pelo Alberto tem prioridade**
  sobre a imagem embutida.
- **Sem emojis**: ícones desenhados em Canvas (navegação, stats,
  busca, estados vazios, engrenagem); saudação sem emoji;
  conquistas/compartilhar sem emoji.
- **Polimento**: cards 22dp, cores do mockup, tab bar, FAB, busca
  e gráficos com padding corrigido (rótulos das bordas inteiros).
- Funcionalidade/dados/sincronização/CRUD da v135 intactos;
  relógio só bump de versão.
- **Testes JVM: 1.869 verificações** (MachineImages 126: 40
  máquinas mapeadas, arquivos presentes e leves, grupos/hero).
- APKs: `Treino-celular-v136.apk` (~512 KB),
  `Treino-relogio-v136.apk`, `Treino-preview-celular-v136.apk`,
  mesmo pacote/chave, dados preservados.

## v137 (11.7) — fidelidade ao mockup no celular

- **Chips sem quebra de palavra**: uma linha sempre, fonte menor;
  "1 exercício" e "45 exercícios" inteiros nos cards de máquina
  (miniatura 80dp, título 17sp, layout rebalanceado).
- **FAB menor** (52dp, margem 16dp) com respiro de rolagem:
  não cobre último peso nem cards de grupo.
- **Sincronização enxuta** no Início: só pílula de status e
  botões; modelo/última sincronização/contagens em Ajustes.
- **Proporções do mockup** nas 4 abas: títulos, cards, stats,
  hero, gráficos e tab bar mais compactos, menos texto.
- Funcionalidade/dados/imagens/sincronização intactos;
  relógio e preview só bump de versão.
- **Testes JVM: 1.869 verificações** passando.
- APKs: `Treino-celular-v137.apk`, `Treino-relogio-v137.apk`,
  `Treino-preview-celular-v137.apk`, mesmo pacote/chave,
  dados preservados.

## v138 (11.8) — Home do celular exatamente como o mockup

Alberto comparou a Home v137 com o mockup ("vamos começar com a
home, quero exatamente igual essa"). A Home do celular foi refeita
fiel ao mockup, sem tocar nas outras abas:

- **Topo:** T verde + TREINO; avatar circular "A" à direita abre
  Ajustes. Data apagada, "Treino de hoje" grande e saudação por
  hora ("Boa tarde, Alberto"), sem emoji.
- **Pílula Bluetooth** pequena à direita, abaixo da saudação:
  "Relógio sincronizado" (verde), "Sincronizando…",
  "Relógio não encontrado" (curto, avermelhado) ou
  "Relógio não sincronizado". **Toque sincroniza; segurar a pílula
  abre o menu Sincronizar / Enviar ao relógio.** O detalhe do erro
  fica em Ajustes → Relógio — sem parágrafo de erro na Home.
- **Fora:** hero "Sua academia, no pulso e no bolso", cartão grande
  de sincronização e chips de sequência/totais.
- **Hoje em 3 cartões:** séries, kg volume (milhares pt-BR) e kcal,
  com ícones desenhados (barras, haltere, chama laranja).
- **Esta semana:** faixa "14 — 20 dez", 7 barras arredondadas
  (hoje verde vivo, treino verde apagado, vazio toco cinza),
  iniciais S T Q Q S S D, sem grade/valores/"máx.".
- **Último treino:** "Ver tudo ›" para o Histórico, miniatura da
  máquina, "Exercício · Máquina N" e "18,5 kg · 3 × 15" (agregado
  do último dia); estado vazio no mesmo cartão.
- **Tab bar:** aba ativa verde com sublinhado, sem pílula cheia.
- Lógica pura nova `HomeLogic` (saudação, formatação, semana,
  pílula, último treino). **Testes JVM: 1.919 verificações**
  (HomeLogic 50 novo).
- APKs: `Treino-celular-v138.apk`, `Treino-relogio-v138.apk` e
  `Treino-preview-celular-v138.apk` (relógio/preview só bump),
  mesmo pacote/chave, dados preservados. Não testado em aparelho
  real nesta entrega.

## v139 (11.9) — detalhe da máquina, grupos anatômicos, home chamativa

- **Máquinas:** toque no card abre a lista de exercícios da máquina
  (header com imagem, grupo, último peso; exercício com grupo e
  último registro, toque abre detalhe com séries/recorde/volume/
  histórico). **Lápis** no card e no detalhe edita a máquina.
  Chips em linha própria: "45 exercícios" nunca trunca.
- **Grupos:** imagens anatômicas (`img/grupo-*.webp`, músculo em
  verde) no header dos cards.
- **Home:** mesma estrutura da v138, cores/ícones mais chamativos
  como o mockup (degradês verdes, ícones em círculo, barras da
  semana com degradê e linha de base, pílula sincronizada verde).
- **Testes JVM: 1.928 verificações** (MachineImages 135 com os
  9 grupos anatômicos; demais suítes inalteradas).
- APKs: `Treino-celular-v139.apk`, `Treino-relogio-v139.apk` e
  `Treino-preview-celular-v139.apk` (relógio/preview só bump),
  mesmo pacote/chave, dados preservados. Não testado em aparelho
  real nesta entrega.

## v140 (12.0) — Histórico/Progresso igual ao mockup

- **Progresso** com calendário no canto (detalhe/gráficos/
  relatórios/conquistas/backup), seletor de exercício com
  miniatura e segmentado **4S/12S/1A**.
- Gráfico **Volume por semana** com eixo Y (0/2k/4k...), grade,
  linha verde com brilho e área em degradê, filtrado pelo
  exercício e período escolhidos.
- **Recorde** com troféu, delta (↑ +10 kg) e data; **Sessões
  recentes** com kcal/FC e toque para o detalhe da sessão.
- Lógica pura `ProgressLogic` testada (62 verificações novas;
  **1.990 testes JVM** no total); relógio/preview só bump.
- APKs: `Treino-celular-v140.apk`, `Treino-relogio-v140.apk` e
  `Treino-preview-celular-v140.apk`, mesmo pacote/chave, dados
  preservados. Não testado em aparelho real nesta entrega.

## v141 (12.1) — Máquinas igual ao mockup, imagens com pessoa treinando

Alberto comparou a aba Máquinas v140 com o mockup: título
**Máquinas** (32sp) + "40 cadastradas · 294 exercícios" e menu
**⋯** em círculo no canto (cadastrar máquina/grupo, importar
CSV/backup/seed, ver grupos — ações que já existiam). Busca do
mockup: **lupa dentro** da barra, hint "Buscar máquina..." e
**sliders à direita** abrindo o filtro por grupo (combina com a
busca; filtro ativo aparece como chip tocável p/ limpar e os
sliders ficam verdes). Cards fiéis ao mockup: **foto de 96dp**
com badge verde do número, nome, **um chip só** (grupo; a
contagem de exercícios saiu do card e continua no detalhe),
último peso em negrito + "último peso" + chevron à direita e
**lápis pequeno e discreto** no canto (editar, v139). Toque no
card continua abrindo os exercícios da máquina. FAB de 56dp no
respiro do mockup; tab bar já era a do mockup (v138).

- **Imagens novas realistas com pessoa treinando** nas 40
  máquinas + halteres + esteira, recortadas das 4 folhas de
  contato novas (5×2; script `crop-imagens-v141.py` com o mapa
  tile a tile) para `phone/assets/img/maquina-NN.webp`
  **480×600, WebP q72** (51 imagens com os 9 grupos anatômicos
  da v139 = 957 KB; só no APK do celular). As folhas não trazem
  tile próprio p/ a **17** (desenvolvimento no aparelho) nem p/
  a **21** (leg horizontal): usam o espelho do equivalente mais
  próximo (15 e 20), como já acontecia na v136. **Foto escolhida
  pelo Alberto continua vencendo** a embutida.
- Funcionalidade/dados/sincronização intactos; relógio/preview
  só bump. **Testes JVM: 1.990 verificações** (suítes
  inalteradas; MachineImages confere os 51 arquivos < 1 MB).
- APKs: `Treino-celular-v141.apk` (~1,1 MB),
  `Treino-relogio-v141.apk` e `Treino-preview-celular-v141.apk`,
  mesmo pacote/chave (certificado idêntico ao da v140), dados
  preservados. Não testado em aparelho real nesta entrega.

## v142 (12.2) — imagens só do aparelho, sem pessoa

Alberto reprovou as fotos com pessoa da v141 ("antes estava até
melhor"), aprovou o layout e pediu imagens focadas no aparelho,
realistas e sem ninguém. Novas folhas de contato 5×2 só com o
aparelho (mesmo mapa tile a tile, script `crop-imagens-v142.py`),
recorte apertado no aparelho, 480×600 WebP q72: 40 máquinas +
halteres + esteira substituídos (51 imagens com os 9 grupos
anatômicos = 886 KB, só no APK do celular). 17/21 continuam
espelho de 15/20. Foto escolhida pelo Alberto continua vencendo.

- **Card de máquina corrigido:** no print da v141 o chip do grupo
  e o "último peso" ficavam cortados (coluna de texto com altura
  fixa de 96dp). Agora altura livre com mínimo de 96dp, chip
  13sp, peso 18sp, rótulo 12sp — sempre visíveis.
- Funcionalidade/dados/sincronização intactos; relógio/preview
  só bump. **Testes JVM: 1.990 verificações** passando.
- APKs: `Treino-celular-v142.apk` (~1,0 MB),
  `Treino-relogio-v142.apk` e `Treino-preview-celular-v142.apk`,
  mesmo pacote/chave (certificado idêntico ao da v141), dados
  preservados. Não testado em aparelho real nesta entrega.

## v143 (12.3) — fotos reais dos aparelhos

- 40 máquinas + halteres + esteira com fotos reais de produto
  (busca de imagens), sem pessoa, aparelho em foco; fontes em
  `phone/assets/img/FONTES.md`.
- APKs: `Treino-celular-v143.apk`, `Treino-relogio-v143.apk` e
  `Treino-preview-celular-v143.apk`, mesmo pacote/chave.

## v144 (12.4) — peso por exercício, não por máquina

Pedido do Alberto: "não faz sentido guardar o peso por máquina e
sim por exercício". Última vez, sugestão, progressão e
preenchimento automático usam a chave **máquina + nome do
exercício normalizado** (`Features.entriesForExercise`), sem herdar
peso de outro exercício da mesma máquina; exercício sem registro
mostra "—"/sem histórico. Séries legadas sem nome só casam com
exercício sem nome naquela máquina.

- **Relógio**: selecionar a máquina mostra **só os exercícios
  dela** no seletor (saiu a lista genérica); máquina de um
  exercício só entra direto; escolher exercício preenche
  peso/reps/séries da última vez dele. Exercício digitado numa
  máquina entra no cadastro dela. Favoritos preenchem a última
  vez do exercício (não o recorde).
- **Sincronização**: linhas `EXERCISE|` agora viajam de verdade
  nos dois sentidos — `parseBackupFull`/`parseBackup` ignoravam/
  rejeitavam essas linhas, então exercício cadastrado num
  aparelho nunca chegava ao outro. Mescla em união sem duplicar
  (máquina+nome); no conflito de grupo, quem chega vence (o
  celular manda na edição). **Atualize os dois apps**: um peer
  v143 rejeita backup com linhas EXERCISE.
- **Celular**: card e detalhe da máquina rotulam o peso com o
  exercício ("último · Pulldown"); detalhe da máquina tem
  **+ Novo exercício** e lápis por exercício (nome/grupo
  editáveis, excluir com aviso da união). Histórico do exercício
  casa nome exato normalizado. Renomear exercício não reescreve
  séries antigas.
- APKs: `Treino-celular-v144.apk`, `Treino-relogio-v144.apk` e
  `Treino-preview-celular-v144.apk`, mesmo pacote/chave, dados
  preservados (nenhuma série é alterada).

## v145 (12.5) — reauditoria do voltar arrastando

Todas as 28 telas do relógio auditadas: 27 voltam arrastando
para a direita (teclado em anel, sessão/descanso, resumo,
seletores, fichas, ajustes, sincronizar, relatórios, ajuda
etc.) e a home é a única raiz. Inventário em
`SwipeLogic.SCREENS` com teste que lê o `MainActivity.java`.
Correções: flick por velocidade recente do dedo, começo
diagonal não mata o gesto, toque bloqueado durante a animação
de saída e restauração ao sair da janela. Tabela completa no
DESIGN.md. APKs: `Treino-relogio-v145.apk`,
`Treino-preview-celular-v145.apk` e `Treino-celular-v145.apk`
(celular só bump + conferência do voltar do sistema), mesmo
pacote/chave, dados preservados.

## v146 (12.6) — voltar arrastando de qualquer ponto

Arrasto para a direita começando em qualquer lugar da tela do
relógio (centro, botão, lista, tecla do anel) volta uma tela:
trava de direção com 10 dp, confirma com 40 dp ou flick.
Causa do "só pega no canto" corrigida (ScrollView bloqueava a
interceptação do pai). Toque/clique e rolagem vertical
intactos; home continua raiz. APKs: `Treino-relogio-v146.apk`,
`Treino-preview-celular-v146.apk` e `Treino-celular-v146.apk`
(celular só bump), mesmo pacote/chave, dados preservados.

## v147 (12.7) — voltar arrastando para a esquerda

A v146 (arrastar para a direita de qualquer ponto) não resolveu
no Galaxy Watch 7: o Wear OS reserva o arrastar para a direita
como gesto do sistema para sair do app e ganha a disputa contra
o app. Alberto escolheu **arrastar para a esquerda**: de qualquer
ponto da tela (centro, botão, lista, tecla do anel), trava de
direção com 10 dp, conteúdo seguindo o dedo para a esquerda com
indicador "›" na borda direita, confirma com 40 dp ou flick;
soltar antes cancela. Arrastar para a direita não faz nada no
app (sair continua sendo o gesto/botão do sistema). Rolagem
vertical, toque/clique e long-press intactos; home continua
raiz (arrastar nela não faz nada). Ajuda do relógio atualizada.
APKs: `Treino-relogio-v147.apk`,
`Treino-preview-celular-v147.apk` e `Treino-celular-v147.apk`
(celular só bump), mesmo pacote/chave, dados preservados.

## v148 (12.8) — opções redondas, menos telas no relógio

A partir dos prints da v147, Alberto aprovou um conceito novo
para o bloco de opções abaixo da dobra e pediu o volume nele
("legal colocar o volume também"): título **OPÇÕES** em arco,
**nome do exercício grande** e centrado (toque troca o
exercício; saiu o botão azul), linha **"Volume X kg · 1RM Y
kg"** logo abaixo sem cortar na curva, **RPE e técnica** em
duas pílulas finas lado a lado e **grupo** numa pílula fina
centrada — preto generoso, verde só nos detalhes, sem a linha
redundante "Sem RPE · Normal" nem visual de lista azul.

Removidos do relógio, a pedido dele: **Fichas** (com a condução
guiada e o banner da home), **Favoritos**, **Recordes** e
**Mais** com tudo dentro dele (Inteligência, Conquistas,
Relatórios, Saúde, Diário, Plano gerado, voz, Corpo e cardio,
Coração, Músculos, Metas, mensal e Ajuda). **Nenhum dado é
apagado**: séries, corpo/cardio, diário, metas, lembrete e
fichas guardadas continuam salvos e sincronizando por
Bluetooth; o celular mantém Recordes etc. (só bump de versão
nele). A FC automática durante a série continua.

**Ajustes saiu da home**: o menu fica Histórico + Resumo/
Sincronizar, arrastar na home não abre nada, e Ajustes fica
em **Sincronizar → Ajustes** (pílula discreta embaixo).
Restam 14 telas no relógio, todas com voltar arrastando para
a esquerda (home raiz). Testes JVM: **2.130 verificações**.
APKs: `Treino-relogio-v148.apk`,
`Treino-preview-celular-v148.apk` e `Treino-celular-v148.apk`
(celular só bump), mesmo pacote/chave, dados preservados.

## v149 (12.9) — Opções e Menu por gesto, como o mock

Mock aprovado pelo Alberto a partir das fotos da v148.
**Navegação nova na home** (com correção dele): arrastar para
**cima abre Opções**, arrastar para a **esquerda abre o Menu**
e arrastar para a **direita continua saindo do app** (gesto do
sistema). Nas telas internas, arrastar para a esquerda volta
uma tela, como antes. Opções e Menu saíram da rolagem da home
— só existem por esses gestos — e a home é uma tela só.

**Opções igual ao mock**: OPÇÕES em arco com arco verde, nome
do exercício em **duas linhas** sem reticências (toque troca),
divisor com centro verde, **Volume · 1RM**, pílulas RPE
(medidor) e Normal/técnica (check) só com contorno e pílula do
grupo com ícone de pessoa em verde. **Menu igual ao mock**:
MENU em arco com arco verde e diamante de ícones só com
contorno — Histórico, Resumo, Sincronizar em verde e
**Ajustes de volta ao Menu** (saiu a pílula de Ajustes de
dentro de Sincronizar). Orçamentos testados (198/213 dp):
nada corta na curva, sem rolagem. 16 telas no relógio.
Testes JVM: **2.169 verificações**.
APKs: `Treino-relogio-v149.apk`,
`Treino-preview-celular-v149.apk` e `Treino-celular-v149.apk`
(celular só bump), mesmo pacote/chave, dados preservados.

## v150 (13.0) — Nome da máquina na home; Opções volta p/ baixo

Ajustes do Alberto sobre a v149: na **home, só o nome da
máquina** (do cadastro, ex.: "Banco Romano"; sem cadastro,
"Máquina N") — o nome do exercício sai da home e continua
em Opções e na sessão. Em **Opções, arrastar para baixo
volta para a home** (inverso do cima que abriu), de qualquer
ponto, além do voltar arrastando p/ esquerda de sempre.
Testes JVM: **2.190 verificações**.
APKs: `Treino-relogio-v150.apk`,
`Treino-preview-celular-v150.apk` e `Treino-celular-v150.apk`
(celular só bump), mesmo pacote/chave, dados preservados.
