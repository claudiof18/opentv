# OpenTV — contexto da auditoria

Base claudiof18/opentv em 4a56116, 192 commits, 882 arquivos rastreados, 641 Kotlin e 260 com sufixo Test.kt. Só main no remoto durante a inspeção, sem PR aberto, issues desativadas e sem AGENTS.md prévio. Os números de issues do histórico remetem ao projeto de origem. A base 0.17.5 (54) inclui correções de HLS, Multiview, busca, foco e atualização de guia. O último commit da base amplia o site para 32 idiomas.

## Produto e fluxo

Player GPL de IPTV para Android TV, Fire TV, celulares e tablets. O usuário fornece o conteúdo. O app Apple é separado. Não há backend central próprio. Há conexões com provedores, serviços opcionais e dispositivos locais.

- Único módulo Gradle :app, variantes Github e Play, Debug e Release. API mínima 23, alvo e compilação 36. Gradle 8.13, AGP 8.10.1, Kotlin 2.2.10 e KSP. Versões em gradle/libs.versions.toml.
- Em app/src/main/java/app/opentv, core liga os serviços. data cuida de provedores, M3U, Xtream, Stalker, XMLTV, repositórios e atualização com WorkManager. OkHttp faz requisições. A interface usa Compose e ViewModels. player usa Media3/ExoPlayer.
- Room 2.8.4 e SQLite locais. OpenTvDatabase v20 tem 16 tabelas. Migrações registradas desde v2. A v1 pode ser recriada com perda de dados. Não há banco real de usuário disponível. Consulte app/schemas e DatabaseMigrationTest.
- Há código para guia, favoritos, filmes, séries, retomada, replay, gravações, rádio, legendas, controle parental, Multiview, pareamento, sincronização local e backup. Replay e reprodução simultânea dependem do provedor.
- docs/site.py gera o site estático. A página pública não executa o player Android. Consulte [arquitetura](docs/ARCHITECTURE.md), [privacidade](docs/PRIVACY.md), [testes](docs/TESTING.md) e [site](docs/WEBSITE.md).

## Riscos observados

O manifesto desativa o backup automático e aceita HTTP para provedores legados. Tráfego sem TLS pode expor credenciais. Priorizar HTTPS onde disponível e conferir a ocultação de dados nos diagnósticos. Em TVs de poucos recursos, medir navegação com guias grandes e sessões de vídeo simultâneas. A opção android.enableResourceOptimizations=false está obsoleta e requer validação em Fire TV antes da troca de AGP.

## Decisão de produto sobre listas mistas

O proprietário usa M3U. Antes, MainScreen abria a primeira aba e CatalogRepository.storePlaylist registrava todos os grupos como LIVE. A escolha inicial em MainScreen reutiliza os rótulos traduzidos e as abas. O importador MixedPlaylist separa entradas antes da normalização de canais. Caminhos /live/, rádio, replay e itens protegidos mantêm prioridade. Os marcadores S01E02 e 1x02 têm precedência sobre /movie/. Séries ficam agrupadas pelo nome base dentro do grupo e da fonte. O mesmo título em grupos diferentes pode representar versões diferentes.

A classificação faz parte da leitura da playlist. SourceKind.hasVod continua indicando uma API de catálogo separada. Com consentimento explícito por origem, uma fonte M3U pode adicionar o catálogo Xtream em IDs separados; apenas séries dessa API (`panel:`) buscam seus episódios na API. Episódios da própria lista continuam locais. O cadastro de uma fonte existente requer atualização para classificar as entradas. Não compartilhar arquivos, logs com endereços, credenciais ou bancos pessoais. O utilitário local tools/amostra-m3u.html emite somente formatos genéricos. Ele não permite testar a transmissão.

## Carga por seção

`OpenTvApp` não cria o ViewModel de VOD no primeiro desenho. A tela escolhida cria o carregamento correspondente (`MOVIE` ou `SERIES`) e os carimbos de sincronização são mantidos por tipo, evitando leitura de catálogos não selecionados. A ordem do rail é definida por `railTabs` em `MainScreen.kt`.

O banco v21 acrescenta a posição do título no provedor. A consulta opcional ao painel M3U exige confirmação do esquema, host e porta e não segue redirecionamentos. A prévia VOD é silenciosa e desligada por padrão. Sua validação com provedor real e controle remoto permanece necessária.

A partir desta alteração, listas M3U compatíveis consultam automaticamente o catálogo do próprio provedor, sem seguir redirecionamentos com credenciais. A apresentação reúne categorias equivalentes sem apagar os registros originais. A integração é carregada por seção, preservando a abertura sob demanda.
