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

O Gradle chegou à geração de código Kotlin com o comando `./gradlew --no-configuration-cache --max-workers=4 :app:testGithubDebugUnitTest`. A validação completa segue em andamento.
