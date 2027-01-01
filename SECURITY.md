# Security Policy

## Reporting a vulnerability

Please report suspected security issues privately using GitHub's private vulnerability reporting on <https://github.com/quantavil/AniArc/security/advisories/new> rather than opening a public issue. Include the affected version, reproduction steps, and impact. You can expect an acknowledgement within a few days.

## Supported versions

Security fixes are provided on the latest released version.

## Scope notes

- OAuth tokens are encrypted with Tink using an Android Keystore-backed key and excluded from Android backup.
- External links and release-update URLs are restricted to HTTPS and validated hosts.
- Signed release APKs are produced only by the tag-triggered GitHub Actions workflow; verify the SHA-256 digest published with each release.
