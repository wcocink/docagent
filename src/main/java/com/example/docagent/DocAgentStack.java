package com.example.docagent;

import java.util.List;

import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.budgets.CfnBudget;
import software.amazon.awscdk.services.s3.BlockPublicAccess;
import software.amazon.awscdk.services.s3.Bucket;
import software.amazon.awscdk.services.s3.BucketEncryption;
import software.constructs.Construct;

/**
 * M0: base do projeto.
 * - Alerta de custo (AWS Budgets) com e-mail.
 * - Bucket S3 para os documentos de engenharia que a Knowledge Base (M2) vai ingerir.
 *
 * Uso: cdk deploy -c alertEmail=voce@exemplo.com [-c monthlyBudgetUsd=30]
 */
public class DocAgentStack extends Stack {

    public DocAgentStack(final Construct scope, final String id, final StackProps props) {
        super(scope, id, props);

        String email = (String) this.getNode().tryGetContext("alertEmail");
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Informe o e-mail do alerta: cdk deploy -c alertEmail=voce@exemplo.com");
        }
        String limitStr = String.valueOf(this.getNode().tryGetContext("monthlyBudgetUsd"));
        double limit = Double.parseDouble(limitStr);

        CfnBudget.Builder.create(this, "MonthlyBudget")
                .budget(CfnBudget.BudgetDataProperty.builder()
                        .budgetType("COST")
                        .timeUnit("MONTHLY")
                        .budgetLimit(CfnBudget.SpendProperty.builder()
                                .amount(limit)
                                .unit("USD")
                                .build())
                        .build())
                .notificationsWithSubscribers(List.of(
                        alert("ACTUAL", 50, email),
                        alert("ACTUAL", 80, email),
                        alert("FORECASTED", 100, email)))
                .build();

        Bucket.Builder.create(this, "DocsBucket")
                .encryption(BucketEncryption.S3_MANAGED)
                .blockPublicAccess(BlockPublicAccess.BLOCK_ALL)
                .enforceSsl(true)
                .versioned(true)
                // Ambiente de estudo: destruir tudo com `cdk destroy` ao fim do lab.
                .removalPolicy(RemovalPolicy.DESTROY)
                .autoDeleteObjects(true)
                .build();
    }

    private static CfnBudget.NotificationWithSubscribersProperty alert(
            String type, double thresholdPercent, String email) {
        return CfnBudget.NotificationWithSubscribersProperty.builder()
                .notification(CfnBudget.NotificationProperty.builder()
                        .notificationType(type)
                        .comparisonOperator("GREATER_THAN")
                        .threshold(thresholdPercent)
                        .thresholdType("PERCENTAGE")
                        .build())
                .subscribers(List.of(CfnBudget.SubscriberProperty.builder()
                        .subscriptionType("EMAIL")
                        .address(email)
                        .build()))
                .build();
    }
}
