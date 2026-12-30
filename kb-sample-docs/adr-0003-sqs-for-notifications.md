# ADR 0003: Send customer notifications through Amazon SQS

Status: Accepted
Date: 2026-04-02
Owner team: Platform

## Context

Order confirmation emails and push notifications were sent synchronously from the checkout request. When the email provider was slow, checkout latency went above 8 seconds and some orders timed out.

## Decision

Checkout publishes a message to an Amazon SQS standard queue and returns immediately. A separate worker reads the queue and calls the email and push providers. Messages that fail five times move to a dead-letter queue. The visibility timeout is 60 seconds.

## Consequences

Checkout latency no longer depends on the notification providers. Because a standard queue delivers at least once, the worker must be idempotent: it stores the message id and skips duplicates. A FIFO queue was rejected because ordering between notifications is not required and the throughput limit would have been a risk on sale days. The on-call engineer checks the dead-letter queue every morning, and an alert fires when it holds more than 10 messages.
