# Security Policy

## Supported Versions

The following versions of `adocfmt` are currently being supported with security updates:

Only the latest minor release line receives security fixes. Upgrade to the newest release to get them.

|       Version        |     Supported      |
|----------------------|--------------------|
| Latest minor release | :white_check_mark: |
| Older releases       | :x:                |

## Automated Security Checks

- **Dependency Review:** every pull request is checked by the `Dependency Review` workflow. A pull request that adds a dependency version with a known moderate-or-higher advisory fails the check.
- **OpenSSF Scorecard:** the `Scorecard` workflow rates the repository on every push to `main` and weekly, publishes the [results](https://scorecard.dev/viewer/?uri=github.com/dheid/adocfmt) and reports findings to code scanning.

## Reporting a Vulnerability

We take the security of `adocfmt` seriously. If you discover a vulnerability, please do not open a public issue. Instead, please report it privately.

Please report vulnerabilities through one of these channels:

1. **Preferred:** [GitHub private vulnerability reporting](https://github.com/dheid/adocfmt/security/advisories/new).
2. **Fallback:** email **mail@daniel-heid.de** if you cannot use GitHub.

Please include:
- A description of the vulnerability.
- Steps to reproduce (a proof-of-concept AsciiDoc file is very helpful).
- The potential impact of the vulnerability.
- The `adocfmt` version you tested.

### What Happens After a Report

- **Acknowledgement:** we confirm receipt within 48 hours.
- **Triage:** we confirm whether the issue is a vulnerability and assess its severity.
- **Fix:** we aim to publish a fix within 90 days of the report, sooner for critical issues. We will tell you if we need more time.
- **Coordinated disclosure:** we agree a disclosure date with you and do not publish details before a fix is released. We credit reporters unless they prefer to stay anonymous.
- **Advisory:** where appropriate, we publish a GitHub Security Advisory and request a CVE.

