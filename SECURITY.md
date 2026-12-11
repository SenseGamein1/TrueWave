# Security Policy

## Supported Versions
Only the latest stable release (`v1.x`) receives security fixes and updates.

## Reporting a Vulnerability
Please do **not** open a public GitHub issue for security vulnerabilities (such as Keystore encryption bypasses, intent hijacking, or token exposure).

Instead, report vulnerabilities privately via GitHub's **"Report a vulnerability"** button under the repository's **Security** tab.

## Security Design Notes
- Sensitive tokens (`installationId`, custom webhook headers) are encrypted using native **Android Keystore AES-256-GCM** before storage in Jetpack DataStore.
- All `PendingIntent` instances use `FLAG_IMMUTABLE`.
- All `CallLog`, `Contacts`, and `TelephonyManager` queries are guarded against `SecurityException`.
- User-defined regular expressions are validated against `PatternSyntaxException` before saving and evaluation.
