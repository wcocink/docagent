# Registro de erros e decisões

Preencha ao errar uma questão de simulado ou ao tomar uma decisão de arquitetura.

## Erros de simulado

| Data | Domínio | Serviço/tema | Por que errei | Regra para lembrar |
| --- | --- | --- | --- | --- |
|  |  |  |  |  |

## Pares de decisão (preciso explicar sem consulta)

| Opção A | Opção B | Escolho A quando... | Escolho B quando... |
| --- | --- | --- | --- |
| Knowledge Bases | RAG próprio | Quero **mínimo de esforço operacional**, prazo curto, time pequeno, documentos simples (PDF, texto). Ex.: 500 PDFs de runbooks, 3 pessoas, 2 semanas | Preciso de **controle fino**: chunking customizado (tabelas, código), retrieval híbrido, reranking, filtros por cliente (multi-tenant), vector store já existente (ex.: pgvector) ou fonte fora da AWS |
| Guardrails | Filtro no código | Preciso de proteção de **conteúdo** padronizada, rápida de ativar, configurável sem deploy e auditável (tópicos proibidos, dados pessoais, conteúdo nocivo), na entrada e na saída | A regra é **específica do negócio** ou determinística (formato de ID, limite de reembolso) ou é **autorização** (o aluno só vê as próprias compras). Autorização nunca é papel do Guardrails, resolve com IAM e lógica do app |
| Bedrock Agents | Orquestração com Step Functions |  |  |
| Usuário IAM | IAM Identity Center | Conta no plano Free (Identity Center indisponível), estudo individual. Exigir MFA e evitar access keys de longa duração (`aws login`) | Várias contas ou pessoas, credenciais temporárias, SSO corporativo (conta fora do plano Free ou com recursos avançados ativados) |

Regra rápida (2026-11-24): "gerenciado / menos operação" aponta para Knowledge Bases. "Controle total / lógica customizada" aponta para RAG próprio. Comece pela KB e só migre quando medir que a qualidade não basta (evals no M7). Confira o preço do vector store antes de criar (alguns têm custo fixo por hora).

Regra rápida (2026-11-26): Guardrails filtra **conteúdo**, o código decide **permissão**. Em produção usa-se os dois (defesa em profundidade). Confirmar na doc atual a lista de recursos do Guardrails no M5.

## Glossário de conceitos de RAG (2026-11-24)

| Conceito | O que é | Para quê |
| --- | --- | --- |
| RAG (Retrieval-Augmented Generation) | Busca trechos relevantes nos documentos e os entrega ao modelo, que gera a resposta com base neles | Respostas baseadas nos seus dados |
| Chunking | Cortar o documento em pedaços menores | O modelo e a busca trabalham com trechos |
| Chunking customizado | Cortar respeitando a estrutura (seção, função, tabela inteira) | Evitar separar pergunta e resposta |
| Embedding | Transforma texto em vetor numérico; sentidos parecidos ficam próximos. O vetor serve **só para a busca**, o LLM recebe texto | Busca por sentido |
| Retrieval híbrido | Busca vetorial + busca por palavra-chave (BM25), combinadas | Cobrir sinônimos e termos exatos (IDs, códigos) |
| Reranking | Um modelo reordena os candidatos (ex.: 50 para 5) lendo pergunta + trecho | Mais precisão, com mais latência e custo |

Analogia do RAG: prova com consulta. O LLM sozinho responde de memória, com RAG alguém acha a página certa do livro e a coloca na mesa antes de ele responder (Recuperar, Aumentar o prompt, Gerar).

## Arquitetura (o que fica onde)

- **Seu código Java:** chunking, consulta híbrida, montagem do prompt, orquestração.
- **Bedrock:** modelos de embedding, LLM (Converse API) e reranking (confirmar na doc atual).
- **Sua conta AWS:** onde o app roda (Lambda ou ECS/Fargate, decisão pendente), S3 para documentos, vector store para vetores, IAM role para autenticar as chamadas.
- **CDK:** descreve e implanta a infraestrutura. O Java do CDK **não é o app de IA**: ele roda no seu PC, gera um template do CloudFormation, e o CloudFormation cria os recursos na AWS.
- **Personalidade/tom do agente:** system prompt (Prompt Management), independente de KB ou RAG.
- **Dados em tempo real do cliente:** agente com tool (M4), não RAG.
- **Knowledge Base × Project do Claude:** o Project é um RAG gerenciado para uso pessoal no app, a KB do Bedrock é componente para entregar a clientes por API.

## Conceitos de infraestrutura vistos no M0 (cobertos na prova como conceito, não como sintaxe)

| Conceito | Resumo |
| --- | --- |
| IaC | Infraestrutura descrita em código: reprodutível, versionada, revisável |
| CDK | Escreve a infra em Java (ou outra linguagem) e gera um template do CloudFormation |
| `cdk synth` | Gera o template, não cria nada |
| `cdk bootstrap` | Preparação única por conta e região (bucket de apoio, roles, repositório de imagens). Resolve o problema do ovo e da galinha do CDK |
| `cdk deploy` / `cdk destroy` | Cria e apaga os recursos via CloudFormation |
| Root × usuário IAM | O root nasce com a conta e não pode ser restringido: trancar com MFA e usar só para billing e fechar a conta. Menor privilégio no dia a dia |

## Lições do ambiente (2026-11-23 a 2026-12-01)

- Conta nova pode ser **suspensa para verificação antifraude**. O e-mail legítimo passou em SPF, DKIM e DMARC. Documentos foram enviados respondendo ao próprio e-mail, a conta foi liberada em ~3 dias.
- Plano Free: Identity Center e Organizations indisponíveis, sem cross-Region inference no Bedrock.
- Em `eu-central-1`, o Claude só aparece via inference profile. Há modelos de texto, embedding e reranking `ON_DEMAND` de outros provedores.
- Erro `Error 002: Access to Bedrock models is not allowed for this account` é restrição no nível da conta e só o suporte resolve (caso aberto em 2026-11-30, encaminhado à equipe interna em 2026-12-01).
- O app CDK exige `-c alertEmail` em **todo** comando que o executa, inclusive `bootstrap`.
- CDK CLI exige Node 22 ou 24 (Node 20 fora de suporte desde 2026-10-29).
- O repositório já vinha com um modelo de ADR (`docs/adr/0001-region-and-iac.md`). Olhar a pasta inteira antes de criar arquivos novos.

## Decisões pendentes

- Onde rodar o app: Lambda × ECS.
- Qual vector store (custo fixo por hora).
- Reduzir as permissões do usuário de estudo (hoje AdministratorAccess) e a execution policy do bootstrap.
- Opcional na stack: alerta de 100% real e lifecycle para versões antigas do bucket.
