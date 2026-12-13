# Painel Financeiro (Android, Java)

Aplicação Android para quem segue um protocolo de investimento pessoal e quer aplicá-lo todos os meses sem fazer contas à mão: divide a receita do mês (necessidades, desejos, fundo de emergência, investimento, amortização de dívida), diz em que tipos de ativo investir, regista o que foi investido e mede a rentabilidade da carteira.

Funciona **sem internet**, sem servidor e sem conta. Os dados ficam só no telemóvel, numa base de dados SQLite. A internet serve apenas para mostrar este README dentro da app, em "Sobre o projeto".

| | |
| --- | --- |
| **Projeto** | Trabalho prático de Programação de Dispositivos Móveis (PDM), Licenciatura em Engenharia Informática, ESGTS, Politécnico de Santarém, 2026/27 |
| **Autores** | Rodrigo Silva (240000762) e Guilherme Caçador (240000675) |
| **Versão** | 2.1 |
| **Plataforma** | Android 8 ou superior (`minSdk` 26), Java 17 |
| **Licença** | [MIT](LICENSE) |

## Funcionalidades

- **Este mês:** receita do mês, divisão do orçamento sempre visível, sugestão de onde investir (só com dinheiro novo, sem vender), "Já investi" por tipo de ativo ou tudo de uma vez, escolha do mês e do ano no próprio cartão da receita, partilha do resumo.
- **Histórico:** meses agrupados por ano, com totais; ordenação à escolha; preparado para muitos anos de dados.
- **Rentabilidade:** registos (31 de dezembro, aniversário), ganho em euros e em percentagem, rentabilidade por período e acumulada (Dietz Modificado), gráfico; registos editáveis.
- **Os meus valores:** valor atual de cada tipo de ativo e definições pessoais (fase de idade, dívidas, despesas fixas, fundo de emergência).
- **Tipos de ativo e definições:** criar, alterar, esconder e apagar tipos de ativo, fases de idade com metas e a divisão dos ETFs pelos fundos.
- **Dados:** cópia de segurança em JSON (exportar e importar, juntar ou substituir), parâmetros pessoais do protocolo, dados de exemplo.
- **Definições da app:** idioma (português ou inglês), tema (claro ou escuro), lembrete mensal com notificação e "Sobre o projeto".
- Um mês já investido não muda quando depois se alteram as metas, os tipos ou as definições.

A cópia de segurança em JSON tem o mesmo formato da versão web da app, por isso os ficheiros servem nas duas.

## Como se usa (uma vez por mês)

1. **Este mês:** escreva quanto recebeu. A app mostra quanto vai para necessidades, desejos, fundo de emergência e investimento, e em que tipos de ativo investir: quem está abaixo da meta recebe mais, quem já está acima não recebe nada (não se vende para rebalancear).
2. Invista na corretora e carregue em **Já investi**: aparece a lista dos tipos de ativo do mês, todos escolhidos. Confirme para registar tudo de uma vez, ou tire o visto aos que ainda não investiu e registe-os mais tarde, um de cada vez Enquanto o mês está só em parte, a app mostra o que já marcou e o que falta, e o plano do mês fica fixo; **Já investi mais** mostra só o que falta e acrescenta-o ao que já estava, e **Corrigir o que marquei** permite desmarcar um tipo marcado por engano. **Alterar** e **Anular** corrigem o registo. A divisão do orçamento do mês continua sempre visível.
3. No próprio cartão da receita escolhe-se o **mês e o ano** (duas listas); com **Anterior** e **Seguinte** muda um mês de cada vez; no botão do mês abre-se o **seletor por ano**: muda-se de ano com as setas e escolhe-se um dos 12 meses (os que têm receita ou investimento aparecem destacados, com o total recebido e investido nesse ano).
4. **Histórico:** todos os meses guardados, agrupados por ano, com o total recebido e investido em cada ano. "Abrir" leva ao mês em "Este mês". Pensado para muitos anos: só o ano mais recente vem aberto (toque num ano para mostrar ou esconder os meses) e a lista ordena-se por data (nos dois sentidos), maior receita ou maior investimento.
5. **Os meus valores:** corrija de vez em quando o total de cada tipo de ativo e as definições (despesas fixas, fundo de emergência, dívidas, fase de idade). Há um campo por cada tipo de ativo visível.
6. **Gerir tipos de ativo / Gerir fases de idade e divisão dos ETFs** (em "Os meus valores"): mude o nome e a meta de cada tipo, crie tipos novos (por exemplo "Ouro"), esconda os que não usa (saem dos formulários e do plano do mês, mas o valor fica guardado) e apague qualquer tipo, também os de fábrica (voltam com "Repor" ou criando um tipo com o mesmo nome); crie, altere e apague fases de idade com a meta de cada tipo (com a soma sempre à vista); acrescente, altere e retire fundos na divisão dos ETFs; ou reponha tudo como vinha de fábrica.
7. **Rentabilidade:** a 31 de dezembro e no aniversário do investimento, toque em **Novo registo** e indique o **capital realmente investido** até essa data; os valores de cada tipo vêm preenchidos com "Os meus valores" (pode corrigi-los). A app mostra o valor, o capital investido, o **ganho em euros e em percentagem**, a rentabilidade do período e a acumulada (Dietz Modificado), e um gráfico de barras investido/valor. **Editar** (ou tocar no registo) abre-o para corrigir a data, o tipo, o capital investido, os valores, os aportes e os levantamentos; a rentabilidade volta a ser calculada. Os registos ordenam-se por data, melhor ou pior rentabilidade do período, ou maior ganho; com mais de 10, a lista mostra os 10 primeiros (**Mostrar todos** mostra os outros) e o gráfico os 10 mais recentes.
8. **Dados:** exportar e importar a cópia de segurança (por exemplo para o Google Drive), juntar dados de dois aparelhos e importar os seus parâmetros do protocolo.
9. **Menu (três pontos, em cima):** *Partilhar resumo do mês* envia o mês, a receita e quanto investir em cada tipo de ativo para qualquer app (mensagens, e-mail, notas); *Definições da app* abre o ecrã com o idioma, o tema (claro, escuro ou igual ao sistema), o **lembrete mensal** e **Sobre o projeto**, cujo botão abre este README dentro da app, no navegador interno (`NavegadorActivity`, feito como o `MyBrowser` das aulas: o endereço segue num extra do Intent e a página abre numa `WebView`). As páginas do GitHub abrem-se lá dentro; ligações para outros sites e "Abrir no navegador" usam o navegador do telemóvel. Sem internet aparece "Sem ligação à internet" com "Tentar de novo".
10. **Lembrete mensal (Definições da app):** ligue o interruptor e escolha o dia do mês (1 a 28). Nesse dia, às 10:00, aparece uma notificação se ainda faltar registar a receita ou marcar o investimento do mês (num mês já investido não aparece nada). Tocar na notificação abre "Este mês"; o botão "Mudar o lembrete" abre as definições. No Android 13 ou superior a app pede a permissão de notificações; "Enviar um lembrete agora" mostra-a logo, para experimentar.

A app está em **português (por omissão) e em inglês**. O idioma muda dentro da própria app, em **Definições da app > Idioma** (igual ao sistema, português ou inglês), sem depender das definições do telemóvel; no Android 13 ou superior também em *Definições > Idiomas da app*.

## Dados de exemplo

Para experimentar sem escrever nada: **Dados > Carregar dados de exemplo** (substitui os dados atuais). São valores fictícios:

- definições: fase 23-30, zona de dívida verde, despesas fixas de 585 € e fundo de emergência de 3000 €;
- valores: ETFs 1440 €, ações 560 €, cripto 1200 €, terras/REITs 1050 € e reserva 1500 € (total 5750 €);
- receita de 1500 € no mês atual, ainda por investir;
- três registos de rentabilidade: início a 01/01/2024 (6000 €), 31/12/2024 (7200 €, capital investido 6800 €) e 31/12/2025 (8350 €, capital investido 7400 €).

## Abrir e executar

Requisitos: Android Studio recente (traz o JDK 17 ou superior).

0. Obter o código: `git clone https://github.com/RodrigoIPSantarem/painel_financeiro.git` (ou descarregar o ZIP do repositório).
1. **File > Open** e escolha esta pasta. Espere pela sincronização do Gradle (o Android Studio cria o `local.properties` sozinho).
2. Ligue o telemóvel com a depuração USB ativa (ou crie um emulador) e carregue em **Run**.
3. APK para instalar no seu telemóvel: **Build > Build Bundle(s) / APK(s) > Build APK(s)**. Para publicar é preciso assinar: **Build > Generate Signed App Bundle / APK**.

Na linha de comandos: `./gradlew testDebugUnitTest assembleDebug` (precisa do Android SDK 34; o APK sai em `app/build/outputs/apk/debug/`).

## Permissões

| Permissão | Para quê | Pedida ao utilizador? |
| --- | --- | --- |
| `INTERNET` | Mostrar este README dentro da app ("Sobre o projeto") | Não (permissão normal) |
| `POST_NOTIFICATIONS` | Lembrete mensal | Sim, no Android 13 ou superior, ao ligar o lembrete |
| `RECEIVE_BOOT_COMPLETED` | Voltar a marcar o lembrete depois de o telemóvel reiniciar | Não (permissão normal) |

Exportar e importar ficheiros usa o seletor de ficheiros do sistema, por isso não precisa de permissões de armazenamento.

## Estrutura do projeto

```
app/src/main/java/pt/painelfinanceiro/app/
  PainelApp.java        arranque da app (tema, repositório, canal de notificações)
  Preferencias.java     SharedPreferences (tema, idioma, ordem das listas, lembrete)
  ui/                   ecrãs (Activities), adapters, gráfico, formatação
  data/                 base de dados SQLite (PainelDbHelper) e repositório (PainelRepository)
  domain/               regras de negócio em Java puro, sem Android (testáveis na JVM)
  lembrete/             lembrete mensal: notificações, alarme e BroadcastReceivers
app/src/main/res/
  layout/  menu/  drawable/  xml/
  values/ (português)  values-en/ (inglês)  values-night/ (tema escuro)
app/src/test/java/      142 testes JUnit e Robolectric
```

## Tecnologias

- Java 17, Android Gradle Plugin 8.2.2, `compileSdk` e `targetSdk` 34
- AndroidX AppCompat 1.7 e Material Components 1.12 (Material 3)
- Gson 2.11 (cópia de segurança em JSON)
- JUnit 4 e Robolectric 4.14 (testes sem emulador)
- Sem bibliotecas de terceiros para a base de dados nem para gráficos: `SQLiteOpenHelper` e uma `View` desenhada com `Canvas`

## Arquitetura (matéria de PDM)

Cada ecrã é uma **Activity** e navegam entre si com **Intents**. As regras de negócio ficam em Java puro (`domain/`), sem Android.

| Conceito | Onde |
| --- | --- |
| Uma Activity por ecrã, ligadas por Intent explícito; `parentActivityName` e seta de cima | `ui/*Activity`, `AndroidManifest.xml` |
| Barra de navegação comum e menu de opções (`onCreateOptionsMenu`, `onOptionsItemSelected`) | `ui/BaseActivity`, `res/layout/barra_navegacao.xml`, `res/menu/menu_principal.xml` |
| Dados passados entre Activities com extras (`EXTRA_MES`, `EXTRA_DATA`) e `onNewIntent` | `ui/HistoricoActivity`, `ui/RentabilidadeActivity`, `ui/MainActivity`, `ui/RegistoActivity` |
| Ciclo de vida: os dados são lidos em `onResume`; estado guardado em `onSaveInstanceState` | `ui/*Activity` |
| `findViewById` e recursos (strings, cores, temas, layouts) | `ui/*Activity`, `res/` |
| `ListView` com `ArrayAdapter` e `getView`; dois tipos de linha com `getViewTypeCount` | `ui/HistoricoAnosAdapter` |
| Os mesmos adapters a encher listas curtas dentro de um `ScrollView` | `ui/Listas`, `ui/DestinosAdapter`, `ui/RegistosAdapter`, `ui/MesesRegistadosAdapter`, `ui/TiposAdapter`, `ui/FasesAdapter` |
| Vistas criadas no código (um campo por tipo de ativo; botões dos meses num `GridLayout`) | `ui/Campos`, `ui/ValoresActivity`, `ui/RegistoActivity`, `ui/MainActivity` |
| Diálogos com vista própria, lista de escolha múltipla (`setMultiChoiceItems`) e botões que só fecham quando a alteração é aceite | `ui/MainActivity`, `ui/ProtocoloActivity` |
| Base de dados SQLite com `SQLiteOpenHelper`: `onCreate`, `onUpgrade` (versão 1 → 2 → 3 → 4), `ContentValues`, `Cursor`, transações | `data/PainelDbHelper` |
| Repositório: acesso à base de dados fora do thread principal (evita ANR) e resposta ao ecrã por callback | `data/PainelRepository` |
| Preferências do utilizador com SharedPreferences (tema, ordem escolhida nas listas e lembrete) | `Preferencias`, `ui/DefinicoesActivity`, `ui/HistoricoActivity`, `ui/RentabilidadeActivity` |
| Ordenação e listas encurtadas para muitos anos de dados (Java puro) | `domain/Ordenacao` |
| Seletor de ficheiros do sistema (`registerForActivityResult`), sem permissões | `ui/DadosActivity` |
| Diálogos de confirmação, `Toast`, `DatePickerDialog`, `Spinner`, `MaterialSwitch` | `ui/*Activity`, `ui/TiposAdapter` |
| Intent implícito `ACTION_SEND` com seletor de apps (partilhar texto) | `ui/Partilha` |
| Navegador interno como o `MyBrowser` das aulas: endereço num extra do Intent, `WebView` com `WebViewClient` e JavaScript; mais barra de progresso (`WebChromeClient`), erro sem internet e "voltar" que recua nas páginas | `ui/NavegadorActivity` |
| Intent implícito `ACTION_VIEW` (ligações para fora do GitHub e "Abrir no navegador"), com `ActivityNotFoundException` tratada | `ui/NavegadorActivity` |
| Permissão perigosa pedida em tempo de execução (`requestPermissions`, `onRequestPermissionsResult`, `shouldShowRequestPermissionRationale`, ir para as definições da app), como no PermsTel das aulas | `ui/DefinicoesActivity` |
| **Não dado nas aulas:** notificações (`NotificationChannel`, `NotificationCompat`, botão de ação), `PendingIntent`, `AlarmManager`, `BroadcastReceiver` (com `goAsync`) e `BOOT_COMPLETED` | `lembrete/Notificacoes`, `lembrete/LembreteRecetor`, `lembrete/ArranqueRecetor`, `domain/Lembrete` |
| View personalizada desenhada em Canvas (gráfico de barras) | `ui/GraficoBarrasView` |
| Multilinguismo: `values/` (pt) e `values-en/`, textos de regras por recurso (`RegraException`, `Aviso`) | `res/values*/strings.xml`, `domain/RegraException`, `domain/Aviso` |
| Recursos alternativos: tema escuro (`values-night`) e idiomas da app (`locales_config`) | `res/values-night/`, `res/xml/locales_config.xml` |
| Regras de cópia de segurança do Android (≤ 11 e ≥ 12) | `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml` |
| Robustez: `Log.e` com etiqueta (STAMP) e erros mostrados sem bloquear a interface | `data/PainelRepository`, `ui/DadosActivity` |
| Catálogo de versões do Gradle | `gradle/libs.versions.toml` |
| Regras de negócio em Java puro, testáveis na JVM | `domain/` |

Navegação: **Este mês** é a raiz. Os outros quatro ecrãs da barra substituem-se entre si e "voltar" regressa a **Este mês**; **Histórico > Abrir** volta a **Este mês** já no mês escolhido. As regras alteram sempre uma **cópia** dos dados (`domain/Operacoes`), por isso a interface nunca vê estados a meio.

## Testes

```bash
./gradlew testDebugUnitTest
```

142 testes, todos na máquina (sem emulador). Na primeira execução o Robolectric descarrega as imagens do Android de que precisa (é preciso internet).

- `DominioTest` (45): alocação, repartição do aporte, rentabilidade (Dietz Modificado), capital investido e ganho, resumo anual, registo de investimento, junção de dois aparelhos e leitura de ficheiros da versão web.
- `InvestimentoPorTipoTest` (10): "Já investi" por tipo de ativo (um, vários, todos, desmarcar), plano fixado, um mês investido que não muda quando se mudam metas, tipos ou definições, registos com mais tipos de ativo, correção de aportes e levantamentos.
- `EditorProtocoloTest` (10): criar, alterar, esconder e apagar tipos de ativo (também os de fábrica); criar, mudar o nome e apagar fases; divisão dos ETFs; repor; cópia de segurança do protocolo editado.
- `BaseDadosTest` (9): SQLite real na JVM (Robolectric): guardar e ler, substituir, base vazia, **migração da versão 1 e da 2 para a 4** sem perder dados, e o repositório (grava fora do thread principal, não grava quando uma regra é violada).
- `LembreteTest` (4): quando toca o próximo lembrete (este mês ou o seguinte, dia limitado a 1–28) e a situação do mês (sem receita, por investir, investido).
- `NotificacoesTest` (9): canal criado no arranque, ligar e desligar o lembrete marca e desmarca o alarme, pedido da permissão (aceitar e recusar), "Enviar um lembrete agora", o alarme com o mês por investir mostra a notificação e com o mês investido não, e o `BOOT_COMPLETED` volta a marcar o alarme.
- `OrdenacaoTest` (6): ordem dos registos (data, rentabilidade, ganho), dos meses e dos anos, e listas encurtadas.
- `InterfaceTest` (41): abrem cada Activity a sério e verificam o plano do mês, o "Já investi" (todos de uma vez e um de cada vez), o seletor de mês por ano, o mês e o ano escolhidos no cartão da receita, guardar a receita, rodar o ecrã sem perder o que foi escrito, a navegação por Intents, o menu, o tema, o idioma, a partilha, o histórico por ano, a rentabilidade, o novo registo e a edição, gerir tipos de ativo, a ordenação guardada nas preferências, 15 anos de registos (lista e gráfico encurtados), os anos fechados do histórico, apagar um tipo de fábrica, o "Sobre o projeto" (abre o navegador interno com o endereço no Intent, só o GitHub fica dentro da app), o título das Definições no idioma escolhido (em Android 12), os valores e o apagar com confirmação.
- `TraducoesTest` (3): o inglês tem exatamente os mesmos textos e marcadores (`%1$s`...) que o português e não deixa nada por traduzir.
- `FormatoTest` (4): leitura dos números escritos pelo utilizador (`1.500,50` e `1,500.50`).

Não há testes instrumentados (em emulador ou telemóvel).

## Os seus parâmetros do protocolo

Os valores de fábrica (tipos de ativo, matriz por idade, divisão dos ETFs, zonas de dívida) são exemplos. Pode alterá-los dentro da app (**Os meus valores > Gerir tipos de ativo**) ou, em **Dados > Parâmetros do protocolo**, importar um `.json` só com o que quer alterar (um valor `null` retira uma entrada, por exemplo uma fase):

```json
{
  "pie_core": { "ETF1": 0.6, "ETF2": 0.4 },
  "matriz_idade": { "23-30": { "etfs": 0.4, "acoes": 0.2, "cripto": 0.1, "terras": 0.15, "reserva": 0.15, "renda_fixa": 0 } }
}
```

Ficam guardados só no telemóvel. Não os ponha no repositório.

## Estado do projeto

A app compila e os 142 testes passam. Foi experimentada num telemóvel Android real (Samsung), com os dados de exemplo: plano do mês, "Já investi" em partes, criar um tipo de ativo, rentabilidade, histórico, cópia de segurança, partilha e lembrete.

Limites conhecidos:

- os valores da carteira são escritos à mão (não há cotações automáticas);
- as percentagens da divisão da receita (50% necessidades, 15% desejos) e as zonas de dívida estão fixas no código;
- não há bloqueio da app com PIN ou biometria;
- não há registo de despesas, só da receita mensal.

Trabalho futuro: juntar o registo diário de despesas e receitas e tornar a app numa aplicação de finanças pessoais completa, ao estilo do Bluecoins.

## Decisões e limites

- **Repartição do aporte:** quanto cada tipo deveria valer depois do aporte (meta × novo total). Quem está abaixo recebe o que lhe falta; se o aporte chega para todos, o resto reparte-se pelas metas; se não chega, reparte-se proporcionalmente. É uma regra desta app, não do protocolo.
- **Backup automático do Android:** `allowBackup` está ligado e as regras (`res/xml/backup_rules.xml` e `data_extraction_rules.xml`) incluem a base de dados e as preferências, para recuperar os dados ao mudar de telemóvel. Se preferir que nada saia do aparelho, troque os `<include>` por `<exclude>` ou ponha `android:allowBackup="false"`.
- **Dados lidos e escritos num thread à parte:** a base de dados nunca é acedida no thread principal; o resultado volta ao ecrã por callback, e o ecrã ignora a resposta se entretanto fechou.
- **Lista no `ListView` só no Histórico:** nos outros ecrãs as listas são curtas e estão dentro de um `ScrollView`, por isso usam os mesmos adapters mas acrescentados a um `LinearLayout` (um `ListView` dentro de um `ScrollView` não funciona bem).
- **Números:** em português usam o formato `1500,00 €`; nos outros idiomas seguem o do aparelho.
- **Versões:** `minSdk` 26 (Android 8), `compileSdk` e `targetSdk` 34.
- **Aportes de cada período:** vêm da diferença do capital investido entre registos (se descer, conta como levantamento). Em registos sem capital investido usam-se os aportes guardados.
- Se apagar um registo de rentabilidade num aparelho, o "Juntar" pode trazê-lo de volta do outro; apague-o nos dois.
- **"Já investi" por tipo:** ao marcar o primeiro tipo do mês, o plano desse mês fica fixado (campo `previsto`) e a receita bloqueada, para que os valores dos restantes não mudem por os primeiros já terem sido somados aos totais. A opção "somar aos totais" escolhe-se nesse momento e vale para o mês todo. Ficheiros antigos sem `previsto` contam como investidos por inteiro.
- **README dentro da app:** a `WebView` precisa da permissão INTERNET e de JavaScript (o GitHub não mostra o README sem ele). Por isso só as páginas `https` de `github.com` abrem lá dentro; tudo o resto vai para o navegador do telemóvel. Nenhum dado da app é enviado.
- **Lembrete mensal:** o `AlarmManager` usa `setAndAllowWhileIdle` (pode atrasar uns minutos, mas não precisa da permissão especial de alarmes exatos). Os alarmes perdem-se quando o telemóvel desliga, por isso o `ArranqueRecetor` volta a marcá-lo no `BOOT_COMPLETED`, e a app volta a marcá-lo sempre que abre. O recetor lê a base de dados fora do thread principal (`goAsync` + o Executor do repositório).
- **Estilo do código:** segue o das aulas (campos com `m`, parâmetros com `p`, booleanos com `b`, ids com `id`, `init()` com bindings e behaviors, listeners guardados em campos, `}//nomeDoMetodo`) e está comentado em todos os ficheiros.
- **Títulos no idioma da app:** o Android lê o `android:label` de cada ecrã no idioma do telemóvel; a `BaseActivity` volta a lê-lo com o idioma escolhido na app (`tituloNoIdiomaDaApp`).
- **Meses já investidos não mudam:** ao marcar o primeiro tipo ficam guardados o plano dos tipos de ativo (`previsto`) e a divisão da receita (`quotas`). Mudar depois as metas, apagar tipos ou mudar as definições (dívida, fundo de emergência) só afeta os meses ainda por investir.
- **Tipos escondidos:** saem do plano e as metas dos restantes são reescaladas; o aviso de soma da matriz continua a contar todos os tipos da fase.
- **Registos de rentabilidade:** os quatro tipos de base têm coluna própria (formato da versão web); a renda fixa e os tipos criados vão no campo `outros`. A reserva fica sempre de fora.
