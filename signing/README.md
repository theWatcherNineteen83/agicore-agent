# Signierung (cosign, Key-Paar)

- **Privater Key:** nur auf kali (`~/.openclaw/workspace/tools/credentials/cosign/cosign.key`, 0600) — nicht auf den Stick (RAM-only, kein sicherer Ort).
- **Public Key:** `signing/cosign.pub` (dieses Repo) + `/home/prometheus/metis/signatures/cosign.pub` (Stick).
- **Bundles:** `signing/*.bundle-YYYYMMDD` (dieses Repo) + `/home/prometheus/metis/signatures/` (Stick).

## Signieren (auf kali, nach Build)
```
cosign sign-blob --key ~/.openclaw/workspace/tools/credentials/cosign/cosign.key --bundle <name>.bundle <artifact>
```
(`COSIGN_PASSWORD=*** für leeres Passwort; `yes |` umgeht den TOS-Prompt.)

## Verifizieren (auf jedem Host mit cosign)
```
cosign verify-blob --key signing/cosign.pub --bundle <name>.bundle <artifact>
```
Erwartet: `Verified OK`.
