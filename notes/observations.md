# Project observations log

Raw notes kept as we build. Use them as source material for the report and video,
but write the final report in your own words.

Each entry: date | level/step | what we observed | why it matters | report section

---

## Setup

- 2026-11-21 | Setup | Chose port 6789 instead of 5000 because macOS uses port 5000 for AirPlay Receiver ("Address already in use"). | Shows a real port-conflict consideration. | L1 design, L4 (ports/firewall)
- 2026-11-21 | Setup | First `cd level1/step1` failed with "no such file or directory" because VS Code had the parent folder (SNS Coursework) open, so the terminal started one level too high. Fixed with `cd SecureChat/level1/step1`. | Minor setup challenge. | L1 challenges (optional)
- 2026-11-21 | Setup | Folder names changed from "Level 1/Step 1" to `level1/step1`: spaces in paths need quoting in the terminal. | Housekeeping. | Not needed in report

## Level 1 - Step 1 (EchoServer / EchoClient)

- 2026-11-21 | L1 S1 | Echo works: client sends "hello", server prints "Received: hello" and replies "Server got: hello". Screenshot: evidence/screenshots/L1 Step1.png | Proves a working TCP connection with a ServerSocket + Socket. | L1 implementation
- 2026-11-21 | L1 S1 | Server prints the client's address as /127.0.0.1:58461 (later run: :60138). The server listens on fixed port 6789 but the client gets a random temporary (ephemeral) port from the OS each time. | Both ports appear in Wireshark captures. | L5 analysis, L1 design
- 2026-11-21 | L1 S1 | Pressing Enter on an empty line sends an empty message: server prints "Received:" with nothing after it. No input validation yet. | Robustness gap to fix in Step 5 (ignore empty messages). | L1 challenges + testing
- 2026-11-21 | L1 S1 | VS Code warns "resource leak" on clientSocket (yellow squiggle): the socket is not closed if the program crashes part-way. Code still runs. | To fix with try-with-resources in Step 5. | L1 code quality / challenges
- 2026-11-23 | L1 S1 | Second-client test: client 2 printed "Connected" but its message got no reply and it appeared frozen. Reason: the OS completed the TCP handshake and queued the connection in the server's backlog, but the server only calls accept() once and is stuck in client 1's read loop, so nobody ever reads client 2's socket. Client 2 was blocked on in.readLine() waiting for a reply. | Core limitation of a single-threaded server; motivates Step 3 (thread per client). | L1 design rationale, challenges
- 2026-11-23 | L1 S1 | When client 1 quit (Ctrl+C), the server's loop ended, it closed both sockets and exited. Client 2's queued connection was then reset: client 2 crashed with "java.net.SocketException: Connection reset" at EchoClient.java:16 (in.readLine()). | Shows (a) server shuts down after one client, (b) client has no error handling for a dropped server. Fix both in Step 5. | L1 challenges + testing
- 2026-11-23 | L1 S1 | Text typed into client 2 while it was blocked ("Its currently blank...") was left in the terminal buffer and ran as a shell command after the crash ("zsh: command not found: Its"). | Side effect of the client blocking on readLine; the Step 2 listener thread fixes this. | Optional detail
- 2026-11-23 | L1 S1 | Server pane shows "Client disconnected." then exits to the prompt: server is not long-running. | A real chat server must keep accepting clients (loop around accept()). | L1 design

## Admin and timeline

- 2026-12-01 | Admin | Lecturer email: group details must be emailed to cs2sns2026@gmail.com (no acknowledgement is sent). Same email repeats: report + video are the primary reference points; report must include screenshots, technical explanations, challenges and how they were addressed. | Checklist for the report. | All sections
- 2026-12-01 | Admin | Moderated brief (official) vs provisional: work, rubric, deadline unchanged. Changed: contribution wording ("substantially unequal contributions" may lead to adjusted marks after discussion; higher reported contribution does not raise a mark), EC claims are individual, feedback within 3 weeks of deadline. | Contribution table must match evidence (GitHub commits, screenshots). | Contribution table
- 2026-12-01 | Admin | Team: Haneef + Oswald (both on Mac). Split: Haneef L1-L3 code, L5 analysis, video; Oswald L4 (cross-machine + firewall), L1 test plan/testing, captures with Haneef, L4 + testing report sections. | Basis for the contribution table. | Contribution table
- 2026-12-01 | Admin | Behind schedule: Level 1 planned done by 27 Nov, still at Step 2 on 1 Dec. Compressed plan: L1 done 3 Dec, plaintext capture 3-4 Dec, TLS 4-6 Dec, login 6-9 Dec, TLS capture 9-10 Dec, report 10-13 Dec, video 13-14 Dec, submit 15 Dec. | Planning only. | Not in report
- 2026-12-01 | Setup | macOS iCloud "Optimise Mac Storage" offloads files on the Desktop (observations.md was briefly unreadable until re-downloaded). Keep the project folder downloaded ("Keep Downloaded" in Finder) so builds and captures don't fail. | Possible challenge if files vanish mid-demo. | Optional
- 2026-12-01 | Report plan | Decision: no code screenshots per step. Screenshot running output at each step (evidence). Code snippets for the report are taken at the end from the FINAL code only (3-5 key parts, e.g. accept loop, client handler thread, broadcast, SSL socket setup, password hashing), as figures so they don't count towards the 2,000 words. Full code goes in the Annex as text. Practice-step code is kept in Git history. | Saves time, avoids redundant figures. | All sections

## Level 1 - Step 2 (TwoWayServer / TwoWayClient)

- 2026-12-01 | L1 S2 | Works: server typed "hello from the server" and it appeared in the client straight away, before the client sent anything. Messages flowed both ways in any order. Client port this run: /127.0.0.1:61981. Screenshot: evidence/screenshots/L1-step2.png | Proves the listener thread lets each side receive at any time while the main thread waits for the keyboard (fixes the Step 1 "frozen client"). | L1 design + implementation
- 2026-12-01 | L1 S2 | Ctrl+C on the client: server printed "Client disconnected." and exited cleanly. No crash this time. Reason: closing the client closes the TCP connection, the server's readLine() returns null (end of stream), the loop ends and System.exit(0) runs. Compare Step 1, where the client crashed with "Connection reset". | Clean disconnect handling. | L1 challenges + testing
- 2026-12-01 | L1 S2 | Still a limit: server serves one client and exits after it leaves. Server-side messages have no sender name. | Motivates Step 3: loop around accept(), one thread per client, usernames, broadcast. | L1 design rationale
- 2026-12-01 | L1 S2 | Two threads per program: readLine() blocks, so one thread cannot wait on the keyboard and the network at the same time. Main thread = keyboard -> socket. Listener thread = socket -> screen. | Key concept to explain in report/video. | L1 design

## Level 1 - Step 3 (GroupChatServer / GroupChatClient)

- 2026-12-01 | L1 S3 design | Thread per client: readLine() blocks, so a single thread could only wait on one client at a time. One ClientHandler thread per client lets the server wait on every client at once, while the main thread stays in the accept() loop taking new connections. | Core design justification. | L1 design
- 2026-12-01 | L1 S3 design | ConcurrentHashMap (not HashMap): many ClientHandler threads read and change the user map at the same time (join, leave, broadcast). HashMap is not thread-safe: a join during a broadcast can throw ConcurrentModificationException or corrupt the map. putIfAbsent() is atomic, so two users picking the same name at the same instant cannot both succeed. | Concurrency/race-condition point; strong for 70+ "robust server". | L1 design + challenges
- 2026-12-01 | L1 S3 design | Leave/cleanup code is in finally, so it runs on every exit path: /quit (break), normal disconnect (readLine returns null) and crash/network error (IOException). Without it a crashed client would stay in the map and the server would keep trying to send to a dead socket. | Robustness. | L1 design + testing
- 2026-12-01 | L1 S3 design | send() is synchronized: two threads may broadcast to the same client at once; synchronizing stops their output being interleaved. | Concurrency detail. | L1 design (optional)
- 2026-12-01 | L1 S3 test 1 | 3+ users (Muhammad, Oswald, GehGeh, then Kwalls Money) chatted at once; every client saw every message prefixed with the sender's name, plus join/leave notices. Server log shows a separate connection and ephemeral port per client (62326, 62329, 62334, 62420). Screenshot: L1-step3-test1.png | Meets all three Level 1 requirements (join, post with identity, receive all). | L1 implementation + testing
- 2026-12-01 | L1 S3 test 2 | GehGeh closed with Ctrl+C (simulated crash): server logged "GehGeh left" and Oswald saw "*** GehGeh left the chat ***". Muhammad used /quit: others saw "Muhammad left the chat". Server kept running after everyone left. Screenshot: L1-step3-test2.png | Proves finally-block cleanup on both crash and /quit; server is now long-running. | L1 testing
- 2026-12-01 | L1 S3 test 3 | Duplicate usernames "Muhammad" and "Oswald" rejected with "is taken, try another"; "Kwalls Money" accepted. Empty line was ignored (not broadcast). Screenshot: L1-step3-test3.png | Validation working. | L1 testing
- 2026-12-01 | L1 S3 gaps found | (a) Names are case-sensitive: "muhammad" would be accepted next to "Muhammad" (look-alike impersonation). (b) Any characters/length allowed in names (spaces accepted). (c) No message length limit. (d) No timestamps or /users list. (e) Unlimited threads: one new thread per connection, no cap (resource exhaustion / DoS risk). (f) Client prints a Java stack trace if the server is not running. (g) 6 VS Code warnings (unclosed resources). | Fix in Step 4; (e) could also feed the Level 3 threat discussion. | L1 challenges, L3 threat analysis
- 2026-12-01 | Report tip | Test messages used informal chat; for the final report/video screenshots use clear, neutral test messages so each figure reads quickly. | Presentation. | Report figures
