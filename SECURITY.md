# Security Policy

## Supported versions

This repository is a work in progress. There are no supported production releases.

| Version | Supported |
|---|---|
| `main` (latest WIP) | Best effort only |
| Older commits/tags | No |

## Security posture

This is a portfolio API, not a production service.

- v1 has **no authentication or authorization**.
- Do not expose the service directly to the public internet.
- Docker Compose uses development-only credentials for local use.
- The API returns problem responses without stack traces or SQL details, but the project has not had a security review.

## Reporting a vulnerability

Please do **not** open a public GitHub issue for a suspected vulnerability.

Preferred: use GitHub private vulnerability reporting for this repository (Security tab), if it is enabled.

If private reporting is not available, contact the maintainer privately through GitHub before disclosing details publicly.

Include:

- a description of the issue and impact;
- steps to reproduce or a proof of concept;
- the affected endpoint, file, or configuration;
- any suggested fix (optional).

Reports are handled on a best-effort basis. There is no guaranteed response or fix timeline.
