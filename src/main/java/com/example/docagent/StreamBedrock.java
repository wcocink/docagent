package com.example.docagent;

import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeAsyncClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseStreamRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseStreamResponseHandler;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.TokenUsage;

/**
 * M1, passo 2: ConverseStream. A resposta chega em pedacos (eventos) e e impressa na hora.
 *
 * Uso: mvn -q compile exec:java@stream -Dexec.args="[maxTokens] [pergunta livre]"
 *
 * ConverseStream so existe no cliente ASSINCRONO (BedrockRuntimeAsyncClient) e a AWS CLI nao o suporta.
 * stopReason chega no evento messageStop e usage/latencia no evento metadata, ou seja, so no FIM do fluxo.
 */
public class StreamBedrock {

    private static final Region REGION = Region.EU_CENTRAL_1;
    private static final String MODEL_ID = "openai.gpt-oss-20b-1:0";
    private static final String SYSTEM_PROMPT =
            "You are an assistant for engineering documentation. Answer in Portuguese.";

    public static void main(String[] args) {
        // Sempre explicito. Modelo de raciocinio: o teto precisa cobrir raciocinio + resposta.
        int maxTokens = args.length > 0 ? Integer.parseInt(args[0]) : 800;
        String question = args.length > 1
                ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                : "Explain in 5 short bullet points why ADRs help engineering teams.";

        long start = System.nanoTime();
        AtomicLong firstChunk = new AtomicLong(-1);   // primeiro pedaco de qualquer tipo
        AtomicLong firstText = new AtomicLong(-1);    // primeiro pedaco da RESPOSTA (texto)
        AtomicInteger deltas = new AtomicInteger();
        AtomicReference<String> stopReason = new AtomicReference<>("?");
        AtomicReference<TokenUsage> usage = new AtomicReference<>();

        ConverseStreamResponseHandler handler = ConverseStreamResponseHandler.builder()
                .subscriber(ConverseStreamResponseHandler.Visitor.builder()
                        .onContentBlockDelta(chunk -> {
                            long now = System.nanoTime();
                            firstChunk.compareAndSet(-1, now);
                            deltas.incrementAndGet();
                            String text = chunk.delta().text();   // null nos pedacos de raciocinio
                            if (text != null) {
                                firstText.compareAndSet(-1, now);
                                System.out.print(text);
                                System.out.flush();
                            }
                        })
                        .onMessageStop(event -> stopReason.set(event.stopReasonAsString()))
                        .onMetadata(event -> usage.set(event.usage()))
                        .build())
                .onError(error -> System.err.println("\nErro no stream: " + error.getMessage()))
                .build();

        ConverseStreamRequest request = ConverseStreamRequest.builder()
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

        try (BedrockRuntimeAsyncClient client = BedrockRuntimeAsyncClient.builder().region(REGION).build()) {
            client.converseStream(request, handler).get();
        } catch (ExecutionException e) {
            System.err.println("Falha na chamada ao Bedrock: " + e.getCause().getMessage());
            System.exit(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.exit(1);
        }

        long end = System.nanoTime();
        System.out.println();
        System.out.println("---");
        System.out.println("pedacos (deltas)            : " + deltas.get());
        System.out.println("1o pedaco (raciocinio/texto): " + ms(start, firstChunk.get()));
        System.out.println("1o texto da resposta        : " + ms(start, firstText.get()));
        System.out.println("tempo total                 : " + ms(start, end));
        System.out.println("stopReason                  : " + stopReason.get());
        TokenUsage u = usage.get();
        if (u != null) {
            System.out.println("inputTokens / outputTokens  : " + u.inputTokens() + " / " + u.outputTokens());
        }
        if ("max_tokens".equals(stopReason.get())) {
            System.err.println("ATENCAO: resposta cortada por max_tokens. maxTokens precisa cobrir raciocinio + resposta.");
            System.exit(2);
        }
    }

    private static String ms(long start, long moment) {
        return moment < 0 ? "n/a" : ((moment - start) / 1_000_000) + " ms";
    }
}
