# Plano de produto da cópia claudiof18

## Prioridade confirmada — menu inicial e M3U misto

Ao abrir com uma fonte, escolher TV ao vivo, Filmes ou Séries antes de percorrer listas. Manter seções desligadas fora do menu, voltar à escolha pelo botão Voltar e reutilizar as telas atuais. A referência é o comportamento descrito do HotPlayer. Não há código de terceiros nesta implementação do menu.

Implementação atual: a seção escolhida é carregada isoladamente, com sincronização de filmes e séries independente.

Catálogo opcional: após confirmação explícita da origem, uma lista M3U pode complementar categorias e metadados com a API compatível do mesmo provedor. A ordem dos títulos pode seguir o provedor ou ser alfabética. Validar no aparelho a tela larga, a prévia e as fontes com formatos diferentes.

Amostra anonimizada de oito entradas. Os três primeiros itens são canais, inclusive os dos grupos Filmes e Séries sem extensão. O quarto é filme. Os quatro restantes são episódios de títulos distintos, inclusive um 1x02 dentro de /movie/. Validar em lista real apenas no aparelho do usuário. Acompanhar agrupamento, proteção por PIN e atualizações da fonte.

1. **Confiabilidade da versão atual.** Reproduzir os testes nas quatro variantes, confirmar atualização sem perda de favoritos e restaurar um backup em ambiente isolado. Critério de saída: relatórios sem falhas e dados preservados.
2. **Guia com controle remoto.** A primeira melhoria reduz o trabalho para escolher o foco. Medir tempo entre tecla e seleção em TV de entrada, incluindo listas grandes, grupos filtrados e retorno do player. Comparar com a base 4a56116 antes de ajustar outros limites.
3. **Reprodução.** Validar HLS, MPEG-TS, áudio, recuperação de falhas e limites de conexões do Multiview com fontes autorizadas. Verificar a comunicação de erros quando o provedor não oferece replay.
4. **Distribuição.** Definir identidade, assinatura, canais de atualização e destino dos links antes de publicar uma versão independente.

[Plano histórico](docs/ROADMAP.md) e [versão anterior](docs/ROADMAP%202.md) explicam a demanda. Backup e Multiview já existem no código. Reavaliar lacunas com testes antes de criar novas telas. Consulte também [relatos](docs/USER_COMPLAINTS.md).

- Em validação: integração automática de catálogos compatíveis, navegação de séries por temporada e redução de trabalho redundante na atualização de filmes.
