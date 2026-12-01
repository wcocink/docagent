# ADR 0001: Region and infrastructure as code

Status: accepted (2026-12-01)

## Context

Study project (AIP-C01). Data: public or sample documents only.

The AWS account is on the Free plan, which does not support cross-Region inference (global or geographic) for Bedrock. Models that expose only the `INFERENCE_PROFILE` inference type cannot be invoked. A RAG pipeline needs three model types in the same Region: text generation, embeddings and reranking.

On 2026-11-30, `aws bedrock list-foundation-models` showed, for in-Region `ON_DEMAND` inference:

| Region | Text generation | Embeddings | Reranking |
| --- | --- | --- | --- |
| eu-central-1 | gpt-oss-120b, Qwen3, Mistral and others | Titan Text Embeddings V2, Cohere Embed | Amazon Rerank 1.0, Cohere Rerank 3.5 |
| eu-west-1 | several | yes | no |
| eu-north-1 | Nova Lite and others | Titan Text Embeddings V2 | no |
| us-east-1 | Nova and several others | yes | Cohere Rerank 3.5 |

Claude models appeared only with `INFERENCE_PROFILE` in the Regions checked.

## Decision

- IaC: AWS CDK in Java.
- Region: `eu-central-1` (Frankfurt) for all resources.

## Alternatives considered

- `us-east-1`: has all three model types, but data would be processed outside the EU.
- `eu-west-1` and `eu-north-1`: no reranking model available in-Region.
- Upgrade to the Paid plan to use Claude through a geographic inference profile: deferred, to avoid billing beyond credits while learning.

## Consequences

- Claude models are not available while the account stays on the Free plan. Generation uses another provider's model, and the Converse API keeps the application code model-agnostic.
- Data stays in the EU (data residency).
- Revisit this decision if the account moves to the Paid plan or if model availability changes.
- Bedrock invocation is currently blocked on the account (`Error 002`), reproduced in both `eu-central-1` and `us-east-1`. This is an account-level issue, not a Region issue, and a support case is open.
