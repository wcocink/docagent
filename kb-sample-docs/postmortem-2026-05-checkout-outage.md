# Post-mortem: checkout outage on 2026-05-14

Severity: SEV-2
Duration: 47 minutes (from 14:12 to 14:59 UTC)
Owner team: Commerce

## Summary

Customers could not complete checkout for 47 minutes. About 3,100 orders failed and were retried successfully by customers later in the day.

## Timeline

14:05 UTC: a new version of the orders service was deployed. 14:12: the error rate of checkout went above 40 percent and the alert fired. 14:20: the on-call engineer found that the new version opened a database connection for each request and never released it. 14:31: the connection limit of the database was reached. 14:40: the team decided to roll back. 14:59: the rollback finished and checkout recovered.

## Root cause

A code change replaced the shared connection pool with a new client created inside the request handler. Load tests did not catch it because they ran with only 20 concurrent users, while production peaks at about 900.

## What we changed

We added a load test with 1,000 concurrent users to the release pipeline, and releases are blocked if connections grow without limit. The decision to roll back took 20 minutes; the new rule is to roll back automatically when the error rate stays above 10 percent for five minutes after a deployment. The database alert for connection usage now fires at 70 percent of the limit instead of 95 percent.
