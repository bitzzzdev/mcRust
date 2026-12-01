# Privacy Policy

Last updated: November 2026

mcRust is committed to user privacy. This policy outlines how the mcRust mod and its native libraries handle data.

## 1. Zero Data Collection

mcRust does not collect, store, transmit, or share any personal data, gameplay metrics, telemetry, or system identifiers.

- **No Analytics**: mcRust contains no tracking code, telemetry hooks, or analytics beacons.
- **No Network Dial-Home**: The native library and Java runtime execute locally on your machine and make no external network requests.
- **No Account Access**: mcRust does not read, intercept, or store Minecraft credentials, session tokens, or player UUIDs.

## 2. Local File Storage

mcRust interacts only with local Minecraft game instances:
- Reads block state and chunk section geometry in memory to perform rendering optimizations.
- Unpacks native dynamic libraries (`.so`, `.dll`, `.dylib`) to temporary local system directories for loading via Project Panama.

No local files or game state data are transmitted across the internet.

## 3. Contact

For questions regarding this privacy policy, contact:
bitzzdev@gmail.com or bitzzzdev@gmail.com
