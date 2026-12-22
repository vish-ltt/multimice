# multimice wire protocol v1

All traffic uses TLS 1.3 over TCP port 47800. TCP reads are streamed: a receiver must read the 6-byte header, validate it, then read exactly the declared payload. Header is `version:u8=1, type:u8, payload_length:u32 big-endian`. Maximum payload is 65,536 bytes. Unknown versions/types, truncated frames and oversize payloads are fatal protocol errors.

| Type | Name | Payload |
|---:|---|---|
| 1 | HELLO | UTF-8 JSON. Phone begins with `{\"state\":\"hello\",\"device_name\":string,\"pairing_code\":string,\"fingerprint\":hex SHA-256 of DER certificate,\"client_certificate\":base64 DER}`. Laptop replies `{\"state\":\"challenge\",\"nonce\":base64}`. Phone signs nonce with the certificate private key and replies `{\"state\":\"proof\",\"fingerprint\":string,\"signature\":base64 ECDSA/SHA-256}`. |
| 2 | HEARTBEAT | empty; sent every 500 ms |
| 3 | MOVE | `dx:i16 BE, dy:i16 BE` |
| 4 | BUTTON | `button:u8 (0 left,1 right), pressed:u8 (0/1)` |
| 5 | SCROLL | `amount:i8` |
| 6 | TEXT | `utterance_id:u64 BE, text:UTF-8` |
| 8 | ACK | `utterance_id:u64 BE` |

Peers expire after 2 seconds without a frame. Disconnect releases every held button. TEXT IDs are applied at most once for the server process's last 100 IDs; ACK is sent for accepted and duplicate IDs. Pairing uses a six-digit one-time code and a signed challenge proving possession of the phone's Android Keystore certificate key. Both sides pin certificate SHA-256 fingerprints. On the phone, the laptop's self-signed TLS certificate is stored only after the code handshake and client proof receive ACK. A peer not on the pin allowlist is rejected before control messages are accepted. Five failed pairing/proof attempts from one source address pause further attempts from that address for 60 seconds.
