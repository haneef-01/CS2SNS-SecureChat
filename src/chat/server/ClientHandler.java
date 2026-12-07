package chat.server;

import chat.common.Log;
import chat.common.Protocol;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;

/**
 * Handles one connected client on its own thread:
 *   1. asks for a unique, valid username (joining the group chat)
 *   2. relays every message the user posts to all users
 *   3. cleans up and announces the departure when the user leaves,
 *      whether they typed /quit or their connection simply dropped.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ClientRegistry registry;
    private final Runnable onClose;
    private final String remote;
    private PrintWriter out;
    private volatile String username;

    public ClientHandler(Socket socket, ClientRegistry registry, Runnable onClose) {
        this.socket = socket;
        this.registry = registry;
        this.onClose = onClose;
        this.remote = socket.getRemoteSocketAddress().toString();
    }

    @Override
    public void run() {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {

                        // A timeout stops idle connections (or stalled handshakes) holding a slot forever.
                        s.setSoTimeout(Protocol.JOIN_TIMEOUT_MS);

                        // Level 2: complete the TLS handshake here, on the client's own thread, so a slow
                        // or failed handshake never blocks the accept loop. Log what was negotiated.
                        if (s instanceof SSLSocket) {
                            SSLSocket ssl = (SSLSocket) s;
                            ssl.startHandshake();
                            SSLSession session = ssl.getSession();
                            Log.info("TLS handshake with " + remote + ": " + session.getProtocol()
                                    + ", " + session.getCipherSuite());
                        }
            
                        out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            
                        // Stage 1: join the chat.
            username = negotiateUsername(in);
            if (username == null) {
                return;
            }
            s.setSoTimeout(0);

            Log.info(username + " joined from " + remote + " (" + registry.size() + " online)");
            registry.broadcast(Protocol.systemLine(username + " joined the chat"));

            // Stage 2: relay messages until the user quits or disconnects.
            String line;
            while ((line = in.readLine()) != null) {
                line = Protocol.sanitise(line);
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("/")) {
                    if (!handleCommand(line)) {
                        break;
                    }
                    continue;
                }
                if (line.length() > Protocol.MAX_MESSAGE_LENGTH) {
                    send(Protocol.errorLine("Message too long (max " + Protocol.MAX_MESSAGE_LENGTH + " characters)"));
                    continue;
                }
                registry.broadcast(Protocol.chatLine(username, line));
            }
        } catch (SocketTimeoutException e) {
            Log.warn("Join timed out for " + remote);
        } catch (SSLException e) {
            Log.warn("TLS handshake failed with " + remote + ": " + e.getMessage());
        } catch (IOException e) {
            Log.warn("Connection lost with " + (username != null ? username : remote) + ": " + e.getMessage());
        } finally {
            // Stage 3: always clean up, even after a crash or forced disconnect.
            if (username != null) {
                registry.remove(username);
                registry.broadcast(Protocol.systemLine(username + " left the chat"));
                Log.info(username + " left (" + registry.size() + " online)");
            }
            onClose.run();
        }
    }

    /** Keeps asking until the client sends a valid, unused name, or gives up after a few attempts. */
    private String negotiateUsername(BufferedReader in) throws IOException {
        for (int attempt = 1; attempt <= Protocol.MAX_NAME_ATTEMPTS; attempt++) {
            send(Protocol.NAME_REQUEST);
            String requested = in.readLine();
            if (requested == null) {
                return null; // client disconnected before joining
            }
            requested = Protocol.sanitise(requested);

            if (!Protocol.isValidUsername(requested)) {
                send(Protocol.errorLine("Invalid username. Use " + Protocol.USERNAME_RULE));
            } else if (!registry.register(requested, this)) {
                send(Protocol.errorLine("Username '" + requested + "' is already taken"));
            } else {
                send(Protocol.NAME_ACCEPTED + " " + requested);
                return requested;
            }
        }
        send(Protocol.errorLine("Too many invalid attempts. Disconnecting."));
        Log.warn("Gave up on " + remote + " after " + Protocol.MAX_NAME_ATTEMPTS + " invalid usernames");
        return null;
    }

    /** @return false if the client asked to leave. */
    private boolean handleCommand(String command) {
        switch (command.toLowerCase()) {
            case Protocol.CMD_QUIT:
                send(Protocol.systemLine("Goodbye, " + username + "!"));
                return false;
            case Protocol.CMD_USERS:
                send(Protocol.systemLine("Online (" + registry.size() + "): " + String.join(", ", registry.usernames())));
                return true;
            case Protocol.CMD_HELP:
                send(Protocol.systemLine("Commands: /users  list who is online | /quit  leave the chat | /help  this list"));
                return true;
            default:
                send(Protocol.errorLine("Unknown command '" + command + "'. Type /help"));
                return true;
        }
    }

    /** Synchronised because several threads may broadcast to this client at once. */
    public synchronized void send(String line) {
        if (out != null) {
            out.println(line);
        }
    }

    public String getUsername() {
        return username;
    }
}