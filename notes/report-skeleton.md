# CS2SNS report skeleton (write the sentences yourself - this is a plan, not text to paste)

Limit: < 2,000 words (cover page, figures, contribution table and Annex do NOT count). Aim ~1,900.
Keep the brief's headings and numbering EXACTLY. Every figure: number + caption saying what it proves.
Mention AI use (required by the brief) - suggested place: one short line under the Contribution Table
or on the cover page, e.g. "Generative AI (Claude) was used as a learning aid for explanations, code review
and planning; all code was typed, tested and understood by us and the report was written by us."
(Also say honestly that Claude generated the helper scripts and pf rule files - see notes.)

----------------------------------------------------------------
## 1. Cover Page  (0 words counted)
- Group name; Muhammad Haneef + student no.; Oswald Dangadi + student no.; total word count; module CS2SNS; date.

## 2. Level 1: Basic Chat Functionality  (~550 words)
Design
- Client-server over TCP sockets (ServerSocket / Socket), text line protocol: NAMEREQ/PASSREQ/NAMEOK/MSG/SYS/ERR.
- Architecture diagram (figure): ChatServer (accept loop) -> thread pool -> ClientHandler per client -> ClientRegistry broadcast; ChatClient = main thread (keyboard->socket) + listener thread (socket->screen).
- Why threads: readLine() blocks; one thread per client lets the server wait on all clients; client needs 2 threads to send and receive at once.
- Why ConcurrentHashMap + putIfAbsent: many threads join/leave/broadcast at once; atomic name check; case-insensitive names stop look-alike impersonation.
- Modular packages (common/server/client), 6 core classes; Protocol keeps limits in one place.
Development (shows process + challenges)
- Built in steps: echo server -> second-client test showed single-threaded server limit (client 2 "connected" but never served; crash "Connection reset") -> listener thread -> thread per client + broadcast -> final modular version.
Robustness features
- Fixed thread pool (50) + client cap; 60 s join timeout; username regex (3-16 letters/numbers/_); 500-char limit; control-char sanitising; try-with-resources; finally-block cleanup; shutdown hook; friendly client errors.
Testing (table as a FIGURE to save words: test / expected / result)
- T1 3 users chat with timestamps (Fig) ; T2 invalid names rejected ; T3 "muhammad" vs "Muhammad" rejected ; T4 /users /help ; T5 600-char message rejected, sender only ; T6 Ctrl+C client -> others told, server keeps running ; T7 server shutdown message ; T8 friendly "Could not connect".
Challenges
- VS Code red errors though javac clean (wrong workspace folder -> package mismatch; fixed with settings.json / opening SecureChat).
- Port 5000 avoided (macOS AirPlay).
- Bonus: join timeout observed in logs ("Join timed out").
Screenshots: L1-step1-second-client, L1 final test 1.1, 2, 3, 5, 6.2, 7.

## 3. Level 2: Secure Communication (SSL/TLS)  (~350 words)
Method
- JSSE: SSLServerSocketFactory/SSLServerSocket on server, SSLSocketFactory/SSLSocket on client; only createServerSocket()/createSocket() changed (modular design paid off).
- Certificates with keytool (make-certs.sh): RSA-2048 self-signed, PKCS12 keystore (private key, server only), truststore (cert only, clients), SAN localhost/127.0.0.1(+server IP).
- Hardening: TLS 1.3 only (cite RFC 8446; older versions have known attacks), hostname verification (endpoint identification), handshake on client thread, negotiated suite logged, passwords via CHAT_STORE_PASS (default = limitation).
- --plain switch only for Level 5 comparison.
Testing / verification
- T1 TLSv1.3 + TLS_AES_256_GCM_SHA384 on both sides (Fig).
- T2 plain client -> "Unsupported or unrecognized SSL message"; also stalled handshake dropped by 60 s timeout.
- T3 no truststore -> "PKIX path building failed" (fake/untrusted server refused).
- T4 connecting by 10.76.139.108 -> "No subject alternative names matching IP" (hostname verification) -> led to Level 4 fix.
- T5 --plain works with warning.
Limitations: self-signed cert distributed manually (no CA); default keystore password.

## 4. Level 3: Additional Security Control  (~450 words)
Threat identification (short STRIDE table as a FIGURE): eavesdropping/tampering/fake server/replay already handled by TLS; USER IMPERSONATION (+ unauthorised joining) not handled - TLS authenticates server only.
Why this threat: breaks Level 1 "identity of the user" requirement; social-engineering risk; group meant to be confidential; alternatives considered (mutual TLS client certs, rate limiting) and why not.
Control (method)
- Closed membership: admin adds accounts (add-user.sh / UserAdmin), password typed twice, min 8.
- PBKDF2-HMAC-SHA256, 600,000 iterations, 16-byte SecureRandom salt (cite OWASP Password Storage Cheat Sheet), constant-time compare, char[] wiped; users.txt holds hashes only (Fig).
- Login protocol NAMEREQ+PASSREQ; same error for unknown user/wrong password + dummy hash (no user enumeration / timing leak).
- LoginGuard: 5 failures -> 5-minute lock (cite NIST SP 800-63B on throttling); 3 tries per connection; one session per account.
- Password sent only inside TLS (links to L2).
Testing (outcomes)
- T1 login OK; T2 wrong password; T3 unknown user same message; T4 impersonation attempt: guessed pw fails, real pw while online -> "already logged in"; T5 5 failures across 3 connections -> locked, correct pw refused, countdown 270/261/247 s; T6 unlocked after 5 min.
Evaluation / limitations
- Lock in memory (restart clears); lockout abusable to lock a user out; lock message reveals account exists; weak passwords like 12345678 accepted (only length checked) -> improvement: common-password blocklist; no self-registration by design.

## 5. Level 4: Cross-Machine Deployment  (~300 words)
Configuration
- Two MacBooks on Aston Wi-Fi; server 10.158.37.175 (Oswald), client 10.158.15.141 (Haneef); ping 0% loss.
- Certificate regenerated with server IP; only truststore copied (AirDrop), private key never left server; accounts created on server.
- Baseline chat across machines; server log shows client IP (Fig).
Firewall (macOS pf - app firewall is per-application, cannot filter by port/IP)
- nmap before: 5000, 6789, 7000 open (AirPlay exposed).
- pf-blocked.conf: block drop in all / pass out keep state -> client "Could not connect" (silent drop vs reject trade-off).
- pf-securechat.conf: + pass in tcp from 10.158.15.141 to port 6789 -> chat works.
- nmap after: only 6789 open (Fig); pfctl -vvsr: 2,823 packets dropped, 295 passed by chat rule (Fig).
- Restored Apple defaults afterwards.
Challenges: cert SAN/IP; pfctl warnings (flushing, ALTQ); slow scans (filtered ports time out, 222 s / 103 s); "255.255.255.255:65535 Connection reset" = nmap connect scan; "No route to host" Wi-Fi glitch; git identity on second laptop.

## 6. Level 5: Network Traffic Analysis (Wireshark)  (~350 words)
Method (reproducible): Haneef's Mac, interface en0, filter tcp.port == 6789, same session twice (--plain vs TLS), files plaintext.pcapng / tls.pcapng included; Decode As TLS for port 6789.
Plaintext: TCP handshake; Follow TCP Stream shows NAMEREQ, Muhammad, PASSREQ, 12345678, all messages (Fig); single 75-byte packet carries password (Fig).
TLS: Client Hello offers TLS 1.3 + 3 suites, Server Hello picks TLS_AES_256_GCM_SHA384 (Fig); certificate encrypted in TLS 1.3 (0 Certificate packets); stream unreadable; password search 0 packets (Fig).
What remains visible: IPs, ports, timing, number of messages, connection start/end, and LENGTH: each record = plaintext + 33 bytes (Hi 3->36, message 33->66, long ->136; username and password both 9->42) (table figure). Implication: traffic analysis; mitigation padding.
Conclusion: TLS gives confidentiality + integrity of content, not metadata.

## 7. Contribution Table  (not counted)
| Member | Contributions |
| Muhammad Haneef | All Java code (Levels 1-3), certificates & scripts setup, login/lockout control, Level 1-3 testing, Level 5 captures & analysis, report, video |
| Oswald Dangadi | Level 4 server laptop setup (certificate for his IP, accounts), pf firewall configuration and block/allow testing, cross-machine testing and evidence, Git commits of L4 evidence |

## 8. Annex  (not counted)
- All Java code from src/ (10 files), monospace font, file name as a heading for each.
- Optionally level1/step1-3 practice code under a sub-heading.
