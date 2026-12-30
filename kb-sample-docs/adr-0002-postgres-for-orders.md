# ADR 0002: Use PostgreSQL for the orders service

Status: Accepted
Date: 2026-03-10
Owner team: Commerce

## Context

The orders service stores orders, order lines and payment references. The team needs strong consistency, transactions across several tables and ad hoc reporting queries. Expected load is 200 writes per second at peak and about 2 TB of data after three years.

## Options considered

1. Amazon DynamoDB. Excellent scaling, but joins and ad hoc reports would require extra pipelines.
2. Amazon Aurora PostgreSQL. Familiar SQL, multi-table transactions, read replicas for reporting.
3. A self-managed PostgreSQL on EC2. Same features, but the team would own patching, backups and failover.

## Decision

We use Amazon Aurora PostgreSQL with one writer and two read replicas in different Availability Zones. Reporting queries run only on the replicas. Automated backups are kept for 14 days.

## Consequences

Positive: transactions and joins work out of the box, and failover to a replica takes about 30 seconds. Negative: the monthly cost is higher than DynamoDB for the same load, and schema migrations need a review step. The team must monitor replica lag, with an alert at 5 seconds.
