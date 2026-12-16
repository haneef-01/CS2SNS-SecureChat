# SecureChat - CS2SNS Multi-User Secure Chat Service

A multi-user group chat in Java (socket programming) with TLS 1.3 encryption
(Java secure sockets / JSSE) and password-based login with lockout.

Requires **Java 17 or newer** (`java` and `keytool` on the PATH). No other libraries.
Commands below are for macOS/Linux; Windows equivalents are the `.bat` files
(`build.bat`, `make-certs.bat`, `add-user.bat`, `run-server.bat`, `run-client.bat`).

## Quick start (one machine)

```
./build.sh                     # compile src/ into out/
./make-certs.sh                # create the server certificate + client truststore in certs/
./add-user.sh Alice            # create an account (password typed twice, hidden, min 8 chars)
./add-user.sh Bob
./run-server.sh                # TLS server on port 6789
./run-client.sh                # in another terminal: connect to localhost, log in as Alice
./run-client.sh                # in a third terminal: log in as Bob
```

Client commands: `/users` (who is online), `/help`, `/quit`.

`certs/` (private key) and `data/` (password hashes) are generated locally and are
not included in the submission; the two commands above recreate them.

## Two machines (Level 4)

On the **server** machine:
```
./make-certs.sh <server-ip>    # the certificate must name the IP the client connects to
./add-user.sh <name>
./run-server.sh
```
Copy only `certs/client-truststore.p12` to the client machine's `certs/` folder, then:
```
./run-client.sh <server-ip>
```
Firewall (macOS pf) rule files used on the server are in `firewall/`:
`pf-blocked.conf` (default deny) and `pf-securechat.conf` (default deny + allow TCP 6789
from the client's IP only). Load with `sudo pfctl -f <file> && sudo pfctl -e`,
restore with `sudo pfctl -f /etc/pf.conf && sudo pfctl -d`.

## Plaintext mode (Level 5 comparison only)

`./run-server.sh --plain` and `./run-client.sh [host] --plain` turn TLS off so that the
unencrypted traffic can be captured in Wireshark. Do not use it otherwise.
Captures used in the report: `evidence/captures/plaintext.pcapng` and `tls.pcapng`
(Wireshark filter `tcp.port == 6789`; for the TLS file use Analyze > Decode As > TCP port 6789 > TLS).

## Code structure

| Package / file | Purpose |
|---|---|
| `chat.common.Protocol` | Port, limits, message types (NAMEREQ, PASSREQ, NAMEOK, MSG, SYS, ERR), TLS settings, input sanitising |
| `chat.common.Log` | Timestamped server log |
| `chat.server.ChatServer` | Accept loop, fixed thread pool, 50-client cap, SSLServerSocket (TLS 1.3), shutdown hook |
| `chat.server.ClientHandler` | One per client: TLS handshake, login, message relay, cleanup |
| `chat.server.ClientRegistry` | Thread-safe set of online users and broadcast |
| `chat.server.PasswordHasher` | PBKDF2-HMAC-SHA256, 600,000 iterations, random 16-byte salt, constant-time compare |
| `chat.server.UserStore` | Registered accounts (`data/users.txt`, hashes only) |
| `chat.server.LoginGuard` | Locks an account for 5 minutes after 5 wrong passwords |
| `chat.server.UserAdmin` | Admin tool behind `add-user.sh` (add / remove / list) |
| `chat.client.ChatClient` | Text client: SSLSocket with hostname verification, hidden password input, listener thread |
| `level1/step1-3` | Earlier Level 1 development steps (echo, two-way, first group chat), kept for reference |

## Security summary

- **Level 2 - confidentiality:** TLS 1.3 only (`TLS_AES_256_GCM_SHA384` negotiated), self-signed RSA-2048
  certificate, client checks it against its truststore and verifies the server name/IP.
- **Level 3 - impersonation:** closed membership (admin-created accounts), salted PBKDF2 password hashes,
  identical error for unknown user and wrong password, account lockout, one login per account at a time.
- **Robustness:** username rules, 500-character message limit, control-character stripping,
  60 s login timeout, client cap, clean handling of crashed clients.
