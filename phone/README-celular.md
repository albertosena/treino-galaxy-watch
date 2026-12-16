# Treino — app do celular (companheiro)

App companheiro do Treino (antes Treino Calc) para o celular (pensado para o Galaxy S25
Ultra), em português, tema escuro igual ao do relógio. Sem dependências
externas: Views programáticas.

- Pacote `com.alberto.treinocalc`, **versionCode 16 / versionName 6.1**,
  minSdk 26, targetSdk 34.
- Arquivo: `Treino-celular.apk` na raiz do projeto.

## Mesmo pacote e mesma chave do relógio — é de propósito

O app do celular usa o **mesmo pacote** (`com.alberto.treinocalc`) e é
assinado com a **mesma chave** (`debug.keystore`) do app do relógio. Isso
não dá conflito porque são **aparelhos diferentes**: o Android só impede
dois apps com o mesmo pacote no mesmo aparelho. Manter pacote e chave
iguais preserva a identidade do app e deixa a porta aberta para, no
futuro, usar a comunicação oficial relógio ↔ celular (Wear OS Data
Layer), que exige pacote e assinatura iguais nos dois lados.

> Não instale o APK do celular no relógio nem o do relógio no celular:
> cada um tem o seu arquivo (`Treino.apk` = relógio,
> `Treino-celular.apk` = celular).

## Instalar no celular

1. Baixe/transfira o `Treino-celular.apk` para o celular.
2. Toque no arquivo (pelo navegador ou pelo app Arquivos/Meus Arquivos).
3. Se o Android pedir, permita **instalar apps de fontes desconhecidas**
   para aquele app (navegador/arquivos) — é a instalação direta (sideload),
   fora da loja. Pode aparecer um aviso do Play Protect por ser um APK
   assinado com chave de debug; confirme a instalação.
4. Abra o **Treino Calc** na gaveta de apps.

Atualizações futuras instalam por cima, preservando os dados salvos no
celular (mesma chave).

## Sincronizar com o relógio (apenas Bluetooth, v128)

1. Bluetooth ligado nos dois aparelhos (relógio pareado).
2. No relógio, abra **Sincronizar** e deixe a tela aberta até mostrar
   "Bluetooth pronto".
3. No app do celular, toque em **Sincronizar por Bluetooth**. Abrir o
   app também tenta sincronizar sozinho por Bluetooth, no máximo a
   cada 5 minutos.
4. Os dados são **mesclados sem duplicar** e o resultado volta ao
   relógio na mesma sincronização. Nada é apagado.
5. **Enviar de volta ao relógio** (aba Início) faz o mesmo caminho
   Bluetooth, mesclando os dados deste celular no relógio.
6. Toque em **Parar e voltar** no relógio ao terminar.

Não há sincronização por Wi-Fi nem conexão manual por IP (removidas
na v128, a pedido do Alberto). CSV e backup continuam por arquivo:
importar/compartilhar em Ajustes.

## O que o app mostra (v16: abas)

- **Início**: cartão do relógio (status, última sincronização, botão
  Sincronizar e Enviar de volta), cartões de estatísticas (séries e
  volume da semana, sequência, último treino, totais), resumo da semana
  e séries recentes.
- **Histórico**: séries agrupadas por dia, com busca por exercício,
  máquina ou grupo e chips de grupo muscular, RPE, técnica e FC.
- **Gráficos**: barras nativas (Canvas, offline) de volume por dia e por
  semana, maior peso por exercício e recordes por máquina.
- **Ajustes**: importar/compartilhar CSV e backup, e informações da
  versão.

Os dados ficam salvos no próprio celular (formato de backup do Treino
Calc, nas preferências do app — mesmo formato das versões anteriores).
Desinstalar o app apaga essa cópia — compartilhe um backup de vez em
quando.

## Importar e compartilhar

- **Importar CSV ou backup**: abre o seletor de arquivos do Android.
  Aceita o backup (`treino-backup.txt`) e o CSV exportado
  (`treino.csv`, formato antigo de 7 colunas ou novo de 12, datas
  dd/MM/aaaa e vírgula decimal). A importação mescla sem duplicar;
  arquivo inválido é recusado sem alterar nada.
- **Compartilhar CSV**: envia o CSV (ponto e vírgula + vírgula decimal,
  abre no Excel brasileiro) pelo menu de compartilhamento do Android.
- **Compartilhar backup**: envia o arquivo de backup em texto, que pode
  ser importado de volta por arquivo.

## Limitações (desta versão)

- **Sincronização apenas por Bluetooth**: é preciso abrir a tela
  **Sincronizar** no relógio; não há sincronização em segundo plano
  com a tela do relógio fechada.
- **Sem Data Layer do Wear OS**: a comunicação oficial relógio ↔ celular
  exige as bibliotecas do Google Play Services/Wearable, e este projeto
  é compilado à mão, sem Gradle e sem dependências externas
  (`aapt2 + javac + d8 + zipalign + apksigner`). Por isso a sincronização
  usa Bluetooth RFCOMM entre os aparelhos pareados.
- **Registro continua no relógio**: o celular guarda, mostra, importa,
  compartilha e também **envia de volta** ao relógio por Bluetooth
  (mescla, sem apagar).
- Corpo/cardio/fichas: recebidos e contados na sincronização, mas ainda
  sem telas próprias no celular.

Permissões: apenas Bluetooth (`BLUETOOTH_CONNECT` e legadas). Sem
`INTERNET` desde a v128.

## Compilar

```bash
./build-phone.sh   # gera Treino-celular-vNN.apk assinado com debug.keystore
```

O script usa `phone/` (manifest, recursos e código do celular) mais
cópias das classes puras de `src/`. Testes desktop em `tests/`.

> Assinatura de debug: serve para instalação direta (sideload), não para loja.

## v120 (10.0)
Sincronização principal por Bluetooth (relógio pareado, tela
Sincronizar aberta no relógio; a reserva Wi-Fi da época foi
removida na v128), widget, personal
local, conquistas, relatórios, imagem compartilhável, backups
automáticos e PIN opcional. Não testado em aparelho real nesta entrega.

## v128 (10.8)
Sincronização apenas por Bluetooth: removidos botão Wi-Fi, conexão
manual por IP, descoberta na rede e fallback automático. "Enviar de
volta" usa o mesmo Bluetooth. Sem permissão de internet. Home do
relógio sem título e número de peso/reps sempre visível.

## v130 (11.0)
Bump com textos principais encurtados (Sincronizar, Enviar ao
relógio, estatísticas de uma palavra). Sincronização continua apenas
por Bluetooth. No relógio: redesign redondo completo, tela sempre
ligada dentro do app e descanso apenas entre séries.

## Cadastro de máquinas e grupos (abas Máquinas/Grupos)

O app do celular tem 4 abas inferiores — **Início** (treino de hoje,
semana, último treino, sincronização), **Máquinas** (cadastro com busca,
foto e último peso), **Grupos** (séries/volume da semana por grupo, meta
de 10 séries) e **Histórico** (progresso, recorde, sessões recentes e
acesso ao histórico detalhado, gráficos e relatórios). **Ajustes** fica
na engrenagem no topo do Início.

O cadastro (máquinas + grupos) fica salvo no celular e viaja junto na
sincronização Bluetooth e no backup compartilhado/importado, mesclando
sem apagar cadastros dos dois lados. As **fotos** das máquinas não vão
no backup nem no Bluetooth: a foto escolhida no formulário é copiada
para o armazenamento interno do app (`fotos/maquina-<número>-<hora>.jpg`)
e o cadastro guarda só o nome do arquivo no campo `photo`.

### Seed de máquinas (`phone/assets/seed-maquinas.json`)

Na primeira abertura (sem cadastro salvo), o app carrega o seed dos
assets do APK. Formato JSON (sem comentários):

```json
{"groups":["Peito","Costas","Pernas","Ombros","Braços","Core"],
 "machines":[{"number":1,"exercise":"Abdômen","group":"Core","notes":"","photo":"maquina-1.jpg"}]}
```

- `groups`: nomes dos grupos musculares.
- `machines[].number`: número da máquina na academia (único).
- `machines[].exercise`, `group`, `notes`: exercício, grupo e observações.
- `machines[].photo`: nome do arquivo da foto em
  `phone/assets/fotos/<photo>` (opcional; `""` = sem foto, o app mostra
  a inicial do exercício). Fotos seed entram no APK pelo `build-phone.sh`
  (`aapt2 link -A phone/assets`).

O seed entregue traz os 6 grupos padrão e `machines: []` (nenhuma máquina
inventada): o cadastro é feito no app, na aba Máquinas (botão +), ou
importando um JSON nesse mesmo formato em Ajustes → Importar.

### Imagens embutidas (v136)

`phone/assets/img/maquina-NN.webp` (40 máquinas) + `halteres.webp`
+ `esteira.webp`, mapa em `MachineImages.java`. Só entram no APK do
celular; relógio/preview compilam com assets reduzidos (seed).
Foto do usuário (campo `photo`) sempre tem prioridade.

## v137 (11.7)

Fidelidade ao mockup: chips de uma linha sem quebrar palavras,
FAB de 52dp sem cobrir conteúdo, cartão de sincronização enxuto
(detalhes técnicos em Ajustes → Relógio) e proporções mais
compactas nas 4 abas. Sem mudança de dados ou sincronização.

## v138 (11.8) — Home igual ao mockup

A aba Início ficou fiel ao mockup aprovado: logo T TREINO + avatar
"A" (Ajustes), data, "Treino de hoje", saudação por hora e uma
**pílula Bluetooth** à direita com o estado curto da sincronização.
**Toque na pílula sincroniza; segure a pílula para abrir o menu
Sincronizar / Enviar ao relógio.** Erro aparece só como
"Relógio não encontrado" na pílula — o detalhe continua em
Ajustes → Relógio. Saíram o hero com imagem, o cartão grande de
sincronização e os chips de sequência/totais. Ficam os 3 cartões de
hoje (séries / kg volume / kcal), as barras de "Esta semana"
(hoje em verde vivo) e o cartão "Último treino" com "Ver tudo ›".
Tab bar com sublinhado verde na aba ativa. Demais abas, cadastro,
dados e sincronização Bluetooth inalterados.

## v139 (11.9)

Toque numa máquina abre a **lista de exercícios** dela (header com
imagem, grupo e último peso); o **lápis** no card e no detalhe edita
a máquina. Toque num exercício abre séries/recorde/volume e
histórico dele. Grupos mostram **imagem anatômica** do músculo em
verde. Home igual à v138, com cores/ícones mais chamativos como o
mockup (degradês verdes, barras da semana com linha de base).

## v140 (12.0)

Histórico/Progresso igual ao mockup: calendário (detalhe e
relatórios), seletor de exercício + 4S/12S/1A, gráfico com eixo,
recorde com delta e sessões recentes com kcal/FC.

## v142 (12.2)

Imagens das máquinas trocadas de novo: agora **só o aparelho,
realista e sem pessoa**, grande e centralizado no card (pedido do
Alberto após reprovar as fotos com pessoa da v141; layout mantido).
Chip do grupo e "último peso" do card corrigidos — ficavam
cortados com título de 2 linhas; agora sempre visíveis. Foto
escolhida pelo Alberto continua vencendo a embutida.

## v143 (12.3)

Fotos reais dos aparelhos (40 máquinas + halteres + esteira),
fontes em `assets/img/FONTES.md`. Foto escolhida pelo usuário
continua vencendo a embutida.

## v144 (12.4)

Peso é por exercício: card/detalhe da máquina mostram "último ·
<exercício>" com o peso dele; detalhe da máquina cadastra/edita
exercício (nome/grupo, lápis por linha) e sincroniza com o
relógio nos dois sentidos. Atualize celular e relógio juntos.

## v145 (12.5)

Bump acompanhando o relógio (reauditoria do voltar arrastando
em todas as telas do relógio). No celular, o voltar do sistema
foi conferido: tela secundária volta um nível pelo mesmo
caminho do botão na tela, aba raiz sai pelo sistema e
diálogos são do sistema. Sem mudança de dados.

## v146 (12.6)

Bump acompanhando o relógio (voltar arrastando de qualquer
ponto da tela). Sem mudança no celular nem nos dados.

## v147 (12.7)

Bump acompanhando o relógio (voltar arrastando para a
esquerda; o Wear OS reserva a direita para sair do app).
Sem mudança no celular nem nos dados.

## v148 (12.8)

Bump acompanhando o relógio (opções redesenhadas para o
círculo; Fichas/Favoritos/Recordes/Mais removidos **só do
relógio** — no celular continuam; Ajustes do relógio agora
fica em Sincronizar → Ajustes). Sem mudança no celular nem
nos dados: o backup Bluetooth continua carregando fichas,
corpo/cardio e o resto nos dois sentidos.

## v149 (12.9)

Bump acompanhando o relógio (Opções/Menu por gesto na home do
relógio: cima abre Opções, esquerda abre o Menu, direita sai
do app; Ajustes de volta ao Menu do relógio). Sem mudança no
celular nem nos dados.

## v150 (13.0)

Bump acompanhando o relógio (home do relógio só com o nome
da máquina; Opções volta p/ home arrastando p/ baixo). Sem
mudança no celular nem nos dados.
