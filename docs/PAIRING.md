# Pairing

The laptop creates a six-digit one-time code. The phone enters it over a TLS 1.3 session. After successful verification, endpoints record each other's certificate SHA-256 fingerprint. Future sessions require the stored pin. A code mismatch must fail without installing a pin. The current link module only provides code generation, comparison and TLS context helpers; complete mutual pin exchange and persistent allowlist enforcement are pending.
