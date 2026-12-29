# Trabalho no OpenTV

- Comunique-se em português brasileiro. Informe entregas, correções, testes, limites e próxima etapa com evidências.
- Antes de editar, confira branch, status, histórico, PROJECT_CONTEXT.md, PROJECT_STATUS.md, TODO.md, CONTRIBUTING.md e instruções locais. Compare o plano com código e testes atuais. Preserve mudanças de terceiros e mantenha uma forma de recuperação.
- Trabalhe em branch própria no remoto claudiof18/opentv. Resolva decisões técnicas rotineiras. Solicite intervenção para credenciais, gastos, negócio, permissões ausentes ou ações irreversíveis. Não publique releases por rotina.
- Preserve a licença GPL, a implementação independente e o funcionamento local. Nunca registre senhas, URLs privadas ou chaves. Não copie código de outros players. Traduza novas strings em todos os idiomas do app.
- Mantenha migrações Room, esquemas exportados e testes juntos. Não amplie a recriação destrutiva. Teste controle remoto e toque nas mudanças de interface.
- Execute `./gradlew :app:testGithubDebugUnitTest` antes de enviar. Para o site execute `python3 docs/site.py build`, `python3 docs/site.py check` e `python3 tools/test_site.py` com Playwright e Chromium. Registre falhas e diferencie testes isolados da suíte completa.
- Atualize situação, tarefas, planejamento, contexto, README e changelog conforme o impacto. Revise o diff e envie commits pequenos. Não altere links de distribuição do projeto original sem definir a distribuição deste fork.
