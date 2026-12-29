# Plano de produto da cópia claudiof18

1. **Confiabilidade da versão atual.** Reproduzir os testes nas quatro variantes, confirmar atualização sem perda de favoritos e restaurar um backup em ambiente isolado. Critério de saída: relatórios sem falhas e dados preservados.
2. **Guia com controle remoto.** A primeira melhoria reduz o trabalho para escolher o foco. Medir tempo entre tecla e seleção em TV de entrada, incluindo listas grandes, grupos filtrados e retorno do player. Comparar com a base 4a56116 antes de ajustar outros limites.
3. **Reprodução.** Validar HLS, MPEG-TS, áudio, recuperação de falhas e limites de conexões do Multiview com fontes autorizadas. Verificar a comunicação de erros quando o provedor não oferece replay.
4. **Distribuição.** Definir identidade, assinatura, canais de atualização e destino dos links antes de publicar uma versão independente.

[Plano histórico](docs/ROADMAP.md) e [versão anterior](docs/ROADMAP%202.md) explicam a demanda. Backup e Multiview já existem no código. Reavaliar lacunas com testes antes de criar novas telas. Consulte também [relatos](docs/USER_COMPLAINTS.md).
