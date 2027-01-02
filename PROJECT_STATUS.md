# Situação da branch codex/auditoria

Base 4a56116 (0.17.5). Auditoria estrutural do código, histórico, dependências declaradas, esquemas, configuração de build e documentação. Revisão manual concentrada no guia, dados locais e site. Ainda faltam validação em aparelho e reprodução com provedor real. Sem alteração da main, de contas, serviços públicos ou bancos pessoais.

## Evidências locais

- A normalização de gradlew.bat eliminou a divergência CRLF após o clone. O diff ignorando finais de linha ficou vazio para esse arquivo.
- Guia: sete testes JUnit 4.13.2 executados isoladamente com o compilador Kotlin do Gradle 8.13 (GuideDirectionRepeatGateTest e GuideEntryOrderTest). Comparação temporária com a função anterior produziu a mesma escolha nas 4.608 combinações de visibilidade, ordem, foco permitido e destaque. Não houve medição de velocidade em TV.
- SQLite em memória: criação das tabelas e índices exportados nas versões 2 a 20 e PRAGMA integrity_check com sucesso nas 19 bases vazias. Esta verificação não exercita a transferência de registros.
- Site: 256 páginas geradas em 32 idiomas, 257 páginas verificadas pelo comando check. Chromium em pt-BR a 360×800 e 1366×800. O erro do rótulo persistente foi reproduzido nas duas larguras. Após a correção, tools/test_site.py confirmou cópia do endereço, retorno a “Copiar”, largura e navegação para instalação.
- GitHub: após a inclusão do repositório na integração, a branch codex/auditoria foi enviada e o SHA remoto conferido. Sem lançamento público.

## Ambiente

Na sessão Cloud, JDK 17 em /tmp/jdk, SDK 36 e Build Tools 35.0.0 em /tmp/sdk. Cache, proxy e certificados configurados temporariamente em /tmp/envtv. Esses caminhos são descartáveis. Em outra máquina, siga o README. A imagem inicial tinha apenas o runtime Java 21. O SDK indicou ausência de Platform-Tools, necessários para adb.

## Menu e importação

O APK GithubDebug com menu foi testado pelo usuário. Antes da alteração do XMLTV, a suíte GithubDebug completou 2.288 casos, com 2.284 aprovados e quatro ignorados. A importação e a nova sincronização de um catálogo anônimo grande mantiveram os totais no banco local. A lista e o relatório de volume não fazem parte do repositório.

## Guia da playlist

O teste de regressão em servidor local reproduziu HTTP 404 em /panel/get.php/xmltv.php. O arquivo de programação fica no mesmo diretório da playlist em servidores compatíveis. Os arquivos públicos BR1 e BR2 do epgshare01 responderam com gzip e XMLTV válido durante a verificação. A resposta do provedor privado precisa ser conferida no aparelho.

Após a correção do guia, assembleGithubDebug passou e os testes selecionados de guias, EPG, Xtream, login, menu e M3U tiveram 358 aprovações, 0 ignorados e nenhuma falha. A assinatura de depuração é a mesma da versão anterior.

## Carga sob demanda e menu

Implementada a carga por seção: ao escolher TV ao vivo, o ViewModel de filmes/séries não é criado e a sincronização fica limitada à seção aberta. Filmes e séries mantêm carimbos independentes. O menu lateral segue Meu histórico, TV ao vivo, Filmes, Séries, Biblioteca e Rádio. Os testes direcionados de VOD, menu, login e M3U passaram; falta validar os tempos percebidos no aparelho.

A leitura de capas Xtream foi ampliada para os campos comuns dos painéis (`cover`, `cover_big`, `cover_large`, `stream_icon`). Display & playback oferece ordem do provedor ou alfabética para categorias VOD.

## Investigação das categorias ausentes

Uma comparação privada entre a lista M3U fornecida e o catálogo do mesmo provedor constatou que as categorias de serviços mostradas no vídeo não constam como grupos de séries na lista, mas estão disponíveis na API de catálogo compatível com Xtream. Uma consulta somente de categorias respondeu HTTP 200. Foi implementada integração opcional por origem confirmada, com IDs distintos para itens do painel e sem redirecionamento de credenciais; é necessário validar no aparelho. Não foi determinada a origem das notas mostradas pelo outro aplicativo.

Na importação M3U, a ordem das categorias segue sua primeira aparição na lista. Os títulos recebem posição persistida no banco v21 e podem ser ordenados pelo provedor ou nome. Na tela larga, detalhes incluem capa, episódios e prévia silenciosa opcional. Uma rodada direcionada passou antes dos últimos ajustes; a suíte completa está sendo repetida. A validação visual e de reprodução no aparelho permanece pendente.

Favoritos e adicionados recentemente têm atalhos próprios. Para não confundir atualização com inclusão, o atalho de séries recentes exclui fontes Xtream e M3U cujo histórico de datas não é confiável. No provedor analisado, a API de séries não forneceu data de inclusão. Após correções de foco, 67 testes direcionados passaram; a suíte completa do código final está em execução.

A suíte completa `testGithubDebugUnitTest` terminou com 2.313 testes, nenhuma falha e quatro ignorados. A validação visual da nova tela, da reprodução e dos dados reais do provedor em um aparelho Android continua pendente.

## Integração automática e tela de séries (em validação)

A consulta ao catálogo compatível de uma lista M3U passa a ocorrer automaticamente quando a seção de filmes ou séries é aberta, sem opção separada. O catálogo original permanece disponível se o serviço não for compatível ou falhar. As categorias do catálogo e da lista com o mesmo nome são apresentadas juntas. A tela larga de séries foi reorganizada em capa/temporadas, episódios da temporada e prévia/descrição; a lista inferior duplicada foi removida. A sincronização evita regravar filmes sem alterações. As mudanças ainda exigem validação automatizada e visual no aparelho.

A importação de episódios M3U foi agrupada em transações menores para evitar uma gravação separada por série. Também foi ajustada a sincronização Xtream para manter títulos que aparecem em mais de uma categoria, preservando a identidade anterior em uma delas. O ganho real de tempo ainda não foi medido em dispositivo.

A rodada direcionada das mudanças passou: 63 testes, sem falhas ou ignorados, cobrindo M3U, Xtream, categorias, temporadas e navegação. A suíte geral desta revisão não foi executada por solicitação do usuário. A aparência, a reprodução, o catálogo real e o tempo de carregamento ainda dependem de validação no aparelho.
