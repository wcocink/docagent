package com.example.docagent;

import java.util.Arrays;
import java.util.Map;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.PromptVariableValues;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;

/**
 * M1, passo final: chama um prompt gerenciado (Prompt Management) em vez de montar o pedido no codigo.
 *
 * O ARN da VERSAO do prompt vem da variavel de ambiente PROMPT_ARN (contem o ID da conta:
 * nunca colocar no codigo nem no git, o repositorio e publico).
 *
 * Uso: PROMPT_ARN="arn:aws:bedrock:...:prompt/ID:1" mvn -q compile exec:java@prompt -Dexec.args="pergunta livre"
 *
 * Regra da API: com prompt gerenciado NAO se envia system, inferenceConfig nem toolConfig
 * (ficam dentro do prompt). O prompt define system, modelo, temperature e maxTokens.
 */
public class PromptBedrock {

    private static final Region REGION = Region.EU_CENTRAL_1;

    public static void main(String[] args) {
        String promptArn = System.getenv("PROMPT_ARN");
        if (promptArn == null || promptArn.isBlank()) {
            System.err.println("Defina a variavel de ambiente PROMPT_ARN com o ARN da versao do prompt.");
            System.exit(1);
        }
        String question = args.length > 0
                ? String.join(" ", Arrays.copyOfRange(args, 0, args.length))
                : "What is an ADR?";

        try (BedrockRuntimeClient client = BedrockRuntimeClient.builder().region(REGION).build()) {

            ConverseRequest request = ConverseRequest.builder()
                    .modelId(promptArn) // o ARN da versao vai no campo modelId
                    .promptVariables(Map.of(
                            "question", PromptVariableValues.builder().text(question).build()))
                    .build();

            ConverseResponse response = client.converse(request);

            String answer = null;
            for (ContentBlock block : response.output().message().content()) {
                if (block.text() != null) {
                    answer = block.text();
                }
            }

            System.out.println("stopReason  : " + response.stopReasonAsString());
            System.out.println("inputTokens : " + response.usage().inputTokens());
            System.out.println("outputTokens: " + response.usage().outputTokens());
            System.out.println("latencyMs   : " + response.metrics().latencyMs());

            if (answer == null || response.stopReason() == StopReason.MAX_TOKENS) {
                System.err.println("ATENCAO: resposta incompleta (stopReason="
                        + response.stopReasonAsString() + "). O maxTokens esta DENTRO do prompt: "
                        + "crie uma nova versao com valor maior.");
                System.exit(2);
            }
            System.out.println("resposta    : " + answer);

        } catch (RuntimeException e) {
            System.err.println("Falha na chamada ao Bedrock: " + e.getMessage());
            System.exit(1);
        }
    }
}
