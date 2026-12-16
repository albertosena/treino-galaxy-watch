<div align="center">

# TREINO

### Sua academia no pulso. Seu progresso no bolso.

App de treino para **Galaxy Watch 7 (Wear OS)** com aplicativo companheiro para **Android**, feito para registrar séries em segundos, acompanhar a evolução e sincronizar tudo por **Bluetooth** — sem conta, sem nuvem e sem depender de internet na academia.

![Versão](https://img.shields.io/badge/vers%C3%A3o-v150-22c55e)
![Wear OS](https://img.shields.io/badge/Wear%20OS-Galaxy%20Watch%207-111827)
![Android](https://img.shields.io/badge/Android-celular-3ddc84)
![Bluetooth](https://img.shields.io/badge/sincroniza%C3%A7%C3%A3o-Bluetooth-2563eb)
![Testes](https://img.shields.io/badge/testes%20JVM-2.190-16a34a)
![Java](https://img.shields.io/badge/Java-sem%20depend%C3%AAncias-f97316)

<img src="docs/images/celular-visao-geral.webp" alt="Aplicativo TREINO no celular: Início, Máquinas, Grupos e Progresso" width="100%">

</div>

> As imagens desta página incluem mockups aprovados do design e capturas reais do aplicativo. Pequenas diferenças visuais podem existir entre um conceito e a versão instalada mais recente.

## Por que o TREINO existe

Na academia, registrar o treino precisa ser mais rápido do que abrir um bloco de notas. O TREINO foi desenhado em torno de uma pergunta simples:

> **Qual máquina, quanto peso, quantas séries e quantas repetições?**

No relógio, a tela principal mostra somente o essencial. Um toque no botão de play inicia a condução da série, o descanso entre séries aparece como um anel na borda da tela e a frequência cardíaca é medida automaticamente durante o exercício.

No celular, o mesmo treino ganha contexto: máquinas e exercícios cadastrados, fotos reais dos aparelhos, grupos musculares, gráficos de volume, recordes e sessões recentes.

## Destaques

- **40 máquinas pré-cadastradas** e **294 exercícios**.
- **Peso guardado por exercício**, não por máquina.
- **Teclado em anel** pensado para a tela redonda do relógio.
- **Descanso apenas entre séries**, com anel de contagem na borda da tela.
- **Frequência cardíaca automática** ao iniciar e cálculo de calorias ao finalizar.
- **Tela sempre acesa** enquanto o aplicativo está aberto.
- **Sincronização somente por Bluetooth** entre relógio e celular.
- **Exercícios sincronizados nos dois sentidos**.
- **Fotos reais de aparelhos equivalentes** no aplicativo do celular.
- **Grupos musculares anatômicos**, com o músculo em destaque.
- **Zero dependências externas** no código Android: Java e Views nativas.
- **2.190 testes JVM** cobrindo regras de treino, sincronização, gestos e layout.

---

## Relógio: treine sem tirar o celular do bolso

<p align="center">
  <img src="docs/images/relogio-home-descanso.webp" alt="Home e descanso do TREINO no relógio" width="720">
</p>

### Home

A tela inicial é uma tela única, sem rolagem e desenhada para o círculo:

- nome da **máquina** em destaque;
- peso grande no centro, com botões de ajuste;
- séries e repetições em pílulas;
- última execução em texto simples, por exemplo `18,5 kg · 3 × 15`;
- botão circular de **play** para iniciar.

Ao selecionar uma máquina, o seletor mostra **somente os exercícios daquela máquina**. Ao escolher um exercício, peso, séries e repetições são preenchidos a partir da última vez em que **aquele exercício** foi executado.

### Sessão e descanso

Ao tocar no play:

1. o relógio mostra a série atual e a meta de peso × repetições;
2. o sensor de frequência cardíaca liga automaticamente;
3. ao concluir, a série é salva;
4. o descanso entre séries começa com um **anel verde na borda da tela**;
5. ao terminar, a próxima série é apresentada;
6. no fim, o resumo mostra séries, volume, tempo, frequência cardíaca e calorias estimadas.

Não há descanso entre repetições. O descanso acontece somente **entre séries** e pode ser pulado.

### Teclado em anel

Números são digitados em um teclado circular: os dígitos acompanham a borda da tela e o valor fica no centro. O mesmo padrão é usado para máquina, peso, séries e repetições, sem abrir o teclado do sistema.

### Opções e Menu por gestos

<p align="center">
  <img src="docs/images/relogio-opcoes-menu.webp" alt="Telas Opções e Menu do TREINO no relógio" width="820">
</p>

| Gesto na home | Resultado |
|---|---|
| Arrastar para cima | Abre **Opções** |
| Arrastar para a esquerda | Abre o **Menu** |
| Arrastar para a direita | Sai do aplicativo, gesto do Wear OS |

Nas telas internas:

| Gesto | Resultado |
|---|---|
| Arrastar para a esquerda, em qualquer lugar | Volta uma tela |
| Em Opções, arrastar para baixo | Volta para a home |

Em **Opções**, você vê o exercício, volume, 1RM estimado, RPE, técnica e grupo muscular. No **Menu**, ficam Histórico, Resumo, Sincronizar e Ajustes em um diamante de ícones desenhado para a tela redonda.

### Frequência cardíaca e calorias

- O sensor liga ao iniciar a série e desliga ao finalizar ou abandonar.
- A permissão é solicitada uma única vez.
- O resumo calcula calorias a partir da frequência cardíaca média, duração e peso corporal cadastrado ou valor padrão.
- Os dados de frequência cardíaca e calorias sincronizam para o celular.

> A tela permanece acesa dentro do aplicativo para evitar interrupções durante o treino. Isso aumenta o consumo de bateria enquanto o TREINO estiver aberto.

---

## Celular: cadastro, contexto e progresso

O aplicativo companheiro organiza a academia e transforma os registros do relógio em informação visual.

### Início

- saudação e data;
- estado da sincronização com o relógio;
- séries, volume e calorias do dia;
- gráfico da semana;
- último treino com miniatura do aparelho.

### Máquinas

- **40 máquinas** e **294 exercícios** pré-cadastrados;
- busca por máquina ou exercício;
- filtro por grupo muscular;
- foto real de aparelho equivalente em cada card;
- último peso identificado pelo exercício correspondente;
- toque no card abre a lista de exercícios da máquina;
- lápis para editar máquina e exercícios;
- cadastro de novas máquinas, exercícios, observações e foto própria.

Uma foto escolhida pelo usuário sempre substitui a imagem embutida.

### Grupos musculares

<p align="center">
  <img src="docs/images/grupos-anatomicos.webp" alt="Grupos musculares anatômicos do TREINO" width="680">
</p>

Peito, costas, pernas, ombros, braços, core, glúteos, panturrilha e cardio são representados por ilustrações anatômicas com o músculo em verde. Cada grupo mostra séries, volume semanal, quantidade de máquinas e progresso em relação à meta.

### Histórico e Progresso

<p align="center">
  <img src="docs/images/celular-progresso.png" alt="Tela de progresso com gráfico de volume, recorde e sessões recentes" width="360">
</p>

- filtro por exercício;
- períodos de **4 semanas, 12 semanas e 1 ano**;
- gráfico de volume semanal com eixo em kg;
- recorde com evolução em relação ao recorde anterior;
- sessões recentes com calorias e frequência cardíaca;
- detalhe do dia e histórico completo;
- relatórios, backup, exportação e restauração com mescla sem duplicar.

---

## Sincronização Bluetooth

O TREINO não usa Wi-Fi para sincronizar. A comunicação entre relógio e celular acontece por **Bluetooth RFCOMM/SPP** entre aparelhos pareados.

São sincronizados:

- séries e sessões;
- frequência cardíaca e calorias;
- máquinas;
- grupos musculares;
- exercícios;
- cadastros criados ou editados em qualquer um dos aparelhos.

A transferência usa enquadramento próprio, tamanho, CRC32 e confirmação de recebimento. A mescla é feita por união e deduplicação, para reduzir o risco de perder registros ao sincronizar nos dois sentidos.

### Peso por exercício

Duas execuções na mesma máquina podem ter cargas completamente diferentes. Por isso, o último peso é associado à combinação:

```text
máquina + exercício
```

Um exercício novo não herda o peso de outro exercício da mesma máquina.

---

## Arquitetura

O projeto é intencionalmente simples e auditável:

- **Java** com Android Views nativas;
- **nenhuma dependência externa**;
- sem Gradle, Kotlin, Compose ou Google Play Services;
- build manual com `aapt2`, `javac`, `d8`, `zipalign` e `apksigner`;
- lógica de negócio separada em classes puras testáveis na JVM;
- dados locais em `SharedPreferences` e formatos de backup/CSV próprios;
- mesmo pacote nos dois aparelhos: `com.alberto.treinocalc`.

### Estrutura do repositório

```text
.
├── src/                    # Aplicativo do relógio (Wear OS)
├── phone/                  # Aplicativo companheiro Android
│   ├── src/
│   ├── assets/             # Seed, fotos das máquinas e grupos
│   └── README-celular.md
├── preview/                # Preview circular do relógio no celular
├── tests/                  # Testes JVM da lógica pura
├── docs/images/            # Imagens deste README
├── DESIGN.md               # Sistema visual e decisões de layout
├── CHANGELOG.md            # Histórico completo das versões
├── ROADMAP-100-versoes.md  # Roteiro histórico de evolução
├── build.sh                # Build do relógio
├── build-phone.sh          # Build do celular
└── build-preview.sh        # Build do preview
```

---

## Como compilar

### Pré-requisitos

- JDK 17;
- Android SDK Platform 34;
- Android SDK Build-Tools 34;
- uma keystore de assinatura local.

> A keystore usada nas instalações pessoais não faz parte do repositório. Para instalar uma nova compilação por cima de uma versão existente sem perder os dados, ela precisa ser assinada com a mesma chave da versão instalada.

### Relógio

```bash
./build.sh
```

### Celular

```bash
./build-phone.sh
```

### Preview circular no celular

```bash
./build-preview.sh
```

Os scripts geram APKs com a versão no nome do arquivo, por exemplo:

```text
Treino-relogio-v150.apk
Treino-celular-v150.apk
Treino-preview-celular-v150.apk
```

O preview reproduz a interface circular do relógio no celular para validar layout e fluxo. Ele não substitui testes reais de Bluetooth, vibração, coroa, sensor cardíaco e bateria no relógio.

---

## Como instalar

### Celular

Instale o APK `Treino-celular-vNN.apk` diretamente no Android, autorizando a instalação quando o sistema solicitar.

### Galaxy Watch 7

A instalação pessoal é feita por sideload usando ADB sem fio, por exemplo com o Bugjaeger:

1. ative as opções de desenvolvedor e a depuração sem fio no relógio;
2. pareie usando o código e a porta de pareamento;
3. conecte usando a porta de conexão, que é diferente da porta de pareamento;
4. instale `Treino-relogio-vNN.apk`;
5. desative a depuração sem fio ao terminar.

Instalar por cima com a mesma assinatura preserva os dados.

---

## Privacidade

O TREINO foi feito para uso pessoal e local:

- não exige conta;
- não envia treinos para nuvem;
- não usa servidor próprio;
- sincroniza diretamente entre relógio e celular por Bluetooth;
- backups e exportações são gerados somente quando solicitados.

## Estado do projeto

A versão atual é a **v150 (13.0)**. O aplicativo está em uso real no Galaxy Watch 7 e evolui a partir de testes na academia, capturas de tela e ajustes de usabilidade.

O histórico detalhado de todas as versões está em [CHANGELOG.md](CHANGELOG.md). As decisões visuais e de layout estão em [DESIGN.md](DESIGN.md).

## Créditos e imagens

- Design e desenvolvimento do aplicativo: projeto pessoal de Alberto Sena.
- As fotos embutidas das máquinas são de aparelhos equivalentes de catálogo; as fontes estão registradas em `phone/assets/img/FONTES.md`.
- Ilustrações de grupos musculares e mockups de design foram gerados para o projeto.
- Uma foto própria cadastrada pelo usuário sempre tem prioridade sobre a imagem embutida.

## Licença

Projeto pessoal, publicado para estudo e acompanhamento da evolução. Nenhuma licença de uso comercial é concedida neste momento. As imagens de terceiros mantêm os direitos de seus respectivos titulares.
