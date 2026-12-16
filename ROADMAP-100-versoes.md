# Treino — Plano das próximas 100 versões (v21 a v120)

> Projeto renomeado de Treino Calc para **Treino** na v125 (2026-12-16); o roteiro abaixo é histórico e mantém os nomes da época.

Plano criado em 2026-12-16 a pedido do Alberto, incluindo sincronização
Bluetooth e melhorias de UI/UX. É um roteiro, nada aqui está implementado.
Princípios em todas as versões: mesmo pacote e mesma chave (instala por cima,
dados preservados), APKs com versão no nome
(`TreinoCalc-relogio-vNN.apk` / `TreinoCalc-celular-vNN.apk`), descanso
contado apenas entre repetições, um botão principal "Iniciar série".

## Fase 1 — Bluetooth e sincronização (v21–v30)
- v21: prova de conceito Bluetooth RFCOMM relógio↔celular (pareados), ping e versão.
- v22: sincronização completa por Bluetooth, sem Wi-Fi e sem IP.
- v23: sincronização automática ao abrir o app do celular, via Bluetooth.
- v24: sincronização automática ao salvar a série no relógio (fila offline).
- v25: status de conexão ao vivo nos dois aparelhos (conectado, última sync, pendências).
- v26: reconexão automática com backoff e retomada de transferência interrompida.
- v27: sincronização bidirecional completa (fichas e ajustes também vão do celular ao relógio).
- v28: resolução de conflitos com histórico de alterações e desfazer sincronização.
- v29: Wi-Fi vira apenas reserva automática quando Bluetooth falhar.
- v30: criptografia/autenticação do canal local e tela de dispositivos confiáveis.

## Fase 2 — UI do relógio (v31–v40)
- v31: auditoria de tela redonda em todas as telas, área segura e rolagem suave.
- v32: sistema de design do relógio (cores, tipografia, espaçamentos, componentes).
- v33: tela principal redesenhada em torno do "Iniciar série" gigante.
- v34: gestos: coroa giratória para peso/reps, deslizar para voltar, toque longo.
- v35: animações de transição e microinterações (rep contada, descanso, recorde).
- v36: modo ambiente/always-on durante a série com o essencial visível.
- v37: temas e cores personalizadas, incluindo alto contraste.
- v38: tamanhos de fonte e acessibilidade (alvos maiores, leitura por voz opcional).
- v39: tile do Wear OS de verdade (migrar build para suportar bibliotecas AndroidX).
- v40: complicação para watch face (última série, sequência, próximo treino).

## Fase 3 — UX do treino (v41–v50)
- v41: início de série em 1 toque a partir da última máquina usada.
- v42: favoritos e recentes de máquinas/exercícios.
- v43: descanso entre reps adaptativo (sugere tempo pelo exercício e RPE).
- v44: contagem de repetições por sensor de movimento (opcional, com calibração).
- v45: comandos por voz para registrar peso/reps sem tocar na tela.
- v46: vibrações personalizáveis por evento (rep, fim de descanso, recorde).
- v47: modo academia escuro/brilho mínimo e bloqueio de toques acidentais.
- v48: desfazer qualquer ação (rep, série, exclusão) com histórico de desfazer.
- v49: edição rápida de série já salva direto no relógio.
- v50: assistente de treino: próxima máquina sugerida pela ficha e pelo histórico.

## Fase 4 — UI/UX do celular (v51–v60)
- v51: redesign completo do app do celular (design system próprio, Material 3).
- v52: tela inicial com o treino de hoje e ação principal de sincronizar.
- v53: gráficos interativos com zoom, filtros por exercício/máquina/período.
- v54: histórico com busca, filtros e edição completa de séries.
- v55: editor de fichas no celular, sincronizado ao relógio.
- v56: calendário de treinos com detalhes do dia e sequência.
- v57: widgets do Android (semana, sequência, último treino) e atalhos.
- v58: notificações úteis (lembrete, recorde, resumo semanal) configuráveis.
- v59: modo claro/escuro automático e temas combinando com o relógio.
- v60: acessibilidade do celular (fonte dinâmica, TalkBack, contraste).

## Fase 5 — Inteligência e progressão (v61–v70)
- v61: progressão automática por exercício com regras configuráveis.
- v62: detecção de platô e sugestão de variação (carga, reps, técnica).
- v63: periodização simples (semanas de carga, choque e deload).
- v64: estimativa de 1RM por exercício com tendência e confiança.
- v65: volume ideal por grupo muscular com alertas de excesso/falta.
- v66: previsão de recorde e metas sugeridas por exercício.
- v67: análise de fadiga por RPE, FC e volume acumulado.
- v68: recomendações de descanso entre reps por objetivo (força/hipertrofia).
- v69: relatório de evolução com explicações em linguagem simples.
- v70: treinador com IA no celular (perguntas sobre o próprio histórico).

## Fase 6 — Saúde e sensores (v71–v80)
- v71: FC contínua durante a série com gráfico por repetição.
- v72: zonas de FC personalizadas e tempo em cada zona.
- v73: calorias e esforço da sessão com modelo documentado.
- v74: integração Samsung Health/Health Connect (ler e gravar treinos).
- v75: sono e recuperação influenciando sugestão do dia (se houver dados).
- v76: peso corporal e composição com tendência e médias móveis.
- v77: cardio avançado (GPS, ritmo, elevação) para corrida/caminhada.
- v78: detecção automática de início/fim de exercício por movimento.
- v79: alertas de segurança (FC muito alta, descanso insuficiente).
- v80: painel de saúde unificado no celular.

## Fase 7 — Dados, backup e nuvem opcional (v81–v90)
- v81: backup automático local no celular após cada sincronização.
- v82: exportações avançadas (CSV, JSON, PDF, planilha formatada).
- v83: importação de outros apps de treino (CSV genérico mapeável).
- v84: backup em nuvem opcional escolhida pelo usuário (Drive etc.).
- v85: sincronização entre vários aparelhos (outro celular/tablet).
- v86: histórico de versões dos dados com restauração por data.
- v87: privacidade: exportar/apagar tudo, trava por PIN/biometria no celular.
- v88: modo offline total auditado e testes de integridade dos dados.
- v89: migração de banco de dados robusta com testes de versões antigas.
- v90: API local documentada para planilhas e automações do usuário.

## Fase 8 — Social e motivação (v91–v100)
- v91: conquistas e medalhas por constância, volume e recordes.
- v92: desafios pessoais semanais/mensais configuráveis.
- v93: compartilhar treino/recorde como imagem bonita.
- v94: comparar períodos lado a lado (mês contra mês, ano contra ano).
- v95: retrospectiva anual do treino.
- v96: metas de longo prazo com barra de progresso e projeção.
- v97: lembretes inteligentes baseados no padrão real de treino.
- v98: modo competição consigo mesmo (fantasma da semana passada).
- v99: diário de treino com notas rápidas por voz/texto.
- v100: revisão geral de UX com testes de uso e simplificação.

## Fase 9 — Plataforma e qualidade (v101–v110)
- v101: migração do build para Gradle/AndroidX mantendo compatibilidade.
- v102: testes automatizados de UI no relógio e no celular.
- v103: testes em emuladores de vários tamanhos de tela Wear OS.
- v104: desempenho e bateria medidos por versão, com orçamento de consumo.
- v105: publicação interna com canal de atualizações no próprio app.
- v106: suporte a outros relógios Wear OS e tamanhos de caixa.
- v107: internacionalização (pt-BR, en, es) sem perder o padrão em português.
- v108: acessibilidade auditada nos dois aparelhos.
- v109: segurança auditada (canal Bluetooth/Wi-Fi, backup, permissões).
- v110: documentação completa do usuário dentro dos apps.

## Fase 10 — Futuro (v111–v120)
- v111: watch face própria do Treino Calc.
- v112: controle por gestos de pulso (pinça, giro) para contar rep.
- v113: integração com equipamentos Bluetooth de academia quando existirem.
- v114: vídeo/animação de execução por exercício no celular.
- v115: planos de treino gerados a partir do objetivo e do histórico.
- v116: ajuste automático do plano por faltas, viagens e recuperação.
- v117: modo personal trainer: compartilhar plano/relatório com um profissional.
- v118: realidade aumentada no celular para conferir postura (experimental).
- v119: versão para outros ecossistemas se fizer sentido, sem perder o foco.
- v120: Treino Calc 10.0: revisão completa, design final e lançamento estável.

## Status de entrega v21–v120 (2026-12-16)

Legenda: ✅ feito · 🟡 simplificado/parcial · ❌ não feito (motivo).

- Fase 1 Bluetooth v21–v30: ✅ RFCOMM/SPP, UUID fixo, HELLO/versão,
  pedaços com CRC32, ACK/NACK + reenvio, envio de volta, mescla sem
  duplicar, status nos dois lados, Wi-Fi de reserva. 🟡 Sync automática
  ao salvar série e fila offline completa: não; a sync automática é ao
  abrir o app do celular (com reserva Wi-Fi). 🟡 Criptografia própria:
  não; usa o canal Bluetooth pareado do sistema.
- Fase 2 UI relógio v31–v40: ✅ telas novas com área segura redonda,
  temas/fonte grande já existentes mantidos, coroa giratória ajusta
  peso. 🟡 Animações/ambient dedicados: mínimos. ❌ Tile/complicação
  oficiais: exigem bibliotecas Wear/AndroidX fora do build manual sem
  dependências; mantidos atalho e notificações.
- Fase 3 Treino v41–v50: ✅ favoritos/recentes, descanso adaptativo
  sugerido, voz, desfazer, diário. 🟡 Sensor de reps experimental
  desligado por padrão, sem calibração fina. 🟡 Editar série salva:
  via desfazer/histórico existente, sem editor completo no relógio.
- Fase 4 Celular v51–v60: ✅ widget, relatórios, conquistas, imagem
  compartilhável, backups automáticos, PIN. 🟡 Editor de fichas no
  celular e gráficos interativos avançados: parciais (fichas seguem no
  relógio e sincronizam; gráficos existentes mantidos).
- Fase 5 Inteligência v61–v70: ✅ progressão por objetivo, platô,
  periodização, 1RM com tendência, alertas de músculo, fadiga,
  descanso por objetivo, relatório de evolução, personal local por
  regras. ❌ IA em nuvem: sem serviço/conta; alternativa local feita.
- Fase 6 Saúde v71–v80: 🟡 zonas de FC personalizáveis por FC máxima,
  tendência de peso, calorias estimadas por fórmula. ❌ Samsung
  Health/Health Connect direto, sono/recuperação, GPS de cardio e
  detecção automática de exercício: dependem de permissões/serviços e
  dados que não estavam disponíveis; não simulados.
- Fase 7 Dados v81–v90: ✅ backup automático no celular após sync,
  restaurar mesclando, integridade, PIN, apagar dados do celular,
  exportações existentes. 🟡 Importação genérica de outros apps e API
  local: lógica de importação CSV existe; sem API pública nova.
  ❌ Backup em nuvem/Drive: sem GMS/conta; compartilhar arquivo é a
  alternativa.
- Fase 8 Motivação v91–v100: ✅ conquistas, desafios semanais/mensais,
  imagem compartilhável, comparar meses/anos, retrospectiva, projeção
  de meta, lembrete inteligente, fantasma, diário voz/texto.
- Fase 9 Plataforma v101–v110: 🟡 i18n pt/en/es nos rótulos
  principais, ajuda dentro do app, higiene de bateria (tela acesa só
  na sessão/sync). ❌ Gradle/AndroidX, testes de UI/emulador e canal
  de atualização: não feitos para não quebrar o build manual
  compatível; verificação foi JVM + apksigner/aapt2.
- Fase 10 Futuro v111–v120: ✅ plano gerado do histórico, ajuste por
  faltas (orientação), compartilhar relatório com personal, sensor
  experimental. ❌ Watch face própria, equipamentos BLE de academia,
  vídeo por exercício, AR de postura e outros ecossistemas: exigem
  bibliotecas/hardware/serviços inexistentes aqui; documentados, não
  simulados. ✅ v120 = 10.0 com checkpoints v30–v120 compilados.
