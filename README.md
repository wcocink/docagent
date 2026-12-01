# DocAgent

Assistente de documentação de engenharia (ADRs, runbooks, post-mortems) construído no Amazon Bedrock como projeto de estudo para a certificação AWS Certified Generative AI Developer – Professional (AIP-C01).

Use apenas documentos públicos ou de exemplo. Nunca documentos confidenciais do seu empregador.

## Milestones

| Milestone | Tema | Status |
| --- | --- | --- |
| M0 | Fundação: conta, CDK, alerta de custo | quase concluído (faltam acesso ao Bedrock e push) |
| M1 | Hello Bedrock: Converse API, streaming, Prompt Management | bloqueado até o suporte liberar a invocação de modelos |
| M2 | RAG com Knowledge Base | |
| M3 | RAG manual | |
| M4 | Agente com uma tool | |
| M5 | Segurança e Guardrails | |
| M6 | Custo e observabilidade | |
| M7 | Evals no CI | |
| M8 | Resiliência | |

## M0: checklist (atualizado em 2026-12-01)

1. [x] Criar a conta AWS pessoal e ativar MFA no usuário root. Não usar o root no dia a dia.
2. [x] Criar um usuário de acesso com a AWS CLI configurada. Foi usado um **usuário IAM** com MFA e `aws login`, porque o IAM Identity Center não está disponível na conta do plano Free. Hoje o usuário tem AdministratorAccess, **a reduzir para uma policy mínima**.
3. [x] Escolher a região e registrar no ADR 0001. **Decisão: `eu-central-1`**, registrada em `docs/adr/0001-region-and-iac.md`.
4. [ ] Acesso aos modelos do Bedrock. **Bloqueado:** toda invocação retorna `ValidationException: Error 002: Access to Bedrock models is not allowed for this account` (testado em `eu-central-1` e `us-east-1`). Caso aberto no AWS Support (Account and billing) em 2026-11-30, encaminhado à equipe interna de serviço. O modelo de acesso mudou: não há mais pedido de acesso na maioria dos modelos, e os da Anthropic anteriores ao Claude Opus 4.7 pedem um formulário de caso de uso.
5. [x] Instalar JDK 21, Maven e o CDK CLI. O CDK CLI exige **Node 22 ou 24** (Node 20 está fora de suporte), foi instalado o Node 24.
6. [x] Atualizar `cdk.version` no `pom.xml` (agora `2.275.0`) e rodar `mvn compile`.
7. [x] `cdk bootstrap` na conta e região escolhidas.
8. [x] `cdk deploy` e budget criado. O budget manual do console foi apagado, ficou só o do CDK.
9. [ ] Commit e push para um repositório público. O `.gitignore` já cobre `cdk.out/` e `target/`, e a busca por ID de conta e e-mail nos arquivos saiu vazia. Falta o commit (usar o e-mail `noreply` do GitHub) e o push.

## Comandos

O app lê o e-mail do contexto do CDK. **Todo comando que executa o app precisa do `-c alertEmail`**, inclusive `cdk bootstrap`.

```bash
mvn compile                                   # compila
cdk synth -c alertEmail=voce@exemplo.com      # gera o template (não cria nada)
cdk bootstrap -c alertEmail=voce@exemplo.com  # preparação única da conta e região
cdk deploy -c alertEmail=voce@exemplo.com     # cria a stack
cdk destroy -c alertEmail=voce@exemplo.com    # destrói a stack ao fim do lab
```

## Custos

Defina o teto mensal com `-c monthlyBudgetUsd=30` (padrão em `cdk.json`). O Budgets **só avisa, não bloqueia** o gasto. Antes de criar qualquer vector store, confira o preço atual: alguns têm custo fixo por hora. Rode `cdk destroy` ao fim de cada sessão de lab. O `cdk destroy` não remove a stack `CDKToolkit` do bootstrap (custo desprezível).

## Notas de ambiente

- Plano Free da AWS: não suporta cross-Region inference (global nem geográfico) no Bedrock, e IAM Identity Center e Organizations não estão disponíveis.
- Em 2026-11-30, em `eu-central-1` existiam modelos de texto `ON_DEMAND` (por exemplo `openai.gpt-oss-120b-1:0`, `qwen.qwen3-235b-a22b-2507-v1:0`), embeddings (`amazon.titan-embed-text-v2:0`) e reranking (`amazon.rerank-v1:0`, `cohere.rerank-v3-5:0`). Os modelos Claude apareciam só com `INFERENCE_PROFILE`. Reconferir com `aws bedrock list-foundation-models`, a lista muda.
- Ferramentas locais: o paginador da CLI trava listas longas, desative com `export AWS_PAGER=""`.

## Tarefas opcionais (só uma nota, sem se aprofundar)

- **Depois do M1:** fazer a mesma pergunta pela Converse API do Bedrock e pela API direta da Anthropic (Messages API) e comparar as duas requisições. Serve para responder, em entrevista, se já chamou os endpoints da Anthropic. A API direta exige conta, chave e saldo próprios, conferir o preço antes. Verificar também o que é o endpoint `bedrock-mantle` citado na doc do Bedrock.

## Estudo

Veja `docs/study-log.md` para o registro de erros, os pares de decisão e o glossário de RAG.
