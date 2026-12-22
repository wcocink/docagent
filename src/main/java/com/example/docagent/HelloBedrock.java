package com.example.docagent;

import java.util.Arrays;

import software.amazon.awssdk.regions.Region;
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
 * M1, passo 1: a mesma chamada que foi feita na CLI, agora em Java.
 *
 * Uso: mvn -q compile exec:java@hello -Dexec.args="[maxTokens] [pergunta livre]"
 * (a execution "hello" do pom aponta para esta classe; o `cdk synth` continua usando DocAgentApp)
 *
 * Credenciais: cadeia padrão do SDK (a mesma sessão do `aws login`). Nada de chave no código.
 */
public class HelloBedrock {

    // Decisões registradas no ADR 0001 e no README (M0).
    private static final Region REGION = Region.EU_CENTRAL_1;
    private static final String MODEL_ID = "openai.gpt-oss-20b-1:0";
    private static final String SYSTEM_PROMPT =
            "You are an assistant for engineering documentation. Answer in Portuguese, in one sentence.";

    public static void main(String[] args) {
        // Sempre explícito: sem maxTokens o padrão é o máximo do modelo (custo sem teto).
        int maxTokens = args.length > 0 ? Integer.parseInt(args[0]) : 500;
        String question = args.length > 1
                ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                : "What is an ADR?";

        try (BedrockRuntimeClient client = BedrockRuntimeClient.builder().region(REGION).build()) {

            ConverseRequest request = ConverseRequest.builder()
                    .modelId(MODEL_ID)
                    .system(SystemContentBlock.builder().text(SYSTEM_PROMPT).build())
                    .messages(Message.builder()
                            .role(ConversationRole.USER)
                            .content(ContentBlock.fromText(question))
                            .build())
                    .inferenceConfig(InferenceConfiguration.builder()
                            .maxTokens(maxTokens)
                            .temperature(0.2f)
                            .build())
                    .build();

            ConverseResponse response = client.converse(request);

            String answer = null;
            boolean hasReasoning = false;
            for (ContentBlock block : response.output().message().content()) {
                if (block.text() != null) {
                    answer = block.text();
                }
                if (block.reasoningContent() != null) {
                    hasReasoning = true;
                }
            }

            System.out.println("stopReason  : " + response.stopReasonAsString());
            System.out.println("inputTokens : " + response.usage().inputTokens());
            System.out.println("outputTokens: " + response.usage().outputTokens());
            System.out.println("latencyMs   : " + response.metrics().latencyMs());
            System.out.println("raciocinio  : " + (hasReasoning ? "sim" : "nao"));

            // O bug silencioso: a chamada deu certo, mas pode nao ter resposta utilizavel.
            if (answer == null || response.stopReason() == StopReason.MAX_TOKENS) {
                System.err.println("ATENCAO: resposta incompleta (stopReason="
                        + response.stopReasonAsString() + "). Aumente maxTokens, que precisa "
                        + "cobrir raciocinio + resposta.");
                System.exit(2);
            }
            System.out.println("resposta    : " + answer);

        } catch (RuntimeException e) {
            System.err.println("Falha na chamada ao Bedrock: " + e.getMessage());
            System.exit(1);
        }
    }
}
