# Security Policy

## Supported Versions

mcRust is actively maintained for the current stable release of Minecraft: Java Edition.

| Version | Minecraft Target | Supported          |
| ------- | ---------------- | ------------------ |
| 0.1.x   | 26.3             | Yes                |
| < 0.1.0 | None             | No                 |

## Reporting a Vulnerability

If you discover a security vulnerability or memory safety issue in mcRust (including in the native Rust library or the Java FFM bridge), please report it privately:

- Contact email: bitzzdev@gmail.com or bitzzzdev@gmail.com
- Subject line: "[SECURITY] mcRust Vulnerability Report"

Please do not open public GitHub or GitLab issues for sensitive security vulnerabilities.

### What to Include in Your Report
1. A description of the issue and affected component (Java mod, mixin hook, or native library).
2. Steps to reproduce the problem, including reproduction scripts, crash logs, or world saves.
3. Information on your operating system, CPU architecture, Java version, and graphics drivers.
4. An assessment of potential impact (denial of service, arbitrary memory read/write, JVM crash).

### Response Timeline
- Initial acknowledgment: within 48 hours of receipt.
- Status update and vulnerability assessment: within 5 business days.
- Fix delivery: high-severity vulnerabilities are prioritized for hotfix releases.
