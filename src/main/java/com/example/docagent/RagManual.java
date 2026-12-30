package com.example.docagent;

import java.util.Arrays;
import java.util.List;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.KnowledgeBaseQuery;
import software.amazon.awssdk.services.bedrockagentruntime.model.KnowledgeBaseRetrievalConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.model.KnowledgeBaseRetrievalResult;
import software.amazon.awssdk.services.bedrockagentruntime.model.KnowledgeBaseVectorSearchConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrieveRequest;
import software.amazon.awssdk.services.bedrockagentruntime.model.VectorSearchBedrockRerankingConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.model.VectorSearchBedrockRerankingModelConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.model.VectorSearchRerankingConfiguration;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;

/**
 * M2, geracao a mao: a Knowledge Base BUSCA (Retrieve, com reranking) e NOS montamos o prompt
 * e chamamos o Converse. Quem controla o prompt e o codigo, nao a KB.
 *
 * O id da KB vem da variavel de ambiente KB_ID (nao e segredo, mas fica fora do codigo).
 *
 * Uso: KB_ID=DFTJZGPJTO mvn -q compile exec:java@rag -Dexec.args="How long does a database failover take?"
 */
public class RagManual {

    private static final Region REGION = Region.EU_CENTRAL_1;
    private static final String MODEL_ID = "openai.gpt-oss-20b-1:0";
    private static final String RERANK_MODEL_ARN =
            "arn:aws:bedrock:eu-central-1::foundation-model/amazon.rerank-v1:0";
    private static final int TOP_K = 6;
    // O gpt-oss gasta tokens "pensando" antes do texto: maxTokens folgado para nao cortar a resposta.
    private static final int MAX_TOKENS = 1500;

    private static final String SYSTEM_PROMPT = """
            You answer questions about engineering documents using ONLY the text inside <context>.
            If the context does not contain the answer, reply exactly: "I don't know based on the provided documents."
            Do not use outside knowledge. Mention the source file name(s) you used.
            Be concise.""";

    public static void main(String[] args) {
        String kbId = System.getenv("KB_ID");
        if (kbId == null || kbId.isBlank()) {
            System.err.println("Defina a variavel de ambiente KB_ID com o id da Knowledge Base.");
            System.exit(1);
        }
        String question = args.length > 0
                ? String.join(" ", Arrays.copyOfRange(args, 0, args.length))
                : "How long does a database failover take?";

        try (BedrockAgentRuntimeClient kb = BedrockAgentRuntimeClient.builder().region(REGION).build();
             BedrockRuntimeClient llm = BedrockRuntimeClient.builder().region(REGION).build()) {

            // Passo 1: a KB busca os trechos e o reranker reordena (so busca, nao gera texto).
            RetrieveRequest retrieve = RetrieveRequest.builder()
                    .knowledgeBaseId(kbId)
                    .retrievalQuery(KnowledgeBaseQuery.builder().text(question).build())
                    .retrievalConfiguration(KnowledgeBaseRetrievalConfiguration.builder()
                            .vectorSearchConfiguration(KnowledgeBaseVectorSearchConfiguration.builder()
                                    .numberOfResults(TOP_K)
                                    .rerankingConfiguration(VectorSearchRerankingConfiguration.builder()
                                            .type("BEDROCK_RERANKING_MODEL")
                                            .bedrockRerankingConfiguration(
                                                    VectorSearchBedrockRerankingConfiguration.builder()
                                                            .numberOfRerankedResults(TOP_K)
                                                            .modelConfiguration(
                                                                    VectorSearchBedrockRerankingModelConfiguration.builder()
                                                                            .modelArn(RERANK_MODEL_ARN)
                                                                            .build())
                                                            .build())
                                            .build())
                                    .build())
                            .build())
                    .build();

            List<KnowledgeBaseRetrievalResult> results = kb.retrieve(retrieve).retrievalResults();

            // Passo 2: monta o contexto com o texto de cada trecho e o nome do arquivo de origem.
            StringBuilder context = new StringBuilder();
            System.out.println("--- trechos recuperados (ordem do reranker) ---");
            for (int i = 0; i < results.size(); i++) {
                KnowledgeBaseRetrievalResult r = results.get(i);
                String uri = r.location().s3Location().uri();
                String file = uri.substring(uri.lastIndexOf('/') + 1);
                System.out.printf("%d. %s (score %.6f)%n", i + 1, file, r.score());
                context.append("[source: ").append(file).append("]\n")
                        .append(r.content().text()).append("\n\n");
            }

            String userText = "<context>\n" + context + "</context>\n\nQuestion: " + question;

            // Passo 3: chamamos o Converse nos mesmos moldes do HelloBedrock, mas com o contexto no prompt.
            ConverseRequest request = ConverseRequest.builder()
                    .modelId(MODEL_ID)
                    .system(SystemContentBlock.builder().text(SYSTEM_PROMPT).build())
                    .messages(Message.builder()
                            .role(ConversationRole.USER)
                            .content(ContentBlock.fromText(userText))
                            .build())
                    .inferenceConfig(InferenceConfiguration.builder()
                            .maxTokens(MAX_TOKENS)
                            .temperature(0.2f)
                            .build())
                    .build();

            ConverseResponse response = llm.converse(request);

            String answer = null;
            for (ContentBlock block : response.output().message().content()) {
                if (block.text() != null) {
                    answer = block.text();
                }
            }

            System.out.println("\n--- resposta ---");
            System.out.println("stopReason  : " + response.stopReasonAsString());
            System.out.println("inputTokens : " + response.usage().inputTokens());
            System.out.println("outputTokens: " + response.usage().outputTokens());
            System.out.println("latencyMs   : " + response.metrics().latencyMs());

            if (answer == null || response.stopReason() == StopReason.MAX_TOKENS) {
                System.err.println("ATENCAO: resposta incompleta (stopReason="
                        + response.stopReasonAsString() + "). Aumente MAX_TOKENS.");
                System.exit(2);
            }
            System.out.println("resposta    : " + answer);

        } catch (RuntimeException e) {
            System.err.println("Falha na chamada: " + e.getMessage());
            System.exit(1);
        }
    }
}
