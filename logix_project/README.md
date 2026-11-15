# AWS-DevSecOps

A practice project that deploys the **LogiX** application to AWS with a security-first, cost-aware architecture. The focus here is the **cloud platform and the pipeline around the app**: network design, identity and access management, container security, automated security testing, observability, and resilience.

> **Scope:** this is a learning and portfolio project. It is **not** intended for production use. Where a production design would cost more or add complexity, the demo choice and the production recommendation are both documented in [Design decisions](#design-decisions-demo-vs-production).

The application code lives in [`logix/`](./logix/README.md). It is documented separately so the cloud work can be read on its own.

## Architecture

![AWS architecture](./docs/architecture/logix-aws-architecture.png)

Editable source: [`docs/architecture/logix-aws-architecture.drawio`](./docs/architecture/logix-aws-architecture.drawio)

| Layer | Services | Purpose |
|---|---|---|
| Public edge | CloudFront, AWS WAF, Shield Standard, S3 | HTTPS entry point, managed rules and rate limiting, DDoS baseline, static frontend hosting |
| Public subnets | Application Load Balancer | Single HTTPS entry point for the APIs |
| Private app subnets | ECS on Fargate | Auth, Order, Inventory and Warehouse services, no public IPs |
| Private data subnets | RDS for PostgreSQL | One instance, four logical databases |
| Event layer | SNS, SQS FIFO queues, DLQs | Asynchronous service-to-service events, failed-message isolation |
| Delivery | CI/CD with OIDC, ECR | Scanned builds, immutable images, no long-lived AWS keys |
| Shared | Secrets Manager, IAM, CloudWatch, CloudTrail | Secrets, least-privilege roles, logging, alarms, audit trail |

The VPC spans two Availability Zones. Each subnet tier has one subnet per AZ.

## Security design

- **Network isolation:** compute and data run in private subnets. Only the load balancer sits in public subnets.
- **Edge protection:** all user traffic goes through CloudFront and WAF. The ALB accepts traffic only from CloudFront (managed prefix list plus a secret origin header).
- **Least privilege:** each service has its own ECS task role. Each service has its own database user.
- **Secrets:** database and JWT secrets live in Secrets Manager and are injected at runtime. No secrets are committed to this repository.
- **Pipeline:** CI authenticates to AWS with OIDC (no stored access keys) and runs SAST, dependency (SCA) and secret scanning before images are pushed to ECR.
- **Images:** immutable tags and scan-on-push in ECR.
- **Encryption:** KMS-backed encryption at rest and TLS in transit.
- **Detection and audit:** CloudTrail, CloudWatch logs and alarms, GuardDuty and Security Hub.
- **Resilience:** DLQs on every queue, with alarms on queue depth.

### Implementation status

Tick these as they are completed so the README matches what is actually deployed.

- [ ] VPC with public, private-app and private-data subnets across two AZs
- [ ] CloudFront and WAF in front of the ALB, ALB restricted to CloudFront
- [ ] ECS Fargate services with per-service task roles
- [ ] RDS PostgreSQL with per-service database users
- [ ] SNS/SQS FIFO with DLQs and alarms
- [ ] Secrets Manager integration
- [ ] CI/CD with OIDC, SAST, SCA and secret scanning
- [ ] ECR scan-on-push, immutable tags
- [ ] CloudTrail, CloudWatch alarms, GuardDuty, Security Hub
- [ ] KMS encryption on RDS, S3, SQS, SNS and secrets
- [ ] Infrastructure defined as code with a tear-down procedure

## Design decisions (demo vs. production)

To keep a practice account affordable, some resilience features are scaled down. Each is a single configuration change, not a redesign.

| Area | This project | Production recommendation | Trade-off |
|---|---|---|---|
| NAT egress | Single NAT Gateway | One NAT Gateway per AZ | A single NAT is cheaper but is a single-AZ dependency. Per-AZ roughly multiplies the NAT cost by the AZ count. |
| VPC endpoints | S3 gateway endpoint (free) | Interface endpoints for ECR, CloudWatch Logs and Secrets Manager | Interface endpoints are billed per endpoint, per AZ, per hour, so at demo scale one NAT is usually cheaper. At higher traffic they reduce NAT data charges and keep traffic off the internet. |
| Database availability | RDS single-AZ (`multi_az = false`) | Multi-AZ (`multi_az = true`) | Multi-AZ gives automatic failover but roughly doubles database cost. |
| Compute availability | Minimal task count per service | At least two tasks per service across both AZs, with auto scaling | Survives an AZ failure. If one AZ is lost, the other must carry the full load. |
| Connection pooling | Direct connections to RDS | RDS Proxy | Many Fargate tasks can exhaust database connections. A proxy adds cost but protects the database. |
| Data isolation | One RDS instance, four logical databases, per-service DB users | Aurora, or a database per service | A shared instance is a shared bottleneck and a shared failure point. |
| DDoS protection | Shield Standard | Shield Advanced | Advanced adds response support and cost protection at a high fixed monthly fee. |
| User identity | Custom JWT authentication service | Amazon Cognito | Custom auth shows the pattern but adds security risk. A managed service reduces it. |
| Region | Single region | Multi-region with replication and failover | Two AZs protect against a zone failure, not a regional outage. |

Configuration toggles are named in the IaC (for example `multi_az` and `nat_gateway_count`) so each decision above maps directly to code. Check current AWS pricing for your region before relying on any cost figures.

## Known limitations

- Messaging consumers must be idempotent, because duplicate delivery can still occur.
- Publishing an event after a database write can fail between the two steps. A transactional outbox pattern would close that gap.
- FIFO queue throughput is limited, so message group IDs need to be designed carefully.

## Repository layout

```
.
├── logix/            # Application code (see logix/README.md)
├── infra/            # Infrastructure as code
├── .github/          # CI/CD workflows
└── docs/
    └── architecture/ # Diagrams
```

Adjust this to match the actual structure.

## Cost control

- Set an AWS Budget alert and Cost Anomaly Detection before deploying anything.
- Idle ALB, NAT Gateway and RDS charges are the usual surprises on practice accounts.
- Destroy the stack when you are not demoing it.

## Security of this repository

- Never commit `.env` files, credentials, or AWS account details. Use placeholders in documentation.
- GitHub secret scanning and push protection should be enabled on this repository.
- Run `gitleaks` or `trufflehog` over the full history before making the repository public.
